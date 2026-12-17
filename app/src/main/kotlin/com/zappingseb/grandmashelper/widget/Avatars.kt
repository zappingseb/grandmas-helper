package com.zappingseb.grandmashelper.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import com.zappingseb.grandmashelper.data.FamilyContact
import com.zappingseb.grandmashelper.data.SettingsStore
import java.io.File
import kotlin.math.abs

/** Round pictures for widgets: the copied contact photo, or a coloured circle with the initial. */
object Avatars {
    private val COLORS = intArrayOf(
        0xFF3B5B7A.toInt(), 0xFF8A3A6B.toInt(), 0xFF2F6F5E.toInt(), 0xFF8A5A2B.toInt(),
        0xFF5B3FA0.toInt(), 0xFF9A3B3B.toInt(),
    )

    fun forContact(context: Context, contact: FamilyContact, sizePx: Int): Bitmap {
        val photo = contact.photoFile?.let { File(SettingsStore(context).photoDir(), it) }
            ?.takeIf { it.exists() }
            ?.let { BitmapFactory.decodeFile(it.path) }
        return if (photo != null) circle(photo, sizePx) else initial(contact.displayName, sizePx)
    }

    fun circle(source: Bitmap, sizePx: Int): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val side = minOf(source.width, source.height).toFloat()
        val scale = sizePx / side
        val matrix = Matrix().apply {
            setTranslate(-(source.width - side) / 2f, -(source.height - side) / 2f)
            postScale(scale, scale)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
        }
        val r = sizePx / 2f
        canvas.drawCircle(r, r, r, paint)
        drawRing(canvas, sizePx)
        return out
    }

    fun initial(name: String, sizePx: Int): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val r = sizePx / 2f
        val key = name.trim().lowercase()
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLORS[abs(key.hashCode() % COLORS.size)] }
        canvas.drawCircle(r, r, r, fill)
        val letter = key.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = sizePx * 0.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        canvas.drawText(letter, r, r - (text.descent() + text.ascent()) / 2f, text)
        drawRing(canvas, sizePx)
        return out
    }

    private fun drawRing(canvas: Canvas, sizePx: Int) {
        val stroke = sizePx / 40f
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            color = 0xD9FFFFFF.toInt()
        }
        val r = sizePx / 2f
        canvas.drawCircle(r, r, r - stroke / 2f, ring)
    }
}
