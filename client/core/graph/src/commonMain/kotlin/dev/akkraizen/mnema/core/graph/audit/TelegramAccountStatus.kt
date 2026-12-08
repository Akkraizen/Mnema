package dev.akkraizen.mnema.core.graph.audit

import dev.akkraizen.mnema.core.model.ItemId

data class TelegramAccountStatus(val accountId: ItemId, val numberId: ItemId?, val hasCloudPassword: Boolean?)
