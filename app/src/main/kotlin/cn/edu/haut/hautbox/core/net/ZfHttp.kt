package cn.edu.haut.hautbox.core.net

import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.SSLException

class ZfException(
    override val message: String,
    val code: String? = null,
) : Exception(message)

data class ZfResponse(
    val status: Int,
    val body: String,
    val finalPath: String,
    val headers: Map<String, List<String>>,
) {
    val isJson: Boolean
        get() {
            val t = body.trimStart()
            return t.startsWith("{") || t.startsWith("[")
        }
}

/**
 * 极简正方教务 HTTP 客户端（基于 HttpURLConnection，零三方网络库依赖）。
 *
 * 关键特性：
 * - 手动维护 Cookie（JSESSIONID / route），支持序列化恢复与清空
 * - 禁用 HttpURLConnection 自动重定向，手动跟踪每一跳 302 以捕获中间跳 Set-Cookie
 * - 默认指向 HAUT 公网教务 `https://jwglxt.haut.edu.cn/jwglxt`，测试可注入本地 Mock 地址
 */
class ZfHttp(
    private val base: String = DEFAULT_BASE,
    private val contextPath: String = DEFAULT_CONTEXT,
) {
    private val cookieJar = ConcurrentHashMap<String, String>()

    val cookies: Map<String, String>
        get() = cookieJar.toMap()

    fun restoreCookies(saved: Map<String, String>) {
        cookieJar.clear()
        cookieJar.putAll(saved)
    }

    fun clearCookies() {
        cookieJar.clear()
    }

    fun buildUrl(path: String, query: Map<String, String>? = null): URL {
        val baseClean = base.trimEnd('/')
        val ctxClean = if (contextPath.isEmpty()) "" else "/${contextPath.trim('/')}"
        val pathClean = if (path.startsWith("/")) path else "/$path"
        val qs = if (query.isNullOrEmpty()) {
            ""
        } else {
            query.entries.joinToString("&", prefix = "?") { (k, v) -> "${enc(k)}=${enc(v)}" }
        }
        return URL("$baseClean$ctxClean$pathClean$qs")
    }

    fun get(
        path: String,
        query: Map<String, String>? = null,
        ajax: Boolean = false,
        followRedirects: Boolean = true,
    ): ZfResponse = send("GET", path, query = query, ajax = ajax, followRedirects = followRedirects)

    fun postForm(
        path: String,
        form: Map<String, String>,
        query: Map<String, String>? = null,
        ajax: Boolean = true,
        followRedirects: Boolean = true,
    ): ZfResponse = send("POST", path, query = query, form = form, ajax = ajax, followRedirects = followRedirects)

    private fun send(
        method: String,
        path: String,
        query: Map<String, String>? = null,
        form: Map<String, String>? = null,
        ajax: Boolean = false,
        followRedirects: Boolean = true,
    ): ZfResponse {
        var currentUrl = buildUrl(path, query)
        var currentMethod = method
        var currentForm = form
        var hops = 0

        while (true) {
            var conn: HttpURLConnection? = null
            try {
                conn = (currentUrl.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = currentMethod
                    connectTimeout = 15_000
                    readTimeout = 25_000
                    useCaches = false
                    setRequestProperty("User-Agent", MOBILE_UA)
                    setRequestProperty(
                        "Accept",
                        if (ajax) "application/json, text/javascript, */*; q=0.01"
                        else "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                    )
                    setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
                    setRequestProperty("Referer", buildUrl("/xtgl/login_slogin.html").toString())
                    if (ajax) {
                        setRequestProperty("X-Requested-With", "XMLHttpRequest")
                    }
                    if (cookieJar.isNotEmpty()) {
                        setRequestProperty(
                            "Cookie",
                            cookieJar.entries.joinToString("; ") { "${it.key}=${it.value}" },
                        )
                    }
                }

                if (currentMethod == "POST" && currentForm != null) {
                    val encoded = currentForm.entries.joinToString("&") { (k, v) ->
                        "${enc(k)}=${enc(v)}"
                    }
                    val bytes = encoded.toByteArray(Charsets.UTF_8)
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                    conn.setFixedLengthStreamingMode(bytes.size)
                    conn.outputStream.use { it.write(bytes) }
                }

                val status = conn.responseCode
                absorbCookies(conn)

                val location = conn.getHeaderField("Location")
                if (followRedirects && status in 300..399 && !location.isNullOrBlank() && hops < 5) {
                    currentUrl = URL(currentUrl, location)
                    currentMethod = "GET"
                    currentForm = null
                    hops++
                    conn.disconnect()
                    continue
                }

                val stream = if (status in 200..399) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                val headerMap = conn.headerFields
                    .filterKeys { it != null }
                    .mapKeys { it.key!! }

                return ZfResponse(
                    status = status,
                    body = body,
                    finalPath = currentUrl.toString(),
                    headers = headerMap,
                )
            } catch (e: ZfException) {
                throw e
            } catch (e: SocketTimeoutException) {
                throw ZfException("教务系统响应超时，请稍后重试", code = "timeout")
            } catch (e: SSLException) {
                throw ZfException("HTTPS 握手失败，可能是校园网未认证劫持，请先完成校园网登录", code = "ssl")
            } catch (e: IOException) {
                throw ZfException("连不上教务系统，请检查网络或校园网连接（${e.message ?: "IO"}）", code = "network")
            } finally {
                conn?.disconnect()
            }
        }
    }

    private fun absorbCookies(conn: HttpURLConnection) {
        for ((key, values) in conn.headerFields) {
            if (!key.equals("Set-Cookie", ignoreCase = true)) continue
            for (raw in values) {
                val pair = raw.substringBefore(';').trim()
                val eq = pair.indexOf('=')
                if (eq <= 0) continue
                val name = pair.substring(0, eq).trim()
                val value = pair.substring(eq + 1).trim()
                if (value.isEmpty() || raw.contains("Max-Age=0", ignoreCase = true)) {
                    cookieJar.remove(name)
                } else {
                    cookieJar[name] = value
                }
            }
        }
    }

    companion object {
        const val DEFAULT_BASE = "https://jwglxt.haut.edu.cn"
        const val DEFAULT_CONTEXT = "/jwglxt"
        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
    }
}
