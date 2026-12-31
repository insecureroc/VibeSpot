package com.vibespot.music

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vibespot.music.data.model.Track
import com.vibespot.music.player.VibeSpotViewModel
import com.vibespot.music.ui.components.MiniPlayer
import com.vibespot.music.ui.screens.HomeScreen
import com.vibespot.music.ui.screens.LibraryScreen
import com.vibespot.music.ui.screens.NowPlayingScreen
import com.vibespot.music.ui.screens.SearchScreen
import com.vibespot.music.ui.theme.SpotifyBlack
import com.vibespot.music.ui.theme.SpotifyCardElevated
import com.vibespot.music.ui.theme.SpotifyGreen
import com.vibespot.music.ui.theme.SpotifySurface
import com.vibespot.music.ui.theme.SpotifyTextPrimary
import com.vibespot.music.ui.theme.SpotifyTextSecondary
import com.vibespot.music.ui.theme.VibeSpotTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            VibeSpotTheme {
                VibeSpotRoot()
            }
        }
    }
}

@Composable
private fun VibeSpotRoot(vm: VibeSpotViewModel = viewModel()) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var libraryInitialFilter by remember { mutableStateOf("Все") }
    var showNowPlaying by remember { mutableStateOf(false) }
    var trackToAddToPlaylist by remember { mutableStateOf<Track?>(null) }

    val currentTrack by vm.currentTrack.collectAsState()
    val isPlaying by vm.isPlaying.collectAsState()
    val positionMs by vm.positionMs.collectAsState()
    val durationMs by vm.durationMs.collectAsState()
    val favIds by vm.favoriteIds.collectAsState()
    val fx by vm.currentFx.collectAsState()
    val playlists by vm.playlists.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        vm.scanLocalMusic()
    }

    fun requestPermissions() {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.READ_MEDIA_AUDIO)
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    LaunchedEffect(Unit) {
        requestPermissions()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpotifyBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    0 -> HomeScreen(
                        vm = vm,
                        onAddToPlaylist = { trackToAddToPlaylist = it },
                        onOpenFavorites = {
                            libraryInitialFilter = "Любимые"
                            selectedTab = 2
                        }
                    )

                    1 -> SearchScreen(
                        vm = vm,
                        onAddToPlaylist = { trackToAddToPlaylist = it }
                    )

                    2 -> LibraryScreen(
                        vm = vm,
                        initialFilter = libraryInitialFilter,
                        onAddToPlaylist = { trackToAddToPlaylist = it },
                        onRequestAudioPermission = { requestPermissions() }
                    )
                }
            }
        }

        // Bottom MiniPlayer + Navigation Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(SpotifyBlack.copy(alpha = 0.96f))
                .navigationBarsPadding()
        ) {
            currentTrack?.let { tr ->
                val progress = if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f
                MiniPlayer(
                    track = tr,
                    isPlaying = isPlaying,
                    isFavorite = tr.id in favIds,
                    fxActive = fx.isModified,
                    progress = progress,
                    onClick = { showNowPlaying = true },
                    onTogglePlay = { vm.togglePlayPause() },
                    onToggleFavorite = { vm.toggleFavorite(tr) }
                )
            }

            NavigationBar(
                containerColor = SpotifySurface,
                tonalElevation = 0.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Главная") },
                    label = { Text("Главная", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = Color.White,
                        unselectedIconColor = SpotifyTextSecondary,
                        unselectedTextColor = SpotifyTextSecondary,
                        indicatorColor = SpotifyGreen.copy(alpha = 0.18f)
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Search, contentDescription = "Поиск") },
                    label = { Text("Поиск", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = Color.White,
                        unselectedIconColor = SpotifyTextSecondary,
                        unselectedTextColor = SpotifyTextSecondary,
                        indicatorColor = SpotifyGreen.copy(alpha = 0.18f)
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = {
                        libraryInitialFilter = "Все"
                        selectedTab = 2
                    },
                    icon = { Icon(Icons.Default.LibraryMusic, contentDescription = "Медиатека") },
                    label = { Text("Медиатека", fontSize = 11.sp) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = Color.White,
                        unselectedIconColor = SpotifyTextSecondary,
                        unselectedTextColor = SpotifyTextSecondary,
                        indicatorColor = SpotifyGreen.copy(alpha = 0.18f)
                    )
                )
            }
        }

        // Fullscreen Now Playing Overlay
        AnimatedVisibility(
            visible = showNowPlaying && currentTrack != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            NowPlayingScreen(
                vm = vm,
                onClose = { showNowPlaying = false }
            )
        }
    }

    // Add to playlist dialog
    trackToAddToPlaylist?.let { track ->
        AlertDialog(
            onDismissRequest = { trackToAddToPlaylist = null },
            containerColor = SpotifyCardElevated,
            title = {
                Text("Добавить в плейлист", color = SpotifyTextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                if (playlists.isEmpty()) {
                    Text(
                        "У тебя пока нет плейлистов. Создай первый во вкладке «Медиатека» (+).",
                        color = SpotifyTextSecondary
                    )
                } else {
                    Column {
                        playlists.forEach { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        vm.addTrackToPlaylist(pl.id, track)
                                        trackToAddToPlaylist = null
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.QueueMusic, contentDescription = null, tint = SpotifyGreen)
                                Spacer(Modifier.width(12.dp))
                                Text(pl.name, color = SpotifyTextPrimary, fontSize = 15.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { trackToAddToPlaylist = null }) {
                    Text("Закрыть", color = SpotifyGreen)
                }
            }
        )
    }
}
