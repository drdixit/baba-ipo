package com.babaipo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.babaipo.app.ui.AlertsScreen
import com.babaipo.app.ui.BabaIpoTheme
import com.babaipo.app.ui.DetailScreen
import com.babaipo.app.ui.ListScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { BabaIpoTheme { App() } }
    }
}

@Composable
private fun App(model: AppViewModel = viewModel()) {
    val nav = rememberNavController()
    val state by model.feed.collectAsStateWithLifecycle()
    val alerts by model.alerts.collectAsStateWithLifecycle()

    NavHost(nav, startDestination = "list") {
        composable("list") {
            ListScreen(
                state = state,
                onRefresh = model::refresh,
                onOpen = { nav.navigate("ipo/$it") { launchSingleTop = true } },
                onAlerts = { nav.navigate("alerts") { launchSingleTop = true } },
            )
        }
        composable("ipo/{id}") { entry ->
            val id = entry.arguments?.getString("id")
            DetailScreen(
                ipo = state.feed?.ipos?.find { it.id == id },
                loading = state.loading,
                following = id in alerts.followed,
                onFollow = { on -> id?.let { model.setFollowed(it, on) } },
                onBack = dropUnlessResumed { nav.popBackStack() },
            )
        }
        composable("alerts") {
            AlertsScreen(
                ipos = state.feed?.ipos.orEmpty().filter { it.id in alerts.followed },
                choices = alerts,
                onReminder = model::setReminder,
                onUnfollow = { model.setFollowed(it, false) },
                onBack = dropUnlessResumed { nav.popBackStack() },
            )
        }
    }
}
