package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import java.io.File

/**
 * Club badges. England clubs get an original shield (initials and two colours, not the real crest).
 * Any club can use an image you pick instead; it is kept on this device only.
 */
object ClubBadges {
  private const val SIZE = 192
  private val fills = intArrayOf(0xFF1D4ED8.toInt(), 0xFFB91C1C.toInt(), 0xFF15803D.toInt(), 0xFF6D28D9.toInt(), 0xFF0F766E.toInt(), 0xFFC2410C.toInt(), 0xFF1F2937.toInt(), 0xFF9D174D.toInt())
  private val trims = intArrayOf(0xFFFFFFFF.toInt(), 0xFFFACC15.toInt(), 0xFF7DD3FC.toInt(), 0xFFFDBA74.toInt(), 0xFFA7F3D0.toInt())

  private fun file(context: Context, clubId: String): File =
    File(File(context.filesDir, "badges"), clubId.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".png")

  fun hasCustom(context: Context, clubId: String): Boolean = file(context, clubId).isFile

  fun removeCustom(context: Context, clubId: String) {
    file(context, clubId).delete()
  }

  /** Copies the picked image, shrunk to badge size. Returns false if it could not be read. */
  fun saveCustom(context: Context, clubId: String, uri: Uri): Boolean =
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SIZE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val source =
          context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, options) }
            ?: return false
        val scale = SIZE.toFloat() / maxOf(source.width, source.height)
        val scaled =
          Bitmap.createScaledBitmap(
            source,
            (source.width * scale).toInt().coerceAtLeast(1),
            (source.height * scale).toInt().coerceAtLeast(1),
            true,
          )
        val target = file(context, clubId)
        target.parentFile?.mkdirs()
        target.outputStream().use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
      }
      .getOrDefault(false)

  /** The badge to show, or null when a club has neither a picked image nor a built-in one. */
  fun load(context: Context, clubId: String, clubName: String, england: Boolean): Bitmap? {
    val custom = file(context, clubId)
    if (custom.isFile) BitmapFactory.decodeFile(custom.path)?.let { return it }
    return if (england) original(clubName) else null
  }

  fun initials(clubName: String): String {
    val words = clubName.split(' ').filter { it.isNotBlank() && it != "AFC" }
    return if (words.size > 1) words.take(3).joinToString("") { it.take(1) }.uppercase()
    else words.firstOrNull().orEmpty().take(3).uppercase()
  }

  private fun original(clubName: String): Bitmap {
    val seed = clubName.hashCode() and 0x7FFFFFFF
    val fill = fills[seed % fills.size]
    val trim = trims[(seed / fills.size) % trims.size]
    val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val s = SIZE.toFloat()
    val shield =
      Path().apply {
        moveTo(s * 0.10f, s * 0.08f)
        lineTo(s * 0.90f, s * 0.08f)
        lineTo(s * 0.90f, s * 0.52f)
        quadTo(s * 0.86f, s * 0.80f, s * 0.50f, s * 0.96f)
        quadTo(s * 0.14f, s * 0.80f, s * 0.10f, s * 0.52f)
        close()
      }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill }
    canvas.drawPath(shield, paint)
    canvas.save()
    canvas.clipPath(shield)
    paint.color = trim
    paint.alpha = 90
    when ((seed / 7) % 3) {
      0 -> canvas.drawRect(s * 0.40f, 0f, s * 0.60f, s, paint)
      1 -> canvas.drawRect(0f, 0f, s, s * 0.30f, paint)
      else -> {
        paint.strokeWidth = s * 0.20f
        canvas.drawLine(0f, s, s, 0f, paint)
      }
    }
    canvas.restore()
    paint.alpha = 255
    paint.color = trim
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = s * 0.05f
    canvas.drawPath(shield, paint)
    val text =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        textSize = s * 0.28f
        setShadowLayer(s * 0.03f, 0f, s * 0.01f, Color.BLACK)
      }
    canvas.drawText(initials(clubName), s / 2f, s * 0.55f, text)
    return bitmap
  }
}
