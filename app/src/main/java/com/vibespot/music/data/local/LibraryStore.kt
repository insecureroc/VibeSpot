package com.vibespot.music.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vibespot.music.data.model.AudioFxSettings
import com.vibespot.music.data.model.Track
import com.vibespot.music.data.model.UserPlaylist
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.vibeDataStore by preferencesDataStore(name = "vibespot_library_v1")

class LibraryStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private val KEY_FAVORITES = stringPreferencesKey("favorites_json")
    private val KEY_PLAYLISTS = stringPreferencesKey("playlists_json")
    private val KEY_RECENTS = stringPreferencesKey("recents_json")
    private val KEY_TRACK_FX = stringPreferencesKey("track_fx_map_json")
    private val KEY_SAVED_TRACKS = stringPreferencesKey("saved_tracks_cache_json")

    private val KEY_AUTOPLAY = booleanPreferencesKey("setting_autoplay")
    private val KEY_ENABLE_AUDIUS = booleanPreferencesKey("setting_src_audius")
    private val KEY_ENABLE_ARCHIVE = booleanPreferencesKey("setting_src_archive")
    private val KEY_ENABLE_ITUNES = booleanPreferencesKey("setting_src_itunes")
    private val KEY_LAMPA_URL = stringPreferencesKey("setting_lampa_url")

    val favoriteIds: Flow<Set<String>> = context.vibeDataStore.data.map { prefs ->
        val raw = prefs[KEY_FAVORITES] ?: return@map emptySet()
        runCatching { json.decodeFromString<Set<String>>(raw) }.getOrDefault(emptySet())
    }

    val playlists: Flow<List<UserPlaylist>> = context.vibeDataStore.data.map { prefs ->
        val raw = prefs[KEY_PLAYLISTS] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<UserPlaylist>>(raw) }.getOrDefault(emptyList())
    }

    val recentTracks: Flow<List<Track>> = context.vibeDataStore.data.map { prefs ->
        val raw = prefs[KEY_RECENTS] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<Track>>(raw) }.getOrDefault(emptyList())
    }

    val trackFxMap: Flow<Map<String, AudioFxSettings>> = context.vibeDataStore.data.map { prefs ->
        val raw = prefs[KEY_TRACK_FX] ?: return@map emptyMap()
        runCatching { json.decodeFromString<Map<String, AudioFxSettings>>(raw) }.getOrDefault(emptyMap())
    }

    val savedTracksCache: Flow<Map<String, Track>> = context.vibeDataStore.data.map { prefs ->
        val raw = prefs[KEY_SAVED_TRACKS] ?: return@map emptyMap()
        runCatching { json.decodeFromString<Map<String, Track>>(raw) }.getOrDefault(emptyMap())
    }

    val autoplayEnabled: Flow<Boolean> = context.vibeDataStore.data.map { it[KEY_AUTOPLAY] ?: true }
    val enableAudius: Flow<Boolean> = context.vibeDataStore.data.map { it[KEY_ENABLE_AUDIUS] ?: true }
    val enableArchive: Flow<Boolean> = context.vibeDataStore.data.map { it[KEY_ENABLE_ARCHIVE] ?: true }
    val enableItunes: Flow<Boolean> = context.vibeDataStore.data.map { it[KEY_ENABLE_ITUNES] ?: true }
    val lampaUrl: Flow<String> = context.vibeDataStore.data.map { it[KEY_LAMPA_URL] ?: "local" }

    suspend fun setAutoplay(enabled: Boolean) {
        context.vibeDataStore.edit { it[KEY_AUTOPLAY] = enabled }
    }

    suspend fun setSearchSources(audius: Boolean?, archive: Boolean?, itunes: Boolean?) {
        context.vibeDataStore.edit { prefs ->
            audius?.let { prefs[KEY_ENABLE_AUDIUS] = it }
            archive?.let { prefs[KEY_ENABLE_ARCHIVE] = it }
            itunes?.let { prefs[KEY_ENABLE_ITUNES] = it }
        }
    }

    suspend fun setLampaUrl(url: String) {
        val raw = url.trim()
        val clean = if (raw.isBlank() || raw.equals("local", ignoreCase = true)) {
            "local"
        } else if (raw.startsWith("http://") || raw.startsWith("https://")) {
            raw
        } else {
            "https://$raw"
        }
        context.vibeDataStore.edit { it[KEY_LAMPA_URL] = clean }
    }

    suspend fun clearRecents() {
        context.vibeDataStore.edit { it.remove(KEY_RECENTS) }
    }

    suspend fun clearAllFx() {
        context.vibeDataStore.edit { it.remove(KEY_TRACK_FX) }
    }

    suspend fun toggleFavorite(track: Track) {
        context.vibeDataStore.edit { prefs ->
            val current = prefs[KEY_FAVORITES]?.let {
                runCatching { json.decodeFromString<Set<String>>(it) }.getOrDefault(emptySet())
            } ?: emptySet()
            val updated = if (track.id in current) current - track.id else current + track.id
            prefs[KEY_FAVORITES] = json.encodeToString(updated)

            val cache = prefs[KEY_SAVED_TRACKS]?.let {
                runCatching { json.decodeFromString<MutableMap<String, Track>>(it) }.getOrDefault(mutableMapOf())
            } ?: mutableMapOf()
            cache[track.id] = track
            prefs[KEY_SAVED_TRACKS] = json.encodeToString(cache)
        }
    }

    suspend fun recordRecent(track: Track) {
        context.vibeDataStore.edit { prefs ->
            val current = prefs[KEY_RECENTS]?.let {
                runCatching { json.decodeFromString<List<Track>>(it) }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = (listOf(track) + current.filterNot { it.id == track.id }).take(25)
            prefs[KEY_RECENTS] = json.encodeToString(updated)
        }
    }

    suspend fun createPlaylist(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        context.vibeDataStore.edit { prefs ->
            val current = prefs[KEY_PLAYLISTS]?.let {
                runCatching { json.decodeFromString<List<UserPlaylist>>(it) }.getOrDefault(emptyList())
            } ?: emptyList()
            val pl = UserPlaylist(id = "pl_${System.currentTimeMillis()}", name = clean)
            prefs[KEY_PLAYLISTS] = json.encodeToString(listOf(pl) + current)
        }
    }

    suspend fun deletePlaylist(playlistId: String) {
        context.vibeDataStore.edit { prefs ->
            val current = prefs[KEY_PLAYLISTS]?.let {
                runCatching { json.decodeFromString<List<UserPlaylist>>(it) }.getOrDefault(emptyList())
            } ?: emptyList()
            prefs[KEY_PLAYLISTS] = json.encodeToString(current.filterNot { it.id == playlistId })
        }
    }

    suspend fun addTrackToPlaylist(playlistId: String, track: Track) {
        context.vibeDataStore.edit { prefs ->
            val current = prefs[KEY_PLAYLISTS]?.let {
                runCatching { json.decodeFromString<List<UserPlaylist>>(it) }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = current.map { pl ->
                if (pl.id == playlistId && track.id !in pl.trackIds) {
                    pl.copy(trackIds = pl.trackIds + track.id)
                } else pl
            }
            prefs[KEY_PLAYLISTS] = json.encodeToString(updated)

            val cache = prefs[KEY_SAVED_TRACKS]?.let {
                runCatching { json.decodeFromString<MutableMap<String, Track>>(it) }.getOrDefault(mutableMapOf())
            } ?: mutableMapOf()
            cache[track.id] = track
            prefs[KEY_SAVED_TRACKS] = json.encodeToString(cache)
        }
    }

    suspend fun saveTrackFx(trackId: String, fx: AudioFxSettings) {
        context.vibeDataStore.edit { prefs ->
            val current = prefs[KEY_TRACK_FX]?.let {
                runCatching { json.decodeFromString<MutableMap<String, AudioFxSettings>>(it) }
                    .getOrDefault(mutableMapOf())
            } ?: mutableMapOf()
            if (!fx.isModified) {
                current.remove(trackId)
            } else {
                current[trackId] = fx
            }
            prefs[KEY_TRACK_FX] = json.encodeToString(current)
        }
    }
}
