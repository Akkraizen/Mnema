package dev.akkraizen.mnema.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class TwoFactorMethod(val deviceBound: Boolean, val phoneBound: Boolean) {
    @SerialName("authenticator")
    AUTHENTICATOR(deviceBound = true, phoneBound = false),

    @SerialName("sms")
    SMS(deviceBound = false, phoneBound = true),

    @SerialName("email_code")
    EMAIL_CODE(deviceBound = false, phoneBound = false),

    @SerialName("phone_call")
    PHONE_CALL(deviceBound = false, phoneBound = true),

    @SerialName("security_key")
    SECURITY_KEY(deviceBound = true, phoneBound = false),

    @SerialName("passkey")
    PASSKEY(deviceBound = true, phoneBound = false),

    @SerialName("app_prompt")
    APP_PROMPT(deviceBound = true, phoneBound = false),

    @SerialName("backup_codes")
    BACKUP_CODES(deviceBound = false, phoneBound = false),
}
