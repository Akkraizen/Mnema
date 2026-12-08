package dev.akkraizen.mnema.app.shell

import dev.akkraizen.mnema.core.rotation.TelegramGateway
import dev.akkraizen.mnema.infra.telegram.TdlightTelegramGateway

actual fun platformTelegramGateway(): TelegramGateway = TdlightTelegramGateway()
