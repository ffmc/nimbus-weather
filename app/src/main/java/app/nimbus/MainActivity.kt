package app.nimbus

import app.nimbus.ui.icons.LocalIconSet
import android.Manifest
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nimbus.data.DarkStyle
import app.nimbus.data.ThemeMode
import app.nimbus.domain.UnitFormatter
import app.nimbus.ui.components.Formats
import app.nimbus.ui.components.LocalFormats
import app.nimbus.ui.home.HomeScreen
import app.nimbus.ui.home.HomeViewModel
import app.nimbus.ui.locations.LocationsScreen
import app.nimbus.ui.locations.LocationsViewModel
import app.nimbus.ui.settings.SettingsScreen
import app.nimbus.ui.theme.LocalTempPalette
import app.nimbus.ui.theme.NimbusTheme
import app.nimbus.widget.WidgetScheduler
import app.nimbus.widget.WidgetUpdater
import kotlinx.coroutines.launch

private enum class Screen { Home, Locations, Settings }

class MainActivity : ComponentActivity() {
    private val home: HomeViewModel by viewModels()
    private val locations: LocationsViewModel by viewModels()
    private var canNotify by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        home.onPermission(graph.location.hasPermission())

        setContent {
            val settings by home.settings.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val dark = when (settings.theme) {
                ThemeMode.System -> systemDark
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            val context = LocalContext.current
            val formats = remember(settings.units) {
                Formats(UnitFormatter(settings.units), DateFormat.is24HourFormat(context))
            }

            NimbusTheme(dark, grey = settings.darkStyle == DarkStyle.Grey) {
                CompositionLocalProvider(LocalFormats provides formats, LocalTempPalette provides settings.tempPalette, LocalIconSet provides settings.iconSet) {
                    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
                    val saved by home.saved.collectAsStateWithLifecycle()
                    val pager = rememberPagerState { 1 + saved.size }
                    val scope = rememberCoroutineScope()

                    val locationPermission = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestMultiplePermissions(),
                    ) { result ->
                        home.onPermission(result.values.any { it })
                    }
                    val notificationPermission = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission(),
                    ) { granted ->
                        canNotify = granted
                        scope.launch { graph.settings.setAlertNotifications(granted) }
                    }

                    // Ask for location once on a fresh launch; afterwards the home page offers a button.
                    val firstLaunch = savedInstanceState == null
                    LaunchedEffect(Unit) {
                        if (firstLaunch && !graph.location.hasPermission()) {
                            locationPermission.launch(
                                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),
                            )
                        }
                    }

                    BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

                    AnimatedContent(
                        targetState = screen,
                        transitionSpec = {
                            if (targetState != Screen.Home) {
                                (slideInHorizontally(tween(280)) { it / 3 } + fadeIn(tween(220))) togetherWith fadeOut(tween(180))
                            } else {
                                fadeIn(tween(220)) togetherWith (slideOutHorizontally(tween(280)) { it / 3 } + fadeOut(tween(200)))
                            }
                        },
                        label = "screen",
                    ) { target ->
                        when (target) {
                            Screen.Home -> HomeScreen(
                                vm = home,
                                pagerState = pager,
                                onOpenLocations = { screen = Screen.Locations },
                                onOpenSettings = { screen = Screen.Settings },
                                cardOrder = settings.cardOrder,
                                tenDays = settings.tenDays,
                                weatherBackground = settings.weatherBackground,
                                onTenDays = { scope.launch { graph.settings.setTenDays(it) } },
                                onCardOrder = { scope.launch { graph.settings.setCardOrder(it) } },
                                hiddenCards = settings.hiddenCards,
                                dismissedAlerts = settings.dismissedAlerts,
                                onDismissAlerts = { scope.launch { graph.settings.dismissAlerts(it) } },
                                onRestoreAlerts = { scope.launch { graph.settings.restoreAlerts(it) } },
                                onRequestPermission = {
                                    locationPermission.launch(
                                        arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),
                                    )
                                },
                            )
                            Screen.Locations -> LocationsScreen(
                                vm = locations,
                                onBack = { screen = Screen.Home },
                                onOpenPage = { page ->
                                    screen = Screen.Home
                                    scope.launch {
                                        // A newly added city may not be in the pager yet; wait a frame for it.
                                        kotlinx.coroutines.delay(60)
                                        pager.scrollToPage(page.coerceIn(0, maxOf(0, pager.pageCount - 1)))
                                    }
                                },
                            )
                            Screen.Settings -> SettingsScreen(
                                // The switch reads off while Android is not letting notifications through.
                                settings = settings.copy(alertNotifications = settings.alertNotifications && canNotify),
                                onBack = { screen = Screen.Home },
                                onUnits = { units ->
                                    scope.launch {
                                        graph.settings.setUnits(units)
                                        WidgetUpdater.updateAll(context)
                                    }
                                },
                                onTheme = { scope.launch { graph.settings.setTheme(it) } },
                                onWeatherBackground = { scope.launch { graph.settings.setWeatherBackground(it) } },
                                onWidgetWeatherBackground = {
                                    scope.launch {
                                        graph.settings.setWidgetWeatherBackground(it)
                                        WidgetUpdater.updateAll(context)
                                    }
                                },
                                onDarkStyle = {
                                    scope.launch {
                                        graph.settings.setDarkStyle(it)
                                        WidgetUpdater.updateAll(context)
                                    }
                                },
                                savedPlaces = saved,
                                onWidgetPlace = {
                                    scope.launch {
                                        graph.settings.setWidgetPlace(it)
                                        WidgetUpdater.updateAll(context)
                                    }
                                },
                                onGlanceChart = {
                                    scope.launch {
                                        graph.settings.setGlanceChart(it)
                                        WidgetUpdater.updateAll(context)
                                    }
                                },
                                onHiddenSignals = {
                                    scope.launch {
                                        graph.settings.setHiddenSignals(it)
                                        WidgetUpdater.updateAll(context)
                                    }
                                },
                                onTempPalette = { palette ->
                                    scope.launch {
                                        graph.settings.setTempPalette(palette)
                                        WidgetUpdater.updateAll(context)
                                    }
                                },
                                onIconSet = { set ->
                                    scope.launch {
                                        graph.settings.setIconSet(set)
                                        WidgetUpdater.updateAll(context)
                                    }
                                },
                                onForecastModel = { model ->
                                    scope.launch {
                                        graph.settings.setForecastModel(model)
                                        WidgetUpdater.updateAll(context)
                                    }
                                },
                                onCardOrder = { scope.launch { graph.settings.setCardOrder(it) } },
                                onCardHidden = { card, hidden -> scope.launch { graph.settings.setCardHidden(card, hidden) } },
                                onRefresh = { minutes ->
                                    scope.launch {
                                        graph.settings.setRefreshMinutes(minutes)
                                        WidgetScheduler.schedule(context, minutes, replace = true)
                                    }
                                },
                                onAlerts = { on ->
                                    if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifications.canNotify(context)) {
                                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        scope.launch { graph.settings.setAlertNotifications(on) }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Pick up a permission granted from system settings while we were away.
        home.onPermission(graph.location.hasPermission())
        canNotify = Notifications.canNotify(this)
    }
}
