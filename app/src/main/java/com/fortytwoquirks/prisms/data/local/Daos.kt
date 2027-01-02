package com.fortytwoquirks.prisms.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageMetaDao {
    @Query("SELECT * FROM message_meta")
    fun observeAll(): Flow<List<MessageMetaEntity>>

    @Query("SELECT * FROM message_meta")
    suspend fun getAll(): List<MessageMetaEntity>

    @Query("SELECT * FROM message_meta WHERE smsId = :smsId LIMIT 1")
    suspend fun getById(smsId: Long): MessageMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(meta: MessageMetaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MessageMetaEntity>)

    @Query("DELETE FROM message_meta WHERE smsId = :smsId")
    suspend fun deleteById(smsId: Long)

    @Query("DELETE FROM message_meta")
    suspend fun clearAll()
}

@Dao
interface SenderRuleDao {
    @Query("SELECT * FROM sender_rules ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<SenderRuleEntity>>

    @Query("SELECT * FROM sender_rules")
    suspend fun getAll(): List<SenderRuleEntity>

    @Query("SELECT * FROM sender_rules WHERE isBlocked = 1 ORDER BY updatedAtMillis DESC")
    fun observeBlocked(): Flow<List<SenderRuleEntity>>

    @Query("SELECT * FROM sender_rules WHERE addressKey = :key LIMIT 1")
    suspend fun getByKey(key: String): SenderRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: SenderRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<SenderRuleEntity>)

    @Query("DELETE FROM sender_rules WHERE addressKey = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM sender_rules")
    suspend fun clearAll()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, dueAtMillis ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders")
    suspend fun getAll(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE sourceSmsId = :smsId LIMIT 1")
    suspend fun getBySourceSmsId(smsId: Long): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: ReminderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(reminders: List<ReminderEntity>)

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM reminders")
    suspend fun clearAll()
}

@Dao
interface ScheduledSmsDao {
    @Query("SELECT * FROM scheduled_sms ORDER BY CASE WHEN status = 'PENDING' THEN 0 ELSE 1 END, scheduledAtMillis ASC")
    fun observeAll(): Flow<List<ScheduledSmsEntity>>

    @Query("SELECT * FROM scheduled_sms WHERE status = 'PENDING'")
    suspend fun getPending(): List<ScheduledSmsEntity>

    @Query("SELECT * FROM scheduled_sms")
    suspend fun getAll(): List<ScheduledSmsEntity>

    @Query("SELECT * FROM scheduled_sms WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScheduledSmsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ScheduledSmsEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ScheduledSmsEntity>)

    @Update
    suspend fun update(item: ScheduledSmsEntity)

    @Query("DELETE FROM scheduled_sms WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM scheduled_sms")
    suspend fun clearAll()
}

@Dao
interface DemoMessageDao {
    @Query("SELECT * FROM demo_messages ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<DemoMessageEntity>>

    @Query("SELECT * FROM demo_messages ORDER BY timestamp DESC")
    suspend fun getAll(): List<DemoMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DemoMessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<DemoMessageEntity>)

    @Query("UPDATE demo_messages SET isRead = 1 WHERE threadId = :threadId")
    suspend fun markThreadRead(threadId: Long)

    @Query(
        """
        UPDATE demo_messages SET isRead = 0
        WHERE id = (
            SELECT id FROM demo_messages
            WHERE threadId = :threadId AND isIncoming = 1
            ORDER BY timestamp DESC
            LIMIT 1
        )
        """
    )
    suspend fun markThreadUnread(threadId: Long): Int

    @Query("DELETE FROM demo_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM demo_messages WHERE threadId = :threadId")
    suspend fun deleteThread(threadId: Long)

    @Query("SELECT COUNT(*) FROM demo_messages")
    suspend fun count(): Int

    @Query("DELETE FROM demo_messages")
    suspend fun clearAll()
}
