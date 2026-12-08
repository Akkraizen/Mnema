package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.MnemaException

sealed class VaultException(message: String) : MnemaException(message) {
    class WrongPassword : VaultException("The master password is wrong")

    class WrongRecoveryKey : VaultException("The recovery key is wrong")

    class NotUnlocked : VaultException("The vault is locked")

    class AlreadyExists : VaultException("A vault already exists")

    class NoVault : VaultException("No vault has been created")

    class ItemNotFound(val id: String) : VaultException("Item $id does not exist")

    class Corrupted(reason: String) : VaultException("The vault could not be opened: $reason")

    class DeviceUnlockNotEnabled : VaultException("Device unlock is not enabled")
}
