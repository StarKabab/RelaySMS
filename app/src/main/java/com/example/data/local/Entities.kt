package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.ForwardStatus
import com.example.data.model.MatchMode

@Entity(tableName = "forwarding_rules")
data class ForwardingRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val matchMode: String = MatchMode.CONTAINS_ANY.name,
    val keywords: String = "",
    val caseSensitive: Boolean = false,
    val senderFilter: String = "",
    val subjectTemplate: String = "[SMS] From {sender} — {rule}",
    val bodyTemplate: String = "",
    val useGlobalRecipients: Boolean = true,
    val customRecipientsCsv: String = "",
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val matchModeEnum: MatchMode
        get() = runCatching { MatchMode.valueOf(matchMode) }.getOrDefault(MatchMode.CONTAINS_ANY)

    val keywordList: List<String>
        get() = if (matchModeEnum == MatchMode.EXACT_TEXT) {
            listOf(keywords.trim()).filter { it.isNotEmpty() }
        } else {
            keywords.split(',', '\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }

    val customRecipientsList: List<String>
        get() = customRecipientsCsv.split(',', ';', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
}

@Entity(tableName = "email_templates")
data class EmailTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val subjectTemplate: String,
    val bodyTemplate: String,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "recipients",
    indices = [Index(value = ["email"], unique = true)],
)
data class RecipientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val email: String,
    val label: String = "",
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "forward_logs")
data class ForwardLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String,
    val body: String,
    val ruleName: String = "",
    val recipientsCsv: String = "",
    val subject: String = "",
    val status: String = ForwardStatus.SENT.name,
    val errorMessage: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
) {
    val statusEnum: ForwardStatus
        get() = runCatching { ForwardStatus.valueOf(status) }.getOrDefault(ForwardStatus.FAILED)

    val recipientsList: List<String>
        get() = recipientsCsv.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}
