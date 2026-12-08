package com.plutus.money.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.plutus.money.AppGraph
import com.plutus.money.domain.Period
import com.plutus.money.ui.add.AddScreen
import com.plutus.money.ui.budgets.BudgetsScreen
import com.plutus.money.ui.categories.CategoriesScreen
import com.plutus.money.ui.home.HomeScreen
import com.plutus.money.ui.onboarding.OnboardingScreen
import com.plutus.money.ui.review.ReviewScreen
import com.plutus.money.ui.settings.SettingsScreen
import com.plutus.money.ui.settings.openNotificationAccess
import com.plutus.money.ui.transactions.TransactionsScreen
import androidx.compose.ui.platform.LocalContext

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Home("home", "Home", Icons.Outlined.Home),
    Transactions("transactions", "Transactions", Icons.AutoMirrored.Outlined.ReceiptLong),
    Budgets("budgets", "Budgets", Icons.Outlined.PieChart),
    Settings("settings", "Settings", Icons.Outlined.Settings),
}

@Composable
fun PlutusRoot() {
    val budgets by remember { AppGraph.dao.budgets() }.collectAsState(null)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when {
            budgets == null -> Box(Modifier.fillMaxSize())
            budgets!!.none { it.period == Period.MONTHLY && it.categoryId == null } -> OnboardingScreen()
            else -> PlutusNav()
        }
    }
}

private fun NavHostController.openTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun PlutusNav() {
    val nav = rememberNavController()
    val ctx = LocalContext.current
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val onTab = Tab.entries.any { it.route == route }
    val openTxn = { id: Long -> nav.navigate("add?id=$id") }

    Scaffold(
        bottomBar = {
            if (onTab) NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(selected = route == t.route, onClick = { nav.openTab(t.route) }, icon = { Icon(t.icon, null) }, label = { Text(t.label) })
                }
            }
        },
        floatingActionButton = {
            if (route == Tab.Home.route || route == Tab.Transactions.route) ExtendedFloatingActionButton(
                onClick = { nav.navigate("add") }, icon = { Icon(Icons.Outlined.Add, null) }, text = { Text("Add") },
            )
        },
    ) { padding ->
        NavHost(nav, startDestination = Tab.Home.route) {
            composable(Tab.Home.route) {
                HomeScreen(
                    padding, onOpenTransaction = openTxn, onSeeAll = { nav.openTab(Tab.Transactions.route) },
                    onReview = { nav.navigate("review") }, onFixCapture = { openNotificationAccess(ctx) }, onBudgets = { nav.openTab(Tab.Budgets.route) },
                )
            }
            composable(Tab.Transactions.route) { TransactionsScreen(padding, onOpen = openTxn) }
            composable(Tab.Budgets.route) { BudgetsScreen(padding) }
            composable(Tab.Settings.route) { SettingsScreen(padding, onCategories = { nav.navigate("categories") }, onReview = { nav.navigate("review") }) }
            composable(
                "add?id={id}&capture={capture}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("capture") { type = NavType.LongType; defaultValue = -1L },
                ),
            ) { e ->
                AddScreen(
                    editId = e.arguments?.getLong("id")?.takeIf { it > 0 },
                    fromCaptureId = e.arguments?.getLong("capture")?.takeIf { it > 0 },
                    onDone = { nav.popBackStack() },
                )
            }
            composable("review") { ReviewScreen(onBack = { nav.popBackStack() }, onAddManually = { id -> nav.navigate("add?capture=$id") }, onOpen = openTxn) }
            composable("categories") { CategoriesScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
