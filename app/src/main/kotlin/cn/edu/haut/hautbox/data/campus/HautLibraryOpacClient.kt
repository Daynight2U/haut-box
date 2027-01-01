package cn.edu.haut.hautbox.data.campus

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.zip.GZIPInputStream
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLSocket

enum class LibrarySearchField(
    val fieldCode: String,
    val operator: String,
    val label: String,
    val placeholder: String,
) {
    ALL("all", "*", "全部", "书名、作者、ISBN 或索书号"),
    TITLE("titles", "*", "书名", "输入图书正题名或副题名"),
    AUTHOR("authors", "*", "作者", "输入著者或编者姓名"),
    ISBN("isbns", "=", "ISBN", "输入 ISBN（如 9787115576668）"),
    CALL_NO("callno", "<=", "索书号", "输入索书号前缀（如 TP311）"),
}

data class BookHolding(
    val location: String,
    val callNo: String,
    val barcode: String,
    val status: String,
    val isAvailable: Boolean,
)

data class CatalogBook(
    val bibId: String,
    val title: String,
    val author: String,
    val publisher: String,
    val pubYear: String,
    val callNo: String,
    val isbn: String,
    val availableCount: Int,
    val totalCount: Int,
    val docType: String = "图书",
    val summary: String = "",
    val inlineHoldings: List<BookHolding> = emptyList(),
) {
    val bibliography: String
        get() = listOfNotNull(
            author.takeIf { it.isNotBlank() },
            publisher.takeIf { it.isNotBlank() },
            pubYear.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
}

data class LibraryHomeOverview(
    val hotKeywords: List<String>,
    val hotBooks: List<CatalogBook>,
    val isDemoFallback: Boolean = false,
)

data class LibrarySearchResult(
    val keyword: String,
    val field: LibrarySearchField,
    val totalCount: Int,
    val books: List<CatalogBook>,
)

class LibraryAuthRequired : IOException("学校要求统一身份认证，请打开馆藏页完成认证。")

/** 仅用于学校馆藏接口，认证会话由应用内学校网页管理。 */
interface LibraryWebSession {
    val userAgent: String? get() = null
    fun cookiesFor(url: String): String?
    fun acceptCookie(url: String, cookie: String)
}

object HautLibraryOpacClient {

    const val OPAC_WEB_URL = "https://libspace.haut.edu.cn/mspace/searchList"
    private const val OPAC_HOST = "libspace.haut.edu.cn"
    private const val OPAC_BASE = "https://$OPAC_HOST/meta-local/opac"
    internal const val SEARCH_URL = "$OPAC_BASE/search/"
    private const val UA =
        "Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    // 学校移动馆藏使用同一组请求头标识检索入口，系统 HTTPS 与直连保持一致。
    internal val mobileHeaders = mapOf(
        "User-Agent" to UA,
        "Accept" to "application/json, text/plain, */*",
        "Origin" to "https://$OPAC_HOST",
        "Referer" to OPAC_WEB_URL,
        "X-Hw-Lang" to "chi",
        "X-Hw-explorer" to "m",
    )

    const val WEB_VPN = "https://dh.haut.edu.cn/"

    fun webSearchUrl(keyword: String, field: LibrarySearchField): String {
        val clean = normalizeKeyword(keyword, field)
        if (clean.isEmpty()) return "https://$OPAC_HOST/mspace/index"
        val type = if (field == LibrarySearchField.ALL) "keyword" else field.fieldCode
        val match = when (field) {
            LibrarySearchField.ISBN -> "完全匹配"
            LibrarySearchField.CALL_NO -> "前方匹配"
            else -> "任意匹配"
        }
        fun encode(value: String) = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
        return "$OPAC_WEB_URL?strSearchType=$type&strText=${encode(clean)}&optr=${encode(match)}"
    }

    internal fun checkedResponse(raw: String): String {
        val text = raw.trimStart { it.isWhitespace() || it == '\uFEFF' }
        if (text.startsWith("{")) return text
        if (text.contains("统一认证") || text.contains("统一身份认证") ||
            text.contains("authserver/login", true) || text.contains("/cas/login", true)) {
            throw LibraryAuthRequired()
        }
        throw IOException("图书馆返回了非 JSON 网页，请打开馆藏页查看。")
    }

    val defaultKeywords = listOf(
        "数据结构", "高等数学", "Python", "操作系统",
        "人工智能", "算法导论", "粮食储藏", "机械设计",
    )

    fun normalizeKeyword(raw: String, field: LibrarySearchField): String {
        var text = raw.trim()
        if (text.length >= 3 && text.startsWith("《") && text.endsWith("》")) {
            text = text.substring(1, text.length - 1).trim()
        }
        return when (field) {
            LibrarySearchField.ISBN -> text
                .replace(Regex("""^(?:ISBN|isbn)\s*[:：]?\s*"""), "")
                .replace(Regex("""\s+"""), "")
            LibrarySearchField.CALL_NO -> text
                .replace(Regex("""^(?:索书号|分类号)\s*[:：]?\s*"""), "")
                .trim()
                .uppercase(Locale.ROOT)
            else -> text.replace(Regex("""\s+"""), " ").trim()
        }.take(80)
    }

    fun buildSearchPayload(
        keyword: String,
        field: LibrarySearchField,
        page: Int = 1,
        pageSize: Int = 20,
    ): String {
        val queryItem = JSONObject()
            .put("logic", 0)
            .put("field", field.fieldCode)
            .put("values", JSONArray().put(keyword))
            .put("operator", field.operator)

        return JSONObject()
            .put("page", page)
            .put("pageSize", pageSize)
            .put("indexName", "idx.opac")
            .put("sortField", "relevance")
            .put("sortType", "desc")
            .put("collapseField", "groupId")
            .put("queryFieldList", JSONArray().put(queryItem))
            .put("filterFieldList", JSONArray())
            .toString()
    }

    fun fetchHomeOverview(session: LibraryWebSession? = null): LibraryHomeOverview {
        val trends = runCatching {
            parseTopSearchTrends(httpGet("$OPAC_BASE/commend/top_search_trend?size=10&range=30", session))
        }.getOrDefault(emptyList())

        val hotBooks = runCatching {
            parseHotBooks(httpGet("$OPAC_BASE/commend/hot1?count=8", session))
        }.getOrDefault(emptyList())

        return if (hotBooks.isEmpty() && trends.isEmpty()) {
            LibraryHomeOverview(
                hotKeywords = defaultKeywords,
                hotBooks = demoBooks(),
                isDemoFallback = true,
            )
        } else {
            LibraryHomeOverview(
                hotKeywords = trends.ifEmpty { defaultKeywords },
                hotBooks = hotBooks.ifEmpty { demoBooks() },
                isDemoFallback = hotBooks.isEmpty(),
            )
        }
    }

    fun searchBooks(
        keyword: String,
        field: LibrarySearchField = LibrarySearchField.ALL,
        page: Int = 1,
        pageSize: Int = 20,
        session: LibraryWebSession? = null,
    ): Result<LibrarySearchResult> = runCatching {
        val clean = normalizeKeyword(keyword, field)
        require(clean.isNotEmpty()) { "请输入检索关键词" }

        var result = parseSearchResponse(
            rawJson = httpPostJson(SEARCH_URL, buildSearchPayload(clean, field, page, pageSize), session),
            keyword = clean,
            field = field,
        )
        if (page == 1 && result.books.isEmpty() && field != LibrarySearchField.ALL) {
            val fallbackKw = normalizeKeyword(keyword, LibrarySearchField.ALL)
            if (fallbackKw.isNotEmpty()) {
                result = parseSearchResponse(
                    rawJson = httpPostJson(SEARCH_URL, buildSearchPayload(fallbackKw, LibrarySearchField.ALL, 1, pageSize), session),
                    keyword = fallbackKw,
                    field = LibrarySearchField.ALL,
                )
            }
        }
        result
    }

    fun fetchHoldings(book: CatalogBook, session: LibraryWebSession? = null): Result<List<BookHolding>> = runCatching {
        val safeId = book.bibId.trim().replace(Regex("""[^A-Za-z0-9_-]"""), "")
        if (safeId.isEmpty() || safeId.startsWith("demo-")) {
            return@runCatching book.inlineHoldings
        }
        val raw = httpGet("$OPAC_BASE/bibs/${URLEncoder.encode(safeId, "UTF-8")}/holdings?isMobile=1&relateStat=1", session)
        parseHoldingsDetail(raw).ifEmpty { book.inlineHoldings }
    }

    fun parseTopSearchTrends(rawJson: String): List<String> {
        if (!rawJson.trimStart().startsWith("{")) return emptyList()
        val root = JSONObject(rawJson)
        if (root.optInt("code", -1) != 0) return emptyList()
        val arr = root.optJSONArray("data") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length().coerceAtMost(12)) {
                val word = arr.optJSONObject(i)?.optString("_1", "")?.trim().orEmpty()
                if (word.isNotEmpty() && word !in this) add(word)
            }
        }
    }

    fun parseHotBooks(rawJson: String): List<CatalogBook> {
        if (!rawJson.trimStart().startsWith("{")) return emptyList()
        val root = JSONObject(rawJson)
        if (root.optInt("code", -1) != 0) return emptyList()
        val arr = root.optJSONArray("data") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length().coerceAtMost(10)) {
                val item = arr.optJSONObject(i) ?: continue
                val title = stripHtml(item.optString("title", ""))
                if (title.isBlank()) continue
                val total = item.optInt("itemCount", 0)
                val avail = item.optInt("circCount", 0)
                add(
                    CatalogBook(
                        bibId = item.optString("bibId", "").trim(),
                        title = title,
                        author = stripHtml(item.optString("author", "")),
                        publisher = stripHtml(item.optString("publisher", "")),
                        pubYear = item.optString("pub_year", "").trim(),
                        callNo = item.optString("callno", "").trim(),
                        isbn = item.optString("isbn", "").trim(),
                        availableCount = avail,
                        totalCount = total,
                        summary = item.optInt("hotValue", 0).let { if (it > 0) "近期热门借阅 $it 次" else "馆藏精选推荐" },
                    ),
                )
            }
        }
    }

    fun parseSearchResponse(
        rawJson: String,
        keyword: String,
        field: LibrarySearchField,
    ): LibrarySearchResult {
        val root = try {
            JSONObject(checkedResponse(rawJson))
        } catch (_: org.json.JSONException) {
            throw IOException("图书馆返回的数据不完整，请重试。")
        }
        check(root.optInt("code", -1) == 0) {
            root.optString("msg", "").ifBlank { "馆藏检索服务繁忙，请稍后重试" }
        }
        val data = checkNotNull(root.optJSONObject("data")) { "馆藏响应缺少 data" }
        val total = data.optInt("total", 0)
        val arr = data.optJSONArray("dataList") ?: JSONArray()

        val books = buildList {
            for (i in 0 until arr.length().coerceAtMost(30)) {
                val item = arr.optJSONObject(i) ?: continue
                val title = stripHtml(item.optString("title", ""))
                if (title.isBlank()) continue

                val inlineHoldings = parseHoldingsValue(item.opt("holdings"))
                val callNoArr = item.optJSONArray("callno")
                val callNo = if (callNoArr != null && callNoArr.length() > 0) {
                    callNoArr.optString(0, "").trim()
                } else {
                    item.optString("callno", "").trim().takeIf { !it.startsWith("[") }.orEmpty()
                }.ifBlank { inlineHoldings.firstOrNull()?.callNo.orEmpty() }

                val itemCount = item.optInt("itemCount", inlineHoldings.size).coerceAtLeast(inlineHoldings.size)
                val circCount = item.optInt("circCount", -1).let {
                    if (it >= 0) it else inlineHoldings.count { h -> h.isAvailable }
                }

                add(
                    CatalogBook(
                        bibId = item.optString("bibId", "").trim(),
                        title = title,
                        author = stripHtml(item.optString("author", "")),
                        publisher = stripHtml(item.optString("publisher", "")),
                        pubYear = item.optString("pub_year", "").trim(),
                        callNo = callNo,
                        isbn = item.optString("isbn", "").trim(),
                        availableCount = circCount,
                        totalCount = itemCount,
                        docType = item.optString("docTypeDesc", "图书").ifBlank { "图书" },
                        summary = stripHtml(item.optString("abstract", "")),
                        inlineHoldings = inlineHoldings,
                    ),
                )
            }
        }
        return LibrarySearchResult(keyword = keyword, field = field, totalCount = total, books = books)
    }

    fun parseHoldingsDetail(rawJson: String): List<BookHolding> {
        if (!rawJson.trimStart().startsWith("{")) return emptyList()
        val root = JSONObject(rawJson)
        if (root.optInt("code", -1) != 0) return emptyList()
        val data = root.optJSONObject("data") ?: return emptyList()
        return parseHoldingsValue(data.opt("holdings"))
    }

    private fun parseHoldingsValue(raw: Any?): List<BookHolding> {
        val arr = when (raw) {
            is JSONArray -> raw
            is String -> {
                val trimmed = raw.trim()
                if (trimmed.startsWith("[")) runCatching { JSONArray(trimmed) }.getOrNull() else null
            }
            else -> null
        } ?: return emptyList()

        return buildList {
            for (i in 0 until arr.length()) {
                val h = arr.optJSONObject(i) ?: continue
                val loc = firstNonBlank(
                    h.optString("location", ""),
                    h.optString("locationName", ""),
                    h.optString("curLocationName", ""),
                ).ifBlank { "总馆" }
                val callNo = firstNonBlank(h.optString("callNo", ""), h.optString("callno", ""))
                val barcode = firstNonBlank(h.optString("barCode", ""), h.optString("barcode", ""), h.optString("propNo", ""))
                val rawStatus = firstNonBlank(
                    h.optString("status", ""),
                    h.optString("stateName", ""),
                    h.optString("circAttrName", ""),
                )
                val dueDate = h.optString("dueDate", "").trim().takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

                val hasItemsAvail = h.has("itemsAvailable") && !h.isNull("itemsAvailable")
                val hasState = h.has("state") && !h.isNull("state")
                val isAvailable = when {
                    hasItemsAvail -> h.optInt("itemsAvailable", 0) > 0
                    rawStatus.contains("借出") || rawStatus.contains("遗失") || rawStatus.contains("破损") -> false
                    rawStatus.contains("可借") || rawStatus.contains("在馆") || rawStatus.contains("在架") -> true
                    hasState -> h.optInt("state", 0) == 1
                    else -> false
                }
                val displayStatus = when {
                    rawStatus.isNotBlank() && !isAvailable && dueDate != null -> "$rawStatus · 应还 $dueDate"
                    rawStatus.isNotBlank() -> rawStatus
                    isAvailable -> "在馆可借"
                    dueDate != null -> "已借出 · 应还 $dueDate"
                    else -> "已借出"
                }
                add(
                    BookHolding(
                        location = loc,
                        callNo = callNo,
                        barcode = barcode,
                        status = displayStatus,
                        isAvailable = isAvailable,
                    ),
                )
            }
        }
    }

    private fun firstNonBlank(vararg values: String): String {
        for (v in values) {
            val s = v.trim()
            if (s.isNotEmpty() && !s.equals("null", ignoreCase = true)) return s
        }
        return ""
    }

    private fun stripHtml(s: String): String =
        s.replace(Regex("""<[^>]+>"""), "").replace(Regex("""\s+"""), " ").trim()

    private fun httpGet(urlStr: String, session: LibraryWebSession? = null): String =
        request("GET", urlStr, null, session)

    private fun httpPostJson(urlStr: String, body: String, session: LibraryWebSession?): String =
        request("POST", urlStr, body, session)

    private fun request(method: String, urlStr: String, jsonBody: String?, session: LibraryWebSession?): String {
        require(urlStr.startsWith("$OPAC_BASE/"))
        // 网页认证后使用系统 HTTPS 客户端，Cookie 只交给原始馆藏地址。
        if (session != null) return checkedResponse(standardHttp(method, urlStr, jsonBody, session))
        val direct = runCatching { checkedResponse(directIpv4Https(method, URL(urlStr), jsonBody)) }
        direct.getOrNull()?.let { return it }
        // 明确要求认证或 TLS 校验失败时不再发送第二个匿名请求。
        when (val failure = direct.exceptionOrNull()) {
            is LibraryAuthRequired -> throw failure
            is javax.net.ssl.SSLPeerUnverifiedException -> throw failure
            is javax.net.ssl.SSLHandshakeException -> throw failure
        }
        return checkedResponse(standardHttp(method, urlStr, jsonBody, null))
    }

    private fun directIpv4Https(method: String, parsed: URL, jsonBody: String?): String {
        val ipv4 = InetAddress.getAllByName(OPAC_HOST)
            .filterIsInstance<Inet4Address>()
            .firstOrNull()
            ?: throw IOException("未解析到 IPv4 地址")
        val port = if (parsed.port != -1) parsed.port else 443
        val path = parsed.file.ifEmpty { "/" }
        val bodyBytes = jsonBody?.toByteArray(Charsets.UTF_8)

        val rawSock = Socket()
        val sslSock = try {
            rawSock.connect(InetSocketAddress(ipv4, port), 4_000)
            rawSock.soTimeout = 8_000
            HttpsURLConnection.getDefaultSSLSocketFactory()
                .createSocket(rawSock, OPAC_HOST, port, true) as SSLSocket
        } catch (e: Exception) {
            rawSock.close()
            throw e
        }
        return sslSock.use { sock ->
            val params = sock.sslParameters
            params.serverNames = listOf(SNIHostName(OPAC_HOST))
            params.endpointIdentificationAlgorithm = "HTTPS"
            sock.sslParameters = params
            sock.startHandshake()

            val reqHead = buildString {
                append("$method $path HTTP/1.1\r\n")
                append("Host: $OPAC_HOST\r\n")
                mobileHeaders.forEach { (key, value) -> append("$key: $value\r\n") }
                append("Accept-Encoding: identity\r\n")
                if (bodyBytes != null) {
                    append("Content-Type: application/json; charset=UTF-8\r\n")
                    append("Content-Length: ${bodyBytes.size}\r\n")
                }
                append("Connection: close\r\n\r\n")
            }.toByteArray(Charsets.UTF_8)

            val out = sock.outputStream
            out.write(reqHead)
            if (bodyBytes != null) out.write(bodyBytes)
            out.flush()

            val full = ByteArrayOutputStream().use { buf ->
                val tmp = ByteArray(4096)
                var total = 0
                val inp = sock.inputStream
                while (true) {
                    val n = inp.read(tmp)
                    if (n <= 0) break
                    total += n
                    if (total > 2_500_000) break
                    buf.write(tmp, 0, n)
                }
                buf.toByteArray()
            }
            parseRawHttpResponse(full)
        }
    }

    internal fun parseRawHttpResponse(full: ByteArray): String {
        val sepIdx = findHeaderBodySeparator(full)
        if (sepIdx < 0) throw IOException("馆藏响应不完整")
        val headerText = String(full, 0, sepIdx, Charsets.ISO_8859_1)
        val lines = headerText.split("\r\n")
        val statusCode = lines.firstOrNull()
            ?.split(' ')
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?: throw IOException("无法解析 HTTP 状态码")

        var isChunked = false
        for (i in 1 until lines.size) {
            val line = lines[i]
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val k = line.substring(0, colon).trim().lowercase(Locale.ROOT)
            val v = line.substring(colon + 1).trim().lowercase(Locale.ROOT)
            if (k == "transfer-encoding" && v.contains("chunked")) isChunked = true
        }

        val bodyStart = sepIdx + 4
        var bodyBytes = full.copyOfRange(bodyStart, full.size)
        if (isChunked) {
            bodyBytes = decodeChunked(bodyBytes)
        }
        val text = decodeBodyBytes(bodyBytes)
        if (statusCode in 300..399 || statusCode == 401 || statusCode == 403) throw LibraryAuthRequired()
        if (statusCode !in 200..299) {
            throw IOException("图书馆接口异常（HTTP $statusCode）")
        }
        return text
    }

    internal fun decodeChunked(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        var pos = 0
        while (pos < input.size) {
            var lineEnd = pos
            while (lineEnd + 1 < input.size && !(input[lineEnd] == '\r'.code.toByte() && input[lineEnd + 1] == '\n'.code.toByte())) {
                lineEnd++
            }
            if (lineEnd + 1 >= input.size) break
            val sizeHex = String(input, pos, lineEnd - pos, Charsets.ISO_8859_1).substringBefore(';').trim()
            val chunkLen = sizeHex.toIntOrNull(16) ?: break
            pos = lineEnd + 2
            if (chunkLen == 0) break
            val avail = minOf(chunkLen, input.size - pos)
            out.write(input, pos, avail)
            pos += avail
            if (pos + 1 < input.size && input[pos] == '\r'.code.toByte() && input[pos + 1] == '\n'.code.toByte()) {
                pos += 2
            }
        }
        return out.toByteArray()
    }

    private fun findHeaderBodySeparator(bytes: ByteArray): Int {
        for (i in 0..bytes.size - 4) {
            if (bytes[i] == '\r'.code.toByte() &&
                bytes[i + 1] == '\n'.code.toByte() &&
                bytes[i + 2] == '\r'.code.toByte() &&
                bytes[i + 3] == '\n'.code.toByte()
            ) {
                return i
            }
        }
        return -1
    }

    private fun decodeBodyBytes(raw: ByteArray): String {
        val isGzipMagic = raw.size >= 2 && raw[0] == 0x1F.toByte() && raw[1] == 0x8B.toByte()
        return if (isGzipMagic) {
            GZIPInputStream(raw.inputStream()).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } else {
            String(raw, Charsets.UTF_8)
        }
    }

    private fun standardHttp(method: String, urlStr: String, jsonBody: String?, session: LibraryWebSession?): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            instanceFollowRedirects = false
            session?.cookiesFor(urlStr)?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Cookie", it) }
            connectTimeout = 10_000
            readTimeout = 15_000
            useCaches = false
            mobileHeaders.forEach { (key, value) -> setRequestProperty(key, value) }
            session?.userAgent?.let { setRequestProperty("User-Agent", it) }
            if (jsonBody != null) {
                val bytes = jsonBody.toByteArray(Charsets.UTF_8)
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                outputStream.use { it.write(bytes) }
            }
        }
        return try {
            val code = conn.responseCode
            if (session != null && code in 200..299) {
                conn.headerFields.forEach { (key, values) ->
                    if (key.equals("Set-Cookie", true)) values.forEach { session.acceptCookie(urlStr, it) }
                }
            }
            if (code in 300..399 || code == 401 || code == 403) throw LibraryAuthRequired()
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            if (stream == null) throw IOException("图书馆服务返回空响应（HTTP $code）")
            val raw = ByteArrayOutputStream().use { buf ->
                val tmp = ByteArray(4096)
                var total = 0
                stream.use { input ->
                    while (true) {
                        val n = input.read(tmp)
                        if (n <= 0) break
                        total += n
                        if (total > 2_500_000) break
                        buf.write(tmp, 0, n)
                    }
                }
                buf.toByteArray()
            }
            val text = decodeBodyBytes(raw)
            if (code !in 200..299) throw IOException("图书馆接口异常（HTTP $code）")
            text
        } finally {
            conn.disconnect()
        }
    }

    fun demoBooks(): List<CatalogBook> = listOf(
        CatalogBook(
            bibId = "demo-b1",
            title = "数据结构（C语言版）",
            author = "严蔚敏, 吴伟民",
            publisher = "清华大学出版社",
            pubYear = "2024",
            callNo = "TP311.12/185",
            isbn = "9787302147510",
            availableCount = 5,
            totalCount = 12,
            summary = "经典数据结构教材，涵盖线性表、树、图、查找与排序算法。",
            inlineHoldings = listOf(
                BookHolding("莲花街馆 三楼自然科学阅览室", "TP311.12/185", "H0391821", "在馆可借", true),
                BookHolding("莲花街馆 二楼保存本库", "TP311.12/185", "H0391822", "阅览室在架", true),
                BookHolding("嵩山路馆 综合借阅区", "TP311.12/185", "H0129410", "已借出", false),
            ),
        ),
        CatalogBook(
            bibId = "demo-b2",
            title = "深入理解计算机系统（原书第3版）",
            author = "Randal E. Bryant",
            publisher = "机械工业出版社",
            pubYear = "2023",
            callNo = "TP303/412",
            isbn = "9787111544937",
            availableCount = 3,
            totalCount = 8,
            summary = "从程序员视角剖析计算机硬件架构、汇编、链接与并发。",
            inlineHoldings = listOf(
                BookHolding("莲花街馆 三楼信息技术区", "TP303/412", "H0482190", "在馆可借", true),
                BookHolding("莲花街馆 三楼信息技术区", "TP303/412", "H0482191", "在馆可借", true),
            ),
        ),
        CatalogBook(
            bibId = "demo-b3",
            title = "算法导论（原书第4版）",
            author = "Thomas H. Cormen",
            publisher = "机械工业出版社",
            pubYear = "2024",
            callNo = "TP301.6/228",
            isbn = "9787111728474",
            availableCount = 2,
            totalCount = 6,
            summary = "系统阐述分治、动态规划、贪心、图论及 NP 完全性理论。",
            inlineHoldings = listOf(
                BookHolding("莲花街馆 三楼自然科学阅览室", "TP301.6/228", "H0510293", "在馆可借", true),
            ),
        ),
        CatalogBook(
            bibId = "demo-b4",
            title = "粮食储藏学",
            author = "王若兰",
            publisher = "中国轻工业出版社",
            pubYear = "2022",
            callNo = "S379/104",
            isbn = "9787518423118",
            availableCount = 7,
            totalCount = 10,
            summary = "河南工业大学特色学科核心教材，系统讲述粮堆生态与储藏技术。",
            inlineHoldings = listOf(
                BookHolding("莲花街馆 四楼粮食工程特色库", "S379/104", "H0219384", "在馆可借", true),
            ),
        ),
    )

    fun demoSearch(keyword: String): LibrarySearchResult {
        val kw = keyword.trim().lowercase()
        val hits = demoBooks().filter {
            it.title.lowercase().contains(kw) ||
                it.author.lowercase().contains(kw) ||
                it.callNo.lowercase().contains(kw) ||
                it.isbn.contains(kw)
        }
        return LibrarySearchResult(
            keyword = keyword,
            field = LibrarySearchField.ALL,
            totalCount = hits.size,
            books = hits,
        )
    }
}
