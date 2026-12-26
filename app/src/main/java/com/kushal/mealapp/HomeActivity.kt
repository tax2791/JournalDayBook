@file:Suppress("COMPOSE_APPLIER_CALL_MISMATCH")

package com.kushal.mealapp

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.edit
import androidx.lifecycle.ViewModelProvider
import com.android.volley.Response
import com.android.volley.toolbox.StringRequest
import com.android.volley.toolbox.Volley
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import com.kushal.mealapp.ui.MealPieChart1
import database.MealActivity
import database.MealViewModel
import database.MealViewModelFactory
import database.MyApp
import kotlinx.coroutines.launch
import org.json.JSONObject
import users.UserDetailsActivity

@Suppress("DEPRECATION")
class HomeActivity : ComponentActivity() {

    private lateinit var mealViewModel: MealViewModel
    private lateinit var appUpdateManager: AppUpdateManager
    private val isUpdateAvailableState = mutableStateOf(false)
    private val accessStatusState = mutableStateOf(AppAccessStatus.NOT_STARTED)
    private val remainingTrialDaysState = mutableIntStateOf(AppAccessManager.TRIAL_DURATION_DAYS)

    private fun refreshAccessState() {
        accessStatusState.value = AppAccessManager.getAccessStatus(this)
        remainingTrialDaysState.intValue = AppAccessManager.getRemainingTrialDays(this)
    }

    @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        appUpdateManager = AppUpdateManagerFactory.create(this)
        checkForUpdate()
        refreshAccessState()
        if (AppAccessManager.isGoogleSignedIn(this)) {
            GoogleUserProfileStore.ensureLinkedAndSaved(this)
        } else {
            GoogleUserProfileStore.clearLocalPro(this)
        }

        MobileAds.initialize(this) {
            println("✅ AdMob initialized successfully")
        }

        val mealDao = MyApp.getDatabase(applicationContext).mealDao()
        mealViewModel =
            ViewModelProvider(this, MealViewModelFactory(mealDao))[MealViewModel::class.java]

        setContent {
            val isUpdateAvailable by remember { isUpdateAvailableState }
            val accessStatus by remember { accessStatusState }
            val remainingTrialDays by remember { remainingTrialDaysState }

            if (accessStatus == AppAccessStatus.NOT_STARTED ||
                accessStatus == AppAccessStatus.TRIAL_EXPIRED
            ) {
                AppAccessGateScreen(
                    isTrialExpired = accessStatus == AppAccessStatus.TRIAL_EXPIRED,
                    onSignedIn = { refreshAccessState() },
                    onStartTrial = {
                        AppAccessManager.startTrialIfNeeded(this)
                        refreshAccessState()
                        Toast.makeText(
                            this,
                            "30-day free trial started! Sign in anytime for full access.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                )
            } else {
                HomeScreen(
                    mealViewModel = mealViewModel,
                    isUpdateAvailable = isUpdateAvailable,
                    isGoogleSignedIn = accessStatus == AppAccessStatus.SIGNED_IN,
                    showTrialBanner = accessStatus == AppAccessStatus.TRIAL_ACTIVE,
                    remainingTrialDays = remainingTrialDays,
                    onSignInClick = { navigateTo(GoogleSignInActivity::class.java) },
                    onTriggerUpdate = { triggerAppUpdate() },
                    onNavigate = { destination -> navigateTo(destination) },
                    onRequireLogin = { redirectActivity ->
                        val intent = Intent(this, LoginComposeActivity::class.java)
                        intent.putExtra("redirectActivity", redirectActivity)
                        startActivity(intent)
                        finish()
                    }
                )
            }
        }
    }

    @Deprecated("This method has been deprecated in favor of using the Activity Result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == UPDATE_REQUEST_CODE) {
            if (resultCode != RESULT_OK) {
                Toast.makeText(this, "Update deferred. You can update anytime from the home banner.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun checkForUpdate() {
        appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
            if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE) {
                isUpdateAvailableState.value = true
            }
        }.addOnFailureListener {
            Log.d("HomeActivity", "App update check failed or unverified", it)
        }
    }

    private fun triggerAppUpdate() {
        appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
            if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE) {
                try {
                    appUpdateManager.startUpdateFlowForResult(
                        info,
                        AppUpdateType.IMMEDIATE,
                        this,
                        UPDATE_REQUEST_CODE
                    )
                } catch (e: Exception) {
                    Toast.makeText(this, "Opening Play Store for update...", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, "Checking for latest updates...", Toast.LENGTH_SHORT).show()
            }
        }.addOnFailureListener {
            Toast.makeText(this, "App is up to date or update check unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val UPDATE_REQUEST_CODE = 1001
    }

    override fun onResume() {
        super.onResume()
        refreshAccessState()
    }

    private fun <T> navigateTo(destination: Class<T>) {
        startActivity(Intent(this, destination))
    }
}

data class HomeButton(
    val text: String,
    val iconEmoji: String,
    val color: Color,
    val bgColor: Color,
    val onClick: () -> Unit
)

@Composable
fun BannerAdView() {
    val context = LocalContext.current
    val sharedPrefs = remember(context) { context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE) }
    val isProUser = sharedPrefs.getBoolean("isProVersion", false)

    // PRO members get a 100% ad-free experience across the entire app
    if (isProUser) return

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .background(Color.Transparent),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            factory = {
                AdView(it).apply {
                    setAdSize(AdSize.BANNER)
                    adUnitId = "ca-app-pub-8250990399942328/4059345375"

                    adListener = object : AdListener() {
                        override fun onAdLoaded() {
                            Log.i("AdMob", "✅ Banner Ad loaded successfully!")
                        }

                        override fun onAdFailedToLoad(adError: LoadAdError) {
                            Log.e("AdMob", "❌ Banner Ad failed: ${adError.message}")
                        }

                        override fun onAdOpened() {
                            Log.i("AdMob", "ℹ️ Banner Ad opened.")
                        }

                        override fun onAdClicked() {
                            Log.i("AdMob", "🖱️ Banner Ad clicked.")
                        }

                        override fun onAdClosed() {
                            Log.i("AdMob", "ℹ️ Banner Ad closed.")
                        }
                    }
                    loadAd(AdRequest.Builder().build())
                }
            }
        )
    }
}

@Composable
fun LoginLogoutButton() {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
    val token = prefs.getString("sessionId", null) ?: prefs.getString("sessionId1", null)
    var isLoggedIn by remember { mutableStateOf(!token.isNullOrEmpty()) }

    TextButton(
        onClick = {
            if (isLoggedIn) {
                prefs.edit { clear() }
                isLoggedIn = false
                Toast.makeText(context, "Logged out successfully", Toast.LENGTH_SHORT).show()
                val intent = Intent(context, HomeActivity::class.java)
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            } else {
                val intent = Intent(context, LoginComposeActivity::class.java)
                context.startActivity(intent)
            }
        }
    ) {
        Text(if (isLoggedIn) "Logout" else "Login")
    }
}

@Composable
fun ForgotPassword(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by remember { mutableIntStateOf(1) }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    fun showToast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    fun sendOtp() {
        if (username.isEmpty() || email.isEmpty()) {
            showToast("Please enter both username and email")
            return
        }

        scope.launch {
            isLoading = true
            try {
                val response = RetrofitClient.api.sendOtp(username, email)
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    showToast(body.message)
                    if (body.status.equals("success", ignoreCase = true)) {
                        step = 2
                    }
                } else {
                    showToast("Failed to send OTP: ${response.code()}")
                }
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            } finally {
                isLoading = false
            }
        }
    }

    fun verifyOtpAndReset() {
        if (otp.isEmpty() || newPassword.isEmpty() || email.isEmpty()) {
            showToast("Please fill all fields")
            return
        }

        scope.launch {
            isLoading = true
            try {
                val response = RetrofitClient.api.resetPassword(username, email, otp, newPassword)
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    showToast(body.message)
                    if (body.status.equals("success", ignoreCase = true)) {
                        onDismiss()
                    }
                } else {
                    showToast("Failed to reset password: ${response.code()}")
                }
            } catch (e: Exception) {
                showToast("Error: ${e.message}")
            } finally {
                isLoading = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (step == 1) "Forgot Password" else "Reset Password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                } else if (step == 1) {
                    Text("Enter your username and registered email to receive an OTP:")
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text("Enter the OTP sent to your email and your new password:")
                    OutlinedTextField(
                        value = otp,
                        onValueChange = { otp = it },
                        label = { Text("OTP") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    var passwordVisible by remember { mutableStateOf(false) }

                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = { Text("New Password") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            val image = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility
                            val description = if (passwordVisible) "Hide password" else "Show password"

                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(imageVector = image, contentDescription = description)
                            }
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (step == 1) sendOtp() else verifyOtpAndReset() }) {
                Text(if (step == 1) "Send OTP" else "Reset Password")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignupForm(onSignupSuccess: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var messName by remember { mutableStateOf("") }
    var selectedEntity by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) }
    var showMoreFields by remember { mutableStateOf(false) }

    var gstin by remember { mutableStateOf("") }
    var pan by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var otherDetails by remember { mutableStateOf("") }

    val entityOptions = listOf(
        "Individual",
        "Firm",
        "Group",
        "Institution",
        "Shop",
        "Other"
    )

    // Regex for username validation: 6-15 chars, lowercase letters, numbers, _, .
    val usernameRegex = remember { Regex("^(?![._])[a-z0-9._]{6,15}(?<![._])$") }

    val isUsernameValid = username.isEmpty() || usernameRegex.matches(username)
    val isEmailValid = email.isEmpty() || android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
    val isPasswordValid = password.isEmpty() || password.length >= 6
    val isMobileValid = mobile.isEmpty() || mobile.length == 10

    fun submitForm() {
        if (selectedEntity.isBlank()) {
            Toast.makeText(context, "Please select an entity type", Toast.LENGTH_SHORT).show()
            return
        }
        if (messName.isBlank()) {
            Toast.makeText(context, "Mess / Organisation Name is required", Toast.LENGTH_SHORT).show()
            return
        }
        if (username.isBlank() || !usernameRegex.matches(username)) {
            Toast.makeText(
                context,
                "Username must be 6–15 lowercase letters, numbers, '.' or '_'",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        if (password.length < 6) {
            Toast.makeText(context, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show()
            return
        }
        if (email.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(context, "Please enter a valid email address", Toast.LENGTH_SHORT).show()
            return
        }
        if (mobile.isNotEmpty() && mobile.length != 10) {
            Toast.makeText(context, "Mobile number must be 10 digits", Toast.LENGTH_SHORT).show()
            return
        }

        val url = "https://legalcount.in/meal/signup.php"
        isLoading = true

        val request = object : StringRequest(
            Method.POST, url,
            Response.Listener { response ->
                isLoading = false
                try {
                    val jsonResponse = JSONObject(response)
                    val message = jsonResponse.getString("message")
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()

                    if (message.contains("success", ignoreCase = true)) {
                        val sharedPrefs = context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
                        sharedPrefs.edit().apply {
                            putString("username", username)
                            putString("messname", messName)
                            putString("invoice_messname", messName)
                            putString("email", email)
                            putString("gstin", gstin)
                            putString("pan", pan)
                            putString("address", address)
                            putString("mobile", mobile)
                            putString("other_details", otherDetails)
                            putBoolean("isLoggedIn", true)
                        }.commit()

                        messName = ""
                        selectedEntity = ""
                        username = ""
                        password = ""
                        email = ""
                        gstin = ""
                        pan = ""
                        address = ""
                        mobile = ""
                        otherDetails = ""
                        showMoreFields = false
                        onSignupSuccess()
                    }
                } catch (_: Exception) {
                    Toast.makeText(context, "Error parsing server response", Toast.LENGTH_LONG).show()
                }
            },
            Response.ErrorListener {
                isLoading = false
                Toast.makeText(context, "Failed to connect to server", Toast.LENGTH_LONG).show()
            }) {
            override fun getParams(): Map<String, String> = hashMapOf(
                "messName" to messName,
                "entityType" to selectedEntity,
                "username" to username,
                "password" to password,
                "email" to email,
                "gstin" to gstin,
                "pan" to pan,
                "address" to address,
                "mobile" to mobile,
                "otherDetails" to otherDetails
            )
        }

        Volley.newRequestQueue(context).add(request)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = "Create Account",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Register your mess or entity profile",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // 1. Entity Dropdown
            Box(modifier = Modifier.fillMaxWidth()) {
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                ) {
                    OutlinedTextField(
                        value = selectedEntity,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Type of Entity *") },
                        placeholder = { Text("Select entity type...") },
                        leadingIcon = { Icon(Icons.Default.Business, contentDescription = null) },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                            .fillMaxWidth()
                    )

                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        entityOptions.forEach { entity ->
                            DropdownMenuItem(
                                text = { Text(entity) },
                                onClick = {
                                    selectedEntity = entity
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }

            // 2. Name
            OutlinedTextField(
                value = messName,
                onValueChange = { messName = it },
                label = { Text("Mess / Organisation Name *") },
                leadingIcon = { Icon(Icons.Default.Business, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // 3. Username
            OutlinedTextField(
                value = username,
                onValueChange = { username = it.lowercase().trim() },
                label = { Text("Username *") },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                isError = !isUsernameValid,
                supportingText = {
                    Text(
                        text = if (!isUsernameValid) "6–15 lowercase chars, numbers, '.' or '_'"
                        else "6–15 lowercase letters, numbers, '_' or '.'",
                        color = if (!isUsernameValid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // 4. Password
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password *") },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                isError = !isPasswordValid,
                supportingText = {
                    if (!isPasswordValid) {
                        Text("At least 6 characters required", color = MaterialTheme.colorScheme.error)
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    val image = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(imageVector = image, contentDescription = "Toggle password visibility")
                    }
                }
            )

            // 5. Email
            OutlinedTextField(
                value = email,
                onValueChange = { email = it.trim() },
                label = { Text("Email Address *") },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                isError = !isEmailValid,
                supportingText = {
                    if (!isEmailValid) {
                        Text("Enter a valid email address", color = MaterialTheme.colorScheme.error)
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // 6. Additional Details Toggle Card
            Card(
                onClick = { showMoreFields = !showMoreFields },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Receipt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Additional Details (Optional)",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Checkbox(
                        checked = showMoreFields,
                        onCheckedChange = { showMoreFields = it }
                    )
                }
            }

            // Optional Fields Block
            AnimatedVisibility(visible = showMoreFields) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = gstin,
                        onValueChange = { gstin = it.uppercase().trim() },
                        label = { Text("GSTIN") },
                        leadingIcon = { Icon(Icons.Default.Receipt, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = pan,
                        onValueChange = { pan = it.uppercase().trim() },
                        label = { Text("PAN Number") },
                        leadingIcon = { Icon(Icons.Default.AccountBox, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Address") },
                        leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = mobile,
                        onValueChange = {
                            if (it.length <= 10 && it.all { char -> char.isDigit() }) mobile = it
                        },
                        label = { Text("Mobile Number") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        isError = !isMobileValid,
                        supportingText = {
                            if (!isMobileValid) Text("Mobile number must be 10 digits", color = MaterialTheme.colorScheme.error)
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = otherDetails,
                        onValueChange = { otherDetails = it },
                        label = { Text("Other Details") },
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Submit Button
            Button(
                onClick = { scope.launch { submitForm() } },
                enabled = !isLoading,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Create Account",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FlashingUpdateBanner(
    onUpdateClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "UpdateFlashTransition")

    val animatedColor by infiniteTransition.animateColor(
        initialValue = Color(0xFF00B0FF),
        targetValue = Color(0xFF80D8FF),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "FlashColorAnimation"
    )

    val animatedAlpha by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "FlashAlphaAnimation"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clickable { onUpdateClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = animatedColor.copy(alpha = animatedAlpha)),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "🚀",
                    fontSize = 22.sp,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Column {
                    Text(
                        text = "New Update Available!",
                        color = Color(0xFF002B49),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Tap to update to the latest version",
                        color = Color(0xFF004D40),
                        fontSize = 12.sp
                    )
                }
            }

            Button(
                onClick = onUpdateClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF002B49)),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "UPDATE",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun OfflineActionCard(
    title: String,
    subtitle: String,
    iconEmoji: String,
    badgeColor: Color,
    bgColor: Color,
    gradientColors: List<Color> = listOf(bgColor, Color(0xFFDBEAFE)),
    borderColors: List<Color> = listOf(badgeColor.copy(alpha = 0.45f), Color(0xFF93C5FD)),
    titleColor: Color = Color(0xFF0F172A),
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(15.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, Brush.horizontalGradient(borderColors)),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(gradientColors))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White.copy(alpha = 0.88f),
                shadowElevation = 1.dp,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(iconEmoji, fontSize = 18.sp)
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = titleColor
                )
                Text(
                    text = subtitle,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF475569)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.85f),
                shadowElevation = 1.dp,
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open $title",
                        tint = titleColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun OnlineGridCard(
    title: String,
    iconEmoji: String,
    bgColor: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(bgColor),
                contentAlignment = Alignment.Center
            ) {
                Text(iconEmoji, fontSize = 22.sp)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun HomeScreen(
    mealViewModel: MealViewModel,
    isUpdateAvailable: Boolean = false,
    isGoogleSignedIn: Boolean = false,
    showTrialBanner: Boolean = false,
    remainingTrialDays: Int = AppAccessManager.TRIAL_DURATION_DAYS,
    onSignInClick: () -> Unit = {},
    onTriggerUpdate: () -> Unit = {},
    onNavigate: (Class<*>) -> Unit,
    onRequireLogin: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showCalculator by remember { mutableStateOf(false) }
    var showEMI by remember { mutableStateOf(false) }
    var showOfflineSection by remember { mutableStateOf(true) }
    var showForgotDialog by remember { mutableStateOf(false) }
    val sharedPrefs = context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
    val token = sharedPrefs.getString("sessionId", null) ?: sharedPrefs.getString("sessionId1", null)
    val isLoggedIn = !token.isNullOrEmpty()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color(0xFFF8F9FA),
                drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
                modifier = Modifier.width(300.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFF3F51B5), Color(0xFF0288D1), Color(0xFF26A69A))
                            )
                        )
                        .padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(Color.White.copy(alpha = 0.25f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("📘", fontSize = 22.sp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                "Journal DayBook",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                "Quick Actions & Tools",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "NAVIGATION MENU",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Gray,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )

                if (isUpdateAvailable) {
                    NavigationDrawerItem(
                        label = { Text("Update Available!", fontWeight = FontWeight.Bold, color = Color(0xFF002B49)) },
                        icon = {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(Color(0xFF80D8FF), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("🚀", fontSize = 16.sp)
                            }
                        },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onTriggerUpdate()
                        },
                        colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color(0xFF00B0FF).copy(alpha = 0.25f)),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = Color.LightGray.copy(alpha = 0.5f))
                }

                NavigationDrawerItem(
                    label = { Text("My Account", fontWeight = FontWeight.SemiBold, fontSize = 15.sp) },
                    icon = {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(0xFFE0F2F1), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = Color(0xFF00796B))
                        }
                    },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onNavigate(MyAccountActivity::class.java)
                    },
                    colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )

                NavigationDrawerItem(
                    label = { Text("Backup to Drive", fontWeight = FontWeight.SemiBold, fontSize = 15.sp) },
                    icon = {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(0xFFE3F2FD), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color(0xFF1976D2))
                        }
                    },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onNavigate(GoogleSignInActivity::class.java)
                    },
                    colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )

                if (isGoogleSignedIn) {
                    NavigationDrawerItem(
                        label = {
                            Text(
                                "Delete Google Account",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                color = Color(0xFFC62828)
                            )
                        },
                        icon = {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(Color(0xFFFFEBEE), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFD32F2F))
                            }
                        },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            val intent = Intent(context, GoogleSignInActivity::class.java).apply {
                                putExtra("open_delete_dialog", true)
                            }
                            context.startActivity(intent)
                        },
                        colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                NavigationDrawerItem(
                    label = { Text("My Expenses", fontWeight = FontWeight.SemiBold, fontSize = 15.sp) },
                    icon = {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(0xFFFFF3E0), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Receipt, contentDescription = null, tint = Color(0xFFF57C00))
                        }
                    },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onNavigate(MealActivity::class.java)
                    },
                    colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )

                NavigationDrawerItem(
                    label = { Text("Monthly Report", fontWeight = FontWeight.SemiBold, fontSize = 15.sp) },
                    icon = {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(0xFFE1F5FE), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Analytics, contentDescription = null, tint = Color(0xFF0288D1))
                        }
                    },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        val intent = Intent(context, database.MealActivity::class.java).apply {
                            putExtra("route", "listwise")
                        }
                        context.startActivity(intent)
                    },
                    colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = Color.LightGray.copy(alpha = 0.5f))

                NavigationDrawerItem(
                    label = { Text("Calculator", fontWeight = FontWeight.SemiBold, fontSize = 15.sp) },
                    icon = {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(0xFFE8F5E9), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Calculate, contentDescription = null, tint = Color(0xFF388E3C))
                        }
                    },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        FloatingCalculatorState.show()
                    },
                    colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )

                NavigationDrawerItem(
                    label = { Text("Converter", fontWeight = FontWeight.SemiBold, fontSize = 15.sp) },
                    icon = {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(0xFFF3E5F5), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Analytics, contentDescription = null, tint = Color(0xFF7B1FA2))
                        }
                    },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        showEMI = true
                    },
                    colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )

                NavigationDrawerItem(
                    label = { Text("Help & Suggestions", fontWeight = FontWeight.SemiBold, fontSize = 15.sp) },
                    icon = {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(Color(0xFFE0F2FE), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, tint = Color(0xFF0284C7))
                        }
                    },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        openHelpAndSuggestionsEmail(context)
                    },
                    colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )

                Spacer(modifier = Modifier.weight(1f))

                // App Mode Switcher (Offline / Online) inside Side Drawer
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .fillMaxWidth()
                ) {
                    val activeBrush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFF0F4C81), Color(0xFF0288D1))
                    )
                    Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "WORKSPACE MODE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = Color(0xFF64748B),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .then(
                                        if (showOfflineSection) Modifier.background(activeBrush)
                                        else Modifier.background(Color(0xFFF1F5F9))
                                    )
                                    .clickable {
                                        showOfflineSection = true
                                        scope.launch { drawerState.close() }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "📱 Offline",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (showOfflineSection) Color.White else Color(0xFF475569)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .then(
                                        if (!showOfflineSection) Modifier.background(activeBrush)
                                        else Modifier.background(Color(0xFFF1F5F9))
                                    )
                                    .clickable {
                                        showOfflineSection = false
                                        scope.launch { drawerState.close() }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "🌐 Online",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (!showOfflineSection) Color.White else Color(0xFF475569)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFFDEFF6), Color(0xFFF6F5FF), Color(0xFFEAF4FF))
                    )
                )
                .windowInsetsPadding(WindowInsets.safeDrawing),
            containerColor = Color.Transparent,
            topBar = {
                @OptIn(ExperimentalMaterial3Api::class)
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Journal DayBook",
                                color = Color(0xFF0F172A),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp
                            )
                            Text(
                                text = "Smart Expense & Ledger Suite",
                                color = Color(0xFF64748B),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    },
                    navigationIcon = {
                        Box(
                            modifier = Modifier
                                .padding(start = 12.dp)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    brush = Brush.linearGradient(
                                        colors = listOf(Color(0xFFEC4899), Color(0xFF3B82F6))
                                    )
                                )
                                .clickable { scope.launch { drawerState.open() } },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Open Side Menu",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    },
                    actions = {
                        Box(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFE0F2FE))
                                .clickable { FloatingCalculatorState.show() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = "Quick Calculator",
                                tint = Color(0xFF0284C7),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFEAF4FF).copy(alpha = 0.92f))
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BannerAdView()
                }
            }
        ) { padding ->

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 14.dp)
            ) {
                // Active Smart Note Alarm Stop Banner
                database.ActiveNoteAlarmBanner()

                // Flashing Light Blue Update Banner
                if (isUpdateAvailable) {
                    FlashingUpdateBanner(onUpdateClick = onTriggerUpdate)
                }

                // 30-Day Trial Countdown Banner (shown when using Home without Google Sign-In)
                if (showTrialBanner) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TrialStatusBanner(
                        remainingDays = remainingTrialDays,
                        onSignInClick = onSignInClick
                    )
                }

                // Mode switcher moved into side drawer for more homepage space (defaults to Offline Mode)

                Spacer(modifier = Modifier.height(10.dp))

                if (!showOfflineSection) {
                    // Online Section
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val username = sharedPrefs.getString("username", "User")
                        if (!isLoggedIn) {
                            SignupForm()
                        } else {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val intent = Intent(context, UserDetailsActivity::class.java)
                                        context.startActivity(intent)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(Color(0xFF0F2942), Color(0xFF1565C0))
                                            )
                                        )
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.White.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("👤", fontSize = 22.sp)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Welcome back,", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                                        Text("$username!", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            "Account ›",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Bottom Row: Forgot Password + Login/Logout
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { showForgotDialog = true }) {
                                Text("Forgot Password?", color = Color(0xFF1E88E5), fontWeight = FontWeight.SemiBold)
                            }
                            LoginLogoutButton()
                        }

                        // Online buttons grid below form
                        val onlineButtons = listOf(
                            HomeButton("+ Expenses", "➕", Color(0xFFEB940F), Color(0xFFFFF3E0)) {
                                if (isLoggedIn) onNavigate(MainActivity::class.java)
                                else onRequireLogin("MainActivity")
                            },
                            HomeButton("+ Member", "👥", Color.Gray, Color(0xFFF1F5F9)) {
                                if (isLoggedIn) onNavigate(NameActivityAPI::class.java)
                                else onRequireLogin("NameActivityAPI")
                            },
                            HomeButton("All Reports", "📄", Color.Green, Color(0xFFE8F5E9)) {
                                if (isLoggedIn) onNavigate(Details::class.java)
                                else onRequireLogin("Details")
                            },
                            HomeButton("Notes", "📝", Color.Red, Color(0xFFFFEBEE)) {
                                if (isLoggedIn) onNavigate(ChatActivity::class.java)
                                else onRequireLogin("ChatActivity")
                            },
                            HomeButton("Calculator", "🧮", Color(0xFFADD8E6), Color(0xFFE0F7FA)) { FloatingCalculatorState.show() },
                            HomeButton("Converter", "📊", Color(0xFF03A9F4), Color(0xFFF3E5F5)) { showEMI = true }
                        )

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                        ) {
                            items(onlineButtons) { btn ->
                                OnlineGridCard(
                                    title = btn.text,
                                    iconEmoji = btn.iconEmoji,
                                    bgColor = btn.bgColor,
                                    onClick = btn.onClick
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HelpAndSuggestionCard()
                    }
                } else {
                    // Offline Section
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 300.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Hero Workspace Summary Card
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(Color(0xFF0F2942), Color(0xFF1565C0), Color(0xFF0D9488))
                                        )
                                    )
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Offline Workspace",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Fast local ledger, loans, notes & calculators",
                                        fontSize = 11.5.sp,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.2f),
                                    modifier = Modifier.clickable { onNavigate(GoogleSignInActivity::class.java) }
                                ) {
                                    Text(
                                        text = "☁️ Sync",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "QUICK TOOLS & LEDGERS",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = Color(0xFF64748B),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp, start = 4.dp)
                        )

                        OfflineActionCard(
                            title = "My Expenses Dashboard",
                            subtitle = "Manage Offline Members & Expenditures",
                            iconEmoji = "💸",
                            badgeColor = Color(0xFFDB2777),
                            bgColor = Color(0xFFFCE7F3),
                            gradientColors = listOf(Color(0xFFFCE7F3), Color(0xFFDBEAFE)),
                            borderColors = listOf(Color(0xFFF9A8D4), Color(0xFF93C5FD)),
                            titleColor = Color(0xFF1E3A8A),
                            onClick = { onNavigate(MealActivity::class.java) }
                        )

                        OfflineActionCard(
                            title = "Loan Account & Collections",
                            subtitle = "Track Offline Loans Given, Repayments & Reminders",
                            iconEmoji = "🤝",
                            badgeColor = Color(0xFF2563EB),
                            bgColor = Color(0xFFE0F2FE),
                            gradientColors = listOf(Color(0xFFE0F2FE), Color(0xFFF3E8FF)),
                            borderColors = listOf(Color(0xFF7DD3FC), Color(0xFFD8B4FE)),
                            titleColor = Color(0xFF312E81),
                            onClick = { onNavigate(LoanActivity::class.java) }
                        )

                        OfflineActionCard(
                            title = "Smart Notes & Reminders",
                            subtitle = "Date Filtered Notes with Google Drive Auto-Sync",
                            iconEmoji = "📝",
                            badgeColor = Color(0xFF7C3AED),
                            bgColor = Color(0xFFEDE9FE),
                            gradientColors = listOf(Color(0xFFEDE9FE), Color(0xFFFCE7F3)),
                            borderColors = listOf(Color(0xFFC4B5FD), Color(0xFFF9A8D4)),
                            titleColor = Color(0xFF831843),
                            onClick = {
                                val intent = Intent(context, database.MealActivity::class.java).apply {
                                    putExtra("route", "smart_note")
                                }
                                context.startActivity(intent)
                            }
                        )

                        OfflineActionCard(
                            title = "Notes & Expense Calendar",
                            subtitle = "View Notes & Transactions Date-Wise on Calendar",
                            iconEmoji = "📅",
                            badgeColor = Color(0xFF0284C7),
                            bgColor = Color(0xFFCCFBF1),
                            gradientColors = listOf(Color(0xFFCCFBF1), Color(0xFFDBEAFE)),
                            borderColors = listOf(Color(0xFF5EEAD4), Color(0xFF93C5FD)),
                            titleColor = Color(0xFF0F4C81),
                            onClick = {
                                val intent = Intent(context, database.MealActivity::class.java).apply {
                                    putExtra("route", "calendar")
                                }
                                context.startActivity(intent)
                            }
                        )

                        OfflineActionCard(
                            title = "PRO Calculator & Converter",
                            subtitle = "EMI, SIP, SI & CI, Age & Unit Tools",
                            iconEmoji = "📊",
                            badgeColor = Color(0xFF4F46E5),
                            bgColor = Color(0xFFFFE4E6),
                            gradientColors = listOf(Color(0xFFFFE4E6), Color(0xFFE0E7FF)),
                            borderColors = listOf(Color(0xFFFDA4AF), Color(0xFFA5B4FC)),
                            titleColor = Color(0xFF3730A3),
                            onClick = { showEMI = true }
                        )

                        // Smart AI Math Expression Box (Just below PRO Calculator & Converter)
                        SmartMathCalculationBoxHome(mealViewModel = mealViewModel)

                        Spacer(modifier = Modifier.height(6.dp))

                        val mealList by mealViewModel.allMeals1.observeAsState(emptyList())
                        if (mealList.isNotEmpty()) {
                            MealPieChart1(viewModel = mealViewModel)
                        } else {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("📊", fontSize = 32.sp)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            "No Expense Data Yet",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = Color(0xFF334155)
                                        )
                                        Text(
                                            "Add transactions in My Expenses to see pie chart",
                                            fontSize = 12.sp,
                                            color = Color(0xFF64748B)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HelpAndSuggestionCard()
                    }
                }
            }
        }
    }

    BackHandler(enabled = showEMI) {
        showEMI = false
    }

    GlobalCalculatorOverlay()
    if (showEMI) EMICalculatorPage(onBack = { showEMI = false })
    if (showForgotDialog) ForgotPassword(onDismiss = { showForgotDialog = false })
}

private fun openHelpAndSuggestionsEmail(context: Context) {
    try {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:kushal.dan@gmail.com")
            putExtra(Intent.EXTRA_SUBJECT, "Journal DayBook - Help & Suggestion")
            putExtra(Intent.EXTRA_TEXT, "Hello Kushal,\n\nI have the following query / suggestion regarding Journal DayBook:\n\n")
        }
        context.startActivity(Intent.createChooser(intent, "Send Email via..."))
    } catch (_: Exception) {
        Toast.makeText(context, "No email client found on device", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun HelpAndSuggestionCard() {
    val context = LocalContext.current

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { openHelpAndSuggestionsEmail(context) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Line 1: Header Title & Support Badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("💡", fontSize = 18.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Help & Suggestions",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color(0xFF0F172A)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFE0F2FE)
                ) {
                    Text(
                        text = "Support",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0284C7),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Line 2: Subtitle Description
            Text(
                text = "Have questions, feedback, or feature ideas? Send your thoughts directly.",
                fontSize = 12.sp,
                color = Color(0xFF64748B),
                maxLines = 2
            )

            // Line 3: Direct Email Action
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Text("✉️", fontSize = 13.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Send Email to Journal DayBook",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1565C0)
                )
            }
        }
    }
}

@Composable
private fun SmartMathCalculationBoxHome(mealViewModel: MealViewModel) {
    SmartMathCalculationBoxShared(mealViewModel = mealViewModel)
}

@Composable
internal fun SmartMathCalculationBoxShared(
    mealViewModel: MealViewModel,
    title: String = "Smart AI Calculator",
    cardBg: Color = Color.White,
    borderColor: Color = Color(0xFFE2E8F0),
    accentColor: Color = Color(0xFF1565C0),
    digitBg: Color = Color(0xFFECEFF1),
    digitTextColor: Color = Color(0xFF263238)
) {
    val context = LocalContext.current
    var mathInput by remember { mutableStateOf("") }
    var showKeypad by remember { mutableStateOf(false) }
    var isFullScreen by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var justEvaluated by remember { mutableStateOf(false) }
    var lastEvaluatedResult by remember { mutableStateOf<Double?>(null) }
    var pendingSteps by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingLastResult by remember { mutableStateOf<Double?>(null) }

    val memoryValueState = mealViewModel.calculatorMemoryValue.collectAsState(initial = 0.0)
    val memoryValue = memoryValueState.value
    val memoryHistory by mealViewModel.calculatorHistory.collectAsState(initial = emptyList())

    val evalResult = remember(mathInput) {
        if (mathInput.isBlank()) null else database.evaluateMathExpression(mathInput)
    }

    fun currentEvalResult(): Double? {
        val trimmed = mathInput.trim()
        return if (trimmed.isEmpty()) null else database.evaluateMathExpression(trimmed)
    }

    fun handleMemoryAdd() {
        val value = currentEvalResult() ?: return
        mealViewModel.addToCalculatorMemory(value, context)
        Toast.makeText(context, "M+ (${formatCalcNumber(value)}) saved", Toast.LENGTH_SHORT).show()
    }

    fun handleMemorySubtract() {
        val value = currentEvalResult() ?: return
        mealViewModel.addToCalculatorMemory(-value, context)
        Toast.makeText(context, "M- (${formatCalcNumber(value)}) saved", Toast.LENGTH_SHORT).show()
    }

    fun handleMemoryRecall() {
        val formatted = formatCalcNumber(memoryValueState.value)
        mathInput = appendValueToExpression(mathInput, formatted)
        justEvaluated = false
    }

    fun handleMemoryClear() {
        mealViewModel.clearCalculatorMemory(context)
        Toast.makeText(context, "Memory cleared", Toast.LENGTH_SHORT).show()
    }

    fun handleSaveToHistory() {
        val stepsToSave = pendingSteps.toMutableList()
        var finalResult = pendingLastResult
        val trimmed = mathInput.trim()
        if (trimmed.isNotEmpty()) {
            val currentVal = database.evaluateMathExpression(trimmed)
            if (currentVal != null) {
                val formatted = formatCalcNumber(currentVal)
                if (!justEvaluated && trimmed != formatted) {
                    stepsToSave.add("$trimmed=$formatted")
                }
                finalResult = currentVal
            }
        }
        val resultToStore = finalResult ?: return
        if (stepsToSave.isEmpty()) {
            val fallbackExpr = if (trimmed.isNotEmpty()) trimmed else formatCalcNumber(resultToStore)
            stepsToSave.add("$fallbackExpr=${formatCalcNumber(resultToStore)}")
        }
        mealViewModel.saveCalculatorEntry(stepsToSave.joinToString("\n"), resultToStore, context)
        val count = stepsToSave.size
        pendingSteps = emptyList()
        pendingLastResult = null
        Toast.makeText(
            context,
            if (count == 1) "Saved 1 step to history" else "Saved $count steps to history",
            Toast.LENGTH_SHORT
        ).show()
    }

    fun handleEquals() {
        val trimmed = mathInput.trim()
        if (trimmed.isEmpty()) return
        val value = database.evaluateMathExpression(trimmed) ?: return
        val formattedResult = formatCalcNumber(value)
        // Record step in memory buffer only — DB save happens when user taps Save
        if (!justEvaluated && trimmed != formattedResult) {
            pendingSteps = pendingSteps + "$trimmed=$formattedResult"
        }
        pendingLastResult = value
        mathInput = formattedResult
        lastEvaluatedResult = value
        justEvaluated = true
    }

    fun handleKeyInput(key: String) {
        val isMathSign = key in listOf("+", "-", "*", "/", "%", "x²", "√")
        if (isMathSign) {
            val base = if (justEvaluated && lastEvaluatedResult != null) {
                formatCalcNumber(lastEvaluatedResult!!)
            } else {
                mathInput
            }
            mathInput = when (key) {
                "x²" -> applySquareKey(base)
                "√" -> applySqrtKey(base)
                else -> base + key
            }
        } else if (justEvaluated) {
            // Start a fresh number instead of concatenating onto the evaluated result
            mathInput = if (key == ".") "0." else key
        } else {
            mathInput += key
        }
        justEvaluated = false
    }

    fun handleTextInputChange(newText: String) {
        if (justEvaluated && lastEvaluatedResult != null &&
            newText.length == mathInput.length + 1 &&
            newText.startsWith(mathInput)
        ) {
            val ch = newText.last()
            mathInput = when {
                ch in listOf('+', '-', '*', '/', '%', '²') -> formatCalcNumber(lastEvaluatedResult!!) + ch
                ch == '.' -> "0."
                ch.isDigit() || ch == '(' -> ch.toString()
                else -> newText
            }
        } else {
            mathInput = newText
        }
        justEvaluated = false
    }

    fun handleClear() {
        mathInput = ""
        justEvaluated = false
        lastEvaluatedResult = null
    }

    fun handleBackspace() {
        if (mathInput.isNotEmpty()) {
            mathInput = mathInput.dropLast(1)
        }
        justEvaluated = false
    }

    if (showHistoryDialog) {
        CalculatorMemoryHistoryDialog(
            memoryValue = memoryValue,
            history = memoryHistory,
            onRecallMemory = {
                handleMemoryRecall()
                showHistoryDialog = false
            },
            onClearMemory = { handleMemoryClear() },
            onSelectHistory = { entry ->
                // Recall only the saved result of the selected historical calculation
                val formatted = formatCalcNumber(entry.result)
                mathInput = formatted
                lastEvaluatedResult = entry.result
                justEvaluated = true
                showHistoryDialog = false
            },
            onDeleteHistory = { entry -> mealViewModel.deleteCalculatorEntry(entry) },
            onClearHistory = { mealViewModel.clearCalculatorHistory() },
            onDismiss = { showHistoryDialog = false }
        )
    }

    if (isFullScreen) {
        FullScreenSmartCalculatorDialog(
            mathInput = mathInput,
            evalResult = evalResult,
            memoryValue = memoryValue,
            historyCount = memoryHistory.size,
            pendingStepsCount = pendingSteps.size,
            onKeyInput = { handleKeyInput(it) },
            onBackspace = { handleBackspace() },
            onClear = { handleClear() },
            onEquals = { handleEquals() },
            onMemoryAdd = { handleMemoryAdd() },
            onMemorySubtract = { handleMemorySubtract() },
            onMemoryRecall = { handleMemoryRecall() },
            onMemoryClear = { handleMemoryClear() },
            onSaveHistory = { handleSaveToHistory() },
            onOpenHistory = { showHistoryDialog = true },
            onMinimize = { isFullScreen = false }
        )
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Text("🤖 ", fontSize = 16.sp)
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFF3E5F5),
                        modifier = Modifier.clickable { showHistoryDialog = true }
                    ) {
                        Text(
                            text = "📜 ${memoryHistory.size}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF7B1FA2),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFE3F2FD),
                        modifier = Modifier.clickable { isFullScreen = true }
                    ) {
                        Text(
                            text = "⛶ Full",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1565C0),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }

                    Text(
                        text = if (showKeypad) "⌨️ ▴" else "⌨️ ▾",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        modifier = Modifier.clickable { showKeypad = !showKeypad }
                    )

                    if (mathInput.isNotEmpty()) {
                        Text(
                            text = "Clear",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD32F2F),
                            modifier = Modifier.clickable { handleClear() }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Supports +, -, ×, ÷, x², √ & DB Memory",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
                if (memoryValue != 0.0) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFE8F5E9),
                        modifier = Modifier.clickable { handleMemoryRecall() }
                    ) {
                        Text(
                            text = "M: ${formatCalcNumber(memoryValue)}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2E7D32),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = mathInput,
                    onValueChange = { handleTextInputChange(it) },
                    placeholder = { Text("e.g. 50+25² or √144", fontSize = 12.sp) },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF002B49)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (evalResult != null) Color(0xFF2E7D32) else Color(0xFF1565C0),
                    modifier = Modifier.clickable(enabled = evalResult != null) { handleEquals() }
                ) {
                    Text(
                        text = when {
                            evalResult != null -> "= ${database.formatCurrency(evalResult)}"
                            isIncompleteMathExpression(mathInput) -> "= ..."
                            mathInput.isNotBlank() -> "Err"
                            else -> "= Result"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                    )
                }

                if (evalResult != null || pendingSteps.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFEDE7F6),
                        modifier = Modifier.clickable { handleSaveToHistory() }
                    ) {
                        Text(
                            text = if (pendingSteps.isNotEmpty()) "💾 ${pendingSteps.size}" else "💾",
                            fontSize = if (pendingSteps.isNotEmpty()) 13.sp else 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF6A1B9A),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            if (showKeypad) {
                Spacer(modifier = Modifier.height(8.dp))
                SmartMathKeypadHome(
                    canEvaluate = evalResult != null,
                    digitBg = digitBg,
                    digitTextColor = digitTextColor,
                    onKeyClick = { handleKeyInput(it) },
                    onBackspace = { handleBackspace() },
                    onClear = { handleClear() },
                    onEquals = { handleEquals() },
                    onMemoryAdd = { handleMemoryAdd() },
                    onMemorySubtract = { handleMemorySubtract() },
                    onMemoryRecall = { handleMemoryRecall() },
                    onMemoryClear = { handleMemoryClear() }
                )
            }
        }
    }
}

@Composable
private fun SmartMathKeypadHome(
    canEvaluate: Boolean,
    digitBg: Color = Color(0xFFECEFF1),
    digitTextColor: Color = Color(0xFF263238),
    onKeyClick: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onEquals: () -> Unit,
    onMemoryAdd: () -> Unit,
    onMemorySubtract: () -> Unit,
    onMemoryRecall: () -> Unit,
    onMemoryClear: () -> Unit
) {
    val utilityRow = listOf("M+", "M-", "MR", "MC", "(", ")", "⌫")
    val keys = listOf(
        listOf("C", "x²", "√", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "+"),
        listOf("%", "0", ".", "=")
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            utilityRow.forEach { util ->
                val isBackspace = util == "⌫"
                val enabled = if (util in listOf("M+", "M-")) canEvaluate else true
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (isBackspace) Color(0xFFFFEBEE) else Color(0xFFE0F2FE),
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clickable(enabled = enabled) {
                            when (util) {
                                "M+" -> onMemoryAdd()
                                "M-" -> onMemorySubtract()
                                "MR" -> onMemoryRecall()
                                "MC" -> onMemoryClear()
                                "⌫" -> onBackspace()
                                else -> onKeyClick(util)
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = util,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (!enabled) Color(0xFF94A3B8) else if (isBackspace) Color(0xFFD32F2F) else Color(0xFF0369A1)
                        )
                    }
                }
            }
        }

        keys.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                row.forEach { key ->
                    val isOperator = key in listOf("÷", "×", "-", "+", "%")
                    val isFunc = key in listOf("x²", "√")
                    val isEquals = key == "="
                    val btnBg = when {
                        key == "C" -> Color(0xFFD32F2F)
                        isEquals -> if (canEvaluate) Color(0xFF2E7D32) else Color(0xFF90A4AE)
                        isOperator -> Color(0xFF1565C0)
                        isFunc -> Color(0xFF7B1FA2)
                        else -> digitBg
                    }
                    val btnTextColor = when {
                        key == "C" || isEquals || isOperator || isFunc -> Color.White
                        else -> digitTextColor
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = btnBg,
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clickable(enabled = if (isEquals) canEvaluate else true) {
                                when (key) {
                                    "C" -> onClear()
                                    "=" -> onEquals()
                                    "÷" -> onKeyClick("/")
                                    "×" -> onKeyClick("*")
                                    else -> onKeyClick(key)
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = key,
                                fontSize = if (isEquals) 18.sp else 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = btnTextColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FullScreenSmartCalculatorDialog(
    mathInput: String,
    evalResult: Double?,
    memoryValue: Double,
    historyCount: Int,
    pendingStepsCount: Int,
    onKeyInput: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onEquals: () -> Unit,
    onMemoryAdd: () -> Unit,
    onMemorySubtract: () -> Unit,
    onMemoryRecall: () -> Unit,
    onMemoryClear: () -> Unit,
    onSaveHistory: () -> Unit,
    onOpenHistory: () -> Unit,
    onMinimize: () -> Unit
) {
    val memoryStrip = listOf("M+", "M-", "MR", "MC", "(", ")", "⌫")
    val rows = listOf(
        listOf("C", "x²", "√", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "+"),
        listOf("%", "0", ".", "=")
    )

    Dialog(
        onDismissRequest = onMinimize,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            color = Color(0xFFF4F6F9)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🤖 ", fontSize = 20.sp)
                            Text(
                                text = "Smart AI Calculator",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0D47A1)
                            )
                        }
                        if (memoryValue != 0.0) {
                            Text(
                                text = "Memory: ${formatCalcNumber(memoryValue)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF2E7D32)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF3E5F5),
                            modifier = Modifier.clickable { onOpenHistory() }
                        ) {
                            Text(
                                text = "📜 $historyCount",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF7B1FA2),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFE3F2FD),
                            modifier = Modifier.clickable { onMinimize() }
                        ) {
                            Text(
                                text = "✕ Minimize",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1565C0),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Display Card (Multi-line, auto-sizing & vertically scrollable for long expressions)
                val exprScrollState = rememberScrollState()
                LaunchedEffect(mathInput) {
                    exprScrollState.animateScrollTo(exprScrollState.maxValue)
                }
                val exprFontSize = when {
                    mathInput.length <= 16 -> 30.sp
                    mathInput.length <= 32 -> 24.sp
                    mathInput.length <= 55 -> 20.sp
                    else -> 17.sp
                }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 96.dp, max = 180.dp)
                                .verticalScroll(exprScrollState),
                            contentAlignment = Alignment.BottomEnd
                        ) {
                            Text(
                                text = mathInput.ifBlank { "0" },
                                fontSize = exprFontSize,
                                lineHeight = exprFontSize * 1.25f,
                                fontWeight = FontWeight.Medium,
                                color = if (mathInput.isBlank()) Color.LightGray else Color(0xFF263238),
                                textAlign = TextAlign.End,
                                softWrap = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = Color(0xFFECEFF1))
                        Spacer(modifier = Modifier.height(10.dp))

                        val isIncomplete = isIncompleteMathExpression(mathInput)
                        val resultText = when {
                            evalResult != null -> "= ${database.formatCurrency(evalResult)}"
                            isIncomplete -> "..."
                            mathInput.isNotBlank() -> "Invalid expression"
                            else -> "= 0"
                        }
                        val resultFontSize = when {
                            resultText.length <= 13 -> 34.sp
                            resultText.length <= 18 -> 27.sp
                            else -> 22.sp
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (evalResult != null || pendingStepsCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFEDE7F6),
                                    modifier = Modifier.clickable { onSaveHistory() }
                                ) {
                                    Text(
                                        text = if (pendingStepsCount > 0) "💾 Save ($pendingStepsCount)" else "💾 Save",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF6A1B9A),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.width(1.dp))
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = resultText,
                                fontSize = resultFontSize,
                                fontWeight = FontWeight.ExtraBold,
                                color = when {
                                    evalResult != null -> Color(0xFF2E7D32)
                                    isIncomplete -> Color(0xFF90A4AE)
                                    mathInput.isNotBlank() -> Color(0xFFD32F2F)
                                    else -> Color(0xFF90A4AE)
                                },
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState())
                            )
                        }
                    }
                }

                // Memory & Parentheses Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    memoryStrip.forEach { key ->
                        val isMemoryOp = key.startsWith("M")
                        val isBackspace = key == "⌫"
                        val enabled = if (key in listOf("M+", "M-")) evalResult != null else true
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                isBackspace -> Color(0xFFFFEBEE)
                                isMemoryOp -> Color(0xFFE0F2FE)
                                else -> Color(0xFFF3E5F5)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clickable(enabled = enabled) {
                                    when (key) {
                                        "M+" -> onMemoryAdd()
                                        "M-" -> onMemorySubtract()
                                        "MR" -> onMemoryRecall()
                                        "MC" -> onMemoryClear()
                                        "⌫" -> onBackspace()
                                        else -> onKeyInput(key)
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = key,
                                    fontSize = if (isBackspace) 18.sp else 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        !enabled -> Color(0xFF94A3B8)
                                        isBackspace -> Color(0xFFD32F2F)
                                        isMemoryOp -> Color(0xFF0369A1)
                                        else -> Color(0xFF7B1FA2)
                                    }
                                )
                            }
                        }
                    }
                }

                // Normal Calculator Keypad
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            row.forEach { key ->
                                val isClear = key == "C"
                                val isEquals = key == "="
                                val isOperator = key in listOf("÷", "×", "-", "+", "%")
                                val isFunc = key in listOf("x²", "√")

                                val btnBg = when {
                                    isClear -> Color(0xFFD32F2F)
                                    isEquals -> if (evalResult != null) Color(0xFF2E7D32) else Color(0xFF90A4AE)
                                    isOperator -> Color(0xFFE3F2FD)
                                    isFunc -> Color(0xFFF3E5F5)
                                    else -> Color.White
                                }
                                val btnTextColor = when {
                                    isClear || isEquals -> Color.White
                                    isOperator -> Color(0xFF1565C0)
                                    isFunc -> Color(0xFF7B1FA2)
                                    else -> Color(0xFF002B49)
                                }
                                val fontSize = when {
                                    isEquals -> 30.sp
                                    isOperator || isClear -> 25.sp
                                    isFunc -> 22.sp
                                    else -> 26.sp
                                }

                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = btnBg,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .clickable(enabled = if (isEquals) evalResult != null else true) {
                                            when (key) {
                                                "C" -> onClear()
                                                "=" -> onEquals()
                                                "÷" -> onKeyInput("/")
                                                "×" -> onKeyInput("*")
                                                else -> onKeyInput(key)
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = key,
                                            fontSize = fontSize,
                                            fontWeight = FontWeight.Bold,
                                            color = btnTextColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalculatorMemoryHistoryDialog(
    memoryValue: Double,
    history: List<database.CalculatorMemory>,
    onRecallMemory: () -> Unit,
    onClearMemory: () -> Unit,
    onSelectHistory: (database.CalculatorMemory) -> Unit,
    onDeleteHistory: (database.CalculatorMemory) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val timeFormatter = remember { java.text.SimpleDateFormat("dd MMM, hh:mm a", java.util.Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "📜 Calculator Memory (DB)",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Color(0xFF0D47A1)
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFE8F5E9),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Stored Register (M)", fontSize = 11.sp, color = Color(0xFF2E7D32))
                            Text(
                                text = formatCalcNumber(memoryValue),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1B5E20)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = onRecallMemory) {
                                Text("Recall", fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = onClearMemory) {
                                Text("MC", color = Color(0xFFD32F2F), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (history.isEmpty()) {
                    Text(
                        "No saved calculations yet. Tap 💾 on any result to save it to the database.",
                        fontSize = 13.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(history, key = { it.id }) { entry ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectHistory(entry) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.expression,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF334155)
                                        )
                                        Text(
                                            text = "= ${database.formatCurrency(entry.result)}",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF2E7D32)
                                        )
                                        Text(
                                            text = timeFormatter.format(java.util.Date(entry.updatedAt)),
                                            fontSize = 10.sp,
                                            color = Color.Gray
                                        )
                                    }
                                    IconButton(onClick = { onDeleteHistory(entry) }) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete entry",
                                            tint = Color(0xFFD32F2F),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
        dismissButton = {
            if (history.isNotEmpty()) {
                TextButton(onClick = onClearHistory) {
                    Text("Clear All", color = Color(0xFFD32F2F))
                }
            }
        }
    )
}

private fun formatCalcNumber(value: Double): String {
    return if (value % 1.0 == 0.0 && value <= Long.MAX_VALUE && value >= Long.MIN_VALUE) {
        value.toLong().toString()
    } else {
        String.format(java.util.Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
    }
}

private fun appendValueToExpression(expr: String, valueStr: String): String {
    if (expr.isEmpty()) return valueStr
    val last = expr.trimEnd().lastOrNull() ?: return valueStr
    return if (last.isDigit() || last == ')' || last == '²' || last == '.') {
        "$expr*$valueStr"
    } else {
        "$expr$valueStr"
    }
}

private fun applySquareKey(expr: String): String {
    if (expr.isEmpty()) return expr
    val last = expr.trimEnd().lastOrNull() ?: return expr
    return if (last.isDigit() || last == ')' || last == '²') {
        "$expr²"
    } else {
        expr
    }
}

private fun applySqrtKey(expr: String): String {
    if (expr.isEmpty()) return "√"
    val last = expr.trimEnd().lastOrNull() ?: return "√"
    return if (last.isDigit() || last == ')' || last == '²') {
        "$expr*√"
    } else {
        "${expr}√"
    }
}

private fun isIncompleteMathExpression(expr: String): Boolean {
    val trimmed = expr.trimEnd()
    if (trimmed.isEmpty()) return false
    if (trimmed.last() in listOf('+', '-', '*', '/', '(', '.', '^', '√')) return true
    return trimmed.count { it == '(' } > trimmed.count { it == ')' }
}

