package dev.akkraizen.mnema.presentation.rotation

import dev.akkraizen.mnema.core.common.TextSearch
import dev.akkraizen.mnema.core.rotation.ActiveTelegramSession
import dev.akkraizen.mnema.core.rotation.TelegramAuthState

data class TelegramUiState(
    val accounts: List<TelegramAccountView> = emptyList(),
    val selected: TelegramAccountView? = null,
    val choices: List<AccountChoice> = emptyList(),
    val telegramSupported: Boolean = false,
    val telegramConfigured: Boolean = false,
    val connection: TelegramAuthState? = null,
    val sessions: List<ActiveTelegramSession>? = null,
    val busy: Boolean = false,
    val error: TelegramError? = null,
    val query: String = "",
    val choiceQuery: String = "",
) {
    val shownAccounts: List<TelegramAccountView>
        get() = accounts.filter { TextSearch.matches(query, it.account, it.phone, it.number, it.previousNumber) }

    val newChoices: List<AccountChoice>
        get() {
            val known = accounts.mapTo(mutableSetOf()) { it.accountId }
            return choices.filter { it.id !in known }
        }

    val shownChoices: List<AccountChoice>
        get() = newChoices.filter { TextSearch.matches(choiceQuery, it.title, it.detail) }
}
