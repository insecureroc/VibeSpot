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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibespot.music.data.model.Track
import com.vibespot.music.player.VibeSpotViewModel
import com.vibespot.music.ui.components.SpotifyUpdateBanner
import com.vibespot.music.ui.components.TrackArtwork
import com.vibespot.music.ui.components.TrackRow
import com.vibespot.music.ui.theme.SpotifyCard
import com.vibespot.music.ui.theme.SpotifyGreen
import com.vibespot.music.ui.theme.SpotifyTextPrimary
import com.vibespot.music.ui.theme.SpotifyTextSecondary
import java.util.Calendar

@Composable
fun HomeScreen(
    vm: VibeSpotViewModel,
    onAddToPlaylist: (Track) -> Unit,
    onOpenFavorites: () -> Unit
) {
    val localTracks by vm.localTracks.collectAsState()
    val trending by vm.trendingTracks.collectAsState()
    val electronic by vm.electronicTracks.collectAsState()
    val hipHop by vm.hipHopTracks.collectAsState()
    val recents by vm.recentTracks.collectAsState()
    val currentTrack by vm.currentTrack.collectAsState()
    val favIds by vm.favoriteIds.collectAsState()
    val fxMap by vm.trackFxMap.collectAsState()
    val isLoading by vm.isLoadingHome.collectAsState()

    val update by vm.availableUpdate.collectAsState()
    val dismissed by vm.updateDismissed.collectAsState()
    val isDownloading by vm.isDownloadingUpdate.collectAsState()
    val downloadProgress by vm.downloadProgress.collectAsState()

    val greeting = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "Доброе утро"
        in 12..17 -> "Добрый день"
        in 18..22 -> "Добрый вечер"
        else -> "Доброй ночи"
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
                    text = greeting,
                    color = SpotifyTextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(SpotifyGreen)
                            .clickable { vm.playMyWave() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Моя волна",
                            color = Color.Black,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    IconButton(onClick = { vm.refreshHome() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = SpotifyTextPrimary
                        )
                    }
                }
            }
        }

        // Spotify-style in-app update banner!
        item {
            SpotifyUpdateBanner(
                update = update,
                dismissed = dismissed,
                isDownloading = isDownloading,
                downloadProgress = downloadProgress,
                onUpdateClick = { vm.startUpdateDownloadAndInstall() },
                onDismiss = { vm.dismissUpdateBanner() }
            )
        }

        // Quick 2-column grid like Spotify Home top tiles
        item {
            val quickItems = (recents + localTracks + trending).distinctBy { it.id }.take(5)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Liked Songs tile
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SpotifyCard)
                            .clickable(onClick = onOpenFavorites),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF450AF5), Color(0xFF1DB954))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Любимые (${favIds.size})",
                            color = SpotifyTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }

                    quickItems.getOrNull(0)?.let { t ->
                        QuickTrackTile(
                            track = t,
                            modifier = Modifier.weight(1f),
                            onClick = { vm.playTrack(t, quickItems) }
                        )
                    } ?: Spacer(Modifier.weight(1f))
                }

                if (quickItems.size > 1) {
                    val pairs = quickItems.drop(1).chunked(2)
                    pairs.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { t ->
                                QuickTrackTile(
                                    track = t,
                                    modifier = Modifier.weight(1f),
                                    onClick = { vm.playTrack(t, quickItems) }
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (isLoading && trending.isEmpty() && localTracks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = SpotifyGreen)
                }
            }
        }

        // Local tracks on device
        if (localTracks.isNotEmpty()) {
            item {
                SectionHeader("Твоя музыка на телефоне (${localTracks.size})")
            }
            item {
                TrackCarousel(
                    tracks = localTracks.take(15),
                    onPlay = { t -> vm.playTrack(t, localTracks) }
                )
            }
        }

        // Trending on Audius
        if (trending.isNotEmpty()) {
            item {
                SectionHeader("В тренде сейчас")
            }
            item {
                TrackCarousel(
                    tracks = trending,
                    onPlay = { t -> vm.playTrack(t, trending) }
                )
            }
        }

        // Electronic & Bass
        if (electronic.isNotEmpty()) {
            item {
                SectionHeader("Electronic & Bass")
            }
            item {
                TrackCarousel(
                    tracks = electronic,
                    onPlay = { t -> vm.playTrack(t, electronic) }
                )
            }
        }

        // Hip-Hop / Rap list
        if (hipHop.isNotEmpty()) {
            item {
                SectionHeader("Hip-Hop & Rap")
            }
            items(hipHop.take(8), key = { it.id }) { track ->
                TrackRow(
                    track = track,
                    isCurrent = currentTrack?.id == track.id,
                    isFavorite = track.id in favIds,
                    hasSavedFx = track.id in fxMap,
                    onClick = { vm.playTrack(track, hipHop) },
                    onToggleFavorite = { vm.toggleFavorite(track) },
                    onAddToPlaylist = { onAddToPlaylist(track) }
                )
            }
        }
    }
}

@Composable
private fun QuickTrackTile(
    track: Track,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SpotifyCard)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackArtwork(url = track.artworkUrl, size = 56.dp, cornerRadius = 0.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            text = track.title,
            color = SpotifyTextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = 8.dp)
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        color = SpotifyTextPrimary,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp)
    )
}

@Composable
private fun TrackCarousel(
    tracks: List<Track>,
    onPlay: (Track) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(tracks, key = { it.id }) { track ->
            Column(
                modifier = Modifier
                    .width(142.dp)
                    .clickable { onPlay(track) }
            ) {
                TrackArtwork(
                    url = track.artworkUrl,
                    size = 142.dp,
                    cornerRadius = 10.dp
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = track.title,
                    color = SpotifyTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    color = SpotifyTextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
