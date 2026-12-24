@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterialApi::class)
@file:Suppress("UsingMaterialAndMaterial3Libraries")

package database

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.os.Build
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Card
import androidx.compose.material.Checkbox
import androidx.compose.material.Divider
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.ExposedDropdownMenuBox
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kushal.mealapp.BannerAdView
import com.kushal.mealapp.DriveBackupManager
import com.vanpra.composematerialdialogs.MaterialDialog
import com.vanpra.composematerialdialogs.MaterialDialogState
import com.vanpra.composematerialdialogs.datetime.date.DatePickerDefaults
import com.vanpra.composematerialdialogs.datetime.date.datepicker
import com.vanpra.composematerialdialogs.rememberMaterialDialogState
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private enum class SummaryDateTab(val label: String) {
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year"),
    ALL("All")
}

private data class WeeklySummaryItem(
    val weekStart: LocalDate,
    val weekEnd: LocalDate,
    val transactionCount: Int,
    val totalInflow: Double,
    val totalOutflow: Double,
    val netTotal: Double
)

// --- Constants for Dropdown Menu ---
private const val ALL_OPTION = "All"
//SummyTable
@SuppressLint("DefaultLocale")
@Composable
fun SummaryTable(
    viewModel: MealViewModel,
    onNavigateToAddExp: () -> Unit = {}
) {
    val allMeals by viewModel.allMeals1.observeAsState(emptyList())
    val allMembers by viewModel.allMembers.collectAsState(initial = emptyList())

    // --- Filter States (Default to Current Month) ---
    val currentLocalDate = remember { LocalDate.now() }
    val todayDateStr = remember(currentLocalDate) { formatDate(currentLocalDate.toDate()) }
    val weekFromDateStr = remember(currentLocalDate) {
        formatDate(currentLocalDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toDate())
    }
    val weekToDateStr = remember(currentLocalDate) {
        formatDate(currentLocalDate.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).toDate())
    }
    val defaultFromDateStr = remember {
        val firstDay = currentLocalDate.withDayOfMonth(1)
        formatDate(firstDay.toDate())
    }
    val defaultToDateStr = remember {
        val lastDay = currentLocalDate.withDayOfMonth(currentLocalDate.lengthOfMonth())
        formatDate(lastDay.toDate())
    }
    val yearFromDateStr = remember(currentLocalDate) {
        formatDate(currentLocalDate.withDayOfYear(1).toDate())
    }
    val yearToDateStr = remember(currentLocalDate) {
        formatDate(currentLocalDate.withDayOfYear(currentLocalDate.lengthOfYear()).toDate())
    }

    var fromDate by remember { mutableStateOf(defaultFromDateStr) }
    var toDate by remember { mutableStateOf(defaultToDateStr) }
    val activeDateTab = when {
        fromDate == todayDateStr && toDate == todayDateStr -> SummaryDateTab.DAY
        fromDate == weekFromDateStr && toDate == weekToDateStr -> SummaryDateTab.WEEK
        fromDate == defaultFromDateStr && toDate == defaultToDateStr -> SummaryDateTab.MONTH
        fromDate == yearFromDateStr && toDate == yearToDateStr -> SummaryDateTab.YEAR
        fromDate.isEmpty() && toDate.isEmpty() -> SummaryDateTab.ALL
        else -> null
    }
    var selectedNames by remember { mutableStateOf(setOf(ALL_OPTION)) } // Multi-select Name filter
    var selectedItems by remember { mutableStateOf(setOf(ALL_OPTION)) } // Multi-select Item filter
    var selectedTypes by remember { mutableStateOf(setOf("Expenditure")) } // Multi-select Type filter (defaults to Expenditure)
    var searchQuery by remember { mutableStateOf("") }
    var showWeeklyReport by remember { mutableStateOf(false) }

    val transactionTypeOptions = remember {
        listOf("All", "Expenditure", "Receipt", "Transfer In", "Transfer Out")
    }

    // Dialog states for Date Pickers
    val fromDateDialogState = rememberMaterialDialogState()
    val toDateDialogState = rememberMaterialDialogState()
    val quickDateDialogState = rememberMaterialDialogState()

    // --- Derived Data for Filters (Personal Accounts only, separate from Group Members) ---
    val groupOnlyNames = remember(allMembers) {
        val personalNames = allMembers.filter { it.type == "Personal Account" }.map { it.name }.toSet()
        allMembers.filter { it.type == "Group Member" }.map { it.name }.toSet() - personalNames
    }
    val uniqueMealNames = remember(allMembers) {
        (allMembers.filter { it.type == "Personal Account" }.map { it.name }.distinct() + ALL_OPTION).sorted()
    }
    val uniqueMealItems = remember(allMeals, groupOnlyNames) {
        (allMeals.filter { it.name !in groupOnlyNames }.map { it.item }.distinct() + ALL_OPTION).sorted()
    }

    val nameFilterDisplay = remember(selectedNames) {
        if (selectedNames.isEmpty() || ALL_OPTION in selectedNames) ALL_OPTION else selectedNames.joinToString(", ")
    }
    val itemFilterDisplay = remember(selectedItems) {
        if (selectedItems.isEmpty() || ALL_OPTION in selectedItems) ALL_OPTION else selectedItems.joinToString(", ")
    }

    // --- Filter Logic ---
    val filteredMeals = remember(allMeals, groupOnlyNames, fromDate, toDate, selectedNames, selectedItems, selectedTypes, searchQuery) {
        val trimmedQuery = searchQuery.trim().lowercase(Locale.ROOT)
        allMeals.filter { meal ->
            if (meal.name in groupOnlyNames) return@filter false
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
                ALL_OPTION in selectedTypes -> true // "All" selected shows ALL transactions including Receipts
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

            val isSearchMatch = if (trimmedQuery.isEmpty()) {
                true
            } else {
                meal.name.lowercase(Locale.ROOT).contains(trimmedQuery) ||
                    meal.item.lowercase(Locale.ROOT).contains(trimmedQuery) ||
                    meal.expenditure.lowercase(Locale.ROOT).contains(trimmedQuery) ||
                    mealDate.lowercase(Locale.ROOT).contains(trimmedQuery) ||
                    formatCurrency(abs(meal.price)).lowercase(Locale.ROOT).contains(trimmedQuery) ||
                    abs(meal.price).toString().contains(trimmedQuery)
            }

            isDateInRange && isNameMatch && isItemMatch && isTypeMatch && isSearchMatch
        }.sortedWith(compareBy<Meal1> { it.date.time }.thenBy { it.id })
    }

    val weeklyReportItems = remember(filteredMeals) {
        buildWeeklyReport(filteredMeals)
    }

    // List state & auto-scroll to focus on last 5 transactions by default
    val listState = rememberLazyListState()

    LaunchedEffect(filteredMeals.size) {
        if (filteredMeals.isNotEmpty()) {
            val targetIndex = (filteredMeals.size - 5).coerceAtLeast(0)
            listState.scrollToItem(targetIndex)
        }
    }

    // --- Computed Net Total Amount for Filtered Rows (Receipts/Transfer In - Expenses/Transfer Out) ---
    val totalFilteredAmount = remember(filteredMeals) {
        filteredMeals.sumOf { signedTransactionAmount(it) }
    }

    // Dialog states for Edit / Delete actions on long press
    var selectedMealForAction by remember { mutableStateOf<Meal1?>(null) }
    var mealToEdit by remember { mutableStateOf<Meal1?>(null) }
    var mealToDelete by remember { mutableStateOf<Meal1?>(null) }

    val context = LocalContext.current

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BannerAdView()
            }
        }
    ) { innerPadding ->
        // --- UI Layout ---
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(12.dp)
        ) {
            // Header & Export Options
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Transactions",
                    style = MaterialTheme.typography.h6,
                    fontWeight = FontWeight.Bold
                )

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Calculator Button
                    IconButton(
                        onClick = { com.kushal.mealapp.FloatingCalculatorState.show() }
                    ) {
                        Text("🧮", fontSize = 18.sp)
                    }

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
                                    Toast.makeText(context, "Summary PDF Exported ✅", Toast.LENGTH_SHORT).show()
                                    MemberReportExporter.shareOrOpenFile(
                                        context, pdfFile, "application/pdf", "Share Summary PDF"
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
                                    Toast.makeText(context, "Summary Excel CSV Exported ✅", Toast.LENGTH_SHORT).show()
                                    MemberReportExporter.shareOrOpenFile(
                                        context, csvFile, "text/csv", "Share Summary Excel CSV"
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

            // Filter Section
            FilterControls(
                fromDate = fromDate,
                toDate = toDate,
                activeDateTab = activeDateTab,
                onSelectDateTab = { tab ->
                    when (tab) {
                        SummaryDateTab.DAY -> {
                            fromDate = todayDateStr
                            toDate = todayDateStr
                        }
                        SummaryDateTab.WEEK -> {
                            fromDate = weekFromDateStr
                            toDate = weekToDateStr
                        }
                        SummaryDateTab.MONTH -> {
                            fromDate = defaultFromDateStr
                            toDate = defaultToDateStr
                        }
                        SummaryDateTab.YEAR -> {
                            fromDate = yearFromDateStr
                            toDate = yearToDateStr
                        }
                        SummaryDateTab.ALL -> {
                            fromDate = ""
                            toDate = ""
                        }
                    }
                },
                selectedNames = selectedNames,
                onNamesSelected = { selectedNames = it },
                uniqueNames = uniqueMealNames,
                selectedItems = selectedItems,
                onItemsSelected = { selectedItems = it },
                uniqueItems = uniqueMealItems,
                selectedTypes = selectedTypes,
                onTypesSelected = { selectedTypes = it },
                transactionTypeOptions = transactionTypeOptions,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                fromDateDialogState = fromDateDialogState,
                toDateDialogState = toDateDialogState,
                quickDateDialogState = quickDateDialogState,
                onResetDates = {
                    fromDate = defaultFromDateStr
                    toDate = defaultToDateStr
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Table Start
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .border(1.dp, Color.LightGray)
            ) {
                // Table Header (Fixed)
                TableHeaderRow()

                // Scrollable Table Content
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f)
                ) {
                    if (filteredMeals.isEmpty()) {
                        item {
                            Text(
                                "No meals found for the selected filters.",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                style = MaterialTheme.typography.subtitle1,
                                color = Color.Gray,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    itemsIndexed(
                        items = filteredMeals,
                        key = { _, meal -> meal.id }
                    ) { index, meal ->
                        MealRow(
                            index = index,
                            meal = meal,
                            onLongClick = { targetMeal ->
                                selectedMealForAction = targetMeal
                            }
                        )
                        if (index < filteredMeals.lastIndex) {
                            Divider(color = Color.LightGray, thickness = 0.5.dp)
                        }
                    }
                }

                // Weekly Report & + Add Exp Action Row Above Total Amount Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFFF8E1))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { showWeeklyReport = true },
                        colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF1565C0)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.DateRange, contentDescription = "Weekly Report", tint = Color.White, modifier = Modifier.height(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Weekly Report", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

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

                // Table Total Footer Row (Visible when list is active)
                if (filteredMeals.isNotEmpty()) {
                    Divider(color = Color.DarkGray, thickness = 1.dp)
                    TableTotalRow(totalFilteredAmount = totalFilteredAmount)
                }
            }
            // Table End

            // Weekly Report Dialog
            if (showWeeklyReport) {
                WeeklyReportDialog(
                    weeklyItems = weeklyReportItems,
                    onDismiss = { showWeeklyReport = false },
                    onSelectWeek = { weekItem ->
                        fromDate = formatDate(weekItem.weekStart.toDate())
                        toDate = formatDate(weekItem.weekEnd.toDate())
                        showWeeklyReport = false
                    }
                )
            }

            // Date Picker Dialogs
            DateDialog(fromDateDialogState, "Select From Date") { selectedDate ->
                fromDate = formatDate(selectedDate.toDate())
            }

            DateDialog(toDateDialogState, "Select To Date") { selectedDate ->
                toDate = formatDate(selectedDate.toDate())
            }

            DateDialog(quickDateDialogState, "Select Date") { selectedDate ->
                val dateStr = formatDate(selectedDate.toDate())
                fromDate = dateStr
                toDate = dateStr
            }

            // Action Options Dialog (Long Press)
            selectedMealForAction?.let { meal ->
                TransactionActionMenuDialog(
                    meal = meal,
                    onDismiss = { selectedMealForAction = null },
                    onEdit = {
                        mealToEdit = meal
                        selectedMealForAction = null
                    },
                    onDelete = {
                        mealToDelete = meal
                        selectedMealForAction = null
                    }
                )
            }

            // Edit Dialog
            mealToEdit?.let { meal ->
                EditTransactionDialog(
                    meal = meal,
                    allMembers = allMembers,
                    allMeals1 = allMeals,
                    onDismiss = { mealToEdit = null },
                    onSave = { updatedMeal ->
                        viewModel.updateMeal1(updatedMeal)
                        Toast.makeText(context, "Transaction updated successfully ✅", Toast.LENGTH_SHORT).show()
                        DriveBackupManager.syncAutomatically(context)
                        mealToEdit = null
                    }
                )
            }

            // Delete Dialog
            mealToDelete?.let { meal ->
                DeleteTransactionDialog(
                    meal = meal,
                    onDismiss = { mealToDelete = null },
                    onConfirmDelete = {
                        viewModel.deleteMeal1(meal)
                        Toast.makeText(context, "Transaction deleted ✅", Toast.LENGTH_SHORT).show()
                        DriveBackupManager.syncAutomatically(context)
                        mealToDelete = null
                    }
                )
            }
        }
        com.kushal.mealapp.GlobalCalculatorOverlay()
    }
}

// --- Styled Components ---

@Composable
private fun TableHeaderRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFE0F7FA)) // Light Blue Background
            .padding(vertical = 8.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("S.No. / Date", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.Black)
            Text("Name", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.Black)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text("Item / Remark", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.Black)
            Text("Amount (Rs.)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.Black)
        }
    }
}

private fun isInflowTransaction(meal: Meal1): Boolean {
    return meal.item.startsWith("Receipt", ignoreCase = true) ||
        meal.item.equals("Deposit", ignoreCase = true) ||
        meal.item.equals("Transfer In", ignoreCase = true)
}

private fun signedTransactionAmount(meal: Meal1): Double {
    val magnitude = abs(meal.price)
    return if (isInflowTransaction(meal) && meal.price >= 0) magnitude else -magnitude
}

@Composable
private fun MealRow(
    index: Int,
    meal: Meal1,
    onLongClick: (Meal1) -> Unit
) {
    val formattedDate = formatDate(meal.date)
    val signedAmount = signedTransactionAmount(meal)
    val isInflow = signedAmount >= 0
    val formattedPrice = if (isInflow) {
        formatCurrency(signedAmount)
    } else {
        "-${formatCurrency(abs(signedAmount))}"
    }
    val amountColor = if (isInflow) Color(0xFF2E7D32) else Color(0xFFD32F2F)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {},
                onLongClick = { onLongClick(meal) }
            )
            .padding(vertical = 8.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text((index + 1).toString(), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
            Text(formattedDate, fontSize = 12.sp, color = Color.DarkGray)
            Text(meal.name, fontSize = 14.sp, color = Color.Black)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(meal.item, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color(0xFF6A1B9A))
            Text(meal.expenditure, fontSize = 12.sp, color = Color.Gray)
            Text(formattedPrice, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = amountColor)
        }
    }
}

@Composable
private fun TableTotalRow(totalFilteredAmount: Double) {
    val isPositive = totalFilteredAmount >= 0
    val bgColor = if (isPositive) Color(0xFFE8F5E9) else Color(0xFFFFEBEE)
    val amountColor = if (isPositive) Color(0xFF2E7D32) else Color(0xFFD32F2F)
    val formattedTotal = if (isPositive) {
        formatCurrency(totalFilteredAmount)
    } else {
        "-${formatCurrency(abs(totalFilteredAmount))}"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Net Total Amount:",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black
        )
        Text(
            text = formattedTotal,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = amountColor
        )
    }
}

@Composable
private fun FilterControls(
    fromDate: String,
    toDate: String,
    activeDateTab: SummaryDateTab?,
    onSelectDateTab: (SummaryDateTab) -> Unit,
    selectedNames: Set<String>,
    onNamesSelected: (Set<String>) -> Unit,
    uniqueNames: List<String>,
    selectedItems: Set<String>,
    onItemsSelected: (Set<String>) -> Unit,
    uniqueItems: List<String>,
    selectedTypes: Set<String>,
    onTypesSelected: (Set<String>) -> Unit,
    transactionTypeOptions: List<String>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    fromDateDialogState: MaterialDialogState,
    toDateDialogState: MaterialDialogState,
    quickDateDialogState: MaterialDialogState,
    onResetDates: () -> Unit
) {
    var isSearchExpanded by remember { mutableStateOf(false) }
    val showSearchBar = isSearchExpanded || searchQuery.isNotEmpty()
    val isSingleDateSelected = fromDate.isNotEmpty() && fromDate == toDate

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Quick Date Filter Tabs: Day | Week | Month | Year | All
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SummaryDateTab.entries.forEach { tab ->
                val isSelected = activeDateTab == tab
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isSelected) Color(0xFF1D4ED8) else Color(0xFFEFF6FF),
                    border = BorderStroke(
                        width = if (isSelected) 1.dp else 0.7.dp,
                        color = if (isSelected) Color(0xFF1E3A8A) else Color(0xFF93C5FD)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clickable { onSelectDateTab(tab) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = tab.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.White else Color(0xFF1E3A8A)
                        )
                    }
                }
            }
        }

        // Compact Colorful Calendar Chips + Search Icon + Reset Row (30dp height)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // From Date Chip
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFECFDF5),
                border = BorderStroke(1.dp, Color(0xFF34D399)),
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
                    .clickable { fromDateDialogState.show() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 5.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = "From Date",
                        modifier = Modifier.size(12.dp),
                        tint = Color(0xFF047857)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (fromDate.isEmpty()) "From" else fromDate,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF065F46),
                        maxLines = 1
                    )
                }
            }

            // To Date Chip
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFF0FDF4),
                border = BorderStroke(1.dp, Color(0xFF4ADE80)),
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
                    .clickable { toDateDialogState.show() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 5.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = "To Date",
                        modifier = Modifier.size(12.dp),
                        tint = Color(0xFF15803D)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (toDate.isEmpty()) "To" else toDate,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF166534),
                        maxLines = 1
                    )
                }
            }

            // Quick Single-Date Calendar Button
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isSingleDateSelected) Color(0xFF1D4ED8) else Color(0xFFE0F2FE),
                border = BorderStroke(1.dp, if (isSingleDateSelected) Color(0xFF1E3A8A) else Color(0xFF38BDF8)),
                modifier = Modifier
                    .height(30.dp)
                    .clickable { quickDateDialogState.show() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = "Quick Date",
                        modifier = Modifier.size(13.dp),
                        tint = if (isSingleDateSelected) Color.White else Color(0xFF0369A1)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "Date",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSingleDateSelected) Color.White else Color(0xFF0369A1)
                    )
                }
            }

            // Search Magnifier Icon Button (toggles expandable search box)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (showSearchBar) Color(0xFF1D4ED8) else Color(0xFFEDE9FE),
                border = BorderStroke(1.dp, if (showSearchBar) Color(0xFF1E3A8A) else Color(0xFFA78BFA)),
                modifier = Modifier
                    .size(30.dp)
                    .clickable {
                        if (showSearchBar) {
                            isSearchExpanded = false
                            onSearchQueryChange("")
                        } else {
                            isSearchExpanded = true
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (showSearchBar) Icons.Default.Clear else Icons.Default.Search,
                        contentDescription = if (showSearchBar) "Close search" else "Open search",
                        modifier = Modifier.size(16.dp),
                        tint = if (showSearchBar) Color.White else Color(0xFF6D28D9)
                    )
                }
            }

            // Reset Button
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFFFF1F2),
                border = BorderStroke(1.dp, Color(0xFFFB7185)),
                modifier = Modifier
                    .height(30.dp)
                    .clickable {
                        onResetDates()
                        onNamesSelected(setOf(ALL_OPTION))
                        onItemsSelected(setOf(ALL_OPTION))
                        onTypesSelected(setOf("Expenditure"))
                        onSearchQueryChange("")
                        isSearchExpanded = false
                    }
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reset",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFBE123C)
                    )
                }
            }
        }

        // Expandable Search Text Box (opens smoothly when search icon is clicked)
        AnimatedVisibility(
            visible = showSearchBar,
            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White,
                border = BorderStroke(1.2.dp, Color(0xFF6D28D9)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        modifier = Modifier.size(16.dp),
                        tint = Color(0xFF6D28D9)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search name, category, remark, date, amount...",
                                fontSize = 12.sp,
                                color = Color(0xFF78909C),
                                maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                fontSize = 12.sp,
                                color = Color(0xFF0F172A)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Clear search",
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onSearchQueryChange("") },
                            tint = Color(0xFF64748B)
                        )
                    }
                }
            }
        }

        // Multi-Select Dropdowns Row (Slim 34dp Pill Dropdowns)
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
fun MultiSelectDropdownFilter(
    label: String,
    selectedValues: Set<String>,
    options: List<String>,
    onValuesSelected: (Set<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val actualOptions = remember(options) { options.filter { it != ALL_OPTION } }

    val isAllSelected = remember(selectedValues, actualOptions) {
        ALL_OPTION in selectedValues || (actualOptions.isNotEmpty() && selectedValues.containsAll(actualOptions))
    }

    val displayText = remember(selectedValues, isAllSelected, actualOptions) {
        if (isAllSelected) {
            ALL_OPTION
        } else {
            val selectedActuals = selectedValues.filter { it != ALL_OPTION }
            when (selectedActuals.size) {
                0 -> "None"
                1 -> selectedActuals.first()
                else -> "${selectedActuals.size} selected"
            }
        }
    }

    Box(modifier = modifier.wrapContentSize(Alignment.TopStart)) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.White,
            border = BorderStroke(1.dp, Color(0xFFB0BEC5)),
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clickable { expanded = !expanded }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$label: $displayText",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1C313A),
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = Color(0xFF455A64)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 280.dp)
        ) {
            options.forEach { option ->
                val isItemChecked = if (option == ALL_OPTION) {
                    isAllSelected
                } else {
                    isAllSelected || option in selectedValues
                }

                DropdownMenuItem(
                    onClick = {
                        if (option == ALL_OPTION) {
                            if (isAllSelected) {
                                onValuesSelected(emptySet())
                            } else {
                                onValuesSelected((actualOptions + ALL_OPTION).toSet())
                            }
                        } else {
                            if (isAllSelected) {
                                val newSet = actualOptions.filter { it != option }.toMutableSet()
                                onValuesSelected(newSet)
                            } else {
                                val newSet = selectedValues.filter { it != ALL_OPTION }.toMutableSet()
                                if (isItemChecked) {
                                    newSet.remove(option)
                                } else {
                                    newSet.add(option)
                                }

                                if (actualOptions.isNotEmpty() && newSet.containsAll(actualOptions)) {
                                    newSet.add(ALL_OPTION)
                                }
                                onValuesSelected(newSet)
                            }
                        }
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Checkbox(
                            checked = isItemChecked,
                            onCheckedChange = null
                        )
                        Text(text = option, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
@Composable
fun DateDialog(
    dialogState: MaterialDialogState,
    title: String,
    onDateSelected: (LocalDate) -> Unit
) {
    MaterialDialog(
        dialogState = dialogState,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, Color(0xFF1D4ED8)),
        elevation = 8.dp,
        backgroundColor = Color.White,
        buttons = {
            positiveButton(
                text = "Select",
                textStyle = TextStyle(
                    color = Color(0xFF1D4ED8),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            )
            negativeButton(
                text = "Cancel",
                textStyle = TextStyle(
                    color = Color(0xFF64748B),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            )
        }
    ) {
        datepicker(
            initialDate = LocalDate.now(),
            title = title,
            colors = DatePickerDefaults.colors(
                headerBackgroundColor = Color(0xFF0F2942),
                headerTextColor = Color.White,
                calendarHeaderTextColor = Color(0xFF1E3A8A),
                dateActiveBackgroundColor = Color(0xFF1D4ED8),
                dateActiveTextColor = Color.White,
                dateInactiveTextColor = Color(0xFF1E293B)
            )
        ) { date ->
            onDateSelected(date)
        }
    }
}

// --- Helper Functions ---

@RequiresApi(Build.VERSION_CODES.O)
fun LocalDate.toDate(): Date = Date.from(this.atStartOfDay(ZoneId.systemDefault()).toInstant())

private val currencyFormatter = object : ThreadLocal<DecimalFormat>() {
    override fun initialValue() = DecimalFormat("#,##0.00")
}

private val dateFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue() = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
}

fun formatCurrency(value: Double): String = currencyFormatter.get()?.format(value) ?: value.toString()

fun formatDate(date: Date): String = dateFormatter.get()?.format(date) ?: date.toString()

private fun formatWeekRange(start: LocalDate, end: LocalDate): String {
    val locale = Locale.getDefault()
    val dayMonthFormatter = DateTimeFormatter.ofPattern("dd MMM", locale)
    val dayMonthYearFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", locale)
    return if (start.year == end.year) {
        "${start.format(dayMonthFormatter)} – ${end.format(dayMonthYearFormatter)}"
    } else {
        "${start.format(dayMonthYearFormatter)} – ${end.format(dayMonthYearFormatter)}"
    }
}

private fun buildWeeklyReport(meals: List<Meal1>): List<WeeklySummaryItem> {
    if (meals.isEmpty()) return emptyList()
    val zoneId = ZoneId.systemDefault()
    return meals
        .groupBy { meal ->
            val localDate = meal.date.toInstant().atZone(zoneId).toLocalDate()
            localDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }
        .map { (weekStart, weekMeals) ->
            val weekEnd = weekStart.plusDays(6)
            var inflow = 0.0
            var outflow = 0.0
            weekMeals.forEach { meal ->
                val signed = signedTransactionAmount(meal)
                if (signed >= 0) inflow += signed else outflow += abs(signed)
            }
            WeeklySummaryItem(
                weekStart = weekStart,
                weekEnd = weekEnd,
                transactionCount = weekMeals.size,
                totalInflow = inflow,
                totalOutflow = outflow,
                netTotal = inflow - outflow
            )
        }
        .sortedByDescending { it.weekStart }
}

@Composable
private fun WeeklyReportDialog(
    weeklyItems: List<WeeklySummaryItem>,
    onDismiss: () -> Unit,
    onSelectWeek: (WeeklySummaryItem) -> Unit
) {
    val totalInflow = remember(weeklyItems) { weeklyItems.sumOf { it.totalInflow } }
    val totalOutflow = remember(weeklyItems) { weeklyItems.sumOf { it.totalOutflow } }
    val totalNet = totalInflow - totalOutflow

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "📅 Weekly Report",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color(0xFF0D47A1)
                )
                Text(
                    text = "Tap any week to view its transactions",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }
        },
        text = {
            if (weeklyItems.isEmpty()) {
                Text(
                    text = "No transactions found for the current filters.",
                    fontSize = 14.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Overall Summary Header
                    Card(
                        elevation = 0.dp,
                        backgroundColor = Color(0xFFE3F2FD),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${weeklyItems.size} week${if (weeklyItems.size == 1) "" else "s"} • ${weeklyItems.sumOf { it.transactionCount }} txns",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0D47A1)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "In: +₹${formatCurrency(totalInflow)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF2E7D32)
                                )
                                Text(
                                    text = "Out: -₹${formatCurrency(totalOutflow)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFD32F2F)
                                )
                            }
                            Text(
                                text = "Net: ${if (totalNet >= 0) "+" else "-"}₹${formatCurrency(abs(totalNet))}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (totalNet >= 0) Color(0xFF1B5E20) else Color(0xFFC62828)
                            )
                        }
                    }

                    weeklyItems.forEach { week ->
                        val isPositive = week.netTotal >= 0
                        Card(
                            elevation = 1.dp,
                            backgroundColor = Color.White,
                            border = BorderStroke(0.5.dp, Color(0xFFB0BEC5)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectWeek(week) }
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = formatWeekRange(week.weekStart, week.weekEnd),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1C313A)
                                    )
                                    Text(
                                        text = "${week.transactionCount} txn${if (week.transactionCount == 1) "" else "s"}",
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "In: ₹${formatCurrency(week.totalInflow)}",
                                        fontSize = 11.sp,
                                        color = Color(0xFF2E7D32)
                                    )
                                    Text(
                                        text = "Out: ₹${formatCurrency(week.totalOutflow)}",
                                        fontSize = 11.sp,
                                        color = Color(0xFFD32F2F)
                                    )
                                    Text(
                                        text = "${if (isPositive) "+" else "-"}₹${formatCurrency(abs(week.netTotal))}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPositive) Color(0xFF1B5E20) else Color(0xFFC62828)
                                    )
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
        }
    )
}

// --- Dialogs for Long Press Options, Edit & Delete ---

@Composable
fun TransactionActionMenuDialog(
    meal: Meal1,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Transaction Options",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${meal.name} • ${meal.item} (₹${formatCurrency(meal.price)})",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onEdit,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(backgroundColor = MaterialTheme.colors.primary)
                ) {
                    Text("✏️ Edit Transaction", color = Color.White, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onDelete,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFFD32F2F))
                ) {
                    Text("🗑️ Delete Transaction", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun EditTransactionDialog(
    meal: Meal1,
    allMembers: List<Member>,
    allMeals1: List<Meal1>,
    onDismiss: () -> Unit,
    onSave: (Meal1) -> Unit
) {
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }

    // Initial Mode Detection
    val initialMode = remember(meal) {
        when {
            meal.item.startsWith("Receipt", ignoreCase = true) || meal.item.equals("Deposit", ignoreCase = true) -> "Receipt"
            meal.item.equals("Transfer In", ignoreCase = true) || meal.item.equals("Transfer Out", ignoreCase = true) -> "Money Transfer"
            else -> "Regular Expenditure"
        }
    }

    var formMode by remember { mutableStateOf(initialMode) }
    var expandedFormMode by remember { mutableStateOf(false) }
    val formModes = listOf("Regular Expenditure", "Money Transfer", "Receipt")

    // Categories setup (identical to ExpForm.kt)
    val defaultCategories = listOf("Vegetable", "Grocery", "Admin", "Travel", "Education")
    val dynamicCategories by remember(allMeals1) {
        derivedStateOf {
            val customFromDb = allMeals1.map { it.item }
                .filter { it.isNotBlank() && !it.startsWith("Receipt") && it !in listOf("Transfer In", "Transfer Out", "Receipt", "Deposit") }
                .distinct()
            (defaultCategories + customFromDb + "Other").distinct()
        }
    }

    val defaultReceiptCategories = listOf("Salary", "Interest", "Bonus", "Dividend", "Refund", "Rental Income", "Business Income", "Gift")
    val dynamicReceiptCategories by remember(allMeals1) {
        derivedStateOf {
            val customFromDb = allMeals1.map { it.item }
                .filter { it.startsWith("Receipt") && it != "Receipt" }
                .map { it.removePrefix("Receipt: ").removePrefix("Receipt - ") }
                .filter { it.isNotBlank() }
                .distinct()
            (defaultReceiptCategories + customFromDb + "Other").distinct()
        }
    }

    // State Initialization
    var selectedName by remember { mutableStateOf(meal.name) }
    
    val isDefaultCat = meal.item in dynamicCategories && meal.item != "Other"
    var selectedItem by remember { mutableStateOf(if (isDefaultCat) meal.item else "Other") }
    var customCategory by remember { mutableStateOf(if (!isDefaultCat) meal.item else "") }

    val rawReceiptCat = meal.item.removePrefix("Receipt: ").removePrefix("Receipt - ")
    val isDefaultReceiptCat = rawReceiptCat in dynamicReceiptCategories && rawReceiptCat != "Other"
    var selectedReceiptCategory by remember { mutableStateOf(if (isDefaultReceiptCat) rawReceiptCat else "Other") }
    var customReceiptCategory by remember { mutableStateOf(if (!isDefaultReceiptCat) rawReceiptCat else "") }

    var expenditure by remember { mutableStateOf(meal.expenditure) }
    var priceText by remember { mutableStateOf(abs(meal.price).toString()) }

    var expandedName by remember { mutableStateOf(false) }
    var expandedCategory by remember { mutableStateOf(false) }
    var expandedReceiptCategory by remember { mutableStateOf(false) }

    var dateInput by remember { mutableStateOf(dateFormat.format(meal.date)) }
    var selectedDate by remember { mutableStateOf<Date?>(meal.date) }

    val scrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "✏️ Edit Transaction",
                    style = MaterialTheme.typography.h6.copy(fontSize = 18.sp),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Card(
                shape = RoundedCornerShape(12.dp),
                elevation = 4.dp,
                backgroundColor = Color(0xFFFDFDFD),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .padding(12.dp)
                        .verticalScroll(scrollState)
                ) {
                    // 1. Transaction Type Dropdown
                    ExposedDropdownMenuBox(
                        expanded = expandedFormMode,
                        onExpandedChange = { expandedFormMode = !expandedFormMode }
                    ) {
                        OutlinedTextField(
                            value = formMode,
                            onValueChange = {},
                            label = { Text("Transaction Type") },
                            readOnly = true,
                            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = expandedFormMode,
                            onDismissRequest = { expandedFormMode = false }
                        ) {
                            formModes.forEach { mode ->
                                DropdownMenuItem(onClick = {
                                    formMode = mode
                                    expandedFormMode = false
                                }) {
                                    Text(mode)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 2. Name Dropdown (Account / Member)
                    ExposedDropdownMenuBox(
                        expanded = expandedName,
                        onExpandedChange = { expandedName = !expandedName }
                    ) {
                        OutlinedTextField(
                            value = selectedName,
                            onValueChange = {},
                            label = { Text(if (formMode == "Receipt") "Select Account / Member" else "Select Name") },
                            readOnly = true,
                            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = expandedName,
                            onDismissRequest = { expandedName = false }
                        ) {
                            allMembers.forEach { member ->
                                DropdownMenuItem(onClick = {
                                    selectedName = member.name
                                    expandedName = false
                                }) {
                                    Text(member.name)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 3. Category / Item Fields
                    if (formMode == "Regular Expenditure") {
                        ExposedDropdownMenuBox(
                            expanded = expandedCategory,
                            onExpandedChange = { expandedCategory = !expandedCategory }
                        ) {
                            OutlinedTextField(
                                value = selectedItem,
                                onValueChange = {},
                                label = { Text("Category") },
                                readOnly = true,
                                trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = expandedCategory,
                                onDismissRequest = { expandedCategory = false }
                            ) {
                                dynamicCategories.forEach { cat ->
                                    DropdownMenuItem(onClick = {
                                        selectedItem = cat
                                        expandedCategory = false
                                    }) {
                                        Text(cat)
                                    }
                                }
                            }
                        }

                        if (selectedItem == "Other") {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = customCategory,
                                onValueChange = { customCategory = it },
                                label = { Text("Specify Custom Category") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else if (formMode == "Receipt") {
                        ExposedDropdownMenuBox(
                            expanded = expandedReceiptCategory,
                            onExpandedChange = { expandedReceiptCategory = !expandedReceiptCategory }
                        ) {
                            OutlinedTextField(
                                value = selectedReceiptCategory,
                                onValueChange = {},
                                label = { Text("Receipt Type / Category") },
                                readOnly = true,
                                trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = expandedReceiptCategory,
                                onDismissRequest = { expandedReceiptCategory = false }
                            ) {
                                dynamicReceiptCategories.forEach { cat ->
                                    DropdownMenuItem(onClick = {
                                        selectedReceiptCategory = cat
                                        expandedReceiptCategory = false
                                    }) {
                                        Text(cat)
                                    }
                                }
                            }
                        }

                        if (selectedReceiptCategory == "Other") {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = customReceiptCategory,
                                onValueChange = { customReceiptCategory = it },
                                label = { Text("Specify Custom Receipt Type") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    } else {
                        // Money Transfer
                        OutlinedTextField(
                            value = selectedItem,
                            onValueChange = { selectedItem = it },
                            label = { Text("Transfer Type (e.g. Transfer In / Transfer Out)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 4. Description / Remark
                    OutlinedTextField(
                        value = expenditure,
                        onValueChange = { expenditure = it },
                        label = { Text("Remark / Description") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // 5. Amount (₹)
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // 6. Select Date Field
                    OutlinedTextField(
                        value = dateInput,
                        onValueChange = {},
                        label = { Text("Select Date") },
                        readOnly = true,
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = "Select Date",
                                modifier = Modifier.clickable {
                                    val calendar = Calendar.getInstance().apply {
                                        if (selectedDate != null) time = selectedDate
                                    }
                                    DatePickerDialog(
                                        context,
                                        { _, year, month, dayOfMonth ->
                                            val selected = Calendar.getInstance().apply {
                                                set(year, month, dayOfMonth)
                                            }.time
                                            selectedDate = selected
                                            dateInput = dateFormat.format(selected)
                                        },
                                        calendar.get(Calendar.YEAR),
                                        calendar.get(Calendar.MONTH),
                                        calendar.get(Calendar.DAY_OF_MONTH)
                                    ).show()
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedPrice = priceText.toDoubleOrNull() ?: meal.price
                    val finalPrice = if (meal.item == "Transfer Out") -abs(parsedPrice) else abs(parsedPrice)

                    val finalItem = when (formMode) {
                        "Regular Expenditure" -> if (selectedItem == "Other") customCategory.trim() else selectedItem
                        "Receipt" -> {
                            val cat = if (selectedReceiptCategory == "Other") customReceiptCategory.trim() else selectedReceiptCategory
                            if (cat.isNotBlank()) "Receipt: $cat" else "Receipt"
                        }
                        else -> selectedItem.ifBlank { "Transfer In" }
                    }

                    val updatedMeal = meal.copy(
                        name = selectedName.trim(),
                        item = finalItem,
                        expenditure = expenditure.trim(),
                        price = finalPrice,
                        date = selectedDate ?: meal.date
                    )
                    onSave(updatedMeal)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(8.dp),
                enabled = selectedName.isNotBlank() && priceText.isNotBlank() && selectedDate != null
            ) {
                Text("Save Changes", fontSize = 16.sp)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.padding(end = 8.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun DeleteTransactionDialog(
    meal: Meal1,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "🗑️ Delete Transaction",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = Color.Red
            )
        },
        text = {
            Text(
                text = "Are you sure you want to delete this transaction for \"${meal.name}\" (${meal.item} - ₹${formatCurrency(meal.price)})?\n\nThis action cannot be undone.",
                fontSize = 14.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFFD32F2F))
            ) {
                Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}