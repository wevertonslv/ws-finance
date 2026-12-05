package br.wsfinance.app

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/**
 * A cada ~15 minutos (mínimo do Android) busca os avisos novos no Supabase com o token deste aparelho
 * (função api_notify_pull) e mostra cada um como notificação. Não usa a sessão de login do app.
 */
class NotifyWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {

    override fun doWork(): Result {
        val token = Store.token(applicationContext) ?: return Result.success()
        val base = Store.url(applicationContext) ?: return Result.success()
        val key = Store.key(applicationContext) ?: return Result.success()
        return try {
            val conn = (URL("$base/rest/v1/rpc/api_notify_pull").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 20000
                doOutput = true
                setRequestProperty("apikey", key)
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }
            conn.outputStream.use { it.write(JSONObject().put("p_token", token).toString().toByteArray()) }
            val code = conn.responseCode
            if (code !in 200..299) { conn.disconnect(); return if (code in 500..599) Result.retry() else Result.success() }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val j = JSONObject(body)
            if (j.optBoolean("revoked", false)) { Store.clear(applicationContext); cancel(applicationContext); return Result.success() }
            val items = j.optJSONArray("items")
            if (items != null) for (i in 0 until items.length()) {
                val n = items.getJSONObject(i)
                Notifier.show(applicationContext, n.optLong("seq"), n.optString("kind"), n.optString("title"), n.optString("body"), n.optString("url"))
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val PERIODIC = "wsf-notify"
        private const val NOW = "wsf-notify-now"
        private val net = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<NotifyWorker>(15, TimeUnit.MINUTES).setConstraints(net).build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun runNow(ctx: Context) {
            val req = OneTimeWorkRequestBuilder<NotifyWorker>().setConstraints(net).build()
            WorkManager.getInstance(ctx).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, req)
        }

        fun cancel(ctx: Context) {
            WorkManager.getInstance(ctx).cancelUniqueWork(PERIODIC)
            WorkManager.getInstance(ctx).cancelUniqueWork(NOW)
        }
    }
}
