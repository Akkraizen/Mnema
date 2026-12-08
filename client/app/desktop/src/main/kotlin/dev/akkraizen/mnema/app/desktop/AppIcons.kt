package dev.akkraizen.mnema.app.desktop

import java.awt.Image
import java.awt.image.BaseMultiResolutionImage
import javax.imageio.ImageIO

internal object AppIcons {
    private val sizes = listOf(16, 20, 24, 32, 40, 48, 64, 128, 256)

    val variants: List<Image> by lazy { sizes.mapNotNull(::load) }

    fun trayImage(): Image? = variants.takeIf { it.isNotEmpty() }?.let { BaseMultiResolutionImage(*it.toTypedArray()) }

    private fun load(size: Int): Image? =
        AppIcons::class.java.getResourceAsStream("/icons/mnema-$size.png")?.use { ImageIO.read(it) }
}
