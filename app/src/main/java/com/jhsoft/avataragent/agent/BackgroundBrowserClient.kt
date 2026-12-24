package com.jhsoft.avataragent.agent

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

object BackgroundBrowserClient {
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun fetchRenderedText(context: Context, url: String): String {
        if (!url.startsWith("http")) return "সঠিক http/https URL দিন।"
        val result = CompletableDeferred<String>()
        val mainHandler = Handler(Looper.getMainLooper())

        mainHandler.post {
            try {
                val wv = WebView(context.applicationContext)
                wv.settings.javaScriptEnabled = true
                wv.settings.domStorageEnabled = true
                wv.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, loadedUrl: String?) {
                        super.onPageFinished(view, loadedUrl)
                        mainHandler.postDelayed({
                            view.evaluateJavascript(
                                "(function(){ return document.body ? document.body.innerText.slice(0, 3500) : ''; })()"
                            ) { raw ->
                                val clean = raw?.trim('"')
                                    ?.replace("\\n", "\n")
                                    ?.replace("\\\"", "\"")
                                    .orEmpty()
                                if (!result.isCompleted) result.complete(clean.ifBlank { "পেজে কোনো টেক্সট পাওয়া যায়নি।" })
                                wv.destroy()
                            }
                        }, 1200)
                    }
                }
                wv.loadUrl(url)
            } catch (e: Exception) {
                if (!result.isCompleted) result.complete("Background Browser error: ${e.localizedMessage}")
            }
        }

        return withTimeoutOrNull(14000) { result.await() }
            ?: "ওয়েবসাইট লোড হতে বেশি সময় নিয়েছে (Timeout)।"
    }
}
