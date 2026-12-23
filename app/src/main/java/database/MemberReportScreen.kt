@file:OptIn(ExperimentalFoundationApi::class)
package database

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.ui.platform.LocalContext
import com.kushal.mealapp.BannerAdView
import com.kushal.mealapp.FormStyleCascadingCalendar
import java.util.Date
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

enum class ReportViewFormat { TABLE, CARDS }

private enum class MemberTxFilter(val label: String) {
    ALL("All"),
    RECEIPT("Receipt"),
    TRANSFER_IN("Transfer In"),
    TRANSFER_OUT("Transfer Out"),
    EXPENDITURE("Expenditure")
}

data class MemberReportData(
    val member: Member,
    val openingBalance: Double,
    val transferIn: Double,
    val expenditure: Double,
    val transferOut: Double,
    val closingBalance: Double,
    val transfer: Double = 0.0
)

fun calculateMemberReport(
    member: Member,
    allMeals: List<Meal1>,
    fromDateObj: Date,
    toDateObj: Date
): MemberReportData {
    val memberMeals = allMeals.filter { it.name == member.name }

    // Prior transactions before fromDateObj (Receipts and Deposits count as Transfer In)
    val priorMeals = memberMeals.filter { it.date.time < fromDateObj.time }
    val priorTransferIn = priorMeals.filter {
        it.item.startsWith("Receipt", ignoreCase = true) || it.item in listOf("Deposit", "Transfer In")
    }.sumOf { it.price }
    val priorExpenditure = priorMeals.filter {
        !it.item.startsWith("Receipt", ignoreCase = true) && it.item !in listOf("Transfer In", "Transfer Out", "Deposit")
    }.sumOf { it.price }
    val priorTransferOut = priorMeals.filter { it.item == "Transfer Out" }.sumOf { abs(it.price) }

    // Base opening balance: If created AFTER toDateObj, balance is 0.0 for this period
    val baseOpeningBalance = if (member.joinDate != null && member.joinDate.time > toDateObj.time) {
        0.0
    } else {
        member.openingBalance
    }

    // Opening balance at start of period = baseOpeningBalance + net prior transactions
    val effectiveOpeningBalance = baseOpeningBalance + priorTransferIn - priorExpenditure - priorTransferOut

    // Prevailing transactions during filter period [fromDateObj .. toDateObj]
    val periodMeals = memberMeals.filter { it.date.time >= fromDateObj.time && it.date.time <= toDateObj.time }
    val transferIn = periodMeals.filter {
        it.item.startsWith("Receipt", ignoreCase = true) || it.item in listOf("Deposit", "Transfer In")
    }.sumOf { it.price }
    val expenditure = periodMeals.filter {
        !it.item.startsWith("Receipt", ignoreCase = true) && it.item !in listOf("Transfer In", "Transfer Out", "Deposit")
    }.sumOf { it.price }
    val transferOut = periodMeals.filter { it.item == "Transfer Out" }.sumOf { abs(it.price) }

    val closingBalance = effectiveOpeningBalance + transferIn - expenditure - transferOut

    return MemberReportData(
        member = member,
        openingBalance = effectiveOpeningBalance,
        transferIn = transferIn,
        expenditure = expenditure,
        transferOut = transferOut,
        closingBalance = closingBalance
    )
}

@Composable
fun MemberReportScreen(viewModel: MealViewModel) {
    val allMembers by viewModel.allMembers.collectAsState(initial = emptyList())
    val allMeals by viewModel.allMeals1.observeAsState(emptyList())

    val currentCal = remember { Calendar.getInstance() }
    var fromYear by remember { mutableIntStateOf(currentCal.get(Calendar.YEAR)) }
    var fromMonth by remember { mutableIntStateOf(currentCal.get(Calendar.MONTH)) }
    var fromDay by remember { mutableIntStateOf(1) }
    
    var toYear by remember { mutableIntStateOf(currentCal.get(Calendar.YEAR)) }
    var toMonth by remember { mutableIntStateOf(currentCal.get(Calendar.MONTH)) }
    var toDay by remember { mutableIntStateOf(currentCal.get(Calendar.DAY_OF_MONTH)) }
    
    var activePicker by remember { mutableStateOf<String?>(null) } // "from" or "to"

    val fromDateObj = remember(fromYear, fromMonth, fromDay) {
        Calendar.getInstance().apply {
            set(fromYear, fromMonth, fromDay, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.time
    }

    val toDateObj = remember(toYear, toMonth, toDay) {
        Calendar.getInstance().apply {
            set(toYear, toMonth, toDay, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }.time
    }

    // Active members filtered specifically for Personal Accounts
    val activeMembers = remember(allMembers, fromDateObj, toDateObj) {
        allMembers.filter { member ->
            val jDate = member.joinDate
            val eDate = member.exitDate
            val isDateActive = (jDate == null || jDate.time <= toDateObj.time) && (eDate == null || eDate.time >= fromDateObj.time)
            isDateActive && member.type == "Personal Account"
        }
    }

    val reportDataList = remember(activeMembers, allMeals, fromDateObj, toDateObj) {
        activeMembers.map { member ->
            calculateMemberReport(member, allMeals, fromDateObj, toDateObj)
        }
    }

    val relatedTransactions = remember(allMeals, activeMembers, fromDateObj, toDateObj) {
        val activeNames = activeMembers.map { it.name }.toSet()
        allMeals.filter { meal ->
            meal.name in activeNames && meal.date.time >= fromDateObj.time && meal.date.time <= toDateObj.time
        }.sortedBy { it.date }
    }

    val context = LocalContext.current
    val fromDateStr = "$fromDay/${fromMonth + 1}/$fromYear"
    val toDateStr = "$toDay/${toMonth + 1}/$toYear"

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(12.dp),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 8.dp)
        ) {
            // Header Title & Export Options
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "💳 Report",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Calculator Button
                    IconButton(
                        onClick = { com.kushal.mealapp.FloatingCalculatorState.show() }
                    ) {
                        Text("🧮", fontSize = 18.sp)
                    }

                    // Export PDF Button
                    Button(
                        onClick = {
                            if (reportDataList.isEmpty()) {
                                Toast.makeText(context, "No report data to export", Toast.LENGTH_SHORT).show()
                            } else {
                                val pdfFile = MemberReportExporter.exportToPdf(
                                    context, reportDataList, relatedTransactions, fromDateStr, toDateStr
                                )
                                if (pdfFile != null) {
                                    Toast.makeText(context, "PDF Report Exported ✅", Toast.LENGTH_SHORT).show()
                                    MemberReportExporter.shareOrOpenFile(
                                        context, pdfFile, "application/pdf", "Share PDF Report"
                                    )
                                } else {
                                    Toast.makeText(context, "Failed to export PDF", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    // Export Excel CSV Button
                    Button(
                        onClick = {
                            if (reportDataList.isEmpty()) {
                                Toast.makeText(context, "No report data to export", Toast.LENGTH_SHORT).show()
                            } else {
                                val csvFile = MemberReportExporter.exportToExcelCsv(
                                    context, reportDataList, relatedTransactions, fromDateStr, toDateStr
                                )
                                if (csvFile != null) {
                                    Toast.makeText(context, "Excel CSV Exported ✅", Toast.LENGTH_SHORT).show()
                                    MemberReportExporter.shareOrOpenFile(
                                        context, csvFile, "text/csv", "Share Excel CSV Report"
                                    )
                                } else {
                                    Toast.makeText(context, "Failed to export Excel CSV", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = "Excel", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Excel", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Filter Control Panel
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {

                    // Date Filter Selection
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("From:", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(48.dp))
                        OutlinedButton(
                            onClick = { activePicker = if (activePicker == "from") null else "from" }, 
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text("$fromDay/${fromMonth + 1}/$fromYear", fontSize = 12.sp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.Default.DateRange, contentDescription = "Select From Date", modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("To:", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(28.dp))
                        OutlinedButton(
                            onClick = { activePicker = if (activePicker == "to") null else "to" }, 
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text("$toDay/${toMonth + 1}/$toYear", fontSize = 12.sp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.Default.DateRange, contentDescription = "Select To Date", modifier = Modifier.size(16.dp))
                        }
                    }

                    if (activePicker != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val isFrom = activePicker == "from"
                        val selYear = if (isFrom) fromYear else toYear
                        val selMonth = if (isFrom) fromMonth else toMonth
                        val selDay = if (isFrom) fromDay else toDay

                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isFrom) "Select From Date" else "Select To Date",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    TextButton(onClick = { activePicker = null }) {
                                        Text("Close")
                                    }
                                }

                                FormStyleCascadingCalendar(
                                    year = selYear,
                                    month = selMonth,
                                    selectedDay = selDay,
                                    onDateSelected = { y, m, d ->
                                        if (isFrom) {
                                            fromYear = y
                                            fromMonth = m
                                            fromDay = d
                                        } else {
                                            toYear = y
                                            toMonth = m
                                            toDay = d
                                        }
                                        activePicker = null
                                    }
                                )
                            }
                        }
                    }

                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Card View Only (tap Receipt, Transfer In, Transfer Out, or Expenditure to filter transactions)
            Box(modifier = Modifier.weight(1f)) {
                VerticalCardView(reportDataList, allMeals, fromDateObj, toDateObj)
                com.kushal.mealapp.GlobalCalculatorOverlay()
            }

            Spacer(modifier = Modifier.height(6.dp))
            BannerAdView()
        }
    }
}

@Composable
fun TableView(
    reportDataList: List<MemberReportData>,
    allMeals: List<Meal1>,
    fromDateObj: Date,
    toDateObj: Date,
    selectedColumns: Set<String>
) {
    val horizontalScrollState = rememberScrollState()
    var expandedMemberId by remember { mutableStateOf<Long?>(null) }

    // Split Receipt vs pure Transfer In cleanly for display without mutating MemberReportData
    val receiptByMember = remember(reportDataList, allMeals, fromDateObj, toDateObj) {
        reportDataList.associate { data ->
            val sum = allMeals.filter {
                it.name == data.member.name &&
                    it.date.time >= fromDateObj.time && it.date.time <= toDateObj.time &&
                    (it.item.startsWith("Receipt", ignoreCase = true) || it.item == "Deposit")
            }.sumOf { it.price }
            data.member.id to sum
        }
    }
    val pureTransferInByMember = remember(reportDataList, allMeals, fromDateObj, toDateObj) {
        reportDataList.associate { data ->
            val sum = allMeals.filter {
                it.name == data.member.name &&
                    it.date.time >= fromDateObj.time && it.date.time <= toDateObj.time &&
                    it.item == "Transfer In"
            }.sumOf { it.price }
            data.member.id to sum
        }
    }

    val totalOp = remember(reportDataList) { reportDataList.sumOf { it.openingBalance } }
    val totalReceipt = remember(receiptByMember) { receiptByMember.values.sum() }
    val totalPureTrIn = remember(pureTransferInByMember) { pureTransferInByMember.values.sum() }
    val totalTrIn = remember(reportDataList) { reportDataList.sumOf { it.transferIn } }
    val totalExp = remember(reportDataList) { reportDataList.sumOf { it.expenditure } }
    val totalTransfer = remember(reportDataList) { reportDataList.sumOf { it.transfer } }
    val totalTrOut = remember(reportDataList) { reportDataList.sumOf { it.transferOut } }
    val totalCl = remember(reportDataList) { reportDataList.sumOf { it.closingBalance } }

    val showOpBal = selectedColumns.contains("Op. Bal")
    val showReceipt = selectedColumns.contains("Receipt")
    val showTrIn = selectedColumns.contains("Tr. In")
    val showExp = selectedColumns.contains("Exp.")
    val showTransfer = selectedColumns.contains("Transfer")
    val showTrOut = selectedColumns.contains("Tr. Out")
    val showClBal = selectedColumns.contains("Cl. Bal")

    val visibleColsCount = 1 +
        (if (showOpBal) 1 else 0) +
        (if (showReceipt) 1 else 0) +
        (if (showTrIn) 1 else 0) +
        (if (showExp) 1 else 0) +
        (if (showTransfer) 1 else 0) +
        (if (showTrOut) 1 else 0) +
        (if (showClBal) 1 else 0)

    val nameWidth = 136.dp
    val colWidth = 88.dp
    val totalWidth = nameWidth + (colWidth * (visibleColsCount - 1))

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(horizontalScrollState)
        ) {
            LazyColumn(
                modifier = Modifier.width(totalWidth.coerceAtLeast(330.dp))
            ) {
                stickyHeader {
                    Row(
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF0F2942), Color(0xFF1E40AF))
                                )
                            )
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(vertical = 4.dp)
                    ) {
                        ReportTableCell("Account", nameWidth, Color.White, true)
                        if (showOpBal) ReportTableCell("Opening", colWidth, Color(0xFFE2E8F0), true)
                        if (showReceipt) ReportTableCell("Receipt", colWidth, Color(0xFF86EFAC), true)
                        if (showTrIn) ReportTableCell("Tr. In", colWidth, Color(0xFF7DD3FC), true)
                        if (showTrOut) ReportTableCell("Tr. Out", colWidth, Color(0xFFFCD34D), true)
                        if (showExp) ReportTableCell("Expense", colWidth, Color(0xFFFDA4AF), true)
                        if (showTransfer) ReportTableCell("Transfer", colWidth, Color(0xFF93C5FD), true)
                        if (showClBal) ReportTableCell("Closing", colWidth, Color.White, true)
                    }
                }

                itemsIndexed(reportDataList) { index, data ->
                    val member = data.member
                    val openingBalance = data.openingBalance
                    val receipt = receiptByMember[member.id] ?: 0.0
                    val displayTrIn = if (showReceipt) (pureTransferInByMember[member.id] ?: 0.0) else data.transferIn
                    val expenditure = data.expenditure
                    val transferOut = data.transferOut
                    val closingBalance = data.closingBalance

                    val isExpanded = expandedMemberId == member.id
                    val rowBg = if (index % 2 == 0) Color.White else Color(0xFFF8FAFC)

                    val displayName = if (!member.accountName.isNullOrBlank() && member.accountName != member.name) {
                        "${member.name} (${member.accountName})"
                    } else {
                        member.name
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .height(IntrinsicSize.Min)
                        ) {
                            ReportTableCell(
                                text = "$displayName ${if (isExpanded) "▲" else "▼"}",
                                width = nameWidth,
                                textColor = Color(0xFF0F2942),
                                fontWeight = FontWeight.Bold,
                                onClick = { expandedMemberId = if (isExpanded) null else member.id }
                            )
                            if (showOpBal) ReportTableCell(
                                formatAmt(openingBalance),
                                colWidth,
                                textColor = Color(0xFF475569),
                                fontWeight = FontWeight.Medium
                            )
                            if (showReceipt) ReportTableCell(
                                formatAmt(receipt),
                                colWidth,
                                textColor = Color(0xFF15803D),
                                fontWeight = FontWeight.SemiBold,
                                cellBg = Color(0xFFF0FDF4)
                            )
                            if (showTrIn) ReportTableCell(
                                formatAmt(displayTrIn),
                                colWidth,
                                textColor = Color(0xFF0369A1),
                                fontWeight = FontWeight.SemiBold,
                                cellBg = Color(0xFFF0F9FF)
                            )
                            if (showTrOut) ReportTableCell(
                                formatAmt(transferOut),
                                colWidth,
                                textColor = Color(0xFFB45309),
                                fontWeight = FontWeight.SemiBold,
                                cellBg = Color(0xFFFFFBEB)
                            )
                            if (showExp) ReportTableCell(
                                formatAmt(expenditure),
                                colWidth,
                                textColor = Color(0xFFBE123C),
                                fontWeight = FontWeight.SemiBold,
                                cellBg = Color(0xFFFFF1F2)
                            )
                            if (showTransfer) ReportTableCell(
                                formatAmt(data.transfer),
                                colWidth,
                                textColor = if (data.transfer >= 0.0) Color(0xFF0369A1) else Color(0xFFC2410C),
                                fontWeight = FontWeight.SemiBold,
                                cellBg = Color(0xFFF0F9FF)
                            )
                            if (showClBal) ReportTableCell(
                                formatAmt(closingBalance),
                                colWidth,
                                fontWeight = FontWeight.ExtraBold,
                                textColor = if (closingBalance >= 0.0) Color(0xFF166534) else Color(0xFF991B1B),
                                cellBg = if (closingBalance >= 0.0) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                            )
                        }

                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = expandVertically(tween(240)) + fadeIn(tween(220)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                        ) {
                            val memberMeals = remember(allMeals, member.name, fromDateObj, toDateObj) {
                                allMeals.filter {
                                    it.name == member.name && it.date.time >= fromDateObj.time && it.date.time <= toDateObj.time
                                }.sortedBy { it.date }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFFF1F5F9))
                                    .padding(8.dp)
                            ) {
                                MemberTransactionDetailsView(
                                    memberName = member.name,
                                    transactions = memberMeals
                                )
                            }
                        }
                    }
                }

                // Combined Totals Footer Row
                if (reportDataList.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFE0E7FF))
                                .height(IntrinsicSize.Min)
                        ) {
                            ReportTableCell("TOTAL", nameWidth, Color(0xFF1E3A8A), true, FontWeight.ExtraBold)
                            if (showOpBal) ReportTableCell(formatAmt(totalOp), colWidth, Color(0xFF1E293B), true, FontWeight.Bold)
                            if (showReceipt) ReportTableCell(formatAmt(totalReceipt), colWidth, Color(0xFF15803D), true, FontWeight.Bold)
                            if (showTrIn) ReportTableCell(
                                formatAmt(if (showReceipt) totalPureTrIn else totalTrIn),
                                colWidth,
                                Color(0xFF0369A1),
                                true,
                                FontWeight.Bold
                            )
                            if (showTrOut) ReportTableCell(formatAmt(totalTrOut), colWidth, Color(0xFFB45309), true, FontWeight.Bold)
                            if (showExp) ReportTableCell(formatAmt(totalExp), colWidth, Color(0xFFBE123C), true, FontWeight.Bold)
                            if (showTransfer) ReportTableCell(formatAmt(totalTransfer), colWidth, Color(0xFF0369A1), true, FontWeight.Bold)
                            if (showClBal) ReportTableCell(
                                formatAmt(totalCl),
                                colWidth,
                                textColor = if (totalCl >= 0.0) Color(0xFF166534) else Color(0xFF991B1B),
                                isHeader = true,
                                fontWeight = FontWeight.ExtraBold,
                                cellBg = if (totalCl >= 0.0) Color(0xFFBBF7D0) else Color(0xFFFECACA)
                            )
                        }
                    }
                }
            }
            com.kushal.mealapp.GlobalCalculatorOverlay()
        }
    }
}

@Composable
fun VerticalCardView(
    reportDataList: List<MemberReportData>,
    allMeals: List<Meal1>,
    fromDateObj: Date,
    toDateObj: Date,
    showTransferColumn: Boolean = false
) {
    var expandedMemberId by remember { mutableStateOf<Long?>(null) }
    var selectedTxFilter by remember { mutableStateOf(MemberTxFilter.ALL) }

    fun onTileClick(memberId: Long, filter: MemberTxFilter) {
        if (expandedMemberId == memberId && selectedTxFilter == filter) {
            expandedMemberId = null
        } else {
            expandedMemberId = memberId
            selectedTxFilter = filter
        }
    }

    val receiptByMember = remember(reportDataList, allMeals, fromDateObj, toDateObj) {
        reportDataList.associate { data ->
            val sum = allMeals.filter {
                it.name == data.member.name &&
                    it.date.time >= fromDateObj.time && it.date.time <= toDateObj.time &&
                    (it.item.startsWith("Receipt", ignoreCase = true) || it.item == "Deposit")
            }.sumOf { it.price }
            data.member.id to sum
        }
    }
    val pureTransferInByMember = remember(reportDataList, allMeals, fromDateObj, toDateObj) {
        reportDataList.associate { data ->
            val sum = allMeals.filter {
                it.name == data.member.name &&
                    it.date.time >= fromDateObj.time && it.date.time <= toDateObj.time &&
                    it.item == "Transfer In"
            }.sumOf { it.price }
            data.member.id to sum
        }
    }

    val totalOp = remember(reportDataList) { reportDataList.sumOf { it.openingBalance } }
    val totalReceipt = remember(receiptByMember) { receiptByMember.values.sum() }
    val totalPureTrIn = remember(pureTransferInByMember) { pureTransferInByMember.values.sum() }
    val totalTrIn = remember(reportDataList) { reportDataList.sumOf { it.transferIn } }
    val totalExp = remember(reportDataList) { reportDataList.sumOf { it.expenditure } }
    val totalTrOut = remember(reportDataList) { reportDataList.sumOf { it.transferOut } }
    val totalCl = remember(reportDataList) { reportDataList.sumOf { it.closingBalance } }

    val avatarGradients = remember {
        listOf(
            listOf(Color(0xFF1E40AF), Color(0xFF3B82F6)),
            listOf(Color(0xFF6D28D9), Color(0xFFA855F7)),
            listOf(Color(0xFF0F766E), Color(0xFF14B8A6)),
            listOf(Color(0xFFC2410C), Color(0xFFF97316)),
            listOf(Color(0xFFBE123C), Color(0xFFF43F5E))
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        itemsIndexed(reportDataList) { idx, data ->
            val member = data.member
            val openingBalance = data.openingBalance
            val receipt = receiptByMember[member.id] ?: 0.0
            val pureTrIn = pureTransferInByMember[member.id] ?: 0.0
            val transferIn = data.transferIn
            val expenditure = data.expenditure
            val transferOut = data.transferOut
            val closingBalance = data.closingBalance

            val isExpanded = expandedMemberId == member.id
            val chevronRotation by animateFloatAsState(
                targetValue = if (isExpanded) 180f else 0f,
                animationSpec = tween(220),
                label = "chevronRotation"
            )
            val grad = avatarGradients[idx % avatarGradients.size]

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .padding(14.dp)
                        .animateContentSize()
                ) {
                    // Header: Gradient Avatar + Name + Closing Balance Pill + Animated Chevron
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedMemberId = if (isExpanded) null else member.id },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(grad)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = member.name.firstOrNull()?.uppercase() ?: "A",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = member.name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitle = when {
                                    !member.accountName.isNullOrBlank() && member.accountName != member.name -> member.accountName
                                    !member.accountType.isNullOrBlank() -> member.accountType
                                    else -> "Personal Account"
                                }
                                Text(
                                    text = subtitle,
                                    fontSize = 11.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (closingBalance >= 0.0) Color(0xFFDCFCE7) else Color(0xFFFEE2E2),
                                border = BorderStroke(
                                    0.5.dp,
                                    if (closingBalance >= 0.0) Color(0xFF86EFAC) else Color(0xFFFCA5A5)
                                )
                            ) {
                                Text(
                                    text = "₹${formatAmt(closingBalance)}",
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    color = if (closingBalance >= 0.0) Color(0xFF166534) else Color(0xFF991B1B),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = if (isExpanded) "Hide transactions" else "View transactions",
                                tint = Color(0xFF64748B),
                                modifier = Modifier
                                    .size(20.dp)
                                    .rotate(chevronRotation)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Colorful Metric Tiles Grid
                    if (showTransferColumn) {
                        // Group Report Card View (preserves Transfer semantics)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ReportMetricTile("Opening", "₹${formatAmt(openingBalance)}", Color(0xFF334155), Color(0xFFF1F5F9), Modifier.weight(1f))
                            ReportMetricTile("Tr. In / Paid", "₹${formatAmt(transferIn)}", Color(0xFF0369A1), Color(0xFFE0F2FE), Modifier.weight(1f))
                            ReportMetricTile("Expense", "₹${formatAmt(expenditure)}", Color(0xFFBE123C), Color(0xFFFFE4E6), Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ReportMetricTile(
                                "Transfer",
                                "₹${formatAmt(data.transfer)}",
                                if (data.transfer >= 0.0) Color(0xFF0369A1) else Color(0xFFC2410C),
                                if (data.transfer >= 0.0) Color(0xFFE0F2FE) else Color(0xFFFFEDD5),
                                Modifier.weight(1f)
                            )
                            ReportMetricTile(
                                "Closing Bal",
                                "₹${formatAmt(closingBalance)}",
                                if (closingBalance >= 0.0) Color(0xFF166534) else Color(0xFF991B1B),
                                if (closingBalance >= 0.0) Color(0xFFDCFCE7) else Color(0xFFFEE2E2),
                                Modifier.weight(1f),
                                isBold = true
                            )
                        }
                    } else {
                        // Personal Account Report Card View (Receipt, Transfer In, Transfer Out & Expenditure are clickable filters!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ReportMetricTile("Opening", "₹${formatAmt(openingBalance)}", Color(0xFF334155), Color(0xFFF1F5F9), Modifier.weight(1f))
                            ReportMetricTile(
                                label = "Receipt",
                                value = "₹${formatAmt(receipt)}",
                                valueColor = Color(0xFF15803D),
                                bgColor = Color(0xFFDCFCE7),
                                modifier = Modifier.weight(1f),
                                isSelected = isExpanded && selectedTxFilter == MemberTxFilter.RECEIPT,
                                onClick = { onTileClick(member.id, MemberTxFilter.RECEIPT) }
                            )
                            ReportMetricTile(
                                label = "Transfer In",
                                value = "₹${formatAmt(pureTrIn)}",
                                valueColor = Color(0xFF0369A1),
                                bgColor = Color(0xFFE0F2FE),
                                modifier = Modifier.weight(1f),
                                isSelected = isExpanded && selectedTxFilter == MemberTxFilter.TRANSFER_IN,
                                onClick = { onTileClick(member.id, MemberTxFilter.TRANSFER_IN) }
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ReportMetricTile(
                                label = "Transfer Out",
                                value = "₹${formatAmt(transferOut)}",
                                valueColor = Color(0xFFB45309),
                                bgColor = Color(0xFFFEF3C7),
                                modifier = Modifier.weight(1f),
                                isSelected = isExpanded && selectedTxFilter == MemberTxFilter.TRANSFER_OUT,
                                onClick = { onTileClick(member.id, MemberTxFilter.TRANSFER_OUT) }
                            )
                            ReportMetricTile(
                                label = "Expenditure",
                                value = "₹${formatAmt(expenditure)}",
                                valueColor = Color(0xFFBE123C),
                                bgColor = Color(0xFFFFE4E6),
                                modifier = Modifier.weight(1f),
                                isSelected = isExpanded && selectedTxFilter == MemberTxFilter.EXPENDITURE,
                                onClick = { onTileClick(member.id, MemberTxFilter.EXPENDITURE) }
                            )
                            ReportMetricTile(
                                label = "Closing Bal",
                                value = "₹${formatAmt(closingBalance)}",
                                valueColor = if (closingBalance >= 0.0) Color(0xFF166534) else Color(0xFF991B1B),
                                bgColor = if (closingBalance >= 0.0) Color(0xFFDCFCE7) else Color(0xFFFEE2E2),
                                modifier = Modifier.weight(1f),
                                isBold = true
                            )
                        }
                    }

                    // Expanded Transaction Log below card
                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = expandVertically(tween(240)) + fadeIn(tween(220)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                    ) {
                        val activeFilter = if (showTransferColumn) MemberTxFilter.ALL else selectedTxFilter
                        val memberMeals = remember(allMeals, member.name, fromDateObj, toDateObj, activeFilter) {
                            allMeals.filter { meal ->
                                val inRange = meal.name == member.name &&
                                    meal.date.time >= fromDateObj.time &&
                                    meal.date.time <= toDateObj.time
                                if (!inRange) return@filter false
                                when (activeFilter) {
                                    MemberTxFilter.ALL -> true
                                    MemberTxFilter.RECEIPT ->
                                        meal.item.startsWith("Receipt", ignoreCase = true) ||
                                            meal.item.equals("Deposit", ignoreCase = true)
                                    MemberTxFilter.TRANSFER_IN ->
                                        meal.item.equals("Transfer In", ignoreCase = true)
                                    MemberTxFilter.TRANSFER_OUT ->
                                        meal.item.equals("Transfer Out", ignoreCase = true)
                                    MemberTxFilter.EXPENDITURE ->
                                        !meal.item.startsWith("Receipt", ignoreCase = true) &&
                                            !meal.item.equals("Deposit", ignoreCase = true) &&
                                            !meal.item.equals("Transfer In", ignoreCase = true) &&
                                            !meal.item.equals("Transfer Out", ignoreCase = true)
                                }
                            }.sortedBy { it.date }
                        }

                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)
                            if (!showTransferColumn) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    MemberTxFilter.entries.forEach { f ->
                                        val isFilterSelected = selectedTxFilter == f
                                        FilterChip(
                                            selected = isFilterSelected,
                                            onClick = { selectedTxFilter = f },
                                            label = {
                                                Text(
                                                    text = f.label,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isFilterSelected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            MemberTransactionDetailsView(
                                memberName = member.name,
                                transactions = memberMeals,
                                filterLabel = if (activeFilter == MemberTxFilter.ALL) "" else activeFilter.label
                            )
                        }
                    }
                }
            }
        }

        // Gradient Hero Combined Summary Card
        if (reportDataList.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(listOf(Color(0xFF0F2942), Color(0xFF1E40AF)))
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "📊 All Accounts Summary",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (totalCl >= 0.0) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                            ) {
                                Text(
                                    text = "Net: ₹${formatAmt(totalCl)}",
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    color = if (totalCl >= 0.0) Color(0xFF166534) else Color(0xFF991B1B),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        if (showTransferColumn) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ReportDarkMetricTile("Total Opening", "₹${formatAmt(totalOp)}", Color(0xFFE2E8F0), Modifier.weight(1f))
                                ReportDarkMetricTile("Total Tr. In", "₹${formatAmt(totalTrIn)}", Color(0xFF7DD3FC), Modifier.weight(1f))
                                ReportDarkMetricTile("Total Exp.", "₹${formatAmt(totalExp)}", Color(0xFFFDA4AF), Modifier.weight(1f))
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ReportDarkMetricTile("Total Opening", "₹${formatAmt(totalOp)}", Color(0xFFE2E8F0), Modifier.weight(1f))
                                ReportDarkMetricTile("Total Receipt", "₹${formatAmt(totalReceipt)}", Color(0xFF86EFAC), Modifier.weight(1f))
                                ReportDarkMetricTile("Total Tr. In", "₹${formatAmt(totalPureTrIn)}", Color(0xFF7DD3FC), Modifier.weight(1f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ReportDarkMetricTile("Total Tr. Out", "₹${formatAmt(totalTrOut)}", Color(0xFFFCD34D), Modifier.weight(1f))
                                ReportDarkMetricTile("Total Expense", "₹${formatAmt(totalExp)}", Color(0xFFFDA4AF), Modifier.weight(1f))
                                ReportDarkMetricTile(
                                    "Net Closing",
                                    "₹${formatAmt(totalCl)}",
                                    if (totalCl >= 0.0) Color(0xFF86EFAC) else Color(0xFFFCA5A5),
                                    Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    bgColor: Color,
    modifier: Modifier = Modifier,
    isBold: Boolean = false,
    isSelected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = when {
            isSelected -> BorderStroke(1.8.dp, valueColor)
            onClick != null -> BorderStroke(0.6.dp, valueColor.copy(alpha = 0.25f))
            else -> null
        },
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                color = valueColor.copy(alpha = if (isSelected) 1f else 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 12.sp,
                fontWeight = if (isBold || isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReportDarkMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MemberTransactionDetailsView(
    memberName: String,
    transactions: List<Meal1>,
    filterLabel: String = ""
) {
    val totalAmount = remember(transactions) {
        transactions.sumOf { meal ->
            val isInflow = meal.item.startsWith("Receipt", ignoreCase = true) ||
                meal.item.equals("Deposit", ignoreCase = true) ||
                meal.item.equals("Transfer In", ignoreCase = true)
            if (isInflow && meal.price >= 0) abs(meal.price) else -abs(meal.price)
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
        color = Color.White
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFEFF6FF))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val heading = if (filterLabel.isNotBlank()) {
                    "📋 $memberName • $filterLabel (${transactions.size} txns)"
                } else {
                    "📋 $memberName (${transactions.size} txns)"
                }
                Text(
                    text = heading,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1E3A8A)
                )
            }

            if (transactions.isEmpty()) {
                Text(
                    text = "No transactions found in the selected date range.",
                    fontSize = 12.sp,
                    color = Color(0xFF64748B),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                )
            } else {
                transactions.forEachIndexed { index, meal ->
                    val isReceipt = meal.item.startsWith("Receipt", ignoreCase = true) || meal.item.equals("Deposit", ignoreCase = true)
                    val isTransferIn = meal.item.equals("Transfer In", ignoreCase = true)
                    val isTransferOut = meal.item.equals("Transfer Out", ignoreCase = true)

                    val badgeIcon: androidx.compose.ui.graphics.vector.ImageVector
                    val badgeColor: Color
                    val badgeBg: Color
                    val sign: String
                    when {
                        isReceipt -> {
                            badgeIcon = Icons.Default.ArrowDownward
                            badgeColor = Color(0xFF15803D)
                            badgeBg = Color(0xFFDCFCE7)
                            sign = "+"
                        }
                        isTransferIn -> {
                            badgeIcon = Icons.Default.SwapHoriz
                            badgeColor = Color(0xFF0369A1)
                            badgeBg = Color(0xFFE0F2FE)
                            sign = "+"
                        }
                        isTransferOut -> {
                            badgeIcon = Icons.Default.SwapHoriz
                            badgeColor = Color(0xFFB45309)
                            badgeBg = Color(0xFFFEF3C7)
                            sign = "-"
                        }
                        else -> {
                            badgeIcon = Icons.Default.ArrowUpward
                            badgeColor = Color(0xFFBE123C)
                            badgeBg = Color(0xFFFFE4E6)
                            sign = "-"
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 7.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(badgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(badgeIcon, contentDescription = null, tint = badgeColor, modifier = Modifier.size(15.dp))
                            }
                            Column {
                                Text(meal.item, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = buildString {
                                        append(formatDate(meal.date))
                                        if (meal.expenditure.isNotBlank()) {
                                            append(" • ")
                                            append(meal.expenditure)
                                        }
                                    },
                                    fontSize = 10.sp,
                                    color = Color(0xFF64748B),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = "${sign}₹${formatAmt(abs(meal.price))}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                    if (index < transactions.lastIndex) {
                        HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 0.8.dp)
                    }
                }

                // Summary Total Footer
                val isNetPositive = totalAmount >= 0.0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isNetPositive) Color(0xFFDCFCE7) else Color(0xFFFEE2E2))
                        .padding(vertical = 7.dp, horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Period Net:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                    Text(
                        text = "${if (isNetPositive) "+" else "-"}₹${formatAmt(abs(totalAmount))}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isNetPositive) Color(0xFF166534) else Color(0xFF991B1B)
                    )
                }
            }
        }
    }
}

@Composable
fun MetricItem(label: String, value: String, textColor: Color = MaterialTheme.colorScheme.onSurface, fontWeight: FontWeight = FontWeight.Normal) {
    Column {
        Text(text = label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, fontSize = 13.sp, fontWeight = fontWeight, color = textColor)
    }
}

@Composable
fun ReportTableCell(
    text: String,
    width: Dp,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    isHeader: Boolean = false,
    fontWeight: FontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
    cellBg: Color = Color.Transparent,
    onClick: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .width(width)
            .background(cellBg)
            .border(0.5.dp, Color(0xFFE2E8F0))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 6.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            textAlign = TextAlign.Center,
            fontWeight = fontWeight,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatAmt(amount: Double): String {
    return String.format(Locale.US, "%.2f", amount)
}