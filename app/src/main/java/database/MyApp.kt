package database

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.room.RoomDatabase
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.Locale

class MyApp : Application() {

    companion object {
        @Volatile
        private var dbInstance: AppDatabase? = null

        @Volatile
        private var activeDbName: String? = null

        private const val TAG = "MyApp"
        const val GUEST_DB_NAME = "app_database"
        private const val ACCOUNT_DB_PREFS = "account_db_prefs"
        private const val KEY_LEGACY_MIGRATED_OWNER = "legacy_migrated_owner_email"
        private const val KEY_LAST_SYNC_PREFIX = "last_sync_ms_"

        fun normalizeEmail(email: String?): String? =
            email?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }

        /** Deterministic, PII-free, filesystem-safe key for a given email (or "guest"). */
        fun accountKeyForEmail(email: String?): String {
            val norm = normalizeEmail(email) ?: return "guest"
            val digest = MessageDigest.getInstance("SHA-256").digest(norm.toByteArray(Charsets.UTF_8))
            return digest.take(8).joinToString("") { "%02x".format(it) }
        }

        fun databaseNameForEmail(email: String?): String {
            val norm = normalizeEmail(email) ?: return GUEST_DB_NAME
            return "app_db_${accountKeyForEmail(norm)}"
        }

        fun getActiveEmail(context: Context): String? {
            val fbEmail = try {
                FirebaseAuth.getInstance().currentUser?.email
            } catch (_: Exception) {
                null
            }
            normalizeEmail(fbEmail)?.let { return it }

            val gEmail = try {
                GoogleSignIn.getLastSignedInAccount(context)?.email
            } catch (_: Exception) {
                null
            }
            return normalizeEmail(gEmail)
        }

        private fun deleteDbFileSet(dbFile: File) {
            listOf(
                dbFile,
                File(dbFile.parent, "${dbFile.name}-wal"),
                File(dbFile.parent, "${dbFile.name}-shm"),
                File(dbFile.parent, "${dbFile.name}-journal")
            ).forEach { file ->
                try {
                    if (file.exists()) file.delete()
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to delete DB file ${file.name}: ${e.message}")
                }
            }
        }

        /**
         * One-time safe migration: if an existing signed-in user upgraded from the single
         * legacy `app_database` file, move it into their email-tagged database file so no
         * data is lost and future accounts stay strictly isolated.
         */
        private fun migrateLegacyDatabaseIfNeeded(context: Context, activeEmail: String) {
            val prefs = context.getSharedPreferences(ACCOUNT_DB_PREFS, Context.MODE_PRIVATE)
            if (prefs.contains(KEY_LEGACY_MIGRATED_OWNER)) return

            val legacyFile = context.getDatabasePath(GUEST_DB_NAME)
            val taggedFile = context.getDatabasePath(databaseNameForEmail(activeEmail))

            if (!taggedFile.exists() && legacyFile.exists() && legacyFile.length() >= 8192L) {
                try {
                    clearDatabaseInstance()
                    legacyFile.copyTo(taggedFile, overwrite = false)
                    deleteDbFileSet(legacyFile)
                    Log.d(TAG, "Migrated legacy DB to tagged DB ${taggedFile.name}")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to migrate legacy DB: ${e.message}", e)
                    return
                }
            }

            // Carry over any previous global last-sync timestamp to this account
            val oldMealPrefs = context.getSharedPreferences("meal_prefs", Context.MODE_PRIVATE)
            val oldSync = oldMealPrefs.getLong("last_drive_sync_time", 0L)
                .takeIf { it > 0L } ?: oldMealPrefs.getLong("last_synced_time", 0L)
            if (oldSync > 0L && getLastSyncTimeMs(context, activeEmail) == 0L) {
                setLastSyncTimeMs(context, oldSync, activeEmail)
            }

            prefs.edit().putString(KEY_LEGACY_MIGRATED_OWNER, activeEmail).apply()
        }

        fun getActiveDatabaseName(context: Context): String {
            val email = getActiveEmail(context.applicationContext) ?: return GUEST_DB_NAME
            migrateLegacyDatabaseIfNeeded(context.applicationContext, email)
            return databaseNameForEmail(email)
        }

        fun getDatabaseFileForEmail(context: Context, email: String?): File {
            val norm = normalizeEmail(email)
            if (norm != null) {
                migrateLegacyDatabaseIfNeeded(context.applicationContext, norm)
            }
            return context.getDatabasePath(databaseNameForEmail(norm))
        }

        fun getActiveDatabaseFile(context: Context): File =
            context.getDatabasePath(getActiveDatabaseName(context.applicationContext))

        fun getLastSyncTimeMs(context: Context, email: String? = getActiveEmail(context)): Long {
            val key = KEY_LAST_SYNC_PREFIX + accountKeyForEmail(email)
            return context.getSharedPreferences(ACCOUNT_DB_PREFS, Context.MODE_PRIVATE)
                .getLong(key, 0L)
        }

        fun setLastSyncTimeMs(context: Context, timeMs: Long, email: String? = getActiveEmail(context)) {
            val key = KEY_LAST_SYNC_PREFIX + accountKeyForEmail(email)
            context.getSharedPreferences(ACCOUNT_DB_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong(key, timeMs)
                .apply()
        }

        fun getDatabase(context: Context): AppDatabase {
            val targetName = getActiveDatabaseName(context.applicationContext)
            val current = dbInstance
            if (current != null && current.isOpen && activeDbName == targetName) {
                return current
            }
            return synchronized(this) {
                val refreshedName = getActiveDatabaseName(context.applicationContext)
                val existing = dbInstance
                if (existing != null && existing.isOpen && activeDbName == refreshedName) {
                    existing
                } else {
                    if (existing != null && activeDbName != refreshedName) {
                        clearDatabaseInstance()
                    }
                    try {
                        createRoomDatabase(context.applicationContext, refreshedName)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error opening DB $refreshedName, resetting stale instance...", e)
                        clearDatabaseInstance()
                        createRoomDatabase(context.applicationContext, refreshedName)
                    }
                }
            }
        }

        private fun createRoomDatabase(context: Context, dbName: String): AppDatabase {
            val dbFile = context.getDatabasePath(dbName)
            Log.d(TAG, "Initializing DB from file: ${dbFile.name}, size: ${if (dbFile.exists()) dbFile.length() else 0} bytes")

            val instance = Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                dbName
            )
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_1_3,
                    MIGRATION_3_4,
                    MIGRATION_1_4,
                    MIGRATION_2_4,
                    MIGRATION_4_5,
                    MIGRATION_3_5,
                    MIGRATION_2_5,
                    MIGRATION_1_5
                )
                .fallbackToDestructiveMigrationOnDowngrade(true)
                .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                .build()

            dbInstance = instance
            activeDbName = dbName
            return instance
        }

        fun clearDatabaseInstance() {
            synchronized(this) {
                try {
                    dbInstance?.let {
                        if (it.isOpen) {
                            it.close()
                            Log.d(TAG, "Room DB closed safely")
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error closing DB instance: ${e.message}")
                } finally {
                    dbInstance = null
                    activeDbName = null
                    Log.d(TAG, "Database instance cleared")
                }
            }
        }

        fun isDatabaseOpen(): Boolean = dbInstance?.isOpen ?: false

        /**
         * Deletes ONLY the specified account's tagged local database file and sync timestamp,
         * leaving any other signed-in account's local database untouched.
         */
        suspend fun deleteDatabaseForEmail(context: Context, email: String?) = withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            val targetName = databaseNameForEmail(email)
            if (activeDbName == targetName) {
                try {
                    dbInstance?.clearAllTables()
                } catch (e: Exception) {
                    Log.e(TAG, "Error clearing tables for $targetName: ${e.message}")
                }
                clearDatabaseInstance()
            }
            deleteDbFileSet(appContext.getDatabasePath(targetName))
            setLastSyncTimeMs(appContext, 0L, email)
            Log.d(TAG, "Deleted local DB for account key ${accountKeyForEmail(email)}")
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "App launched")

        // Automatically clear stale cache directory upon app update
        try {
            val prefs = getSharedPreferences("app_version_prefs", MODE_PRIVATE)
            val lastVersionCode = prefs.getInt("last_app_version_code", 0)
            val currentVersionCode = try {
                packageManager.getPackageInfo(packageName, 0).versionCode
            } catch (_: Exception) {
                35
            }

            if (lastVersionCode != 0 && lastVersionCode < currentVersionCode) {
                Log.d(TAG, "⚡ App updated ($lastVersionCode -> $currentVersionCode). Clearing stale cache...")
                clearDatabaseInstance()
                try {
                    cacheDir.deleteRecursively()
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to clear stale cacheDir on app update", e)
                }
            }
            prefs.edit().putInt("last_app_version_code", currentVersionCode).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error checking version upgrade in MyApp", e)
        }
    }
}
