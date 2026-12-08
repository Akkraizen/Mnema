package dev.akkraizen.mnema.ui.items

import dev.akkraizen.mnema.ui.components.MnemaDialog
import dev.akkraizen.mnema.ui.transfer.fileDrop
import dev.akkraizen.mnema.core.model.Attachment
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import dev.akkraizen.mnema.ui.components.segmentShapes
import dev.akkraizen.mnema.ui.components.segmentedItemColors
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import dev.akkraizen.mnema.ui.input.KeyboardShortcut
import dev.akkraizen.mnema.ui.input.Shortcut
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarDefaults.ScreenOffset
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.ItemTags
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.model.NumberStatus
import dev.akkraizen.mnema.core.model.TwoFactorMethod
import dev.akkraizen.mnema.presentation.items.DetailField
import dev.akkraizen.mnema.presentation.items.FieldKey
import dev.akkraizen.mnema.presentation.items.ItemDetail
import dev.akkraizen.mnema.presentation.items.ItemsIntent
import dev.akkraizen.mnema.presentation.items.AttachmentIntent
import dev.akkraizen.mnema.presentation.items.AttachmentUiState
import dev.akkraizen.mnema.presentation.items.ItemsUiState
import dev.akkraizen.mnema.presentation.items.TotpDisplay
import dev.akkraizen.mnema.ui.components.BackButton
import dev.akkraizen.mnema.ui.components.IconAction
import dev.akkraizen.mnema.ui.components.TypeBadge
import dev.akkraizen.mnema.ui.components.TypeTag
import dev.akkraizen.mnema.ui.components.label
import dev.akkraizen.mnema.ui.components.rememberLatestNonNull
import dev.akkraizen.mnema.ui.motion.appear
import dev.akkraizen.mnema.ui.resources.*
import dev.akkraizen.mnema.ui.rotation.documentKindLabel
import dev.akkraizen.mnema.ui.rotation.numberKindLabel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun ItemDetailScreen(
    state: ItemsUiState,
    onIntent: (ItemsIntent) -> Unit,
    onEdit: (ItemId) -> Unit,
    onLinks: (ItemId) -> Unit,
    onChangePassword: (ItemId) -> Unit,
    onCompromised: (ItemId) -> Unit,
    onDeleteAccount: (ItemId) -> Unit,
    attachmentState: AttachmentUiState,
    onAttachment: (AttachmentIntent) -> Unit,
    onBack: () -> Unit,
) {
    val detail = rememberLatestNonNull(state.detail) ?: return
    val snackbar = remember { SnackbarHostState() }
    var editingTags by remember { mutableStateOf(false) }
    ItemsMessageEffect(state.message, snackbar, onIntent)
    AttachmentMessageEffect(attachmentState.message, snackbar, onAttachment)
    KeyboardShortcut(Shortcut.EDIT) { onEdit(detail.id) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { BackButton(onBack) },
                actions = {
                    IconAction(
                        if (detail.favorite) Res.drawable.ic_star_fill else Res.drawable.ic_star,
                        stringResource(if (detail.favorite) Res.string.favorite_remove else Res.string.favorite_add),
                        { onIntent(ItemsIntent.SetFavorite(detail.id, !detail.favorite)) },
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        var dropping by remember { mutableStateOf(false) }
        Box(
            Modifier.fillMaxSize().padding(padding).fileDrop(
                maxBytes = Attachment.MAX_SIZE_BYTES,
                onHover = { dropping = it },
                onDrop = { files -> files.forEach { onAttachment(AttachmentIntent.Add(detail.id, it.name, it.content)) } },
            ),
        ) {
            SelectionContainer {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        Modifier.appear(0),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        TypeBadge(detail.type, diameter = 64.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(detail.title, style = MaterialTheme.typography.headlineSmallEmphasized)
                            TypeTag(detail.type)
                        }
                    }
                    StatusChips(detail, Modifier.appear(1))
                    if (detail.tags.isNotEmpty()) TagSummary(detail.tags, Modifier.appear(1))
                    detail.totp?.let { TotpCard(it, onCopy = { onIntent(ItemsIntent.CopyTotp) }, modifier = Modifier.appear(1)) }
                    if (detail.twoFactor.isNotEmpty()) TwoFactorSummary(detail.twoFactor, Modifier.appear(1))
                    if (detail.fields.isNotEmpty()) {
                        Column(
                            Modifier.appear(2),
                            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                        ) {
                            detail.fields.forEachIndexed { index, field -> FieldRow(field, index, detail.fields.size, onIntent) }
                        }
                    }
                    AttachmentSection(detail.id, detail.attachments, attachmentState, onAttachment, Modifier.appear(2))
                    Spacer(Modifier.height(TOOLBAR_CLEARANCE))
                }
            }
            AnimatedVisibility(dropping, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.matchParentSize()) {
                Box(
                    Modifier.fillMaxSize().padding(12.dp).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = DROP_ALPHA), MaterialTheme.shapes.extraLarge),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(vectorResource(Res.drawable.ic_attach_file), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(40.dp))
                        Text(stringResource(Res.string.attachments_drop), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
            HorizontalFloatingToolbar(
                expanded = true,
                floatingActionButton = {
                    FloatingToolbarDefaults.VibrantFloatingActionButton(onClick = { onEdit(detail.id) }) {
                        Icon(vectorResource(Res.drawable.ic_edit), contentDescription = stringResource(Res.string.edit))
                    }
                },
                colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                modifier = Modifier.align(Alignment.BottomCenter).offset(y = -ScreenOffset).appear(3),
            ) {
                IconAction(Res.drawable.ic_hub, stringResource(Res.string.graph), { onLinks(detail.id) })
                IconAction(Res.drawable.ic_label, stringResource(Res.string.tags_edit), { editingTags = true })
                if (detail.type == ItemType.LOGIN || detail.type == ItemType.EMAIL) {
                    IconAction(Res.drawable.ic_lock_reset, stringResource(Res.string.password_change_start), { onChangePassword(detail.id) })
                }
                IconAction(Res.drawable.ic_gpp_maybe, stringResource(Res.string.compromise_start), { onCompromised(detail.id) })
                if (detail.type == ItemType.LOGIN || detail.type == ItemType.EMAIL) {
                    IconAction(Res.drawable.ic_link_off, stringResource(Res.string.deletion_start), { onDeleteAccount(detail.id) })
                }
                IconAction(Res.drawable.ic_delete, stringResource(Res.string.delete), { onIntent(ItemsIntent.Delete(detail.id)) })
            }
        }
    }
    if (editingTags) {
        TagsDialog(
            initial = ItemTags.format(detail.tags),
            onSave = { text ->
                editingTags = false
                onIntent(ItemsIntent.SetTags(detail.id, text))
            },
            onDismiss = { editingTags = false },
        )
    }
}

private const val DROP_ALPHA = 0.92f

@Composable
private fun StatusChips(detail: ItemDetail, modifier: Modifier = Modifier) {
    val chips = buildList {
        add((if (detail.status == ItemStatus.ACTIVE) Res.drawable.ic_check_circle else Res.drawable.ic_event_busy) to stringResource(detail.status.label))
        if (detail.passkeys > 0) add(Res.drawable.ic_fingerprint to stringResource(Res.string.status_passkeys, detail.passkeys))
        if (detail.attachments.isNotEmpty()) add(Res.drawable.ic_attach_file to stringResource(Res.string.status_attachments, detail.attachments.size))
        detail.passwordAgeDays?.let { days -> add(Res.drawable.ic_password to stringResource(Res.string.status_password_age, days.toInt())) }
    }
    if (chips.isEmpty()) return
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        chips.forEach { (icon, text) ->
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(vectorResource(icon), contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(text, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun TagSummary(tags: List<String>, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tags.forEach { tag ->
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(vectorResource(Res.drawable.ic_label), contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(tag, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun TagsDialog(initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    MnemaDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(vectorResource(Res.drawable.ic_label), contentDescription = null) },
        title = { Text(stringResource(Res.string.tags_edit)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(Res.string.tags_field)) },
                supportingText = { Text(stringResource(Res.string.tags_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { Button(onClick = { onSave(text) }, shapes = ButtonDefaults.shapes(), elevation = null) { Text(stringResource(Res.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.cancel)) } },
    )
}

@Composable
private fun TwoFactorSummary(methods: List<TwoFactorMethod>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(Res.string.section_two_factor), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            methods.forEach { method ->
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(stringResource(method.label), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun TotpCard(totp: TotpDisplay, onCopy: () -> Unit, modifier: Modifier = Modifier) {
    val motion = MaterialTheme.motionScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val code = totp.code
            if (code != null) TotpRing(totp.secondsRemaining, totp.periodSeconds)
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.totp_code), style = MaterialTheme.typography.labelLarge)
                if (code == null) {
                    Text(stringResource(Res.string.totp_invalid), color = MaterialTheme.colorScheme.error)
                } else {
                    AnimatedContent(
                        targetState = code,
                        transitionSpec = {
                            (slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()))
                                .togetherWith(slideOutVertically(motion.fastSpatialSpec()) { -it } + fadeOut(motion.fastEffectsSpec()))
                        },
                        label = "totpCode",
                    ) { value ->
                        Text(
                            value.chunked(value.length / 2 + value.length % 2).joinToString(" "),
                            style = MaterialTheme.typography.headlineMediumEmphasized,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            if (code != null) DisableSelection {
                Button(onClick = onCopy, shapes = ButtonDefaults.shapes(), elevation = null) {
                    Icon(vectorResource(Res.drawable.ic_content_copy), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text(stringResource(Res.string.copy))
                }
            }
        }
    }
}

@Composable
private fun FieldRow(field: DetailField, index: Int, count: Int, onIntent: (ItemsIntent) -> Unit) {
    val motion = MaterialTheme.motionScheme
    val label = if (field.id.key == FieldKey.RECOVERY_CODE || field.id.key == FieldKey.PREVIOUS_PASSWORD) {
        stringResource(field.id.key.label, field.id.index + 1)
    } else {
        stringResource(field.id.key.label)
    }
    val descriptive = descriptiveValue(field)
    val copyable = descriptive == null
    SegmentedListItem(
        onClick = { if (copyable) onIntent(ItemsIntent.Copy(field.id)) },
        shapes = segmentShapes(index, count),
        colors = segmentedItemColors(),
        overlineContent = { Text(label) },
        trailingContent = {
            DisableSelection {
                Row {
                    if (field.secret) {
                        IconAction(
                            icon = if (field.revealed) Res.drawable.ic_visibility_off else Res.drawable.ic_visibility,
                            label = stringResource(if (field.revealed) Res.string.hide else Res.string.show),
                            onClick = { onIntent(if (field.revealed) ItemsIntent.Hide(field.id) else ItemsIntent.Reveal(field.id)) },
                        )
                    }
                    if (copyable) IconAction(Res.drawable.ic_content_copy, stringResource(Res.string.copy), { onIntent(ItemsIntent.Copy(field.id)) })
                }
            }
        },
    ) {
        AnimatedContent(
            targetState = field.value,
            transitionSpec = {
                (fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.defaultSpatialSpec()) { it / 3 })
                    .togetherWith(fadeOut(motion.fastEffectsSpec()))
                    .using(SizeTransform(clip = false))
            },
            label = "fieldValue",
        ) { shown ->
            if (descriptive != null) {
                Text(stringResource(descriptive))
            } else if (shown != null) {
                Text(shown, fontFamily = if (field.secret) FontFamily.Monospace else null)
            } else {
                DisableSelection { Text(MASK.repeat(field.secretLength.coerceIn(MIN_MASK, MAX_MASK)), fontFamily = FontFamily.Monospace) }
            }
        }
    }
}

private fun descriptiveValue(field: DetailField): StringResource? = when (field.id.key) {
    FieldKey.TERM -> Res.string.term_no_expiry
    FieldKey.NUMBER_KIND -> numberKindLabel(field.value.orEmpty())
    FieldKey.DOCUMENT_KIND -> documentKindLabel(field.value.orEmpty())
    FieldKey.NUMBER_STATUS -> when (field.value) {
        NumberStatus.ROTATING.name -> Res.string.number_status_rotating
        NumberStatus.RELEASED.name -> Res.string.number_status_released
        else -> Res.string.number_status_active
    }
    else -> null
}

private const val MASK = "•"
private const val MIN_MASK = 6
private const val MAX_MASK = 16
private val TOOLBAR_CLEARANCE = 120.dp
