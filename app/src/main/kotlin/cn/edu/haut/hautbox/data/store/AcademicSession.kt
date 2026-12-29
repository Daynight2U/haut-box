package cn.edu.haut.hautbox.data.store

import cn.edu.haut.hautbox.core.auth.ZfAuth
import cn.edu.haut.hautbox.core.net.ZfException
import cn.edu.haut.hautbox.core.net.ZfHttp
import cn.edu.haut.hautbox.data.api.ZfApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 每次手动登录创建独立会话。只在主线程切换客户端，网络请求在 IO 线程执行。 */
internal class AcademicSession(
    private val credentials: () -> Pair<String, String>?,
    private val onRenewed: (ZfHttp) -> Unit,
    private val client: () -> ZfHttp = { ZfHttp() },
) {
    var http = client()
        private set
    private val mutex = Mutex()
    private var closed = false

    fun close() { closed = true }

    private fun checkOpen() {
        if (closed) throw CancellationException("教务账号已切换")
    }

    suspend fun <T> request(block: (ZfApi) -> T): T {
        checkOpen()
        val original = http
        try {
            return withContext(Dispatchers.IO) { block(ZfApi(original)) }.also { checkOpen() }
        } catch (e: ZfException) {
            checkOpen()
            if (e.code != "session") throw e
            mutex.withLock {
                checkOpen()
                // 其他请求已完成续登时复用它的新客户端，旧请求无法覆盖新 Cookie。
                if (http === original) {
                    val (user, pass) = credentials() ?: throw e
                    val fresh = client()
                    try {
                        withContext(Dispatchers.IO) { ZfAuth(fresh).login(user, pass) }
                    } catch (failure: ZfException) {
                        checkOpen()
                        if (failure.code == "bad_credentials") throw failure
                        throw ZfException(failure.message, "session")
                    }
                    checkOpen()
                    http = fresh
                    onRenewed(fresh)
                }
            }
        }
        val renewed = http
        try {
            return withContext(Dispatchers.IO) { block(ZfApi(renewed)) }
        } finally {
            checkOpen()
        }
    }
}
