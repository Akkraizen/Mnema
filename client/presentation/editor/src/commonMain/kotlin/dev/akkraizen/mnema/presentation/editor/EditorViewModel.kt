package dev.akkraizen.mnema.presentation.editor

import dev.akkraizen.mnema.core.common.attempt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.generator.InvalidTotpSecretException
import dev.akkraizen.mnema.core.generator.OtpAuthUri
import dev.akkraizen.mnema.core.generator.PasswordGenerator
import dev.akkraizen.mnema.core.generator.TotpGenerator
import dev.akkraizen.mnema.core.graph.audit.PasswordStrength
import dev.akkraizen.mnema.core.graph.AccountGraph
import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.graph.GraphEdge
import dev.akkraizen.mnema.core.graph.GraphStorage
import dev.akkraizen.mnema.core.model.EmailAddress
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.TwoFactorMethod
import dev.akkraizen.mnema.core.model.ItemPayload
import dev.akkraizen.mnema.core.model.ItemStatus
import dev.akkraizen.mnema.core.model.ItemTags
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.MonthlyDate
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.model.Secret
import dev.akkraizen.mnema.core.model.Server
import dev.akkraizen.mnema.core.model.Totp
import dev.akkraizen.mnema.core.model.YearlyDate
import dev.akkraizen.mnema.core.rotation.EmailAliasException
import dev.akkraizen.mnema.core.rotation.EmailAliases
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class EditorViewModel(
    private val session: VaultSession,
    private val graphs: GraphStorage,
    private val passwords: PasswordGenerator,
    private val totp: TotpGenerator,
    private val time: TimeProvider,
    private val aliases: EmailAliases? = null,
) : ViewModel() {
    private val mutableState = MutableStateFlow(EditorUiState())
    private var existingTotp: Totp? = null
    private var existingPayload: ItemPayload? = null
    private var existingPhone: PhoneNumber? = null
    private var autoTitle: String? = null

    val state: StateFlow<EditorUiState> = mutableState.asStateFlow()

    fun onIntent(intent: EditorIntent) {
        session.recordActivity()
        when (intent) {
            is EditorIntent.StartNew -> {
                forgetExisting()
                mutableState.value = EditorUiState(
                    type = intent.type,
                    recoveryCandidates = recoveryCandidates(null, emptyList()),
                    signInCandidates = signInCandidates(null, emptyList()),
                )
            }
            is EditorIntent.StartEditing -> startEditing(intent.id)
            is EditorIntent.ChangeType -> changeType(intent.type)
            is EditorIntent.Change -> change(intent.field, intent.value)
            is EditorIntent.Focus -> focus(intent.field)
            is EditorIntent.PickSuggestion -> pickSuggestion(intent.field, intent.suggestion)
            is EditorIntent.ExtendDate -> extendDate(intent.field, intent.months)
            is EditorIntent.PickDate -> apply(mapOf(intent.field to CalendarDate.fromEpochMillisUtc(intent.epochMillisUtc).formatDayMonthYear()))
            is EditorIntent.ToggleTwoFactor -> toggleTwoFactor(intent.method)
            is EditorIntent.LinkRecovery -> linkRecovery(intent.to)
            is EditorIntent.UnlinkRecovery -> updateLinks(mutableState.value.recoveryLinks.filterNot { it.to == intent.to })
            is EditorIntent.LinkSignIn -> linkSignIn(intent.to)
            is EditorIntent.UnlinkSignIn -> updateSignInLinks(mutableState.value.signInLinks.filterNot { it.to == intent.to })
            is EditorIntent.AddRecoveryHint -> updateHints(mutableState.value.recoveryHints + RecoveryHintDraft(intent.kind))
            is EditorIntent.ChangeRecoveryHint -> updateHints(mutableState.value.recoveryHints.mapIndexed { index, hint -> if (index == intent.index) hint.withText(intent.text) else hint })
            is EditorIntent.RemoveRecoveryHint -> updateHints(mutableState.value.recoveryHints.filterIndexed { index, _ -> index != intent.index })
            EditorIntent.GeneratePassword -> generatePassword()
            EditorIntent.GenerateAlias -> generateAlias()
            EditorIntent.Save -> save()
            EditorIntent.Finish -> {
                forgetExisting()
                mutableState.value = EditorUiState()
            }
        }
        if (intent is EditorIntent.StartNew || intent is EditorIntent.StartEditing) checkAliases()
    }

    private fun forgetExisting() {
        existingTotp = null
        existingPayload = null
        existingPhone = null
        autoTitle = null
    }

    private fun change(field: EditorField, raw: String) {
        if (field == EditorField.TOTP_SECRET && OtpAuthUri.looksLikeOtpAuth(raw)) {
            applyOtpAuth(raw)
            return
        }
        val current = mutableState.value
        val value = normalize(field, raw)
        val updates = mutableMapOf(field to value)
        if (field == EditorField.HOST && value.length - current.valueOf(field).length > 1) splitAddress(value, updates)
        if (field == EditorField.TITLE) autoTitle = null
        titleCandidate(field, updates)?.let { candidate ->
            val title = current.valueOf(EditorField.TITLE)
            if (title.isBlank() || title == autoTitle) {
                updates[EditorField.TITLE] = candidate
                autoTitle = candidate
            }
        }
        apply(updates)
    }

    private fun toggleTwoFactor(method: TwoFactorMethod) {
        val current = mutableState.value
        val next = if (method in current.twoFactor) current.twoFactor - method else current.twoFactor + method
        mutableState.value = current.copy(twoFactor = next, failed = false)
    }

    private fun linkRecovery(to: ItemId) {
        val current = mutableState.value
        if (current.recoveryLinks.any { it.to == to }) return
        val target = unlockedItems().firstOrNull { it.id == to && it.id != current.editing } ?: return
        updateLinks(current.recoveryLinks + RecoveryLink(target.id, EdgeType.RECOVERS_WITH, ItemType.of(target.payload), target.payload.title))
    }

    private fun updateLinks(links: List<RecoveryLink>) {
        val current = mutableState.value
        mutableState.value = current.copy(recoveryLinks = links, recoveryCandidates = recoveryCandidates(current.editing, links), failed = false)
    }

    private fun linkSignIn(to: ItemId) {
        val current = mutableState.value
        if (current.signInLinks.any { it.to == to }) return
        val target = unlockedItems().firstOrNull { it.id == to && it.id != current.editing && ItemType.of(it.payload) in SIGN_IN_TYPES } ?: return
        updateSignInLinks(current.signInLinks + RecoveryLink(target.id, EdgeType.SIGNS_IN_WITH, ItemType.of(target.payload), target.payload.title))
    }

    private fun updateSignInLinks(links: List<RecoveryLink>) {
        val current = mutableState.value
        mutableState.value = current.copy(signInLinks = links, signInCandidates = signInCandidates(current.editing, links), failed = false)
    }

    private fun updateHints(hints: List<RecoveryHintDraft>) {
        mutableState.value = mutableState.value.copy(recoveryHints = hints, failed = false)
    }

    private fun unlockedItems(): List<Item> = (session.state.value as? VaultState.Unlocked)?.items.orEmpty()

    private fun recoveryCandidates(editing: ItemId?, links: List<RecoveryLink>): List<RecoveryCandidate> {
        val linked = links.map { it.to }.toSet()
        return unlockedItems()
            .filter { it.id != editing && it.id !in linked }
            .map { RecoveryCandidate(it.id, ItemType.of(it.payload), it.payload.title) }
            .sortedWith(compareBy<RecoveryCandidate> { recoveryRank(it.itemType) }.thenBy { it.title.lowercase() })
    }

    private fun signInCandidates(editing: ItemId?, links: List<RecoveryLink>): List<RecoveryCandidate> {
        val linked = links.map { it.to }.toSet()
        return unlockedItems()
            .filter { it.id != editing && it.id !in linked && ItemType.of(it.payload) in SIGN_IN_TYPES }
            .map { RecoveryCandidate(it.id, ItemType.of(it.payload), it.payload.title) }
            .sortedWith(compareBy<RecoveryCandidate> { SIGN_IN_TYPES.indexOf(it.itemType) }.thenBy { it.title.lowercase() })
    }

    private fun recoveryRank(type: ItemType): Int = RECOVERY_TYPE_ORDER.indexOf(type).let { if (it < 0) RECOVERY_TYPE_ORDER.size else it }

    private fun linksOf(id: ItemId, graph: AccountGraph, accepts: (EdgeType) -> Boolean): List<RecoveryLink> {
        val byId = unlockedItems().associateBy { it.id }
        return graph.outgoing(id)
            .filter { accepts(it.type) }
            .mapNotNull { edge -> byId[edge.to]?.let { RecoveryLink(it.id, edge.type, ItemType.of(it.payload), it.payload.title) } }
            .sortedBy { it.title.lowercase() }
    }

    private fun loadRecoveryLinks(id: ItemId) {
        viewModelScope.launch {
            val graph = attempt { graphs.graph.first() }.getOrElse { return@launch }
            val current = mutableState.value
            if (current.editing != id) return@launch
            val links = linksOf(id, graph) { it.recoveryChannel }
            val signIns = linksOf(id, graph) { it == EdgeType.SIGNS_IN_WITH }
            mutableState.value = current.copy(
                recoveryLinks = links,
                initialRecoveryLinks = links,
                recoveryCandidates = recoveryCandidates(id, links),
                signInLinks = signIns,
                initialSignInLinks = signIns,
                signInCandidates = signInCandidates(id, signIns),
            )
        }
    }

    private suspend fun saveLinks(id: ItemId, initial: List<RecoveryLink>, links: List<RecoveryLink>) {
        val graph = graphs.graph.first()
        val wanted = links.map { GraphEdge(id, it.to, it.type) }.toSet()
        val removed = initial.map { GraphEdge(id, it.to, it.type) }.toSet() - wanted
        val added = wanted - graph.edges
        if (removed.isEmpty() && added.isEmpty()) return
        graphs.save(graph.withEdges(graph.edges - removed + added))
    }

    private fun normalize(field: EditorField, raw: String): String = when (field) {
        EditorField.CARD_NUMBER -> raw.filter(Char::isDigit).take(MAX_CARD_DIGITS)
        EditorField.CARD_EXPIRY -> raw.filter(Char::isDigit).take(CardExpiry.MAX_DIGITS)
        EditorField.PORT -> raw.filter(Char::isDigit).take(MAX_PORT_DIGITS)
        EditorField.RENEWAL_DAYS, EditorField.ROTATION_DAYS -> raw.filter(Char::isDigit).take(MAX_RENEWAL_DIGITS)
        EditorField.PRICE -> raw.filter { it.isDigit() || it == '.' || it == ',' }.take(MAX_PRICE_CHARACTERS)
        else -> raw
    }

    private fun splitAddress(value: String, updates: MutableMap<EditorField, String>) {
        val address = ServerAddress.parse(value)?.takeIf { it.composite } ?: return
        updates[EditorField.HOST] = address.host
        address.port?.let { updates[EditorField.PORT] = it.toString() }
        address.user?.let { updates[EditorField.USERNAME] = it }
    }

    private fun titleCandidate(field: EditorField, updates: Map<EditorField, String>): String? = when (field) {
        EditorField.URLS -> TitleSuggestion.fromUrls(updates.getValue(field))
        EditorField.HOST -> TitleSuggestion.fromHost(updates.getValue(field))
        else -> null
    }

    private fun apply(updates: Map<EditorField, String>) {
        val current = mutableState.value
        val values = current.values + updates
        mutableState.value = current.copy(
            values = values,
            errors = current.errors - updates.keys,
            failed = false,
            suggestions = suggestionsFor(current.focused, values),
            password = if (EditorField.PASSWORD in updates) feedbackFor(values[EditorField.PASSWORD].orEmpty(), current.editing) else current.password,
        )
    }

    private fun focus(field: EditorField?) {
        val current = mutableState.value
        mutableState.value = current.copy(focused = field, suggestions = suggestionsFor(field, current.values))
    }

    private fun suggestionsFor(field: EditorField?, values: Map<EditorField, String>): List<EditorSuggestion> {
        if (field == null) return emptyList()
        return EditorSuggestions.of(field, values, otherItems(mutableState.value.editing))
    }

    private fun pickSuggestion(field: EditorField, suggestion: EditorSuggestion) {
        when (suggestion) {
            is EditorSuggestion.Text -> change(field, suggestion.value)
            is EditorSuggestion.MailboxPassword -> useMailboxPassword(suggestion.mailbox)
        }
    }

    private fun useMailboxPassword(id: ItemId) {
        val mailbox = otherItems(mutableState.value.editing).firstOrNull { it.id == id }?.payload as? EmailAddress ?: return
        val password = mailbox.password?.takeIf { !it.isWiped } ?: return
        apply(mapOf(EditorField.PASSWORD to password.read { it.concatToString() }))
    }

    private fun otherItems(editing: ItemId?): List<Item> = unlockedItems().filter { it.id != editing }

    private fun otherPayloads(editing: ItemId?): List<ItemPayload> = otherItems(editing).map { it.payload }

    private fun feedbackFor(text: String, editing: ItemId?): PasswordFeedback? {
        if (text.isEmpty()) return null
        val chars = text.toCharArray()
        try {
            val bits = PasswordStrength.estimateBits(chars)
            val reused = otherPayloads(editing).any { payload ->
                passwordOf(payload)?.takeIf { !it.isWiped }?.read { it.contentEquals(chars) } == true
            }
            return PasswordFeedback(PasswordStrengthLevel.of(bits), bits.toInt(), reused)
        } finally {
            chars.fill('\u0000')
        }
    }

    private fun passwordOf(payload: ItemPayload): Secret? = when (payload) {
        is Login -> payload.password
        is Server -> payload.password
        is EmailAddress -> payload.password
        else -> null
    }

    private fun extendDate(field: EditorField, months: Int) {
        val value = mutableState.value.valueOf(field)
        val full = CalendarDate.parseDayMonthYear(value)
        if (full == null && MonthlyDate.parseDay(value) != null) return
        val yearly = if (full == null) YearlyDate.parseDayMonth(value) else null
        val shifted = if (yearly != null) {
            val moved = yearly.inYear(LEAP_YEAR).plusMonths(months)
            YearlyDate(moved.month, moved.day).formatDayMonth()
        } else {
            (full ?: CalendarDate.fromEpochMillisUtc(time.nowMillis())).plusMonths(months).formatDayMonthYear()
        }
        apply(mapOf(field to shifted))
    }

    private fun applyOtpAuth(text: String) {
        val current = mutableState.value
        val parsed = try {
            OtpAuthUri.parse(text)
        } catch (error: InvalidTotpSecretException) {
            mutableState.value = current.copy(
                values = current.values + (EditorField.TOTP_SECRET to text),
                errors = current.errors + (EditorField.TOTP_SECRET to EditorError.INVALID_TOTP_SECRET),
            )
            return
        }
        existingTotp = parsed.totp
        val values = current.values.toMutableMap()
        values[EditorField.TOTP_SECRET] = parsed.totp.secret.read { it.concatToString() }
        if (values[EditorField.TITLE].isNullOrBlank()) parsed.issuer?.let { values[EditorField.TITLE] = it }
        if (values[EditorField.USERNAME].isNullOrBlank()) parsed.account?.let { values[EditorField.USERNAME] = it }
        mutableState.value = current.copy(values = values, errors = current.errors - EditorField.TOTP_SECRET - EditorField.TITLE, failed = false)
    }

    private fun startEditing(id: ItemId) {
        val item = unlockedItems().firstOrNull { it.id == id } ?: return
        forgetExisting()
        existingTotp = (item.payload as? Login)?.totp
        existingPayload = item.payload
        existingPhone = item.payload as? PhoneNumber
        val values = DraftValues.of(item.payload) + organizeValues(item)
        val login = item.payload as? Login
        val twoFactor = login?.let { it.twoFactor + if (it.smsTwoFactor) setOf(TwoFactorMethod.SMS) else emptySet() }.orEmpty()
        val hints = login?.recoveryHints.orEmpty().filterNot { it.text.isWiped }.map { hint -> RecoveryHintDraft(hint.kind, hint.text.read { it.concatToString() }) }
        mutableState.value = EditorUiState(
            editing = id,
            type = ItemType.of(item.payload),
            values = values,
            initialValues = values,
            password = feedbackFor(values[EditorField.PASSWORD].orEmpty(), id),
            twoFactor = twoFactor,
            initialTwoFactor = twoFactor,
            recoveryHints = hints,
            initialRecoveryHints = hints,
            recoveryCandidates = recoveryCandidates(id, emptyList()),
            signInCandidates = signInCandidates(id, emptyList()),
        )
        if (login != null) loadRecoveryLinks(id)
    }

    private fun changeType(type: ItemType) {
        val current = mutableState.value
        if (current.editing != null) return
        val kept = current.values.filterKeys { type in it.types }
        mutableState.value = current.copy(
            type = type,
            values = kept,
            errors = emptyMap(),
            focused = null,
            suggestions = emptyList(),
            password = feedbackFor(kept[EditorField.PASSWORD].orEmpty(), null),
        )
    }

    private fun checkAliases() {
        val service = aliases ?: return
        viewModelScope.launch {
            val available = attempt { service.setup() != null }.getOrElse { false }
            mutableState.value = mutableState.value.copy(aliasAvailable = available)
        }
    }

    private fun generateAlias() {
        val service = aliases ?: return
        if (mutableState.value.aliasBusy || mutableState.value.type != ItemType.LOGIN) return
        mutableState.value = mutableState.value.copy(aliasBusy = true, aliasError = null)
        viewModelScope.launch {
            val error = attempt {
                val alias = service.create()
                apply(mapOf(EditorField.USERNAME to alias))
                null
            }.getOrElse { error ->
                when (error) {
                    is EmailAliasException.InvalidKey -> AliasError.INVALID_KEY
                    is EmailAliasException.Unavailable -> AliasError.UNAVAILABLE
                    else -> AliasError.REFUSED
                }
            }
            mutableState.value = mutableState.value.copy(aliasBusy = false, aliasError = error)
        }
    }

    private fun generatePassword() {
        val generated = passwords.generate()
        val text = generated.secret.read { it.concatToString() }
        generated.secret.wipe()
        apply(mapOf(EditorField.PASSWORD to text))
    }

    private fun save() {
        val current = mutableState.value
        if (current.saving) return
        val result = ItemDraft(
            current.type,
            current.values,
            existingTotp,
            existingPayload.takeIf { current.editing != null },
            time.nowMillis(),
            ::isValidTotpSecret,
            existingPhone.takeIf { current.editing != null },
            current.twoFactor,
            current.recoveryHints,
        ).build()
        val payload = result.payload
        if (payload == null) {
            mutableState.value = current.copy(errors = result.errors)
            return
        }
        mutableState.value = current.copy(saving = true, errors = emptyMap(), failed = false)
        viewModelScope.launch {
            attempt {
                val editing = current.editing
                val tags = ItemTags.parse(current.valueOf(EditorField.TAGS))
                val status = statusOf(current)
                val saved = if (editing == null) session.addItem(payload, tags, status) else session.updateItem(editing, payload, tags, status)
                if (current.hasRecovery && !storeRecoveryLinks(saved.id, current)) return@launch
                mutableState.value = mutableState.value.copy(saving = false, saved = saved.id)
            }.onFailure { mutableState.value = mutableState.value.copy(saving = false, failed = true) }
        }
    }

    private suspend fun storeRecoveryLinks(id: ItemId, saved: EditorUiState): Boolean =
        attempt { saveLinks(id, saved.initialRecoveryLinks + saved.initialSignInLinks, saved.recoveryLinks + saved.signInLinks) }
            .onFailure { mutableState.value = mutableState.value.copy(saving = false, failed = true, editing = id) }
            .isSuccess

    private fun organizeValues(item: Item): Map<EditorField, String> = buildMap {
        if (item.tags.isNotEmpty()) put(EditorField.TAGS, ItemTags.format(item.tags))
        if (item.status != ItemStatus.ACTIVE) put(EditorField.STATUS, item.status.name)
    }

    private fun statusOf(state: EditorUiState): ItemStatus =
        ItemStatus.entries.firstOrNull { it.name == state.valueOf(EditorField.STATUS) } ?: ItemStatus.ACTIVE

    private fun isValidTotpSecret(text: String): Boolean {
        val candidate = Totp(Secret.fromText(text))
        return try {
            totp.code(candidate, 0)
            true
        } catch (error: InvalidTotpSecretException) {
            false
        } finally {
            candidate.secret.wipe()
        }
    }

    private companion object {
        const val MAX_CARD_DIGITS = 19
        const val MAX_PORT_DIGITS = 5
        const val MAX_RENEWAL_DIGITS = 4
        const val MAX_PRICE_CHARACTERS = 13
        const val LEAP_YEAR = 2000
        val RECOVERY_TYPE_ORDER = listOf(ItemType.EMAIL, ItemType.PHONE, ItemType.RECOVERY_CODES, ItemType.LOGIN)
        val SIGN_IN_TYPES = listOf(ItemType.LOGIN, ItemType.EMAIL)
    }
}
