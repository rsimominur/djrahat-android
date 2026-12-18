package com.djrahat.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.Toast
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.view.View
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.browser.customtabs.CustomTabsIntent
import androidx.activity.compose.setContent
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.xml.parsers.DocumentBuilderFactory

private val Bg = Color(0xFF080808)
private val Panel = Color(0xFF171313)
private val Red = Color(0xFFE21B2D)
private val Muted = Color(0xFFAAA2A2)
private const val SITE = "https://djrahat.com/"
private const val SPOTIFY = "https://open.spotify.com/artist/6bnSCFBsyoGrUZGgojxnIc"
private const val YOUTUBE = "https://www.youtube.com/@djrahat"
private const val YOUTUBE_APP_ORIGIN = "https://com.djrahat.app"
private const val SUPABASE_URL = "https://vegpurufaspkcdeilnnv.supabase.co"
private const val SUPABASE_ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InZlZ3B1cnVmYXNwa2NkZWlsbm52Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3NjQwOTI3MjcsImV4cCI6MjA3OTY2ODcyN30.-46t4N26GThk2Bkzz91VsZoNdE3Fvlz4En0tePFX22w"

data class Track(val id: Int, val title: String, val url: String, val artist: String = "DJ Rahat", val coverUrl: String? = null)
private data class ArtistVideo(val id: String, val title: String, val published: String = "", val thumbnail: String = "https://i.ytimg.com/vi/$id/hqdefault.jpg", val hashtags: String = "")
private data class VideoLoadResult(val videos: List<ArtistVideo>, val error: String? = null)

private val fallbackVideos = listOf(
    ArtistVideo("jHduRTsgmmU", "DJ Rahat x Parvez Sazzad | Bangla Folk Mashup | 2027 Bangla Popular 10 Songs"),
    ArtistVideo("7gRqKZBbDxU", "DJ Rahat x Meer Masum x Dilruba Khan - Pagol Mon"),
    ArtistVideo("WUyxhCY8e-4", "DJ Rahat x Tasnim Anika x Hasib - Love Mashup"),
    ArtistVideo("oG858xRkkxI", "DJ Rahat feat. Shohag & Iftekharul Islam"),
    ArtistVideo("U_UBGYWEhs8", "DJ Rahat x Sathi Khan x Adib - Pagol Sara Dunia"),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DJRahatApp() }
    }
}

private data class TrackLoadResult(val tracks: List<Track>, val error: String? = null)


private fun normalizeVideoTitle(raw: String): String? {
    val hashtagPattern = Regex("#[\\p{L}\\p{N}_]+")
    val htmlPattern = Regex("<[^>]*>")
    val channelLinkLabel = Regex(
        "(?i)^(website|url|wikipedia|youtube|instagram|facebook|spotify|apple music|amazon prime|deezer|tidal)$"
    )

    return raw.lineSequence()
        .map { line ->
            line.replace(htmlPattern, " ")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace(hashtagPattern, " ")
                .replace(Regex("\\s+"), " ")
                .trim(' ', '-', '|', '•', ':', '·', '*')
        }
        .firstOrNull { line ->
            line.length >= 4 &&
                line.any { it.isLetter() } &&
                !line.startsWith("http", ignoreCase = true) &&
                !channelLinkLabel.matches(line) &&
                !line.equals("DJ Rahat", ignoreCase = true) &&
                !line.equals("official video", ignoreCase = true)
        }
}

private fun videoHashtags(vararg values: String): String =
    Regex("#[\\p{L}\\p{N}_]+")
        .findAll(values.joinToString(" "))
        .map { it.value }
        .distinct()
        .take(8)
        .joinToString(" ")

private fun fetchYoutubeOembedTitle(videoId: String): String? {
    var connection: HttpURLConnection? = null
    return try {
        val videoUrl = Uri.encode("https://www.youtube.com/watch?v=$videoId")
        connection = URL("https://www.youtube.com/oembed?url=$videoUrl&format=json")
            .openConnection() as HttpURLConnection
        connection.connectTimeout = 6000
        connection.readTimeout = 6000
        connection.requestMethod = "GET"
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty(
            "User-Agent",
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36"
        )

        if (connection.responseCode !in 200..299) return null

        val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        normalizeVideoTitle(json.optString("title"))
    } catch (_: Exception) {
        null
    } finally {
        connection?.disconnect()
    }
}


private fun fetchYoutubeDurationSeconds(videoId: String): Int? {
    var connection: HttpURLConnection? = null
    return try {
        connection = URL("https://www.youtube.com/watch?v=$videoId&hl=en")
            .openConnection() as HttpURLConnection
        connection.instanceFollowRedirects = true
        connection.connectTimeout = 8000
        connection.readTimeout = 8000
        connection.requestMethod = "GET"
        connection.setRequestProperty(
            "User-Agent",
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        )
        connection.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
        connection.setRequestProperty("Accept", "text/html,application/xhtml+xml")

        if (connection.responseCode !in 200..299) return null

        val html = connection.inputStream.bufferedReader().use { reader ->
            val text = StringBuilder()
            val buffer = CharArray(8192)
            while (text.length < 2_500_000) {
                val count = reader.read(buffer)
                if (count < 0) break
                text.append(buffer, 0, count)
            }
            text.toString()
        }

        val jsonDuration = Regex("""["']lengthSeconds["']\s*:\s*["'](\d+)["']""")
            .find(html)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
        if (jsonDuration != null) return jsonDuration

        val durationTag = Regex(
            """<meta[^>]+itemprop=["']duration["'][^>]+content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        ).find(html)?.groupValues?.getOrNull(1)
            ?: Regex(
                """<meta[^>]+content=["']([^"']+)["'][^>]+itemprop=["']duration["']""",
                RegexOption.IGNORE_CASE
            ).find(html)?.groupValues?.getOrNull(1)

        val iso = durationTag?.let {
            Regex("""PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""", RegexOption.IGNORE_CASE)
                .matchEntire(it)
        } ?: return null

        val hours = iso.groupValues.getOrNull(1)?.toIntOrNull() ?: 0
        val minutes = iso.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
        val seconds = iso.groupValues.getOrNull(3)?.toIntOrNull() ?: 0
        hours * 3600 + minutes * 60 + seconds
    } catch (_: Exception) {
        null
    } finally {
        connection?.disconnect()
    }
}

/**
 * A full-length video is strictly longer than three minutes. Videos whose
 * duration cannot be confirmed are hidden rather than accidentally showing Shorts.
 */
private suspend fun filterLongFormVideos(videos: List<ArtistVideo>): List<ArtistVideo> =
    coroutineScope {
        val requestLimit = Semaphore(4)
        videos.map { video ->
            async(Dispatchers.IO) {
                requestLimit.withPermit {
                    val durationSeconds = fetchYoutubeDurationSeconds(video.id)
                    if (durationSeconds != null && durationSeconds > 180) video else null
                }
            }
        }.awaitAll().filterNotNull()
    }

private suspend fun loadVideos(): VideoLoadResult = withContext(Dispatchers.IO) {
    var connection: HttpURLConnection? = null
    try {
        val feed = "https://www.youtube.com/feeds/videos.xml?channel_id=UCY03B6EnoJv9lDUq-Z-JLtg"
        connection = URL(feed).openConnection() as HttpURLConnection
        connection.connectTimeout = 12000
        connection.readTimeout = 15000
        connection.setRequestProperty(
            "User-Agent",
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0 Mobile Safari/537.36"
        )
        connection.setRequestProperty("Accept", "application/atom+xml,application/xml,text/xml")
        val code = connection.responseCode
        if (code !in 200..299) throw IllegalStateException("YouTube feed returned HTTP $code")

        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "") }
            runCatching { setAttribute("http://javax.xml.XMLConstants/property/accessExternalSchema", "") }
        }
        val document = factory.newDocumentBuilder().parse(connection.inputStream)
        val entries = document.getElementsByTagName("entry")
        val fetched = buildList {
            for (index in 0 until entries.length) {
                val entry = entries.item(index) as? org.w3c.dom.Element ?: continue
                val id = entry.getElementsByTagName("yt:videoId").item(0)?.textContent?.trim().orEmpty()
                if (id.isBlank()) continue

                // Atom <title> is the video's title. Do not use media:title here:
                // some feeds expose channel link metadata (for example "Website") there.
                val atomTitle = entry.getElementsByTagName("title").item(0)?.textContent?.trim().orEmpty()
                val mediaTitle = entry.getElementsByTagName("media:title").item(0)?.textContent?.trim().orEmpty()
                val description = entry.getElementsByTagName("media:description").item(0)?.textContent?.trim().orEmpty()
                val title = normalizeVideoTitle(atomTitle)
                    ?: normalizeVideoTitle(mediaTitle)
                    ?: "DJ Rahat Official Video"
                val tags = videoHashtags(atomTitle, mediaTitle, description)
                val published = entry.getElementsByTagName("published").item(0)?.textContent?.take(10).orEmpty()
                val media = entry.getElementsByTagName("media:thumbnail")
                val thumbnail = if (media.length > 0) {
                    (media.item(0) as? org.w3c.dom.Element)
                        ?.getAttribute("url")
                        ?.takeIf { it.startsWith("https://") }
                } else null

                add(
                    ArtistVideo(
                        id = id,
                        title = title,
                        published = published,
                        thumbnail = thumbnail ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                        hashtags = tags
                    )
                )
            }
        }

        // If the Atom title contains only hashtags, ask YouTube oEmbed for the real title.
        // Resolve missing titles concurrently so a long library does not wait on serial requests.
        val titledVideos = coroutineScope {
            fetched.map { video ->
                async(Dispatchers.IO) {
                    if (video.title == "DJ Rahat Official Video") {
                        val officialTitle = fetchYoutubeOembedTitle(video.id)
                        val knownTitle = fallbackVideos.firstOrNull { it.id == video.id }?.title
                        val uniqueFallback = "DJ Rahat Video • ${video.id}"
                        video.copy(title = officialTitle ?: knownTitle ?: uniqueFallback)
                    } else {
                        video
                    }
                }
            }.awaitAll()
        }

        val merged = (titledVideos + fallbackVideos)
            .distinctBy { it.id }
            .filterNot {
                it.title.startsWith("DJ Rahat Video •") ||
                    it.title.equals("DJ Rahat Official Video", ignoreCase = true)
            }
            .take(30)
        val longFormVideos = filterLongFormVideos(merged)
        VideoLoadResult(
            longFormVideos,
            when {
                longFormVideos.isEmpty() ->
                    "No confirmed full-length videos were found. Shorts and videos with unknown duration are hidden."
                fetched.isEmpty() ->
                    "Showing confirmed full-length featured videos; the live channel feed was unavailable."
                else -> null
            }
        )
    } catch (e: Exception) {
        val featuredLongForm = filterLongFormVideos(fallbackVideos)
        VideoLoadResult(
            featuredLongForm,
            "Live channel list could not be refreshed: ${e.localizedMessage ?: e.javaClass.simpleName}. Only confirmed full-length videos are shown."
        )
    } finally {
        connection?.disconnect()
    }
}



private val appleAlbumToTrackId = mapOf(
    1696160806L to 1,
    1672832702L to 2,
    1696151714L to 3,
    1696141863L to 5,
    1677063963L to 6,
    1678535642L to 7
)

private fun loadAppleArtwork(): Map<Int, String> {
    var connection: HttpURLConnection? = null
    return try {
        val albumIds = appleAlbumToTrackId.keys.joinToString(",")
        connection = URL("https://itunes.apple.com/lookup?id=$albumIds").openConnection() as HttpURLConnection
        connection.connectTimeout = 8000
        connection.readTimeout = 10000
        connection.setRequestProperty("Accept", "application/json")
        val code = connection.responseCode
        if (code !in 200..299) return emptyMap()
        val root = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        val rows = root.optJSONArray("results") ?: return emptyMap()
        buildMap {
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val trackId = appleAlbumToTrackId[row.optLong("collectionId")] ?: continue
                val artwork = row.optString("artworkUrl100").takeIf { it.startsWith("https://") } ?: continue
                put(trackId, artwork.replace("100x100bb", "600x600bb"))
            }
        }
    } catch (_: Exception) {
        emptyMap()
    } finally {
        connection?.disconnect()
    }
}

private suspend fun loadTracks(): TrackLoadResult = withContext(Dispatchers.IO) {
    var connection: HttpURLConnection? = null
    try {
        val endpoint = "$SUPABASE_URL/rest/v1/music_tracks?select=id,title,audio_url,artist,cover_url&is_active=eq.true&order=sort_order.asc"
        connection = URL(endpoint).openConnection() as HttpURLConnection
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.requestMethod = "GET"
        connection.setRequestProperty("apikey", SUPABASE_ANON_KEY)
        connection.setRequestProperty("Authorization", "Bearer $SUPABASE_ANON_KEY")
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("User-Agent", "DJRahatAndroid/1.1.3")
        val code = connection.responseCode
        if (code !in 200..299) {
            val detail = try {
                connection.errorStream?.bufferedReader()?.use { it.readText() }?.take(220)
            } catch (_: Exception) { null }
            return@withContext TrackLoadResult(emptyList(), "Music server error ($code). ${detail.orEmpty()}")
        }
        val json = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
        val officialCovers = loadAppleArtwork()
        val result = buildList {
            for (i in 0 until json.length()) {
                val o = json.getJSONObject(i)
                val audioUrl = o.optString("audio_url")
                if (audioUrl.startsWith("https://")) {
                    val title = o.optString("title").ifBlank { "DJ Rahat Track ${i + 1}" }
                    val artist = o.optString("artist").ifBlank { "DJ Rahat" }
                    val trackId = o.optInt("id", i + 1)
                    // Prefer official artwork, then preserve the cover uploaded in the music database.
                    // Only use the legacy thumbnail as a final fallback for track 4.
                    val databaseCover = o.optString("cover_url").takeIf { it.startsWith("https://") }
                    val cover = officialCovers[trackId] ?: databaseCover ?: when (trackId) {
                        4 -> "https://i.ytimg.com/vi/M22ADSp44dI/hqdefault.jpg"
                        else -> null
                    }
                    add(Track(trackId, title, audioUrl, artist, cover))
                }
            }
        }
        TrackLoadResult(result, if (result.isEmpty()) "No active songs were returned by the music catalogue." else null)
    } catch (e: Exception) {
        TrackLoadResult(emptyList(), "Could not connect to the music server: ${e.localizedMessage ?: e.javaClass.simpleName}")
    } finally {
        connection?.disconnect()
    }
}

@Composable
private fun AppBrandHeader(onWebsiteClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("dj ", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                Text("r", color = Red, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                Text("ahat", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
            }
            Text("D J  &  M U S I C I A N  •  v1.2.6", color = Muted, fontSize = 9.sp, letterSpacing = 1.1.sp)
        }
        IconButton(onClick = onWebsiteClick) {
            Icon(Icons.Default.Language, "Website", tint = Color.White)
        }
    }
}

@Composable
fun DJRahatApp() {
    val ctx = LocalContext.current
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var videos by remember { mutableStateOf<List<ArtistVideo>>(emptyList()) }
    var videosLoading by remember { mutableStateOf(true) }
    var videosError by remember { mutableStateOf<String?>(null) }
    var selectedVideo by remember { mutableStateOf<ArtistVideo?>(null) }
    val videoListState = rememberLazyListState()
    var loading by remember { mutableStateOf(true) }
    var libraryError by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf("Home") }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Track?>(null) }
    var playing by remember { mutableStateOf(false) }
    var showPlayer by remember { mutableStateOf(false) }
    var showEffects by remember { mutableStateOf(false) }
    var favorites by remember { mutableStateOf(readFavorites(ctx)) }

    val future = remember {
        MediaController.Builder(ctx, SessionToken(ctx, ComponentName(ctx, MusicPlaybackService::class.java))).buildAsync()
    }
    DisposableEffect(future) {
        future.addListener({ try { controller = future.get() } catch (_: Exception) {} }, ctx.mainExecutor)
        onDispose { MediaController.releaseFuture(future) }
    }
    DisposableEffect(controller) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isNowPlaying: Boolean) { playing = isNowPlaying }
            override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
                selected = tracks.firstOrNull { it.id.toString() == item?.mediaId } ?: selected
            }
        }
        controller?.addListener(listener)
        onDispose { controller?.removeListener(listener) }
    }
    LaunchedEffect(Unit) {
        val result = loadTracks()
        tracks = result.tracks
        libraryError = result.error
        loading = false
    }
    // Restore the mini-player only when Media3 already has a real current song.
    // A fresh launch with no current item must not invent a fixed first song.
    LaunchedEffect(controller, tracks) {
        val activeMediaId = controller?.currentMediaItem?.mediaId
        val activeTrack = activeMediaId?.let { id -> tracks.firstOrNull { it.id.toString() == id } }
        if (activeTrack != null) selected = activeTrack
    }
    LaunchedEffect(Unit) {
        val result = loadVideos()
        videos = result.videos
        videosError = result.error
        // Do not start a video automatically; show the player only after a video tap.
        videosLoading = false
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Red, background = Bg, surface = Panel)) {
        Scaffold(containerColor = Bg, bottomBar = {
            NavigationBar(containerColor = Color(0xFF101010)) {
                listOf("Home" to Icons.Default.Home, "Music" to Icons.Default.MusicNote, "Videos" to Icons.Default.VideoLibrary, "Library" to Icons.Default.Favorite, "About" to Icons.Default.Person).forEach { (name, icon) ->
                    NavigationBarItem(selected = tab == name, onClick = { tab = name }, icon = { Icon(icon, null) }, label = { Text(name) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Red, selectedTextColor = Color.White, indicatorColor = Red.copy(alpha=.18f), unselectedIconColor = Muted, unselectedTextColor = Muted))
                }
            }
        }) { inset ->
            Column(Modifier.fillMaxSize().padding(inset)) {
                if (tab == "Videos") {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) { AppBrandHeader { open(ctx, SITE) } }
                    selectedVideo?.let { video ->
                        InlineYoutubePlayer(
                            video = video,
                            onClose = { selectedVideo = null }
                        )
                    }
                }
                LazyColumn(state = videoListState, modifier = Modifier.weight(1f), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
                    if (tab != "Videos") item { AppBrandHeader { open(ctx, SITE) } }
                    if (tab == "Home") {
                        item {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("GOOD MUSIC. GOOD VIBES.", color = Red, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                                    Text("Welcome back", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
                                    Text("Listen to DJ Rahat", color = Muted, fontSize = 12.sp)
                                }
                                Box(Modifier.size(76.dp).background(Red, CircleShape).padding(2.dp), contentAlignment = Alignment.Center) {
                                    AsyncImage(model = R.drawable.djrahat_portrait, contentDescription = "DJ Rahat artist portrait", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape))
                                }
                            }
                        }
                        item {
                            Box(Modifier.fillMaxWidth().height(190.dp).background(Brush.linearGradient(listOf(Color(0xFF9B111E), Color(0xFF430B12), Color(0xFF171111))), RoundedCornerShape(22.dp)).padding(20.dp), contentAlignment = Alignment.BottomStart) {
                                Column {
                                    Text("FEATURED ARTIST • DJ RAHAT", color = Color.White.copy(alpha=.8f), fontSize = 10.sp, letterSpacing = 1.sp)
                                    Text("Feel the beat.", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black)
                                    Text("Your music, mixes and videos in one place", color = Color.White, fontSize = 12.sp)
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { tab = "Music" }, colors = ButtonDefaults.buttonColors(containerColor = Red)) { Icon(Icons.Default.PlayArrow, null); Text("Listen now") }
                                        OutlinedButton(onClick = { tab = "Music" }) { Text("All songs", color = Color.White) }
                                    }
                                }
                            }
                        }
                        if (selected != null) item {
                            val current = selected!!
                            HomePlayerCard(
                                track = current,
                                controller = controller,
                                playing = playing,
                                onPlay = {
                                    if (controller?.currentMediaItem == null) play(current, tracks, controller)
                                    else if (playing) controller?.pause() else controller?.play()
                                },
                                onPrevious = {
                                    if ((controller?.mediaItemCount ?: 0) == 0) {
                                        val index = tracks.indexOfFirst { it.id == current.id }
                                        val target = tracks.getOrNull((index - 1).coerceAtLeast(0)) ?: current
                                        selected = target
                                        play(target, tracks, controller)
                                    } else controller?.seekToPreviousMediaItem()
                                },
                                onNext = {
                                    if ((controller?.mediaItemCount ?: 0) == 0) {
                                        val index = tracks.indexOfFirst { it.id == current.id }
                                        val target = tracks.getOrNull((index + 1) % tracks.size.coerceAtLeast(1)) ?: current
                                        selected = target
                                        play(target, tracks, controller)
                                    } else controller?.seekToNextMediaItem()
                                },
                                onShuffle = { controller?.shuffleModeEnabled = !(controller?.shuffleModeEnabled ?: false) },
                                onRepeat = {
                                    controller?.repeatMode = when (controller?.repeatMode) {
                                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                        else -> Player.REPEAT_MODE_OFF
                                    }
                                },
                                onEffects = { showEffects = true }
                            )
                        }
                        item { Heading("DJ Rahat Music", "All songs together in one library") }
                        if (tracks.isEmpty() && !loading) item { Notice(libraryError ?: "Your music library is not available right now.") }
                        else items(tracks.take(7), key = { "home-${it.id}" }) { t ->
                            SongRow(t, t.id in favorites, { favorites = changeFavorite(ctx, t.id, favorites) }) {
                                play(t, tracks, controller); selected = t; showPlayer = true
                            }
                        }
                        item { Heading("Your sound", "Pick up where the music starts") }
                        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Tile("Audio library", Icons.Default.MusicNote, Modifier.weight(1f)) { tab = "Music" }
                            Tile("Music videos", Icons.Default.PlayCircle, Modifier.weight(1f)) { tab = "Videos" }
                        } }
                        if (loading) item { LinearProgressIndicator(color = Red, modifier = Modifier.fillMaxWidth()) }
                        else item { Text("${tracks.size} songs available", color = Muted, fontSize = 11.sp) }
                        item { LinkRow("About DJ Rahat", "Biography, career, albums and official profiles", Icons.Default.Person) { tab = "About" } }
                        item { LinkRow("DJ Rahat website", "Artist news and updates", Icons.Default.Language) { open(ctx, SITE) } }
                    } else if (tab == "Music") {
                        item { Heading("All Songs", "One library • Search and play") }
                        if (tracks.isNotEmpty()) {
                            item {
                                OutlinedTextField(value=query, onValueChange={query=it}, modifier=Modifier.fillMaxWidth(), singleLine=true,
                                    placeholder={Text("Search songs")}, leadingIcon={Icon(Icons.Default.Search,null)},
                                    colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=Red, unfocusedBorderColor=Panel, focusedTextColor=Color.White, unfocusedTextColor=Color.White))
                            }
                            items(tracks.filter { it.title.contains(query, true) }, key={it.id}) { t -> SongRow(t,t.id in favorites,{favorites=changeFavorite(ctx,t.id,favorites)}) { play(t,tracks,controller); selected=t; showPlayer=true } }
                        } else if (!loading) {
                            item { Notice(libraryError ?: "The online music catalogue is not available yet.") }
                        }
                    } else if (tab == "Videos") {
                        item { Heading("Official video library", "${videos.size} full-length videos") }
                        if (videosLoading) item { LinearProgressIndicator(color=Red, modifier=Modifier.fillMaxWidth()) }
                        if (videos.isEmpty() && !videosLoading) {
                            item { Notice(videosError ?: "Could not load official videos. Check your internet connection.") }
                        } else items(videos, key={ "video-${it.id}" }) { video ->
                            VideoRow(video, selectedVideo?.id == video.id) {
                                // Keep the player on this same Videos screen.
                                // Selecting another row replaces the current video in the same player.
                                controller?.pause()
                                selectedVideo = video
                            }
                        }
                        if (!videosError.isNullOrBlank()) item { Text(videosError!!, color=Muted, fontSize=10.sp) }
                    } else if (tab == "About") {
                        item { AboutArtistSection() }
                    } else {
                        item { Heading("Your library", "Favourites saved on this device") }
                        val saved = tracks.filter { it.id in favorites }
                        if (saved.isEmpty()) item { Notice("Tap the heart beside a song to save it here.") }
                        else items(saved,key={it.id}) { t -> SongRow(t,true,{favorites=changeFavorite(ctx,t.id,favorites)}) { play(t,tracks,controller); selected=t; showPlayer=true } }
                    }
                }
                if (selected != null) MiniPlayer(
                    selected!!,
                    playing,
                    { showPlayer = true },
                    {
                        if (playing) controller?.pause()
                        else if (controller?.currentMediaItem == null) selected?.let { play(it, tracks, controller) }
                        else controller?.play()
                    },
                    {
                        if ((controller?.mediaItemCount ?: 0) == 0) {
                            val currentIndex = tracks.indexOfFirst { it.id == selected?.id }
                            val nextTrack = tracks.getOrNull((currentIndex + 1) % tracks.size.coerceAtLeast(1)) ?: selected
                            nextTrack?.let { play(it, tracks, controller); selected = it }
                        } else controller?.seekToNextMediaItem()
                    },
                    {
                        controller?.stop()
                        controller?.clearMediaItems()
                        selected = null
                        playing = false
                        showPlayer = false
                    }
                )
            }
        }
        if (showPlayer && selected != null) PlayerSheet(selected!!,tracks,controller,playing,selected!!.id in favorites,{favorites=changeFavorite(ctx,selected!!.id,favorites)},{showPlayer=false},{showEffects=true})
        if (showEffects) EqualizerSheet(onClose={showEffects=false})
    }
}

private fun play(t:Track, all:List<Track>, c:MediaController?) {
    val p=c ?: return
    val index=all.indexOfFirst { it.id==t.id }.coerceAtLeast(0)
    p.setMediaItems(all.map { track ->
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setArtworkUri(track.coverUrl?.let { Uri.parse(it) })
            .build()
        MediaItem.Builder()
            .setMediaId(track.id.toString())
            .setUri(track.url)
            .setMediaMetadata(metadata)
            .build()
    },index,0L)
    p.prepare(); p.play()
}
private fun readFavorites(c:Context)=c.getSharedPreferences("djrahat",Context.MODE_PRIVATE).getStringSet("favorites",emptySet())?.mapNotNull{it.toIntOrNull()}?.toSet()?:emptySet()
private fun changeFavorite(c:Context,id:Int,current:Set<Int>):Set<Int> {
    val next=if(id in current) current-id else current+id
    c.getSharedPreferences("djrahat",Context.MODE_PRIVATE).edit().putStringSet("favorites",next.map{it.toString()}.toSet()).apply()
    return next
}
private fun open(c:Context,url:String)=c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))




@Composable
private fun BeatPulse(playing: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label="beat-pulse")
    Row(modifier, horizontalArrangement=Arrangement.spacedBy(3.dp), verticalAlignment=Alignment.CenterVertically) {
        repeat(18) { index ->
            val height by transition.animateFloat(
                initialValue=4f,
                targetValue=if (playing) (9 + (index * 7 % 20)).toFloat() else 4f,
                animationSpec=infiniteRepeatable(
                    animation=tween(durationMillis=320 + (index % 5) * 90, delayMillis=index * 25, easing=FastOutSlowInEasing),
                    repeatMode=RepeatMode.Reverse
                ),
                label="beat-bar-$index"
            )
            Box(Modifier.width(4.dp).height(height.dp).background(if (playing) Red else Muted.copy(alpha=.45f), RoundedCornerShape(4.dp)))
        }
    }
}

@Composable
private fun TrackArtwork(track: Track, modifier: Modifier = Modifier) {
    val colors = when (Math.floorMod(track.id, 7)) {
        0 -> listOf(Color(0xFF7F1020), Color(0xFF21080D), Color(0xFFDE3446))
        1 -> listOf(Color(0xFF063F48), Color(0xFF07191E), Color(0xFF19A3A5))
        2 -> listOf(Color(0xFF58318C), Color(0xFF1A102C), Color(0xFFB35CBA))
        3 -> listOf(Color(0xFF8B4A0B), Color(0xFF281509), Color(0xFFE29B36))
        4 -> listOf(Color(0xFF164A31), Color(0xFF081B13), Color(0xFF43AA72))
        5 -> listOf(Color(0xFF244B92), Color(0xFF0B1429), Color(0xFF5D91E8))
        else -> listOf(Color(0xFF713B3B), Color(0xFF1B1010), Color(0xFFD88A64))
    }
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(colors))) {
        if (!track.coverUrl.isNullOrBlank()) {
            AsyncImage(model=track.coverUrl, contentDescription="${track.title} cover", contentScale=ContentScale.Crop, modifier=Modifier.fillMaxSize())
        } else {
            Box(Modifier.align(Alignment.TopEnd).offset(x=18.dp,y=(-18).dp).size(68.dp).background(Color.White.copy(alpha=.10f),CircleShape))
            Box(Modifier.align(Alignment.BottomStart).offset(x=(-20).dp,y=20.dp).size(74.dp).background(Color.Black.copy(alpha=.20f),CircleShape))
            Column(Modifier.align(Alignment.Center), horizontalAlignment=Alignment.CenterHorizontally) {
                Icon(Icons.Default.GraphicEq, null, tint=Color.White.copy(alpha=.95f), modifier=Modifier.size(28.dp))
                Text("DJ RAHAT", color=Color.White, fontSize=9.sp, letterSpacing=1.4.sp, fontWeight=FontWeight.Black)
                Text(track.title.take(20).uppercase(), color=Color.White.copy(alpha=.84f), fontSize=7.sp, maxLines=1, overflow=TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HomePlayerCard(
    track: Track,
    controller: MediaController?,
    playing: Boolean,
    onPlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onEffects: () -> Unit
) {
    var position by remember { mutableFloatStateOf(0f) }
    var duration by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(controller, playing, track.id) {
        while (true) {
            controller?.let {
                duration = it.duration.takeIf { d -> d > 0L && d != androidx.media3.common.C.TIME_UNSET }?.toFloat() ?: 1f
                position = it.currentPosition.toFloat().coerceIn(0f, duration)
            }
            delay(450)
        }
    }
    Surface(color=Panel, shape=RoundedCornerShape(22.dp), modifier=Modifier.fillMaxWidth(), shadowElevation=8.dp) {
        Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("NOW PLAYING", color=Red, fontSize=10.sp, letterSpacing=1.8.sp, fontWeight=FontWeight.Bold, modifier=Modifier.weight(1f))
                Text(if (playing) "PLAYING" else "PAUSED", color=Muted, fontSize=9.sp, letterSpacing=1.2.sp)
            }
            Row(verticalAlignment=Alignment.CenterVertically) {
                TrackArtwork(track, Modifier.size(100.dp))
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(track.title, color=Color.White, fontSize=17.sp, fontWeight=FontWeight.Bold, maxLines=2, overflow=TextOverflow.Ellipsis)
                    Text(track.artist, color=Muted, fontSize=12.sp)
                    Spacer(Modifier.height(8.dp))
                    BeatPulse(playing, Modifier.height(30.dp))
                    Text("BEAT VISUALIZER", color=Muted, fontSize=8.sp, letterSpacing=1.3.sp)
                }
            }
            Slider(value=position, valueRange=0f..duration, onValueChange={position=it}, onValueChangeFinished={controller?.seekTo(position.toLong())}, colors=SliderDefaults.colors(thumbColor=Red, activeTrackColor=Red, inactiveTrackColor=Muted.copy(alpha=.25f)))
            Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween) {
                Text(time(position.toLong()), color=Muted, fontSize=10.sp)
                Text(time(duration.toLong()), color=Muted, fontSize=10.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceEvenly, verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick=onShuffle) { Icon(Icons.Default.Shuffle, "Shuffle", tint=if (controller?.shuffleModeEnabled==true) Red else Muted) }
                IconButton(onClick=onPrevious) { Icon(Icons.Default.SkipPrevious, "Previous", tint=Color.White, modifier=Modifier.size(30.dp)) }
                FilledIconButton(onClick=onPlay, modifier=Modifier.size(58.dp), colors=IconButtonDefaults.filledIconButtonColors(containerColor=Red)) {
                    Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play or pause", tint=Color.White, modifier=Modifier.size(31.dp))
                }
                IconButton(onClick=onNext) { Icon(Icons.Default.SkipNext, "Next", tint=Color.White, modifier=Modifier.size(30.dp)) }
                IconButton(onClick=onRepeat) { Icon(Icons.Default.Repeat, "Repeat", tint=if (controller?.repeatMode!=Player.REPEAT_MODE_OFF) Red else Muted) }
            }
            OutlinedButton(onClick=onEffects, modifier=Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Tune, null)
                Spacer(Modifier.width(8.dp))
                Text("AUDIO STUDIO  •  EQ  •  BASS  •  REVERB")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EqualizerSheet(onClose: () -> Unit) {
    val effects = AudioEffectsController.current
    ModalBottomSheet(onDismissRequest=onClose, containerColor=Color(0xFF171111)) {
        Column(Modifier.fillMaxWidth().padding(horizontal=22.dp).padding(bottom=34.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("AUDIO STUDIO", color=Color.White, fontSize=20.sp, fontWeight=FontWeight.Black)
            Text("Sound controls for the currently playing music.", color=Muted, fontSize=12.sp)
            if (effects == null || !effects.available) {
                Notice("This device does not expose compatible audio effects for the current playback session.")
            } else {
                var bass by remember { mutableFloatStateOf(effects.bassPercent.toFloat()) }
                var virtualizer by remember { mutableFloatStateOf(effects.virtualizerPercent.toFloat()) }
                var reverb by remember { mutableStateOf(effects.reverbEnabled) }
                var levels by remember { mutableStateOf((0 until effects.bandCount).map { effects.getBandLevelDb(it) }) }
                Text("SOUND PRESETS", color=Color.White, fontWeight=FontWeight.Bold)
                var selectedPreset by remember { mutableStateOf("Flat") }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    listOf("Flat", "Bass", "Pop", "Rock", "Jazz", "Dance").forEach { name ->
                        FilterChip(
                            selected = selectedPreset == name,
                            onClick = {
                                selectedPreset = name
                                effects.applyPreset(name)
                                levels = (0 until effects.bandCount).map { effects.getBandLevelDb(it) }
                                bass = effects.bassPercent.toFloat()
                                virtualizer = effects.virtualizerPercent.toFloat()
                                reverb = effects.reverbEnabled
                            },
                            label = { Text(name) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor=Red, selectedLabelColor=Color.White, labelColor=Muted)
                        )
                    }
                }
                Text("BASS BOOST  •  ${bass.toInt()}%", color=Color.White, fontWeight=FontWeight.SemiBold)
                Slider(value=bass, onValueChange={bass=it; effects.setBassPercent(it.toInt())}, valueRange=0f..100f, colors=SliderDefaults.colors(thumbColor=Red, activeTrackColor=Red))
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("EQUALIZER", color=Color.White, fontWeight=FontWeight.Bold, modifier=Modifier.weight(1f))
                    TextButton(onClick={ effects.reset(); levels=(0 until effects.bandCount).map { effects.getBandLevelDb(it) }; bass=0f; virtualizer=0f; reverb=false }) { Text("RESET", color=Red) }
                }
                Surface(color=Color(0xFF21191D),shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal=8.dp, vertical=15.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text("FREQUENCY CURVE",color=Muted,fontSize=9.sp,fontWeight=FontWeight.Bold,letterSpacing=1.6.sp,modifier=Modifier.padding(start=8.dp))
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement=Arrangement.SpaceEvenly,
                            verticalAlignment=Alignment.CenterVertically
                        ) {
                            for (band in 0 until effects.bandCount) {
                                Column(
                                    Modifier.width(54.dp).height(192.dp),
                                    horizontalAlignment=Alignment.CenterHorizontally,
                                    verticalArrangement=Arrangement.SpaceBetween
                                ) {
                                    Text("${levels[band]} dB",color=Color.White,fontSize=9.sp,fontWeight=FontWeight.Bold)
                                    Box(Modifier.width(42.dp).height(145.dp),contentAlignment=Alignment.Center) {
                                        Slider(
                                            value=levels[band].toFloat(),
                                            valueRange=effects.minBandDb.toFloat()..effects.maxBandDb.toFloat(),
                                            onValueChange={ value ->
                                                val updated=levels.toMutableList()
                                                updated[band]=value.toInt()
                                                levels=updated
                                                effects.setBandLevelDb(band,value.toInt())
                                            },
                                            modifier=Modifier.width(145.dp).height(42.dp).rotate(-90f),
                                            colors=SliderDefaults.colors(
                                                thumbColor=Red,
                                                activeTrackColor=Red,
                                                inactiveTrackColor=Color(0xFF514958)
                                            )
                                        )
                                    }
                                    Text(effects.bandLabel(band),color=Muted,fontSize=8.sp,maxLines=1)
                                }
                            }
                        }
                    }
                }
                Text("STEREO / 3D VIRTUALIZER  •  ${virtualizer.toInt()}%", color=Color.White, fontWeight=FontWeight.SemiBold)
                Slider(value=virtualizer,onValueChange={virtualizer=it;effects.setVirtualizerPercent(it.toInt())},valueRange=0f..100f,colors=SliderDefaults.colors(thumbColor=Red,activeTrackColor=Red))
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("ROOM / REVERB", color=Color.White, fontWeight=FontWeight.SemiBold)
                        Text("Adds room-style ambience", color=Muted, fontSize=10.sp)
                    }
                    Switch(checked=reverb, onCheckedChange={ reverb=it; effects.setReverb(it) }, colors=SwitchDefaults.colors(checkedThumbColor=Color.White,checkedTrackColor=Red))
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}


@Composable
private fun AboutArtistSection() {
    val context = LocalContext.current
    Column(verticalArrangement=Arrangement.spacedBy(15.dp)) {
        Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Text("ARTIST PROFILE", color=Red, fontSize=10.sp, fontWeight=FontWeight.Bold, letterSpacing=2.sp)
            Text("About DJ Rahat", color=Color.White, fontSize=26.sp, fontWeight=FontWeight.Black)
            Text("The artist behind the beats", color=Muted, fontSize=12.sp)
        }

        Surface(color=Panel, shape=RoundedCornerShape(22.dp), modifier=Modifier.fillMaxWidth()) {
            Column {
                AsyncImage(
                    model="https://i.scdn.co/image/ab6761610000e5eb70b6528f42170023ac0ed301",
                    contentDescription="DJ Rahat — official Spotify artist portrait",
                    contentScale=ContentScale.Crop,
                    modifier=Modifier.fillMaxWidth().aspectRatio(1f)
                )
                Column(Modifier.padding(18.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("DJ RAHAT", color=Color.White, fontSize=23.sp, fontWeight=FontWeight.Black, letterSpacing=1.sp)
                    Text("Bangladeshi DJ • Music Producer • Musician", color=Red, fontSize=11.sp, fontWeight=FontWeight.SemiBold)
                    Text(
                        "DJ Rahat is a Bangladeshi DJ and music producer known for bringing electronic dance music together with Bangla music and folk influences. His artist channel describes a career spanning more than two decades, with performances for audiences in countries around the world.",
                        color=Color(0xFFE6E0E0), fontSize=13.sp, lineHeight=20.sp
                    )
                    Text(
                        "His projects move between energetic house and EDM sounds and reworked Bangla folk melodies. Collaborations with established Bangladeshi singers and musicians have been an important part of his recorded work.",
                        color=Color(0xFFE6E0E0), fontSize=13.sp, lineHeight=20.sp
                    )
                }
            }
        }

        Text("CAREER AT A GLANCE", color=Color.White, fontSize=16.sp, fontWeight=FontWeight.Bold)
        Row(horizontalArrangement=Arrangement.spacedBy(9.dp)) {
            ArtistStat("20+ YEARS", "Music career", Modifier.weight(1f))
            ArtistStat("10+ COUNTRIES", "Global performances", Modifier.weight(1f))
            ArtistStat("1M+", "YouTube subscriber milestone", Modifier.weight(1f))
        }

        Text("ARTIST INFORMATION", color=Color.White, fontSize=16.sp, fontWeight=FontWeight.Bold)
        Surface(color=Panel, shape=RoundedCornerShape(16.dp), modifier=Modifier.fillMaxWidth()) {
            Column(Modifier.padding(15.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
                ArtistInfoRow("Professional name", "DJ Rahat")
                ArtistInfoRow("Birth name", "Rahat Hayat")
                ArtistInfoRow("Origin", "Pabna, Bangladesh")
                ArtistInfoRow("Birthday", "October 23")
                ArtistInfoRow("Profession", "DJ, Musician, Music Producer")
                ArtistInfoRow("Genres", "House • Electro House • Big Room House • EDM")
                ArtistInfoRow("Active since", "2004")
            }
        }

        Text("CAREER MILESTONES", color=Color.White, fontSize=16.sp, fontWeight=FontWeight.Bold)
        Surface(color=Panel, shape=RoundedCornerShape(16.dp), modifier=Modifier.fillMaxWidth()) {
            Column(Modifier.padding(15.dp), verticalArrangement=Arrangement.spacedBy(11.dp)) {
                ArtistMilestone("2007", "Bondhu", "Featured with singer Nancy")
                ArtistMilestone("2009", "Abhimaner Deyal", "Released with singer Julie")
                ArtistMilestone("2011 / 2014", "Major sports events", "Reported performances at the Cricket World Cup and ICC World Twenty20")
                ArtistMilestone("2014", "Guru Go", "Electronic folk-fusion project with Baul Shafi Mandal")
                ArtistMilestone("2016", "DJ Rahat with Stars", "Album featuring Nancy, Kona, Julie, Konal and Oyshee")
                ArtistMilestone("2017", "Single with Tanjib Sarowar", "Further artist collaboration")
            }
        }

        Text("SELECTED DISCOGRAPHY", color=Color.White, fontSize=16.sp, fontWeight=FontWeight.Bold)
        Surface(color=Panel, shape=RoundedCornerShape(16.dp), modifier=Modifier.fillMaxWidth()) {
            Column(Modifier.padding(15.dp), verticalArrangement=Arrangement.spacedBy(0.dp)) {
                listOf(
                    "Lampor Alo" to "2006",
                    "Ashar Srabon" to "2007",
                    "After 190 Days" to "2008",
                    "Flashback" to "2009",
                    "All Time" to "2012",
                    "Guru Go" to "2014",
                    "DJ Rahat with Stars" to "2016",
                    "DJ Rahat Hits" to "2016",
                    "DJ Rahat feat. Oyshee (Mishe Geso)" to "2017"
                ).forEachIndexed { index, album ->
                    Row(Modifier.fillMaxWidth().padding(vertical=9.dp), verticalAlignment=Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF351014)), contentAlignment=Alignment.Center) {
                            Icon(Icons.Default.Album, null, tint=Red, modifier=Modifier.size(19.dp))
                        }
                        Spacer(Modifier.width(11.dp))
                        Text(album.first, color=Color.White, fontSize=12.sp, fontWeight=FontWeight.SemiBold, modifier=Modifier.weight(1f))
                        Text(album.second, color=Muted, fontSize=11.sp)
                    }
                    if (index != 8) HorizontalDivider(color=Color.White.copy(alpha=.07f))
                }
            }
        }

        Text("MUSIC COLLABORATIONS", color=Color.White, fontSize=16.sp, fontWeight=FontWeight.Bold)
        Surface(color=Panel, shape=RoundedCornerShape(16.dp), modifier=Modifier.fillMaxWidth()) {
            Column(Modifier.padding(15.dp), verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Text("Selected collaborators", color=Red, fontSize=10.sp, fontWeight=FontWeight.Bold, letterSpacing=1.sp)
                Text(
                    "Nancy • Bappa Mazumder • Partha Barua • Dilruba Khan • Kumar Bishwajit • Fahmida Nabi • Kona • Oyshee • Baul Shafi Mandal",
                    color=Color.White, fontSize=13.sp, lineHeight=21.sp
                )
                Text(
                    "The 2014 folk-fusion album Guru Go brought DJ Rahat’s electronic arrangements together with the traditional folk singing of Baul Shafi Mandal.",
                    color=Muted, fontSize=11.sp, lineHeight=17.sp
                )
            }
        }

        Text("OFFICIAL PROFILES & CONTACT", color=Color.White, fontSize=16.sp, fontWeight=FontWeight.Bold)
        LinkRow("Official website", "djrahat.com", Icons.Default.Language) { open(context, SITE) }
        LinkRow("YouTube Official Artist Channel", "Videos, mixes and releases", Icons.Default.PlayCircle) { open(context, YOUTUBE) }
        LinkRow("Facebook", "Official artist page", Icons.Default.Facebook) { open(context, "https://www.facebook.com/vdjrahat") }
        LinkRow("Wikipedia", "Artist biography and references", Icons.Default.MenuBook) { open(context, "https://en.wikipedia.org/wiki/DJ_Rahat") }
        LinkRow("Spotify", "Listen to DJ Rahat", Icons.Default.MusicNote) { open(context, SPOTIFY) }
        LinkRow("Apple Music", "DJ Rahat artist catalogue", Icons.Default.LibraryMusic) { open(context, "https://music.apple.com/us/artist/dj-rahat/584667214") }
        LinkRow("Deezer", "DJ Rahat artist catalogue", Icons.Default.GraphicEq) { open(context, "https://www.deezer.com/us/artist/4243713") }
        LinkRow("Amazon Music", "DJ Rahat artist page", Icons.Default.Headphones) { open(context, "https://music.amazon.com/artists/B00ALL03O6") }
        LinkRow("Press: DJ Rahat with Stars", "The Independent • 2016 album feature", Icons.Default.Article) { open(context, "https://theindependentbd.com/home/printnews/60676") }
        LinkRow("Press: Guru Go folk fusion", "Dhaka Tribune • 2014 album feature", Icons.Default.Newspaper) { open(context, "https://www.dhakatribune.com/amp/bangladesh/bangladesh-others/89760/shafi-mondol%E2%80%99s-guru-go-his-first-electronic-fusion") }
        LinkRow("Press: DJ education and Garage", "Dhaka Tribune • 2013 feature", Icons.Default.Language) { open(context, "https://www.dhakatribune.com/bangladesh/bangladesh-others/29995/garage-to-celebrate-six-years-anniversary") }
        LinkRow("Business enquiries", "djrahatinfo@gmail.com", Icons.Default.Email) { open(context, "mailto:djrahatinfo@gmail.com") }

        Text(
            "Profile information is based on the artist’s public YouTube channel and published music coverage. Discography shown here is a selected list.",
            color=Muted, fontSize=10.sp, lineHeight=15.sp
        )
    }
}

@Composable
private fun ArtistMilestone(year: String, title: String, detail: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.Top) {
        Text(year, color=Red, fontSize=11.sp, fontWeight=FontWeight.Bold, modifier=Modifier.width(82.dp))
        Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text(title, color=Color.White, fontSize=12.sp, fontWeight=FontWeight.SemiBold)
            Text(detail, color=Muted, fontSize=10.sp, lineHeight=14.sp)
        }
    }
}

@Composable
private fun ArtistStat(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(color=Panel, shape=RoundedCornerShape(14.dp), modifier=modifier) {
        Column(Modifier.padding(horizontal=10.dp, vertical=14.dp), verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Text(value, color=Red, fontSize=14.sp, fontWeight=FontWeight.Black, maxLines=1)
            Text(label, color=Muted, fontSize=9.sp, lineHeight=12.sp)
        }
    }
}

@Composable
private fun ArtistInfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.Top) {
        Text(label, color=Muted, fontSize=11.sp, modifier=Modifier.weight(.85f))
        Text(value, color=Color.White, fontSize=11.sp, fontWeight=FontWeight.SemiBold, modifier=Modifier.weight(1.2f))
    }
}

@Composable private fun Heading(title:String,sub:String) { Column { Text(title,color=Color.White,fontSize=19.sp,fontWeight=FontWeight.Bold); Text(sub,color=Muted,fontSize=11.sp) } }
@Composable private fun Tile(title:String,icon:androidx.compose.ui.graphics.vector.ImageVector,modifier:Modifier,onClick:()->Unit) {
    Surface(modifier.height(105.dp).clickable(onClick=onClick),color=Panel,shape=RoundedCornerShape(16.dp)) { Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.SpaceBetween) { Icon(icon,null,tint=Red,modifier=Modifier.size(25.dp)); Text(title,color=Color.White,fontWeight=FontWeight.Bold) } }
}
@Composable private fun SongRow(t:Track,fav:Boolean,onFav:()->Unit,onPlay:()->Unit) {
    Surface(color=Panel,shape=RoundedCornerShape(14.dp),modifier=Modifier.fillMaxWidth()) {
        Row(Modifier.padding(9.dp),verticalAlignment=Alignment.CenterVertically) {
            TrackArtwork(t, Modifier.size(54.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { Text(t.title,color=Color.White,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis,fontSize=13.sp); Text(t.artist,color=Muted,fontSize=11.sp) }
            IconButton(onClick=onFav) { Icon(if(fav)Icons.Default.Favorite else Icons.Default.FavoriteBorder,null,tint=Red) }
            IconButton(onClick=onPlay) { Icon(Icons.Default.PlayCircleFilled,null,tint=Red,modifier=Modifier.size(29.dp)) }
        }
    }
}
@Composable private fun MiniPlayer(t:Track,playing:Boolean,onOpen:()->Unit,onToggle:()->Unit,onNext:()->Unit,onClose:()->Unit) {
    Surface(color=Color(0xFF241316),shadowElevation=8.dp) {
        Row(Modifier.fillMaxWidth().clickable(onClick=onOpen).padding(horizontal=12.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
            TrackArtwork(t, Modifier.size(42.dp)); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) { Text(t.title,color=Color.White,maxLines=1,fontSize=12.sp,fontWeight=FontWeight.SemiBold); Text("DJ Rahat",color=Muted,fontSize=10.sp) }
            IconButton(onClick=onToggle) { Icon(if(playing)Icons.Default.Pause else Icons.Default.PlayArrow,null,tint=Color.White) }
            IconButton(onClick=onNext) { Icon(Icons.Default.SkipNext,null,tint=Color.White) }
            IconButton(onClick=onClose) { Icon(Icons.Default.Close,"Close player",tint=Muted) }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerSheet(t:Track,all:List<Track>,c:MediaController?,playing:Boolean,fav:Boolean,onFav:()->Unit,onClose:()->Unit,onEffects:()->Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded=true)
    var pos by remember { mutableFloatStateOf(0f) }
    var dur by remember { mutableFloatStateOf(1f) }
    var speed by remember { mutableFloatStateOf(c?.playbackParameters?.speed ?: 1f) }
    var showSpeed by remember { mutableStateOf(false) }
    var sleepMinutes by remember { mutableStateOf<Int?>(null) }
    var sleepMenu by remember { mutableStateOf(false) }

    LaunchedEffect(c,playing) {
        while (true) {
            c?.let {
                dur=it.duration.takeIf { d -> d > 0L && d != androidx.media3.common.C.TIME_UNSET }?.toFloat() ?: 1f
                pos=it.currentPosition.toFloat().coerceIn(0f,dur)
                speed=it.playbackParameters.speed
            }
            delay(450)
        }
    }
    LaunchedEffect(sleepMinutes) {
        val minutes = sleepMinutes ?: return@LaunchedEffect
        delay(minutes * 60_000L)
        c?.pause()
        sleepMinutes = null
    }

    ModalBottomSheet(
        onDismissRequest=onClose,
        sheetState=sheetState,
        containerColor=Color(0xFF171111),
        dragHandle={ BottomSheetDefaults.DragHandle(color=Muted.copy(alpha=.65f)) }
    ) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(.94f).verticalScroll(rememberScrollState())
                .padding(horizontal=22.dp).padding(bottom=30.dp),
            horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy(12.dp)
        ) {
            Text("NOW PLAYING",color=Red,fontSize=11.sp,letterSpacing=2.4.sp,fontWeight=FontWeight.Black)
            TrackArtwork(t, Modifier.fillMaxWidth().aspectRatio(1f))
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                    Text(t.title,color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Black,maxLines=2,overflow=TextOverflow.Ellipsis)
                    Text(t.artist,color=Muted,fontSize=14.sp)
                }
                IconButton(onClick=onFav) {
                    Icon(if(fav)Icons.Default.Favorite else Icons.Default.FavoriteBorder,null,tint=Red,modifier=Modifier.size(29.dp))
                }
            }
            BeatPulse(playing, Modifier.fillMaxWidth().height(34.dp))
            Slider(
                value=pos,valueRange=0f..dur,
                onValueChange={pos=it},
                onValueChangeFinished={c?.seekTo(pos.toLong())},
                colors=SliderDefaults.colors(thumbColor=Red,activeTrackColor=Red,inactiveTrackColor=Color(0xFF514958))
            )
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                Text(time(pos.toLong()),color=Muted,fontSize=11.sp)
                Text(time(dur.toLong()),color=Muted,fontSize=11.sp)
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick={c?.shuffleModeEnabled=!(c?.shuffleModeEnabled?:false)}) {
                    Icon(Icons.Default.Shuffle,null,tint=if(c?.shuffleModeEnabled==true)Red else Color.White,modifier=Modifier.size(25.dp))
                }
                IconButton(onClick={
                    if (c?.currentMediaItem == null) {
                        val index = all.indexOfFirst { it.id == t.id }
                        val previous = all.getOrNull((index - 1).coerceAtLeast(0)) ?: t
                        play(previous, all, c)
                    } else c?.seekToPreviousMediaItem()
                }) {
                    Icon(Icons.Default.SkipPrevious,null,tint=Color.White,modifier=Modifier.size(33.dp))
                }
                FilledIconButton(
                    onClick={
                        if (c?.currentMediaItem == null) play(t, all, c)
                        else if (playing) c?.pause() else c?.play()
                    },
                    modifier=Modifier.size(76.dp),
                    colors=IconButtonDefaults.filledIconButtonColors(containerColor=Red)
                ) {
                    Icon(if(playing)Icons.Default.Pause else Icons.Default.PlayArrow,null,tint=Color.White,modifier=Modifier.size(40.dp))
                }
                IconButton(onClick={
                    if (c?.currentMediaItem == null) {
                        val index = all.indexOfFirst { it.id == t.id }
                        val next = all.getOrNull((index + 1) % all.size.coerceAtLeast(1)) ?: t
                        play(next, all, c)
                    } else c?.seekToNextMediaItem()
                }) {
                    Icon(Icons.Default.SkipNext,null,tint=Color.White,modifier=Modifier.size(33.dp))
                }
                IconButton(onClick={c?.repeatMode=when(c?.repeatMode){Player.REPEAT_MODE_OFF->Player.REPEAT_MODE_ALL;Player.REPEAT_MODE_ALL->Player.REPEAT_MODE_ONE;else->Player.REPEAT_MODE_OFF}}) {
                    Icon(Icons.Default.Repeat,null,tint=if(c?.repeatMode!=Player.REPEAT_MODE_OFF)Red else Color.White,modifier=Modifier.size(25.dp))
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                Box(Modifier.weight(1f)) {
                    OutlinedButton(onClick={showSpeed=true},modifier=Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Speed,null,tint=Red)
                        Spacer(Modifier.width(5.dp))
                        Text("${"%.2f".format(speed)}x")
                    }
                    DropdownMenu(expanded=showSpeed,onDismissRequest={showSpeed=false}) {
                        listOf(.75f,1f,1.25f,1.5f,1.75f,2f).forEach { value ->
                            DropdownMenuItem(
                                text={Text("${value}x")},
                                onClick={
                                    speed=value
                                    c?.setPlaybackParameters(androidx.media3.common.PlaybackParameters(value,1f))
                                    showSpeed=false
                                }
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f)) {
                    OutlinedButton(onClick={sleepMenu=true},modifier=Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Bedtime,null,tint=Red)
                        Spacer(Modifier.width(5.dp))
                        Text(sleepMinutes?.let { "${it} min" } ?: "Sleep timer")
                    }
                    DropdownMenu(expanded=sleepMenu,onDismissRequest={sleepMenu=false}) {
                        listOf(15,30,45,60,90).forEach { minutes ->
                            DropdownMenuItem(
                                text={Text("${minutes} minutes")},
                                onClick={sleepMinutes=minutes;sleepMenu=false}
                            )
                        }
                        DropdownMenuItem(
                            text={Text("Cancel timer")},
                            onClick={sleepMinutes=null;sleepMenu=false}
                        )
                    }
                }
            }
            OutlinedButton(
                onClick=onEffects,
                modifier=Modifier.fillMaxWidth(),
                colors=ButtonDefaults.outlinedButtonColors(contentColor=Red)
            ) {
                Icon(Icons.Default.Tune,null)
                Spacer(Modifier.width(8.dp))
                Text("DJ RAHAT SOUND LAB  •  EQUALIZER")
            }
        }
    }
}
private fun time(ms:Long):String { val s=(ms.coerceAtLeast(0)/1000).toInt(); return "%d:%02d".format(s/60,s%60) }
@Composable private fun LinkRow(title:String,sub:String,icon:androidx.compose.ui.graphics.vector.ImageVector,onClick:()->Unit) {
    Surface(color=Panel,shape=RoundedCornerShape(14.dp),modifier=Modifier.fillMaxWidth().clickable(onClick=onClick)) {
        Row(Modifier.padding(15.dp),verticalAlignment=Alignment.CenterVertically) { Icon(icon,null,tint=Red,modifier=Modifier.size(26.dp)); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(title,color=Color.White,fontWeight=FontWeight.SemiBold); Text(sub,color=Muted,fontSize=11.sp) }; Icon(Icons.Default.ChevronRight,null,tint=Muted) }
    }
}
@Composable private fun Notice(text:String) { Surface(color=Panel,shape=RoundedCornerShape(14.dp)) { Text(text,color=Muted,fontSize=12.sp,modifier=Modifier.padding(16.dp)) } }


@Composable
private fun SpotifyArtistPlayer() {
    val html = remember {
        """
        <!doctype html><html><head>
        <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
        <style>html,body{margin:0;padding:0;background:#080808;width:100%;min-height:100%;}iframe{display:block;width:100%;height:352px;border:0;border-radius:14px;}</style>
        </head><body>
        <iframe src="https://open.spotify.com/embed/artist/6bnSCFBsyoGrUZGgojxnIc?utm_source=generator&theme=0"
          title="DJ Rahat Spotify artist player"
          allow="autoplay; clipboard-write; encrypted-media; fullscreen; picture-in-picture"
          loading="eager"></iframe>
        </body></html>
        """.trimIndent()
    }
    AndroidView(
        modifier = Modifier.fillMaxWidth().height(370.dp).clip(RoundedCornerShape(16.dp)),
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.loadsImagesAutomatically = true
                settings.mediaPlaybackRequiresUserGesture = true
                settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                webViewClient = WebViewClient()
                webChromeClient = WebChromeClient()
                setBackgroundColor(android.graphics.Color.rgb(8,8,8))
                loadDataWithBaseURL("https://open.spotify.com/", html, "text/html", "UTF-8", null)
            }
        }
    )
}




@Composable
private fun VideoRow(video: ArtistVideo, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color=if (selected) Color(0xFF301116) else Panel,
        shape=RoundedCornerShape(15.dp),
        modifier=Modifier.fillMaxWidth().clickable(onClick=onClick)
    ) {
        Row(Modifier.padding(9.dp), verticalAlignment=Alignment.CenterVertically) {
            Box {
                AsyncImage(
                    model=video.thumbnail,
                    contentDescription=video.title,
                    contentScale=ContentScale.Crop,
                    modifier=Modifier.size(width=132.dp, height=76.dp).clip(RoundedCornerShape(10.dp))
                )
                Icon(
                    Icons.Default.PlayCircleFilled,
                    contentDescription="Play inside app",
                    tint=Color.White,
                    modifier=Modifier.align(Alignment.Center).size(32.dp)
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Text(video.title, color=Color.White, fontSize=12.sp, fontWeight=FontWeight.SemiBold, maxLines=2, overflow=TextOverflow.Ellipsis)
                if (video.hashtags.isNotBlank()) Text(video.hashtags, color=Muted, fontSize=9.sp, maxLines=1, overflow=TextOverflow.Ellipsis)
                Text(video.published.ifBlank { "DJ Rahat • Official video" }, color=Muted, fontSize=10.sp)
                Text(if (selected) "NOW PLAYING" else "TAP TO PLAY", color=if(selected) Red else Muted, fontSize=8.sp, letterSpacing=1.sp, fontWeight=FontWeight.Bold)
            }
        }
    }
}




@Composable
private fun InlineYoutubePlayer(video: ArtistVideo, onClose: () -> Unit) {
    val context = LocalContext.current
    var playerStatus by remember { mutableStateOf("Loading YouTube video…") }

    // Keep ONE WebView instance for the life of the inline player.
    // Replacing/destroying WebViews for every selected video can break the
    // shared Chromium video surface on some Samsung/Android System WebView builds.
    val webView = remember(context) {
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            overScrollMode = android.view.View.OVER_SCROLL_NEVER

            // Leave the view layer at its default (NONE). The Activity and
            // application remain hardware accelerated in AndroidManifest.xml.
            // Forcing a separate HW layer on WebView can interfere with video surfaces.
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

            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (newProgress >= 100 && playerStatus.startsWith("Loading")) {
                        playerStatus = "YouTube player loaded"
                    }
                }
            }

            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    playerStatus = "Loading YouTube video…"
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (playerStatus.startsWith("Loading")) {
                        playerStatus = "YouTube player loaded"
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        playerStatus = "Unable to load video. Check your internet connection."
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: android.webkit.WebResourceResponse?
                ) {
                    if (request?.isForMainFrame == true && errorResponse != null &&
                        errorResponse.statusCode >= 400
                    ) {
                        playerStatus = "YouTube returned error ${errorResponse.statusCode}."
                    }
                }
            }
        }
    }

    // Reuse the same WebView and change only its URL when another row is tapped.
    LaunchedEffect(video.id) {
        playerStatus = "Loading YouTube video…"
        val embedUrl =
            "https://www.youtube.com/embed/${video.id}?autoplay=1&controls=1&fs=1&playsinline=1&rel=0"
        webView.loadUrl(
            embedUrl,
            mapOf("Referer" to "https://com.djrahat.app/")
        )
    }

    DisposableEffect(webView) {
        onDispose {
            // Stop the current navigation without destroying Chromium's WebView
            // instance (destroy() has caused player issues in repeated WebView flows).
            runCatching {
                webView.stopLoading()
                webView.loadUrl("about:blank")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .background(Panel, RoundedCornerShape(16.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                video.title,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close video player", tint = Muted)
            }
        }

        AndroidView(
            factory = { webView },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(playerStatus, color = Muted, fontSize = 10.sp, modifier = Modifier.weight(1f))
            TextButton(
                onClick = {
                    playerStatus = "Reloading YouTube video…"
                    webView.loadUrl(
                        "https://www.youtube.com/embed/${video.id}?autoplay=1&controls=1&fs=1&playsinline=1&rel=0",
                        mapOf("Referer" to "https://com.djrahat.app/")
                    )
                },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
            ) {
                Text("RETRY", color = Red, fontSize = 10.sp)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "If video is still black, use the official browser player:",
                color = Muted,
                fontSize = 10.sp,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = {
                    val watchUrl = Uri.parse("https://m.youtube.com/watch?v=${video.id}")
                    // Stop inline audio before handing playback to the system browser.
                    runCatching {
                        webView.stopLoading()
                        webView.loadUrl("about:blank")
                    }
                    playerStatus = "Opened official YouTube browser player"
                    runCatching {
                        CustomTabsIntent.Builder()
                            .setShowTitle(true)
                            .build()
                            .launchUrl(context, watchUrl)
                    }.onFailure {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, watchUrl))
                        }
                    }
                },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
            ) {
                Text("OPEN IN BROWSER", color = Red, fontSize = 10.sp)
            }
        }
        Text(
            "Browser playback opens over DJ Rahat. Press Back to return; tap RETRY to reload the inline player.",
            color = Muted,
            fontSize = 9.sp
        )
    }
}