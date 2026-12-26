@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterialApi::class)
@file:Suppress("UsingMaterialAndMaterial3Libraries")

package database

import android.annotation.SuppressLint
import android.os.Build
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Card
import androidx.compose.material.Divider
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kushal.mealapp.BannerAdView
import com.vanpra.composematerialdialogs.rememberMaterialDialogState
import java.time.LocalDate
import kotlinx.coroutines.launch

private const val ALL_OPTION = "All"

@RequiresApi(Build.VERSION_CODES.O)
@SuppressLint("DefaultLocale")
@Composable
fun Listwise(
    viewModel: MealViewModel,
    onNavigateToAddExp: () -> Unit = {},
    isEmbedded: Boolean = false
) {
    val allMeals1 by viewModel.allMeals1.observeAsState(emptyList())
    val allMembers by viewModel.allMembers.collectAsState(initial = emptyList())

    // --- Filter States (Default to Current Month) ---
    val currentLocalDate = remember { LocalDate.now() }
    val defaultFromDateStr = remember {
        val firstDay = currentLocalDate.withDayOfMonth(1)
        formatDate(firstDay.toDate())
    }
    val defaultToDateStr = remember {
        val lastDay = currentLocalDate.withDayOfMonth(currentLocalDate.lengthOfMonth())
        formatDate(lastDay.toDate())
    }

    var fromDate by remember { mutableStateOf(defaultFromDateStr) }
    var toDate by remember { mutableStateOf(defaultToDateStr) }
    var selectedNames by remember { mutableStateOf(setOf(ALL_OPTION)) } // Multi-select Name filter
    var selectedItems by remember { mutableStateOf(setOf(ALL_OPTION)) } // Multi-select Item filter
    var selectedTypes by remember { mutableStateOf(setOf("Expenditure")) } // Multi-select Type filter (defaults to Expenditure)
    var groupingMode by remember { mutableStateOf("DATE") } // "DATE", "ITEM", "NAME"

    val transactionTypeOptions = remember {
        listOf("All", "Expenditure", "Receipt", "Transfer In", "Transfer Out")
    }

    // Dialog states for Date Pickers
    val fromDateDialogState = rememberMaterialDialogState()
    val toDateDialogState = rememberMaterialDialogState()

    // --- Derived Data for Filters (Personal Accounts only, separate from Group Members) ---
    val personalMembers = remember(allMembers) {
        allMembers.filter { it.type == "Personal Account" }
    }
    val groupOnlyNames = remember(allMembers, personalMembers) {
        val personalNames = personalMembers.map { it.name }.toSet()
        allMembers.filter { it.type == "Group Member" }.map { it.name }.toSet() - personalNames
    }
    val personalMeals = remember(allMeals1, groupOnlyNames) {
        allMeals1.filter { it.name !in groupOnlyNames }
    }
    val uniqueMealNames = remember(personalMembers) {
        (personalMembers.map { it.name }.distinct() + ALL_OPTION).sorted()
    }
    val uniqueMealItems = remember(personalMeals) {
        (personalMeals.map { it.item }.distinct() + ALL_OPTION).sorted()
    }

    val nameFilterDisplay = remember(selectedNames) {
        if (selectedNames.isEmpty() || ALL_OPTION in selectedNames) ALL_OPTION else selectedNames.joinToString(", ")
    }
    val itemFilterDisplay = remember(selectedItems) {
        if (selectedItems.isEmpty() || ALL_OPTION in selectedItems) ALL_OPTION else selectedItems.joinToString(", ")
    }

fun getTransactionDelta(meal: Meal1): Double {
    val isReceipt = meal.item.startsWith("Receipt", ignoreCase = true) || meal.item.equals("Deposit", ignoreCase = true)
    val isTransferIn = meal.item.equals("Transfer In", ignoreCase = true)
    val isTransferOut = meal.item.equals("Transfer Out", ignoreCase = true)

    return when {
        isReceipt || isTransferIn -> kotlin.math.abs(meal.price)
        isTransferOut -> -kotlin.math.abs(meal.price)
        else -> -kotlin.math.abs(meal.price)
    }
}

    // Map of transaction ID to cumulative running balance up to that transaction (Personal Accounts only)
    val runningBalancesMap = remember(personalMeals, personalMembers) {
        val map = mutableMapOf<Int, Double>()
        val memberBalMap = mutableMapOf<String, Double>()

        // Initialize each personal account's starting balance from the Member table
        personalMembers.forEach { member ->
            memberBalMap[member.name] = member.openingBalance
        }

        // Chronological sorting guarantees retrospective adjustment for backdated entries
        val sortedAll = personalMeals.sortedWith(compareBy<Meal1> { it.date.time }.thenBy { it.id })
        sortedAll.forEach { m ->
            val current = memberBalMap[m.name] ?: 0.0
            val delta = getTransactionDelta(m)
            val updated = current + delta
            memberBalMap[m.name] = updated
            map[m.id] = updated
        }
        map
    }

    // Opening Balance prior to From Date (Personal Accounts only)
    val openingBalancesMap = remember(personalMeals, personalMembers, fromDate) {
        val map = mutableMapOf<String, Double>()
        personalMembers.forEach { member ->
            map[member.name] = member.openingBalance
        }

        if (fromDate.isNotEmpty()) {
            personalMeals.filter { formatDate(it.date) < fromDate }.forEach { m ->
                val delta = getTransactionDelta(m)
                map[m.name] = (map[m.name] ?: 0.0) + delta
            }
        }
        map
    }

    val filteredOpeningBalances = remember(openingBalancesMap, selectedNames) {
        if (selectedNames.isEmpty() || ALL_OPTION in selectedNames) {
            openingBalancesMap.filterValues { it != 0.0 }
        } else {
            openingBalancesMap.filterKeys { it in selectedNames }
        }
    }

    // Map of Date String -> Map of Personal Account Name -> cumulative opening balance at start of that date
    val dateMemberOpeningMap = remember(personalMeals, personalMembers) {
        val dateMap = mutableMapOf<String, Map<String, Double>>()
        val currentMemberBalMap = mutableMapOf<String, Double>()

        personalMembers.forEach { member ->
            currentMemberBalMap[member.name] = member.openingBalance
        }

        val sortedAll = personalMeals.sortedWith(compareBy<Meal1> { it.date.time }.thenBy { it.id })
        var currentProcessedDate = ""

        sortedAll.forEach { m ->
            val dateStr = formatDate(m.date)
            if (dateStr != currentProcessedDate) {
                dateMap[dateStr] = currentMemberBalMap.toMap()
                currentProcessedDate = dateStr
            }
            val current = currentMemberBalMap[m.name] ?: 0.0
            val delta = getTransactionDelta(m)
            currentMemberBalMap[m.name] = current + delta
        }
        dateMap
    }

    // --- Filter Logic ---
    val filteredMeals = remember(personalMeals, fromDate, toDate, selectedNames, selectedItems, selectedTypes) {
        personalMeals.filter { meal ->
            val mealDate = formatDate(meal.date)

            val isDateInRange = (fromDate.isEmpty() || mealDate >= fromDate) &&
                    (toDate.isEmpty() || mealDate <= toDate)

            val isNameMatch = when {
                selectedNames.isEmpty() -> false
                ALL_OPTION in selectedNames -> true
                else -> meal.name in selectedNames
            }

            val isItemMatch = when {
                selectedItems.isEmpty() -> false
                ALL_OPTION in selectedItems -> true
                else -> meal.item in selectedItems
            }

            val isTypeMatch = when {
                selectedTypes.isEmpty() -> false
                ALL_OPTION in selectedTypes -> true
                else -> {
                    var match = false
                    if ("Expenditure" in selectedTypes) {
                        val isExp = !meal.item.startsWith("Receipt", ignoreCase = true) &&
                                !meal.item.equals("Deposit", ignoreCase = true) &&
                                !meal.item.equals("Transfer In", ignoreCase = true) &&
                                !meal.item.equals("Transfer Out", ignoreCase = true)
                        if (isExp) match = true
                    }
                    if ("Receipt" in selectedTypes) {
                        val isRec = meal.item.startsWith("Receipt", ignoreCase = true) ||
                                meal.item.equals("Deposit", ignoreCase = true)
                        if (isRec) match = true
                    }
                    if ("Transfer In" in selectedTypes) {
                        val isTransIn = meal.item.equals("Transfer In", ignoreCase = true)
                        if (isTransIn) match = true
                    }
                    if ("Transfer Out" in selectedTypes) {
                        val isTransOut = meal.item.equals("Transfer Out", ignoreCase = true) || meal.price < 0
                        if (isTransOut) match = true
                    }
                    match
                }
            }

            isDateInRange && isNameMatch && isItemMatch && isTypeMatch
        }.sortedWith(compareBy<Meal1> { it.date.time }.thenBy { it.id })
    }

    val totalAmount = remember(filteredMeals) {
        filteredMeals.sumOf { getTransactionDelta(it) }
    }

    val totalBalance = remember(filteredMeals, runningBalancesMap) {
        filteredMeals
            .groupBy { it.name }
            .values
            .sumOf { accountMeals ->
                val lastMeal = accountMeals.lastOrNull()
                if (lastMeal != null) runningBalancesMap[lastMeal.id] ?: 0.0 else 0.0
            }
    }

    val accountsInFilteredMeals = remember(filteredMeals) {
        filteredMeals.map { it.name }.toSet()
    }

    val accountsWithNoTransactions = remember(personalMembers, accountsInFilteredMeals, selectedNames) {
        val targetNames = if (selectedNames.isEmpty() || ALL_OPTION in selectedNames) {
            personalMembers.map { it.name }.distinct().sorted()
        } else {
            selectedNames.toList().sorted()
        }
        targetNames.filter { it !in accountsInFilteredMeals }
    }

    // Auto-scroll list state
    val listState = rememberLazyListState()

    LaunchedEffect(filteredMeals.size) {
        if (filteredMeals.isNotEmpty()) {
            val targetIndex = (filteredMeals.size - 5).coerceAtLeast(0)
            listState.scrollToItem(targetIndex)
        }
    }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val showFullDescription: (String) -> Unit = { fullText ->
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = fullText,
                duration = SnackbarDuration.Short
            )
        }
    }

    Scaffold(
        modifier = if (isEmbedded) {
            Modifier.fillMaxSize()
        } else {
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
        },
        containerColor = if (isEmbedded) Color.Transparent else androidx.compose.material3.MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    containerColor = Color(0xFF1E293B),
                    contentColor = Color.White
                ) {
                    Text(
                        text = data.visuals.message,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        bottomBar = {
            if (!isEmbedded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colors.background)
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BannerAdView()
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 12.dp, vertical = if (isEmbedded) 4.dp else 12.dp)
        ) {
            // Smart AI Math Expression Calculation Box (shown inline only when standalone; combined view provides toggle icon in top bar)
            if (!isEmbedded) {
                com.kushal.mealapp.SmartMathCalculationBoxShared(
                    mealViewModel = viewModel,
                    title = "Free AI Math Expression Box",
                    cardBg = Color(0xFFF3E5F5),
                    borderColor = Color(0xFFCE93D8),
                    accentColor = Color(0xFF6A1B9A),
                    digitBg = Color(0xFFE1BEE7),
                    digitTextColor = Color(0xFF4A148C)
                )

                Spacer(modifier = Modifier.height(6.dp))
            }

            // Filter Controls (identical to SummaryTable)
            FilterControlsListwise(
                fromDate = fromDate,
                toDate = toDate,
                selectedNames = selectedNames,
                onNamesSelected = { selectedNames = it },
                uniqueNames = uniqueMealNames,
                selectedItems = selectedItems,
                onItemsSelected = { selectedItems = it },
                uniqueItems = uniqueMealItems,
                selectedTypes = selectedTypes,
                onTypesSelected = { selectedTypes = it },
                transactionTypeOptions = transactionTypeOptions,
                fromDateDialogState = fromDateDialogState,
                toDateDialogState = toDateDialogState,
                onResetDates = {
                    fromDate = defaultFromDateStr
                    toDate = defaultToDateStr
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Grouping Mode Switcher Pill + Compact Export Icon Menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    backgroundColor = Color.White,
                    elevation = 2.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val modes = listOf("DATE" to "📅 Date", "ITEM" to "🏷️ Item", "NAME" to "👤 Account")
                        modes.forEach { (modeKey, modeTitle) ->
                            val isSelected = groupingMode == modeKey
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isSelected) Color(0xFF1565C0) else Color.Transparent)
                                    .clickable { groupingMode = modeKey },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = modeTitle,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.5.sp,
                                    color = if (isSelected) Color.White else Color(0xFF0D47A1),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Compact Export Icon Menu (PDF / Excel)
                ExportMenuButton(
                    onExportPdf = {
                        if (filteredMeals.isEmpty()) {
                            Toast.makeText(context, "No transactions to export", Toast.LENGTH_SHORT).show()
                        } else {
                            val pdfFile = MemberReportExporter.exportSummaryToPdf(
                                context, filteredMeals, fromDate, toDate, nameFilterDisplay, itemFilterDisplay
                            )
                            if (pdfFile != null) {
                                Toast.makeText(context, "Report PDF Exported ✅", Toast.LENGTH_SHORT).show()
                                MemberReportExporter.shareOrOpenFile(
                                    context, pdfFile, "application/pdf", "Share Listwise PDF"
                                )
                            } else {
                                Toast.makeText(context, "Failed to export PDF", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onExportExcel = {
                        if (filteredMeals.isEmpty()) {
                            Toast.makeText(context, "No transactions to export", Toast.LENGTH_SHORT).show()
                        } else {
                            val csvFile = MemberReportExporter.exportSummaryToExcelCsv(
                                context, filteredMeals, fromDate, toDate, nameFilterDisplay, itemFilterDisplay
                            )
                            if (csvFile != null) {
                                Toast.makeText(context, "Report Excel CSV Exported ✅", Toast.LENGTH_SHORT).show()
                                MemberReportExporter.shareOrOpenFile(
                                    context, csvFile, "text/csv", "Share Listwise Excel CSV"
                                )
                            } else {
                                Toast.makeText(context, "Failed to export Excel CSV", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Listwise Grouped Table Container
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, Color.LightGray, RoundedCornerShape(8.dp))
            ) {
                // Table Header
                // Table Header (3 Columns: Description | Amount | Balance)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFE0F7FA))
                        .padding(vertical = 8.dp, horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1.3f)) {
                        Text(
                            text = when (groupingMode) {
                                "ITEM" -> "Category / Item"
                                "NAME" -> "Account / Member"
                                else -> "Category / Item"
                            },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Account & Nature",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.DarkGray,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(0.85f), horizontalAlignment = Alignment.End) {
                        Text(
                            "Amount (₹)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            "Date",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.DarkGray,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(0.9f), horizontalAlignment = Alignment.End) {
                        Text(
                            "Balance (₹)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            "Running",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.DarkGray,
                            maxLines = 1
                        )
                    }
                }

                Divider(color = Color.LightGray, thickness = 1.dp)



                // Grouped Table Content
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f)
                ) {
                    if (filteredMeals.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    "No transactions found for the selected filters.",
                                    style = MaterialTheme.typography.subtitle1,
                                    color = Color.Gray,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    "🏦 Account Closing Balances:",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0D47A1)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                val relevantAccounts = if (selectedNames.isEmpty() || ALL_OPTION in selectedNames) {
                                    personalMembers.map { it.name }.distinct().sorted()
                                } else {
                                    selectedNames.toList().sorted()
                                }
                                relevantAccounts.forEach { nameHeader ->
                                    val openBal = openingBalancesMap[nameHeader] ?: 0.0
                                    Card(
                                        shape = RoundedCornerShape(8.dp),
                                        backgroundColor = Color(0xFFEFEBE9),
                                        elevation = 1.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("👤 Account: $nameHeader", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4E342E))
                                            Text("Closing Bal: ₹${formatCurrency(openBal)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (openBal >= 0) Color(0xFF2E7D32) else Color(0xFFC62828))
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        when (groupingMode) {
                            "DATE" -> {
                                val grouped = filteredMeals.groupBy { formatDate(it.date) }
                                grouped.forEach { (dateHeader, mealsInGroup) ->
                                    val dayMemberBals = dateMemberOpeningMap[dateHeader] ?: openingBalancesMap
                                    val dayOpBal = if (selectedNames.isEmpty() || ALL_OPTION in selectedNames) {
                                        dayMemberBals.values.sum()
                                    } else {
                                        selectedNames.sumOf { name -> dayMemberBals[name] ?: 0.0 }
                                    }
                                    item {
                                        GroupHeaderRow(
                                            title = "📅 Date: $dateHeader",
                                            totalText = "Op. Bal: ₹${formatCurrency(dayOpBal)}"
                                        )
                                    }
                                    itemsIndexed(mealsInGroup) { idx, meal ->
                                        val runningBal = runningBalancesMap[meal.id] ?: 0.0
                                        ListwiseRow(
                                            meal = meal,
                                            runningBalance = runningBal,
                                            onShowFullDescription = showFullDescription
                                        )
                                        Divider(color = Color.LightGray.copy(alpha = 0.5f), thickness = 0.5.dp)
                                    }
                                }
                                if (accountsWithNoTransactions.isNotEmpty()) {
                                    item {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFFEFEBE9))
                                                .padding(10.dp)
                                        ) {
                                            Text(
                                                text = "🏦 Other Accounts Closing Balances (No Transactions in Filter):",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF4E342E)
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            accountsWithNoTransactions.forEach { accName ->
                                                val openBal = openingBalancesMap[accName] ?: 0.0
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 3.dp, horizontal = 4.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("👤 Account: $accName", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4E342E))
                                                    Text("Closing Bal: ₹${formatCurrency(openBal)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (openBal >= 0) Color(0xFF2E7D32) else Color(0xFFC62828))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            "ITEM" -> {
                                val grouped = filteredMeals.groupBy { it.item }
                                grouped.forEach { (itemHeader, mealsInGroup) ->
                                    val itemTotal = mealsInGroup.sumOf { it.price }
                                    item {
                                        GroupHeaderRow(
                                            title = "🏷️ Item: $itemHeader",
                                            totalText = "Item Total: ₹${formatCurrency(itemTotal)}"
                                        )
                                    }
                                    itemsIndexed(mealsInGroup) { idx, meal ->
                                        val runningBal = runningBalancesMap[meal.id] ?: 0.0
                                        ListwiseRow(
                                            meal = meal,
                                            runningBalance = runningBal,
                                            onShowFullDescription = showFullDescription
                                        )
                                        Divider(color = Color.LightGray.copy(alpha = 0.5f), thickness = 0.5.dp)
                                    }
                                }
                                if (accountsWithNoTransactions.isNotEmpty()) {
                                    item {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFFEFEBE9))
                                                .padding(10.dp)
                                        ) {
                                            Text(
                                                text = "🏦 Other Accounts Closing Balances (No Transactions in Filter):",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF4E342E)
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            accountsWithNoTransactions.forEach { accName ->
                                                val openBal = openingBalancesMap[accName] ?: 0.0
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 3.dp, horizontal = 4.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("👤 Account: $accName", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4E342E))
                                                    Text("Closing Bal: ₹${formatCurrency(openBal)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (openBal >= 0) Color(0xFF2E7D32) else Color(0xFFC62828))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            else -> {
                                val relevantAccounts = if (selectedNames.isEmpty() || ALL_OPTION in selectedNames) {
                                    (personalMembers.map { it.name } + filteredMeals.map { it.name }).distinct().sorted()
                                } else {
                                    selectedNames.toList().sorted()
                                }

                                relevantAccounts.forEach { nameHeader ->
                                    val mealsInGroup = filteredMeals.filter { it.name == nameHeader }
                                    val openBal = openingBalancesMap[nameHeader] ?: 0.0

                                    if (mealsInGroup.isEmpty()) {
                                        item {
                                            GroupHeaderRow(
                                                title = "👤 Account: $nameHeader",
                                                totalText = "Closing Bal: ₹${formatCurrency(openBal)} (No Transactions)"
                                            )
                                        }
                                    } else {
                                        item {
                                            GroupHeaderRow(
                                                title = "👤 Account: $nameHeader",
                                                totalText = "Op. Bal: ₹${formatCurrency(openBal)}"
                                            )
                                        }
                                        itemsIndexed(mealsInGroup) { idx, meal ->
                                            val runningBal = runningBalancesMap[meal.id] ?: 0.0
                                            ListwiseRow(
                                                meal = meal,
                                                runningBalance = runningBal,
                                                onShowFullDescription = showFullDescription
                                            )
                                            Divider(color = Color.LightGray.copy(alpha = 0.5f), thickness = 0.5.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Table Total Footer Row (above Add Exp, aligned with Amount & Balance columns)
                if (filteredMeals.isNotEmpty()) {
                    Divider(color = Color.DarkGray, thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFE0F2F1))
                            .padding(vertical = 8.dp, horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.3f)) {
                            Text(
                                text = "Total Report Amount",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF004D40),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${filteredMeals.size} ${if (filteredMeals.size == 1) "entry" else "entries"}",
                                fontSize = 10.sp,
                                color = Color(0xFF00695C),
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column(
                            modifier = Modifier.weight(0.85f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "₹${formatCurrency(totalAmount)}",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (totalAmount >= 0.0) Color(0xFF2E7D32) else Color(0xFFC62828),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(
                            modifier = Modifier.weight(0.9f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "₹${formatCurrency(totalBalance)}",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (totalBalance >= 0.0) Color(0xFF1565C0) else Color(0xFFC62828),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Divider(color = Color.LightGray, thickness = 0.7.dp)
                }

                // Add Exp Button Row (below Total Report Amount)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFFF8E1))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            var handled = false
                            try {
                                onNavigateToAddExp()
                                handled = true
                            } catch (_: Exception) {}

                            if (!handled) {
                                val intent = android.content.Intent(context, MealActivity::class.java).apply {
                                    putExtra("route", "meal_form")
                                }
                                context.startActivity(intent)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFFF57C00)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add Exp", tint = Color.White, modifier = Modifier.height(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Exp", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Date Picker Dialogs
            DateDialog(fromDateDialogState, "Select From Date") { selectedDate ->
                fromDate = formatDate(selectedDate.toDate())
            }

            DateDialog(toDateDialogState, "Select To Date") { selectedDate ->
                toDate = formatDate(selectedDate.toDate())
            }
        }
    }
}

@Composable
private fun GroupHeaderRow(title: String, totalText: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFE8EAF6))
            .padding(vertical = 6.dp, horizontal = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1A237E))
        Text(totalText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF283593))
    }
}

@Composable
private fun ListwiseRow(
    meal: Meal1,
    runningBalance: Double,
    onShowFullDescription: (String) -> Unit
) {
    val formattedDate = formatDate(meal.date)

    val isReceipt = meal.item.startsWith("Receipt", ignoreCase = true) || meal.item.equals("Deposit", ignoreCase = true)
    val isTransferIn = meal.item.equals("Transfer In", ignoreCase = true)
    val isTransferOut = meal.item.equals("Transfer Out", ignoreCase = true)

    val (natureLabel, natureColor, prefix) = when {
        isReceipt -> Triple("Credit / Receipt 🟢", Color(0xFF2E7D32), "+")
        isTransferIn -> Triple("Transfer In 📥", Color(0xFF0288D1), "+")
        isTransferOut -> Triple("Transfer Out 📤", Color(0xFFE65100), "-")
        else -> Triple("Debit / Expense 🔴", Color(0xFFC62828), "-")
    }

    val displayAmount = formatCurrency(kotlin.math.abs(meal.price))

    var isItemTruncated by remember(meal.id, meal.item) { mutableStateOf(false) }
    var isAccountTruncated by remember(meal.id, meal.name) { mutableStateOf(false) }
    val isAnyTruncated = isItemTruncated || isAccountTruncated

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isAnyTruncated) {
                val fullText = buildString {
                    append(meal.item)
                    if (meal.expenditure.isNotBlank()) {
                        append(" — ")
                        append(meal.expenditure)
                    }
                    if (isAccountTruncated) {
                        append(" (${meal.name})")
                    }
                }
                onShowFullDescription(fullText)
            }
            .padding(vertical = 8.dp, horizontal = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Column 1: Item, Account, Nature
            Column(modifier = Modifier.weight(1.3f)) {
                Text(
                    text = meal.item,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1565C0),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { isItemTruncated = it.hasVisualOverflow }
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "👤 ${meal.name}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF6A1B9A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { isAccountTruncated = it.hasVisualOverflow }
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = natureLabel,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = natureColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            // Column 2: Amount & Date
            Column(modifier = Modifier.weight(0.85f), horizontalAlignment = Alignment.End) {
                Text(
                    text = "$prefix₹$displayAmount",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = natureColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formattedDate,
                    fontSize = 10.sp,
                    color = Color.Gray,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Column 3: Running Balance
            Column(modifier = Modifier.weight(0.9f), horizontalAlignment = Alignment.End) {
                Text(
                    text = "₹${formatCurrency(runningBalance)}",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (runningBalance >= 0) Color(0xFF1565C0) else Color(0xFFC62828),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Full-width description spanning all columns so the complete text is visible
        if (meal.expenditure.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = meal.expenditure,
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                color = Color(0xFF334155),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun FilterControlsListwise(
    fromDate: String,
    toDate: String,
    selectedNames: Set<String>,
    onNamesSelected: (Set<String>) -> Unit,
    uniqueNames: List<String>,
    selectedItems: Set<String>,
    onItemsSelected: (Set<String>) -> Unit,
    uniqueItems: List<String>,
    selectedTypes: Set<String>,
    onTypesSelected: (Set<String>) -> Unit,
    transactionTypeOptions: List<String>,
    fromDateDialogState: com.vanpra.composematerialdialogs.MaterialDialogState,
    toDateDialogState: com.vanpra.composematerialdialogs.MaterialDialogState,
    onResetDates: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Date Pickers & Reset Row (Slim 32dp Chips)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFE8F5E9),
                border = androidx.compose.foundation.BorderStroke(0.5.dp, Color(0xFFA5D6A7)),
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clickable { fromDateDialogState.show() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (fromDate.isEmpty()) "From: Date" else "From: $fromDate",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1B5E20)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFE8F5E9),
                border = androidx.compose.foundation.BorderStroke(0.5.dp, Color(0xFFA5D6A7)),
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clickable { toDateDialogState.show() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (toDate.isEmpty()) "To: Date" else "To: $toDate",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1B5E20)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFFFEBEE),
                border = androidx.compose.foundation.BorderStroke(0.5.dp, Color(0xFFEF9A9A)),
                modifier = Modifier
                    .height(32.dp)
                    .clickable {
                        onResetDates()
                        onNamesSelected(setOf(ALL_OPTION))
                        onItemsSelected(setOf(ALL_OPTION))
                        onTypesSelected(setOf("Expenditure"))
                    }
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reset 🔄",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFC62828)
                    )
                }
            }
        }

        // Multi-Select Dropdowns Row (Slim 36dp Pill Dropdowns)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MultiSelectDropdownFilter(
                label = "Name",
                selectedValues = selectedNames,
                options = uniqueNames,
                onValuesSelected = onNamesSelected,
                modifier = Modifier.weight(1f)
            )

            MultiSelectDropdownFilter(
                label = "Item",
                selectedValues = selectedItems,
                options = uniqueItems,
                onValuesSelected = onItemsSelected,
                modifier = Modifier.weight(1f)
            )

            MultiSelectDropdownFilter(
                label = "Type",
                selectedValues = selectedTypes,
                options = transactionTypeOptions,
                onValuesSelected = onTypesSelected,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

fun evaluateMathExpression(expression: String): Double? {
    return try {
        val exprBeforeEquals = if (expression.contains("=")) expression.substringBefore("=") else expression
        val cleaned = exprBeforeEquals
            .replace(" ", "")
            .replace("×", "*")
            .replace("÷", "/")
            .trim()
        if (cleaned.isBlank()) return null

        val result = object : Any() {
            var pos = -1
            var ch = 0
            var lastFactorIsPercent = false
            var lastFactorAllowsDigitMul = false
            var lastTermIsDirectPercent = false

            fun nextChar() {
                ch = if (++pos < cleaned.length) cleaned[pos].code else -1
            }

            fun eat(charToEat: Int): Boolean {
                while (ch == ' '.code) nextChar()
                if (ch == charToEat) {
                    nextChar()
                    return true
                }
                return false
            }

            fun parse(): Double {
                nextChar()
                val x = parseExpression()
                if (pos < cleaned.length) throw RuntimeException("Unexpected: " + ch.toChar())
                return x
            }

            fun parseExpression(): Double {
                var x = parseTerm()
                var lhsWasDirectPercent = lastTermIsDirectPercent
                while (true) {
                    when {
                        eat('+'.code) -> {
                            val rhs = parseTerm()
                            x = if (lastTermIsDirectPercent && !lhsWasDirectPercent) x + (x * rhs) else x + rhs
                            lhsWasDirectPercent = false
                        }
                        eat('-'.code) -> {
                            val rhs = parseTerm()
                            x = if (lastTermIsDirectPercent && !lhsWasDirectPercent) x - (x * rhs) else x - rhs
                            lhsWasDirectPercent = false
                        }
                        else -> return x
                    }
                }
            }

            fun parseTerm(): Double {
                var x = parseFactor()
                var isDirectPercent = lastFactorIsPercent
                while (true) {
                    when {
                        eat('*'.code) -> {
                            x *= parseFactor()
                            isDirectPercent = false
                        }
                        eat('/'.code) -> {
                            val divisor = parseFactor()
                            if (divisor == 0.0) throw ArithmeticException("Division by zero")
                            x /= divisor
                            isDirectPercent = false
                        }
                        ch == '('.code || ch == '√'.code ||
                            (lastFactorAllowsDigitMul && (ch in '0'.code..'9'.code || ch == '.'.code)) -> {
                            x *= parseFactor()
                            isDirectPercent = false
                        }
                        else -> {
                            lastTermIsDirectPercent = isDirectPercent
                            return x
                        }
                    }
                }
            }

            fun parseFactor(): Double {
                if (eat('+'.code)) return parseFactor()
                if (eat('-'.code)) {
                    val v = -parseFactor()
                    lastFactorIsPercent = false
                    return v
                }
                if (eat('√'.code)) {
                    val inner = parseFactor()
                    if (inner < 0) throw RuntimeException("Negative sqrt")
                    lastFactorIsPercent = false
                    return kotlin.math.sqrt(inner)
                }

                var x: Double
                var allowsDigitMul = false
                val startPos = pos
                if (eat('('.code)) {
                    x = parseExpression()
                    if (!eat(')'.code)) throw RuntimeException("Missing ')'")
                    allowsDigitMul = true
                } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                    while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                    x = cleaned.substring(startPos, pos).toDouble()
                } else {
                    throw RuntimeException("Unexpected: " + ch.toChar())
                }

                var isPercent = false
                while (true) {
                    when {
                        eat('²'.code) -> {
                            x *= x
                            allowsDigitMul = true
                            isPercent = false
                        }
                        eat('%'.code) -> {
                            x /= 100.0
                            allowsDigitMul = true
                            isPercent = true
                        }
                        eat('^'.code) -> {
                            x = Math.pow(x, parseFactor())
                            allowsDigitMul = lastFactorAllowsDigitMul
                            isPercent = false
                        }
                        else -> break
                    }
                }

                lastFactorIsPercent = isPercent
                lastFactorAllowsDigitMul = allowsDigitMul
                return x
            }
        }.parse()
        if (result.isFinite()) result else null
    } catch (e: Exception) {
        null
    }
}
