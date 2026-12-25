package be.motrainer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import be.motrainer.app.settings.AppLanguage
import be.motrainer.app.settings.SettingsRepository
import be.motrainer.app.ui.language.LanguageScreen
import be.motrainer.app.ui.lesson.LessonScreen
import be.motrainer.app.ui.main.MainScreen
import be.motrainer.app.ui.quiz.QuizScreen
import be.motrainer.app.ui.result.ResultScreen
import be.motrainer.app.ui.theme.MoTrainerTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface RootState {
    /** Le réglage de langue n'est pas encore lu. */
    data object Loading : RootState

    /** [language] vaut `null` au premier lancement : la personne doit choisir sa langue. */
    data class Ready(val language: AppLanguage?) : RootState
}

@HiltViewModel
class RootViewModel @Inject constructor(settings: SettingsRepository) : ViewModel() {
    val state: StateFlow<RootState> = settings.language
        .map<AppLanguage?, RootState> { RootState.Ready(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, RootState.Loading)
}

object Routes {
    const val THEME_ID = "themeId"
    const val LANGUAGE = "language"
    const val MAIN = "main"
    const val LESSON = "lesson/{$THEME_ID}"
    const val QUIZ = "quiz/{$THEME_ID}"
    const val RESULT = "result/{$THEME_ID}"

    fun lesson(themeId: String) = "lesson/$themeId"
    fun quiz(themeId: String) = "quiz/$themeId"
    fun result(themeId: String) = "result/$themeId"
}

@Composable
fun MoTrainerRoot(viewModel: RootViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    MoTrainerTheme {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            when (val current = state) {
                RootState.Loading -> Unit
                is RootState.Ready -> ProvideAppLanguage(current.language) {
                    AppNavHost(navController, languageChosen = current.language != null)
                }
            }
        }
    }
}

@Composable
private fun AppNavHost(navController: NavHostController, languageChosen: Boolean) {
    // Fixé au premier affichage : choisir la langue ne doit pas reconstruire la navigation.
    val start = rememberSaveable { if (languageChosen) Routes.MAIN else Routes.LANGUAGE }
    NavHost(navController = navController, startDestination = start) {
        composable(Routes.LANGUAGE) {
            LanguageScreen(
                onDone = {
                    if (navController.previousBackStackEntry != null) {
                        navController.popBackStack()
                    } else {
                        navController.navigate(Routes.MAIN) {
                            popUpTo(Routes.LANGUAGE) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
            )
        }
        composable(Routes.MAIN) {
            MainScreen(
                onOpenTheme = { navController.navigate(Routes.lesson(it)) { launchSingleTop = true } },
                onResumeQuiz = { navController.navigate(Routes.quiz(it)) { launchSingleTop = true } },
                onChangeLanguage = { navController.navigate(Routes.LANGUAGE) { launchSingleTop = true } },
            )
        }
        composable(Routes.LESSON) {
            LessonScreen(
                onBack = { navController.popBackStack() },
                onQuiz = { navController.navigate(Routes.quiz(it)) { launchSingleTop = true } },
                onResult = { navController.navigate(Routes.result(it)) { launchSingleTop = true } },
            )
        }
        composable(Routes.QUIZ) {
            QuizScreen(
                onClose = { navController.popBackStack() },
                onFinished = {
                    navController.navigate(Routes.result(it)) {
                        popUpTo(Routes.QUIZ) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(Routes.RESULT) {
            ResultScreen(
                onContinue = { navController.popBackStack(Routes.MAIN, inclusive = false) },
                onRetry = {
                    navController.navigate(Routes.quiz(it)) {
                        popUpTo(Routes.RESULT) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
    }
}
