package com.luli.p1p2

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint

// Todo lo pixelado: los números del contador y los muñequitos del juego
object Pixel {
    private val F35 = mapOf(
        '0' to "75557", '1' to "26227", '2' to "71747", '3' to "71717", '4' to "55711",
        '5' to "74717", '6' to "74757", '7' to "71111", '8' to "75757", '9' to "75717",
    )
    const val GOLD = 0xFFFFD166.toInt()
    const val PINK_SHADOW = 0xFFE0457F.toInt()

    // Números de 3x5 pixeles con sombra rosa, como en el widget de Luli
    fun digits(text: String, scale: Int, color: Int = GOLD, shadow: Int = PINK_SHADOW): Bitmap {
        val chars = text.map { F35[it] ?: "00000" }
        val cols = (chars.size * 4 - 1).coerceAtLeast(1)
        val bmp = Bitmap.createBitmap((cols + 1) * scale, 6 * scale, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint().apply { isAntiAlias = false }
        for (pass in 0..1) {
            p.color = if (pass == 0) shadow else color
            val off = if (pass == 0) 1 else 0
            chars.forEachIndexed { i, rows ->
                for (y in 0 until 5) for (x in 0 until 3) {
                    if ((rows[y].digitToInt() shr (2 - x)) and 1 == 1) {
                        val px = (i * 4 + x + off) * scale
                        val py = (y + off) * scale
                        c.drawRect(px.toFloat(), py.toFloat(), (px + scale).toFloat(), (py + scale).toFloat(), p)
                    }
                }
            }
        }
        return bmp
    }

    // Un sprite agrandado sin suavizar, para que siga pixelado
    fun sprite(ctx: Context, res: Int, scale: Int): Bitmap {
        val b = BitmapFactory.decodeResource(ctx.resources, res, BitmapFactory.Options().apply { inScaled = false })
        return Bitmap.createScaledBitmap(b, b.width * scale, b.height * scale, false)
    }
}
