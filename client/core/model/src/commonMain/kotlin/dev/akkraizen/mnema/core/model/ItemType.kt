package dev.akkraizen.mnema.core.model

enum class ItemType {
    LOGIN,
    CARD,
    NOTE,
    IDENTITY,
    DOCUMENT,
    PHONE,
    EMAIL,
    RECOVERY_CODES,
    SERVER,
    LICENSE,
    ;

    companion object {
        fun of(payload: ItemPayload): ItemType = when (payload) {
            is Login -> LOGIN
            is Card -> CARD
            is SecureNote -> NOTE
            is Identity -> IDENTITY
            is IdentityDocument -> DOCUMENT
            is PhoneNumber -> PHONE
            is EmailAddress -> EMAIL
            is RecoveryCodes -> RECOVERY_CODES
            is Server -> SERVER
            is License -> LICENSE
        }
    }
}
