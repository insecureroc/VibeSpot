package com.vibespot.music.data.api

import com.vibespot.music.data.model.Track
import com.vibespot.music.data.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Multi-source silent fallback music search across open/public catalogs:
 * 1. Audius (full-length 320k streams)
 * 2. Internet Archive Audio (open full-length MP3 streams)
 * 3. iTunes Search API (official previews & HD 600x600 artwork fallback when primary sources return too few hits)
 */
object MultiSourceMusicApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun searchWithSilentFallback(
        query: String,
        localTracks: List<Track>,
        enableAudius: Boolean = true,
        enableArchive: Boolean = true,
        enableItunesFallback: Boolean = true
    ): List<Track> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isBlank()) return@withContext emptyList()

        val combined = mutableListOf<Track>()

        // 1. Local device tracks
        val localHits = localTracks.filter {
            it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
        }
        combined.addAll(localHits)

        // 2. Primary open streaming: Audius
        if (enableAudius) {
            val audiusHits = AudiusApi.searchTracks(q, limit = 20)
            combined.addAll(audiusHits)
        }

        // 3. Silent fallback #1: Internet Archive Audio (when fewer than 8 hits)
        if (enableArchive && combined.size < 8) {
            val archiveHits = searchArchiveAudio(q, limit = 12)
            combined.addAll(archiveHits)
        }

        // 4. Silent fallback #2: iTunes Search API (when still fewer than 8 hits)
        if (enableItunesFallback && combined.size < 8) {
            val itunesHits = searchItunes(q, limit = 15)
            combined.addAll(itunesHits)
        }

        combined.distinctBy { "${it.title.lowercase()}_${it.artist.lowercase()}" }
    }

    private fun searchArchiveAudio(query: String, limit: Int): List<Track> {
        return try {
            val qEnc = URLEncoder.encode("mediatype:(audio) AND title:($query)", "UTF-8")
            val url = "https://archive.org/advancedsearch.php?q=$qEnc&fl[]=identifier&fl[]=title&fl[]=creator&sort[]=downloads+desc&rows=$limit&page=1&output=json"
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string() ?: return emptyList()
                val docs = json.parseToJsonElement(body).jsonObject["response"]
                    ?.jsonObject?.get("docs")?.jsonArray ?: return emptyList()

                docs.mapNotNull { el ->
                    val obj = el.jsonObject
                    val id = obj["identifier"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val title = obj["title"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null
                    val creator = runCatching {
                        obj["creator"]?.jsonPrimitive?.content
                    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Archive Audio"
                    // Resolve direct stream lazily or via archive mp3 endpoint
                    Track(
                        id = "archive_audio_$id",
                        title = title,
                        artist = creator,
                        album = "Archive.org",
                        durationMs = 180_000L,
                        artworkUrl = "https://archive.org/services/img/$id",
                        streamUrl = "https://archive.org/download/$id/${URLEncoder.encode(id, "UTF-8")}.mp3",
                        source = TrackSource.AUDIUS
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun searchItunes(query: String, limit: Int): List<Track> {
        return try {
            val qEnc = URLEncoder.encode(query, "UTF-8")
            val url = "https://itunes.apple.com/search?term=$qEnc&media=music&entity=song&limit=$limit"
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string() ?: return emptyList()
                val results = json.parseToJsonElement(body).jsonObject["results"]?.jsonArray
                    ?: return emptyList()

                results.mapNotNull { el ->
                    val obj = el.jsonObject
                    val id = obj["trackId"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
                    val title = obj["trackName"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val artist = obj["artistName"]?.jsonPrimitive?.content ?: "Unknown Artist"
                    val album = obj["collectionName"]?.jsonPrimitive?.content ?: ""
                    val preview = obj["previewUrl"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val art = obj["artworkUrl100"]?.jsonPrimitive?.content
                        ?.replace("100x100bb", "600x600bb")
                    val dur = obj["trackTimeMillis"]?.jsonPrimitive?.longOrNull ?: 30_000L

                    Track(
                        id = "itunes_$id",
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = dur,
                        artworkUrl = art,
                        streamUrl = preview,
                        source = TrackSource.AUDIUS
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
