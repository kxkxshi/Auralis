package com.pradeep.auralis.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils

/** The colours of a share card. With [usesArtwork], blurred cover art shows through the colours. */
data class ShareCardTheme(
    val id: String,
    val topColor: Int,
    val bottomColor: Int,
    val usesArtwork: Boolean = false,
) {
    val textColor: Int
        get() = if ((Color.luminance(topColor) + Color.luminance(bottomColor)) / 2f > 0.35f) {
            0xFF161616.toInt()
        } else {
            Color.WHITE
        }

    companion object {
        val Blur = ShareCardTheme("blur", 0xFF101014.toInt(), 0xFF101014.toInt(), usesArtwork = true)
        val Midnight = ShareCardTheme("midnight", 0xFF23233A.toInt(), 0xFF08080E.toInt())
        val Violet = ShareCardTheme("violet", 0xFF6D3BD1.toInt(), 0xFF2A1466.toInt())
        val Sunset = ShareCardTheme("sunset", 0xFFD9480F.toInt(), 0xFF8A1550.toInt())
        val Ocean = ShareCardTheme("ocean", 0xFF0B6FA4.toInt(), 0xFF0A2E5C.toInt())
        val Forest = ShareCardTheme("forest", 0xFF1F7A4D.toInt(), 0xFF0B3325.toInt())
        val Light = ShareCardTheme("light", 0xFFFFFFFF.toInt(), 0xFFE4E4EC.toInt())

        val presets = listOf(Blur, Midnight, Violet, Sunset, Ocean, Forest, Light)

        /** A theme from the cover's main colour, darkened until white text is readable on it. */
        fun fromCoverColor(color: Int): ShareCardTheme {
            var top = color or 0xFF000000.toInt()
            while (Color.luminance(top) > 0.18f) top = darken(top, 0.9f)
            return ShareCardTheme("cover", top, darken(top, 0.45f))
        }

        private fun darken(color: Int, factor: Float) = Color.rgb(
            (Color.red(color) * factor).toInt(),
            (Color.green(color) * factor).toInt(),
            (Color.blue(color) * factor).toInt(),
        )
    }
}

data class ShareCardContent(
    val title: String,
    val artist: String,
    val lyrics: List<String>,
    val cover: Bitmap?,
    val logo: Bitmap?,
    val appName: String,
)

/** Draws share cards with the platform canvas, so the preview and the shared image are the same picture. */
object ShareCardRenderer {
    private const val CARD_SIZE = 1080
    private const val STORY_HEIGHT = 1920
    private const val STICKER_SIZE = 400
    private const val PADDING = 84f
    private const val LINE_GAP = 0.4f
    private const val BLUR_SIZE = 40
    private const val BLUR_RADIUS = 4
    private const val MAX_ROWS_PER_LINE = 5

    /** A square card. */
    fun renderCard(content: ShareCardContent, theme: ShareCardTheme): Bitmap {
        val bitmap = Bitmap.createBitmap(CARD_SIZE, CARD_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBackground(canvas, CARD_SIZE, CARD_SIZE, content.cover, theme)
        drawContent(canvas, content, theme)
        return bitmap
    }

    /** The card centred on a full-screen 9:16 picture, which is what Snapchat shows without bars. */
    fun renderStory(content: ShareCardContent, theme: ShareCardTheme): Bitmap {
        val bitmap = Bitmap.createBitmap(CARD_SIZE, STORY_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawBackground(canvas, CARD_SIZE, STORY_HEIGHT, content.cover, theme)
        canvas.drawColor(Color.argb(70, 0, 0, 0))

        val card = renderCard(content, theme)
        val margin = 72f
        val side = CARD_SIZE - margin * 2
        val top = (STORY_HEIGHT - side) / 2f
        drawRounded(canvas, card, RectF(margin, top, margin + side, top + side), 56f)
        card.recycle()
        return bitmap
    }

    /** The card with see-through corners, at the size Snapchat asks for in a sticker. */
    fun renderSticker(content: ShareCardContent, theme: ShareCardTheme): Bitmap {
        val card = renderCard(content, theme)
        val small = Bitmap.createScaledBitmap(card, STICKER_SIZE, STICKER_SIZE, true)
        val bitmap = Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
        val side = STICKER_SIZE.toFloat()
        drawRounded(Canvas(bitmap), small, RectF(0f, 0f, side, side), 28f)
        card.recycle()
        small.recycle()
        return bitmap
    }

    private fun drawBackground(canvas: Canvas, width: Int, height: Int, cover: Bitmap?, theme: ShareCardTheme) {
        val art = cover.takeIf { theme.usesArtwork }
        if (art != null) {
            drawCropped(canvas, blur(art), RectF(0f, 0f, width.toFloat(), height.toFloat()))
        }
        val alpha = if (art != null) 0.55f else 1f
        val paint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                withAlpha(theme.topColor, alpha), withAlpha(theme.bottomColor, alpha),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    }

    private fun drawContent(canvas: Canvas, content: ShareCardContent, theme: ShareCardTheme) {
        val secondary = withAlpha(theme.textColor, 0.72f)
        val brandTop = CARD_SIZE - PADDING - 48f
        drawBrand(canvas, content, secondary, brandTop)
        if (content.lyrics.isEmpty()) {
            drawSong(canvas, content, theme, secondary)
        } else {
            drawLyrics(canvas, content, theme, secondary, brandTop)
        }
    }

    private fun drawSong(canvas: Canvas, content: ShareCardContent, theme: ShareCardTheme, secondary: Int) {
        val coverSize = 560f
        val left = (CARD_SIZE - coverSize) / 2f
        drawCover(canvas, content.cover, RectF(left, PADDING, left + coverSize, PADDING + coverSize), 36f, theme)
        val width = (CARD_SIZE - PADDING * 2).toInt()
        val center = Layout.Alignment.ALIGN_CENTER
        val title = textLayout(content.title, 60f, theme.textColor, true, width, 1, center)
        val artist = textLayout(content.artist, 42f, secondary, false, width, 1, center)
        drawLayout(canvas, title, PADDING, 692f)
        drawLayout(canvas, artist, PADDING, 692f + title.height + 8f)
    }

    private fun drawLyrics(
        canvas: Canvas,
        content: ShareCardContent,
        theme: ShareCardTheme,
        secondary: Int,
        brandTop: Float,
    ) {
        val coverSize = 132f
        drawCover(canvas, content.cover, RectF(PADDING, PADDING, PADDING + coverSize, PADDING + coverSize), 20f, theme)
        val textLeft = PADDING + coverSize + 32f
        val textWidth = (CARD_SIZE - PADDING - textLeft).toInt()
        val normal = Layout.Alignment.ALIGN_NORMAL
        val title = textLayout(content.title, 44f, theme.textColor, true, textWidth, 1, normal)
        val artist = textLayout(content.artist, 34f, secondary, false, textWidth, 1, normal)
        val headerTop = PADDING + (coverSize - title.height - artist.height) / 2f
        drawLayout(canvas, title, textLeft, headerTop)
        drawLayout(canvas, artist, textLeft, headerTop + title.height)

        val top = PADDING + coverSize + 48f
        val available = brandTop - 40f - top
        val width = (CARD_SIZE - PADDING * 2).toInt()
        // Each lyric line is laid out on its own, so the gap between lines is wider than between wrapped rows.
        fun layouts(size: Float) = content.lyrics.map {
            textLayout(it, size, theme.textColor, true, width, MAX_ROWS_PER_LINE, normal)
        }
        fun heightOf(layouts: List<StaticLayout>, size: Float) =
            layouts.sumOf { it.height } + size * LINE_GAP * (layouts.size - 1)

        var size = 76f
        var lines = layouts(size)
        while (heightOf(lines, size) > available && size > 18f) {
            size -= 2f
            lines = layouts(size)
        }
        var y = top + (available - heightOf(lines, size)) / 2f
        for (line in lines) {
            drawLayout(canvas, line, PADDING, y)
            y += line.height + size * LINE_GAP
        }
    }

    private fun drawBrand(canvas: Canvas, content: ShareCardContent, color: Int, top: Float) {
        val logoSize = 48f
        var left = PADDING
        val logoPaint = smoothPaint().apply { colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN) }
        content.logo?.let {
            canvas.drawBitmap(it, null, RectF(left, top, left + logoSize, top + logoSize), logoPaint)
            left += logoSize + 16f
        }
        val paint = textPaint(32f, color, true)
        val metrics = paint.fontMetrics
        canvas.drawText(content.appName, left, top + (logoSize - metrics.ascent - metrics.descent) / 2f, paint)
    }

    private fun drawCover(canvas: Canvas, cover: Bitmap?, rect: RectF, radius: Float, theme: ShareCardTheme) {
        if (cover != null) {
            drawRounded(canvas, cover, rect, radius)
        } else {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(theme.textColor, 0.15f) }
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
    }

    private fun drawRounded(canvas: Canvas, bitmap: Bitmap, rect: RectF, radius: Float) {
        val count = canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) })
        drawCropped(canvas, bitmap, rect)
        canvas.restoreToCount(count)
    }

    /** Fills [rect] with the middle of [bitmap], keeping its proportions. */
    private fun drawCropped(canvas: Canvas, bitmap: Bitmap, rect: RectF) {
        val scale = maxOf(rect.width() / bitmap.width, rect.height() / bitmap.height)
        val halfWidth = bitmap.width * scale / 2f
        val halfHeight = bitmap.height * scale / 2f
        val count = canvas.save()
        canvas.clipRect(rect)
        canvas.drawBitmap(
            bitmap,
            null,
            RectF(
                rect.centerX() - halfWidth, rect.centerY() - halfHeight,
                rect.centerX() + halfWidth, rect.centerY() + halfHeight,
            ),
            smoothPaint(),
        )
        canvas.restoreToCount(count)
    }

    /** Averages neighbouring pixels of a tiny copy, then enlarges it in steps to keep it smooth. */
    private fun blur(source: Bitmap): Bitmap {
        var small = source
        while (small.width > BLUR_SIZE * 2) {
            small = Bitmap.createScaledBitmap(small, small.width / 2, (small.height / 2).coerceAtLeast(1), true)
        }
        small = Bitmap.createScaledBitmap(small, BLUR_SIZE, BLUR_SIZE, true)
        var pixels = IntArray(BLUR_SIZE * BLUR_SIZE)
        small.getPixels(pixels, 0, BLUR_SIZE, 0, 0, BLUR_SIZE, BLUR_SIZE)
        repeat(3) { pixels = averageNeighbours(pixels) }
        var result = Bitmap.createBitmap(pixels, BLUR_SIZE, BLUR_SIZE, Bitmap.Config.ARGB_8888)
        for (size in intArrayOf(80, 160, 320, 640)) {
            result = Bitmap.createScaledBitmap(result, size, size, true)
        }
        return result
    }

    private fun averageNeighbours(pixels: IntArray) = IntArray(pixels.size) { i ->
        val x = i % BLUR_SIZE
        val y = i / BLUR_SIZE
        var red = 0
        var green = 0
        var blue = 0
        var count = 0
        for (ny in maxOf(0, y - BLUR_RADIUS)..minOf(BLUR_SIZE - 1, y + BLUR_RADIUS)) {
            for (nx in maxOf(0, x - BLUR_RADIUS)..minOf(BLUR_SIZE - 1, x + BLUR_RADIUS)) {
                val pixel = pixels[ny * BLUR_SIZE + nx]
                red += Color.red(pixel)
                green += Color.green(pixel)
                blue += Color.blue(pixel)
                count++
            }
        }
        Color.rgb(red / count, green / count, blue / count)
    }

    private fun textLayout(
        text: String,
        size: Float,
        color: Int,
        bold: Boolean,
        width: Int,
        maxLines: Int,
        alignment: Layout.Alignment,
    ): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, textPaint(size, color, bold), width)
            .setAlignment(alignment)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.12f)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        val count = canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restoreToCount(count)
    }

    private fun textPaint(size: Float, color: Int, bold: Boolean) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun smoothPaint() = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private fun withAlpha(color: Int, alpha: Float) =
        Color.argb((alpha * 255).toInt(), Color.red(color), Color.green(color), Color.blue(color))
}
