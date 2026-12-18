package com.djrahat.app

import android.app.Activity
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.ConsoleMessage
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast

/**
 * Hosts YouTube in a native Activity, separate from Compose/LazyColumn rendering.
 * Playback remains inside the DJ Rahat app and retains YouTube's native embed controls.
 */
class YoutubePlayerActivity : Activity() {
    companion object {
        const val EXTRA_VIDEO_ID = "com.djrahat.app.extra.VIDEO_ID"
        const val EXTRA_VIDEO_TITLE = "com.djrahat.app.extra.VIDEO_TITLE"
        private const val APP_REFERER = "https://com.djrahat.app/"
    }

    private lateinit var root: FrameLayout
    private lateinit var content: LinearLayout
    private lateinit var webView: WebView
    private lateinit var loading: ProgressBar
    private lateinit var status: TextView
    private var fullscreenView: View? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    private var activeChromeClient: WebChromeClient? = null
    private var originalSystemUi = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        )
        window.statusBarColor = AndroidColor.BLACK
        window.navigationBarColor = AndroidColor.BLACK

        val videoId = intent.getStringExtra(EXTRA_VIDEO_ID).orEmpty()
        val videoTitle = intent.getStringExtra(EXTRA_VIDEO_TITLE).orEmpty()
        if (!videoId.matches(Regex("^[A-Za-z0-9_-]{11}$"))) {
            Toast.makeText(this, "Invalid video ID", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        root = FrameLayout(this).apply { setBackgroundColor(AndroidColor.BLACK) }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(AndroidColor.BLACK)
        }

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(4), dp(14), dp(4))
            setBackgroundColor(AndroidColor.rgb(18, 15, 16))
        }
        val closeButton = ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            contentDescription = "Close video player"
            setColorFilter(AndroidColor.WHITE)
            background = null
            setOnClickListener { finish() }
        }
        toolbar.addView(closeButton, LinearLayout.LayoutParams(dp(48), dp(48)))

        val title = TextView(this).apply {
            text = videoTitle.ifBlank { "DJ Rahat Video" }
            setTextColor(AndroidColor.WHITE)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 2
            gravity = Gravity.CENTER_VERTICAL
        }
        toolbar.addView(title, LinearLayout.LayoutParams(0, dp(56), 1f))
        content.addView(toolbar, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(56)
        ))

        val playerContainer = FrameLayout(this).apply {
            setBackgroundColor(AndroidColor.BLACK)
        }
        webView = WebView(this)
        webView.setBackgroundColor(AndroidColor.BLACK)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadsImagesAutomatically = true
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            loadWithOverviewMode = true
            useWideViewPort = true
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        loading = ProgressBar(this).apply {
            isIndeterminate = true
            indeterminateTintList = android.content.res.ColorStateList.valueOf(AndroidColor.WHITE)
        }
        playerContainer.addView(webView, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        playerContainer.addView(loading, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER))
        content.addView(playerContainer, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(270)
        ))

        status = TextView(this).apply {
            setTextColor(AndroidColor.LTGRAY)
            textSize = 12f
            gravity = Gravity.CENTER
            text = "Loading YouTube player…"
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        content.addView(status, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        root.addView(content, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        setContentView(root)

        activeChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                loading.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
            }

            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (fullscreenView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                fullscreenView = view
                fullscreenCallback = callback
                originalSystemUi = window.decorView.systemUiVisibility
                content.visibility = View.GONE
                root.addView(view, FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                ))
                window.decorView.systemUiVisibility =
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            }

            override fun onHideCustomView() {
                fullscreenView?.let { root.removeView(it) }
                fullscreenView = null
                content.visibility = View.VISIBLE
                window.decorView.systemUiVisibility = originalSystemUi
                fullscreenCallback?.onCustomViewHidden()
                fullscreenCallback = null
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                loading.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
            }
            override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
                val message = consoleMessage.message()
                when {
                    message == "DJRAHAT_PLAYER_READY" -> runOnUiThread {
                        loading.visibility = View.GONE
                        status.text = "YouTube player is ready. Tap Play if playback does not start."
                    }
                    message == "DJRAHAT_AUTOPLAY_BLOCKED" -> runOnUiThread {
                        loading.visibility = View.GONE
                        status.text = "Automatic playback was blocked. Tap Play in the YouTube player."
                    }
                    message.startsWith("DJRAHAT_PLAYER_ERROR:") -> {
                        val code = message.substringAfter(":").toIntOrNull()
                        val details = when (code) {
                            2 -> "Invalid video request (error 2)."
                            5 -> "YouTube HTML5 player error (error 5)."
                            100 -> "This video is unavailable or private (error 100)."
                            101, 150 -> "The video owner does not allow in-app embedding (error $code)."
                            153 -> "YouTube did not receive the app identity / Referer (error 153)."
                            else -> "YouTube playback error ${code ?: "unknown"}."
                        }
                        runOnUiThread {
                            loading.visibility = View.GONE
                            status.text = details
                        }
                    }
                    message == "DJRAHAT_PLAYER_TIMEOUT" -> runOnUiThread {
                        loading.visibility = View.GONE
                        status.text = "YouTube did not respond. Check internet access and retry."
                    }
                }
                return true
            }
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (fullscreenView != null) { callback.onCustomViewHidden(); return }
                fullscreenView = view
                fullscreenCallback = callback
                originalSystemUi = window.decorView.systemUiVisibility
                content.visibility = View.GONE
                root.addView(view, FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                ))
                window.decorView.systemUiVisibility =
                    View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            }
            override fun onHideCustomView() {
                fullscreenView?.let { root.removeView(it) }
                fullscreenView = null
                content.visibility = View.VISIBLE
                window.decorView.systemUiVisibility = originalSystemUi
                fullscreenCallback?.onCustomViewHidden()
                fullscreenCallback = null
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                loading.visibility = View.VISIBLE
                status.text = "Loading video…"
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                loading.visibility = View.GONE
                if (status.text.toString().startsWith("Loading")) {
                    status.text = "Waiting for YouTube player…"
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    loading.visibility = View.GONE
                    status.text = "Unable to load the video. Check your internet connection and retry."
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val scheme = request?.url?.scheme?.lowercase()
                return scheme != "http" && scheme != "https"
            }

            @Suppress("DEPRECATION")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                val scheme = android.net.Uri.parse(url.orEmpty()).scheme?.lowercase()
                return scheme != "http" && scheme != "https"
            }
        }

        val html = """
            <!doctype html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
              <meta name="referrer" content="strict-origin-when-cross-origin">
              <style>
                html, body { margin: 0; padding: 0; width: 100%; height: 100%; overflow: hidden; background: #000; }
                iframe { display: block; width: 100%; height: 100%; border: 0; background: #000; }
              </style>
            </head>
            <body>
              <iframe id="player" width="100%" height="100%"
                src="https://www.youtube.com/embed/$videoId?autoplay=1&controls=1&fs=1&playsinline=1&rel=0&enablejsapi=1&origin=https%3A%2F%2Fcom.djrahat.app&widget_referrer=https%3A%2F%2Fcom.djrahat.app%2F"
                title="DJ Rahat video player"
                referrerpolicy="strict-origin-when-cross-origin"
                allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
                allowfullscreen>
              </iframe>
              <script>
                var tag = document.createElement('script');
                tag.src = "https://www.youtube.com/iframe_api";
                var firstScript = document.getElementsByTagName('script')[0];
                firstScript.parentNode.insertBefore(tag, firstScript);
                function onYouTubeIframeAPIReady() {
                  new YT.Player('player', {
                    events: {
                      onReady: function() { console.log('DJRAHAT_PLAYER_READY'); },
                      onError: function(event) { console.log('DJRAHAT_PLAYER_ERROR:' + event.data); },
                      onAutoplayBlocked: function() { console.log('DJRAHAT_AUTOPLAY_BLOCKED'); }
                    }
                  });
                }
                setTimeout(function() { console.log('DJRAHAT_PLAYER_TIMEOUT'); }, 20000);
              </script>
            </body>
            </html>
        """.trimIndent()

        // Keep the app's registered applicationId as YouTube's required Referer identity.
        webView.loadDataWithBaseURL(APP_REFERER, html, "text/html", "UTF-8", null)
    }

    override fun onResume() {
        super.onResume()
        if (::webView.isInitialized) webView.onResume()
    }

    override fun onPause() {
        if (::webView.isInitialized) webView.onPause()
        super.onPause()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (fullscreenView != null) {
            activeChromeClient?.onHideCustomView()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.clearHistory()
            webView.removeAllViews()
            webView.destroy()
        }
        super.onDestroy()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
