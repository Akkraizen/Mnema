package dev.akkraizen.mnema.app.desktop

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import java.awt.GraphicsDevice
import java.awt.GraphicsEnvironment
import java.awt.MouseInfo
import java.awt.Rectangle
import java.awt.Toolkit

internal object Screens {
    fun pointer(): IntOffset? = MouseInfo.getPointerInfo()?.location?.let { IntOffset(it.x, it.y) }

    fun boundsAt(point: IntOffset?): IntRect = deviceAt(point).defaultConfiguration.bounds.toIntRect()

    fun usableAreaAt(point: IntOffset): IntRect {
        val configuration = deviceAt(point).defaultConfiguration
        val bounds = configuration.bounds
        val insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration)
        return IntRect(
            left = bounds.x + insets.left,
            top = bounds.y + insets.top,
            right = bounds.x + bounds.width - insets.right,
            bottom = bounds.y + bounds.height - insets.bottom,
        )
    }

    private fun deviceAt(point: IntOffset?): GraphicsDevice {
        val environment = GraphicsEnvironment.getLocalGraphicsEnvironment()
        return environment.screenDevices.firstOrNull { point != null && it.defaultConfiguration.bounds.contains(point.x, point.y) }
            ?: environment.defaultScreenDevice
    }

    private fun Rectangle.toIntRect(): IntRect = IntRect(x, y, x + width, y + height)
}
