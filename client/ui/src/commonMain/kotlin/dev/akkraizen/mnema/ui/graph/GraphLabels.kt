package dev.akkraizen.mnema.ui.graph

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import dev.akkraizen.mnema.core.graph.EdgeType
import dev.akkraizen.mnema.core.model.ItemType
import dev.akkraizen.mnema.ui.components.colors
import dev.akkraizen.mnema.ui.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

internal val EdgeType.label: StringResource
    get() = when (this) {
        EdgeType.RECOVERS_WITH -> Res.string.edge_recovers_with
        EdgeType.SIGNS_IN_WITH -> Res.string.edge_signs_in_with
        EdgeType.USES_NUMBER -> Res.string.edge_uses_number
        EdgeType.USES_EMAIL -> Res.string.edge_uses_email
        EdgeType.FORWARDS_TO -> Res.string.edge_forwards_to
    }

internal val EdgeType.icon: DrawableResource
    get() = when (this) {
        EdgeType.RECOVERS_WITH -> Res.drawable.ic_lock_reset
        EdgeType.SIGNS_IN_WITH -> Res.drawable.ic_login
        EdgeType.USES_NUMBER -> Res.drawable.ic_call
        EdgeType.USES_EMAIL -> Res.drawable.ic_alternate_email
        EdgeType.FORWARDS_TO -> Res.drawable.ic_forward_to_inbox
    }

@Composable
internal fun EdgeType.color(): Color = when (this) {
    EdgeType.RECOVERS_WITH -> MaterialTheme.colorScheme.tertiary
    EdgeType.SIGNS_IN_WITH -> MaterialTheme.colorScheme.primary
    EdgeType.USES_NUMBER -> ItemType.PHONE.colors().accent
    EdgeType.USES_EMAIL -> ItemType.EMAIL.colors().accent
    EdgeType.FORWARDS_TO -> ItemType.IDENTITY.colors().accent
}
