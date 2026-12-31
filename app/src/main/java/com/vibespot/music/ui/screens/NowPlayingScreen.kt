package com.vibespot.music.ui.screens

import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.vibespot.music.data.model.AudioFxSettings
import com.vibespot.music.player.VibeSpotViewModel
import com.vibespot.music.ui.components.TrackArtwork
import com.vibespot.music.ui.components.TrackRow
import com.vibespot.music.ui.components.formatTimeMs
import com.vibespot.music.ui.theme.SpotifyBlack
import com.vibespot.music.ui.theme.SpotifyCard
import com.vibespot.music.ui.theme.SpotifyCardElevated
import com.vibespot.music.ui.theme.SpotifyGreen
import com.vibespot.music.ui.theme.SpotifyGreenBright
import com.vibespot.music.ui.theme.SpotifyTextPrimary
import com.vibespot.music.ui.theme.SpotifyTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class PlayerOverlayTab { NONE, FX, LYRICS, QUEUE }

@Composable
fun NowPlayingScreen(
    vm: VibeSpotViewModel,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val track by vm.currentTrack.collectAsState()
    val isPlaying by vm.isPlaying.collectAsState()
    val positionMs by vm.positionMs.collectAsState()
    val durationMs by vm.durationMs.collectAsState()
    val shuffle by vm.shuffleEnabled.collectAsState()
    val repeatMode by vm.repeatMode.collectAsState()
    val favIds by vm.favoriteIds.collectAsState()
    val fx by vm.currentFx.collectAsState()
    val lyrics by vm.lyrics.collectAsState()
    val isLoadingLyrics by vm.isLoadingLyrics.collectAsState()
    val queue by vm.queue.collectAsState()
    val fxMap by vm.trackFxMap.collectAsState()
    val sleepMinutes by vm.sleepTimerMinutesLeft.collectAsState()

    var activeTab by remember { mutableStateOf(PlayerOverlayTab.NONE) }
    var draggingProgress by remember { mutableStateOf<Float?>(null) }
    var savedBanner by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var dynamicTopColor by remember { mutableStateOf(Color(0xFF1A3324)) }

    val current = track ?: return
    val isFav = current.id in favIds
    val safeDur = durationMs.coerceAtLeast(1L)
    val sliderPos = draggingProgress ?: (positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)

    // Extract Spotify-style dynamic background color from track artwork
    LaunchedEffect(current.artworkUrl) {
        val url = current.artworkUrl
        if (url.isNullOrBlank()) {
            dynamicTopColor = Color(0xFF1A3324)
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.IO) {
            try {
                val loader = ImageLoader(context)
                val req = ImageRequest.Builder(context)
                    .data(url)
                    .allowHardware(false)
                    .build()
                val res = loader.execute(req)
                val bmp = (res as? SuccessResult)?.drawable?.let { (it as? BitmapDrawable)?.bitmap }
                if (bmp != null) {
                    val palette = Palette.from(bmp).generate()
                    val argb = palette.getDarkVibrantColor(
                        palette.getVibrantColor(
                            palette.getDarkMutedColor(0xFF1A3324.toInt())
                        )
                    )
                    Color(argb).copy(alpha = 0.85f)
                } else Color(0xFF1A3324)
            } catch (_: Exception) {
                Color(0xFF1A3324)
            }
        }
        dynamicTopColor = extracted
    }

    val animatedTopColor by animateColorAsState(
        targetValue = dynamicTopColor,
        animationSpec = tween(600),
        label = "bgColor"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(animatedTopColor, Color(0xFF101318), SpotifyBlack)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            // Top bar with Sleep Timer & Share
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Minimize",
                        tint = SpotifyTextPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (fx.isModified) "FX: ${fx.presetName}" else "СЕЙЧАС ИГРАЕТ",
                        color = if (fx.isModified) SpotifyGreenBright else SpotifyTextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = current.album.ifBlank { current.source.name },
                        color = SpotifyTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showSleepDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Bedtime,
                            contentDescription = "Sleep Timer",
                            tint = if (sleepMinutes != null) SpotifyGreenBright else SpotifyTextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Слушаю в VibeSpot: ${current.artist} — ${current.title}")
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Поделиться треком"))
                    }) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share",
                            tint = SpotifyTextPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            if (sleepMinutes != null) {
                Text(
                    text = "Таймер сна: осталось $sleepMinutes мин",
                    color = SpotifyGreenBright,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 4.dp)
                )
            }

            // Center content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                when (activeTab) {
                    PlayerOverlayTab.NONE -> {
                        TrackArtwork(
                            url = current.artworkUrl,
                            size = 310.dp,
                            cornerRadius = 16.dp,
                            modifier = Modifier
                                .fillMaxWidth(0.88f)
                                .aspectRatio(1f)
                        )
                    }

                    PlayerOverlayTab.FX -> {
                        FxControlPanel(
                            fx = fx,
                            savedBanner = savedBanner,
                            onFxChange = {
                                savedBanner = false
                                vm.updateFx(it)
                            },
                            onSaveForTrack = {
                                vm.saveFxForCurrentTrack()
                                savedBanner = true
                            }
                        )
                    }

                    PlayerOverlayTab.LYRICS -> {
                        LyricsPanel(
                            isLoading = isLoadingLyrics,
                            lyrics = lyrics,
                            positionMs = positionMs,
                            onSeek = { vm.seekTo(it) }
                        )
                    }

                    PlayerOverlayTab.QUEUE -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            item {
                                Text(
                                    text = "Очередь (${queue.size})",
                                    color = SpotifyTextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                            }
                            items(queue, key = { it.id }) { qTrack ->
                                TrackRow(
                                    track = qTrack,
                                    isCurrent = qTrack.id == current.id,
                                    isFavorite = qTrack.id in favIds,
                                    hasSavedFx = qTrack.id in fxMap,
                                    onClick = { vm.playTrack(qTrack, queue) },
                                    onToggleFavorite = { vm.toggleFavorite(qTrack) }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Title + Artist + Favorite
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = current.title,
                        color = SpotifyTextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = current.artist,
                        color = SpotifyTextSecondary,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { vm.toggleFavorite(current) }) {
                    Icon(
                        imageVector = if (isFav) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (isFav) SpotifyGreen else SpotifyTextSecondary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Slider(
                value = sliderPos,
                onValueChange = { draggingProgress = it },
                onValueChangeFinished = {
                    val target = ((draggingProgress ?: sliderPos) * safeDur).toLong()
                    vm.seekTo(target)
                    draggingProgress = null
                },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = SpotifyGreenBright,
                    inactiveTrackColor = Color(0xFF3E3E46)
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatTimeMs((sliderPos * safeDur).toLong()), color = SpotifyTextSecondary, fontSize = 12.sp)
                Text(formatTimeMs(durationMs), color = SpotifyTextSecondary, fontSize = 12.sp)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { vm.toggleShuffle() }) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (shuffle) SpotifyGreenBright else SpotifyTextSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(onClick = { vm.skipPrevious() }) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Prev",
                        tint = SpotifyTextPrimary,
                        modifier = Modifier.size(38.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable { vm.togglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.Black,
                        modifier = Modifier.size(38.dp)
                    )
                }
                IconButton(onClick = { vm.skipNext() }) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next",
                        tint = SpotifyTextPrimary,
                        modifier = Modifier.size(38.dp)
                    )
                }
                IconButton(onClick = { vm.cycleRepeatMode() }) {
                    Icon(
                        imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                        contentDescription = "Repeat",
                        tint = if (repeatMode != Player.REPEAT_MODE_OFF) SpotifyGreenBright else SpotifyTextSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp, top = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                OverlayToggleChip(
                    label = "FX Пульт",
                    icon = Icons.Default.GraphicEq,
                    active = activeTab == PlayerOverlayTab.FX || fx.isModified,
                    selected = activeTab == PlayerOverlayTab.FX,
                    onClick = {
                        activeTab = if (activeTab == PlayerOverlayTab.FX) PlayerOverlayTab.NONE else PlayerOverlayTab.FX
                    }
                )
                OverlayToggleChip(
                    label = "Текст",
                    icon = Icons.Default.Lyrics,
                    active = activeTab == PlayerOverlayTab.LYRICS,
                    selected = activeTab == PlayerOverlayTab.LYRICS,
                    onClick = {
                        activeTab = if (activeTab == PlayerOverlayTab.LYRICS) PlayerOverlayTab.NONE else PlayerOverlayTab.LYRICS
                    }
                )
                OverlayToggleChip(
                    label = "Очередь",
                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                    active = activeTab == PlayerOverlayTab.QUEUE,
                    selected = activeTab == PlayerOverlayTab.QUEUE,
                    onClick = {
                        activeTab = if (activeTab == PlayerOverlayTab.QUEUE) PlayerOverlayTab.NONE else PlayerOverlayTab.QUEUE
                    }
                )
            }
        }
    }

    if (showSleepDialog) {
        val options = listOf(0 to "Выключить таймер", 15 to "15 минут", 30 to "30 минут", 45 to "45 минут", 60 to "1 час")
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            containerColor = SpotifyCardElevated,
            title = { Text("Таймер сна", color = SpotifyTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    options.forEach { (mins, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.setSleepTimer(mins)
                                    showSleepDialog = false
                                }
                                .padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                color = if (sleepMinutes == mins && mins > 0) SpotifyGreenBright else SpotifyTextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepDialog = false }) {
                    Text("Закрыть", color = SpotifyGreen)
                }
            }
        )
    }
}

@Composable
private fun OverlayToggleChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) SpotifyGreen.copy(alpha = 0.22f) else SpotifyCard)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) SpotifyGreenBright else SpotifyTextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = if (active) SpotifyGreenBright else SpotifyTextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun FxControlPanel(
    fx: AudioFxSettings,
    savedBanner: Boolean,
    onFxChange: (AudioFxSettings) -> Unit,
    onSaveForTrack: () -> Unit
) {
    val reverbLabels = listOf("Off", "Room", "Med", "Hall", "Plate")
    val eqLabels = listOf("60Hz", "230Hz", "910Hz", "3.6k", "14k")
    val eqBands = if (fx.eqBandsDb.size == 5) fx.eqBandsDb else listOf(0, 0, 0, 0, 0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(SpotifyCard.copy(alpha = 0.92f))
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Живой DSP-пульт + 5-band EQ",
            color = SpotifyTextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AudioFxSettings.PRESETS) { preset ->
                FilterChip(
                    selected = fx.presetName == preset.presetName,
                    onClick = { onFxChange(preset) },
                    label = { Text(preset.presetName, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SpotifyGreen,
                        selectedLabelColor = Color.Black,
                        containerColor = SpotifyCardElevated,
                        labelColor = SpotifyTextPrimary
                    ),
                    border = null
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Text("Скорость: ${String.format("%.2fx", fx.speed)}", color = SpotifyTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Slider(
            value = fx.speed,
            onValueChange = {
                val snapped = (it * 50f).roundToInt() / 50f
                onFxChange(fx.copy(speed = snapped, presetName = "Custom"))
            },
            valueRange = 0.65f..1.40f,
            colors = SliderDefaults.colors(thumbColor = SpotifyGreenBright, activeTrackColor = SpotifyGreen)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Тон = Скорость (TikTok Slowed / Sped Up)",
                color = SpotifyTextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = fx.linkPitch,
                onCheckedChange = { onFxChange(fx.copy(linkPitch = it, presetName = "Custom")) },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = SpotifyGreen)
            )
        }

        Spacer(Modifier.height(6.dp))

        Text("Bass Boost: ${(fx.bassBoost / 10)}%", color = SpotifyTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Slider(
            value = fx.bassBoost.toFloat(),
            onValueChange = { onFxChange(fx.copy(bassBoost = it.roundToInt(), presetName = "Custom")) },
            valueRange = 0f..1000f,
            colors = SliderDefaults.colors(thumbColor = SpotifyGreenBright, activeTrackColor = SpotifyGreen)
        )

        Text("Loudness Boost: +${String.format("%.1f", fx.loudnessMb / 100f)} dB", color = SpotifyTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Slider(
            value = fx.loudnessMb.toFloat(),
            onValueChange = { onFxChange(fx.copy(loudnessMb = it.roundToInt(), presetName = "Custom")) },
            valueRange = 0f..1500f,
            colors = SliderDefaults.colors(thumbColor = SpotifyGreenBright, activeTrackColor = SpotifyGreen)
        )

        Text("Reverb: ${reverbLabels.getOrElse(fx.reverbPreset) { "Off" }}", color = SpotifyTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            reverbLabels.forEachIndexed { idx, label ->
                FilterChip(
                    selected = fx.reverbPreset == idx,
                    onClick = { onFxChange(fx.copy(reverbPreset = idx, presetName = "Custom")) },
                    label = { Text(label, fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SpotifyGreen,
                        selectedLabelColor = Color.Black,
                        containerColor = SpotifyCardElevated,
                        labelColor = SpotifyTextPrimary
                    ),
                    border = null
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("5-полосный Эквалайзер", color = SpotifyTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        eqLabels.forEachIndexed { idx, bandLabel ->
            val db = eqBands[idx]
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(bandLabel, color = SpotifyTextSecondary, fontSize = 11.sp, modifier = Modifier.width(42.dp))
                Slider(
                    value = db.toFloat(),
                    onValueChange = { v ->
                        val updated = eqBands.toMutableList().apply { set(idx, v.roundToInt()) }
                        onFxChange(fx.copy(eqBandsDb = updated, presetName = "Custom"))
                    },
                    valueRange = -12f..12f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = SpotifyGreenBright, activeTrackColor = SpotifyGreen)
                )
                Text("${if (db > 0) "+" else ""}$db", color = SpotifyTextPrimary, fontSize = 11.sp, modifier = Modifier.width(30.dp))
            }
        }

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = onSaveForTrack,
            colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen, contentColor = Color.Black),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (savedBanner) "Сохранено для этого трека!" else "Запомнить FX для этого трека",
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun LyricsPanel(
    isLoading: Boolean,
    lyrics: com.vibespot.music.data.model.LyricsResult?,
    positionMs: Long,
    onSeek: (Long) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF17241D).copy(alpha = 0.92f))
            .padding(16.dp)
    ) {
        when {
            isLoading -> {
                CircularProgressIndicator(color = SpotifyGreenBright, modifier = Modifier.align(Alignment.Center))
            }

            lyrics == null -> {
                Text(
                    text = "Текст для этого трека не найден в LRCLIB",
                    color = SpotifyTextSecondary,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            lyrics.synced.isNotEmpty() -> {
                val activeIdx = remember(positionMs, lyrics.synced) {
                    lyrics.synced.indexOfLast { it.timeMs <= positionMs }.coerceAtLeast(0)
                }
                val listState = rememberLazyListState()
                LaunchedEffect(activeIdx) {
                    listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                }
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(vertical = 20.dp)
                ) {
                    items(lyrics.synced.size) { idx ->
                        val line = lyrics.synced[idx]
                        val isCurrent = idx == activeIdx
                        Text(
                            text = line.text,
                            color = if (isCurrent) Color.White else Color.White.copy(alpha = 0.42f),
                            fontSize = if (isCurrent) 21.sp else 17.sp,
                            fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSeek(line.timeMs) }
                        )
                    }
                }
            }

            !lyrics.plain.isNullOrBlank() -> {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = lyrics.plain,
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 16.sp,
                        lineHeight = 25.sp
                    )
                }
            }
        }
    }
}
