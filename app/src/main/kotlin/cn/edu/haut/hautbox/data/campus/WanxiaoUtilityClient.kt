package cn.edu.haut.hautbox.data.campus

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

data class UtilityBoundRoom(
    val roomVerify: String,
    val roomName: String,
)

data class UtilityMeterRecord(
    val id: String,
    val timestampMillis: Long,
    val roomName: String,
    val electricKwh: Double,
    val waterTons: Double?,
    val source: String = "手工记录",
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("ts", timestampMillis)
        .put("room", roomName)
        .put("elec", electricKwh)
        .put("water", waterTons ?: JSONObject.NULL)
        .put("src", source)

    companion object {
        fun fromJson(o: JSONObject): UtilityMeterRecord? {
            val id = o.optString("id", "").ifEmpty { return null }
            return UtilityMeterRecord(
                id = id,
                timestampMillis = o.optLong("ts", System.currentTimeMillis()),
                roomName = o.optString("room", "未命名宿舍"),
                electricKwh = o.optDouble("elec", 0.0),
                waterTons = if (o.isNull("water")) null else o.optDouble("water"),
                source = o.optString("src", "手工记录"),
            )
        }
    }
}

data class UtilitySummary(
    val latest: UtilityMeterRecord?,
    val dailyBurnKwh: Double?,
    val estimatedDaysLeft: Int?,
    val isLowBalance: Boolean,
)

/**
 * 河南工业大学宿舍智能水电（完美校园 customerCode = 43）协议客户端与本地读数分析。
 * 强制使用纯 HTTPS POST 表单请求体，绝不在 URL 拼接任何账号或房间凭据。
 */
object WanxiaoUtilityClient {

    const val ENDPOINT = "https://xqh5.17wanxiao.com/smartWaterAndElectricityService/SWAEServlet"
    const val HAUT_CUSTOMER_CODE = "43"
    private val TS_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")

    fun encodeFormBody(customerCode: String, method: String, paramJson: String): ByteArray {
        val body = listOf(
            "customercode" to customerCode,
            "method" to method,
            "param" to paramJson,
        ).joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        return body.toByteArray(Charsets.UTF_8)
    }

    fun buildGetBindRoomPayload(account: String): JSONObject = JSONObject()
        .put("cmd", "getbindroom")
        .put("account", account.trim())

    fun buildRoomIndexPayload(
        account: String,
        roomVerify: String,
        instant: Instant = Instant.now(),
    ): JSONObject {
        val ts = instant.atZone(ZoneId.of("Asia/Shanghai")).format(TS_FMT) + "000"
        return JSONObject()
            .put("cmd", "h5_getstuindexpage")
            .put("account", account.trim())
            .put("roomverify", roomVerify.trim())
            .put("timestamp", ts)
    }

    fun queryRoomLatest(account: String): Result<UtilityMeterRecord> = runCatching {
        val clean = account.trim()
        require(clean.length >= 6) { "请输入有效的完美校园绑定手机号或学号" }
        val bindRaw = postWanxiao("getbindroom", buildGetBindRoomPayload(clean))
        val bindBody = parseEnvelopeBody(bindRaw)
        val rooms = parseBoundRooms(bindBody)
        check(rooms.isNotEmpty()) { "该账号暂未绑定宿舍，请先在完美校园 App 完成房间绑定" }

        val target = rooms.first()
        val detailRaw = postWanxiao("h5_getstuindexpage", buildRoomIndexPayload(clean, target.roomVerify))
        val detailBody = parseEnvelopeBody(detailRaw)
        parseMeterRecord(detailBody, target.roomName)
    }

    fun parseEnvelopeBody(rawResponse: String): JSONObject {
        val outer = runCatching { JSONObject(rawResponse) }
            .getOrElse { throw IllegalArgumentException("水电服务返回格式异常") }
        require(outer.optString("code_") == "0" && outer.optString("result_").equals("true", true)) {
            "水电查询未通过，请确认已在完美校园绑定房间"
        }
        val bodyRaw = outer.opt("body")
        val bodyObj = when (bodyRaw) {
            is JSONObject -> bodyRaw
            is String -> JSONObject(bodyRaw)
            else -> throw IllegalArgumentException("缺少水电业务体")
        }
        require(bodyObj.optString("result") == "0") {
            "暂未读取到水电余额数据"
        }
        return bodyObj
    }

    fun parseBoundRooms(body: JSONObject): List<UtilityBoundRoom> {
        val entries: List<JSONObject> = when (body.optString("existflag")) {
            "0" -> return emptyList()
            "1" -> listOf(body)
            "2" -> {
                val arr = body.optJSONArray("roomlist") ?: return emptyList()
                List(arr.length()) { i -> arr.optJSONObject(i) }.filterNotNull()
            }
            else -> return emptyList()
        }
        return entries.mapNotNull { obj ->
            val verify = obj.optString("roomverify", "").trim()
            if (verify.isEmpty() || verify == "null") return@mapNotNull null
            val name = listOf("roomfullname", "roomname", "roomName", "dormname")
                .firstNotNullOfOrNull { k -> obj.optString(k, "").trim().takeIf { it.isNotEmpty() && it != "null" } }
                ?: "已绑定宿舍"
            UtilityBoundRoom(roomVerify = verify, roomName = name)
        }
    }

    fun parseMeterRecord(body: JSONObject, roomName: String): UtilityMeterRecord {
        var elecKwh: Double? = null
        var waterTons: Double? = null
        val devices = body.optJSONArray("devicelist") ?: JSONArray()
        for (i in 0 until devices.length()) {
            val dev = devices.optJSONObject(i) ?: continue
            val type = dev.optString("type", "")
            val valStr = dev.optString("oddl", dev.optString("left", "")).replace(Regex("""[^0-9.\-]"""), "")
            val num = valStr.toDoubleOrNull() ?: continue
            if (type == "0" && elecKwh == null) elecKwh = num
            if (type == "1" && waterTons == null) waterTons = num
        }
        if (elecKwh == null) {
            val fallback = body.optString("odd", "").replace(Regex("""[^0-9.\-]"""), "").toDoubleOrNull()
            elecKwh = fallback ?: 0.0
        }
        return UtilityMeterRecord(
            id = "wx-${System.currentTimeMillis()}",
            timestampMillis = System.currentTimeMillis(),
            roomName = roomName,
            electricKwh = elecKwh,
            waterTons = waterTons,
            source = "在线同步",
        )
    }

    fun analyze(records: List<UtilityMeterRecord>): UtilitySummary {
        if (records.isEmpty()) {
            return UtilitySummary(null, null, null, isLowBalance = false)
        }
        val sorted = records.sortedBy { it.timestampMillis }
        val latest = sorted.last()

        // 按相邻下降记录（排除充值突变）计算日均耗电
        var totalDrop = 0.0
        var totalDays = 0.0
        for (i in 1 until sorted.size) {
            val prev = sorted[i - 1]
            val cur = sorted[i]
            val drop = prev.electricKwh - cur.electricKwh
            val hours = ChronoUnit.HOURS.between(
                Instant.ofEpochMilli(prev.timestampMillis),
                Instant.ofEpochMilli(cur.timestampMillis),
            ).coerceAtLeast(1)
            if (drop > 0.05) {
                totalDrop += drop
                totalDays += hours / 24.0
            }
        }
        val dailyBurn = if (totalDays >= 0.4) totalDrop / totalDays else null
        val daysLeft = if (dailyBurn != null && dailyBurn > 0.1) {
            (latest.electricKwh / dailyBurn).toInt().coerceIn(0, 365)
        } else null

        return UtilitySummary(
            latest = latest,
            dailyBurnKwh = dailyBurn,
            estimatedDaysLeft = daysLeft,
            isLowBalance = latest.electricKwh < 20.0,
        )
    }

    private fun postWanxiao(method: String, payload: JSONObject): String {
        val url = URL(ENDPOINT)
        val bodyBytes = encodeFormBody(HAUT_CUSTOMER_CODE, method, payload.toString())
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            instanceFollowRedirects = false
            useCaches = false
            doOutput = true
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            setFixedLengthStreamingMode(bodyBytes.size)
        }
        return try {
            conn.outputStream.use { it.write(bodyBytes) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        } finally {
            conn.disconnect()
        }
    }
}
