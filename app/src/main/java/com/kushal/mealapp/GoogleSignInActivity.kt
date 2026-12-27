// GoogleSignInActivity.kt
@file:Suppress("DEPRECATION")

package com.kushal.mealapp

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.api.services.drive.DriveScopes
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import database.MyApp
import kotlinx.coroutines.launch

class GoogleSignInActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GoogleSignInUI()
        }
    }

    @Composable
    fun GoogleSignInUI() {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val firebaseAuth = remember { FirebaseAuth.getInstance() }
        var userState by remember { mutableStateOf(GoogleSignIn.getLastSignedInAccount(context)) }
        var pendingDeleteAfterReauth by remember { mutableStateOf<Pair<Boolean, (Boolean, String?) -> Unit>?>(null) }

        val googleSignInOptions = remember(context) {
            GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .requestScopes(Scope(DriveScopes.DRIVE_APPDATA))
                .requestIdToken(context.getString(R.string.default_web_client_id))
                .build()
        }

        val googleSignInClient = remember(context) {
            GoogleSignIn.getClient(context, googleSignInOptions)
        }

        fun finishLocalCleanup(
            resultMessage: String?,
            onDone: (Boolean, String?) -> Unit
        ) {
            val emailToDelete = firebaseAuth.currentUser?.email
                ?: userState?.email
                ?: GoogleSignIn.getLastSignedInAccount(context)?.email
            scope.launch {
                GoogleUserProfileStore.clearLocalPro(context)
                MyApp.deleteDatabaseForEmail(context, emailToDelete)
                googleSignInClient.revokeAccess().addOnCompleteListener {
                    firebaseAuth.signOut()
                    userState = null
                    MyApp.clearDatabaseInstance()
                    onDone(true, resultMessage)
                }
            }
        }

        fun performAuthenticatedDelete(
            deleteDriveBackup: Boolean,
            reauthAccount: com.google.android.gms.auth.api.signin.GoogleSignInAccount?,
            onDone: (Boolean, String?) -> Unit
        ) {
            scope.launch {
                try {
                    val activeAccount = reauthAccount ?: userState ?: GoogleSignIn.getLastSignedInAccount(context)
                    val resultMessage = if (deleteDriveBackup) {
                        if (activeAccount == null) {
                            onDone(false, "Could not verify Google account to delete Drive backup. Please try again.")
                            return@launch
                        }
                        val driveDeleted = DriveBackupManager.deleteDriveBackup(activeAccount, context)
                        if (!driveDeleted) {
                            onDone(false, "Could not delete Google Drive database backup. Please check internet connection and try again.")
                            return@launch
                        }
                        "Google account & Drive database backup deleted successfully."
                    } else {
                        "Google account deleted. Your Google Drive database backup was kept."
                    }

                    val firebaseUser = firebaseAuth.currentUser
                    if (firebaseUser == null) {
                        finishLocalCleanup(resultMessage, onDone)
                        return@launch
                    }

                    GoogleUserProfileStore.deleteBasicProfile(context.applicationContext, firebaseUser.uid) {
                        firebaseUser.delete().addOnCompleteListener(this@GoogleSignInActivity) { task ->
                            if (task.isSuccessful) {
                                finishLocalCleanup(resultMessage, onDone)
                            } else {
                                onDone(false, task.exception?.localizedMessage ?: "Failed to delete account")
                            }
                        }
                    }
                } catch (e: com.google.api.client.googleapis.extensions.android.gms.auth.UserRecoverableAuthIOException) {
                    Log.e("DeleteAccount", "Drive permission required to delete backup", e)
                    onDone(false, "Please grant Google Drive permission to delete the database backup.")
                } catch (e: Exception) {
                    Log.e("DeleteAccount", "Error deleting account", e)
                    onDone(false, e.localizedMessage ?: "Failed to delete account")
                }
            }
        }

        fun executeAccountDeletion(
            deleteDriveBackup: Boolean,
            onDone: (Boolean, String?) -> Unit
        ) {
            val firebaseUser = firebaseAuth.currentUser
            if (firebaseUser == null) {
                performAuthenticatedDelete(deleteDriveBackup, null, onDone)
                return
            }

            // Re-authenticate BEFORE deleting Drive backup, Firestore profile, or Auth account
            googleSignInClient.silentSignIn().addOnCompleteListener { silentTask ->
                val freshAccount = if (silentTask.isSuccessful) silentTask.result else null
                val freshIdToken = freshAccount?.idToken
                if (freshIdToken != null) {
                    val cred = GoogleAuthProvider.getCredential(freshIdToken, null)
                    firebaseUser.reauthenticate(cred).addOnCompleteListener { reauthTask ->
                        if (reauthTask.isSuccessful) {
                            performAuthenticatedDelete(deleteDriveBackup, freshAccount, onDone)
                        } else {
                            pendingDeleteAfterReauth = deleteDriveBackup to onDone
                            Toast.makeText(context, "Please confirm Google Sign-In to delete your account", Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    pendingDeleteAfterReauth = deleteDriveBackup to onDone
                    Toast.makeText(context, "Please confirm Google Sign-In to delete your account", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val reauthLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val pending = pendingDeleteAfterReauth
            pendingDeleteAfterReauth = null
            if (pending == null) return@rememberLauncherForActivityResult
            val (deleteDrive, onDone) = pending
            try {
                val account = GoogleSignIn.getSignedInAccountFromIntent(result.data).getResult(Exception::class.java)
                val idToken = account?.idToken
                val firebaseUser = firebaseAuth.currentUser
                if (idToken != null && firebaseUser != null) {
                    val cred = GoogleAuthProvider.getCredential(idToken, null)
                    firebaseUser.reauthenticate(cred).addOnCompleteListener { reauthTask ->
                        if (reauthTask.isSuccessful) {
                            performAuthenticatedDelete(deleteDrive, account, onDone)
                        } else {
                            onDone(false, reauthTask.exception?.localizedMessage ?: "Re-authentication failed")
                        }
                    }
                } else {
                    onDone(false, "Re-authentication cancelled")
                }
            } catch (e: Exception) {
                onDone(false, e.localizedMessage ?: "Re-authentication failed")
            }
        }

        androidx.compose.runtime.LaunchedEffect(pendingDeleteAfterReauth) {
            if (pendingDeleteAfterReauth != null) {
                reauthLauncher.launch(googleSignInClient.signInIntent)
            }
        }

        val authLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == RESULT_OK) {
                Toast.makeText(context, "Permission granted, please try again.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Permission denied.", Toast.LENGTH_SHORT).show()
            }
        }

        val launcher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(Exception::class.java)
                if (account != null) {
                    userState = account
                    val idToken = account.idToken
                    if (idToken != null) {
                        firebaseAuthWithGoogle(idToken, firebaseAuth) {
                            val syncedAccount = GoogleSignIn.getLastSignedInAccount(context) ?: account
                            userState = syncedAccount
                            MyApp.clearDatabaseInstance()
                            GoogleUserProfileStore.saveBasicProfile(context, syncedAccount)
                            Log.d("SignIn", "Firebase sign-in completed")
                            scope.launch {
                                when (val restoreResult = DriveBackupManager.autoRestoreOnSignIn(syncedAccount, context)) {
                                    is DriveBackupManager.AutoRestoreResult.Restored -> {
                                        Toast.makeText(
                                            context,
                                            "Logged in & backup restored for ${syncedAccount.email ?: ""} ✅",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        val intent = Intent(context, HomeActivity::class.java).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                        }
                                        context.startActivity(intent)
                                    }
                                    is DriveBackupManager.AutoRestoreResult.PermissionRequired -> {
                                        Toast.makeText(
                                            context,
                                            "Grant Drive permission to auto-restore your backup",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        authLauncher.launch(restoreResult.intent)
                                    }
                                    else -> {
                                        Toast.makeText(
                                            context,
                                            "Logged in as ${syncedAccount.displayName ?: syncedAccount.email ?: ""} ✅",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        // Restart cleanly so all screens load this email's tagged local database
                                        val intent = Intent(context, HomeActivity::class.java).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                        }
                                        context.startActivity(intent)
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("SignIn", "Google sign-in failed", e)
                Toast.makeText(context, "Sign-in failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }

        val openDeleteDialogOnStart = remember {
            intent.getBooleanExtra("open_delete_dialog", false)
        }

        MaterialTheme {
            Surface {
                GoogleSignInScreenContent(
                    account = userState,
                    signIn = {
                        val signInIntent = googleSignInClient.signInIntent
                        launcher.launch(signInIntent)
                    },
                    signOut = {
                        // Keep this email's tagged local DB safely on disk; switch active DB back to guest
                        GoogleUserProfileStore.clearLocalPro(context)
                        firebaseAuth.signOut()
                        googleSignInClient.signOut().addOnCompleteListener {
                            MyApp.clearDatabaseInstance()
                            userState = null
                            Toast.makeText(
                                context,
                                "Signed out. Your data stays saved for this email.",
                                Toast.LENGTH_SHORT
                            ).show()
                            val intent = Intent(context, HomeActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                            }
                            context.startActivity(intent)
                        }
                    },
                    deleteAccount = { deleteDriveBackup, onDone ->
                        executeAccountDeletion(deleteDriveBackup, onDone)
                    },
                    authLauncher = authLauncher,
                    openDeleteDialogOnStart = openDeleteDialogOnStart
                )
            }
        }
    }

    private fun firebaseAuthWithGoogle(
        idToken: String,
        firebaseAuth: FirebaseAuth,
        onSuccess: () -> Unit
    ) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        firebaseAuth.signInWithCredential(credential)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) onSuccess()
                else Log.w("Firebase", "signInWithCredential:failure", task.exception)
            }
    }
}
