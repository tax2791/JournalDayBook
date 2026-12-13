package database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Meal::class,
        Deposit::class,
        Meal1::class,
        Member::class,
        LoanRecord::class,
        LoanRepayment::class,
        SmartNote::class,
        CalculatorMemory::class,
        GroupTransaction::class
    ],
    version = 5,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mealDao(): MealDao

    companion object
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        try {
            db.execSQL("ALTER TABLE `member` ADD COLUMN `accountName` TEXT DEFAULT NULL")
        } catch (_: Exception) {}
        try {
            db.execSQL("ALTER TABLE `member` ADD COLUMN `accountType` TEXT DEFAULT NULL")
        } catch (_: Exception) {}
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `loan_record` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `partyName` TEXT NOT NULL,
                `loanAmount` REAL NOT NULL,
                `interestRate` REAL NOT NULL DEFAULT 0.0,
                `loanDate` TEXT NOT NULL,
                `remarks` TEXT NOT NULL DEFAULT '',
                `phone` TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `loan_repayment` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `loanId` INTEGER NOT NULL DEFAULT 0,
                `partyName` TEXT NOT NULL,
                `amountReceived` REAL NOT NULL,
                `paymentDate` TEXT NOT NULL,
                `paymentMode` TEXT NOT NULL DEFAULT 'Cash',
                `remarks` TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `smart_note` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `content` TEXT NOT NULL,
                `tag` TEXT NOT NULL DEFAULT 'General',
                `date` INTEGER NOT NULL,
                `createdTime` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}

val MIGRATION_1_3 = object : Migration(1, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_1_2.migrate(db)
        MIGRATION_2_3.migrate(db)
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `calculator_memory` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `expression` TEXT NOT NULL,
                `result` REAL NOT NULL,
                `isRegister` INTEGER NOT NULL DEFAULT 0,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}

val MIGRATION_1_4 = object : Migration(1, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_1_3.migrate(db)
        MIGRATION_3_4.migrate(db)
    }
}

val MIGRATION_2_4 = object : Migration(2, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_2_3.migrate(db)
        MIGRATION_3_4.migrate(db)
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `group_transaction` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `groupName` TEXT NOT NULL DEFAULT 'Default Group',
                `memberName` TEXT NOT NULL DEFAULT '',
                `transactionType` TEXT NOT NULL,
                `category` TEXT NOT NULL DEFAULT 'General',
                `description` TEXT NOT NULL DEFAULT '',
                `amount` REAL NOT NULL,
                `date` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}

val MIGRATION_3_5 = object : Migration(3, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_3_4.migrate(db)
        MIGRATION_4_5.migrate(db)
    }
}

val MIGRATION_2_5 = object : Migration(2, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_2_4.migrate(db)
        MIGRATION_4_5.migrate(db)
    }
}

val MIGRATION_1_5 = object : Migration(1, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_1_4.migrate(db)
        MIGRATION_4_5.migrate(db)
    }
}
