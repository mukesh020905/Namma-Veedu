package com.nambaveedu.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nambaveedu.app.ui.ai.VeeduAiScreen
import com.nambaveedu.app.ui.ai.VeeduAiViewModel
import com.nambaveedu.app.ui.auth.AuthViewModel
import com.nambaveedu.app.ui.auth.LoginScreen
import com.nambaveedu.app.ui.auth.RegisterScreen
import com.nambaveedu.app.ui.chat.HouseChatViewModel
import com.nambaveedu.app.ui.dashboard.DashboardScreen
import com.nambaveedu.app.ui.dashboard.DashboardViewModel
import com.nambaveedu.app.ui.money.MoneyScreen
import com.nambaveedu.app.ui.money.MoneyViewModel
import com.nambaveedu.app.ui.onboarding.OnboardingScreen
import com.nambaveedu.app.ui.settings.AppSettingsViewModel
import com.nambaveedu.app.ui.splash.SplashScreen
import com.nambaveedu.app.ui.squad.SquadOpsScreen
import com.nambaveedu.app.ui.squad.SquadOpsViewModel
import com.nambaveedu.app.ui.tabs.AiTabScreen
import com.nambaveedu.app.ui.tabs.MeTabScreen
import com.nambaveedu.app.ui.theme.NambaTheme

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val MAIN = "main"
}

enum class BottomTab(val route: String, val label: String, val icon: ImageVector) {
    VEEDU("veedu", "Veedu", Icons.Rounded.Home),
    MONEY("money", "Money", Icons.Rounded.AccountBalanceWallet),
    AI("ai", "AI", Icons.Rounded.AutoAwesome),
    SQUAD("squad", "Squad", Icons.Rounded.Groups),
    ME("me", "Me", Icons.Rounded.Person)
}

@Composable
fun NambaNavGraph(
    settingsViewModel: AppSettingsViewModel
) {
    val rootNavController = rememberNavController()
    val authViewModel: AuthViewModel = hiltViewModel()
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()

    NavHost(
        navController = rootNavController,
        startDestination = Routes.SPLASH
    ) {
        composable(Routes.SPLASH) {
            SplashScreen(
                onFinished = {
                    rootNavController.navigate(Routes.ONBOARDING) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                onComplete = {
                    rootNavController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.LOGIN) {
            LoginScreen(
                state = authState,
                playfulCopy = settingsState.playfulCopyEnabled,
                onEmailChange = authViewModel::onEmailChange,
                onPasswordChange = authViewModel::onPasswordChange,
                onTogglePassword = authViewModel::togglePasswordVisibility,
                onLoginClick = {
                    if (authViewModel.login()) {
                        rootNavController.navigate(Routes.MAIN) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                        }
                    }
                },
                onDemoLoginClick = {
                    if (authViewModel.demoLogin()) {
                        rootNavController.navigate(Routes.MAIN) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                        }
                    }
                },
                onNavigateToRegister = { rootNavController.navigate(Routes.REGISTER) },
                onSendPasswordReset = authViewModel::sendPasswordReset,
                onClearResetMessage = authViewModel::clearResetMessage
            )
        }
        composable(Routes.REGISTER) {
            RegisterScreen(
                state = authState,
                onFullNameChange = authViewModel::onFullNameChange,
                onEmailChange = authViewModel::onEmailChange,
                onPhoneChange = authViewModel::onPhoneChange,
                onPasswordChange = authViewModel::onPasswordChange,
                onTogglePassword = authViewModel::togglePasswordVisibility,
                onRegisterClick = {
                    if (authViewModel.register()) {
                        rootNavController.navigate(Routes.MAIN) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                        }
                    }
                },
                onNavigateToLogin = { rootNavController.popBackStack() }
            )
        }
        composable(Routes.MAIN) {
            MainShellScreen(
                settingsViewModel = settingsViewModel,
                userEmail = authState.email,
                onLogout = {
                    authViewModel.logout()
                    rootNavController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.MAIN) { inclusive = true }
                    }
                }
            )
        }
    }
}

@Composable
fun MainShellScreen(
    settingsViewModel: AppSettingsViewModel,
    userEmail: String,
    onLogout: () -> Unit
) {
    val tabNavController = rememberNavController()
    val dashboardViewModel: DashboardViewModel = hiltViewModel()
    val moneyViewModel: MoneyViewModel = hiltViewModel()
    val squadOpsViewModel: SquadOpsViewModel = hiltViewModel()
    val houseChatViewModel: HouseChatViewModel = hiltViewModel()
    val veeduAiViewModel: VeeduAiViewModel = hiltViewModel()
    val dashboardState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
    val moneyState by moneyViewModel.uiState.collectAsStateWithLifecycle()
    val squadOpsState by squadOpsViewModel.uiState.collectAsStateWithLifecycle()
    val houseChatState by houseChatViewModel.uiState.collectAsStateWithLifecycle()
    val veeduAiState by veeduAiViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val colors = NambaTheme.colors

    val navBackStackEntry by tabNavController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    fun navigateToTab(route: String) {
        tabNavController.navigate(route) {
            popUpTo(tabNavController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = colors.backgroundPrimary,
        bottomBar = {
            NavigationBar(
                containerColor = colors.backgroundSecondary
            ) {
                BottomTab.entries.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = { navigateToTab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = colors.onAccentPrimary,
                            selectedTextColor = colors.accentPrimary,
                            indicatorColor = colors.accentPrimary,
                            unselectedIconColor = colors.textSecondary,
                            unselectedTextColor = colors.textSecondary
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = tabNavController,
            startDestination = BottomTab.VEEDU.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(BottomTab.VEEDU.route) {
                DashboardScreen(
                    state = dashboardState,
                    playfulCopy = settingsState.playfulCopyEnabled,
                    onRefresh = dashboardViewModel::refresh,
                    onToggleTask = dashboardViewModel::toggleTaskCompletion,
                    onToggleDinner = dashboardViewModel::toggleUserDinnerAttendance,
                    onQuickNavigateTab = ::navigateToTab,
                    onDismissBanner = dashboardViewModel::clearBanner
                )
            }
            composable(BottomTab.MONEY.route) {
                MoneyScreen(
                    state = moneyState,
                    onAddExpense = moneyViewModel::addExpense,
                    onReverseExpense = moneyViewModel::reverseExpense,
                    onInitiateUpi = moneyViewModel::initiateUpiSettlement,
                    onConfirmSettlement = moneyViewModel::confirmSettlement,
                    onGenerateBill = moneyViewModel::generateBillForPeriod,
                    onClearMessage = moneyViewModel::clearMessage
                )
            }
            composable(BottomTab.AI.route) {
                VeeduAiScreen(
                    state = veeduAiState,
                    playfulCopy = settingsState.playfulCopyEnabled,
                    onSendPrompt = veeduAiViewModel::sendPrompt,
                    onConfirmAction = veeduAiViewModel::confirmAction,
                    onRejectAction = veeduAiViewModel::rejectAction
                )
            }
            composable(BottomTab.SQUAD.route) {
                SquadOpsScreen(
                    state = squadOpsState,
                    chatState = houseChatState,
                    onSetAvailability = squadOpsViewModel::setAvailability,
                    onToggleMeal = squadOpsViewModel::toggleMeal,
                    onRotateTask = squadOpsViewModel::rotateTask,
                    onCompleteTask = squadOpsViewModel::completeTask,
                    onAddGrocery = squadOpsViewModel::addGrocery,
                    onPurchaseGrocery = squadOpsViewModel::purchaseAndConvertGrocery,
                    onAdjustInventory = squadOpsViewModel::adjustInventory,
                    onRegisterGuest = squadOpsViewModel::registerGuest,
                    onCreateMaintenance = squadOpsViewModel::createMaintenance,
                    onAdvanceMaintenance = squadOpsViewModel::advanceMaintenanceStatus,
                    onSelectConversation = houseChatViewModel::selectConversation,
                    onSendChatMessage = houseChatViewModel::sendMessage,
                    onSimulateReconnect = houseChatViewModel::simulateDisconnectAndReconnect,
                    onMarkReconnected = houseChatViewModel::markReconnected,
                    onClearMessage = squadOpsViewModel::clearMessage
                )
            }
            composable(BottomTab.ME.route) {
                MeTabScreen(
                    settings = settingsState,
                    userEmail = userEmail,
                    onToggleTheme = settingsViewModel::toggleTheme,
                    onTogglePlayfulCopy = settingsViewModel::togglePlayfulCopy,
                    onSelectLanguage = settingsViewModel::setLanguage,
                    onLogout = onLogout
                )
            }
        }
    }
}
