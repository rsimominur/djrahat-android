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
import android.net.Uri

private data class PlayerVideo(
    val id: String,
    val title: String,
    val published: String,
    val thumbnail: String
)

/**
 * Native in-app video library. The player and playlist share one Activity and
 * one WebView. Tapping a playlist row changes only the YouTube iframe URL, so
 * another video can be played without returning to the previous screen.
 */
class YoutubePlayerActivity : Activity() {
    companion object {
        const val EXTRA_VIDEO_ID = "com.djrahat.app.extra.VIDEO_ID"
        const val EXTRA_VIDEO_TITLE = "com.djrahat.app.extra.VIDEO_TITLE"
        const val EXTRA_VIDEO_IDS = "com.djrahat.app.extra.VIDEO_IDS"
        const val EXTRA_VIDEO_TITLES = "com.djrahat.app.extra.VIDEO_TITLES"
        const val EXTRA_VIDEO_DATES = "com.djrahat.app.extra.VIDEO_DATES"
        const val EXTRA_VIDEO_THUMBNAILS = "com.djrahat.app.extra.VIDEO_THUMBNAILS"
        private const val PLAYER_ORIGIN = "https://com.djrahat.app/"
        private val VIDEO_ID_PATTERN = Regex("^[A-Za-z0-9_-]{11}$")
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

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        )
        window.statusBarColor = AndroidColor.BLACK
        window.navigationBarColor = AndroidColor.BLACK

        val selectedId = intent.getStringExtra(EXTRA_VIDEO_ID).orEmpty()
        if (!VIDEO_ID_PATTERN.matches(selectedId)) {
            Toast.makeText(this, "Invalid video ID", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val ids = intent.getStringArrayListExtra(EXTRA_VIDEO_IDS).orEmpty()
        val titles = intent.getStringArrayListExtra(EXTRA_VIDEO_TITLES).orEmpty()
        val dates = intent.getStringArrayListExtra(EXTRA_VIDEO_DATES).orEmpty()
        val thumbnails = intent.getStringArrayListExtra(EXTRA_VIDEO_THUMBNAILS).orEmpty()

        val videos = ids.mapIndexedNotNull { index, id ->
            if (!VIDEO_ID_PATTERN.matches(id)) return@mapIndexedNotNull null
            PlayerVideo(
                id = id,
                title = titles.getOrNull(index)?.takeIf { it.isNotBlank() } ?: "DJ Rahat Official Video",
                published = dates.getOrNull(index).orEmpty(),
                thumbnail = thumbnails.getOrNull(index)?.takeIf { it.startsWith("https://") }
                    ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"
            )
        }.toMutableList()

        if (videos.none { it.id == selectedId }) {
            videos.add(
                0,
                PlayerVideo(
                    selectedId,
                    intent.getStringExtra(EXTRA_VIDEO_TITLE).orEmpty().ifBlank { "DJ Rahat Video" },
                    "",
                    "https://i.ytimg.com/vi/$selectedId/hqdefault.jpg"
                )
            )
        }
        val selectedVideo = videos.first { it.id == selectedId }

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
            contentDescription = "Back to DJ Rahat"
            setColorFilter(AndroidColor.WHITE)
            background = null
            setOnClickListener { finish() }
        }
        toolbar.addView(closeButton, LinearLayout.LayoutParams(dp(48), dp(48)))

        val heading = TextView(this).apply {
            text = "DJ RAHAT  •  VIDEO LIBRARY"
            setTextColor(AndroidColor.WHITE)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL
        }
        toolbar.addView(heading, LinearLayout.LayoutParams(0, dp(56), 1f))
        content.addView(
            toolbar,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56))
        )

        val webContainer = FrameLayout(this).apply {
            setBackgroundColor(AndroidColor.BLACK)
        }
        webView = WebView(this).apply {
            setBackgroundColor(AndroidColor.BLACK)
            overScrollMode = View.OVER_SCROLL_NEVER
            // Keep the WebView video surface on the hardware-accelerated path.
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            settings.apply {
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
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        loading = ProgressBar(this).apply {
            isIndeterminate = true
            indeterminateTintList = android.content.res.ColorStateList.valueOf(AndroidColor.WHITE)
        }
        webContainer.addView(
            webView,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        webContainer.addView(
            loading,
            FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER)
        )
        content.addView(
            webContainer,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        status = TextView(this).apply {
            setTextColor(AndroidColor.LTGRAY)
            textSize = 10f
            gravity = Gravity.CENTER_VERTICAL
            text = "Loading video…"
            setPadding(dp(12), dp(5), dp(12), dp(5))
        }
        content.addView(
            status,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )

        root.addView(
            content,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        setContentView(root)

        activeChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                loading.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
                if (newProgress >= 100 && status.text.toString().startsWith("Loading")) {
                    status.text = "Player ready • Select another video below"
                }
            }

            override fun onConsoleMessage(consoleMessage: android.webkit.ConsoleMessage): Boolean {
                val message = consoleMessage.message()
                when {
                    message.startsWith("DJRAHAT_PLAYER_STATUS:") -> {
                        val text = message.substringAfter(":").take(180)
                        runOnUiThread { status.text = text }
                    }
                    message.startsWith("DJRAHAT_VIDEO_SELECTED:") -> {
                        val title = message.substringAfter(":").take(120)
                        runOnUiThread { status.text = "Now playing • $title" }
                    }
                    message.startsWith("DJRAHAT_PLAYER_ERROR:") -> {
                        val error = message.substringAfter(":")
                        runOnUiThread { status.text = "YouTube player error $error." }
                    }
                }
                return true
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
                root.addView(
                    view,
                    FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                )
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
        webView.webChromeClient = activeChromeClient

        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                loading.visibility = View.VISIBLE
                status.text = "Loading video library…"
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                loading.visibility = View.GONE
                if (status.text.toString().startsWith("Loading")) {
                    status.text = "Player ready • Select another video below"
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    loading.visibility = View.GONE
                    status.text = "Unable to load the player. Check your internet connection."
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return true
                val scheme = uri.scheme?.lowercase()
                if (scheme != "http" && scheme != "https") return true

                val host = uri.host?.lowercase().orEmpty()
                val isYouTubeHost = host == "youtube.com" ||
                    host.endsWith(".youtube.com") ||
                    host == "youtube-nocookie.com" ||
                    host.endsWith(".youtube-nocookie.com")

                if (isYouTubeHost && uri.path == "/watch") {
                    val nextId = uri.getQueryParameter("v").orEmpty()
                    if (VIDEO_ID_PATTERN.matches(nextId)) {
                        view?.evaluateJavascript("window.playVideo('$nextId')", null)
                    }
                    return true
                }

                if (request?.isForMainFrame == true &&
                    host != "djrahat.com" &&
                    host != "www.djrahat.com"
                ) return true

                return false
            }

            @Suppress("DEPRECATION")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                val uri = Uri.parse(url.orEmpty())
                val scheme = uri.scheme?.lowercase()
                if (scheme != "http" && scheme != "https") return true
                val host = uri.host?.lowercase().orEmpty()
                val isYouTubeHost = host == "youtube.com" || host.endsWith(".youtube.com") ||
                    host == "youtube-nocookie.com" || host.endsWith(".youtube-nocookie.com")
                if (isYouTubeHost && uri.path == "/watch") {
                    val nextId = uri.getQueryParameter("v").orEmpty()
                    if (VIDEO_ID_PATTERN.matches(nextId)) {
                        view?.evaluateJavascript("window.playVideo('$nextId')", null)
                    }
                    return true
                }
                return false
            }
        }

        val page = buildPlayerPage(videos, selectedVideo)
        webView.loadDataWithBaseURL(PLAYER_ORIGIN, page, "text/html", "UTF-8", null)
    }

    private fun buildPlayerPage(videos: List<PlayerVideo>, selected: PlayerVideo): String {
        val playlistRows = videos.joinToString("\n") { video ->
            val selectedClass = if (video.id == selected.id) " selected" else ""
            """
                <button class="video-row$selectedClass" type="button"
                    data-video-id="%s"
                    data-video-title="%s"
                    onclick="selectVideo(this)">
                    <img src="%s" alt="" loading="lazy">
                    <span class="video-copy">
                        <strong>%s</strong>
                        <small>%s</small>
                        <em>%s</em>
                    </span>
                </button>
            """.trimIndent().format(
                escapeHtml(video.id),
                escapeHtml(video.title),
                escapeHtml(video.thumbnail),
                escapeHtml(video.title),
                escapeHtml(video.published.ifBlank { "DJ Rahat • Official video" }),
                if (video.id == selected.id) "NOW PLAYING" else "TAP TO PLAY"
            )
        }

        val initialUrl = "https://www.youtube.com/embed/" + selected.id +
            "?autoplay=1&controls=1&fs=1&playsinline=1&rel=0&enablejsapi=1&origin=https%3A%2F%2Fcom.djrahat.app"
        val safeSelectedTitle = escapeHtml(selected.title)
        return """
            <!doctype html>
            <html lang="en">
            <head>
                <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
                <meta name="referrer" content="strict-origin">
                <style>
                    * { box-sizing: border-box; }
                    html, body { margin:0; padding:0; width:100%; min-height:100%; background:#080808; color:#fff; font-family:Arial,sans-serif; }
                    body { padding-bottom:18px; }
                    .player-panel { position:sticky; top:0; z-index:20; padding:10px 12px 12px; background:#080808; box-shadow:0 5px 16px rgba(0,0,0,.55); }
                    .eyebrow { color:#e21b2d; font-size:10px; letter-spacing:1.7px; font-weight:700; margin:0 0 7px; }
                    .player-frame { width:100%; height:270px; min-height:200px; background:#000; border-radius:12px; overflow:hidden; }
                    iframe { display:block; width:100%; height:270px; min-height:200px; border:0; background:#000; }
                    #now-title { color:#fff; font-size:14px; line-height:1.35; font-weight:700; margin:9px 0 0; }
                    .section-title { margin:16px 14px 10px; color:#fff; font-size:16px; font-weight:800; }
                    .video-list { padding:0 12px; display:flex; flex-direction:column; gap:9px; }
                    .video-row { display:flex; align-items:center; gap:11px; width:100%; padding:9px; border:1px solid #292020; border-radius:13px; text-align:left; background:#171313; color:#fff; }
                    .video-row.selected { border-color:#e21b2d; background:#301116; }
                    .video-row img { width:124px; height:72px; flex:0 0 124px; object-fit:cover; border-radius:8px; background:#000; }
                    .video-copy { display:flex; min-width:0; flex-direction:column; gap:5px; }
                    .video-copy strong { font-size:12px; line-height:1.35; font-weight:700; }
                    .video-copy small { color:#aaa2a2; font-size:10px; }
                    .video-copy em { color:#e21b2d; font-style:normal; font-size:9px; letter-spacing:1px; font-weight:800; }
                </style>
            </head>
            <body>
                <section class="player-panel">
                    <p class="eyebrow">NOW PLAYING • DJ RAHAT</p>
                    <div class="player-frame">
                        <iframe id="yt-player" width="100%" height="270"
                            src="$initialUrl"
                            title="$safeSelectedTitle"
                            referrerpolicy="strict-origin"
                            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share"
                            allowfullscreen></iframe>
                    </div>
                    <h1 id="now-title">$safeSelectedTitle</h1>
                </section>
                <h2 class="section-title">Choose another video</h2>
                <div class="video-list" id="video-list">
                    $playlistRows
                </div>
                <script>
                    var ytPlayer = null;
                    var pendingVideoId = null;

                    function reportPlayerStatus(message) {
                        console.log('DJRAHAT_PLAYER_STATUS:' + message);
                    }

                    function onYouTubeIframeAPIReady() {
                        ytPlayer = new YT.Player('yt-player', {
                            events: {
                                onReady: function(event) {
                                    reportPlayerStatus('YouTube player ready');
                                    if (pendingVideoId) {
                                        event.target.loadVideoById(pendingVideoId);
                                        pendingVideoId = null;
                                    } else {
                                        event.target.playVideo();
                                    }
                                },
                                onStateChange: function(event) {
                                    if (event.data === YT.PlayerState.PLAYING) {
                                        reportPlayerStatus('Playing video');
                                    } else if (event.data === YT.PlayerState.PAUSED) {
                                        reportPlayerStatus('Video paused');
                                    }
                                },
                                onError: function(event) {
                                    console.log('DJRAHAT_PLAYER_ERROR:' + event.data);
                                    var details = {
                                        2: 'Invalid video request (error 2).',
                                        5: 'YouTube HTML5 player error (error 5).',
                                        100: 'This video is unavailable or private (error 100).',
                                        101: 'The owner does not allow embedded playback (error 101).',
                                        150: 'The owner does not allow embedded playback (error 150).',
                                        153: 'YouTube did not receive the required app identity / Referer (error 153).'
                                    };
                                    reportPlayerStatus(details[event.data] || ('YouTube playback error ' + event.data));
                                },
                                onAutoplayBlocked: function() {
                                    reportPlayerStatus('Autoplay blocked. Tap Play in the player.');
                                }
                            }
                        });
                    }

                    function playVideo(id, title) {
                        if (!/^[A-Za-z0-9_-]{11}$/.test(id)) return;
                        var frame = document.getElementById('yt-player');
                        frame.title = title;
                        document.getElementById('now-title').textContent = title;
                        var rows = document.querySelectorAll('.video-row');
                        rows.forEach(function(row) {
                            var active = row.getAttribute('data-video-id') === id;
                            row.classList.toggle('selected', active);
                            var label = row.querySelector('em');
                            if (label) label.textContent = active ? 'NOW PLAYING' : 'TAP TO PLAY';
                        });
                        if (ytPlayer && typeof ytPlayer.loadVideoById === 'function') {
                            ytPlayer.loadVideoById(id);
                        } else {
                            pendingVideoId = id;
                            frame.src = 'https://www.youtube.com/embed/' + encodeURIComponent(id) +
                                '?autoplay=1&controls=1&fs=1&playsinline=1&rel=0&enablejsapi=1&origin=https%3A%2F%2Fcom.djrahat.app';
                        }
                        console.log('DJRAHAT_VIDEO_SELECTED:' + title);
                        reportPlayerStatus('Loading selected video…');
                        window.scrollTo({ top: 0, behavior: 'smooth' });
                    }
                    window.playVideo = playVideo;
                    function selectVideo(button) {
                        playVideo(button.getAttribute('data-video-id'), button.getAttribute('data-video-title'));
                    }

                    var tag = document.createElement('script');
                    tag.src = 'https://www.youtube.com/iframe_api';
                    var firstScript = document.getElementsByTagName('script')[0];
                    firstScript.parentNode.insertBefore(tag, firstScript);
                </script>
            </body>
            </html>
        """.trimIndent()
    }

    private fun escapeHtml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace('"'.toString(), "&quot;")
        .replace("'", "&#39;")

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
            webView.removeAllViews()
            webView.destroy()
        }
        super.onDestroy()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
