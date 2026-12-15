package com.djrahat.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

private val Black = Color(0xFF080808)
private val Card = Color(0xFF171717)
private val Red = Color(0xFFE21B2D)
private val Muted = Color(0xFFAAAAAA)

data class Track(val id: Int, val title: String, val url: String, val artist: String = "DJ Rahat")

data class Video(val title: String, val youtubeId: String, val subtitle: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DJRahatApp() }
    }
}

private suspend fun loadWebsiteAudio(): List<Track> = withContext(Dispatchers.IO) {
    try {
        val connection = (URL("https://djrahat.com/wp-json/wp/v2/media?media_type=audio&per_page=50").openConnection() as HttpURLConnection)
        connection.connectTimeout = 12000
        connection.readTimeout = 12000
        connection.setRequestProperty("User-Agent", "DJRahatAndroid/1.0")
        val body = connection.inputStream.bufferedReader().use { it.readText() }
        connection.disconnect()
        val json = JSONArray(body)
        buildList {
            for (i in 0 until json.length()) {
                val item = json.getJSONObject(i)
                val mediaUrl = item.optString("source_url")
                if (mediaUrl.startsWith("https://") || mediaUrl.startsWith("http://")) {
                    val rawTitle = item.optJSONObject("title")?.optString("rendered").orEmpty()
                    val cleanTitle = rawTitle.replace(Regex("<[^>]*>"), "").ifBlank { "DJ Rahat Track ${i + 1}" }
                    add(Track(item.optInt("id", i), cleanTitle, mediaUrl))
                }
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}

@Composable
fun DJRahatApp() {
    val context = LocalContext.current
    val player = remember { ExoPlayer.Builder(context).build() }
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var selectedTrack by remember { mutableStateOf<Track?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf("Home") }
    var favorites by remember { mutableStateOf(setOf<Int>()) }
    var message by remember { mutableStateOf("Loading audio from djrahat.com…") }

    val videos = remember {
        listOf(
            Video("DJ Rahat x Parvez Sazzad | Bangla Folk Mashup", "jHduRTsgmmU", "Official music video"),
            Video("DJ Rahat x Meer Masum x Dilruba Khan | Pagol Mon", "7gRqKZBbDxU", "Bangla remix"),
            Video("DJ Rahat x Zidan | Dhaka Dreams", "Of184LIHFnE", "Official EDM video"),
            Video("DJ Rahat x Tasnim Anika x Hasib | Love Mashup", "WUyxhCY8e-4", "Official music video")
        )
    }

    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(Unit) {
        tracks = loadWebsiteAudio()
        loading = false
        message = if (tracks.isEmpty()) "No public MP3 files were found in the website media library yet." else "${tracks.size} audio tracks loaded from DJ Rahat website."
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Red, background = Black, surface = Card)) {
        Scaffold(
            containerColor = Black,
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF111111)) {
                    listOf("Home" to Icons.Default.Home, "Audio" to Icons.Default.MusicNote, "Videos" to Icons.Default.VideoLibrary, "Library" to Icons.Default.Favorite).forEach { item ->
                        NavigationBarItem(
                            selected = tab == item.first,
                            onClick = { tab = item.first },
                            icon = { Icon(item.second, contentDescription = item.first) },
                            label = { Text(item.first) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Red, selectedTextColor = Color.White, indicatorColor = Red.copy(alpha = .16f), unselectedIconColor = Muted, unselectedTextColor = Muted)
                        )
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(42.dp).background(Red, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Headphones, contentDescription = null, tint = Color.White)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("DJ RAHAT", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black)
                                Text("OFFICIAL MUSIC APP", color = Red, fontSize = 10.sp, letterSpacing = 2.sp)
                            }
                            Text("GUEST", color = Muted, fontSize = 10.sp)
                        }
                    }
                    if (tab == "Home") {
                        item {
                            Box(Modifier.fillMaxWidth().height(164.dp).background(Brush.linearGradient(listOf(Color(0xFF8E101D), Color(0xFF27090D), Color(0xFF151515))), RoundedCornerShape(20.dp)).padding(20.dp), contentAlignment = Alignment.BottomStart) {
                                Column {
                                    Text("DJ RAHAT", color = Color.White.copy(alpha = .75f), fontSize = 12.sp)
                                    Text("Feel the Music.", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Black)
                                    Text("Bangla Folk • Remix • EDM", color = Color.White.copy(alpha = .85f), fontSize = 13.sp)
                                }
                            }
                        }
                        item { SectionHeading("Latest from DJ Rahat", "Official music and video collection") }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                HomeTile("Audio Songs", Icons.Default.MusicNote, Modifier.weight(1f)) { tab = "Audio" }
                                HomeTile("Music Videos", Icons.Default.PlayCircle, Modifier.weight(1f)) { tab = "Videos" }
                            }
                        }
                        item { SectionHeading("Audio Library", message) }
                        if (loading) item { CircularProgressIndicator(color = Red) }
                        else if (tracks.isEmpty()) item { EmptyNotice("No public MP3 files found. Add MP3 files to the public WordPress media library on djrahat.com to make them appear here.") }
                        else items(tracks.take(5), key = { it.id }) { track -> TrackRow(track, favorites.contains(track.id), { favorites = if (favorites.contains(track.id)) favorites - track.id else favorites + track.id }) { playTrack(track, tracks, player); selectedTrack = track } }
                        item { SectionHeading("Featured Videos", "Watch on the official DJ Rahat channel") }
                        items(videos.take(2)) { video -> VideoRow(video) { openYoutube(context, video.youtubeId) } }
                    } else if (tab == "Audio") {
                        item { SectionHeading("All Audio Songs", message) }
                        if (loading) item { CircularProgressIndicator(color = Red) }
                        else if (tracks.isEmpty()) item { EmptyNotice("The website does not currently expose public MP3 media through its WordPress media API. Once MP3 files are publicly available there, this list will populate automatically.") }
                        else items(tracks, key = { it.id }) { track -> TrackRow(track, favorites.contains(track.id), { favorites = if (favorites.contains(track.id)) favorites - track.id else favorites + track.id }) { playTrack(track, tracks, player); selectedTrack = track } }
                    } else if (tab == "Videos") {
                        item { SectionHeading("Music Videos", "Official DJ Rahat videos on YouTube") }
                        items(videos) { video -> VideoRow(video) { openYoutube(context, video.youtubeId) } }
                    } else {
                        item { SectionHeading("Your Favourites", "Saved on this screen while the app is open") }
                        val saved = tracks.filter { favorites.contains(it.id) }
                        if (saved.isEmpty()) item { EmptyNotice("Tap the heart beside a song to add it to your favourites.") }
                        else items(saved, key = { it.id }) { track -> TrackRow(track, true, { favorites = favorites - track.id }) { playTrack(track, tracks, player); selectedTrack = track } }
                    }
                }
                if (selectedTrack != null) {
                    Surface(color = Color(0xFF1B1B1B), shadowElevation = 8.dp) {
                        Row(Modifier.fillMaxWidth().clickable { if (isPlaying) player.pause() else player.play() }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp).background(Red, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.MusicNote, null, tint = Color.White) }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(selectedTrack!!.title, color = Color.White, maxLines = 1, fontWeight = FontWeight.SemiBold)
                                Text("DJ Rahat", color = Muted, fontSize = 11.sp)
                            }
                            IconButton(onClick = { if (isPlaying) player.pause() else player.play() }) { Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Red) }
                            IconButton(onClick = { player.seekToNextMediaItem() }) { Icon(Icons.Default.SkipNext, null, tint = Color.White) }
                        }
                    }
                }
            }
        }
    }
}

private fun playTrack(track: Track, tracks: List<Track>, player: ExoPlayer) {
    val index = tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
    player.setMediaItems(tracks.map { MediaItem.fromUri(it.url) }, index, 0L)
    player.prepare()
    player.play()
}

private fun openYoutube(context: android.content.Context, id: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$id"))
    context.startActivity(intent)
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column {
        Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun HomeTile(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(modifier = modifier.height(94.dp).clickable(onClick = onClick), color = Card, shape = RoundedCornerShape(15.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, null, tint = Red)
            Text(title, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun TrackRow(track: Track, favorite: Boolean, onFavorite: () -> Unit, onPlay: () -> Unit) {
    Surface(color = Card, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).background(Color(0xFF421016), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.MusicNote, null, tint = Red) }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(track.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2)
                Text(track.artist, color = Muted, fontSize = 11.sp)
            }
            IconButton(onClick = onFavorite) { Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = Red) }
            IconButton(onClick = onPlay) { Icon(Icons.Default.PlayCircle, null, tint = Red) }
        }
    }
}

@Composable
private fun VideoRow(video: Video, onClick: () -> Unit) {
    Surface(color = Card, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 86.dp, height = 58.dp).background(Color(0xFF401017), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) { Icon(Icons.Default.PlayCircle, null, tint = Red, modifier = Modifier.size(34.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(video.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2)
                Text(video.subtitle, color = Muted, fontSize = 11.sp)
            }
            Icon(Icons.Default.OpenInNew, null, tint = Red)
        }
    }
}

@Composable
private fun EmptyNotice(text: String) {
    Surface(color = Card, shape = RoundedCornerShape(14.dp)) {
        Text(text, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
    }
}
