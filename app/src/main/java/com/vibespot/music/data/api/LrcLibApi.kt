package com.vibespot.music.data.api

import com.vibespot.music.data.model.LyricLine
import com.vibespot.music.data.model.LyricsResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object LrcLibApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val lrcRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]\s*(.*)""")

    suspend fun fetchLyrics(title: String, artist: String): LyricsResult? =
        withContext(Dispatchers.IO) {
            try {
                // Clean common edit tags like "(Slowed + Bass Boosted)" or "[mp3uk.net]"
                val cleanTitle = title
                    .replace(Regex("""\[.*?]"""), "")
                    .replace(Regex("""\((?i).*?(slowed|sped up|bass|boosted|reverb|edit|lyrics|official|bazamp3|middle).*?\)"""), "")
                    .trim()
                val cleanArtist = artist
                    .replace(Regex("""\(.*?\)"""), "")
                    .replace("Unknown Artist", "")
                    .trim()
                val query = "$cleanTitle $cleanArtist".trim()
                if (query.isBlank()) return@withContext null

                val url = "https://lrclib.net/api/search?q=${URLEncoder.encode(query, "UTF-8")}"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "VibeSpot/1.0.0 (Android)")
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext null
                    val body = resp.body?.string() ?: return@withContext null
                    val arr = json.parseToJsonElement(body).jsonArray
                    if (arr.isEmpty()) return@withContext null

                    // Prefer first entry with syncedLyrics
                    val best = arr.firstOrNull {
                        val s = it.jsonObject["syncedLyrics"]?.jsonPrimitive?.content
                        !s.isNullOrBlank() && s != "null"
                    }?.jsonObject ?: arr.first().jsonObject

                    val syncedRaw = best["syncedLyrics"]?.jsonPrimitive?.content
                        ?.takeIf { it.isNotBlank() && it != "null" }
                    val plainRaw = best["plainLyrics"]?.jsonPrimitive?.content
                        ?.takeIf { it.isNotBlank() && it != "null" }

                    val parsed = syncedRaw?.let { parseLrc(it) } ?: emptyList()
                    if (parsed.isEmpty() && plainRaw.isNullOrBlank()) null
                    else LyricsResult(synced = parsed, plain = plainRaw)
                }
            } catch (_: Exception) {
                null
            }
        }

    private fun parseLrc(raw: String): List<LyricLine> {
        return raw.lines().mapNotNull { line ->
            val m = lrcRegex.matchEntire(line.trim()) ?: return@mapNotNull null
            val min = m.groupValues[1].toLongOrNull() ?: 0L
            val sec = m.groupValues[2].toLongOrNull() ?: 0L
            val fracStr = m.groupValues[3]
            val ms = when (fracStr.length) {
                1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                3 -> fracStr.toLongOrNull() ?: 0L
                else -> 0L
            }
            val text = m.groupValues[4].trim()
            if (text.isBlank()) null
            else LyricLine(timeMs = min * 60_000L + sec * 1000L + ms, text = text)
        }.sortedBy { it.timeMs }
    }
}
