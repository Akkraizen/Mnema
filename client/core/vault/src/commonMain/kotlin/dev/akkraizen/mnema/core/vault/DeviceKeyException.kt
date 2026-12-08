package dev.akkraizen.mnema.core.vault

import dev.akkraizen.mnema.core.common.MnemaException

sealed class DeviceKeyException(message: String) : MnemaException(message) {
    class Cancelled : DeviceKeyException("Device authentication was cancelled")

    class Invalidated : DeviceKeyException("The device key is no longer valid")

    class Unavailable : DeviceKeyException("Device authentication is not available")

    class Failed(reason: String) : DeviceKeyException("Device authentication failed: $reason")
}
