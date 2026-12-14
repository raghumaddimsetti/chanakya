package ai.chanakya.astra

import android.graphics.*
import android.graphics.drawable.Drawable

class NavIcon(val kind: Int, color: Int, val width: Int) : Drawable() {
  private val pen =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        this.color = color
      }

  override fun getIntrinsicHeight() = width

  override fun getIntrinsicWidth() = width

  override fun getOpacity() = PixelFormat.TRANSLUCENT

  override fun setAlpha(alpha: Int) {
    pen.alpha = alpha
  }

  override fun setColorFilter(filter: ColorFilter?) {
    pen.colorFilter = filter
  }

  override fun draw(canvas: Canvas) {
    canvas.save()
    canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
    canvas.scale(bounds.width() / 24f, bounds.height() / 24f)
    when (kind) {
      0 ->
          canvas.drawPath(
              Path().apply {
                moveTo(3f, 10f)
                lineTo(12f, 3f)
                lineTo(21f, 10f)
                lineTo(21f, 21f)
                lineTo(15f, 21f)
                lineTo(15f, 14f)
                lineTo(9f, 14f)
                lineTo(9f, 21f)
                lineTo(3f, 21f)
                close()
              },
              pen)
      1 -> {
        canvas.drawRoundRect(2f, 3f, 22f, 18f, 6f, 6f, pen)
        canvas.drawLine(9f, 18f, 5f, 22f, pen)
        canvas.drawLine(5f, 22f, 5f, 17f, pen)
        canvas.drawLine(8f, 10f, 16f, 10f, pen)
      }
      5 -> {
        canvas.drawRoundRect(2f, 6f, 22f, 21f, 4f, 4f, pen)
        canvas.drawCircle(12f, 13f, 4f, pen)
        canvas.drawLine(9f, 3f, 15f, 3f, pen)
      }
      6 ->
          canvas.drawPath(
              Path().apply {
                moveTo(12f, 2f)
                lineTo(21f, 6f)
                quadTo(21f, 18f, 12f, 22f)
                quadTo(3f, 18f, 3f, 6f)
                close()
                moveTo(8f, 12f)
                lineTo(11f, 15f)
                lineTo(16f, 9f)
              },
              pen)
      7 -> {
        canvas.drawRoundRect(4f, 3f, 20f, 21f, 4f, 4f, pen)
        canvas.drawPath(
            Path().apply {
              moveTo(8f, 12f)
              lineTo(11f, 15f)
              lineTo(16f, 9f)
            },
            pen)
      }
      8 ->
          canvas.drawPath(
              Path().apply {
                moveTo(2f, 9f)
                lineTo(12f, 4f)
                lineTo(22f, 9f)
                lineTo(12f, 14f)
                close()
                moveTo(6f, 12f)
                lineTo(6f, 17f)
                quadTo(12f, 21f, 18f, 17f)
                lineTo(18f, 12f)
                moveTo(22f, 9f)
                lineTo(22f, 16f)
              },
              pen)
      9 ->
          canvas.drawPath(
              Path().apply {
                moveTo(4f, 21f)
                lineTo(15f, 10f)
                moveTo(6f, 18f)
                quadTo(0f, 5f, 21f, 3f)
                quadTo(20f, 23f, 6f, 18f)
              },
              pen)
      10 ->
          repeat(4) {
            val x = 3f + it % 2 * 10f
            val y = 3f + it / 2 * 10f
            canvas.drawRoundRect(x, y, x + 7f, y + 7f, 2f, 2f, pen)
          }
      11 -> {
        canvas.drawRoundRect(9f, 2f, 15f, 14f, 3f, 3f, pen)
        canvas.drawArc(5f, 4f, 19f, 18f, 0f, 180f, false, pen)
        canvas.drawLine(12f, 18f, 12f, 22f, pen)
      }
      2 -> {
        canvas.drawRoundRect(3f, 3f, 21f, 21f, 5f, 5f, pen)
        canvas.drawLine(7f, 12f, 17f, 12f, pen)
        canvas.drawLine(12f, 7f, 12f, 17f, pen)
      }
      3 -> {
        canvas.drawRoundRect(4f, 3f, 20f, 21f, 3f, 3f, pen)
        canvas.drawLine(8f, 3f, 8f, 21f, pen)
        canvas.drawLine(12f, 8f, 16f, 8f, pen)
      }
      4 -> {
        canvas.drawCircle(12f, 8f, 4f, pen)
        canvas.drawArc(4f, 14f, 20f, 26f, 180f, 180f, false, pen)
      }
    }
    canvas.restore()
  }
}
