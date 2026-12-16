package cn.edu.haut.hautbox.wifi

import android.content.Context
import cn.edu.haut.hautbox.core.security.SecureStore

/**
 * 校园网认证配置。密码经 AndroidKeyStore AES-256-GCM 加密落盘，不再依赖 deprecated security-crypto。
 */
class AuthConfig(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val secure = SecureStore(context.applicationContext, FILE_SECURE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(v) = prefs.edit().putBoolean("enabled", v).apply()

    var ssid: String
        get() = prefs.getString("ssid", "") ?: ""
        set(v) = prefs.edit().putString("ssid", v).apply()

    var autoDiscover: Boolean
        get() = prefs.getBoolean("auto_discover", true)
        set(v) = prefs.edit().putBoolean("auto_discover", v).apply()

    var host: String
        get() = prefs.getString("host", DEFAULT_HOST) ?: DEFAULT_HOST
        set(v) = prefs.edit().putString("host", v).apply()

    var port: String
        get() = prefs.getString("port", DEFAULT_PORT) ?: DEFAULT_PORT
        set(v) = prefs.edit().putString("port", v).apply()

    var acId: String
        get() = prefs.getString("ac_id", DEFAULT_AC_ID) ?: DEFAULT_AC_ID
        set(v) = prefs.edit().putString("ac_id", v).apply()

    var user: String
        get() = prefs.getString("user", "") ?: ""
        set(v) = prefs.edit().putString("user", v).apply()

    var pass: String
        get() = secure.getString("pass") ?: ""
        set(v) {
            if (v.isEmpty()) secure.remove("pass") else secure.putString("pass", v)
        }

    val ready: Boolean
        get() = user.isNotEmpty() && pass.isNotEmpty() && host.isNotEmpty()

    companion object {
        private const val FILE = "haut_wifi_cfg_v2"
        private const val FILE_SECURE = "haut_wifi_secret_v2"
        const val DEFAULT_HOST = "172.16.154.130"
        const val DEFAULT_PORT = "69"
        const val DEFAULT_AC_ID = "1"
    }
}
