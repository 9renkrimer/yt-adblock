package com.freebuff.ytadblock

import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge

/**
 * Kotlin entry activity. It adds the two things Android needs and Tauri does
 * not expose:
 * - a WebViewClient wrapper that blocks ad requests through Rust;
 * - a chrome client wrapper that allows fullscreen video.
 *
 * Back inside a page is already handled by Tauri's AppPlugin
 * (`webView.canGoBack()` -> `goBack()`).
 */
class MainActivity : TauriActivity() {

    private var mainWebView: WebView? = null

    private var fullscreenContainer: View? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private var orientationBeforeFullscreen = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    private var systemUiBeforeFullscreen = 0
    private var hadFullscreenFlag = false

    private val fullscreenBackCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            exitFullscreen()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Added after Tauri's own callback, so it gets Back first.
        onBackPressedDispatcher.addCallback(this, fullscreenBackCallback)
    }

    override fun onWebViewCreate(webView: WebView) {
        super.onWebViewCreate(webView)
        mainWebView = webView
        // wry calls setWebView (and this callback) before it installs its own
        // clients. Post runs after wry's clients are in place.
        webView.post {
            installAdBlock(webView)
            installFullscreen(webView)
        }
    }

    private fun installAdBlock(webView: WebView) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            // getWebViewClient() is public from Android 8.0. Older phones
            // still get the injected script, but not request blocking.
            return
        }
        try {
            val inner: WebViewClient? = webView.webViewClient
            if (inner is AdBlockWebViewClient) return
            webView.webViewClient = AdBlockWebViewClient(inner)
        } catch (t: Throwable) {
            Log.w("YTAdBlock", "Could not install the adblock WebViewClient", t)
        }
    }

    private fun installFullscreen(webView: WebView) {
        if (webView !== mainWebView) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            val inner = webView.webChromeClient ?: return
            if (inner is FullscreenChromeClient) return
            webView.webChromeClient = FullscreenChromeClient(
                inner,
                showFullscreen = { view, callback -> enterFullscreen(view, callback) },
                hideFullscreen = { exitFullscreen() }
            )
        } catch (t: Throwable) {
            Log.w("YTAdBlock", "Could not install the fullscreen WebChromeClient", t)
        }
    }

    private fun enterFullscreen(view: View, callback: WebChromeClient.CustomViewCallback): Boolean {
        if (fullscreenContainer != null) {
            // Only one fullscreen view at a time.
            return false
        }
        val decor = window.decorView as? ViewGroup ?: return false

        val container = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(
                view,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        }
        decor.addView(
            container,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        fullscreenContainer = container
        fullscreenCallback = callback
        systemUiBeforeFullscreen = decor.systemUiVisibility
        hadFullscreenFlag =
            (window.attributes.flags and WindowManager.LayoutParams.FLAG_FULLSCREEN) != 0

        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        @Suppress("DEPRECATION")
        decor.systemUiVisibility =
            (View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)

        // YouTube fullscreen video is made for landscape. The manifest keeps
        // the activity alive across this rotation.
        orientationBeforeFullscreen = requestedOrientation
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        fullscreenBackCallback.isEnabled = true
        return true
    }

    private fun exitFullscreen() {
        val container = fullscreenContainer ?: return
        fullscreenContainer = null

        val callback = fullscreenCallback
        fullscreenCallback = null

        val decor = window.decorView
        (container.parent as? ViewGroup)?.removeView(container)
        if (!hadFullscreenFlag) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }
        @Suppress("DEPRECATION")
        decor.systemUiVisibility = systemUiBeforeFullscreen

        requestedOrientation = orientationBeforeFullscreen
        fullscreenBackCallback.isEnabled = false

        // Tell the WebView the view is gone. This can call onHideCustomView
        // again; the null container above stops the second pass.
        try {
            callback?.onCustomViewHidden()
        } catch (t: Throwable) {
            Log.w("YTAdBlock", "Could not close the fullscreen view", t)
        }
    }
}
