package dev.akkraizen.mnema.core.rotation

enum class TelegramAuthState {
    STARTING,
    WAIT_PHONE,
    WAIT_CODE,
    WAIT_PASSWORD,
    READY,
    CLOSED,
}
