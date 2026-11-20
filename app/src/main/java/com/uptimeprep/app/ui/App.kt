package com.uptimeprep.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

private data class Tab(val screen: Screen, val label: String, val icon: ImageVector)

private val Tabs = listOf(
    Tab(Screen.Learn, "Learn", Icons.Filled.School),
    Tab(Screen.Stories, "Stories", Icons.Filled.AutoStories),
    Tab(Screen.Profile, "Profile", Icons.Filled.Person),
)

@Composable
fun StepwiseApp(vm: AppViewModel = viewModel(factory = AppViewModel.Factory)) {
    // Provides the background colour and onBackground content colour to screens drawn outside the Scaffold.
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { AppContent(vm) }
}

@Composable
private fun AppContent(vm: AppViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    if (!state.loaded) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    // Sessions and tests handle back themselves (they ask before quitting).
    BackHandler(enabled = state.backStack.size > 1 && state.screen != Screen.Session && state.screen != Screen.Exam && state.screen != Screen.ExamRating) { vm.back() }

    CompositionLocalProvider(LocalStrings provides stringsFor(vm.currentCourse().language)) { Screens(state, vm) }
}

@Composable
private fun Screens(state: UiState, vm: AppViewModel) {
    when (val screen = state.screen) {
        Screen.Session -> SessionScreen(state, vm)
        is Screen.SessionDone -> SummaryScreen(screen.summary, onContinue = { vm.back() })
        Screen.Exam -> ExamScreen(state, vm)
        Screen.ExamRating -> ExamRatingScreen(state, vm)
        is Screen.ExamDone -> ExamResultScreen(screen.summary, onContinue = { vm.back() })
        else -> {
            val isTab = Tabs.any { it.screen == screen }
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (isTab) {
                        NavigationBar {
                            Tabs.filter { it.screen != Screen.Stories || vm.currentCourse().storyBank }.forEach { tab ->
                                NavigationBarItem(
                                    selected = tab.screen == screen,
                                    onClick = { vm.selectTab(tab.screen) },
                                    icon = { Icon(tab.icon, null) },
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                    }
                },
            ) { padding ->
                Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                    AnimatedContent(screen, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "screen") { s ->
                        Column(Modifier.fillMaxSize()) {
                            when (s) {
                                Screen.Learn -> LearnScreen(state, vm)
                                Screen.Stories -> StoriesScreen(state, vm)
                                Screen.Profile -> ProfileScreen(state, vm)
                                is Screen.StoryEditor -> StoryEditorScreen(s.storyId, state, vm)
                                is Screen.Drill -> DrillScreen(s.question, state, vm)
                                Screen.Settings -> SettingsScreen(state, vm)
                                else -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}
