package cn.edu.haut.hautbox.data.campus

import java.util.PriorityQueue
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

enum class AmbientNoisePreset(val label: String, val hint: String) {
    OFF("静音", "关闭环境音"),
    RAIN("雨夜窗边", "细雨 · 远雷 · 暖光钢琴"),
    LIBRARY("图书馆", "翻书 · 钟摆 · 笔尖 · 轻柔和弦"),
    FOREST("林间溪流", "溪水 · 鸟鸣 · 微风"),
    PIANO("夜读钢琴", "Lo-fi 和弦 · 清脆单音 · 黑胶雨声"),
}

private const val TWO_PI = 2.0 * PI

private class LowPass(fc: Float, sr: Float) {
    private val a = (1.0 - exp(-TWO_PI * fc / sr)).toFloat()
    private var y = 0f
    fun p(x: Float): Float {
        y += a * (x - y)
        return y
    }
}

private class Biquad {
    private var b0 = 0f
    private var b1 = 0f
    private var b2 = 0f
    private var a1 = 0f
    private var a2 = 0f
    private var z1 = 0f
    private var z2 = 0f

    /** RBJ 恒定 0 dB 峰值增益带通滤波器 */
    fun bandpass(freq: Float, q: Float, sr: Float) {
        val w0 = TWO_PI * freq / sr
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha
        b0 = (alpha / a0).toFloat()
        b1 = 0f
        b2 = (-alpha / a0).toFloat()
        a1 = (-2.0 * cos(w0) / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    fun process(x: Float): Float {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }

    fun reset() {
        z1 = 0f
        z2 = 0f
    }
}

private class DcBlock {
    private var x1 = 0f
    private var y1 = 0f
    fun p(x: Float): Float {
        val y = x - x1 + 0.995f * y1
        x1 = x
        y1 = y
        return y
    }
}

private class Comb(len: Int, private val fb: Float, private val damp: Float) {
    private val buf = FloatArray(len)
    private var idx = 0
    private var filt = 0f
    fun p(x: Float): Float {
        val o = buf[idx]
        filt = o * (1f - damp) + filt * damp
        buf[idx] = x + filt * fb
        if (++idx >= buf.size) idx = 0
        return o
    }
}

private class Allpass(len: Int) {
    private val buf = FloatArray(len)
    private var idx = 0
    fun p(x: Float): Float {
        val b = buf[idx]
        val o = -x + b
        buf[idx] = x + b * 0.5f
        if (++idx >= buf.size) idx = 0
        return o
    }
}

/** 轻量 Freeverb 风格立体声混响，给钢琴/鸟鸣/雨滴增加空间感。 */
private class StereoReverb(sampleRate: Int) {
    private val k = sampleRate / 44100.0
    private fun n(base: Int, spread: Int) = ((base + spread) * k).toInt().coerceAtLeast(8)

    private val combL = arrayOf(
        Comb(n(1116, 0), 0.86f, 0.28f), Comb(n(1188, 0), 0.86f, 0.28f),
        Comb(n(1277, 0), 0.86f, 0.28f), Comb(n(1356, 0), 0.86f, 0.28f),
    )
    private val combR = arrayOf(
        Comb(n(1116, 23), 0.86f, 0.28f), Comb(n(1188, 23), 0.86f, 0.28f),
        Comb(n(1277, 23), 0.86f, 0.28f), Comb(n(1356, 23), 0.86f, 0.28f),
    )
    private val apL = arrayOf(Allpass(n(556, 0)), Allpass(n(441, 0)))
    private val apR = arrayOf(Allpass(n(556, 23)), Allpass(n(441, 23)))

    fun process(x: Float, out: FloatArray) {
        val inp = x * 0.05f
        var a = 0f
        for (c in combL) a += c.p(inp)
        var b = 0f
        for (c in combR) b += c.p(inp)
        for (ap in apL) a = ap.p(a)
        for (ap in apR) b = ap.p(b)
        out[0] = a
        out[1] = b
    }
}

private class Chord(val pad: IntArray, val bass: Int)

/**
 * 纯数学实时合成的「有内容」环境声场（0 KB 音频资源）。
 *
 * 不再只是单调白噪音，而是由多层声源叠加：
 * - 雨夜窗边：细雨床 + 随机雨滴 + 窗沿大水滴 + 远处闷雷 + 暖光钢琴垫
 * - 图书馆：房间底噪 + 钟摆滴答 + 随机翻书 + 笔尖沙沙 + 极轻柔和弦
 * - 林间溪流：潺潺流水 + 气泡 + 多种鸟鸣（颤音/二连音/上行/布谷）+ 微风
 * - 夜读钢琴：Lo-fi 和弦铺底 + 五声音阶电钢琴单音 + 黑胶爆音 + 淡淡雨声
 *
 * 全部为纯 Kotlin DSP，不依赖 Android API，可在 JVM 单元测试中直接渲染并断言。
 * 输出为交错立体声 16-bit PCM。
 */
class AmbientSynth(
    val preset: AmbientNoisePreset,
    val sampleRate: Int = 32_000,
    seed: Long = 20_260_101L,
) {
    private val rng = Random(seed)
    private val sr = sampleRate.toDouble()
    private val srF = sampleRate.toFloat()
    private var tick = 0L

    private var l = 0f
    private var r = 0f
    private var send = 0f

    private val rv = FloatArray(2)
    private val reverb = StereoReverb(sampleRate)
    private val dcL = DcBlock()
    private val dcR = DcBlock()

    private class Event(val at: Long, val action: () -> Unit)
    private val events = PriorityQueue<Event>(32) { a, b -> a.at.compareTo(b.at) }

    // ---- 预设参数 ----
    private var master = 1f
    private var reverbReturn = 0.5f
    private var rainBed = 0f
    private var dropRate = 0f
    private var bigDropRate = 0f
    private var rumble = 0f
    private var thunderOn = false
    private var crackleRate = 0f
    private var hiss = 0f
    private var padLevel = 0f
    private var noteLevel = 0f
    private var bassLevel = 0f
    private var noteGapMin = 3f
    private var noteGapMax = 7f

    // ---- 噪声源 ----
    private val bedLpHiL = LowPass(5200f, srF)
    private val bedLpLoL = LowPass(420f, srF)
    private val bedLpHiR = LowPass(5200f, srF)
    private val bedLpLoR = LowPass(420f, srF)
    private val rumbleL = LowPass(160f, srF)
    private val rumbleR = LowPass(160f, srF)
    private val hushL = LowPass(900f, srF)
    private val hushR = LowPass(900f, srF)
    private val toneL = LowPass(240f, srF)
    private val toneR = LowPass(240f, srF)
    private val windLp = LowPass(320f, srF)
    private val hissL = LowPass(7000f, srF)
    private val hissR = LowPass(7000f, srF)
    private val brookBp1L = Biquad()
    private val brookBp2L = Biquad()
    private val brookBp1R = Biquad()
    private val brookBp2R = Biquad()
    private var brookF1 = 800f
    private var brookF2 = 1900f

    private var lfoA = 0.0
    private var lfoB = 0.0
    private var lfoWind = 0.0

    private fun rnd(a: Float, b: Float) = a + (b - a) * rng.nextFloat()
    private fun white() = rng.nextFloat() * 2f - 1f
    private fun lpGain(fc: Float) = sqrt(srF * 0.5f / (1.5708f * fc))
    private fun midiToHz(m: Int) = 440.0 * 2.0.pow((m - 69) / 12.0)

    private fun at(sec: Float, action: () -> Unit) {
        events.add(Event(tick + (sec * srF).toLong(), action))
    }

    // ---- 发声单元 ----
    private inner class Burst {
        var active = false
        private var env = 0f
        private var decay = 0.99f
        private var gain = 0f
        private var gl = 0.7f
        private var gr = 0.7f
        private var snd = 0f
        private var att = 1f
        private var attInc = 1f
        private val bp = Biquad()

        fun start(freq: Float, q: Float, level: Float, decaySec: Float, pan: Float, sendAmt: Float, attackSec: Float) {
            bp.bandpass(freq, q, srF)
            bp.reset() // 复用发声槽时必须清空滤波器残留状态，否则窄带滤波器会被旧状态激起巨大振铃爆音
            val bw = (freq / q).coerceAtLeast(20f)
            gain = level * sqrt(srF * 0.5f / bw)
            decay = exp(-1f / (decaySec * srF))
            env = 1f
            att = if (attackSec > 0f) 0f else 1f
            attInc = if (attackSec > 0f) 1f / (attackSec * srF) else 1f
            val a = (pan + 1f) * 0.7853982f
            gl = cos(a)
            gr = sin(a)
            snd = sendAmt
            active = true
        }

        fun mix(noise: Float) {
            if (!active) return
            if (att < 1f) att = min(1f, att + attInc)
            val s = bp.process(noise) * env * att * gain
            l += s * gl
            r += s * gr
            send += s * snd
            env *= decay
            if (env < 0.001f) active = false
        }
    }

    private inner class Chirp {
        var active = false
        private var phase = 0.0
        private var vib = 0.0
        private var f0 = 0f
        private var f1 = 0f
        private var len = 1
        private var pos = 0
        private var level = 0f
        private var gl = 0.7f
        private var gr = 0.7f
        private var snd = 0f
        private var vibDepth = 0f

        fun start(f0: Float, f1: Float, durSec: Float, level: Float, pan: Float, sendAmt: Float, vibDepth: Float) {
            this.f0 = f0
            this.f1 = f1
            this.level = level
            this.vibDepth = vibDepth
            len = (durSec * srF).toInt().coerceAtLeast(8)
            pos = 0
            val a = (pan + 1f) * 0.7853982f
            gl = cos(a)
            gr = sin(a)
            snd = sendAmt
            active = true
        }

        fun mix() {
            if (!active) return
            val x = pos.toFloat() / len
            val f = f0 + (f1 - f0) * x
            vib += TWO_PI * 26.0 / sr
            val inst = f * (1f + vibDepth * sin(vib).toFloat())
            phase += TWO_PI * inst / sr
            val env = sin(PI.toFloat() * x)
            val s = sin(phase).toFloat() * env * level
            l += s * gl
            r += s * gr
            send += s * snd
            if (++pos >= len) active = false
        }
    }

    private inner class Pluck {
        var active = false
        private var phase = 0.0
        private var w = 0.0
        private var env = 0f
        private var env2 = 0f
        private var dec = 0.9999f
        private var dec2 = 0.999f
        private var n = 0
        private var atkN = 1
        private var level = 0f
        private var gl = 0.7f
        private var gr = 0.7f
        private var snd = 0f

        fun start(midi: Int, vel: Float, pan: Float, sendAmt: Float, levelBase: Float) {
            w = TWO_PI * midiToHz(midi) / sr
            phase = 0.0
            val tau = (2.4 - (midi - 60) * 0.03).coerceIn(0.9, 2.6)
            dec = exp(-1.0 / (tau * sr)).toFloat()
            dec2 = exp(-1.0 / (0.35 * sr)).toFloat()
            env = 1f
            env2 = 1f
            n = 0
            atkN = (0.006 * sr).toInt().coerceAtLeast(1)
            level = levelBase * vel
            val a = (pan + 1f) * 0.7853982f
            gl = cos(a)
            gr = sin(a)
            snd = sendAmt
            active = true
        }

        fun mix() {
            if (!active) return
            phase += w
            val a = if (n < atkN) n.toFloat() / atkN else 1f
            val tone = sin(phase).toFloat() +
                0.38f * env2 * sin(2.0 * phase).toFloat() +
                0.14f * env2 * sin(3.0 * phase).toFloat()
            val s = tone * env * a * level
            l += s * gl
            r += s * gr
            send += s * snd
            env *= dec
            env2 *= dec2
            n++
            if (env < 0.0015f) active = false
        }
    }

    private inner class Pad {
        var active = false
        private var p1 = 0.0
        private var p2 = 0.0
        private var w1 = 0.0
        private var w2 = 0.0
        private var n = 0
        private var atkN = 1
        private var holdN = 0
        private var relN = 1
        private var level = 0f
        private var gl = 0.7f
        private var gr = 0.7f
        private var snd = 0f

        fun start(freq: Double, atkSec: Double, holdSec: Double, relSec: Double, level: Float, pan: Float, sendAmt: Float) {
            w1 = TWO_PI * freq * 0.9985 / sr
            w2 = TWO_PI * freq * 1.0015 / sr
            p1 = rng.nextDouble() * TWO_PI
            p2 = rng.nextDouble() * TWO_PI
            n = 0
            atkN = (atkSec * sr).toInt().coerceAtLeast(1)
            holdN = (holdSec * sr).toInt().coerceAtLeast(0)
            relN = (relSec * sr).toInt().coerceAtLeast(1)
            this.level = level
            val a = (pan + 1f) * 0.7853982f
            gl = cos(a)
            gr = sin(a)
            snd = sendAmt
            active = true
        }

        fun mix() {
            if (!active) return
            val e: Float = when {
                n < atkN -> {
                    val x = n.toFloat() / atkN
                    x * x * (3f - 2f * x)
                }
                n < atkN + holdN -> 1f
                n < atkN + holdN + relN -> {
                    val x = 1f - (n - atkN - holdN).toFloat() / relN
                    x * x * (3f - 2f * x)
                }
                else -> {
                    active = false
                    return
                }
            }
            p1 += w1
            p2 += w2
            val s = ((sin(p1) + sin(p2)).toFloat() * 0.5f + 0.10f * sin(2.0 * p1).toFloat()) * e * level
            l += s * gl
            r += s * gr
            send += s * snd
            n++
        }
    }

    private inner class Thunder {
        var active = false
        private var n = 0
        private var atkN = 1
        private var totalN = 1
        private var tauN = 1f
        private var level = 0f
        private var modPhase = 0.0
        private val lpL1 = LowPass(95f, srF)
        private val lpL2 = LowPass(95f, srF)
        private val lpR1 = LowPass(95f, srF)
        private val lpR2 = LowPass(95f, srF)

        fun start() {
            n = 0
            atkN = (rnd(0.9f, 1.6f) * srF).toInt()
            tauN = rnd(1.6f, 2.8f) * srF
            totalN = atkN + (tauN * 5f).toInt()
            level = rnd(0.55f, 0.9f)
            active = true
        }

        fun mix() {
            if (!active) return
            val e = if (n < atkN) {
                val x = n.toFloat() / atkN
                x * x
            } else {
                exp(-(n - atkN) / tauN)
            }
            modPhase += TWO_PI * 4.5 / sr
            val m = 0.72f + 0.28f * sin(modPhase).toFloat()
            val g = lpGain(95f) * 0.32f * level * e * m
            val sL = lpL2.p(lpL1.p(white())) * g
            val sR = lpR2.p(lpR1.p(white())) * g
            l += sL
            r += sR
            send += (sL + sR) * 0.35f
            if (++n >= totalN) active = false
        }
    }

    private val bursts = Array(28) { Burst() }
    private val chirps = Array(14) { Chirp() }
    private val plucks = Array(12) { Pluck() }
    private val pads = Array(14) { Pad() }
    private val thunder = Thunder()

    private fun burst(
        freq: Float, q: Float, level: Float, decaySec: Float, pan: Float,
        sendAmt: Float = 0.2f, attack: Float = 0f,
    ) {
        val b = bursts.firstOrNull { !it.active } ?: return
        b.start(freq, q, level, decaySec, pan, sendAmt, attack)
    }

    private fun chirp(f0: Float, f1: Float, dur: Float, level: Float, pan: Float, sendAmt: Float, vib: Float = 0.012f) {
        val c = chirps.firstOrNull { !it.active } ?: return
        c.start(f0, f1, dur, level, pan, sendAmt, vib)
    }

    private fun pluck(midi: Int, vel: Float, pan: Float, sendAmt: Float, level: Float) {
        val p = plucks.firstOrNull { !it.active } ?: return
        p.start(midi, vel, pan, sendAmt, level)
    }

    // ---- 音乐层：和弦铺底 + 五声音阶单音 ----
    private val chordSec = 8f
    private val chords = listOf(
        Chord(intArrayOf(57, 60, 64, 67, 71), 45), // Am9
        Chord(intArrayOf(53, 57, 60, 64, 67), 41), // Fmaj7
        Chord(intArrayOf(55, 60, 64, 67, 71), 48), // Cmaj7
        Chord(intArrayOf(55, 59, 62, 64, 69), 43), // G6/9
    )
    private val scale = intArrayOf(60, 62, 64, 67, 69, 72, 74, 76, 79, 81)
    private var noteIdx = 4

    private fun playChord(i: Int) {
        val c = chords[i % chords.size]
        if (padLevel > 0f) {
            val atk = 2.6
            val rel = 3.2
            val hold = chordSec - atk
            for (note in c.pad) {
                val pad = pads.firstOrNull { !it.active } ?: break
                pad.start(midiToHz(note), atk, hold.toDouble(), rel, padLevel, rnd(-0.6f, 0.6f), 0.35f)
            }
        }
        if (bassLevel > 0f) {
            pluck(c.bass, 0.9f, 0f, 0.1f, bassLevel)
            at(chordSec * 0.5f) { pluck(c.bass + 7, 0.6f, 0f, 0.1f, bassLevel * 0.8f) }
        }
        at(chordSec) { playChord(i + 1) }
    }

    private fun scheduleNote() {
        at(rnd(noteGapMin, noteGapMax)) {
            playMelodyNote()
            scheduleNote()
        }
    }

    private fun playMelodyNote() {
        val steps = intArrayOf(-2, -1, -1, 1, 1, 2)
        noteIdx = (noteIdx + steps[rng.nextInt(steps.size)]).coerceIn(0, scale.size - 1)
        pluck(scale[noteIdx], rnd(0.55f, 1f), rnd(-0.4f, 0.4f), 0.5f, noteLevel)
        if (rng.nextFloat() < 0.3f) {
            at(rnd(0.18f, 0.34f)) {
                noteIdx = (noteIdx + steps[rng.nextInt(steps.size)]).coerceIn(0, scale.size - 1)
                pluck(scale[noteIdx], rnd(0.4f, 0.8f), rnd(-0.4f, 0.4f), 0.5f, noteLevel)
            }
        }
    }

    // ---- 图书馆事件 ----
    private fun pageTurn() {
        val pan = rnd(-0.5f, 0.5f)
        burst(rnd(2200f, 3000f), 1.2f, 0.16f, 0.20f, pan, 0.28f, attack = 0.05f)
        at(rnd(0.28f, 0.42f)) { burst(rnd(1100f, 1600f), 2.2f, 0.11f, 0.05f, pan, 0.2f) }
    }

    private fun pencilScribble() {
        val pan = rnd(0.15f, 0.55f)
        val strokes = 5 + rng.nextInt(7)
        var t = 0f
        repeat(strokes) {
            at(t) {
                burst(rnd(3800f, 5600f), 2.4f, rnd(0.05f, 0.09f), rnd(0.03f, 0.06f), pan, 0.08f, attack = 0.012f)
            }
            t += rnd(0.07f, 0.14f)
        }
    }

    // ---- 森林事件 ----
    private fun birdPhrase() {
        val pan = rnd(-0.85f, 0.85f)
        val far = rng.nextFloat() < 0.5f
        val lvl = if (far) 0.05f else 0.09f
        val snd = if (far) 0.55f else 0.3f
        when (rng.nextInt(10)) {
            0, 1, 2 -> {
                val base = rnd(3100f, 4700f)
                val n = 4 + rng.nextInt(4)
                for (k in 0 until n) {
                    at(k * 0.085f) { chirp(base * rnd(0.97f, 1.03f), base * 1.14f, 0.055f, lvl, pan, snd) }
                }
            }
            3, 4, 5 -> {
                val b = rnd(3400f, 4200f)
                chirp(b, b * 0.9f, 0.17f, lvl, pan, snd)
                at(0.24f) { chirp(b * 0.82f, b * 0.7f, 0.21f, lvl, pan, snd) }
            }
            6, 7, 8 -> {
                val b = rnd(2300f, 2900f)
                for (k in 0 until 3) {
                    at(k * 0.14f) { chirp(b * (1f + 0.22f * k), b * (1.12f + 0.22f * k), 0.11f, lvl, pan, snd) }
                }
            }
            else -> {
                chirp(790f, 700f, 0.27f, 0.10f, pan * 0.4f, 0.6f, 0.004f)
                at(0.46f) { chirp(700f, 620f, 0.30f, 0.10f, pan * 0.4f, 0.6f, 0.004f) }
            }
        }
    }

    private fun scheduleLoop(minSec: Float, maxSec: Float, first: Float, action: () -> Unit) {
        fun loop(delay: Float) {
            at(delay) {
                action()
                loop(rnd(minSec, maxSec))
            }
        }
        loop(first)
    }

    init {
        when (preset) {
            AmbientNoisePreset.OFF -> master = 0f
            AmbientNoisePreset.RAIN -> {
                master = 0.85f
                reverbReturn = 0.45f
                rainBed = 0.14f
                dropRate = 20f
                bigDropRate = 1.6f
                rumble = 0.12f
                thunderOn = true
                padLevel = 0.035f
                noteLevel = 0.12f
                noteGapMin = 3.5f
                noteGapMax = 8f
                scheduleLoop(35f, 80f, 16f) { thunder.start() }
                at(1.5f) { playChord(0) }
                scheduleNote()
            }
            AmbientNoisePreset.LIBRARY -> {
                master = 1.0f
                reverbReturn = 0.4f
                padLevel = 0.028f
                noteLevel = 0.09f
                noteGapMin = 5f
                noteGapMax = 11f
                scheduleLoop(7f, 18f, 4.5f) { pageTurn() }
                scheduleLoop(12f, 28f, 9f) { pencilScribble() }
                at(1.0f) { playChord(0) }
                scheduleNote()
            }
            AmbientNoisePreset.FOREST -> {
                master = 1.4f
                reverbReturn = 0.55f
                scheduleLoop(2.5f, 7.5f, 1.2f) { birdPhrase() }
            }
            AmbientNoisePreset.PIANO -> {
                master = 1.0f
                reverbReturn = 0.6f
                rainBed = 0.05f
                dropRate = 7f
                crackleRate = 6f
                hiss = 0.02f
                padLevel = 0.05f
                noteLevel = 0.2f
                bassLevel = 0.12f
                noteGapMin = 1.4f
                noteGapMax = 3.6f
                at(0.2f) { playChord(0) }
                at(1.2f) { playMelodyNote() }
                scheduleNote()
            }
        }
    }

    private fun processEvents() {
        while (true) {
            val e = events.peek() ?: break
            if (e.at > tick) break
            events.poll()
            e.action()
        }
    }

    private fun rainFrame() {
        val wl = white()
        val wr = white()
        val bl = bedLpHiL.p(wl) - bedLpLoL.p(wl)
        val br = bedLpHiR.p(wr) - bedLpLoR.p(wr)
        lfoA += TWO_PI * 0.17 / sr
        val mod = 1f + 0.12f * sin(lfoA).toFloat()
        l += bl * rainBed * mod
        r += br * rainBed * mod
        send += (bl + br) * 0.5f * rainBed * 0.12f

        if (rumble > 0f) {
            val g = lpGain(160f) * 0.5f * rumble
            l += rumbleL.p(white()) * g
            r += rumbleR.p(white()) * g
        }
        if (dropRate > 0f && rng.nextFloat() < dropRate / srF) {
            burst(rnd(1800f, 6500f), rnd(3f, 7f), rnd(0.03f, 0.09f), rnd(0.008f, 0.03f), rnd(-1f, 1f), 0.15f)
        }
        if (bigDropRate > 0f && rng.nextFloat() < bigDropRate / srF) {
            burst(rnd(700f, 1500f), 9f, rnd(0.06f, 0.12f), rnd(0.035f, 0.07f), rnd(-0.8f, 0.8f), 0.3f)
        }
    }

    private fun libraryFrame() {
        lfoA += TWO_PI * 0.05 / sr
        val breathe = 0.85f + 0.15f * sin(lfoA).toFloat()
        val gt = lpGain(240f) * 0.5f * 0.16f * breathe
        l += toneL.p(white()) * gt
        r += toneR.p(white()) * gt
        val gh = lpGain(900f) * 0.5f * 0.035f
        l += hushL.p(white()) * gh
        r += hushR.p(white()) * gh

        if (tick > 0L && tick % sampleRate == 0L) {
            val tock = (tick / sampleRate) % 2L == 0L
            burst(if (tock) 1900f else 2500f, 10f, 0.15f, 0.014f, -0.35f, 0.22f)
            burst(if (tock) 480f else 620f, 7f, 0.07f, 0.06f, -0.35f, 0.25f)
        }
    }

    private fun forestFrame() {
        if ((tick and 255L) == 0L) {
            brookF1 += (rnd(550f, 1150f) - brookF1) * 0.35f
            brookF2 += (rnd(1500f, 2600f) - brookF2) * 0.35f
            brookBp1L.bandpass(brookF1, 1.6f, srF)
            brookBp1R.bandpass(brookF1 * 1.07f, 1.6f, srF)
            brookBp2L.bandpass(brookF2, 2f, srF)
            brookBp2R.bandpass(brookF2 * 0.94f, 2f, srF)
        }
        lfoA += TWO_PI * 0.31 / sr
        lfoB += TWO_PI * 0.77 / sr
        val flutter = 0.78f + 0.14f * sin(lfoA).toFloat() + 0.08f * sin(lfoB).toFloat()
        val c1 = sqrt(srF * 0.5f / (brookF1 / 1.6f))
        val c2 = sqrt(srF * 0.5f / (brookF2 / 2f))
        val wl = white()
        val wr = white()
        val sl = (brookBp1L.process(wl) * c1 + brookBp2L.process(wl) * c2 * 0.6f) * 0.5f * 0.10f * flutter
        val sr2 = (brookBp1R.process(wr) * c1 + brookBp2R.process(wr) * c2 * 0.6f) * 0.5f * 0.10f * flutter
        l += sl
        r += sr2
        send += (sl + sr2) * 0.1f

        if (rng.nextFloat() < 9f / srF) {
            val f0 = rnd(500f, 1400f)
            chirp(f0, f0 * 1.35f, rnd(0.04f, 0.08f), rnd(0.02f, 0.05f), rnd(-0.9f, 0.9f), 0.15f, 0f)
        }
        lfoWind += TWO_PI * 0.11 / sr
        val wg = (0.35f + 0.65f * (0.5f + 0.5f * sin(lfoWind).toFloat())) * lpGain(320f) * 0.5f * 0.08f
        val wv = windLp.p(white()) * wg
        l += wv
        r += wv * 0.9f
    }

    private fun pianoFrame() {
        rainFrame()
        val gh = hiss * lpGain(7000f) * 0.5f
        l += hissL.p(white()) * gh
        r += hissR.p(white()) * gh
        if (crackleRate > 0f && rng.nextFloat() < crackleRate / srF) {
            burst(rnd(2500f, 8000f), 1.2f, rnd(0.02f, 0.07f), 0.0025f, rnd(-1f, 1f), 0.05f)
        }
    }

    /** 渲染 [frames] 帧交错立体声 16-bit PCM 到 [out]（长度至少 frames*2）。 */
    fun render(out: ShortArray, frames: Int) {
        val fadeN = (sampleRate * 1.6f).toInt()
        for (i in 0 until frames) {
            processEvents()
            l = 0f
            r = 0f
            send = 0f
            val nz = white()
            when (preset) {
                AmbientNoisePreset.OFF -> Unit
                AmbientNoisePreset.RAIN -> rainFrame()
                AmbientNoisePreset.LIBRARY -> libraryFrame()
                AmbientNoisePreset.FOREST -> forestFrame()
                AmbientNoisePreset.PIANO -> pianoFrame()
            }
            for (b in bursts) b.mix(nz)
            for (c in chirps) c.mix()
            for (p in pads) p.mix()
            for (p in plucks) p.mix()
            thunder.mix()

            reverb.process(send, rv)
            val fade = if (tick < fadeN) tick.toFloat() / fadeN else 1f
            val oL = tanh(dcL.p(l + rv[0] * reverbReturn) * master * fade)
            val oR = tanh(dcR.p(r + rv[1] * reverbReturn) * master * fade)
            out[2 * i] = (oL * 30000f).toInt().toShort()
            out[2 * i + 1] = (oR * 30000f).toInt().toShort()
            tick++
        }
    }
}
