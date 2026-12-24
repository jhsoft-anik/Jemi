package com.jhsoft.avataragent.ui

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AvatarWebView(
    modifier: Modifier = Modifier,
    initialModelPath: String,
    initialModelName: String,
    onWebViewReady: (WebView) -> Unit,
    onModelLoaded: (String) -> Unit,
    onModelError: (String) -> Unit
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            val assetLoader = WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
                .build()

            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                setBackgroundColor(Color.TRANSPARENT)

                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                settings.allowFileAccess = false
                settings.mediaPlaybackRequiresUserGesture = false

                addJavascriptInterface(object {
                    @JavascriptInterface
                    fun onModelLoaded(name: String) {
                        post { onModelLoaded(name) }
                    }

                    @JavascriptInterface
                    fun onModelError(error: String) {
                        post { onModelError(error) }
                    }
                }, "AndroidAvatar")

                webChromeClient = object : WebChromeClient() {
                    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                        if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                            post { onModelError("JS Error: ${consoleMessage.message()}") }
                        }
                        return super.onConsoleMessage(consoleMessage)
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView,
                        request: WebResourceRequest
                    ): WebResourceResponse? {
                        return assetLoader.shouldInterceptRequest(request.url)
                    }

                    override fun onPageFinished(view: WebView, url: String?) {
                        super.onPageFinished(view, url)
                        view.evaluateJavascript(
                            "window.AvatarBridge?.loadModel(${JSONObject.quote(initialModelPath)}, ${JSONObject.quote(initialModelName)})",
                            null
                        )
                    }
                }

                loadUrl("https://appassets.androidplatform.net/assets/avatar_viewer.html")
                onWebViewReady(this)
            }
        }
    )
}
