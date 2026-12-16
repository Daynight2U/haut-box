package cn.edu.haut.hautbox

import cn.edu.haut.hautbox.core.auth.ZfRsa
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import javax.crypto.Cipher

class ZfRsaTest {

    @Test
    fun encryptsAndDecryptsWithStandardPkcs1Padding() {
        val kpg = KeyPairGenerator.getInstance("RSA").apply { initialize(1024) }
        val pair = kpg.generateKeyPair()
        val pub = pair.public as RSAPublicKey
        val priv = pair.private as RSAPrivateKey

        val modBytes = pub.modulus.toByteArray().let {
            if (it.size > 1 && it[0] == 0.toByte()) it.copyOfRange(1, it.size) else it
        }
        val expBytes = pub.publicExponent.toByteArray().let {
            if (it.size > 1 && it[0] == 0.toByte()) it.copyOfRange(1, it.size) else it
        }

        val rsa = ZfRsa(
            modulusB64 = Base64.getEncoder().encodeToString(modBytes),
            exponentB64 = Base64.getEncoder().encodeToString(expBytes),
        )

        val plain = "HGD202401!@#abc"
        val ct1 = rsa.encrypt(plain)
        val ct2 = rsa.encrypt(plain)
        // 随机 PKCS#1 v1.5 填充每次密文应不同
        assertNotEquals(ct1, ct2)

        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding").apply {
            init(Cipher.DECRYPT_MODE, priv)
        }
        val dec1 = String(cipher.doFinal(Base64.getDecoder().decode(ct1)), Charsets.UTF_8)
        val dec2 = String(cipher.doFinal(Base64.getDecoder().decode(ct2)), Charsets.UTF_8)
        assertEquals(plain, dec1)
        assertEquals(plain, dec2)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOverlongPassword() {
        val kpg = KeyPairGenerator.getInstance("RSA").apply { initialize(512) }
        val pub = kpg.generateKeyPair().public as RSAPublicKey
        val rsa = ZfRsa(
            modulusB64 = Base64.getEncoder().encodeToString(pub.modulus.toByteArray()),
            exponentB64 = Base64.getEncoder().encodeToString(pub.publicExponent.toByteArray()),
        )
        rsa.encrypt("a".repeat(80))
    }
}
