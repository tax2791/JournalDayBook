package com.kushal.mealapp

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Card
import androidx.compose.material.Checkbox
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Divider
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Scaffold
import androidx.compose.material.ScrollableTabRow
import androidx.compose.material.Surface
import androidx.compose.material.Tab
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.TopAppBar
import androidx.compose.material.rememberScaffoldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.pow

// --- Models ---

data class EMIMonthly(
    val month: Int,
    val principal: Double,
    val interest: Double,
    val balance: Double
)

data class EMIResultData(
    val emi: Double,
    val totalPrincipal: Double,
    val totalInterest: Double,
    val totalPayment: Double,
    val breakdown: List<EMIMonthly>
)

data class AgeResultData(
    val years: Int,
    val months: Int,
    val days: Int,
    val totalMonths: Int,
    val totalWeeks: Int,
    val totalDays: Int
)

data class DateOffsetResultData(
    val formattedDate: String,
    val dateStr: String,
    val daysOffset: Int,
    val direction: String,
    val baseDateStr: String
)

data class WeatherData(
    val cityName: String,
    val country: String,
    val temperature: Double,
    val apparentTemperature: Double,
    val humidity: Int,
    val windSpeed: Double,
    val weatherCondition: String
)

data class SIPYearly(
    val year: Int,
    val invested: Double,
    val returns: Double,
    val totalValue: Double
)

enum class SIPFrequency(val label: String, val periodsPerYear: Int) {
    DAILY("Daily", 365),
    WEEKLY("Weekly", 52),
    FORTNIGHTLY("Fortnightly", 26),
    MONTHLY("Monthly", 12),
    QUARTERLY("Quarterly", 4),
    HALF_YEARLY("Half-Yearly", 2),
    YEARLY("Yearly", 1)
}

data class SIPResultData(
    val totalInvested: Double,
    val estimatedReturns: Double,
    val totalValue: Double,
    val frequencyLabel: String,
    val totalInstallments: Int,
    val breakdown: List<SIPYearly>
)

data class InterestYearly(
    val year: Int,
    val simpleTotal: Double,
    val compoundTotal: Double
)

data class InterestResultData(
    val principal: Double,
    val simpleInterest: Double,
    val simpleTotal: Double,
    val compoundInterest: Double,
    val compoundTotal: Double,
    val breakdown: List<InterestYearly>
)

enum class ConverterType(val title: String) {
    EMI("EMI"),
    SIP("SIP"),
    INTEREST("Interest (SI & CI)"),
    CONSTRUCTION("Construction"),
    AGE("Age"),
    FOREX("Forex (FX)"),
    WEATHER("Weather Report"),
    LENGTH("Length"),
    WEIGHT("Weight"),
    TEMPERATURE("Temperature")
}

// --- Main Container Screen ---

@Composable
fun EMICalculatorPage(onBack: () -> Unit) {
    val currentOnBack by rememberUpdatedState(onBack)
    var currentTab by remember { mutableStateOf(ConverterType.EMI) }
    val scaffoldState = rememberScaffoldState()
    val scope = rememberCoroutineScope()

    BackHandler(enabled = true) {
        when {
            scaffoldState.drawerState.isOpen -> scope.launch { scaffoldState.drawerState.close() }
            currentTab != ConverterType.EMI -> currentTab = ConverterType.EMI
            else -> currentOnBack()
        }
    }

    Scaffold(
        scaffoldState = scaffoldState,
        topBar = {
            TopAppBar(
                title = { Text("Smart Converter Hub", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { scope.launch { scaffoldState.drawerState.open() } }) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Open Converter Menu",
                            tint = Color.White
                        )
                    }
                },
                backgroundColor = Color(0xFF1565C0),
                contentColor = Color.White,
                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
                elevation = 0.dp
            )
        },
        drawerContent = {
            ConverterHubDrawerContent(
                currentTab = currentTab,
                onSelectTab = { tab ->
                    currentTab = tab
                    scope.launch { scaffoldState.drawerState.close() }
                },
                onBackHome = {
                    scope.launch { scaffoldState.drawerState.close() }
                    currentOnBack()
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF1565C0), Color(0xFFE3F2FD), Color(0xFFF8FAFC))
                    )
                )
        ) {
            // Scrollable Tab Row for all converter categories
            ScrollableTabRow(
                selectedTabIndex = currentTab.ordinal,
                backgroundColor = Color(0xFF1565C0),
                contentColor = Color.White,
                edgePadding = 12.dp
            ) {
                ConverterType.values().forEach { tab ->
                    Tab(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        text = {
                            Text(
                                tab.title,
                                fontWeight = if (currentTab == tab) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(250)) togetherWith fadeOut(animationSpec = tween(250))
                    },
                    label = "ConverterSwitcher"
                ) { activeTab ->
                    when (activeTab) {
                        ConverterType.EMI -> EMICalculatorContent()
                        ConverterType.SIP -> SIPCalculatorContent()
                        ConverterType.INTEREST -> InterestCalculatorContent()
                        ConverterType.CONSTRUCTION -> ConstructionCalculatorContent()
                        ConverterType.AGE -> AgeCalculatorContent()
                        ConverterType.FOREX -> LiveForexConverterContent()
                        ConverterType.WEATHER -> WeatherReportContent()
                        ConverterType.LENGTH -> UnitConverterContent(
                            categoryName = "Length Converter",
                            units = listOf("Meters", "Kilometers", "Centimeters", "Millimeters", "Miles", "Yards", "Feet", "Inches"),
                            defaultFrom = "Meters",
                            defaultTo = "Feet",
                            conversionLogic = ::convertLength
                        )
                        ConverterType.WEIGHT -> UnitConverterContent(
                            categoryName = "Weight & Mass Converter",
                            units = listOf("Kilograms", "Grams", "Milligrams", "Pounds (lbs)", "Ounces (oz)", "Metric Tons"),
                            defaultFrom = "Kilograms",
                            defaultTo = "Pounds (lbs)",
                            conversionLogic = ::convertWeight
                        )
                        ConverterType.TEMPERATURE -> UnitConverterContent(
                            categoryName = "Temperature Converter",
                            units = listOf("Celsius (°C)", "Fahrenheit (°F)", "Kelvin (K)"),
                            defaultFrom = "Celsius (°C)",
                            defaultTo = "Fahrenheit (°F)",
                            conversionLogic = ::convertTemperature
                        )
                    }
                }
            }

            // Bottom Back Button & Banner Ad (always kept above system navigation bar, even for PRO users with no ad)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(top = 6.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Button(
                    onClick = {
                        if (currentTab != ConverterType.EMI) {
                            currentTab = ConverterType.EMI
                        } else {
                            onBack()
                        }
                    },
                    modifier = Modifier.height(38.dp),
                    shape = RoundedCornerShape(19.dp),
                    colors = ButtonDefaults.buttonColors(backgroundColor = Color.Transparent),
                    contentPadding = PaddingValues(0.dp),
                    elevation = ButtonDefaults.elevation(defaultElevation = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color(0xFFE91E63), Color(0xFF9C27B0), Color(0xFF3F51B5))
                                ),
                                shape = RoundedCornerShape(19.dp)
                            )
                            .padding(horizontal = 22.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Back",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                BannerAdView()
            }
        }
    }
}

@Composable
private fun ConverterHubDrawerContent(
    currentTab: ConverterType,
    onSelectTab: (ConverterType) -> Unit,
    onBackHome: () -> Unit
) {
    val financialTabs = listOf(
        ConverterType.EMI to "🏦",
        ConverterType.SIP to "📈",
        ConverterType.INTEREST to "💰"
    )
    val utilityTabs = listOf(
        ConverterType.CONSTRUCTION to "🧱",
        ConverterType.AGE to "🎂",
        ConverterType.FOREX to "💱",
        ConverterType.WEATHER to "🌤️"
    )
    val unitTabs = listOf(
        ConverterType.LENGTH to "📏",
        ConverterType.WEIGHT to "⚖️",
        ConverterType.TEMPERATURE to "🌡️"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .windowInsetsPadding(WindowInsets.systemBars)
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xFF0F2942), Color(0xFF1565C0), Color(0xFF0288D1))
                    )
                )
                .padding(18.dp)
        ) {
            Column {
                Text(
                    text = "📊 Smart Converter Hub",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Financial, Date & Unit Tools",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }

        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DrawerSectionLabel("FINANCIAL CALCULATORS")
            financialTabs.forEach { (tab, emoji) ->
                ConverterDrawerItem(tab, emoji, currentTab == tab) { onSelectTab(tab) }
            }

            Divider(modifier = Modifier.padding(vertical = 6.dp), color = Color(0xFFE2E8F0))
            DrawerSectionLabel("DATE & LIVE TOOLS")
            utilityTabs.forEach { (tab, emoji) ->
                ConverterDrawerItem(tab, emoji, currentTab == tab) { onSelectTab(tab) }
            }

            Divider(modifier = Modifier.padding(vertical = 6.dp), color = Color(0xFFE2E8F0))
            DrawerSectionLabel("UNIT CONVERTERS")
            unitTabs.forEach { (tab, emoji) ->
                ConverterDrawerItem(tab, emoji, currentTab == tab) { onSelectTab(tab) }
            }

            Divider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFFE2E8F0))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFFFEBEE),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onBackHome() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color(0xFFC62828), modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Back to Home",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFC62828)
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerSectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = Color(0xFF64748B),
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@Composable
private fun ConverterDrawerItem(
    tab: ConverterType,
    emoji: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Color(0xFFE0F2FE) else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(emoji, fontSize = 17.sp)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = tab.title,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color(0xFF0369A1) else Color(0xFF1E293B)
            )
        }
    }
}

// --- Tab 1: Animated EMI Screen ---

@Composable
fun EMICalculatorContent() {
    val context = LocalContext.current
    var principal by remember { mutableStateOf("") }
    var interest by remember { mutableStateOf("") }
    var tenureMonths by remember { mutableStateOf("") }
    var resultData by remember { mutableStateOf<EMIResultData?>(null) }
    var lastCalcRate by remember { mutableStateOf(0.0) }
    var lastCalcTenure by remember { mutableStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                elevation = 4.dp,
                backgroundColor = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("Loan Parameters", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0D47A1))
                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = principal,
                        onValueChange = { principal = it; errorMessage = null },
                        label = { Text("Principal Amount (₹)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = interest,
                        onValueChange = { interest = it; errorMessage = null },
                        label = { Text("Annual Interest Rate (%)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = tenureMonths,
                        onValueChange = { tenureMonths = it; errorMessage = null },
                        label = { Text("Loan Tenure (Months)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            val computed = computeEMI(principal, interest, tenureMonths)
                            if (computed != null) {
                                resultData = computed
                                lastCalcRate = interest.toDoubleOrNull() ?: 0.0
                                lastCalcTenure = tenureMonths.toIntOrNull() ?: computed.breakdown.size
                                errorMessage = null
                            } else {
                                errorMessage = "Please enter valid positive numbers."
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF1565C0))
                    ) {
                        Text("Calculate EMI", fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(errorMessage!!, color = MaterialTheme.colors.error, fontSize = 13.sp)
                    }
                }
            }
        }

        resultData?.let { data ->
            item {
                val animatedEMI by animateFloatAsState(
                    targetValue = data.emi.toFloat(),
                    animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                    label = "EMIAnimation"
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    elevation = 6.dp,
                    backgroundColor = Color(0xFF0D47A1)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Monthly Installment", color = Color(0xFF90CAF9), fontSize = 13.sp)
                                Text(
                                    text = "₹${"%.2f".format(animatedEMI)}",
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }

                            database.ExportMenuButton(
                                onExportPdf = {
                                    val pdfFile = EmiReportExporter.exportToPdf(
                                        context = context,
                                        annualRatePercent = lastCalcRate,
                                        tenureMonths = lastCalcTenure,
                                        data = data
                                    )
                                    if (pdfFile != null) {
                                        Toast.makeText(context, "EMI PDF Exported ✅", Toast.LENGTH_SHORT).show()
                                        database.MemberReportExporter.shareOrOpenFile(
                                            context, pdfFile, "application/pdf", "Share EMI Report PDF"
                                        )
                                    } else {
                                        Toast.makeText(context, "Failed to export EMI PDF", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onExportExcel = {
                                    val csvFile = EmiReportExporter.exportToExcelCsv(
                                        context = context,
                                        annualRatePercent = lastCalcRate,
                                        tenureMonths = lastCalcTenure,
                                        data = data
                                    )
                                    if (csvFile != null) {
                                        Toast.makeText(context, "EMI Excel CSV Exported ✅", Toast.LENGTH_SHORT).show()
                                        database.MemberReportExporter.shareOrOpenFile(
                                            context, csvFile, "text/csv", "Share EMI Report CSV"
                                        )
                                    } else {
                                        Toast.makeText(context, "Failed to export EMI Excel CSV", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Divider(color = Color.White.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(12.dp))

                        MetricRow("Total Principal", "₹${"%.2f".format(data.totalPrincipal)}")
                        MetricRow("Total Interest", "₹${"%.2f".format(data.totalInterest)}")
                        MetricRow("Total Repayment", "₹${"%.2f".format(data.totalPayment)}")
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    backgroundColor = Color(0xFF1976D2),
                    elevation = 2.dp
                ) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Month", modifier = Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Principal", modifier = Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Interest", modifier = Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Balance", modifier = Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            itemsIndexed(data.breakdown) { index, item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    elevation = 1.dp,
                    backgroundColor = if (index % 2 == 0) Color(0xFFF1F8FE) else Color.White
                ) {
                    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${item.month}", modifier = Modifier.weight(1f), fontSize = 13.sp)
                        Text("₹${"%.0f".format(item.principal)}", modifier = Modifier.weight(1f), fontSize = 13.sp)
                        Text("₹${"%.0f".format(item.interest)}", modifier = Modifier.weight(1f), fontSize = 13.sp)
                        Text("₹${"%.0f".format(item.balance)}", modifier = Modifier.weight(1f), fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

// --- Tab 2: Age & Date Calculator Screen ---
@Composable
fun AgeCalculatorContent() {
    val currentCal = Calendar.getInstance()
    val currentYear = currentCal.get(Calendar.YEAR)
    val currentMonth = currentCal.get(Calendar.MONTH) + 1
    val currentDay = currentCal.get(Calendar.DAY_OF_MONTH)

    var ageCalcMode by remember { mutableStateOf("AGE") } // "AGE" or "DATE_OFFSET"

    var birthDay by remember { mutableStateOf(currentDay.toString()) }
    var birthMonth by remember { mutableStateOf(getMonthName(currentMonth)) }
    var birthYear by remember { mutableStateOf(currentYear.toString()) }

    var targetDay by remember { mutableStateOf(currentDay.toString()) }
    var targetMonth by remember { mutableStateOf(getMonthName(currentMonth)) }
    var targetYear by remember { mutableStateOf(currentYear.toString()) }

    var daysOffsetInput by remember { mutableStateOf("90") }
    var isAddDays by remember { mutableStateOf(true) } // true = Add Days (Future / Retirement), false = Subtract Days (Past Date)

    var activePicker by remember { mutableStateOf<String?>(null) }
    var includeBothDays by remember { mutableStateOf(true) }
    var ageResult by remember { mutableStateOf<AgeResultData?>(null) }
    var dateOffsetResult by remember { mutableStateOf<DateOffsetResultData?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = activePicker != null) {
        activePicker = null
    }

    val monthsList = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

    // Dynamic max days based on selected Month and Year
    val maxBirthDays = remember(birthMonth, birthYear) {
        getMaxDaysInMonth(birthMonth, birthYear)
    }
    val birthDaysList = remember(maxBirthDays) {
        (1..maxBirthDays).map { it.toString() }
    }

    val maxTargetDays = remember(targetMonth, targetYear) {
        getMaxDaysInMonth(targetMonth, targetYear)
    }
    val targetDaysList = remember(maxTargetDays) {
        (1..maxTargetDays).map { it.toString() }
    }

    // Auto-adjust selected day if it exceeds the maximum days in the newly selected month/year
    LaunchedEffect(maxBirthDays) {
        val currentDayInt = birthDay.toIntOrNull() ?: 1
        if (currentDayInt > maxBirthDays) {
            birthDay = maxBirthDays.toString()
        }
    }

    LaunchedEffect(maxTargetDays) {
        val currentDayInt = targetDay.toIntOrNull() ?: 1
        if (currentDayInt > maxTargetDays) {
            targetDay = maxTargetDays.toString()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Mode Switcher Pill Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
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
                    val modes = listOf("AGE" to "🎂 Calculate Age", "DATE_OFFSET" to "📅 Add / Subtract Days")
                    modes.forEach { (modeKey, modeTitle) ->
                        val isSelected = ageCalcMode == modeKey
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) Color(0xFF1565C0) else Color.Transparent)
                                .clickable {
                                    ageCalcMode = modeKey
                                    errorMessage = null
                                },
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
        }

        if (ageCalcMode == "AGE") {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    elevation = 4.dp,
                    backgroundColor = Color.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("Age & Date Difference", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0D47A1))
                        Spacer(modifier = Modifier.height(14.dp))

                        Text("Date of Birth / Start Date", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1565C0))
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                SelectDropdown(label = "Day", selected = birthDay, options = birthDaysList) { birthDay = it }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(modifier = Modifier.weight(1.4f)) {
                                SelectDropdown(label = "Month", selected = birthMonth, options = monthsList) { birthMonth = it }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            OutlinedTextField(
                                value = birthYear,
                                onValueChange = { birthYear = it },
                                label = { Text("Year") },
                                modifier = Modifier.weight(1.1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(10.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = { activePicker = "birth" },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE3F2FD))
                            ) {
                                Icon(Icons.Default.DateRange, contentDescription = "Open Calendar", tint = Color(0xFF1565C0))
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text("Calculate Age As Of / Target Date", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1565C0))
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                SelectDropdown(label = "Day", selected = targetDay, options = targetDaysList) { targetDay = it }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(modifier = Modifier.weight(1.4f)) {
                                SelectDropdown(label = "Month", selected = targetMonth, options = monthsList) { targetMonth = it }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            OutlinedTextField(
                                value = targetYear,
                                onValueChange = { targetYear = it },
                                label = { Text("Year") },
                                modifier = Modifier.weight(1.1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(10.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = { activePicker = "target" },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE3F2FD))
                            ) {
                                Icon(Icons.Default.DateRange, contentDescription = "Open Calendar", tint = Color(0xFF1565C0))
                            }
                        }

                        if (activePicker != null) {
                            Spacer(modifier = Modifier.height(14.dp))
                            val isBirth = activePicker == "birth"
                            val selYear = (if (isBirth) birthYear else targetYear).toIntOrNull() ?: currentYear
                            val selMonth = getMonthIndex(if (isBirth) birthMonth else targetMonth) - 1
                            val selDay = (if (isBirth) birthDay else targetDay).toIntOrNull() ?: currentDay

                            Card(
                                backgroundColor = Color(0xFFF8FAFC),
                                shape = RoundedCornerShape(12.dp),
                                elevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isBirth) "Select Birth Date" else "Select Target Date",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0D47A1)
                                        )
                                        TextButton(onClick = { activePicker = null }) {
                                            Text("Close", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    FormStyleCascadingCalendar(
                                        year = selYear,
                                        month = selMonth,
                                        selectedDay = selDay,
                                        onDateSelected = { y: Int, m: Int, d: Int ->
                                            if (isBirth) {
                                                birthYear = y.toString()
                                                birthMonth = getMonthName(m + 1)
                                                birthDay = d.toString()
                                            } else {
                                                targetYear = y.toString()
                                                targetMonth = getMonthName(m + 1)
                                                targetDay = d.toString()
                                            }
                                            activePicker = null
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { includeBothDays = !includeBothDays }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = includeBothDays,
                                onCheckedChange = { includeBothDays = it }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = "Include both start & end dates in day count",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0D47A1)
                                )
                                Text(
                                    text = "If checked, same date counts as 1 day (both days inclusive)",
                                    fontSize = 11.sp,
                                    color = Color.Gray
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                val computed = computeAge(
                                    birthDay.toIntOrNull() ?: 1,
                                    getMonthIndex(birthMonth),
                                    birthYear.toIntOrNull() ?: 2000,
                                    targetDay.toIntOrNull() ?: currentDay,
                                    getMonthIndex(targetMonth),
                                    targetYear.toIntOrNull() ?: currentYear,
                                    includeBothDays = includeBothDays
                                )
                                if (computed != null) {
                                    ageResult = computed
                                    errorMessage = null
                                } else {
                                    errorMessage = "Invalid date selection or birth date is after target date."
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF1565C0))
                        ) {
                            Text("Calculate Age", fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        if (errorMessage != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(errorMessage!!, color = MaterialTheme.colors.error, fontSize = 13.sp)
                        }
                    }
                }
            }

            ageResult?.let { result ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        elevation = 6.dp,
                        backgroundColor = Color(0xFF0D47A1)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("Exact Age Breakdown", color = Color(0xFF90CAF9), fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${result.years} Years, ${result.months} Months, ${result.days} Days",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Divider(color = Color.White.copy(alpha = 0.2f))
                            Spacer(modifier = Modifier.height(12.dp))

                            MetricRow("Total Months", "${result.totalMonths} months")
                            MetricRow("Total Weeks", "${result.totalWeeks} weeks")
                            MetricRow("Total Days", "${result.totalDays} days")
                        }
                    }
                }
            }
        } else {
            // DATE OFFSET MODE (Add or Subtract Days)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    elevation = 4.dp,
                    backgroundColor = Color.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("Add / Subtract Days Calculator", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0D47A1))
                        Text("Calculate expected future (retirement) date or past date by days", fontSize = 12.sp, color = Color.Gray)
                        Spacer(modifier = Modifier.height(14.dp))

                        // Base Date Selection
                        Text("Base Date (Start Date)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1565C0))
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                SelectDropdown(label = "Day", selected = birthDay, options = birthDaysList) { birthDay = it }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(modifier = Modifier.weight(1.4f)) {
                                SelectDropdown(label = "Month", selected = birthMonth, options = monthsList) { birthMonth = it }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            OutlinedTextField(
                                value = birthYear,
                                onValueChange = { birthYear = it },
                                label = { Text("Year") },
                                modifier = Modifier.weight(1.1f),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(10.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = { activePicker = "birth" },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE3F2FD))
                            ) {
                                Icon(Icons.Default.DateRange, contentDescription = "Open Calendar", tint = Color(0xFF1565C0))
                            }
                        }

                        if (activePicker != null) {
                            Spacer(modifier = Modifier.height(14.dp))
                            val selYear = birthYear.toIntOrNull() ?: currentYear
                            val selMonth = getMonthIndex(birthMonth) - 1
                            val selDay = birthDay.toIntOrNull() ?: currentDay

                            Card(
                                backgroundColor = Color(0xFFF8FAFC),
                                shape = RoundedCornerShape(12.dp),
                                elevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Select Base Date",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0D47A1)
                                        )
                                        TextButton(onClick = { activePicker = null }) {
                                            Text("Close", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    FormStyleCascadingCalendar(
                                        year = selYear,
                                        month = selMonth,
                                        selectedDay = selDay,
                                        onDateSelected = { y: Int, m: Int, d: Int ->
                                            birthYear = y.toString()
                                            birthMonth = getMonthName(m + 1)
                                            birthDay = d.toString()
                                            activePicker = null
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Calculation Direction
                        Text("Calculation Mode", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1565C0))
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { isAddDays = true },
                                modifier = Modifier.weight(1f).height(42.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = if (isAddDays) Color(0xFF2E7D32) else Color(0xFFE8F5E9)
                                )
                            ) {
                                Text(
                                    text = "➕Future / Retirement",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAddDays) Color.White else Color(0xFF2E7D32)
                                )
                            }

                            Button(
                                onClick = { isAddDays = false },
                                modifier = Modifier.weight(1f).height(42.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = if (!isAddDays) Color(0xFFD32F2F) else Color(0xFFFFEBEE)
                                )
                            ) {
                                Text(
                                    text = "➖Past Date",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (!isAddDays) Color.White else Color(0xFFD32F2F)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Days Input Field
                        OutlinedTextField(
                            value = daysOffsetInput,
                            onValueChange = { daysOffsetInput = it },
                            label = { Text("Number of Days (e.g. 90, 37, 365)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { includeBothDays = !includeBothDays }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = includeBothDays,
                                onCheckedChange = { includeBothDays = it }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = "Include both start & end dates in count",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0D47A1)
                                )
                                Text(
                                    text = "e.g. 30 Nov - 90 days = 2 Sep (Sep 2..30: 29 + Oct: 31 + Nov: 30 = 90 days)",
                                    fontSize = 11.sp,
                                    color = Color.Gray
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                val parsedDays = daysOffsetInput.toIntOrNull() ?: 0
                                val computed = computeDateOffset(
                                    birthDay.toIntOrNull() ?: 1,
                                    getMonthIndex(birthMonth),
                                    birthYear.toIntOrNull() ?: currentYear,
                                    parsedDays,
                                    isAdd = isAddDays,
                                    includeBothDays = includeBothDays
                                )
                                if (computed != null) {
                                    dateOffsetResult = computed
                                    errorMessage = null
                                } else {
                                    errorMessage = "Please enter a valid number of days."
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF1565C0))
                        ) {
                            Text(
                                text = if (isAddDays) "Calculate Future / Retirement Date" else "Calculate Date Back",
                                fontSize = 15.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (errorMessage != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(errorMessage!!, color = MaterialTheme.colors.error, fontSize = 13.sp)
                        }
                    }
                }
            }

            dateOffsetResult?.let { res ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        elevation = 6.dp,
                        backgroundColor = if (isAddDays) Color(0xFF1B5E20) else Color(0xFFB71C1C)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(res.direction, color = Color(0xFFA5D6A7), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = res.formattedDate,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Divider(color = Color.White.copy(alpha = 0.2f))
                            Spacer(modifier = Modifier.height(10.dp))

                            MetricRow("Base Date", res.baseDateStr)
                            MetricRow("Days Offset", "${res.daysOffset} days")
                            MetricRow("Calculated Date (ISO)", res.dateStr)
                        }
                    }
                }
            }
        }
    }
}

// --- Form-Style Cascading Calendar Picker ---

enum class CalendarViewMode { DAYS, MONTHS, YEARS_10 }

@Composable
fun FormStyleCascadingCalendar(
    year: Int,
    month: Int,
    selectedDay: Int,
    onDateSelected: (Int, Int, Int) -> Unit
) {
    var currentYear by remember(year) { mutableStateOf(year) }
    var currentMonth by remember(month) { mutableStateOf(month) }
    var viewMode by remember { mutableStateOf(CalendarViewMode.DAYS) }
    var decadeStartYear by remember { mutableStateOf((year / 10) * 10) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    when (viewMode) {
                        CalendarViewMode.DAYS -> {
                            if (currentMonth == 0) {
                                currentMonth = 11
                                currentYear -= 1
                            } else {
                                currentMonth -= 1
                            }
                        }
                        CalendarViewMode.MONTHS -> currentYear -= 1
                        CalendarViewMode.YEARS_10 -> decadeStartYear -= 10
                    }
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Previous", tint = Color(0xFF1565C0))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        viewMode = when (viewMode) {
                            CalendarViewMode.DAYS -> CalendarViewMode.MONTHS
                            CalendarViewMode.MONTHS -> CalendarViewMode.YEARS_10
                            CalendarViewMode.YEARS_10 -> CalendarViewMode.DAYS
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                val titleText = when (viewMode) {
                    CalendarViewMode.DAYS -> "${getMonthName(currentMonth + 1)} $currentYear"
                    CalendarViewMode.MONTHS -> "$currentYear"
                    CalendarViewMode.YEARS_10 -> "$decadeStartYear - ${decadeStartYear + 9}"
                }
                Text(
                    text = titleText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color(0xFF0D47A1)
                )
            }

            IconButton(
                onClick = {
                    when (viewMode) {
                        CalendarViewMode.DAYS -> {
                            if (currentMonth == 11) {
                                currentMonth = 0
                                currentYear += 1
                            } else {
                                currentMonth += 1
                            }
                        }
                        CalendarViewMode.MONTHS -> currentYear += 1
                        CalendarViewMode.YEARS_10 -> decadeStartYear += 10
                    }
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Next", tint = Color(0xFF1565C0))
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        when (viewMode) {
            CalendarViewMode.DAYS -> {
                val calendar = Calendar.getInstance().apply { set(currentYear, currentMonth, 1) }
                val maxDays = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
                val startDayOfWeek = (calendar.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY + 7) % 7

                val weekDays = listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    weekDays.forEach { dayName ->
                        Text(
                            text = dayName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(32.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                val totalCells = startDayOfWeek + maxDays
                val totalRows = (totalCells + 6) / 7

                for (row in 0 until totalRows) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            val dayNum = cellIndex - startDayOfWeek + 1

                            if (cellIndex >= startDayOfWeek && dayNum <= maxDays) {
                                val isSelected = (dayNum == selectedDay && currentYear == year && currentMonth == month)
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .padding(2.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) Color(0xFF1565C0) else Color.Transparent)
                                        .clickable {
                                            onDateSelected(currentYear, currentMonth, dayNum)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = dayNum.toString(),
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) Color.White else Color.DarkGray
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.size(32.dp))
                            }
                        }
                    }
                }
            }

            CalendarViewMode.MONTHS -> {
                val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.height(160.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(months) { index, mName ->
                        val isSelected = (index == currentMonth)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) Color(0xFF1565C0) else Color(0xFFE3F2FD))
                                .clickable {
                                    currentMonth = index
                                    viewMode = CalendarViewMode.DAYS
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mName,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else Color(0xFF0D47A1)
                            )
                        }
                    }
                }
            }

            CalendarViewMode.YEARS_10 -> {
                val yearsRange = (decadeStartYear - 1..(decadeStartYear + 10)).toList()
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.height(160.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(yearsRange) { y ->
                        val isSelected = (y == currentYear)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) Color(0xFF1565C0) else Color(0xFFE3F2FD))
                                .clickable {
                                    currentYear = y
                                    viewMode = CalendarViewMode.MONTHS
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = y.toString(),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else Color(0xFF0D47A1)
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- Tab 3: Live Forex Converter ---

@Composable
fun LiveForexConverterContent() {
    var amount by remember { mutableStateOf("1") }
    var baseCurrency by remember { mutableStateOf("USD") }
    var targetCurrency by remember { mutableStateOf("INR") }
    var convertedResult by remember { mutableStateOf<Double?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val currencyList = listOf("USD", "INR", "EUR", "GBP", "AED", "CAD", "JPY", "AUD", "SGD", "CNY")

    fun convert() {
        val parsed = amount.toDoubleOrNull()
        if (parsed == null) {
            errorText = "Enter a valid amount"
            return
        }
        isLoading = true
        errorText = null

        scope.launch {
            try {
                val rate = fetchLiveRate(baseCurrency, targetCurrency)
                convertedResult = parsed * rate
            } catch (e: Exception) {
                errorText = "Could not fetch rates. Check your internet connection."
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(baseCurrency, targetCurrency) {
        convert()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            elevation = 4.dp,
            backgroundColor = Color.White
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Live Exchange Rates", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0D47A1))
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SelectDropdown(label = "From", selected = baseCurrency, options = currencyList) { baseCurrency = it }
                    IconButton(
                        onClick = {
                            val temp = baseCurrency
                            baseCurrency = targetCurrency
                            targetCurrency = temp
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFE3F2FD))
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Swap", tint = Color(0xFF1565C0))
                    }
                    SelectDropdown(label = "To", selected = targetCurrency, options = currencyList) { targetCurrency = it }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = { convert() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF1565C0)),
                    enabled = !isLoading
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Convert", fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                if (errorText != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(errorText!!, color = MaterialTheme.colors.error, fontSize = 13.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (convertedResult != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                backgroundColor = Color(0xFFE8F5E9),
                elevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Conversion Result", fontSize = 13.sp, color = Color(0xFF2E7D32))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "$amount $baseCurrency = ${"%.4f".format(convertedResult)} $targetCurrency",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1B5E20)
                    )
                }
            }
        }
    }
}

// --- Tab 4: Global Weather Report Screen ---

@Composable
fun WeatherReportContent() {
    var cityName by remember { mutableStateOf("New Delhi") }
    var weatherData by remember { mutableStateOf<WeatherData?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun fetchWeatherForCity(query: String) {
        if (query.isBlank()) {
            errorText = "Please enter a city name"
            return
        }
        isLoading = true
        errorText = null

        scope.launch {
            val result = fetchWorldWeather(query.trim())
            if (result != null) {
                weatherData = result
                errorText = null
            } else {
                errorText = "City not found or network error. Please try again."
            }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        fetchWeatherForCity(cityName)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            elevation = 4.dp,
            backgroundColor = Color.White
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("World Weather Report", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0D47A1))
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = cityName,
                    onValueChange = { cityName = it },
                    label = { Text("Enter City (e.g. Tokyo, New York, Delhi)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = { fetchWeatherForCity(cityName) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF1565C0)),
                    enabled = !isLoading
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Get Weather", fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                if (errorText != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(errorText!!, color = MaterialTheme.colors.error, fontSize = 13.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        weatherData?.let { data ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                backgroundColor = Color(0xFF0D47A1),
                elevation = 6.dp
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("${data.cityName}, ${data.country}", color = Color(0xFF90CAF9), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${data.temperature}°C",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = data.weatherCondition,
                        fontSize = 15.sp,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Divider(color = Color.White.copy(alpha = 0.2f))
                    Spacer(modifier = Modifier.height(14.dp))

                    MetricRow("Feels Like", "${data.apparentTemperature}°C")
                    MetricRow("Humidity", "${data.humidity}%")
                    MetricRow("Wind Speed", "${data.windSpeed} km/h")
                }
            }
        }
    }
}

// --- Universal Reusable Unit Converter Component ---

@Composable
fun UnitConverterContent(
    categoryName: String,
    units: List<String>,
    defaultFrom: String,
    defaultTo: String,
    conversionLogic: (Double, String, String) -> Double
) {
    var inputValue by remember { mutableStateOf("1") }
    var fromUnit by remember { mutableStateOf(defaultFrom) }
    var toUnit by remember { mutableStateOf(defaultTo) }

    val parsed = inputValue.toDoubleOrNull()
    val output = if (parsed != null) conversionLogic(parsed, fromUnit, toUnit) else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            elevation = 4.dp,
            backgroundColor = Color.White
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(categoryName, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0D47A1))
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = inputValue,
                    onValueChange = { inputValue = it },
                    label = { Text("Value to Convert") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SelectDropdown(label = "From", selected = fromUnit, options = units) { fromUnit = it }
                    IconButton(
                        onClick = {
                            val temp = fromUnit
                            fromUnit = toUnit
                            toUnit = temp
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFE3F2FD))
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Swap", tint = Color(0xFF1565C0))
                    }
                    SelectDropdown(label = "To", selected = toUnit, options = units) { toUnit = it }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (output != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                backgroundColor = Color(0xFFE8F5E9),
                elevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Result", fontSize = 13.sp, color = Color(0xFF2E7D32))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "$inputValue $fromUnit =\n${"%.4f".format(output)} $toUnit",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1B5E20)
                    )
                }
            }
        }
    }
}

// --- Dropdown Picker Component ---

@Composable
fun SelectDropdown(label: String, selected: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        OutlinedButton(
            onClick = { expanded = true },
            shape = RoundedCornerShape(10.dp)
        ) {
            Text("$label: $selected", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF0D47A1))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(onClick = {
                    onSelect(option)
                    expanded = false
                }) {
                    Text(option, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun MetricRow(title: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
        Text(value, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

// --- Conversion Mathematics & Networking ---

fun getMonthIndex(monthName: String): Int {
    val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    return months.indexOf(monthName) + 1
}

fun getMonthName(monthNumber: Int): String {
    val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    return months.getOrElse(monthNumber - 1) { "January" }
}

fun getMaxDaysInMonth(monthName: String, yearStr: String): Int {
    val monthIndex = getMonthIndex(monthName) - 1
    val year = yearStr.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, monthIndex)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}

fun computeAge(
    bDay: Int, bMonth: Int, bYear: Int,
    tDay: Int, tMonth: Int, tYear: Int,
    includeBothDays: Boolean = true
): AgeResultData? {
    try {
        val birthCal = Calendar.getInstance().apply {
            set(bYear, bMonth - 1, bDay, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val targetCal = Calendar.getInstance().apply {
            set(tYear, tMonth - 1, tDay, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (birthCal.after(targetCal)) return null

        var years = tYear - bYear
        var months = tMonth - bMonth
        var days = tDay - bDay

        if (days < 0) {
            months -= 1
            val prevMonthCal = (targetCal.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
            days += prevMonthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        }

        if (months < 0) {
            years -= 1
            months += 12
        }

        val diffInMillis = targetCal.timeInMillis - birthCal.timeInMillis
        val baseTotalDays = (diffInMillis / (1000L * 60L * 60L * 24L)).toInt()

        val totalDays = if (includeBothDays) baseTotalDays + 1 else baseTotalDays
        val displayDays = if (includeBothDays && (years == 0 && months == 0)) days + 1 else days
        val totalWeeks = totalDays / 7
        val totalMonths = (years * 12) + months

        return AgeResultData(years, months, displayDays, totalMonths, totalWeeks, totalDays)
    } catch (e: Exception) {
        return null
    }
}

fun computeDateOffset(
    day: Int, month: Int, year: Int,
    daysOffset: Int,
    isAdd: Boolean,
    includeBothDays: Boolean = true
): DateOffsetResultData? {
    return try {
        if (daysOffset <= 0) return null

        val cal = Calendar.getInstance().apply {
            set(year, month - 1, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val baseFormat = SimpleDateFormat("EEE, dd MMM yyyy", Locale.US)
        val baseDateStr = baseFormat.format(cal.time)

        // For inclusive day calculation:
        // Spanning N days inclusive means stepping (N - 1) days from the base date
        val actualShift = if (includeBothDays && daysOffset > 0) daysOffset - 1 else daysOffset

        if (isAdd) {
            cal.add(Calendar.DAY_OF_YEAR, actualShift)
        } else {
            cal.add(Calendar.DAY_OF_YEAR, -actualShift)
        }

        val fullFormat = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.US)
        val shortFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        val modeLabel = if (includeBothDays) "Inclusive Count" else "Exact Step Count"
        val directionStr = if (isAdd) {
            "Future / Retirement Date ($daysOffset Days, $modeLabel)"
        } else {
            "Past Date Back ($daysOffset Days, $modeLabel)"
        }

        DateOffsetResultData(
            formattedDate = fullFormat.format(cal.time),
            dateStr = shortFormat.format(cal.time),
            daysOffset = daysOffset,
            direction = directionStr,
            baseDateStr = baseDateStr
        )
    } catch (e: Exception) {
        null
    }
}

fun computeEMI(principal: String, interest: String, tenureMonths: String): EMIResultData? {
    return try {
        val p = principal.toDouble()
        val annualRate = interest.toDouble()
        val n = tenureMonths.toInt()
        if (p <= 0 || annualRate <= 0 || n <= 0) return null

        val r = annualRate / (12.0 * 100.0)
        val emi = p * r * (1 + r).pow(n) / ((1 + r).pow(n) - 1)

        val breakdown = mutableListOf<EMIMonthly>()
        var remainingPrincipal = p

        for (month in 1..n) {
            val interestPayment = remainingPrincipal * r
            val principalPayment = emi - interestPayment
            remainingPrincipal -= principalPayment
            if (remainingPrincipal < 0) remainingPrincipal = 0.0
            breakdown.add(EMIMonthly(month, principalPayment, interestPayment, remainingPrincipal))
        }

        val totalPrincipal = breakdown.sumOf { it.principal }
        val totalInterest = breakdown.sumOf { it.interest }
        EMIResultData(emi, totalPrincipal, totalInterest, totalPrincipal + totalInterest, breakdown)
    } catch (e: Exception) {
        null
    }
}

suspend fun fetchLiveRate(base: String, target: String): Double {
    return withContext(Dispatchers.IO) {
        val url = URL("https://open.er-api.com/v6/latest/$base")
        val response = url.readText()
        val json = JSONObject(response)
        val rates = json.getJSONObject("rates")
        rates.getDouble(target)
    }
}

suspend fun fetchWorldWeather(cityName: String): WeatherData? {
    return withContext(Dispatchers.IO) {
        try {
            val encodedCity = URLEncoder.encode(cityName, "UTF-8")
            val geoUrl = URL("https://geocoding-api.open-meteo.com/v1/search?name=$encodedCity&count=1")
            val geoResponse = geoUrl.readText()
            val geoJson = JSONObject(geoResponse)
            if (!geoJson.has("results")) return@withContext null
            val results = geoJson.getJSONArray("results")
            if (results.length() == 0) return@withContext null

            val cityObj = results.getJSONObject(0)
            val lat = cityObj.getDouble("latitude")
            val lon = cityObj.getDouble("longitude")
            val name = cityObj.getString("name")
            val country = cityObj.optString("country", "")

            val weatherUrl = URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m")
            val weatherResponse = weatherUrl.readText()
            val weatherJson = JSONObject(weatherResponse)
            val current = weatherJson.getJSONObject("current")

            WeatherData(
                cityName = name,
                country = country,
                temperature = current.getDouble("temperature_2m"),
                apparentTemperature = current.getDouble("apparent_temperature"),
                humidity = current.getInt("relative_humidity_2m"),
                windSpeed = current.getDouble("wind_speed_10m"),
                weatherCondition = getWeatherCondition(current.getInt("weather_code"))
            )
        } catch (e: Exception) {
            null
        }
    }
}

fun getWeatherCondition(code: Int): String {
    return when (code) {
        0 -> "Clear sky"
        1, 2, 3 -> "Partly cloudy"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow fall"
        95, 96, 99 -> "Thunderstorm"
        else -> "Fair"
    }
}

fun convertLength(value: Double, from: String, to: String): Double {
    val toMeters = when (from) {
        "Meters" -> value
        "Kilometers" -> value * 1000.0
        "Centimeters" -> value / 100.0
        "Millimeters" -> value / 1000.0
        "Miles" -> value * 1609.344
        "Yards" -> value * 0.9144
        "Feet" -> value * 0.3048
        "Inches" -> value * 0.0254
        else -> value
    }
    return when (to) {
        "Meters" -> toMeters
        "Kilometers" -> toMeters / 1000.0
        "Centimeters" -> toMeters * 100.0
        "Millimeters" -> toMeters * 1000.0
        "Miles" -> toMeters / 1609.344
        "Yards" -> toMeters / 0.9144
        "Feet" -> toMeters / 0.3048
        "Inches" -> toMeters / 0.0254
        else -> toMeters
    }
}

fun convertWeight(value: Double, from: String, to: String): Double {
    val toGrams = when (from) {
        "Kilograms" -> value * 1000.0
        "Grams" -> value
        "Milligrams" -> value / 1000.0
        "Pounds (lbs)" -> value * 453.59237
        "Ounces (oz)" -> value * 28.349523
        "Metric Tons" -> value * 1000000.0
        else -> value
    }
    return when (to) {
        "Kilograms" -> toGrams / 1000.0
        "Grams" -> toGrams
        "Milligrams" -> toGrams * 1000.0
        "Pounds (lbs)" -> toGrams / 453.59237
        "Ounces (oz)" -> toGrams / 28.349523
        "Metric Tons" -> toGrams / 1000000.0
        else -> toGrams
    }
}

fun convertTemperature(value: Double, from: String, to: String): Double {
    val toCelsius = when (from) {
        "Celsius (°C)" -> value
        "Fahrenheit (°F)" -> (value - 32) * 5.0 / 9.0
        "Kelvin (K)" -> value - 273.15
        else -> value
    }
    return when (to) {
        "Celsius (°C)" -> toCelsius
        "Fahrenheit (°F)" -> (toCelsius * 9.0 / 5.0) + 32
        "Kelvin (K)" -> toCelsius + 273.15
        else -> toCelsius
    }
}

// --- SIP Calculator ---

@Composable
fun SIPCalculatorContent() {
    var investmentAmount by remember { mutableStateOf("") }
    var annualRate by remember { mutableStateOf("") }
    var durationYears by remember { mutableStateOf("") }
    var stepUpPercent by remember { mutableStateOf("") }
    var selectedFrequency by remember { mutableStateOf(SIPFrequency.MONTHLY) }
    var resultData by remember { mutableStateOf<SIPResultData?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                elevation = 4.dp,
                backgroundColor = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        "SIP Investment Parameters",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0D47A1)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        "Investment Frequency",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1565C0)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SIPFrequency.values().forEach { freq ->
                            val selected = selectedFrequency == freq
                            OutlinedButton(
                                onClick = {
                                    selectedFrequency = freq
                                    if (resultData != null) {
                                        computeSIP(investmentAmount, annualRate, durationYears, stepUpPercent, freq)?.let {
                                            resultData = it
                                        }
                                    }
                                },
                                modifier = Modifier.height(34.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    backgroundColor = if (selected) Color(0xFF1565C0) else Color(0xFFF1F8FE),
                                    contentColor = if (selected) Color.White else Color(0xFF0D47A1)
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                            ) {
                                Text(freq.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = investmentAmount,
                        onValueChange = { investmentAmount = it; errorMessage = null },
                        label = { Text("${selectedFrequency.label} Investment (₹)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = annualRate,
                        onValueChange = { annualRate = it; errorMessage = null },
                        label = { Text("Expected Annual Return (%)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = durationYears,
                        onValueChange = { durationYears = it; errorMessage = null },
                        label = { Text("Time Period (Years)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = stepUpPercent,
                        onValueChange = { stepUpPercent = it; errorMessage = null },
                        label = { Text("Annual Step-Up % (Optional, default 0)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            val computed = computeSIP(
                                investmentAmount,
                                annualRate,
                                durationYears,
                                stepUpPercent,
                                selectedFrequency
                            )
                            if (computed != null) {
                                resultData = computed
                                errorMessage = null
                            } else {
                                errorMessage = "Please enter valid positive numbers (Years 1–60)."
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF1565C0))
                    ) {
                        Text("Calculate SIP", fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(errorMessage!!, color = MaterialTheme.colors.error, fontSize = 13.sp)
                    }
                }
            }
        }

        resultData?.let { data ->
            item {
                val animatedTotal by animateFloatAsState(
                    targetValue = data.totalValue.toFloat(),
                    animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                    label = "SIPTotalAnimation"
                )
                val gainPercent = if (data.totalInvested > 0) {
                    (data.estimatedReturns / data.totalInvested) * 100.0
                } else 0.0

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    elevation = 6.dp,
                    backgroundColor = Color(0xFF0D47A1)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("Maturity Value (${data.frequencyLabel} SIP)", color = Color(0xFF90CAF9), fontSize = 13.sp)
                        Text(
                            text = "₹${"%.2f".format(animatedTotal)}",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Divider(color = Color.White.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(12.dp))

                        MetricRow("Frequency", "${data.frequencyLabel} (${data.totalInstallments} installments)")
                        MetricRow("Total Invested", "₹${"%.2f".format(data.totalInvested)}")
                        MetricRow("Est. Returns", "₹${"%.2f".format(data.estimatedReturns)}")
                        MetricRow("Wealth Gain", "${"%.1f".format(gainPercent)}%")
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    backgroundColor = Color(0xFF1976D2),
                    elevation = 2.dp
                ) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Year", modifier = Modifier.weight(0.6f), color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Invested", modifier = Modifier.weight(1.1f), color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Returns", modifier = Modifier.weight(1.1f), color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Total", modifier = Modifier.weight(1.2f), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            itemsIndexed(data.breakdown) { index, item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    elevation = 1.dp,
                    backgroundColor = if (index % 2 == 0) Color(0xFFF1F8FE) else Color.White
                ) {
                    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${item.year}", modifier = Modifier.weight(0.6f), fontSize = 13.sp)
                        Text("₹${"%.0f".format(item.invested)}", modifier = Modifier.weight(1.1f), fontSize = 13.sp)
                        Text("₹${"%.0f".format(item.returns)}", modifier = Modifier.weight(1.1f), fontSize = 13.sp, color = Color(0xFF2E7D32))
                        Text("₹${"%.0f".format(item.totalValue)}", modifier = Modifier.weight(1.2f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

fun computeSIP(
    installmentStr: String,
    rateStr: String,
    yearsStr: String,
    stepUpStr: String,
    frequency: SIPFrequency = SIPFrequency.MONTHLY
): SIPResultData? {
    val installment = installmentStr.toDoubleOrNull() ?: return null
    val rate = rateStr.toDoubleOrNull() ?: return null
    val years = yearsStr.toIntOrNull() ?: return null
    val stepUp = if (stepUpStr.isBlank()) 0.0 else (stepUpStr.toDoubleOrNull() ?: return null)

    if (installment <= 0 || rate < 0 || years !in 1..60 || stepUp < 0) return null

    val periodsPerYear = frequency.periodsPerYear
    val periodRate = rate / periodsPerYear.toDouble() / 100.0
    var currentInstallment = installment
    var totalInvested = 0.0
    var corpus = 0.0
    val breakdown = mutableListOf<SIPYearly>()

    for (yr in 1..years) {
        repeat(periodsPerYear) {
            totalInvested += currentInstallment
            corpus = (corpus + currentInstallment) * (1.0 + periodRate)
        }
        breakdown.add(
            SIPYearly(
                year = yr,
                invested = totalInvested,
                returns = corpus - totalInvested,
                totalValue = corpus
            )
        )
        if (stepUp > 0.0) {
            currentInstallment *= (1.0 + stepUp / 100.0)
        }
    }

    return SIPResultData(
        totalInvested = totalInvested,
        estimatedReturns = corpus - totalInvested,
        totalValue = corpus,
        frequencyLabel = frequency.label,
        totalInstallments = years * periodsPerYear,
        breakdown = breakdown
    )
}

// --- Simple & Compound Interest Calculator ---

@Composable
fun InterestCalculatorContent() {
    var mode by remember { mutableStateOf("BOTH") } // "SIMPLE", "COMPOUND", "BOTH"
    var principal by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var timeValue by remember { mutableStateOf("") }
    var timeUnit by remember { mutableStateOf("Years") } // "Years", "Months", "Days"
    var compoundingFreq by remember { mutableStateOf(1) } // 1=Yearly, 2=Half-Yearly, 4=Quarterly, 12=Monthly
    var resultData by remember { mutableStateOf<InterestResultData?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                elevation = 4.dp,
                backgroundColor = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        "Simple & Compound Interest",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0D47A1)
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Mode Selector: Simple | Compound | Compare Both
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("SIMPLE" to "Simple", "COMPOUND" to "Compound", "BOTH" to "Compare").forEach { (key, label) ->
                            val selected = mode == key
                            Button(
                                onClick = { mode = key },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = if (selected) Color(0xFF1565C0) else Color(0xFFE3F2FD),
                                    contentColor = if (selected) Color.White else Color(0xFF0D47A1)
                                ),
                                elevation = ButtonDefaults.elevation(defaultElevation = if (selected) 2.dp else 0.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp)
                            ) {
                                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = principal,
                        onValueChange = { principal = it; errorMessage = null },
                        label = { Text("Principal Amount (₹)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = rate,
                        onValueChange = { rate = it; errorMessage = null },
                        label = { Text("Annual Interest Rate (%)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = timeValue,
                        onValueChange = { timeValue = it; errorMessage = null },
                        label = { Text("Time Period ($timeUnit)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Time Unit Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Years", "Months", "Days").forEach { unit ->
                            val selected = timeUnit == unit
                            OutlinedButton(
                                onClick = { timeUnit = unit },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    backgroundColor = if (selected) Color(0xFF1565C0) else Color.Transparent,
                                    contentColor = if (selected) Color.White else Color(0xFF1565C0)
                                ),
                                contentPadding = PaddingValues(horizontal = 4.dp)
                            ) {
                                Text(unit, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (mode != "SIMPLE") {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            "Compounding Frequency",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1565C0)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(1 to "Yearly", 2 to "Half-Yr", 4 to "Quarterly", 12 to "Monthly").forEach { (freq, label) ->
                                val selected = compoundingFreq == freq
                                OutlinedButton(
                                    onClick = { compoundingFreq = freq },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        backgroundColor = if (selected) Color(0xFF1565C0) else Color.Transparent,
                                        contentColor = if (selected) Color.White else Color(0xFF1565C0)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 2.dp)
                                ) {
                                    Text(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            val computed = computeInterest(principal, rate, timeValue, timeUnit, compoundingFreq)
                            if (computed != null) {
                                resultData = computed
                                errorMessage = null
                            } else {
                                errorMessage = "Please enter valid positive numbers."
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF1565C0))
                    ) {
                        Text("Calculate Interest", fontSize = 16.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(errorMessage!!, color = MaterialTheme.colors.error, fontSize = 13.sp)
                    }
                }
            }
        }

        resultData?.let { data ->
            item {
                val primaryTotal = when (mode) {
                    "SIMPLE" -> data.simpleTotal
                    else -> data.compoundTotal
                }
                val animatedTotal by animateFloatAsState(
                    targetValue = primaryTotal.toFloat(),
                    animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
                    label = "InterestTotalAnimation"
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    elevation = 6.dp,
                    backgroundColor = Color(0xFF0D47A1)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = when (mode) {
                                "SIMPLE" -> "Total Amount (Simple Interest)"
                                "COMPOUND" -> "Total Amount (Compound Interest)"
                                else -> "Compound Maturity Amount"
                            },
                            color = Color(0xFF90CAF9),
                            fontSize = 13.sp
                        )
                        Text(
                            text = "₹${"%.2f".format(animatedTotal)}",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Divider(color = Color.White.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(12.dp))

                        MetricRow("Principal Amount", "₹${"%.2f".format(data.principal)}")
                        when (mode) {
                            "SIMPLE" -> {
                                MetricRow("Simple Interest", "₹${"%.2f".format(data.simpleInterest)}")
                                MetricRow("Total Amount", "₹${"%.2f".format(data.simpleTotal)}")
                            }
                            "COMPOUND" -> {
                                MetricRow("Compound Interest", "₹${"%.2f".format(data.compoundInterest)}")
                                MetricRow("Total Amount", "₹${"%.2f".format(data.compoundTotal)}")
                            }
                            else -> {
                                MetricRow("Simple Interest (Total)", "₹${"%.2f".format(data.simpleInterest)} (₹${"%.2f".format(data.simpleTotal)})")
                                MetricRow("Compound Interest (Total)", "₹${"%.2f".format(data.compoundInterest)} (₹${"%.2f".format(data.compoundTotal)})")
                                MetricRow("Extra via Compounding", "+₹${"%.2f".format(data.compoundInterest - data.simpleInterest)}")
                            }
                        }
                    }
                }
            }

            if (data.breakdown.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        backgroundColor = Color(0xFF1976D2),
                        elevation = 2.dp
                    ) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Year", modifier = Modifier.weight(0.6f), color = Color.White, fontWeight = FontWeight.Bold)
                            if (mode != "COMPOUND") {
                                Text("Simple Total", modifier = Modifier.weight(1.2f), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            if (mode != "SIMPLE") {
                                Text("Compound Total", modifier = Modifier.weight(1.2f), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                itemsIndexed(data.breakdown) { index, item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        elevation = 1.dp,
                        backgroundColor = if (index % 2 == 0) Color(0xFFF1F8FE) else Color.White
                    ) {
                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${item.year}", modifier = Modifier.weight(0.6f), fontSize = 13.sp)
                            if (mode != "COMPOUND") {
                                Text("₹${"%.2f".format(item.simpleTotal)}", modifier = Modifier.weight(1.2f), fontSize = 13.sp)
                            }
                            if (mode != "SIMPLE") {
                                Text("₹${"%.2f".format(item.compoundTotal)}", modifier = Modifier.weight(1.2f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF0D47A1))
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// CONSTRUCTION CALCULATOR (AREA, VOLUME, TILES & BRICKS)
// =========================================================================

private val CONSTRUCTION_LENGTH_UNITS = listOf("ft", "in", "m", "cm", "mm", "yd")
private val CONSTRUCTION_AREA_UNITS = listOf("sq ft", "sq m", "sq yd", "sq in", "sq cm")

/**
 * Converts a scalar length in [unit] (`ft`, `in`, `m`, `cm`, `mm`, `yd`) to meters.
 */
fun constructionLengthToMeters(value: Double, unit: String): Double = when (unit) {
    "ft" -> value * 0.3048
    "in" -> value * 0.0254
    "m" -> value
    "cm" -> value * 0.01
    "mm" -> value * 0.001
    "yd" -> value * 0.9144
    else -> value
}

/**
 * Converts an area value in [unit] (`sq ft`, `sq m`, `sq yd`, `sq in`, `sq cm`) to square meters.
 */
fun constructionAreaToSqMeters(value: Double, unit: String): Double = when (unit) {
    "sq ft" -> value * 0.09290304
    "sq m" -> value
    "sq yd" -> value * 0.83612736
    "sq in" -> value * 0.00064516
    "sq cm" -> value * 0.0001
    else -> value
}

/**
 * Converts square meters to [unit] (`sq ft`, `sq m`, `sq yd`, `sq in`, `sq cm`).
 */
fun constructionSqMetersToArea(sqMeters: Double, unit: String): Double {
    val factor = constructionAreaToSqMeters(1.0, unit)
    return if (factor > 0.0) sqMeters / factor else sqMeters
}

/**
 * Converts cubic meters to [unit] (`cu ft`, `cu m`, `cu yd`).
 */
fun constructionCuMetersToVolume(cuMeters: Double, unit: String): Double = when (unit) {
    "cu ft" -> cuMeters / 0.028316846592
    "cu m" -> cuMeters
    "cu yd" -> cuMeters / 0.764554857984
    else -> cuMeters
}

data class AreaVolumeResult(
    val areaSqM: Double,
    val volumeCuM: Double
)

data class TileCalculationResult(
    val surfaceAreaSqM: Double,
    val singleTileAreaSqM: Double,
    val exactTiles: Double,
    val tilesWithoutWastage: Int,
    val wastageTiles: Int,
    val totalTilesNeeded: Int
)

data class BrickCalculationResult(
    val wallAreaSqM: Double,
    val wallVolumeCuM: Double,
    val brickWithMortarVolCuM: Double,
    val exactBricks: Double,
    val bricksWithoutWastage: Int,
    val wastageBricks: Int,
    val totalBricksNeeded: Int
)

data class BrickFloorCalculationResult(
    val floorAreaSqM: Double,
    val singleBrickFaceAreaSqM: Double,
    val exactBricks: Double,
    val bricksWithoutWastage: Int,
    val wastageBricks: Int,
    val totalBricksNeeded: Int
)

data class TileCostResult(
    val priceMode: String, // "per_tile" or "per_packet"
    val unitPrice: Double,
    val tilesPerPacket: Int,
    val totalPacketsNeeded: Int,
    val totalCost: Double,
    val costWithoutWastage: Double,
    val pricePerSingleTile: Double
)

data class BrickCostResult(
    val unitPrice: Double,
    val lotSize: Int,
    val pricePerBrick: Double,
    val totalCostExact: Double,
    val totalLotsNeeded: Double,
    val fullLotsNeeded: Int,
    val totalCostFullLots: Double
)

fun computeTileCost(
    totalTilesNeeded: Int,
    tilesWithoutWastage: Int,
    priceMode: String,
    unitPriceStr: String,
    tilesPerPacketStr: String
): TileCostResult? {
    val unitPrice = unitPriceStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
    val packetSize = (tilesPerPacketStr.toIntOrNull() ?: 1).coerceAtLeast(1)

    val totalPacketsNeeded = kotlin.math.ceil(totalTilesNeeded.toDouble() / packetSize).toInt()
    val basePacketsNeeded = kotlin.math.ceil(tilesWithoutWastage.toDouble() / packetSize).toInt()

    val (totalCost, costWithoutWastage, pricePerSingleTile) = if (priceMode == "per_packet") {
        val total = totalPacketsNeeded * unitPrice
        val base = basePacketsNeeded * unitPrice
        val perTile = unitPrice / packetSize
        Triple(total, base, perTile)
    } else {
        val total = totalTilesNeeded * unitPrice
        val base = tilesWithoutWastage * unitPrice
        val perTile = unitPrice
        Triple(total, base, perTile)
    }

    return TileCostResult(
        priceMode = priceMode,
        unitPrice = unitPrice,
        tilesPerPacket = packetSize,
        totalPacketsNeeded = totalPacketsNeeded,
        totalCost = totalCost,
        costWithoutWastage = costWithoutWastage,
        pricePerSingleTile = pricePerSingleTile
    )
}

fun computeBrickCost(
    totalBricksNeeded: Int,
    unitPriceStr: String,
    lotSizeStr: String
): BrickCostResult? {
    val unitPrice = unitPriceStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
    val lotSize = (lotSizeStr.toIntOrNull() ?: 1).coerceAtLeast(1)

    val pricePerBrick = unitPrice / lotSize
    val totalCostExact = totalBricksNeeded * pricePerBrick
    val totalLotsNeeded = totalBricksNeeded.toDouble() / lotSize
    val fullLotsNeeded = kotlin.math.ceil(totalLotsNeeded).toInt()
    val totalCostFullLots = fullLotsNeeded * unitPrice

    return BrickCostResult(
        unitPrice = unitPrice,
        lotSize = lotSize,
        pricePerBrick = pricePerBrick,
        totalCostExact = totalCostExact,
        totalLotsNeeded = totalLotsNeeded,
        fullLotsNeeded = fullLotsNeeded,
        totalCostFullLots = totalCostFullLots
    )
}

fun computeConstructionAreaVolume(
    lengthStr: String,
    lengthUnit: String,
    widthStr: String,
    widthUnit: String,
    depthStr: String,
    depthUnit: String
): AreaVolumeResult? {
    val l = lengthStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
    val w = widthStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
    val d = depthStr.toDoubleOrNull()?.takeIf { it >= 0.0 } ?: 0.0
    val lM = constructionLengthToMeters(l, lengthUnit)
    val wM = constructionLengthToMeters(w, widthUnit)
    val dM = constructionLengthToMeters(d, depthUnit)
    val areaSqM = lM * wM
    return AreaVolumeResult(areaSqM = areaSqM, volumeCuM = areaSqM * dM)
}

fun computeTileRequirement(
    surfaceByArea: Boolean,
    surfaceLengthStr: String,
    surfaceLengthUnit: String,
    surfaceWidthStr: String,
    surfaceWidthUnit: String,
    surfaceAreaStr: String,
    surfaceAreaUnit: String,
    tileByArea: Boolean,
    tileLengthStr: String,
    tileLengthUnit: String,
    tileWidthStr: String,
    tileWidthUnit: String,
    tileAreaStr: String,
    tileAreaUnit: String,
    wastagePercentStr: String
): TileCalculationResult? {
    val surfaceSqM = if (surfaceByArea) {
        val area = surfaceAreaStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        constructionAreaToSqMeters(area, surfaceAreaUnit)
    } else {
        val l = surfaceLengthStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        val w = surfaceWidthStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        constructionLengthToMeters(l, surfaceLengthUnit) * constructionLengthToMeters(w, surfaceWidthUnit)
    }

    val tileSqM = if (tileByArea) {
        val area = tileAreaStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        constructionAreaToSqMeters(area, tileAreaUnit)
    } else {
        val l = tileLengthStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        val w = tileWidthStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        constructionLengthToMeters(l, tileLengthUnit) * constructionLengthToMeters(w, tileWidthUnit)
    }

    if (tileSqM <= 0.0) return null
    val wastagePct = (wastagePercentStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
    val baseExact = surfaceSqM / tileSqM
    val exactWithWastage = baseExact * (1.0 + wastagePct / 100.0)
    val baseCeil = kotlin.math.ceil(baseExact - 1e-9).toInt().coerceAtLeast(1)
    val totalCeil = kotlin.math.ceil(exactWithWastage - 1e-9).toInt().coerceAtLeast(baseCeil)
    return TileCalculationResult(
        surfaceAreaSqM = surfaceSqM,
        singleTileAreaSqM = tileSqM,
        exactTiles = exactWithWastage,
        tilesWithoutWastage = baseCeil,
        wastageTiles = (totalCeil - baseCeil).coerceAtLeast(0),
        totalTilesNeeded = totalCeil
    )
}

fun computeBrickRequirement(
    wallLengthStr: String,
    wallLengthUnit: String,
    wallHeightStr: String,
    wallHeightUnit: String,
    wallThicknessStr: String,
    wallThicknessUnit: String,
    brickLengthStr: String,
    brickWidthStr: String,
    brickHeightStr: String,
    brickUnit: String,
    mortarThicknessMmStr: String,
    wastagePercentStr: String
): BrickCalculationResult? {
    val wL = wallLengthStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
    val wH = wallHeightStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
    val wT = wallThicknessStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
    val bL = brickLengthStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
    val bW = brickWidthStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
    val bH = brickHeightStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null

    val wallAreaSqM = constructionLengthToMeters(wL, wallLengthUnit) *
        constructionLengthToMeters(wH, wallHeightUnit)
    val wallVolumeCuM = wallAreaSqM * constructionLengthToMeters(wT, wallThicknessUnit)

    val mortarM = ((mortarThicknessMmStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)) * 0.001
    val effL = constructionLengthToMeters(bL, brickUnit) + mortarM
    val effW = constructionLengthToMeters(bW, brickUnit) + mortarM
    val effH = constructionLengthToMeters(bH, brickUnit) + mortarM
    val brickVolCuM = effL * effW * effH
    if (brickVolCuM <= 0.0) return null

    val wastagePct = (wastagePercentStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
    val baseExact = wallVolumeCuM / brickVolCuM
    val exactWithWastage = baseExact * (1.0 + wastagePct / 100.0)
    val baseCeil = kotlin.math.ceil(baseExact - 1e-9).toInt().coerceAtLeast(1)
    val totalCeil = kotlin.math.ceil(exactWithWastage - 1e-9).toInt().coerceAtLeast(baseCeil)
    return BrickCalculationResult(
        wallAreaSqM = wallAreaSqM,
        wallVolumeCuM = wallVolumeCuM,
        brickWithMortarVolCuM = brickVolCuM,
        exactBricks = exactWithWastage,
        bricksWithoutWastage = baseCeil,
        wastageBricks = (totalCeil - baseCeil).coerceAtLeast(0),
        totalBricksNeeded = totalCeil
    )
}

fun computeBrickFloorRequirement(
    floorByArea: Boolean,
    floorLengthStr: String,
    floorLengthUnit: String,
    floorWidthStr: String,
    floorWidthUnit: String,
    floorAreaStr: String,
    floorAreaUnit: String,
    brickLengthStr: String,
    brickWidthStr: String,
    brickHeightStr: String,
    brickUnit: String,
    layingStyle: String,
    jointThicknessMmStr: String,
    wastagePercentStr: String
): BrickFloorCalculationResult? {
    val floorSqM = if (floorByArea) {
        val area = floorAreaStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        constructionAreaToSqMeters(area, floorAreaUnit)
    } else {
        val l = floorLengthStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        val w = floorWidthStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
        constructionLengthToMeters(l, floorLengthUnit) * constructionLengthToMeters(w, floorWidthUnit)
    }

    val bL = brickLengthStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
    val bW = brickWidthStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
    val bH = brickHeightStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null

    val jointM = ((jointThicknessMmStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)) * 0.001

    val effL = constructionLengthToMeters(bL, brickUnit) + jointM
    val effCross = if (layingStyle == "edge") {
        constructionLengthToMeters(bH, brickUnit) + jointM
    } else {
        constructionLengthToMeters(bW, brickUnit) + jointM
    }

    val singleBrickAreaSqM = effL * effCross
    if (singleBrickAreaSqM <= 0.0) return null

    val wastagePct = (wastagePercentStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
    val baseExact = floorSqM / singleBrickAreaSqM
    val exactWithWastage = baseExact * (1.0 + wastagePct / 100.0)
    val baseCeil = kotlin.math.ceil(baseExact - 1e-9).toInt().coerceAtLeast(1)
    val totalCeil = kotlin.math.ceil(exactWithWastage - 1e-9).toInt().coerceAtLeast(baseCeil)

    return BrickFloorCalculationResult(
        floorAreaSqM = floorSqM,
        singleBrickFaceAreaSqM = singleBrickAreaSqM,
        exactBricks = exactWithWastage,
        bricksWithoutWastage = baseCeil,
        wastageBricks = (totalCeil - baseCeil).coerceAtLeast(0),
        totalBricksNeeded = totalCeil
    )
}

private fun formatMeasure(value: Double, decimals: Int = 2): String =
    String.format(java.util.Locale.US, "%.${decimals}f", value)

@Composable
private fun ConstructionModeChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(38.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) Color(0xFF0D47A1) else Color(0xFFEFF4FB),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) Color(0xFF0D47A1) else Color(0xFFCBD5E1)
        )
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.caption,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else Color(0xFF334155),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QuickPresetChip(
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .padding(end = 6.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) Color(0xFF1565C0) else Color(0xFFF1F5F9),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) Color(0xFF1565C0) else Color(0xFFCBD5E1)
        )
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.caption,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else Color(0xFF1E293B)
        )
    }
}

@Composable
private fun DimensionUnitField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    unit: String,
    units: List<String>,
    onUnitChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { input ->
                if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                    onValueChange(input)
                }
            },
            label = { Text(label) },
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
            ),
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.height(54.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(unit, fontWeight = FontWeight.Bold, color = Color(0xFF0D47A1))
                Text(" ▾", fontWeight = FontWeight.Bold, color = Color(0xFF0D47A1))
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                units.forEach { option ->
                    DropdownMenuItem(onClick = {
                        onUnitChange(option)
                        expanded = false
                    }) {
                        Text(
                            text = option,
                            fontWeight = if (option == unit) FontWeight.Bold else FontWeight.Normal,
                            color = if (option == unit) Color(0xFF0D47A1) else Color(0xFF1E293B)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ConstructionCalculatorContent() {
    var activeMode by remember { mutableStateOf(1) } // 0 = Area & Volume, 1 = Tiles, 2 = Bricks

    // Area & Volume state
    var avLength by remember { mutableStateOf("10") }
    var avLengthUnit by remember { mutableStateOf("ft") }
    var avWidth by remember { mutableStateOf("10") }
    var avWidthUnit by remember { mutableStateOf("ft") }
    var avDepth by remember { mutableStateOf("0.5") }
    var avDepthUnit by remember { mutableStateOf("ft") }

    // Tiles state
    var tileSurfaceByArea by remember { mutableStateOf(false) }
    var tileSurfLength by remember { mutableStateOf("10") }
    var tileSurfLengthUnit by remember { mutableStateOf("ft") }
    var tileSurfWidth by remember { mutableStateOf("10") }
    var tileSurfWidthUnit by remember { mutableStateOf("ft") }
    var tileSurfArea by remember { mutableStateOf("100") }
    var tileSurfAreaUnit by remember { mutableStateOf("sq ft") }

    var tileByArea by remember { mutableStateOf(true) }
    var tileArea by remember { mutableStateOf("1") }
    var tileAreaUnit by remember { mutableStateOf("sq ft") }
    var tileLength by remember { mutableStateOf("2") }
    var tileLengthUnit by remember { mutableStateOf("ft") }
    var tileWidth by remember { mutableStateOf("2") }
    var tileWidthUnit by remember { mutableStateOf("ft") }
    var tileWastage by remember { mutableStateOf("0") }
    var tilePriceMode by remember { mutableStateOf("per_packet") } // "per_tile" or "per_packet"
    var tilePrice by remember { mutableStateOf("") }
    var tilesPerPacket by remember { mutableStateOf("4") }

    // Bricks state
    var brickAppMode by remember { mutableStateOf("wall") } // "wall" or "floor"
    var brickWallLength by remember { mutableStateOf("10") }
    var brickWallLengthUnit by remember { mutableStateOf("ft") }
    var brickWallHeight by remember { mutableStateOf("10") }
    var brickWallHeightUnit by remember { mutableStateOf("ft") }
    var brickWallThickness by remember { mutableStateOf("9") }
    var brickWallThicknessUnit by remember { mutableStateOf("in") }

    var brickFloorByArea by remember { mutableStateOf(false) }
    var brickFloorLen by remember { mutableStateOf("10") }
    var brickFloorLenUnit by remember { mutableStateOf("ft") }
    var brickFloorWid by remember { mutableStateOf("10") }
    var brickFloorWidUnit by remember { mutableStateOf("ft") }
    var brickFloorArea by remember { mutableStateOf("100") }
    var brickFloorAreaUnit by remember { mutableStateOf("sq ft") }
    var brickLayingStyle by remember { mutableStateOf("flat") } // "flat" or "edge"
    var brickFloorJointMm by remember { mutableStateOf("5") }

    var brickSizeUnit by remember { mutableStateOf("in") }
    var brickLen by remember { mutableStateOf("9") }
    var brickWid by remember { mutableStateOf("4.5") }
    var brickHgt by remember { mutableStateOf("3") }
    var brickMortarMm by remember { mutableStateOf("10") }
    var brickWastage by remember { mutableStateOf("5") }
    var brickPrice by remember { mutableStateOf("") }
    var brickLotSize by remember { mutableStateOf("1000") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header banner
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            backgroundColor = Color(0xFFE3F2FD),
            elevation = 2.dp
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    "🏗️ Construction Calculator",
                    style = MaterialTheme.typography.subtitle1,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0D47A1)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "Mix ft, in, m, cm, mm, yd or sq ft/sq m freely for Area, Volume, Tiles & Bricks.",
                    style = MaterialTheme.typography.caption,
                    color = Color(0xFF1E3A8A)
                )
            }
        }

        // Mode switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ConstructionModeChip(
                label = "📐 Area & Vol",
                selected = activeMode == 0,
                modifier = Modifier.weight(1f)
            ) { activeMode = 0 }
            ConstructionModeChip(
                label = "🔲 Tiles",
                selected = activeMode == 1,
                modifier = Modifier.weight(1f)
            ) { activeMode = 1 }
            ConstructionModeChip(
                label = "🧱 Bricks",
                selected = activeMode == 2,
                modifier = Modifier.weight(1f)
            ) { activeMode = 2 }
        }

        when (activeMode) {
            0 -> {
                // AREA & VOLUME
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    elevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Floor / Wall / Slab Dimensions",
                            style = MaterialTheme.typography.subtitle1,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0D47A1)
                        )
                        DimensionUnitField(
                            label = "Length",
                            value = avLength,
                            onValueChange = { avLength = it },
                            unit = avLengthUnit,
                            units = CONSTRUCTION_LENGTH_UNITS,
                            onUnitChange = { avLengthUnit = it }
                        )
                        DimensionUnitField(
                            label = "Width / Height",
                            value = avWidth,
                            onValueChange = { avWidth = it },
                            unit = avWidthUnit,
                            units = CONSTRUCTION_LENGTH_UNITS,
                            onUnitChange = { avWidthUnit = it }
                        )
                        DimensionUnitField(
                            label = "Thickness / Depth (optional, 0 for 2D area)",
                            value = avDepth,
                            onValueChange = { avDepth = it },
                            unit = avDepthUnit,
                            units = CONSTRUCTION_LENGTH_UNITS,
                            onUnitChange = { avDepthUnit = it }
                        )
                    }
                }

                val avResult = computeConstructionAreaVolume(
                    avLength, avLengthUnit,
                    avWidth, avWidthUnit,
                    avDepth, avDepthUnit
                )
                if (avResult != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        backgroundColor = Color(0xFF0D47A1),
                        elevation = 6.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "TOTAL AREA",
                                style = MaterialTheme.typography.caption,
                                color = Color(0xFFBBDEFB),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${formatMeasure(constructionSqMetersToArea(avResult.areaSqM, "sq ft"))} sq ft",
                                style = MaterialTheme.typography.h5,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Divider(
                                color = Color.White.copy(alpha = 0.25f),
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            MetricRow("Area (sq m)", "${formatMeasure(avResult.areaSqM, 3)} m²")
                            MetricRow("Area (sq yd)", "${formatMeasure(constructionSqMetersToArea(avResult.areaSqM, "sq yd"), 2)} yd²")
                            MetricRow("Area (sq in)", "${formatMeasure(constructionSqMetersToArea(avResult.areaSqM, "sq in"), 1)} in²")
                            if (avResult.volumeCuM > 0.0) {
                                Divider(
                                    color = Color.White.copy(alpha = 0.25f),
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                                MetricRow("Volume (cu ft)", "${formatMeasure(constructionCuMetersToVolume(avResult.volumeCuM, "cu ft"), 2)} ft³")
                                MetricRow("Volume (cu m)", "${formatMeasure(avResult.volumeCuM, 3)} m³")
                                MetricRow("Volume (cu yd)", "${formatMeasure(constructionCuMetersToVolume(avResult.volumeCuM, "cu yd"), 3)} yd³")
                            }
                        }
                    }
                }
            }

            1 -> {
                // TILES CALCULATOR
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    elevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "1. Floor or Wall Surface",
                            style = MaterialTheme.typography.subtitle1,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0D47A1)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ConstructionModeChip(
                                label = "By Length × Width",
                                selected = !tileSurfaceByArea,
                                modifier = Modifier.weight(1f)
                            ) { tileSurfaceByArea = false }
                            ConstructionModeChip(
                                label = "By Total Area",
                                selected = tileSurfaceByArea,
                                modifier = Modifier.weight(1f)
                            ) { tileSurfaceByArea = true }
                        }

                        if (!tileSurfaceByArea) {
                            DimensionUnitField(
                                label = "Floor / Wall Length",
                                value = tileSurfLength,
                                onValueChange = { tileSurfLength = it },
                                unit = tileSurfLengthUnit,
                                units = CONSTRUCTION_LENGTH_UNITS,
                                onUnitChange = { tileSurfLengthUnit = it }
                            )
                            DimensionUnitField(
                                label = "Floor / Wall Width or Height",
                                value = tileSurfWidth,
                                onValueChange = { tileSurfWidth = it },
                                unit = tileSurfWidthUnit,
                                units = CONSTRUCTION_LENGTH_UNITS,
                                onUnitChange = { tileSurfWidthUnit = it }
                            )
                        } else {
                            DimensionUnitField(
                                label = "Total Floor / Wall Area",
                                value = tileSurfArea,
                                onValueChange = { tileSurfArea = it },
                                unit = tileSurfAreaUnit,
                                units = CONSTRUCTION_AREA_UNITS,
                                onUnitChange = { tileSurfAreaUnit = it }
                            )
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    elevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "2. Single Tile Size & Wastage",
                            style = MaterialTheme.typography.subtitle1,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0D47A1)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ConstructionModeChip(
                                label = "By Tile Area (e.g. 1 sq ft)",
                                selected = tileByArea,
                                modifier = Modifier.weight(1f)
                            ) { tileByArea = true }
                            ConstructionModeChip(
                                label = "By Tile L × W",
                                selected = !tileByArea,
                                modifier = Modifier.weight(1f)
                            ) { tileByArea = false }
                        }

                        if (tileByArea) {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                listOf("1" to "sq ft", "2" to "sq ft", "4" to "sq ft", "0.5" to "sq m").forEach { (v, u) ->
                                    QuickPresetChip(
                                        label = "$v $u",
                                        selected = tileArea == v && tileAreaUnit == u
                                    ) {
                                        tileArea = v
                                        tileAreaUnit = u
                                    }
                                }
                            }
                            DimensionUnitField(
                                label = "Single Tile Area",
                                value = tileArea,
                                onValueChange = { tileArea = it },
                                unit = tileAreaUnit,
                                units = CONSTRUCTION_AREA_UNITS,
                                onUnitChange = { tileAreaUnit = it }
                            )
                        } else {
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                listOf(
                                    Triple("1", "1", "ft"),
                                    Triple("2", "1", "ft"),
                                    Triple("2", "2", "ft"),
                                    Triple("60", "60", "cm"),
                                    Triple("30", "30", "cm"),
                                    Triple("12", "12", "in")
                                ).forEach { (l, w, u) ->
                                    QuickPresetChip(
                                        label = "${l}×$w $u",
                                        selected = tileLength == l && tileWidth == w &&
                                            tileLengthUnit == u && tileWidthUnit == u
                                    ) {
                                        tileLength = l
                                        tileWidth = w
                                        tileLengthUnit = u
                                        tileWidthUnit = u
                                    }
                                }
                            }
                            DimensionUnitField(
                                label = "Tile Length",
                                value = tileLength,
                                onValueChange = { tileLength = it },
                                unit = tileLengthUnit,
                                units = CONSTRUCTION_LENGTH_UNITS,
                                onUnitChange = { tileLengthUnit = it }
                            )
                            DimensionUnitField(
                                label = "Tile Width",
                                value = tileWidth,
                                onValueChange = { tileWidth = it },
                                unit = tileWidthUnit,
                                units = CONSTRUCTION_LENGTH_UNITS,
                                onUnitChange = { tileWidthUnit = it }
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = tileWastage,
                                onValueChange = { input ->
                                    if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                                        tileWastage = input
                                    }
                                },
                                label = { Text("Wastage %") },
                                singleLine = true,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                                ),
                                modifier = Modifier.width(120.dp)
                            )
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                listOf("0", "5", "10").forEach { pct ->
                                    QuickPresetChip(
                                        label = "$pct%",
                                        selected = tileWastage == pct
                                    ) { tileWastage = pct }
                                }
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    elevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "3. Tile Price & Packet Estimate (Optional)",
                            style = MaterialTheme.typography.subtitle1,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0D47A1)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ConstructionModeChip(
                                label = "Price per Packet / Box",
                                selected = tilePriceMode == "per_packet",
                                modifier = Modifier.weight(1f)
                            ) { tilePriceMode = "per_packet" }
                            ConstructionModeChip(
                                label = "Price per Single Tile",
                                selected = tilePriceMode == "per_tile",
                                modifier = Modifier.weight(1f)
                            ) { tilePriceMode = "per_tile" }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = tilePrice,
                                onValueChange = { input ->
                                    if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                                        tilePrice = input
                                    }
                                },
                                label = {
                                    Text(if (tilePriceMode == "per_packet") "Packet Price (₹)" else "Single Tile Price (₹)")
                                },
                                singleLine = true,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                                ),
                                modifier = Modifier.weight(1f)
                            )

                            OutlinedTextField(
                                value = tilesPerPacket,
                                onValueChange = { input ->
                                    if (input.isEmpty() || input.matches(Regex("^\\d*$"))) {
                                        tilesPerPacket = input
                                    }
                                },
                                label = { Text("Tiles / Packet") },
                                singleLine = true,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Packet Size: ",
                                style = MaterialTheme.typography.caption,
                                color = Color(0xFF64748B),
                                modifier = Modifier.padding(end = 4.dp)
                            )
                            listOf("4", "6", "8", "10", "12").forEach { pkt ->
                                QuickPresetChip(
                                    label = "$pkt / pkt",
                                    selected = tilesPerPacket == pkt
                                ) { tilesPerPacket = pkt }
                            }
                        }
                    }
                }

                val tileResult = computeTileRequirement(
                    surfaceByArea = tileSurfaceByArea,
                    surfaceLengthStr = tileSurfLength,
                    surfaceLengthUnit = tileSurfLengthUnit,
                    surfaceWidthStr = tileSurfWidth,
                    surfaceWidthUnit = tileSurfWidthUnit,
                    surfaceAreaStr = tileSurfArea,
                    surfaceAreaUnit = tileSurfAreaUnit,
                    tileByArea = tileByArea,
                    tileLengthStr = tileLength,
                    tileLengthUnit = tileLengthUnit,
                    tileWidthStr = tileWidth,
                    tileWidthUnit = tileWidthUnit,
                    tileAreaStr = tileArea,
                    tileAreaUnit = tileAreaUnit,
                    wastagePercentStr = tileWastage
                )
                if (tileResult != null) {
                    val tileCostResult = computeTileCost(
                        totalTilesNeeded = tileResult.totalTilesNeeded,
                        tilesWithoutWastage = tileResult.tilesWithoutWastage,
                        priceMode = tilePriceMode,
                        unitPriceStr = tilePrice,
                        tilesPerPacketStr = tilesPerPacket
                    )

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        backgroundColor = Color(0xFF0D47A1),
                        elevation = 6.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "TILES REQUIRED",
                                style = MaterialTheme.typography.caption,
                                color = Color(0xFFBBDEFB),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${tileResult.totalTilesNeeded} Tiles",
                                style = MaterialTheme.typography.h4,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Divider(
                                color = Color.White.copy(alpha = 0.25f),
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            MetricRow(
                                "Surface Area",
                                "${formatMeasure(constructionSqMetersToArea(tileResult.surfaceAreaSqM, "sq ft"))} sq ft (${formatMeasure(tileResult.surfaceAreaSqM)} m²)"
                            )
                            MetricRow(
                                "Single Tile Area",
                                "${formatMeasure(constructionSqMetersToArea(tileResult.singleTileAreaSqM, "sq ft"), 3)} sq ft (${formatMeasure(tileResult.singleTileAreaSqM, 4)} m²)"
                            )
                            MetricRow("Base Tiles (0% wastage)", "${tileResult.tilesWithoutWastage} pcs")
                            MetricRow("Extra for Wastage", "+${tileResult.wastageTiles} pcs")
                            MetricRow("Exact Calculation", formatMeasure(tileResult.exactTiles, 2))

                            if (tileCostResult != null) {
                                Divider(
                                    color = Color.White.copy(alpha = 0.25f),
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                                Text(
                                    "ESTIMATED TILE COST",
                                    style = MaterialTheme.typography.caption,
                                    color = Color(0xFFBBDEFB),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "₹${formatMeasure(tileCostResult.totalCost, 2)}",
                                    style = MaterialTheme.typography.h4,
                                    color = Color(0xFFFFD54F),
                                    fontWeight = FontWeight.ExtraBold
                                )
                                MetricRow(
                                    "Packets / Boxes Needed",
                                    "${tileCostResult.totalPacketsNeeded} pkts (${tileCostResult.tilesPerPacket} tiles/pkt)"
                                )
                                MetricRow(
                                    "Effective Price / Tile",
                                    "₹${formatMeasure(tileCostResult.pricePerSingleTile, 2)}"
                                )
                                MetricRow(
                                    "Cost without Wastage",
                                    "₹${formatMeasure(tileCostResult.costWithoutWastage, 2)}"
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                // BRICKS CALCULATOR (WALL OR FLOOR)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConstructionModeChip(
                        label = "🧱 Wall Construction",
                        selected = brickAppMode == "wall",
                        modifier = Modifier.weight(1f)
                    ) { brickAppMode = "wall" }
                    ConstructionModeChip(
                        label = "🟫 Brick Flooring / Soling",
                        selected = brickAppMode == "floor",
                        modifier = Modifier.weight(1f)
                    ) { brickAppMode = "floor" }
                }

                if (brickAppMode == "wall") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        elevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "1. Wall Dimensions",
                                style = MaterialTheme.typography.subtitle1,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0D47A1)
                            )
                            DimensionUnitField(
                                label = "Wall Length",
                                value = brickWallLength,
                                onValueChange = { brickWallLength = it },
                                unit = brickWallLengthUnit,
                                units = CONSTRUCTION_LENGTH_UNITS,
                                onUnitChange = { brickWallLengthUnit = it }
                            )
                            DimensionUnitField(
                                label = "Wall Height",
                                value = brickWallHeight,
                                onValueChange = { brickWallHeight = it },
                                unit = brickWallHeightUnit,
                                units = CONSTRUCTION_LENGTH_UNITS,
                                onUnitChange = { brickWallHeightUnit = it }
                            )
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                listOf(
                                    "4.5" to "in",
                                    "9" to "in",
                                    "10" to "cm",
                                    "20" to "cm"
                                ).forEach { (t, u) ->
                                    QuickPresetChip(
                                        label = "$t $u wall",
                                        selected = brickWallThickness == t && brickWallThicknessUnit == u
                                    ) {
                                        brickWallThickness = t
                                        brickWallThicknessUnit = u
                                    }
                                }
                            }
                            DimensionUnitField(
                                label = "Wall Thickness",
                                value = brickWallThickness,
                                onValueChange = { brickWallThickness = it },
                                unit = brickWallThicknessUnit,
                                units = CONSTRUCTION_LENGTH_UNITS,
                                onUnitChange = { brickWallThicknessUnit = it }
                            )
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        elevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "2. Brick Size, Mortar & Wastage",
                                style = MaterialTheme.typography.subtitle1,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0D47A1)
                            )
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                QuickPresetChip(
                                    label = "9×4.5×3 in",
                                    selected = brickLen == "9" && brickWid == "4.5" && brickHgt == "3" && brickSizeUnit == "in"
                                ) {
                                    brickLen = "9"; brickWid = "4.5"; brickHgt = "3"; brickSizeUnit = "in"
                                }
                                QuickPresetChip(
                                    label = "19×9×9 cm",
                                    selected = brickLen == "19" && brickWid == "9" && brickHgt == "9" && brickSizeUnit == "cm"
                                ) {
                                    brickLen = "19"; brickWid = "9"; brickHgt = "9"; brickSizeUnit = "cm"
                                }
                                QuickPresetChip(
                                    label = "40×20×20 cm Block",
                                    selected = brickLen == "40" && brickWid == "20" && brickHgt == "20" && brickSizeUnit == "cm"
                                ) {
                                    brickLen = "40"; brickWid = "20"; brickHgt = "20"; brickSizeUnit = "cm"
                                }
                            }
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                CONSTRUCTION_LENGTH_UNITS.forEach { u ->
                                    QuickPresetChip(
                                        label = "Unit: $u",
                                        selected = brickSizeUnit == u
                                    ) { brickSizeUnit = u }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = brickLen,
                                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) brickLen = it },
                                    label = { Text("L ($brickSizeUnit)") },
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = brickWid,
                                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) brickWid = it },
                                    label = { Text("W ($brickSizeUnit)") },
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = brickHgt,
                                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) brickHgt = it },
                                    label = { Text("H ($brickSizeUnit)") },
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = brickMortarMm,
                                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) brickMortarMm = it },
                                    label = { Text("Mortar (mm)") },
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = brickWastage,
                                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) brickWastage = it },
                                    label = { Text("Wastage %") },
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        elevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "3. Brick Price & Lot Size Cost (Optional)",
                                style = MaterialTheme.typography.subtitle1,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0D47A1)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = brickPrice,
                                    onValueChange = { input ->
                                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                                            brickPrice = input
                                        }
                                    },
                                    label = { Text("Price per Lot / Unit (₹)") },
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                                    ),
                                    modifier = Modifier.weight(1f)
                                )

                                OutlinedTextField(
                                    value = brickLotSize,
                                    onValueChange = { input ->
                                        if (input.isEmpty() || input.matches(Regex("^\\d*$"))) {
                                            brickLotSize = input
                                        }
                                    },
                                    label = { Text("Lot Size (Bricks)") },
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Lot Size Presets: ",
                                    style = MaterialTheme.typography.caption,
                                    color = Color(0xFF64748B),
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                                listOf(
                                    "1" to "Per Brick",
                                    "1000" to "1,000",
                                    "1500" to "1,500",
                                    "15000" to "15,000"
                                ).forEach { (size, label) ->
                                    QuickPresetChip(
                                        label = label,
                                        selected = brickLotSize == size
                                    ) { brickLotSize = size }
                                }
                            }
                        }
                    }

                    val brickResult = computeBrickRequirement(
                        wallLengthStr = brickWallLength,
                        wallLengthUnit = brickWallLengthUnit,
                        wallHeightStr = brickWallHeight,
                        wallHeightUnit = brickWallHeightUnit,
                        wallThicknessStr = brickWallThickness,
                        wallThicknessUnit = brickWallThicknessUnit,
                        brickLengthStr = brickLen,
                        brickWidthStr = brickWid,
                        brickHeightStr = brickHgt,
                        brickUnit = brickSizeUnit,
                        mortarThicknessMmStr = brickMortarMm,
                        wastagePercentStr = brickWastage
                    )
                    if (brickResult != null) {
                        val wallCuFt = constructionCuMetersToVolume(brickResult.wallVolumeCuM, "cu ft")
                        val wallSqFt = constructionSqMetersToArea(brickResult.wallAreaSqM, "sq ft")
                        val brickCostResult = computeBrickCost(
                            totalBricksNeeded = brickResult.totalBricksNeeded,
                            unitPriceStr = brickPrice,
                            lotSizeStr = brickLotSize
                        )

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            backgroundColor = Color(0xFF0D47A1),
                            elevation = 6.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "BRICKS REQUIRED FOR WALL",
                                    style = MaterialTheme.typography.caption,
                                    color = Color(0xFFBBDEFB),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${brickResult.totalBricksNeeded} Bricks",
                                    style = MaterialTheme.typography.h4,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Divider(
                                    color = Color.White.copy(alpha = 0.25f),
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                                MetricRow("Wall Area", "${formatMeasure(wallSqFt)} sq ft (${formatMeasure(brickResult.wallAreaSqM)} m²)")
                                MetricRow("Wall Volume", "${formatMeasure(wallCuFt)} cu ft (${formatMeasure(brickResult.wallVolumeCuM, 3)} m³)")
                                MetricRow("Base Bricks (0% wastage)", "${brickResult.bricksWithoutWastage} pcs")
                                MetricRow("Extra for Wastage", "+${brickResult.wastageBricks} pcs")
                                MetricRow("Exact Calculation", formatMeasure(brickResult.exactBricks, 1))

                                if (brickCostResult != null) {
                                    Divider(
                                        color = Color.White.copy(alpha = 0.25f),
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                    Text(
                                        "ESTIMATED BRICK COST",
                                        style = MaterialTheme.typography.caption,
                                        color = Color(0xFFBBDEFB),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "₹${formatMeasure(brickCostResult.totalCostExact, 2)}",
                                        style = MaterialTheme.typography.h4,
                                        color = Color(0xFFFFD54F),
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    MetricRow(
                                        "Price per Brick",
                                        "₹${formatMeasure(brickCostResult.pricePerBrick, 2)}"
                                    )
                                    MetricRow(
                                        "Lots Needed",
                                        "${formatMeasure(brickCostResult.totalLotsNeeded, 2)} lots (${brickCostResult.fullLotsNeeded} full lots of ${brickCostResult.lotSize})"
                                    )
                                    if (brickCostResult.lotSize > 1) {
                                        MetricRow(
                                            "Full Lots Total Cost",
                                            "₹${formatMeasure(brickCostResult.totalCostFullLots, 2)} (${brickCostResult.fullLotsNeeded} × ₹${formatMeasure(brickCostResult.unitPrice)})"
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // BRICK FLOORING CARDS
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        elevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "1. Floor Surface Area",
                                style = MaterialTheme.typography.subtitle1,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0D47A1)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ConstructionModeChip(
                                    label = "By Length × Width",
                                    selected = !brickFloorByArea,
                                    modifier = Modifier.weight(1f)
                                ) { brickFloorByArea = false }
                                ConstructionModeChip(
                                    label = "By Total Area",
                                    selected = brickFloorByArea,
                                    modifier = Modifier.weight(1f)
                                ) { brickFloorByArea = true }
                            }

                            if (!brickFloorByArea) {
                                DimensionUnitField(
                                    label = "Floor Length",
                                    value = brickFloorLen,
                                    onValueChange = { brickFloorLen = it },
                                    unit = brickFloorLenUnit,
                                    units = CONSTRUCTION_LENGTH_UNITS,
                                    onUnitChange = { brickFloorLenUnit = it }
                                )
                                DimensionUnitField(
                                    label = "Floor Width",
                                    value = brickFloorWid,
                                    onValueChange = { brickFloorWid = it },
                                    unit = brickFloorWidUnit,
                                    units = CONSTRUCTION_LENGTH_UNITS,
                                    onUnitChange = { brickFloorWidUnit = it }
                                )
                            } else {
                                DimensionUnitField(
                                    label = "Total Floor Area",
                                    value = brickFloorArea,
                                    onValueChange = { brickFloorArea = it },
                                    unit = brickFloorAreaUnit,
                                    units = CONSTRUCTION_AREA_UNITS,
                                    onUnitChange = { brickFloorAreaUnit = it }
                                )
                            }
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        elevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "2. Brick Size, Laying Style & Joint",
                                style = MaterialTheme.typography.subtitle1,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0D47A1)
                            )
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                QuickPresetChip(
                                    label = "9×4.5×3 in",
                                    selected = brickLen == "9" && brickWid == "4.5" && brickHgt == "3" && brickSizeUnit == "in"
                                ) {
                                    brickLen = "9"; brickWid = "4.5"; brickHgt = "3"; brickSizeUnit = "in"
                                }
                                QuickPresetChip(
                                    label = "19×9×9 cm",
                                    selected = brickLen == "19" && brickWid == "9" && brickHgt == "9" && brickSizeUnit == "cm"
                                ) {
                                    brickLen = "19"; brickWid = "9"; brickHgt = "9"; brickSizeUnit = "cm"
                                }
                                QuickPresetChip(
                                    label = "40×20×20 cm Block",
                                    selected = brickLen == "40" && brickWid == "20" && brickHgt == "20" && brickSizeUnit == "cm"
                                ) {
                                    brickLen = "40"; brickWid = "20"; brickHgt = "20"; brickSizeUnit = "cm"
                                }
                            }
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                CONSTRUCTION_LENGTH_UNITS.forEach { u ->
                                    QuickPresetChip(
                                        label = "Unit: $u",
                                        selected = brickSizeUnit == u
                                    ) { brickSizeUnit = u }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = brickLen,
                                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) brickLen = it },
                                    label = { Text("L ($brickSizeUnit)") },
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = brickWid,
                                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) brickWid = it },
                                    label = { Text("W ($brickSizeUnit)") },
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = brickHgt,
                                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) brickHgt = it },
                                    label = { Text("H ($brickSizeUnit)") },
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Text(
                                "Laying Style (Top Face):",
                                style = MaterialTheme.typography.caption,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF334155)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ConstructionModeChip(
                                    label = "Flat Laying (L × W)",
                                    selected = brickLayingStyle == "flat",
                                    modifier = Modifier.weight(1f)
                                ) { brickLayingStyle = "flat" }
                                ConstructionModeChip(
                                    label = "On-Edge Laying (L × H)",
                                    selected = brickLayingStyle == "edge",
                                    modifier = Modifier.weight(1f)
                                ) { brickLayingStyle = "edge" }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = brickFloorJointMm,
                                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) brickFloorJointMm = it },
                                    label = { Text("Joint Gap (mm)") },
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = brickWastage,
                                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) brickWastage = it },
                                    label = { Text("Wastage %") },
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                listOf("0" to "0 mm (Dry)", "5" to "5 mm", "10" to "10 mm").forEach { (mm, label) ->
                                    QuickPresetChip(
                                        label = label,
                                        selected = brickFloorJointMm == mm
                                    ) { brickFloorJointMm = mm }
                                }
                            }
                        }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        elevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                "3. Brick Price & Lot Size Cost (Optional)",
                                style = MaterialTheme.typography.subtitle1,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0D47A1)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = brickPrice,
                                    onValueChange = { input ->
                                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                                            brickPrice = input
                                        }
                                    },
                                    label = { Text("Price per Lot / Unit (₹)") },
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal
                                    ),
                                    modifier = Modifier.weight(1f)
                                )

                                OutlinedTextField(
                                    value = brickLotSize,
                                    onValueChange = { input ->
                                        if (input.isEmpty() || input.matches(Regex("^\\d*$"))) {
                                            brickLotSize = input
                                        }
                                    },
                                    label = { Text("Lot Size (Bricks)") },
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Lot Size Presets: ",
                                    style = MaterialTheme.typography.caption,
                                    color = Color(0xFF64748B),
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                                listOf(
                                    "1" to "Per Brick",
                                    "1000" to "1,000",
                                    "1500" to "1,500",
                                    "15000" to "15,000"
                                ).forEach { (size, label) ->
                                    QuickPresetChip(
                                        label = label,
                                        selected = brickLotSize == size
                                    ) { brickLotSize = size }
                                }
                            }
                        }
                    }

                    val brickFloorResult = computeBrickFloorRequirement(
                        floorByArea = brickFloorByArea,
                        floorLengthStr = brickFloorLen,
                        floorLengthUnit = brickFloorLenUnit,
                        floorWidthStr = brickFloorWid,
                        floorWidthUnit = brickFloorWidUnit,
                        floorAreaStr = brickFloorArea,
                        floorAreaUnit = brickFloorAreaUnit,
                        brickLengthStr = brickLen,
                        brickWidthStr = brickWid,
                        brickHeightStr = brickHgt,
                        brickUnit = brickSizeUnit,
                        layingStyle = brickLayingStyle,
                        jointThicknessMmStr = brickFloorJointMm,
                        wastagePercentStr = brickWastage
                    )
                    if (brickFloorResult != null) {
                        val floorSqFt = constructionSqMetersToArea(brickFloorResult.floorAreaSqM, "sq ft")
                        val singleBrickFaceSqFt = constructionSqMetersToArea(brickFloorResult.singleBrickFaceAreaSqM, "sq ft")
                        val brickCostResult = computeBrickCost(
                            totalBricksNeeded = brickFloorResult.totalBricksNeeded,
                            unitPriceStr = brickPrice,
                            lotSizeStr = brickLotSize
                        )

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            backgroundColor = Color(0xFF0D47A1),
                            elevation = 6.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "BRICKS REQUIRED FOR FLOORING",
                                    style = MaterialTheme.typography.caption,
                                    color = Color(0xFFBBDEFB),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${brickFloorResult.totalBricksNeeded} Bricks",
                                    style = MaterialTheme.typography.h4,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Divider(
                                    color = Color.White.copy(alpha = 0.25f),
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                                MetricRow("Floor Area", "${formatMeasure(floorSqFt)} sq ft (${formatMeasure(brickFloorResult.floorAreaSqM)} m²)")
                                MetricRow(
                                    "Laying Style",
                                    if (brickLayingStyle == "edge") "On-Edge Laying (L × H)" else "Flat Laying (L × W)"
                                )
                                MetricRow("Single Brick Covered Area", "${formatMeasure(singleBrickFaceSqFt, 3)} sq ft (${formatMeasure(brickFloorResult.singleBrickFaceAreaSqM * 10000.0, 1)} cm²)")
                                MetricRow("Base Bricks (0% wastage)", "${brickFloorResult.bricksWithoutWastage} pcs")
                                MetricRow("Extra for Wastage", "+${brickFloorResult.wastageBricks} pcs")
                                MetricRow("Exact Calculation", formatMeasure(brickFloorResult.exactBricks, 1))

                                if (brickCostResult != null) {
                                    Divider(
                                        color = Color.White.copy(alpha = 0.25f),
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                    Text(
                                        "ESTIMATED BRICK COST",
                                        style = MaterialTheme.typography.caption,
                                        color = Color(0xFFBBDEFB),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "₹${formatMeasure(brickCostResult.totalCostExact, 2)}",
                                        style = MaterialTheme.typography.h4,
                                        color = Color(0xFFFFD54F),
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    MetricRow(
                                        "Price per Brick",
                                        "₹${formatMeasure(brickCostResult.pricePerBrick, 2)}"
                                    )
                                    MetricRow(
                                        "Lots Needed",
                                        "${formatMeasure(brickCostResult.totalLotsNeeded, 2)} lots (${brickCostResult.fullLotsNeeded} full lots of ${brickCostResult.lotSize})"
                                    )
                                    if (brickCostResult.lotSize > 1) {
                                        MetricRow(
                                            "Full Lots Total Cost",
                                            "₹${formatMeasure(brickCostResult.totalCostFullLots, 2)} (${brickCostResult.fullLotsNeeded} × ₹${formatMeasure(brickCostResult.unitPrice)})"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

fun computeInterest(
    principalStr: String,
    rateStr: String,
    timeStr: String,
    timeUnit: String,
    compoundingFreq: Int
): InterestResultData? {
    val principal = principalStr.toDoubleOrNull() ?: return null
    val rate = rateStr.toDoubleOrNull() ?: return null
    val timeRaw = timeStr.toDoubleOrNull() ?: return null
    if (principal <= 0 || rate < 0 || timeRaw <= 0) return null

    val tYears = when (timeUnit) {
        "Months" -> timeRaw / 12.0
        "Days" -> timeRaw / 365.0
        else -> timeRaw
    }

    val si = principal * rate * tYears / 100.0
    val siTotal = principal + si

    val n = compoundingFreq.coerceAtLeast(1)
    val ciTotal = principal * (1.0 + rate / (100.0 * n)).pow(n * tYears)
    val ci = ciTotal - principal

    val wholeYears = tYears.toInt().coerceAtMost(60)
    val breakdown = (1..wholeYears).map { yr ->
        val yrSimple = principal + (principal * rate * yr / 100.0)
        val yrCompound = principal * (1.0 + rate / (100.0 * n)).pow(n * yr.toDouble())
        InterestYearly(year = yr, simpleTotal = yrSimple, compoundTotal = yrCompound)
    }

    return InterestResultData(
        principal = principal,
        simpleInterest = si,
        simpleTotal = siTotal,
        compoundInterest = ci,
        compoundTotal = ciTotal,
        breakdown = breakdown
    )
}
