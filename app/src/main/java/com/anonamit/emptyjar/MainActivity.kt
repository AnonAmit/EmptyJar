package com.anonamit.emptyjar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.anonamit.emptyjar.notifications.ReminderScheduler
import com.anonamit.emptyjar.ui.JarViewModel
import com.anonamit.emptyjar.ui.screens.AddNoteScreen
import com.anonamit.emptyjar.ui.screens.BreakJarScreen
import com.anonamit.emptyjar.ui.screens.JarHomeScreen
import com.anonamit.emptyjar.ui.screens.NoteDetailScreen
import com.anonamit.emptyjar.ui.screens.NotesScreen
import com.anonamit.emptyjar.ui.screens.SettingsScreen
import com.anonamit.emptyjar.ui.screens.WrappedScreen
import com.anonamit.emptyjar.ui.theme.EmptyJarTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EmptyJarTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    EmptyJarNav()
                }
            }
        }
    }
}

@Composable
private fun EmptyJarNav() {
    val viewModel: JarViewModel = viewModel()
    val navController = rememberNavController()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current

    // Make sure the daily reminder is booked whenever the app opens.
    LaunchedEffect(settings?.reminderEnabled, settings?.reminderHour, settings?.reminderMinute) {
        val s = settings ?: return@LaunchedEffect
        if (s.reminderEnabled) {
            ReminderScheduler.schedule(context, s.reminderHour, s.reminderMinute)
        }
    }

    NavHost(navController = navController, startDestination = "home") {
        composable("home") {
            JarHomeScreen(
                viewModel = viewModel,
                onAddNote = { navController.navigate("add") },
                onOpenNotes = { navController.navigate("notes") },
                onOpenBreak = { navController.navigate("break") },
                onOpenWrapped = { navController.navigate("wrapped") },
                onOpenSettings = { navController.navigate("settings") }
            )
        }
        composable("add") {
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
}
