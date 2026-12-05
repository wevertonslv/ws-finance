package br.wsfinance.app

import android.content.Context

/** Guarda, só neste aparelho, o token de avisos e o endereço do banco. Não guarda senha nem sessão de login. */
object Store {
    private const val FILE = "wsf_notify"
    private fun sp(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun save(ctx: Context, token: String, url: String, key: String) =
        sp(ctx).edit().putString("token", token).putString("url", url.trimEnd('/')).putString("key", key).apply()

    fun token(ctx: Context): String? = sp(ctx).getString("token", null)
    fun url(ctx: Context): String? = sp(ctx).getString("url", null)
    fun key(ctx: Context): String? = sp(ctx).getString("key", null)
    fun clear(ctx: Context) = sp(ctx).edit().clear().apply()
}
