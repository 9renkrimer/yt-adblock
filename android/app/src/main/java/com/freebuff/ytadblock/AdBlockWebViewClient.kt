package com.freebuff.ytadblock

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.util.Log
import java.io.ByteArrayInputStream

/**
 * Wraps wry's WebViewClient and blocks requests before they go to the network.
 *
 * The block decision comes from the Rust `adblock` crate through JNI. All
 * other work still goes to the original client, so Tauri, the back button and
 * custom protocols keep working.
 */
class AdBlockWebViewClient(private val inner: WebViewClient?) : WebViewClient() {

    private val nativeReady: Boolean = try {
        // Force class loading here so a missing library fails once, not per request.
        AdBlockNative
        true
    } catch (t: Throwable) {
        Log.w(TAG, "Rust adblock is not available; requests are not blocked", t)
        false
    }

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        if (nativeReady && !request.isForMainFrame) {
            val url = request.url?.toString()
            if (url != null && AdBlockNative.isBlocked(url, view.url ?: "https://m.youtube.com/")) {
                Log.d(TAG, "blocked $url")
                return emptyResponse()
            }
        }
        return inner?.shouldInterceptRequest(view, request)
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        return inner?.shouldOverrideUrlLoading(view, request) ?: false
    }

    override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
        inner?.onPageStarted(view, url, favicon)
    }

    override fun onPageFinished(view: WebView, url: String) {
        inner?.onPageFinished(view, url)
    }

    override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
        inner?.doUpdateVisitedHistory(view, url, isReload)
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
        inner?.onReceivedError(view, request, error)
    }

    private fun emptyResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "utf-8",
            204,
            "No Content",
            mapOf("Cache-Control" to "no-store"),
            ByteArrayInputStream(ByteArray(0))
        )
    }

    private companion object {
        const val TAG = "YTAdBlock"
    }
}
