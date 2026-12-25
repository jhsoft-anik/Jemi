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
            // Downloaded model packs live in filesDir/model_packs and take
            // priority over bundled assets under /assets/models/.
            val packsDir = java.io.File(context.filesDir, "model_packs")
            val assetLoader = WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", object : WebViewAssetLoader.PathHandler {
                    override fun handle(rawPath: String): WebResourceResponse? {
                        if (rawPath.isBlank()) return null
                        // Depending on the webkit version the handler receives
                        // either the full "/assets/..." path or the stripped
                        // remainder — support both.
                        val normalized = "/" + rawPath.trimStart('/')
                        val isModelsPath = normalized.startsWith("/assets/models/") ||
                            normalized.startsWith("/models/")
                        if (isModelsPath) {
                            val fileName = normalized.substringAfterLast('/')
                            val packFile = java.io.File(packsDir, fileName)
                            if (packFile.exists()) {
                                return WebResourceResponse(
                                    mimeTypeFor(fileName), null, packFile.inputStream()
                                )
                            }
                        }
                        val assetPath = normalized
                            .removePrefix("/assets/")
                            .removePrefix("/")
                        return try {
                            WebResourceResponse(
                                mimeTypeFor(assetPath), null, context.assets.open(assetPath)
                            )
                        } catch (_: Exception) {
                            null
                        }
                    }
                })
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

private fun mimeTypeFor(path: String): String {
    val lower = path.lowercase()
    return when {
        lower.endsWith(".html") -> "text/html"
        lower.endsWith(".glb") || lower.endsWith(".vrm") -> "model/gltf-binary"
        lower.endsWith(".js") -> "text/javascript"
        lower.endsWith(".css") -> "text/css"
        lower.endsWith(".png") -> "image/png"
        lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
        lower.endsWith(".json") -> "application/json"
        else -> "application/octet-stream"
    }
}
