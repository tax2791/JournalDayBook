package database

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kushal.mealapp.BannerAdView
import com.kushal.mealapp.FloatingCalculatorState
import com.kushal.mealapp.GlobalCalculatorOverlay
import com.kushal.mealapp.GoogleSignInActivity
import com.kushal.mealapp.ProBillingActivity
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private enum class GroupDatePreset(val label: String) {
    DAY("Day"),
    MONTH("Month"),
    YEAR("Year"),
    ALL("All")
}

private data class GroupMemberBalanceRow(
    val member: Member,
    val groupLabel: String,
    val openingBalance: Double,
    val deposits: Double,
    val dividedShare: Double,
    val transferNet: Double,
    val closingBalance: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupExpenseScreen(
    viewModel: MealViewModel,
    onNavigateToAddMember: () -> Unit = {},
    onNavigateRoute: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val isProUser = remember(context) {
        context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
            .getBoolean("isProVersion", false)
    }
    val allMembers by viewModel.allMembers.collectAsState(initial = emptyList())
    val allGroupTransactions by viewModel.allGroupTransactions.collectAsState(initial = emptyList())
    val allMeals by viewModel.allMeals1.observeAsState(emptyList())

    val groupMembers = remember(allMembers) {
        allMembers.filter { it.type == "Group Member" }
    }

    val groupNames = remember(groupMembers) {
        val names = groupMembers.map { it.accountName?.takeIf { g -> g.isNotBlank() } ?: "Default Group" }
            .distinct()
            .sorted()
        listOf("All Groups") + names
    }
    var selectedGroup by remember { mutableStateOf("All Groups") }
    LaunchedEffect(groupNames) {
        if (selectedGroup !in groupNames) selectedGroup = "All Groups"
    }

    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val displayDateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    val todayCal = remember { Calendar.getInstance() }
    val todayStr = remember { dateFormat.format(todayCal.time) }
    val monthFromStr = remember {
        Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }.time.let { dateFormat.format(it) }
    }
    val monthToStr = remember {
        Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH)) }.time.let { dateFormat.format(it) }
    }
    val yearFromStr = remember {
        Calendar.getInstance().apply { set(Calendar.DAY_OF_YEAR, 1) }.time.let { dateFormat.format(it) }
    }
    val yearToStr = remember {
        Calendar.getInstance().apply { set(Calendar.DAY_OF_YEAR, getActualMaximum(Calendar.DAY_OF_YEAR)) }.time.let { dateFormat.format(it) }
    }

    var fromDate by remember { mutableStateOf("") }
    var toDate by remember { mutableStateOf("") }
    var txTypeFilter by remember { mutableStateOf("ALL") } // "ALL", "EXPENDITURE", "DEPOSIT"
    var activeSection by remember { mutableStateOf("BALANCES") } // "BALANCES" or "TRANSACTIONS"

    var showExpenseDialog by remember { mutableStateOf(false) }
    var showDepositDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var txToEdit by remember { mutableStateOf<GroupTransaction?>(null) }
    var txToDelete by remember { mutableStateOf<GroupTransaction?>(null) }

    val activePreset = when {
        fromDate == todayStr && toDate == todayStr -> GroupDatePreset.DAY
        fromDate == monthFromStr && toDate == monthToStr -> GroupDatePreset.MONTH
        fromDate == yearFromStr && toDate == yearToStr -> GroupDatePreset.YEAR
        fromDate.isEmpty() && toDate.isEmpty() -> GroupDatePreset.ALL
        else -> null
    }

    fun pickDate(initial: String, onPicked: (String) -> Unit) {
        val cal = Calendar.getInstance()
        if (initial.isNotBlank()) {
            try {
                dateFormat.parse(initial)?.let { cal.time = it }
            } catch (_: Exception) {}
        }
        DatePickerDialog(
            context,
            { _, y, m, d ->
                cal.set(y, m, d)
                onPicked(dateFormat.format(cal.time))
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    // Filtered members for selected group
    val scopedMembers = remember(groupMembers, selectedGroup) {
        if (selectedGroup == "All Groups") {
            groupMembers
        } else {
            groupMembers.filter {
                (it.accountName?.takeIf { g -> g.isNotBlank() } ?: "Default Group") == selectedGroup
            }
        }
    }

    // Group transactions scoped by selected group
    val groupScopedTx = remember(allGroupTransactions, selectedGroup) {
        if (selectedGroup == "All Groups") {
            allGroupTransactions
        } else {
            allGroupTransactions.filter {
                it.groupName.trim().ifEmpty { "Default Group" } == selectedGroup
            }
        }
    }

    val fromDateObj = remember(fromDate) {
        if (fromDate.isEmpty()) Date(0L)
        else {
            val d = try { dateFormat.parse(fromDate) } catch (_: Exception) { null }
            if (d != null) {
                Calendar.getInstance().apply {
                    time = d
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.time
            } else Date(0L)
        }
    }

    val toDateObj = remember(toDate) {
        if (toDate.isEmpty()) Date(Long.MAX_VALUE / 2)
        else {
            val d = try { dateFormat.parse(toDate) } catch (_: Exception) { null }
            if (d != null) {
                Calendar.getInstance().apply {
                    time = d
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.time
            } else Date(Long.MAX_VALUE / 2)
        }
    }

    // Transactions inside date filter [fromDate .. toDate]
    val periodTx = remember(groupScopedTx, fromDate, toDate) {
        groupScopedTx.filter { tx ->
            val d = dateFormat.format(tx.date)
            (fromDate.isEmpty() || d >= fromDate) && (toDate.isEmpty() || d <= toDate)
        }
    }

    // Avoid mixing legacy meal1 entries if the same member name exists in multiple groups
    val scopedLegacyMeals = remember(allMeals, groupMembers, scopedMembers) {
        val nameGroupCounts = groupMembers
            .groupBy { it.name }
            .mapValues { (_, list) ->
                list.map { it.accountName?.trim()?.takeIf { g -> g.isNotEmpty() } ?: "Default Group" }.distinct().size
            }
        val scopedNames = scopedMembers.map { it.name }.toSet()
        allMeals.filter { meal -> meal.name in scopedNames && (nameGroupCounts[meal.name] ?: 0) == 1 }
    }

    val balanceRows = remember(scopedMembers, groupScopedTx, scopedLegacyMeals, fromDateObj, toDateObj) {
        calculateGroupMemberReports(
            activeMembers = scopedMembers,
            allGroupTransactions = groupScopedTx,
            legacyMeals = scopedLegacyMeals,
            fromDateObj = fromDateObj,
            toDateObj = toDateObj
        ).map { report ->
            val gLabel = report.member.accountName?.takeIf { g -> g.isNotBlank() } ?: "Default Group"
            GroupMemberBalanceRow(
                member = report.member,
                groupLabel = gLabel,
                openingBalance = report.openingBalance,
                deposits = report.transferIn,
                dividedShare = report.expenditure,
                transferNet = report.transfer,
                closingBalance = report.closingBalance
            )
        }
    }

    val totalGroupExpenditure = remember(balanceRows) {
        balanceRows.sumOf { it.dividedShare }
    }
    val totalPeriodDeposits = remember(balanceRows) {
        balanceRows.sumOf { it.deposits }
    }
    val totalOpeningPlusDeposits = remember(balanceRows) {
        balanceRows.sumOf { it.openingBalance + it.deposits }
    }
    val perMemberShare = remember(totalGroupExpenditure, scopedMembers.size) {
        if (scopedMembers.isEmpty()) 0.0 else totalGroupExpenditure / scopedMembers.size.toDouble()
    }
    val groupPoolBalance = totalOpeningPlusDeposits - totalGroupExpenditure

    val visibleTransactions = remember(periodTx, txTypeFilter) {
        when (txTypeFilter) {
            "EXPENDITURE" -> periodTx.filter { it.transactionType == "EXPENDITURE" }
            "DEPOSIT" -> periodTx.filter { it.transactionType == "DEPOSIT" }
            "TRANSFER" -> periodTx.filter { it.transactionType == "TRANSFER" }
            else -> periodTx
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color(0xFFFCF7FB),
                drawerShape = RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp),
                modifier = Modifier.width(290.dp)
            ) {
                // Header Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFF0F766E), Color(0xFF0284C7), Color(0xFF4F46E5))
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(Color.White.copy(alpha = 0.24f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("👥", fontSize = 20.sp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Group Split",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                if (isProUser) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFFFFD700)
                                    ) {
                                        Text(
                                            "🌟 PRO",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF3E2723),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                "Group expenses & settlements",
                                fontSize = 11.5.sp,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "GROUP MENU",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = Color(0xFF64748B),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )

                // 1. Group Expenses & Split (current screen)
                NavigationDrawerItem(
                    label = { Text("Group Expenses & Split", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                    icon = { Icon(Icons.Outlined.Group, contentDescription = null, tint = Color(0xFFE11D48)) },
                    selected = true,
                    onClick = { scope.launch { drawerState.close() } },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                )

                // 2. Group Report
                NavigationDrawerItem(
                    label = { Text("Group Report", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                    icon = { Icon(Icons.Outlined.Assessment, contentDescription = null, tint = Color(0xFF0284C7)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onNavigateRoute("group_report")
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                )

                // 3. Add Group / Member
                NavigationDrawerItem(
                    label = { Text("Add Group / Member", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                    icon = { Icon(Icons.Outlined.GroupAdd, contentDescription = null, tint = Color(0xFF0F766E)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        if (!isProUser && allMembers.size >= 10) {
                            Toast.makeText(
                                context,
                                "Free plan limit reached (10 members). Upgrade to PRO for unlimited.",
                                Toast.LENGTH_SHORT
                            ).show()
                            context.startActivity(Intent(context, ProBillingActivity::class.java))
                        } else {
                            onNavigateToAddMember()
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                )

                // 4. Group Directory
                NavigationDrawerItem(
                    label = { Text("Group Directory", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                    icon = { Icon(Icons.Outlined.Groups, contentDescription = null, tint = Color(0xFF6366F1)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        if (groupMembers.isNotEmpty()) {
                            onNavigateRoute("entity_group")
                        } else {
                            Toast.makeText(context, "No groups or group members available!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = Color(0xFFBAE6FD)
                )

                // 5. Backup to Drive
                NavigationDrawerItem(
                    label = { Text("Backup to Drive", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                    icon = { Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color(0xFF2563EB)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        context.startActivity(Intent(context, GoogleSignInActivity::class.java))
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                )

                Spacer(modifier = Modifier.weight(1f))

                // Footer Chip
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(listOf(Color(0xFFECFDF5), Color(0xFFDBEAFE)))
                            )
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "👥 Mode: Group Expenses & Split",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { scope.launch { drawerState.open() } },
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.9f),
                        border = BorderStroke(0.8.dp, Color(0xFFCBD5E1)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Open group menu",
                                tint = Color(0xFF0F172A),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Group Expenses & Split",
                            color = Color(0xFF0F172A),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Auto split, deposits & transfers",
                            fontSize = 10.sp,
                            color = Color(0xFF64748B)
                        )
                    }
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (groupMembers.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Group,
                                contentDescription = null,
                                tint = Color(0xFF1565C0),
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "No Group Members Yet",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Add Group Members first so expenses can be divided equally and deposits tracked.",
                                fontSize = 11.sp,
                                color = Color(0xFF64748B),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = onNavigateToAddMember,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Text("Add Group Member", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            } else {
                // Sleek Compact Action Buttons Row: + Expense | + Deposit | ⇄ Transfer
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = { showExpenseDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp),
                            shape = RoundedCornerShape(11.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C))
                        ) {
                            Text("+ Expense", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }

                        Button(
                            onClick = { showDepositDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp),
                            shape = RoundedCornerShape(11.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                        ) {
                            Text("+ Deposit", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }

                        Button(
                            onClick = { showTransferDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp),
                            shape = RoundedCornerShape(11.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                            enabled = scopedMembers.size >= 2
                        ) {
                            Text("⇄ Transfer", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }

                // Sleek Compact Group Summary Card
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0xFF0F2942), Color(0xFF1D4ED8))
                                    )
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$selectedGroup Summary",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = "${scopedMembers.size} Members",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                SummaryMetricColumn("Total Exp.", "₹${formatCurrency(totalGroupExpenditure)}", Color(0xFFFFCC80))
                                SummaryMetricColumn("Per Member", "₹${formatCurrency(perMemberShare)}", Color(0xFF90CAF9))
                                SummaryMetricColumn("Deposits", "₹${formatCurrency(totalPeriodDeposits)}", Color(0xFFA5D6A7))
                                SummaryMetricColumn(
                                    "Pool Bal.",
                                    "₹${formatCurrency(groupPoolBalance)}",
                                    if (groupPoolBalance >= 0) Color(0xFF80CBC4) else Color(0xFFEF9A9A)
                                )
                            }
                        }
                    }
                }

                // Group Selector + Date Presets + Custom Pickers
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (groupNames.size > 2) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    groupNames.forEach { gName ->
                                        val isSelected = selectedGroup == gName
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { selectedGroup = gName },
                                            label = { Text(gName, fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }

                            // Quick Date Tabs: Day | Month | Year | All
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                GroupDatePreset.entries.forEach { preset ->
                                    val selected = activePreset == preset
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) Color(0xFF1565C0) else Color(0xFFE3F2FD),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(32.dp)
                                            .clickable {
                                                when (preset) {
                                                    GroupDatePreset.DAY -> {
                                                        fromDate = todayStr
                                                        toDate = todayStr
                                                    }
                                                    GroupDatePreset.MONTH -> {
                                                        fromDate = monthFromStr
                                                        toDate = monthToStr
                                                    }
                                                    GroupDatePreset.YEAR -> {
                                                        fromDate = yearFromStr
                                                        toDate = yearToStr
                                                    }
                                                    GroupDatePreset.ALL -> {
                                                        fromDate = ""
                                                        toDate = ""
                                                    }
                                                }
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = preset.label,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) Color.White else Color(0xFF0D47A1)
                                            )
                                        }
                                    }
                                }
                            }

                            // Custom From / To Pickers
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clickable { pickDate(fromDate) { fromDate = it } }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFF1565C0))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (fromDate.isEmpty()) "From: All" else "From: $fromDate", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clickable { pickDate(toDate) { toDate = it } }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color(0xFF1565C0))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (toDate.isEmpty()) "To: All" else "To: $toDate", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }

                // Section Switcher: Member Balances | Group Transactions
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "BALANCES" to "Member Balances (${balanceRows.size})",
                            "TRANSACTIONS" to "Transactions (${periodTx.size})"
                        ).forEach { (key, label) ->
                            val selected = activeSection == key
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) Color(0xFF0F2942) else Color.White,
                                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clickable { activeSection = key }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else Color(0xFF334155)
                                    )
                                }
                            }
                        }
                    }
                }

                if (activeSection == "BALANCES") {
                    items(balanceRows, key = { it.member.id }) { row ->
                        val isPositive = row.closingBalance >= 0.0
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = row.member.name,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0F172A)
                                        )
                                        Text(
                                            text = row.groupLabel,
                                            fontSize = 11.sp,
                                            color = Color(0xFF64748B)
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isPositive) Color(0xFFE8F5E9) else Color(0xFFFFEBEE)
                                    ) {
                                        Text(
                                            text = "${if (isPositive) "+" else "-"}₹${formatCurrency(kotlin.math.abs(row.closingBalance))}",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isPositive) Color(0xFF2E7D32) else Color(0xFFC62828),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(color = Color(0xFFF1F5F9))
                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    MemberStatItem("Opening", "₹${formatCurrency(row.openingBalance)}", Color(0xFF475569))
                                    MemberStatItem("Deposited", "+₹${formatCurrency(row.deposits)}", Color(0xFF2E7D32))
                                    MemberStatItem(
                                        "Transfer",
                                        "${if (row.transferNet >= 0) "+" else "-"}₹${formatCurrency(kotlin.math.abs(row.transferNet))}",
                                        if (row.transferNet >= 0) Color(0xFF1565C0) else Color(0xFFEF6C00)
                                    )
                                    MemberStatItem("Exp. Share", "-₹${formatCurrency(row.dividedShare)}", Color(0xFFE65100))
                                    MemberStatItem(
                                        if (isPositive) "Credit" else "Due",
                                        "₹${formatCurrency(kotlin.math.abs(row.closingBalance))}",
                                        if (isPositive) Color(0xFF2E7D32) else Color(0xFFC62828)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "ALL" to "All",
                                "EXPENDITURE" to "Expenditures",
                                "DEPOSIT" to "Deposits",
                                "TRANSFER" to "Transfers"
                            ).forEach { (key, label) ->
                                FilterChip(
                                    selected = txTypeFilter == key,
                                    onClick = { txTypeFilter = key },
                                    label = { Text(label, fontSize = 11.sp) }
                                )
                            }
                        }
                    }

                    if (visibleTransactions.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No group transactions recorded for this filter.",
                                    fontSize = 13.sp,
                                    color = Color(0xFF64748B),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp)
                                )
                            }
                        }
                    } else {
                        items(visibleTransactions, key = { it.id }) { tx ->
                            val isDeposit = tx.transactionType == "DEPOSIT"
                            val isTransfer = tx.transactionType == "TRANSFER"
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isTransfer -> Color(0xFFE3F2FD)
                                                    isDeposit -> Color(0xFFE8F5E9)
                                                    else -> Color(0xFFFFF3E0)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            when {
                                                isTransfer -> "⇄"
                                                isDeposit -> "💰"
                                                else -> "🛒"
                                            },
                                            fontSize = 18.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = when {
                                                isTransfer -> "${tx.memberName} → ${tx.category}"
                                                isDeposit -> "${tx.memberName} (Deposit)"
                                                else -> "${tx.category}: ${tx.description.ifBlank { "Group Expense" }}"
                                            },
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0F172A)
                                        )
                                        val sub = buildString {
                                            append(displayDateFormat.format(tx.date))
                                            append(" • ")
                                            append(tx.groupName.ifBlank { "Default Group" })
                                            if (isTransfer && tx.description.isNotBlank()) {
                                                append(" • ${tx.description}")
                                            } else if (!isDeposit && !isTransfer && tx.memberName.isNotBlank()) {
                                                append(" • Paid by ${tx.memberName}")
                                            } else if (isDeposit && tx.description.isNotBlank()) {
                                                append(" • ${tx.description}")
                                            }
                                        }
                                        Text(text = sub, fontSize = 11.sp, color = Color(0xFF64748B))
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = when {
                                                isTransfer -> "⇄ ₹${formatCurrency(tx.amount)}"
                                                isDeposit -> "+₹${formatCurrency(tx.amount)}"
                                                else -> "-₹${formatCurrency(tx.amount)}"
                                            },
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = when {
                                                isTransfer -> Color(0xFF1565C0)
                                                isDeposit -> Color(0xFF2E7D32)
                                                else -> Color(0xFFE65100)
                                            }
                                        )
                                        Row {
                                            IconButton(onClick = { txToEdit = tx }, modifier = Modifier.size(28.dp)) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp), tint = Color(0xFF1565C0))
                                            }
                                            IconButton(onClick = { txToDelete = tx }, modifier = Modifier.size(28.dp)) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp), tint = Color(0xFFD32F2F))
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
    }

    if (showExpenseDialog) {
        GroupExpenseEntryDialog(
            groupMembers = scopedMembers,
            defaultGroup = if (selectedGroup == "All Groups") (groupNames.getOrElse(1) { "Default Group" }) else selectedGroup,
            onDismiss = { showExpenseDialog = false },
            onSave = { groupName, paidBy, category, description, amount, date ->
                viewModel.addGroupTransaction(
                    GroupTransaction(
                        groupName = groupName,
                        memberName = paidBy,
                        transactionType = "EXPENDITURE",
                        category = category,
                        description = description,
                        amount = amount,
                        date = date
                    ),
                    context = context
                )
                Toast.makeText(context, "Group expenditure added & split ✅", Toast.LENGTH_SHORT).show()
                showExpenseDialog = false
            }
        )
    }

    if (showDepositDialog) {
        GroupDepositEntryDialog(
            groupMembers = scopedMembers,
            onDismiss = { showDepositDialog = false },
            onSave = { member, amount, remark, date ->
                val gName = member.accountName?.takeIf { it.isNotBlank() } ?: "Default Group"
                viewModel.addGroupTransaction(
                    GroupTransaction(
                        groupName = gName,
                        memberName = member.name,
                        transactionType = "DEPOSIT",
                        category = "Deposit",
                        description = remark,
                        amount = amount,
                        date = date
                    ),
                    context = context
                )
                Toast.makeText(context, "Deposit saved & balance updated ✅", Toast.LENGTH_SHORT).show()
                showDepositDialog = false
            }
        )
    }

    if (showTransferDialog) {
        GroupTransferEntryDialog(
            groupMembers = scopedMembers,
            onDismiss = { showTransferDialog = false },
            onSave = { fromMember, toMember, amount, remark, date ->
                val gName = fromMember.accountName?.takeIf { it.isNotBlank() }
                    ?: toMember.accountName?.takeIf { it.isNotBlank() }
                    ?: "Default Group"
                viewModel.addGroupTransaction(
                    GroupTransaction(
                        groupName = gName,
                        memberName = fromMember.name,
                        transactionType = "TRANSFER",
                        category = toMember.name,
                        description = remark,
                        amount = amount,
                        date = date
                    ),
                    context = context
                )
                Toast.makeText(context, "Transfer saved & balances adjusted ✅", Toast.LENGTH_SHORT).show()
                showTransferDialog = false
            }
        )
    }

    txToEdit?.let { editing ->
        EditGroupTransactionDialog(
            transaction = editing,
            onDismiss = { txToEdit = null },
            onSave = { updated ->
                viewModel.updateGroupTransaction(updated, context)
                Toast.makeText(context, "Transaction updated ✅", Toast.LENGTH_SHORT).show()
                txToEdit = null
            }
        )
    }

    txToDelete?.let { deleting ->
        AlertDialog(
            onDismissRequest = { txToDelete = null },
            title = { Text("Delete Group Transaction?", fontWeight = FontWeight.Bold) },
            text = { Text("Remove ${deleting.transactionType.lowercase()} of ₹${formatCurrency(deleting.amount)}?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteGroupTransaction(deleting, context)
                        txToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { txToDelete = null }) { Text("Cancel") }
            }
        )
    }

    GlobalCalculatorOverlay()
    }
}

@Composable
private fun SummaryMetricColumn(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = valueColor)
    }
}

@Composable
private fun MemberStatItem(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 10.sp, color = Color(0xFF64748B))
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupExpenseEntryDialog(
    groupMembers: List<Member>,
    defaultGroup: String,
    onDismiss: () -> Unit,
    onSave: (
        groupName: String,
        paidBy: String,
        category: String,
        description: String,
        amount: Double,
        date: Date
    ) -> Unit
) {
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val categories = listOf("Grocery", "Vegetables", "Milk & Dairy", "Gas / Fuel", "Electricity", "Rent", "Travel", "Other")
    val groupNames = remember(groupMembers) {
        groupMembers.map { it.accountName?.takeIf { g -> g.isNotBlank() } ?: "Default Group" }.distinct().sorted()
    }

    var selectedGroup by remember { mutableStateOf(if (defaultGroup in groupNames) defaultGroup else groupNames.firstOrNull() ?: "Default Group") }
    var expandedGroup by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("Grocery") }
    var expandedCat by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var paidBy by remember { mutableStateOf("") } // empty = Group Fund
    var expandedPaidBy by remember { mutableStateOf(false) }
    var selectedDate by remember { mutableStateOf(Date()) }

    val membersInGroup = remember(groupMembers, selectedGroup) {
        groupMembers.filter { (it.accountName?.takeIf { g -> g.isNotBlank() } ?: "Default Group") == selectedGroup }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🛒 Add Group Expenditure", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (groupNames.size > 1) {
                    ExposedDropdownMenuBox(expanded = expandedGroup, onExpandedChange = { expandedGroup = !expandedGroup }) {
                        OutlinedTextField(
                            value = selectedGroup,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Group") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedGroup) },
                            modifier = Modifier
                                .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expandedGroup, onDismissRequest = { expandedGroup = false }) {
                            groupNames.forEach { g ->
                                DropdownMenuItem(
                                    text = { Text(g) },
                                    onClick = {
                                        selectedGroup = g
                                        paidBy = ""
                                        expandedGroup = false
                                    }
                                )
                            }
                        }
                    }
                }

                ExposedDropdownMenuBox(expanded = expandedCat, onExpandedChange = { expandedCat = !expandedCat }) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedCat) },
                        modifier = Modifier
                            .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expandedCat, onDismissRequest = { expandedCat = false }) {
                        categories.forEach { cat ->
                            DropdownMenuItem(text = { Text(cat) }, onClick = { category = cat; expandedCat = false })
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Item / Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Total Amount (₹) — Divided by ${membersInGroup.size.coerceAtLeast(1)}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                ExposedDropdownMenuBox(expanded = expandedPaidBy, onExpandedChange = { expandedPaidBy = !expandedPaidBy }) {
                    OutlinedTextField(
                        value = paidBy.ifBlank { "Group Fund / Common Pool" },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Paid By") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedPaidBy) },
                        modifier = Modifier
                            .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expandedPaidBy, onDismissRequest = { expandedPaidBy = false }) {
                        DropdownMenuItem(
                            text = { Text("Group Fund / Common Pool") },
                            onClick = { paidBy = ""; expandedPaidBy = false }
                        )
                        membersInGroup.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m.name) },
                                onClick = { paidBy = m.name; expandedPaidBy = false }
                            )
                        }
                    }
                }

                if (paidBy.isNotBlank()) {
                    Text(
                        text = "Paid amount will be credited to $paidBy's deposit account & split equally across ${membersInGroup.size.coerceAtLeast(1)} members.",
                        fontSize = 11.sp,
                        color = Color(0xFF1565C0)
                    )
                }

                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { time = selectedDate }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                cal.set(y, m, d)
                                selectedDate = cal.time
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Date: ${dateFormat.format(selectedDate)}")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt <= 0.0) {
                        Toast.makeText(context, "Enter valid amount", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onSave(selectedGroup, paidBy, category, description.trim(), amt, selectedDate)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF57C00))
            ) {
                Text("Save & Split", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupDepositEntryDialog(
    groupMembers: List<Member>,
    onDismiss: () -> Unit,
    onSave: (member: Member, amount: Double, remark: String, date: Date) -> Unit
) {
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }

    var selectedMember by remember { mutableStateOf(groupMembers.firstOrNull()) }
    var expandedMember by remember { mutableStateOf(false) }
    var amountText by remember { mutableStateOf("") }
    var remark by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(Date()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("💰 Member Deposit", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(expanded = expandedMember, onExpandedChange = { expandedMember = !expandedMember }) {
                    OutlinedTextField(
                        value = selectedMember?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Group Member") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedMember) },
                        modifier = Modifier
                            .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expandedMember, onDismissRequest = { expandedMember = false }) {
                        groupMembers.forEach { m ->
                            val gLabel = m.accountName?.takeIf { it.isNotBlank() } ?: "Default Group"
                            DropdownMenuItem(
                                text = { Text("${m.name} ($gLabel)") },
                                onClick = { selectedMember = m; expandedMember = false }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Deposit Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = remark,
                    onValueChange = { remark = it },
                    label = { Text("Remark / Mode (e.g. Cash, UPI)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { time = selectedDate }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                cal.set(y, m, d)
                                selectedDate = cal.time
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Date: ${dateFormat.format(selectedDate)}")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val member = selectedMember ?: return@Button
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt <= 0.0) {
                        Toast.makeText(context, "Enter valid deposit amount", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onSave(member, amt, remark.trim(), selectedDate)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
            ) {
                Text("Save Deposit", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditGroupTransactionDialog(
    transaction: GroupTransaction,
    onDismiss: () -> Unit,
    onSave: (GroupTransaction) -> Unit
) {
    val context = LocalContext.current
    var description by remember { mutableStateOf(transaction.description) }
    var amountText by remember { mutableStateOf(transaction.amount.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (transaction.transactionType) {
                    "DEPOSIT" -> "Edit Deposit"
                    "TRANSFER" -> "Edit Member Transfer"
                    else -> "Edit Group Expense"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description / Remark") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt <= 0.0) {
                        Toast.makeText(context, "Enter valid amount", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onSave(transaction.copy(description = description.trim(), amount = amt))
                }
            ) {
                Text("Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupTransferEntryDialog(
    groupMembers: List<Member>,
    onDismiss: () -> Unit,
    onSave: (fromMember: Member, toMember: Member, amount: Double, remark: String, date: Date) -> Unit
) {
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }

    var fromMember by remember { mutableStateOf(groupMembers.firstOrNull()) }
    var toMember by remember {
        val initialSender = groupMembers.firstOrNull()
        val senderGroup = initialSender?.accountName?.trim()?.takeIf { it.isNotEmpty() } ?: "Default Group"
        mutableStateOf(
            groupMembers.firstOrNull {
                it.id != initialSender?.id &&
                    (it.accountName?.trim()?.takeIf { g -> g.isNotEmpty() } ?: "Default Group") == senderGroup
            }
        )
    }
    var expandedFrom by remember { mutableStateOf(false) }
    var expandedTo by remember { mutableStateOf(false) }
    var amountText by remember { mutableStateOf("") }
    var remark by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(Date()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("⇄ Member Transfer / Settlement", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(expanded = expandedFrom, onExpandedChange = { expandedFrom = !expandedFrom }) {
                    OutlinedTextField(
                        value = fromMember?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("From Member (Paid / Sender)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedFrom) },
                        modifier = Modifier
                            .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expandedFrom, onDismissRequest = { expandedFrom = false }) {
                        groupMembers.forEach { m ->
                            val gLabel = m.accountName?.trim()?.takeIf { it.isNotEmpty() } ?: "Default Group"
                            DropdownMenuItem(
                                text = { Text("${m.name} ($gLabel)") },
                                onClick = {
                                    fromMember = m
                                    val sameGroupMembers = groupMembers.filter {
                                        (it.accountName?.trim()?.takeIf { g -> g.isNotEmpty() } ?: "Default Group") == gLabel &&
                                            it.id != m.id
                                    }
                                    if (toMember == null || sameGroupMembers.none { it.id == toMember?.id }) {
                                        toMember = sameGroupMembers.firstOrNull()
                                    }
                                    expandedFrom = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(expanded = expandedTo, onExpandedChange = { expandedTo = !expandedTo }) {
                    OutlinedTextField(
                        value = toMember?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("To Member (Received / Receiver)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedTo) },
                        modifier = Modifier
                            .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expandedTo, onDismissRequest = { expandedTo = false }) {
                        val senderGroup = fromMember?.accountName?.trim()?.takeIf { it.isNotEmpty() } ?: "Default Group"
                        groupMembers.filter {
                            it.id != fromMember?.id &&
                                (fromMember == null || (it.accountName?.trim()?.takeIf { g -> g.isNotEmpty() } ?: "Default Group") == senderGroup)
                        }.forEach { m ->
                            val gLabel = m.accountName?.trim()?.takeIf { it.isNotEmpty() } ?: "Default Group"
                            DropdownMenuItem(
                                text = { Text("${m.name} ($gLabel)") },
                                onClick = {
                                    toMember = m
                                    expandedTo = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Transfer Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = remark,
                    onValueChange = { remark = it },
                    label = { Text("Remark / Mode (e.g. Cash, UPI)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (fromMember != null && toMember != null) {
                    Text(
                        text = "${fromMember!!.name}'s balance increases (+) and ${toMember!!.name}'s balance adjusts (-) by transfer amount.",
                        fontSize = 11.sp,
                        color = Color(0xFF1565C0)
                    )
                }

                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { time = selectedDate }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                cal.set(y, m, d)
                                selectedDate = cal.time
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Date: ${dateFormat.format(selectedDate)}")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sender = fromMember ?: return@Button
                    val receiver = toMember ?: return@Button
                    val senderGroup = sender.accountName?.trim()?.takeIf { it.isNotEmpty() } ?: "Default Group"
                    val receiverGroup = receiver.accountName?.trim()?.takeIf { it.isNotEmpty() } ?: "Default Group"
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (sender.id == receiver.id || senderGroup != receiverGroup || amt <= 0.0) {
                        Toast.makeText(context, "Select distinct members from the same group and valid amount", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onSave(sender, receiver, amt, remark.trim(), selectedDate)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1565C0))
            ) {
                Text("Save Transfer", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
