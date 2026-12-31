package com.vibespot.music.player

import android.app.PendingIntent
import android.content.Intent
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.vibespot.music.MainActivity
import com.vibespot.music.data.model.AudioFxSettings

class PlaybackService : MediaSessionService() {

    companion object {
        @Volatile
        var dspManager: DspEffectsManager? = null
            private set

        @Volatile
        var activePlayer: ExoPlayer? = null
            private set

        @Volatile
        private var currentFx: AudioFxSettings = AudioFxSettings.ORIGINAL

        fun applyFx(settings: AudioFxSettings) {
            currentFx = settings
            dspManager?.apply(settings)
            activePlayer?.let { p ->
                Handler(p.applicationLooper).post {
                    val spd = settings.speed.coerceIn(0.65f, 1.40f)
                    val pitch = if (settings.linkPitch) spd else 1.0f
                    p.playbackParameters = PlaybackParameters(spd, pitch)
                }
            }
        }
    }

    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exo = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        val dsp = DspEffectsManager()
        dspManager = dsp
        activePlayer = exo

        exo.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                dsp.attachToSession(audioSessionId)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val fx = currentFx
                    val spd = fx.speed.coerceIn(0.65f, 1.40f)
                    val pitch = if (fx.linkPitch) spd else 1.0f
                    exo.playbackParameters = PlaybackParameters(spd, pitch)
                    if (exo.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                        dsp.attachToSession(exo.audioSessionId)
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying && exo.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    dsp.attachToSession(exo.audioSessionId)
                }
            }
        })

        if (exo.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            dsp.attachToSession(exo.audioSessionId)
        }

        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, exo)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
        player = exo
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = mediaSession?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        dspManager?.release()
        dspManager = null
        activePlayer = null
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        player = null
        super.onDestroy()
    }
}
