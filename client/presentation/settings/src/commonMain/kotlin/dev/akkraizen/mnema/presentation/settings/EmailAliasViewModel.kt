package dev.akkraizen.mnema.presentation.settings

import dev.akkraizen.mnema.core.common.attempt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.akkraizen.mnema.core.rotation.EmailAliasException
import dev.akkraizen.mnema.core.rotation.EmailAliasSetup
import dev.akkraizen.mnema.core.rotation.EmailAliases
import dev.akkraizen.mnema.core.vault.VaultSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class EmailAliasViewModel(private val session: VaultSession, private val aliases: EmailAliases) : ViewModel() {
    private val mutableState = MutableStateFlow(EmailAliasUiState())

    val state: StateFlow<EmailAliasUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch { mutableState.update { it.copy(setup = currentSetup()) } }
    }

    fun onIntent(intent: EmailAliasIntent) {
        session.recordActivity()
        when (intent) {
            is EmailAliasIntent.Configure -> run {
                intent.apiKey.use { key ->
                    if (key.read { it.all(Char::isWhitespace) }) throw EmailAliasException.InvalidKey()
                    aliases.configure(intent.service, key, intent.domain)
                }
            }
            EmailAliasIntent.Remove -> run { aliases.remove() }
            EmailAliasIntent.DismissError -> mutableState.update { it.copy(error = null) }
        }
    }

    private fun run(block: suspend () -> Unit) {
        mutableState.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val error = attempt {
                block()
                null
            }.getOrElse { error ->
                when (error) {
                    is EmailAliasException.InvalidKey -> EmailAliasSetupError.INVALID_KEY
                    is EmailAliasException.Unavailable -> EmailAliasSetupError.UNAVAILABLE
                    is IllegalArgumentException -> EmailAliasSetupError.INVALID_DOMAIN
                    else -> EmailAliasSetupError.FAILED
                }
            }
            val setup = currentSetup()
            mutableState.update { it.copy(busy = false, error = error, setup = setup) }
        }
    }

    private suspend fun currentSetup(): EmailAliasSetup? = attempt { aliases.setup() }.getOrNull()
}
