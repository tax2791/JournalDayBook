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

    private const val KEY_PRO_PLAN = "proPlan"
    private const val KEY_PRO_PRODUCT_ID = "proProductId"
    private const val KEY_PRO_PRODUCT_TYPE = "proProductType"
    private const val KEY_PRO_OWNER_UID = "proOwnerUid"
    private const val KEY_PRO_ORDER_ID = "proOrderId"

    private fun currentFirebaseUid(): String? = FirebaseAuth.getInstance().currentUser?.uid

    fun getCachedProOwnerUid(context: Context): String? =
        context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
            .getString(KEY_PRO_OWNER_UID, null)

    fun getCachedProOrderId(context: Context): String? =
        context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
            .getString(KEY_PRO_ORDER_ID, null)

    /** Clears locally cached PRO state immediately if it belongs to a different account or signed-out state. */
    fun clearLocalProIfOwnerMismatch(context: Context) {
        val uid = currentFirebaseUid()
        val prefs = context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
        val cachedOwner = prefs.getString(KEY_PRO_OWNER_UID, null)
        val cachedPro = prefs.getBoolean("isProVersion", false)
        if (uid == null || (cachedPro && cachedOwner != uid) || (cachedOwner != null && cachedOwner != uid)) {
            clearLocalPro(context)
        }
    }

    private fun isLocalPro(context: Context): Boolean {
        val uid = currentFirebaseUid() ?: return false
        val prefs = context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
        return prefs.getBoolean("isProVersion", false) &&
            prefs.getString(KEY_PRO_OWNER_UID, null) == uid
    }

    private fun mapProductIdToPlan(productId: String?): String = when {
        productId.isNullOrBlank() -> "pro"
        productId.contains("lifetime", ignoreCase = true) -> "lifetime"
        productId.contains("yearly", ignoreCase = true) || productId.contains("annual", ignoreCase = true) -> "yearly"
        productId.contains("monthly", ignoreCase = true) -> "monthly"
        else -> productId
    }

    /** Human-readable label for the current account's PRO purchase type. */
    fun getProPlanLabel(context: Context): String {
        val prefs = context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("isProVersion", false)) return "Free Plan"
        return when (prefs.getString(KEY_PRO_PLAN, null)?.lowercase()) {
            "monthly" -> "Monthly Pro (Subscription)"
            "yearly" -> "Yearly Pro (Subscription)"
            "lifetime" -> "Lifetime Pro (One-Time)"
            else -> "Journal DayBook PRO"
        }
    }

    private fun setLocalPro(
        context: Context,
        isPro: Boolean,
        ownerUid: String? = currentFirebaseUid(),
        proPlan: String? = null,
        productId: String? = null,
        productType: String? = null,
        orderId: String? = null,
        unlimitedBackup: Boolean? = null
    ) {
        context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
            .edit()
            .apply {
                putBoolean("isProVersion", isPro)
                if (isPro && !ownerUid.isNullOrBlank()) {
                    putString(KEY_PRO_OWNER_UID, ownerUid)
                    if (!proPlan.isNullOrBlank()) putString(KEY_PRO_PLAN, proPlan)
                    if (!productId.isNullOrBlank()) putString(KEY_PRO_PRODUCT_ID, productId)
                    if (!productType.isNullOrBlank()) putString(KEY_PRO_PRODUCT_TYPE, productType)
                    if (!orderId.isNullOrBlank()) putString(KEY_PRO_ORDER_ID, orderId)
                } else {
                    putBoolean("isProVersion", false)
                    remove(KEY_PRO_OWNER_UID)
                    remove(KEY_PRO_PLAN)
                    remove(KEY_PRO_PRODUCT_ID)
                    remove(KEY_PRO_PRODUCT_TYPE)
                    remove(KEY_PRO_ORDER_ID)
                }
                if (unlimitedBackup != null) {
                    putBoolean("unlimitedBackup", unlimitedBackup)
                }
            }
            .apply()
    }

    /** Clears cached local PRO status and sync timestamps (call on sign-out, delete, or logged-out state). */
    fun clearLocalPro(context: Context) {
        setLocalPro(context, isPro = false, ownerUid = null, unlimitedBackup = false)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }

    /** Saves basic details for the authenticated Google user and syncs PRO strictly from Firestore. */
    fun saveBasicProfile(
        context: Context,
        account: GoogleSignInAccount? = null,
        onProResolved: ((Boolean) -> Unit)? = null
    ) {
        val appContext = context.applicationContext
        val user = FirebaseAuth.getInstance().currentUser ?: run {
            Log.w(TAG, "Skipped profile save: FirebaseAuth currentUser is null")
            clearLocalPro(appContext)
            onProResolved?.invoke(false)
            return
        }
        val uid = user.uid
        // Immediately drop any cached PRO status belonging to a previously signed-in Gmail account
        clearLocalProIfOwnerMismatch(appContext)
        val email = account?.email?.takeIf { it.isNotBlank() }
            ?: user.email?.takeIf { it.isNotBlank() }
            ?: ""
        val name = account?.displayName?.takeIf { it.isNotBlank() }
            ?: user.displayName?.takeIf { it.isNotBlank() }
            ?: ""

        val data = hashMapOf<String, Any>(
            "uid" to uid,
            "email" to email,
            "name" to name,
            "appVersion" to getAppVersion(appContext),
            "lastSignInAt" to FieldValue.serverTimestamp()
        )

        val docRef = FirebaseFirestore.getInstance().collection(USERS_COLLECTION).document(uid)

        // Write immediately without waiting on docRef.get() so high-latency or brief sessions never drop the user doc
        docRef.set(data, SetOptions.merge())
            .addOnSuccessListener {
                appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                    .putLong(KEY_LAST_SYNC_MS, System.currentTimeMillis())
                    .putString(KEY_LAST_SYNC_UID, uid)
                    .apply()
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Failed to save user profile in Firestore", e)
            }

        // Separately fetch cloud PRO status and backfill createdAt/isPro only if missing
        docRef.get().addOnCompleteListener { getTask ->
            if (getTask.isSuccessful && getTask.result != null) {
                val snapshot = getTask.result
                val cloudPro = snapshot.getBoolean("isPro") == true
                val cloudUnlimitedBackup = snapshot.getBoolean("unlimitedBackup") == true
                val defaults = hashMapOf<String, Any>()
                if (!snapshot.contains("createdAt")) {
                    defaults["createdAt"] = FieldValue.serverTimestamp()
                }
                if (!snapshot.contains("isPro")) {
                    defaults["isPro"] = false
                }
                if (defaults.isNotEmpty()) {
                    docRef.set(defaults, SetOptions.merge())
                        .addOnFailureListener { e ->
                            Log.w(TAG, "Failed to backfill default profile fields in Firestore", e)
                        }
                }
                // Cloud Firestore is the single source of truth — never trust stale local flags
                setLocalPro(
                    context = appContext,
                    isPro = cloudPro,
                    ownerUid = uid,
                    proPlan = snapshot.getString("proPlan"),
                    productId = snapshot.getString("proProductId"),
                    productType = snapshot.getString("proProductType"),
                    orderId = snapshot.getString("proOrderId"),
                    unlimitedBackup = cloudUnlimitedBackup
                )
                onProResolved?.invoke(cloudPro)
            } else {
                // Offline / transient read failure: keep currently cached state for this signed-in user
                onProResolved?.invoke(isLocalPro(appContext))
            }
        }
    }

    /** Marks the currently signed-in Google user as PRO in Firestore with Play Store purchase details. */
    fun markProActive(
        context: Context,
        productId: String? = null,
        productType: String? = null,
        orderId: String? = null,
        purchaseTimeMs: Long? = null,
        autoRenewing: Boolean? = null
    ): Boolean {
        val user = FirebaseAuth.getInstance().currentUser ?: run {
            Log.w(TAG, "markProActive rejected: user is not signed in with Google/Firebase")
            clearLocalPro(context)
            return false
        }
        val plan = mapProductIdToPlan(productId)
        val uid = user.uid
        setLocalPro(
            context = context,
            isPro = true,
            ownerUid = uid,
            proPlan = plan,
            productId = productId,
            productType = productType,
            orderId = orderId
        )
        val localAccount = GoogleSignIn.getLastSignedInAccount(context)
        val data = hashMapOf<String, Any>(
            "uid" to uid,
            "email" to (localAccount?.email ?: user.email ?: ""),
            "name" to (localAccount?.displayName ?: user.displayName ?: ""),
            "appVersion" to getAppVersion(context),
            "isPro" to true,
            "proPlan" to plan,
            "proUpdatedAt" to FieldValue.serverTimestamp(),
            "lastSignInAt" to FieldValue.serverTimestamp()
        )
        if (!productId.isNullOrBlank()) data["proProductId"] = productId
        if (!productType.isNullOrBlank()) data["proProductType"] = productType
        if (!orderId.isNullOrBlank()) data["proOrderId"] = orderId
        if (purchaseTimeMs != null && purchaseTimeMs > 0L) data["proPurchaseTime"] = purchaseTimeMs
        if (autoRenewing != null) data["proAutoRenewing"] = autoRenewing

        FirebaseFirestore.getInstance()
            .collection(USERS_COLLECTION)
            .document(uid)
            .set(data, SetOptions.merge())
            .addOnFailureListener { e ->
                Log.w(TAG, "Failed to save PRO flag in Firestore", e)
            }
        return true
    }

    /** Checks Firestore for account-linked PRO status and updates local SessionPrefs strictly from cloud. */
    fun fetchProStatusFromCloud(
        context: Context,
        onResult: (Boolean) -> Unit
    ) {
        val user = FirebaseAuth.getInstance().currentUser ?: run {
            clearLocalPro(context)
            onResult(false)
            return
        }
        val uid = user.uid
        clearLocalProIfOwnerMismatch(context)
        FirebaseFirestore.getInstance()
            .collection(USERS_COLLECTION)
            .document(uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val cloudPro = snapshot.getBoolean("isPro") == true
                val cloudUnlimitedBackup = snapshot.getBoolean("unlimitedBackup") == true
                setLocalPro(
                    context = context,
                    isPro = cloudPro,
                    ownerUid = uid,
                    proPlan = snapshot.getString("proPlan"),
                    productId = snapshot.getString("proProductId"),
                    productType = snapshot.getString("proProductType"),
                    orderId = snapshot.getString("proOrderId"),
                    unlimitedBackup = cloudUnlimitedBackup
                )
                onResult(cloudPro)
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Failed to fetch PRO status from cloud", e)
                onResult(isLocalPro(context))
            }
    }

    /**
     * On app open, clears local PRO if signed out, or links existing locally signed-in Google users
     * to Firebase Auth and syncs their `users/{uid}` profile and `isPro` status strictly from Firestore.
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
            } else {
                // Keep local PRO strictly matched to cloud account status
                fetchProStatusFromCloud(appContext) {}
            }
            return
        }

        if (localAccount == null) {
            clearLocalPro(appContext)
            return
        }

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
                        clearLocalPro(appContext)
                        return@addOnCompleteListener
                    }
                    val account = silentTask.result ?: localAccount
                    val idToken = account.idToken ?: run {
                        clearLocalPro(appContext)
                        return@addOnCompleteListener
                    }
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
        clearLocalPro(context)
        FirebaseFirestore.getInstance()
            .collection(USERS_COLLECTION)
            .document(uid)
            .delete()
            .addOnCompleteListener { onComplete() }
    }
}
