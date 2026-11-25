package com.example.novastreammobile.data.scraper

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object HeadlessWebViewScraper {

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun extractVideoUrl(context: Context, episodeUrl: String): String? = suspendCancellableCoroutine { continuation ->
        Handler(Looper.getMainLooper()).post {
            val webView = WebView(context)
            webView.settings.javaScriptEnabled = true
            webView.settings.domStorageEnabled = true
            webView.settings.mediaPlaybackRequiresUserGesture = false
            webView.settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

            var found = false

            webView.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val url = request?.url?.toString() ?: return null

                    // Look for common video stream formats
                    if (!found && (url.contains(".m3u8") || url.contains(".mp4") || url.contains("/master.m3u8"))) {
                        found = true
                        Handler(Looper.getMainLooper()).post {
                            webView.stopLoading()
                            webView.destroy()
                        }
                        if (continuation.isActive) {
                            continuation.resume(url)
                        }
                    }
                    return super.shouldInterceptRequest(view, request)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    // If not found after a certain time, inject JS to extract <video> src
                    view?.evaluateJavascript(
                        "(function() { " +
                            "var video = document.querySelector('video'); " +
                            "if(video) return video.src; " +
                            "return null; " +
                            "})();"
                    ) { result ->
                        if (!found && result != null && result != "null" && result.startsWith("\"http")) {
                            found = true
                            val cleanUrl = result.replace("\"", "")
                            Handler(Looper.getMainLooper()).post {
                                webView.stopLoading()
                                webView.destroy()
                            }
                            if (continuation.isActive) {
                                continuation.resume(cleanUrl)
                            }
                        }
                    }
                }
            }

            webView.loadUrl(episodeUrl)

            continuation.invokeOnCancellation {
                Handler(Looper.getMainLooper()).post {
                    webView.stopLoading()
                    webView.destroy()
                }
            }
        }
    }
}
