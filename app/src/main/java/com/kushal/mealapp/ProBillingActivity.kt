package com.kushal.mealapp

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import androidx.compose.ui.unit.dp

class ProBillingActivity : ComponentActivity(), PurchasesUpdatedListener {

    private lateinit var billingClient: BillingClient
    private val isBillingConnected = mutableStateOf(false)
    private val playConsoleProducts = mutableStateOf<Map<String, ProductDetails>>(emptyMap())
    private val isProUserState = mutableStateOf(false)
    private var verifiedPlayOwnerUid: String? = null
    private val pendingLegacyPurchase = mutableStateOf<Pair<Purchase, String>?>(null)
    private var pendingTransaction: PendingTransaction? = null

    private fun currentFirebaseUid(): String? =
        com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid

    private fun isSignedInForPro(): Boolean = currentFirebaseUid() != null

    private fun requireGoogleLoginForPro(): Boolean {
        if (isSignedInForPro()) return true
        Toast.makeText(
            this,
            "Please sign in with Google first to activate PRO on your email account.",
            Toast.LENGTH_LONG
        ).show()
        startActivity(Intent(this, GoogleSignInActivity::class.java))
        return false
    }

    private fun refreshProStateFromAccount() {
        val uid = currentFirebaseUid()
        if (uid == null) {
            verifiedPlayOwnerUid = null
            GoogleUserProfileStore.clearLocalPro(this)
            isProUserState.value = false
            return
        }
        GoogleUserProfileStore.clearLocalProIfOwnerMismatch(this)
        if (verifiedPlayOwnerUid == uid) {
            isProUserState.value = true
            return
        } else {
            verifiedPlayOwnerUid = null
        }
        val prefs = getSharedPreferences("SessionPrefs", MODE_PRIVATE)
        isProUserState.value = prefs.getBoolean("isProVersion", false) &&
            prefs.getString("proOwnerUid", null) == uid
        GoogleUserProfileStore.fetchProStatusFromCloud(this) { isCloudPro ->
            runOnUiThread {
                if (currentFirebaseUid() == uid && verifiedPlayOwnerUid != uid) {
                    isProUserState.value = isCloudPro
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        refreshProStateFromAccount()

        val name = intent.getStringExtra("name") ?: ""
        val item = intent.getStringExtra("item") ?: ""
        val meal = intent.getStringExtra("meal") ?: ""
        val expenditure = intent.getStringExtra("expenditure") ?: ""
        val price = intent.getStringExtra("price") ?: ""
        val date = intent.getStringExtra("date") ?: ""
        val depositTo = intent.getStringExtra("depositTo") ?: ""
        val hasPendingTransaction = intent.getBooleanExtra("hasPendingTransaction", false)

        if (hasPendingTransaction) {
            pendingTransaction = PendingTransaction(name, item, meal, expenditure, price, date, depositTo)
        }

        // Initialize Official Google Play Billing Client
        setupPlayBilling()

        setContent {
            MaterialTheme {
                ProBillingScreen(
                    hasPendingTransaction = hasPendingTransaction,
                    pendingDetails = pendingTransaction,
                    isBillingConnected = isBillingConnected.value,
                    playConsoleProducts = playConsoleProducts.value,
                    isProUser = isProUserState.value,
                    onSubscribeClick = { plan ->
                        if (requireGoogleLoginForPro()) {
                            launchPlayStoreBilling(plan)
                        }
                    },
                    onRestorePurchases = {
                        restorePlayStorePurchases()
                    },
                    onBack = { finish() },
                    onTransactionCompleted = {
                        setResult(RESULT_OK)
                        finish()
                    }
                )

                // Confirmation dialog for older Play Store purchases created before UID binding was added
                pendingLegacyPurchase.value?.let { (purchase, productType) ->
                    val signedInEmail = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email ?: "this account"
                    val productLabel = purchase.products.firstOrNull() ?: "PRO Subscription"
                    val orderLabel = purchase.orderId ?: "N/A"
                    AlertDialog(
                        onDismissRequest = { pendingLegacyPurchase.value = null },
                        title = {
                            Text("Link Existing PRO Purchase?", fontWeight = FontWeight.Bold)
                        },
                        text = {
                            Text(
                                "Found an older Play Store purchase ($productLabel, Order: $orderLabel) that is not linked to a Gmail account yet.\n\nOnly link it if you purchased it for $signedInEmail."
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    pendingLegacyPurchase.value = null
                                    handlePurchase(purchase, productType, isRestore = false)
                                }
                            ) {
                                Text("Link to My Email")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingLegacyPurchase.value = null }) {
                                Text("Cancel")
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshProStateFromAccount()
    }

    // -------------------------------------------------------------
    // Google Play Billing Integration Methods
    // -------------------------------------------------------------
    private fun setupPlayBilling() {
        billingClient = BillingClient.newBuilder(this)
            .setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .build()

        startBillingConnection()
    }

    private fun startBillingConnection() {
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    Log.d("PlayBilling", "Google Play Billing setup successful!")
                    isBillingConnected.value = true
                    queryProductDetailsFromPlayConsole()
                } else {
                    Log.e("PlayBilling", "Billing setup failed: ${billingResult.debugMessage}")
                }
            }

            override fun onBillingServiceDisconnected() {
                Log.w("PlayBilling", "Billing service disconnected. Retrying...")
                isBillingConnected.value = false
            }
        })
    }

    private fun queryProductDetailsFromPlayConsole() {
        val subsProductIds = listOf("pro_monthly", "pro_yearly")
        val inAppProductIds = listOf("pro_lifetime")

        val subParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                subsProductIds.map { id ->
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(id)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                }
            )
            .build()

        billingClient.queryProductDetailsAsync(subParams) { billingResult, productDetailsResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val list = productDetailsResult.productDetailsList
                if (!list.isNullOrEmpty()) {
                    Log.d("PlayBilling", "Found SUBS products: ${list.joinToString { it.productId }}")
                    val updatedMap = playConsoleProducts.value.toMutableMap()
                    list.forEach { updatedMap[it.productId] = it }
                    playConsoleProducts.value = updatedMap
                }
            }
        }

        val inAppParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                inAppProductIds.map { id ->
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(id)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                }
            )
            .build()

        billingClient.queryProductDetailsAsync(inAppParams) { billingResult, productDetailsResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val list = productDetailsResult.productDetailsList
                if (!list.isNullOrEmpty()) {
                    Log.d("PlayBilling", "Found INAPP products: ${list.joinToString { it.productId }}")
                    val updatedMap = playConsoleProducts.value.toMutableMap()
                    list.forEach { updatedMap[it.productId] = it }
                    playConsoleProducts.value = updatedMap
                }
            }
        }
    }

    private fun findProductDetails(plan: BillingPlan): ProductDetails? {
        val candidateIds = when (plan) {
            BillingPlan.MONTHLY -> listOf("pro_monthly", "jdb-pro-monthly-01", "jdb-pro-monthly", "pro_99", "sku_99", "monthly_99", "pack_99", "pro_monthly_99", "monthly")
            BillingPlan.YEARLY -> listOf("pro_yearly", "jdb-pro-yearly-01", "jdb-pro-yearly-12", "jdb-pro-yearly", "pro_499", "sku_499", "yearly_499", "pack_499", "pro_yearly_499", "yearly")
            BillingPlan.LIFETIME -> listOf("pro_lifetime", "lifetime-pro", "jdb-pro-lifetime-01", "pro_lifetime_purchase", "jdb-pro-lifetime", "pro_999", "sku_999", "pack_999", "lifetime")
        }

        return candidateIds.firstNotNullOfOrNull { id -> playConsoleProducts.value[id] }
    }

    private fun launchPlayStoreBilling(plan: BillingPlan) {
        val productDetails = findProductDetails(plan)

        if (productDetails != null) {
            startBillingFlowForDetails(productDetails)
        } else {
            if (!billingClient.isReady) {
                startBillingConnection()
                Toast.makeText(this, "Connecting to Google Play Store...", Toast.LENGTH_SHORT).show()
                return
            }

            val candidateIds = when (plan) {
                BillingPlan.MONTHLY -> listOf("pro_monthly", "jdb-pro-monthly-01", "jdb-pro-monthly", "pro_99", "sku_99")
                BillingPlan.YEARLY -> listOf("pro_yearly", "jdb-pro-yearly-01", "jdb-pro-yearly-12", "jdb-pro-yearly", "pro_499", "sku_499")
                BillingPlan.LIFETIME -> listOf("pro_lifetime", "lifetime-pro", "jdb-pro-lifetime-01", "pro_lifetime_purchase", "jdb-pro-lifetime", "pro_999", "sku_999")
            }

            Toast.makeText(this, "Querying Google Play for ${plan.title}...", Toast.LENGTH_SHORT).show()

            var launched = false
            candidateIds.forEach { id ->
                listOf(BillingClient.ProductType.SUBS, BillingClient.ProductType.INAPP).forEach { type ->
                    val param = QueryProductDetailsParams.newBuilder()
                        .setProductList(
                            listOf(
                                QueryProductDetailsParams.Product.newBuilder()
                                    .setProductId(id)
                                    .setProductType(type)
                                    .build()
                            )
                        )
                        .build()

                    billingClient.queryProductDetailsAsync(param) { billingResult, productDetailsResult ->
                        if (!launched && billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                            val details = productDetailsResult.productDetailsList?.firstOrNull()
                            if (details != null) {
                                launched = true
                                val updatedMap = playConsoleProducts.value.toMutableMap()
                                updatedMap[id] = details
                                playConsoleProducts.value = updatedMap

                                startBillingFlowForDetails(details)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startBillingFlowForDetails(productDetails: ProductDetails) {
        val uid = currentFirebaseUid()
        if (uid == null) {
            requireGoogleLoginForPro()
            return
        }
        val productDetailsParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(productDetails)

        if (productDetails.productType == BillingClient.ProductType.SUBS) {
            val offerList = productDetails.subscriptionOfferDetails
            val offerToken = offerList?.firstOrNull { it.offerId == null }?.offerToken
                ?: offerList?.firstOrNull()?.offerToken
            if (!offerToken.isNullOrBlank()) {
                productDetailsParamsBuilder.setOfferToken(offerToken)
            }
        }

        // Bind purchase strictly to the currently signed-in Gmail/Firebase UID
        val billingFlowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParamsBuilder.build()))
            .setObfuscatedAccountId(uid)
            .build()

        val result = billingClient.launchBillingFlow(this, billingFlowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            Toast.makeText(this, "Play Store Billing launch failed: ${result.debugMessage}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: List<Purchase>?) {
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (purchase in purchases) {
                handlePurchase(purchase)
            }
        } else if (billingResult.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
            Toast.makeText(this, "Purchase canceled by user", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Billing error: ${billingResult.debugMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun isPurchaseOwnedByCurrentUser(purchase: Purchase, uid: String): Boolean {
        val ownerId = purchase.accountIdentifiers?.obfuscatedAccountId
        if (!ownerId.isNullOrBlank()) {
            return ownerId == uid
        }
        // Legacy purchase without obfuscatedAccountId: only allow if this account's cloud record already owns the same orderId
        val cachedOrderId = GoogleUserProfileStore.getCachedProOrderId(this)
        val cachedOwner = GoogleUserProfileStore.getCachedProOwnerUid(this)
        return cachedOwner == uid &&
            !cachedOrderId.isNullOrBlank() &&
            !purchase.orderId.isNullOrBlank() &&
            cachedOrderId == purchase.orderId
    }

    private fun handlePurchase(purchase: Purchase, productTypeHint: String? = null, isRestore: Boolean = false) {
        val uid = currentFirebaseUid()
        if (uid == null) {
            GoogleUserProfileStore.clearLocalPro(this)
            return
        }
        if (isRestore && !isPurchaseOwnedByCurrentUser(purchase, uid)) {
            Log.w(
                "PlayBilling",
                "Skipped purchase not owned by current user uid=$uid owner=${purchase.accountIdentifiers?.obfuscatedAccountId}"
            )
            return
        }
        when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> {
                if (!purchase.isAcknowledged) {
                    val acknowledgePurchaseParams = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()

                    billingClient.acknowledgePurchase(acknowledgePurchaseParams) { billingResult ->
                        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                            Log.d("PlayBilling", "Purchase acknowledged with Google Play!")
                            activateProInSession(purchase, productTypeHint, isRestore)
                        } else {
                            Log.e("PlayBilling", "Acknowledge failed: ${billingResult.responseCode} ${billingResult.debugMessage}")
                        }
                    }
                } else {
                    activateProInSession(purchase, productTypeHint, isRestore)
                }
            }
            Purchase.PurchaseState.PENDING -> {
                runOnUiThread {
                    Toast.makeText(this, "Purchase is pending confirmation from Google Play.", Toast.LENGTH_LONG).show()
                }
            }
            else -> {
                Log.d("PlayBilling", "Purchase ignored with state=${purchase.purchaseState}")
            }
        }
    }

    private fun restorePlayStorePurchases() {
        val uid = currentFirebaseUid()
        if (uid == null) {
            requireGoogleLoginForPro()
            return
        }

        var cloudFound = false
        var playOwnedFound = false
        var playOtherAccountFound = false
        var legacyUnlinkedCandidate: Pair<Purchase, String>? = null
        var playCheckDone = false
        var cloudCheckDone = false

        fun notifyIfNoneFound() {
            if (playCheckDone && cloudCheckDone && !cloudFound && !playOwnedFound && verifiedPlayOwnerUid != uid) {
                runOnUiThread {
                    if (legacyUnlinkedCandidate != null) {
                        pendingLegacyPurchase.value = legacyUnlinkedCandidate
                    } else {
                        val msg = if (playOtherAccountFound) {
                            "This Play Store purchase belongs to a different Gmail account. Sign in with the purchasing email to use PRO."
                        } else {
                            "No active PRO purchase found for your signed-in Gmail account."
                        }
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        // 1. Check Google account PRO status from Cloud Firestore (email-specific across phones)
        GoogleUserProfileStore.fetchProStatusFromCloud(this) { isCloudPro ->
            cloudFound = isCloudPro
            cloudCheckDone = true
            runOnUiThread {
                if (isCloudPro || verifiedPlayOwnerUid == uid) {
                    isProUserState.value = true
                    if (isCloudPro) {
                        Toast.makeText(this, "PRO Membership restored for your Google account! 🌟", Toast.LENGTH_LONG).show()
                    }
                } else {
                    isProUserState.value = false
                }
            }

            // 2. Query Play Store purchases only after cloud status resolves so ownership matching uses fresh orderId
            if (!billingClient.isReady) {
                playCheckDone = true
                startBillingConnection()
                notifyIfNoneFound()
                return@fetchProStatusFromCloud
            }

            val subParams = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
            val inAppParams = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build()

            var remaining = 2
            fun finishPlayQuery() {
                remaining--
                if (remaining <= 0) {
                    playCheckDone = true
                    notifyIfNoneFound()
                }
            }

            fun inspectPurchases(purchases: List<Purchase>, productType: String) {
                purchases.forEach { purchase ->
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                        val ownerId = purchase.accountIdentifiers?.obfuscatedAccountId
                        when {
                            isPurchaseOwnedByCurrentUser(purchase, uid) -> {
                                playOwnedFound = true
                                handlePurchase(purchase, productType, isRestore = true)
                            }
                            !ownerId.isNullOrBlank() -> {
                                playOtherAccountFound = true
                            }
                            else -> {
                                // Legacy purchase without obfuscatedAccountId (bought before UID binding)
                                if (legacyUnlinkedCandidate == null) {
                                    legacyUnlinkedCandidate = purchase to productType
                                }
                            }
                        }
                    }
                }
            }

            billingClient.queryPurchasesAsync(subParams) { res, purchases ->
                if (res.responseCode == BillingClient.BillingResponseCode.OK) {
                    inspectPurchases(purchases, BillingClient.ProductType.SUBS)
                }
                finishPlayQuery()
            }

            billingClient.queryPurchasesAsync(inAppParams) { res, purchases ->
                if (res.responseCode == BillingClient.BillingResponseCode.OK) {
                    inspectPurchases(purchases, BillingClient.ProductType.INAPP)
                }
                finishPlayQuery()
            }
        }
    }

    private fun activateProInSession(
        purchase: Purchase,
        productTypeHint: String? = null,
        isRestore: Boolean = false
    ) {
        val uid = currentFirebaseUid()
        if (uid == null) {
            GoogleUserProfileStore.clearLocalPro(this)
            runOnUiThread {
                isProUserState.value = false
                Toast.makeText(
                    this,
                    "Please sign in with Google to activate PRO on your account.",
                    Toast.LENGTH_LONG
                ).show()
            }
            return
        }
        val ownerId = purchase.accountIdentifiers?.obfuscatedAccountId
        if (!ownerId.isNullOrBlank() && ownerId != uid) {
            Log.w("PlayBilling", "Rejected PRO activation: purchase owner=$ownerId != signedInUid=$uid")
            runOnUiThread {
                Toast.makeText(
                    this,
                    "This Play Store purchase belongs to a different Gmail account.",
                    Toast.LENGTH_LONG
                ).show()
            }
            return
        }
        if (isRestore && ownerId.isNullOrBlank() && !isPurchaseOwnedByCurrentUser(purchase, uid)) {
            Log.w("PlayBilling", "Rejected legacy restore without matching cloud orderId for uid=$uid")
            return
        }
        verifiedPlayOwnerUid = uid
        val productId = purchase.products.firstOrNull()
        val inferredType = productTypeHint ?: when {
            productId?.contains("lifetime", ignoreCase = true) == true -> BillingClient.ProductType.INAPP
            else -> BillingClient.ProductType.SUBS
        }
        GoogleUserProfileStore.markProActive(
            context = this,
            productId = productId,
            productType = inferredType,
            orderId = purchase.orderId,
            purchaseTimeMs = purchase.purchaseTime,
            autoRenewing = purchase.isAutoRenewing
        )
        runOnUiThread {
            isProUserState.value = true
            Toast.makeText(
                this,
                "Google Play Purchase Verified! ${GoogleUserProfileStore.getProPlanLabel(this)} Activated 🌟",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::billingClient.isInitialized) {
            billingClient.endConnection()
        }
    }
}

data class PendingTransaction(
    val name: String,
    val item: String,
    val meal: String,
    val expenditure: String,
    val price: String,
    val date: String,
    val depositTo: String
)

enum class BillingPlan(val title: String, val price: String, val period: String, val badge: String?) {
    MONTHLY("Monthly Pro", "₹99", "/ month", null),
    YEARLY("Yearly Pro", "₹499", "/ year", "BEST VALUE - SAVE 58%"),
    LIFETIME("Lifetime Pro", "₹999", "one-time", "UNLIMITED ACCESS")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProBillingScreen(
    hasPendingTransaction: Boolean,
    pendingDetails: PendingTransaction?,
    isBillingConnected: Boolean,
    playConsoleProducts: Map<String, ProductDetails>,
    isProUser: Boolean,
    onSubscribeClick: (BillingPlan) -> Unit,
    onRestorePurchases: () -> Unit,
    onBack: () -> Unit,
    onTransactionCompleted: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var selectedPlan by remember { mutableStateOf(BillingPlan.YEARLY) }
    var isSubmittingTransaction by remember { mutableStateOf(false) }

    fun submitPendingTransaction(onDone: () -> Unit) {
        onDone()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PRO Membership", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
                        )
                    )
                )
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Hero Banner
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        modifier = Modifier.size(60.dp),
                        shape = CircleShape,
                        color = Color(0xFFFFD700)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.WorkspacePremium,
                                contentDescription = "Crown",
                                tint = Color(0xFF5D4037),
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = if (isProUser) "You are a PRO Member 🌟" else "Upgrade to Journal DayBook PRO",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = if (isProUser) "Enjoy unlimited access, cloud backups & reports" else "Unlock unlimited transactions, cloud backup & member reports",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Google Play Connection Status Indicator
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isBillingConnected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = if (isBillingConnected) Icons.Default.CheckCircle else Icons.Default.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (isBillingConnected) MaterialTheme.colorScheme.primary else Color.Gray
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isBillingConnected) "Google Play Store Connected" else "Connecting to Google Play Store...",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Pending Transaction Card
            if (hasPendingTransaction && pendingDetails != null) {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Receipt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Pending Transaction",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    text = "READY",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "${pendingDetails.name} • ${pendingDetails.item} (${pendingDetails.meal.ifEmpty { "N/A" }})",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Amount: ₹${pendingDetails.price} | Date: ${pendingDetails.date}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Features List
            Text(
                text = "Included with PRO:",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            )

            val features = listOf(
                "⚡ Unlimited Transaction Submissions",
                "👥 Unlimited Group Members & Personal Accounts",
                "☁️ Automatic Google Drive Cloud Sync",
                "📄 Member Report Exports & Invoices",
                "📊 Access to PRO Calculator & Analytics"
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                features.forEach { feature ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = feature,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Plan Selector Cards
            Text(
                text = "Choose Your Play Store Plan:",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            )

            BillingPlan.values().forEach { plan ->
                val isSelected = selectedPlan == plan
                val candidateIds = when (plan) {
                    BillingPlan.MONTHLY -> listOf("jdb-pro-monthly-01", "pro_monthly", "jdb-pro-monthly")
                    BillingPlan.YEARLY -> listOf("jdb-pro-yearly-01", "pro_yearly", "jdb-pro-yearly")
                    BillingPlan.LIFETIME -> listOf("jdb-pro-lifetime-01", "pro_lifetime", "pro_lifetime_purchase", "jdb-pro-lifetime")
                }
                val playDetails = candidateIds.firstNotNullOfOrNull { id -> playConsoleProducts[id] }
                val basePlanOffer = playDetails?.subscriptionOfferDetails?.firstOrNull { it.offerId == null }
                    ?: playDetails?.subscriptionOfferDetails?.firstOrNull()

                val displayPrice = playDetails?.oneTimePurchaseOfferDetails?.formattedPrice
                    ?: basePlanOffer?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice
                    ?: plan.price

                OutlinedCard(
                    onClick = { selectedPlan = plan },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(16.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = plan.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                if (plan.badge != null) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primary
                                    ) {
                                        Text(
                                            text = plan.badge,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "$displayPrice ${plan.period}",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }

                        RadioButton(
                            selected = isSelected,
                            onClick = { selectedPlan = plan }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            var isAgreedToTerms by remember { mutableStateOf(false) }

            // Privacy Policy & Terms Agreement Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (!isAgreedToTerms) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isAgreedToTerms,
                        onCheckedChange = { isAgreedToTerms = it }
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    val annotatedString = buildAnnotatedString {
                        append("I agree to the ")

                        pushStringAnnotation(tag = "PRIVACY", annotation = "https://legalcount.in/meal/privacy.html")
                        withStyle(style = SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)) {
                            append("Privacy Policy")
                        }
                        pop()

                        append(" & ")

                        pushStringAnnotation(tag = "TERMS", annotation = "https://legalcount.in/meal/terms.html")
                        withStyle(style = SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)) {
                            append("Terms and Conditions")
                        }
                        pop()
                        append(".")
                    }

                    ClickableText(
                        text = annotatedString,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        onClick = { offset ->
                            annotatedString.getStringAnnotations(offset, offset).firstOrNull()?.let { annotation ->
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(annotation.item))
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Cannot open browser link: ${e.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Play Store Purchase Action Button
            Button(
                onClick = {
                    if (!isAgreedToTerms) {
                        Toast.makeText(
                            context,
                            "Please check the box to agree to the Privacy Policy & Terms before purchasing.",
                            Toast.LENGTH_LONG
                        ).show()
                        return@Button
                    }
                    onSubscribeClick(selectedPlan)
                },
                enabled = !isSubmittingTransaction,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (isSubmittingTransaction) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ShoppingCart, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Buy via Google Play (${selectedPlan.price})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }



            Spacer(modifier = Modifier.height(12.dp))

            var showPromoDialog by remember { mutableStateOf(false) }
            var promoCodeInput by remember { mutableStateOf("") }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onRestorePurchases
                ) {
                    Text("Restore Play Store Purchases", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                TextButton(
                    onClick = {
                        if (com.google.firebase.auth.FirebaseAuth.getInstance().currentUser == null) {
                            Toast.makeText(
                                context,
                                "Please sign in with Google first to redeem a PRO code.",
                                Toast.LENGTH_LONG
                            ).show()
                            context.startActivity(Intent(context, GoogleSignInActivity::class.java))
                        } else {
                            showPromoDialog = true
                        }
                    }
                ) {
                    Text("Redeem Code 🎁", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }

            if (showPromoDialog) {
                AlertDialog(
                    onDismissRequest = { showPromoDialog = false },
                    title = { Text("Redeem Code 🎁") },
                    text = {
                        Column {
                            Text("Enter a promo code or Play Store gift code to activate PRO membership:")
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = promoCodeInput,
                                onValueChange = { promoCodeInput = it.uppercase() },
                                label = { Text("Promo / Gift Code") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val code = promoCodeInput.trim().uppercase()
                                if (code.isNotBlank()) {
                                    // Verify promo code strictly through Google Play Store official backend
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/redeem?code=$code"))
                                        context.startActivity(intent)
                                        showPromoDialog = false
                                        Toast.makeText(context, "Verifying code with Google Play Store...", Toast.LENGTH_LONG).show()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Cannot open Play Store: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    Toast.makeText(context, "Please enter a valid promo code.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Text("Redeem on Play Store")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showPromoDialog = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
    }
}
