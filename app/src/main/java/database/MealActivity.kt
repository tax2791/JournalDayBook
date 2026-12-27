package database

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kushal.mealapp.AutoSyncFlashOverlay

class MealActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        // Get MealDao instance from the database
        val mealDao = MyApp.getDatabase(this).mealDao()

        // Use ViewModelProvider factory
        val mealViewModel: MealViewModel by viewModels {
            MealViewModelFactory(mealDao)
        }

        val initialRoute = intent.getStringExtra("route") ?: "meal_page"

        setContent {
            val navController = rememberNavController()

            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = initialRoute
                ) {
                    composable("meal_page") {
                        MealScreen(viewModel = mealViewModel, navController = navController)
                    }

                    composable("add_meal_form") {
                        ExpForm(
                            viewModel = mealViewModel,
                            onNavigateToAddMember = {
                                navController.navigate("member_form")
                            },
                            onSaveComplete = {
                                // Main menu route: Stay on page for next entry
                            }
                        )
                    }

                    composable("meal_form") {
                        ExpForm(
                            viewModel = mealViewModel,
                            onNavigateToAddMember = {
                                navController.navigate("member_form")
                            },
                            onSaveComplete = {
                                if (navController.previousBackStackEntry != null) {
                                    navController.popBackStack()
                                }
                            }
                        )
                    }

                    composable("member_form") {
                        MemberForm(viewModel = mealViewModel)
                    }

                    composable("summary_table1") {
                        SummaryTable(
                            viewModel = mealViewModel,
                            onNavigateToAddExp = { navController.navigate("meal_form") },
                            onNavigateRoute = { route -> navController.navigate(route) }
                        )
                    }

                    composable("chart") {
                        MealPieChart(viewModel = mealViewModel)
                    }

                    composable("entity") {
                        EntityTable(
                            viewModel = mealViewModel,
                            initialTab = "ACCOUNT"
                        )
                    }

                    composable("entity_group") {
                        EntityTable(
                            viewModel = mealViewModel,
                            initialTab = "GROUP"
                        )
                    }

                    composable("listwise") {
                        SummaryTable(
                            viewModel = mealViewModel,
                            onNavigateToAddExp = { navController.navigate("meal_form") },
                            initialReportMode = SummaryReportMode.DATE_LEDGER,
                            onNavigateRoute = { route -> navController.navigate(route) }
                        )
                    }

                    composable("combined_reports") {
                        SummaryTable(
                            viewModel = mealViewModel,
                            onNavigateToAddExp = { navController.navigate("meal_form") },
                            onNavigateRoute = { route -> navController.navigate(route) }
                        )
                    }

                    composable("group_report") {
                        GroupReportScreen(viewModel = mealViewModel)
                    }

                    composable("member_form_group") {
                        MemberForm(
                            viewModel = mealViewModel,
                            initialEntryType = "Group Member",
                            onFormSubmitted = {
                                if (navController.previousBackStackEntry != null) {
                                    navController.popBackStack()
                                }
                            }
                        )
                    }

                    composable("group_expenses") {
                        GroupExpenseScreen(
                            viewModel = mealViewModel,
                            onNavigateToAddMember = { navController.navigate("member_form_group") },
                            onNavigateRoute = { route -> navController.navigate(route) }
                        )
                    }

                    composable("smart_note") {
                        SmartNoteScreen(viewModel = mealViewModel)
                    }

                    composable("calendar") {
                        CalendarScreen(
                            viewModel = mealViewModel,
                            onNavigateToAddExp = { navController.navigate("meal_form") }
                        )
                    }
                }

                AutoSyncFlashOverlay()
            }
        }
    }
}