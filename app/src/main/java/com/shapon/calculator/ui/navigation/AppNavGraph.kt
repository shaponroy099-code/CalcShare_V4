package com.shapon.calculator.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.shapon.calculator.CalculatorApp
import com.shapon.calculator.ui.screens.AboutAppScreen
import com.shapon.calculator.ui.screens.AppSettingsScreen
import com.shapon.calculator.ui.screens.CalculatorHistoryScreen
import com.shapon.calculator.ui.screens.CalculatorHomeScreen
import com.shapon.calculator.ui.screens.LiveScreenViewerScreen
import com.shapon.calculator.ui.screens.NetworkInfoScreen
import com.shapon.calculator.ui.screens.NetworkSettingsScreen
import com.shapon.calculator.ui.screens.ReceiverSetupScreen
import com.shapon.calculator.ui.screens.ScientificCalculatorScreen
import com.shapon.calculator.ui.screens.ScreenShareAccessScreen
import com.shapon.calculator.ui.screens.ScreenShareDashboardScreen
import com.shapon.calculator.ui.screens.SenderSetupScreen
import com.shapon.calculator.ui.screens.VideoQualitySettingsScreen
import com.shapon.calculator.ui.theme.BlackBackground

object Routes {
    const val CALCULATOR_HOME = "calculator_home"
    const val CALCULATOR_HISTORY = "calculator_history"
    const val SCIENTIFIC_CALCULATOR = "scientific_calculator"
    const val SCREEN_SHARE_ACCESS = "screen_share_access"
    const val SCREEN_SHARE_DASHBOARD = "screen_share_dashboard"
    const val SENDER_SETUP = "sender_setup"
    const val RECEIVER_SETUP = "receiver_setup"
    const val LIVE_SCREEN_VIEWER = "live_screen_viewer"
    const val VIDEO_QUALITY_SETTINGS = "video_quality_settings"
    const val NETWORK_SETTINGS = "network_settings"
    const val NETWORK_INFO = "network_info"
    const val APP_SETTINGS = "app_settings"
    const val ABOUT_APP = "about_app"
}

@Composable
fun AppNavGraph(
    app: CalculatorApp,
    onRequestStartScreenShare: () -> Unit,
    onRequestStopScreenShare: () -> Unit,
    onRequestStartNetworkService: () -> Unit,
    onRequestStopNetworkService: () -> Unit
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.CALCULATOR_HOME,
        modifier = Modifier
            .fillMaxSize()
            .background(BlackBackground)
            .systemBarsPadding(),
        enterTransition = {
            slideIntoContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.Start,
                animationSpec = tween(240)
            ) + fadeIn(tween(200))
        },
        exitTransition = {
            fadeOut(tween(180))
        },
        popEnterTransition = {
            fadeIn(tween(200))
        },
        popExitTransition = {
            slideOutOfContainer(
                towards = AnimatedContentTransitionScope.SlideDirection.End,
                animationSpec = tween(240)
            ) + fadeOut(tween(180))
        }
    ) {
        composable(Routes.CALCULATOR_HOME) {
            CalculatorHomeScreen(
                app = app,
                onOpenHistory = { navController.navigate(Routes.CALCULATOR_HISTORY) },
                onOpenScientific = { navController.navigate(Routes.SCIENTIFIC_CALCULATOR) },
                onOpenScreenShare = { navController.navigate(Routes.SCREEN_SHARE_ACCESS) },
                onOpenSettings = { navController.navigate(Routes.APP_SETTINGS) }
            )
        }

        composable(Routes.CALCULATOR_HISTORY) {
            CalculatorHistoryScreen(
                app = app,
                onBack = { navController.popBackStack() },
                onReuseValue = { value ->
                    app.calculatorController.loadFromHistory(value)
                    navController.popBackStack()
                }
            )
        }

        composable(Routes.SCIENTIFIC_CALCULATOR) {
            ScientificCalculatorScreen(
                app = app,
                onBack = { navController.popBackStack() },
                onOpenHistory = { navController.navigate(Routes.CALCULATOR_HISTORY) },
                onOpenSettings = { navController.navigate(Routes.APP_SETTINGS) }
            )
        }

        composable(Routes.SCREEN_SHARE_ACCESS) {
            ScreenShareAccessScreen(
                app = app,
                onBack = { navController.popBackStack() },
                onUnlocked = {
                    navController.navigate(Routes.SCREEN_SHARE_DASHBOARD) {
                        popUpTo(Routes.SCREEN_SHARE_ACCESS) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.SCREEN_SHARE_DASHBOARD) {
            ScreenShareDashboardScreen(
                app = app,
                onBack = { navController.popBackStack() },
                onOpenSenderSetup = { navController.navigate(Routes.SENDER_SETUP) },
                onOpenReceiverSetup = { navController.navigate(Routes.RECEIVER_SETUP) },
                onOpenLiveViewer = { navController.navigate(Routes.LIVE_SCREEN_VIEWER) },
                onOpenVideoQuality = { navController.navigate(Routes.VIDEO_QUALITY_SETTINGS) },
                onOpenNetworkSettings = { navController.navigate(Routes.NETWORK_SETTINGS) },
                onOpenNetworkInfo = { navController.navigate(Routes.NETWORK_INFO) },
                onStartNetworkService = onRequestStartNetworkService,
                onStopNetworkService = onRequestStopNetworkService,
                onStopScreenShare = onRequestStopScreenShare
            )
        }

        composable(Routes.SENDER_SETUP) {
            SenderSetupScreen(
                app = app,
                onBack = { navController.popBackStack() },
                onStartScreenShare = onRequestStartScreenShare,
                onStopScreenShare = onRequestStopScreenShare,
                onOpenVideoQuality = { navController.navigate(Routes.VIDEO_QUALITY_SETTINGS) },
                onOpenNetworkInfo = { navController.navigate(Routes.NETWORK_INFO) }
            )
        }

        composable(Routes.RECEIVER_SETUP) {
            ReceiverSetupScreen(
                app = app,
                onBack = { navController.popBackStack() },
                onOpenLiveViewer = { navController.navigate(Routes.LIVE_SCREEN_VIEWER) }
            )
        }

        composable(Routes.LIVE_SCREEN_VIEWER) {
            LiveScreenViewerScreen(
                app = app,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.VIDEO_QUALITY_SETTINGS) {
            VideoQualitySettingsScreen(
                app = app,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.NETWORK_SETTINGS) {
            NetworkSettingsScreen(
                app = app,
                onBack = { navController.popBackStack() },
                onStartNetworkService = onRequestStartNetworkService,
                onStopNetworkService = onRequestStopNetworkService
            )
        }

        composable(Routes.NETWORK_INFO) {
            NetworkInfoScreen(
                app = app,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.APP_SETTINGS) {
            AppSettingsScreen(
                app = app,
                onBack = { navController.popBackStack() },
                onOpenScreenShare = { navController.navigate(Routes.SCREEN_SHARE_ACCESS) },
                onOpenNetworkSettings = { navController.navigate(Routes.NETWORK_SETTINGS) },
                onOpenVideoQuality = { navController.navigate(Routes.VIDEO_QUALITY_SETTINGS) },
                onOpenNetworkInfo = { navController.navigate(Routes.NETWORK_INFO) },
                onOpenAbout = { navController.navigate(Routes.ABOUT_APP) }
            )
        }

        composable(Routes.ABOUT_APP) {
            AboutAppScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
