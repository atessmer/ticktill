package com.atessmer.ticktill.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.min

object WidgetBorderRenderer {
    fun render(
        widthPx: Int,
        heightPx: Int,
        progress: Float,
        accentColorArgb: Int,
        fillColorArgb: Int,
        cornerRadiusPx: Float,
        strokeWidthPx: Float
    ): Bitmap {
        val width = widthPx.coerceAtLeast(16)
        val height = heightPx.coerceAtLeast(16)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val inset = strokeWidthPx / 2f
        val radius = min(cornerRadiusPx, min(width, height) / 2f - inset).coerceAtLeast(0f)
        val left = inset
        val top = inset
        val right = width - inset
        val bottom = height - inset

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColorArgb
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(left, top, right, bottom, radius, radius, fillPaint)

        val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColorArgb
            style = Paint.Style.STROKE
            strokeWidth = strokeWidthPx
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        // Split the perimeter into exact straight and quarter-circle segments,
        // starting at top center and proceeding clockwise.
        val segments = listOf(
            Segment(right - radius - width / 2f) { fraction ->
                canvas.drawLine(
                    width / 2f,
                    top,
                    width / 2f + (right - radius - width / 2f) * fraction,
                    top,
                    progressPaint
                )
            },
            Segment(radius * Math.PI.toFloat() / 2f) { fraction ->
                canvas.drawArc(
                    RectF(right - 2f * radius, top, right, top + 2f * radius),
                    -90f,
                    90f * fraction,
                    false,
                    progressPaint
                )
            },
            Segment(bottom - top - 2f * radius) { fraction ->
                canvas.drawLine(right, top + radius, right, top + radius + (bottom - top - 2f * radius) * fraction, progressPaint)
            },
            Segment(radius * Math.PI.toFloat() / 2f) { fraction ->
                canvas.drawArc(
                    RectF(right - 2f * radius, bottom - 2f * radius, right, bottom),
                    0f,
                    90f * fraction,
                    false,
                    progressPaint
                )
            },
            Segment(right - left - 2f * radius) { fraction ->
                canvas.drawLine(right - radius, bottom, right - radius - (right - left - 2f * radius) * fraction, bottom, progressPaint)
            },
            Segment(radius * Math.PI.toFloat() / 2f) { fraction ->
                canvas.drawArc(
                    RectF(left, bottom - 2f * radius, left + 2f * radius, bottom),
                    90f,
                    90f * fraction,
                    false,
                    progressPaint
                )
            },
            Segment(bottom - top - 2f * radius) { fraction ->
                canvas.drawLine(left, bottom - radius, left, bottom - radius - (bottom - top - 2f * radius) * fraction, progressPaint)
            },
            Segment(radius * Math.PI.toFloat() / 2f) { fraction ->
                canvas.drawArc(
                    RectF(left, top, left + 2f * radius, top + 2f * radius),
                    180f,
                    90f * fraction,
                    false,
                    progressPaint
                )
            },
            Segment(width / 2f - left - radius) { fraction ->
                canvas.drawLine(left + radius, top, left + radius + (width / 2f - left - radius) * fraction, top, progressPaint)
            }
        )
        var remaining = progress.coerceIn(0f, 1f) * segments.sumOf { it.length.toDouble() }.toFloat()
        for (segment in segments) {
            if (remaining <= 0f) break
            if (segment.length <= 0f) continue
            val fraction = if (segment.length <= 0f) 0f else (remaining / segment.length).coerceIn(0f, 1f)
            segment.draw(fraction)
            remaining -= segment.length
        }
        return bitmap
    }

    private data class Segment(val length: Float, val draw: (Float) -> Unit)
}
