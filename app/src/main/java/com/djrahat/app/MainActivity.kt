package com.djrahat.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF090811)
private val Panel = Color(0xFF171326)
private val Purple = Color(0xFF9B5CFF)
private val Muted = Color(0xFFAAA3BA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DJRahatApp() }
    }
}

@Composable
fun DJRahatApp() {
    var selectedTab by remember { mutableStateOf("Home") }
    var favorite by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ink,
            surface = Panel,
            primary = Purple,
            secondary = Color(0xFFC49BFF)
        )
    ) {
        Scaffold(
            containerColor = Ink,
            bottomBar = {
                NavigationBar(containerColor = Panel, contentColor = Color.White) {
                    listOf(
                        "Home" to Icons.Default.Home,
                        "Music" to Icons.Default.LibraryMusic,
                        "Videos" to Icons.Default.VideoLibrary,
                        "Search" to Icons.Default.Search
                    ).forEach { (label, icon) ->
                        NavigationBarItem(
                            selected = selectedTab == label,
                            onClick = { selectedTab = label },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Purple,
                                selectedTextColor = Color.White,
                                indicatorColor = Purple.copy(alpha = .18f),
                                unselectedIconColor = Muted,
                                unselectedTextColor = Muted
                            )
                        )
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("DJ RAHAT", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
                                Text("OFFICIAL MUSIC APP", color = Purple, fontSize = 10.sp, letterSpacing = 2.sp)
                            }
                            Surface(shape = RoundedCornerShape(50), color = Panel) {
                                Text("GUEST", color = Muted, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), fontSize = 11.sp)
                            }
                        }
                    }
                    item {
                        Box(
                            Modifier.fillMaxWidth().height(178.dp)
                                .background(Brush.linearGradient(listOf(Color(0xFF4B2080), Color(0xFF171326), Color(0xFF25133B))), RoundedCornerShape(24.dp))
                                .padding(20.dp),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Column {
                                Text("WELCOME TO", color = Color.White.copy(alpha = .75f), fontSize = 12.sp)
                                Text("DJ RAHAT", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                                Text("Discover • Listen • Watch", color = Color.White.copy(alpha = .8f), fontSize = 13.sp)
                            }
                        }
                    }
                    item { SectionTitle("Explore Music", "Your music destination") }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FeatureCard("Songs", "Audio library", Modifier.weight(1f), Icons.Default.LibraryMusic)
                            FeatureCard("Videos", "Music videos", Modifier.weight(1f), Icons.Default.VideoLibrary)
                        }
                    }
                    item { SectionTitle("Your Collection", "Keep your favourites close") }
                    item {
                        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.FavoriteBorder, null, tint = Purple)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Favourite music", color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text("Save tracks you love", color = Muted, fontSize = 12.sp)
                                }
                                Switch(checked = favorite, onCheckedChange = { favorite = it })
                            }
                        }
                    }
                    item {
                        Text(
                            "Music catalogue will connect to djrahat.com in the next integration stage.",
                            color = Muted, fontSize = 12.sp
                        )
                    }
                }
                Surface(color = Panel, tonalElevation = 4.dp) {
                    Row(
                        Modifier.fillMaxWidth().clickable { playing = !playing }.padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(42.dp).background(Purple.copy(alpha = .25f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                            Text("DR", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("DJ Rahat", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("Choose a song to start listening", color = Muted, fontSize = 11.sp)
                        }
                        IconButton(onClick = { playing = !playing }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Play", tint = Purple)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column {
        Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun FeatureCard(title: String, subtitle: String, modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Surface(modifier = modifier.height(112.dp), color = Panel, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, null, tint = Purple)
            Column {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold)
                Text(subtitle, color = Muted, fontSize = 11.sp)
            }
        }
    }
}
