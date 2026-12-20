@file:Suppress("DEPRECATION")

package com.kushal.mealapp

import android.content.Context
import android.util.Log
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.api.services.drive.DriveScopes
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

/**
 * Minimal, data-minimized Firestore profile storage for Google Sign-In users (`users/{uid}`).
 *
 * Stored fields only: `uid`, `email`, `name`, `appVersion`, `createdAt`, `lastSignInAt`.
 * No passwords, OAuth tokens, or Google Drive backup contents are ever stored.
 * Deleted automatically when the user deletes their account.
 */
object GoogleUserProfileStore {
    private const val TAG = "GoogleUserProfileStore"
    private const val USERS_COLLECTION = "users"
    private const val PREFS_NAME = "google_user_profile_prefs"
    private const val KEY_LAST_SYNC_MS = "last_sync_ms"
    private const val KEY_LAST_SYNC_UID = "last_sync_uid"
    private const val SYNC_INTERVAL_MS = 24L * 60L * 60L * 1000L // once per 24 hours

    private fun getAppVersion(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
    } catch (_: Exception) {
        "unknown"
    }

    private fun isLocalPro(context: Context): Boolean {
        return context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
            .getBoolean("isProVersion", false)
    }

    private fun setLocalPro(context: Context, isPro: Boolean) {
        context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("isProVersion", isPro)
            .apply()
    }

    /** Saves basic details for the currently authenticated Firebase Google user and syncs PRO status. */
    fun saveBasicProfile(
        context: Context,
        account: GoogleSignInAccount? = null,
        onProResolved: ((Boolean) -> Unit)? = null
    ) {
        val user = FirebaseAuth.getInstance().currentUser ?: run {
            Log.w(TAG, "Skipped profile save: FirebaseAuth currentUser is null")
            onProResolved?.invoke(isLocalPro(context))
            return
        }
        val uid = user.uid
        val email = account?.email?.takeIf { it.isNotBlank() }
            ?: user.email?.takeIf { it.isNotBlank() }
            ?: ""
        val name = account?.displayName?.takeIf { it.isNotBlank() }
            ?: user.displayName?.takeIf { it.isNotBlank() }
            ?: ""
        val localPro = isLocalPro(context)

        val data = hashMapOf<String, Any>(
            "uid" to uid,
            "email" to email,
            "name" to name,
            "appVersion" to getAppVersion(context),
            "lastSignInAt" to FieldValue.serverTimestamp()
        )

        val docRef = FirebaseFirestore.getInstance().collection(USERS_COLLECTION).document(uid)
        docRef.get().addOnCompleteListener { getTask ->
            val snapshot = if (getTask.isSuccessful) getTask.result else null
            val cloudPro = snapshot?.getBoolean("isPro") == true
            val resolvedPro = cloudPro || localPro

            if (snapshot != null && !snapshot.exists()) {
                data["createdAt"] = FieldValue.serverTimestamp()
            }
            if (cloudPro && !localPro) {
                setLocalPro(context, true)
                Log.d(TAG, "Restored PRO status from cloud for $uid")
            }
            if (resolvedPro && !cloudPro) {
                data["isPro"] = true
                data["proUpdatedAt"] = FieldValue.serverTimestamp()
            }
            docRef.set(data, SetOptions.merge())
                .addOnSuccessListener {
                    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                        .putLong(KEY_LAST_SYNC_MS, System.currentTimeMillis())
                        .putString(KEY_LAST_SYNC_UID, uid)
                        .apply()
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "Failed to save users/$uid", e)
                }
            onProResolved?.invoke(resolvedPro)
        }
    }

    /** Marks the currently signed-in Google user as PRO in Firestore so it follows them across phones. */
    fun markProActive(context: Context) {
        val user = FirebaseAuth.getInstance().currentUser ?: run {
            Log.w(TAG, "markProActive skipped: FirebaseAuth currentUser is null")
            return
        }
        val uid = user.uid
        val localAccount = GoogleSignIn.getLastSignedInAccount(context)
        val data = hashMapOf<String, Any>(
            "uid" to uid,
            "email" to (localAccount?.email ?: user.email ?: ""),
            "name" to (localAccount?.displayName ?: user.displayName ?: ""),
            "appVersion" to getAppVersion(context),
            "isPro" to true,
            "proUpdatedAt" to FieldValue.serverTimestamp(),
            "lastSignInAt" to FieldValue.serverTimestamp()
        )
        FirebaseFirestore.getInstance()
            .collection(USERS_COLLECTION)
            .document(uid)
            .set(data, SetOptions.merge())
            .addOnFailureListener { e ->
                Log.w(TAG, "Failed to save isPro=true for users/$uid", e)
            }
    }

    /** Checks Firestore for email-linked PRO status and updates local SessionPrefs if active. */
    fun fetchProStatusFromCloud(
        context: Context,
        onResult: (Boolean) -> Unit
    ) {
        val user = FirebaseAuth.getInstance().currentUser ?: run {
            onResult(isLocalPro(context))
            return
        }
        FirebaseFirestore.getInstance()
            .collection(USERS_COLLECTION)
            .document(user.uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val cloudPro = snapshot.getBoolean("isPro") == true
                if (cloudPro) {
                    setLocalPro(context, true)
                    onResult(true)
                } else {
                    onResult(isLocalPro(context))
                }
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Failed to fetch PRO status from cloud", e)
                onResult(isLocalPro(context))
            }
    }

    /**
     * On app open, links existing locally signed-in Google users to Firebase Auth if missing
     * and ensures their basic `users/{uid}` document exists (throttled to once every 24h).
     */
    fun ensureLinkedAndSaved(context: Context) {
        val appContext = context.applicationContext
        val firebaseAuth = FirebaseAuth.getInstance()
        val localAccount = GoogleSignIn.getLastSignedInAccount(appContext)
        val currentUser = firebaseAuth.currentUser

        if (currentUser != null) {
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val lastUid = prefs.getString(KEY_LAST_SYNC_UID, null)
            val lastMs = prefs.getLong(KEY_LAST_SYNC_MS, 0L)
            if (currentUser.uid != lastUid || (System.currentTimeMillis() - lastMs) >= SYNC_INTERVAL_MS) {
                saveBasicProfile(appContext, localAccount)
            }
            return
        }

        if (localAccount == null) return

        try {
            val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .requestScopes(Scope(DriveScopes.DRIVE_APPDATA))
                .requestIdToken(appContext.getString(R.string.default_web_client_id))
                .build()
            GoogleSignIn.getClient(appContext, options).silentSignIn()
                .addOnCompleteListener { silentTask ->
                    if (!silentTask.isSuccessful) {
                        Log.w(TAG, "silentSignIn failed; verify SHA-1 in Firebase Console", silentTask.exception)
                        return@addOnCompleteListener
                    }
                    val account = silentTask.result ?: localAccount
                    val idToken = account.idToken ?: return@addOnCompleteListener
                    val credential = GoogleAuthProvider.getCredential(idToken, null)
                    firebaseAuth.signInWithCredential(credential)
                        .addOnCompleteListener { authTask ->
                            if (authTask.isSuccessful) {
                                saveBasicProfile(appContext, account)
                            } else {
                                Log.w(TAG, "Firebase link failed during sync", authTask.exception)
                            }
                        }
                }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to link existing Google account", e)
        }
    }

    /** Deletes the user's `users/{uid}` document from Firestore before deleting their Auth account. */
    fun deleteBasicProfile(
        context: Context,
        uid: String,
        onComplete: () -> Unit
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        FirebaseFirestore.getInstance()
            .collection(USERS_COLLECTION)
            .document(uid)
            .delete()
            .addOnCompleteListener { onComplete() }
    }
}
