package cn.edu.haut.hautbox.data.campus

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread

/**
 * 环境声场播放引擎：把 [AmbientSynth] 实时合成的立体声 PCM 流式送入 AudioTrack。
 * 零音频资源（0 KB），可随时切换预设与音量；离开页面时由调用方 [stop] 释放。
 */
class AmbientNoiseEngine {

    private val lock = Any()

    @Volatile
    private var generation = 0

    @Volatile
    private var running = false

    @Volatile
    private var target = AmbientNoisePreset.OFF

    @Volatile
    private var volume = 0.6f

    fun setVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
    }

    fun setPreset(preset: AmbientNoisePreset) {
        if (preset == AmbientNoisePreset.OFF) {
            stop()
            return
        }
        synchronized(lock) {
            target = preset
            if (running) return
            running = true
            val myGen = ++generation
            thread(name = "haut-ambient-synth", isDaemon = true) {
                runCatching { loopAudio(myGen) }
                synchronized(lock) {
                    if (generation == myGen) running = false
                }
            }
        }
    }

    fun stop() {
        synchronized(lock) {
            target = AmbientNoisePreset.OFF
            running = false
            generation++
        }
    }

    private fun loopAudio(myGen: Int) {
        val sampleRate = 32_000
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(8192)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build(),
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_POWER_SAVING)
            .build()

        val frames = 1024
        val pcm = ShortArray(frames * 2)
        var synth: AmbientSynth? = null
        try {
            track.play()
            while (generation == myGen) {
                val want = target
                if (want == AmbientNoisePreset.OFF) break
                if (synth == null || synth.preset != want) {
                    synth = AmbientSynth(want, sampleRate, System.nanoTime())
                }
                track.setVolume(volume)
                synth.render(pcm, frames)
                track.write(pcm, 0, pcm.size)
            }
        } finally {
            runCatching {
                track.pause()
                track.flush()
                track.release()
            }
        }
    }
}
