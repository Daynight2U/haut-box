package cn.edu.haut.hautbox.ui.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class FocusTimerSnapshot(
    val durationMinutes: Int,
    val courseName: String,
    val endAtMillis: Long?,
    val pausedRemainingMs: Long,
)

/**
 * 基于挂钟时间（结束时刻戳）的番茄钟控制器。
 *
 * - 不依赖逐秒 delay 累减，因此不会漂移，也不会因离开页面 / 进程被回收而丢失进度；
 * - 由 MainShell 持有，专注页、悬浮胶囊与自动完成逻辑共享同一份状态；
 * - 时钟与持久化回调可注入，方便纯 JVM 单测。
 */
class FocusTimerController(
    private val clock: () -> Long = System::currentTimeMillis,
    private val onPersist: ((FocusTimerSnapshot) -> Unit)? = null,
) {
    var durationMinutes by mutableIntStateOf(25)
        private set

    private var _courseName by mutableStateOf(FREE_STUDY)
    var courseName: String
        get() = _courseName
        set(value) {
            updateCourse(value)
        }

    /** 运行中时为预计结束时刻；暂停 / 未开始为 null */
    var endAtMillis by mutableStateOf<Long?>(null)
        private set

    /** 暂停或未开始时的剩余毫秒 */
    var pausedRemainingMs by mutableLongStateOf(25 * MINUTE)
        private set

    val isRunning: Boolean get() = endAtMillis != null

    /** 已经开始过（运行中或暂停在中途） */
    val isActive: Boolean get() = isRunning || pausedRemainingMs < durationMinutes * MINUTE

    val totalMs: Long get() = durationMinutes * MINUTE

    fun now(): Long = clock()

    fun snapshot(): FocusTimerSnapshot = FocusTimerSnapshot(
        durationMinutes = durationMinutes,
        courseName = _courseName,
        endAtMillis = endAtMillis,
        pausedRemainingMs = pausedRemainingMs,
    )

    fun restore(snap: FocusTimerSnapshot) {
        val dur = snap.durationMinutes.coerceIn(1, 180)
        durationMinutes = dur
        _courseName = snap.courseName.ifBlank { FREE_STUDY }
        pausedRemainingMs = snap.pausedRemainingMs.coerceIn(0L, dur * MINUTE)
        endAtMillis = snap.endAtMillis
    }

    private fun persist() {
        onPersist?.invoke(snapshot())
    }

    fun updateCourse(name: String) {
        val clean = name.ifBlank { FREE_STUDY }
        if (_courseName == clean) return
        _courseName = clean
        persist()
    }

    fun remainingMs(now: Long = clock()): Long =
        endAtMillis?.let { (it - now).coerceAtLeast(0L) } ?: pausedRemainingMs

    fun elapsedMs(now: Long = clock()): Long = (totalMs - remainingMs(now)).coerceAtLeast(0L)

    fun progress(now: Long = clock()): Float =
        (elapsedMs(now).toFloat() / totalMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

    fun setDuration(minutes: Int) {
        if (isRunning) return
        durationMinutes = minutes.coerceIn(1, 180)
        pausedRemainingMs = durationMinutes * MINUTE
        persist()
    }

    fun start(now: Long = clock()) {
        if (isRunning) return
        if (pausedRemainingMs <= 0L) pausedRemainingMs = totalMs
        endAtMillis = now + pausedRemainingMs
        persist()
    }

    fun pause(now: Long = clock()) {
        val end = endAtMillis ?: return
        pausedRemainingMs = (end - now).coerceAtLeast(0L)
        endAtMillis = null
        persist()
    }

    fun toggle(now: Long = clock()) = if (isRunning) pause(now) else start(now)

    fun reset() {
        endAtMillis = null
        pausedRemainingMs = totalMs
        persist()
    }

    fun isFinished(now: Long = clock()): Boolean = isRunning && remainingMs(now) == 0L

    /**
     * 结束本轮并返回应记录的整分钟数；不足 1 分钟返回 null（不计入统计）。
     * 记录的是真实专注时长，而不是预设时长。
     */
    fun finish(now: Long = clock()): Int? {
        val minutes = (elapsedMs(now) / MINUTE).toInt()
        reset()
        return minutes.takeIf { it >= 1 }
    }

    companion object {
        const val MINUTE = 60_000L
        const val FREE_STUDY = "自由自习"

        fun formatClock(ms: Long): String {
            val totalSec = ((ms + 999L) / 1000L).coerceAtLeast(0L)
            return "%02d:%02d".format(totalSec / 60, totalSec % 60)
        }
    }
}
