package com.widgetbox.app.poem

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

/**
 * 宣纸风分享长图渲染器（纯 Canvas 绘制，宽 1080px，高度随诗词长度延伸、不截断）。
 *
 * 版式：宣纸底色 + 内框细线 → 居中诗题（衬线大字）→ 朝代·作者 → 完整正文（衬线、行距宽松）
 * → 分隔细线 + 文字落款 → 红底白字「诗」形印章。
 */
object ShareCardRenderer {

    private const val WIDTH = 1080
    private const val PAD = 96f
    private const val BG = 0xFFF7F1E2.toInt()
    private const val INK = 0xFF2B2B2B.toInt()
    private const val INK_SOFT = 0xFF6B6255.toInt()
    private const val LINE = 0xFFDDD0B4.toInt()
    private const val SEAL = 0xFFB5382E.toInt()

    fun render(poem: ListingItem): Bitmap {
        val contentWidth = (WIDTH - PAD * 2).toInt()
        val titlePaint = paint(56f, true, INK)
        val metaPaint = paint(30f, false, INK_SOFT)
        val bodyPaint = paint(36f, false, INK)
        val footerPaint = paint(26f, false, INK_SOFT)
        val sealCharPaint = paint(52f, true, 0xFFFFFFFF.toInt())
        val sealLinePaint = paint(2f, false, LINE)

        val titleLayout = layout(poem.title, titlePaint, contentWidth)
        val metaText = listOf(poem.dynasty, poem.author).filter { it.isNotEmpty() }.joinToString(" · ")
        val metaLayout = if (metaText.isEmpty()) null else layout(metaText, metaPaint, contentWidth)
        val bodyLayouts = poem.lines.map { layout(it, bodyPaint, contentWidth) }
        val footerLayout = layout("小部件盒子 · 古诗词", footerPaint, contentWidth)

        val bodyGap = 24f
        val titleTop = PAD + 24f
        val metaTop = titleTop + titleLayout.height + 28f
        val metaHeight = metaLayout?.height?.toFloat() ?: 0f
        val bodyTop = metaTop + metaHeight + 64f
        val bodyHeight = bodyLayouts.fold(0f) { acc, layout -> acc + layout.height } +
            bodyGap * (bodyLayouts.size - 1).coerceAtLeast(0)
        val lineTop = bodyTop + bodyHeight + 72f
        val footerTop = lineTop + 40f
        val sealSize = 92f
        val sealTop = footerTop + footerLayout.height + 36f
        val height = (sealTop + sealSize + PAD).toInt()

        val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(BG)

        // 内框细线（宣纸装裱感）
        val frame = RectF(28f, 28f, WIDTH - 28f, height - 28f)
        val framePaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = LINE
        }
        canvas.drawRoundRect(frame, 6f, 6f, framePaint)

        var y = titleTop
        drawLayout(canvas, titleLayout, y)
        y = metaTop
        metaLayout?.let { drawLayout(canvas, it, y) }
        y = bodyTop
        bodyLayouts.forEach { body ->
            drawLayout(canvas, body, y)
            y += body.height + bodyGap
        }

        // 分隔线
        canvas.drawLine(PAD + 140f, lineTop, WIDTH - PAD - 140f, lineTop, sealLinePaint)

        drawLayout(canvas, footerLayout, footerTop)

        // 红印章：圆角方块 + 白色「诗」
        val sealLeft = (WIDTH - sealSize) / 2f
        val sealPaint = Paint().apply {
            isAntiAlias = true
            color = SEAL
        }
        canvas.drawRoundRect(
            RectF(sealLeft, sealTop, sealLeft + sealSize, sealTop + sealSize),
            14f, 14f, sealPaint,
        )
        val sealText = "诗"
        val textWidth = sealCharPaint.measureText(sealText)
        val baseline = sealTop + sealSize / 2f - (sealCharPaint.descent() + sealCharPaint.ascent()) / 2f
        canvas.drawText(sealText, sealLeft + (sealSize - textWidth) / 2f, baseline, sealCharPaint)

        return bitmap
    }

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, top: Float) {
        canvas.save()
        canvas.translate(PAD, top)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun layout(text: String, paint: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(10f, 1f)
            .build()

    private fun paint(size: Float, bold: Boolean, color: Int): TextPaint = TextPaint().apply {
        isAntiAlias = true
        textSize = size
        this.color = color
        typeface = Typeface.create(Typeface.SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }
}
