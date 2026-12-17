package br.wsfinance.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import org.json.JSONObject

/**
 * W.S. Finance para Android: abre o app web (GitHub Pages) num WebView e liga os avisos.
 * A tela "Avisos no celular" conversa com o app pela ponte window.WSFAndroid.
 */
class MainActivity : ComponentActivity() {

    private lateinit var web: WebView
    private var fileCallback: ValueCallback<Array<Uri>>? = null

    private val askNotify = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        web.evaluateJavascript("window.dispatchEvent(new CustomEvent('wsf-perm',{detail:$ok}));typeof render==='function'&&S&&S.view==='avisos'&&render();", null)
    }
    private val pickFile = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val cb = fileCallback ?: return@registerForActivityResult
        fileCallback = null
        cb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r.resultCode, r.data))
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifier.ensureChannels(this)
        web = WebView(this)
        setContentView(web)

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            builtInZoomControls = false
            setSupportZoom(false)
            mediaPlaybackRequiresUserGesture = true
            userAgentString = "$userAgentString WSFAndroid/${BuildConfig.VERSION_NAME}"
        }
        web.addJavascriptInterface(Bridge(), "WSFAndroid")
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
                val u = req.url
                val app = Uri.parse(BuildConfig.APP_URL)
                // dentro do app: mesmo endereço; o resto (sites, PDFs externos) abre no navegador
                if (u.host == app.host && (u.path ?: "").startsWith(app.path ?: "/")) return false
                if (u.host?.endsWith("supabase.co") == true) return false
                return try { startActivity(Intent(Intent.ACTION_VIEW, u)); true } catch (e: ActivityNotFoundException) { false }
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = cb
                return try { pickFile.launch(params.createIntent()); true } catch (e: ActivityNotFoundException) { fileCallback = null; false }
            }
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            // primeiro a tela anterior do próprio app (empresa, aba, funil); depois o histórico do navegador
            override fun handleOnBackPressed() {
                web.evaluateJavascript("(window.wsfBack && window.wsfBack()) ? 'ok' : ''") { r ->
                    if (r != null && r.contains("ok")) return@evaluateJavascript
                    if (web.canGoBack()) web.goBack() else finish()
                }
            }
        })

        if (savedInstanceState != null) web.restoreState(savedInstanceState)
        else web.loadUrl(BuildConfig.APP_URL + hashFrom(intent))

        if (Store.token(this) != null) NotifyWorker.schedule(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val h = hashFrom(intent)
        if (h.isNotEmpty()) web.evaluateJavascript("window.wsfOpen && window.wsfOpen(${JSONObject.quote(h)})", null)
    }

    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); web.saveState(outState) }

    private fun hashFrom(i: Intent?): String {
        val h = i?.getStringExtra(Notifier.EXTRA_HASH) ?: return ""
        return if (h.startsWith("#")) h else ""
    }

    private fun hasNotifyPermission(): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Ponte com a tela "Avisos no celular" do app web. */
    inner class Bridge {
        @JavascriptInterface
        fun status(): String = JSONObject()
            .put("registered", Store.token(this@MainActivity) != null)
            .put("permission", hasNotifyPermission())
            .put("battery", (getSystemService(POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName))
            .put("version", BuildConfig.VERSION_NAME)
            .toString()

        @JavascriptInterface
        fun deviceName(): String = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

        @JavascriptInterface
        fun registerDevice(token: String, url: String, key: String) {
            if (token.length < 40 || !url.startsWith("https://")) return
            Store.save(this@MainActivity, token, url, key)
            NotifyWorker.schedule(this@MainActivity)
            runOnUiThread { if (!hasNotifyPermission() && Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS) }
            NotifyWorker.runNow(this@MainActivity)
        }

        @JavascriptInterface
        fun unregister() { Store.clear(this@MainActivity); NotifyWorker.cancel(this@MainActivity) }

        @JavascriptInterface
        fun requestPermission() {
            runOnUiThread {
                if (Build.VERSION.SDK_INT >= 33 && !hasNotifyPermission()) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                else startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
            }
        }

        @JavascriptInterface
        fun checkNow() { NotifyWorker.runNow(this@MainActivity) }

        @SuppressLint("BatteryLife")
        @JavascriptInterface
        fun openBatterySettings() {
            runOnUiThread {
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
                } catch (e: Exception) {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                }
            }
        }
    }
}
