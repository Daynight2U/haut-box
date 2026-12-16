package cn.edu.haut.hautbox

import cn.edu.haut.hautbox.data.campus.UtilityMeterRecord
import cn.edu.haut.hautbox.data.campus.WanxiaoUtilityClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class WanxiaoUtilityTest {

    @Test
    fun `encodeFormBody keeps customerCode 43 in POST body`() {
        val payload = WanxiaoUtilityClient.buildGetBindRoomPayload("202400112233")
        val encoded = WanxiaoUtilityClient.encodeFormBody(
            WanxiaoUtilityClient.HAUT_CUSTOMER_CODE,
            "getbindroom",
            payload.toString(),
        ).decodeToString()

        assertTrue(encoded.contains("customercode=43"))
        assertTrue(encoded.contains("method=getbindroom"))
        assertTrue(encoded.contains("202400112233"))
    }

    @Test
    fun `parseBoundRooms and parseMeterRecord extract room and meters`() {
        val bindJson = """
            {
              "code_": "0",
              "result_": "true",
              "body": "{\"result\":\"0\",\"existflag\":\"1\",\"roomverify\":\"R-998\",\"roomfullname\":\"莲花街2号楼408\"}"
            }
        """.trimIndent()
        val bindBody = WanxiaoUtilityClient.parseEnvelopeBody(bindJson)
        val rooms = WanxiaoUtilityClient.parseBoundRooms(bindBody)
        assertEquals(1, rooms.size)
        assertEquals("R-998", rooms.first().roomVerify)
        assertEquals("莲花街2号楼408", rooms.first().roomName)

        val meterJson = """
            {
              "code_": "0",
              "result_": "true",
              "body": "{\"result\":\"0\",\"devicelist\":[{\"type\":\"0\",\"oddl\":\"64.5\"},{\"type\":\"1\",\"oddl\":\"11.2\"}]}"
            }
        """.trimIndent()
        val meterBody = WanxiaoUtilityClient.parseEnvelopeBody(meterJson)
        val rec = WanxiaoUtilityClient.parseMeterRecord(meterBody, rooms.first().roomName)
        assertEquals(64.5, rec.electricKwh, 0.01)
        assertEquals(11.2, rec.waterTons ?: 0.0, 0.01)
    }

    @Test
    fun `analyze computes daily burn rate and low balance warning`() {
        val dayMs = 86_400_000L
        val t0 = Instant.parse("2026-11-01T08:00:00Z").toEpochMilli()
        val records = listOf(
            UtilityMeterRecord("1", t0, "莲2-408", 28.0, 9.0),
            UtilityMeterRecord("2", t0 + dayMs * 2, "莲2-408", 18.0, 8.2),
        )
        val summary = WanxiaoUtilityClient.analyze(records)
        assertNotNull(summary.dailyBurnKwh)
        assertEquals(5.0, summary.dailyBurnKwh!!, 0.1)
        assertEquals(3, summary.estimatedDaysLeft)
        assertTrue(summary.isLowBalance)

        val highSummary = WanxiaoUtilityClient.analyze(
            listOf(UtilityMeterRecord("3", t0, "莲2-408", 82.0, null)),
        )
        assertFalse(highSummary.isLowBalance)
    }
}
