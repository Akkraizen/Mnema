package dev.akkraizen.mnema.ui.main

internal enum class Destination {
    LIST,
    DETAIL,
    EDITOR,
    GENERATOR,
    SETTINGS,
    GRAPH,
    AUDIT,
    SYNC,
    EXPIRY,
    TELEGRAM,
    WORKFLOWS,
    TRANSFER,
    BROWSERS,
    EMAIL_ALIASES,
    SSH_AGENT,
    ROTATION_POLICIES,
    TRAVEL_MODE,
    TRASH,
    ;

    val tool: Destination?
        get() = when (this) {
            LIST, DETAIL, EDITOR -> null
            SYNC, TRANSFER, BROWSERS, EMAIL_ALIASES, SSH_AGENT, ROTATION_POLICIES, TRAVEL_MODE -> SETTINGS
            else -> this
        }
}
