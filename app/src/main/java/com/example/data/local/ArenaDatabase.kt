package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AttendanceEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.ManagerPermissionsEntity
import com.example.data.model.MemberCounterEntity
import com.example.data.model.MemberEntity
import com.example.data.model.MembershipPlanEntity
import com.example.data.model.NotificationSettingsEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.StaffAccountEntity

@Database(
    entities = [
        MemberEntity::class,
        MembershipPlanEntity::class,
        PaymentEntity::class,
        AttendanceEntity::class,
        StaffAccountEntity::class,
        ManagerPermissionsEntity::class,
        NotificationSettingsEntity::class,
        AuditLogEntity::class,
        MemberCounterEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ArenaDatabase : RoomDatabase() {
    abstract fun arenaDao(): ArenaDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE members ADD COLUMN photoThumbBase64 TEXT")
                db.execSQL("ALTER TABLE members ADD COLUMN memberUid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE members ADD COLUMN memberEmail TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE manager_permissions ADD COLUMN managerEmail TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE audit_logs ADD COLUMN cloudDocId TEXT NOT NULL DEFAULT ''")
            }
        }

        @Volatile
        private var INSTANCE: ArenaDatabase? = null

        fun getInstance(context: Context): ArenaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ArenaDatabase::class.java,
                    "chauhan_fitness_arena.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
