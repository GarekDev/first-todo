package app.firstyou.todo.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

fun checkBitmap(sizePx: Int, densityDpi: Int): Bitmap {
    val size = sizePx.coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    bitmap.density = densityDpi
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = size * 0.075f
    paint.color = 0xFFC8C8C8.toInt()
    val inset = size * 0.12f
    val radius = size * 0.22f
    canvas.drawRoundRect(RectF(inset, inset, size - inset, size - inset), radius, radius, paint)
    return bitmap
}
