package com.example.inputmonitor.platform.ime

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** Font-independent keyboard symbols, drawn in a 24-unit square. */
internal enum class KeyboardIcon {
    SMILE,
    SHIFT,
    CAPS,
    DELETE,
    RETURN,
    STICKER,
    PALETTE,
    MENU,
    CLIPBOARD,
    GLOBE,
    MIC,
    DISMISS,
    SETTINGS,
    NUMPAD,
    BACK,
    SEARCH,
    CLOSE,
    CHECK,
    PIN,
    TRASH;

    fun draw(canvas: Canvas, paint: Paint, width: Int, height: Int, size: Float) {
        val checkpoint = canvas.save()
        canvas.translate((width - size) / 2f, (height - size) / 2f)
        canvas.scale(size / 24f, size / 24f)
        val prevStyle = paint.style
        val prevStroke = paint.strokeWidth
        val prevCap = paint.strokeCap
        val prevJoin = paint.strokeJoin
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.85f
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND

        fun lines(vararg points: Float) {
            val path = Path().apply {
                moveTo(points[0], points[1])
                for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
            }
            canvas.drawPath(path, paint)
        }

        when (this) {
            SMILE -> {
                canvas.drawCircle(12f, 12f, 8.5f, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(9f, 9.8f, 1.1f, paint)
                canvas.drawCircle(15f, 9.8f, 1.1f, paint)
                paint.style = Paint.Style.STROKE
                canvas.drawArc(7.8f, 9f, 16.2f, 16.8f, 25f, 130f, false, paint)
            }
            SHIFT -> {
                lines(3.5f, 12f, 12f, 3.5f, 20.5f, 12f, 16f, 12f, 16f, 20f,
                    8f, 20f, 8f, 12f, 3.5f, 12f)
            }
            CAPS -> {
                lines(3.5f, 11f, 12f, 3f, 20.5f, 11f, 16f, 11f, 16f, 18.5f,
                    8f, 18.5f, 8f, 11f, 3.5f, 11f)
                canvas.drawLine(7f, 22f, 17f, 22f, paint)
            }
            DELETE -> {
                lines(9f, 5.5f, 21f, 5.5f, 21f, 18.5f, 9f, 18.5f, 2.5f, 12f, 9f, 5.5f)
                lines(11.5f, 9.2f, 17f, 14.8f)
                lines(17f, 9.2f, 11.5f, 14.8f)
            }
            RETURN -> {
                lines(19.5f, 6f, 19.5f, 13f, 5f, 13f)
                lines(9.5f, 8.5f, 5f, 13f, 9.5f, 17.5f)
            }
            STICKER -> {
                lines(4f, 4f, 20f, 4f, 20f, 14f, 14f, 20f, 4f, 20f, 4f, 4f)
                lines(20f, 14f, 14f, 14f, 14f, 20f)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(9f, 9.5f, 1f, paint)
                canvas.drawCircle(14.5f, 9.5f, 1f, paint)
                paint.style = Paint.Style.STROKE
                canvas.drawArc(7.5f, 9.5f, 15.5f, 15f, 30f, 120f, false, paint)
            }
            PALETTE -> {
                canvas.drawCircle(12f, 12f, 8.5f, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(8.5f, 9.5f, 1.2f, paint)
                canvas.drawCircle(13f, 7.5f, 1.2f, paint)
                canvas.drawCircle(16.5f, 11.5f, 1.2f, paint)
                canvas.drawCircle(8.5f, 14.8f, 1.2f, paint)
            }
            MENU -> {
                lines(5f, 7f, 19f, 7f)
                lines(5f, 12f, 19f, 12f)
                lines(5f, 17f, 19f, 17f)
            }
            CLIPBOARD -> {
                canvas.drawRoundRect(5.5f, 5f, 18.5f, 21f, 2f, 2f, paint)
                canvas.drawRoundRect(9f, 3f, 15f, 6.5f, 1.2f, 1.2f, paint)
                lines(9f, 11f, 15f, 11f)
                lines(9f, 15f, 15f, 15f)
            }
            GLOBE -> {
                canvas.drawCircle(12f, 12f, 8.5f, paint)
                canvas.drawOval(8.2f, 3.5f, 15.8f, 20.5f, paint)
                canvas.drawLine(3.8f, 12f, 20.2f, 12f, paint)
                canvas.drawLine(5.2f, 7.8f, 18.8f, 7.8f, paint)
                canvas.drawLine(5.2f, 16.2f, 18.8f, 16.2f, paint)
            }
            MIC -> {
                canvas.drawRoundRect(9f, 3.5f, 15f, 13.5f, 3f, 3f, paint)
                canvas.drawArc(6f, 8f, 18f, 17f, 0f, 180f, false, paint)
                canvas.drawLine(12f, 17f, 12f, 20.5f, paint)
                canvas.drawLine(8.5f, 20.5f, 15.5f, 20.5f, paint)
            }
            DISMISS -> {
                lines(6.5f, 9.5f, 12f, 15f, 17.5f, 9.5f)
            }
            SETTINGS -> {
                canvas.drawCircle(12f, 12f, 3.2f, paint)
                canvas.drawCircle(12f, 12f, 7.5f, paint)
            }
            NUMPAD -> {
                paint.style = Paint.Style.FILL
                val prevAlign = paint.textAlign
                val prevSize = paint.textSize
                val prevTypeface = paint.typeface
                paint.textAlign = Paint.Align.CENTER
                paint.textSize = 9.2f
                paint.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                canvas.drawText("1", 7.5f, 10f, paint)
                canvas.drawText("2", 16.5f, 10f, paint)
                canvas.drawText("3", 7.5f, 20f, paint)
                canvas.drawText("4", 16.5f, 20f, paint)
                paint.textAlign = prevAlign
                paint.textSize = prevSize
                paint.typeface = prevTypeface
            }
            BACK -> {
                lines(19f, 12f, 5f, 12f)
                lines(11f, 6f, 5f, 12f, 11f, 18f)
            }
            SEARCH -> {
                canvas.drawCircle(10.5f, 10.5f, 6f, paint)
                canvas.drawLine(15f, 15f, 20f, 20f, paint)
            }
            CLOSE -> {
                lines(6.5f, 6.5f, 17.5f, 17.5f)
                lines(17.5f, 6.5f, 6.5f, 17.5f)
            }
            CHECK -> {
                lines(5f, 12.5f, 9.5f, 17f, 19f, 7.5f)
            }
            PIN -> {
                lines(9f, 4.5f, 15f, 4.5f, 14f, 10.5f, 17f, 13.5f, 7f, 13.5f, 10f, 10.5f, 9f, 4.5f)
                canvas.drawLine(12f, 13.5f, 12f, 20.5f, paint)
            }
            TRASH -> {
                lines(5f, 6.5f, 19f, 6.5f)
                lines(9f, 6.5f, 9.5f, 4f, 14.5f, 4f, 15f, 6.5f)
                lines(7f, 6.5f, 8f, 20f, 16f, 20f, 17f, 6.5f)
            }
        }
        paint.style = prevStyle
        paint.strokeWidth = prevStroke
        paint.strokeCap = prevCap
        paint.strokeJoin = prevJoin
        canvas.restoreToCount(checkpoint)
    }
}
