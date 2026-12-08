package dev.akkraizen.mnema.shared.protocol

object ProtocolPaths {
    const val PRELOGIN = "/v1/prelogin"
    const val SETUP = "/v1/setup"
    const val SESSIONS = "/v1/sessions"
    const val CURRENT_SESSION = "/v1/sessions/current"
    const val DEVICES = "/v1/devices"
    const val HEADER = "/v1/header"
    const val RECORDS = "/v1/records"
    const val REMINDERS = "/v1/reminders"
    const val ATTACHMENTS = "/v1/attachments"
    const val SECOND_FACTOR = "/v1/second-factor"
    const val SECOND_FACTOR_CONFIRMATION = "/v1/second-factor/confirmation"
    const val SECOND_FACTOR_REMOVAL = "/v1/second-factor/removal"
    const val SINCE = "since"

    fun device(id: String): String = "$DEVICES/$id"

    fun deviceApproval(id: String): String = "$DEVICES/$id/approval"

    fun reminder(id: String): String = "$REMINDERS/$id"

    fun attachment(id: String): String = "$ATTACHMENTS/$id"
}
