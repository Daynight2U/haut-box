package cn.edu.haut.hautbox

import cn.edu.haut.hautbox.core.auth.ZfAuth
import cn.edu.haut.hautbox.core.net.ZfException
import cn.edu.haut.hautbox.core.net.ZfHttp
import cn.edu.haut.hautbox.data.api.ZfApi
import cn.edu.haut.hautbox.data.store.AcademicSession
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.BufferedInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import java.util.concurrent.Executors
import javax.crypto.Cipher

class ZfAuthFlowTest {

    private lateinit var serverSocket: ServerSocket
    private lateinit var baseUrl: String
    private lateinit var privKey: RSAPrivateKey
    private lateinit var modB64: String
    private lateinit var expB64: String
    @Volatile private var captchaOn = false
    @Volatile private var running = true
    private val pool = Executors.newCachedThreadPool()

    @Before
    fun startMockJwglxt() {
        val kpg = KeyPairGenerator.getInstance("RSA").apply { initialize(1024) }
        val kp = kpg.generateKeyPair()
        val pub = kp.public as RSAPublicKey
        privKey = kp.private as RSAPrivateKey

        val modBytes = pub.modulus.toByteArray().let {
            if (it.size > 1 && it[0] == 0.toByte()) it.copyOfRange(1, it.size) else it
        }
        val expBytes = pub.publicExponent.toByteArray().let {
            if (it.size > 1 && it[0] == 0.toByte()) it.copyOfRange(1, it.size) else it
        }
        modB64 = Base64.getEncoder().encodeToString(modBytes)
        expB64 = Base64.getEncoder().encodeToString(expBytes)

        serverSocket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        baseUrl = "http://127.0.0.1:${serverSocket.localPort}"

        pool.execute {
            while (running) {
                val sock = runCatching { serverSocket.accept() }.getOrNull() ?: break
                pool.execute { handle(sock) }
            }
        }
    }

    @After
    fun stopServer() {
        running = false
        runCatching { serverSocket.close() }
        pool.shutdownNow()
    }

    private fun handle(sock: Socket) {
        sock.use { s ->
            val inp = BufferedInputStream(s.getInputStream())
            val reqLine = readLine(inp) ?: return
            val parts = reqLine.split(' ')
            val method = parts.getOrNull(0) ?: return
            val rawPath = parts.getOrNull(1) ?: return
            val path = rawPath.substringBefore('?')

            val headers = HashMap<String, String>()
            while (true) {
                val line = readLine(inp) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
                }
            }
            val contentLen = headers["content-length"]?.toIntOrNull() ?: 0
            val bodyBytes = if (contentLen > 0) inp.readNBytes(contentLen) else ByteArray(0)
            val bodyStr = String(bodyBytes, Charsets.UTF_8)
            val cookie = headers["cookie"].orEmpty()

            val (status, extraHeaders, respBody) = when {
                path == "/jwglxt/xtgl/login_slogin.html" && method == "GET" -> {
                    Triple(
                        "200 OK",
                        listOf("Set-Cookie: JSESSIONID=INIT_COOKIE; Path=/jwglxt; HttpOnly"),
                        """<html><body><input id="csrftoken" value="1111-2222,11112222" /><input id="dlsfbxyzm" value="${if (captchaOn) "1" else "0"}" /></body></html>""",
                    )
                }
                path == "/jwglxt/xtgl/login_getPublicKey.html" -> {
                    Triple("200 OK", listOf("Content-Type: application/json"), """{"modulus":"$modB64","exponent":"$expB64"}""")
                }
                path == "/jwglxt/xtgl/login_slogin.html" && method == "POST" -> {
                    val params = bodyStr.split("&").associate {
                        val kv = it.split("=")
                        URLDecoder.decode(kv[0], "UTF-8") to URLDecoder.decode(kv.getOrElse(1) { "" }, "UTF-8")
                    }
                    val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding").apply {
                        init(Cipher.DECRYPT_MODE, privKey)
                    }
                    val pass = String(cipher.doFinal(Base64.getDecoder().decode(params["mm"])), Charsets.UTF_8)
                    if (params["csrftoken"] == "1111-2222,11112222" &&
                        params["yhm"] == "20240001" &&
                        pass == "secret123"
                    ) {
                        Triple(
                            "302 Found",
                            listOf(
                                "Set-Cookie: JSESSIONID=AUTHED_COOKIE; Path=/jwglxt; HttpOnly",
                                "Location: /jwglxt/xtgl/index_initMenu.html",
                            ),
                            "",
                        )
                    } else {
                        Triple("200 OK", emptyList(), "<html><body>用户名或密码不正确</body></html>")
                    }
                }
                path == "/jwglxt/xtgl/index_initMenu.html" -> {
                    if (cookie.contains("AUTHED_COOKIE")) {
                        Triple("200 OK", emptyList(), "<html><body>菜单首页</body></html>")
                    } else {
                        Triple("302 Found", listOf("Location: /jwglxt/xtgl/login_slogin.html"), "")
                    }
                }
                path == "/jwglxt/kbcx/xskbcx_cxXsKb.html" -> {
                    if (!cookie.contains("AUTHED_COOKIE")) {
                        Triple("200 OK", emptyList(), """<html><input id="csrftoken" /></html>""")
                    } else {
                        Triple(
                            "200 OK",
                            listOf("Content-Type: application/json"),
                            """{"xsxx":{"XM":"李华","XH":"20240001"},"kbList":[{"kcmc":"编译原理","xqj":"2","jcs":"3-4","zcd":"1-16周","cdmc":"莲4号教学楼201"}]}""",
                        )
                    }
                }
                else -> Triple("404 Not Found", emptyList(), "Not Found")
            }

            val respBytes = respBody.toByteArray(Charsets.UTF_8)
            val sb = StringBuilder()
            sb.append("HTTP/1.1 $status\r\n")
            sb.append("Connection: close\r\n")
            sb.append("Content-Length: ${respBytes.size}\r\n")
            for (h in extraHeaders) sb.append("$h\r\n")
            sb.append("\r\n")
            val out = s.getOutputStream()
            out.write(sb.toString().toByteArray(Charsets.US_ASCII))
            out.write(respBytes)
            out.flush()
        }
    }

    private fun readLine(inp: BufferedInputStream): String? {
        val buf = ArrayList<Byte>()
        while (true) {
            val b = inp.read()
            if (b == -1) return if (buf.isEmpty()) null else String(buf.toByteArray(), Charsets.US_ASCII)
            if (b == '\n'.code) break
            if (b != '\r'.code) buf.add(b.toByte())
        }
        return String(buf.toByteArray(), Charsets.US_ASCII)
    }

    @Test
    fun fullLoginHandshakeCaptures302CookieAndFetchesSchedule() {
        val http = ZfHttp(base = baseUrl, contextPath = "/jwglxt")
        val auth = ZfAuth(http)
        val api = ZfApi(http)

        auth.login("20240001", "secret123")
        assertEquals("AUTHED_COOKIE", http.cookies["JSESSIONID"])

        val res = api.fetchSchedule(xnm = "2026", xqm = "3")
        assertEquals("李华", res.data.student.name)
        assertEquals(1, res.data.courses.size)
        assertEquals("编译原理", res.data.courses[0].name)
    }

    @Test
    fun concurrentExpiredRequestsShareOneRenewal() = runBlocking {
        var renewals = 0
        val session = AcademicSession({ "20240001" to "secret123" }, { renewals++ }, { ZfHttp(baseUrl, "/jwglxt") })
        session.http.restoreCookies(mapOf("JSESSIONID" to "expired"))
        val results = List(3) { async { session.request { it.fetchSchedule() }.data.student.name } }.awaitAll()
        assertEquals(listOf("李华", "李华", "李华"), results)
        assertEquals(1, renewals)
        assertEquals("AUTHED_COOKIE", session.http.cookies["JSESSIONID"])
    }

    @Test
    fun closedSessionCannotSaveNewCookies() = runBlocking {
        lateinit var session: AcademicSession
        session = AcademicSession({
            session.close()
            "20240001" to "secret123"
        }, { error("unexpected write") }, { ZfHttp(baseUrl, "/jwglxt") })
        val failure = runCatching { session.request { it.fetchSchedule() } }.exceptionOrNull()
        assertTrue(failure is kotlinx.coroutines.CancellationException)
    }

    @Test
    fun renewalSeparatesCaptchaFromRejectedPassword() = runBlocking {
        val session = AcademicSession({ "20240001" to "wrong" }, { error("unexpected write") }, { ZfHttp(baseUrl, "/jwglxt") })
        captchaOn = true
        val captcha = runCatching { session.request { it.fetchSchedule() } }.exceptionOrNull()
        assertEquals("session", (captcha as ZfException).code)
        captchaOn = false
        val rejected = runCatching { session.request { it.fetchSchedule() } }.exceptionOrNull()
        assertEquals("bad_credentials", (rejected as ZfException).code)
    }

    @Test
    fun badCredentialsRaisesCodedException() {
        val http = ZfHttp(base = baseUrl, contextPath = "/jwglxt")
        val auth = ZfAuth(http)
        var caught: ZfException? = null
        try {
            auth.login("20240001", "wrong")
        } catch (e: ZfException) {
            caught = e
        }
        assertEquals("bad_credentials", caught?.code)
    }

    @Test
    fun captchaFlagRaisesCaptchaException() {
        captchaOn = true
        val http = ZfHttp(base = baseUrl, contextPath = "/jwglxt")
        val auth = ZfAuth(http)
        var caught: ZfException? = null
        try {
            auth.login("20240001", "secret123")
        } catch (e: ZfException) {
            caught = e
        }
        assertTrue(caught?.code == "captcha")
    }
}
