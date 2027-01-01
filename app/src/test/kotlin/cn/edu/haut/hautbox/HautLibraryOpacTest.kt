package cn.edu.haut.hautbox

import cn.edu.haut.hautbox.data.campus.HautLibraryOpacClient
import cn.edu.haut.hautbox.data.campus.LibrarySearchField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HautLibraryOpacTest {

    @Test
    fun `normalizeKeyword strips book brackets and prefixes`() {
        assertEquals("算法导论", HautLibraryOpacClient.normalizeKeyword("《算法导论》", LibrarySearchField.ALL))
        assertEquals("9787111407010", HautLibraryOpacClient.normalizeKeyword("ISBN：9787111407010", LibrarySearchField.ISBN))
        assertEquals("TP311.5", HautLibraryOpacClient.normalizeKeyword("索书号: TP311.5", LibrarySearchField.CALL_NO))
    }

    @Test
    fun `buildSearchPayload sets field and operator properly`() {
        val payload = HautLibraryOpacClient.buildSearchPayload("Kotlin", LibrarySearchField.TITLE, page = 2, pageSize = 15)
        assertTrue(payload.contains("\"field\":\"titles\""))
        assertTrue(payload.contains("\"operator\":\"*\""))
        assertTrue(payload.contains("\"page\":2"))
        assertTrue(payload.contains("\"pageSize\":15"))
    }

    @Test
    fun `parseSearchResponse extracts catalog books and holdings`() {
        val json = """
            {
              "code": 0,
              "data": {
                "total": 42,
                "dataList": [
                  {
                    "bibId": "b-101",
                    "title": "<mark>Kotlin</mark> 实战",
                    "author": "Dmitry Jemerov",
                    "publisher": "电子工业出版社",
                    "pub_year": "2023",
                    "callno": ["TP312KT/10"],
                    "isbn": "9787121321234",
                    "itemCount": 3,
                    "circCount": 2,
                    "holdings": "[{\"location\":\"莲花街图书馆 4F\",\"callno\":\"TP312KT/10\",\"barcode\":\"H1001\",\"stateName\":\"在馆可借\",\"state\":1}]"
                  }
                ]
              }
            }
        """.trimIndent()

        val result = HautLibraryOpacClient.parseSearchResponse(json, "Kotlin", LibrarySearchField.ALL)
        assertEquals(42, result.totalCount)
        assertEquals(1, result.books.size)
        val book = result.books.first()
        assertEquals("Kotlin 实战", book.title)
        assertEquals("TP312KT/10", book.callNo)
        assertEquals(2, book.availableCount)
        assertEquals(3, book.totalCount)
        assertEquals(1, book.inlineHoldings.size)
        assertTrue(book.inlineHoldings.first().isAvailable)
    }

    @Test
    fun `parseHoldingsDetail parses availability flags cleanly`() {
        val json = """
            {
              "code": 0,
              "data": {
                "holdings": [
                  {"locationName": "莲花街总馆 3F-B区", "callno": "O172/5", "barcode": "H2001", "stateName": "在馆可借", "state": 1},
                  {"locationName": "嵩山路分馆 2F", "callno": "O172/5", "barcode": "H2002", "stateName": "已借出", "state": 0}
                ]
              }
            }
        """.trimIndent()

        val list = HautLibraryOpacClient.parseHoldingsDetail(json)
        assertEquals(2, list.size)
        assertTrue(list[0].isAvailable)
        assertFalse(list[1].isAvailable)
    }

    @Test
    fun `parseHoldingsDetail parses real HAUT JSON-string holdings with camelCase fields`() {
        val json = """
            {
              "code": 0,
              "msg": null,
              "data": {
                "holdings": "[{\"callNo\":\"TP311.12-43/30-2.2\",\"dueDate\":\"2026-12-19\",\"barCode\":\"111856016\",\"itemsAvailable\":0,\"location\":\"总馆 - X81 八楼西书库\",\"status\":\"借出\",\"locationName\":\"X81 八楼西书库\"},{\"callNo\":\"TP311.12-43/30-2.2\",\"barCode\":\"111856017\",\"itemsAvailable\":1,\"location\":\"总馆 - X81 八楼西书库\",\"status\":\"可借\",\"locationName\":\"X81 八楼西书库\"}]"
              }
            }
        """.trimIndent()

        val list = HautLibraryOpacClient.parseHoldingsDetail(json)
        assertEquals(2, list.size)
        assertFalse(list[0].isAvailable)
        assertEquals("TP311.12-43/30-2.2", list[0].callNo)
        assertEquals("111856016", list[0].barcode)
        assertTrue(list[0].status.contains("借出"))
        assertTrue(list[0].status.contains("2026-12-19"))

        assertTrue(list[1].isAvailable)
        assertEquals("可借", list[1].status)
        assertEquals("111856017", list[1].barcode)
    }

    @Test
    fun `parseRawHttpResponse decodes chunked gzip body and rejects html gracefully`() {
        val rawChunked = (
            "HTTP/1.1 200 OK\r\n" +
                "Transfer-Encoding: chunked\r\n" +
                "Content-Type: application/json\r\n\r\n" +
                "a\r\n{\"code\":0,\r\n" +
                "c\r\n\"data\":null}\r\n" +
                "0\r\n\r\n"
            ).toByteArray(Charsets.ISO_8859_1)
        assertEquals("{\"code\":0,\"data\":null}", HautLibraryOpacClient.parseRawHttpResponse(rawChunked))

        val err = runCatching {
            HautLibraryOpacClient.parseSearchResponse("<html><body onload='x()'>WAF</body></html>", "建筑", LibrarySearchField.ALL)
        }.exceptionOrNull()
        assertTrue(err != null && err.message!!.contains("非 JSON 网页"))
    }

    @Test
    fun authHtmlIsActionableWithoutShowingScript() {
        val body = "<html><body>统一认证中心跳转中...<script>const urlParams = new URLSearchParams(window.location.search);</script></body></html>"
        val failure = runCatching {
            HautLibraryOpacClient.parseSearchResponse(body, "数据结构", LibrarySearchField.ALL)
        }.exceptionOrNull()
        assertTrue(failure is cn.edu.haut.hautbox.data.campus.LibraryAuthRequired)
        assertFalse(failure!!.message!!.contains("urlParams"))
        assertEquals("{\"code\":0}", HautLibraryOpacClient.checkedResponse("\uFEFF  {\"code\":0}"))
    }

    @Test
    fun officialWebSearchCarriesEncodedQueryAndField() {
        val url = HautLibraryOpacClient.webSearchUrl("数据结构", LibrarySearchField.ALL)
        assertEquals("https://libspace.haut.edu.cn/mspace/searchList?strSearchType=keyword&strText=数据结构&optr=任意匹配",
            java.net.URLDecoder.decode(url, "UTF-8"))
        val title = HautLibraryOpacClient.webSearchUrl("C++ & Java", LibrarySearchField.TITLE)
        assertTrue(title.contains("strSearchType=titles&strText=C%2B%2B%20%26%20Java&optr="))
        for ((field, match) in listOf(LibrarySearchField.ISBN to "完全匹配", LibrarySearchField.CALL_NO to "前方匹配")) {
            val link = HautLibraryOpacClient.webSearchUrl("123", field)
            assertTrue(java.net.URLDecoder.decode(link, "UTF-8").endsWith("&optr=$match"))
        }
    }

    @Test
    fun mobileCatalogUsesMobileSearchAndHeaders() {
        assertEquals("https://libspace.haut.edu.cn/meta-local/opac/search/", HautLibraryOpacClient.SEARCH_URL)
        assertEquals("m", HautLibraryOpacClient.mobileHeaders["X-Hw-explorer"])
        assertEquals("https://libspace.haut.edu.cn/mspace/searchList", HautLibraryOpacClient.mobileHeaders["Referer"])
        assertEquals("https://libspace.haut.edu.cn/mspace/index", HautLibraryOpacClient.webSearchUrl("", LibrarySearchField.ALL))
    }

    @Test
    fun `demoSearch filters books accurately`() {
        val res = HautLibraryOpacClient.demoSearch("算法")
        assertTrue(res.books.isNotEmpty())
        assertTrue(res.books.all { it.title.contains("算法", ignoreCase = true) || it.author.contains("算法", ignoreCase = true) })
    }
}
