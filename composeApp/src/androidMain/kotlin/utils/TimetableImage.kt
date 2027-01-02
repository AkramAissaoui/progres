package utils

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import java.io.ByteArrayOutputStream

/** A dark, tall picture that can be used as a lock screen. The top is left free for the clock. */
object TimetableImage {
  private const val WIDTH = 1080
  private const val MIN_HEIGHT = 2340
  private const val TOP = 520f
  private const val MARGIN = 64f

  fun draw(title: String, sections: List<ImageSection>, rightToLeft: Boolean): ByteArray {
    val rows = sections.sumOf { it.rows.size }
    val height = maxOf(MIN_HEIGHT, (TOP + 200 + sections.size * 80 + rows * 104).toInt())
    val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.rgb(12, 20, 18))

    fun paint(size: Float, color: Int, bold: Boolean) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      textSize = size
      this.color = color
      typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
      textAlign = if (rightToLeft) Paint.Align.RIGHT else Paint.Align.LEFT
    }
    val heading = paint(60f, Color.WHITE, true)
    val day = paint(40f, Color.rgb(79, 209, 165), true)
    val main = paint(36f, Color.WHITE, false)
    val small = paint(28f, Color.rgb(150, 170, 164), false)
    val x = if (rightToLeft) WIDTH - MARGIN else MARGIN

    var y = TOP
    fun line(text: String, paint: TextPaint, space: Float) {
      val fitted = TextUtils.ellipsize(text, paint, WIDTH - 2 * MARGIN, TextUtils.TruncateAt.END).toString()
      canvas.drawText(fitted, x, y, paint)
      y += space
    }
    line(title, heading, 96f)
    sections.forEach { section ->
      line(section.title, day, 60f)
      section.rows.forEach { (first, second) ->
        line(first, main, 40f)
        line(second, small, 64f)
      }
      y += 20f
    }
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    bitmap.recycle()
    return out.toByteArray()
  }
}
