package com.fortytwoquirks.prisms.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.fortytwoquirks.prisms.domain.ReminderType
import com.fortytwoquirks.prisms.domain.SmsCategory

class EnumConverters {
    @TypeConverter
    fun fromSmsCategory(value: SmsCategory?): String? = value?.name

    @TypeConverter
    fun toSmsCategory(value: String?): SmsCategory? =
        value?.let { runCatching { SmsCategory.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromReminderType(value: ReminderType): String = value.name

    @TypeConverter
    fun toReminderType(value: String): ReminderType =
        runCatching { ReminderType.valueOf(value) }.getOrDefault(ReminderType.CUSTOM)

    @TypeConverter
    fun fromScheduledStatus(value: ScheduledSmsStatus): String = value.name

    @TypeConverter
    fun toScheduledStatus(value: String): ScheduledSmsStatus =
        runCatching { ScheduledSmsStatus.valueOf(value) }.getOrDefault(ScheduledSmsStatus.PENDING)
}

@Database(
    entities = [
        MessageMetaEntity::class,
        SenderRuleEntity::class,
        ReminderEntity::class,
        ScheduledSmsEntity::class,
        DemoMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(EnumConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun messageMetaDao(): MessageMetaDao
    abstract fun senderRuleDao(): SenderRuleDao
    abstract fun reminderDao(): ReminderDao
    abstract fun scheduledSmsDao(): ScheduledSmsDao
    abstract fun demoMessageDao(): DemoMessageDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "prisms.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
