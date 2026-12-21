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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.anonamit.emptyjar.notifications.ReminderScheduler
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.glass.GlassBottomNav
import com.anonamit.emptyjar.ui.glass.GlassMotion
import com.anonamit.emptyjar.ui.screens.AddNoteScreen
import com.anonamit.emptyjar.ui.screens.BreakJarScreen
import com.anonamit.emptyjar.ui.screens.JarHomeScreen
import com.anonamit.emptyjar.ui.screens.NoteDetailScreen
import com.anonamit.emptyjar.ui.screens.NotesScreen
import com.anonamit.emptyjar.ui.screens.SettingsScreen
import com.anonamit.emptyjar.ui.screens.WrappedScreen
import com.anonamit.emptyjar.ui.theme.EmptyJarTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EmptyJarTheme {
                EmptyJarNav()
            }
        }
    }
}

// Screen travel: a springy slide + fade, like glass panes gliding past
// each other. The add-slip screen rises from the bottom instead.
private val enterTransition: EnterTransition =
    fadeIn(GlassMotion.screenSpring()) +
        slideInHorizontally(GlassMotion.screenSpring()) { it / 7 }
private val exitTransition: ExitTransition =
    fadeOut(GlassMotion.screenSpring()) +
        slideOutHorizontally(GlassMotion.screenSpring()) { -it / 7 }
private val popEnterTransition: EnterTransition =
    fadeIn(GlassMotion.screenSpring()) +
        slideInHorizontally(GlassMotion.screenSpring()) { -it / 7 }
private val popExitTransition: ExitTransition =
    fadeOut(GlassMotion.screenSpring()) +
        slideOutHorizontally(GlassMotion.screenSpring()) { it / 7 }
private val riseEnterTransition: EnterTransition =
    fadeIn(GlassMotion.sheetSpring()) +
        slideInVertically(GlassMotion.sheetSpring()) { it / 4 }
private val riseExitTransition: ExitTransition =
    fadeOut(GlassMotion.sheetSpring()) +
        slideOutVertically(GlassMotion.sheetSpring()) { it / 4 }

/** Destinations that show the floating bottom navigation pill. */
private val topLevelRoutes = setOf("home", "notes", "wrapped", "settings")

@Composable
private fun EmptyJarNav() {
    val viewModel: JarViewModel = viewModel()
    val navController = rememberNavController()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    // Shared with JarHomeScreen so the nav pill's centre action can pop
    // the jar lid before the editor opens.
    val lidSignal = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val reducedMotion = settings?.reducedMotion ?: false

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
                    onBack = { navController.popBackStack() },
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
                    onBack = { navController.popBackStack() },
                    onTestBreak = { navController.navigate("break") }
                )
            }
        }

        AnimatedVisibility(
            visible = currentRoute in topLevelRoutes,
            enter = fadeIn(GlassMotion.sheetSpring()) +
                slideInVertically(GlassMotion.sheetSpring()) { it / 2 },
            exit = fadeOut(GlassMotion.sheetSpring()) +
                slideOutVertically(GlassMotion.sheetSpring()) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp, top = 18.dp)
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
