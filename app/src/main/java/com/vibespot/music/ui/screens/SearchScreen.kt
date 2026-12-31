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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibespot.music.data.model.Track
import com.vibespot.music.player.VibeSpotViewModel
import com.vibespot.music.ui.components.TrackRow
import com.vibespot.music.ui.theme.SpotifyCard
import com.vibespot.music.ui.theme.SpotifyGreen
import com.vibespot.music.ui.theme.SpotifyTextPrimary
import com.vibespot.music.ui.theme.SpotifyTextSecondary

private val GENRE_TILES = listOf(
    Triple("Electronic", Color(0xFF0D73EC), Color(0xFF063B7A)),
    Triple("Hip-Hop/Rap", Color(0xFFDC148C), Color(0xFF7B0B4E)),
    Triple("Phonk", Color(0xFF8D67AB), Color(0xFF3E2654)),
    Triple("Trap", Color(0xFFE8115B), Color(0xFF7D0830)),
    Triple("House", Color(0xFF1E8E3E), Color(0xFF0D4D20)),
    Triple("Lo-Fi", Color(0xFF477D95), Color(0xFF1F3E4D)),
    Triple("Pop", Color(0xFFE13300), Color(0xFF7A1C00)),
    Triple("Ambient", Color(0xFF503750), Color(0xFF231523)),
    Triple("Rock", Color(0xFFBA5D07), Color(0xFF663202)),
    Triple("Techno", Color(0xFF148A08), Color(0xFF0A4704))
)

@Composable
fun SearchScreen(
    vm: VibeSpotViewModel,
    onAddToPlaylist: (Track) -> Unit
) {
    val query by vm.searchQuery.collectAsState()
    val results by vm.searchResults.collectAsState()
    val isSearching by vm.isSearching.collectAsState()
    val currentTrack by vm.currentTrack.collectAsState()
    val favIds by vm.favoriteIds.collectAsState()
    val fxMap by vm.trackFxMap.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "Поиск",
            color = SpotifyTextPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )

        OutlinedTextField(
            value = query,
            onValueChange = { vm.onSearchQueryChange(it) },
            placeholder = {
                Text("Треки, артисты, эдиты...", color = SpotifyTextSecondary)
            },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null, tint = SpotifyTextPrimary)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { vm.onSearchQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = SpotifyTextSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SpotifyCard,
                unfocusedContainerColor = SpotifyCard,
                focusedBorderColor = SpotifyGreen,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = SpotifyTextPrimary,
                unfocusedTextColor = SpotifyTextPrimary,
                cursorColor = SpotifyGreen
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(12.dp))

        if (isSearching) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 40.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = SpotifyGreen)
            }
        } else if (query.isBlank()) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = "Обзор жанров",
                        color = SpotifyTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
                items(GENRE_TILES.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { (genre, c1, c2) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(86.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Brush.linearGradient(listOf(c1, c2)))
                                    .clickable { vm.searchByGenre(genre) }
                                    .padding(14.dp),
                                contentAlignment = Alignment.TopStart
                            ) {
                                Text(
                                    text = genre,
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }
        } else if (results.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 56.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Ничего не найдено по «$query»",
                    color = SpotifyTextSecondary,
                    fontSize = 15.sp
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 140.dp)) {
                items(results, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = currentTrack?.id == track.id,
                        isFavorite = track.id in favIds,
                        hasSavedFx = track.id in fxMap,
                        onClick = { vm.playTrack(track, results) },
                        onToggleFavorite = { vm.toggleFavorite(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) }
                    )
                }
            }
        }
    }
}
