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
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kushal.mealapp.BannerAdView
import com.vanpra.composematerialdialogs.rememberMaterialDialogState
import java.time.LocalDate

private const val ALL_OPTION = "All"

@RequiresApi(Build.VERSION_CODES.O)
@SuppressLint("DefaultLocale")
@Composable
fun Listwise(
    viewModel: MealViewModel,
    onNavigateToAddExp: () -> Unit = {}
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

    // --- Derived Data for Filters ---
    val uniqueMealNames = remember(allMembers) {
        (allMembers.map { it.name }.distinct() + ALL_OPTION).sorted()
    }
    val uniqueMealItems = remember(allMeals1) {
        (allMeals1.map { it.item }.distinct() + ALL_OPTION).sorted()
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

    // Map of transaction ID to cumulative running balance up to that transaction
    val runningBalancesMap = remember(allMeals1, allMembers) {
        val map = mutableMapOf<Int, Double>()
        val memberBalMap = mutableMapOf<String, Double>()

        // Initialize each member's starting balance with their base openingBalance from the Member table
        allMembers.forEach { member ->
            memberBalMap[member.name] = member.openingBalance
        }

        // Chronological sorting guarantees retrospective adjustment for backdated entries
        val sortedAll = allMeals1.sortedWith(compareBy<Meal1> { it.date.time }.thenBy { it.id })
        sortedAll.forEach { m ->
            val current = memberBalMap[m.name] ?: 0.0
            val delta = getTransactionDelta(m)
            val updated = current + delta
            memberBalMap[m.name] = updated
            map[m.id] = updated
        }
        map
    }

    // Opening Balance prior to From Date (Base Member openingBalance + Net Prior Transactions before From Date)
    val openingBalancesMap = remember(allMeals1, allMembers, fromDate) {
        val map = mutableMapOf<String, Double>()
        allMembers.forEach { member ->
            map[member.name] = member.openingBalance
        }

        if (fromDate.isNotEmpty()) {
            allMeals1.filter { formatDate(it.date) < fromDate }.forEach { m ->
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

    // Map of Date String -> Map of Member Name -> cumulative opening balance at start of that date
    val dateMemberOpeningMap = remember(allMeals1, allMembers) {
        val dateMap = mutableMapOf<String, Map<String, Double>>()
        val currentMemberBalMap = mutableMapOf<String, Double>()

        allMembers.forEach { member ->
            currentMemberBalMap[member.name] = member.openingBalance
        }

        val sortedAll = allMeals1.sortedWith(compareBy<Meal1> { it.date.time }.thenBy { it.id })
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
    val filteredMeals = remember(allMeals1, fromDate, toDate, selectedNames, selectedItems, selectedTypes) {
        allMeals1.filter { meal ->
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

    val accountsInFilteredMeals = remember(filteredMeals) {
        filteredMeals.map { it.name }.toSet()
    }

    val accountsWithNoTransactions = remember(allMembers, accountsInFilteredMeals, selectedNames) {
        val targetNames = if (selectedNames.isEmpty() || ALL_OPTION in selectedNames) {
            allMembers.map { it.name }.distinct().sorted()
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

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        bottomBar = {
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(12.dp)
        ) {
            // Header Bar & Action Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Listwise Report",
                    style = MaterialTheme.typography.h6,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0D47A1)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Export PDF Button
                    Button(
                        onClick = {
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
                        colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFFD32F2F))
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF", tint = Color.White, modifier = Modifier.height(16.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("PDF", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    // Export Excel Button
                    Button(
                        onClick = {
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
                        },
                        colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF2E7D32))
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = "Excel", tint = Color.White, modifier = Modifier.height(16.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text("Excel", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Smart AI Math Expression Calculation Box
            SmartMathCalculationBox()

            Spacer(modifier = Modifier.height(6.dp))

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

            Spacer(modifier = Modifier.height(10.dp))

            // Grouping Mode Switcher Pill
            Card(
                shape = RoundedCornerShape(12.dp),
                backgroundColor = Color.White,
                elevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    val modes = listOf("DATE" to "📅 Date-Wise", "ITEM" to "🏷️ Item-Wise", "NAME" to "👤 Account-Wise")
                    modes.forEach { (modeKey, modeTitle) ->
                        val isSelected = groupingMode == modeKey
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) Color(0xFF1565C0) else Color.Transparent)
                                .clickable { groupingMode = modeKey },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = modeTitle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (isSelected) Color.White else Color(0xFF0D47A1)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Listwise Grouped Table Container
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, Color.LightGray, RoundedCornerShape(8.dp))
            ) {
                // Table Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFE0F7FA))
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1.2f)) {
                        Text(
                            text = when (groupingMode) {
                                "ITEM" -> "Category / Item"
                                "NAME" -> "Account / Member"
                                else -> "Category / Item & Nature"
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                        Text("Account & Nature Info", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.DarkGray)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Text("Amount (₹)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                        Text("Date & Running Bal", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.DarkGray)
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
                                    allMembers.map { it.name }.distinct().sorted()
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
                                            totalText = "Day Op. Bal: ₹${formatCurrency(dayOpBal)}"
                                        )
                                    }
                                    itemsIndexed(mealsInGroup) { idx, meal ->
                                        val runningBal = runningBalancesMap[meal.id] ?: 0.0
                                        ListwiseRow(meal = meal, runningBalance = runningBal)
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
                                        ListwiseRow(meal = meal, runningBalance = runningBal)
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
                                    (allMembers.map { it.name } + filteredMeals.map { it.name }).distinct().sorted()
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
                                            ListwiseRow(meal = meal, runningBalance = runningBal)
                                            Divider(color = Color.LightGray.copy(alpha = 0.5f), thickness = 0.5.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Add Exp Button Shifted Right Above Total Amount Row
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

                // Table Total Footer Row
                if (filteredMeals.isNotEmpty()) {
                    Divider(color = Color.DarkGray, thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFE0F2F1))
                            .padding(vertical = 12.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Report Amount:",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF004D40)
                        )
                        Text(
                            text = "₹${formatCurrency(totalAmount)}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (totalAmount >= 0.0) Color(0xFF2E7D32) else Color(0xFFC62828)
                        )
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
private fun ListwiseRow(meal: Meal1, runningBalance: Double) {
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1.2f)) {
            Text(meal.item, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1565C0))
            if (meal.expenditure.isNotBlank()) {
                Text(meal.expenditure, fontSize = 12.sp, color = Color.DarkGray)
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("👤 ${meal.name}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF6A1B9A))
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Nature: $natureLabel",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = natureColor
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(
                text = "$prefix₹$displayAmount",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = natureColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(formattedDate, fontSize = 11.sp, color = Color.Gray)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Bal: ₹${formatCurrency(runningBalance)}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (runningBalance >= 0) Color(0xFF1565C0) else Color(0xFFC62828)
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

@Composable
private fun SmartMathCalculationBox() {
    var mathInput by remember { mutableStateOf("") }
    var showKeypad by remember { mutableStateOf(false) }

    val evalResult = remember(mathInput) {
        if (mathInput.isBlank()) null else evaluateMathExpression(mathInput)
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        backgroundColor = Color(0xFFF3E5F5),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFCE93D8)),
        elevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🤖 Free AI Math Expression Box",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF6A1B9A)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (showKeypad) "⌨️ Keypad ▴" else "⌨️ Keypad ▾",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF6A1B9A),
                        modifier = Modifier.clickable { showKeypad = !showKeypad }
                    )

                    if (mathInput.isNotEmpty()) {
                        Text(
                            text = "Clear 🧹",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD32F2F),
                            modifier = Modifier.clickable { mathInput = "" }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = mathInput,
                    onValueChange = { mathInput = it },
                    placeholder = { Text("e.g. 50+25-80= or 150*2+500", fontSize = 12.sp) },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (evalResult != null) Color(0xFF2E7D32) else Color(0xFF7B1FA2)
                ) {
                    Text(
                        text = if (evalResult != null) {
                            "= ${formatCurrency(evalResult)}"
                        } else if (mathInput.isNotBlank()) {
                            "Syntax Err"
                        } else {
                            "= Result"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                    )
                }
            }

            if (showKeypad) {
                Spacer(modifier = Modifier.height(6.dp))
                SmartMathKeypadListwise(
                    onKeyClick = { key -> mathInput += key },
                    onClear = { mathInput = "" }
                )
            }
        }
    }
}

@Composable
private fun SmartMathKeypadListwise(
    onKeyClick: (String) -> Unit,
    onClear: () -> Unit
) {
    val keys = listOf(
        listOf("C", "(", ")", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "+"),
        listOf("0", ".", "%", "=")
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        keys.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                row.forEach { key ->
                    val isOperator = key in listOf("÷", "×", "-", "+", "=", "%")
                    val isAction = key in listOf("C", "(", ")")
                    val btnBg = when {
                        key == "=" -> Color(0xFF2E7D32)
                        key == "C" -> Color(0xFFD32F2F)
                        isOperator -> Color(0xFF1565C0)
                        isAction -> Color(0xFF7B1FA2)
                        else -> Color(0xFFE1BEE7)
                    }
                    val btnTextColor = if (key in listOf("=", "C") || isOperator || isAction) Color.White else Color(0xFF4A148C)

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = btnBg,
                        elevation = 1.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clickable {
                                when (key) {
                                    "C" -> onClear()
                                    "÷" -> onKeyClick("/")
                                    "×" -> onKeyClick("*")
                                    else -> onKeyClick(key)
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = key,
                                fontSize = 13.sp,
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

fun evaluateMathExpression(expression: String): Double? {
    return try {
        val exprBeforeEquals = if (expression.contains("=")) expression.substringBefore("=") else expression
        val cleaned = exprBeforeEquals.replace(" ", "").trim()
        if (cleaned.isBlank()) return null

        object : Any() {
            var pos = -1
            var ch = 0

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
                while (true) {
                    when {
                        eat('+'.code) -> x += parseTerm()
                        eat('-'.code) -> x -= parseTerm()
                        else -> return x
                    }
                }
            }

            fun parseTerm(): Double {
                var x = parseFactor()
                while (true) {
                    when {
                        eat('*'.code) -> x *= parseFactor()
                        eat('/'.code) -> x /= parseFactor()
                        eat('%'.code) -> x %= parseFactor()
                        else -> return x
                    }
                }
            }

            fun parseFactor(): Double {
                if (eat('+'.code)) return parseFactor()
                if (eat('-'.code)) return -parseFactor()

                var x: Double
                val startPos = pos
                if (eat('('.code)) {
                    x = parseExpression()
                    eat(')'.code)
                } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                    while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                    x = cleaned.substring(startPos, pos).toDouble()
                } else {
                    throw RuntimeException("Unexpected: " + ch.toChar())
                }

                return x
            }
        }.parse()
    } catch (e: Exception) {
        null
    }
}
