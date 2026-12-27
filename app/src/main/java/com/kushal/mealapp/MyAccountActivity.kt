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
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.firebase.auth.FirebaseAuth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AccountBgBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFFFDF2F8),
        Color(0xFFF5F3FF),
        Color(0xFFEFF6FF)
    )
)

private val HeroGradientBrush = Brush.horizontalGradient(
    colors = listOf(
        Color(0xFF0F2942),
        Color(0xFF1D4ED8),
        Color(0xFF0D9488)
    )
)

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

@Composable
fun MyAccountScreen(
    refreshTrigger: Int,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenGoogleBackup: (openDeleteDialog: Boolean) -> Unit,
    onOpenProBilling: () -> Unit
) {
    val context = LocalContext.current

    val googleAccount = remember(refreshTrigger) { GoogleSignIn.getLastSignedInAccount(context) }
    val firebaseUser = remember(refreshTrigger) { FirebaseAuth.getInstance().currentUser }
    val isGoogleConnected = googleAccount != null || firebaseUser != null

    val sessionPrefs = remember(refreshTrigger) {
        context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
    }

    val isProUser = sessionPrefs.getBoolean("isProVersion", false)

    val displayEmail = googleAccount?.email?.takeIf { it.isNotBlank() }
        ?: firebaseUser?.email?.takeIf { it.isNotBlank() }
    val displayName = googleAccount?.displayName?.takeIf { it.isNotBlank() }
        ?: firebaseUser?.displayName?.takeIf { it.isNotBlank() }
        ?: displayEmail
        ?: "Guest User"
    val avatarInitial = remember(displayName, isGoogleConnected) {
        if (isGoogleConnected) {
            displayName.trim().firstOrNull()?.uppercaseChar()?.toString()
        } else null
    }

    val accessStatus = remember(refreshTrigger) { AppAccessManager.getAccessStatus(context) }
    val trialStartMs = remember(refreshTrigger) { AppAccessManager.getTrialStartMs(context) }
    val remainingTrialDays = remember(refreshTrigger) { AppAccessManager.getRemainingTrialDays(context) }

    val autoSyncEnabled = remember(refreshTrigger) { DriveBackupManager.isAutoSyncEnabled(context) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(AccountBgBrush)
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
                    onClick = onBack,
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
                        text = "My Account",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp,
                        color = Color(0xFF0F172A),
                        lineHeight = 20.sp
                    )
                    Text(
                        text = "Profile, access & subscription",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B)
                    )
                }
                Surface(
                    onClick = onRefresh,
                    shape = CircleShape,
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    shadowElevation = 1.dp,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh details",
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.size(18.dp)
                        )
                    }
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Horizontal Hero Profile Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(HeroGradientBrush)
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
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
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
                            text = displayName,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!displayEmail.isNullOrBlank()) {
                            Text(
                                text = displayEmail,
                                fontSize = 11.5.sp,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 3.dp)
                        ) {
                            StatusPill(
                                text = when (accessStatus) {
                                    AppAccessStatus.SIGNED_IN -> "Google Connected"
                                    AppAccessStatus.TRIAL_ACTIVE -> "Trial · $remainingTrialDays d left"
                                    AppAccessStatus.TRIAL_EXPIRED -> "Trial Ended"
                                    AppAccessStatus.NOT_STARTED -> "Guest"
                                },
                                bgColor = Color.White.copy(alpha = 0.2f),
                                textColor = Color.White
                            )
                            StatusPill(
                                text = if (isProUser) "PRO" else "Free Plan",
                                bgColor = if (isProUser) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.14f),
                                textColor = if (isProUser) Color(0xFF451A03) else Color.White
                            )
                        }
                    }
                }
            }

            // Compact 3-Stat Snapshot Strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AccountMiniStat(
                        label = "Account",
                        value = if (isGoogleConnected) "Linked" else "Offline",
                        bgColor = Color(0xFFE0F2FE),
                        borderColor = Color(0xFFBAE6FD),
                        valueColor = Color(0xFF0369A1),
                        modifier = Modifier.weight(1f)
                    )
                    AccountMiniStat(
                        label = "Auto-Sync",
                        value = if (autoSyncEnabled && isGoogleConnected) "ON" else "OFF",
                        bgColor = if (autoSyncEnabled && isGoogleConnected) Color(0xFFDCFCE7) else Color(0xFFF1F5F9),
                        borderColor = if (autoSyncEnabled && isGoogleConnected) Color(0xFFBBF7D0) else Color(0xFFE2E8F0),
                        valueColor = if (autoSyncEnabled && isGoogleConnected) Color(0xFF15803D) else Color(0xFF475569),
                        modifier = Modifier.weight(1f)
                    )
                    AccountMiniStat(
                        label = "Plan",
                        value = if (isProUser) "PRO" else "Free",
                        bgColor = if (isProUser) Color(0xFFFEF3C7) else Color(0xFFF3E8FF),
                        borderColor = if (isProUser) Color(0xFFFCD34D) else Color(0xFFE9D5FF),
                        valueColor = if (isProUser) Color(0xFFB45309) else Color(0xFF6D28D9),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Profile & Plan Details Card
            AccountSectionCard(
                title = "Profile & Access",
                icon = Icons.Default.VerifiedUser,
                iconTint = Color(0xFF2563EB),
                iconBg = Color(0xFFDBEAFE)
            ) {
                AccountDetailRow("Google Account", if (googleAccount != null) "Connected" else "Not connected")
                AccountDetailRow("Name", googleAccount?.displayName ?: firebaseUser?.displayName ?: "—")
                AccountDetailRow("Email", displayEmail ?: "—")
                AccountDetailRow(
                    "App Access",
                    when (accessStatus) {
                        AppAccessStatus.SIGNED_IN -> "Full Access (Google Sign-In)"
                        AppAccessStatus.TRIAL_ACTIVE -> "30-Day Trial ($remainingTrialDays days left)"
                        AppAccessStatus.TRIAL_EXPIRED -> "30-Day Trial Ended"
                        AppAccessStatus.NOT_STARTED -> "Not Started"
                    }
                )
                if (trialStartMs > 0L && accessStatus != AppAccessStatus.SIGNED_IN) {
                    AccountDetailRow("Trial Started", formatTimestamp(trialStartMs))
                }
                HorizontalDivider(color = Color(0xFFF1F5F9))
                AccountDetailRow(
                    "Subscription Plan",
                    GoogleUserProfileStore.getProPlanLabel(context)
                )
            }

            // Compact Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onOpenGoogleBackup(false) },
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp)
                ) {
                    Icon(
                        Icons.Default.CloudUpload,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isGoogleConnected) "Manage Backup" else "Sign In & Backup",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isProUser) {
                    OutlinedButton(
                        onClick = onOpenProBilling,
                        modifier = Modifier
                            .weight(0.85f)
                            .height(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFFFFFBEB),
                            contentColor = Color(0xFFB45309)
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WorkspacePremium,
                            contentDescription = null,
                            tint = Color(0xFFD97706),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Upgrade PRO",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (isGoogleConnected) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    OutlinedButton(
                        onClick = { onOpenGoogleBackup(true) },
                        modifier = Modifier.height(34.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFFECACA)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFFFFF1F2),
                            contentColor = Color(0xFFDC2626)
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteForever,
                            contentDescription = null,
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Delete Account & Backup",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun AccountMiniStat(
    label: String,
    value: String,
    bgColor: Color,
    borderColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(0.8.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF475569),
                maxLines = 1
            )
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
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun AccountSectionCard(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    trailingBadge: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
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
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    modifier = Modifier.weight(1f)
                )
                trailingBadge?.invoke()
            }
            HorizontalDivider(color = Color(0xFFF1F5F9))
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
            fontSize = 12.sp,
            color = Color(0xFF64748B),
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF0F172A),
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
