@file:Suppress("NULLABILITY_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")

package database

import android.app.DatePickerDialog
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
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
    var categoryFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    val selectedItem = categoryFieldValue.text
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
    var receiptCategoryFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    val selectedReceiptCategory = receiptCategoryFieldValue.text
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
                                .height(32.dp)
                                .clip(RoundedCornerShape(10.dp))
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
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = when (mode) {
                                        "Regular Expenditure" -> "Expense"
                                        "Money Transfer" -> "Transfer"
                                        else -> "Receipt"
                                    },
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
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
                shape = RoundedCornerShape(14.dp),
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
                            .padding(horizontal = 10.dp, vertical = 6.dp)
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
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = modeIcon,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when (formMode) {
                                        "Regular Expenditure" -> "Add Expenditure"
                                        "Money Transfer" -> "Account Transfer"
                                        else -> "Add Receipt / Income"
                                    },
                                    fontSize = 14.sp,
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
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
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
                            // SLIM ACCOUNT ROW + INLINE "+ Add" BUTTON (matches Report chip styling)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExposedDropdownMenuBox(
                                    expanded = expandedName,
                                    onExpandedChange = { expandedName = !expandedName },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    SlimAccountSelectBox(
                                        value = selectedName,
                                        placeholder = "Personal Account",
                                        expanded = expandedName,
                                        modifier = Modifier.menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                    )
                                    ExposedDropdownMenu(
                                        expanded = expandedName,
                                        onDismissRequest = { expandedName = false },
                                        shape = RoundedCornerShape(14.dp),
                                        containerColor = Color.White,
                                        shadowElevation = 8.dp,
                                        border = BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = 0.25f)),
                                        modifier = Modifier.heightIn(max = 220.dp)
                                    ) {
                                        val accountNames = personalAccounts.map { it.name }
                                        CompactCategorySuggestionList(
                                            headerTitle = "Personal Accounts",
                                            query = "",
                                            allCategories = accountNames,
                                            filteredCategories = accountNames,
                                            selectedCategory = selectedName,
                                            accentColor = Color(0xFF2563EB),
                                            softTint = Color(0xFFEFF6FF),
                                            onSelect = { accName ->
                                                selectedName = accName
                                                formPrefs.edit { putString(KEY_LAST_PERSONAL_ACCOUNT, accName) }
                                                expandedName = false
                                            }
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFEFF6FF),
                                    border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .clickable { showQuickMemberDialog = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Add Personal Account or Group",
                                            tint = Color(0xFF2563EB),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Add",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF2563EB)
                                        )
                                    }
                                }
                            }

                            // SLIM CATEGORY (Editable Combo Box showing report-style suggestions)
                            ExposedDropdownMenuBox(
                                expanded = expandedCategory,
                                onExpandedChange = { expandedCategory = it }
                            ) {
                                SlimEditableValueField(
                                    value = categoryFieldValue,
                                    onValueChange = { newVal ->
                                        val capped = newVal.text.take(MAX_CATEGORY_CHARS)
                                        categoryFieldValue = newVal.copy(
                                            text = capped,
                                            selection = TextRange(
                                                newVal.selection.start.coerceIn(0, capped.length),
                                                newVal.selection.end.coerceIn(0, capped.length)
                                            )
                                        )
                                        expandedCategory = true
                                    },
                                    placeholder = "Category (Select or Type)",
                                    leadingIcon = Icons.Default.Category,
                                    accentColor = Color(0xFF7C3AED),
                                    counterText = "${selectedItem.length}/$MAX_CATEGORY_CHARS",
                                    isLimitReached = selectedItem.length >= MAX_CATEGORY_CHARS,
                                    showDropdownChevron = true,
                                    expanded = expandedCategory,
                                    onClear = if (selectedItem.isNotEmpty()) {
                                        {
                                            categoryFieldValue = TextFieldValue("")
                                            expandedCategory = true
                                        }
                                    } else null,
                                    modifier = Modifier.menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                )
                                ExposedDropdownMenu(
                                    expanded = expandedCategory,
                                    onDismissRequest = { expandedCategory = false },
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = Color.White,
                                    shadowElevation = 8.dp,
                                    border = BorderStroke(1.dp, Color(0xFF7C3AED).copy(alpha = 0.25f)),
                                    modifier = Modifier.heightIn(max = 220.dp)
                                ) {
                                    CompactCategorySuggestionList(
                                        headerTitle = "Item / Category",
                                        query = selectedItem,
                                        allCategories = dynamicCategories,
                                        filteredCategories = filteredCategories,
                                        selectedCategory = selectedItem,
                                        accentColor = Color(0xFF7C3AED),
                                        softTint = Color(0xFFF5F3FF),
                                        onSelect = { cat ->
                                            val capped = cat.take(MAX_CATEGORY_CHARS)
                                            categoryFieldValue = TextFieldValue(
                                                text = capped,
                                                selection = TextRange(capped.length)
                                            )
                                            expandedCategory = false
                                        }
                                    )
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

                            SlimEditableTextField(
                                value = expenditure,
                                onValueChange = { expenditure = limitWords(it, MAX_REMARK_WORDS) },
                                placeholder = "Item / Note (Optional)",
                                leadingIcon = Icons.Default.EditNote,
                                accentColor = accentColor,
                                counterText = "${countWords(expenditure)}/${MAX_REMARK_WORDS}w",
                                isLimitReached = countWords(expenditure) >= MAX_REMARK_WORDS,
                                onClear = if (expenditure.isNotEmpty()) ({ expenditure = "" }) else null
                            )
                        }
                        // ==================== MONEY TRANSFER FIELDS ====================
                        else if (formMode == "Money Transfer") {
                            ExposedDropdownMenuBox(
                                expanded = expandedFromAccount,
                                onExpandedChange = { expandedFromAccount = !expandedFromAccount }
                            ) {
                                SlimAccountSelectBox(
                                    value = fromAccount,
                                    placeholder = "From Account",
                                    expanded = expandedFromAccount,
                                    modifier = Modifier.menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                )
                                ExposedDropdownMenu(
                                    expanded = expandedFromAccount,
                                    onDismissRequest = { expandedFromAccount = false },
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = Color.White,
                                    shadowElevation = 8.dp,
                                    border = BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = 0.25f)),
                                    modifier = Modifier.heightIn(max = 220.dp)
                                ) {
                                    val accountNames = personalAccounts.map { it.name }
                                    CompactCategorySuggestionList(
                                        headerTitle = "From Account",
                                        query = "",
                                        allCategories = accountNames,
                                        filteredCategories = accountNames,
                                        selectedCategory = fromAccount,
                                        accentColor = Color(0xFF2563EB),
                                        softTint = Color(0xFFEFF6FF),
                                        onSelect = { accName ->
                                            fromAccount = accName
                                            expandedFromAccount = false
                                        }
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(18.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)
                                Surface(
                                    shape = CircleShape,
                                    color = softTint,
                                    border = BorderStroke(1.dp, softBorder),
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.SwapVert,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExposedDropdownMenuBox(
                                    expanded = expandedToAccount,
                                    onExpandedChange = { expandedToAccount = !expandedToAccount },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    SlimAccountSelectBox(
                                        value = toAccount,
                                        placeholder = "To Account",
                                        expanded = expandedToAccount,
                                        modifier = Modifier.menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                    )
                                    ExposedDropdownMenu(
                                        expanded = expandedToAccount,
                                        onDismissRequest = { expandedToAccount = false },
                                        shape = RoundedCornerShape(14.dp),
                                        containerColor = Color.White,
                                        shadowElevation = 8.dp,
                                        border = BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = 0.25f)),
                                        modifier = Modifier.heightIn(max = 220.dp)
                                    ) {
                                        val toAccountNames = personalAccounts.filter { it.name != fromAccount }.map { it.name }
                                        CompactCategorySuggestionList(
                                            headerTitle = "To Account",
                                            query = "",
                                            allCategories = toAccountNames,
                                            filteredCategories = toAccountNames,
                                            selectedCategory = toAccount,
                                            accentColor = Color(0xFF2563EB),
                                            softTint = Color(0xFFEFF6FF),
                                            onSelect = { accName ->
                                                toAccount = accName
                                                expandedToAccount = false
                                            }
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFEFF6FF),
                                    border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .clickable { showQuickMemberDialog = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Add Personal Account or Group",
                                            tint = Color(0xFF2563EB),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Add",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF2563EB)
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

                            SlimEditableTextField(
                                value = transferRemark,
                                onValueChange = { transferRemark = limitWords(it, MAX_REMARK_WORDS) },
                                placeholder = "Remark (Optional)",
                                leadingIcon = Icons.Default.EditNote,
                                accentColor = accentColor,
                                counterText = "${countWords(transferRemark)}/${MAX_REMARK_WORDS}w",
                                isLimitReached = countWords(transferRemark) >= MAX_REMARK_WORDS,
                                onClear = if (transferRemark.isNotEmpty()) ({ transferRemark = "" }) else null
                            )
                        }
                        // ==================== RECEIPT / INCOME FIELDS ====================
                        else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExposedDropdownMenuBox(
                                    expanded = expandedName,
                                    onExpandedChange = { expandedName = !expandedName },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    SlimAccountSelectBox(
                                        value = selectedName,
                                        placeholder = "Personal Account",
                                        expanded = expandedName,
                                        modifier = Modifier.menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                    )
                                    ExposedDropdownMenu(
                                        expanded = expandedName,
                                        onDismissRequest = { expandedName = false },
                                        shape = RoundedCornerShape(14.dp),
                                        containerColor = Color.White,
                                        shadowElevation = 8.dp,
                                        border = BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = 0.25f)),
                                        modifier = Modifier.heightIn(max = 220.dp)
                                    ) {
                                        val accountNames = personalAccounts.map { it.name }
                                        CompactCategorySuggestionList(
                                            headerTitle = "Personal Accounts",
                                            query = "",
                                            allCategories = accountNames,
                                            filteredCategories = accountNames,
                                            selectedCategory = selectedName,
                                            accentColor = Color(0xFF2563EB),
                                            softTint = Color(0xFFEFF6FF),
                                            onSelect = { accName ->
                                                selectedName = accName
                                                formPrefs.edit { putString(KEY_LAST_PERSONAL_ACCOUNT, accName) }
                                                expandedName = false
                                            }
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFEFF6FF),
                                    border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .clickable { showQuickMemberDialog = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Add Personal Account or Group",
                                            tint = Color(0xFF2563EB),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Add",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF2563EB)
                                        )
                                    }
                                }
                            }

                            ExposedDropdownMenuBox(
                                expanded = expandedReceiptCategory,
                                onExpandedChange = { expandedReceiptCategory = it }
                            ) {
                                SlimEditableValueField(
                                    value = receiptCategoryFieldValue,
                                    onValueChange = { newVal ->
                                        val capped = newVal.text.take(MAX_CATEGORY_CHARS)
                                        receiptCategoryFieldValue = newVal.copy(
                                            text = capped,
                                            selection = TextRange(
                                                newVal.selection.start.coerceIn(0, capped.length),
                                                newVal.selection.end.coerceIn(0, capped.length)
                                            )
                                        )
                                        expandedReceiptCategory = true
                                    },
                                    placeholder = "Receipt Category (Select or Type)",
                                    leadingIcon = Icons.Default.Category,
                                    accentColor = Color(0xFF7C3AED),
                                    counterText = "${selectedReceiptCategory.length}/$MAX_CATEGORY_CHARS",
                                    isLimitReached = selectedReceiptCategory.length >= MAX_CATEGORY_CHARS,
                                    showDropdownChevron = true,
                                    expanded = expandedReceiptCategory,
                                    onClear = if (selectedReceiptCategory.isNotEmpty()) {
                                        {
                                            receiptCategoryFieldValue = TextFieldValue("")
                                            expandedReceiptCategory = true
                                        }
                                    } else null,
                                    modifier = Modifier.menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                )
                                ExposedDropdownMenu(
                                    expanded = expandedReceiptCategory,
                                    onDismissRequest = { expandedReceiptCategory = false },
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = Color.White,
                                    shadowElevation = 8.dp,
                                    border = BorderStroke(1.dp, Color(0xFF7C3AED).copy(alpha = 0.25f)),
                                    modifier = Modifier.heightIn(max = 220.dp)
                                ) {
                                    CompactCategorySuggestionList(
                                        headerTitle = "Receipt Categories",
                                        query = selectedReceiptCategory,
                                        allCategories = dynamicReceiptCategories,
                                        filteredCategories = filteredReceiptCategories,
                                        selectedCategory = selectedReceiptCategory,
                                        accentColor = Color(0xFF7C3AED),
                                        softTint = Color(0xFFF5F3FF),
                                        onSelect = { cat ->
                                            val capped = cat.take(MAX_CATEGORY_CHARS)
                                            receiptCategoryFieldValue = TextFieldValue(
                                                text = capped,
                                                selection = TextRange(capped.length)
                                            )
                                            expandedReceiptCategory = false
                                        }
                                    )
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

                            SlimEditableTextField(
                                value = expenditure,
                                onValueChange = { expenditure = limitWords(it, MAX_REMARK_WORDS) },
                                placeholder = "Source / Note (Optional)",
                                leadingIcon = Icons.Default.EditNote,
                                accentColor = accentColor,
                                counterText = "${countWords(expenditure)}/${MAX_REMARK_WORDS}w",
                                isLimitReached = countWords(expenditure) >= MAX_REMARK_WORDS,
                                onClear = if (expenditure.isNotEmpty()) ({ expenditure = "" }) else null
                            )
                        }

                        // COMPACT SINGLE-ROW DATE PICKER + QUICK STEP CONTROLS
                        // SLEEK COMPACT COLORFUL DATE PICKER ROW (32dp)
                        val isToday = remember(dateInput) {
                            dateInput == dateFormat.format(Date())
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = Color(0xFFECFDF5),
                                border = BorderStroke(1.dp, Color(0xFF6EE7B7)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .clickable { openDatePicker() }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarToday,
                                        contentDescription = "Select Date",
                                        tint = Color(0xFF047857),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = dateInput,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF065F46),
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clickable { stepDate(-1) },
                                shape = RoundedCornerShape(9.dp),
                                color = Color(0xFFF5F3FF),
                                border = BorderStroke(1.dp, Color(0xFFC4B5FD))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.ChevronLeft,
                                        contentDescription = "Previous day",
                                        tint = Color(0xFF6D28D9),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .height(32.dp)
                                    .clickable { setTodayDate() },
                                shape = RoundedCornerShape(9.dp),
                                color = if (isToday) Color(0xFF2563EB) else Color(0xFFEFF6FF),
                                border = BorderStroke(
                                    1.dp,
                                    if (isToday) Color(0xFF1D4ED8) else Color(0xFF93C5FD)
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Today",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isToday) Color.White else Color(0xFF1D4ED8)
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clickable { stepDate(1) },
                                shape = RoundedCornerShape(9.dp),
                                color = Color(0xFFF5F3FF),
                                border = BorderStroke(1.dp, Color(0xFFC4B5FD))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Next day",
                                        tint = Color(0xFF6D28D9),
                                        modifier = Modifier.size(17.dp)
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
                                .height(42.dp)
                                .shadow(
                                    elevation = if (isFormValid) 3.dp else 0.dp,
                                    shape = RoundedCornerShape(11.dp)
                                )
                                .clip(RoundedCornerShape(11.dp))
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
                                            categoryFieldValue = TextFieldValue("")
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
                                            receiptCategoryFieldValue = TextFieldValue("")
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
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = when (formMode) {
                                        "Regular Expenditure" -> "Save Expenditure"
                                        "Money Transfer" -> "Execute Transfer"
                                        else -> "Save Receipt"
                                    },
                                    fontSize = 14.sp,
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
private fun SlimAccountSelectBox(
    value: String,
    placeholder: String,
    expanded: Boolean,
    modifier: Modifier = Modifier
) {
    val accentBlue = Color(0xFF2563EB)
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "accountArrow"
    )
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (expanded) Color.White else Color(0xFFEFF6FF),
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) accentBlue else accentBlue.copy(alpha = 0.35f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AccountBalanceWallet,
                contentDescription = null,
                tint = accentBlue,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = value.ifBlank { placeholder },
                fontSize = 12.5.sp,
                fontWeight = if (value.isNotBlank()) FontWeight.Bold else FontWeight.Medium,
                color = if (value.isNotBlank()) Color(0xFF0F172A) else Color(0xFF64748B),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = accentBlue,
                modifier = Modifier
                    .size(18.dp)
                    .rotate(arrowRotation)
            )
        }
    }
}

@Composable
private fun SlimEditableValueField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    accentColor: Color,
    counterText: String,
    isLimitReached: Boolean,
    showDropdownChevron: Boolean,
    expanded: Boolean,
    onClear: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "editableArrow"
    )
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (expanded) Color.White else accentColor.copy(alpha = 0.06f),
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) accentColor else accentColor.copy(alpha = 0.3f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.text.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 12.sp,
                        color = Color(0xFF64748B),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0F172A)
                    ),
                    cursorBrush = SolidColor(accentColor),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = counterText,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isLimitReached) Color(0xFFDC2626) else Color(0xFF94A3B8)
            )
            if (onClear != null) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = "Clear",
                    tint = Color(0xFF64748B),
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .clickable { onClear() }
                )
            }
            if (showDropdownChevron) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(arrowRotation)
                )
            }
        }
    }
}

@Composable
private fun SlimEditableTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    accentColor: Color,
    counterText: String,
    isLimitReached: Boolean,
    onClear: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = accentColor.copy(alpha = 0.85f),
                modifier = Modifier.size(16.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 12.sp,
                        color = Color(0xFF64748B),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF0F172A)
                    ),
                    cursorBrush = SolidColor(accentColor),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                text = counterText,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isLimitReached) Color(0xFFDC2626) else Color(0xFF94A3B8)
            )
            if (onClear != null) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = "Clear",
                    tint = Color(0xFF64748B),
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .clickable { onClear() }
                )
            }
        }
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
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = softTint,
        border = BorderStroke(1.2.dp, softBorder),
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "₹",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = accentColor
                )
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = "$label — 0.00",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor.copy(alpha = 0.45f),
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A)
                    ),
                    cursorBrush = SolidColor(accentColor),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = "Clear amount",
                    tint = accentColor.copy(alpha = 0.7f),
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .clickable { onValueChange("") }
                )
            }
        }
    }
}

private const val MAX_CATEGORY_CHARS = 20
private const val MAX_REMARK_WORDS = 15

private fun countWords(text: String): Int =
    text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }

private fun limitWords(input: String, maxWords: Int = MAX_REMARK_WORDS): String {
    val words = input.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.size < maxWords) return input
    if (words.size == maxWords && input.lastOrNull()?.isWhitespace() != true) return input
    if (words.size == maxWords) return input.trimEnd()

    var count = 0
    var inWord = false
    val sb = StringBuilder()
    for (ch in input) {
        if (!ch.isWhitespace()) {
            if (!inWord) {
                if (count >= maxWords) break
                count++
                inWord = true
            }
            sb.append(ch)
        } else {
            if (inWord && count < maxWords) {
                sb.append(ch)
            }
            inWord = false
        }
    }
    return sb.toString().trimEnd()
}

@Composable
internal fun CompactCategorySuggestionList(
    headerTitle: String,
    query: String,
    allCategories: List<String>,
    filteredCategories: List<String>,
    selectedCategory: String,
    accentColor: Color,
    softTint: Color,
    onSelect: (String) -> Unit
) {
    val trimmedQuery = query.trim()
    val hasExactMatch = allCategories.any { it.equals(trimmedQuery, ignoreCase = true) }

    // Compact themed header matching report page MultiSelectDropdownFilter
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(accentColor.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = headerTitle,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(accentColor.copy(alpha = 0.14f))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "${filteredCategories.size}",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
        }
    }
    HorizontalDivider(color = accentColor.copy(alpha = 0.14f), thickness = 0.6.dp)
    Spacer(modifier = Modifier.height(3.dp))

    if (trimmedQuery.isNotBlank() && !hasExactMatch) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 1.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(softTint)
                .clickable { onSelect(trimmedQuery) }
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(accentColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
            }
            Text(
                text = "Use \"$trimmedQuery\"",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        HorizontalDivider(color = accentColor.copy(alpha = 0.1f), thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }

    filteredCategories.forEachIndexed { idx, cat ->
        val isSelected = cat.equals(selectedCategory.trim(), ignoreCase = true)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 1.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isSelected) accentColor.copy(alpha = 0.12f) else Color.Transparent)
                .clickable { onSelect(cat) }
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) accentColor else Color(0xFFCBD5E1))
            )
            Text(
                text = cat,
                fontSize = 11.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) accentColor else Color(0xFF1E293B),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Selected",
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        if (idx < filteredCategories.lastIndex) {
            HorizontalDivider(
                color = Color(0xFFF1F5F9),
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
        }
    }
    Spacer(modifier = Modifier.height(3.dp))
}
