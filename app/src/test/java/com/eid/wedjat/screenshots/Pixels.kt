package com.eid.wedjat.screenshots

import java.awt.BasicStroke
import java.awt.Color as AwtColor
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A pixel rectangle, top-left inclusive, bottom-right exclusive. */
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val area: Int get() = max(0, width) * max(0, height)
    fun intersects(other: Box): Boolean =
        left < other.right && other.left < right && top < other.bottom && other.top < bottom
    fun intersection(other: Box): Box =
        Box(max(left, other.left), max(top, other.top), min(right, other.right), min(bottom, other.bottom))
    fun inDp(density: Float): String = String.format(
        "%.1f,%.1f %.1fx%.1fdp", left / density, top / density, width / density, height / density,
    )
    override fun toString(): String = "[$left,$top .. $right,$bottom]"
}

object Pixels {

    fun load(file: File): BufferedImage =
        ImageIO.read(file) ?: error("not an image: ${file.absolutePath}")

    fun argb(image: BufferedImage): IntArray =
        image.getRGB(0, 0, image.width, image.height, null, 0, image.width)

    /**
     * Where the chrome is: every pixel that differs between the screen with the
     * skin and the same page drawn alone. No colour guessing, so it works whatever
     * the design does with transparency and shadow.
     */
    fun diffMask(withChrome: IntArray, pageOnly: IntArray, tolerance: Int = 8): BooleanArray {
        require(withChrome.size == pageOnly.size) { "captures are different sizes" }
        val mask = BooleanArray(withChrome.size)
        for (i in withChrome.indices) {
            val a = withChrome[i]
            val b = pageOnly[i]
            val d = max(
                max(abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)), abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF))),
                max(abs((a and 0xFF) - (b and 0xFF)), abs(((a ushr 24)) - ((b ushr 24)))),
            )
            if (d > tolerance) mask[i] = true
        }
        return mask
    }

    /** Every pixel of one flat colour (alpha ignored): how a fixture is located in a capture. */
    fun colourMask(argb: IntArray, rgb: Int, tolerance: Int): BooleanArray {
        val mask = BooleanArray(argb.size)
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        for (i in argb.indices) {
            val c = argb[i]
            val d = max(
                abs(((c shr 16) and 0xFF) - r),
                max(abs(((c shr 8) and 0xFF) - g), abs((c and 0xFF) - b)),
            )
            if (d <= tolerance) mask[i] = true
        }
        return mask
    }

    fun count(mask: BooleanArray, width: Int, box: Box): Int {
        var n = 0
        for (y in max(0, box.top) until min(box.bottom, mask.size / width)) {
            val row = y * width
            for (x in max(0, box.left) until min(box.right, width)) if (mask[row + x]) n++
        }
        return n
    }

    /** Connected chrome islands, largest first: each is one drawn element or cluster. */
    fun components(mask: BooleanArray, width: Int, height: Int, minPixels: Int = 120): List<Box> {
        val seen = BooleanArray(mask.size)
        val stack = IntArray(mask.size)
        val out = ArrayList<Box>()
        for (start in mask.indices) {
            if (!mask[start] || seen[start]) continue
            var sp = 0
            stack[sp++] = start
            seen[start] = true
            var minX = width; var maxX = -1; var minY = height; var maxY = -1; var n = 0
            while (sp > 0) {
                val p = stack[--sp]
                val x = p % width
                val y = p / width
                n++
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                if (x > 0 && mask[p - 1] && !seen[p - 1]) { seen[p - 1] = true; stack[sp++] = p - 1 }
                if (x < width - 1 && mask[p + 1] && !seen[p + 1]) { seen[p + 1] = true; stack[sp++] = p + 1 }
                if (y > 0 && mask[p - width] && !seen[p - width]) { seen[p - width] = true; stack[sp++] = p - width }
                if (y < height - 1 && mask[p + width] && !seen[p + width]) { seen[p + width] = true; stack[sp++] = p + width }
            }
            if (n >= minPixels) out += Box(minX, minY, maxX + 1, maxY + 1)
        }
        return out.sortedByDescending { it.area }
    }

    /**
     * The capture, with chrome painted red and the rects under test outlined, so a
     * person can see in one look what the numbers are talking about.
     */
    fun overlay(
        full: BufferedImage,
        mask: BooleanArray,
        guides: List<Pair<Box, AwtColor>>,
        islands: List<Box>,
        out: File,
    ) {
        val w = full.width
        val h = full.height
        val pixels = argb(full)
        for (i in pixels.indices) {
            if (!mask[i]) continue
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            pixels[i] = (0xFF shl 24) or
                (((r * 45 + 255 * 55) / 100) shl 16) or
                (((g * 45) / 100) shl 8) or
                ((b * 45) / 100)
        }
        val image = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        image.setRGB(0, 0, w, h, pixels, 0, w)
        val g2 = image.createGraphics()
        g2.stroke = BasicStroke(3f)
        for ((box, colour) in guides) {
            g2.color = colour
            g2.drawRect(box.left, box.top, max(1, box.width - 1), max(1, box.height - 1))
        }
        g2.stroke = BasicStroke(1.5f)
        g2.color = AwtColor(255, 40, 40)
        for (island in islands) g2.drawRect(island.left, island.top, max(1, island.width - 1), max(1, island.height - 1))
        g2.dispose()
        out.parentFile?.mkdirs()
        ImageIO.write(image, "png", out)
    }
}
