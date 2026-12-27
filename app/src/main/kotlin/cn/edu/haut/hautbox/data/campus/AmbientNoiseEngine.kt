package cn.edu.haut.hautbox.data.campus

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.Random
import kotlin.concurrent.thread

enum class AmbientNoisePreset(val label: String) {
    OFF("静音"),
    RAIN("细雨声"),
    LIBRARY("图书馆白噪"),
}

/**
 * 零音频资源（0 KB）纯数学合成环境白噪音引擎。
 * 使用 Android 原生 AudioTrack 流式生成低通滤波布朗/粉红噪声，避免 APK 体积膨胀。
 */
class AmbientNoiseEngine {

    @Volatile
    private var running = false

    @Volatile
    private var currentPreset = AmbientNoisePreset.OFF

    private var worker: Thread? = null

    fun setPreset(preset: AmbientNoisePreset) {
        if (preset == AmbientNoisePreset.OFF) {
            stop()
            return
        }
        currentPreset = preset
        if (running) return
        running = true
        worker = thread(name = "haut-ambient-noise", isDaemon = true) {
            runCatching { loopAudio() }
            running = false
        }
    }

    fun stop() {
        currentPreset = AmbientNoisePreset.OFF
        running = false
        worker = null
    }

    private fun loopAudio() {
        val sampleRate = 22050
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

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
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        val pcm = ShortArray(2048)
        val rng = Random()
        var brown = 0.0
        var pink0 = 0.0
        var pink1 = 0.0
        var pink2 = 0.0

        try {
            track.play()
            while (running && currentPreset != AmbientNoisePreset.OFF) {
                val preset = currentPreset
                for (i in pcm.indices) {
                    val white = rng.nextDouble() * 2.0 - 1.0
                    val sample = when (preset) {
                        AmbientNoisePreset.RAIN -> {
                            // 柔和布朗低通滤波 + 轻微雨滴高频成分
                            brown = (brown + 0.035 * white) / 1.035
                            (brown * 2.8 + white * 0.06).coerceIn(-1.0, 1.0) * 0.24
                        }
                        AmbientNoisePreset.LIBRARY -> {
                            // 三阶粉红近似滤波，模拟安静自习室环境底噪
                            pink0 = 0.997 * pink0 + white * 0.029
                            pink1 = 0.985 * pink1 + white * 0.032
                            pink2 = 0.950 * pink2 + white * 0.048
                            (pink0 + pink1 + pink2 + white * 0.02).coerceIn(-1.0, 1.0) * 0.18
                        }
                        AmbientNoisePreset.OFF -> 0.0
                    }
                    pcm[i] = (sample * Short.MAX_VALUE).toInt().toShort()
                }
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
