package de.quadled.nowbar.livesync.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

@Composable
fun AppNavHost(
    onOpenListenerSettings: () -> Unit,
    isListenerEnabled: () -> Boolean
) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                onOpenApps = { nav.navigate("apps") },
                onOpenCapsules = { nav.navigate("capsules") },
                onOpenListenerSettings = onOpenListenerSettings,
                isListenerEnabled = isListenerEnabled
            )
        }
        composable("apps") { AppListScreen(onBack = { nav.popBackStack() }) }
        composable("capsules") { CapsulesScreen(onBack = { nav.popBackStack() }) }
    }
}
