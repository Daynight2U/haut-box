package cn.edu.haut.hautbox.core.auth

import cn.edu.haut.hautbox.core.net.ZfException
import cn.edu.haut.hautbox.core.net.ZfHttp
import org.json.JSONObject

/**
 * 河南工业大学正方教务系统（zftal-ui-v5）四步登录握手。
 *
 * 1. GET  /xtgl/login_slogin.html        -> csrftoken（必须整串提交 `uuid,去横线uuid`）+ 验证码开关
 * 2. GET  /xtgl/login_getPublicKey.html  -> RSA modulus / exponent
 * 3. POST /xtgl/login_slogin.html?time=  -> yhm / mm(RSA) / csrftoken / language=zh_CN（不自动跳）
 * 4. GET  /xtgl/index_initMenu.html      -> 验证会话是否真正建立
 */
class ZfAuth(private val http: ZfHttp) {

    fun login(username: String, password: String) {
        val page = http.get("/xtgl/login_slogin.html", query = mapOf("time" to ms()))
        if (page.status != 200) {
            throw ZfException("教务登录页暂时打不开（HTTP ${page.status}）", code = "http_${page.status}")
        }

        val csrfMatch = CSRF_RE.find(page.body)
            ?: throw ZfException("登录页结构异常：找不到 csrftoken，学校可能调整了页面", code = "parse")
        val csrfToken = csrfMatch.groupValues[1]

        if (flag(page.body, "dlsfbxyzm") == "1") {
            throw ZfException("教务系统已触发图形验证码，请先在浏览器完成一次登录或稍后再试", code = "captcha")
        }

        val pk = http.get("/xtgl/login_getPublicKey.html", query = mapOf("time" to ms()), ajax = true)
        if (pk.status != 200 || !pk.isJson) {
            throw ZfException("获取登录加密公钥失败（HTTP ${pk.status}）", code = "pubkey")
        }

        val keyJson = JSONObject(pk.body)
        val modulus = keyJson.optString("modulus", "")
        val exponent = keyJson.optString("exponent", "")
        if (modulus.isEmpty() || exponent.isEmpty()) {
            throw ZfException("教务公钥响应缺少字段", code = "pubkey")
        }

        val rsa = ZfRsa(modulusB64 = modulus, exponentB64 = exponent)
        val resp = http.postForm(
            "/xtgl/login_slogin.html",
            form = mapOf(
                "yhm" to username,
                "mm" to rsa.encrypt(password),
                "csrftoken" to csrfToken,
                "language" to "zh_CN",
            ),
            query = mapOf("time" to ms()),
            ajax = false,
            followRedirects = false,
        )

        if (resp.body.contains("验证码错误")) {
            throw ZfException("教务系统要求验证码，请稍后重试", code = "captcha")
        }
        val failMatch = FAIL_RE.find(resp.body)
        if (failMatch != null) {
            throw ZfException("学号或密码不正确（${failMatch.value}）", code = "bad_credentials")
        }
        if (resp.status >= 400) {
            throw ZfException("登录请求被拒绝（HTTP ${resp.status}）", code = "http_${resp.status}")
        }

        val menu = http.get(
            "/xtgl/index_initMenu.html",
            query = mapOf("jsdm" to "", "_t" to ms()),
            ajax = true,
        )
        if (menu.status != 200) {
            throw ZfException("教务登录验证失败（HTTP ${menu.status}）", code = "http_${menu.status}")
        }
        val redirected = menu.finalPath.contains("login_slogin", ignoreCase = true)
        val stillLogin = menu.body.contains("id=\"csrftoken\"")
        if (redirected || stillLogin) {
            throw ZfException("登录未生效，可能触发了安全校验或账号密码有误", code = "session_invalid")
        }
    }

    fun logout() {
        runCatching { http.get("/xtgl/logout.html") }
        http.clearCookies()
    }

    companion object {
        private val CSRF_RE = Regex("""id="csrftoken"[^>]*value="([^"]+)"""")
        private val FAIL_RE = Regex("""用户名或密码不正确|用户不存在|密码错误""")

        fun flag(html: String, id: String): String? =
            Regex("""id="$id"[^>]*value="?([^"\s>]*)?"?""").find(html)?.groupValues?.getOrNull(1)

        private fun ms(): String = System.currentTimeMillis().toString()
    }
}
