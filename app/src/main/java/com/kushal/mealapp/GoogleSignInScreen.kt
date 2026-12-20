@file:Suppress("DEPRECATION")

package com.kushal.mealapp

import android.app.Activity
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
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

@OptIn(ExperimentalMaterial3Api::class)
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
    var hasUnlimitedBackup by remember { mutableStateOf(DriveBackupManager.hasUnlimitedBackup(context)) }
    var expenseMonthsCount by remember { mutableIntStateOf(0) }
    var requiresProForBackup by remember { mutableStateOf(false) }
    var lastSyncTimeMs by remember {
        mutableLongStateOf(
            prefs.getLong("last_drive_sync_time", 0L).takeIf { it > 0L }
                ?: prefs.getLong("last_synced_time", 0L)
        )
    }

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
        hasUnlimitedBackup = DriveBackupManager.hasUnlimitedBackup(context)
        val months = DriveBackupManager.getExpenseMonthsCount(context)
        expenseMonthsCount = months
        requiresProForBackup = !isProUser && !hasUnlimitedBackup && months >= 3
        lastSyncTimeMs = prefs.getLong("last_drive_sync_time", 0L).takeIf { it > 0L }
            ?: prefs.getLong("last_synced_time", 0L)

        // Refresh cloud flags so promo backup granted in Firestore activates immediately
        GoogleUserProfileStore.fetchProStatusFromCloud(context) { cloudPro ->
            val cloudPromo = DriveBackupManager.hasUnlimitedBackup(context)
            isProUser = cloudPro
            hasUnlimitedBackup = cloudPromo
            requiresProForBackup = !cloudPro && !cloudPromo && months >= 3
        }
    }

    fun redirectToProSubscription() {
        Toast.makeText(
            context,
            "3+ months of My Expenses records reached. Upgrade to PRO for Drive Backup! 🚀",
            Toast.LENGTH_LONG
        ).show()
        context.startActivity(Intent(context, ProBillingActivity::class.java))
    }

    fun formatLastSync(ms: Long): String {
        if (ms <= 0L) return "Not synced yet"
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(ms))
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF1F5F9))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        containerColor = Color(0xFFF1F5F9),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Backup & Account",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 19.sp,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "Google Drive sync, local backup & account",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { (context as? Activity)?.finish() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF0F172A)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Flash Result Banner
            flashMessage?.let { (isError, message) ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isError) Color(0xFFFFEBEE) else Color(0xFFE8F5E9)
                    ),
                    border = BorderStroke(1.dp, if (isError) Color(0xFFEF5350) else Color(0xFF66BB6A))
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

            // Hero Account Header Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFF0F2942), Color(0xFF1565C0), Color(0xFF0D9488))
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .background(Color.White.copy(alpha = 0.2f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (activeAccount != null) Icons.Default.AccountCircle else Icons.Default.Person,
                            contentDescription = "User Icon",
                            tint = Color.White,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (activeAccount != null) userName else "Connect Google Account",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = userEmail,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Sign in to sync your database & PRO account",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BackupStatusBadge(
                            text = if (activeAccount != null) "Connected" else "Offline Mode",
                            bgColor = Color.White.copy(alpha = 0.2f),
                            textColor = Color.White
                        )
                        if (activeAccount != null) {
                            BackupStatusBadge(
                                text = when {
                                    isProUser -> "PRO Active"
                                    hasUnlimitedBackup -> "Promo Backup"
                                    requiresProForBackup -> "PRO Required"
                                    else -> "Trial $expenseMonthsCount/3 mo"
                                },
                                bgColor = when {
                                    isProUser -> Color(0xFFFFC107)
                                    hasUnlimitedBackup -> Color(0xFF0D9488)
                                    requiresProForBackup -> Color(0xFFFF9800)
                                    else -> Color.White.copy(alpha = 0.2f)
                                },
                                textColor = if (isProUser) Color(0xFF4E342E) else Color.White
                            )
                        }
                    }
                }
            }

            Crossfade(targetState = activeAccount != null, label = "authState") { isSignedIn ->
                if (!isSignedIn) {
                    // Signed Out Card
                    BackupSectionCard(
                        title = "Cloud Sync & Account",
                        subtitle = "Securely back up your records and keep PRO linked to your email.",
                        icon = Icons.Default.CloudUpload,
                        iconTint = Color(0xFF1565C0),
                        iconBg = Color(0xFFE3F2FD)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SignInBenefitItem("Automatic Google Drive app backup & restore")
                            SignInBenefitItem("Cross-device PRO membership linked to your email")
                            SignInBenefitItem("Full control to sign out or delete your account anytime")
                        }
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = signIn,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F4C81)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Sign in with Google",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = Color.White
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // 1. Google Drive Cloud Backup Card
                        BackupSectionCard(
                            title = "Google Drive Backup",
                            subtitle = "Last synced: ${formatLastSync(lastSyncTimeMs)}",
                            icon = Icons.Default.CloudUpload,
                            iconTint = Color(0xFF0284C7),
                            iconBg = Color(0xFFE0F2FE)
                        ) {
                            // Auto-Sync Row
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Auto-Sync to Drive",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Color(0xFF0F172A)
                                        )
                                        Text(
                                            text = if (autoSyncEnabled && !requiresProForBackup) {
                                                "Automatic backup on saving entries is ON"
                                            } else {
                                                "Auto-sync is turned OFF"
                                            },
                                            fontSize = 11.sp,
                                            color = Color(0xFF64748B)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Switch(
                                        checked = autoSyncEnabled && !requiresProForBackup,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = Color(0xFF0D9488)
                                        ),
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

                            // Trial / Promo / PRO status notice
                            if (requiresProForBackup) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { redirectToProSubscription() },
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFFFF8E1),
                                    border = BorderStroke(1.dp, Color(0xFFFFB74D))
                                ) {
                                    Text(
                                        text = "🌟 Trial Ended (3+ months of My Expenses). Upgrade to PRO to continue Drive Backup.",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFE65100),
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else if (!isProUser && hasUnlimitedBackup) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFCCFBF1),
                                    border = BorderStroke(1.dp, Color(0xFF5EEAD4))
                                ) {
                                    Text(
                                        text = "🎁 Promotional Access: Unlimited Drive Backup is active (ad-supported).",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF0F766E),
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else if (!isProUser) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFE3F2FD),
                                    border = BorderStroke(1.dp, Color(0xFF90CAF9))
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

                            // Manual Backup & Restore Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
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
                                                lastSyncTimeMs = current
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
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (requiresProForBackup) Color(0xFFE65100) else Color(0xFF16A34A)
                                    ),
                                    enabled = !isBackingUp && !restoring
                                ) {
                                    if (isBackingUp) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Backing Up...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    } else {
                                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = when {
                                                requiresProForBackup -> "Upgrade PRO"
                                                !isProUser && !hasUnlimitedBackup -> "Backup (Trial)"
                                                else -> "Backup Now"
                                            },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                OutlinedButton(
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
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.2.dp, Color(0xFF0284C7)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF0284C7)),
                                    enabled = !restoring && !isBackingUp
                                ) {
                                    if (restoring) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = Color(0xFF0284C7)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Restoring...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    } else {
                                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Restore", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // 2. Account & Security (Sign Out / Delete Account) Card
                        BackupSectionCard(
                            title = "Account & Security",
                            subtitle = "Manage your Google sign-in session or permanently delete your account.",
                            icon = Icons.Default.Security,
                            iconTint = Color(0xFFD32F2F),
                            iconBg = Color(0xFFFFEBEE),
                            borderColor = Color(0xFFFECACA)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    lastSyncTimeMs = 0L
                                    prefs.edit {
                                        putLong("last_synced_time", 0L)
                                        putLong("last_drive_sync_time", 0L)
                                    }
                                    signOut()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF334155))
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Sign Out from Google", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            }

                            if (deleteAccount != null) {
                                Button(
                                    onClick = { showDeleteAccountDialog = true },
                                    enabled = !isDeletingAccount && !isBackingUp && !restoring,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFFFEBEE),
                                        contentColor = Color(0xFFC62828)
                                    ),
                                    border = BorderStroke(1.dp, Color(0xFFEF9A9A)),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                                ) {
                                    if (isDeletingAccount) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = Color(0xFFD32F2F)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "Deleting Account & Backup...",
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFC62828)
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.DeleteForever,
                                            contentDescription = null,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "Delete Account & Drive Backup",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Offline Mobile Database Export / Import (Always Available)
            BackupSectionCard(
                title = "Offline Mobile Backup",
                subtitle = "Export or import your database directly on your phone without Google Sign-In.",
                icon = Icons.Default.Storage,
                iconTint = Color(0xFF0F766E),
                iconBg = Color(0xFFCCFBF1)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            exportDbLauncher.launch("JournalDayBook_Backup_$stamp.db")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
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
                            Spacer(Modifier.width(6.dp))
                            Text("Export DB", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = { importDbLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, Color(0xFF1565C0)),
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
                            Spacer(Modifier.width(6.dp))
                            Text("Import DB", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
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
                    fontSize = 13.sp,
                    color = Color(0xFF475569)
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
                    shape = RoundedCornerShape(10.dp),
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
        val flashTransition = rememberInfiniteTransition(label = "deleteFlash")
        val flashColor by flashTransition.animateColor(
            initialValue = Color(0xFFFFEBEE),
            targetValue = Color(0xFFFFCDD2),
            animationSpec = infiniteRepeatable(
                animation = tween(650),
                repeatMode = RepeatMode.Reverse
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
                        fontSize = 13.sp,
                        color = Color(0xFF475569)
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { deleteDriveBackupChecked = !deleteDriveBackupChecked },
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Checkbox(
                                checked = deleteDriveBackupChecked,
                                onCheckedChange = { deleteDriveBackupChecked = it },
                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFFD32F2F))
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Also delete Google Drive database backup",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF0F172A)
                            )
                        }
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
                    shape = RoundedCornerShape(10.dp),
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

@Composable
private fun BackupStatusBadge(
    text: String,
    bgColor: Color,
    textColor: Color
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bgColor
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun SignInBenefitItem(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = Color(0xFF0D9488),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            fontSize = 13.sp,
            color = Color(0xFF334155),
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun BackupSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    borderColor: Color = Color(0xFFE2E8F0),
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(iconBg, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }
            HorizontalDivider(color = Color(0xFFE2E8F0))
            content()
        }
    }
}
