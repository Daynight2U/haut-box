package cn.edu.haut.hautbox.data.store

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import cn.edu.haut.hautbox.core.auth.ZfAuth
import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import cn.edu.haut.hautbox.core.calendar.TermCalendar
import cn.edu.haut.hautbox.core.net.ZfException
import cn.edu.haut.hautbox.core.net.ZfHttp
import cn.edu.haut.hautbox.core.security.SecureStore
import cn.edu.haut.hautbox.data.api.ZfApi
import cn.edu.haut.hautbox.data.cache.JsonCache
import cn.edu.haut.hautbox.data.campus.BackupPayload
import cn.edu.haut.hautbox.data.campus.BookHolding
import cn.edu.haut.hautbox.data.campus.CatalogBook
import cn.edu.haut.hautbox.data.campus.DateRemap
import cn.edu.haut.hautbox.data.campus.DateRemapStore
import cn.edu.haut.hautbox.data.campus.DeadlineItem
import cn.edu.haut.hautbox.data.campus.DeadlineStore
import cn.edu.haut.hautbox.data.campus.FocusAnalyzer
import cn.edu.haut.hautbox.data.campus.FocusSession
import cn.edu.haut.hautbox.data.campus.GradeAnalytics
import cn.edu.haut.hautbox.data.campus.LocalBackupManager
import cn.edu.haut.hautbox.data.campus.PeerSchedule
import cn.edu.haut.hautbox.data.campus.PeerScheduleMatcher
import cn.edu.haut.hautbox.data.campus.UtilityMeterRecord
import cn.edu.haut.hautbox.data.campus.WanxiaoUtilityClient
import cn.edu.haut.hautbox.data.campus.WebDavBackupClient
import cn.edu.haut.hautbox.data.campus.WebDavConfig
import cn.edu.haut.hautbox.data.demo.DemoData
import cn.edu.haut.hautbox.ui.state.FocusTimerSnapshot
import cn.edu.haut.hautbox.data.model.Course
import cn.edu.haut.hautbox.data.model.ExamItem
import cn.edu.haut.hautbox.data.model.GradeItem
import cn.edu.haut.hautbox.data.model.PracticalCourse
import cn.edu.haut.hautbox.data.model.ScheduleData
import cn.edu.haut.hautbox.data.model.Term
import cn.edu.haut.hautbox.widget.ClassReminder
import cn.edu.haut.hautbox.widget.WidgetData
import cn.edu.haut.hautbox.widget.WidgetRenderer
import cn.edu.haut.hautbox.wifi.AuthConfig
import cn.edu.haut.hautbox.wifi.PortalProbe
import cn.edu.haut.hautbox.wifi.SrunAuth
import cn.edu.haut.hautbox.wifi.WifiAuthService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Calendar
import java.util.concurrent.TimeUnit

enum class ThemeSetting(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色"),
    DARK("深色"),
}

enum class VisualStyle(val label: String) {
    LIQUID_GLASS("极光玻璃"),
    CRISP("清风极简"),
}

data class CourseOverride(
    val courseId: String,
    val name: String,
    val room: String?,
    val teacher: String?,
    val day: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val weeks: Set<Int>,
    val rawWeeks: String?,
) {
    fun applyTo(c: Course): Course = c.copy(
        name = name,
        room = room,
        teacher = teacher,
        day = day,
        startPeriod = startPeriod,
        endPeriod = endPeriod,
        weeks = weeks,
        rawWeeks = rawWeeks,
    )

    fun toJson(): JSONObject = JSONObject()
        .put("id", courseId)
        .put("name", name)
        .put("room", room ?: "")
        .put("teacher", teacher ?: "")
        .put("day", day)
        .put("s", startPeriod)
        .put("e", endPeriod)
        .put("w", JSONArray(weeks.sorted()))
        .put("rw", rawWeeks ?: "")

    companion object {
        fun fromJson(o: JSONObject): CourseOverride? {
            val id = o.optString("id", "").ifEmpty { return null }
            val name = o.optString("name", "").ifEmpty { return null }
            val wa = o.optJSONArray("w")
            val weeks = LinkedHashSet<Int>()
            if (wa != null) for (i in 0 until wa.length()) weeks.add(wa.optInt(i))
            return CourseOverride(
                courseId = id,
                name = name,
                room = o.optString("room", "").ifEmpty { null },
                teacher = o.optString("teacher", "").ifEmpty { null },
                day = o.optInt("day", 1).coerceIn(1, 7),
                startPeriod = o.optInt("s", 1).coerceIn(1, 12),
                endPeriod = o.optInt("e", 2).coerceIn(1, 12),
                weeks = weeks,
                rawWeeks = o.optString("rw", "").ifEmpty { null },
            )
        }
    }
}

data class AppUiState(
    val initialized: Boolean = false,
    val loggedIn: Boolean = false,
    val demoMode: Boolean = false,
    val studentName: String? = null,
    val studentId: String? = null,
    val schedule: ScheduleData? = null,
    val exams: List<ExamItem> = emptyList(),
    val grades: List<GradeItem> = emptyList(),
    val gradesByTerm: Map<String, List<GradeItem>> = emptyMap(),
    val terms: List<Term> = emptyList(),
    val activeTerm: Term? = null,
    val loading: Boolean = false,
    val gradeLoading: Boolean = false,
    val offline: Boolean = false,
    val error: String? = null,
    val scheduleAtMillis: Long? = null,
    val examAtMillis: Long? = null,
    val gradeAtByTerm: Map<String, Long> = emptyMap(),
    val themeSetting: ThemeSetting = ThemeSetting.DARK,
    val visualStyle: VisualStyle = VisualStyle.LIQUID_GLASS,
    val blurTier: Int = 1,
    val dynamicColor: Boolean = false,
    val periods: List<Pair<String, String>> = PeriodTimes.defaults,
    val termStartOverride: LocalDate? = null,
    val classRemind: Boolean = true,
    val autoDnd: Boolean = false,
    val skippedClassKeys: Set<String> = emptySet(),
    val overriddenCourseIds: Set<String> = emptySet(),
    val dateRemaps: List<DateRemap> = emptyList(),
    val utilityAccount: String = "",
    val utilityRecords: List<UtilityMeterRecord> = emptyList(),
    val focusSessions: List<FocusSession> = emptyList(),
    val deadlines: List<DeadlineItem> = emptyList(),
    val librarySearchHistory: List<String> = emptyList(),
    val savedBooks: List<CatalogBook> = emptyList(),
    val peerSchedule: PeerSchedule? = null,
    val graduationTargetCredits: Double = 160.0,
    val newlyPublishedGradeKeys: Set<String> = emptySet(),
    val webdavUrl: String = "",
    val webdavUser: String = "",
    val webdavPass: String = "",
    val webdavPath: String = WebDavConfig.DEFAULT_REMOTE_PATH,
    val wifiSsid: String = "",
    val wifiUser: String = "",
    val wifiPass: String = "",
    val wifiHost: String = AuthConfig.DEFAULT_HOST,
    val wifiPort: String = AuthConfig.DEFAULT_PORT,
    val wifiAcId: String = AuthConfig.DEFAULT_AC_ID,
    val wifiAutoAuth: Boolean = false,
    val wifiAutoDiscover: Boolean = true,
) {
    val hasSessionOrDemo: Boolean get() = loggedIn || demoMode

    fun isSkippedOn(date: LocalDate, courseId: String): Boolean =
        skippedClassKeys.contains("${date}::$courseId")

    fun gradeTermOptions(): List<Term> {
        val base = if (terms.isEmpty()) listOfNotNull(activeTerm) else terms
        val year = schedule?.student?.grade?.toIntOrNull() ?: 2024
        return base
            .filter { (it.xnm.toIntOrNull() ?: 0) >= year - 1 }
            .sortedWith(
                compareByDescending<Term> { it.xnm.toIntOrNull() ?: 0 }
                    .thenByDescending { it.xqm.toIntOrNull() ?: 0 },
            )
            .take(8)
    }

    fun gradesOf(list: Iterable<Term>): List<GradeItem> = buildList {
        for (t in list) {
            gradesByTerm[t.key]?.let { addAll(it) }
        }
    }
}

class HautRepository(context: Context) {
    private val appCtx = context.applicationContext
    private val prefs: SharedPreferences = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val cache = JsonCache(prefs)
    private val secure = SecureStore(appCtx, SECURE_PREFS)
    private val wifiCfg = AuthConfig(appCtx)

    private fun newSession() = AcademicSession(::savedCredentials, ::persistCookies)
    private var session = newSession()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    fun lastLoginUser(): String =
        prefs.getString("lastLoginUser", null) ?: prefs.getString("studentId", null).orEmpty()

    private fun savedCredentials(): Pair<String, String>? {
        val raw = secure.getString("zf_credentials") ?: return null
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val user = obj.optString("user")
        val pass = obj.optString("pass")
        if (user.isBlank() || pass.isEmpty() || user != prefs.getString("studentId", null)) return null
        return user to pass
    }

    private var customCourses: List<Course> = emptyList()
    private var rawSyncedCourses: List<Course> = emptyList()
    private var courseOverrides: Map<String, CourseOverride> = emptyMap()

    fun initialize() {
        if (_state.value.initialized) return

        val theme = when (prefs.getString("themeSetting", "DARK")) {
            "LIGHT" -> ThemeSetting.LIGHT
            "SYSTEM" -> ThemeSetting.SYSTEM
            else -> ThemeSetting.DARK
        }
        val style = when (prefs.getString("visualStyle", "LIQUID_GLASS")) {
            "CRISP" -> VisualStyle.CRISP
            else -> VisualStyle.LIQUID_GLASS
        }
        val blur = prefs.getInt("blurTier", 1).coerceIn(0, 2)
        val dynamicColor = prefs.getBoolean("dynamicColor", false)
        val periods = PeriodTimes.decode(prefs.getString("periods", null))
        val overrideDate = prefs.getString("termStartOverride", null)?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }
        val classRemind = prefs.getBoolean("classRemind", true)
        val autoDnd = ClassReminder.isAutoDndEnabled(appCtx) && ClassReminder.hasDndPolicyAccess(appCtx)
        customCourses = loadCustomCourses()
        courseOverrides = loadOverrides()
        val skipped = prefs.getStringSet("skippedClassKeys", emptySet()).orEmpty().toSet()
        val remaps = DateRemapStore.loadFromPrefs(prefs)
        val utilAcc = prefs.getString("utilityAccount", "").orEmpty()
        val utilRecs = loadUtilityRecords()
        val focusList = FocusAnalyzer.loadFromPrefs(prefs)
        val deadlineList = DeadlineStore.loadFromPrefs(prefs)
        val libHistory = loadStringList("librarySearchHistory")
        val savedBooks = loadSavedBooks()
        val savedPeer = prefs.getString("peerScheduleJson", null)?.let {
            PeerScheduleMatcher.parseCompactJson(it).getOrNull()
        }
        val gradTarget = prefs.getFloat("graduationTargetCredits", 160f).toDouble().coerceIn(80.0, 260.0)
        val webdavUrl = prefs.getString("webdavUrl", "").orEmpty()
        val webdavUser = prefs.getString("webdavUser", "").orEmpty()
        val webdavPass = secure.getString("webdav_pass").orEmpty()
        val webdavPath = prefs.getString("webdavPath", WebDavConfig.DEFAULT_REMOTE_PATH).orEmpty()
            .ifBlank { WebDavConfig.DEFAULT_REMOTE_PATH }

        val savedStudentId = prefs.getString("studentId", null)
        val savedStudentName = prefs.getString("studentName", null)
        val restoredSession = restoreCookies() || savedCredentials() != null

        _state.update {
            it.copy(
                initialized = true,
                loggedIn = restoredSession,
                studentId = savedStudentId,
                studentName = savedStudentName,
                themeSetting = theme,
                visualStyle = style,
                blurTier = blur,
                dynamicColor = dynamicColor,
                periods = periods,
                termStartOverride = overrideDate,
                classRemind = classRemind,
                autoDnd = autoDnd,
                skippedClassKeys = skipped,
                overriddenCourseIds = courseOverrides.keys.toSet(),
                dateRemaps = remaps,
                utilityAccount = utilAcc,
                utilityRecords = utilRecs,
                focusSessions = focusList,
                deadlines = deadlineList,
                librarySearchHistory = libHistory,
                savedBooks = savedBooks,
                peerSchedule = savedPeer,
                graduationTargetCredits = gradTarget,
                webdavUrl = webdavUrl,
                webdavUser = webdavUser,
                webdavPass = webdavPass,
                webdavPath = webdavPath,
                wifiSsid = wifiCfg.ssid,
                wifiUser = wifiCfg.user.ifEmpty { savedStudentId.orEmpty() },
                wifiPass = wifiCfg.pass,
                wifiHost = wifiCfg.host,
                wifiPort = wifiCfg.port,
                wifiAcId = wifiCfg.acId,
                wifiAutoAuth = wifiCfg.enabled,
                wifiAutoDiscover = wifiCfg.autoDiscover,
            )
        }

        if (restoredSession) {
            val term = loadSavedTerm() ?: TermCalendar.currentTerm()
            _state.update { it.copy(activeTerm = term) }
            hydrateFromCache(term)
            scope.launch { refreshAll(silent = true) }
            ClassReminder.setEnabled(appCtx, classRemind)
        }
    }

    // ---------------------------------------------------------------- 登录 / 登出 / 演示
    suspend fun login(username: String, password: String, remember: Boolean = true): Boolean {
        if (_state.value.loading || _state.value.loggedIn) return false
        _state.update { it.copy(loading = true, error = null) }
        return try {
            val previous = session
            val fresh = newSession()
            withContext(Dispatchers.IO) { ZfAuth(fresh.http).login(username, password) }
            if (session !== previous || _state.value.demoMode) return false
            previous.close()
            session = fresh
            secure.remove("zf_credentials")
            persistCookies(fresh.http)
            prefs.edit()
                .putString("studentId", username)
                .putString("lastLoginUser", username)
                .apply()
            val saved = remember && secure.putEncrypted(
                "zf_credentials", JSONObject().put("user", username).put("pass", password).toString(),
            )
            cache.clearAll()
            val cur = TermCalendar.currentTerm()
            _state.update {
                it.copy(
                    loggedIn = true,
                    demoMode = false,
                    studentId = username,
                    activeTerm = cur,
                    wifiUser = it.wifiUser.ifEmpty { username },
                    gradesByTerm = emptyMap(),
                    grades = emptyList(),
                    exams = emptyList(),
                    schedule = null,
                    error = null,
                )
            }
            if (remember && !saved) {
                android.widget.Toast.makeText(appCtx, "本机加密不可用，本次未保存教务密码", android.widget.Toast.LENGTH_LONG).show()
            }
            refreshAll(force = true, silent = false, term = cur)
            true
        } catch (e: ZfException) {
            _state.update { it.copy(loggedIn = false, loading = false, error = e.message) }
            false
        } catch (e: Exception) {
            _state.update { it.copy(loggedIn = false, loading = false, error = "登录出错：${e.message}") }
            false
        }
    }

    fun logout() {
        val old = session
        old.close()
        session = newSession()
        scope.launch(Dispatchers.IO) { ZfAuth(old.http).logout() }
        secure.remove("zf_cookies")
        secure.remove("zf_credentials")
        cache.clearAll()
        WidgetData.clear(appCtx)
        WidgetRenderer.updateAll(appCtx)
        ClassReminder.cancelAll(appCtx)
        _state.update {
            it.copy(
                loggedIn = false,
                loading = false,
                gradeLoading = false,
                demoMode = false,
                schedule = null,
                exams = emptyList(),
                grades = emptyList(),
                gradesByTerm = emptyMap(),
                terms = emptyList(),
                activeTerm = null,
                offline = false,
                error = null,
                scheduleAtMillis = null,
                examAtMillis = null,
                gradeAtByTerm = emptyMap(),
            )
        }
    }

    fun enterDemoMode() {
        val term = DemoData.currentTerm
        val demoSch = applyCalendarAndCustom(DemoData.schedule(term), term)
        val demoExams = DemoData.exams().sortedWith(examComparator)
        val demoGradesMap = DemoData.gradesByTerm()
        val nowMs = System.currentTimeMillis()
        val demoUtility = _state.value.utilityRecords.ifEmpty {
            listOf(
                UtilityMeterRecord("demo-u1", nowMs - TimeUnit.DAYS.toMillis(6), "莲花街 F06-412", 84.5, 11.2, "在线同步"),
                UtilityMeterRecord("demo-u2", nowMs - TimeUnit.DAYS.toMillis(4), "莲花街 F06-412", 75.2, 10.6, "在线同步"),
                UtilityMeterRecord("demo-u3", nowMs - TimeUnit.DAYS.toMillis(2), "莲花街 F06-412", 66.8, 9.9, "在线同步"),
                UtilityMeterRecord("demo-u4", nowMs - TimeUnit.HOURS.toMillis(3), "莲花街 F06-412", 58.4, 9.3, "在线同步"),
            )
        }
        val demoFocus = _state.value.focusSessions.ifEmpty {
            listOf(
                FocusSession("df-1", "数据结构与算法", 45, nowMs - TimeUnit.DAYS.toMillis(3)),
                FocusSession("df-2", "操作系统原理", 25, nowMs - TimeUnit.DAYS.toMillis(2)),
                FocusSession("df-3", "高等数学 A（下）", 50, nowMs - TimeUnit.DAYS.toMillis(1)),
                FocusSession("df-4", "数据结构与算法", 25, nowMs - TimeUnit.HOURS.toMillis(2)),
            )
        }
        val demoDdls = _state.value.deadlines.ifEmpty { DeadlineStore.demoDeadlines(nowMs) }
        _state.update {
            it.copy(
                demoMode = true,
                loggedIn = false,
                studentName = demoSch.student.name,
                studentId = demoSch.student.id,
                schedule = demoSch,
                exams = demoExams,
                gradesByTerm = demoGradesMap,
                grades = demoGradesMap[term.key].orEmpty(),
                terms = DemoData.terms,
                activeTerm = term,
                utilityRecords = demoUtility,
                focusSessions = demoFocus,
                deadlines = demoDdls,
                offline = false,
                loading = false,
                error = null,
                scheduleAtMillis = nowMs,
                examAtMillis = nowMs,
                gradeAtByTerm = DemoData.terms.associate { t -> t.key to nowMs },
            )
        }
        pushWidgetSnapshot(demoSch, term)
    }

    // ---------------------------------------------------------------- 数据刷新与缓存
    suspend fun refreshAll(force: Boolean = false, silent: Boolean = false, term: Term? = null) {
        val s = _state.value
        if (s.demoMode) {
            enterDemoMode()
            return
        }
        if (!s.loggedIn) return

        val targetTerm = term ?: s.activeTerm ?: TermCalendar.currentTerm()
        prefs.edit().putString("activeTerm", targetTerm.key).apply()
        if (s.activeTerm?.key != targetTerm.key) {
            _state.update { it.copy(activeTerm = targetTerm) }
            hydrateFromCache(targetTerm)
        }

        if (!silent) {
            _state.update { it.copy(loading = true, error = null) }
        }

        val account = session
        var anyError = false
        var latestSchedule = _state.value.schedule

        // 1. 课表
        if (force || !cache.isFresh("schedule", targetTerm.key, ttlOf("schedule"))) {
            try {
                val res = session.request { api ->
                    api.fetchSchedule(xnm = targetTerm.xnm, xqm = targetTerm.xqm)
                }
                val now = System.currentTimeMillis()
                // 课表保活：教务维护/空响应时不覆写本地已有非空课表
                val prevSyncedCount = latestSchedule?.takeIf { it.term?.key == targetTerm.key }
                    ?.courses?.count { !it.isCustom } ?: 0
                if (res.data.courses.isEmpty() && prevSyncedCount > 0) {
                    _state.update { it.copy(scheduleAtMillis = it.scheduleAtMillis ?: now) }
                } else {
                    cache.put("schedule", targetTerm.key, res.raw, now)
                    latestSchedule = applyCalendarAndCustom(res.data, targetTerm)
                    latestSchedule.student.name?.let { nm ->
                        prefs.edit().putString("studentName", nm).apply()
                    }
                    _state.update {
                        it.copy(
                            schedule = latestSchedule,
                            studentName = latestSchedule.student.name ?: it.studentName,
                            scheduleAtMillis = now,
                        )
                    }
                    pushWidgetSnapshot(latestSchedule, targetTerm)
                }
            } catch (e: ZfException) {
                handleZfError(e)
                if (e.code == "session" || e.code == "bad_credentials") return
                anyError = true
            } catch (e: Exception) {
                if (session !== account) return
                _state.update { it.copy(error = "课表加载失败：${e.message}") }
                anyError = true
            }
        }

        if (session !== account) return
        // 2. 学期列表
        if (force || _state.value.terms.isEmpty() || !cache.isFresh("terms", "all", ttlOf("terms"))) {
            try {
                val list = session.request { it.fetchTerms() }
                if (list.isNotEmpty()) {
                    val arr = JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()
                    cache.put("terms", "all", arr)
                    _state.update { it.copy(terms = list) }
                }
            } catch (e: ZfException) {
                if (e.code == "session" || e.code == "bad_credentials") {
                    handleZfError(e)
                    return
                }
            } catch (_: Exception) {
            }
        }

        if (session !== account) return
        // 3. 考试（严格隔离到 targetTerm）
        if (force || !cache.isFresh("exam", targetTerm.key, ttlOf("exam"))) {
            try {
                val res = session.request { api ->
                    api.fetchExams(xnm = targetTerm.xnm, xqm = targetTerm.xqm)
                }
                val now = System.currentTimeMillis()
                cache.put("exam", targetTerm.key, res.raw, now)
                _state.update {
                    it.copy(
                        exams = res.data.sortedWith(examComparator),
                        examAtMillis = now,
                    )
                }
            } catch (e: ZfException) {
                if (e.code == "session" || e.code == "bad_credentials") {
                    handleZfError(e)
                    return
                }
                anyError = true
            } catch (_: Exception) {
                anyError = true
            }
        }

        if (session !== account) return
        // 4. 成绩
        if (force || !cache.isFresh("grade", targetTerm.key, ttlOf("grade", isActiveTerm = true))) {
            loadGrades(targetTerm, force = true, quiet = true)
            if (session !== account) return
        }

        _state.update {
            it.copy(
                loading = false,
                offline = anyError && latestSchedule != null,
            )
        }
    }

    suspend fun switchTerm(term: Term) {
        if (_state.value.demoMode) {
            val sch = applyCalendarAndCustom(DemoData.schedule(term), term)
            _state.update {
                it.copy(
                    activeTerm = term,
                    schedule = sch,
                    exams = if (term.key == DemoData.currentTerm.key) DemoData.exams() else emptyList(),
                    grades = DemoData.gradesByTerm()[term.key].orEmpty(),
                )
            }
            return
        }
        _state.update { it.copy(activeTerm = term, loading = true) }
        hydrateFromCache(term)
        refreshAll(force = true, silent = false, term = term)
    }

    suspend fun loadGrades(term: Term, force: Boolean = false, quiet: Boolean = false) {
        if (_state.value.demoMode) return
        val isActive = term.key == _state.value.activeTerm?.key
        val ttl = ttlOf("grade", isActiveTerm = isActive)

        if (!force && cache.isFresh("grade", term.key, ttl)) {
            cache.get("grade", term.key)?.let { cached ->
                runCatching {
                    val list = ZfApi.parseGrades(cached.raw, termKey = term.key, termLabel = term.displayLabel)
                    applyGrades(term, list, cached.atMillis)
                    return
                }
            }
        }

        if (!quiet) _state.update { it.copy(gradeLoading = true) }
        val prevGrades = _state.value.gradesByTerm[term.key].orEmpty()
        try {
            val res = session.request { api ->
                api.fetchGrades(xnm = term.xnm, xqm = term.xqm)
            }
            val now = System.currentTimeMillis()
            val newlyPublished = GradeAnalytics.findNewlyPublished(prevGrades, res.data)
            cache.put("grade", term.key, res.raw, now)
            applyGrades(term, res.data, now)
            if (newlyPublished.isNotEmpty()) {
                val newKeys = newlyPublished.map { GradeAnalytics.stableKey(it) }.toSet()
                _state.update { it.copy(newlyPublishedGradeKeys = it.newlyPublishedGradeKeys + newKeys) }
            }
            maybeNotifyNewGrades(term, res.data)
        } catch (e: ZfException) {
            val fallback = cache.get("grade", term.key)
            if (fallback != null) {
                runCatching {
                    val list = ZfApi.parseGrades(fallback.raw, termKey = term.key, termLabel = term.displayLabel)
                    applyGrades(term, list, fallback.atMillis)
                }
            }
            if (e.code == "session" || e.code == "bad_credentials") {
                handleZfError(e)
            }
        } catch (_: Exception) {
        } finally {
            if (!quiet) _state.update { it.copy(gradeLoading = false) }
        }
    }

    suspend fun loadAllGrades() {
        if (_state.value.demoMode) return
        val options = _state.value.gradeTermOptions()
        _state.update { it.copy(gradeLoading = true) }
        val account = session
        for (t in options) {
            if (session !== account) return
            val isActive = t.key == _state.value.activeTerm?.key
            if (!cache.isFresh("grade", t.key, ttlOf("grade", isActiveTerm = isActive))) {
                loadGrades(t, force = true, quiet = true)
            } else {
                cache.get("grade", t.key)?.let { cached ->
                    runCatching {
                        val list = ZfApi.parseGrades(cached.raw, termKey = t.key, termLabel = t.displayLabel)
                        applyGrades(t, list, cached.atMillis)
                    }
                }
            }
        }
        _state.update { it.copy(gradeLoading = false) }
    }

    // ---------------------------------------------------------------- 自定义课程 / 编辑覆盖 / 单日停课 / 实践排课
    fun addCustomCourse(
        name: String,
        room: String,
        teacher: String,
        day: Int,
        startPeriod: Int,
        endPeriod: Int,
        weeks: Set<Int>,
        rawWeeks: String,
        nature: String = "自定义",
    ) {
        val course = Course(
            id = "custom-${System.currentTimeMillis()}",
            name = name.trim(),
            teacher = teacher.trim().ifEmpty { null },
            room = room.trim().ifEmpty { null },
            day = day.coerceIn(1, 7),
            startPeriod = startPeriod.coerceIn(1, 12),
            endPeriod = maxOf(startPeriod, endPeriod).coerceIn(1, 12),
            weeks = weeks,
            rawWeeks = rawWeeks.trim().ifEmpty { null },
            nature = nature,
            isCustom = true,
        )
        customCourses = customCourses + course
        saveCustomCourses(customCourses)
        reapplyScheduleWithCustom()
    }

    fun schedulePracticalCourse(
        practical: PracticalCourse,
        day: Int,
        startPeriod: Int,
        endPeriod: Int,
        room: String,
        weeks: Set<Int>,
        rawWeeks: String,
    ) {
        addCustomCourse(
            name = practical.name,
            room = room,
            teacher = practical.teacher.orEmpty(),
            day = day,
            startPeriod = startPeriod,
            endPeriod = endPeriod,
            weeks = weeks,
            rawWeeks = rawWeeks,
            nature = "实践排课",
        )
    }

    fun saveCourseOverride(override: CourseOverride) {
        courseOverrides = courseOverrides + (override.courseId to override)
        saveOverrides(courseOverrides)
        val cur = _state.value.schedule ?: return
        val term = _state.value.activeTerm ?: cur.term ?: TermCalendar.currentTerm()
        val rebuilt = rawSyncedCourses.map { courseOverrides[it.id]?.applyTo(it) ?: it } + customCourses
        val updated = cur.copy(courses = rebuilt)
        _state.update { it.copy(schedule = updated, overriddenCourseIds = courseOverrides.keys.toSet()) }
        pushWidgetSnapshot(updated, term)
    }

    fun resetCourseOverride(courseId: String): CourseOverride? {
        val removed = courseOverrides[courseId] ?: return null
        courseOverrides = courseOverrides - courseId
        saveOverrides(courseOverrides)
        val cur = _state.value.schedule ?: return removed
        val term = _state.value.activeTerm ?: cur.term ?: TermCalendar.currentTerm()
        val rebuilt = rawSyncedCourses.map { courseOverrides[it.id]?.applyTo(it) ?: it } + customCourses
        val updated = cur.copy(courses = rebuilt)
        _state.update { it.copy(schedule = updated, overriddenCourseIds = courseOverrides.keys.toSet()) }
        pushWidgetSnapshot(updated, term)
        return removed
    }

    fun toggleSkipClass(date: LocalDate, courseId: String): Boolean {
        val key = "${date}::$courseId"
        val current = _state.value.skippedClassKeys
        val nowSkipped = !current.contains(key)
        val updated = if (nowSkipped) current + key else current - key
        prefs.edit().putStringSet("skippedClassKeys", updated).apply()
        _state.update { it.copy(skippedClassKeys = updated) }
        val sch = _state.value.schedule
        val t = _state.value.activeTerm
        if (sch != null && t != null) pushWidgetSnapshot(sch, t)
        return nowSkipped
    }

    fun removeCustomCourse(courseId: String): Course? {
        val removed = customCourses.firstOrNull { it.id == courseId } ?: return null
        customCourses = customCourses.filterNot { it.id == courseId }
        saveCustomCourses(customCourses)
        reapplyScheduleWithCustom()
        return removed
    }

    fun restoreCustomCourse(course: Course) {
        if (customCourses.any { it.id == course.id }) return
        customCourses = customCourses + course
        saveCustomCourses(customCourses)
        reapplyScheduleWithCustom()
    }

    private fun reapplyScheduleWithCustom() {
        val cur = _state.value.schedule ?: return
        val term = _state.value.activeTerm ?: cur.term ?: TermCalendar.currentTerm()
        val base = rawSyncedCourses.ifEmpty { cur.courses.filterNot { it.isCustom } }
        val updated = cur.copy(courses = base.map { courseOverrides[it.id]?.applyTo(it) ?: it } + customCourses)
        _state.update { it.copy(schedule = updated) }
        pushWidgetSnapshot(updated, term)
    }

    // ---------------------------------------------------------------- 水电与自习专注
    fun addUtilityRecord(roomName: String, electricKwh: Double, waterTons: Double?, source: String = "手工记录") {
        val rec = UtilityMeterRecord(
            id = "u-${System.currentTimeMillis()}",
            timestampMillis = System.currentTimeMillis(),
            roomName = roomName.trim().ifEmpty { "宿舍" },
            electricKwh = electricKwh,
            waterTons = waterTons,
            source = source,
        )
        val updated = (_state.value.utilityRecords + rec).sortedBy { it.timestampMillis }.takeLast(60)
        saveUtilityRecords(updated)
        _state.update { it.copy(utilityRecords = updated) }
        pushCampusWidgetExtras()
    }

    fun removeUtilityRecord(id: String): UtilityMeterRecord? {
        val removed = _state.value.utilityRecords.firstOrNull { it.id == id } ?: return null
        val updated = _state.value.utilityRecords.filterNot { it.id == id }
        saveUtilityRecords(updated)
        _state.update { it.copy(utilityRecords = updated) }
        pushCampusWidgetExtras()
        return removed
    }

    fun restoreUtilityRecord(record: UtilityMeterRecord) {
        if (_state.value.utilityRecords.any { it.id == record.id }) return
        val updated = (_state.value.utilityRecords + record).sortedBy { it.timestampMillis }.takeLast(60)
        saveUtilityRecords(updated)
        _state.update { it.copy(utilityRecords = updated) }
        pushCampusWidgetExtras()
    }

    suspend fun queryUtilityOnline(account: String): Result<UtilityMeterRecord> {
        val clean = account.trim()
        prefs.edit().putString("utilityAccount", clean).apply()
        _state.update { it.copy(utilityAccount = clean) }
        val res = withContext(Dispatchers.IO) { WanxiaoUtilityClient.queryRoomLatest(clean) }
        res.onSuccess { rec ->
            val updated = (_state.value.utilityRecords + rec).sortedBy { it.timestampMillis }.takeLast(60)
            saveUtilityRecords(updated)
            _state.update { it.copy(utilityRecords = updated) }
        }
        return res
    }

    fun recordFocusSession(courseName: String, durationMinutes: Int) {
        val session = FocusSession(
            id = "f-${System.currentTimeMillis()}",
            courseName = courseName.ifBlank { "自由自习" },
            durationMinutes = durationMinutes.coerceAtLeast(1),
            completedAtMillis = System.currentTimeMillis(),
        )
        val updated = (_state.value.focusSessions + session).takeLast(120)
        FocusAnalyzer.saveToPrefs(prefs, updated)
        _state.update { it.copy(focusSessions = updated) }
    }

    fun loadFocusTimerSnapshot(): FocusTimerSnapshot? {
        val raw = prefs.getString("focusTimerSnap", null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val end = if (o.isNull("end")) null else o.optLong("end")
            FocusTimerSnapshot(
                durationMinutes = o.optInt("dur", 25).coerceIn(1, 180),
                courseName = o.optString("course", "自由自习"),
                endAtMillis = end,
                pausedRemainingMs = o.optLong("rem", 25 * 60_000L),
            )
        }.getOrNull()
    }

    fun saveFocusTimerSnapshot(snap: FocusTimerSnapshot) {
        val obj = JSONObject()
            .put("dur", snap.durationMinutes)
            .put("course", snap.courseName)
            .put("end", snap.endAtMillis ?: JSONObject.NULL)
            .put("rem", snap.pausedRemainingMs)
        prefs.edit().putString("focusTimerSnap", obj.toString()).apply()
    }

    // ---------------------------------------------------------------- 图书馆搜索历史与书单收藏
    fun recordLibrarySearch(keyword: String) {
        val clean = keyword.trim()
        if (clean.isEmpty()) return
        val updated = (listOf(clean) + _state.value.librarySearchHistory.filterNot { it.equals(clean, ignoreCase = true) })
            .take(8)
        saveStringList("librarySearchHistory", updated)
        _state.update { it.copy(librarySearchHistory = updated) }
    }

    fun clearLibrarySearchHistory() {
        prefs.edit().remove("librarySearchHistory").apply()
        _state.update { it.copy(librarySearchHistory = emptyList()) }
    }

    fun toggleSaveBook(book: CatalogBook): Boolean {
        val cur = _state.value.savedBooks
        val key = book.bibId.ifBlank { "${book.title}::${book.callNo}" }
        val exists = cur.any { it.bibId.ifBlank { "${it.title}::${it.callNo}" } == key }
        val updated = if (exists) {
            cur.filterNot { it.bibId.ifBlank { "${it.title}::${it.callNo}" } == key }
        } else {
            (listOf(book) + cur).take(40)
        }
        saveBooksList(updated)
        _state.update { it.copy(savedBooks = updated) }
        return !exists
    }

    // ---------------------------------------------------------------- DDL 倒计时管理
    fun addDeadline(title: String, courseName: String?, dueMillis: Long, note: String?) {
        val item = DeadlineItem(
            id = "ddl-${System.currentTimeMillis()}",
            title = title.trim(),
            courseName = courseName?.trim()?.ifEmpty { null },
            dueMillis = dueMillis,
            done = false,
            note = note?.trim()?.ifEmpty { null },
        )
        val updated = (_state.value.deadlines + item).sortedBy { it.dueMillis }.take(200)
        DeadlineStore.saveToPrefs(prefs, updated)
        _state.update { it.copy(deadlines = updated) }
        pushCampusWidgetExtras()
    }

    fun toggleDeadlineDone(id: String): DeadlineItem? {
        var toggled: DeadlineItem? = null
        val updated = _state.value.deadlines.map { d ->
            if (d.id == id) d.copy(done = !d.done).also { toggled = it } else d
        }
        if (toggled != null) {
            DeadlineStore.saveToPrefs(prefs, updated)
            _state.update { it.copy(deadlines = updated) }
            pushCampusWidgetExtras()
        }
        return toggled
    }

    fun removeDeadline(id: String): DeadlineItem? {
        val removed = _state.value.deadlines.firstOrNull { it.id == id } ?: return null
        val updated = _state.value.deadlines.filterNot { it.id == id }
        DeadlineStore.saveToPrefs(prefs, updated)
        _state.update { it.copy(deadlines = updated) }
        pushCampusWidgetExtras()
        return removed
    }

    fun restoreDeadline(item: DeadlineItem) {
        if (_state.value.deadlines.any { it.id == item.id }) return
        val updated = (_state.value.deadlines + item).sortedBy { it.dueMillis }.take(200)
        DeadlineStore.saveToPrefs(prefs, updated)
        _state.update { it.copy(deadlines = updated) }
        pushCampusWidgetExtras()
    }

    // ---------------------------------------------------------------- 共同空课对比
    fun importPeerSchedule(raw: String): Result<String> {
        val parsed = PeerScheduleMatcher.parseCompactJson(raw)
        val peer = parsed.getOrElse { return Result.failure(it) }
        prefs.edit().putString("peerScheduleJson", raw.trim()).apply()
        _state.update { it.copy(peerSchedule = peer) }
        return Result.success("已载入「${peer.label}」共 ${peer.slots.size} 个课程时段")
    }

    fun loadDemoPeerSchedule() {
        val demo = PeerScheduleMatcher.demoPeerSchedule()
        _state.update { it.copy(peerSchedule = demo) }
    }

    fun clearPeerSchedule() {
        prefs.edit().remove("peerScheduleJson").apply()
        _state.update { it.copy(peerSchedule = null) }
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean("dynamicColor", enabled).apply()
        _state.update { it.copy(dynamicColor = enabled) }
    }

    fun setGraduationTargetCredits(target: Double) {
        val clamped = target.coerceIn(80.0, 260.0)
        prefs.edit().putFloat("graduationTargetCredits", clamped.toFloat()).apply()
        _state.update { it.copy(graduationTargetCredits = clamped) }
    }

    private fun pushCampusWidgetExtras() {
        val s = _state.value
        WidgetData.saveCampusExtras(appCtx, s.deadlines, WanxiaoUtilityClient.analyze(s.utilityRecords))
        WidgetRenderer.updateAll(appCtx)
    }

    // ---------------------------------------------------------------- 调休补课映射与自动勿扰
    fun addDateRemap(dateYmd: String, targetDayOfWeek: Int, note: String = "") {
        val cleanDate = dateYmd.trim()
        if (cleanDate.length != 10 || targetDayOfWeek !in 0..7) return
        val item = DateRemap(cleanDate, targetDayOfWeek, note.trim())
        val updated = (_state.value.dateRemaps.filterNot { it.dateYmd == cleanDate } + item)
            .sortedBy { it.dateYmd }
            .take(60)
        DateRemapStore.saveToPrefs(prefs, updated)
        _state.update { it.copy(dateRemaps = updated) }
        val sch = _state.value.schedule
        val t = _state.value.activeTerm
        if (sch != null && t != null) pushWidgetSnapshot(sch, t)
    }

    fun removeDateRemap(dateYmd: String): DateRemap? {
        val removed = _state.value.dateRemaps.firstOrNull { it.dateYmd == dateYmd } ?: return null
        val updated = _state.value.dateRemaps.filterNot { it.dateYmd == dateYmd }
        DateRemapStore.saveToPrefs(prefs, updated)
        _state.update { it.copy(dateRemaps = updated) }
        val sch = _state.value.schedule
        val t = _state.value.activeTerm
        if (sch != null && t != null) pushWidgetSnapshot(sch, t)
        return removed
    }

    fun setAutoDnd(enabled: Boolean): Boolean {
        if (enabled && !ClassReminder.hasDndPolicyAccess(appCtx)) {
            ClassReminder.openDndPolicySettings(appCtx)
            return false
        }
        ClassReminder.setAutoDndEnabled(appCtx, enabled)
        _state.update { it.copy(autoDnd = enabled) }
        return true
    }

    // ---------------------------------------------------------------- WebDAV 云端备份
    fun saveWebDavConfig(url: String, user: String, pass: String, path: String) {
        val cleanUrl = url.trim()
        val cleanUser = user.trim()
        val cleanPath = path.trim().ifBlank { WebDavConfig.DEFAULT_REMOTE_PATH }
        prefs.edit()
            .putString("webdavUrl", cleanUrl)
            .putString("webdavUser", cleanUser)
            .putString("webdavPath", cleanPath)
            .apply()
        if (pass.isEmpty()) secure.remove("webdav_pass") else secure.putString("webdav_pass", pass)
        _state.update {
            it.copy(
                webdavUrl = cleanUrl,
                webdavUser = cleanUser,
                webdavPass = pass,
                webdavPath = cleanPath,
            )
        }
    }

    suspend fun uploadBackupToWebDav(): Result<String> {
        val s = _state.value
        val cfg = WebDavConfig(s.webdavUrl, s.webdavUser, s.webdavPass, s.webdavPath)
        val payload = exportBackupJson()
        return withContext(Dispatchers.IO) { WebDavBackupClient.uploadBackup(cfg, payload) }
    }

    suspend fun restoreBackupFromWebDav(): Result<String> {
        val s = _state.value
        val cfg = WebDavConfig(s.webdavUrl, s.webdavUser, s.webdavPass, s.webdavPath)
        val raw = withContext(Dispatchers.IO) { WebDavBackupClient.downloadBackup(cfg) }
            .getOrElse { return Result.failure(it) }
        return importBackupJson(raw)
    }

    // ---------------------------------------------------------------- 本地 JSON 换机备份与恢复
    fun exportBackupJson(): String {
        val s = _state.value
        val payload = BackupPayload(
            schemaVersion = LocalBackupManager.SCHEMA_VERSION,
            exportedAtMillis = System.currentTimeMillis(),
            periods = s.periods,
            termStartOverride = s.termStartOverride,
            customCourses = customCourses,
            courseOverrides = courseOverrides,
            skippedClassKeys = s.skippedClassKeys,
            deadlines = s.deadlines,
            utilityRecords = s.utilityRecords,
            focusSessions = s.focusSessions,
            savedBooks = s.savedBooks,
            librarySearchHistory = s.librarySearchHistory,
            dateRemaps = s.dateRemaps,
        )
        return LocalBackupManager.exportJson(payload)
    }

    fun importBackupJson(raw: String): Result<String> {
        val parsed = LocalBackupManager.importJson(raw)
        val p = parsed.getOrElse { return Result.failure(it) }
        prefs.edit()
            .putString("periods", PeriodTimes.encode(p.periods))
            .apply()
        if (p.termStartOverride == null) {
            prefs.edit().remove("termStartOverride").apply()
        } else {
            prefs.edit().putString("termStartOverride", p.termStartOverride.toString()).apply()
        }
        customCourses = p.customCourses
        saveCustomCourses(customCourses)
        courseOverrides = p.courseOverrides
        saveOverrides(courseOverrides)
        prefs.edit().putStringSet("skippedClassKeys", p.skippedClassKeys).apply()
        DeadlineStore.saveToPrefs(prefs, p.deadlines)
        DateRemapStore.saveToPrefs(prefs, p.dateRemaps)
        saveUtilityRecords(p.utilityRecords)
        FocusAnalyzer.saveToPrefs(prefs, p.focusSessions)
        saveBooksList(p.savedBooks)
        saveStringList("librarySearchHistory", p.librarySearchHistory)

        _state.update {
            it.copy(
                periods = p.periods,
                termStartOverride = p.termStartOverride,
                overriddenCourseIds = courseOverrides.keys.toSet(),
                skippedClassKeys = p.skippedClassKeys,
                dateRemaps = p.dateRemaps,
                deadlines = p.deadlines,
                utilityRecords = p.utilityRecords,
                focusSessions = p.focusSessions,
                savedBooks = p.savedBooks,
                librarySearchHistory = p.librarySearchHistory,
            )
        }
        reapplyScheduleWithCustom()
        return Result.success(
            "已恢复：${p.customCourses.size} 门自定义课 · ${p.deadlines.size} 条 DDL · ${p.dateRemaps.size} 条调休 · ${p.savedBooks.size} 本收藏",
        )
    }

    // ---------------------------------------------------------------- 偏好设置
    fun setThemeSetting(setting: ThemeSetting) {
        prefs.edit().putString("themeSetting", setting.name).apply()
        _state.update { it.copy(themeSetting = setting) }
    }

    fun setVisualStyle(style: VisualStyle) {
        prefs.edit().putString("visualStyle", style.name).apply()
        _state.update { it.copy(visualStyle = style) }
    }

    fun setBlurTier(tier: Int) {
        val clean = tier.coerceIn(0, 2)
        prefs.edit().putInt("blurTier", clean).apply()
        _state.update { it.copy(blurTier = clean) }
    }

    fun setPeriod(index: Int, start: String, end: String) {
        val list = _state.value.periods.toMutableList()
        if (index !in list.indices) return
        list[index] = start to end
        prefs.edit().putString("periods", PeriodTimes.encode(list)).apply()
        _state.update { it.copy(periods = list) }
        val sch = _state.value.schedule
        val t = _state.value.activeTerm
        if (sch != null && t != null) pushWidgetSnapshot(sch, t)
    }

    fun resetPeriods() {
        prefs.edit().remove("periods").apply()
        _state.update { it.copy(periods = PeriodTimes.defaults) }
        val sch = _state.value.schedule
        val t = _state.value.activeTerm
        if (sch != null && t != null) pushWidgetSnapshot(sch, t)
    }

    fun setTermStartOverride(date: LocalDate?) {
        if (date == null) {
            prefs.edit().remove("termStartOverride").apply()
        } else {
            prefs.edit().putString("termStartOverride", date.toString()).apply()
        }
        _state.update { it.copy(termStartOverride = date) }
        val sch = _state.value.schedule
        val t = _state.value.activeTerm
        if (sch != null && t != null) {
            val refreshed = applyCalendarAndCustom(sch.copy(courses = sch.courses.filterNot { it.isCustom }), t)
            _state.update { it.copy(schedule = refreshed) }
            pushWidgetSnapshot(refreshed, t)
        }
    }

    fun setClassRemind(enabled: Boolean) {
        prefs.edit().putBoolean("classRemind", enabled).apply()
        _state.update { it.copy(classRemind = enabled) }
        ClassReminder.setEnabled(appCtx, enabled)
    }

    fun clearCache() {
        cache.clearAll()
        val cur = _state.value.activeTerm
        _state.update {
            it.copy(
                scheduleAtMillis = null,
                examAtMillis = null,
                gradeAtByTerm = emptyMap(),
            )
        }
        if (_state.value.loggedIn && cur != null) {
            scope.launch { refreshAll(force = true, term = cur) }
        }
    }

    // ---------------------------------------------------------------- 校园网操作
    fun updateWifiConfig(
        ssid: String = _state.value.wifiSsid,
        user: String = _state.value.wifiUser,
        pass: String = _state.value.wifiPass,
        host: String = _state.value.wifiHost,
        port: String = _state.value.wifiPort,
        acId: String = _state.value.wifiAcId,
        autoDiscover: Boolean = _state.value.wifiAutoDiscover,
    ) {
        wifiCfg.ssid = ssid.trim()
        wifiCfg.user = user.trim()
        wifiCfg.pass = pass
        wifiCfg.host = host.trim().ifEmpty { AuthConfig.DEFAULT_HOST }
        wifiCfg.port = port.trim().ifEmpty { AuthConfig.DEFAULT_PORT }
        wifiCfg.acId = acId.trim().ifEmpty { AuthConfig.DEFAULT_AC_ID }
        wifiCfg.autoDiscover = autoDiscover

        _state.update {
            it.copy(
                wifiSsid = wifiCfg.ssid,
                wifiUser = wifiCfg.user,
                wifiPass = pass,
                wifiHost = wifiCfg.host,
                wifiPort = wifiCfg.port,
                wifiAcId = wifiCfg.acId,
                wifiAutoDiscover = autoDiscover,
            )
        }
    }

    fun setWifiAutoAuth(enabled: Boolean): Pair<Boolean, String?> {
        if (enabled && (_state.value.wifiUser.isBlank() || _state.value.wifiPass.isBlank())) {
            return false to "请先填写校园网账号和密码，再开启自动认证"
        }
        updateWifiConfig()
        wifiCfg.enabled = enabled
        _state.update { it.copy(wifiAutoAuth = enabled) }
        if (enabled) {
            WifiAuthService.start(appCtx)
        } else {
            WifiAuthService.stop(appCtx)
        }
        return true to null
    }

    suspend fun detectWifiGateway(): PortalProbe.Gateway? = withContext(Dispatchers.IO) {
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = PortalProbe.wifiNetwork(cm)
        val gw = PortalProbe.discover(
            cm = cm,
            network = net,
            fallbackHost = wifiCfg.host,
            fallbackPort = wifiCfg.port,
            fallbackAcId = wifiCfg.acId,
        )
        wifiCfg.host = gw.host
        wifiCfg.port = gw.port
        gw.acId?.let { wifiCfg.acId = it }
        _state.update {
            it.copy(
                wifiHost = gw.host,
                wifiPort = gw.port,
                wifiAcId = gw.acId ?: it.wifiAcId,
            )
        }
        gw
    }

    suspend fun authWifiNow(): SrunAuth.Result = withContext(Dispatchers.IO) {
        updateWifiConfig()
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = PortalProbe.wifiNetwork(cm)
        val gw = if (wifiCfg.autoDiscover) {
            PortalProbe.discover(cm, net, wifiCfg.host, wifiCfg.port, wifiCfg.acId)
        } else {
            PortalProbe.Gateway(wifiCfg.host, wifiCfg.port, wifiCfg.acId)
        }
        if (wifiCfg.autoDiscover) {
            wifiCfg.host = gw.host
            wifiCfg.port = gw.port
            gw.acId?.let { wifiCfg.acId = it }
            _state.update {
                it.copy(
                    wifiHost = gw.host,
                    wifiPort = gw.port,
                    wifiAcId = gw.acId ?: it.wifiAcId,
                )
            }
        }
        SrunAuth.login(
            host = gw.host,
            port = gw.port,
            acId = gw.acId ?: wifiCfg.acId,
            user = wifiCfg.user,
            pass = wifiCfg.pass,
            network = net,
        )
    }

    fun getPortalUrl(): String = PortalProbe.portalPage(
        PortalProbe.Gateway(wifiCfg.host, wifiCfg.port, wifiCfg.acId),
    )

    fun isBatteryOptimized(): Boolean {
        val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return !pm.isIgnoringBatteryOptimizations(appCtx.packageName)
    }

    fun openBatteryOptimizationSettings(activityContext: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${appCtx.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activityContext.startActivity(intent)
        }
    }

    // ---------------------------------------------------------------- 内部辅助
    private fun hydrateFromCache(term: Term) {
        val schEntry = cache.get("schedule", term.key)
        val exEntry = cache.get("exam", term.key)
        val grEntry = cache.get("grade", term.key)
        val termsEntry = cache.get("terms", "all")

        var parsedSch: ScheduleData? = null
        if (schEntry != null) {
            runCatching {
                parsedSch = applyCalendarAndCustom(
                    ZfApi.parseSchedule(schEntry.raw, xnm = term.xnm, xqm = term.xqm),
                    term,
                )
            }
        }

        val parsedExams = if (exEntry != null) {
            runCatching { ZfApi.parseExams(exEntry.raw).sortedWith(examComparator) }.getOrDefault(emptyList())
        } else emptyList()

        val parsedGrades = if (grEntry != null) {
            runCatching {
                ZfApi.parseGrades(grEntry.raw, termKey = term.key, termLabel = term.displayLabel)
            }.getOrDefault(emptyList())
        } else emptyList()

        val parsedTerms = if (termsEntry != null) {
            runCatching {
                val arr = JSONArray(termsEntry.raw)
                List(arr.length()) { i -> Term.fromJson(arr.getJSONObject(i)) }
            }.getOrDefault(emptyList())
        } else emptyList()

        _state.update { s ->
            val newGradesMap = if (parsedGrades.isNotEmpty()) s.gradesByTerm + (term.key to parsedGrades) else s.gradesByTerm
            val newGradeAt = if (grEntry != null) s.gradeAtByTerm + (term.key to grEntry.atMillis) else s.gradeAtByTerm
            s.copy(
                schedule = parsedSch ?: s.schedule,
                studentName = parsedSch?.student?.name ?: s.studentName,
                exams = parsedExams,
                grades = parsedGrades,
                gradesByTerm = newGradesMap,
                terms = parsedTerms.ifEmpty { s.terms },
                scheduleAtMillis = schEntry?.atMillis,
                examAtMillis = exEntry?.atMillis,
                gradeAtByTerm = newGradeAt,
            )
        }
        parsedSch?.let { pushWidgetSnapshot(it, term) }
    }

    private fun applyCalendarAndCustom(rawData: ScheduleData, term: Term): ScheduleData {
        val isCurrent = term.key == TermCalendar.currentTerm().key
        val override = _state.value.termStartOverride
        val week = if (isCurrent) TermCalendar.weekOf(term, override = override) else null
        val (start, totalWeeks) = TermCalendar.startOf(term, override = override)
        rawSyncedCourses = rawData.courses.filterNot { it.isCustom }
        val merged = rawSyncedCourses.map { courseOverrides[it.id]?.applyTo(it) ?: it } + customCourses
        return rawData.copy(
            student = rawData.student.copy(
                currentWeek = week,
                totalWeeks = totalWeeks,
                termName = term.displayLabel,
                termStart = start.toString(),
            ),
            courses = merged,
            term = term,
        )
    }

    private fun applyGrades(term: Term, list: List<GradeItem>, atMillis: Long) {
        _state.update { s ->
            val map = s.gradesByTerm + (term.key to list)
            val atMap = s.gradeAtByTerm + (term.key to atMillis)
            s.copy(
                gradesByTerm = map,
                gradeAtByTerm = atMap,
                grades = if (term.key == s.activeTerm?.key) list else s.grades,
            )
        }
    }

    private fun maybeNotifyNewGrades(term: Term, list: List<GradeItem>) {
        if (term.key != _state.value.activeTerm?.key || list.isEmpty()) return
        val seenKey = "gradeSeen::${term.key}"
        val seen = prefs.getStringSet(seenKey, null)
        val nowSet = list.map { "${it.name}|${it.score.orEmpty()}" }.toSet()
        if (seen == null) {
            prefs.edit().putStringSet(seenKey, nowSet).apply()
            return
        }
        val fresh = nowSet - seen
        if (fresh.isNotEmpty()) {
            val first = fresh.first().split('|')
            val name = first.firstOrNull().orEmpty()
            val score = first.getOrNull(1).orEmpty()
            val title = if (fresh.size == 1) "出分了：$name $score" else "新增 ${fresh.size} 门成绩"
            val text = if (fresh.size == 1) {
                "${term.displayLabel} · 点击查看详情"
            } else {
                fresh.take(3).joinToString("、") { it.substringBefore('|') }
            }
            ClassReminder.notifyGrade(appCtx, title, text)
            prefs.edit().putStringSet(seenKey, nowSet).apply()
        }
    }

    private fun pushWidgetSnapshot(data: ScheduleData, term: Term) {
        if (term.key != TermCalendar.currentTerm().key) return
        val (start, _) = TermCalendar.startOf(term, override = _state.value.termStartOverride)
        WidgetData.saveSnapshot(
            ctx = appCtx,
            student = data.student.name.orEmpty(),
            term = data.student.termName ?: term.displayLabel,
            termStartYmd = start.toString(),
            periods = _state.value.periods,
            courses = data.courses,
            skippedKeys = _state.value.skippedClassKeys,
            remaps = _state.value.dateRemaps.associate { it.dateYmd to it.targetDayOfWeek },
        )
        WidgetData.saveCampusExtras(
            ctx = appCtx,
            deadlines = _state.value.deadlines,
            utility = WanxiaoUtilityClient.analyze(_state.value.utilityRecords),
        )
        WidgetRenderer.updateAll(appCtx)
        ClassReminder.reschedule(appCtx)
    }

    private fun handleZfError(e: ZfException) {
        if (e.code == "bad_credentials") secure.remove("zf_credentials")
        if (e.code == "bad_credentials" || (e.code == "session" && savedCredentials() == null)) {
            session.close()
            session = newSession()
            secure.remove("zf_cookies")
            val message = if (e.code == "bad_credentials") "教务账号或密码已失效，请重新登录" else e.message
            _state.update { it.copy(loggedIn = false, loading = false, gradeLoading = false, error = message) }
        } else {
            _state.update { it.copy(loading = false, error = e.message, offline = it.schedule != null) }
        }
    }

    private fun restoreCookies(): Boolean {
        val raw = secure.getString("zf_cookies") ?: return false
        return runCatching {
            val obj = JSONObject(raw)
            val map = buildMap {
                for (k in obj.keys()) put(k, obj.getString(k))
            }
            if (map.isEmpty()) return false
            session.http.restoreCookies(map)
            true
        }.getOrDefault(false)
    }

    private fun persistCookies(http: ZfHttp) {
        val obj = JSONObject()
        for ((k, v) in http.cookies) obj.put(k, v)
        secure.putEncrypted("zf_cookies", obj.toString())
    }

    private fun loadSavedTerm(): Term? {
        val raw = prefs.getString("activeTerm", null) ?: return null
        val p = raw.split('-')
        if (p.size != 2) return null
        return Term(xnm = p[0], xqm = p[1])
    }

    private fun loadCustomCourses(): List<Course> {
        val raw = prefs.getString("customCourses", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    Course.fromCustomJson(arr.getJSONObject(i))?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveCustomCourses(list: List<Course>) {
        val arr = JSONArray().apply { list.forEach { put(it.toCustomJson()) } }
        prefs.edit().putString("customCourses", arr.toString()).apply()
    }

    private fun loadOverrides(): Map<String, CourseOverride> {
        val raw = prefs.getString("courseOverrides", null) ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            buildMap {
                for (i in 0 until arr.length()) {
                    CourseOverride.fromJson(arr.getJSONObject(i))?.let { put(it.courseId, it) }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun saveOverrides(map: Map<String, CourseOverride>) {
        val arr = JSONArray().apply { map.values.forEach { put(it.toJson()) } }
        prefs.edit().putString("courseOverrides", arr.toString()).apply()
    }

    private fun loadUtilityRecords(): List<UtilityMeterRecord> {
        val raw = prefs.getString("utilityRecords", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    UtilityMeterRecord.fromJson(arr.getJSONObject(i))?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveUtilityRecords(list: List<UtilityMeterRecord>) {
        val arr = JSONArray().apply { list.forEach { put(it.toJson()) } }
        prefs.edit().putString("utilityRecords", arr.toString()).apply()
    }

    private fun loadStringList(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optString(i, "").takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveStringList(key: String, list: List<String>) {
        prefs.edit().putString(key, JSONArray(list).toString()).apply()
    }

    private fun loadSavedBooks(): List<CatalogBook> {
        val raw = prefs.getString("savedLibraryBooks", null) ?: return emptyList()
        return runCatching { LocalBackupManager.decodeBooks(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    private fun saveBooksList(list: List<CatalogBook>) {
        prefs.edit().putString("savedLibraryBooks", LocalBackupManager.encodeBooks(list).toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "haut_box_prefs_v2"
        private const val SECURE_PREFS = "haut_box_secure_v2"

        private val examComparator = Comparator<ExamItem> { a, b ->
            when {
                a.startAtMillis == null && b.startAtMillis == null -> 0
                a.startAtMillis == null -> 1
                b.startAtMillis == null -> -1
                else -> a.startAtMillis.compareTo(b.startAtMillis)
            }
        }

        fun ttlOf(slot: String, isActiveTerm: Boolean = true): Long = when (slot) {
            "schedule", "exam" -> TimeUnit.HOURS.toMillis(12)
            "terms" -> TimeUnit.DAYS.toMillis(7)
            "grade" -> {
                if (!isActiveTerm) {
                    TimeUnit.DAYS.toMillis(7)
                } else {
                    val m = LocalDate.now().monthValue
                    if (m == 1 || m == 6 || m == 7) TimeUnit.MINUTES.toMillis(30)
                    else TimeUnit.HOURS.toMillis(3)
                }
            }
            else -> TimeUnit.HOURS.toMillis(6)
        }

        fun ageText(atMillis: Long?): String {
            if (atMillis == null) return "尚未同步"
            val at = LocalDateTime.ofInstant(Instant.ofEpochMilli(atMillis), ZoneId.systemDefault())
            val today = LocalDate.now()
            val d = at.toLocalDate()
            val hm = "%02d:%02d".format(at.hour, at.minute)
            return when {
                d == today -> "数据截至 今天 $hm"
                d == today.minusDays(1) -> "数据截至 昨天 $hm"
                else -> "数据截至 ${at.monthValue}-${at.dayOfMonth} $hm"
            }
        }
    }
}
