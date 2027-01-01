package cn.edu.haut.hautbox.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.delay
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import cn.edu.haut.hautbox.data.campus.LibraryWebSession

internal object LibraryCookies : LibraryWebSession {
    @Volatile private var manager: CookieManager? = null
    override var userAgent: String? = null
        private set

    // 在主线程连接本应用的 WebView 会话。只读取馆藏域下对应请求允许的 Cookie。
    fun activeSession(context: Context): LibraryWebSession? = runCatching {
        attach()
        userAgent = WebSettings.getDefaultUserAgent(context)
        this
    }.getOrNull()

    fun attach() {
        manager = CookieManager.getInstance()
    }

    override fun cookiesFor(url: String) = manager?.getCookie(url)
    override fun acceptCookie(url: String, cookie: String) {
        manager?.setCookie(url, cookie)
    }

    fun clear() {
        // 本应用只有馆藏认证使用 WebView。退出账号时也清理上次进程的会话。
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            android.webkit.WebStorage.getInstance().deleteAllData()
        }
        userAgent = null
        manager = null
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun LibraryWebAccess(
    hasQuery: Boolean,
    url: String,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onExternal: () -> Unit,
    resumeOnReturn: Boolean = false,
) {
    var visible by remember { mutableStateOf(!resumeOnReturn) }
    var completed by remember { mutableStateOf(false) }
    val resume by rememberUpdatedState(onRetry)
    fun finishOnce() {
        if (completed) return
        completed = true
        resume()
    }
    LaunchedEffect(Unit) {
        delay(3500)
        visible = true
    }
    var browser by remember { mutableStateOf<WebView?>(null) }
    var host by remember { mutableStateOf("libspace.haut.edu.cn") }
    var blocked by remember { mutableStateOf(false) }
    BackHandler {
        val view = browser
        if (!resumeOnReturn && view != null && view.canGoBack()) view.goBack() else onClose()
    }
    Box(Modifier.fillMaxSize()) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onClose) { Text("关闭") }
                if (hasQuery) {
                    TextButton(onClick = { blocked = false; browser?.loadUrl(url) }) { Text("重开检索") }
                }
                TextButton(onClick = onExternal) { Text("浏览器") }
                TextButton(onClick = ::finishOnce) { Text(if (hasQuery) "应用检索" else "使用会话") }
            }
            Text(if (blocked) "请用浏览器打开学校网页" else host, Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { context ->
                    WebView(context).apply {
                        browser = this
                        LibraryCookies.attach()
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                if (!request.isForMainFrame) return false
                                val uri: Uri = request.url
                                val domain = uri.host.orEmpty()
                                blocked = uri.scheme != "https" || uri.userInfo != null ||
                                    (domain != "haut.edu.cn" && !domain.endsWith(".haut.edu.cn"))
                                return blocked
                            }

                            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                                host = Uri.parse(url).host.orEmpty()
                            }

                            override fun onPageFinished(view: WebView, url: String) {
                                if (!resumeOnReturn || completed || view.url != url) return
                                val uri = Uri.parse(url)
                                if (uri.scheme == "https" && uri.host == "libspace.haut.edu.cn" &&
                                    uri.path?.startsWith("/mspace/") == true) {
                                    finishOnce()
                                } else if (uri.host == "mapp.haut.edu.cn") {
                                    visible = true
                                }
                            }
                        }
                        loadUrl(url)
                    }
                },
                onRelease = { completed = true; it.stopLoading(); it.destroy() },
            )
        }
    }
    if (!visible) {
        Surface(Modifier.fillMaxSize()) {
            Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                androidx.compose.material3.CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text("正在连接学校图书馆…")
                TextButton(onClick = onClose) { Text("取消") }
            }
        }
    }
    }
}
