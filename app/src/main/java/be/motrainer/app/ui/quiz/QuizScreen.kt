package be.motrainer.app.ui.quiz

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import be.motrainer.app.AppConfig
import be.motrainer.app.R
import be.motrainer.app.settings.AppLanguage
import be.motrainer.app.ui.components.Badge
import be.motrainer.app.ui.components.ErrorBox
import be.motrainer.app.ui.components.IconAction
import be.motrainer.app.ui.components.LoadingBox
import be.motrainer.app.ui.components.PrimaryButton
import be.motrainer.app.ui.components.ProgressBar
import be.motrainer.app.ui.components.QuietButton
import be.motrainer.app.ui.components.ScreenTitle
import be.motrainer.app.ui.components.SourceLinks
import be.motrainer.app.ui.theme.LocalExtraColors

/** Une question, puis sa correction, jusqu'à la fin du thème. */
@Composable
fun QuizScreen(
    onClose: () -> Unit,
    onFinished: (String) -> Unit,
    viewModel: QuizViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val finishedTheme = (state as? QuizUiState.Finished)?.themeId
    LaunchedEffect(finishedTheme) {
        if (finishedTheme != null) onFinished(finishedTheme)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        when (val current = state) {
            QuizUiState.Loading, is QuizUiState.Finished -> LoadingBox()
            QuizUiState.Error -> ErrorBox()
            is QuizUiState.Question -> QuestionContent(
                state = current,
                onClose = onClose,
                onSelect = viewModel::select,
                onLanguage = viewModel::showIn,
                onValidate = viewModel::validate,
                onNext = viewModel::next,
            )
        }
    }
}

@Composable
private fun ColumnScope.QuestionContent(
    state: QuizUiState.Question,
    onClose: () -> Unit,
    onSelect: (String) -> Unit,
    onLanguage: (AppLanguage) -> Unit,
    onValidate: () -> Unit,
    onNext: () -> Unit,
) {
    val correction = state.correction
    val positionDescription = stringResource(R.string.quiz_position_description, state.position, state.total)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconAction(R.drawable.ic_close, stringResource(R.string.quiz_close), onClose, Modifier.testTag("quiz-close"))
        ProgressBar(
            fraction = state.position.toFloat() / state.total,
            description = positionDescription,
            modifier = Modifier.weight(1f),
        )
        Text(
            stringResource(R.string.quiz_position, state.position, state.total),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("quiz-position"),
        )
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            state.themeTitle,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (state.languages.size > 1) {
            LanguageToggle(state.languages, state.shownLanguage, onLanguage)
        }
    }

    val scroll = rememberScrollState()
    LaunchedEffect(state.questionId, correction != null) { scroll.scrollTo(0) }
    Column(
        Modifier
            .weight(1f)
            .verticalScroll(scroll)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (correction != null) {
            CorrectionBanner(correction)
        }
        ScreenTitle(state.prompt, Modifier.testTag("question-prompt"), style = MaterialTheme.typography.headlineSmall)
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (option in state.options) {
                // Une carte par question et par réponse : l'effet de toucher ne déborde pas sur la question suivante.
                key(state.questionId, option.id) {
                    OptionCard(
                        option = option,
                        selected = option.id == state.selectedId,
                        correction = correction,
                        onClick = { onSelect(option.id) },
                    )
                }
            }
        }
        if (correction != null) {
            Explanation(state.questionId, correction)
        }
    }
    Spacer(Modifier.height(12.dp))
    if (correction == null) {
        PrimaryButton(
            text = stringResource(R.string.quiz_validate),
            onClick = onValidate,
            enabled = state.selectedId != null,
            modifier = Modifier.testTag("quiz-validate"),
        )
    } else {
        PrimaryButton(
            text = stringResource(if (correction.remaining > 0) R.string.quiz_next else R.string.action_see_result),
            onClick = onNext,
            modifier = Modifier.testTag("quiz-next"),
        )
    }
}

/** Passe de la langue de l'app au néerlandais et retour, sans changer de question. */
@Composable
private fun LanguageToggle(languages: List<AppLanguage>, shown: AppLanguage, onLanguage: (AppLanguage) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.quiz_language_toggle)
    Row(
        Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surfaceVariant)
            .padding(4.dp)
            .selectableGroup()
            .semantics { contentDescription = description },
    ) {
        for (language in languages) {
            val selected = language == shown
            Box(
                Modifier
                    .heightIn(min = 40.dp)
                    .widthIn(min = 64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selected) colors.primary else colors.surfaceVariant)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onLanguage(language) })
                    .testTag("question-language-${language.tag}")
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    language.tag.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CorrectionBanner(correction: CorrectionUi) {
    val colors = MaterialTheme.colorScheme
    val background = if (correction.correct) colors.primaryContainer else colors.errorContainer
    val ink = if (correction.correct) colors.onPrimaryContainer else colors.onErrorContainer
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .testTag(if (correction.correct) "banner-right" else "banner-wrong")
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (correction.correct) {
            Badge(R.drawable.ic_check, background = colors.primary, tint = colors.onPrimary, size = 32.dp)
        } else {
            Badge(R.drawable.ic_close, background = colors.error, tint = colors.onError, size = 32.dp)
        }
        Column {
            Text(
                stringResource(if (correction.correct) R.string.correction_right else R.string.correction_wrong),
                style = MaterialTheme.typography.titleMedium,
                color = ink,
            )
            Text(
                text = when {
                    !correction.correct -> stringResource(R.string.correction_answer_is, correction.answerLetter)
                    correction.remaining > 0 -> pluralStringResource(
                        R.plurals.correction_remaining,
                        correction.remaining,
                        correction.remaining,
                    )
                    else -> stringResource(R.string.correction_last)
                },
                style = MaterialTheme.typography.bodySmall,
                color = ink,
            )
        }
    }
}

@Composable
private fun OptionCard(option: OptionUi, selected: Boolean, correction: CorrectionUi?, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val isAnswer = correction != null && option.id == correction.answerId
    val isWrongChoice = correction != null && selected && !isAnswer
    val highlighted = if (correction == null) selected else isAnswer
    val background = when {
        isWrongChoice -> colors.errorContainer
        highlighted -> colors.primaryContainer
        else -> colors.surface
    }
    val borderColor = when {
        isWrongChoice -> colors.error
        highlighted -> colors.primary
        else -> LocalExtraColors.current.choiceBorder
    }
    val ink = when {
        isWrongChoice -> colors.onErrorContainer
        highlighted -> colors.onPrimaryContainer
        else -> colors.onSurface
    }
    val accent = if (isWrongChoice) colors.error else colors.primary
    val onAccent = if (isWrongChoice) colors.onError else colors.onPrimary
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(background)
            .border(if (highlighted || isWrongChoice) 2.dp else 1.5.dp, borderColor, shape)
            .selectable(
                selected = selected,
                enabled = correction == null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .testTag("option-${option.id}")
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (highlighted || isWrongChoice) accent else background)
                .border(1.5.dp, if (highlighted || isWrongChoice) accent else colors.outline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                option.letter,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlighted || isWrongChoice) onAccent else colors.onSurface,
                textAlign = TextAlign.Center,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                option.text,
                style = if (highlighted || isWrongChoice) {
                    MaterialTheme.typography.labelLarge
                } else {
                    MaterialTheme.typography.bodyLarge
                },
                color = ink,
            )
            if (isWrongChoice) {
                Text(stringResource(R.string.correction_your_answer), style = MaterialTheme.typography.labelSmall, color = ink)
            } else if (isAnswer) {
                Text(stringResource(R.string.correction_right), style = MaterialTheme.typography.labelSmall, color = ink)
            }
        }
    }
}

@Composable
private fun Explanation(questionId: String, correction: CorrectionUi) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.outlineVariant, shape)
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            stringResource(R.string.correction_why),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
        )
        Text(
            correction.explanation,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
            modifier = Modifier.testTag("explanation"),
        )
        SourceLinks(correction.sources)
        if (AppConfig.SUPPORT_EMAIL.isNotEmpty()) {
            ReportErrorButton(questionId)
        }
    }
}

@Composable
private fun ReportErrorButton(questionId: String) {
    val context = LocalContext.current
    val subject = stringResource(R.string.report_error_subject, questionId)
    QuietButton(
        text = stringResource(R.string.report_error),
        onClick = {
            val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                .putExtra(Intent.EXTRA_EMAIL, arrayOf(AppConfig.SUPPORT_EMAIL))
                .putExtra(Intent.EXTRA_SUBJECT, subject)
            // Pas d'app de courriel sur le téléphone : le bouton ne fait rien.
            runCatching { context.startActivity(mail) }
        },
    )
}
