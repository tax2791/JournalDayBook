package com.kushal.mealapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import database.Meal1
import database.MealViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min
import kotlin.math.sqrt

private data class MonthComparisonPoint(
    val monthOffset: Int,
    val shortLabel: String,
    val fullLabel: String,
    val total: Double,
    val prevTotal: Double
)

@Composable
fun MealPieChart1(viewModel: MealViewModel = viewModel()) {
    val allMeals1 by viewModel.allMeals1.observeAsState(emptyList())
    val allMembers by viewModel.allMembers.collectAsState(initial = emptyList())

    // Exclude Group Member-only accounts so the Home pie chart shows ONLY Personal Expenditures
    val groupOnlyNames = remember(allMembers) {
        val personalNames = allMembers.filter { it.type == "Personal Account" }.map { it.name }.toSet()
        allMembers.filter { it.type == "Group Member" }.map { it.name }.toSet() - personalNames
    }

    val personalExpenditures = remember(allMeals1, groupOnlyNames) {
        allMeals1.filter { meal ->
            meal.name !in groupOnlyNames &&
                meal.price > 0 &&
                !meal.item.startsWith("Receipt", ignoreCase = true) &&
                meal.item !in listOf("Transfer Out", "Transfer In", "Deposit")
        }
    }

    // Month offset relative to current month (0 = current month, -1 = previous month, etc.)
    var monthOffset by remember { mutableIntStateOf(0) }
    var showMonthComparison by remember { mutableStateOf(false) }

    val monthFormat = remember { SimpleDateFormat("MMM yyyy", Locale.getDefault()) }
    val shortMonthFormat = remember { SimpleDateFormat("MMM", Locale.getDefault()) }

    fun getYearMonthForOffset(offset: Int): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, offset)
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun getMonthLabel(offset: Int, fmt: SimpleDateFormat): String {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, offset)
        return fmt.format(cal.time)
    }

    fun filterForYearMonth(meals: List<Meal1>, year: Int, month: Int): Map<String, Double> {
        val cal = Calendar.getInstance()
        return meals.filter { meal ->
            cal.time = meal.date
            cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == month
        }
            .groupBy { it.item }
            .mapValues { entry -> entry.value.sumOf { it.price } }
            .filter { it.value > 0 }
    }

    val (selectedYear, selectedMonth) = remember(monthOffset) { getYearMonthForOffset(monthOffset) }
    val (prevYear, prevMonth) = remember(monthOffset) { getYearMonthForOffset(monthOffset - 1) }

    val selectedMonthLabel = remember(monthOffset) { getMonthLabel(monthOffset, monthFormat) }
    val prevMonthShortLabel = remember(monthOffset) { getMonthLabel(monthOffset - 1, shortMonthFormat) }

    val selectedCategoryMap = remember(personalExpenditures, selectedYear, selectedMonth) {
        filterForYearMonth(personalExpenditures, selectedYear, selectedMonth)
    }
    val prevCategoryMap = remember(personalExpenditures, prevYear, prevMonth) {
        filterForYearMonth(personalExpenditures, prevYear, prevMonth)
    }

    val chartData = remember(selectedCategoryMap) {
        selectedCategoryMap.toList().sortedByDescending { it.second }
    }

    val selectedTotal = remember(selectedCategoryMap) { selectedCategoryMap.values.sum() }
    val prevTotal = remember(prevCategoryMap) { prevCategoryMap.values.sum() }

    val comparisonPoints = remember(personalExpenditures, monthOffset) {
        (-5..0).map { delta ->
            val offset = monthOffset + delta
            val (y, m) = getYearMonthForOffset(offset)
            val (py, pm) = getYearMonthForOffset(offset - 1)
            MonthComparisonPoint(
                monthOffset = offset,
                shortLabel = getMonthLabel(offset, shortMonthFormat),
                fullLabel = getMonthLabel(offset, monthFormat),
                total = filterForYearMonth(personalExpenditures, y, m).values.sum(),
                prevTotal = filterForYearMonth(personalExpenditures, py, pm).values.sum()
            )
        }
    }

    val colors = remember {
        listOf(
            Color(0xFF1E88E5), Color(0xFFF57C00), Color(0xFF43A047), Color(0xFF8E24AA),
            Color(0xFFD81B60), Color(0xFF00ACC1), Color(0xFF3949AB), Color(0xFF7CB342),
            Color(0xFFFB8C00), Color(0xFF00897B)
        )
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Header: Personal Expenditure Title + Month Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "💳 Personal Expenditure",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Personal accounts only",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.clickable { monthOffset -= 1 }
                    ) {
                        Text(
                            text = "‹",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFE0F2FE),
                        modifier = Modifier.clickable { monthOffset = 0 }
                    ) {
                        Text(
                            text = selectedMonthLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0369A1),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (monthOffset < 0) Color(0xFFF1F5F9) else Color(0xFFF8FAFC),
                        modifier = Modifier.clickable(enabled = monthOffset < 0) { monthOffset += 1 }
                    ) {
                        Text(
                            text = "›",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (monthOffset < 0) Color(0xFF0F172A) else Color(0xFFCBD5E1),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Month-to-Month Comparison Banner
            val diff = selectedTotal - prevTotal
            val pctChange = if (prevTotal > 0.0) (diff / prevTotal) * 100.0 else null
            val isIncrease = diff > 0.01
            val isDecrease = diff < -0.01

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Spent ($selectedMonthLabel)",
                            fontSize = 10.sp,
                            color = Color(0xFF64748B)
                        )
                        Text(
                            text = "₹${"%.0f".format(selectedTotal)}",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "vs $prevMonthShortLabel",
                            fontSize = 10.sp,
                            color = Color(0xFF64748B)
                        )
                        Text(
                            text = "₹${"%.0f".format(prevTotal)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF475569)
                        )
                    }

                    val deltaBg = when {
                        isIncrease -> Color(0xFFFEE2E2)
                        isDecrease -> Color(0xFFDCFCE7)
                        else -> Color(0xFFE2E8F0)
                    }
                    val deltaColor = when {
                        isIncrease -> Color(0xFFDC2626)
                        isDecrease -> Color(0xFF16A34A)
                        else -> Color(0xFF475569)
                    }
                    val deltaLabel = when {
                        pctChange != null && isIncrease -> "▲ +${"%.1f".format(pctChange)}%"
                        pctChange != null && isDecrease -> "▼ -${"%.1f".format(abs(pctChange))}%"
                        isIncrease -> "▲ +₹${"%.0f".format(diff)}"
                        isDecrease -> "▼ -₹${"%.0f".format(abs(diff))}"
                        else -> "— 0%"
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = deltaBg
                    ) {
                        Text(
                            text = deltaLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = deltaColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (chartData.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No personal expenses recorded for $selectedMonthLabel",
                        color = Color(0xFF64748B),
                        fontSize = 13.sp
                    )
                }
            } else {
                InteractivePieChartLayout(
                    data = chartData,
                    colors = colors,
                    prevCategoryMap = prevCategoryMap,
                    prevMonthShortLabel = prevMonthShortLabel
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = Color(0xFFF1F5F9))
            Spacer(modifier = Modifier.height(8.dp))

            // Toggleable 6-Month Comparison Breakdown
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showMonthComparison = !showMonthComparison }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📈 Month-to-Month Comparison (6 Months)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1565C0)
                )
                Text(
                    text = if (showMonthComparison) "Hide ▴" else "Compare ▾",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0284C7)
                )
            }

            AnimatedVisibility(visible = showMonthComparison) {
                val maxMonthTotal = remember(comparisonPoints) {
                    (comparisonPoints.maxOfOrNull { it.total } ?: 0.0).coerceAtLeast(1.0)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    comparisonPoints.reversed().forEach { point ->
                        val isCurrentSelected = point.monthOffset == monthOffset
                        val fraction = (point.total / maxMonthTotal).toFloat().coerceIn(0f, 1f)
                        val delta = point.total - point.prevTotal
                        val deltaPct = if (point.prevTotal > 0) (delta / point.prevTotal) * 100.0 else null

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isCurrentSelected) Color(0xFFE0F2FE) else Color(0xFFF8FAFC),
                            border = BorderStroke(
                                width = if (isCurrentSelected) 1.dp else 0.5.dp,
                                color = if (isCurrentSelected) Color(0xFF0284C7) else Color(0xFFE2E8F0)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { monthOffset = point.monthOffset }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = point.fullLabel,
                                        fontSize = 12.sp,
                                        fontWeight = if (isCurrentSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = Color(0xFF0F172A)
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (deltaPct != null && abs(delta) > 0.01) {
                                            Text(
                                                text = if (delta > 0) "+${"%.0f".format(deltaPct)}%" else "${"%.0f".format(deltaPct)}%",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (delta > 0) Color(0xFFDC2626) else Color(0xFF16A34A)
                                            )
                                        }
                                        Text(
                                            text = "₹${"%.0f".format(point.total)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0F172A)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color(0xFFE2E8F0))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(
                                                if (isCurrentSelected) Color(0xFF0284C7) else Color(0xFF64748B)
                                            )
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

@Composable
fun InteractivePieChartLayout(
    data: List<Pair<String, Double>>,
    colors: List<Color>,
    prevCategoryMap: Map<String, Double> = emptyMap(),
    prevMonthShortLabel: String = ""
) {
    val totalExpense = remember(data) { data.sumOf { it.second } }
    var selectedIndex by remember(data) { mutableStateOf<Int?>(null) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT SIDE: Interactive Donut Pie Chart Canvas (140.dp)
            Box(
                modifier = Modifier.size(140.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .size(140.dp)
                        .pointerInput(data, totalExpense) {
                            detectTapGestures { tapOffset ->
                                val centerX = size.width / 2f
                                val centerY = size.height / 2f
                                val dx = tapOffset.x - centerX
                                val dy = tapOffset.y - centerY
                                val distance = sqrt(dx * dx + dy * dy)
                                val radius = min(centerX, centerY)

                                if (distance <= radius && totalExpense > 0) {
                                    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                    if (angle < 0) angle += 360f

                                    var cumulativeAngle = 0f
                                    data.forEachIndexed { index, (_, value) ->
                                        val sweep = (value / totalExpense * 360).toFloat()
                                        if (angle >= cumulativeAngle && angle < cumulativeAngle + sweep) {
                                            selectedIndex = if (selectedIndex == index) null else index
                                            return@detectTapGestures
                                        }
                                        cumulativeAngle += sweep
                                    }
                                }
                            }
                        }
                ) {
                    var startAngle = 0f
                    data.forEachIndexed { index, (_, value) ->
                        val sweepAngle = (value / totalExpense * 360).toFloat()
                        val isSelected = selectedIndex == index

                        drawArc(
                            color = colors[index % colors.size],
                            startAngle = startAngle,
                            sweepAngle = sweepAngle,
                            useCenter = true,
                            style = Fill,
                            alpha = if (selectedIndex == null || isSelected) 1f else 0.45f
                        )

                        if (isSelected) {
                            drawArc(
                                color = Color.White,
                                startAngle = startAngle,
                                sweepAngle = sweepAngle,
                                useCenter = true,
                                style = Stroke(width = 5f)
                            )
                        }
                        startAngle += sweepAngle
                    }

                    // Center cutout for modern donut appearance
                    drawCircle(
                        color = Color.White,
                        radius = size.minDimension * 0.28f
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${data.size} Cat.",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF475569)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // RIGHT SIDE: Item Detail List with Percentages
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(max = 170.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                data.forEachIndexed { index, (item, value) ->
                    val percentage = (value / totalExpense * 100)
                    val isSelected = selectedIndex == index
                    val color = colors[index % colors.size]

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedIndex = if (selectedIndex == index) null else index
                            },
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) Color(0xFFE3F2FD) else Color(0xFFF8FAFC)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 2.dp else 0.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(color, shape = CircleShape)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = item,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = Color(0xFF0F172A)
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "₹${"%.0f".format(value)}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2E7D32)
                                )
                                Text(
                                    text = "${"%.1f".format(percentage)}%",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF1565C0)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Selected Detail Flash Card with Category Month-over-Month Comparison
        selectedIndex?.let { index ->
            val (selectedItem, selectedValue) = data[index]
            val percentage = (selectedValue / totalExpense * 100)
            val prevCatVal = prevCategoryMap[selectedItem] ?: 0.0
            val catDiff = selectedValue - prevCatVal

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F2942)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(colors[index % colors.size], CircleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = selectedItem,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "Spent: ₹${"%.2f".format(selectedValue)}",
                                color = Color(0xFF80D8FF),
                                fontSize = 12.sp
                            )
                            if (prevMonthShortLabel.isNotBlank()) {
                                val diffText = if (catDiff >= 0) "+₹${"%.0f".format(catDiff)}" else "-₹${"%.0f".format(abs(catDiff))}"
                                Text(
                                    text = "$prevMonthShortLabel: ₹${"%.0f".format(prevCatVal)} ($diffText)",
                                    color = Color(0xFFCBD5E1),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.15f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${"%.1f".format(percentage)}%",
                            color = Color(0xFFFFD54F),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        }
    }
}
