package database

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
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
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kushal.mealapp.BannerAdView
import com.kushal.mealapp.DriveBackupManager
import com.kushal.mealapp.GlobalCalculatorOverlay
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SimpleDateFormat")
@Composable
fun MemberForm(
    viewModel: MealViewModel,
    onFormSubmitted: () -> Unit = {},
    isEmbedded: Boolean = false,
    onAccountCreated: ((type: String, name: String) -> Unit)? = null,
    initialEntryType: String = "Personal Account"
) {
    val context = LocalContext.current
    val allMembers by viewModel.allMembers.collectAsState(initial = emptyList())
    var showProDialog by remember { mutableStateOf(false) }

    val sharedPrefs = remember(context) { context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE) }
    val isProUser = sharedPrefs.getBoolean("isProVersion", false)

    LaunchedEffect(allMembers.size) {
        if (!isProUser && allMembers.size >= 10) {
            showProDialog = true
        }
    }

    // Form mode: "Personal Account" first for easy creation, then "Group Member"
    var entryType by remember(initialEntryType) { mutableStateOf(initialEntryType) }
    val entryTypes = listOf("Personal Account", "Group Member")

    // Common fields
    var name by remember { mutableStateOf("") }
    var openingBalance by remember { mutableStateOf("") }
    var joinDate by remember { mutableStateOf<Date?>(Date()) }

    // Personal Account specific fields
    var accountType by remember { mutableStateOf("Savings") }
    var expandedAccountType by remember { mutableStateOf(false) }
    val accountTypes = listOf("Savings", "Deposit", "Credit Card", "Cash Wallet", "Current", "Investment", "Other")

    // Group Member specific fields
    var groupName by remember { mutableStateOf("") }
    var expandedGroupName by remember { mutableStateOf(false) }
    var exitDate by remember { mutableStateOf<Date?>(null) }

    // Derived existing group names list for auto-suggestion
    val existingGroupNames by remember(allMembers) {
        derivedStateOf {
            allMembers.mapNotNull { member ->
                if (member.type == "Group Member" && !member.accountName.isNullOrBlank()) {
                    member.accountName.trim()
                } else null
            }.distinct().sorted()
        }
    }

    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val scrollState = rememberScrollState()

    fun showDatePicker(initialDate: Date? = null, onDateSelected: (Date) -> Unit) {
        val calendar = Calendar.getInstance().apply {
            if (initialDate != null) time = initialDate
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                calendar.set(year, month, dayOfMonth)
                onDateSelected(calendar.time)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    val isGroup = entryType == "Group Member"
    val accentColor by animateColorAsState(
        if (isGroup) Color(0xFF2563EB) else Color(0xFF7C3AED),
        tween(200),
        label = "memberAccent"
    )
    val gradientStart by animateColorAsState(
        if (isGroup) Color(0xFF1D4ED8) else Color(0xFF7C3AED),
        tween(200),
        label = "memberGradStart"
    )
    val gradientEnd by animateColorAsState(
        if (isGroup) Color(0xFF0284C7) else Color(0xFF2563EB),
        tween(200),
        label = "memberGradEnd"
    )
    val softTint by animateColorAsState(
        if (isGroup) Color(0xFFEFF6FF) else Color(0xFFF5F3FF),
        tween(200),
        label = "memberSoftTint"
    )
    val softBorder by animateColorAsState(
        if (isGroup) Color(0xFF93C5FD) else Color(0xFFC4B5FD),
        tween(200),
        label = "memberSoftBorder"
    )

    val cardBorderBrush = remember {
        Brush.linearGradient(
            listOf(Color(0xFFF9A8D4).copy(alpha = 0.7f), Color(0xFF93C5FD).copy(alpha = 0.7f))
        )
    }

    Scaffold(
        modifier = if (isEmbedded) {
            Modifier.fillMaxSize()
        } else {
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFFDEFF6), Color(0xFFF6F5FF), Color(0xFFEAF4FF))
                    )
                )
                .systemBarsPadding()
        },
        containerColor = if (isEmbedded) Color(0xFFF4F6F9) else Color.Transparent,
        topBar = {
            if (!isEmbedded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "Member & Account",
                            color = Color(0xFF0F172A),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                        Text(
                            "Add Personal Accounts or Group Members",
                            fontSize = 10.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                }
            }
        },
        bottomBar = {
            if (!isEmbedded) {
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
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Sleek Compact Mode Selector Pill Card (32dp)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                border = BorderStroke(1.dp, cardBorderBrush),
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    entryTypes.forEach { type ->
                        val isSelected = entryType == type
                        val modeColor = if (type == "Group Member") Color(0xFF2563EB) else Color(0xFF7C3AED)
                        val tabBg by animateColorAsState(
                            if (isSelected) modeColor else Color.Transparent,
                            tween(180),
                            label = "memberTabBg"
                        )
                        val tabFg by animateColorAsState(
                            if (isSelected) Color.White else Color(0xFF475569),
                            tween(180),
                            label = "memberTabFg"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(tabBg)
                                .clickable { entryType = type },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (type == "Group Member") "👥 Group Member" else "💳 Personal Account",
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                color = tabFg,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Sleek Main Form Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, cardBorderBrush),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Slim Gradient Header Strip
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(gradientStart, gradientEnd)))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isGroup) "👥" else "💳",
                                    fontSize = 13.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isGroup) "Add Group Member" else "Add Personal Account",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    // Slim Compact Form Body
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Limit Warning Banner Card
                        if (!isProUser && allMembers.size >= 10) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        context.startActivity(Intent(context, com.kushal.mealapp.ProBillingActivity::class.java))
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFEF2F2),
                                border = BorderStroke(1.dp, Color(0xFFFECACA))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("👑", fontSize = 18.sp)
                                        Spacer(modifier = Modifier.width(7.dp))
                                        Column {
                                            Text(
                                                text = "Free Limit Reached (10/10)",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF991B1B)
                                            )
                                            Text(
                                                text = "Upgrade to PRO for unlimited accounts.",
                                                fontSize = 10.sp,
                                                color = Color(0xFFB91C1C)
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFDC2626)
                                    ) {
                                        Text(
                                            text = "Upgrade",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // 1. Group Name Input (Group Member only)
                        if (isGroup) {
                            ExposedDropdownMenuBox(
                                expanded = expandedGroupName && existingGroupNames.isNotEmpty(),
                                onExpandedChange = { expandedGroupName = !expandedGroupName },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                MemberSlimTextField(
                                    value = groupName,
                                    onValueChange = {
                                        groupName = it
                                        expandedGroupName = true
                                    },
                                    placeholder = "Group Name (e.g. Mess, Flat 101)",
                                    leadingIcon = Icons.Default.Group,
                                    accentColor = Color(0xFF2563EB),
                                    softTint = Color(0xFFEFF6FF),
                                    softBorder = Color(0xFF93C5FD),
                                    showChevron = existingGroupNames.isNotEmpty(),
                                    expanded = expandedGroupName && existingGroupNames.isNotEmpty(),
                                    modifier = Modifier.menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                )
                                if (existingGroupNames.isNotEmpty()) {
                                    ExposedDropdownMenu(
                                        expanded = expandedGroupName,
                                        onDismissRequest = { expandedGroupName = false },
                                        shape = RoundedCornerShape(14.dp),
                                        containerColor = Color.White,
                                        shadowElevation = 8.dp,
                                        border = BorderStroke(1.dp, Color(0xFF2563EB).copy(alpha = 0.25f)),
                                        modifier = Modifier.heightIn(max = 200.dp)
                                    ) {
                                        CompactCategorySuggestionList(
                                            headerTitle = "Existing Groups",
                                            query = groupName,
                                            allCategories = existingGroupNames,
                                            filteredCategories = existingGroupNames.filter {
                                                groupName.isBlank() || it.contains(groupName.trim(), ignoreCase = true)
                                            },
                                            selectedCategory = groupName,
                                            accentColor = Color(0xFF2563EB),
                                            softTint = Color(0xFFEFF6FF),
                                            onSelect = { selected ->
                                                groupName = selected
                                                expandedGroupName = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // 2. Account / Member Name Input (40dp slim)
                        MemberSlimTextField(
                            value = name,
                            onValueChange = { name = it },
                            placeholder = if (isGroup) "Group Member Name" else "Account Label / Name",
                            leadingIcon = Icons.Default.Person,
                            accentColor = accentColor,
                            softTint = softTint,
                            softBorder = softBorder
                        )

                        // 3. Account Type Dropdown (Personal Account only, 40dp slim)
                        if (!isGroup) {
                            ExposedDropdownMenuBox(
                                expanded = expandedAccountType,
                                onExpandedChange = { expandedAccountType = !expandedAccountType }
                            ) {
                                MemberSlimSelectBox(
                                    value = accountType,
                                    placeholder = "Account Type",
                                    leadingIcon = Icons.Default.Category,
                                    accentColor = Color(0xFF7C3AED),
                                    expanded = expandedAccountType,
                                    modifier = Modifier.menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                )
                                ExposedDropdownMenu(
                                    expanded = expandedAccountType,
                                    onDismissRequest = { expandedAccountType = false },
                                    shape = RoundedCornerShape(14.dp),
                                    containerColor = Color.White,
                                    shadowElevation = 8.dp,
                                    border = BorderStroke(1.dp, Color(0xFF7C3AED).copy(alpha = 0.25f)),
                                    modifier = Modifier.heightIn(max = 220.dp)
                                ) {
                                    CompactCategorySuggestionList(
                                        headerTitle = "Account Type",
                                        query = "",
                                        allCategories = accountTypes,
                                        filteredCategories = accountTypes,
                                        selectedCategory = accountType,
                                        accentColor = Color(0xFF7C3AED),
                                        softTint = Color(0xFFF5F3FF),
                                        onSelect = { type ->
                                            accountType = type
                                            expandedAccountType = false
                                        }
                                    )
                                }
                            }
                        }

                        // 4. Opening Balance (₹) (42dp slim)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = softTint,
                            border = BorderStroke(1.2.dp, softBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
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
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(accentColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "₹",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.sp,
                                        color = accentColor
                                    )
                                }
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (openingBalance.isEmpty()) {
                                        Text(
                                            text = "Opening Balance — 0.00",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accentColor.copy(alpha = 0.45f),
                                            maxLines = 1
                                        )
                                    }
                                    BasicTextField(
                                        value = openingBalance,
                                        onValueChange = { openingBalance = it },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        textStyle = TextStyle(
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF0F172A)
                                        ),
                                        cursorBrush = SolidColor(accentColor),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (openingBalance.isNotEmpty()) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Clear balance",
                                        tint = accentColor.copy(alpha = 0.7f),
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .clickable { openingBalance = "" }
                                    )
                                }
                            }
                        }

                        // 5. Sleek Compact Colorful Opening / Join Date Row (32dp)
                        val joinDateStr = joinDate?.let { dateFormat.format(it) } ?: "Select Date"
                        val isJoinToday = joinDateStr == dateFormat.format(Date())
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
                                    .clickable { showDatePicker(joinDate) { joinDate = it } }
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
                                        text = if (isGroup) "Join: $joinDateStr" else "Op Date: $joinDateStr",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF065F46),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (isJoinToday) Color(0xFF2563EB) else Color(0xFFEFF6FF),
                                border = BorderStroke(
                                    1.dp,
                                    if (isJoinToday) Color(0xFF1D4ED8) else Color(0xFF93C5FD)
                                ),
                                modifier = Modifier
                                    .height(32.dp)
                                    .clickable { joinDate = Date() }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Today",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isJoinToday) Color.White else Color(0xFF1D4ED8)
                                    )
                                }
                            }
                        }

                        // 6. Optional Exit Date Row (Group Members only, 32dp colorful)
                        if (isGroup) {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = Color(0xFFFFF1F2),
                                border = BorderStroke(1.dp, Color(0xFFFDA4AF)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(32.dp)
                                    .clickable { showDatePicker(exitDate) { exitDate = it } }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CalendarToday,
                                            contentDescription = "Select Exit Date",
                                            tint = Color(0xFFBE123C),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = exitDate?.let { "Exit: ${dateFormat.format(it)}" } ?: "Exit Date (Optional)",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (exitDate != null) Color(0xFF9F1239) else Color(0xFFBE123C).copy(alpha = 0.7f),
                                            maxLines = 1
                                        )
                                    }
                                    if (exitDate != null) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "Clear exit date",
                                            tint = Color(0xFFBE123C),
                                            modifier = Modifier
                                                .size(15.dp)
                                                .clip(CircleShape)
                                                .clickable { exitDate = null }
                                        )
                                    }
                                }
                            }
                        }

                        // Slim Gradient Submit Button (42dp)
                        val isFormValid = name.isNotBlank() && joinDate != null
                        val isLimitReached = !isProUser && allMembers.size >= 10
                        val submitBrush = when {
                            isLimitReached -> Brush.horizontalGradient(listOf(Color(0xFFDC2626), Color(0xFFB91C1C)))
                            isFormValid -> Brush.horizontalGradient(listOf(gradientStart, gradientEnd))
                            else -> Brush.horizontalGradient(listOf(Color(0xFFCBD5E1), Color(0xFFCBD5E1)))
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                                .height(42.dp)
                                .shadow(
                                    elevation = if (isFormValid || isLimitReached) 3.dp else 0.dp,
                                    shape = RoundedCornerShape(11.dp)
                                )
                                .clip(RoundedCornerShape(11.dp))
                                .background(submitBrush)
                                .clickable(enabled = isLimitReached || isFormValid) {
                                    if (isLimitReached) {
                                        showProDialog = true
                                        return@clickable
                                    }

                                    val balanceValue = openingBalance.toDoubleOrNull() ?: 0.0

                                    if (isGroup) {
                                        viewModel.addGroupMember(
                                            name = name.trim(),
                                            openingBalance = balanceValue,
                                            joinDate = joinDate!!,
                                            exitDate = exitDate,
                                            groupName = groupName.trim()
                                        )
                                    } else {
                                        viewModel.addPersonalAccount(
                                            accountName = name.trim(),
                                            accountType = accountType,
                                            openingBalance = balanceValue,
                                            joinDate = joinDate!!,
                                            exitDate = exitDate
                                        )
                                    }

                                    Toast.makeText(
                                        context,
                                        if (isGroup) "Group member added successfully ✅" else "Personal account added successfully ✅",
                                        Toast.LENGTH_SHORT
                                    ).show()

                                    val savedName = name.trim()
                                    val savedType = entryType

                                    name = ""
                                    groupName = ""
                                    openingBalance = ""
                                    joinDate = Date()
                                    exitDate = null

                                    DriveBackupManager.syncAutomatically(context)
                                    onAccountCreated?.invoke(savedType, savedName)
                                    onFormSubmitted()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isFormValid || isLimitReached) Color.White else Color(0xFF64748B),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = when {
                                        isLimitReached -> "👑 Upgrade to PRO"
                                        isGroup -> "Save Group Member"
                                        else -> "Save Personal Account"
                                    },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFormValid || isLimitReached) Color.White else Color(0xFF64748B)
                                )
                            }
                        }
                    }
                }
            }
        }

        // PRO Limit Dialog
        if (showProDialog) {
            AlertDialog(
                onDismissRequest = { showProDialog = false },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("👑 ", fontSize = 22.sp)
                        Text(
                            text = "PRO Version Required",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = Color(0xFF002B49)
                        )
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Free version is limited to 10 members / accounts (${allMembers.size}/10 created).",
                            fontSize = 14.sp,
                            color = Color.DarkGray
                        )
                        Text(
                            text = "Upgrade to the PRO Version to add unlimited group members and personal accounts!",
                            fontSize = 13.sp,
                            color = Color(0xFF1565C0),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showProDialog = false
                            context.startActivity(Intent(context, com.kushal.mealapp.ProBillingActivity::class.java))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Upgrade to PRO", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showProDialog = false }) {
                        Text("Cancel", color = Color.Gray)
                    }
                }
            )
        }

        GlobalCalculatorOverlay()
    }
}

@Composable
private fun MemberSlimTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    accentColor: Color,
    softTint: Color,
    softBorder: Color,
    showChevron: Boolean = false,
    expanded: Boolean = false,
    modifier: Modifier = Modifier
) {
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "memberFieldArrow"
    )
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (expanded) Color.White else softTint.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, if (expanded) accentColor else softBorder),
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
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0F172A)
                    ),
                    cursorBrush = SolidColor(accentColor),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (value.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = "Clear",
                    tint = Color(0xFF64748B),
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .clickable { onValueChange("") }
                )
            }
            if (showChevron) {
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
private fun MemberSlimSelectBox(
    value: String,
    placeholder: String,
    leadingIcon: ImageVector,
    accentColor: Color,
    expanded: Boolean,
    modifier: Modifier = Modifier
) {
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "memberSelectArrow"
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
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = value.ifBlank { placeholder },
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (value.isNotBlank()) Color(0xFF0F172A) else Color(0xFF64748B),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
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
