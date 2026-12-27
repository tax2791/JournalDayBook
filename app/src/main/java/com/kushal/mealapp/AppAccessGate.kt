@file:Suppress("DEPRECATION")

package com.kushal.mealapp

import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.api.services.drive.DriveScopes
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch

enum class AppAccessStatus {
    SIGNED_IN,
    NOT_STARTED,
    TRIAL_ACTIVE,
    TRIAL_EXPIRED
}

object AppAccessManager {
    private const val PREFS_NAME = "app_access_prefs"
    private const val KEY_TRIAL_START_MS = "trial_start_ms"
    const val TRIAL_DURATION_DAYS = 30
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val TRIAL_DURATION_MS = TRIAL_DURATION_DAYS * DAY_MS

    fun isGoogleSignedIn(context: Context): Boolean {
        val googleAccount = GoogleSignIn.getLastSignedInAccount(context)
        val firebaseUser = FirebaseAuth.getInstance().currentUser
        return googleAccount != null || firebaseUser != null
    }

    fun getTrialStartMs(context: Context): Long {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_TRIAL_START_MS, 0L)
    }

    fun startTrialIfNeeded(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getLong(KEY_TRIAL_START_MS, 0L)
        if (existing > 0L) return existing
        val now = System.currentTimeMillis()
        prefs.edit { putLong(KEY_TRIAL_START_MS, now) }
        return now
    }

    fun getRemainingTrialDays(context: Context, nowMs: Long = System.currentTimeMillis()): Int {
        val startMs = getTrialStartMs(context)
        if (startMs <= 0L) return TRIAL_DURATION_DAYS
        val elapsedMs = (nowMs - startMs).coerceAtLeast(0L)
        if (elapsedMs >= TRIAL_DURATION_MS) return 0
        val remainingMs = TRIAL_DURATION_MS - elapsedMs
        return ((remainingMs + DAY_MS - 1L) / DAY_MS).toInt().coerceIn(0, TRIAL_DURATION_DAYS)
    }

    fun getAccessStatus(context: Context, nowMs: Long = System.currentTimeMillis()): AppAccessStatus {
        if (isGoogleSignedIn(context)) return AppAccessStatus.SIGNED_IN
        val startMs = getTrialStartMs(context)
        if (startMs <= 0L) return AppAccessStatus.NOT_STARTED
        val elapsedMs = (nowMs - startMs).coerceAtLeast(0L)
        return if (elapsedMs < TRIAL_DURATION_MS) {
            AppAccessStatus.TRIAL_ACTIVE
        } else {
            AppAccessStatus.TRIAL_EXPIRED
        }
    }
}

/**
 * Full-screen Google Sign-In / 30-Day Free Trial gate displayed on app launch
 * when the user has not signed in with Google yet (or after the 30-day trial expires).
 */
@Composable
fun AppAccessGateScreen(
    isTrialExpired: Boolean,
    onSignedIn: () -> Unit,
    onStartTrial: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebaseAuth = remember { FirebaseAuth.getInstance() }
    var isSigningIn by remember { mutableStateOf(false) }

    val googleSignInClient = remember(context) {
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(DriveScopes.DRIVE_APPDATA))
            .requestIdToken(context.getString(R.string.default_web_client_id))
            .build()
        GoogleSignIn.getClient(context, options)
    }

    val signInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(Exception::class.java)
            if (account != null) {
                val idToken = account.idToken
                if (idToken != null) {
                    val credential = GoogleAuthProvider.getCredential(idToken, null)
                    firebaseAuth.signInWithCredential(credential)
                        .addOnCompleteListener { authTask ->
                            if (authTask.isSuccessful) {
                                val syncedAccount = GoogleSignIn.getLastSignedInAccount(context) ?: account
                                database.MyApp.clearDatabaseInstance()
                                GoogleUserProfileStore.saveBasicProfile(context, syncedAccount)
                                scope.launch {
                                    val restoreResult = DriveBackupManager.autoRestoreOnSignIn(syncedAccount, context)
                                    isSigningIn = false
                                    if (restoreResult is DriveBackupManager.AutoRestoreResult.Restored) {
                                        Toast.makeText(
                                            context,
                                            "Welcome back! Backup restored for ${syncedAccount.email ?: ""} ✅",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Welcome ${syncedAccount.displayName ?: syncedAccount.email ?: ""}!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    // Restart cleanly so all screens open this email's tagged local DB
                                    val intent = Intent(context, HomeActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                    }
                                    context.startActivity(intent)
                                }
                            } else {
                                isSigningIn = false
                                Log.w("AppAccessGate", "Firebase link failed", authTask.exception)
                                Toast.makeText(
                                    context,
                                    "Welcome ${account.displayName ?: account.email ?: ""}!",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onSignedIn()
                            }
                        }
                } else {
                    isSigningIn = false
                    Toast.makeText(
                        context,
                        "Signed in as ${account.displayName ?: account.email ?: ""}",
                        Toast.LENGTH_SHORT
                    ).show()
                    onSignedIn()
                }
            } else {
                isSigningIn = false
                Toast.makeText(context, "Sign-in cancelled", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            isSigningIn = false
            Log.e("AppAccessGate", "Google sign-in failed", e)
            Toast.makeText(
                context,
                "Sign-in failed: ${e.localizedMessage ?: "Please try again"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0F2942), Color(0xFF1565C0), Color(0xFF0D9488))
                )
            )
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(
                            color = if (isTrialExpired) Color(0xFFFFF3E0) else Color(0xFFE3F2FD),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isTrialExpired) Icons.Default.Lock else Icons.Default.AccountCircle,
                        contentDescription = null,
                        tint = if (isTrialExpired) Color(0xFFE65100) else Color(0xFF1565C0),
                        modifier = Modifier.size(44.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = if (isTrialExpired) {
                        "30-Day Free Trial Ended"
                    } else {
                        "Welcome to Journal DayBook"
                    },
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0F172A),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (isTrialExpired) {
                        "Sign in with Google to continue using the app with full access. Your local data remains safely stored on your device."
                    } else {
                        "Sign in with Google for full working access, or continue without sign-in on a 30-day free trial."
                    },
                    fontSize = 14.sp,
                    color = Color(0xFF475569),
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(20.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF8FAFC), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AccessBenefitRow("Full expenses, loans, notes & calculators")
                    AccessBenefitRow("Easy Google Drive backup & restore")
                    AccessBenefitRow("Safe local data anytime")
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        isSigningIn = true
                        signInLauncher.launch(googleSignInClient.signInIntent)
                    },
                    enabled = !isSigningIn,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F4C81)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Signing in...", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    } else {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sign in with Google",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.White
                        )
                    }
                }

                if (!isTrialExpired) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onStartTrial,
                        enabled = !isSigningIn,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, Color(0xFF0D9488)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text(
                            text = "Start 30-Day Free Trial (No Sign-In)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFF0F766E)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessBenefitRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = Color(0xFF0D9488),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            fontSize = 13.sp,
            color = Color(0xFF1E293B),
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Compact status banner shown on the Home page during the 30-day trial without Google sign-in.
 */
@Composable
fun TrialStatusBanner(
    remainingDays: Int,
    onSignInClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isUrgent = remainingDays <= 5
    val bgColor = if (isUrgent) Color(0xFFFFF8E1) else Color(0xFFE0F2FE)
    val borderColor = if (isUrgent) Color(0xFFFFB74D) else Color(0xFF7DD3FC)
    val textColor = if (isUrgent) Color(0xFFE65100) else Color(0xFF075985)
    val btnColor = if (isUrgent) Color(0xFFE65100) else Color(0xFF0284C7)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (remainingDays == 1) {
                        "⏳ 30-Day Trial: 1 day left"
                    } else {
                        "⏳ 30-Day Trial: $remainingDays days left"
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
                Text(
                    text = "Sign in with Google for full working access",
                    fontSize = 11.sp,
                    color = textColor.copy(alpha = 0.85f)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = btnColor,
                modifier = Modifier.clickable(onClick = onSignInClick)
            ) {
                Text(
                    text = "Sign In",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}
