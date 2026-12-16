package cn.edu.haut.hautbox

import cn.edu.haut.hautbox.wifi.SrunAuth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SrunAuthTest {

    @Test
    fun encodeUsernameShiftsBytesByFourWithPrefix() {
        val enc = SrunAuth.encodeUsername("20240001")
        assertTrue(enc.startsWith("{SRUN3}\r\n"))
        // '2'(50)+4='6', '0'(48)+4='4', '2'(50)+4='6', '4'(52)+4='8', '0'->'4', '0'->'4', '0'->'4', '1'(49)+4='5'
        assertEquals("{SRUN3}\r\n64684445", enc)
    }

    @Test
    fun encodePasswordMatchesSrun3kInterleavedXor() {
        // 手动算首字节 'a'(97) ^ key[9]('0'=48) = 0x51 -> lo=1+0x36=0x37('7'), hi=5+0x63=0x68('h') -> "7h"
        val enc = SrunAuth.encodePassword("a")
        assertEquals("7h", enc)

        // 两字节 'ab': i=1(odd) 'b'(98) ^ key[8]('9'=57) = 0x5b -> lo=11+0x36=0x41('A'), hi=5+0x63=0x68('h') -> hi then lo = "hA"
        assertEquals("7hhA", SrunAuth.encodePassword("ab"))
    }
}
