@file:Suppress("DEPRECATION")

package com.kushal.mealapp

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.googleapis.extensions.android.gms.auth.UserRecoverableAuthIOException
import com.google.api.client.http.ByteArrayContent
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import database.MyApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import com.google.api.services.drive.model.File as DriveFile

object DriveBackupManager {

    private const val BACKUP_FILE_NAME = "MealAppBackup.db"
    private const val MIME_TYPE = "application/x-sqlite3"
    private const val TAG = "DriveBackupManager"
    private const val MIN_VALID_DB_SIZE = 8192L

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private fun getDriveService(account: GoogleSignInAccount, context: Context): Drive {
        val resolvedAccount = account.account
            ?: account.email?.takeIf { it.isNotBlank() }?.let { android.accounts.Account(it, "com.google") }
        val credential = GoogleAccountCredential.usingOAuth2(context, listOf(DriveScopes.DRIVE_APPDATA))
            .apply { selectedAccount = resolvedAccount }

        return Drive.Builder(NetHttpTransport(), GsonFactory.getDefaultInstance(), credential)
            .setApplicationName("MealApp")
            .build()
    }

    private const val PREF_AUTO_SYNC_ENABLED = "auto_sync_enabled"

    fun isAutoSyncEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences("meal_prefs", Context.MODE_PRIVATE)
        return prefs.getBoolean(PREF_AUTO_SYNC_ENABLED, true)
    }

    fun setAutoSyncEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences("meal_prefs", Context.MODE_PRIVATE)
        prefs.edit().putBoolean(PREF_AUTO_SYNC_ENABLED, enabled).apply()
    }

    /** 🌐 Network Availability Check */
    fun isNetworkAvailable(context: Context): Boolean {
        return try {
            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = connectivityManager?.activeNetwork ?: return false
            val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (e: Exception) {
            false
        }
    }

    fun isProUser(context: Context): Boolean {
        val prefs = context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
        return prefs.getBoolean("isProVersion", false)
    }

    /** Promotional flag granted by admin in Firestore (`users/{uid}.unlimitedBackup = true`); ads stay visible. */
    fun hasUnlimitedBackup(context: Context): Boolean {
        val prefs = context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
        return prefs.getBoolean("unlimitedBackup", false)
    }

    /** Returns the number of distinct calendar months with My Expenses (meal1) records. */
    suspend fun getExpenseMonthsCount(context: Context): Int = withContext(Dispatchers.IO) {
        try {
            val dates = MyApp.getDatabase(context).mealDao().getAllMeal1Dates()
            if (dates.isEmpty()) return@withContext 0
            val cal = java.util.Calendar.getInstance()
            dates.asSequence().map { date ->
                cal.time = date
                cal.get(java.util.Calendar.YEAR) * 12 + cal.get(java.util.Calendar.MONTH)
            }.distinct().count()
        } catch (e: Exception) {
            Log.e(TAG, "Error checking expense months", e)
            0
        }
    }

    /** Checks whether My Expenses (meal1) records span at least 3 distinct months. */
    suspend fun hasReachedThreeMonthsOfExpenses(context: Context): Boolean {
        return getExpenseMonthsCount(context) >= 3
    }

    suspend fun requiresProForExpensesBackup(context: Context): Boolean {
        if (isProUser(context) || hasUnlimitedBackup(context)) return false
        return hasReachedThreeMonthsOfExpenses(context)
    }

    /** ⚡ Automatic Background Sync
     * Checks if Auto-Sync is enabled in settings, internet is connected, and a Google account is signed in.
     * If enabled, uploads/syncs the database in the background without interrupting the user.
     */
    fun syncAutomatically(context: Context) {
        if (!isAutoSyncEnabled(context)) {
            Log.d(TAG, "⚡ Auto-sync skipped: Disabled by user setting")
            return
        }

        if (!isNetworkAvailable(context)) {
            Log.d(TAG, "⚡ Auto-sync skipped: No active internet connection")
            return
        }

        val account = GoogleSignIn.getLastSignedInAccount(context)
        if (account == null) {
            Log.d(TAG, "⚡ Auto-sync skipped: No Google account signed in")
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            if (requiresProForExpensesBackup(context)) {
                Log.d(TAG, "⚡ Auto-sync skipped: 3+ months of My Expenses data requires PRO subscription")
                return@launch
            }
            _isSyncing.value = true
            try {
                uploadDatabaseToDriveInternal(account, context)
                Log.d(TAG, "⚡ Auto-sync: Database backup synced to Google Drive successfully")
            } catch (e: Exception) {
                Log.e(TAG, "⚡ Auto-sync failed", e)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    /** 👆 Manual Upload: Upload local database to Drive */
    suspend fun uploadDatabaseToDrive(account: GoogleSignInAccount, context: Context) = withContext(Dispatchers.IO) {
        _isSyncing.value = true
        try {
            uploadDatabaseToDriveInternal(account, context)
        } finally {
            _isSyncing.value = false
        }
    }

    private fun uploadDatabaseToDriveInternal(account: GoogleSignInAccount, context: Context) {
        try {
            val activeEmail = MyApp.getActiveEmail(context)
            val accountEmail = MyApp.normalizeEmail(account.email)
            if (accountEmail == null || (activeEmail != null && accountEmail != activeEmail)) {
                Log.w(TAG, "Upload skipped: account email does not match active signed-in email")
                return
            }

            val dbFile = MyApp.getDatabaseFileForEmail(context, accountEmail)
            if (!dbFile.exists() || dbFile.length() < MIN_VALID_DB_SIZE) {
                Log.e(TAG, "Invalid local DB for active account, upload skipped")
                return
            }

            val driveService = getDriveService(account, context)
            findExistingBackup(driveService)?.let {
                driveService.files().delete(it).execute()
                Log.d(TAG, "Old backup deleted")
            }

            val metadata = DriveFile().apply {
                name = BACKUP_FILE_NAME
                parents = listOf("appDataFolder")
            }

            val content = ByteArrayContent(MIME_TYPE, dbFile.readBytes())
            val uploaded = driveService.files().create(metadata, content).setFields("id,modifiedTime").execute()
            val syncedMs = uploaded.modifiedTime?.value ?: System.currentTimeMillis()
            MyApp.setLastSyncTimeMs(context, syncedMs, accountEmail)
            Log.d(TAG, "Database uploaded successfully (${dbFile.length()} bytes)")
        } catch (e: UserRecoverableAuthIOException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Upload failed", e)
        }
    }

    private fun isValidSqliteFile(file: File): Boolean {
        if (!file.exists() || file.length() < MIN_VALID_DB_SIZE) return false
        return try {
            val header = ByteArray(16)
            file.inputStream().use { input ->
                if (input.read(header) < 16) return false
            }
            String(header, Charsets.US_ASCII) == "SQLite format 3\u0000"
        } catch (_: Exception) {
            false
        }
    }

    private fun replaceLocalDatabaseFromTemp(
        context: Context,
        tempFile: File,
        targetEmail: String? = MyApp.getActiveEmail(context)
    ): Boolean {
        if (!isValidSqliteFile(tempFile)) {
            tempFile.delete()
            return false
        }
        val dbFile = MyApp.getDatabaseFileForEmail(context, targetEmail)
        MyApp.clearDatabaseInstance()
        listOf(
            dbFile,
            File(dbFile.parent, "${dbFile.name}-shm"),
            File(dbFile.parent, "${dbFile.name}-wal"),
            File(dbFile.parent, "${dbFile.name}-journal")
        ).forEach { if (it.exists()) it.delete() }

        tempFile.copyTo(dbFile, overwrite = true)
        tempFile.delete()
        return true
    }

    /** 📤 Offline Export: Export active account's local Room database to a user-selected mobile file URI */
    suspend fun exportDatabaseToUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            // Ensure active DB file is initialized before copying
            MyApp.getDatabase(context).openHelper.readableDatabase
            val dbFile = MyApp.getActiveDatabaseFile(context)
            if (!dbFile.exists() || dbFile.length() < MIN_VALID_DB_SIZE) {
                Log.e(TAG, "Local database missing or invalid for export")
                return@withContext false
            }
            context.contentResolver.openOutputStream(uri)?.use { out ->
                dbFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: return@withContext false
            Log.d(TAG, "Offline database exported (${dbFile.length()} bytes)")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Offline export failed", e)
            false
        }
    }

    /** 📥 Offline Import: Import and validate a Room database from a mobile file URI */
    suspend fun importDatabaseFromUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "temp_local_restore.db")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { out ->
                    input.copyTo(out)
                }
            } ?: return@withContext false

            val replaced = replaceLocalDatabaseFromTemp(context, tempFile)
            if (replaced) {
                Log.d(TAG, "Offline database imported successfully")
            }
            replaced
        } catch (e: Exception) {
            Log.e(TAG, "Offline import failed", e)
            if (tempFile.exists()) tempFile.delete()
            false
        }
    }

    /** 👆 Manual Restore: Restore database from Drive */
    suspend fun restoreDatabaseFromDrive(account: GoogleSignInAccount, context: Context): Boolean = withContext(Dispatchers.IO) {
        _isSyncing.value = true
        try {
            val driveService = getDriveService(account, context)
            val fileId = findExistingBackup(driveService) ?: return@withContext false

            val tempFile = File(context.cacheDir, "temp_restore.db")
            driveService.files().get(fileId).executeMediaAndDownloadTo(FileOutputStream(tempFile))

            val replaced = replaceLocalDatabaseFromTemp(context, tempFile, targetEmail = account.email)
            if (replaced) {
                MyApp.setLastSyncTimeMs(context, System.currentTimeMillis(), account.email)
                Log.d(TAG, "Database restored successfully for account")
            }
            return@withContext replaced
        } catch (e: UserRecoverableAuthIOException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Restore failed", e)
            return@withContext false
        } finally {
            _isSyncing.value = false
        }
    }

    sealed class AutoRestoreResult {
        data object Restored : AutoRestoreResult()
        data object NoBackupFound : AutoRestoreResult()
        data object SkippedLocalDataExists : AutoRestoreResult()
        data object OfflineOrError : AutoRestoreResult()
        data class PermissionRequired(val intent: Intent) : AutoRestoreResult()
    }

    /** Returns true only if every user-data table in the specified account's local Room database has 0 rows. */
    suspend fun isLocalDatabaseEmpty(
        context: Context,
        email: String? = MyApp.getActiveEmail(context)
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val dbFile = MyApp.getDatabaseFileForEmail(context, email)
            if (!dbFile.exists() || dbFile.length() < MIN_VALID_DB_SIZE) return@withContext true

            val db = MyApp.getDatabase(context).openHelper.readableDatabase
            val tables = listOf(
                "member",
                "meal1",
                "group_transaction",
                "loan_record",
                "loan_repayment",
                "smart_note",
                "meal",
                "deposit"
            )
            for (table in tables) {
                db.query("SELECT COUNT(*) FROM `$table`").use { cursor ->
                    if (cursor.moveToFirst() && cursor.getInt(0) > 0) {
                        return@withContext false
                    }
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error checking if local DB is empty", e)
            false // Fail-safe: never overwrite local data if emptiness cannot be verified
        }
    }

    /**
     * Automatically checks Google Drive on sign-in and restores the user's backup ONLY into
     * that matching email's tagged local database (and only when that account's local DB is empty).
     */
    suspend fun autoRestoreOnSignIn(
        account: GoogleSignInAccount,
        context: Context
    ): AutoRestoreResult = withContext(Dispatchers.IO) {
        val accountEmail = MyApp.normalizeEmail(account.email)
            ?: return@withContext AutoRestoreResult.OfflineOrError
        if (!isNetworkAvailable(context)) return@withContext AutoRestoreResult.OfflineOrError
        if (!isLocalDatabaseEmpty(context, accountEmail)) return@withContext AutoRestoreResult.SkippedLocalDataExists

        _isSyncing.value = true
        try {
            val driveService = getDriveService(account, context)
            val result = driveService.files().list()
                .setSpaces("appDataFolder")
                .setQ("name='$BACKUP_FILE_NAME'")
                .setFields("files(id,name,modifiedTime)")
                .execute()
            val file = result.files.firstOrNull() ?: return@withContext AutoRestoreResult.NoBackupFound
            val fileId = file.id ?: return@withContext AutoRestoreResult.NoBackupFound

            val tempFile = File(context.cacheDir, "temp_auto_restore.db")
            driveService.files().get(fileId).executeMediaAndDownloadTo(FileOutputStream(tempFile))

            val replaced = replaceLocalDatabaseFromTemp(context, tempFile, targetEmail = accountEmail)
            if (replaced) {
                val syncedMs = file.modifiedTime?.value ?: System.currentTimeMillis()
                MyApp.setLastSyncTimeMs(context, syncedMs, accountEmail)
                Log.d(TAG, "Auto-restored Drive backup on sign-in successfully")
                AutoRestoreResult.Restored
            } else {
                AutoRestoreResult.OfflineOrError
            }
        } catch (e: UserRecoverableAuthIOException) {
            Log.w(TAG, "Drive permission needed for auto-restore on sign-in", e)
            AutoRestoreResult.PermissionRequired(e.intent)
        } catch (e: Exception) {
            Log.e(TAG, "Auto-restore on sign-in failed", e)
            AutoRestoreResult.OfflineOrError
        } finally {
            _isSyncing.value = false
        }
    }

    /** Delete ALL existing backup copies from Google Drive appDataFolder (never swallows list errors). */
    suspend fun deleteDriveBackup(account: GoogleSignInAccount, context: Context): Boolean = withContext(Dispatchers.IO) {
        try {
            val driveService = getDriveService(account, context)
            var pageToken: String? = null
            var deletedCount = 0
            do {
                val result = driveService.files().list()
                    .setSpaces("appDataFolder")
                    .setQ("name='$BACKUP_FILE_NAME'")
                    .setPageSize(100)
                    .setFields("nextPageToken,files(id,name)")
                    .setPageToken(pageToken)
                    .execute()

                result.files.orEmpty().forEach { file ->
                    val fileId = file.id ?: return@forEach
                    driveService.files().delete(fileId).execute()
                    deletedCount += 1
                    Log.d(TAG, "Deleted Drive backup file ($deletedCount)")
                }
                pageToken = result.nextPageToken
            } while (!pageToken.isNullOrBlank())

            Log.d(TAG, "Drive backup cleanup complete ($deletedCount file(s) deleted)")
            true
        } catch (e: UserRecoverableAuthIOException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete Drive backup", e)
            false
        }
    }

    data class DriveBackupInfo(
        val fileName: String,
        val sizeBytes: Long,
        val modifiedTimeMs: Long?
    )

    /** Fetch metadata of the existing backup in Google Drive appDataFolder (or null if none found). */
    suspend fun getDriveBackupInfo(
        account: GoogleSignInAccount,
        context: Context
    ): DriveBackupInfo? = withContext(Dispatchers.IO) {
        try {
            val driveService = getDriveService(account, context)
            val result = driveService.files().list()
                .setSpaces("appDataFolder")
                .setQ("name='$BACKUP_FILE_NAME'")
                .setFields("files(id,name,size,modifiedTime)")
                .execute()
            val file = result.files.firstOrNull() ?: return@withContext null
            DriveBackupInfo(
                fileName = file.name ?: BACKUP_FILE_NAME,
                sizeBytes = file.getSize() ?: 0L,
                modifiedTimeMs = file.modifiedTime?.value
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching Drive backup metadata", e)
            null
        }
    }

    /** Find existing backup in appDataFolder */
    private fun findExistingBackup(driveService: Drive): String? {
        return try {
            val result = driveService.files().list()
                .setSpaces("appDataFolder")
                .setQ("name='$BACKUP_FILE_NAME'")
                .setFields("files(id,name,modifiedTime)")
                .execute()
            result.files.firstOrNull()?.id
        } catch (e: UserRecoverableAuthIOException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error finding backup", e)
            null
        }
    }
}

/** ⚡ Composable Overlay that displays a subtle top indicator when Auto Sync is in progress.
 * Runs smoothly in the background without blocking touch inputs or interrupting user workflow.
 */
@Composable
fun AutoSyncFlashOverlay() {
    val syncing by DriveBackupManager.isSyncing.collectAsState()

    if (syncing) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 24.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.95f),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "⚡ Syncing in background...",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}