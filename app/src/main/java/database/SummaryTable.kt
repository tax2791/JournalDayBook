@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterialApi::class)
@file:Suppress("UsingMaterialAndMaterial3Libraries")

package database

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Card
import androidx.compose.material.Divider
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.ExposedDropdownMenuBox
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.InsertChart
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.core.content.edit
import kotlinx.coroutines.delay
import com.kushal.mealapp.BannerAdView
import com.kushal.mealapp.DriveBackupManager
import com.kushal.mealapp.GoogleSignInActivity
import com.kushal.mealapp.ProBillingActivity
import com.vanpra.composematerialdialogs.MaterialDialog
import com.vanpra.composematerialdialogs.MaterialDialogState
import com.vanpra.composematerialdialogs.datetime.date.DatePickerDefaults
import com.vanpra.composematerialdialogs.datetime.date.datepicker
import com.vanpra.composematerialdialogs.rememberMaterialDialogState
import kotlinx.coroutines.launch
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

enum class SummaryReportMode(
    val shortLabel: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accentColor: Color
) {
    SUMMARY(
        shortLabel = "Summary",
        title = "Summary View",
        subtitle = "Compact daily ledger",
        icon = Icons.Outlined.BarChart,
        accentColor = Color(0xFF2563EB)
    ),
    DATE_LEDGER(
        shortLabel = "Date-wise",
        title = "Date-wise Ledger",
        subtitle = "Running balance by date",
        icon = Icons.Outlined.CalendarMonth,
        accentColor = Color(0xFF0D9488)
    ),
    ACCOUNT_LEDGER(
        shortLabel = "Account-wise",
        title = "Account-wise Ledger",
        subtitle = "Grouped with balances",
        icon = Icons.Outlined.Person,
        accentColor = Color(0xFF7C3AED)
    )
}

private enum class SummaryDateTab(val label: String) {
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year"),
    ALL("All")
}

private enum class SummaryColorTheme(
    val label: String,
    val headerColors: List<Color>,
    val dateHeaderBgColors: List<Color>,
    val dateRowColors: List<Color>,
    val accentColor: Color,
    val isDark: Boolean = false,
    val useBlackText: Boolean = false,
    val isMinimal: Boolean = false
) {
    PASTEL_MIX(
        label = "Pastel Mix",
        headerColors = listOf(Color(0xFF0F2942), Color(0xFF1E40AF)),
        dateHeaderBgColors = listOf(
            Color(0xFFFCE7F3),
            Color(0xFFDBEAFE),
            Color(0xFFD1FAE5),
            Color(0xFFEDE9FE),
            Color(0xFFFEF3C7)
        ),
        dateRowColors = listOf(
            Color(0xFFFFF5F9), // soft blush pink
            Color(0xFFF0F7FF), // soft sky blue
            Color(0xFFF0FDF8), // soft mint
            Color(0xFFF6F3FF), // soft lavender
            Color(0xFFFFFCF0)  // soft cream amber
        ),
        accentColor = Color(0xFF1E3A8A)
    ),
    OCEAN_BLUE(
        label = "Ocean Blue",
        headerColors = listOf(Color(0xFF0C4A6E), Color(0xFF0284C7)),
        dateHeaderBgColors = listOf(
            Color(0xFFE0F2FE),
            Color(0xFFDBEAFE),
            Color(0xFFCFFAFE),
            Color(0xFFE0E7FF)
        ),
        dateRowColors = listOf(
            Color(0xFFF0F9FF),
            Color(0xFFEFF6FF),
            Color(0xFFECFEFF),
            Color(0xFFEEF2FF)
        ),
        accentColor = Color(0xFF0369A1)
    ),
    BLUSH_ROSE(
        label = "Blush Rose",
        headerColors = listOf(Color(0xFF831843), Color(0xFFDB2777)),
        dateHeaderBgColors = listOf(
            Color(0xFFFCE7F3),
            Color(0xFFFFE4E6),
            Color(0xFFF3E8FF),
            Color(0xFFFFEDD5)
        ),
        dateRowColors = listOf(
            Color(0xFFFDF2F8),
            Color(0xFFFFF1F2),
            Color(0xFFFAF5FF),
            Color(0xFFFFF7ED)
        ),
        accentColor = Color(0xFF9D174D)
    ),
    MINT_GARDEN(
        label = "Mint Garden",
        headerColors = listOf(Color(0xFF064E3B), Color(0xFF059669)),
        dateHeaderBgColors = listOf(
            Color(0xFFD1FAE5),
            Color(0xFFCCFBF1),
            Color(0xFFDCFCE7),
            Color(0xFFECFCCB)
        ),
        dateRowColors = listOf(
            Color(0xFFECFDF5),
            Color(0xFFF0FDFA),
            Color(0xFFF0FDF4),
            Color(0xFFF7FEE7)
        ),
        accentColor = Color(0xFF047857)
    ),
    CLASSIC_WHITE(
        label = "Classic White",
        headerColors = listOf(Color(0xFF1E293B), Color(0xFF334155)),
        dateHeaderBgColors = listOf(
            Color(0xFFF1F5F9),
            Color(0xFFE2E8F0)
        ),
        dateRowColors = listOf(
            Color(0xFFFFFFFF),
            Color(0xFFF8FAFC)
        ),
        accentColor = Color(0xFF1E293B)
    ),
    NIGHT_MODE(
        label = "Night Mode",
        headerColors = listOf(Color(0xFF020617), Color(0xFF1E293B)),
        dateHeaderBgColors = listOf(
            Color(0xFF1E293B),
            Color(0xFF172554),
            Color(0xFF0F292E),
            Color(0xFF2E1065)
        ),
        dateRowColors = listOf(
            Color(0xFF0F172A),
            Color(0xFF111827),
            Color(0xFF0D1B2A),
            Color(0xFF16132B)
        ),
        accentColor = Color(0xFF93C5FD),
        isDark = true
    ),
    EXECUTIVE_PRO(
        label = "Executive Slate",
        headerColors = listOf(Color(0xFF0F172A), Color(0xFF334155)),
        dateHeaderBgColors = listOf(
            Color(0xFFE2E8F0),
            Color(0xFFEDF2F7)
        ),
        dateRowColors = listOf(
            Color(0xFFFFFFFF),
            Color(0xFFF8FAFC)
        ),
        accentColor = Color(0xFF0F172A),
        isMinimal = true
    )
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
    onNavigateToAddExp: () -> Unit = {},
    isEmbedded: Boolean = false,
    initialReportMode: SummaryReportMode? = null,
    onNavigateRoute: (String) -> Unit = {}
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
    var selectedTypes by remember { mutableStateOf(setOf("Expenditure", "Receipt")) } // Multi-select Type filter (defaults to Expenditure & Receipt)
    var searchQuery by remember { mutableStateOf("") }
    var showWeeklyReport by remember { mutableStateOf(false) }
    var showFromToRange by rememberSaveable { mutableStateOf(false) }
    var showAiMathBox by rememberSaveable { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var expandedDayTotals by remember { mutableStateOf(setOf<String>()) }
    var expandedAccounts by remember { mutableStateOf(setOf<String>()) }

    val context = LocalContext.current
    val summaryPrefs = remember(context) { context.getSharedPreferences("meal_prefs", Context.MODE_PRIVATE) }
    var selectedTheme by remember {
        val savedName = summaryPrefs.getString("summary_color_theme", SummaryColorTheme.PASTEL_MIX.name)
        val initial = SummaryColorTheme.entries.firstOrNull { it.name == savedName } ?: SummaryColorTheme.PASTEL_MIX
        mutableStateOf(initial)
    }
    var reportMode by remember {
        val savedMode = summaryPrefs.getString("summary_report_mode", SummaryReportMode.SUMMARY.name)
        val initial = initialReportMode
            ?: SummaryReportMode.entries.firstOrNull { it.name == savedMode }
            ?: SummaryReportMode.SUMMARY
        mutableStateOf(initial)
    }
    var showThemePicker by remember { mutableStateOf(false) }

    val transactionTypeOptions = remember {
        listOf("All", "Expenditure", "Receipt", "Transfer In", "Transfer Out")
    }

    // Dialog states for Quick Single-Date and Custom From/To Calendar Pickers
    val quickDateDialogState = rememberMaterialDialogState()
    val fromDateDialogState = rememberMaterialDialogState()
    val toDateDialogState = rememberMaterialDialogState()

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

    // --- Derived Data for Filters (Personal Accounts only, separate from Group Members) ---
    val personalMembers = remember(allMembers) {
        allMembers.filter { it.type == "Personal Account" }
    }
    val groupOnlyNames = remember(allMembers, personalMembers) {
        val personalNames = personalMembers.map { it.name }.toSet()
        allMembers.filter { it.type == "Group Member" }.map { it.name }.toSet() - personalNames
    }
    val personalMeals = remember(allMeals, groupOnlyNames) {
        allMeals.filter { it.name !in groupOnlyNames }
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

    // --- Running & Opening Balances (for Date-wise & Account-wise Ledger modes) ---
    val runningBalancesMap = remember(personalMeals, personalMembers) {
        val map = mutableMapOf<Int, Double>()
        val memberBalMap = mutableMapOf<String, Double>()
        personalMembers.forEach { member ->
            memberBalMap[member.name] = member.openingBalance
        }
        val sortedAll = personalMeals.sortedWith(compareBy<Meal1> { it.date.time }.thenBy { it.id })
        sortedAll.forEach { m ->
            val current = memberBalMap[m.name] ?: 0.0
            val updated = current + signedTransactionAmount(m)
            memberBalMap[m.name] = updated
            map[m.id] = updated
        }
        map
    }

    val openingBalancesMap = remember(personalMeals, personalMembers, fromDate) {
        val map = mutableMapOf<String, Double>()
        personalMembers.forEach { member ->
            map[member.name] = member.openingBalance
        }
        if (fromDate.isNotEmpty()) {
            personalMeals.filter { formatDate(it.date) < fromDate }.forEach { m ->
                map[m.name] = (map[m.name] ?: 0.0) + signedTransactionAmount(m)
            }
        }
        map
    }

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
            currentMemberBalMap[m.name] = current + signedTransactionAmount(m)
        }
        dateMap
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

    val groupedMealsByDate = remember(filteredMeals) {
        filteredMeals.groupBy { formatDate(it.date) }
    }

    val weeklyReportItems = remember(filteredMeals) {
        buildWeeklyReport(filteredMeals)
    }

    // List state & auto-scroll to focus on the latest transactions by default
    val listState = rememberLazyListState()

    LaunchedEffect(filteredMeals.size, groupedMealsByDate.size) {
        val totalListItems = filteredMeals.size + groupedMealsByDate.size
        if (totalListItems > 0) {
            val targetIndex = (totalListItems - 6).coerceAtLeast(0)
            listState.scrollToItem(targetIndex)
        }
    }

    // --- Filtered Running Balance (Summary mode: single/selected account balance if filtered, else combined total of all accounts) ---
    val summaryRunningBalancesMap = remember(personalMeals, personalMembers, selectedNames) {
        val targetNames = if (selectedNames.isEmpty() || ALL_OPTION in selectedNames) {
            (personalMembers.map { it.name } + personalMeals.map { it.name }).toSet()
        } else {
            selectedNames
        }
        var runningTotal = personalMembers
            .filter { it.name in targetNames }
            .sumOf { it.openingBalance }

        val map = mutableMapOf<Int, Double>()
        personalMeals
            .filter { it.name in targetNames }
            .sortedWith(compareBy<Meal1> { it.date.time }.thenBy { it.id })
            .forEach { m ->
                runningTotal += signedTransactionAmount(m)
                map[m.id] = runningTotal
            }
        map
    }

    // --- Computed Inflow, Outflow, Net Total Amount & Filtered Closing Balance ---
    val totalFilteredInflow = remember(filteredMeals) {
        filteredMeals.sumOf { meal ->
            val signed = signedTransactionAmount(meal)
            if (signed >= 0.0) signed else 0.0
        }
    }
    val totalFilteredOutflow = remember(filteredMeals) {
        filteredMeals.sumOf { meal ->
            val signed = signedTransactionAmount(meal)
            if (signed < 0.0) abs(signed) else 0.0
        }
    }
    val totalFilteredAmount = remember(totalFilteredInflow, totalFilteredOutflow) {
        totalFilteredInflow - totalFilteredOutflow
    }
    val summaryClosingBalance = remember(filteredMeals, summaryRunningBalancesMap, openingBalancesMap, selectedNames, personalMembers) {
        val lastMeal = filteredMeals.lastOrNull()
        if (lastMeal != null) {
            summaryRunningBalancesMap[lastMeal.id] ?: 0.0
        } else {
            val targetNames = if (selectedNames.isEmpty() || ALL_OPTION in selectedNames) {
                personalMembers.map { it.name }.toSet()
            } else {
                selectedNames
            }
            targetNames.sumOf { openingBalancesMap[it] ?: 0.0 }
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
    val totalLedgerBalance = remember(filteredMeals, runningBalancesMap, accountsWithNoTransactions, openingBalancesMap) {
        val activeAccountsBal = filteredMeals
            .groupBy { it.name }
            .values
            .sumOf { accountMeals ->
                val lastMeal = accountMeals.lastOrNull()
                if (lastMeal != null) runningBalancesMap[lastMeal.id] ?: 0.0 else 0.0
            }
        val noTxAccountsBal = accountsWithNoTransactions.sumOf { accName ->
            openingBalancesMap[accName] ?: 0.0
        }
        activeAccountsBal + noTxAccountsBal
    }

    val handleExportPdf: () -> Unit = {
        if (filteredMeals.isEmpty()) {
            Toast.makeText(context, "No transactions to export", Toast.LENGTH_SHORT).show()
        } else {
            val pdfFile = MemberReportExporter.exportSummaryToPdf(
                context, filteredMeals, fromDate, toDate, nameFilterDisplay, itemFilterDisplay
            )
            if (pdfFile != null) {
                Toast.makeText(context, "${reportMode.shortLabel} PDF Exported ✅", Toast.LENGTH_SHORT).show()
                MemberReportExporter.shareOrOpenFile(
                    context, pdfFile, "application/pdf", "Share ${reportMode.shortLabel} PDF"
                )
            } else {
                Toast.makeText(context, "Failed to export PDF", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val handleExportExcel: () -> Unit = {
        if (filteredMeals.isEmpty()) {
            Toast.makeText(context, "No transactions to export", Toast.LENGTH_SHORT).show()
        } else {
            val csvFile = MemberReportExporter.exportSummaryToExcelCsv(
                context, filteredMeals, fromDate, toDate, nameFilterDisplay, itemFilterDisplay
            )
            if (csvFile != null) {
                Toast.makeText(context, "${reportMode.shortLabel} Excel CSV Exported ✅", Toast.LENGTH_SHORT).show()
                MemberReportExporter.shareOrOpenFile(
                    context, csvFile, "text/csv", "Share ${reportMode.shortLabel} Excel CSV"
                )
            } else {
                Toast.makeText(context, "Failed to export Excel CSV", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Dialog states for Edit / Delete actions on long press
    var selectedMealForAction by remember { mutableStateOf<Meal1?>(null) }
    var mealToEdit by remember { mutableStateOf<Meal1?>(null) }
    var mealToDelete by remember { mutableStateOf<Meal1?>(null) }

    val summaryBgBrush = remember {
        Brush.verticalGradient(
            listOf(Color(0xFFFDEFF6), Color(0xFFF6F5FF), Color(0xFFEAF4FF))
        )
    }
    val summaryBorderBrush = remember {
        Brush.linearGradient(
            listOf(Color(0xFFF9A8D4).copy(alpha = 0.65f), Color(0xFF93C5FD).copy(alpha = 0.65f))
        )
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val isProUser = remember(context) {
        context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE)
            .getBoolean("isProVersion", false)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isEmbedded,
        drawerContent = {
            if (!isEmbedded) {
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
                                    colors = listOf(Color(0xFFDB2777), Color(0xFF6366F1), Color(0xFF0284C7))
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
                                Text("📘", fontSize = 20.sp)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Journal DayBook",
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
                                    "Offline Expense Manager",
                                    fontSize = 11.5.sp,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "EXPENSE MENU",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = Color(0xFF64748B),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )

                    // 1. Add Member / Account
                    NavigationDrawerItem(
                        label = { Text("Add Member / Account", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                        icon = { Icon(Icons.Outlined.GroupAdd, contentDescription = null, tint = Color(0xFF2563EB)) },
                        selected = false,
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            if (!isProUser && allMembers.size >= 10) {
                                Toast.makeText(
                                    context,
                                    "Free plan limit reached (10 members). Upgrade to PRO for unlimited.",
                                    Toast.LENGTH_SHORT
                                ).show()
                                context.startActivity(Intent(context, ProBillingActivity::class.java))
                            } else {
                                onNavigateRoute("member_form")
                            }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                    )

                    // 2. Member / Account Directory
                    NavigationDrawerItem(
                        label = { Text("Member / Account", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                        icon = { Icon(Icons.Outlined.Person, contentDescription = null, tint = Color(0xFFDB2777)) },
                        selected = false,
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            if (allMembers.isNotEmpty()) {
                                onNavigateRoute("entity")
                            } else {
                                Toast.makeText(context, "No members or personal accounts available!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                    )

                    // 3. Add Expenditure
                    NavigationDrawerItem(
                        label = { Text("Add Expenditure", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                        icon = { Icon(Icons.Outlined.Edit, contentDescription = null, tint = Color(0xFFEA580C)) },
                        selected = false,
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            onNavigateRoute("add_meal_form")
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                    )

                    // 4. Reports (current screen)
                    NavigationDrawerItem(
                        label = { Text("Reports", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                        icon = { Icon(Icons.Outlined.BarChart, contentDescription = null, tint = Color(0xFF2563EB)) },
                        selected = true,
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                    )

                    // 5. Group Expenses & Split
                    NavigationDrawerItem(
                        label = { Text("Group Expenses & Split", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                        icon = { Icon(Icons.Outlined.Group, contentDescription = null, tint = Color(0xFFE11D48)) },
                        selected = false,
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            onNavigateRoute("group_expenses")
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                    )

                    // 6. Group Report
                    NavigationDrawerItem(
                        label = { Text("Group Report", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                        icon = { Icon(Icons.Outlined.Group, contentDescription = null, tint = Color(0xFF0284C7)) },
                        selected = false,
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            onNavigateRoute("group_report")
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                    )

                    // 7. Expense Pie Chart
                    NavigationDrawerItem(
                        label = { Text("Expense Pie Chart", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                        icon = { Icon(Icons.Outlined.InsertChart, contentDescription = null, tint = Color(0xFFEC4899)) },
                        selected = false,
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            onNavigateRoute("chart")
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = Color(0xFFE9D5FF)
                    )

                    // 8. Backup to Drive
                    NavigationDrawerItem(
                        label = { Text("Backup to Drive", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                        icon = { Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color(0xFF2563EB)) },
                        selected = false,
                        onClick = {
                            coroutineScope.launch { drawerState.close() }
                            context.startActivity(Intent(context, GoogleSignInActivity::class.java))
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    // Footer Mode Chip
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, Color(0xFFC4B5FD)),
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    Brush.horizontalGradient(listOf(Color(0xFFFCE7F3), Color(0xFFE0F2FE)))
                                )
                                .padding(10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "⚡ Mode: Offline Expense App",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E3A8A)
                            )
                        }
                    }
                }
            }
        }
    ) {
        Box(
            modifier = if (isEmbedded) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxSize()
                    .background(summaryBgBrush)
            }
        ) {
        Scaffold(
            modifier = if (isEmbedded) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
            },
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .border(1.dp, Color(0xFFA78BFA), RoundedCornerShape(10.dp)),
                        shape = RoundedCornerShape(10.dp),
                        containerColor = Color(0xFFDDD6FE),
                        contentColor = Color(0xFF1E3A8A)
                    ) {
                        Text(
                            text = data.visuals.message,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1E3A8A)
                        )
                    }
                }
            },
            bottomBar = {
                if (!isEmbedded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFEAF4FF).copy(alpha = 0.92f))
                            .padding(vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BannerAdView()
                    }
                }
            }
        ) { innerPadding ->
            // --- UI Layout ---
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 12.dp, vertical = if (isEmbedded) 4.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (isEmbedded) 6.dp else 7.dp)
            ) {
                // Sleek Compact Header: Journal DayBook + Active Mode Pill + AI Math + 3-Dot Menu
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (!isEmbedded) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.9f))
                                    .border(
                                        width = 0.8.dp,
                                        color = Color(0xFFCBD5E1),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        coroutineScope.launch { drawerState.open() }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "Open menu",
                                    tint = Color(0xFF0F172A),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = "Journal DayBook",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = reportMode.accentColor.copy(alpha = 0.12f),
                            border = BorderStroke(0.8.dp, reportMode.accentColor.copy(alpha = 0.35f)),
                            modifier = Modifier.clickable { showMoreMenu = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = reportMode.icon,
                                    contentDescription = null,
                                    tint = reportMode.accentColor,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = reportMode.shortLabel,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = reportMode.accentColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // AI Math Expression Box Toggle Icon
                        val aiMathBg = remember(showAiMathBox) {
                            if (showAiMathBox) {
                                Brush.horizontalGradient(listOf(Color(0xFF7C3AED), Color(0xFF6D28D9)))
                            } else {
                                Brush.horizontalGradient(listOf(Color(0xFFF3E5F5), Color(0xFFF3E5F5)))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(aiMathBg)
                                .border(
                                    width = 0.8.dp,
                                    color = if (showAiMathBox) Color(0xFF6D28D9) else Color(0xFFD8B4FE),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { showAiMathBox = !showAiMathBox },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Smart AI Calculator",
                                tint = if (showAiMathBox) Color.White else Color(0xFF6A1B9A),
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        // Three-Dot Report & Tools Menu
                        ReportMoreMenuButton(
                            expanded = showMoreMenu,
                            onExpandedChange = { showMoreMenu = it },
                            selectedMode = reportMode,
                            onSelectMode = { mode ->
                                reportMode = mode
                                summaryPrefs.edit { putString("summary_report_mode", mode.name) }
                                showMoreMenu = false
                            },
                            showFromToRange = showFromToRange,
                            onToggleFromToRange = {
                                showFromToRange = !showFromToRange
                                showMoreMenu = false
                            },
                            onOpenWeeklySummary = {
                                showWeeklyReport = true
                                showMoreMenu = false
                            },
                            selectedThemeLabel = selectedTheme.label,
                            onOpenThemePicker = {
                                showThemePicker = true
                                showMoreMenu = false
                            },
                            onOpenCalculator = {
                                com.kushal.mealapp.FloatingCalculatorState.show()
                                showMoreMenu = false
                            },
                            onExportPdf = {
                                showMoreMenu = false
                                handleExportPdf()
                            },
                            onExportExcel = {
                                showMoreMenu = false
                                handleExportExcel()
                            }
                        )
                    }
                }

                // Expandable Smart AI Calculator Box
                AnimatedVisibility(
                    visible = showAiMathBox,
                    enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                ) {
                    com.kushal.mealapp.SmartMathCalculationBoxShared(
                        mealViewModel = viewModel,
                        title = "Smart AI Calculator",
                        cardBg = Color(0xFFF3E5F5),
                        borderColor = Color(0xFFCE93D8),
                        accentColor = Color(0xFF6A1B9A),
                        digitBg = Color(0xFFE1BEE7),
                        digitTextColor = Color(0xFF4A148C)
                    )
                }
                // Sleek Frosted Filter Panel (compact tabs, dropdowns & optional From/To range)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, summaryBorderBrush),
                    elevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(8.dp)) {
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
                            quickDateDialogState = quickDateDialogState,
                            showFromToRange = showFromToRange,
                            onHideFromToRange = { showFromToRange = false },
                            fromDateDialogState = fromDateDialogState,
                            toDateDialogState = toDateDialogState,
                            onResetDates = {
                                fromDate = defaultFromDateStr
                                toDate = defaultToDateStr
                            }
                        )
                    }
                }

                // Sleek Elevated Transactions / Ledger Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (selectedTheme.isDark) Color(0xFF0B1120) else Color.White,
                    border = if (selectedTheme.isDark) {
                        BorderStroke(1.dp, Color(0xFF334155))
                    } else {
                        BorderStroke(1.dp, summaryBorderBrush)
                    },
                    elevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Mode-aware Table Header
                        when (reportMode) {
                            SummaryReportMode.SUMMARY -> TableHeaderRow(
                                headerColors = selectedTheme.headerColors,
                                headerTextColor = if (selectedTheme.useBlackText) Color.Black else Color.White
                            )
                            SummaryReportMode.DATE_LEDGER -> LedgerTableHeaderRow(
                                headerColors = selectedTheme.headerColors,
                                headerTextColor = if (selectedTheme.useBlackText) Color.Black else Color.White,
                                showDateSubtitle = false,
                                leftSubtitle = "Account & Nature"
                            )
                            SummaryReportMode.ACCOUNT_LEDGER -> LedgerTableHeaderRow(
                                headerColors = selectedTheme.headerColors,
                                headerTextColor = if (selectedTheme.useBlackText) Color.Black else Color.White,
                                showDateSubtitle = true,
                                leftSubtitle = "Nature"
                            )
                        }

                        // Scrollable Animated Table Content
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (filteredMeals.isEmpty()) {
                                item(key = "empty_state") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 32.dp, horizontal = 16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = null,
                                            tint = Color(0xFF94A3B8),
                                            modifier = Modifier.size(32.dp)
                                        )
                                        Text(
                                            text = "No transactions match these filters",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selectedTheme.isDark) Color(0xFFE2E8F0) else Color(0xFF475569),
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "Try switching tab, clearing search, or tapping + Add Exp.",
                                            fontSize = 11.sp,
                                            color = Color(0xFF94A3B8),
                                            textAlign = TextAlign.Center
                                        )
                                        if (reportMode != SummaryReportMode.SUMMARY) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            val relevantAccounts = if (selectedNames.isEmpty() || ALL_OPTION in selectedNames) {
                                                personalMembers.map { it.name }.distinct().sorted()
                                            } else {
                                                selectedNames.toList().sorted()
                                            }
                                            if (relevantAccounts.isNotEmpty()) {
                                                NoTransactionsAccountsCard(
                                                    title = "🏦 Account Closing Balances:",
                                                    accounts = relevantAccounts,
                                                    openingBalancesMap = openingBalancesMap,
                                                    isDark = selectedTheme.isDark
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                when (reportMode) {
                                    SummaryReportMode.SUMMARY -> {
                                        groupedMealsByDate.entries.forEachIndexed { dateIndex, (dateStr, mealsForDate) ->
                                            val dateHeaderBg = selectedTheme.dateHeaderBgColors[dateIndex % selectedTheme.dateHeaderBgColors.size]
                                            val dateRowBg = selectedTheme.dateRowColors[dateIndex % selectedTheme.dateRowColors.size]
                                            val dayNetTotal = mealsForDate.sumOf { signedTransactionAmount(it) }
                                            val dayMemberBals = dateMemberOpeningMap[dateStr] ?: openingBalancesMap
                                            val dayOpBal = if (selectedNames.isEmpty() || ALL_OPTION in selectedNames) {
                                                dayMemberBals.values.sum()
                                            } else {
                                                selectedNames.sumOf { name -> dayMemberBals[name] ?: 0.0 }
                                            }
                                            val isTotalShown = dateStr in expandedDayTotals

                                            item(key = "header_$dateStr") {
                                                DateGroupHeaderRow(
                                                    dateStr = dateStr,
                                                    openingBalance = dayOpBal,
                                                    dayTotal = dayNetTotal,
                                                    showTotal = isTotalShown,
                                                    onToggleTotal = {
                                                        expandedDayTotals = if (isTotalShown) {
                                                            expandedDayTotals - dateStr
                                                        } else {
                                                            expandedDayTotals + dateStr
                                                        }
                                                    },
                                                    headerBgColor = dateHeaderBg,
                                                    accentColor = selectedTheme.accentColor,
                                                    isDark = selectedTheme.isDark
                                                )
                                            }
                                            itemsIndexed(
                                                items = mealsForDate,
                                                key = { _, meal -> "sum_${meal.id}" }
                                            ) { index, meal ->
                                                val rowTint = when {
                                                    selectedTheme.isDark -> if (index % 2 == 0) dateRowBg else Color(0xFF1E293B)
                                                    selectedTheme.useBlackText -> if (index % 2 == 0) Color(0xFFE0F2FE) else Color(0xFFF0F9FF)
                                                    selectedTheme.isMinimal -> if (index % 2 == 0) Color.White else Color(0xFFF8FAFC)
                                                    else -> if (index % 2 == 0) dateRowBg else Color.White
                                                }
                                                val dividerColor = when {
                                                    selectedTheme.isDark -> Color(0xFF334155).copy(alpha = 0.65f)
                                                    selectedTheme.useBlackText -> Color(0xFF93C5FD).copy(alpha = 0.55f)
                                                    selectedTheme.isMinimal -> Color(0xFFE2E8F0)
                                                    else -> dateHeaderBg.copy(alpha = 0.85f)
                                                }
                                                val rowBalance = summaryRunningBalancesMap[meal.id] ?: 0.0
                                                Box(modifier = Modifier.animateItem()) {
                                                    MealRow(
                                                        meal = meal,
                                                        runningBalance = rowBalance,
                                                        rowBackground = rowTint,
                                                        dividerColor = dividerColor,
                                                        showDivider = index < mealsForDate.lastIndex,
                                                        isDark = selectedTheme.isDark,
                                                        useBlackText = selectedTheme.useBlackText,
                                                        isMinimal = selectedTheme.isMinimal,
                                                        onRemarkClick = showFullDescription,
                                                        onLongClick = { targetMeal ->
                                                            selectedMealForAction = targetMeal
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    SummaryReportMode.DATE_LEDGER -> {
                                        groupedMealsByDate.entries.forEachIndexed { dateIndex, (dateStr, mealsForDate) ->
                                            val dateHeaderBg = selectedTheme.dateHeaderBgColors[dateIndex % selectedTheme.dateHeaderBgColors.size]
                                            val dateRowBg = selectedTheme.dateRowColors[dateIndex % selectedTheme.dateRowColors.size]
                                            val dayMemberBals = dateMemberOpeningMap[dateStr] ?: openingBalancesMap
                                            val dayOpBal = if (selectedNames.isEmpty() || ALL_OPTION in selectedNames) {
                                                dayMemberBals.values.sum()
                                            } else {
                                                selectedNames.sumOf { name -> dayMemberBals[name] ?: 0.0 }
                                            }
                                            item(key = "ld_header_$dateStr") {
                                                LedgerGroupHeaderRow(
                                                    title = "📅 $dateStr",
                                                    totalText = "Op. Bal: ₹${formatCurrency(dayOpBal)}",
                                                    bgColor = dateHeaderBg,
                                                    accentColor = selectedTheme.accentColor,
                                                    isDark = selectedTheme.isDark
                                                )
                                            }
                                            itemsIndexed(
                                                items = mealsForDate,
                                                key = { _, meal -> "ld_${meal.id}" }
                                            ) { index, meal ->
                                                val rowTint = when {
                                                    selectedTheme.isDark -> if (index % 2 == 0) dateRowBg else Color(0xFF1E293B)
                                                    selectedTheme.useBlackText -> if (index % 2 == 0) Color(0xFFE0F2FE) else Color(0xFFF0F9FF)
                                                    selectedTheme.isMinimal -> if (index % 2 == 0) Color.White else Color(0xFFF8FAFC)
                                                    else -> if (index % 2 == 0) dateRowBg else Color.White
                                                }
                                                val runningBal = runningBalancesMap[meal.id] ?: 0.0
                                                UnifiedLedgerRow(
                                                    meal = meal,
                                                    runningBalance = runningBal,
                                                    showDate = false,
                                                    showAccount = true,
                                                    rowBackground = rowTint,
                                                    isDark = selectedTheme.isDark,
                                                    useBlackText = selectedTheme.useBlackText,
                                                    onShowFullDescription = showFullDescription,
                                                    onLongClick = { targetMeal -> selectedMealForAction = targetMeal }
                                                )
                                                Divider(
                                                    color = if (selectedTheme.isDark) Color(0xFF334155).copy(alpha = 0.65f) else Color.LightGray.copy(alpha = 0.55f),
                                                    thickness = 0.5.dp
                                                )
                                            }
                                        }
                                        if (accountsWithNoTransactions.isNotEmpty()) {
                                            item(key = "ld_no_tx_accounts") {
                                                NoTransactionsAccountsCard(
                                                    title = "🏦 Other Accounts Closing Balances:",
                                                    accounts = accountsWithNoTransactions,
                                                    openingBalancesMap = openingBalancesMap,
                                                    isDark = selectedTheme.isDark
                                                )
                                            }
                                        }
                                    }

                                    SummaryReportMode.ACCOUNT_LEDGER -> {
                                        val relevantAccounts = if (selectedNames.isEmpty() || ALL_OPTION in selectedNames) {
                                            (personalMembers.map { it.name } + filteredMeals.map { it.name }).distinct().sorted()
                                        } else {
                                            selectedNames.toList().sorted()
                                        }
                                        relevantAccounts.forEachIndexed { accIndex, nameHeader ->
                                            val mealsInGroup = filteredMeals.filter { it.name == nameHeader }
                                            val openBal = openingBalancesMap[nameHeader] ?: 0.0
                                            val closingBal = if (mealsInGroup.isNotEmpty()) {
                                                runningBalancesMap[mealsInGroup.last().id] ?: openBal
                                            } else {
                                                openBal
                                            }
                                            val isExpanded = nameHeader in expandedAccounts
                                            val accHeaderBg = selectedTheme.dateHeaderBgColors[accIndex % selectedTheme.dateHeaderBgColors.size]
                                            val accRowBg = selectedTheme.dateRowColors[accIndex % selectedTheme.dateRowColors.size]

                                            item(key = "la_header_$nameHeader") {
                                                LedgerGroupHeaderRow(
                                                    title = "👤 $nameHeader",
                                                    totalText = "Closing: ₹${formatCurrency(closingBal)}",
                                                    bgColor = accHeaderBg,
                                                    accentColor = selectedTheme.accentColor,
                                                    isDark = selectedTheme.isDark,
                                                    isExpandable = mealsInGroup.isNotEmpty(),
                                                    isExpanded = isExpanded,
                                                    onToggleExpand = {
                                                        expandedAccounts = if (isExpanded) {
                                                            expandedAccounts - nameHeader
                                                        } else {
                                                            expandedAccounts + nameHeader
                                                        }
                                                    }
                                                )
                                            }

                                            if (isExpanded && mealsInGroup.isNotEmpty()) {
                                                item(key = "la_op_$nameHeader") {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(
                                                                if (selectedTheme.isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC)
                                                            )
                                                            .padding(horizontal = 12.dp, vertical = 4.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "Opening Balance",
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (selectedTheme.isDark) Color(0xFF94A3B8) else Color(0xFF475569)
                                                        )
                                                        Text(
                                                            text = "₹${formatCurrency(openBal)}",
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (openBal >= 0.0) {
                                                                if (selectedTheme.isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
                                                            } else {
                                                                if (selectedTheme.isDark) Color(0xFFFB7185) else Color(0xFFC62828)
                                                            }
                                                        )
                                                    }
                                                    Divider(
                                                        color = if (selectedTheme.isDark) Color(0xFF334155).copy(alpha = 0.55f) else Color(0xFFE2E8F0),
                                                        thickness = 0.5.dp
                                                    )
                                                }
                                                itemsIndexed(
                                                    items = mealsInGroup,
                                                    key = { _, meal -> "la_${meal.id}" }
                                                ) { index, meal ->
                                                    val rowTint = when {
                                                        selectedTheme.isDark -> if (index % 2 == 0) accRowBg else Color(0xFF1E293B)
                                                        selectedTheme.useBlackText -> if (index % 2 == 0) Color(0xFFE0F2FE) else Color(0xFFF0F9FF)
                                                        selectedTheme.isMinimal -> if (index % 2 == 0) Color.White else Color(0xFFF8FAFC)
                                                        else -> if (index % 2 == 0) accRowBg else Color.White
                                                    }
                                                    val runningBal = runningBalancesMap[meal.id] ?: 0.0
                                                    UnifiedLedgerRow(
                                                        meal = meal,
                                                        runningBalance = runningBal,
                                                        showDate = true,
                                                        showAccount = false,
                                                        rowBackground = rowTint,
                                                        isDark = selectedTheme.isDark,
                                                        useBlackText = selectedTheme.useBlackText,
                                                        onShowFullDescription = showFullDescription,
                                                        onLongClick = { targetMeal -> selectedMealForAction = targetMeal }
                                                    )
                                                    Divider(
                                                        color = if (selectedTheme.isDark) Color(0xFF334155).copy(alpha = 0.65f) else Color.LightGray.copy(alpha = 0.55f),
                                                        thickness = 0.5.dp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Animated Total Footer Row (above + Add Exp for all report views)
                        AnimatedVisibility(
                            visible = filteredMeals.isNotEmpty() || (reportMode != SummaryReportMode.SUMMARY && accountsWithNoTransactions.isNotEmpty()),
                            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
                        ) {
                            if (reportMode == SummaryReportMode.SUMMARY) {
                                TableTotalRow(
                                    totalInflow = totalFilteredInflow,
                                    totalOutflow = totalFilteredOutflow,
                                    totalFilteredAmount = totalFilteredAmount,
                                    closingBalance = summaryClosingBalance,
                                    isDark = selectedTheme.isDark
                                )
                            } else {
                                LedgerTotalRow(
                                    totalInflow = totalFilteredInflow,
                                    totalOutflow = totalFilteredOutflow,
                                    totalBalance = totalLedgerBalance,
                                    isDark = selectedTheme.isDark
                                )
                            }
                        }

                        Divider(
                            color = if (selectedTheme.isDark) Color(0xFF334155) else Color(0xFFE2E8F0),
                            thickness = 0.7.dp
                        )

                        // Slim Bottom Action Strip (Hint + Add Exp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (selectedTheme.isDark) {
                                        Brush.horizontalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B)))
                                    } else {
                                        Brush.horizontalGradient(listOf(Color(0xFFFDF2F8), Color(0xFFEFF6FF)))
                                    }
                                )
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Long-press entry to edit / delete",
                                fontSize = 10.sp,
                                color = if (selectedTheme.isDark) Color(0xFF94A3B8) else Color(0xFF64748B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFEA580C),
                                elevation = 2.dp,
                                modifier = Modifier
                                    .height(32.dp)
                                    .clickable {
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
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add Exp", tint = Color.White, modifier = Modifier.size(15.dp))
                                    Text("Add Exp", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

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

                // Color Theme Picker Dialog
                if (showThemePicker) {
                    SummaryThemePickerDialog(
                        selectedTheme = selectedTheme,
                        onSelectTheme = { theme ->
                            selectedTheme = theme
                            summaryPrefs.edit { putString("summary_color_theme", theme.name) }
                            showThemePicker = false
                        },
                        onDismiss = { showThemePicker = false }
                    )
                }

                // Quick Single-Date Calendar Picker Dialog
                DateDialog(quickDateDialogState, "Select Date") { selectedDate ->
                    val dateStr = formatDate(selectedDate.toDate())
                    fromDate = dateStr
                    toDate = dateStr
                }

                // Custom From / To Date Picker Dialogs
                DateDialog(fromDateDialogState, "Select From Date") { selectedDate ->
                    fromDate = formatDate(selectedDate.toDate())
                }
                DateDialog(toDateDialogState, "Select To Date") { selectedDate ->
                    toDate = formatDate(selectedDate.toDate())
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
    }
}

// --- Styled Components ---

@Composable
private fun TableHeaderRow(
    headerColors: List<Color>,
    headerTextColor: Color = Color.White
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.horizontalGradient(headerColors))
            .padding(vertical = 8.dp, horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Transaction Details",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = headerTextColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.35f)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "Amount (₹)",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = headerTextColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.weight(0.8f)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Balance (₹)",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = headerTextColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.weight(0.85f)
        )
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
private fun DateGroupHeaderRow(
    dateStr: String,
    openingBalance: Double,
    dayTotal: Double,
    showTotal: Boolean,
    onToggleTotal: () -> Unit,
    headerBgColor: Color,
    accentColor: Color,
    isDark: Boolean = false
) {
    val displayDate = remember(dateStr) {
        runCatching {
            val parsed = LocalDate.parse(dateStr)
            parsed.format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.getDefault()))
        }.getOrDefault(dateStr)
    }
    val animatedBg by animateColorAsState(headerBgColor, tween(250), label = "dateHeaderBg")
    val isPositive = dayTotal >= 0.0
    val isOpPositive = openingBalance >= 0.0
    val opFg = if (isOpPositive) {
        if (isDark) Color(0xFF4ADE80) else Color(0xFF047857)
    } else {
        if (isDark) Color(0xFFFB7185) else Color(0xFFBE123C)
    }
    val totalBg = when {
        isDark && isPositive -> Color(0xFF064E3B)
        isDark -> Color(0xFF1E1B4B)
        isPositive -> Color(0xFFD1FAE5)
        else -> Color(0xFFFEF3C7)
    }
    val totalBorder = when {
        isDark && isPositive -> Color(0xFF34D399).copy(alpha = 0.65f)
        isDark -> Color(0xFF818CF8).copy(alpha = 0.65f)
        isPositive -> Color(0xFF10B981).copy(alpha = 0.65f)
        else -> Color(0xFFF59E0B).copy(alpha = 0.7f)
    }
    val totalFg = when {
        isDark && isPositive -> Color(0xFF4ADE80)
        isDark -> Color(0xFFFBBF24)
        isPositive -> Color(0xFF047857)
        else -> Color(0xFF9A3412)
    }
    val formattedTotal = "${if (isPositive) "+" else "-"}₹${formatCurrency(abs(dayTotal))}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(animatedBg)
            .border(
                width = 0.5.dp,
                color = if (isDark) Color(0xFF334155).copy(alpha = 0.75f) else Color(0xFFCBD5E1).copy(alpha = 0.6f)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Default.DateRange,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = displayDate,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Op: ₹${formatCurrency(openingBalance)}",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = opFg,
                maxLines = 1,
                softWrap = false
            )

            // Tiny toggle icon on the right side of the date — tap to reveal/hide live filtered day total
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (showTotal) totalBg else if (isDark) Color(0xFF334155).copy(alpha = 0.8f) else Color.White.copy(alpha = 0.85f),
                border = BorderStroke(
                    width = 0.8.dp,
                    color = if (showTotal) totalBorder else accentColor.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onToggleTotal() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = if (showTotal) 7.dp else 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (showTotal) {
                        Text(
                            text = formattedTotal,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = totalFg,
                            maxLines = 1
                        )
                    } else {
                        Text(
                            text = "∑",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryThemePickerDialog(
    selectedTheme: SummaryColorTheme,
    onSelectTheme: (SummaryColorTheme) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null,
                    tint = Color(0xFFBE185D),
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Choose Color Theme",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryColorTheme.entries.forEach { theme ->
                    val isSelected = theme == selectedTheme
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) Color(0xFFF0F9FF) else Color(0xFFF8FAFC),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 0.8.dp,
                            color = if (isSelected) theme.accentColor else Color(0xFFCBD5E1)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectTheme(theme) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = theme.label,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = Color(0xFF0F172A)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    theme.dateHeaderBgColors.forEach { swatch ->
                                        Box(
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                                .border(0.6.dp, Color(0xFF94A3B8), CircleShape)
                                        )
                                    }
                                }
                            }
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(theme.accentColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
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

@Composable
private fun MealRow(
    meal: Meal1,
    runningBalance: Double,
    rowBackground: Color,
    dividerColor: Color = Color(0xFFE2E8F0),
    showDivider: Boolean = true,
    isDark: Boolean = false,
    useBlackText: Boolean = false,
    isMinimal: Boolean = false,
    onRemarkClick: (String) -> Unit = {},
    onLongClick: (Meal1) -> Unit
) {
    val signedAmount = signedTransactionAmount(meal)
    val isInflow = signedAmount >= 0
    val isReceipt = meal.item.startsWith("Receipt", ignoreCase = true) || meal.item.equals("Deposit", ignoreCase = true)
    val isTransferIn = meal.item.equals("Transfer In", ignoreCase = true)
    val isTransferOut = meal.item.equals("Transfer Out", ignoreCase = true)

    val badgeIcon = when {
        isReceipt -> Icons.Default.ArrowDownward
        isTransferIn || isTransferOut -> Icons.Default.SwapHoriz
        else -> Icons.Default.ArrowUpward
    }
    val badgeColor = when {
        useBlackText -> Color.Black
        isMinimal -> when {
            isReceipt -> Color(0xFF166534)
            isTransferIn || isTransferOut -> Color(0xFF334155)
            else -> Color(0xFF991B1B)
        }
        isReceipt -> if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
        isTransferIn -> if (isDark) Color(0xFF38BDF8) else Color(0xFF0369A1)
        isTransferOut -> if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
        else -> if (isDark) Color(0xFFFB7185) else Color(0xFFBE123C)
    }
    val badgeBg = when {
        useBlackText -> Color(0xFFBAE6FD)
        isMinimal -> Color(0xFFF1F5F9)
        isReceipt -> if (isDark) Color(0xFF14532D).copy(alpha = 0.65f) else Color(0xFFDCFCE7)
        isTransferIn -> if (isDark) Color(0xFF0C4A6E).copy(alpha = 0.65f) else Color(0xFFE0F2FE)
        isTransferOut -> if (isDark) Color(0xFF78350F).copy(alpha = 0.65f) else Color(0xFFFEF3C7)
        else -> if (isDark) Color(0xFF881337).copy(alpha = 0.65f) else Color(0xFFFFE4E6)
    }

    val formattedPrice = if (isInflow) {
        "+₹${formatCurrency(signedAmount)}"
    } else {
        "-₹${formatCurrency(abs(signedAmount))}"
    }
    val animatedRowBg by animateColorAsState(rowBackground, tween(250), label = "mealRowBg")
    var showRemarkPopup by remember(meal.id) { mutableStateOf(false) }

    LaunchedEffect(showRemarkPopup) {
        if (showRemarkPopup) {
            delay(3500L)
            showRemarkPopup = false
        }
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        if (showRemarkPopup && meal.expenditure.isNotBlank()) {
            Popup(
                popupPositionProvider = AboveAnchorPopupPositionProvider,
                onDismissRequest = { showRemarkPopup = false },
                properties = PopupProperties(
                    focusable = false,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true
                )
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFDDD6FE),
                    border = BorderStroke(1.dp, Color(0xFFA78BFA)),
                    elevation = 6.dp,
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .clickable { showRemarkPopup = false }
                ) {
                    Text(
                        text = meal.expenditure,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1E3A8A),
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(animatedRowBg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = {
                            if (meal.expenditure.isNotBlank()) {
                                showRemarkPopup = !showRemarkPopup
                            }
                        },
                        onLongClick = { onLongClick(meal) }
                    )
                    .padding(vertical = 6.dp, horizontal = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
            // Line 1: Full-width Category + Personal Account on one single line
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = meal.item,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        useBlackText -> Color.Black
                        isDark -> Color(0xFFF1F5F9)
                        else -> Color(0xFF0F172A)
                    },
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = when {
                        useBlackText -> Color(0xFFDBEAFE)
                        isDark -> Color(0xFF1E293B)
                        else -> Color.White.copy(alpha = 0.78f)
                    },
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = meal.name,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = when {
                            useBlackText -> Color.Black
                            isDark -> Color(0xFFCBD5E1)
                            else -> Color(0xFF475569)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }

            // Line 2: 3-column aligned Remark | Amount | Balance
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.35f)
                        .padding(start = 31.dp)
                ) {
                    if (meal.expenditure.isNotBlank()) {
                        Text(
                            text = meal.expenditure,
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            color = when {
                                useBlackText -> Color.Black
                                isDark -> Color(0xFFCBD5E1)
                                else -> Color(0xFF334155)
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = formattedPrice,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = badgeColor,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(0.8f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "₹${formatCurrency(runningBalance)}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        useBlackText -> Color.Black
                        runningBalance >= 0.0 -> if (isDark) Color(0xFF60A5FA) else Color(0xFF1565C0)
                        else -> if (isDark) Color(0xFFFB7185) else Color(0xFFC62828)
                    },
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(0.85f)
                )
            }
        }
        if (showDivider) {
            Divider(color = dividerColor, thickness = 0.6.dp)
        }
    }
    }
}

private object AboveAnchorPopupPositionProvider : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val margin = 16
        val gap = 8
        val x = (anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2)
            .coerceIn(margin, (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin))
        val aboveY = anchorBounds.top - popupContentSize.height - gap
        val y = if (aboveY >= margin) {
            aboveY
        } else {
            (anchorBounds.bottom + gap).coerceAtMost((windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin))
        }
        return IntOffset(x, y)
    }
}

@Composable
private fun TableTotalRow(
    totalInflow: Double,
    totalOutflow: Double,
    totalFilteredAmount: Double,
    closingBalance: Double,
    isDark: Boolean = false
) {
    val isPositive = totalFilteredAmount >= 0
    val bgColor by animateColorAsState(
        targetValue = when {
            isDark && isPositive -> Color(0xFF064E3B)
            isDark -> Color(0xFF7F1D1D)
            isPositive -> Color(0xFFDCFCE7)
            else -> Color(0xFFFEE2E2)
        },
        animationSpec = tween(220),
        label = "totalBg"
    )
    val inflowColor = if (isDark) Color(0xFF6EE7B7) else Color(0xFF15803D)
    val outflowColor = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
    val balanceColor = when {
        closingBalance >= 0.0 -> if (isDark) Color(0xFF93C5FD) else Color(0xFF1565C0)
        else -> if (isDark) Color(0xFFFCA5A5) else Color(0xFFC62828)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .padding(vertical = 8.dp, horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(2.15f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Total",
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "In: ₹${formatCurrency(totalInflow)}",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = inflowColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Out: ₹${formatCurrency(totalOutflow)}",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = outflowColor,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "₹${formatCurrency(closingBalance)}",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = balanceColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.85f)
        )
    }
}

@Composable
private fun ReportMoreMenuButton(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    selectedMode: SummaryReportMode,
    onSelectMode: (SummaryReportMode) -> Unit,
    showFromToRange: Boolean,
    onToggleFromToRange: () -> Unit,
    onOpenWeeklySummary: () -> Unit,
    selectedThemeLabel: String,
    onOpenThemePicker: () -> Unit,
    onOpenCalculator: () -> Unit,
    onExportPdf: () -> Unit,
    onExportExcel: () -> Unit
) {
    Box {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (expanded) Color(0xFFDBEAFE) else Color.White.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, if (expanded) Color(0xFF2563EB) else Color(0xFFCBD5E1)),
            elevation = if (expanded) 2.dp else 0.dp,
            modifier = Modifier
                .size(34.dp)
                .clickable { onExpandedChange(true) }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "More report options",
                    tint = Color(0xFF0F172A),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        androidx.compose.material3.DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            shape = RoundedCornerShape(14.dp),
            containerColor = Color.White,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.widthIn(min = 228.dp)
        ) {
            MenuSectionLabel("REPORT VIEW")
            SummaryReportMode.entries.forEach { mode ->
                MenuActionRow(
                    icon = mode.icon,
                    iconTint = mode.accentColor,
                    iconBg = mode.accentColor.copy(alpha = 0.12f),
                    title = mode.title,
                    subtitle = mode.subtitle,
                    checked = selectedMode == mode,
                    onClick = { onSelectMode(mode) }
                )
            }

            HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 0.7.dp, modifier = Modifier.padding(vertical = 3.dp))
            MenuSectionLabel("DATE RANGE")
            MenuActionRow(
                icon = Icons.Default.DateRange,
                iconTint = Color(0xFF0284C7),
                iconBg = Color(0xFFE0F2FE),
                title = "From / To Dates",
                subtitle = if (showFromToRange) "Hide custom date pickers" else "Show custom date pickers",
                checked = showFromToRange,
                onClick = onToggleFromToRange
            )
            MenuActionRow(
                icon = Icons.Outlined.CalendarMonth,
                iconTint = Color(0xFF1D4ED8),
                iconBg = Color(0xFFDBEAFE),
                title = "Weekly Summary",
                subtitle = "Week-by-week totals",
                onClick = onOpenWeeklySummary
            )

            HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 0.7.dp, modifier = Modifier.padding(vertical = 3.dp))
            MenuSectionLabel("TOOLS & EXPORT")
            MenuActionRow(
                icon = Icons.Default.Palette,
                iconTint = Color(0xFFBE185D),
                iconBg = Color(0xFFFDF2F8),
                title = "Color Theme",
                subtitle = selectedThemeLabel,
                onClick = onOpenThemePicker
            )
            MenuActionRow(
                icon = Icons.Default.Calculate,
                iconTint = Color(0xFF4338CA),
                iconBg = Color(0xFFEEF2FF),
                title = "Calculator",
                subtitle = "Quick floating calculator",
                onClick = onOpenCalculator
            )
            MenuActionRow(
                icon = Icons.Default.PictureAsPdf,
                iconTint = Color(0xFFE11D48),
                iconBg = Color(0xFFFFE4E6),
                title = "Export PDF",
                subtitle = "Formatted report",
                onClick = onExportPdf
            )
            MenuActionRow(
                icon = Icons.Default.TableChart,
                iconTint = Color(0xFF059669),
                iconBg = Color(0xFFD1FAE5),
                title = "Export Excel",
                subtitle = "Spreadsheet CSV",
                onClick = onExportExcel
            )
        }
    }
}

@Composable
private fun MenuSectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.ExtraBold,
        color = Color(0xFF64748B),
        letterSpacing = 0.6.sp,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
    )
}

@Composable
private fun MenuActionRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    checked: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (checked) iconTint.copy(alpha = 0.06f) else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = if (checked) FontWeight.Bold else FontWeight.SemiBold,
                color = Color(0xFF0F172A),
                maxLines = 1
            )
            Text(
                text = subtitle,
                fontSize = 9.5.sp,
                color = Color(0xFF64748B),
                maxLines = 1
            )
        }
        if (checked) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Active",
                tint = iconTint,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun LedgerTableHeaderRow(
    headerColors: List<Color>,
    headerTextColor: Color,
    showDateSubtitle: Boolean,
    leftSubtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.horizontalGradient(headerColors))
            .padding(vertical = 8.dp, horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1.3f)) {
            Text(
                text = "Category / Item",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = headerTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = leftSubtitle,
                fontSize = 9.5.sp,
                color = headerTextColor.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.weight(0.85f), horizontalAlignment = Alignment.End) {
            Text(
                text = "Amount (₹)",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = headerTextColor,
                maxLines = 1,
                softWrap = false
            )
            if (showDateSubtitle) {
                Text(
                    text = "Date",
                    fontSize = 9.5.sp,
                    color = headerTextColor.copy(alpha = 0.85f),
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(0.9f), horizontalAlignment = Alignment.End) {
            Text(
                text = "Balance (₹)",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = headerTextColor,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "Running",
                fontSize = 9.5.sp,
                color = headerTextColor.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LedgerGroupHeaderRow(
    title: String,
    totalText: String,
    bgColor: Color,
    accentColor: Color,
    isDark: Boolean,
    isExpandable: Boolean = false,
    isExpanded: Boolean = false,
    onToggleExpand: () -> Unit = {}
) {
    val arrowRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = tween(200),
        label = "ledgerHeaderArrow"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .border(
                width = 0.5.dp,
                color = if (isDark) Color(0xFF334155).copy(alpha = 0.75f) else Color(0xFFCBD5E1).copy(alpha = 0.6f)
            )
            .clickable(enabled = isExpandable) { onToggleExpand() }
            .padding(vertical = if (isExpandable) 7.dp else 5.dp, horizontal = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = totalText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1,
                softWrap = false
            )
            if (isExpandable) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Collapse account" else "Expand account",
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
private fun UnifiedLedgerRow(
    meal: Meal1,
    runningBalance: Double,
    showDate: Boolean,
    showAccount: Boolean,
    rowBackground: Color,
    isDark: Boolean,
    useBlackText: Boolean,
    onShowFullDescription: (String) -> Unit,
    onLongClick: (Meal1) -> Unit
) {
    val formattedDate = formatDate(meal.date)
    val isReceipt = meal.item.startsWith("Receipt", ignoreCase = true) || meal.item.equals("Deposit", ignoreCase = true)
    val isTransferIn = meal.item.equals("Transfer In", ignoreCase = true)
    val isTransferOut = meal.item.equals("Transfer Out", ignoreCase = true)

    val (natureLabel, natureColor, prefix) = when {
        useBlackText -> Triple(
            when {
                isReceipt -> "Credit / Receipt"
                isTransferIn -> "Transfer In"
                isTransferOut -> "Transfer Out"
                else -> "Debit / Expense"
            },
            Color.Black,
            if (isReceipt || isTransferIn) "+" else "-"
        )
        isReceipt -> Triple("Credit / Receipt 🟢", if (isDark) Color(0xFF4ADE80) else Color(0xFF2E7D32), "+")
        isTransferIn -> Triple("Transfer In 📥", if (isDark) Color(0xFF38BDF8) else Color(0xFF0288D1), "+")
        isTransferOut -> Triple("Transfer Out 📤", if (isDark) Color(0xFFFBBF24) else Color(0xFFE65100), "-")
        else -> Triple("Debit / Expense 🔴", if (isDark) Color(0xFFFB7185) else Color(0xFFC62828), "-")
    }
    val displayAmount = formatCurrency(abs(meal.price))
    val itemColor = when {
        useBlackText -> Color.Black
        isDark -> Color(0xFF93C5FD)
        else -> Color(0xFF1565C0)
    }
    val accountColor = when {
        useBlackText -> Color.Black
        isDark -> Color(0xFFD8B4FE)
        else -> Color(0xFF6A1B9A)
    }
    val balanceColor = when {
        useBlackText -> Color.Black
        runningBalance >= 0 -> if (isDark) Color(0xFF60A5FA) else Color(0xFF1565C0)
        else -> if (isDark) Color(0xFFFB7185) else Color(0xFFC62828)
    }

    var isItemTruncated by remember(meal.id, meal.item) { mutableStateOf(false) }
    var isAccountTruncated by remember(meal.id, meal.name, showAccount) { mutableStateOf(false) }
    val isAnyTruncated = isItemTruncated || (showAccount && isAccountTruncated)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBackground)
            .combinedClickable(
                onClick = {
                    if (isAnyTruncated) {
                        val fullText = buildString {
                            append(meal.item)
                            if (meal.expenditure.isNotBlank()) {
                                append(" — ")
                                append(meal.expenditure)
                            }
                            if (showAccount && isAccountTruncated) {
                                append(" (${meal.name})")
                            }
                        }
                        onShowFullDescription(fullText)
                    }
                },
                onLongClick = { onLongClick(meal) }
            )
            .padding(vertical = 7.dp, horizontal = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1.3f)) {
                Text(
                    text = meal.item,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = itemColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { isItemTruncated = it.hasVisualOverflow }
                )
                Spacer(modifier = Modifier.height(1.dp))
                if (showAccount) {
                    Text(
                        text = "👤 ${meal.name}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accountColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { isAccountTruncated = it.hasVisualOverflow }
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                }
                Text(
                    text = natureLabel,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = natureColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(0.85f), horizontalAlignment = Alignment.End) {
                Text(
                    text = "$prefix₹$displayAmount",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = natureColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                if (showDate) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formattedDate,
                        fontSize = 9.5.sp,
                        color = if (isDark) Color(0xFF94A3B8) else Color.Gray,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(0.9f), horizontalAlignment = Alignment.End) {
                Text(
                    text = "₹${formatCurrency(runningBalance)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = balanceColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (meal.expenditure.isNotBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = meal.expenditure,
                fontSize = 11.sp,
                lineHeight = 14.5.sp,
                color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun LedgerTotalRow(
    totalInflow: Double,
    totalOutflow: Double,
    totalBalance: Double,
    isDark: Boolean
) {
    val inflowColor = if (isDark) Color(0xFF6EE7B7) else Color(0xFF15803D)
    val outflowColor = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
    val balanceColor = when {
        totalBalance >= 0.0 -> if (isDark) Color(0xFF93C5FD) else Color(0xFF1565C0)
        else -> if (isDark) Color(0xFFFCA5A5) else Color(0xFFC62828)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDark) Color(0xFF064E3B) else Color(0xFFE0F2F1))
            .padding(vertical = 8.dp, horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(2.1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Total",
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isDark) Color(0xFFECFDF5) else Color(0xFF004D40),
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "In: ₹${formatCurrency(totalInflow)}",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = inflowColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Out: ₹${formatCurrency(totalOutflow)}",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = outflowColor,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "₹${formatCurrency(totalBalance)}",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = balanceColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.9f)
        )
    }
}

@Composable
private fun NoTransactionsAccountsCard(
    title: String,
    accounts: List<String>,
    openingBalancesMap: Map<String, Double>,
    isDark: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isDark) Color(0xFF1E293B) else Color(0xFFEFEBE9))
            .padding(10.dp)
    ) {
        Text(
            text = title,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (isDark) Color(0xFFE2E8F0) else Color(0xFF4E342E)
        )
        Spacer(modifier = Modifier.height(4.dp))
        accounts.forEach { accName ->
            val openBal = openingBalancesMap[accName] ?: 0.0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp, horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "👤 $accName",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF4E342E)
                )
                Text(
                    text = "Closing: ₹${formatCurrency(openBal)}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (openBal >= 0) {
                        if (isDark) Color(0xFF4ADE80) else Color(0xFF2E7D32)
                    } else {
                        if (isDark) Color(0xFFFB7185) else Color(0xFFC62828)
                    }
                )
            }
        }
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
    quickDateDialogState: MaterialDialogState,
    showFromToRange: Boolean,
    onHideFromToRange: () -> Unit,
    fromDateDialogState: MaterialDialogState,
    toDateDialogState: MaterialDialogState,
    onResetDates: () -> Unit
) {
    var isSearchExpanded by remember { mutableStateOf(false) }
    val showSearchBar = isSearchExpanded || searchQuery.isNotEmpty()
    val isSingleDateSelected = fromDate.isNotEmpty() && fromDate == toDate

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Row 1: Animated Segmented Date Tabs (Day | Week | Month | Year | All)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFF1F5F9))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            SummaryDateTab.entries.forEach { tab ->
                val isSelected = activeDateTab == tab
                val tabBg by animateColorAsState(
                    targetValue = if (isSelected) Color(0xFF1D4ED8) else Color.Transparent,
                    animationSpec = tween(200),
                    label = "summaryTabBg"
                )
                val tabFg by animateColorAsState(
                    targetValue = if (isSelected) Color.White else Color(0xFF334155),
                    animationSpec = tween(200),
                    label = "summaryTabFg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(tabBg)
                        .clickable { onSelectDateTab(tab) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = tabFg,
                        maxLines = 1
                    )
                }
            }
        }

        // Row 2: Name | Item | Type + Quick Date + Search Icon + Reset (No From/To!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MultiSelectDropdownFilter(
                label = "Name",
                selectedValues = selectedNames,
                options = uniqueNames,
                onValuesSelected = onNamesSelected,
                modifier = Modifier.weight(1f),
                accentColor = Color(0xFF2563EB),
                chipBackgroundColor = Color(0xFFEFF6FF)
            )

            MultiSelectDropdownFilter(
                label = "Item",
                selectedValues = selectedItems,
                options = uniqueItems,
                onValuesSelected = onItemsSelected,
                modifier = Modifier.weight(1f),
                accentColor = Color(0xFF7C3AED),
                chipBackgroundColor = Color(0xFFF5F3FF)
            )

            MultiSelectDropdownFilter(
                label = "Type",
                selectedValues = selectedTypes,
                options = transactionTypeOptions,
                onValuesSelected = onTypesSelected,
                modifier = Modifier.weight(1f),
                accentColor = Color(0xFFDB2777),
                chipBackgroundColor = Color(0xFFFDF2F8)
            )

            // Quick Single-Date Calendar Icon Button
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isSingleDateSelected) Color(0xFF1D4ED8) else Color(0xFFE0F2FE),
                border = BorderStroke(1.dp, if (isSingleDateSelected) Color(0xFF1E3A8A) else Color(0xFF38BDF8)),
                modifier = Modifier
                    .size(32.dp)
                    .clickable { quickDateDialogState.show() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = "Pick Date",
                        modifier = Modifier.size(16.dp),
                        tint = if (isSingleDateSelected) Color.White else Color(0xFF0369A1)
                    )
                }
            }

            // Search Magnifier Icon Button
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (showSearchBar) Color(0xFF6D28D9) else Color(0xFFEDE9FE),
                border = BorderStroke(1.dp, if (showSearchBar) Color(0xFF5B21B6) else Color(0xFFA78BFA)),
                modifier = Modifier
                    .size(32.dp)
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

            // Reset Icon Button
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFFFF1F2),
                border = BorderStroke(1.dp, Color(0xFFFB7185)),
                modifier = Modifier
                    .size(32.dp)
                    .clickable {
                        onResetDates()
                        onNamesSelected(setOf(ALL_OPTION))
                        onItemsSelected(setOf(ALL_OPTION))
                        onTypesSelected(setOf("Expenditure", "Receipt"))
                        onSearchQueryChange("")
                        isSearchExpanded = false
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reset filters",
                        modifier = Modifier.size(16.dp),
                        tint = Color(0xFFBE123C)
                    )
                }
            }
        }

        // Optional Expandable Custom From / To Date Pickers (toggled from 3-dot menu)
        AnimatedVisibility(
            visible = showFromToRange,
            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFECFDF5),
                    border = BorderStroke(0.8.dp, Color(0xFF6EE7B7)),
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clickable { fromDateDialogState.show() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (fromDate.isEmpty()) "From: Any" else "From: $fromDate",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF065F46),
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFECFDF5),
                    border = BorderStroke(0.8.dp, Color(0xFF6EE7B7)),
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clickable { toDateDialogState.show() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (toDate.isEmpty()) "To: Any" else "To: $toDate",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF065F46),
                            maxLines = 1
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF1F5F9),
                    border = BorderStroke(0.8.dp, Color(0xFFCBD5E1)),
                    modifier = Modifier
                        .size(32.dp)
                        .clickable { onHideFromToRange() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Hide From/To pickers",
                            tint = Color(0xFF475569),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // Subtle active date indicator when a specific date or custom range is picked (and From/To strip is hidden)
        AnimatedVisibility(
            visible = !showFromToRange && activeDateTab == null && (fromDate.isNotEmpty() || toDate.isNotEmpty()),
            enter = expandVertically(tween(180)) + fadeIn(tween(160)),
            exit = shrinkVertically(tween(140)) + fadeOut(tween(120))
        ) {
            val rangeLabel = if (fromDate == toDate) "Showing date: $fromDate" else "Showing range: $fromDate – $toDate"
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFEFF6FF),
                border = BorderStroke(0.6.dp, Color(0xFF93C5FD)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "📅 $rangeLabel",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1E3A8A)
                    )
                    Text(
                        text = "Reset",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1D4ED8),
                        modifier = Modifier.clickable { onResetDates() }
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
    }
}

@Composable
fun MultiSelectDropdownFilter(
    label: String,
    selectedValues: Set<String>,
    options: List<String>,
    onValuesSelected: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = Color(0xFF2563EB),
    chipBackgroundColor: Color = Color(0xFFEFF6FF)
) {
    var expanded by remember { mutableStateOf(false) }

    val actualOptions = remember(options) { options.filter { it != ALL_OPTION } }
    val selectedActuals = remember(selectedValues, actualOptions) {
        selectedValues.filter { it != ALL_OPTION && it in actualOptions }
    }
    val isAllSelected = remember(selectedValues, actualOptions) {
        ALL_OPTION in selectedValues || (actualOptions.isNotEmpty() && selectedValues.containsAll(actualOptions))
    }
    val isFiltered = !isAllSelected
    val selectedCount = if (isAllSelected) actualOptions.size else selectedActuals.size

    val chipLabel = remember(label, selectedActuals, isAllSelected) {
        if (isAllSelected) {
            "$label: All"
        } else {
            when (selectedActuals.size) {
                0 -> "$label: 0"
                1 -> selectedActuals.first()
                else -> "$label (${selectedActuals.size})"
            }
        }
    }

    val chipBg by animateColorAsState(
        targetValue = if (expanded || isFiltered) accentColor.copy(alpha = 0.14f) else chipBackgroundColor,
        animationSpec = tween(180),
        label = "filterChipBg"
    )
    val chipBorderColor by animateColorAsState(
        targetValue = if (expanded || isFiltered) accentColor.copy(alpha = 0.65f) else accentColor.copy(alpha = 0.28f),
        animationSpec = tween(180),
        label = "filterChipBorder"
    )
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "filterArrowRotation"
    )

    Box(modifier = modifier.wrapContentSize(Alignment.TopStart)) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = chipBg,
            border = BorderStroke(1.dp, chipBorderColor),
            elevation = if (expanded) 2.dp else 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .clickable { expanded = !expanded }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 7.dp, end = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isFiltered) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                    }
                    Text(
                        text = chipLabel,
                        fontSize = 10.5.sp,
                        fontWeight = if (isFiltered) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isFiltered) accentColor else Color(0xFF1E293B),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier
                        .size(16.dp)
                        .rotate(arrowRotation),
                    tint = accentColor
                )
            }
        }

        androidx.compose.material3.DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(14.dp),
            containerColor = Color.White,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
            modifier = Modifier
                .widthIn(min = 168.dp, max = 236.dp)
                .heightIn(max = 276.dp)
        ) {
            // Compact themed header with count & quick All/Clear action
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
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                    if (actualOptions.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accentColor.copy(alpha = 0.14f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "$selectedCount/${actualOptions.size}",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                        }
                    }
                }
                Text(
                    text = if (isAllSelected) "Clear" else "Select all",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            if (isAllSelected) {
                                onValuesSelected(emptySet())
                            } else {
                                onValuesSelected((actualOptions + ALL_OPTION).toSet())
                            }
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }

            Divider(color = accentColor.copy(alpha = 0.14f), thickness = 0.6.dp)
            Spacer(modifier = Modifier.height(3.dp))

            options.forEachIndexed { index, option ->
                val isAllRow = option == ALL_OPTION
                val isItemChecked = if (isAllRow) {
                    isAllSelected
                } else {
                    isAllSelected || option in selectedValues
                }
                val rowBg by animateColorAsState(
                    targetValue = if (isItemChecked) accentColor.copy(alpha = 0.09f) else Color.Transparent,
                    animationSpec = tween(140),
                    label = "dropdownRowBg"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(rowBg)
                        .clickable {
                            if (isAllRow) {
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
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (isItemChecked) accentColor else Color.White)
                            .border(
                                width = 1.dp,
                                color = if (isItemChecked) accentColor else Color(0xFFCBD5E1),
                                shape = RoundedCornerShape(5.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isItemChecked) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                    Text(
                        text = option,
                        fontSize = 11.5.sp,
                        fontWeight = if (isItemChecked || isAllRow) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isItemChecked) Color(0xFF0F172A) else Color(0xFF334155),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (isAllRow && index < options.lastIndex) {
                    Divider(
                        color = Color(0xFFE2E8F0),
                        thickness = 0.6.dp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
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