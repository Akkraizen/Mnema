package dev.akkraizen.mnema.ui.components

import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.DrawableResource

internal val ItemType.icon: DrawableResource
    get() = when (this) {
        ItemType.LOGIN -> Res.drawable.ic_key_fill
        ItemType.CARD -> Res.drawable.ic_credit_card_fill
        ItemType.NOTE -> Res.drawable.ic_sticky_note_2_fill
        ItemType.IDENTITY -> Res.drawable.ic_badge_fill
        ItemType.DOCUMENT -> Res.drawable.ic_id_document_fill
        ItemType.PHONE -> Res.drawable.ic_mobile_fill
        ItemType.EMAIL -> Res.drawable.ic_mail_fill
        ItemType.RECOVERY_CODES -> Res.drawable.ic_pin_fill
        ItemType.SERVER -> Res.drawable.ic_dns_fill
        ItemType.LICENSE -> Res.drawable.ic_license_fill
    }

@Composable
internal fun ItemType.badgeShape(): Shape = when (this) {
    ItemType.LOGIN -> MaterialShapes.Cookie9Sided.toShape()
    ItemType.CARD -> MaterialShapes.Square.toShape()
    ItemType.NOTE -> MaterialShapes.Slanted.toShape()
    ItemType.IDENTITY -> MaterialShapes.Arch.toShape()
    ItemType.DOCUMENT -> MaterialShapes.ClamShell.toShape()
    ItemType.PHONE -> MaterialShapes.Cookie6Sided.toShape()
    ItemType.EMAIL -> MaterialShapes.Clover4Leaf.toShape()
    ItemType.RECOVERY_CODES -> MaterialShapes.Sunny.toShape()
    ItemType.SERVER -> MaterialShapes.Cookie4Sided.toShape()
    ItemType.LICENSE -> MaterialShapes.Gem.toShape()
}
