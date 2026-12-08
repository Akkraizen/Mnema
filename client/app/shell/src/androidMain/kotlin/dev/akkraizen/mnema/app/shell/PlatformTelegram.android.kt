package dev.akkraizen.mnema.app.shell

import dev.akkraizen.mnema.core.rotation.TelegramGateway
import dev.akkraizen.mnema.infra.telegram.UnsupportedTelegramGateway

actual fun platformTelegramGateway(): TelegramGateway = UnsupportedTelegramGateway
