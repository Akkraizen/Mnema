package dev.akkraizen.mnema.server.vault.data

import org.jetbrains.exposed.v1.core.Table

internal object AccountTable : Table("account") {
    val id = short("id")
    val authHash = varchar("auth_hash", 255)
    val salt = binary("salt")
    val opsLimit = long("ops_limit")
    val memLimit = long("mem_limit")
    val header = binary("header")
    val headerRevision = long("header_revision")
    val revision = long("revision")
    val purgedThrough = long("purged_through")
    override val primaryKey = PrimaryKey(id)
}

internal object DeviceTable : Table("device") {
    val id = varchar("id", 64)
    val name = varchar("name", 100)
    val approved = bool("approved")
    val createdAt = long("created_at")
    val lastSeenAt = long("last_seen_at")
    override val primaryKey = PrimaryKey(id)
}

internal object SessionTable : Table("device_session") {
    val tokenDigest = varchar("token_digest", 128)
    val deviceId = varchar("device_id", 64)
    val createdAt = long("created_at")
    override val primaryKey = PrimaryKey(tokenDigest)
}

internal object ReminderTable : Table("reminder") {
    val id = varchar("id", 64)
    val dueAt = long("due_at")
    val sentAt = long("sent_at").nullable()
    override val primaryKey = PrimaryKey(id)
}

internal object RecordTable : Table("vault_record") {
    val id = varchar("id", 64)
    val kind = integer("kind")
    val version = long("version")
    val revision = long("revision")
    val deleted = bool("deleted")
    val payload = binary("payload").nullable()
    val updatedAt = long("updated_at")
    override val primaryKey = PrimaryKey(id)
}

internal object SecondFactorTable : Table("second_factor") {
    val id = short("id")
    val secret = binary("secret")
    val enabled = bool("enabled")
    val lastUsedStep = long("last_used_step")
    override val primaryKey = PrimaryKey(id)
}

internal object AttachmentTable : Table("attachment") {
    val id = varchar("id", 64)
    val content = binary("content")
    val size = integer("size")
    val updatedAt = long("updated_at")
    override val primaryKey = PrimaryKey(id)
}
