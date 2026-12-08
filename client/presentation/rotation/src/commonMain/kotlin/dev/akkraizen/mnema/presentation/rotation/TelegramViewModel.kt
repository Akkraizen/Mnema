package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.common.ignoring
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.common.CalendarDate
import dev.akkraizen.mnema.core.common.TimeProvider
import dev.akkraizen.mnema.core.model.Item
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.Login
import dev.akkraizen.mnema.core.model.PhoneNumber
import dev.akkraizen.mnema.core.rotation.ActiveTelegramSession
import dev.akkraizen.mnema.core.rotation.ExpiryTracker
import dev.akkraizen.mnema.core.rotation.TelegramAccountException
import dev.akkraizen.mnema.core.rotation.TelegramAccounts
import dev.akkraizen.mnema.core.rotation.TelegramAuthState
import dev.akkraizen.mnema.core.rotation.TelegramConnection
import dev.akkraizen.mnema.core.rotation.TelegramException
import dev.akkraizen.mnema.core.rotation.TelegramNumbers
import dev.akkraizen.mnema.core.rotation.TrackedNumber
import dev.akkraizen.mnema.core.vault.VaultException
import dev.akkraizen.mnema.core.vault.VaultSession
import dev.akkraizen.mnema.core.vault.VaultState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TelegramViewModel(
    private val session: VaultSession,
    private val numbers: TelegramNumbers,
    private val telegram: TelegramAccounts,
    private val time: TimeProvider,
) : ViewModel() {
    private val mutableState = MutableStateFlow(TelegramUiState(telegramSupported = telegram.isSupported))
    private var selectedId: ItemId? = null
    private var connection: TelegramConnection? = null
    private var connectedAccount: ItemId? = null
    private var connectionJob: Job? = null

    val state: StateFlow<TelegramUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch { session.state.collect { refresh() } }
    }

    fun onIntent(intent: TelegramIntent) {
        when (intent) {
            is TelegramIntent.Select -> run {
                if (intent.accountId != selectedId) disconnect()
                selectedId = intent.accountId
                mutableState.update { it.copy(selected = null) }
                refresh()
            }
            is TelegramIntent.ConfigureApi -> run {
                val apiId = intent.apiId.trim().toIntOrNull()
                if (apiId == null || apiId <= 0 || intent.apiHash.read { it.isEmpty() }) {
                    intent.apiHash.wipe()
                    throw InvalidApi()
                }
                intent.apiHash.use { telegram.configure(apiId, it) }
                refresh()
            }
            is TelegramIntent.Connect -> run {
                intent.masterPassword.use { session.reauthenticate(it) }
                val accountId = selectedId ?: throw TelegramAccountException()
                disconnect()
                val opened = telegram.connect(accountId)
                connection = opened
                connectedAccount = accountId
                connectionJob = viewModelScope.launch {
                    opened.state.collect { auth ->
                        mutableState.update { it.copy(connection = auth) }
                        if (auth == TelegramAuthState.READY) perform { check(opened, accountId) }
                    }
                }
            }
            is TelegramIntent.SubmitPhone -> withConnection { it.submitPhone(intent.phone) }
            is TelegramIntent.SubmitLoginCode -> withConnection { it.submitCode(intent.code) }
            is TelegramIntent.SubmitTelegramPassword -> withConnection { connection -> intent.password.use { connection.submitPassword(it) } }
            TelegramIntent.CheckNumber -> withConnection { connection -> check(connection, connectedAccount ?: throw TelegramAccountException()) }
            TelegramIntent.ReleasePrevious -> run {
                numbers.releasePrevious(selectedId ?: throw TelegramAccountException())
                refresh()
            }
            TelegramIntent.LoadSessions -> withConnection { connection -> loadSessions(connection) }
            is TelegramIntent.TerminateSession -> withConnection { connection ->
                val target = mutableState.value.sessions?.firstOrNull { it.id == intent.id }
                if (target == null || target.current) throw TelegramException.Failed(0)
                connection.terminateSession(intent.id)
                loadSessions(connection)
            }
            TelegramIntent.Disconnect -> run { disconnect() }
            TelegramIntent.DismissError -> mutableState.update { it.copy(error = null) }
            is TelegramIntent.Search -> mutableState.update { it.copy(query = intent.query) }
            is TelegramIntent.SearchChoices -> mutableState.update { it.copy(choiceQuery = intent.query) }
        }
    }

    private suspend fun check(connection: TelegramConnection, accountId: ItemId) {
        numbers.check(accountId, connection)
        refresh()
    }

    private fun withConnection(action: suspend (TelegramConnection) -> Unit) = run { action(requireConnection()) }

    private fun requireConnection(): TelegramConnection = connection ?: throw TelegramException.Failed(0)

    private suspend fun loadSessions(connection: TelegramConnection) {
        val sessions = connection.activeSessions().sortedWith(compareByDescending<ActiveTelegramSession> { it.current }.thenByDescending { it.lastActiveAtMillis })
        mutableState.update { it.copy(sessions = sessions) }
    }

    private suspend fun disconnect() {
        val current = connection ?: return
        val account = connectedAccount ?: return
        connection = null
        connectedAccount = null
        connectionJob?.cancel()
        mutableState.update { it.copy(connection = null, sessions = null) }
        telegram.disconnect(account, current)
    }

    private suspend fun refresh() {
        val unlocked = session.state.value as? VaultState.Unlocked ?: return
        val byId = unlocked.items.associateBy { it.id }
        val logins = unlocked.items.filter { it.payload is Login }
        val tracked = numbers.tracked().associateBy { it.accountId }
        val known = (tracked.keys + telegram.sessionAccounts() + listOfNotNull(selectedId)).filter { byId[it]?.payload is Login }.distinct()
        val views = known.map { id -> view(byId.getValue(id), tracked[id], byId) }.sortedBy { it.account.lowercase() }
        mutableState.update {
            it.copy(
                accounts = views,
                selected = views.firstOrNull { view -> view.accountId == selectedId },
                choices = logins.map { item -> AccountChoice(item.id, item.payload.title, (item.payload as Login).username) }.sortedBy { choice -> choice.title.lowercase() },
                telegramConfigured = telegram.isConfigured(),
            )
        }
    }

    private fun view(account: Item, tracked: TrackedNumber?, items: Map<ItemId, Item>): TelegramAccountView {
        val base = TelegramAccountView(accountId = account.id, account = account.payload.title)
        if (tracked == null) return base
        val number = tracked.numberId?.let { items[it] }?.takeIf { it.payload is PhoneNumber }
        val entry = number?.let { ExpiryTracker.entries(listOf(it), time.nowMillis()).firstOrNull() }
        val previous = tracked.previousNumberId?.let { items[it]?.payload as? PhoneNumber }
        return base.copy(
            phone = "+" + tracked.phone,
            number = number?.payload?.title,
            term = when {
                number == null -> TelegramNumberTerm.NOT_IN_VAULT
                entry == null -> TelegramNumberTerm.NO_EXPIRY
                else -> TelegramNumberTerm.RENTED
            },
            expiresOn = entry?.date,
            daysLeft = entry?.daysLeft,
            checkedOn = CalendarDate.fromEpochMillisUtc(tracked.checkedAtMillis),
            changedOn = tracked.changedAtMillis?.let(CalendarDate::fromEpochMillisUtc),
            previousNumber = previous?.let { "${it.title} · ${it.number}" },
            security = tracked.security,
        )
    }

    private fun run(block: suspend () -> Unit) {
        if (mutableState.value.busy) return
        perform(block)
    }

    private fun perform(block: suspend () -> Unit) {
        mutableState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val error = try {
                block()
                null
            } catch (error: InvalidApi) {
                TelegramError.INVALID_API
            } catch (error: VaultException.WrongPassword) {
                TelegramError.WRONG_MASTER_PASSWORD
            } catch (error: TelegramAccountException) {
                TelegramError.INVALID_ACCOUNT
            } catch (error: TelegramException) {
                when (error) {
                    is TelegramException.Unsupported -> TelegramError.TELEGRAM_UNSUPPORTED
                    is TelegramException.NotConfigured -> TelegramError.TELEGRAM_NOT_CONFIGURED
                    is TelegramException.InvalidCode -> TelegramError.INVALID_CODE
                    is TelegramException.InvalidPassword -> TelegramError.INVALID_PASSWORD
                    is TelegramException.Failed -> TelegramError.TELEGRAM_FAILED
                }
            }
            if (error != null) refresh()
            mutableState.update { it.copy(busy = false, error = error) }
        }
    }

    override fun onCleared() {
        val current = connection ?: return
        val account = connectedAccount ?: return
        connection = null
        CoroutineScope(Dispatchers.Default).launch {
            ignoring(Exception::class) { telegram.disconnect(account, current) }
        }
    }

    private class InvalidApi : Exception()
}
