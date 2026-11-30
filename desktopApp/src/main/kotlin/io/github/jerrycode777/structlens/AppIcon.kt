package io.github.jerrycode777.structlens

import java.awt.BasicStroke
import java.awt.Color
import java.awt.RenderingHints
import java.awt.Taskbar
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage

private const val DEFAULT_ICON_SIZE = 512
private const val MARK_UNITS = 28.0
private val Ink = Color(0x0B1B33)
private val FrameBlue = Color(0x8FB0FF)

/**
 * The StructLens mark (a ring holding a two-storey frame) on an ink tile, drawn in code so the
 * desktop launcher needs no image file. Same geometry as `BrandMark` in the shared design system.
 * The installer icons in `desktopApp/packaging` were rendered from this function.
 */
internal fun createAppIcon(size: Int = DEFAULT_ICON_SIZE): BufferedImage {
    val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val graphics = image.createGraphics()
    graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)

    val margin = size * 0.09
    val tile = size - 2 * margin
    graphics.color = Ink
    graphics.fill(RoundRectangle2D.Double(margin, margin, tile, tile, tile * 0.44, tile * 0.44))

    // The 28-unit mark is scaled to fill 62 % of the tile and centred.
    val unit = tile * 0.62 / MARK_UNITS
    val origin = (size - MARK_UNITS * unit) / 2

    fun at(value: Double) = origin + value * unit

    graphics.color = Color.WHITE
    graphics.stroke = BasicStroke((1.5 * unit).toFloat())
    graphics.draw(Ellipse2D.Double(at(1.5), at(1.5), 25 * unit, 25 * unit))

    graphics.color = FrameBlue
    graphics.stroke = BasicStroke((1.8 * unit).toFloat(), BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER)
    val frame =
        Path2D.Double().apply {
            moveTo(at(8.5), at(20.0))
            lineTo(at(8.5), at(9.5))
            lineTo(at(19.5), at(9.5))
            lineTo(at(19.5), at(20.0))
            moveTo(at(8.5), at(14.5))
            lineTo(at(19.5), at(14.5))
        }
    graphics.draw(frame)
    graphics.dispose()
    return image
}

/** Sets the dock or taskbar icon where the platform supports it (macOS dock, some Linux desktops). */
internal fun applyTaskbarIcon(icon: BufferedImage) {
    if (!Taskbar.isTaskbarSupported()) return
    val taskbar = Taskbar.getTaskbar()
    if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) taskbar.iconImage = icon
}
