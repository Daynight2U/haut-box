package cn.edu.haut.hautbox.data.campus

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseMirror(
    val id: String,
    val label: String,
    val prefix: String,
)

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val notes: String,
    val htmlUrl: String,
    val apkDirectUrl: String?,
    val apkSizeBytes: Long?,
    val hasUpdate: Boolean,
) {
    fun mirroredApkUrl(mirror: ReleaseMirror): String? {
        val raw = apkDirectUrl ?: return null
        return if (mirror.prefix.isEmpty()) raw else mirror.prefix + raw
    }
}

/**
 * 应用内 GitHub Release 检查更新（零三方依赖，内置国内直连镜像下载加速）。
 */
object AppUpdateChecker {

    const val REPO = "Daynight2U/haut-box"
    const val RELEASES_PAGE = "https://github.com/$REPO/releases"
    private const val GITHUB_API = "https://api.github.com/repos/$REPO/releases/latest"

    /** 国内常用 GitHub 文件加速镜像 + 原链回退 */
    val DOWNLOAD_MIRRORS: List<ReleaseMirror> = listOf(
        ReleaseMirror("ghfast", "国内高速直连 (ghfast)", "https://ghfast.top/"),
        ReleaseMirror("ghproxy", "备用加速节点 (gh-proxy)", "https://gh-proxy.com/"),
        ReleaseMirror("direct", "GitHub 原链", ""),
    )

    fun compareVersions(current: String, remote: String): Int {
        val a = parseVersionParts(current)
        val b = parseVersionParts(remote)
        val len = maxOf(a.size, b.size)
        for (i in 0 until len) {
            val va = a.getOrElse(i) { 0 }
            val vb = b.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    private fun parseVersionParts(raw: String): List<Int> =
        raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .split('.')
            .map { it.filter { ch -> ch.isDigit() }.toIntOrNull() ?: 0 }

    fun parseReleaseJson(rawJson: String, currentVersion: String): AppReleaseInfo {
        val root = JSONObject(rawJson)
        val tag = root.optString("tag_name", "").trim()
        require(tag.isNotEmpty()) { "未找到有效版本标签" }
        val cleanVer = tag.removePrefix("v").removePrefix("V")
        val title = root.optString("name", "").ifBlank { "HAUT BOX $tag" }
        val notes = root.optString("body", "").trim().ifBlank { "常规功能优化与问题修复。" }
        val htmlUrl = root.optString("html_url", RELEASES_PAGE).ifBlank { RELEASES_PAGE }

        var apkUrl: String? = null
        var apkSize: Long? = null
        val assets = root.optJSONArray("assets") ?: JSONArray()
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            val name = a.optString("name", "")
            val dl = a.optString("browser_download_url", "")
            if (name.endsWith(".apk", ignoreCase = true) && dl.isNotBlank()) {
                apkUrl = dl
                apkSize = a.optLong("size", -1L).takeIf { it > 0L }
                if (name.contains("universal", ignoreCase = true)) break
            }
        }

        val hasUpdate = compareVersions(currentVersion, cleanVer) < 0
        return AppReleaseInfo(
            tagName = tag,
            versionName = cleanVer,
            title = title,
            notes = notes,
            htmlUrl = htmlUrl,
            apkDirectUrl = apkUrl,
            apkSizeBytes = apkSize,
            hasUpdate = hasUpdate,
        )
    }

    fun checkLatest(currentVersion: String): Result<AppReleaseInfo> {
        val endpoints = listOf(
            GITHUB_API,
            "https://ghfast.top/$GITHUB_API",
            "https://gh-proxy.com/$GITHUB_API",
        )
        var lastError: Throwable? = null
        for (ep in endpoints) {
            val attempt = runCatching {
                val raw = httpGet(ep)
                parseReleaseJson(raw, currentVersion)
            }
            if (attempt.isSuccess) return attempt
            lastError = attempt.exceptionOrNull()
        }
        return Result.failure(lastError ?: IllegalStateException("暂时无法连接更新服务器，请稍后再试"))
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "HAUT-BOX-Android")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
