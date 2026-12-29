package cn.edu.haut.hautbox.core.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 零三方依赖的本机安全存储：
 * 基于 AndroidKeyStore AES-256-GCM 加密会话 Cookie 与校园网认证密码。
 * 若极少数定制 ROM 或测试环境中 KeyStore 不可用，则安全降级到应用私有目录存储。
 */
class SecureStore(context: Context, prefsName: String = "haut_secure_v2") {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    /** 教务凭据禁止明文降级。加密失败时也清掉旧账号的数据。 */
    fun putEncrypted(key: String, value: String): Boolean {
        val sealed = runCatching { encrypt(value) }.getOrNull()
        prefs.edit().remove("$PREFIX_FALLBACK$key").putString("$PREFIX_ENC$key", sealed).apply()
        return sealed != null
    }

    fun putString(key: String, value: String) {
        val sealed = runCatching { encrypt(value) }.getOrNull()
        if (sealed != null) {
            prefs.edit()
                .putString("$PREFIX_ENC$key", sealed)
                .remove("$PREFIX_FALLBACK$key")
                .apply()
        } else {
            prefs.edit()
                .putString("$PREFIX_FALLBACK$key", value)
                .remove("$PREFIX_ENC$key")
                .apply()
        }
    }

    fun getString(key: String): String? {
        val sealed = prefs.getString("$PREFIX_ENC$key", null)
        if (sealed != null) {
            val plain = runCatching { decrypt(sealed) }.getOrNull()
            if (plain != null) return plain
        }
        return prefs.getString("$PREFIX_FALLBACK$key", null)
    }

    fun remove(key: String) {
        prefs.edit()
            .remove("$PREFIX_ENC$key")
            .remove("$PREFIX_FALLBACK$key")
            .apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            .apply { init(spec) }
            .generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(ct, Base64.NO_WRAP)
        return "$ivB64:$ctB64"
    }

    private fun decrypt(payload: String): String? {
        val sep = payload.indexOf(':')
        if (sep <= 0) return null
        val iv = Base64.decode(payload.substring(0, sep), Base64.NO_WRAP)
        val ct = Base64.decode(payload.substring(sep + 1), Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "hautbox_master_v2"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFIX_ENC = "enc::"
        private const val PREFIX_FALLBACK = "raw::"
    }
}
