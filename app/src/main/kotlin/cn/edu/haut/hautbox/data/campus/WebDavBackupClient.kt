package cn.edu.haut.hautbox.data.campus

import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

data class WebDavConfig(
    val serverUrl: String,
    val username: String,
    val password: String,
    val remotePath: String = DEFAULT_REMOTE_PATH,
) {
    val isValid: Boolean
        get() = serverUrl.trim().startsWith("https://", true) || serverUrl.trim().startsWith("http://", true)

    companion object {
        const val DEFAULT_REMOTE_PATH = "haut-box/backup.json"
    }
}

/**
 * 零三方依赖原生 HttpURLConnection WebDAV 客户端（兼容坚果云 / Alist / Nextcloud）。
 */
object WebDavBackupClient {

    fun resolveTargetUrl(serverUrl: String, remotePath: String): String {
        val base = serverUrl.trim().trimEnd('/')
        val rel = remotePath.trim().trimStart('/')
        return if (rel.isEmpty()) base else "$base/$rel"
    }

    fun buildBasicAuthHeader(username: String, password: String): String {
        val raw = "${username.trim()}:$password".toByteArray(Charsets.UTF_8)
        return "Basic " + Base64.getEncoder().encodeToString(raw)
    }

    fun uploadBackup(config: WebDavConfig, jsonPayload: String): Result<String> = runCatching {
        require(config.isValid) { "请填写以 https:// 开头的 WebDAV 服务器地址" }
        require(config.username.isNotBlank() && config.password.isNotBlank()) { "请填写 WebDAV 账号与应用密码" }

        val auth = buildBasicAuthHeader(config.username, config.password)
        val cleanPath = config.remotePath.trim().trimStart('/').ifBlank { WebDavConfig.DEFAULT_REMOTE_PATH }

        // 自动尝试创建父目录（已存在返回 405/301/200 均视为正常）
        val parentDir = cleanPath.substringBeforeLast('/', "")
        if (parentDir.isNotEmpty()) {
            ensureDirectory(resolveTargetUrl(config.serverUrl, parentDir), auth)
        }

        val targetUrl = resolveTargetUrl(config.serverUrl, cleanPath)
        val bytes = jsonPayload.toByteArray(Charsets.UTF_8)
        val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            doOutput = true
            useCaches = false
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Authorization", auth)
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setFixedLengthStreamingMode(bytes.size)
        }
        try {
            conn.outputStream.use { it.write(bytes) }
            val code = conn.responseCode
            when (code) {
                in 200..204 -> "云端备份成功（$cleanPath）"
                401, 403 -> error("WebDAV 鉴权失败（HTTP $code），请检查应用密码")
                else -> error("云端上传失败（HTTP $code）")
            }
        } finally {
            conn.disconnect()
        }
    }

    fun downloadBackup(config: WebDavConfig): Result<String> = runCatching {
        require(config.isValid) { "请先填写有效的 WebDAV 服务器地址" }
        require(config.username.isNotBlank() && config.password.isNotBlank()) { "请填写 WebDAV 账号与应用密码" }

        val auth = buildBasicAuthHeader(config.username, config.password)
        val cleanPath = config.remotePath.trim().trimStart('/').ifBlank { WebDavConfig.DEFAULT_REMOTE_PATH }
        val targetUrl = resolveTargetUrl(config.serverUrl, cleanPath)
        val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            useCaches = false
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Authorization", auth)
        }
        try {
            val code = conn.responseCode
            when (code) {
                200 -> conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                401, 403 -> error("WebDAV 鉴权失败（HTTP $code），请检查账号或应用密码")
                404 -> error("云端尚未找到备份文件（$cleanPath）")
                else -> error("云端读取失败（HTTP $code）")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun ensureDirectory(dirUrl: String, auth: String) {
        runCatching {
            val conn = (URL(dirUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "MKCOL"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Authorization", auth)
            }
            try {
                conn.responseCode
            } finally {
                conn.disconnect()
            }
        }
    }
}
