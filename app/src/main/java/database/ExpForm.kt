@file:Suppress("NULLABILITY_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")

package database

import android.app.DatePickerDialog
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.edit
import com.kushal.mealapp.BannerAdView
import com.kushal.mealapp.DriveBackupManager
import com.kushal.mealapp.FloatingCalculatorState
import com.kushal.mealapp.GlobalCalculatorOverlay
import java.text.SimpleDateFormat
import java.util.*

private const val EXP_FORM_PREFS = "meal_prefs"
private const val KEY_LAST_PERSONAL_ACCOUNT = "last_selected_personal_account"
private const val KEY_LAST_SELECTED_DATE = "last_selected_date"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpForm(
    viewModel: MealViewModel,
    onNavigateToAddMember: () -> Unit = {},
    onSaveComplete: () -> Unit = {}
) {
    val context = LocalContext.current
    val formPrefs = remember(context) {
        context.getSharedPreferences(EXP_FORM_PREFS, Context.MODE_PRIVATE)
    }

    val membersState by viewModel.allMembers.collectAsState(initial = null)
    val allMembers = membersState ?: emptyList()
    val personalAccounts = remember(allMembers) {
        allMembers.filter { it.type == "Personal Account" }
    }
    val isMembersLoaded = membersState != null
    val allMeals1 by viewModel.allMeals1.observeAsState(emptyList())

    var showNoMemberDialog by remember { mutableStateOf(false) }
    var showQuickMemberDialog by remember { mutableStateOf(false) }

    LaunchedEffect(membersState) {
        if (membersState != null && personalAccounts.isEmpty()) {
            showNoMemberDialog = true
        }
    }

    // Form Mode: "Regular Expenditure", "Money Transfer", or "Receipt"
    var formMode by remember { mutableStateOf("Regular Expenditure") }
    val formModes = listOf("Regular Expenditure", "Money Transfer", "Receipt")

    // --- Regular Expenditure States ---
    // Keep the selected Personal Account fixed across entries until explicitly changed
    var selectedName by remember {
        mutableStateOf(formPrefs.getString(KEY_LAST_PERSONAL_ACCOUNT, "") ?: "")
    }
    var selectedItem by remember { mutableStateOf("") }
    var expenditure by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var meal by remember { mutableIntStateOf(0) }

    LaunchedEffect(personalAccounts, isMembersLoaded) {
        if (isMembersLoaded && selectedName.isNotBlank() && personalAccounts.none { it.name == selectedName }) {
            selectedName = ""
            formPrefs.edit { remove(KEY_LAST_PERSONAL_ACCOUNT) }
        }
    }

    // --- Money Transfer States ---
    var fromAccount by remember { mutableStateOf("") }
    var toAccount by remember { mutableStateOf("") }
    var transferAmount by remember { mutableStateOf("") }
    var transferRemark by remember { mutableStateOf("") }

    // --- Receipt States ---
    var selectedReceiptCategory by remember { mutableStateOf("") }
    var expandedReceiptCategory by remember { mutableStateOf(false) }

    // Dropdown expansion states
    var expandedCategory by remember { mutableStateOf(false) }
    var expandedName by remember { mutableStateOf(false) }
    var expandedFromAccount by remember { mutableStateOf(false) }
    var expandedToAccount by remember { mutableStateOf(false) }

    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }

    // Common Date States (Remains on the chosen date until explicitly changed)
    val initialDate = remember {
        val savedDateStr = formPrefs.getString(KEY_LAST_SELECTED_DATE, null)
        savedDateStr?.let { runCatching { dateFormat.parse(it) }.getOrNull() } ?: Date()
    }
    var date by remember { mutableStateOf<Date?>(initialDate) }
    var dateInput by remember { mutableStateOf(dateFormat.format(initialDate)) }

    fun updateSelectedDate(selected: Date) {
        date = selected
        val formatted = dateFormat.format(selected)
        dateInput = formatted
        formPrefs.edit { putString(KEY_LAST_SELECTED_DATE, formatted) }
    }

    fun stepDate(offsetDays: Int) {
        val cal = Calendar.getInstance()
        (date ?: Date()).let { cal.time = it }
        cal.add(Calendar.DAY_OF_MONTH, offsetDays)
        updateSelectedDate(cal.time)
    }

    fun setTodayDate() {
        updateSelectedDate(Date())
    }

    fun openDatePicker() {
        val calendar = Calendar.getInstance()
        date?.let { calendar.time = it }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val selectedDate = Calendar.getInstance().apply {
                    set(year, month, dayOfMonth)
                }.time
                updateSelectedDate(selectedDate)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    // Default expenditure categories plus any custom categories saved previously
    val defaultCategories = listOf("Vegetable", "Grocery", "Admin", "Travel", "Education")
    val dynamicCategories by remember(allMeals1) {
        derivedStateOf {
            val customFromDb = allMeals1.map { it.item.trim() }
                .filter {
                    it.isNotBlank() &&
                        !it.equals("Other", ignoreCase = true) &&
                        !it.startsWith("Receipt") &&
                        it !in listOf("Transfer In", "Transfer Out", "Receipt", "Deposit")
                }
            (defaultCategories + customFromDb)
                .distinctBy { it.lowercase(Locale.ROOT) }
        }
    }
    val filteredCategories by remember(dynamicCategories, selectedItem) {
        derivedStateOf {
            val query = selectedItem.trim()
            if (query.isBlank()) {
                dynamicCategories
            } else {
                dynamicCategories
                    .filter { it.contains(query, ignoreCase = true) }
                    .sortedWith(
                        compareBy<String>(
                            { !it.equals(query, ignoreCase = true) },
                            { !it.startsWith(query, ignoreCase = true) },
                            { it.lowercase(Locale.ROOT) }
                        )
                    )
            }
        }
    }

    // Default receipt categories plus any custom receipt types saved previously
    val defaultReceiptCategories = listOf("Salary", "Interest", "Bonus", "Dividend", "Refund", "Rental Income", "Business Income", "Gift")
    val dynamicReceiptCategories by remember(allMeals1) {
        derivedStateOf {
            val customFromDb = allMeals1.map { it.item }
                .filter { it.startsWith("Receipt") && it != "Receipt" }
                .map { it.removePrefix("Receipt: ").removePrefix("Receipt - ").trim() }
                .filter { it.isNotBlank() && !it.equals("Other", ignoreCase = true) }
            (defaultReceiptCategories + customFromDb)
                .distinctBy { it.lowercase(Locale.ROOT) }
        }
    }
    val filteredReceiptCategories by remember(dynamicReceiptCategories, selectedReceiptCategory) {
        derivedStateOf {
            val query = selectedReceiptCategory.trim()
            if (query.isBlank()) {
                dynamicReceiptCategories
            } else {
                dynamicReceiptCategories
                    .filter { it.contains(query, ignoreCase = true) }
                    .sortedWith(
                        compareBy<String>(
                            { !it.equals(query, ignoreCase = true) },
                            { !it.startsWith(query, ignoreCase = true) },
                            { it.lowercase(Locale.ROOT) }
                        )
                    )
            }
        }
    }

    val scrollState = rememberScrollState()

    // Smooth mode theme colors
    val targetAccent = when (formMode) {
        "Regular Expenditure" -> Color(0xFFEA580C)
        "Money Transfer" -> Color(0xFF2563EB)
        else -> Color(0xFF16A34A)
    }
    val targetGradientStart = when (formMode) {
        "Regular Expenditure" -> Color(0xFFC2410C)
        "Money Transfer" -> Color(0xFF1E40AF)
        else -> Color(0xFF15803D)
    }
    val targetGradientEnd = when (formMode) {
        "Regular Expenditure" -> Color(0xFFF97316)
        "Money Transfer" -> Color(0xFF3B82F6)
        else -> Color(0xFF22C55E)
    }
    val targetSoftTint = when (formMode) {
        "Regular Expenditure" -> Color(0xFFFFF7ED)
        "Money Transfer" -> Color(0xFFEFF6FF)
        else -> Color(0xFFF0FDF4)
    }
    val targetSoftBorder = when (formMode) {
        "Regular Expenditure" -> Color(0xFFFED7AA)
        "Money Transfer" -> Color(0xFFBFDBFE)
        else -> Color(0xFFBBF7D0)
    }

    val accentColor by animateColorAsState(targetAccent, tween(220), label = "accentColor")
    val gradientStart by animateColorAsState(targetGradientStart, tween(220), label = "gradientStart")
    val gradientEnd by animateColorAsState(targetGradientEnd, tween(220), label = "gradientEnd")
    val softTint by animateColorAsState(targetSoftTint, tween(220), label = "softTint")
    val softBorder by animateColorAsState(targetSoftBorder, tween(220), label = "softBorder")

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accentColor,
        unfocusedBorderColor = Color(0xFFCBD5E1),
        focusedLabelColor = accentColor,
        unfocusedLabelColor = Color(0xFF64748B),
        focusedContainerColor = Color.White,
        unfocusedContainerColor = Color(0xFFF8FAFC),
        cursorColor = accentColor,
        focusedLeadingIconColor = accentColor,
        unfocusedLeadingIconColor = Color(0xFF64748B),
        focusedTrailingIconColor = accentColor,
        unfocusedTrailingIconColor = Color(0xFF64748B)
    )

    val modeIcon: ImageVector = when (formMode) {
        "Regular Expenditure" -> Icons.Default.ArrowUpward
        "Money Transfer" -> Icons.Default.SwapHoriz
        else -> Icons.Default.ArrowDownward
    }

    val expCardBorderBrush = remember {
        Brush.linearGradient(
            listOf(Color(0xFFF9A8D4).copy(alpha = 0.7f), Color(0xFF93C5FD).copy(alpha = 0.7f))
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFFFDEFF6), Color(0xFFF6F5FF), Color(0xFFEAF4FF))
                )
            )
            .systemBarsPadding(),
        containerColor = Color.Transparent,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Transaction Entry",
                        color = Color(0xFF0F172A),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        letterSpacing = (-0.2).sp
                    )
                    Text(
                        text = "Expenses, transfers & income",
                        fontSize = 10.sp,
                        color = Color(0xFF64748B)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFEEF2FF),
                    border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
                    modifier = Modifier.clickable { FloatingCalculatorState.show() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Calculate,
                            contentDescription = "Open Calculator",
                            tint = Color(0xFF4338CA),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Calc",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF4338CA)
                        )
                    }
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFEAF4FF).copy(alpha = 0.92f))
                    .padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BannerAdView()
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(horizontal = 10.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Compact Segmented Mode Switcher
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, expCardBorderBrush),
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    formModes.forEach { mode ->
                        val isSelected = formMode == mode
                        val modeColor = when (mode) {
                            "Regular Expenditure" -> Color(0xFFEA580C)
                            "Money Transfer" -> Color(0xFF2563EB)
                            else -> Color(0xFF16A34A)
                        }
                        val tabIcon = when (mode) {
                            "Regular Expenditure" -> Icons.Default.ArrowUpward
                            "Money Transfer" -> Icons.Default.SwapHoriz
                            else -> Icons.Default.ArrowDownward
                        }
                        val tabBg by animateColorAsState(
                            if (isSelected) modeColor else Color.Transparent,
                            tween(200),
                            label = "tabBg"
                        )
                        val tabFg by animateColorAsState(
                            if (isSelected) Color.White else Color(0xFF475569),
                            tween(200),
                            label = "tabFg"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(tabBg)
                                .clickable { formMode = mode },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = tabIcon,
                                    contentDescription = null,
                                    tint = tabFg,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = when (mode) {
                                        "Regular Expenditure" -> "Expense"
                                        "Money Transfer" -> "Transfer"
                                        else -> "Receipt"
                                    },
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = tabFg,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Compact Main Form Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, expCardBorderBrush),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Slim Gradient Header Strip
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(listOf(gradientStart, gradientEnd))
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = modeIcon,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = when (formMode) {
                                        "Regular Expenditure" -> "Add Expenditure"
                                        "Money Transfer" -> "Account Transfer"
                                        else -> "Add Receipt / Income"
                                    },
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }

                            if (formMode != "Money Transfer" && selectedName.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = selectedName,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .widthIn(max = 110.dp)
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Compact Form Fields Body
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        // Missing Personal Account Warning Card
                        if (isMembersLoaded && personalAccounts.isEmpty()) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigateToAddMember() },
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFFEF2F2),
                                border = BorderStroke(1.dp, Color(0xFFFECACA))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.GroupAdd,
                                            contentDescription = null,
                                            tint = Color(0xFFDC2626),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "No Personal Account found",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF991B1B)
                                        )
                                    }
                                    Button(
                                        onClick = onNavigateToAddMember,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text("Add Now", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // ==================== REGULAR EXPENDITURE FIELDS ====================
                        if (formMode == "Regular Expenditure") {
                            // NAME DROPDOWN (Personal Accounts Only)
                            ExposedDropdownMenuBox(
                                expanded = expandedName,
                                onExpandedChange = { expandedName = !expandedName }
                            ) {
                                OutlinedTextField(
                                    value = selectedName,
                                    onValueChange = {},
                                    label = { Text("Personal Account", fontSize = 12.sp) },
                                    placeholder = { Text("Choose account", fontSize = 13.sp) },
                                    readOnly = true,
                                    singleLine = true,
                                    textStyle = TextStyle(fontSize = 14.sp, color = Color(0xFF0F172A)),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.AccountBalanceWallet,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedName) },
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                        .fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                ExposedDropdownMenu(
                                    expanded = expandedName,
                                    onDismissRequest = { expandedName = false },
                                    containerColor = Color.White
                                ) {
                                    personalAccounts.forEach { member ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = member.name,
                                                    fontSize = 14.sp,
                                                    fontWeight = if (member.name == selectedName) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (member.name == selectedName) accentColor else Color(0xFF0F172A)
                                                )
                                            },
                                            onClick = {
                                                selectedName = member.name
                                                formPrefs.edit { putString(KEY_LAST_PERSONAL_ACCOUNT, member.name) }
                                                expandedName = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Small "+ Add" button right below Personal Account box
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFF3E5F5),
                                    border = BorderStroke(1.dp, Color(0xFFCE93D8)),
                                    modifier = Modifier.clickable { showQuickMemberDialog = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Add Personal Account or Group",
                                            tint = Color(0xFF7B1FA2),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Add",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF7B1FA2)
                                        )
                                    }
                                }
                            }

                            // CATEGORY (Editable Combo Box showing existing categories)
                            ExposedDropdownMenuBox(
                                expanded = expandedCategory,
                                onExpandedChange = { expandedCategory = it }
                            ) {
                                OutlinedTextField(
                                    value = selectedItem,
                                    onValueChange = {
                                        selectedItem = it
                                        expandedCategory = true
                                    },
                                    label = { Text("Category (Select or Type)", fontSize = 12.sp) },
                                    placeholder = { Text("Choose or type category", fontSize = 13.sp) },
                                    singleLine = true,
                                    textStyle = TextStyle(fontSize = 14.sp, color = Color(0xFF0F172A)),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Category,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (selectedItem.isNotEmpty()) {
                                                IconButton(
                                                    onClick = {
                                                        selectedItem = ""
                                                        expandedCategory = true
                                                    },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Clear,
                                                        contentDescription = "Clear category",
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedCategory)
                                        }
                                    },
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                        .fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                ExposedDropdownMenu(
                                    expanded = expandedCategory,
                                    onDismissRequest = { expandedCategory = false },
                                    containerColor = Color.White
                                ) {
                                    val trimmedQuery = selectedItem.trim()
                                    val hasExactMatch = dynamicCategories.any { it.equals(trimmedQuery, ignoreCase = true) }
                                    if (trimmedQuery.isNotBlank() && !hasExactMatch) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Use \"$trimmedQuery\"",
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = accentColor
                                                )
                                            },
                                            onClick = {
                                                selectedItem = trimmedQuery
                                                expandedCategory = false
                                            }
                                        )
                                    }
                                    filteredCategories.forEach { cat ->
                                        DropdownMenuItem(
                                            text = { Text(cat, fontSize = 14.sp, color = Color(0xFF0F172A)) },
                                            onClick = {
                                                selectedItem = cat
                                                expandedCategory = false
                                            }
                                        )
                                    }
                                }
                            }

                            CompactAmountInput(
                                value = price,
                                onValueChange = { price = it },
                                label = "Amount (₹)",
                                accentColor = accentColor,
                                softTint = softTint,
                                softBorder = softBorder
                            )

                            OutlinedTextField(
                                value = expenditure,
                                onValueChange = { expenditure = it },
                                label = { Text("Item / Note (Optional)", fontSize = 12.sp) },
                                placeholder = { Text("Short note or item name", fontSize = 13.sp) },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 14.sp, color = Color(0xFF0F172A)),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.EditNote,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                        // ==================== MONEY TRANSFER FIELDS ====================
                        else if (formMode == "Money Transfer") {
                            ExposedDropdownMenuBox(
                                expanded = expandedFromAccount,
                                onExpandedChange = { expandedFromAccount = !expandedFromAccount }
                            ) {
                                OutlinedTextField(
                                    value = fromAccount,
                                    onValueChange = {},
                                    label = { Text("From Account", fontSize = 12.sp) },
                                    placeholder = { Text("Source account", fontSize = 13.sp) },
                                    readOnly = true,
                                    singleLine = true,
                                    textStyle = TextStyle(fontSize = 14.sp, color = Color(0xFF0F172A)),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.AccountBalanceWallet,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedFromAccount) },
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                        .fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                ExposedDropdownMenu(
                                    expanded = expandedFromAccount,
                                    onDismissRequest = { expandedFromAccount = false },
                                    containerColor = Color.White
                                ) {
                                    personalAccounts.forEach { member ->
                                        DropdownMenuItem(
                                            text = { Text(member.name, fontSize = 14.sp, color = Color(0xFF0F172A)) },
                                            onClick = {
                                                fromAccount = member.name
                                                expandedFromAccount = false
                                            }
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(22.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)
                                Surface(
                                    shape = CircleShape,
                                    color = softTint,
                                    border = BorderStroke(1.dp, softBorder),
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.SwapVert,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }

                            ExposedDropdownMenuBox(
                                expanded = expandedToAccount,
                                onExpandedChange = { expandedToAccount = !expandedToAccount }
                            ) {
                                OutlinedTextField(
                                    value = toAccount,
                                    onValueChange = {},
                                    label = { Text("To Account", fontSize = 12.sp) },
                                    placeholder = { Text("Destination account", fontSize = 13.sp) },
                                    readOnly = true,
                                    singleLine = true,
                                    textStyle = TextStyle(fontSize = 14.sp, color = Color(0xFF0F172A)),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.AccountBalanceWallet,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedToAccount) },
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                        .fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                ExposedDropdownMenu(
                                    expanded = expandedToAccount,
                                    onDismissRequest = { expandedToAccount = false },
                                    containerColor = Color.White
                                ) {
                                    personalAccounts.filter { it.name != fromAccount }.forEach { member ->
                                        DropdownMenuItem(
                                            text = { Text(member.name, fontSize = 14.sp, color = Color(0xFF0F172A)) },
                                            onClick = {
                                                toAccount = member.name
                                                expandedToAccount = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Small "+ Add" button right below Account boxes
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFF3E5F5),
                                    border = BorderStroke(1.dp, Color(0xFFCE93D8)),
                                    modifier = Modifier.clickable { showQuickMemberDialog = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Add Personal Account or Group",
                                            tint = Color(0xFF7B1FA2),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Add",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF7B1FA2)
                                        )
                                    }
                                }
                            }

                            CompactAmountInput(
                                value = transferAmount,
                                onValueChange = { transferAmount = it },
                                label = "Transfer Amount (₹)",
                                accentColor = accentColor,
                                softTint = softTint,
                                softBorder = softBorder
                            )

                            OutlinedTextField(
                                value = transferRemark,
                                onValueChange = { transferRemark = it },
                                label = { Text("Remark (Optional)", fontSize = 12.sp) },
                                placeholder = { Text("Add a transfer note", fontSize = 13.sp) },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 14.sp, color = Color(0xFF0F172A)),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.EditNote,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                        // ==================== RECEIPT / INCOME FIELDS ====================
                        else {
                            ExposedDropdownMenuBox(
                                expanded = expandedName,
                                onExpandedChange = { expandedName = !expandedName }
                            ) {
                                OutlinedTextField(
                                    value = selectedName,
                                    onValueChange = {},
                                    label = { Text("Personal Account", fontSize = 12.sp) },
                                    placeholder = { Text("Choose account", fontSize = 13.sp) },
                                    readOnly = true,
                                    singleLine = true,
                                    textStyle = TextStyle(fontSize = 14.sp, color = Color(0xFF0F172A)),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.AccountBalanceWallet,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedName) },
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                        .fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                ExposedDropdownMenu(
                                    expanded = expandedName,
                                    onDismissRequest = { expandedName = false },
                                    containerColor = Color.White
                                ) {
                                    personalAccounts.forEach { member ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = member.name,
                                                    fontSize = 14.sp,
                                                    fontWeight = if (member.name == selectedName) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (member.name == selectedName) accentColor else Color(0xFF0F172A)
                                                )
                                            },
                                            onClick = {
                                                selectedName = member.name
                                                formPrefs.edit { putString(KEY_LAST_PERSONAL_ACCOUNT, member.name) }
                                                expandedName = false
                                            }
                                        )
                                    }
                                }
                            }

                            // Small "+ Add" button right below Personal Account box
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFF3E5F5),
                                    border = BorderStroke(1.dp, Color(0xFFCE93D8)),
                                    modifier = Modifier.clickable { showQuickMemberDialog = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Add Personal Account or Group",
                                            tint = Color(0xFF7B1FA2),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Add",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF7B1FA2)
                                        )
                                    }
                                }
                            }

                            ExposedDropdownMenuBox(
                                expanded = expandedReceiptCategory,
                                onExpandedChange = { expandedReceiptCategory = it }
                            ) {
                                OutlinedTextField(
                                    value = selectedReceiptCategory,
                                    onValueChange = {
                                        selectedReceiptCategory = it
                                        expandedReceiptCategory = true
                                    },
                                    label = { Text("Receipt Category (Select or Type)", fontSize = 12.sp) },
                                    placeholder = { Text("Choose or type category", fontSize = 13.sp) },
                                    singleLine = true,
                                    textStyle = TextStyle(fontSize = 14.sp, color = Color(0xFF0F172A)),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Category,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (selectedReceiptCategory.isNotEmpty()) {
                                                IconButton(
                                                    onClick = {
                                                        selectedReceiptCategory = ""
                                                        expandedReceiptCategory = true
                                                    },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Clear,
                                                        contentDescription = "Clear receipt category",
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedReceiptCategory)
                                        }
                                    },
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                        .fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                ExposedDropdownMenu(
                                    expanded = expandedReceiptCategory,
                                    onDismissRequest = { expandedReceiptCategory = false },
                                    containerColor = Color.White
                                ) {
                                    val trimmedQuery = selectedReceiptCategory.trim()
                                    val hasExactMatch = dynamicReceiptCategories.any { it.equals(trimmedQuery, ignoreCase = true) }
                                    if (trimmedQuery.isNotBlank() && !hasExactMatch) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = "Use \"$trimmedQuery\"",
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = accentColor
                                                )
                                            },
                                            onClick = {
                                                selectedReceiptCategory = trimmedQuery
                                                expandedReceiptCategory = false
                                            }
                                        )
                                    }
                                    filteredReceiptCategories.forEach { cat ->
                                        DropdownMenuItem(
                                            text = { Text(cat, fontSize = 14.sp, color = Color(0xFF0F172A)) },
                                            onClick = {
                                                selectedReceiptCategory = cat
                                                expandedReceiptCategory = false
                                            }
                                        )
                                    }
                                }
                            }

                            CompactAmountInput(
                                value = price,
                                onValueChange = { price = it },
                                label = "Receipt Amount (₹)",
                                accentColor = accentColor,
                                softTint = softTint,
                                softBorder = softBorder
                            )

                            OutlinedTextField(
                                value = expenditure,
                                onValueChange = { expenditure = it },
                                label = { Text("Source / Note (Optional)", fontSize = 12.sp) },
                                placeholder = { Text("Note or income source", fontSize = 13.sp) },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 14.sp, color = Color(0xFF0F172A)),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.EditNote,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }

                        // COMPACT SINGLE-ROW DATE PICKER + QUICK STEP CONTROLS
                        val isToday = remember(dateInput) {
                            dateInput == dateFormat.format(Date())
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clickable { openDatePicker() }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarToday,
                                        contentDescription = "Select Date",
                                        tint = accentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = dateInput,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F172A),
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clickable { stepDate(-1) },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF1F5F9),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.ChevronLeft,
                                        contentDescription = "Previous day",
                                        tint = Color(0xFF334155),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .height(40.dp)
                                    .clickable { setTodayDate() },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isToday) Color(0xFF0F172A) else Color(0xFFEFF6FF),
                                border = BorderStroke(
                                    1.dp,
                                    if (isToday) Color(0xFF0F172A) else Color(0xFFBFDBFE)
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Today",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isToday) Color.White else Color(0xFF1D4ED8)
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clickable { stepDate(1) },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF1F5F9),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Next day",
                                        tint = Color(0xFF334155),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // FORM VALIDATION CHECK
                        val isCategoryValid = selectedItem.isNotBlank()
                        val isReceiptCategoryValid = selectedReceiptCategory.isNotBlank()

                        val isFormValid = when (formMode) {
                            "Regular Expenditure" -> selectedName.isNotBlank() && isCategoryValid &&
                                price.isNotBlank() && date != null
                            "Money Transfer" -> fromAccount.isNotBlank() && toAccount.isNotBlank() &&
                                fromAccount != toAccount && transferAmount.isNotBlank() && date != null
                            else -> selectedName.isNotBlank() && isReceiptCategoryValid &&
                                price.isNotBlank() && date != null
                        }

                        val submitBrush = if (isFormValid) {
                            Brush.horizontalGradient(listOf(gradientStart, gradientEnd))
                        } else {
                            Brush.horizontalGradient(listOf(Color(0xFFCBD5E1), Color(0xFFCBD5E1)))
                        }

                        // Compact Gradient Submit Button
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                                .height(48.dp)
                                .shadow(
                                    elevation = if (isFormValid) 4.dp else 0.dp,
                                    shape = RoundedCornerShape(13.dp)
                                )
                                .clip(RoundedCornerShape(13.dp))
                                .background(submitBrush)
                                .clickable(enabled = isFormValid) {
                                    when (formMode) {
                                        "Regular Expenditure" -> {
                                            val trimmedCategory = selectedItem.trim()
                                            val finalCategory = dynamicCategories.firstOrNull {
                                                it.equals(trimmedCategory, ignoreCase = true)
                                            } ?: trimmedCategory
                                            val meal1 = Meal1(
                                                name = selectedName,
                                                item = finalCategory,
                                                expenditure = expenditure.trim(),
                                                price = price.toDoubleOrNull() ?: 0.0,
                                                meal = meal,
                                                date = date!!
                                            )
                                            viewModel.addMeal1(meal1)
                                            Toast.makeText(context, "Expenditure added successfully ✅", Toast.LENGTH_SHORT).show()

                                            formPrefs.edit { putString(KEY_LAST_PERSONAL_ACCOUNT, selectedName) }
                                            selectedItem = ""
                                            expenditure = ""
                                            price = ""
                                            meal = 0
                                        }
                                        "Money Transfer" -> {
                                            val amount = transferAmount.toDoubleOrNull() ?: 0.0
                                            val parsedDate = date!!

                                            val senderRecord = Meal1(
                                                name = fromAccount,
                                                item = "Transfer Out",
                                                expenditure = transferRemark.ifBlank { "Transfer to $toAccount" },
                                                price = -amount,
                                                meal = 0,
                                                date = parsedDate
                                            )

                                            val receiverRecord = Meal1(
                                                name = toAccount,
                                                item = "Transfer In",
                                                expenditure = transferRemark.ifBlank { "Transfer from $fromAccount" },
                                                price = amount,
                                                meal = 0,
                                                date = parsedDate
                                            )

                                            viewModel.addMeal1(senderRecord)
                                            viewModel.addMeal1(receiverRecord)

                                            Toast.makeText(context, "Money transfer completed successfully ✅", Toast.LENGTH_SHORT).show()

                                            fromAccount = ""
                                            toAccount = ""
                                            transferAmount = ""
                                            transferRemark = ""
                                        }
                                        else -> {
                                            val trimmedReceiptCategory = selectedReceiptCategory.trim()
                                            val finalReceiptCategory = dynamicReceiptCategories.firstOrNull {
                                                it.equals(trimmedReceiptCategory, ignoreCase = true)
                                            } ?: trimmedReceiptCategory
                                            val receiptItem = if (finalReceiptCategory.isNotBlank()) "Receipt: $finalReceiptCategory" else "Receipt"
                                            val finalExpenditure = expenditure.trim().ifBlank { finalReceiptCategory.ifBlank { "Receipt" } }
                                            val amount = price.toDoubleOrNull() ?: 0.0

                                            val receiptRecord = Meal1(
                                                name = selectedName,
                                                item = receiptItem,
                                                expenditure = finalExpenditure,
                                                price = amount,
                                                meal = 0,
                                                date = date!!
                                            )
                                            viewModel.addMeal1(receiptRecord)
                                            Toast.makeText(context, "Receipt added successfully ✅", Toast.LENGTH_SHORT).show()

                                            formPrefs.edit { putString(KEY_LAST_PERSONAL_ACCOUNT, selectedName) }
                                            selectedReceiptCategory = ""
                                            expenditure = ""
                                            price = ""
                                        }
                                    }

                                    // Keep the chosen date fixed until the user changes it
                                    DriveBackupManager.syncAutomatically(context)
                                    onSaveComplete()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (formMode == "Money Transfer") Icons.Default.SwapHoriz else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isFormValid) Color.White else Color(0xFF64748B),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = when (formMode) {
                                        "Regular Expenditure" -> "Save Expenditure"
                                        "Money Transfer" -> "Execute Transfer"
                                        else -> "Save Receipt"
                                    },
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFormValid) Color.White else Color(0xFF64748B)
                                )
                            }
                        }
                    }
                }
            }
        }

        // In-place Quick Account / Group Creation Dialog right over ExpForm
        if (showQuickMemberDialog) {
            Dialog(
                onDismissRequest = { showQuickMemberDialog = false },
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = true
                )
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFFF4F6F9),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.88f)
                        .padding(horizontal = 10.dp)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.White)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Add Account / Member",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A)
                                )
                                Text(
                                    text = "Returns directly to this entry form",
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                            IconButton(
                                onClick = { showQuickMemberDialog = false },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close",
                                    tint = Color(0xFF334155)
                                )
                            }
                        }
                        HorizontalDivider(color = Color(0xFFE2E8F0))
                        Box(modifier = Modifier.weight(1f)) {
                            MemberForm(
                                viewModel = viewModel,
                                isEmbedded = true,
                                onAccountCreated = { type, createdName ->
                                    if (type == "Personal Account" && createdName.isNotBlank()) {
                                        selectedName = createdName
                                        formPrefs.edit { putString(KEY_LAST_PERSONAL_ACCOUNT, createdName) }
                                    }
                                },
                                onFormSubmitted = {
                                    showQuickMemberDialog = false
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showNoMemberDialog) {
            AlertDialog(
                onDismissRequest = { showNoMemberDialog = false },
                shape = RoundedCornerShape(20.dp),
                containerColor = Color.White,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEFF6FF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.GroupAdd,
                                contentDescription = null,
                                tint = Color(0xFF2563EB),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "No Account Found",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = Color(0xFF0F172A)
                        )
                    }
                },
                text = {
                    Text(
                        text = "No Personal Accounts were found. Create a Personal Account to record personal expenses, transfers, or receipts. (For Group Members, use Group Expenses & Split.)",
                        color = Color(0xFF475569),
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showNoMemberDialog = false
                            onNavigateToAddMember()
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Personal Account", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showNoMemberDialog = false }) {
                        Text("Cancel", color = Color(0xFF64748B))
                    }
                }
            )
        }

        GlobalCalculatorOverlay()
    }
}

@Composable
private fun CompactAmountInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    accentColor: Color,
    softTint: Color,
    softBorder: Color
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
        placeholder = {
            Text(
                text = "0.00",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor.copy(alpha = 0.35f)
            )
        },
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "₹",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    color = accentColor
                )
            }
        },
        textStyle = TextStyle(
            fontSize = 19.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF0F172A)
        ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accentColor,
            unfocusedBorderColor = softBorder,
            focusedContainerColor = Color.White,
            unfocusedContainerColor = softTint,
            focusedLabelColor = accentColor,
            unfocusedLabelColor = accentColor.copy(alpha = 0.9f),
            cursorColor = accentColor
        ),
        modifier = Modifier.fillMaxWidth()
    )
}
