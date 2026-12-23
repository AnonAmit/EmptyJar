package com.anonamit.emptyjar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.anonamit.emptyjar.diagnostics.AppLog
import com.anonamit.emptyjar.feedback.AmbientMusic
import com.anonamit.emptyjar.diagnostics.CrashReports
import com.anonamit.emptyjar.notifications.ReminderScheduler
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.components.CrashOnLaunchDialog
import com.anonamit.emptyjar.ui.glass.GlassBottomNav
import com.anonamit.emptyjar.ui.glass.GlassMotion
import com.anonamit.emptyjar.ui.screens.AddNoteScreen
import com.anonamit.emptyjar.ui.screens.BreakJarScreen
import com.anonamit.emptyjar.ui.screens.DriveGuideScreen
import com.anonamit.emptyjar.ui.screens.JarHomeScreen
import com.anonamit.emptyjar.ui.screens.NoteDetailScreen
import com.anonamit.emptyjar.ui.screens.NotesScreen
import com.anonamit.emptyjar.ui.screens.SettingsScreen
import com.anonamit.emptyjar.ui.screens.WrappedScreen
import com.anonamit.emptyjar.ui.moment.Ambience
import com.anonamit.emptyjar.ui.moment.DayPeriod
import com.anonamit.emptyjar.ui.moment.JarThemeMode
import com.anonamit.emptyjar.ui.moment.LocalAmbience
import com.anonamit.emptyjar.ui.moment.WeatherMood
import com.anonamit.emptyjar.ui.moment.tintedBy
import com.anonamit.emptyjar.ui.theme.EJSpace
import com.anonamit.emptyjar.ui.theme.EmptyJarTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLog.log("App", "MainActivity.onCreate")
        enableEdgeToEdge()
        setContent {
            val viewModel: JarViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val jarTheme = JarThemeMode.fromName(settings?.uiTheme)

            // Living ambience (v4.0.4): Auto is the default for
            // everyone — the room changes by itself with the time
            // of day and the weather. The clock ticks every minute
            // while foregrounded and re-checks on every resume, so
            // dawn/dusk/night arrive on their own; palette changes
            // crossfade in EmptyJarTheme. A manual theme overrides
            // Auto until Auto is picked again in Settings.
            var now by remember {
                mutableStateOf(java.time.LocalDateTime.now())
            }
            LaunchedEffect(Unit) {
                while (true) {
                    delay(60_000)
                    now = java.time.LocalDateTime.now()
                }
            }
            val period = DayPeriod.forTime(now.toLocalTime())
            val autoTheme = settings?.themeMode != "MANUAL"
            val liveWeather = if (settings?.locationWeatherEnabled == true) {
                WeatherMood.fromName(settings?.weatherCachedMood)
            } else {
                null
            }
            val manualWeather = WeatherMood.fromName(settings?.weatherMood)
            val weather = liveWeather ?: manualWeather
                ?: if (autoTheme) {
                    WeatherMood.automaticDefault(now.toLocalDate(), period)
                } else {
                    null
                }
            val weatherSource = when {
                liveWeather != null -> "live"
                manualWeather != null -> "manual"
                else -> "automatic"
            }
            val ambience = Ambience(autoTheme, period, weather, weatherSource)
            val palette = if (autoTheme) {
                val base = period.palette
                if (weather != null) base.tintedBy(weather) else base
            } else {
                jarTheme.palette
            }

            // Background music: starts on app open when the master
            // sound toggle and the music toggle are on (both default
            // on), pauses when backgrounded, resumes on return. The
            // home speaker icon flips the master toggle, so it
            // controls music and jar effects together.
            val appContext = LocalContext.current
            val music = remember { AmbientMusic(appContext) }
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, music) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> music.foreground = true
                        Lifecycle.Event.ON_STOP -> music.foreground = false
                        Lifecycle.Event.ON_RESUME -> {
                            // Automatic on every return: fresh clock,
                            // and live weather if enabled + stale
                            // (throttled inside the ViewModel).
                            now = java.time.LocalDateTime.now()
                            viewModel.refreshWeather()
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                music.foreground =
                    lifecycleOwner.lifecycle.currentState
                        .isAtLeast(Lifecycle.State.STARTED)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    music.release()
                }
            }
            LaunchedEffect(
                settings?.soundEnabled,
                settings?.musicEnabled,
                settings?.weatherSoundEnabled,
                weather
            ) {
                // Home speaker = master: music + weather + effects.
                music.enabled = settings?.soundEnabled ?: true
                music.musicEnabled = settings?.musicEnabled ?: true
                music.weatherSoundEnabled =
                    settings?.weatherSoundEnabled ?: true
                music.weather = weather
            }

            EmptyJarTheme(
                jarTheme = jarTheme,
                palette = palette,
                reducedMotion = settings?.reducedMotion ?: false
            ) {
              CompositionLocalProvider(LocalAmbience provides ambience) {
                EmptyJarNav(viewModel)
                // If the previous launch crashed, offer the saved report
                // (view / copy / share) once, right on the phone.
                val context = LocalContext.current
                var crashReport by remember {
                    mutableStateOf(CrashReports.latestUnviewed(context))
                }
                crashReport?.let { report ->
                    CrashOnLaunchDialog(
                        report = report,
                        onDismiss = { crashReport = null }
                    )
                }
              }
            }
        }
    }
}

/**
 * Destinations that show the floating glass dock. Wrapped is a
 * full-screen story, so the dock stays hidden while it is open and
 * returns on exit; Break the jar is likewise dock-free.
 */
private val topLevelRoutes = setOf("home", "notes", "settings")

@Composable
private fun EmptyJarNav(viewModel: JarViewModel) {
    val navController = rememberNavController()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Shared with JarHomeScreen so the dock's centre action can pop
    // the jar lid before the editor opens.
    val lidSignal = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val reducedMotion = settings?.reducedMotion ?: false

    // Screen travel: a short slide + fade. The editor rises like a
    // sheet. Reduced motion collapses everything to a brief fade.
    val enterTransition: EnterTransition = if (reducedMotion) {
        fadeIn(GlassMotion.reducedFade())
    } else {
        fadeIn(GlassMotion.screenSpring()) +
            slideInHorizontally(GlassMotion.screenSpring()) { it / 12 }
    }
    val exitTransition: ExitTransition = if (reducedMotion) {
        fadeOut(GlassMotion.reducedFade())
    } else {
        fadeOut(GlassMotion.screenSpring()) +
            slideOutHorizontally(GlassMotion.screenSpring()) { -it / 12 }
    }
    val popEnterTransition: EnterTransition = if (reducedMotion) {
        fadeIn(GlassMotion.reducedFade())
    } else {
        fadeIn(GlassMotion.screenSpring()) +
            slideInHorizontally(GlassMotion.screenSpring()) { -it / 12 }
    }
    val popExitTransition: ExitTransition = if (reducedMotion) {
        fadeOut(GlassMotion.reducedFade())
    } else {
        fadeOut(GlassMotion.screenSpring()) +
            slideOutHorizontally(GlassMotion.screenSpring()) { it / 12 }
    }
    val riseEnterTransition: EnterTransition = if (reducedMotion) {
        fadeIn(GlassMotion.reducedFade())
    } else {
        fadeIn(GlassMotion.sheetSpring()) +
            slideInVertically(GlassMotion.sheetSpring()) { it / 5 }
    }
    val riseExitTransition: ExitTransition = if (reducedMotion) {
        fadeOut(GlassMotion.reducedFade())
    } else {
        fadeOut(GlassMotion.sheetSpring()) +
            slideOutVertically(GlassMotion.sheetSpring()) { it / 5 }
    }

    // Make sure the daily reminder is booked whenever the app opens.
    LaunchedEffect(settings?.reminderEnabled, settings?.reminderHour, settings?.reminderMinute) {
        val s = settings ?: return@LaunchedEffect
        if (s.reminderEnabled) {
            ReminderScheduler.schedule(context, s.reminderHour, s.reminderMinute)
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun addSlip() {
        if (currentRoute == "home") {
            scope.launch {
                lidSignal.emit(Unit)
                if (!reducedMotion) delay(180)
                navController.navigate("add")
            }
        } else {
            navController.navigate("add")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = "home",
            enterTransition = { enterTransition },
            exitTransition = { exitTransition },
            popEnterTransition = { popEnterTransition },
            popExitTransition = { popExitTransition }
        ) {
            composable("home") {
                JarHomeScreen(
                    viewModel = viewModel,
                    onAddNote = { navController.navigate("add") },
                    onOpenNotes = { navigateTopLevel("notes") },
                    onOpenBreak = { navController.navigate("break") },
                    onOpenWrapped = { navigateTopLevel("wrapped") },
                    onOpenSettings = { navigateTopLevel("settings") },
                    onOpenNote = { id -> navController.navigate("note/$id") },
                    externalLidSignal = lidSignal
                )
            }
            composable(
                "add",
                enterTransition = { riseEnterTransition },
                exitTransition = { exitTransition },
                popEnterTransition = { popEnterTransition },
                popExitTransition = { riseExitTransition }
            ) {
                AddNoteScreen(viewModel = viewModel, onDone = { navController.popBackStack() })
            }
            composable("notes") {
                NotesScreen(
                    viewModel = viewModel,
                    onOpenNote = { id -> navController.navigate("note/$id") }
                )
            }
            composable(
                "note/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                NoteDetailScreen(
                    viewModel = viewModel,
                    noteId = id,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("break") {
                BreakJarScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    // Plain push (as in v1) so Back returns to the reveal.
                    onOpenWrapped = { navController.navigate("wrapped") }
                )
            }
            composable("wrapped") {
                WrappedScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
            }
            composable("settings") {
                SettingsScreen(
                    viewModel = viewModel,
                    onTestBreak = { navController.navigate("break") },
                    onOpenDriveGuide = { navController.navigate("drive-guide") }
                )
            }
            // Full-screen guide: not a top-level route, so the dock
            // stays hidden while it is open.
            composable("drive-guide") {
                DriveGuideScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        // Compact floating glass dock, clear of the navigation bar.
        // Screens reserve EJSpace.navClearance at the bottom so
        // content is never obscured.
        AnimatedVisibility(
            visible = currentRoute in topLevelRoutes,
            enter = fadeIn(GlassMotion.sheetSpring()) +
                slideInVertically(GlassMotion.sheetSpring()) { it / 2 },
            exit = fadeOut(GlassMotion.sheetSpring()) +
                slideOutVertically(GlassMotion.sheetSpring()) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = EJSpace.md)
                .padding(bottom = EJSpace.sm)
        ) {
            GlassBottomNav(
                currentRoute = currentRoute,
                onJar = { navigateTopLevel("home") },
                onNotes = { navigateTopLevel("notes") },
                onAdd = { addSlip() },
                onWrapped = { navigateTopLevel("wrapped") },
                onSettings = { navigateTopLevel("settings") }
            )
        }
    }
}
