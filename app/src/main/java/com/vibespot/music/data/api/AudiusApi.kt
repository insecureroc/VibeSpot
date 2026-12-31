package com.vibespot.music.data.api

import com.vibespot.music.data.model.Track
import com.vibespot.music.data.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object AudiusApi {
    private const val APP_NAME = "VibeSpot"
    private const val BASE_URL = "https://discoveryprovider.audius.co"

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getTrending(genre: String? = null, limit: Int = 25): List<Track> =
        withContext(Dispatchers.IO) {
            val genrePart = if (!genre.isNullOrBlank()) {
                "&genre=${URLEncoder.encode(genre, "UTF-8")}"
            } else ""
            val url = "$BASE_URL/v1/tracks/trending?app_name=$APP_NAME&limit=$limit$genrePart"
            fetchTracks(url)
        }

    suspend fun searchTracks(query: String, limit: Int = 25): List<Track> =
        withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "$BASE_URL/v1/tracks/search?query=$encoded&app_name=$APP_NAME&limit=$limit"
            fetchTracks(url)
        }

    private fun fetchTracks(url: String): List<Track> {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string() ?: return emptyList()
                val root = json.parseToJsonElement(body).jsonObject
                val data = root["data"]?.jsonArray ?: return emptyList()
                data.mapNotNull { el ->
                    parseTrack(el.jsonObject)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseTrack(obj: JsonObject): Track? {
        val id = obj["id"]?.jsonPrimitive?.content ?: return null
        val title = obj["title"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return null
        val userObj = obj["user"]?.jsonObject
        val artist = userObj?.get("name")?.jsonPrimitive?.content
            ?: userObj?.get("handle")?.jsonPrimitive?.content
            ?: "Unknown Artist"
        val durationSec = obj["duration"]?.jsonPrimitive?.longOrNull ?: 0L
        val playCount = obj["play_count"]?.jsonPrimitive?.longOrNull ?: 0L
        val genre = obj["genre"]?.jsonPrimitive?.content ?: ""

        val artworkObj = obj["artwork"] as? JsonObject
        val artwork = artworkObj?.get("480x480")?.jsonPrimitive?.content
            ?: artworkObj?.get("150x150")?.jsonPrimitive?.content
            ?: artworkObj?.get("1000x1000")?.jsonPrimitive?.content

        return Track(
            id = "audius_$id",
            title = title,
            artist = artist,
            album = genre.ifBlank { "Audius" },
            durationMs = durationSec * 1000L,
            artworkUrl = artwork,
            streamUrl = "$BASE_URL/v1/tracks/$id/stream?app_name=$APP_NAME",
            source = TrackSource.AUDIUS,
            genre = genre,
            playCount = playCount
        )
    }
}
