@file:Suppress("DEPRECATION")

package com.kushal.mealapp

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.api.client.googleapis.extensions.android.gms.auth.UserRecoverableAuthIOException
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


@Composable
fun GoogleSignInScreenContent(
    account: GoogleSignInAccount? = null,
    signIn: () -> Unit,
    signOut: () -> Unit,
    deleteAccount: ((deleteDriveBackup: Boolean, onDone: (Boolean, String?) -> Unit) -> Unit)? = null,
    authLauncher: ManagedActivityResultLauncher<Intent, ActivityResult>? = null,
    openDeleteDialogOnStart: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("meal_prefs", Context.MODE_PRIVATE) }

    var restoring by remember { mutableStateOf(false) }
    var isBackingUp by remember { mutableStateOf(false) }
    var isExportingLocal by remember { mutableStateOf(false) }
    var isImportingLocal by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var isDeletingAccount by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember(openDeleteDialogOnStart) {
        mutableStateOf(
            openDeleteDialogOnStart &&
                (account != null || GoogleSignIn.getLastSignedInAccount(context) != null || FirebaseAuth.getInstance().currentUser != null)
        )
    }
    var deleteDriveBackupChecked by remember { mutableStateOf(true) }
    var flashMessage by remember { mutableStateOf<Pair<Boolean, String>?>(null) } // Pair(isError, message)
    var autoSyncEnabled by remember { mutableStateOf(DriveBackupManager.isAutoSyncEnabled(context)) }
    var isProUser by remember { mutableStateOf(DriveBackupManager.isProUser(context)) }
    var expenseMonthsCount by remember { mutableStateOf(0) }
    var requiresProForBackup by remember { mutableStateOf(false) }

    val exportDbLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExportingLocal = true
                val ok = DriveBackupManager.exportDatabaseToUri(context, uri)
                isExportingLocal = false
                Toast.makeText(
                    context,
                    if (ok) "Database exported to mobile storage ✅" else "Failed to export database",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val importDbLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
        }
    }

    val activeAccount = account ?: GoogleSignIn.getLastSignedInAccount(context)
    val firebaseUser = remember(activeAccount) { FirebaseAuth.getInstance().currentUser }
    val userEmail = activeAccount?.email?.takeIf { it.isNotBlank() }
        ?: firebaseUser?.email?.takeIf { it.isNotBlank() }
    val userName = activeAccount?.displayName?.takeIf { it.isNotBlank() }
        ?: firebaseUser?.displayName?.takeIf { it.isNotBlank() }
        ?: userEmail
        ?: "Guest"

    LaunchedEffect(activeAccount) {
        isProUser = DriveBackupManager.isProUser(context)
        expenseMonthsCount = DriveBackupManager.getExpenseMonthsCount(context)
        requiresProForBackup = !isProUser && expenseMonthsCount >= 3
    }

    fun redirectToProSubscription() {
        Toast.makeText(
            context,
            "3+ months of My Expenses records reached. Upgrade to PRO for Drive Backup! 🚀",
            Toast.LENGTH_LONG
        ).show()
        context.startActivity(Intent(context, ProBillingActivity::class.java))
    }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaceColor)
            .systemBarsPadding()
            .padding(20.dp),
        color = surfaceColor
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            flashMessage?.let { (isError, message) ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth(0.95f)
                        .padding(bottom = 14.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isError) Color(0xFFFFEBEE) else Color(0xFFE8F5E9)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isError) Color(0xFFEF5350) else Color(0xFF66BB6A)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isError) "⚠️ $message" else "✅ $message",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isError) Color(0xFFC62828) else Color(0xFF2E7D32),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { flashMessage = null }) {
                            Text(
                                "OK",
                                fontWeight = FontWeight.Bold,
                                color = if (isError) Color(0xFFC62828) else Color(0xFF2E7D32)
                            )
                        }
                    }
                }
            }

            // Header Card
            Card(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .padding(bottom = 24.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = primary.copy(alpha = 0.1f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = if (activeAccount != null) Icons.Default.AccountCircle else Icons.Default.Person,
                        contentDescription = "User Icon",
                        tint = primary,
                        modifier = Modifier.size(60.dp)
                    )
                    Text(
                        text = "Welcome, $userName!",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = primary
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = userEmail,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (activeAccount != null) "Your Google account is connected" else "Please sign in to sync your data",
                        fontSize = 14.sp,
                        color = Color.Gray
                    )
                }
            }

            Crossfade(targetState = activeAccount != null) { isSignedIn ->
                if (!isSignedIn) {
                    // SIGN IN BUTTON
                    Button(
                        onClick = signIn,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = primary)
                    ) {
                        Icon(Icons.Default.Login, contentDescription = null, tint = onPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign in with Google", color = onPrimary)
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        // --- Auto-Sync Toggle ---
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto-Sync to Drive",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (autoSyncEnabled) "Automatic sync on saving entries is ON" else "Auto-sync is turned OFF",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = autoSyncEnabled && !requiresProForBackup,
                                    onCheckedChange = { enabled ->
                                        if (enabled) {
                                            scope.launch {
                                                val needsPro = DriveBackupManager.requiresProForExpensesBackup(context)
                                                requiresProForBackup = needsPro
                                                if (needsPro) {
                                                    autoSyncEnabled = false
                                                    DriveBackupManager.setAutoSyncEnabled(context, false)
                                                    redirectToProSubscription()
                                                } else {
                                                    autoSyncEnabled = true
                                                    DriveBackupManager.setAutoSyncEnabled(context, true)
                                                    Toast.makeText(context, "Auto-Sync Enabled ⚡", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        } else {
                                            autoSyncEnabled = false
                                            DriveBackupManager.setAutoSyncEnabled(context, false)
                                            Toast.makeText(context, "Auto-Sync Disabled ⏸️", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                            }
                        }

                        if (requiresProForBackup) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1))
                            ) {
                                Text(
                                    text = "🌟 Trial Ended (3+ months of My Expenses). Upgrade to PRO to continue Drive Backup.",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFE65100),
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else if (!isProUser) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD))
                            ) {
                                Text(
                                    text = "🆓 Trial Active ($expenseMonthsCount/3 months of My Expenses) — Free Drive Backup up to 3 months.",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF1565C0),
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        // --- Sign Out ---
                        OutlinedButton(
                            onClick = {
                                prefs.edit {
                                    putLong("last_synced_time", 0L)
                                    putLong("last_drive_sync_time", 0L)
                                }
                                signOut()
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Red)
                        ) {
                            Icon(Icons.Default.Logout, contentDescription = null, tint = Color.Red)
                            Spacer(Modifier.width(8.dp))
                            Text("Sign Out", color = Color.Red)
                        }

                        // --- Manual Backup ---
                        Button(
                            onClick = {
                                scope.launch {
                                    val needsPro = DriveBackupManager.requiresProForExpensesBackup(context)
                                    requiresProForBackup = needsPro
                                    if (needsPro) {
                                        redirectToProSubscription()
                                        return@launch
                                    }
                                    isBackingUp = true
                                    try {
                                        DriveBackupManager.uploadDatabaseToDrive(activeAccount!!, context)
                                        val current = System.currentTimeMillis()
                                        prefs.edit {
                                            putLong("last_synced_time", current)
                                            putLong("last_drive_sync_time", current)
                                        }
                                        Toast.makeText(context, "Backup successful ✅", Toast.LENGTH_SHORT).show()
                                    } catch (e: UserRecoverableAuthIOException) {
                                        Log.e("DriveBackup", "Auth required for Backup", e)
                                        authLauncher?.launch(e.intent)
                                    } catch (e: Exception) {
                                        Log.e("DriveBackup", "Backup failed", e)
                                        Toast.makeText(context, "Backup failed: ${e.message}", Toast.LENGTH_SHORT).show()
                                    } finally {
                                        isBackingUp = false
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (requiresProForBackup) Color(0xFFFF8F00) else Color(0xFF4CAF50)
                            ),
                            enabled = !isBackingUp
                        ) {
                            if (isBackingUp) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Backing Up...")
                            } else {
                                Icon(Icons.Default.CloudUpload, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    when {
                                        requiresProForBackup -> "Upgrade to PRO for Backup"
                                        !isProUser -> "Backup to Drive (Trial)"
                                        else -> "Backup to Drive"
                                    }
                                )
                            }
                        }

                        // --- Manual Restore ---
                        Button(
                            onClick = {
                                scope.launch {
                                    restoring = true
                                    try {
                                        val restored = DriveBackupManager.restoreDatabaseFromDrive(activeAccount!!, context)
                                        if (restored) {
                                            Toast.makeText(context, "Restore completed 🔄 Restarting...", Toast.LENGTH_SHORT).show()
                                            val intent = Intent(context, HomeActivity::class.java).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                            }
                                            context.startActivity(intent)
                                        } else {
                                            Toast.makeText(context, "Restore failed or backup not found", Toast.LENGTH_SHORT).show()
                                        }
                                    } catch (e: UserRecoverableAuthIOException) {
                                        Log.e("DriveBackup", "Auth required for Restore", e)
                                        authLauncher?.launch(e.intent)
                                    } catch (e: Exception) {
                                        Log.e("DriveBackup", "Restore failed", e)
                                        Toast.makeText(context, "Restore failed: ${e.message}", Toast.LENGTH_SHORT).show()
                                    } finally {
                                        restoring = false
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF03A9F4)),
                            enabled = !restoring
                        ) {
                            if (restoring) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Restoring...")
                            } else {
                                Icon(Icons.Default.CloudDownload, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Restore from Drive")
                            }
                        }

                        // --- Delete Account & Google Drive Backup ---
                        if (deleteAccount != null) {
                            OutlinedButton(
                                onClick = { showDeleteAccountDialog = true },
                                enabled = !isDeletingAccount && !isBackingUp && !restoring,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color(0xFFD32F2F)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F))
                            ) {
                                if (isDeletingAccount) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = Color(0xFFD32F2F)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Deleting Account & Backup...", color = Color(0xFFD32F2F))
                                } else {
                                    Icon(
                                        Icons.Default.DeleteForever,
                                        contentDescription = null,
                                        tint = Color(0xFFD32F2F)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Delete Account & Drive Backup",
                                        color = Color(0xFFD32F2F),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // --- Offline Mobile Database Export / Import (Works without Google Sign-In) ---
            Card(
                modifier = Modifier.fillMaxWidth(0.95f),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                border = BorderStroke(1.dp, Color(0xFFCBD5E1))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "📱 Offline Mobile Backup",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Export or import your full offline database directly on your phone without Google Sign-In.",
                        fontSize = 12.sp,
                        color = Color(0xFF64748B)
                    )
                    HorizontalDivider(color = Color(0xFFE2E8F0))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                exportDbLauncher.launch("JournalDayBook_Backup_$stamp.db")
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                            enabled = !isExportingLocal && !isImportingLocal
                        ) {
                            if (isExportingLocal) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Export DB", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        OutlinedButton(
                            onClick = { importDbLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF1565C0)),
                            enabled = !isExportingLocal && !isImportingLocal
                        ) {
                            if (isImportingLocal) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF1565C0)
                                )
                            } else {
                                Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Import DB", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    pendingImportUri?.let { uriToImport ->
        AlertDialog(
            onDismissRequest = { if (!isImportingLocal) pendingImportUri = null },
            title = {
                Text("Import Offline Database?", fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
            },
            text = {
                Text(
                    "Importing a backup file will replace your current local database and restart the app. Make sure the selected file is a valid Journal DayBook .db backup.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingImportUri = null
                        scope.launch {
                            isImportingLocal = true
                            val ok = DriveBackupManager.importDatabaseFromUri(context, uriToImport)
                            isImportingLocal = false
                            if (ok) {
                                Toast.makeText(context, "Database imported ✅ Restarting...", Toast.LENGTH_SHORT).show()
                                val intent = Intent(context, HomeActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                }
                                context.startActivity(intent)
                            } else {
                                Toast.makeText(context, "Invalid or corrupted database file", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
                ) {
                    Text("Import & Restore", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportUri = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteAccountDialog && deleteAccount != null) {
        val flashTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "deleteFlash")
        val flashColor by flashTransition.animateColor(
            initialValue = Color(0xFFFFEBEE),
            targetValue = Color(0xFFFFCDD2),
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(650),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
            ),
            label = "deleteFlashColor"
        )

        AlertDialog(
            onDismissRequest = { if (!isDeletingAccount) showDeleteAccountDialog = false },
            title = {
                Text(
                    "Delete Google Account?",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFD32F2F)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = flashColor),
                        border = BorderStroke(1.dp, Color(0xFFD32F2F))
                    ) {
                        Text(
                            text = if (deleteDriveBackupChecked) {
                                "⚠️ WARNING: Your Google sign-in account AND your Google Drive database backup will be permanently deleted!"
                            } else {
                                "⚠️ WARNING: Your Google sign-in account will be permanently deleted. Your Google Drive database backup will be kept."
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB71C1C),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text(
                        "This permanently deletes your Firebase sign-in account and revokes Google access for this app. Tip: export an offline .db backup first if needed.",
                        fontSize = 13.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { deleteDriveBackupChecked = !deleteDriveBackupChecked }
                    ) {
                        Checkbox(
                            checked = deleteDriveBackupChecked,
                            onCheckedChange = { deleteDriveBackupChecked = it }
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Also delete Google Drive database backup",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        isDeletingAccount = true
                        deleteAccount(deleteDriveBackupChecked) { success, msg ->
                            isDeletingAccount = false
                            if (success) {
                                val text = msg ?: if (deleteDriveBackupChecked) {
                                    "Google account & Drive database backup deleted successfully."
                                } else {
                                    "Google account deleted. Drive database backup was kept."
                                }
                                flashMessage = false to text
                                Toast.makeText(context, text, Toast.LENGTH_LONG).show()
                            } else {
                                val err = msg ?: "Failed to delete account"
                                flashMessage = true to err
                                Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                ) {
                    Text(
                        if (deleteDriveBackupChecked) "Delete Account & Backup" else "Delete Account",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
