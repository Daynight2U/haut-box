package cn.edu.haut.hautbox.data.campus

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.zip.GZIPInputStream
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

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

/**
 * 河南工业大学图书馆移动馆藏（libspace.haut.edu.cn）轻量 HTTPS JSON 客户端。
 *
 * 关键工程修复（实测河工大汇文 OPAC 接口）：
 * 1. `libspace.haut.edu.cn` 同时解析 CERNET IPv6 (`2001:250:4803::31`) 与 IPv4 (`202.196.16.31`)，
 *    运营商 4G/5G 下 IPv6 极易丢包超时。本客户端优先使用 IPv4 + 标准 SNI/证书校验直连，失败再自动回退默认主机名。
 * 2. 真实 `/bibs/{id}/holdings` 返回的 `data.holdings` 为 JSON 字符串（而非 JSONArray），且复本字段为
 *    `callNo` / `barCode` / `status` / `itemsAvailable` / `dueDate` / `location`。
 */
object HautLibraryOpacClient {

    private const val OPAC_HOST = "libspace.haut.edu.cn"
    private const val OPAC_BASE = "https://$OPAC_HOST/meta-local/opac"
    private const val UA =
        "Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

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

    fun fetchHomeOverview(): LibraryHomeOverview {
        val trends = runCatching {
            parseTopSearchTrends(httpGet("$OPAC_BASE/commend/top_search_trend?size=10&range=30"))
        }.getOrDefault(emptyList())

        val hotBooks = runCatching {
            parseHotBooks(httpGet("$OPAC_BASE/commend/hot1?count=8"))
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
    ): Result<LibrarySearchResult> = runCatching {
        val clean = normalizeKeyword(keyword, field)
        require(clean.isNotEmpty()) { "请输入检索关键词" }

        var result = parseSearchResponse(
            rawJson = httpPostJson("$OPAC_BASE/search/", buildSearchPayload(clean, field, page, pageSize)),
            keyword = clean,
            field = field,
        )
        if (page == 1 && result.books.isEmpty() && field != LibrarySearchField.ALL) {
            val fallbackKw = normalizeKeyword(keyword, LibrarySearchField.ALL)
            if (fallbackKw.isNotEmpty()) {
                result = parseSearchResponse(
                    rawJson = httpPostJson("$OPAC_BASE/search/", buildSearchPayload(fallbackKw, LibrarySearchField.ALL, 1, pageSize)),
                    keyword = fallbackKw,
                    field = LibrarySearchField.ALL,
                )
            }
        }
        result
    }

    fun fetchHoldings(book: CatalogBook): Result<List<BookHolding>> = runCatching {
        val safeId = book.bibId.trim().replace(Regex("""[^A-Za-z0-9_-]"""), "")
        if (safeId.isEmpty() || safeId.startsWith("demo-")) {
            return@runCatching book.inlineHoldings
        }
        val raw = httpGet("$OPAC_BASE/bibs/${URLEncoder.encode(safeId, "UTF-8")}/holdings?isMobile=1&relateStat=1")
        parseHoldingsDetail(raw).ifEmpty { book.inlineHoldings }
    }

    fun parseTopSearchTrends(rawJson: String): List<String> {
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
        val root = JSONObject(rawJson)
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
        val root = JSONObject(rawJson)
        if (root.optInt("code", -1) != 0) return emptyList()
        val data = root.optJSONObject("data") ?: return emptyList()
        return parseHoldingsValue(data.opt("holdings"))
    }

    /** 兼容河工大真实接口：holdings 可能是 JSONArray，也可能是序列化后的 JSON 字符串。 */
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

    private fun httpGet(urlStr: String): String =
        executeWithIpv4Fallback(urlStr) { conn ->
            conn.requestMethod = "GET"
            conn.setRequestProperty("Accept", "application/json, text/plain, */*")
            readConn(conn)
        }

    private fun httpPostJson(urlStr: String, body: String): String {
        val bytes = body.toByteArray(Charsets.UTF_8)
        return executeWithIpv4Fallback(urlStr) { conn ->
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Accept", "application/json, text/plain, */*")
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            conn.setFixedLengthStreamingMode(bytes.size)
            conn.outputStream.use { it.write(bytes) }
            readConn(conn)
        }
    }

    /**
     * 优先走 IPv4 直连（规避 4G/5G 下 CERNET IPv6 `2001:250:4803::31` 丢包卡死），
     * 若 IPv4 失败（如纯 IPv6 环境）再自动回退系统默认域名解析。
     */
    private fun executeWithIpv4Fallback(
        urlStr: String,
        action: (HttpURLConnection) -> String,
    ): String {
        val parsed = URL(urlStr)
        val ipv4 = if (parsed.protocol.equals("https", ignoreCase = true) && parsed.host.equals(OPAC_HOST, ignoreCase = true)) {
            runCatching {
                InetAddress.getAllByName(OPAC_HOST).filterIsInstance<Inet4Address>().firstOrNull()?.hostAddress
            }.getOrNull()
        } else {
            null
        }

        if (!ipv4.isNullOrBlank()) {
            val firstTry = runCatching {
                val portPart = if (parsed.port != -1) ":${parsed.port}" else ""
                val ipUrl = URL("https://$ipv4$portPart${parsed.file}")
                val conn = (ipUrl.openConnection() as HttpsURLConnection).apply {
                    connectTimeout = 9_000
                    readTimeout = 14_000
                    setRequestProperty("Host", OPAC_HOST)
                    setRequestProperty("User-Agent", UA)
                    setRequestProperty("Referer", "https://$OPAC_HOST/space/searchList")
                    sslSocketFactory = SniSslSocketFactory(OPAC_HOST)
                    hostnameVerifier = HostnameVerifier { _, session ->
                        HttpsURLConnection.getDefaultHostnameVerifier().verify(OPAC_HOST, session)
                    }
                }
                action(conn)
            }
            if (firstTry.isSuccess) return firstTry.getOrThrow()
        }

        val fallbackConn = (parsed.openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Referer", "https://$OPAC_HOST/space/searchList")
        }
        return action(fallbackConn)
    }

    private fun readConn(conn: HttpURLConnection): String {
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            if (stream == null) {
                throw IOException("图书馆服务返回空响应（HTTP $code）")
            }
            val raw = ByteArrayOutputStream().use { buf ->
                val tmp = ByteArray(4096)
                var total = 0
                stream.use { input ->
                    while (true) {
                        val n = input.read(tmp)
                        if (n <= 0) break
                        total += n
                        if (total > 2_000_000) break
                        buf.write(tmp, 0, n)
                    }
                }
                buf.toByteArray()
            }
            val isGzipMagic = raw.size >= 2 && raw[0] == 0x1F.toByte() && raw[1] == 0x8B.toByte()
            val text = if (isGzipMagic) {
                GZIPInputStream(raw.inputStream()).bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                String(raw, Charsets.UTF_8)
            }
            if (code !in 200..299) {
                throw IOException("图书馆接口异常（HTTP $code）")
            }
            text
        } finally {
            conn.disconnect()
        }
    }

    /** 连接 IPv4 字面量地址时显式发送真实域名 SNI，保持标准 TLS 证书校验。 */
    private class SniSslSocketFactory(
        private val sniHost: String,
        private val delegate: SSLSocketFactory = HttpsURLConnection.getDefaultSSLSocketFactory(),
    ) : SSLSocketFactory() {
        override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites
        override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

        private fun applySni(socket: Socket): Socket {
            if (socket is SSLSocket) {
                val params = socket.sslParameters
                params.serverNames = listOf(SNIHostName(sniHost))
                socket.sslParameters = params
            }
            return socket
        }

        override fun createSocket(): Socket = delegate.createSocket()

        override fun createSocket(s: Socket, host: String, port: Int, autoClose: Boolean): Socket =
            applySni(delegate.createSocket(s, sniHost, port, autoClose))

        override fun createSocket(host: String, port: Int): Socket =
            applySni(delegate.createSocket(host, port))

        override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket =
            applySni(delegate.createSocket(host, port, localHost, localPort))

        override fun createSocket(host: InetAddress, port: Int): Socket =
            applySni(delegate.createSocket(host, port))

        override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket =
            applySni(delegate.createSocket(address, port, localAddress, localPort))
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
