package database

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.kushal.mealapp.BannerAdView
import com.kushal.mealapp.GlobalCalculatorOverlay
import com.kushal.mealapp.GoogleSignInActivity
import kotlinx.coroutines.launch

// Soft Blush-Pink & Sky-Blue Aesthetic Palette
private val DashBgBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFFFDEFF6), // soft blush pink top
        Color(0xFFF6F5FF), // pearl lavender middle
        Color(0xFFEAF4FF)  // soft sky blue bottom
    )
)
private val PinkBlueAccentBrush = Brush.linearGradient(
    colors = listOf(Color(0xFFEC4899), Color(0xFF6366F1), Color(0xFF38BDF8))
)
private val CardGlassBorderBrush = Brush.linearGradient(
    colors = listOf(Color(0xFFF9A8D4).copy(alpha = 0.65f), Color(0xFF93C5FD).copy(alpha = 0.65f))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealScreen(viewModel: MealViewModel, navController: NavHostController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val allMembers by viewModel.allMembers.collectAsState(initial = emptyList())
    val allMeals by viewModel.allMeals1.observeAsState(emptyList())

    val personalCount = remember(allMembers) { allMembers.count { it.type == "Personal Account" } }
    val groupCount = remember(allMembers) { allMembers.count { it.type == "Group Member" } }

    var showProLimitDialog by remember { mutableStateOf(false) }
    val sharedPrefs = remember(context) { context.getSharedPreferences("SessionPrefs", Context.MODE_PRIVATE) }
    val isProUser = sharedPrefs.getBoolean("isProVersion", false)

    fun onAddMemberClicked() {
        if (!isProUser && allMembers.size >= 10) {
            showProLimitDialog = true
        } else {
            navController.navigate("member_form")
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color(0xFFFCF7FB),
                drawerShape = RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp),
                modifier = Modifier.width(300.dp)
            ) {
                // Sleek Pink-Indigo-Blue Header Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFFDB2777), Color(0xFF6366F1), Color(0xFF0284C7))
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 22.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(Color.White.copy(alpha = 0.24f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("📘", fontSize = 22.sp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Journal DayBook",
                                    fontSize = 18.sp,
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
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF3E2723),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                "Offline Expense Manager",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "EXPENSE MENU",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = Color(0xFF64748B),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )

                // 1. Add Member / Account
                NavigationDrawerItem(
                    label = { Text("Add Member / Account", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                    icon = { Icon(Icons.Outlined.GroupAdd, contentDescription = null, tint = Color(0xFF2563EB)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onAddMemberClicked()
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                )

                // 2. Member / Entity Table
                NavigationDrawerItem(
                    label = { Text("Member / Account", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                    icon = { Icon(Icons.Outlined.Person, contentDescription = null, tint = Color(0xFFDB2777)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        if (allMembers.isNotEmpty()) {
                            navController.navigate("entity")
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
                        scope.launch { drawerState.close() }
                        navController.navigate("add_meal_form")
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                )

                // 4. Combined Reports (Summary, Account & Monthly)
                NavigationDrawerItem(
                    label = { Text("Reports", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                    icon = { Icon(Icons.Outlined.BarChart, contentDescription = null, tint = Color(0xFF2563EB)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("combined_reports")
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                )

                // 5a. Group Expenses & Split
                NavigationDrawerItem(
                    label = { Text("Group Expenses & Split", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                    icon = { Icon(Icons.Outlined.Group, contentDescription = null, tint = Color(0xFFE11D48)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("group_expenses")
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                )

                // 5b. Group Report
                NavigationDrawerItem(
                    label = { Text("Group Report", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                    icon = { Icon(Icons.Outlined.Group, contentDescription = null, tint = Color(0xFF0284C7)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("group_report")
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                )

                // 6. Pie Chart
                NavigationDrawerItem(
                    label = { Text("Expense Pie Chart", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                    icon = { Icon(Icons.Outlined.InsertChart, contentDescription = null, tint = Color(0xFFEC4899)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navController.navigate("chart")
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = Color(0xFFE9D5FF)
                )

                // 8. Google Drive Sync
                NavigationDrawerItem(
                    label = { Text("Backup to Drive", fontWeight = FontWeight.SemiBold, fontSize = 14.sp) },
                    icon = { Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color(0xFF2563EB)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        context.startActivity(Intent(context, GoogleSignInActivity::class.java))
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                )

                Spacer(modifier = Modifier.weight(1f))

                // Soft Pink-Blue Footer Mode Chip
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, CardGlassBorderBrush),
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(listOf(Color(0xFFFCE7F3), Color(0xFFE0F2FE)))
                            )
                            .padding(12.dp),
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
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DashBgBrush)
        ) {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding(),
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    "Expenses Dashboard",
                                    color = Color(0xFF0F172A),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 19.sp,
                                    letterSpacing = (-0.3).sp
                                )
                                Text(
                                    "Personal & group ledger hub",
                                    color = Color(0xFF64748B),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        },
                        navigationIcon = {
                            Box(
                                modifier = Modifier
                                    .padding(start = 12.dp)
                                    .size(40.dp)
                                    .shadow(4.dp, CircleShape)
                                    .background(PinkBlueAccentBrush, CircleShape)
                                    .clickable { scope.launch { drawerState.open() } },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "Open Menu",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                        actions = {
                            if (isProUser) {
                                Surface(
                                    modifier = Modifier
                                        .padding(end = 12.dp)
                                        .clickable {
                                            Toast.makeText(
                                                context,
                                                "🌟 PRO MEMBER Active: Unlimited Members & Features Unlocked",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFFFFD700),
                                    shadowElevation = 2.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("🌟 ", fontSize = 12.sp)
                                        Text(
                                            "PRO",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp,
                                            color = Color(0xFF3E2723)
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    modifier = Modifier
                                        .padding(end = 12.dp)
                                        .shadow(3.dp, RoundedCornerShape(14.dp))
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            context.startActivity(
                                                Intent(context, com.kushal.mealapp.ProBillingActivity::class.java)
                                            )
                                        },
                                    color = Color.Transparent
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(Color(0xFFEC4899), Color(0xFF2563EB))
                                                )
                                            )
                                            .padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("👑 ", fontSize = 12.sp)
                                        Text(
                                            "PRO",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    )
                },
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
            ) { paddingValues ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(horizontal = 12.dp)
                ) {
                    // Dashboard Grid Menu
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Compact Live Snapshot Strip (Frosted Blush-Blue Glass Card)
                        item(span = { GridItemSpan(2) }) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.92f),
                                border = BorderStroke(1.dp, CardGlassBorderBrush),
                                shadowElevation = 2.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    DashboardMiniStat(
                                        label = "Personal",
                                        value = "$personalCount",
                                        bg = Color(0xFFE0F2FE),
                                        fg = Color(0xFF0369A1),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    DashboardMiniStat(
                                        label = "Group",
                                        value = "$groupCount",
                                        bg = Color(0xFFFCE7F3),
                                        fg = Color(0xFFBE185D),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    DashboardMiniStat(
                                        label = "Entries",
                                        value = "${allMeals.size}",
                                        bg = Color(0xFFEDE9FE),
                                        fg = Color(0xFF6D28D9),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // ==================== PART 1: PERSONAL EXPENSES ====================
                        item(span = { GridItemSpan(2) }) {
                            Spacer(modifier = Modifier.height(2.dp))
                            MenuSectionHeader(
                                title = "Personal Expenses",
                                subtitle = "Personal accounts, daily entries & reports",
                                emoji = "💳",
                                gradientColors = listOf(Color(0xFFFCE7F3), Color(0xFFDBEAFE)),
                                borderColors = listOf(Color(0xFFF9A8D4), Color(0xFF93C5FD)),
                                titleColor = Color(0xFF1E3A8A)
                            )
                        }
                        item {
                            ProfessionalMenuItem(
                                title = "Add Expenditure",
                                subtitle = "Expenses, transfers & receipts",
                                icon = Icons.Outlined.Edit,
                                badgeColor = Color(0xFFDB2777),
                                bgColor = Color(0xFFFCE7F3),
                                borderColor = Color(0xFFF9A8D4),
                                onClick = { navController.navigate("add_meal_form") }
                            )
                        }
                        item {
                            ProfessionalMenuItem(
                                title = "Reports",
                                subtitle = "Summary, Account & Monthly tabs",
                                icon = Icons.Outlined.Assessment,
                                badgeColor = Color(0xFF2563EB),
                                bgColor = Color(0xFFDBEAFE),
                                borderColor = Color(0xFF93C5FD),
                                onClick = { navController.navigate("combined_reports") }
                            )
                        }

                        // ==================== PART 2: GROUP EXPENSES ====================
                        item(span = { GridItemSpan(2) }) {
                            Spacer(modifier = Modifier.height(2.dp))
                            MenuSectionHeader(
                                title = "Group Expenses & Split",
                                subtitle = "Equal split, deposits, transfers & reports",
                                emoji = "👥",
                                gradientColors = listOf(Color(0xFFE0F2FE), Color(0xFFF3E8FF)),
                                borderColors = listOf(Color(0xFF7DD3FC), Color(0xFFD8B4FE)),
                                titleColor = Color(0xFF0F172A)
                            )
                        }
                        item {
                            ProfessionalMenuItem(
                                title = "Group Expenses",
                                subtitle = "Add expenses, deposits & transfers",
                                icon = Icons.Outlined.Group,
                                badgeColor = Color(0xFFE11D48),
                                bgColor = Color(0xFFFFE4E6),
                                borderColor = Color(0xFFFDA4AF),
                                onClick = { navController.navigate("group_expenses") }
                            )
                        }
                        item {
                            ProfessionalMenuItem(
                                title = "Group Report",
                                subtitle = "Split balances & PDF/CSV export",
                                icon = Icons.Outlined.Assessment,
                                badgeColor = Color(0xFF0369A1),
                                bgColor = Color(0xFFE0F2FE),
                                borderColor = Color(0xFF7DD3FC),
                                onClick = { navController.navigate("group_report") }
                            )
                        }

                        // ==================== PART 3: COMMON TOOLS & ANALYTICS ====================
                        item(span = { GridItemSpan(2) }) {
                            Spacer(modifier = Modifier.height(2.dp))
                            MenuSectionHeader(
                                title = "Directory & Analytics",
                                subtitle = "Shared tools for Personal & Group accounts",
                                emoji = "🛠️",
                                gradientColors = listOf(Color(0xFFEDE9FE), Color(0xFFFCE7F3)),
                                borderColors = listOf(Color(0xFFC4B5FD), Color(0xFFF9A8D4)),
                                titleColor = Color(0xFF312E81)
                            )
                        }
                        item {
                            ProfessionalMenuItem(
                                title = "Add Member / Account",
                                subtitle = "Create personal or group profile",
                                icon = Icons.Outlined.GroupAdd,
                                badgeColor = Color(0xFF1D4ED8),
                                bgColor = Color(0xFFDBEAFE),
                                borderColor = Color(0xFF93C5FD),
                                onClick = { onAddMemberClicked() }
                            )
                        }
                        item {
                            ProfessionalMenuItem(
                                title = "Members Directory",
                                subtitle = "View & edit all accounts/members",
                                icon = Icons.Outlined.Person,
                                badgeColor = Color(0xFF0D9488),
                                bgColor = Color(0xFFCCFBF1),
                                borderColor = Color(0xFF5EEAD4),
                                onClick = {
                                    if (allMembers.isNotEmpty()) {
                                        navController.navigate("entity")
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "No members or personal accounts available!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            )
                        }
                        item {
                            ProfessionalMenuItem(
                                title = "Expense Pie Chart",
                                subtitle = "Separate Personal & Group charts",
                                icon = Icons.Outlined.InsertChart,
                                badgeColor = Color(0xFFEC4899),
                                bgColor = Color(0xFFFCE7F3),
                                borderColor = Color(0xFFF9A8D4),
                                onClick = { navController.navigate("chart") }
                            )
                        }
                        item {
                            ProfessionalMenuItem(
                                title = "Backup & Restore",
                                subtitle = "Drive sync & mobile DB export/import",
                                icon = Icons.Default.CloudUpload,
                                badgeColor = Color(0xFF2563EB),
                                bgColor = Color(0xFFDBEAFE),
                                borderColor = Color(0xFF93C5FD),
                                onClick = {
                                    context.startActivity(Intent(context, GoogleSignInActivity::class.java))
                                }
                            )
                        }
                    }

                    // Sleek Frosted Disclaimer Strip
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, CardGlassBorderBrush),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("💡", fontSize = 14.sp, modifier = Modifier.padding(end = 6.dp))
                            Text(
                                text = "Offline data is stored on this device. Back up to Google Drive to keep it safe.",
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.sp,
                                color = Color(0xFF475569)
                            )
                        }
                    }
                }
            }

            // PRO Version Limit Dialog (Free Limit: 10 Members / Accounts)
            if (showProLimitDialog) {
                AlertDialog(
                    onDismissRequest = { showProLimitDialog = false },
                    containerColor = Color.White,
                    shape = RoundedCornerShape(20.dp),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("👑 ", fontSize = 22.sp)
                            Text(
                                text = "PRO Version Required",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = Color(0xFF0F172A)
                            )
                        }
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Free version limit of 10 members / accounts reached (${allMembers.size}/10 created).",
                                fontSize = 14.sp,
                                color = Color(0xFF334155)
                            )
                            Text(
                                text = "Upgrade to the PRO Version to add unlimited group members and personal accounts!",
                                fontSize = 13.sp,
                                color = Color(0xFF2563EB),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showProLimitDialog = false
                                context.startActivity(Intent(context, com.kushal.mealapp.ProBillingActivity::class.java))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Upgrade to PRO", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showProLimitDialog = false }) {
                            Text("Cancel", color = Color(0xFF64748B))
                        }
                    }
                )
            }

            GlobalCalculatorOverlay()
        }
    }
}

@Composable
private fun DashboardMiniStat(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = fg,
                maxLines = 1
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}

/**
 * Sleek Pastel Section Banner Header (Light Pinkish & Light Bluish Finish)
 */
@Composable
private fun MenuSectionHeader(
    title: String,
    subtitle: String,
    emoji: String,
    gradientColors: List<Color>,
    borderColors: List<Color>,
    titleColor: Color
) {
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, Brush.horizontalGradient(borderColors)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(gradientColors))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White.copy(alpha = 0.88f),
                shadowElevation = 1.dp,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(emoji, fontSize = 17.sp)
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = titleColor
                )
                Text(
                    text = subtitle,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF475569)
                )
            }
        }
    }
}

/**
 * Sleek Frosted Dashboard Card with Blush-Blue Gradient Border
 */
@Composable
fun ProfessionalMenuItem(
    title: String,
    icon: ImageVector,
    badgeColor: Color,
    bgColor: Color,
    subtitle: String = "",
    borderColor: Color = Color(0xFFE2E8F0),
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, CardGlassBorderBrush),
        shadowElevation = 3.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle pastel diagonal corner tint for a sleek glossy finish
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(56.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(bgColor.copy(alpha = 0.75f), Color.Transparent)
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 13.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = bgColor,
                    border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f)),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            modifier = Modifier.size(24.dp),
                            tint = badgeColor
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color(0xFF0F172A),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        fontSize = 10.sp,
                        color = Color(0xFF64748B),
                        textAlign = TextAlign.Center,
                        lineHeight = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
