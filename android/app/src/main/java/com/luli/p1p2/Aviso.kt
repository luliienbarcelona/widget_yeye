package com.luli.p1p2

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon

// La cara de 8 bits de Luli, agrandada sin suavizar los pixeles
private fun cara(ctx: Context): Bitmap {
    val b = BitmapFactory.decodeResource(ctx.resources, R.drawable.luli_cara, BitmapFactory.Options().apply { inScaled = false })
    return Bitmap.createScaledBitmap(b, b.width * 8, b.height * 8, false)
}

// La notificación cuando Luli manda una notita o una foto
object Aviso {
    private const val CANAL = "notitas"

    fun nota(ctx: Context, s: Snapshot) {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CANAL, "Notitas de $OTHER", NotificationManager.IMPORTANCE_DEFAULT))
        val abrir = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val texto = s.texto ?: "Te mandó una foto"
        val n = Notification.Builder(ctx, CANAL)
            .setSmallIcon(R.drawable.ic_notif)
            .setLargeIcon(Icon.createWithBitmap(cara(ctx)))
            .setContentTitle("$OTHER te escribió \u2665\uFE0E")
            .setContentText(texto)
            .setStyle(Notification.BigTextStyle().bigText(texto))
            .setColor(0xFFFF7AB0.toInt())
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .build()
        nm.notify(1, n)
    }
}
