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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.api.client.googleapis.extensions.android.gms.auth.UserRecoverableAuthIOException
import com.google.firebase.auth.FirebaseAuth
import database.findHostActivity
import database.rewardedAdUnitId
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BackupBgBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFFFDF2F8),
        Color(0xFFF5F3FF),
        Color(0xFFEFF6FF)
    )
)

private val BackupHeroGradientBrush = Brush.horizontalGradient(
    colors = listOf(
        Color(0xFF0F2942),
        Color(0xFF1D4ED8),
        Color(0xFF0D9488)
    )
)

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
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }
    var showBackupAdDialog by remember { mutableStateOf(false) }
    var backupRewardedAd by remember { mutableStateOf<RewardedAd?>(null) }
    var isLoadingBackupAd by remember { mutableStateOf(false) }
    var backupAdError by remember { mutableStateOf<String?>(null) }
    var pendingBackupAfterAd by remember { mutableStateOf(false) }
    var isLoadingDrive by remember { mutableStateOf(false) }
    var driveBackupInfo by remember { mutableStateOf<DriveBackupManager.DriveBackupInfo?>(null) }
    var driveStatusMessage by remember { mutableStateOf("Checking...") }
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
    val avatarInitial = remember(userName, activeAccount) {
        if (activeAccount != null) {
            userName.trim().firstOrNull()?.uppercaseChar()?.toString()
        } else null
    }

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

        // Load Google Drive backup metadata for the details panel below Auto-Sync
        if (activeAccount == null) {
            driveBackupInfo = null
            driveStatusMessage = "Sign in to check backup"
            isLoadingDrive = false
        } else if (!DriveBackupManager.isNetworkAvailable(context)) {
            driveBackupInfo = null
            driveStatusMessage = "Offline"
            isLoadingDrive = false
        } else {
            isLoadingDrive = true
            val info = DriveBackupManager.getDriveBackupInfo(activeAccount, context)
            driveBackupInfo = info
            driveStatusMessage = if (info != null) "Backup found" else "No backup yet"
            isLoadingDrive = false
        }
    }

    fun performDriveBackupNow(accountToUse: GoogleSignInAccount) {
        scope.launch {
            isBackingUp = true
            try {
                DriveBackupManager.uploadDatabaseToDrive(accountToUse, context)
                val current = System.currentTimeMillis()
                lastSyncTimeMs = current
                prefs.edit {
                    putLong("last_synced_time", current)
                    putLong("last_drive_sync_time", current)
                }
                val info = DriveBackupManager.getDriveBackupInfo(accountToUse, context)
                driveBackupInfo = info
                driveStatusMessage = if (info != null) "Backup found" else "Backup uploaded"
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
    }

    fun loadBackupRewardedAd() {
        if (isProUser || isLoadingBackupAd || backupRewardedAd != null) return
        isLoadingBackupAd = true
        backupAdError = null
        RewardedAd.load(
            context.applicationContext,
            rewardedAdUnitId(),
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    isLoadingBackupAd = false
                    backupAdError = null
                    backupRewardedAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    isLoadingBackupAd = false
                    backupRewardedAd = null
                    backupAdError = "Ad unavailable right now. Try again or upgrade to PRO."
                    Log.w("DriveBackupAd", "Failed to load rewarded ad: ${error.message}")
                }
            }
        )
    }

    fun openBackupAdPrompt() {
        backupAdError = null
        showBackupAdDialog = true
        loadBackupRewardedAd()
    }

    fun showAdAndBackup() {
        val ad = backupRewardedAd
        val hostActivity = context.findHostActivity()
        val acct = activeAccount
        if (ad == null) {
            loadBackupRewardedAd()
            Toast.makeText(context, "Ad is loading, please tap again shortly.", Toast.LENGTH_SHORT).show()
            return
        }
        if (hostActivity == null || acct == null) {
            Toast.makeText(context, "Unable to show ad right now.", Toast.LENGTH_SHORT).show()
            return
        }

        pendingBackupAfterAd = false
        showBackupAdDialog = false
        backupRewardedAd = null

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                if (pendingBackupAfterAd) {
                    pendingBackupAfterAd = false
                    performDriveBackupNow(acct)
                }
                loadBackupRewardedAd()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                pendingBackupAfterAd = false
                Toast.makeText(context, "Ad could not be shown. Please try again.", Toast.LENGTH_SHORT).show()
                loadBackupRewardedAd()
            }
        }
        ad.show(hostActivity) {
            pendingBackupAfterAd = true
        }
    }

    LaunchedEffect(requiresProForBackup, isProUser) {
        if (requiresProForBackup && !isProUser) {
            loadBackupRewardedAd()
        }
    }

    fun redirectToProSubscription() {
        context.startActivity(Intent(context, ProBillingActivity::class.java))
    }

    fun formatLastSync(ms: Long): String {
        if (ms <= 0L) return "Not synced yet"
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(ms))
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(BackupBgBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        containerColor = Color.Transparent,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { (context as? Activity)?.finish() },
                    shape = CircleShape,
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    shadowElevation = 1.dp,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF0F172A),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Backup to Drive",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = Color(0xFF0F172A),
                        lineHeight = 20.sp
                    )
                    Text(
                        text = "Cloud sync, local backup & account",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Compact Flash Result Banner
            flashMessage?.let { (isError, message) ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isError) Color(0xFFFFF1F2) else Color(0xFFECFDF5),
                    border = BorderStroke(1.dp, if (isError) Color(0xFFFCA5A5) else Color(0xFF6EE7B7))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isError) "⚠️ $message" else "✅ $message",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isError) Color(0xFFBE123C) else Color(0xFF047857),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { flashMessage = null },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text(
                                "OK",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isError) Color(0xFFBE123C) else Color(0xFF047857)
                            )
                        }
                    }
                }
            }

            // Compact Horizontal Hero Account Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BackupHeroGradientBrush)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.2f),
                        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.55f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (avatarInitial != null) {
                                Text(
                                    text = avatarInitial,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = "User Icon",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = if (activeAccount != null) userName else "Connect Google Account",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (!userEmail.isNullOrBlank()) {
                                userEmail
                            } else {
                                "Sync your database & PRO across devices"
                            },
                            fontSize = 11.5.sp,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 3.dp)
                        ) {
                            BackupStatusBadge(
                                text = if (activeAccount != null) "Connected" else "Offline Mode",
                                bgColor = Color.White.copy(alpha = 0.2f),
                                textColor = Color.White
                            )
                            if (activeAccount != null) {
                                BackupStatusBadge(
                                    text = when {
                                        isProUser -> "PRO"
                                        hasUnlimitedBackup -> "Promo Backup"
                                        requiresProForBackup -> "PRO Required"
                                        else -> "Trial $expenseMonthsCount/3 mo"
                                    },
                                    bgColor = when {
                                        isProUser -> Color(0xFFFBBF24)
                                        hasUnlimitedBackup -> Color(0xFF14B8A6)
                                        requiresProForBackup -> Color(0xFFF97316)
                                        else -> Color.White.copy(alpha = 0.16f)
                                    },
                                    textColor = if (isProUser) Color(0xFF451A03) else Color.White
                                )
                            }
                        }
                    }
                }
            }

            Crossfade(targetState = activeAccount != null, label = "authState") { isSignedIn ->
                if (!isSignedIn) {
                    // Signed Out Card
                    BackupSectionCard(
                        title = "Cloud Sync & Account",
                        subtitle = "Keep your records safely backed up in Google Drive.",
                        icon = Icons.Default.CloudUpload,
                        iconTint = Color(0xFF2563EB),
                        iconBg = Color(0xFFDBEAFE)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SignInBenefitItem("Automatic Google Drive backup & restore")
                            SignInBenefitItem("Cross-device PRO linked to your email")
                            SignInBenefitItem("Sign out or delete account anytime")
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = signIn,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                modifier = Modifier.height(38.dp),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Login,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Sign in with Google",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1. Google Drive Cloud Backup Card
                        BackupSectionCard(
                            title = "Google Drive Backup",
                            subtitle = "Last synced: ${formatLastSync(lastSyncTimeMs)}",
                            icon = Icons.Default.CloudUpload,
                            iconTint = Color(0xFF0284C7),
                            iconBg = Color(0xFFE0F2FE)
                        ) {
                            // Sleek Auto-Sync Row
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Auto-Sync to Drive",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            color = Color(0xFF0F172A)
                                        )
                                        Text(
                                            text = if (autoSyncEnabled && !requiresProForBackup) {
                                                "Backs up automatically on save"
                                            } else {
                                                "Manual backup only"
                                            },
                                            fontSize = 10.5.sp,
                                            color = Color(0xFF64748B)
                                        )
                                    }
                                    Switch(
                                        checked = autoSyncEnabled && !requiresProForBackup,
                                        modifier = Modifier.scale(0.85f),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = Color(0xFF0D9488),
                                            uncheckedThumbColor = Color.White,
                                            uncheckedTrackColor = Color(0xFFCBD5E1)
                                        ),
                                        onCheckedChange = { enabled ->
                                            if (enabled) {
                                                scope.launch {
                                                    val needsPro = DriveBackupManager.requiresProForExpensesBackup(context)
                                                    requiresProForBackup = needsPro
                                                    if (needsPro) {
                                                        autoSyncEnabled = false
                                                        DriveBackupManager.setAutoSyncEnabled(context, false)
                                                        openBackupAdPrompt()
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

                            // Google Drive Backup Details (moved from My Account)
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DriveDetailRow("Last Synced (Device)", formatLastSync(lastSyncTimeMs))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Cloud Status",
                                            fontSize = 11.5.sp,
                                            color = Color(0xFF64748B)
                                        )
                                        if (isLoadingDrive) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(11.dp),
                                                    strokeWidth = 1.8.dp,
                                                    color = Color(0xFF0284C7)
                                                )
                                                Spacer(Modifier.width(5.dp))
                                                Text(
                                                    text = "Checking...",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color(0xFF0284C7)
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = driveStatusMessage,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (driveBackupInfo != null) Color(0xFF0F766E) else Color(0xFF334155),
                                                textAlign = TextAlign.End
                                            )
                                        }
                                    }
                                    driveBackupInfo?.let { info ->
                                        val cloudTime = info.modifiedTimeMs
                                        DriveDetailRow(
                                            "Last Cloud Update",
                                            if (cloudTime != null && cloudTime > 0L) formatLastSync(cloudTime) else "—"
                                        )
                                    }
                                    HorizontalDivider(color = Color(0xFFE2E8F0))
                                    DriveDetailRow(
                                        "Backup Plan",
                                        when {
                                            isProUser -> "Unlimited (PRO)"
                                            hasUnlimitedBackup -> "Unlimited (Promo · Ad-Supported)"
                                            expenseMonthsCount >= 3 -> "Ad per backup / PRO ($expenseMonthsCount mo)"
                                            else -> "Free Trial ($expenseMonthsCount/3 mo)"
                                        }
                                    )
                                }
                            }

                            // Compact Trial / Promo / PRO Status Chip
                            if (requiresProForBackup) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { openBackupAdPrompt() },
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFFFFBEB),
                                    border = BorderStroke(1.dp, Color(0xFFFCD34D))
                                ) {
                                    Text(
                                        text = "🌟 Trial ended (3+ mo). Watch a short ad to backup now, or upgrade to PRO for auto-sync.",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFB45309),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            } else if (!isProUser && hasUnlimitedBackup) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFF0FDFA),
                                    border = BorderStroke(1.dp, Color(0xFF99F6E4))
                                ) {
                                    Text(
                                        text = "🎁 Promo Access: Unlimited Drive Backup active (ad-supported).",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF0F766E),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            } else if (!isProUser) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFEFF6FF),
                                    border = BorderStroke(1.dp, Color(0xFFBFDBFE))
                                ) {
                                    Text(
                                        text = "🆓 Trial Active ($expenseMonthsCount/3 mo) · Free Drive Backup up to 3 months.",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF1D4ED8),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }

                            // Small Side-by-Side Backup & Restore Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val needsPro = DriveBackupManager.requiresProForExpensesBackup(context)
                                            requiresProForBackup = needsPro
                                            if (needsPro) {
                                                openBackupAdPrompt()
                                                return@launch
                                            }
                                            performDriveBackupNow(activeAccount!!)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (requiresProForBackup) Color(0xFFD97706) else Color(0xFF16A34A)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp),
                                    enabled = !isBackingUp && !restoring
                                ) {
                                    if (isBackingUp) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(13.dp),
                                            strokeWidth = 1.8.dp,
                                            color = Color.White
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text("Backing up...", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    } else {
                                        Icon(
                                            if (requiresProForBackup) Icons.Default.PlayArrow else Icons.Default.CloudUpload,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = when {
                                                requiresProForBackup -> "Ad & Backup"
                                                !isProUser && !hasUnlimitedBackup -> "Backup (Trial)"
                                                else -> "Backup Now"
                                            },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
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
                                        .height(36.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Color(0xFF0284C7)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color(0xFFF0F9FF),
                                        contentColor = Color(0xFF0284C7)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    enabled = !restoring && !isBackingUp
                                ) {
                                    if (restoring) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(13.dp),
                                            strokeWidth = 1.8.dp,
                                            color = Color(0xFF0284C7)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text("Restoring...", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    } else {
                                        Icon(
                                            Icons.Default.CloudDownload,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text("Restore", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Offline Mobile Database Export / Import (Always Available)
            BackupSectionCard(
                title = "Offline Mobile Backup",
                subtitle = "Save or restore a local .db file anytime, no sign-in needed.",
                icon = Icons.Default.Storage,
                iconTint = Color(0xFF0F766E),
                iconBg = Color(0xFFCCFBF1)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            exportDbLauncher.launch("JournalDayBook_Backup_$stamp.db")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp),
                        enabled = !isExportingLocal && !isImportingLocal
                    ) {
                        if (isExportingLocal) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 1.8.dp,
                                color = Color.White
                            )
                        } else {
                            Icon(
                                Icons.Default.FileUpload,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("Export DB", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = { importDbLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF1D4ED8)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFFEFF6FF),
                            contentColor = Color(0xFF1D4ED8)
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        enabled = !isExportingLocal && !isImportingLocal
                    ) {
                        if (isImportingLocal) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 1.8.dp,
                                color = Color(0xFF1D4ED8)
                            )
                        } else {
                            Icon(
                                Icons.Default.FileDownload,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("Import DB", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }

            // Account & Security Card (Signed-In Only)
            if (activeAccount != null) {
                BackupSectionCard(
                    title = "Account & Security",
                    subtitle = "Sign out or permanently delete your account & backup.",
                    icon = Icons.Default.Security,
                    iconTint = Color(0xFFE11D48),
                    iconBg = Color(0xFFFFE4E6),
                    borderColor = Color(0xFFFECDD3)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showSignOutConfirmDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color(0xFFF8FAFC),
                                contentColor = Color(0xFF334155)
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text("Sign Out", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
                        }

                        if (deleteAccount != null) {
                            OutlinedButton(
                                onClick = { showDeleteAccountDialog = true },
                                enabled = !isDeletingAccount && !isBackingUp && !restoring,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color(0xFFFFF1F2),
                                    contentColor = Color(0xFFDC2626)
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                            ) {
                                if (isDeletingAccount) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        strokeWidth = 1.8.dp,
                                        color = Color(0xFFDC2626)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text("Deleting...", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                } else {
                                    Icon(
                                        Icons.Default.DeleteForever,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Delete Account", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    if (showBackupAdDialog) {
        AlertDialog(
            onDismissRequest = { showBackupAdDialog = false },
            title = {
                Text(
                    "Watch Ad to Backup",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color(0xFF0F172A)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Your 3-month free backup trial has ended. Watch a short ad to back up your data to Google Drive now, or upgrade to PRO for unlimited automatic sync.",
                        fontSize = 12.5.sp,
                        color = Color(0xFF475569)
                    )
                    when {
                        isLoadingBackupAd -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF2563EB)
                            )
                            Text(
                                text = "Loading ad…",
                                fontSize = 11.5.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                        backupAdError != null -> Text(
                            text = backupAdError!!,
                            fontSize = 11.5.sp,
                            color = Color(0xFFBE123C),
                            fontWeight = FontWeight.Medium
                        )
                        backupRewardedAd != null -> Text(
                            text = "Tap Watch Ad below.",
                            fontSize = 11.5.sp,
                            color = Color(0xFF15803D),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showAdAndBackup() },
                    enabled = backupRewardedAd != null,
                    modifier = Modifier.height(36.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isLoadingBackupAd) "Loading…" else "Watch Ad",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(
                        onClick = {
                            showBackupAdDialog = false
                            redirectToProSubscription()
                        },
                        modifier = Modifier.height(36.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                    ) {
                        Text("PRO", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1D4ED8))
                    }
                    TextButton(
                        onClick = { showBackupAdDialog = false },
                        modifier = Modifier.height(36.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                    ) {
                        Text("Cancel", fontSize = 12.sp, color = Color(0xFF64748B))
                    }
                }
            }
        )
    }

    if (showSignOutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirmDialog = false },
            title = {
                Text(
                    "Sign Out & Clear Local Data?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color(0xFF0F172A)
                )
            },
            text = {
                Text(
                    "Signing out will permanently wipe all local records, notes, and settings on this device. Please back up to Google Drive or export a .db file first if you want to keep them.",
                    fontSize = 12.5.sp,
                    color = Color(0xFF475569)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirmDialog = false
                        lastSyncTimeMs = 0L
                        prefs.edit {
                            putLong("last_synced_time", 0L)
                            putLong("last_drive_sync_time", 0L)
                        }
                        signOut()
                    },
                    modifier = Modifier.height(36.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text(
                        "Sign Out & Wipe",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSignOutConfirmDialog = false },
                    modifier = Modifier.height(36.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                ) {
                    Text("Cancel", fontSize = 12.sp)
                }
            }
        )
    }

    pendingImportUri?.let { uriToImport ->
        AlertDialog(
            onDismissRequest = { if (!isImportingLocal) pendingImportUri = null },
            title = {
                Text(
                    "Import Offline Database?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color(0xFF0F172A)
                )
            },
            text = {
                Text(
                    "Importing a backup file will replace your current local database and restart the app. Make sure the selected file is a valid Journal DayBook .db backup.",
                    fontSize = 12.5.sp,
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
                    modifier = Modifier.height(36.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8))
                ) {
                    Text("Import & Restore", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingImportUri = null },
                    modifier = Modifier.height(36.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                ) {
                    Text("Cancel", fontSize = 12.sp)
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
                    fontSize = 16.sp,
                    color = Color(0xFFD32F2F)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB71C1C),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text(
                        "This permanently deletes your Firebase sign-in account and revokes Google access for this app. Tip: export an offline .db backup first if needed.",
                        fontSize = 12.5.sp,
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
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Checkbox(
                                checked = deleteDriveBackupChecked,
                                onCheckedChange = { deleteDriveBackupChecked = it },
                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFFD32F2F))
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                "Also delete Google Drive database backup",
                                fontSize = 12.sp,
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
                    modifier = Modifier.height(36.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                ) {
                    Text(
                        if (deleteDriveBackupChecked) "Delete Account & Backup" else "Delete Account",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteAccountDialog = false },
                    modifier = Modifier.height(36.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                ) {
                    Text("Cancel", fontSize = 12.sp)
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
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            fontSize = 12.sp,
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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .background(iconBg, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = subtitle,
                        fontSize = 10.5.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }
            HorizontalDivider(color = Color(0xFFF1F5F9))
            content()
        }
    }
}

@Composable
private fun DriveDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            color = Color(0xFF64748B),
            modifier = Modifier.padding(end = 10.dp)
        )
        Text(
            text = value,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF0F172A),
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
