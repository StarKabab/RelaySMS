package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ForwardingRuleDao {
    @Query("SELECT * FROM forwarding_rules ORDER BY enabled DESC, createdAt DESC")
    fun observeAll(): Flow<List<ForwardingRuleEntity>>

    @Query("SELECT * FROM forwarding_rules WHERE enabled = 1 ORDER BY createdAt DESC")
    suspend fun getEnabledRules(): List<ForwardingRuleEntity>

    @Query("SELECT * FROM forwarding_rules WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ForwardingRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: ForwardingRuleEntity): Long

    @Update
    suspend fun update(rule: ForwardingRuleEntity)

    @Delete
    suspend fun delete(rule: ForwardingRuleEntity)

    @Query("UPDATE forwarding_rules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)
}

@Dao
interface EmailTemplateDao {
    @Query("SELECT * FROM email_templates ORDER BY isDefault DESC, createdAt ASC")
    fun observeAll(): Flow<List<EmailTemplateEntity>>

    @Query("SELECT * FROM email_templates ORDER BY isDefault DESC, createdAt ASC")
    suspend fun getAll(): List<EmailTemplateEntity>

    @Query("SELECT * FROM email_templates WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefault(): EmailTemplateEntity?

    @Query("SELECT COUNT(*) FROM email_templates")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(template: EmailTemplateEntity): Long

    @Delete
    suspend fun delete(template: EmailTemplateEntity)

    @Query("UPDATE email_templates SET isDefault = 0")
    suspend fun clearDefault()

    @Query("UPDATE email_templates SET isDefault = 1 WHERE id = :id")
    suspend fun markDefault(id: Long)

    @Transaction
    suspend fun setDefault(id: Long) {
        clearDefault()
        markDefault(id)
    }
}

@Dao
interface RecipientDao {
    @Query("SELECT * FROM recipients ORDER BY enabled DESC, createdAt DESC")
    fun observeAll(): Flow<List<RecipientEntity>>

    @Query("SELECT * FROM recipients WHERE enabled = 1 ORDER BY createdAt ASC")
    suspend fun getActiveRecipients(): List<RecipientEntity>

    @Query("SELECT * FROM recipients WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun findByEmail(email: String): RecipientEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(recipient: RecipientEntity): Long

    @Update
    suspend fun update(recipient: RecipientEntity)

    @Delete
    suspend fun delete(recipient: RecipientEntity)

    @Query("UPDATE recipients SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)
}

@Dao
interface ForwardLogDao {
    @Query("SELECT * FROM forward_logs ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<ForwardLogEntity>>

    @Query("SELECT * FROM forward_logs ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<ForwardLogEntity>>

    @Query("SELECT * FROM forward_logs WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ForwardLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ForwardLogEntity): Long

    @Update
    suspend fun update(log: ForwardLogEntity)

    @Query("DELETE FROM forward_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM forward_logs")
    suspend fun clearAll()
}
