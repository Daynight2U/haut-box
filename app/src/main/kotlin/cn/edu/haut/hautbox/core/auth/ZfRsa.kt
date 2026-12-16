package cn.edu.haut.hautbox.core.auth

import java.math.BigInteger
import java.security.SecureRandom
import java.util.Base64

/**
 * 正方教务密码 RSA/ECB/PKCS1Padding 加密。
 * 与学校前端 jsbn（base64 modulus/exponent -> hex -> RSA）等价，零三方依赖。
 */
class ZfRsa(modulusB64: String, exponentB64: String) {

    private val n: BigInteger
    private val e: BigInteger
    private val keyByteLen: Int
    private val random = SecureRandom()

    init {
        val dec = Base64.getDecoder()
        n = BigInteger(1, dec.decode(modulusB64.trim()))
        e = BigInteger(1, dec.decode(exponentB64.trim()))
        keyByteLen = (n.bitLength() + 7) ushr 3
        require(keyByteLen >= 12) { "RSA 公钥长度异常" }
    }

    /** 返回 Base64 密文（PKCS#1 v1.5 Type 2 填充） */
    fun encrypt(plain: String): String {
        val msg = plain.toByteArray(Charsets.UTF_8)
        require(msg.size <= keyByteLen - 11) { "密码过长，超出口令上限" }

        val block = ByteArray(keyByteLen)
        block[0] = 0x00
        block[1] = 0x02

        val psLen = keyByteLen - msg.size - 3
        var idx = 2
        val single = ByteArray(1)
        while (idx < 2 + psLen) {
            random.nextBytes(single)
            val b = single[0]
            if (b != 0.toByte()) {
                block[idx++] = b
            }
        }
        block[idx++] = 0x00
        System.arraycopy(msg, 0, block, idx, msg.size)

        val m = BigInteger(1, block)
        val c = m.modPow(e, n)
        return Base64.getEncoder().encodeToString(toFixedLengthBytes(c, keyByteLen))
    }

    companion object {
        private fun toFixedLengthBytes(v: BigInteger, len: Int): ByteArray {
            val raw = v.toByteArray()
            if (raw.size == len) return raw
            val out = ByteArray(len)
            if (raw.size > len) {
                // BigInteger 可能前置一个符号字节 0x00
                System.arraycopy(raw, raw.size - len, out, 0, len)
            } else {
                System.arraycopy(raw, 0, out, len - raw.size, raw.size)
            }
            return out
        }
    }
}
