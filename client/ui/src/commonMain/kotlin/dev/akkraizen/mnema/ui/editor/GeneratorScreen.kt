package dev.akkraizen.mnema.ui.editor

import dev.akkraizen.mnema.ui.components.BackButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import dev.akkraizen.mnema.ui.components.MessageEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.generator.CharacterClass
import dev.akkraizen.mnema.core.generator.PassphrasePolicy
import dev.akkraizen.mnema.presentation.editor.GeneratorIntent
import dev.akkraizen.mnema.presentation.editor.GeneratorMode
import dev.akkraizen.mnema.presentation.editor.GeneratorUiState
import dev.akkraizen.mnema.ui.input.wheelSteps
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import dev.akkraizen.mnema.ui.settings.choiceColors
import kotlin.math.roundToInt

@Composable
internal fun GeneratorScreen(state: GeneratorUiState, onIntent: (GeneratorIntent) -> Unit, onBack: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val copiedText = stringResource(Res.string.message_copied)
    MessageEffect(state.copied, copiedText.takeIf { state.copied }, snackbar) { onIntent(GeneratorIntent.DismissCopied) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.generator_title)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp).widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(Modifier.fillMaxWidth()) {
                SelectionContainer {
                    Text(state.password, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(16.dp))
                }
            }
            Text(stringResource(Res.string.generator_entropy, state.entropyBits), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onIntent(GeneratorIntent.Copy) }, elevation = null, modifier = Modifier.weight(1f)) { Text(stringResource(Res.string.copy)) }
                OutlinedButton(onClick = { onIntent(GeneratorIntent.Regenerate) }, modifier = Modifier.weight(1f)) { Text(stringResource(Res.string.regenerate)) }
            }
            ChoiceButtons(GeneratorMode.entries, state.mode, { stringResource(it.label) }) { onIntent(GeneratorIntent.SetMode(it)) }
            when (state.mode) {
                GeneratorMode.PASSWORD -> PasswordOptions(state, onIntent)
                GeneratorMode.PASSPHRASE -> PassphraseOptions(state, onIntent)
            }
        }
    }
}

@Composable
private fun PasswordOptions(state: GeneratorUiState, onIntent: (GeneratorIntent) -> Unit) {
    Text(stringResource(Res.string.generator_length, state.policy.length))
    val lengths = state.minimumLength..SLIDER_MAX
    Slider(
        value = state.policy.length.toFloat(),
        onValueChange = { onIntent(GeneratorIntent.SetLength(it.roundToInt())) },
        valueRange = lengths.first.toFloat()..lengths.last.toFloat(),
        modifier = Modifier.wheelSteps(
            canStep = { direction -> state.policy.length - direction in lengths },
            onSteps = { steps -> onIntent(GeneratorIntent.SetLength((state.policy.length - steps).coerceIn(lengths))) },
        ),
    )
    CharacterClass.entries.forEach { characterClass ->
        CheckRow(stringResource(characterClass.label), state.includes(characterClass)) { onIntent(GeneratorIntent.Toggle(characterClass)) }
    }
    CheckRow(stringResource(Res.string.generator_exclude_ambiguous), state.policy.excludeAmbiguous) {
        onIntent(GeneratorIntent.ExcludeAmbiguous(!state.policy.excludeAmbiguous))
    }
}

@Composable
private fun PassphraseOptions(state: GeneratorUiState, onIntent: (GeneratorIntent) -> Unit) {
    val policy = state.passphrasePolicy
    Text(stringResource(Res.string.generator_words, policy.wordCount))
    val counts = PassphrasePolicy.MIN_WORDS..WORDS_SLIDER_MAX
    Slider(
        value = policy.wordCount.toFloat(),
        onValueChange = { onIntent(GeneratorIntent.SetWordCount(it.roundToInt())) },
        valueRange = counts.first.toFloat()..counts.last.toFloat(),
        modifier = Modifier.wheelSteps(
            canStep = { direction -> policy.wordCount - direction in counts },
            onSteps = { steps -> onIntent(GeneratorIntent.SetWordCount((policy.wordCount - steps).coerceIn(counts))) },
        ),
    )
    Text(stringResource(Res.string.generator_separator))
    ChoiceButtons(GeneratorUiState.SEPARATORS, policy.separator, { stringResource(separatorLabel(it)) }) { onIntent(GeneratorIntent.SetSeparator(it)) }
    CheckRow(stringResource(Res.string.generator_capitalize), policy.capitalize) { onIntent(GeneratorIntent.Capitalize(!policy.capitalize)) }
    Text(stringResource(Res.string.generator_word_list_credit), style = MaterialTheme.typography.bodySmall)
}

private val GeneratorMode.label: StringResource
    get() = when (this) {
        GeneratorMode.PASSWORD -> Res.string.generator_mode_password
        GeneratorMode.PASSPHRASE -> Res.string.generator_mode_passphrase
    }

private fun separatorLabel(separator: String): StringResource = when (separator) {
    " " -> Res.string.separator_space
    "." -> Res.string.separator_dot
    "_" -> Res.string.separator_underscore
    else -> Res.string.separator_hyphen
}

@Composable
private fun <T> ChoiceButtons(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { index, option ->
            ToggleButton(
                checked = option == selected,
                onCheckedChange = { onSelect(option) },
                modifier = Modifier.weight(1f),
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = choiceColors(),
            ) {
                AnimatedVisibility(option == selected) {
                    Icon(vectorResource(Res.drawable.ic_check), contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
                }
                Text(label(option), maxLines = 1)
            }
        }
    }
}

@Composable
private fun CheckRow(text: String, checked: Boolean, onToggle: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Text(text)
    }
}

private val CharacterClass.label: StringResource
    get() = when (this) {
        CharacterClass.LOWERCASE -> Res.string.generator_lowercase
        CharacterClass.UPPERCASE -> Res.string.generator_uppercase
        CharacterClass.DIGITS -> Res.string.generator_digits
        CharacterClass.SYMBOLS -> Res.string.generator_symbols
    }

private const val SLIDER_MAX = 64
private const val WORDS_SLIDER_MAX = 12
