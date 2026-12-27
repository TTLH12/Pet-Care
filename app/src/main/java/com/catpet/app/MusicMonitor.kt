package com.catpet.app

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * Nhan dien am thanh / nhac DANG PHAT tu MOI ung dung tren dien thoai
 * (Spotify, YouTube, Mochy, NCT Flow, NhacCuaTui, Zing MP3, trinh duyet, file nhac noi bo...)
 * ma KHONG can quyen micro, KHONG doc noi dung ca nhan.
 */
class MusicMonitor(context: Context) {
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var isMusicPlaying: Boolean = false
        private set

    private var callback: AudioManager.AudioPlaybackCallback? = null

    fun start() {
        checkNow()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && callback == null) {
            val cb = object : AudioManager.AudioPlaybackCallback() {
                override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
                    updateFromConfigs(configs)
                }
            }
            callback = cb
            try {
                audioManager.registerAudioPlaybackCallback(cb, mainHandler)
            } catch (_: Exception) {
            }
        }
    }

    fun checkNow(): Boolean {
        val active = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val configs = audioManager.activePlaybackConfigurations
                configs.any { isMediaUsage(it) } || audioManager.isMusicActive
            } else {
                audioManager.isMusicActive
            }
        } catch (_: Exception) {
            false
        }
        isMusicPlaying = active
        return active
    }

    private fun updateFromConfigs(configs: List<AudioPlaybackConfiguration>?) {
        val hasMedia = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            configs?.any { isMediaUsage(it) } == true
        } else false
        isMusicPlaying = hasMedia || try {
            audioManager.isMusicActive
        } catch (_: Exception) {
            false
        }
    }

    private fun isMediaUsage(cfg: AudioPlaybackConfiguration): Boolean {
        return try {
            val usage = cfg.audioAttributes?.usage ?: return false
            usage == AudioAttributes.USAGE_MEDIA || usage == AudioAttributes.USAGE_GAME
        } catch (_: Exception) {
            false
        }
    }

    fun stop() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            callback?.let {
                try {
                    audioManager.unregisterAudioPlaybackCallback(it)
                } catch (_: Exception) {
                }
            }
        }
        callback = null
    }
}
