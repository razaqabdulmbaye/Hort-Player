package com.hortgrowers.musicplayer

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

data class Track(val uri: String, val name: String, val artist: String = "Unknown artist", val lyrics: String = "")

class MainActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer
    private val prefs by lazy { getSharedPreferences("music_player", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        player = ExoPlayer.Builder(this).build()
        setContent { MusicPlayerScreen() }
    }

    @Composable
    private fun MusicPlayerScreen() {
        val tracks = remember { mutableStateListOf<Track>().apply { addAll(loadTracks()) } }
        val favorites = remember { mutableStateListOf<String>().apply {
            prefs.getStringSet("favorites", emptySet())?.let { addAll(it) }
        } }
        val playlists = remember { mutableStateListOf<String>().apply {
            addAll(prefs.getStringSet("playlists", setOf("My Favorites", "Relaxation", "Workout Mix")) ?: emptySet())
        } }
        var selected by remember { mutableIntStateOf(-1) }
        var tab by remember { mutableStateOf("Songs") }
        var shuffle by remember { mutableStateOf(false) }
        var repeat by remember { mutableStateOf(0) } // 0 off, 1 all, 2 one
        var speed by remember { mutableFloatStateOf(1f) }
        var lyricText by remember { mutableStateOf("") }
        var showLyrics by remember { mutableStateOf(false) }
        var playlistName by remember { mutableStateOf("") }
        var timerMinutes by remember { mutableStateOf("0") }
        var timerTracks by remember { mutableStateOf("0") }
        var timerMessage by remember { mutableStateOf("Timer off") }
        var remainingTracks by remember { mutableIntStateOf(0) }
        var elapsed by remember { mutableLongStateOf(0L) }
        var duration by remember { mutableLongStateOf(0L) }
        var isPlaying by remember { mutableStateOf(false) }
        var status by remember { mutableStateOf("Import audio files to begin") }

        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            uris.forEach { uri ->
                try {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } catch (_: Exception) {}
                val name = queryName(uri)
                if (tracks.none { it.uri == uri.toString() }) tracks.add(Track(uri.toString(), name))
            }
            saveTracks(tracks)
            status = "${uris.size} file(s) imported"
        }

        DisposableEffect(Unit) {
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    if (remainingTracks > 0) {
                        remainingTracks--
                        if (remainingTracks == 0) {
                            player.pause()
                            timerMessage = "Track-count timer finished"
                        }
                    }
                }
            }
            player.addListener(listener)
            onDispose { player.removeListener(listener) }
        }
        LaunchedEffect(Unit) {
            while (true) {
                delay(500)
                elapsed = player.currentPosition.coerceAtLeast(0)
                duration = player.duration.takeIf { it > 0 } ?: 0
            }
        }

        val dark = Color(0xFF10141D)
        val panel = Color(0xFF202B39)
        MaterialTheme(colorScheme = darkColorScheme(
            background = dark, surface = panel, primary = Color(0xFF53B786),
            onBackground = Color.White, onSurface = Color.White
        )) {
            Column(Modifier.fillMaxSize().background(dark).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.GraphicEq, null, tint = Color(0xFF53B786), modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("MUSIC PLAYER", color = Color.White, fontSize = 20.sp)
                        Text("Your music. Your world.", color = Color.LightGray, fontSize = 12.sp)
                    }
                    Icon(Icons.Default.Headphones, null, tint = Color.LightGray)
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Songs", "Favorites", "Playlists", "Settings").forEach { item ->
                        FilterChip(selected = tab == item, onClick = { tab = item }, label = { Text(item) })
                    }
                }
                Spacer(Modifier.height(12.dp))
                when (tab) {
                    "Songs" -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Your music", color = Color.White, fontSize = 22.sp, modifier = Modifier.weight(1f))
                            Button(onClick = { picker.launch(arrayOf("audio/*")) }) {
                                Icon(Icons.Default.Add, null); Text(" Import")
                            }
                        }
                        Text(status, color = Color.LightGray, fontSize = 12.sp)
                        LazyColumn(Modifier.weight(1f)) {
                            itemsIndexed(tracks) { index, track ->
                                TrackRow(track, selected == index, favorites.contains(track.uri),
                                    { playTrack(index, tracks, shuffle, repeat) },
                                    {
                                        if (favorites.contains(track.uri)) favorites.remove(track.uri) else favorites.add(track.uri)
                                        prefs.edit().putStringSet("favorites", favorites.toSet()).apply()
                                    },
                                    { selected = index; lyricText = track.lyrics; showLyrics = true })
                            }
                        }
                    }
                    "Favorites" -> {
                        Text("Favorites", color = Color.White, fontSize = 22.sp)
                        LazyColumn(Modifier.weight(1f)) {
                            itemsIndexed(tracks.filter { favorites.contains(it.uri) }) { _, track ->
                                TrackRow(track, false, true, { playTrack(tracks.indexOf(track), tracks, shuffle, repeat) }, {}, {
                                    lyricText = track.lyrics; selected = tracks.indexOf(track); showLyrics = true
                                })
                            }
                        }
                    }
                    "Playlists" -> {
                        Text("Playlists", color = Color.White, fontSize = 22.sp)
                        OutlinedTextField(playlistName, { playlistName = it }, label = { Text("New playlist name") }, modifier = Modifier.fillMaxWidth())
                        Button(onClick = {
                            if (playlistName.isNotBlank()) {
                                playlists.add(playlistName.trim()); playlistName = ""
                                prefs.edit().putStringSet("playlists", playlists.toSet()).apply()
                            }
                        }) { Text("Create playlist") }
                        playlists.forEach { Text("♫  $it", color = Color.White, modifier = Modifier.padding(12.dp)) }
                        Text("Playlist membership and editing will be expanded in the next build.", color = Color.LightGray, fontSize = 12.sp)
                        Spacer(Modifier.weight(1f))
                    }
                    else -> {
                        Text("Playback settings", color = Color.White, fontSize = 22.sp)
                        Text("Playback speed: ${"%.2f".format(speed)}x", color = Color.White)
                        Slider(value = speed, onValueChange = {
                            speed = it
                            player.setPlaybackSpeed(it)
                        }, valueRange = 0.5f..2f)
                        Text("Sleep timer (minutes)", color = Color.White)
                        OutlinedTextField(timerMinutes, { timerMinutes = it.filter(Char::isDigit) }, label = { Text("Minutes") })
                        Button(onClick = {
                            val mins = timerMinutes.toLongOrNull() ?: 0L
                            if (mins > 0) {
                                timerMessage = "Will stop in $mins minute(s)"
                                android.os.Handler(mainLooper).postDelayed({
                                    player.pause(); timerMessage = "Sleep timer finished"
                                }, mins * 60_000L)
                            } else timerMessage = "Enter a duration greater than zero"
                        }) { Text("Start time timer") }
                        Text("Stop after number of tracks", color = Color.White)
                        OutlinedTextField(timerTracks, { timerTracks = it.filter(Char::isDigit) }, label = { Text("Track count") })
                        Button(onClick = {
                            remainingTracks = timerTracks.toIntOrNull() ?: 0
                            timerMessage = if (remainingTracks > 0) "Will stop after $remainingTracks track(s)" else "Enter a track count"
                        }) { Text("Start track timer") }
                        Text(timerMessage, color = Color(0xFF53B786))
                        Text("Google Drive backup: not connected yet", color = Color.LightGray)
                        Text("Cloud backup requires Google OAuth configuration in a later integration step.", color = Color.LightGray, fontSize = 12.sp)
                        Spacer(Modifier.weight(1f))
                    }
                }
                if (selected >= 0 && selected < tracks.size) {
                    val current = tracks[selected]
                    HorizontalDivider(color = Color.DarkGray)
                    Text(current.name, color = Color.White, fontSize = 16.sp)
                    Text(current.artist, color = Color.LightGray, fontSize = 12.sp)
                    Slider(value = if (duration > 0) elapsed.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
                        onValueChange = { player.seekTo(it.toLong()) },
                        valueRange = 0f..(duration.coerceAtLeast(1)).toFloat())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                        IconButton(onClick = { shuffle = !shuffle }) { Icon(Icons.Default.Shuffle, null, tint = if (shuffle) Color(0xFF53B786) else Color.White) }
                        IconButton(onClick = { player.seekToPrevious() }) { Icon(Icons.Default.SkipPrevious, null, tint = Color.White) }
                        IconButton(onClick = { if (player.isPlaying) player.pause() else player.play() }) {
                            Icon(if (isPlaying) Icons.Default.PauseCircle else Icons.Default.PlayCircle, null, tint = Color(0xFF53B786), modifier = Modifier.size(48.dp))
                        }
                        IconButton(onClick = { player.seekToNext() }) { Icon(Icons.Default.SkipNext, null, tint = Color.White) }
                        IconButton(onClick = {
                            repeat = (repeat + 1) % 3
                            player.repeatMode = when (repeat) { 1 -> Player.REPEAT_MODE_ALL; 2 -> Player.REPEAT_MODE_ONE; else -> Player.REPEAT_MODE_OFF }
                        }) { Icon(Icons.Default.Repeat, null, tint = if (repeat != 0) Color(0xFF53B786) else Color.White) }
                    }
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Repeat: ${listOf("Off", "All", "One")[repeat]}", color = Color.LightGray, fontSize = 11.sp)
                        TextButton(onClick = { lyricText = current.lyrics; showLyrics = true }) { Text("Lyrics") }
                        TextButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply { type = "audio/*"; putExtra(Intent.EXTRA_STREAM, Uri.parse(current.uri)); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                            startActivity(Intent.createChooser(send, "Share music"))
                        }) { Text("Share") }
                    }
                } else {
                    Spacer(Modifier.height(10.dp))
                    Text("Import music to start listening.", color = Color.LightGray)
                }
            }
        }
        if (showLyrics) {
            AlertDialog(onDismissRequest = { showLyrics = false },
                title = { Text("Lyrics") },
                text = { OutlinedTextField(lyricText, { lyricText = it }, modifier = Modifier.fillMaxWidth(), minLines = 5) },
                confirmButton = {
                    TextButton(onClick = {
                        if (selected in tracks.indices) {
                            tracks[selected] = tracks[selected].copy(lyrics = lyricText)
                            saveTracks(tracks)
                        }
                        showLyrics = false
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { showLyrics = false }) { Text("Cancel") } })
        }
    }

    private fun playTrack(index: Int, tracks: List<Track>, shuffle: Boolean, repeat: Int) {
        if (index !in tracks.indices) return
        val ordered = if (shuffle) tracks.shuffled() else tracks
        val selectedTrack = tracks[index]
        val start = ordered.indexOfFirst { it.uri == selectedTrack.uri }.coerceAtLeast(0)
        player.setMediaItems(ordered.map { MediaItem.fromUri(Uri.parse(it.uri)) }, start, 0)
        player.repeatMode = when (repeat) { 1 -> Player.REPEAT_MODE_ALL; 2 -> Player.REPEAT_MODE_ONE; else -> Player.REPEAT_MODE_OFF }
        player.prepare()
        player.play()
    }

    private fun queryName(uri: Uri): String {
        var name = "Audio file"
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) name = it.getString(0) ?: name
        }
        return name
    }

    private fun saveTracks(tracks: List<Track>) {
        val array = JSONArray()
        tracks.forEach { array.put(JSONObject().put("uri", it.uri).put("name", it.name).put("artist", it.artist).put("lyrics", it.lyrics)) }
        prefs.edit().putString("tracks", array.toString()).apply()
    }

    private fun loadTracks(): List<Track> {
        return try {
            val array = JSONArray(prefs.getString("tracks", "[]"))
            (0 until array.length()).map {
                val o = array.getJSONObject(it)
                Track(o.getString("uri"), o.getString("name"), o.optString("artist", "Unknown artist"), o.optString("lyrics", ""))
            }
        } catch (_: Exception) { emptyList() }
    }

    override fun onDestroy() {
        player.release()
        super.onDestroy()
    }
}

@Composable
fun TrackRow(track: Track, selected: Boolean, favorite: Boolean, onPlay: () -> Unit, onFavorite: () -> Unit, onLyrics: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp).background(if (selected) Color(0xFF263B34) else Color(0xFF202B39), RoundedCornerShape(12.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.MusicNote, null, tint = Color(0xFF53B786), modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f).clickable { onPlay() }.padding(start = 10.dp)) {
            Text(track.name, color = Color.White, maxLines = 1)
            Text(track.artist, color = Color.LightGray, fontSize = 11.sp)
        }
        IconButton(onClick = onFavorite) { Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = if (favorite) Color(0xFFE8799B) else Color.LightGray) }
        IconButton(onClick = onLyrics) { Icon(Icons.Default.Lyrics, null, tint = Color.LightGray) }
    }
}
