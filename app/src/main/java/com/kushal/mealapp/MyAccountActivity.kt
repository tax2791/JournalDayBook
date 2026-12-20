@file:Suppress("DEPRECATION")

package com.kushal.mealapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.firebase.auth.FirebaseAuth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MyAccountActivity : ComponentActivity() {

    private val refreshKey = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val trigger by remember { refreshKey }
            MaterialTheme {
                MyAccountScreen(
                    refreshTrigger = trigger,
                    onBack = { finish() },
                    onRefresh = { refreshKey.intValue++ },
                    onOpenGoogleBackup = { openDeleteDialog ->
                        val intent = Intent(this, GoogleSignInActivity::class.java).apply {
                            if (openDeleteDialog) putExtra("open_delete_dialog", true)
                        }
                        startActivity(intent)
                    },
                    onOpenProBilling = {
                        startActivity(Intent(this, ProBillingActivity::class.java))
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshKey.intValue++
    }
}

private fun formatTimestamp(ms: Long?): String {
    if (ms == null || ms <= 0L) return "Never"
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(ms))
}

private fun formatBytes(bytes: Long): String = when {
    bytes <= 0L -> "0 B"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyAccountScreen(
    refreshTrigger: Int,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenGoogleBackup: (openDeleteDialog: Boolean) -> Unit,
    onOpenProBilling: () -> Unit
) {
    val context = LocalContext.current

    var isLoadingDrive by remember { mutableStateOf(false) }
    var driveBackupInfo by remember { mutableStateOf<DriveBackupManager.DriveBackupInfo?>(null) }
    var driveStatusMessage by remember { mutableStateOf("Checking...") }
    var expenseMonthsCount by remember { mutableIntStateOf(0) }

    val googleAccount = remember(refreshTrigger) { GoogleSignIn.getLastSignedInAccount(context) }
    val firebaseUser = remember(refreshTrigger) { FirebaseAuth.getInstance().currentUser }
    val isGoogleConnected = googleAccount != null || firebaseUser != null

    val sessionPrefs = remember(refreshTrigger) {
        context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
    }
    val mealPrefs = remember(refreshTrigger) {
        context.getSharedPreferences("meal_prefs", Context.MODE_PRIVATE)
    }

    val isProUser = sessionPrefs.getBoolean("isProVersion", false)
    val onlineToken = sessionPrefs.getString("sessionId", null) ?: sessionPrefs.getString("sessionId1", null)
    val isOnlineLoggedIn = !onlineToken.isNullOrEmpty()
    val onlineUsername = sessionPrefs.getString("username", null)?.takeIf { it.isNotBlank() }

    val displayEmail = googleAccount?.email?.takeIf { it.isNotBlank() }
        ?: firebaseUser?.email?.takeIf { it.isNotBlank() }
    val displayName = googleAccount?.displayName?.takeIf { it.isNotBlank() }
        ?: firebaseUser?.displayName?.takeIf { it.isNotBlank() }
        ?: displayEmail
        ?: onlineUsername
        ?: "Guest User"

    val accessStatus = remember(refreshTrigger) { AppAccessManager.getAccessStatus(context) }
    val trialStartMs = remember(refreshTrigger) { AppAccessManager.getTrialStartMs(context) }
    val remainingTrialDays = remember(refreshTrigger) { AppAccessManager.getRemainingTrialDays(context) }

    val autoSyncEnabled = remember(refreshTrigger) { DriveBackupManager.isAutoSyncEnabled(context) }
    val lastSyncTimeMs = mealPrefs.getLong("last_drive_sync_time", 0L)
        .takeIf { it > 0L } ?: mealPrefs.getLong("last_synced_time", 0L)

    val dbFile = remember(refreshTrigger) { context.getDatabasePath("app_database") }
    val dbExists = dbFile.exists()
    val dbSizeBytes = if (dbExists) dbFile.length() else 0L

    LaunchedEffect(refreshTrigger, googleAccount) {
        expenseMonthsCount = DriveBackupManager.getExpenseMonthsCount(context)
        if (googleAccount == null) {
            driveBackupInfo = null
            driveStatusMessage = "Sign in with Google to check cloud backup"
            isLoadingDrive = false
        } else if (!DriveBackupManager.isNetworkAvailable(context)) {
            driveBackupInfo = null
            driveStatusMessage = "Offline — connect to internet to check Drive backup"
            isLoadingDrive = false
        } else {
            isLoadingDrive = true
            val info = DriveBackupManager.getDriveBackupInfo(googleAccount, context)
            driveBackupInfo = info
            driveStatusMessage = if (info != null) "Backup found in Google Drive" else "No backup uploaded yet"
            isLoadingDrive = false
        }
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
                            text = "My Account",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 19.sp,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "Sign-in & backup details",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF0F172A)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh details",
                            tint = Color(0xFF0284C7)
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Profile Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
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
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(Color.White.copy(alpha = 0.2f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(46.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = displayName,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!displayEmail.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = displayEmail,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            text = when (accessStatus) {
                                AppAccessStatus.SIGNED_IN -> "Google Signed In"
                                AppAccessStatus.TRIAL_ACTIVE -> "Trial: $remainingTrialDays d left"
                                AppAccessStatus.TRIAL_EXPIRED -> "Trial Expired"
                                AppAccessStatus.NOT_STARTED -> "Guest"
                            },
                            bgColor = Color.White.copy(alpha = 0.22f),
                            textColor = Color.White
                        )
                        StatusPill(
                            text = if (isProUser) "PRO Member" else "Free Plan",
                            bgColor = if (isProUser) Color(0xFFFFC107) else Color.White.copy(alpha = 0.16f),
                            textColor = if (isProUser) Color(0xFF4E342E) else Color.White
                        )
                    }
                }
            }

            // Sign-In Details Card
            AccountSectionCard(
                title = "Google & App Sign-In Details",
                icon = Icons.Default.AccountCircle,
                iconTint = Color(0xFF1565C0),
                iconBg = Color(0xFFE3F2FD)
            ) {
                AccountDetailRow("Google Account", if (googleAccount != null) "Connected" else "Not connected")
                AccountDetailRow("Name", googleAccount?.displayName ?: firebaseUser?.displayName ?: "—")
                AccountDetailRow("Email", displayEmail ?: "—")
                AccountDetailRow("Firebase Auth", if (firebaseUser != null) "Active" else "Not linked")
                if (firebaseUser != null) {
                    val uid = firebaseUser.uid
                    val shortUid = if (uid.length > 14) "${uid.take(8)}...${uid.takeLast(4)}" else uid
                    AccountDetailRow("Firebase UID", shortUid)
                }
                AccountDetailRow(
                    "App Access",
                    when (accessStatus) {
                        AppAccessStatus.SIGNED_IN -> "Full Access (Google Sign-In)"
                        AppAccessStatus.TRIAL_ACTIVE -> "30-Day Free Trial ($remainingTrialDays days left)"
                        AppAccessStatus.TRIAL_EXPIRED -> "30-Day Trial Ended"
                        AppAccessStatus.NOT_STARTED -> "Not Started"
                    }
                )
                if (trialStartMs > 0L && accessStatus != AppAccessStatus.SIGNED_IN) {
                    AccountDetailRow("Trial Started", formatTimestamp(trialStartMs))
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = Color(0xFFE2E8F0)
                )
                AccountDetailRow(
                    "Online Server Login",
                    if (isOnlineLoggedIn) "Logged in (${onlineUsername ?: "User"})" else "Not logged in"
                )
                AccountDetailRow(
                    "Subscription Plan",
                    if (isProUser) "Journal DayBook PRO" else "Free Plan"
                )
            }

            // Google Drive Backup Details Card
            AccountSectionCard(
                title = "Google Drive Backup Details",
                icon = Icons.Default.CloudUpload,
                iconTint = Color(0xFF0284C7),
                iconBg = Color(0xFFE0F2FE)
            ) {
                AccountDetailRow("Auto-Sync", if (autoSyncEnabled) "Enabled (ON)" else "Disabled (OFF)")
                AccountDetailRow("Last Synced (Device)", formatTimestamp(lastSyncTimeMs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Cloud Backup Status",
                        fontSize = 13.sp,
                        color = Color(0xFF64748B)
                    )
                    if (isLoadingDrive) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF0284C7)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Checking...",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF0284C7)
                            )
                        }
                    } else {
                        Text(
                            text = driveStatusMessage,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (driveBackupInfo != null) Color(0xFF0F766E) else Color(0xFF334155)
                        )
                    }
                }
                driveBackupInfo?.let { info ->
                    AccountDetailRow("Backup File", info.fileName)
                    AccountDetailRow("Cloud Backup Size", formatBytes(info.sizeBytes))
                    AccountDetailRow("Last Cloud Update", formatTimestamp(info.modifiedTimeMs))
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = Color(0xFFE2E8F0)
                )
                AccountDetailRow(
                    "Drive Backup Plan",
                    when {
                        isProUser -> "Unlimited (PRO Active)"
                        expenseMonthsCount >= 3 -> "PRO Required ($expenseMonthsCount mo recorded)"
                        else -> "Free Trial ($expenseMonthsCount/3 mo of My Expenses)"
                    }
                )
            }

            // Local Database Details Card
            AccountSectionCard(
                title = "Local Device Database",
                icon = Icons.Default.Storage,
                iconTint = Color(0xFF0F766E),
                iconBg = Color(0xFFCCFBF1)
            ) {
                AccountDetailRow("Database File", dbFile.name)
                AccountDetailRow("Status", if (dbExists) "Available on device" else "Not created yet")
                AccountDetailRow("Database Size", formatBytes(dbSizeBytes))
                AccountDetailRow("My Expenses Months", "$expenseMonthsCount month(s)")
            }

            // Action Buttons
            Button(
                onClick = { onOpenGoogleBackup(false) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
            ) {
                Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isGoogleConnected) "Manage Backup & Restore" else "Sign in with Google & Backup",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color.White
                )
            }

            if (!isProUser) {
                OutlinedButton(
                    onClick = onOpenProBilling,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, Color(0xFFF59E0B))
                ) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = null,
                        tint = Color(0xFFB45309)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Upgrade to Journal DayBook PRO",
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB45309)
                    )
                }
            }

            if (isGoogleConnected) {
                OutlinedButton(
                    onClick = { onOpenGoogleBackup(true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, Color(0xFFD32F2F))
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = null,
                        tint = Color(0xFFD32F2F)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Delete Google Account & Backup",
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD32F2F)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StatusPill(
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
private fun AccountSectionCard(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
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
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )
            }
            HorizontalDivider(color = Color(0xFFE2E8F0))
            content()
        }
    }
}

@Composable
private fun AccountDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = Color(0xFF64748B),
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF0F172A),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
