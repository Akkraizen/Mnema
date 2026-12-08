package dev.akkraizen.mnema.shared.protocol

object ProtocolLimits {
    const val MAX_CHANGES_PER_PUSH = 500
    const val MAX_PULL_RECORDS = 1000
    const val MAX_DEVICE_NAME_LENGTH = 100
    const val MAX_ATTACHMENT_BYTES = 10 * 1024 * 1024 + 1024
    const val MAX_ATTACHMENTS = 2000
}
