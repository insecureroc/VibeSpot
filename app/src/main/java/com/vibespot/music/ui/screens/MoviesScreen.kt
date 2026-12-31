package com.vibespot.music.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.vibespot.music.data.api.ArchiveMoviesApi
import com.vibespot.music.data.model.MovieItem
import com.vibespot.music.data.model.MovieSource
import com.vibespot.music.player.VibeSpotViewModel
import com.vibespot.music.ui.theme.SpotifyBlack
import com.vibespot.music.ui.theme.SpotifyCard
import com.vibespot.music.ui.theme.SpotifyCardElevated
import com.vibespot.music.ui.theme.SpotifyGreen
import com.vibespot.music.ui.theme.SpotifyTextPrimary
import com.vibespot.music.ui.theme.SpotifyTextSecondary
import kotlinx.coroutines.launch

@Composable
fun MoviesScreen(vm: VibeSpotViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val movies by vm.movies.collectAsState()
    val localVideos by vm.localVideos.collectAsState()
    val isLoading by vm.isLoadingMovies.collectAsState()
    val activeCategory by vm.movieCategory.collectAsState()

    var mode by remember { mutableStateOf("CATALOG") } // CATALOG or LAMPA_WEB
    var searchText by remember { mutableStateOf("") }
    var playingTitle by remember { mutableStateOf<String?>(null) }
    var playingStreamUrl by remember { mutableStateOf<String?>(null) }
    var isResolvingStream by remember { mutableStateOf(false) }

    // Lampa open-source web host URL (user can enter their own URL / add own plugins in Lampa settings)
    val prefs = remember { context.getSharedPreferences("vibespot_movies", Context.MODE_PRIVATE) }
    var lampaUrl by remember { mutableStateOf(prefs.getString("lampa_url", "https://lampa.mx") ?: "https://lampa.mx") }
    var lampaUrlInput by remember { mutableStateOf(lampaUrl) }

    // Fullscreen ExoPlayer video overlay
    if (playingStreamUrl != null) {
        VideoPlayerOverlay(
            title = playingTitle ?: "Видео",
            streamUrl = playingStreamUrl!!,
            onClose = {
                playingStreamUrl = null
                playingTitle = null
            }
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Кино",
                color = SpotifyTextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mode == "CATALOG",
                    onClick = { mode = "CATALOG" },
                    label = { Text("Каталог", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SpotifyGreen,
                        selectedLabelColor = Color.Black,
                        containerColor = SpotifyCard,
                        labelColor = SpotifyTextPrimary
                    ),
                    border = null
                )
                FilterChip(
                    selected = mode == "LAMPA_WEB",
                    onClick = {
                        vm.pauseMusicIfPlaying()
                        mode = "LAMPA_WEB"
                    },
                    label = { Text("Lampa Web", fontSize = 12.sp) },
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

        if (mode == "LAMPA_WEB") {
            LampaWebHostSection(
                urlInput = lampaUrlInput,
                activeUrl = lampaUrl,
                onUrlInputChange = { lampaUrlInput = it },
                onApplyUrl = {
                    val clean = lampaUrlInput.trim().let {
                        if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
                    }
                    lampaUrl = clean
                    lampaUrlInput = clean
                    prefs.edit().putString("lampa_url", clean).apply()
                },
                onLaunchLampaApp = {
                    launchInstalledLampa(context) {
                        vm.showToast("Приложение Lampa не найдено — используй Lampa Web ниже")
                    }
                }
            )
            return
        }

        // Open Catalog Mode (Archive.org + Local Videos)
        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            placeholder = { Text("Поиск в Internet Archive...", color = SpotifyTextSecondary) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SpotifyTextPrimary) },
            trailingIcon = {
                Row {
                    if (searchText.isNotEmpty()) {
                        IconButton(onClick = {
                            searchText = ""
                            vm.loadMovies(activeCategory, "")
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear", tint = SpotifyTextSecondary)
                        }
                    }
                    IconButton(onClick = { vm.loadMovies(activeCategory, searchText) }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Search", tint = SpotifyGreen)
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

        Spacer(Modifier.height(10.dp))

        val categories = listOf("Popular", "Sci-Fi", "Horror", "Comedy", "Animation", "На устройстве")
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { cat ->
                FilterChip(
                    selected = activeCategory == cat,
                    onClick = { vm.loadMovies(cat, searchText) },
                    label = { Text(cat, fontSize = 12.sp) },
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

        Spacer(Modifier.height(8.dp))

        val shownList = if (activeCategory == "На устройстве") localVideos else movies

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                isLoading || isResolvingStream -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = SpotifyGreen)
                        if (isResolvingStream) {
                            Spacer(Modifier.height(8.dp))
                            Text("Подключаю поток...", color = SpotifyTextSecondary, fontSize = 13.sp)
                        }
                    }
                }

                shownList.isEmpty() -> {
                    Text(
                        text = if (activeCategory == "На устройстве") "Локальных видео не найдено" else "Фильмы не найдены",
                        color = SpotifyTextSecondary,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(shownList, key = { it.id }) { movie ->
                            MovieCard(
                                movie = movie,
                                onClick = {
                                    vm.pauseMusicIfPlaying()
                                    if (movie.source == MovieSource.LOCAL_VIDEO) {
                                        playingTitle = movie.title
                                        playingStreamUrl = movie.streamUrl
                                    } else {
                                        scope.launch {
                                            isResolvingStream = true
                                            val mp4 = ArchiveMoviesApi.resolveMp4Url(movie.id)
                                            isResolvingStream = false
                                            if (mp4 != null) {
                                                playingTitle = movie.title
                                                playingStreamUrl = mp4
                                            } else {
                                                vm.showToast("У этого фильма нет MP4-потока в архиве")
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MovieCard(movie: MovieItem, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SpotifyCard)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.75f)
                .background(SpotifyCardElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Movie, contentDescription = null, tint = SpotifyGreen.copy(alpha = 0.5f), modifier = Modifier.size(40.dp))
            if (!movie.posterUrl.isNullOrBlank()) {
                AsyncImage(
                    model = movie.posterUrl,
                    contentDescription = movie.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = movie.title,
                color = SpotifyTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (movie.year.isNotBlank()) {
                Text(
                    text = movie.year,
                    color = SpotifyTextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LampaWebHostSection(
    urlInput: String,
    activeUrl: String,
    onUrlInputChange: (String) -> Unit,
    onApplyUrl: () -> Unit,
    onLaunchLampaApp: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(bottom = 86.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = urlInput,
                onValueChange = onUrlInputChange,
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Language, contentDescription = null, tint = SpotifyGreen, modifier = Modifier.size(18.dp)) },
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SpotifyCard,
                    unfocusedContainerColor = SpotifyCard,
                    focusedBorderColor = SpotifyGreen,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = SpotifyTextPrimary,
                    unfocusedTextColor = SpotifyTextPrimary
                ),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = onApplyUrl,
                colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen, contentColor = Color.Black),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
            ) {
                Text("Go", fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onLaunchLampaApp) {
                Icon(Icons.Default.OpenInNew, contentDescription = "Open Lampa App", tint = SpotifyTextPrimary)
            }
        }

        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    webViewClient = WebViewClient()
                    webChromeClient = WebChromeClient()
                    loadUrl(activeUrl)
                }
            },
            update = { webView ->
                if (webView.url != activeUrl) {
                    webView.loadUrl(activeUrl)
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
    }
}

@Composable
private fun VideoPlayerOverlay(
    title: String,
    streamUrl: String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val exoPlayer = remember(streamUrl) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(streamUrl)))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SpotifyBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
    }
}

private fun launchInstalledLampa(context: Context, onNotFound: () -> Unit) {
    val candidates = listOf("top.rootu.lampa", "io.lampa.app", "tv.lampa.app")
    for (pkg in candidates) {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        }
    }
    onNotFound()
}
