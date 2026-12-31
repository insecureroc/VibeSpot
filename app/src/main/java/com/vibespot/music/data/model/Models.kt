package com.vibespot.music.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class TrackSource {
    LOCAL,
    AUDIUS
}

@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val streamUrl: String,
    val source: TrackSource,
    val genre: String = "",
    val playCount: Long = 0L
)

@Serializable
data class UserPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class AudioFxSettings(
    val speed: Float = 1.0f,           // 0.65f .. 1.40f
    val linkPitch: Boolean = true,     // TikTok mode: pitch follows speed!
    val bassBoost: Int = 0,            // 0 .. 1000 (milli-strength)
    val loudnessMb: Int = 0,           // 0 .. 1500 (mB = +15 dB max)
    val reverbPreset: Int = 0,         // 0=None, 1=SmallRoom, 2=MediumRoom, 3=LargeHall, 4=Plate
    val eqBandsDb: List<Int> = listOf(0, 0, 0, 0, 0), // 5-band EQ (-12..+12 dB)
    val presetName: String = "Original"
) {
    val isModified: Boolean
        get() = speed != 1.0f || bassBoost > 0 || loudnessMb > 0 || reverbPreset > 0 || eqBandsDb.any { it != 0 }

    companion object {
        val ORIGINAL = AudioFxSettings(1.0f, true, 0, 0, 0, listOf(0, 0, 0, 0, 0), "Original")
        val SLOWED_REVERB = AudioFxSettings(0.84f, true, 400, 350, 3, listOf(4, 2, 0, -1, 1), "Slowed + Reverb")
        val ULTRA_SLOWED = AudioFxSettings(0.74f, true, 650, 450, 3, listOf(6, 3, -1, -2, 0), "Ultra Slowed")
        val SPED_UP_BASS = AudioFxSettings(1.16f, true, 750, 500, 0, listOf(5, 3, 0, 1, 2), "Sped Up + Bass")
        val ULTRA_BASS = AudioFxSettings(1.0f, true, 1000, 800, 1, listOf(9, 5, 0, 0, 1), "Ultra Bass")
        val MIDDLE_BLEND = AudioFxSettings(1.02f, true, 550, 400, 1, listOf(4, 2, 0, 1, 1), "Middle Blend")

        val PRESETS = listOf(ORIGINAL, SLOWED_REVERB, ULTRA_SLOWED, SPED_UP_BASS, ULTRA_BASS, MIDDLE_BLEND)
    }
}

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class LyricsResult(
    val synced: List<LyricLine> = emptyList(),
    val plain: String? = null
)

data class UpdateInfo(
    val tagName: String,
    val versionName: String,
    val changelog: String,
    val apkUrl: String,
    val htmlUrl: String,
    val publishedAt: String = ""
)

enum class MovieSource {
    ARCHIVE_ORG,
    LOCAL_VIDEO
}

data class MovieItem(
    val id: String,
    val title: String,
    val year: String = "",
    val description: String = "",
    val posterUrl: String? = null,
    val streamUrl: String = "",
    val source: MovieSource,
    val category: String = ""
)
