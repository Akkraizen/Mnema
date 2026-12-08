package dev.akkraizen.mnema.core.rotation

import dev.akkraizen.mnema.core.crypto.RecordId
import dev.akkraizen.mnema.core.model.ItemId
import dev.akkraizen.mnema.core.model.Secret

class PasswordChange(
    val id: RecordId,
    val itemId: ItemId,
    val pendingPassword: Secret,
    val step: PasswordChangeStep,
    val startedAtMillis: Long,
    val updatedAtMillis: Long,
) {
    override fun toString(): String = "PasswordChange(id=$id, step=$step)"
}
