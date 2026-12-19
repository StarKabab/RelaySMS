<p align="center">
  <img src="docs/assets/relaysms-icon.jpg" alt="RelaySMS App Icon" width="96" height="96" style="border-radius: 22px;" />
</p>

<h1 align="center">RelaySMS</h1>

<p align="center">
  <strong>Private, rule-based SMS-to-SMTP forwarding for Android — no cloud relay servers, built and updated straight from GitHub.</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-0A666E?style=flat-square" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-0D838E?style=flat-square" alt="Kotlin and Jetpack Compose" />
  <img src="https://img.shields.io/badge/SMTP-SSL%20%7C%20STARTTLS-137333?style=flat-square" alt="Direct SMTP with SSL and STARTTLS" />
  <img src="https://img.shields.io/badge/Updates-GitHub%20Releases-2ED3DC?style=flat-square&labelColor=0A666E" alt="GitHub Releases Updates" />
</p>

<p align="center">
  <a href="https://YOUR_USERNAME.github.io/relaysms/"><strong>🌐 Landing Page</strong></a> ·
  <a href="https://github.com/YOUR_USERNAME/relaysms/releases/latest"><strong>📦 Download Latest APK</strong></a> ·
  <a href="#phone-only-installation-no-pc-required"><strong>📱 Phone Setup Guide</strong></a>
</p>

> **Tip:** Replace `YOUR_USERNAME/relaysms` in this README and `docs/index.html` with your own GitHub username and repository name after publishing.

---

## Why RelaySMS?

Most SMS forwarders route your private messages—including bank alerts and one-time codes—through third-party servers. **RelaySMS** runs completely on your phone and delivers matching SMS messages **directly to your own SMTP server** over encrypted TLS/STARTTLS.

### Highlights

- **🔐 Privacy & Encrypted Local SMTP** — SMTP credentials are encrypted on-device with **Android Keystore (AES-256-GCM)** and excluded from Android cloud backups. Rules, templates, recipients, and logs live locally in Room storage—zero analytics, zero relay servers.
- **📱 Phone-Only GitHub APK Install & Auto-Versioning** — No PC or Android Studio required. GitHub Actions automatically compiles every push and publishes a versioned APK (`RelaySMS-v1.0.X.apk`) to **GitHub Releases**.
- **⚡ Keyword Rules & Email Templates** — Filter by keywords or sender, route to global or rule-specific recipients, and format emails with reusable templates (including automatic JSON escaping for webhooks and automation tools).
- **🛡️ Background Running & Reboot Recovery** — Optional keep-alive foreground service, automatic recovery after phone reboot or app update, swipe-away restart scheduling, and direct shortcuts to battery & OEM autostart settings.
- **🔄 In-App GitHub Release Updates** — Set your public GitHub repo on the **Home** screen to check for newer releases, read release notes, and open the release download page safely in your browser—no high-risk install permissions.
- **🧪 Built-In Rule Simulator & Safe Editing** — Test forwarding rules against sample SMS messages before waiting for real texts, and get **Leave without saving?** confirmation prompts whenever you accidentally back out of unsaved rules, templates, recipients, or SMTP settings.

---

## Phone-Only Installation (No PC Required)

RelaySMS includes a ready-to-use GitHub Actions workflow (`.github/workflows/build-apk.yml`) that builds and publishes signed APKs automatically whenever you push changes to `main` (or trigger a manual run).

1. **Open your GitHub repository on your phone** and go to **Releases → Latest**.
2. **Download the APK** attached to the release (`RelaySMS-v1.0.X.apk`).
3. **Tap the downloaded file** and allow your browser/files app to **Install unknown apps** if prompted by Android.
4. **Open RelaySMS** and grant:
   - **SMS (`RECEIVE_SMS`)** — required to detect incoming texts.
   - **Notifications (`POST_NOTIFICATIONS`)** — optional on Android 13+, used for forwarding alerts and the keep-alive service notification.

> **Updating later:** Installing a newer `RelaySMS-v1.0.X.apk` from GitHub Releases updates right over your existing app and **keeps your saved rules, templates, recipients, logs, and SMTP settings intact**.

### Publishing Your Own Builds & Landing Page

1. Push this repository to GitHub (the workflow signs builds using `debug.keystore.base64` so every release can upgrade cleanly over the last).
2. Each run automatically increments the version (`1.0.<run_number>`) and attaches `RelaySMS-v1.0.<run_number>.apk` to a new **GitHub Release**.
3. To host the **Light Ocean Teal landing page** for free:
   - Open your repository **Settings → Pages**.
   - Under **Build and deployment**, choose **Deploy from a branch**.
   - Select branch `main` and folder `/docs`, then tap **Save**.

---

## SMTP Quick Setup

RelaySMS connects directly to any standard SMTP server using strict TLS certificate hostname verification, RFC 2047 UTF-8 headers, and CRLF header sanitization.

| Provider | SMTP Host | Port | Security | Auth Note |
| :--- | :--- | :---: | :---: | :--- |
| **Gmail** | `smtp.gmail.com` | `465` / `587` | SSL/TLS or STARTTLS | Requires a **16-character App Password** (with 2-Step Verification enabled) |
| **Outlook / Microsoft 365** | `smtp.office365.com` | `587` | STARTTLS | Enable Authenticated SMTP for the mailbox |
| **Custom Mail Server** | `mail.yourdomain.com` | `465` | SSL/TLS | Standard mailbox username & password |
| **Local / Internal Relay** | `192.168.1.x` | `25` | Plain (None) | Only use on trusted private networks |

> **Tip:** Use **Verify Connection** and **Send Test Email** right inside the **SMTP** tab before turning on live forwarding.

---

## Forwarding Rules & Email Templates

### Match Modes

Every rule can optionally restrict matching by **sender** (comma-separated phone numbers or alphanumeric IDs), toggle **case sensitivity**, override **recipients**, and customize its **email subject & body template**.

| Mode | Behavior |
| :--- | :--- |
| **`CONTAINS_ANY`** | Forwards when the SMS matches at least one keyword |
| **`CONTAINS_ALL`** | Forwards only when every listed keyword appears in the message |
| **`EXACT_TEXT`** | Forwards when the exact phrase appears in the SMS body |
| **`FORWARD_ALL`** | Forwards every incoming SMS (still respects optional sender filter) |

### Supported Template Placeholders

| Token | Replaced With | Usable In |
| :--- | :--- | :---: |
| `{sender}` | Sender phone number or alphanumeric ID | Subject & Body |
| `{body}` | Full incoming SMS text | Body |
| `{rule}` | Name of the matched forwarding rule | Subject & Body |
| `{keywords}` | Matched keyword(s), or `Forward all (no keyword filter)` | Subject & Body |
| `{date}` | Short local date (e.g. `Dec 19, 2026`) | Subject & Body |
| `{time}` | Local time (e.g. `14:05:30`) | Subject & Body |
| `{timestamp}` | Full date, time & timezone | Body |

### Built-In Starter Templates

RelaySMS ships with four ready-to-use templates (open **Home → Email Templates** to customize or create your own):

1. **Standard Detailed** — Formatted header block with sender, timestamp, rule, matched keywords, and full SMS body.
2. **Compact** — Minimal text body with sender and timestamp footer.
3. **OTP / Verification** — Clean subject (`[OTP] Code from {sender}`) and scannable metadata above the message.
4. **JSON Payload** — Valid JSON output with **automatic escaping** for quotes, backslashes, tabs, and newlines when the template wraps `"{body}"` inside `{ ... }`.

```json
{
  "sender": "{sender}",
  "rule": "{rule}",
  "keywords": "{keywords}",
  "timestamp": "{timestamp}",
  "body": "{body}"
}
```

---

## Background Running & Reboot Recovery

To keep forwarding reliable around the clock, open the **Background & Reboot** card on the **Home** screen:

- **Keep-Alive Service** — Runs a lightweight `specialUse` foreground service so Android is far less likely to pause the app in the background.
- **Auto-Recover After Reboot** — Automatically restores the service after device restarts (`BOOT_COMPLETED`) and app updates (`MY_PACKAGE_REPLACED`).
- **Swipe-Away Restart** — If you swipe RelaySMS out of Recents, an internal alarm schedules the service to restart automatically.
- **Battery & OEM Settings** — One-tap shortcuts open Android battery optimization settings and manufacturer **Autostart / App Info** controls (helpful on Xiaomi, OnePlus, Oppo, Vivo, Huawei, and Samsung devices).

> **Honest Android limitation:** If you explicitly tap **Force stop** inside Android System Settings, Android places the app in a stopped state (`FLAG_STOPPED`) that blocks **all** apps from running or receiving broadcasts until you manually open them again. Normal swiping from Recents does *not* force-stop RelaySMS.

---

## In-App Update Checks

1. Open **Home → App Updates** and tap **Configure**.
2. Enter your public GitHub repository (for example, `YOUR_USERNAME/relaysms` or `https://github.com/YOUR_USERNAME/relaysms`).
3. Tap **Check for Updates** to compare your installed `BuildConfig.VERSION_NAME` against the repository's latest GitHub Release.
4. When a newer version is available, tap **Download Update** to open the validated `https://github.com/` release page in your browser.

---

## Privacy, Security & Permissions

RelaySMS requests only the minimum Android permissions needed for SMS-to-email forwarding:

| Permission | Purpose |
| :--- | :--- |
| `RECEIVE_SMS` | Receive incoming SMS broadcasts so active rules can evaluate them locally |
| `INTERNET` / `ACCESS_NETWORK_STATE` | Send emails directly to your configured SMTP server and check GitHub Releases when requested |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Power the optional user-enabled keep-alive forwarding bridge |
| `RECEIVE_BOOT_COMPLETED` | Restart the forwarding bridge after reboot (when enabled) |
| `POST_NOTIFICATIONS` | Display forwarding status alerts and the keep-alive notification on Android 13+ |

**Intentionally NOT requested:**
- No `REQUEST_INSTALL_PACKAGES` (updates open safely in your browser via `Intent.ACTION_VIEW`)
- No `QUERY_ALL_PACKAGES`
- No `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`
- No `READ_SMS` history scraping or broad storage permissions
- No third-party analytics, ads, or cloud relay backends
