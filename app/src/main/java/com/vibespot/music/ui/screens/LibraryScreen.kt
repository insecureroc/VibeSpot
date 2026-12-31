package com.vibespot.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibespot.music.BuildConfig
import com.vibespot.music.data.model.Track
import com.vibespot.music.player.VibeSpotViewModel
import com.vibespot.music.ui.components.TrackRow
import com.vibespot.music.ui.theme.SpotifyCard
import com.vibespot.music.ui.theme.SpotifyCardElevated
import com.vibespot.music.ui.theme.SpotifyGreen
import com.vibespot.music.ui.theme.SpotifyTextPrimary
import com.vibespot.music.ui.theme.SpotifyTextSecondary

@Composable
fun LibraryScreen(
    vm: VibeSpotViewModel,
    initialFilter: String = "Все",
    onAddToPlaylist: (Track) -> Unit,
    onRequestAudioPermission: () -> Unit
) {
    val localTracks by vm.localTracks.collectAsState()
    val favIds by vm.favoriteIds.collectAsState()
    val playlists by vm.playlists.collectAsState()
    val currentTrack by vm.currentTrack.collectAsState()
    val fxMap by vm.trackFxMap.collectAsState()
    val updateStatus by vm.updateStatusMessage.collectAsState()
    val availableUpdate by vm.availableUpdate.collectAsState()

    var activeFilter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var openedPlaylistId by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    val favoriteTracks = remember(favIds, localTracks) {
        favIds.mapNotNull { vm.resolveTrackById(it) }
    }

    if (openedPlaylistId != null) {
        val isLiked = openedPlaylistId == "__LIKED__"
        val pl = playlists.firstOrNull { it.id == openedPlaylistId }
        val tracks = if (isLiked) favoriteTracks else (pl?.trackIds?.mapNotNull { vm.resolveTrackById(it) } ?: emptyList())
        val title = if (isLiked) "Любимые треки" else (pl?.name ?: "Плейлист")

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { openedPlaylistId = null }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = SpotifyTextPrimary)
                }
                Text(
                    text = title,
                    color = SpotifyTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (tracks.isNotEmpty()) {
                    Button(
                        onClick = { vm.playTrack(tracks.first(), tracks) },
                        colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen, contentColor = Color.Black),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Играть", fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (tracks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Пока пусто — добавь треки лайком или кнопкой +", color = SpotifyTextSecondary)
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
                    items(tracks, key = { it.id }) { track ->
                        TrackRow(
                            track = track,
                            isCurrent = currentTrack?.id == track.id,
                            isFavorite = track.id in favIds,
                            hasSavedFx = track.id in fxMap,
                            onClick = { vm.playTrack(track, tracks) },
                            onToggleFavorite = { vm.toggleFavorite(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) }
                        )
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 140.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Медиатека",
                    color = SpotifyTextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                IconButton(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "New Playlist", tint = SpotifyTextPrimary, modifier = Modifier.size(28.dp))
                }
            }
        }

        item {
            val filters = listOf("Все", "Плейлисты", "Любимые", "На устройстве")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filters) { f ->
                    FilterChip(
                        selected = activeFilter == f,
                        onClick = { activeFilter = f },
                        label = { Text(f) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SpotifyGreen,
                            selectedLabelColor = Color.Black,
                            containerColor = SpotifyCard,
                            labelColor = SpotifyTextPrimary
                        ),
                        border = null
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        if (activeFilter == "Все" || activeFilter == "Любимые") {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openedPlaylistId = "__LIKED__" }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF450AF5), Color(0xFF1DB954)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Любимые треки", color = SpotifyTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Плейлист • ${favIds.size} треков", color = SpotifyTextSecondary, fontSize = 13.sp)
                    }
                }
            }
        }

        if (activeFilter == "Все" || activeFilter == "Плейлисты") {
            items(playlists, key = { it.id }) { pl ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openedPlaylistId = pl.id }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SpotifyCardElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.QueueMusic, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pl.name, color = SpotifyTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text("Плейлист • ${pl.trackIds.size} треков", color = SpotifyTextSecondary, fontSize = 13.sp)
                    }
                    IconButton(onClick = { vm.deletePlaylist(pl.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = SpotifyTextSecondary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        if (activeFilter == "Все" || activeFilter == "На устройстве") {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Файлы на устройстве (${localTracks.size})", color = SpotifyTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = onRequestAudioPermission) {
                        Text("Обновить", color = SpotifyGreen)
                    }
                }
            }
            if (localTracks.isEmpty()) {
                item {
                    Text(
                        text = "Нет локальных файлов или не выдано разрешение на аудио. Нажми «Обновить».",
                        color = SpotifyTextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            } else {
                items(localTracks, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = currentTrack?.id == track.id,
                        isFavorite = track.id in favIds,
                        hasSavedFx = track.id in fxMap,
                        onClick = { vm.playTrack(track, localTracks) },
                        onToggleFavorite = { vm.toggleFavorite(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) }
                    )
                }
            }
        }

        // App version & Update Checker Card
        item {
            Spacer(Modifier.height(18.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SpotifyCard)
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = SpotifyGreen)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("VibeSpot v${BuildConfig.VERSION_NAME}", color = SpotifyTextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            text = updateStatus ?: "Проверка обновлений через GitHub Releases",
                            color = SpotifyTextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { vm.checkForUpdates(silent = false) },
                        colors = ButtonDefaults.buttonColors(containerColor = SpotifyCardElevated, contentColor = SpotifyTextPrimary),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text("Проверить обновления", fontSize = 13.sp)
                    }
                    if (availableUpdate != null) {
                        Button(
                            onClick = { vm.startUpdateDownloadAndInstall() },
                            colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen, contentColor = Color.Black),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text("Установить ${availableUpdate!!.tagName}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = SpotifyCardElevated,
            title = { Text("Новый плейлист", color = SpotifyTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Например: Ночной дрифт") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.createPlaylist(newPlaylistName)
                    newPlaylistName = ""
                    showCreateDialog = false
                }) {
                    Text("Создать", color = SpotifyGreen, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Отмена", color = SpotifyTextSecondary)
                }
            }
        )
    }
}
