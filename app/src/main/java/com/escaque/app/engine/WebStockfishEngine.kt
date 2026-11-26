package com.escaque.app.engine

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class WebStockfishEngine(
    private val context: Context,
    private val host: ViewGroup?,
) : UciEngine() {

    override val name = "Stockfish 19 (WebAssembly)"

    private val main = Handler(Looper.getMainLooper())
    private var webView: WebView? = null

    inner class Bridge {
        /** Recibe una línea desde JavaScript. */
        @JavascriptInterface
        fun onLine(line: String) = receive(line)
    }

    /** Pasa la línea al motor UCI. */
    private fun receive(line: String) = onLine(line)

    /** Carga Stockfish en un WebView oculto. */
    @SuppressLint("SetJavaScriptEnabled")
    override suspend fun launchEngine() {
        val ready = waitFor("@ready", 45_000) {
            main.post {
                val loader = WebViewAssetLoader.Builder()
                    .addPathHandler("/assets/", WasmAwareAssetsHandler(context))
                    .build()
                val wv = WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    addJavascriptInterface(Bridge(), "AndroidEngine")
                    webViewClient = object : WebViewClient() {
                        /** Sirve los ficheros del motor desde assets. */
                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                            loader.shouldInterceptRequest(request.url)
                    }
                    alpha = 0f
                }
                host?.addView(wv, ViewGroup.LayoutParams(1, 1))
                webView = wv
                wv.loadUrl("https://appassets.androidplatform.net/assets/engine/engine.html")
            }
        }
        if (ready == null) {
            withContext(Dispatchers.Main) { close() }
            error("No se pudo cargar Stockfish WebAssembly")
        }
    }

    /** Envía una orden UCI al WebView. */
    override fun write(command: String) {
        val js = "escaque.send(${JSONObject.quote(command)})"
        main.post { webView?.evaluateJavascript(js, null) }
    }

    /** Destruye el WebView. */
    override fun close() {
        main.post {
            webView?.let { wv ->
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.removeJavascriptInterface("AndroidEngine")
                wv.destroy()
            }
            webView = null
        }
    }

    private class WasmAwareAssetsHandler(private val context: Context) : WebViewAssetLoader.PathHandler {
        /** Abre un fichero de assets con su tipo. */
        override fun handle(path: String): WebResourceResponse? = try {
            val mime = when {
                path.endsWith(".wasm") -> "application/wasm"
                path.endsWith(".js") -> "application/javascript"
                path.endsWith(".html") -> "text/html"
                else -> "application/octet-stream"
            }
            WebResourceResponse(mime, null, context.assets.open(path))
        } catch (e: IOException) {
            null
        }
    }
}
