package dev.akkraizen.mnema.ui.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.presentation.editor.CardBrand
import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.model.PasswordRotation
import dev.akkraizen.mnema.presentation.editor.AliasError
import dev.akkraizen.mnema.presentation.editor.CardExpiry
import dev.akkraizen.mnema.presentation.editor.EditorField
import dev.akkraizen.mnema.presentation.editor.EditorIntent
import dev.akkraizen.mnema.presentation.editor.EditorSuggestion
import dev.akkraizen.mnema.presentation.editor.EditorUiState
import dev.akkraizen.mnema.presentation.editor.PasswordFeedback
import dev.akkraizen.mnema.presentation.editor.PasswordStrengthLevel
import dev.akkraizen.mnema.ui.components.SecretTextField
import dev.akkraizen.mnema.ui.components.label
import dev.akkraizen.mnema.ui.components.message
import dev.akkraizen.mnema.ui.input.wheelHorizontalScroll
import dev.akkraizen.mnema.ui.resources.*
import dev.akkraizen.mnema.ui.rotation.documentKindLabel
import dev.akkraizen.mnema.ui.rotation.numberKindLabel
import dev.akkraizen.mnema.ui.settings.choiceColors
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

private val AliasError.message: StringResource
    get() = when (this) {
        AliasError.INVALID_KEY -> Res.string.alias_error_key
        AliasError.REFUSED -> Res.string.alias_error_refused
        AliasError.UNAVAILABLE -> Res.string.alias_error_unavailable
    }

private val cardNumberTransformation = SeparatorTransformation(CardBrand::format)
private val cardExpiryTransformation = SeparatorTransformation(CardExpiry::format)

@Composable
internal fun EditorFieldInput(field: EditorField, state: EditorUiState, onIntent: (EditorIntent) -> Unit, focusRequester: FocusRequester?) {
    val plainLabel = stringResource(field.label)
    val label = if (field.required) stringResource(Res.string.required_field, plainLabel) else plainLabel
    val error = state.errors[field]?.let { stringResource(it.message) }
    val value = state.valueOf(field)
    val onChange = { text: String -> onIntent(EditorIntent.Change(field, text)) }
    val focusModifier = Modifier
        .fillMaxWidth()
        .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
        .onFocusChanged { if (it.isFocused) onIntent(EditorIntent.Focus(field)) }
    when {
        field == EditorField.STATUS -> StatusInput(plainLabel, value, onChange)
        field.choices.isNotEmpty() -> ChoiceInput(field, plainLabel, value, onChange)
        field.toggle -> Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = value == EditorField.TOGGLED, onCheckedChange = { checked -> onChange(if (checked) EditorField.TOGGLED else "") })
            Text(plainLabel)
        }
        field.secret && !field.multiline -> Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecretTextField(
                    value = value,
                    onValueChange = onChange,
                    label = label,
                    modifier = focusModifier.weight(1f),
                    error = error,
                    hint = secretHint(field, state),
                    keyboardType = if (field == EditorField.CARD_NUMBER || field == EditorField.SECURITY_CODE) KeyboardType.NumberPassword else KeyboardType.Password,
                    visibleTransformation = if (field == EditorField.CARD_NUMBER) cardNumberTransformation else VisualTransformation.None,
                )
                if (field == EditorField.PASSWORD) {
                    TextButton(onClick = { onIntent(EditorIntent.GeneratePassword) }) { Text(stringResource(Res.string.generate)) }
                }
            }
            if (field == EditorField.PASSWORD) state.password?.let { PasswordMeter(it) }
        }
        field == EditorField.EXPIRES_ON || field == EditorField.ISSUED_ON || field == EditorField.LAST_USED ->
            DateInput(field, label, value, error, onChange, onIntent, focusModifier, fullDateOnly = state.type == ItemType.DOCUMENT || field == EditorField.LAST_USED)
        else -> Column {
            OutlinedTextField(
                value = value,
                onValueChange = onChange,
                label = { Text(label) },
                isError = error != null,
                supportingText = (error ?: plainHint(field))?.let { { Text(it) } },
                singleLine = !field.multiline,
                minLines = if (field.multiline) 3 else 1,
                placeholder = if (field == EditorField.CARD_EXPIRY) ({ Text(stringResource(Res.string.card_expiry_placeholder)) }) else null,
                visualTransformation = if (field == EditorField.CARD_EXPIRY) cardExpiryTransformation else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardFor(field), imeAction = if (field.multiline) ImeAction.Default else ImeAction.Next),
                modifier = focusModifier,
            )
            if (field == EditorField.RENEWAL_DAYS) RenewalPresets(EditorField.RENEWAL_PRESETS, value, onChange)
            if (field == EditorField.ROTATION_DAYS) RenewalPresets(PasswordRotation.PRESETS, value, onChange)
            if (field == EditorField.USERNAME && state.type == ItemType.LOGIN && state.aliasAvailable) {
                TextButton(onClick = { onIntent(EditorIntent.GenerateAlias) }, enabled = !state.aliasBusy) { Text(stringResource(Res.string.alias_generate)) }
                state.aliasError?.let { Text(stringResource(it.message), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
    if (state.focused == field && state.suggestions.isNotEmpty()) Suggestions(state.suggestions) { onIntent(EditorIntent.PickSuggestion(field, it)) }
}

@Composable
private fun ChoiceInput(field: EditorField, label: String, value: String, onChange: (String) -> Unit) {
    Text(label, style = MaterialTheme.typography.labelLarge)
    Row(Modifier.wheelHorizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        field.choices.forEach { choice ->
            FilterChip(
                selected = value == choice || (value.isEmpty() && choice == field.choices.first()),
                onClick = { onChange(choice) },
                label = { Text(stringResource(choiceLabel(field, choice))) },
            )
        }
    }
}

private fun choiceLabel(field: EditorField, choice: String): StringResource =
    if (field == EditorField.DOCUMENT_KIND) documentKindLabel(choice) else numberKindLabel(choice)

@Composable
private fun StatusInput(label: String, value: String, onChange: (String) -> Unit) {
    val selected = ItemStatus.entries.firstOrNull { it.name == value } ?: ItemStatus.ACTIVE
    val statuses = ItemStatus.entries
    Text(label, style = MaterialTheme.typography.labelLarge)
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        statuses.forEachIndexed { index, status ->
            ToggleButton(
                checked = status == selected,
                onCheckedChange = { onChange(status.name) },
                modifier = Modifier.weight(1f),
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    statuses.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = choiceColors(),
            ) {
                AnimatedVisibility(status == selected) {
                    Icon(vectorResource(Res.drawable.ic_check), contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
                }
                Text(stringResource(status.label))
            }
        }
    }
}

@Composable
private fun Suggestions(suggestions: List<EditorSuggestion>, onPick: (EditorSuggestion) -> Unit) {
    Row(Modifier.wheelHorizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        suggestions.forEach { suggestion ->
            SuggestionChip(onClick = { onPick(suggestion) }, label = { SuggestionLabel(suggestion) })
        }
    }
}

@Composable
private fun SuggestionLabel(suggestion: EditorSuggestion) {
    when (suggestion) {
        is EditorSuggestion.Text -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(suggestion.value)
            if (suggestion.detail.isNotEmpty()) {
                Text(suggestion.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        is EditorSuggestion.MailboxPassword -> Text(stringResource(Res.string.suggestion_mailbox_password, suggestion.address))
    }
}

@Composable
private fun DateInput(
    field: EditorField,
    label: String,
    value: String,
    error: String?,
    onChange: (String) -> Unit,
    onIntent: (EditorIntent) -> Unit,
    modifier: Modifier,
    fullDateOnly: Boolean,
) {
    var picking by remember { mutableStateOf(false) }
    Column {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            label = { Text(label) },
            placeholder = { Text(stringResource(if (fullDateOnly) Res.string.date_full_placeholder else Res.string.date_placeholder)) },
            isError = error != null,
            supportingText = (error ?: if (fullDateOnly) null else stringResource(Res.string.date_yearly_hint))?.let { { Text(it) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            trailingIcon = {
                IconButton(onClick = { picking = true }) {
                    Icon(vectorResource(Res.drawable.ic_calendar_month), contentDescription = stringResource(Res.string.date_pick))
                }
            },
            modifier = modifier,
        )
        if (field == EditorField.EXPIRES_ON) {
            Row(Modifier.wheelHorizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorField.DATE_STEPS_MONTHS.forEach { months ->
                    AssistChip(onClick = { onIntent(EditorIntent.ExtendDate(field, months)) }, label = { Text(dateStepLabel(months)) })
                }
            }
        }
    }
    if (picking) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = CalendarDate.parseDayMonthYear(value)?.toEpochMillisUtc())
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { onIntent(EditorIntent.PickDate(field, it)) }
                    picking = false
                }) { Text(stringResource(Res.string.date_dialog_done)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(Res.string.cancel)) } },
        ) {
            DatePicker(pickerState)
        }
    }
}

@Composable
private fun RenewalPresets(presets: List<Int>, value: String, onChange: (String) -> Unit) {
    Row(Modifier.wheelHorizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.forEach { days ->
            FilterChip(
                selected = value == days.toString(),
                onClick = { onChange(days.toString()) },
                label = { Text(if (days == DAYS_IN_YEAR) stringResource(Res.string.renewal_preset_year) else stringResource(Res.string.renewal_preset_days, days)) },
            )
        }
    }
}

@Composable
private fun PasswordMeter(feedback: PasswordFeedback) {
    val color = strengthColor(feedback.strength)
    Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LinearProgressIndicator(
            progress = { feedback.strength.fraction },
            color = color,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            stringResource(Res.string.password_strength, stringResource(feedback.strength.label), feedback.bits),
            style = MaterialTheme.typography.bodySmall,
            color = color,
        )
        if (feedback.reused) {
            Text(stringResource(Res.string.password_reused), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun strengthColor(level: PasswordStrengthLevel): Color {
    val scheme = MaterialTheme.colorScheme
    return when (level) {
        PasswordStrengthLevel.WEAK -> scheme.error
        PasswordStrengthLevel.FAIR -> scheme.tertiary
        PasswordStrengthLevel.STRONG, PasswordStrengthLevel.VERY_STRONG -> scheme.primary
    }
}

@Composable
private fun secretHint(field: EditorField, state: EditorUiState): String? {
    if (field != EditorField.CARD_NUMBER) return null
    if (state.cardChecksumFailed) return stringResource(Res.string.card_checksum_failed)
    val brand = state.cardBrand ?: return null
    return stringResource(Res.string.card_brand, if (brand == CardBrand.MIR) stringResource(Res.string.card_brand_mir) else brand.displayName)
}

@Composable
private fun plainHint(field: EditorField): String? = when (field) {
    EditorField.RENEWAL_DAYS -> stringResource(Res.string.renewal_hint)
    EditorField.ROTATION_DAYS -> stringResource(Res.string.rotation_hint)
    EditorField.PRICE -> stringResource(Res.string.price_hint)
    EditorField.CURRENCY -> stringResource(Res.string.currency_hint)
    EditorField.TAGS -> stringResource(Res.string.tags_hint)
    else -> null
}

@Composable
private fun dateStepLabel(months: Int): String = when (months) {
    1 -> stringResource(Res.string.date_plus_month)
    MONTHS_IN_YEAR -> stringResource(Res.string.date_plus_year)
    else -> stringResource(Res.string.date_plus_months, months)
}

private val PasswordStrengthLevel.label: StringResource
    get() = when (this) {
        PasswordStrengthLevel.WEAK -> Res.string.strength_weak
        PasswordStrengthLevel.FAIR -> Res.string.strength_fair
        PasswordStrengthLevel.STRONG -> Res.string.strength_strong
        PasswordStrengthLevel.VERY_STRONG -> Res.string.strength_very_strong
    }

private val CardBrand.displayName: String
    get() = when (this) {
        CardBrand.MIR -> "Mir"
        CardBrand.VISA -> "Visa"
        CardBrand.MASTERCARD -> "Mastercard"
        CardBrand.AMEX -> "American Express"
        CardBrand.UNIONPAY -> "UnionPay"
        CardBrand.JCB -> "JCB"
        CardBrand.MAESTRO -> "Maestro"
    }

private fun keyboardFor(field: EditorField): KeyboardType = when (field) {
    EditorField.CARD_EXPIRY, EditorField.PORT, EditorField.RENEWAL_DAYS, EditorField.ROTATION_DAYS -> KeyboardType.Number
    EditorField.PRICE -> KeyboardType.Decimal
    EditorField.PHONE, EditorField.NUMBER -> KeyboardType.Phone
    EditorField.EMAIL, EditorField.EMAIL_ADDRESS -> KeyboardType.Email
    EditorField.URLS, EditorField.HOST, EditorField.WEBSITE, EditorField.PROVIDER_URL -> KeyboardType.Uri
    else -> KeyboardType.Text
}

private const val DAYS_IN_YEAR = 365
private const val MONTHS_IN_YEAR = 12
