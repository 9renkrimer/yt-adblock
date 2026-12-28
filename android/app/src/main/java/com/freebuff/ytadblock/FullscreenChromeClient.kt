package com.freebuff.ytadblock

import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView

/**
 * wry's chrome client rejects every fullscreen request, because it calls
 * `onCustomViewHidden` immediately. This wrapper shows the video view instead
 * and passes every other call to wry's client.
 */
class FullscreenChromeClient(
    private val inner: WebChromeClient,
    private val showFullscreen: (View, WebChromeClient.CustomViewCallback) -> Boolean,
    private val hideFullscreen: () -> Unit
) : WebChromeClient() {

    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
        if (!showFullscreen(view, callback)) {
            callback.onCustomViewHidden()
        }
    }

    @Deprecated("Deprecated in Android, kept for the fullscreen contract")
    override fun onShowCustomView(
        view: View,
        requestedOrientation: Int,
        callback: CustomViewCallback
    ) {
        onShowCustomView(view, callback)
    }

    override fun onHideCustomView() {
        hideFullscreen()
    }

    override fun onPermissionRequest(request: PermissionRequest) {
        inner.onPermissionRequest(request)
    }

    override fun getDefaultVideoPoster(): Bitmap? {
        return inner.defaultVideoPoster
    }

    override fun onJsAlert(view: WebView, url: String, message: String, result: JsResult): Boolean {
        return inner.onJsAlert(view, url, message, result)
    }

    override fun onJsConfirm(view: WebView, url: String, message: String, result: JsResult): Boolean {
        return inner.onJsConfirm(view, url, message, result)
    }

    override fun onJsPrompt(
        view: WebView,
        url: String,
        message: String,
        defaultValue: String,
        result: JsPromptResult
    ): Boolean {
        return inner.onJsPrompt(view, url, message, defaultValue, result)
    }

    override fun onGeolocationPermissionsShowPrompt(
        origin: String,
        callback: GeolocationPermissions.Callback
    ) {
        inner.onGeolocationPermissionsShowPrompt(origin, callback)
    }

    override fun onShowFileChooser(
        webView: WebView,
        filePathCallback: ValueCallback<Array<Uri>>?,
        fileChooserParams: FileChooserParams
    ): Boolean {
        return inner.onShowFileChooser(webView, filePathCallback, fileChooserParams)
    }

    override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
        return inner.onConsoleMessage(consoleMessage)
    }

    override fun onReceivedTitle(view: WebView, title: String) {
        inner.onReceivedTitle(view, title)
    }

    override fun onProgressChanged(view: WebView, newProgress: Int) {
        inner.onProgressChanged(view, newProgress)
    }
}
