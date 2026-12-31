package com.vibespot.music.data.api

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import com.vibespot.music.data.model.MovieItem
import com.vibespot.music.data.model.MovieSource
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

object ArchiveMoviesApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchOpenMovies(category: String = "Popular", query: String = ""): List<MovieItem> =
        withContext(Dispatchers.IO) {
            try {
                val baseFilter = when {
                    query.isNotBlank() -> "(collection:(feature_films) OR collection:(sci_fi_horror)) AND mediatype:(movies) AND title:(${query.trim()})"
                    category == "Sci-Fi" -> "collection:(sci_fi_horror) AND mediatype:(movies) AND subject:(sci-fi)"
                    category == "Horror" -> "collection:(sci_fi_horror) AND mediatype:(movies) AND subject:(horror)"
                    category == "Comedy" -> "collection:(comedy_films) AND mediatype:(movies)"
                    category == "Animation" -> "collection:(classic_cartoons) AND mediatype:(movies)"
                    else -> "collection:(feature_films) AND mediatype:(movies)"
                }
                val encodedQ = URLEncoder.encode(baseFilter, "UTF-8")
                val url = "https://archive.org/advancedsearch.php?q=$encodedQ" +
                    "&fl[]=identifier&fl[]=title&fl[]=year&fl[]=description" +
                    "&sort[]=downloads+desc&rows=24&page=1&output=json"

                val req = Request.Builder().url(url).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext emptyList()
                    val body = resp.body?.string() ?: return@withContext emptyList()
                    val docs = json.parseToJsonElement(body).jsonObject["response"]
                        ?.jsonObject?.get("docs")?.jsonArray ?: return@withContext emptyList()

                    docs.mapNotNull { el ->
                        val obj = el.jsonObject
                        val id = obj["identifier"]?.jsonPrimitive?.content ?: return@mapNotNull null
                        val title = obj["title"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                            ?: return@mapNotNull null
                        val year = obj["year"]?.jsonPrimitive?.content ?: ""
                        val desc = runCatching {
                            val d = obj["description"]
                            if (d is kotlinx.serialization.json.JsonArray) {
                                d.firstOrNull()?.jsonPrimitive?.content ?: ""
                            } else {
                                d?.jsonPrimitive?.content ?: ""
                            }
                        }.getOrDefault("")

                        MovieItem(
                            id = "archive_$id",
                            title = title,
                            year = year,
                            description = desc.replace(Regex("<.*?>"), "").trim(),
                            posterUrl = "https://archive.org/services/img/$id",
                            streamUrl = "",
                            source = MovieSource.ARCHIVE_ORG,
                            category = category
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

    suspend fun resolveMp4Url(identifier: String): String? = withContext(Dispatchers.IO) {
        try {
            val cleanId = identifier.removePrefix("archive_")
            val req = Request.Builder().url("https://archive.org/metadata/$cleanId").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                val files = json.parseToJsonElement(body).jsonObject["files"]?.jsonArray
                    ?: return@withContext null

                val mp4 = files.firstOrNull { f ->
                    val name = f.jsonObject["name"]?.jsonPrimitive?.content ?: ""
                    name.endsWith(".mp4", ignoreCase = true) && !name.contains("512kb", ignoreCase = true)
                } ?: files.firstOrNull { f ->
                    val name = f.jsonObject["name"]?.jsonPrimitive?.content ?: ""
                    name.endsWith(".mp4", ignoreCase = true)
                } ?: return@withContext null

                val fileName = mp4.jsonObject["name"]?.jsonPrimitive?.content ?: return@withContext null
                "https://archive.org/download/$cleanId/${URLEncoder.encode(fileName, "UTF-8").replace("+", "%20")}"
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun scanLocalVideos(context: Context): List<MovieItem> = withContext(Dispatchers.IO) {
        val list = mutableListOf<MovieItem>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION
        )
        try {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                "${MediaStore.Video.Media.DURATION} >= 15000",
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val title = c.getString(titleCol) ?: "Video"
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id).toString()
                    list.add(
                        MovieItem(
                            id = "local_vid_$id",
                            title = title,
                            year = "Device",
                            description = "Локальное видео на устройстве",
                            posterUrl = uri,
                            streamUrl = uri,
                            source = MovieSource.LOCAL_VIDEO,
                            category = "На устройстве"
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        list
    }
}
