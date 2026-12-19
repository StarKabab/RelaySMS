package com.example.smtp

import android.util.Base64
import com.example.data.model.EmailValidator
import com.example.data.model.SmtpConfig
import com.example.data.model.SmtpSecurity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

sealed class SmtpResult {
    data class Success(val message: String) : SmtpResult()
    data class Failure(val message: String) : SmtpResult()
}

private data class SmtpResponse(val code: Int, val text: String) {
    val isOk: Boolean get() = code in 200..399
}

/**
 * Lightweight, standards-compliant SMTP client supporting SSL/TLS (465), STARTTLS (587),
 * and plain SMTP (25), with AUTH PLAIN / AUTH LOGIN, multi-recipient delivery, RFC 2047 headers,
 * Base64 UTF-8 body encoding, and strict TLS hostname verification.
 */
class SmtpClient(
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 20_000,
) {

    suspend fun verifyConnection(config: SmtpConfig): SmtpResult = withContext(Dispatchers.IO) {
        val validationError = validateConfig(config)
        if (validationError != null) return@withContext SmtpResult.Failure(validationError)

        var session: SmtpSession? = null
        try {
            session = openAuthenticatedSession(config)
            session.quit()
            SmtpResult.Success("Connected and authenticated with ${config.host}:${config.port}")
        } catch (e: Exception) {
            SmtpResult.Failure(friendlyError(e, config))
        } finally {
            session?.closeQuietly()
        }
    }

    suspend fun sendEmail(
        config: SmtpConfig,
        recipients: List<String>,
        subject: String,
        body: String,
    ): SmtpResult = withContext(Dispatchers.IO) {
        val validationError = validateConfig(config)
        if (validationError != null) return@withContext SmtpResult.Failure(validationError)

        val validRecipients = recipients
            .map { EmailValidator.sanitizeHeader(it) }
            .filter { EmailValidator.isValidEmail(it) }
            .distinctBy { it.lowercase(Locale.ROOT) }

        if (validRecipients.isEmpty()) {
            return@withContext SmtpResult.Failure("No valid receiver email addresses configured.")
        }

        val fromEmail = EmailValidator.sanitizeHeader(config.effectiveFromEmail)
        val fromName = EmailValidator.sanitizeHeader(config.fromName.ifBlank { "RelaySMS" })
        val safeSubject = EmailValidator.sanitizeHeader(subject)

        var session: SmtpSession? = null
        try {
            session = openAuthenticatedSession(config)

            val mailFromResp = session.command("MAIL FROM:<$fromEmail>")
            if (mailFromResp.code !in 200..299) {
                return@withContext SmtpResult.Failure("MAIL FROM rejected: ${mailFromResp.text}")
            }

            val acceptedRecipients = mutableListOf<String>()
            val rejectedErrors = mutableListOf<String>()
            for (recipient in validRecipients) {
                val rcptResp = session.command("RCPT TO:<$recipient>")
                if (rcptResp.code in 200..299) {
                    acceptedRecipients.add(recipient)
                } else {
                    rejectedErrors.add("$recipient (${rcptResp.code})")
                }
            }

            if (acceptedRecipients.isEmpty()) {
                return@withContext SmtpResult.Failure(
                    "All recipients rejected: ${rejectedErrors.joinToString(", ")}",
                )
            }

            val dataResp = session.command("DATA")
            if (dataResp.code != 354) {
                return@withContext SmtpResult.Failure("DATA command rejected: ${dataResp.text}")
            }

            val rfcMessage = buildMimeMessage(
                fromName = fromName,
                fromEmail = fromEmail,
                recipients = acceptedRecipients,
                subject = safeSubject,
                body = body,
            )
            session.writeRaw(rfcMessage)
            session.writeLine(".")

            val sendResp = session.readResponse()
            session.quit()

            if (sendResp.code !in 200..299) {
                return@withContext SmtpResult.Failure("Server rejected message: ${sendResp.text}")
            }

            val summary = if (rejectedErrors.isEmpty()) {
                "Sent to ${acceptedRecipients.size} recipient${if (acceptedRecipients.size == 1) "" else "s"}"
            } else {
                "Sent to ${acceptedRecipients.size}; rejected: ${rejectedErrors.joinToString(", ")}"
            }
            SmtpResult.Success(summary)
        } catch (e: Exception) {
            SmtpResult.Failure(friendlyError(e, config))
        } finally {
            session?.closeQuietly()
        }
    }

    private fun validateConfig(config: SmtpConfig): String? {
        if (!EmailValidator.isValidHost(config.host)) {
            return "Enter a valid SMTP server hostname (e.g., smtp.gmail.com)."
        }
        if (config.port !in 1..65535) {
            return "SMTP port must be between 1 and 65535."
        }
        if (!EmailValidator.isValidEmail(config.effectiveFromEmail)) {
            return "Enter a valid sender (From) email address."
        }
        if (config.username.isNotBlank() && config.password.isBlank()) {
            return "Enter the SMTP password or app password."
        }
        return null
    }

    private fun openAuthenticatedSession(config: SmtpConfig): SmtpSession {
        val host = config.host.trim()
        val rawSocket = Socket()
        rawSocket.soTimeout = readTimeoutMs
        rawSocket.connect(InetSocketAddress(host, config.port), connectTimeoutMs)

        var socket: Socket = when (config.security) {
            SmtpSecurity.SSL_TLS -> upgradeToTls(rawSocket, host, config.port)
            SmtpSecurity.STARTTLS, SmtpSecurity.NONE -> rawSocket
        }

        var session = SmtpSession(socket)
        val greeting = session.readResponse()
        if (greeting.code !in 200..299) {
            session.closeQuietly()
            throw IOException("Unexpected server greeting: ${greeting.text}")
        }

        var ehloResp = session.command("EHLO relaysms.local")
        if (ehloResp.code !in 200..299) {
            ehloResp = session.command("HELO relaysms.local")
            if (ehloResp.code !in 200..299) {
                session.closeQuietly()
                throw IOException("HELO rejected: ${ehloResp.text}")
            }
        }

        if (config.security == SmtpSecurity.STARTTLS) {
            val startTlsResp = session.command("STARTTLS")
            if (startTlsResp.code !in 200..299) {
                session.closeQuietly()
                throw IOException("Server does not support STARTTLS: ${startTlsResp.text}")
            }
            socket = upgradeToTls(socket, host, config.port)
            session = SmtpSession(socket)
            ehloResp = session.command("EHLO relaysms.local")
            if (ehloResp.code !in 200..299) {
                session.closeQuietly()
                throw IOException("Post-TLS EHLO failed: ${ehloResp.text}")
            }
        }

        if (config.username.isNotBlank()) {
            authenticate(session, ehloResp.text, config.username.trim(), config.password)
        }

        return session
    }

    private fun upgradeToTls(plainSocket: Socket, host: String, port: Int): SSLSocket {
        val sslFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
        val sslSocket = sslFactory.createSocket(plainSocket, host, port, true) as SSLSocket
        sslSocket.soTimeout = readTimeoutMs
        val params: SSLParameters = sslSocket.sslParameters
        params.endpointIdentificationAlgorithm = "HTTPS"
        sslSocket.sslParameters = params
        sslSocket.startHandshake()

        val verified = HttpsURLConnection.getDefaultHostnameVerifier().verify(host, sslSocket.session)
        if (!verified) {
            runCatching { sslSocket.close() }
            throw SSLHandshakeException("TLS certificate hostname verification failed for $host")
        }
        return sslSocket
    }

    private fun authenticate(
        session: SmtpSession,
        ehloText: String,
        username: String,
        password: String,
    ) {
        val upperEhlo = ehloText.uppercase(Locale.ROOT)
        val supportsPlain = upperEhlo.contains("AUTH") && upperEhlo.contains("PLAIN")

        if (supportsPlain) {
            val authToken = "\u0000$username\u0000$password"
            val encoded = Base64.encodeToString(authToken.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            val resp = session.command("AUTH PLAIN $encoded")
            if (resp.code == 235) return
            // Fall through to AUTH LOGIN only if server returned non-credential failure
            if (resp.code == 535) {
                throw IOException("Authentication failed: check username and app password.")
            }
        }

        val loginResp = session.command("AUTH LOGIN")
        if (loginResp.code != 334) {
            throw IOException("SMTP AUTH LOGIN rejected: ${loginResp.text}")
        }
        val userB64 = Base64.encodeToString(username.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val userResp = session.command(userB64)
        if (userResp.code != 334) {
            throw IOException("SMTP username rejected: ${userResp.text}")
        }
        val passB64 = Base64.encodeToString(password.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val passResp = session.command(passB64)
        if (passResp.code != 235) {
            throw IOException("Authentication failed: check username and app password.")
        }
    }

    private fun buildMimeMessage(
        fromName: String,
        fromEmail: String,
        recipients: List<String>,
        subject: String,
        body: String,
    ): String {
        val dateFormat = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }
        val domain = fromEmail.substringAfter('@', "relaysms.local")
        val messageId = "<${UUID.randomUUID()}@$domain>"
        val encodedBody = Base64.encodeToString(body.toByteArray(Charsets.UTF_8), Base64.CRLF)
            .trimEnd('\r', '\n')

        val encodedFromName = encodeHeaderWord(fromName)
        val encodedSubject = encodeHeaderWord(subject)

        return buildString {
            append("From: $encodedFromName <$fromEmail>\r\n")
            append("To: ${recipients.joinToString(", ")}\r\n")
            append("Subject: $encodedSubject\r\n")
            append("Date: ${dateFormat.format(Date())}\r\n")
            append("Message-ID: $messageId\r\n")
            append("MIME-Version: 1.0\r\n")
            append("Content-Type: text/plain; charset=UTF-8\r\n")
            append("Content-Transfer-Encoding: base64\r\n")
            append("\r\n")
            append(encodedBody)
            append("\r\n")
        }
    }

    private fun encodeHeaderWord(text: String): String {
        val safe = EmailValidator.sanitizeHeader(text)
        val isAscii = safe.all { it.code in 32..126 && it != '"' && it != '<' && it != '>' }
        if (isAscii) return safe
        val b64 = Base64.encodeToString(safe.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        return "=?UTF-8?B?$b64?="
    }

    private fun friendlyError(e: Exception, config: SmtpConfig): String = when (e) {
        is SSLHandshakeException -> "TLS handshake failed with ${config.host}:${config.port}. Verify encryption mode."
        is java.net.SocketTimeoutException -> "Timed out connecting to ${config.host}:${config.port}."
        is java.net.UnknownHostException -> "Cannot resolve host '${config.host}'. Check internet and spelling."
        is java.net.ConnectException -> "Connection refused by ${config.host}:${config.port}. Check port and encryption."
        else -> e.message?.take(180) ?: "SMTP error occurred."
    }

    private class SmtpSession(private val socket: Socket) {
        private val input = BufferedInputStream(socket.getInputStream())
        private val output = BufferedOutputStream(socket.getOutputStream())

        fun readResponse(): SmtpResponse {
            val lines = mutableListOf<String>()
            var code = 0
            while (true) {
                val line = readLine() ?: throw IOException("SMTP server closed connection unexpectedly.")
                lines.add(line)
                if (line.length >= 3) {
                    val parsed = line.substring(0, 3).toIntOrNull()
                    if (parsed != null) code = parsed
                }
                if (line.length < 4 || line[3] == ' ') break
            }
            return SmtpResponse(code = code, text = lines.joinToString(" "))
        }

        fun command(cmd: String): SmtpResponse {
            writeLine(cmd)
            return readResponse()
        }

        fun writeLine(line: String) {
            output.write("$line\r\n".toByteArray(Charsets.UTF_8))
            output.flush()
        }

        fun writeRaw(data: String) {
            output.write(data.toByteArray(Charsets.UTF_8))
            output.flush()
        }

        fun quit() {
            runCatching { command("QUIT") }
        }

        fun closeQuietly() {
            runCatching { socket.close() }
        }

        private fun readLine(): String? {
            val buffer = ByteArrayOutputStream()
            var prev = -1
            while (true) {
                val current = input.read()
                if (current == -1) {
                    return if (buffer.size() == 0) null else buffer.toString("UTF-8")
                }
                if (current == '\n'.code) {
                    return buffer.toString("UTF-8").removeSuffix("\r")
                }
                if (prev != -1 || current != -1) {
                    buffer.write(current)
                }
                prev = current
                if (buffer.size() > 16_384) {
                    throw IOException("SMTP response line exceeded limit.")
                }
            }
        }
    }
}
