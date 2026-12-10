package com.plutus.money.ui

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.navigation.NavBackStackEntry
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Category
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.plutus.money.ui.bills.BillsScreen
import com.plutus.money.ui.split.SplitScreen
import androidx.compose.runtime.LaunchedEffect
import com.plutus.money.ui.spending.OwedScreen
import com.plutus.money.ui.spending.SpendingScreen
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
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
    Spending("spending", "Spending", Icons.Outlined.BarChart),
    Transactions("transactions", "Transactions", Icons.AutoMirrored.Outlined.ReceiptLong),
    Budgets("budgets", "Budgets", Icons.Outlined.PieChart),
    Bills("bills", "Bills", Icons.Outlined.CalendarMonth),
    Settings("settings", "Settings", Icons.Outlined.Settings),
}

@Composable
fun PlutusRoot() {
    val budgets by remember { AppGraph.dao.budgets() }.collectAsStateWithLifecycle(null)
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
    val pending by PendingNav.route.collectAsStateWithLifecycle()
    LaunchedEffect(pending) { pending?.let { nav.navigate(it); PendingNav.route.value = null } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { scaffoldPadding ->
        // Room under the floating dock so the last rows can scroll clear of it.
        val padding = PaddingValues(top = scaffoldPadding.calculateTopPadding(), bottom = scaffoldPadding.calculateBottomPadding() + 96.dp)
        var menu by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxSize()) {
        // Tabs cross-fade; pushed screens (add, split, review…) slide a little and fade, all on one ease-in-out curve.
        fun isTab(e: NavBackStackEntry) = Tab.entries.any { it.route == e.destination.route }
        fun AnimatedContentTransitionScope<NavBackStackEntry>.push() = !isTab(targetState) || !isTab(initialState)
        NavHost(
            nav, startDestination = Tab.Home.route,
            enterTransition = {
                if (push()) fadeIn(Motion.ease()) + slideInHorizontally(Motion.ease()) { it / 6 } else fadeIn(Motion.ease())
            },
            exitTransition = {
                if (push()) fadeOut(Motion.ease(Motion.SHORT)) + slideOutHorizontally(Motion.ease()) { -it / 12 } else fadeOut(Motion.ease(Motion.SHORT))
            },
            popEnterTransition = {
                if (push()) fadeIn(Motion.ease()) + slideInHorizontally(Motion.ease()) { -it / 12 } else fadeIn(Motion.ease())
            },
            popExitTransition = {
                if (push()) fadeOut(Motion.ease(Motion.SHORT)) + slideOutHorizontally(Motion.ease()) { it / 6 } else fadeOut(Motion.ease(Motion.SHORT))
            },
        ) {
            composable(Tab.Home.route) {
                HomeScreen(
                    padding, onOpenTransaction = openTxn, onSeeAll = { nav.openTab(Tab.Transactions.route) },
                    onReview = { nav.navigate("review") }, onFixCapture = { openNotificationAccess(ctx) }, onBudgets = { nav.openTab(Tab.Budgets.route) }, onBills = { nav.openTab(Tab.Bills.route) },
                )
            }
            composable(Tab.Spending.route) { SpendingScreen(padding, onOpenTransaction = openTxn, onOwed = { nav.navigate("owed") }) }
            composable("split/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                SplitScreen(e.arguments!!.getLong("id"), onBack = { nav.popBackStack() }, onSaved = { nav.popBackStack(); nav.navigate("owed") })
            }
            composable("owed") { OwedScreen(onBack = { nav.popBackStack() }, onOpenTransaction = openTxn) }
            composable(Tab.Transactions.route) { TransactionsScreen(padding, onOpen = openTxn) }
            composable(Tab.Budgets.route) { BudgetsScreen(padding) }
            composable(Tab.Bills.route) { BillsScreen(padding) }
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
                    onSplit = { id -> nav.navigate("split/$id") },
                )
            }
            composable("review") { ReviewScreen(onBack = { nav.popBackStack() }, onAddManually = { id -> nav.navigate("add?capture=$id") }, onOpen = openTxn) }
            composable("categories") { CategoriesScreen(onBack = { nav.popBackStack() }) }
        }
        AnimatedVisibility(
            onTab,
            Modifier.align(Alignment.BottomCenter).padding(bottom = scaffoldPadding.calculateBottomPadding() + 12.dp),
            enter = fadeIn(Motion.ease()) + slideInVertically(Motion.ease()) { it / 2 },
            exit = fadeOut(Motion.ease(Motion.SHORT)) + slideOutVertically(Motion.ease(Motion.SHORT)) { it / 2 },
        ) {
            Dock(Modifier, onList = { nav.openTab(Tab.Spending.route) }, onAdd = { nav.navigate("add") }, onMenu = { menu = true })
        }
        }
        if (menu) MenuSheet(route, onDismiss = { menu = false }) { r -> menu = false; if (r in Tab.entries.map { it.route }) nav.openTab(r) else nav.navigate(r) }
    }
}

/** Worthful-style floating dock: three round glass buttons instead of a tab bar. */
@Composable
private fun Dock(modifier: Modifier, onList: () -> Unit, onAdd: () -> Unit, onMenu: () -> Unit) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        DockButton(Icons.Outlined.BarChart, "Spending", 58, onList)
        DockButton(Icons.Outlined.Add, "Add", 70, onAdd, primary = true)
        DockButton(Icons.Outlined.GridView, "Menu", 58, onMenu)
    }
}

@Composable
private fun DockButton(icon: ImageVector, label: String, size: Int, onClick: () -> Unit, primary: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, Motion.ease(Motion.SHORT), label = "dock")
    Box(
        Modifier.graphicsLayer { scaleX = scale; scaleY = scale }.size(size.dp).shadow(12.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.25f))
            .clip(CircleShape)
            .background(if (primary) scheme.onSurface else if (isSystemInDarkTheme()) scheme.surfaceContainerHighest else scheme.surfaceContainerLow)
            .border(0.5.dp, scheme.outlineVariant, CircleShape)
            .clickable(press, LocalIndication.current, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size((size * 0.42).dp), tint = if (primary) scheme.surface else scheme.onSurface) }
}

private data class MenuItem(val route: String, val label: String, val icon: ImageVector, val tint: Color)

private val menuItems = listOf(
    MenuItem("home", "Overview", Icons.Outlined.Home, Color(0xFF30D158)),
    MenuItem("spending", "Spending", Icons.Outlined.BarChart, Color(0xFF64D2FF)),
    MenuItem("transactions", "Transactions", Icons.AutoMirrored.Outlined.ReceiptLong, Color(0xFF0A84FF)),
    MenuItem("budgets", "Budgets", Icons.Outlined.PieChart, Color(0xFFFF9F0A)),
    MenuItem("bills", "Bills", Icons.Outlined.CalendarMonth, Color(0xFFFF375F)),
    MenuItem("categories", "Categories", Icons.Outlined.Category, Color(0xFFBF5AF2)),
    MenuItem("review", "Review", Icons.Outlined.ReportProblem, Color(0xFFFF453A)),
    MenuItem("settings", "Settings", Icons.Outlined.Settings, Color(0xFF8E8E93)),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MenuSheet(current: String?, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            menuItems.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { m ->
                        val on = m.route == current
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                                .background(if (on) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { onPick(m.route) }.padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(m.icon, null, tint = m.tint, modifier = Modifier.size(26.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(m.label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
