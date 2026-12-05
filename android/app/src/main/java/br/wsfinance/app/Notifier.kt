package br.wsfinance.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** Canais e exibição das notificações. Cada tipo de aviso tem um canal, que o usuário pode silenciar no Android. */
object Notifier {
    const val EXTRA_HASH = "hash"

    private val channels = listOf(
        Triple("datas", "Datas e contas", "Salário, adiantamento, compra de dólar, faturas e contas fixas"),
        Triple("cotacoes", "Cotações", "Alertas de preço que você ligou"),
        Triple("habitos", "Hábitos", "Lembretes e novas patentes"),
        Triple("resumo", "Resumo do dia", "Bom dia e fechamento do dia")
    )

    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        channels.forEach { (id, name, desc) ->
            val imp = if (id == "resumo") NotificationManager.IMPORTANCE_DEFAULT else NotificationManager.IMPORTANCE_HIGH
            nm.createNotificationChannel(NotificationChannel(id, name, imp).apply { description = desc })
        }
    }

    private fun channelFor(kind: String) = when (kind) {
        "cotacao" -> "cotacoes"
        "habito", "patente" -> "habitos"
        "resumo", "teste" -> "resumo"
        else -> "datas"
    }

    fun show(ctx: Context, seq: Long, kind: String, title: String, body: String, url: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        ensureChannels(ctx)
        val open = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_HASH, if (url.startsWith("#")) url else "#inicio")
        }
        val pi = PendingIntent.getActivity(ctx, seq.toInt(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, channelFor(kind))
            .setSmallIcon(R.drawable.ic_stat_ws)
            .setColor(ContextCompat.getColor(ctx, R.color.accent))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(ctx, channelFor(kind)).setSmallIcon(R.drawable.ic_stat_ws)
                    .setContentTitle("W.S. Finance").setContentText("Novo aviso").build()
            )
            .build()
        try { NotificationManagerCompat.from(ctx).notify(seq.toInt(), n) } catch (e: SecurityException) { /* sem permissão */ }
    }
}
