package dev.akkraizen.mnema.presentation.items

import dev.akkraizen.mnema.core.common.attempt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.generator.InvalidTotpSecretException
import dev.akkraizen.mnema.core.generator.TotpGenerator
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.ItemTags
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.vault.AutofillFields
import dev.akkraizen.mnema.core.vault.SecretClipboard
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ItemsViewModel(
    private val session: VaultSession,
    private val clipboard: SecretClipboard,
    private val totp: TotpGenerator,
    private val time: TimeProvider,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val selection = MutableStateFlow(Selection())
    private val local = MutableStateFlow(LocalState())
    private val now = MutableStateFlow(time.nowMillis())
    private var ticker: Job? = null
    private val view = combine(query, selection, local, now) { text, selected, current, millis -> View(text, selected, current, millis) }

    val state: StateFlow<ItemsUiState> = combine(session.state, view, clipboard.held) { vault, current, held ->
        val items = (vault as? VaultState.Unlocked)?.items.orEmpty()
        val present = items.mapTo(mutableSetOf()) { it.id }
        val chosen = items.filter { it.id in current.local.selected }
        ItemsUiState(
            query = current.query,
            items = items.filter { it.matches(current.query) }.map(::summaryOf),
            totalCount = items.size,
            tab = current.local.tab,
            detail = current.selection.id?.let { id -> items.firstOrNull { it.id == id } }?.let { detailOf(it, current.selection.revealed, current.millis) },
            busy = current.local.busy,
            message = current.local.message,
            filter = current.local.filter,
            selected = current.local.selected intersect present,
            selectedTags = chosen.flatMap { it.tags }.distinctBy(String::lowercase).sortedBy(String::lowercase),
            selectedFavorite = chosen.isNotEmpty() && chosen.all { it.favorite },
            deletedCount = current.local.deleted.size,
            clipboard = held?.let { ClipboardHold(it, clipboard.clearAfterMillis) },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ItemsUiState())

    init {
        viewModelScope.launch {
            session.state.collect { vault ->
                if (vault !is VaultState.Unlocked) {
                    selection.value = Selection()
                    local.value = local.value.copy(selected = emptySet(), anchor = null, deleted = emptyList(), filter = null)
                    stopTicker()
                }
            }
        }
    }

    fun onIntent(intent: ItemsIntent) {
        session.recordActivity()
        when (intent) {
            is ItemsIntent.Search -> query.value = intent.query
            is ItemsIntent.SelectTab -> local.value = local.value.copy(tab = ItemTab.normalizeKey(intent.key))
            is ItemsIntent.Open -> open(intent.id)
            ItemsIntent.Close -> close()
            is ItemsIntent.Reveal -> reveal(intent.field)
            is ItemsIntent.Hide -> selection.value = selection.value.copy(revealed = selection.value.revealed - intent.field)
            is ItemsIntent.Copy -> copy(intent.field)
            ItemsIntent.CopyTotp -> copyTotp()
            is ItemsIntent.Delete -> delete(listOf(intent.id))
            is ItemsIntent.SetFavorite -> mark { session.setFavorite(intent.id, intent.favorite) }
            is ItemsIntent.SetTags -> mark { session.setTags(intent.id, ItemTags.parse(intent.text)) }
            ItemsIntent.Lock -> viewModelScope.launch { session.lock() }
            ItemsIntent.DismissMessage -> local.value = local.value.copy(message = null)
            is ItemsIntent.Filter -> local.value = local.value.copy(filter = intent.filter)
            is ItemsIntent.ToggleSelected -> local.value = local.value.let { it.copy(selected = SelectionRange.toggle(it.selected, intent.id), anchor = intent.id) }
            is ItemsIntent.SelectRange -> local.value = local.value.let { it.copy(selected = SelectionRange.extend(it.selected, it.anchor, intent.id, intent.order), anchor = it.anchor ?: intent.id) }
            is ItemsIntent.SelectAll -> local.value = local.value.copy(selected = intent.ids.toSet())
            ItemsIntent.ClearSelection -> local.value = local.value.copy(selected = emptySet(), anchor = null)
            ItemsIntent.DeleteSelected -> delete(state.value.selected.toList())
            is ItemsIntent.FavoriteSelected -> bulk { id -> session.setFavorite(id, intent.favorite) }
            is ItemsIntent.TagSelected -> {
                val added = ItemTags.parse(intent.text)
                bulk { id -> currentItem(id)?.let { session.setTags(id, it.tags + added) } }
            }
            is ItemsIntent.UntagSelected -> bulk { id ->
                currentItem(id)?.takeIf { item -> item.tags.any { it.equals(intent.tag, ignoreCase = true) } }?.let { item ->
                    session.setTags(id, item.tags.filterNot { it.equals(intent.tag, ignoreCase = true) })
                }
            }
            ItemsIntent.UndoDelete -> undoDelete()
            ItemsIntent.ClearClipboard -> viewModelScope.launch { clipboard.clearNow() }
            is ItemsIntent.CopyPassword -> currentItem(intent.id)?.let { item -> AutofillFields.password(item.payload) }?.let { copySecret(it, intent.id) }
            is ItemsIntent.CopyUsername -> currentItem(intent.id)?.let { item -> AutofillFields.username(item.payload) }?.takeIf { it.isNotEmpty() }?.let { name ->
                viewModelScope.launch {
                    clipboard.copy(name.toCharArray())
                    markUsed(intent.id)
                    local.value = local.value.copy(message = ItemsMessage.COPIED)
                }
            }
        }
    }

    private fun bulk(change: suspend (ItemId) -> Unit) {
        val ids = state.value.selected.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val message = attempt {
                ids.forEach { change(it) }
                ItemsMessage.UPDATED
            }.getOrElse { ItemsMessage.FAILED }
            local.value = local.value.copy(selected = emptySet(), anchor = null, message = message)
        }
    }

    private fun undoDelete() {
        val ids = local.value.deleted
        if (ids.isEmpty()) return
        local.value = local.value.copy(deleted = emptyList())
        viewModelScope.launch {
            val message = attempt {
                ids.forEach { session.restoreItem(it) }
                ItemsMessage.RESTORED
            }.getOrElse { ItemsMessage.FAILED }
            local.value = local.value.copy(message = message)
        }
    }

    private fun open(id: ItemId) {
        now.value = time.nowMillis()
        selection.value = Selection(id = id)
        val item = currentItem()
        if (item != null) {
            val tab = local.value.tab
            val keepCollection = tab == ItemTab.FAVORITES_KEY && item.favorite
            if (!keepCollection) local.value = local.value.copy(tab = ItemType.of(item.payload).name)
        }
        if (item != null && (item.payload as? Login)?.totp != null) startTicker() else stopTicker()
    }

    private fun close() {
        selection.value = Selection()
        stopTicker()
    }

    private fun reveal(field: FieldId) {
        selection.value = selection.value.copy(revealed = selection.value.revealed + field)
    }

    private fun copy(field: FieldId) {
        val item = currentItem() ?: return
        val extracted = ItemFields.of(item.payload).firstOrNull { it.id == field } ?: return
        viewModelScope.launch {
            val secret = extracted.secret
            if (secret != null) {
                val chars = secret.read { it.copyOf() }
                try {
                    clipboard.copy(chars)
                } finally {
                    chars.fill('\u0000')
                }
            } else {
                clipboard.copy(extracted.plain.orEmpty().toCharArray())
            }
            if (field.key in CREDENTIAL_KEYS) markUsed(item.id)
            local.value = local.value.copy(message = ItemsMessage.COPIED)
        }
    }

    private fun copySecret(secret: Secret, id: ItemId) {
        val chars = secret.read { it.copyOf() }
        viewModelScope.launch {
            try {
                clipboard.copy(chars)
            } finally {
                chars.fill('\u0000')
            }
            markUsed(id)
            local.value = local.value.copy(message = ItemsMessage.COPIED)
        }
    }

    private fun copyTotp() {
        val code = state.value.detail?.totp?.code ?: return
        val id = selection.value.id
        viewModelScope.launch {
            clipboard.copy(code.toCharArray())
            id?.let { markUsed(it) }
            local.value = local.value.copy(message = ItemsMessage.COPIED)
        }
    }

    private suspend fun markUsed(id: ItemId) {
        attempt { session.markUsed(id) }
    }

    private fun mark(block: suspend () -> Unit) {
        viewModelScope.launch {
            attempt { block() }.onFailure { local.value = local.value.copy(message = ItemsMessage.FAILED) }
        }
    }

    private fun delete(ids: List<ItemId>) {
        if (ids.isEmpty()) return
        local.value = local.value.copy(busy = true)
        viewModelScope.launch {
            val deleted = mutableListOf<ItemId>()
            val message = attempt {
                ids.forEach { id ->
                    session.deleteItem(id)
                    deleted += id
                    if (selection.value.id == id) close()
                }
                ItemsMessage.DELETED
            }.getOrElse { ItemsMessage.FAILED }
            local.value = local.value.copy(busy = false, message = message, deleted = deleted, selected = emptySet(), anchor = null)
        }
    }

    private fun currentItem(id: ItemId): Item? = (session.state.value as? VaultState.Unlocked)?.items?.firstOrNull { it.id == id }

    private fun currentItem(): Item? {
        val id = selection.value.id ?: return null
        return (session.state.value as? VaultState.Unlocked)?.items?.firstOrNull { it.id == id }
    }

    private fun startTicker() {
        stopTicker()
        ticker = viewModelScope.launch {
            while (isActive) {
                now.value = time.nowMillis()
                delay(TICK_MILLIS)
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    private fun summaryOf(item: Item): ItemSummary =
        ItemSummary(item.id, ItemType.of(item.payload), item.payload.title, ItemFields.subtitle(item.payload), item.favorite, item.tags, item.status, SiteDomain.of(item.payload))

    private fun detailOf(item: Item, revealed: Set<FieldId>, millis: Long): ItemDetail = ItemDetail(
        attachments = item.attachments.map { AttachmentEntry(it.id, it.name, it.size) },
        id = item.id,
        type = ItemType.of(item.payload),
        title = item.payload.title,
        fields = ItemFields.of(item.payload).map { field ->
            val secret = field.secret
            when {
                secret == null -> DetailField(field.id, field.plain, secret = false, revealed = true)
                field.id in revealed -> DetailField(field.id, secret.read { it.concatToString() }, secret = true, revealed = true, secretLength = secret.length)
                else -> DetailField(field.id, null, secret = true, revealed = false, secretLength = secret.length)
            }
        },
        totp = (item.payload as? Login)?.totp?.let { config ->
            val seconds = millis.floorDiv(1000L)
            val code = try {
                totp.code(config, seconds)
            } catch (error: InvalidTotpSecretException) {
                null
            }
            TotpDisplay(code, totp.secondsRemaining(config, seconds), config.periodSeconds)
        },
        updatedAtMillis = item.updatedAtMillis,
        twoFactor = (item.payload as? Login)?.twoFactorMethods.orEmpty().sortedBy { it.ordinal },
        favorite = item.favorite,
        tags = item.tags,
        status = item.status,
        passkeys = (item.payload as? Login)?.passkeys?.size ?: 0,
        passwordAgeDays = passwordChangedAt(item)?.let { changed -> ((millis - changed) / MILLIS_PER_DAY).coerceAtLeast(0) },
    )

    private fun passwordChangedAt(item: Item): Long? = when (val payload = item.payload) {
        is Login -> payload.passwordChangedAtMillis.takeIf { payload.password != null }
        is EmailAddress -> payload.passwordChangedAtMillis.takeIf { payload.password != null }
        else -> null
    }

    private data class Selection(
        val id: ItemId? = null,
        val revealed: Set<FieldId> = emptySet(),
    )

    private data class LocalState(
        val busy: Boolean = false,
        val message: ItemsMessage? = null,
        val tab: String = ItemTab.DEFAULT_KEY,
        val filter: ItemFilter? = null,
        val selected: Set<ItemId> = emptySet(),
        val anchor: ItemId? = null,
        val deleted: List<ItemId> = emptyList(),
    )

    private data class View(val query: String, val selection: Selection, val local: LocalState, val millis: Long)

    companion object {
        private val CREDENTIAL_KEYS = setOf(FieldKey.USERNAME, FieldKey.PASSWORD, FieldKey.EMAIL, FieldKey.EMAIL_ADDRESS, FieldKey.PHONE)
        private const val TICK_MILLIS = 1_000L
        private const val MILLIS_PER_DAY = 86_400_000L
    }
}
