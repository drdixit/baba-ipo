package dev.pages.babaipo

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.activity.viewModels
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.pages.babaipo.data.GmpHistory
import dev.pages.babaipo.ui.AlertsScreen
import dev.pages.babaipo.ui.BabaIpoTheme
import dev.pages.babaipo.ui.DetailScreen
import dev.pages.babaipo.ui.ListScreen
import java.time.LocalDateTime
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val model: AppViewModel by viewModels()

    /** The IPO whose notification was tapped. */
    private var openIpo by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openIpo = intent.getStringExtra(EXTRA_IPO)
        createReminderChannel()
        BackgroundCheck.schedule(this)
        enableEdgeToEdge()
        setContent {
            val chosen by model.dark.collectAsStateWithLifecycle()
            val dark = chosen ?: isSystemInDarkTheme()
            LaunchedEffect(dark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(bars, bars)
            }
            BabaIpoTheme(dark) { App(model, dark, openIpo) { openIpo = null } }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openIpo = intent.getStringExtra(EXTRA_IPO)
    }
}

@Composable
private fun App(model: AppViewModel, dark: Boolean, openIpo: String?, onIpoOpened: () -> Unit) {
    val context = LocalContext.current
    val nav = rememberNavController()
    val state by model.feed.collectAsStateWithLifecycle()
    val alerts by model.alerts.collectAsStateWithLifecycle()
    val update by model.update.collectAsStateWithLifecycle()

    var notificationsOn by remember { mutableStateOf(context.notificationsOn()) }
    val askNotifications = rememberLauncherForActivityResult(RequestPermission()) { notificationsOn = context.notificationsOn() }
    val openNotificationSettings = {
        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
    }

    // Asked once, when there is something to see. After that only "Remind me" asks.
    val loaded = state.feed != null
    LaunchedEffect(loaded) {
        val prefs = context.alertPrefs
        if (!loaded || Build.VERSION.SDK_INT < 33 || notificationsOn || prefs.getBoolean("asked", false)) return@LaunchedEffect
        prefs.edit { putBoolean("asked", true) }
        askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun startUpdate() {
        model.startUpdate()
        if (context.packageManager.canRequestPackageInstalls()) return
        // Android wants a one-time "allow installs" switch for apps from outside the Play Store.
        // Settings opens beside this app, not inside it. Inside, the app's icon would keep bringing Settings back.
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
    }

    // Keeps "Closes today" true when the app is reopened later or left open past midnight.
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                now = LocalDateTime.now()
                notificationsOn = context.notificationsOn()
                model.refreshIfStale(now)
                model.checkForUpdate(now)
                delay(60_000)
            }
        }
    }

    // Carries on when the download is ready, or when the person is back from Settings.
    LaunchedEffect(lifecycle, update) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { model.continueUpdate() }
    }

    LaunchedEffect(openIpo) {
        if (openIpo != null) {
            nav.navigate("ipo/${Uri.encode(openIpo)}") { popUpTo("list") }
            onIpoOpened()
        }
    }

    NavHost(
        nav,
        startDestination = "list",
        // New screens push in from the side; going back reverses it.
        enterTransition = { slideInHorizontally { it } },
        exitTransition = { slideOutHorizontally { -it / 4 } },
        popEnterTransition = { slideInHorizontally { -it / 4 } },
        popExitTransition = { slideOutHorizontally { it } },
    ) {
        composable("list") { entry ->
            // Ignores a second tap while the next screen is already sliding in.
            fun open(route: String) {
                if (entry.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) nav.navigate(route)
            }
            ListScreen(
                state = state,
                dark = dark,
                onDark = model::setDark,
                onRefresh = model::refresh,
                onOpen = { open("ipo/${Uri.encode(it)}") },
                onAlerts = { open("alerts") },
                now = now,
                update = update,
                onUpdate = ::startUpdate,
            )
        }
        composable("ipo/{id}") { entry ->
            val id = entry.arguments?.getString("id")
            // Loads again after a refresh. The old history stays on screen meanwhile.
            val history by produceState(emptyList<GmpHistory>(), id, state.feed) {
                if (id != null) model.gmpHistory(id)?.let { value = it }
            }
            DetailScreen(
                ipo = state.feed?.ipos?.find { it.id == id },
                loaded = state.feed != null,
                failed = state.failed,
                onRefresh = model::refresh,
                following = id in alerts.followed,
                onFollow = { on ->
                    id?.let { model.setFollowed(it, on) }
                    // Ask only when it makes sense: right after someone wants a reminder.
                    if (on && !notificationsOn && Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
                onBack = dropUnlessResumed { nav.popBackStack() },
                now = now,
                notificationsOn = notificationsOn,
                onNotifications = openNotificationSettings,
                history = history,
            )
        }
        composable("alerts") {
            AlertsScreen(
                ipos = state.feed?.ipos?.filter { it.id in alerts.followed },
                failed = state.failed,
                choices = alerts,
                onReminder = model::setReminder,
                onUnfollow = { model.setFollowed(it, false) },
                onBack = dropUnlessResumed { nav.popBackStack() },
                today = now.toLocalDate(),
                notificationsOn = notificationsOn || alerts.followed.isEmpty(),
                onNotifications = openNotificationSettings,
            )
        }
    }
}
