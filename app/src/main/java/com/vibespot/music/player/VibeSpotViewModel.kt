package com.vibespot.music.player

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.vibespot.music.data.api.AudiusApi
import com.vibespot.music.data.api.LrcLibApi
import com.vibespot.music.data.api.UpdateChecker
import com.vibespot.music.data.local.LibraryStore
import com.vibespot.music.data.local.LocalMusicScanner
import com.vibespot.music.data.model.AudioFxSettings
import com.vibespot.music.data.model.LyricsResult
import com.vibespot.music.data.model.Track
import com.vibespot.music.data.model.UpdateInfo
import com.vibespot.music.data.model.UserPlaylist
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class VibeSpotViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val store = LibraryStore(appContext)

    private var controller: MediaController? = null
    private var progressJob: Job? = null
    private var searchJob: Job? = null
    private var lyricsJob: Job? = null

    // Library & Discovery
    private val _localTracks = MutableStateFlow<List<Track>>(emptyList())
    val localTracks: StateFlow<List<Track>> = _localTracks.asStateFlow()

    private val _trendingTracks = MutableStateFlow<List<Track>>(emptyList())
    val trendingTracks: StateFlow<List<Track>> = _trendingTracks.asStateFlow()

    private val _electronicTracks = MutableStateFlow<List<Track>>(emptyList())
    val electronicTracks: StateFlow<List<Track>> = _electronicTracks.asStateFlow()

    private val _hipHopTracks = MutableStateFlow<List<Track>>(emptyList())
    val hipHopTracks: StateFlow<List<Track>> = _hipHopTracks.asStateFlow()

    private val _isLoadingHome = MutableStateFlow(true)
    val isLoadingHome: StateFlow<Boolean> = _isLoadingHome.asStateFlow()

    // Search
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<Track>>(emptyList())
    val searchResults: StateFlow<List<Track>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    // Persisted Library
    val favoriteIds: StateFlow<Set<String>> = store.favoriteIds
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val playlists: StateFlow<List<UserPlaylist>> = store.playlists
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentTracks: StateFlow<List<Track>> = store.recentTracks
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val trackFxMap: StateFlow<Map<String, AudioFxSettings>> = store.trackFxMap
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val savedTracksCache: StateFlow<Map<String, Track>> = store.savedTracksCache
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    // Playback State
    private val _queue = MutableStateFlow<List<Track>>(emptyList())
    val queue: StateFlow<List<Track>> = _queue.asStateFlow()

    private val _currentTrack = MutableStateFlow<Track?>(null)
    val currentTrack: StateFlow<Track?> = _currentTrack.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    // Live DSP FX State
    private val _currentFx = MutableStateFlow(AudioFxSettings.ORIGINAL)
    val currentFx: StateFlow<AudioFxSettings> = _currentFx.asStateFlow()

    // Lyrics State
    private val _lyrics = MutableStateFlow<LyricsResult?>(null)
    val lyrics: StateFlow<LyricsResult?> = _lyrics.asStateFlow()

    private val _isLoadingLyrics = MutableStateFlow(false)
    val isLoadingLyrics: StateFlow<Boolean> = _isLoadingLyrics.asStateFlow()

    // In-App Updater State (Spotify-style banner!)
    private val _availableUpdate = MutableStateFlow<UpdateInfo?>(null)
    val availableUpdate: StateFlow<UpdateInfo?> = _availableUpdate.asStateFlow()

    private val _updateDismissed = MutableStateFlow(false)
    val updateDismissed: StateFlow<Boolean> = _updateDismissed.asStateFlow()

    private val _isDownloadingUpdate = MutableStateFlow(false)
    val isDownloadingUpdate: StateFlow<Boolean> = _isDownloadingUpdate.asStateFlow()

    private val _downloadProgress = MutableStateFlow(0f)
    val downloadProgress: StateFlow<Float> = _downloadProgress.asStateFlow()

    private val _updateStatusMessage = MutableStateFlow<String?>(null)
    val updateStatusMessage: StateFlow<String?> = _updateStatusMessage.asStateFlow()

    private var downloadedApkFile: File? = null

    init {
        connectController()
        refreshHome()
        checkForUpdates(silent = true)
    }

    private fun connectController() {
        viewModelScope.launch {
            try {
                val token = SessionToken(
                    appContext,
                    ComponentName(appContext, PlaybackService::class.java)
                )
                val mc = MediaController.Builder(appContext, token).buildAsync().await()
                controller = mc
                mc.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _isPlaying.value = isPlaying
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        val id = mediaItem?.mediaId ?: return
                        val matched = _queue.value.firstOrNull { it.id == id }
                        if (matched != null) {
                            onTrackBecameActive(matched)
                        }
                    }

                    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                        _shuffleEnabled.value = shuffleModeEnabled
                    }

                    override fun onRepeatModeChanged(repeatMode: Int) {
                        _repeatMode.value = repeatMode
                    }
                })
                startProgressLoop()
            } catch (_: Exception) {
            }
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive) {
                val mc = controller
                if (mc != null) {
                    _positionMs.value = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration
                    if (dur > 0) {
                        _durationMs.value = dur
                    }
                }
                delay(350)
            }
        }
    }

    fun scanLocalMusic() {
        viewModelScope.launch {
            _localTracks.value = LocalMusicScanner.scanDeviceAudio(appContext)
        }
    }

    fun refreshHome() {
        viewModelScope.launch {
            _isLoadingHome.value = true
            val localJob = launch {
                _localTracks.value = LocalMusicScanner.scanDeviceAudio(appContext)
            }
            val trendJob = launch {
                _trendingTracks.value = AudiusApi.getTrending(limit = 20)
            }
            val elecJob = launch {
                _electronicTracks.value = AudiusApi.getTrending(genre = "Electronic", limit = 15)
            }
            val hipJob = launch {
                _hipHopTracks.value = AudiusApi.getTrending(genre = "Hip-Hop/Rap", limit = 15)
            }
            localJob.join()
            trendJob.join()
            elecJob.join()
            hipJob.join()
            _isLoadingHome.value = false
        }
    }

    fun onSearchQueryChange(q: String) {
        _searchQuery.value = q
        searchJob?.cancel()
        if (q.isBlank()) {
            _searchResults.value = emptyList()
            _isSearching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(300)
            _isSearching.value = true
            val localMatches = _localTracks.value.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true)
            }
            val onlineMatches = AudiusApi.searchTracks(q, limit = 25)
            _searchResults.value = localMatches + onlineMatches
            _isSearching.value = false
        }
    }

    fun searchByGenre(genre: String) {
        _searchQuery.value = genre
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _isSearching.value = true
            val tracks = AudiusApi.getTrending(genre = genre, limit = 25)
            _searchResults.value = if (tracks.isNotEmpty()) tracks else AudiusApi.searchTracks(genre, limit = 25)
            _isSearching.value = false
        }
    }

    fun playTrack(track: Track, list: List<Track> = listOf(track)) {
        val mc = controller ?: return
        val normalizedQueue = if (list.any { it.id == track.id }) list else listOf(track) + list
        val startIndex = normalizedQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        _queue.value = normalizedQueue

        val mediaItems = normalizedQueue.map { t ->
            val meta = MediaMetadata.Builder()
                .setTitle(t.title)
                .setArtist(t.artist)
                .setAlbumTitle(t.album)
                .apply {
                    t.artworkUrl?.let { setArtworkUri(Uri.parse(it)) }
                }
                .build()
            MediaItem.Builder()
                .setMediaId(t.id)
                .setUri(Uri.parse(t.streamUrl))
                .setMediaMetadata(meta)
                .build()
        }

        mc.setMediaItems(mediaItems, startIndex, 0L)
        mc.prepare()
        mc.play()
        onTrackBecameActive(track)
    }

    private fun onTrackBecameActive(track: Track) {
        _currentTrack.value = track
        if (track.durationMs > 0) {
            _durationMs.value = track.durationMs
        }
        viewModelScope.launch {
            store.recordRecent(track)
        }
        // Apply per-track saved FX (or reset to Original if none saved)
        val savedFx = trackFxMap.value[track.id] ?: AudioFxSettings.ORIGINAL
        _currentFx.value = savedFx
        PlaybackService.applyFx(savedFx)

        // Fetch synced lyrics from LRCLIB
        lyricsJob?.cancel()
        _lyrics.value = null
        _isLoadingLyrics.value = true
        lyricsJob = viewModelScope.launch {
            _lyrics.value = LrcLibApi.fetchLyrics(track.title, track.artist)
            _isLoadingLyrics.value = false
        }
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) mc.pause() else mc.play()
    }

    fun skipNext() {
        controller?.seekToNextMediaItem()
    }

    fun skipPrevious() {
        val mc = controller ?: return
        if (mc.currentPosition > 4000L) {
            mc.seekTo(0L)
        } else {
            mc.seekToPreviousMediaItem()
        }
    }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms.coerceAtLeast(0L))
        _positionMs.value = ms
    }

    fun toggleShuffle() {
        val mc = controller ?: return
        mc.shuffleModeEnabled = !mc.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val mc = controller ?: return
        mc.repeatMode = when (mc.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun updateFx(newFx: AudioFxSettings) {
        _currentFx.value = newFx
        PlaybackService.applyFx(newFx)
    }

    fun saveFxForCurrentTrack() {
        val track = _currentTrack.value ?: return
        val fx = _currentFx.value
        viewModelScope.launch {
            store.saveTrackFx(track.id, fx)
        }
    }

    fun toggleFavorite(track: Track) {
        viewModelScope.launch {
            store.toggleFavorite(track)
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            store.createPlaylist(name)
        }
    }

    fun deletePlaylist(id: String) {
        viewModelScope.launch {
            store.deletePlaylist(id)
        }
    }

    fun addTrackToPlaylist(playlistId: String, track: Track) {
        viewModelScope.launch {
            store.addTrackToPlaylist(playlistId, track)
        }
    }

    fun resolveTrackById(id: String): Track? {
        return _localTracks.value.firstOrNull { it.id == id }
            ?: savedTracksCache.value[id]
            ?: _trendingTracks.value.firstOrNull { it.id == id }
            ?: _electronicTracks.value.firstOrNull { it.id == id }
            ?: _hipHopTracks.value.firstOrNull { it.id == id }
            ?: recentTracks.value.firstOrNull { it.id == id }
    }

    // ---- In-App Updater ----
    fun checkForUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _updateStatusMessage.value = "Проверяю обновления..."
            val update = UpdateChecker.checkForUpdate()
            _availableUpdate.value = update
            if (update != null) {
                _updateDismissed.value = false
                if (!silent) _updateStatusMessage.value = "Доступна версия ${update.tagName}!"
            } else if (!silent) {
                _updateStatusMessage.value = "У тебя последняя версия!"
            }
        }
    }

    fun dismissUpdateBanner() {
        _updateDismissed.value = true
    }

    fun startUpdateDownloadAndInstall() {
        val info = _availableUpdate.value ?: return
        val existing = downloadedApkFile
        if (existing != null && existing.exists() && !_isDownloadingUpdate.value) {
            UpdateChecker.installApk(appContext, existing)
            return
        }
        if (_isDownloadingUpdate.value) return
        viewModelScope.launch {
            _isDownloadingUpdate.value = true
            _downloadProgress.value = 0f
            val file = UpdateChecker.downloadApk(appContext, info.apkUrl) { p ->
                _downloadProgress.value = p
            }
            _isDownloadingUpdate.value = false
            if (file != null) {
                downloadedApkFile = file
                UpdateChecker.installApk(appContext, file)
            } else {
                _updateStatusMessage.value = "Не удалось скачать APK. Проверь интернет."
            }
        }
    }

    override fun onCleared() {
        progressJob?.cancel()
        controller?.release()
        controller = null
        super.onCleared()
    }
}
