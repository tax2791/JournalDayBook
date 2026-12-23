@file:OptIn(ExperimentalFoundationApi::class)
package database

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.ui.platform.LocalContext
import com.kushal.mealapp.BannerAdView
import com.kushal.mealapp.FormStyleCascadingCalendar
import java.util.Date
import java.util.Calendar
import java.util.Locale

private data class NormalizedGroupEntry(
    val groupKey: String,
    val memberName: String,
    val isExpenditure: Boolean,
    val isTransfer: Boolean,
    val receiverName: String = "",
    val amount: Double,
    val date: Date
)

/**
 * Calculates divided group expenditures, member deposits/paid credits, and member-to-member transfers.
 * - Any expenditure paid by a member is credited to that member's deposit/paid total (Tr. In).
 * - Total group expenditure is divided equally among all active members in the group (Exp.).
 * - A transfer from Member A to Member B adds +amount to A's Transfer and -amount to B's Transfer.
 */
fun calculateGroupMemberReports(
    activeMembers: List<Member>,
    allGroupTransactions: List<GroupTransaction>,
    legacyMeals: List<Meal1>,
    fromDateObj: Date,
    toDateObj: Date
): List<MemberReportData> {
    if (activeMembers.isEmpty()) return emptyList()

    val distinctNonBlankGroups = activeMembers
        .mapNotNull { it.accountName?.trim()?.takeIf { g -> g.isNotEmpty() } }
        .distinct()
    val useSinglePool = distinctNonBlankGroups.size <= 1

    fun groupKeyForMember(member: Member): String {
        return if (useSinglePool) "ALL"
        else member.accountName?.trim()?.takeIf { it.isNotEmpty() } ?: "Default Group"
    }

    fun groupKeyForName(groupName: String): String {
        return if (useSinglePool) "ALL"
        else groupName.trim().ifEmpty { "Default Group" }
    }

    val activeMemberNames = activeMembers.map { it.name }.toSet()
    val memberCountByName = activeMembers.groupingBy { it.name }.eachCount()
    val entries = mutableListOf<NormalizedGroupEntry>()

    allGroupTransactions.forEach { tx ->
        when (tx.transactionType) {
            "TRANSFER" -> {
                entries.add(
                    NormalizedGroupEntry(
                        groupKey = groupKeyForName(tx.groupName),
                        memberName = tx.memberName,
                        isExpenditure = false,
                        isTransfer = true,
                        receiverName = tx.category,
                        amount = tx.amount,
                        date = tx.date
                    )
                )
            }
            "EXPENDITURE" -> {
                entries.add(
                    NormalizedGroupEntry(
                        groupKey = groupKeyForName(tx.groupName),
                        memberName = tx.memberName,
                        isExpenditure = true,
                        isTransfer = false,
                        amount = tx.amount,
                        date = tx.date
                    )
                )
            }
            else -> { // DEPOSIT
                entries.add(
                    NormalizedGroupEntry(
                        groupKey = groupKeyForName(tx.groupName),
                        memberName = tx.memberName,
                        isExpenditure = false,
                        isTransfer = false,
                        amount = tx.amount,
                        date = tx.date
                    )
                )
            }
        }
    }

    legacyMeals.forEach { meal ->
        if (meal.name in activeMemberNames && memberCountByName[meal.name] == 1) {
            val member = activeMembers.firstOrNull { it.name == meal.name }
            val gKey = if (member != null) groupKeyForMember(member) else "ALL"
            val isTransferOut = meal.item.equals("Transfer Out", ignoreCase = true)
            val isTransferIn = meal.item.equals("Transfer In", ignoreCase = true)
            val isDepositOrReceipt = meal.item.startsWith("Receipt", ignoreCase = true) ||
                meal.item.equals("Deposit", ignoreCase = true)

            when {
                isTransferOut -> {
                    // Sender paid money to another member -> +amount transfer adjustment for sender
                    entries.add(
                        NormalizedGroupEntry(
                            groupKey = gKey,
                            memberName = meal.name,
                            isExpenditure = false,
                            isTransfer = true,
                            receiverName = "",
                            amount = kotlin.math.abs(meal.price),
                            date = meal.date
                        )
                    )
                }
                isTransferIn -> {
                    // Receiver got money from another member -> -amount transfer adjustment for receiver
                    entries.add(
                        NormalizedGroupEntry(
                            groupKey = gKey,
                            memberName = "",
                            isExpenditure = false,
                            isTransfer = true,
                            receiverName = meal.name,
                            amount = kotlin.math.abs(meal.price),
                            date = meal.date
                        )
                    )
                }
                isDepositOrReceipt -> {
                    entries.add(
                        NormalizedGroupEntry(
                            groupKey = gKey,
                            memberName = meal.name,
                            isExpenditure = false,
                            isTransfer = false,
                            amount = meal.price,
                            date = meal.date
                        )
                    )
                }
                else -> {
                    entries.add(
                        NormalizedGroupEntry(
                            groupKey = gKey,
                            memberName = meal.name,
                            isExpenditure = true,
                            isTransfer = false,
                            amount = meal.price,
                            date = meal.date
                        )
                    )
                }
            }
        }
    }

    fun computeTransferNet(memberName: String, groupKey: String, startMs: Long, endMs: Long): Double {
        var net = 0.0
        entries.forEach { e ->
            if (e.isTransfer && e.groupKey == groupKey && e.date.time >= startMs && e.date.time < endMs) {
                if (e.memberName == memberName) net += e.amount
                if (e.receiverName == memberName) net -= e.amount
            }
        }
        return net
    }

    return activeMembers.map { member ->
        val gKey = groupKeyForMember(member)
        val groupSize = activeMembers.count { groupKeyForMember(it) == gKey }.coerceAtLeast(1)

        val priorGroupExp = entries
            .filter { it.isExpenditure && it.groupKey == gKey && it.date.time < fromDateObj.time }
            .sumOf { it.amount }
        val priorMemberCredit = entries
            .filter { !it.isTransfer && it.groupKey == gKey && it.memberName == member.name && it.date.time < fromDateObj.time }
            .sumOf { it.amount }
        val priorTransferNet = computeTransferNet(member.name, gKey, Long.MIN_VALUE, fromDateObj.time)

        val baseOpeningBalance = if (member.joinDate != null && member.joinDate.time > toDateObj.time) {
            0.0
        } else {
            member.openingBalance
        }

        val effectiveOpening = baseOpeningBalance + priorMemberCredit - (priorGroupExp / groupSize.toDouble()) + priorTransferNet

        val periodGroupExp = entries
            .filter { it.isExpenditure && it.groupKey == gKey && it.date.time >= fromDateObj.time && it.date.time <= toDateObj.time }
            .sumOf { it.amount }
        val periodMemberCredit = entries
            .filter { !it.isTransfer && it.groupKey == gKey && it.memberName == member.name && it.date.time >= fromDateObj.time && it.date.time <= toDateObj.time }
            .sumOf { it.amount }
        val periodTransferNet = computeTransferNet(member.name, gKey, fromDateObj.time, toDateObj.time + 1L)

        val dividedShare = periodGroupExp / groupSize.toDouble()
        val closingBalance = effectiveOpening + periodMemberCredit - dividedShare + periodTransferNet

        MemberReportData(
            member = member,
            openingBalance = effectiveOpening,
            transferIn = periodMemberCredit,
            expenditure = dividedShare,
            transferOut = 0.0,
            closingBalance = closingBalance,
            transfer = periodTransferNet
        )
    }
}

@Composable
fun GroupReportScreen(viewModel: MealViewModel) {
    val allMembers by viewModel.allMembers.collectAsState(initial = emptyList())
    val allMeals by viewModel.allMeals1.observeAsState(emptyList())
    val allGroupTransactions by viewModel.allGroupTransactions.collectAsState(initial = emptyList())

    // State for filtering and formatting
    var selectedFormat by remember { mutableStateOf(ReportViewFormat.TABLE) }
    var selectedColumns by remember { mutableStateOf(setOf("Op. Bal", "Tr. In", "Exp.", "Transfer", "Cl. Bal")) }
    val availableColumns = listOf("Op. Bal", "Tr. In", "Exp.", "Transfer", "Cl. Bal")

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

    val allGroupMembers = remember(allMembers) {
        allMembers.filter { it.type == "Group Member" }
    }
    val groupNames = remember(allGroupMembers) {
        val names = allGroupMembers
            .map { it.accountName?.trim()?.takeIf { g -> g.isNotEmpty() } ?: "Default Group" }
            .distinct()
            .sorted()
        listOf("All Groups") + names
    }
    var selectedGroup by remember { mutableStateOf("All Groups") }
    LaunchedEffect(groupNames) {
        if (selectedGroup !in groupNames) selectedGroup = "All Groups"
    }

    // Active members filtered strictly by date and selected Group
    val activeMembers = remember(allGroupMembers, selectedGroup, fromDateObj, toDateObj) {
        allGroupMembers.filter { member ->
            val jDate = member.joinDate
            val eDate = member.exitDate
            val isDateActive = (jDate == null || jDate.time <= toDateObj.time) && (eDate == null || eDate.time >= fromDateObj.time)
            val memberGroup = member.accountName?.trim()?.takeIf { g -> g.isNotEmpty() } ?: "Default Group"
            val isGroupMatch = selectedGroup == "All Groups" || memberGroup == selectedGroup
            isDateActive && isGroupMatch
        }
    }

    // Transactions strictly scoped to selected Group
    val groupScopedTransactions = remember(allGroupTransactions, selectedGroup) {
        if (selectedGroup == "All Groups") {
            allGroupTransactions
        } else {
            allGroupTransactions.filter { tx ->
                tx.groupName.trim().ifEmpty { "Default Group" } == selectedGroup
            }
        }
    }

    // Avoid mixing legacy meal1 entries if the same name exists in multiple groups
    val singleGroupLegacyMeals = remember(allMeals, allGroupMembers, activeMembers) {
        val nameGroupCounts = allGroupMembers
            .groupBy { it.name }
            .mapValues { (_, list) ->
                list.map { it.accountName?.trim()?.takeIf { g -> g.isNotEmpty() } ?: "Default Group" }.distinct().size
            }
        val activeNames = activeMembers.map { it.name }.toSet()
        allMeals.filter { meal -> meal.name in activeNames && (nameGroupCounts[meal.name] ?: 0) == 1 }
    }

    val reportDataList = remember(activeMembers, groupScopedTransactions, singleGroupLegacyMeals, fromDateObj, toDateObj) {
        calculateGroupMemberReports(
            activeMembers = activeMembers,
            allGroupTransactions = groupScopedTransactions,
            legacyMeals = singleGroupLegacyMeals,
            fromDateObj = fromDateObj,
            toDateObj = toDateObj
        )
    }

    val combinedGroupMeals = remember(singleGroupLegacyMeals, groupScopedTransactions) {
        val newGroupMeals = groupScopedTransactions.flatMap { tx ->
            when (tx.transactionType) {
                "TRANSFER" -> listOf(
                    Meal1(
                        id = tx.id.toInt(),
                        name = tx.memberName,
                        item = "Transfer to ${tx.category}",
                        expenditure = tx.description.ifBlank { "Member Transfer" },
                        price = tx.amount,
                        meal = 0,
                        date = tx.date
                    ),
                    Meal1(
                        id = -tx.id.toInt(),
                        name = tx.category,
                        item = "Transfer from ${tx.memberName}",
                        expenditure = tx.description.ifBlank { "Member Transfer" },
                        price = -tx.amount,
                        meal = 0,
                        date = tx.date
                    )
                )
                else -> listOf(
                    Meal1(
                        id = tx.id.toInt(),
                        name = tx.memberName.ifBlank { "Group Pool" },
                        item = if (tx.transactionType == "DEPOSIT") "Deposit" else "${tx.category} (Group)",
                        expenditure = tx.description.ifBlank { tx.category },
                        price = tx.amount,
                        meal = 0,
                        date = tx.date
                    )
                )
            }
        }
        singleGroupLegacyMeals + newGroupMeals
    }

    val relatedTransactions = remember(combinedGroupMeals, fromDateObj, toDateObj) {
        combinedGroupMeals.filter { meal ->
            meal.date.time >= fromDateObj.time && meal.date.time <= toDateObj.time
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
                    text = "👥 Group Report",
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
                    // Group Selector Chips (when 2+ groups exist)
                    if (groupNames.size > 2) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            groupNames.forEach { gName ->
                                FilterChip(
                                    selected = selectedGroup == gName,
                                    onClick = { selectedGroup = gName },
                                    label = { Text(gName, fontSize = 11.sp) }
                                )
                            }
                        }
                    }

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

                    Spacer(modifier = Modifier.height(8.dp))

                    // View Format Selection (Table, Vertical Cards)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("View Format:", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            ReportViewFormat.entries.forEach { format ->
                                InputChip(
                                    selected = selectedFormat == format,
                                    onClick = { selectedFormat = format },
                                    label = { Text(format.name.replace("_", " ")) }
                                )
                            }
                        }
                    }

                    // Column Selector (Only visible for Table View)
                    AnimatedVisibility(visible = selectedFormat == ReportViewFormat.TABLE) {
                        Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Text("Select Columns:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                availableColumns.forEach { col ->
                                    FilterChip(
                                        selected = selectedColumns.contains(col),
                                        onClick = {
                                            selectedColumns = if (selectedColumns.contains(col)) {
                                                selectedColumns - col
                                            } else {
                                                selectedColumns + col
                                            }
                                        },
                                        label = { Text(col) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Main Content Area with Format Switcher
            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(targetState = selectedFormat, label = "GroupViewFormatAnimation") { format ->
                    when (format) {
                        ReportViewFormat.TABLE -> TableView(reportDataList, combinedGroupMeals, fromDateObj, toDateObj, selectedColumns)
                        ReportViewFormat.CARDS -> VerticalCardView(reportDataList, combinedGroupMeals, fromDateObj, toDateObj, showTransferColumn = true)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            BannerAdView()
        }
    }
}
