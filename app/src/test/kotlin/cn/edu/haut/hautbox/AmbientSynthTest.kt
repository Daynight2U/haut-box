package cn.edu.haut.hautbox

import cn.edu.haut.hautbox.data.campus.AmbientNoisePreset
import cn.edu.haut.hautbox.data.campus.AmbientSynth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class AmbientSynthTest {

    private val sr = 32_000

    private fun render(preset: AmbientNoisePreset, seconds: Int, seed: Long = 7L): ShortArray {
        val synth = AmbientSynth(preset, sr, seed)
        val total = sr * seconds
        val out = ShortArray(total * 2)
        val chunk = ShortArray(1024 * 2)
        var done = 0
        while (done < total) {
            val n = minOf(1024, total - done)
            synth.render(chunk, n)
            System.arraycopy(chunk, 0, out, done * 2, n * 2)
            done += n
        }
        return out
    }

    private fun rms(pcm: ShortArray, from: Int = 0): Double {
        var acc = 0.0
        var n = 0
        for (i in from until pcm.size) {
            val v = pcm[i] / 32768.0
            acc += v * v
            n++
        }
        return sqrt(acc / n)
    }

    private fun peak(pcm: ShortArray): Int = pcm.maxOf { abs(it.toInt()) }

    private fun zeroCrossRate(pcm: ShortArray): Double {
        var z = 0
        var n = 0
        var prev = pcm[0].toInt()
        var i = 2
        while (i < pcm.size) {
            val cur = pcm[i].toInt()
            if ((prev < 0) != (cur < 0)) z++
            prev = cur
            n++
            i += 2
        }
        return z.toDouble() / n
    }

    @Test
    fun `all presets render audible bounded stereo audio`() {
        for (p in AmbientNoisePreset.entries) {
            if (p == AmbientNoisePreset.OFF) continue
            val pcm = render(p, 40) // 覆盖雷声、翻书、笔尖、鸟鸣等随机事件
            val level = rms(pcm, from = sr * 2) // 跳过淡入
            println("AMBIENT ${p.name} rms=${"%.4f".format(level)} peak=${peak(pcm)} peakAtSec=${"%.3f".format(pcm.indices.maxByOrNull { abs(pcm[it].toInt()) }!! / 2.0 / sr)}")
            assertTrue("${p.name} too quiet: $level", level > 0.02)
            assertTrue("${p.name} too loud: $level", level < 0.12)
            assertTrue("${p.name} near clipping: ${peak(pcm)}", peak(pcm) < 24000)
            var diff = 0
            var i = sr * 2
            while (i < pcm.size - 1 && diff < 100) {
                if (pcm[i] != pcm[i + 1]) diff++
                i += 2
            }
            assertTrue("${p.name} should be real stereo", diff >= 100)
        }
    }

    @Test
    fun `off preset is silent and rendering is deterministic per seed`() {
        val off = render(AmbientNoisePreset.OFF, 1)
        assertEquals(0, peak(off))

        val a = render(AmbientNoisePreset.PIANO, 3, seed = 42L)
        val b = render(AmbientNoisePreset.PIANO, 3, seed = 42L)
        val c = render(AmbientNoisePreset.PIANO, 3, seed = 43L)
        assertTrue(a.contentEquals(b))
        assertFalse(a.contentEquals(c))
    }

    @Test
    fun `piano preset is tonal and far from plain white noise`() {
        val piano = render(AmbientNoisePreset.PIANO, 16)
        val zcr = zeroCrossRate(piano)
        println("AMBIENT PIANO zcr=${"%.3f".format(zcr)}")
        // 白噪音过零率约 0.5；有和弦与单音的低频内容应明显更低
        assertTrue("piano zcr too noisy: $zcr", zcr < 0.30)
    }

    @Test
    fun `presets sound different from each other`() {
        val rain = render(AmbientNoisePreset.RAIN, 4)
        val library = render(AmbientNoisePreset.LIBRARY, 4)
        val forest = render(AmbientNoisePreset.FOREST, 4)
        assertFalse(rain.contentEquals(library))
        assertFalse(library.contentEquals(forest))
        assertTrue(abs(zeroCrossRate(rain) - zeroCrossRate(library)) > 0.005)
    }
}
