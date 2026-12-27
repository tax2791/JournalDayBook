@file:OptIn(ExperimentalMaterial3Api::class)

package database

import android.content.Context
import android.widget.Toast
import androidx.core.content.edit
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kushal.mealapp.BannerAdView
import com.kushal.mealapp.GlobalCalculatorOverlay
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class CalendarDetailTab(val label: String) {
    ALL("All"),
    NOTES("Notes"),
    TRANSACTIONS("Transactions")
}

private data class DayMarkerInfo(
    val hasNotes: Boolean = false,
    val noteCount: Int = 0,
    val hasExpense: Boolean = false,
    val hasIncome: Boolean = false,
    val txCount: Int = 0,
    val expenseTotal: Double = 0.0,
    val incomeTotal: Double = 0.0
)

@Composable
fun CalendarScreen(
    viewModel: MealViewModel,
    onNavigateToAddExp: () -> Unit = {}
) {
    val context = LocalContext.current
    val allNotes by viewModel.allSmartNotes.collectAsState(initial = emptyList())
    val allMeals by viewModel.allMeals1.observeAsState(emptyList())
    val allMembers by viewModel.allMembers.collectAsState(initial = emptyList())

    val zoneId = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now() }
    var displayedMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    var activeTab by remember { mutableStateOf(CalendarDetailTab.ALL) }

    val prefs = remember(context) { context.getSharedPreferences("meal_prefs", Context.MODE_PRIVATE) }
    var calendarTextScale by remember {
        mutableFloatStateOf(prefs.getFloat("calendar_text_scale", 1.0f).coerceIn(0.8f, 1.4f))
    }

    fun updateCalendarTextScale(newScale: Float) {
        val clamped = ((newScale * 10f).roundToInt() / 10f).coerceIn(0.8f, 1.4f)
        calendarTextScale = clamped
        prefs.edit { putFloat("calendar_text_scale", clamped) }
    }

    // Note viewer / editor / delete / reminder dialog states
    var noteToViewId by remember { mutableStateOf<Long?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var noteToEdit by remember { mutableStateOf<SmartNote?>(null) }
    var noteToDelete by remember { mutableStateOf<SmartNote?>(null) }
    var noteForReminder by remember { mutableStateOf<SmartNote?>(null) }

    val defaultTags = remember { listOf("General", "Personal", "Work", "Urgent", "Finance", "Ideas") }
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }

    fun openNoteForSelectedDate() {
        noteToEdit = null
        showNoteDialog = true
    }

    fun openExpenseForSelectedDate() {
        val selectedDateStr = selectedDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
        context.getSharedPreferences("meal_prefs", Context.MODE_PRIVATE).edit {
            putString("last_selected_date", selectedDateStr)
        }
        onNavigateToAddExp()
    }

    // Exclude group-only member entries to match SummaryTable / Listwise personal ledger
    val groupOnlyNames = remember(allMembers) {
        val personalNames = allMembers.filter { it.type == "Personal Account" }.map { it.name }.toSet()
        allMembers.filter { it.type == "Group Member" }.map { it.name }.toSet() - personalNames
    }
    val personalMeals = remember(allMeals, groupOnlyNames) {
        allMeals.filter { it.name !in groupOnlyNames }
    }

    // Group notes and transactions by LocalDate
    val notesByDate = remember(allNotes, zoneId) {
        allNotes.groupBy { note ->
            note.date.toInstant().atZone(zoneId).toLocalDate()
        }
    }
    val mealsByDate = remember(personalMeals, zoneId) {
        personalMeals.groupBy { meal ->
            meal.date.toInstant().atZone(zoneId).toLocalDate()
        }
    }

    // Marker metadata per date for fast calendar dot rendering
    val markersByDate = remember(notesByDate, mealsByDate) {
        val allDates = notesByDate.keys + mealsByDate.keys
        allDates.associateWith { date ->
            val dayNotes = notesByDate[date].orEmpty()
            val dayMeals = mealsByDate[date].orEmpty()
            var exp = 0.0
            var inc = 0.0
            dayMeals.forEach { m ->
                val isInflow = m.item.startsWith("Receipt", ignoreCase = true) ||
                    m.item.equals("Deposit", ignoreCase = true) ||
                    m.item.equals("Transfer In", ignoreCase = true)
                if (isInflow && m.price >= 0) {
                    inc += abs(m.price)
                } else {
                    exp += abs(m.price)
                }
            }
            DayMarkerInfo(
                hasNotes = dayNotes.isNotEmpty(),
                noteCount = dayNotes.size,
                hasExpense = exp > 0.0 || dayMeals.any { m ->
                    !(m.item.startsWith("Receipt", ignoreCase = true) ||
                        m.item.equals("Deposit", ignoreCase = true) ||
                        m.item.equals("Transfer In", ignoreCase = true))
                },
                hasIncome = inc > 0.0,
                txCount = dayMeals.size,
                expenseTotal = exp,
                incomeTotal = inc
            )
        }
    }

    // Monthly aggregate totals for the displayed month
    val monthStats = remember(displayedMonth, markersByDate) {
        var noteCount = 0
        var totalExp = 0.0
        var totalInc = 0.0
        markersByDate.forEach { (date, info) ->
            if (YearMonth.from(date) == displayedMonth) {
                noteCount += info.noteCount
                totalExp += info.expenseTotal
                totalInc += info.incomeTotal
            }
        }
        Triple(noteCount, totalExp, totalInc)
    }

    val selectedNotes = remember(notesByDate, selectedDate) {
        notesByDate[selectedDate].orEmpty().sortedByDescending { it.createdTime }
    }
    val selectedMeals = remember(mealsByDate, selectedDate) {
        mealsByDate[selectedDate].orEmpty().sortedByDescending { it.id }
    }
    val selectedMarker = markersByDate[selectedDate] ?: DayMarkerInfo()

    val monthHeaderFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()) }
    val selectedDateFormatter = remember { DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.getDefault()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFFFDEFF6), Color(0xFFF6F5FF), Color(0xFFEAF4FF))
                )
            )
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            containerColor = Color.Transparent,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(
                                    Brush.linearGradient(listOf(Color(0xFF0284C7), Color(0xFF2563EB)))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Notes & Expense Calendar",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = "Tap any date for notes & transactions",
                                fontSize = 10.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }

                // Jump to Today pill
                val isViewingToday = displayedMonth == YearMonth.from(today) && selectedDate == today
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isViewingToday) Color(0xFF0F172A) else Color(0xFFE0F2FE),
                    border = BorderStroke(1.dp, if (isViewingToday) Color(0xFF0F172A) else Color(0xFFBAE6FD)),
                    modifier = Modifier.clickable {
                        displayedMonth = YearMonth.from(today)
                        selectedDate = today
                    }
                ) {
                    Text(
                        text = "Today",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isViewingToday) Color.White else Color(0xFF0369A1),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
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
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // ==================== CALENDAR CARD ====================
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.96f),
                    border = BorderStroke(
                        1.dp,
                        Brush.linearGradient(
                            listOf(Color(0xFFF9A8D4).copy(alpha = 0.7f), Color(0xFF93C5FD).copy(alpha = 0.7f))
                        )
                    ),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Gradient Month Header + Monthly Summary
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(listOf(Color(0xFF0F2942), Color(0xFF0284C7)))
                                )
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { displayedMonth = displayedMonth.minusMonths(1) },
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.16f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ChevronLeft,
                                        contentDescription = "Previous month",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                AnimatedContent(
                                    targetState = displayedMonth,
                                    transitionSpec = {
                                        val direction = if (targetState > initialState) 1 else -1
                                        (slideInHorizontally(tween(240)) { it / 3 * direction } + fadeIn(tween(240))) togetherWith
                                            (slideOutHorizontally(tween(200)) { -it / 3 * direction } + fadeOut(tween(180)))
                                    },
                                    label = "monthTitle"
                                ) { month ->
                                    Text(
                                        text = month.format(monthHeaderFormatter),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }

                                IconButton(
                                    onClick = { displayedMonth = displayedMonth.plusMonths(1) },
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.16f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Next month",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Monthly quick stats row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                MonthMiniStat("Notes", monthStats.first.toString(), Color(0xFFC4B5FD))
                                MonthMiniStat("Expense", "₹${formatCurrency(monthStats.second)}", Color(0xFFFDBA74))
                                MonthMiniStat("Receipt/In", "₹${formatCurrency(monthStats.third)}", Color(0xFF86EFAC))
                            }
                        }

                        // Weekday labels (Mon – Sun)
                        val dayLabels = remember { listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            dayLabels.forEach { label ->
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (label == "Sun") Color(0xFFDC2626) else Color(0xFF64748B),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Animated Month Grid (Compact spacing)
                        AnimatedContent(
                            targetState = displayedMonth,
                            transitionSpec = {
                                val direction = if (targetState > initialState) 1 else -1
                                (slideInHorizontally(tween(260)) { it / 2 * direction } + fadeIn(tween(220))) togetherWith
                                    (slideOutHorizontally(tween(220)) { -it / 2 * direction } + fadeOut(tween(160)))
                            },
                            label = "calendarGrid"
                        ) { month ->
                            val firstOfMonth = month.atDay(1)
                            val leadingEmptyCells = (firstOfMonth.dayOfWeek.value - DayOfWeek.MONDAY.value)
                            val daysInMonth = month.lengthOfMonth()
                            val totalCells = leadingEmptyCells + daysInMonth
                            val rows = (totalCells + 6) / 7

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                for (row in 0 until rows) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        for (col in 0 until 7) {
                                            val cellIndex = row * 7 + col
                                            val dayNumber = cellIndex - leadingEmptyCells + 1
                                            if (dayNumber in 1..daysInMonth) {
                                                val cellDate = month.atDay(dayNumber)
                                                val isSelected = cellDate == selectedDate
                                                val isTodayCell = cellDate == today
                                                val marker = markersByDate[cellDate]

                                                CalendarDayCell(
                                                    dayNumber = dayNumber,
                                                    isSelected = isSelected,
                                                    isToday = isTodayCell,
                                                    isSunday = col == 6,
                                                    marker = marker,
                                                    textScale = calendarTextScale,
                                                    onClick = { selectedDate = cellDate },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            } else {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Compact Legend + Calendar Text Size Controls Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF8FAFC))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LegendDotItem(Color(0xFF7C3AED), "Notes")
                                LegendDotItem(Color(0xFFEA580C), "Exp")
                                LegendDotItem(Color(0xFF16A34A), "Inc")
                            }

                            // A- / % / A+ Text Size Stepper
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (calendarTextScale > 0.8f) Color(0xFFE0F2FE) else Color(0xFFE2E8F0),
                                    border = BorderStroke(0.6.dp, if (calendarTextScale > 0.8f) Color(0xFF38BDF8) else Color(0xFFCBD5E1)),
                                    modifier = Modifier.clickable(enabled = calendarTextScale > 0.8f) {
                                        updateCalendarTextScale(calendarTextScale - 0.1f)
                                    }
                                ) {
                                    Text(
                                        text = "A−",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (calendarTextScale > 0.8f) Color(0xFF0369A1) else Color(0xFF94A3B8),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }

                                Text(
                                    text = "${(calendarTextScale * 100).toInt()}%",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF334155),
                                    modifier = Modifier
                                        .clickable { updateCalendarTextScale(1.0f) }
                                        .padding(horizontal = 2.dp)
                                )

                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (calendarTextScale < 1.4f) Color(0xFFE0F2FE) else Color(0xFFE2E8F0),
                                    border = BorderStroke(0.6.dp, if (calendarTextScale < 1.4f) Color(0xFF38BDF8) else Color(0xFFCBD5E1)),
                                    modifier = Modifier.clickable(enabled = calendarTextScale < 1.4f) {
                                        updateCalendarTextScale(calendarTextScale + 0.1f)
                                    }
                                ) {
                                    Text(
                                        text = "A+",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (calendarTextScale < 1.4f) Color(0xFF0369A1) else Color(0xFF94A3B8),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ==================== SELECTED DATE HEADER & TABS ====================
            item {
                AnimatedContent(
                    targetState = Triple(selectedDate, selectedNotes.size, selectedMeals.size),
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 3 }) togetherWith
                            (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 3 })
                    },
                    label = "selectedDateHeader"
                ) { (date, noteCnt, txCnt) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = date.format(selectedDateFormatter),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F172A)
                                    )
                                    Text(
                                        text = "$noteCnt note${if (noteCnt == 1) "" else "s"} • $txCnt transaction${if (txCnt == 1) "" else "s"}",
                                        fontSize = 11.sp,
                                        color = Color(0xFF64748B)
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFF5B21B6),
                                        shadowElevation = 2.dp,
                                        modifier = Modifier.clickable { openNoteForSelectedDate() }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                            Text("Note", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFC2410C),
                                        shadowElevation = 2.dp,
                                        modifier = Modifier.clickable { openExpenseForSelectedDate() }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                            Text("Exp", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                    }
                                }
                            }

                            // Selected day quick totals if transactions exist
                            if (txCnt > 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (selectedMarker.expenseTotal > 0.0) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFFFFF1F2),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = "Out: -₹${formatCurrency(selectedMarker.expenseTotal)}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFBE123C),
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (selectedMarker.incomeTotal > 0.0) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFFF0FDF4),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = "In: +₹${formatCurrency(selectedMarker.incomeTotal)}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF15803D),
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Filter Tabs: All | Notes | Transactions
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFF1F5F9))
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                CalendarDetailTab.entries.forEach { tab ->
                                    val isTabSelected = activeTab == tab
                                    val bgColor by animateColorAsState(
                                        if (isTabSelected) Color.White else Color.Transparent,
                                        tween(200),
                                        label = "tabBg"
                                    )
                                    val fgColor by animateColorAsState(
                                        if (isTabSelected) Color(0xFF0284C7) else Color(0xFF475569),
                                        tween(200),
                                        label = "tabFg"
                                    )
                                    val countText = when (tab) {
                                        CalendarDetailTab.ALL -> " (${noteCnt + txCnt})"
                                        CalendarDetailTab.NOTES -> " ($noteCnt)"
                                        CalendarDetailTab.TRANSACTIONS -> " ($txCnt)"
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(bgColor)
                                            .clickable { activeTab = tab },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${tab.label}$countText",
                                            fontSize = 11.sp,
                                            fontWeight = if (isTabSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = fgColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ==================== ANIMATED DATE DETAILS LIST ====================
            item {
                AnimatedContent(
                    targetState = Pair(selectedDate, activeTab),
                    transitionSpec = {
                        (fadeIn(tween(260)) + slideInVertically(
                            spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
                        ) { it / 6 }) togetherWith
                            (fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 10 })
                    },
                    label = "dateDetailsList"
                ) { (_, tab) ->
                    val showNotes = tab == CalendarDetailTab.ALL || tab == CalendarDetailTab.NOTES
                    val showTx = tab == CalendarDetailTab.ALL || tab == CalendarDetailTab.TRANSACTIONS
                    val visibleNotes = if (showNotes) selectedNotes else emptyList()
                    val visibleMeals = if (showTx) selectedMeals else emptyList()

                    if (visibleNotes.isEmpty() && visibleMeals.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 26.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.EventNote,
                                    contentDescription = null,
                                    tint = Color(0xFF94A3B8),
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = when (tab) {
                                        CalendarDetailTab.NOTES -> "No notes on this date"
                                        CalendarDetailTab.TRANSACTIONS -> "No transactions on this date"
                                        CalendarDetailTab.ALL -> "Nothing recorded on this date"
                                    },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF475569)
                                )
                                Text(
                                    text = "Use + Note or + Expense above to add one.",
                                    fontSize = 12.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (visibleNotes.isNotEmpty()) {
                                Text(
                                    text = "NOTES (${visibleNotes.size})",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    color = Color(0xFF6D28D9),
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                                visibleNotes.forEach { note ->
                                    CalendarNotePreviewCard(
                                        note = note,
                                        onClick = { noteToViewId = note.id },
                                        onToggleCheckbox = { lineIndex ->
                                            val updatedContent = toggleCheckboxInContent(note.content, lineIndex)
                                            if (updatedContent != note.content) {
                                                viewModel.updateSmartNote(note.copy(content = updatedContent), context)
                                            }
                                        }
                                    )
                                }
                            }

                            if (visibleMeals.isNotEmpty()) {
                                val dayNetTotal = visibleMeals.sumOf { m ->
                                    val isIn = m.item.startsWith("Receipt", ignoreCase = true) ||
                                        m.item.equals("Deposit", ignoreCase = true) ||
                                        m.item.equals("Transfer In", ignoreCase = true)
                                    val mag = abs(m.price)
                                    if (isIn && m.price >= 0) mag else -mag
                                }
                                val isNetPositive = dayNetTotal >= 0.0
                                val formattedSelectedDate = selectedDate.format(
                                    DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.getDefault())
                                )

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White,
                                    border = BorderStroke(
                                        1.dp,
                                        Brush.linearGradient(
                                            listOf(
                                                Color(0xFFF9A8D4).copy(alpha = 0.65f),
                                                Color(0xFF93C5FD).copy(alpha = 0.65f)
                                            )
                                        )
                                    ),
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = if (visibleNotes.isNotEmpty()) 4.dp else 0.dp)
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        // Gradient Table Header (matching Summary Report tab)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(Color(0xFF0F2942), Color(0xFF1E40AF))
                                                    )
                                                )
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Transaction Details",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                            Text(
                                                text = "Amount (₹)",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }

                                        // Date Sub-Header Strip
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFFDBEAFE))
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CalendarMonth,
                                                contentDescription = null,
                                                tint = Color(0xFF1E3A8A),
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = formattedSelectedDate,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF1E3A8A)
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(2.dp))

                                        visibleMeals.forEachIndexed { index, meal ->
                                            CalendarTransactionCard(meal = meal, index = index)
                                        }

                                        Spacer(modifier = Modifier.height(2.dp))

                                        // Net Total Footer Row (matching Summary Report tab)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    if (isNetPositive) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                                                )
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Net Total Amount",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF0F172A)
                                            )
                                            Text(
                                                text = "${if (isNetPositive) "+" else "-"}₹${formatCurrency(abs(dayNetTotal))}",
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isNetPositive) Color(0xFF166534) else Color(0xFF991B1B)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }

        // Reuse Full-Screen Note Viewer (with Minimize button & live checkbox updates)
        val viewingNote = remember(noteToViewId, allNotes) {
            noteToViewId?.let { id -> allNotes.firstOrNull { it.id == id } }
        }
        viewingNote?.let { note ->
            FullScreenNoteViewerDialog(
                note = note,
                dateFormat = dateFormat,
                onMinimize = { noteToViewId = null },
                onEdit = {
                    noteToEdit = note
                    showNoteDialog = true
                },
                onDelete = {
                    noteToDelete = note
                    noteToViewId = null
                },
                onSetReminder = { noteForReminder = note },
                onToggleCheckbox = { lineIndex ->
                    val updatedContent = toggleCheckboxInContent(note.content, lineIndex)
                    if (updatedContent != note.content) {
                        viewModel.updateSmartNote(note.copy(content = updatedContent), context)
                    }
                }
            )
        }

        // Reuse Full-Screen Add / Edit Note Dialog (defaults date to selected calendar date for new notes!)
        if (showNoteDialog) {
            val selectedDateAsDate = remember(selectedDate, zoneId) {
                Date.from(selectedDate.atStartOfDay(zoneId).toInstant())
            }
            AddEditNoteDialog(
                initialNote = noteToEdit,
                defaultTags = defaultTags,
                dateFormat = dateFormat,
                defaultDate = selectedDateAsDate,
                onDismiss = { showNoteDialog = false },
                onSave = { title, content, encodedTag, date ->
                    if (noteToEdit != null) {
                        viewModel.updateSmartNote(
                            noteToEdit!!.copy(title = title, content = content, tag = encodedTag, date = date),
                            context
                        )
                        Toast.makeText(context, "Note updated & synced ✅", Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.addSmartNote(
                            SmartNote(title = title, content = content, tag = encodedTag, date = date),
                            context
                        )
                        Toast.makeText(context, "Note saved & synced ✅", Toast.LENGTH_SHORT).show()
                    }
                    showNoteDialog = false
                }
            )
        }

        noteToDelete?.let { note ->
            AlertDialog(
                onDismissRequest = { noteToDelete = null },
                title = { Text("Delete Note", fontWeight = FontWeight.Bold, color = Color(0xFFD32F2F)) },
                text = { Text("Are you sure you want to delete \"${note.title}\"?") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteSmartNote(note, context)
                            Toast.makeText(context, "Note deleted & synced ✅", Toast.LENGTH_SHORT).show()
                            noteToDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                    ) {
                        Text("Delete", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { noteToDelete = null }) { Text("Cancel") }
                }
            )
        }

        noteForReminder?.let { note ->
            SetReminderDialog(
                note = note,
                dateFormat = dateFormat,
                onReminderSaved = { reminderMillis, repeatMode ->
                    val currentDesign = parseNoteDesign(note.tag)
                    val updatedTag = encodeNoteDesign(
                        tag = currentDesign.cleanTag,
                        themeIdx = currentDesign.themeIdx,
                        fontIdx = currentDesign.fontIdx,
                        textColorIdx = currentDesign.textColorIdx,
                        hasReminder = true,
                        fontSizeIdx = currentDesign.fontSizeIdx,
                        reminderDateMillis = reminderMillis,
                        repeatMode = repeatMode
                    )
                    viewModel.updateSmartNote(note.copy(tag = updatedTag), context)
                    Toast.makeText(context, "Reminder saved & synced ✅", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { noteForReminder = null }
            )
        }

        GlobalCalculatorOverlay()
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    isSelected: Boolean,
    isToday: Boolean,
    isSunday: Boolean,
    marker: DayMarkerInfo?,
    textScale: Float = 1.0f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.05f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "dayScale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isSelected -> Color(0xFF0284C7)
            isToday -> Color(0xFFE0F2FE)
            else -> Color.Transparent
        },
        animationSpec = tween(180),
        label = "dayBg"
    )
    val textColor by animateColorAsState(
        targetValue = when {
            isSelected -> Color.White
            isToday -> Color(0xFF0369A1)
            isSunday -> Color(0xFFDC2626)
            else -> Color(0xFF0F172A)
        },
        animationSpec = tween(180),
        label = "dayText"
    )

    val expTotal = marker?.expenseTotal ?: 0.0
    val hasPositiveExp = expTotal > 0.0
    val dayFontSize = (13f * textScale).sp
    val expFontSize = (9.5f * textScale).sp
    val cellHeight = (40f * textScale).dp.coerceIn(34.dp, 60.dp)

    Box(
        modifier = modifier
            .height(cellHeight)
            .scale(scale)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .then(
                if (isToday && !isSelected) {
                    Modifier.border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(8.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 1.dp)
        ) {
            Text(
                text = dayNumber.toString(),
                fontSize = dayFontSize,
                lineHeight = dayFontSize,
                fontWeight = if (isSelected || isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = textColor
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(4.dp)
            ) {
                if (marker?.hasNotes == true) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) Color(0xFFE9D5FF) else Color(0xFF7C3AED))
                    )
                }
                if (marker?.hasExpense == true) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) Color(0xFFFED7AA) else Color(0xFFEA580C))
                    )
                }
                if (marker?.hasIncome == true) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) Color(0xFFBBF7D0) else Color(0xFF16A34A))
                    )
                }
            }
            if (hasPositiveExp) {
                Text(
                    text = formatCompactExpense(expTotal),
                    fontSize = expFontSize,
                    lineHeight = expFontSize,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) Color(0xFFFFEDD5) else Color(0xFFC2410C),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

private fun formatCompactExpense(amount: Double): String {
    val absVal = abs(amount)
    return when {
        absVal >= 10_000_000.0 -> {
            val cr = absVal / 10_000_000.0
            if (cr >= 10) String.format(Locale.US, "%.0fCr", cr)
            else String.format(Locale.US, "%.1fCr", cr).replace(".0Cr", "Cr")
        }
        absVal >= 100_000.0 -> {
            val lk = absVal / 100_000.0
            if (lk >= 10) String.format(Locale.US, "%.0fL", lk)
            else String.format(Locale.US, "%.1fL", lk).replace(".0L", "L")
        }
        absVal >= 1_000.0 -> {
            val k = absVal / 1_000.0
            if (k >= 10) String.format(Locale.US, "%.0fk", k)
            else String.format(Locale.US, "%.1fk", k).replace(".0k", "k")
        }
        else -> String.format(Locale.US, "%.0f", absVal)
    }
}

@Composable
private fun MonthMiniStat(label: String, value: String, valueColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = Color.White.copy(alpha = 0.78f)
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1
        )
    }
}

@Composable
private fun LegendDotItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(text = label, fontSize = 10.sp, color = Color(0xFF475569), fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun CalendarNotePreviewCard(
    note: SmartNote,
    onClick: () -> Unit,
    onToggleCheckbox: (Int) -> Unit
) {
    val design = remember(note.tag) { parseNoteDesign(note.tag) }
    val palette = cardThemes.getOrElse(design.themeIdx) { cardThemes[0] }
    val fontFamily = fontFamilies.getOrElse(design.fontIdx) { fontFamilies[0] }.first
    val customTextColor = textColors.getOrElse(design.textColorIdx) { textColors[0] }.first
    val isDark = palette.cardBg == Color(0xFF1E293B)
    val titleColor = if (customTextColor != Color.Unspecified) customTextColor else palette.defaultTitleColor
    val bodyColor = if (customTextColor != Color.Unspecified) customTextColor else if (isDark) Color(0xFFE2E8F0) else Color(0xFF334155)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.borderColor),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Notes, contentDescription = null, tint = titleColor, modifier = Modifier.size(16.dp))
                    Text(
                        text = note.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                        fontFamily = fontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.tagBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Tag, contentDescription = null, tint = palette.tagColor, modifier = Modifier.size(10.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(design.cleanTag, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = palette.tagColor)
                    }
                }
            }

            if (note.content.isNotBlank()) {
                NoteContentFormatted(
                    rawContent = note.content,
                    bodyFontSize = 12.sp,
                    bodyColor = bodyColor,
                    fontFamily = fontFamily,
                    maxHeight = 68.dp,
                    scrollable = true,
                    onToggleCheckbox = onToggleCheckbox
                )
            }
        }
    }
}

@Composable
private fun CalendarTransactionCard(
    meal: Meal1,
    index: Int
) {
    val isReceipt = meal.item.startsWith("Receipt", ignoreCase = true) || meal.item.equals("Deposit", ignoreCase = true)
    val isTransferIn = meal.item.equals("Transfer In", ignoreCase = true)
    val isTransferOut = meal.item.equals("Transfer Out", ignoreCase = true)

    val (icon, badgeColor, badgeBg, prefix) = when {
        isReceipt -> Quad(Icons.Default.ArrowDownward, Color(0xFF15803D), Color(0xFFDCFCE7), "+")
        isTransferIn -> Quad(Icons.Default.SwapHoriz, Color(0xFF0369A1), Color(0xFFE0F2FE), "+")
        isTransferOut -> Quad(Icons.Default.SwapHoriz, Color(0xFFB45309), Color(0xFFFEF3C7), "-")
        else -> Quad(Icons.Default.ArrowUpward, Color(0xFFBE123C), Color(0xFFFFE4E6), "-")
    }

    val rowBg = when (index % 3) {
        0 -> Color(0xFFFFF5F9) // soft blush pink
        1 -> Color.White
        else -> Color(0xFFF0F7FF) // soft sky blue
    }
    val rowBorderColor = when (index % 3) {
        0 -> Color(0xFF1E3A8A).copy(alpha = 0.22f)
        1 -> Color(0xFF3B82F6).copy(alpha = 0.24f)
        else -> Color(0xFFEC4899).copy(alpha = 0.22f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .border(width = 0.9.dp, color = rowBorderColor, shape = RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = meal.item,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = Color.White.copy(alpha = 0.85f),
                        border = BorderStroke(0.5.dp, Color(0xFFCBD5E1))
                    ) {
                        Text(
                            text = meal.name,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF475569),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                if (meal.expenditure.isNotBlank()) {
                    Text(
                        text = meal.expenditure,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = Color(0xFF334155),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "${prefix}₹${formatCurrency(abs(meal.price))}",
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = badgeColor,
            maxLines = 1
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
