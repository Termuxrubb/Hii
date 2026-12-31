package com.example.game.world

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.game.model.ShopPoi

/**
 * Generates crisp dynamic 3D storefront signboard textures using Android Canvas
 * and uploads them as OpenGL ES 2D textures. Supports live Google Places shop names.
 */
object SignboardTextureFactory {

    fun createSignTexture(poi: ShopPoi): Int {
        val w = 512
        val h = 160
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                Color.rgb(12, 18, 30),
                Color.rgb(20, 30, 48),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 16f, 16f, bgPaint)

        // Glowing accent top & bottom border bars
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = poi.accentColor or 0xFF000000.toInt()
        }
        canvas.drawRect(0f, 0f, w.toFloat(), 14f, accentPaint)
        canvas.drawRect(0f, h - 8f, w.toFloat(), h.toFloat(), accentPaint)

        // Side badge dot
        canvas.drawRoundRect(RectF(22f, 36f, 38f, h - 32f), 8f, 8f, accentPaint)

        // Category pill label
        val catPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = poi.accentColor or 0xFF000000.toInt()
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        val tagPrefix = if (poi.isLiveFromGoogle) "LIVE • " else ""
        canvas.drawText(tagPrefix + poi.category, 56f, 60f, catPaint)

        // Main shop name
        val titleSize = when {
            poi.name.length > 18 -> 34f
            poi.name.length > 14 -> 40f
            else -> 48f
        }
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = titleSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(poi.name.uppercase(), 56f, 118f, namePaint)

        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        val texId = texIds[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        bmp.recycle()
        return texId
    }
}
