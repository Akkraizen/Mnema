package dev.akkraizen.mnema.core.sync

import dev.akkraizen.mnema.core.common.MnemaException

sealed class SyncException(message: String) : MnemaException(message) {
    class Unreachable : SyncException("the server could not be reached")

    class Unauthorized : SyncException("the server refused the credentials")

    class Forbidden : SyncException("the server refused the setup token")

    class AlreadySetUp : SyncException("the server already holds a vault")

    class NotSetUp : SyncException("the server holds no vault yet")

    class StaleHeader : SyncException("the vault header changed on the server")

    class Rejected : SyncException("the server sent an invalid response")

    class PasswordRequired : SyncException("unlock with the master password to sign in")

    class VaultExists : SyncException("this device already holds a vault")

    class NotConnected : SyncException("sync is not set up")

    class SecondFactorRequired : SyncException("the server asks for a one-time code")

    class SecondFactorInvalid : SyncException("the server refused the one-time code")
}
