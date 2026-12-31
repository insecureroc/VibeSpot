package com.vibespot.music.data.api

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.vibespot.music.BuildConfig
import com.vibespot.music.data.model.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

object UpdateChecker {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Checks GitHub Releases first, then falls back to GitHub Tags so a new version tag
     * is always detected even if the release asset hasn't been uploaded yet.
     */
    suspend fun checkForUpdate(): UpdateInfo? = withContext(Dispatchers.IO) {
        val fromRelease = checkLatestRelease()
        if (fromRelease != null) return@withContext fromRelease
        checkLatestTag()
    }

    private fun checkLatestRelease(): UpdateInfo? {
        return try {
            val url = "https://api.github.com/repos/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases"
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "VibeSpot/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val arr = json.parseToJsonElement(body).jsonArray
                if (arr.isEmpty()) return null

                val newest = arr.firstOrNull()?.jsonObject ?: return null
                val tag = newest["tag_name"]?.jsonPrimitive?.content ?: return null
                val remoteVer = tag.removePrefix("v").removePrefix("V").trim()
                if (!isNewerVersion(remoteVer, BuildConfig.VERSION_NAME)) return null

                val changelog = newest["body"]?.jsonPrimitive?.content?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: "Новые функции, улучшения звука и стабильности."
                val htmlUrl = newest["html_url"]?.jsonPrimitive?.content
                    ?: "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases"
                val publishedAt = newest["published_at"]?.jsonPrimitive?.content ?: ""

                val assets = newest["assets"]?.jsonArray
                val apkUrl = assets?.firstOrNull { asset ->
                    val name = asset.jsonObject["name"]?.jsonPrimitive?.content ?: ""
                    name.endsWith(".apk", ignoreCase = true)
                }?.jsonObject?.get("browser_download_url")?.jsonPrimitive?.content ?: ""

                UpdateInfo(
                    tagName = tag,
                    versionName = remoteVer,
                    changelog = changelog,
                    apkUrl = apkUrl,
                    htmlUrl = htmlUrl,
                    publishedAt = publishedAt
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun checkLatestTag(): UpdateInfo? {
        return try {
            val url = "https://api.github.com/repos/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/tags"
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "VibeSpot/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val arr = json.parseToJsonElement(body).jsonArray
                val best = arr.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content }
                    .firstOrNull { tag ->
                        isNewerVersion(tag.removePrefix("v").removePrefix("V").trim(), BuildConfig.VERSION_NAME)
                    } ?: return null

                UpdateInfo(
                    tagName = best,
                    versionName = best.removePrefix("v").removePrefix("V").trim(),
                    changelog = "Вышла новая версия $best — нажми чтобы скачать обновление!",
                    apkUrl = "",
                    htmlUrl = "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases/tag/$best"
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Float) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        if (apkUrl.isBlank()) return@withContext null
        try {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(dir, "VibeSpot-update.apk")
            if (outFile.exists()) outFile.delete()

            val req = Request.Builder()
                .url(apkUrl)
                .header("User-Agent", "VibeSpot/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body ?: return@withContext null
                val total = body.contentLength()
                var downloaded = 0L
                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        var read: Int
                        while (input.read(buf).also { read = it } != -1) {
                            output.write(buf, 0, read)
                            downloaded += read
                            if (total > 0) {
                                onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            }
            onProgress(1f)
            outFile
        } catch (_: Exception) {
            null
        }
    }

    fun openReleasePage(context: Context, url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun installApk(context: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(settingsIntent)
            return
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun isNewerVersion(remote: String, local: String): Boolean {
        val rParts = remote.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val lParts = local.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val rv = rParts.getOrElse(i) { 0 }
            val lv = lParts.getOrElse(i) { 0 }
            if (rv != lv) return rv > lv
        }
        return false
    }
}
