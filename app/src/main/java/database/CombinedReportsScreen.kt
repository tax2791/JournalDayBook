package database

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.InsertChart
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kushal.mealapp.BannerAdView

enum class CombinedReportTab(
    val label: String,
    val icon: ImageVector,
    val accentStart: Color,
    val accentEnd: Color
) {
    SUMMARY(
        label = "Summary",
        icon = Icons.Outlined.BarChart,
        accentStart = Color(0xFF2563EB),
        accentEnd = Color(0xFF1D4ED8)
    ),
    ACCOUNT(
        label = "Account",
        icon = Icons.Outlined.Assessment,
        accentStart = Color(0xFF0284C7),
        accentEnd = Color(0xFF0369A1)
    ),
    MONTHLY(
        label = "Monthly",
        icon = Icons.Outlined.InsertChart,
        accentStart = Color(0xFF7C3AED),
        accentEnd = Color(0xFF6D28D9)
    )
}

@Composable
fun CombinedReportsScreen(
    viewModel: MealViewModel,
    initialTab: CombinedReportTab = CombinedReportTab.SUMMARY,
    onNavigateToAddExp: () -> Unit = {}
) {
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
    var showAiMathBox by rememberSaveable { mutableStateOf(false) }

    val bgBrush = remember {
        Brush.verticalGradient(
            listOf(Color(0xFFFDEFF6), Color(0xFFF6F5FF), Color(0xFFEAF4FF))
        )
    }
    val tabBorderBrush = remember {
        Brush.linearGradient(
            listOf(Color(0xFFF9A8D4).copy(alpha = 0.7f), Color(0xFF93C5FD).copy(alpha = 0.7f))
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            containerColor = Color.Transparent,
            bottomBar = {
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
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Compact App Header Title before Report Tabs
                Text(
                    text = "Journal DayBook",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0F172A),
                    letterSpacing = 0.2.sp,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 2.dp)
                )

                // Sleek Unified 3-Tab Switcher Bar + AI Math Toggle Icon
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, tabBorderBrush),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CombinedReportTab.entries.forEach { tab ->
                            val isSelected = selectedTab == tab
                            val contentColor by animateColorAsState(
                                targetValue = if (isSelected) Color.White else Color(0xFF334155),
                                animationSpec = tween(200),
                                label = "reportTabContent"
                            )
                            val pillBrush = remember(isSelected, tab) {
                                if (isSelected) {
                                    Brush.horizontalGradient(listOf(tab.accentStart, tab.accentEnd))
                                } else {
                                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pillBrush)
                                    .clickable { selectedTab = tab },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (isSelected) contentColor else tab.accentStart,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = tab.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = contentColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Compact AI Math Expression Box Toggle Icon (works for all 3 tabs)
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
                                .clickable { showAiMathBox = !showAiMathBox },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "AI Math Expression Box",
                                tint = if (showAiMathBox) Color.White else Color(0xFF6A1B9A),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                // Expandable Free AI Math Expression Box (shared across all 3 report tabs)
                AnimatedVisibility(
                    visible = showAiMathBox,
                    enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        com.kushal.mealapp.SmartMathCalculationBoxShared(
                            mealViewModel = viewModel,
                            title = "Free AI Math Expression Box",
                            cardBg = Color(0xFFF3E5F5),
                            borderColor = Color(0xFFCE93D8),
                            accentColor = Color(0xFF6A1B9A),
                            digitBg = Color(0xFFE1BEE7),
                            digitTextColor = Color(0xFF4A148C)
                        )
                    }
                }

                // Active Report Content (reuses each existing report screen directly)
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                        (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { width -> direction * (width / 10) })
                            .togetherWith(
                                fadeOut(tween(140)) + slideOutHorizontally(tween(200)) { width -> -direction * (width / 10) }
                            )
                    },
                    label = "combinedReportContent",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { tab ->
                    when (tab) {
                        CombinedReportTab.SUMMARY -> SummaryTable(
                            viewModel = viewModel,
                            onNavigateToAddExp = onNavigateToAddExp,
                            isEmbedded = true
                        )
                        CombinedReportTab.ACCOUNT -> MemberReportScreen(
                            viewModel = viewModel,
                            isEmbedded = true
                        )
                        CombinedReportTab.MONTHLY -> Listwise(
                            viewModel = viewModel,
                            onNavigateToAddExp = onNavigateToAddExp,
                            isEmbedded = true
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExportMenuButton(
    onExportPdf: () -> Unit,
    onExportExcel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (expanded) Color(0xFFD1FAE5) else Color(0xFFECFDF5),
            border = BorderStroke(
                1.dp,
                if (expanded) Color(0xFF10B981) else Color(0xFF6EE7B7)
            ),
            shadowElevation = if (expanded) 2.dp else 0.dp,
            modifier = Modifier
                .size(34.dp)
                .clickable { expanded = true }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.FileDownload,
                    contentDescription = "Export PDF or Excel",
                    tint = Color(0xFF047857),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(14.dp),
            containerColor = Color.White,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
            modifier = Modifier.widthIn(min = 166.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF8FAFC))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Export as",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF475569)
                )
            }
            HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 0.6.dp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        expanded = false
                        onExportPdf()
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFFFE4E6)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = "Export PDF",
                        tint = Color(0xFFE11D48),
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column {
                    Text(
                        text = "PDF",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Formatted report",
                        fontSize = 9.5.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }

            HorizontalDivider(
                color = Color(0xFFF1F5F9),
                thickness = 0.6.dp,
                modifier = Modifier.padding(horizontal = 10.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        expanded = false
                        onExportExcel()
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFD1FAE5)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.TableChart,
                        contentDescription = "Export Excel",
                        tint = Color(0xFF059669),
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column {
                    Text(
                        text = "Excel",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Spreadsheet CSV",
                        fontSize = 9.5.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }
        }
    }
}
