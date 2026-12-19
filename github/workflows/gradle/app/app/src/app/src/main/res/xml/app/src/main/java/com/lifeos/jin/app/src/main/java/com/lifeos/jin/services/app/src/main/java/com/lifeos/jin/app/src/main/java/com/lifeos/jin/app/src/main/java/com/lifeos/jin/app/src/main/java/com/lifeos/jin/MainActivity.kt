package com.lifeos.jin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val factory = LifeOsViewModelFactory((application as LifeOsApplication).container)

        setContent {
            val mainVm: MainViewModel = viewModel(factory = factory)
            val startup by mainVm.startupState.collectAsStateWithLifecycle()
            val darkTheme = (startup as? AppStartupState.Ready)?.darkThemeEnabled ?: true

            LifeOsTheme(darkTheme = darkTheme) {
                when (val s = startup) {
                    AppStartupState.Loading -> Box(Modifier.fillMaxSize().background(ObsidianBackground), Alignment.Center) {
                        CircularProgressIndicator(color = PurpleAccent)
                    }
                    is AppStartupState.Ready -> LifeOsRoot(s.onboardingCompleted, factory)
                }
            }
        }
    }
}

@Composable
private fun LifeOsRoot(onboardingCompleted: Boolean, factory: LifeOsViewModelFactory) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottom = currentRoute in Screen.bottomNavTabs.map { it.route }

    fun goTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true; restoreState = true
        }
    }

    Scaffold(
        containerColor = ObsidianBackground,
        bottomBar = {
            if (showBottom) {
                NavigationBar(containerColor = SlateCardSurface) {
                    Screen.bottomNavTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { goTab(tab.route) },
                            icon = { tab.icon?.let { Icon(it, tab.label) } },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White, selectedTextColor = PurpleAccent,
                                indicatorColor = PurpleAccent.copy(0.25f), unselectedIconColor = TextSecondary, unselectedTextColor = TextSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { pad ->
        NavHost(navController, if (onboardingCompleted) Screen.Home.route else Screen.Onboarding.route, Modifier.padding(pad)) {
            composable(Screen.Onboarding.route) {
                OnboardingScreen(viewModel(factory = factory)) {
                    navController.navigate(Screen.Home.route) { popUpTo(Screen.Onboarding.route) { inclusive = true } }
                }
            }
            composable(Screen.Home.route) {
                HomeScreen(
                    viewModel = viewModel(factory = factory),
                    onOpenRoutine = { goTab(Screen.Routine.route) },
                    onOpenStudy = { goTab(Screen.Study.route) },
                    onOpenFocus = { goTab(Screen.Focus.route) },
                    onOpenJin = { goTab(Screen.Jin.route) },
                    onOpenAnalytics = { navController.navigate(Screen.Analytics.route) },
                    onOpenSettings = { navController.navigate(Screen.Settings.route) }
                )
            }
            composable(Screen.Routine.route) { RoutineScreen(viewModel(factory = factory)) }
            composable(Screen.Study.route) { StudyScreen(viewModel(factory = factory)) }
            composable(Screen.Focus.route) { FocusScreen(viewModel(factory = factory)) }
            composable(Screen.Jin.route) { JinScreen(viewModel(factory = factory), ::goTab) }
            composable(Screen.Analytics.route) { AnalyticsScreen(viewModel(factory = factory)) { navController.popBackStack() } }
            composable(Screen.Settings.route) {
                SettingsScreen(viewModel(factory = factory), { navController.popBackStack() }) {
                    navController.navigate(Screen.Onboarding.route) { popUpTo(0) { inclusive = true } }
                }
            }
        }
    }
}
