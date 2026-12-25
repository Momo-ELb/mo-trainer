package be.motrainer.app.ui.language

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import be.motrainer.app.R
import be.motrainer.app.settings.AppLanguage
import be.motrainer.app.settings.SettingsRepository
import be.motrainer.app.ui.ProvideAppLanguage
import be.motrainer.app.ui.components.IndependenceNotice
import be.motrainer.app.ui.components.PrimaryButton
import be.motrainer.app.ui.components.ScreenTitle
import be.motrainer.app.ui.theme.LocalExtraColors
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** La langue proposée au premier lancement : celle du téléphone si l'app la connaît, sinon le néerlandais. */
fun suggestedLanguage(deviceLocale: Locale): AppLanguage =
    AppLanguage.fromTag(deviceLocale.language) ?: AppLanguage.Default

@HiltViewModel
class LanguageViewModel @Inject constructor(
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _selected = MutableStateFlow(suggestedLanguage(Locale.getDefault()))
    val selected: StateFlow<AppLanguage> = _selected.asStateFlow()

    init {
        viewModelScope.launch {
            settings.language.first()?.let { _selected.value = it }
        }
    }

    fun select(language: AppLanguage) {
        _selected.value = language
    }

    fun confirm(onDone: () -> Unit) {
        viewModelScope.launch {
            settings.setLanguage(_selected.value)
            onDone()
        }
    }
}

@Composable
fun LanguageScreen(onDone: () -> Unit, viewModel: LanguageViewModel = hiltViewModel()) {
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    // L'écran passe tout de suite dans la langue touchée, avant même « Continuer ».
    ProvideAppLanguage(selected) {
        LanguageContent(
            selected = selected,
            onSelect = viewModel::select,
            onConfirm = { viewModel.confirm(onDone) },
        )
    }
}

@Composable
private fun LanguageContent(selected: AppLanguage, onSelect: (AppLanguage) -> Unit, onConfirm: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(
                    painter = painterResource(R.drawable.ic_mark),
                    contentDescription = null,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
                Column {
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        stringResource(R.string.app_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ScreenTitle(stringResource(R.string.language_title), style = MaterialTheme.typography.headlineLarge)
                Text(
                    stringResource(R.string.language_title_other),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (language in AppLanguage.entries) {
                    LanguageChoice(
                        language = language,
                        selected = language == selected,
                        onClick = { onSelect(language) },
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            text = stringResource(R.string.action_continue),
            onClick = onConfirm,
            modifier = Modifier.testTag("language-confirm"),
        )
        Spacer(Modifier.height(12.dp))
        IndependenceNotice(stringResource(R.string.notice_independent), Modifier.testTag("notice"))
    }
}

@Composable
private fun LanguageChoice(language: AppLanguage, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(shape)
            .background(if (selected) colors.primaryContainer else colors.surface)
            .border(
                width = if (selected) 2.dp else 1.5.dp,
                color = if (selected) colors.primary else LocalExtraColors.current.choiceBorder,
                shape = shape,
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .testTag("language-${language.tag}")
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                language.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) colors.onPrimaryContainer else colors.onSurface,
            )
            if (selected) {
                Text(
                    stringResource(R.string.language_selected),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onPrimaryContainer,
                )
            }
        }
        RadioMark(selected)
    }
}

@Composable
private fun RadioMark(selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(22.dp)
            .border(2.dp, if (selected) colors.primary else colors.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
            )
        }
    }
}
