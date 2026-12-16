package cn.edu.haut.hautbox.data.campus

import cn.edu.haut.hautbox.data.model.Course

enum class HautCampus(val label: String, val address: String) {
    LIANHUAJIE("莲花街校区", "郑州市高新区莲花街 100 号"),
    SONGSHANLU("嵩山路校区", "郑州市中原区嵩山南路 140 号"),
}

data class StudyBuildingInfo(
    val campus: HautCampus,
    val name: String,
    val floors: String,
    val roomsHint: String,
    val features: List<String>,
)

data class CanteenInfo(
    val campus: HautCampus,
    val name: String,
    val highlight: String,
    val hours: String,
)

data class CampusHotline(
    val name: String,
    val phone: String,
    val note: String,
)

data class BuildingSwitchHint(
    val fromBuilding: String,
    val toBuilding: String,
    val message: String,
)

/**
 * 河南工业大学双校区实用目录：公共自习教室参考、在营食堂、校园热线与课间换楼识别。
 */
object CampusDirectory {

    val studyBuildings: List<StudyBuildingInfo> = listOf(
        StudyBuildingInfo(
            campus = HautCampus.LIANHUAJIE,
            name = "图书馆（1F-6F 自习区）",
            floors = "2F–6F 开放阅览自习",
            roomsHint = "中庭阅览区 · 研讨间 · 考研自习区",
            features = listOf("插座充足", "空调恒温", "静音"),
        ),
        StudyBuildingInfo(
            campus = HautCampus.LIANHUAJIE,
            name = "莲 4 号教学楼（4号楼）",
            floors = "1F–5F 公共教室",
            roomsHint = "4-101 ~ 4-518 多媒体阶梯教室",
            features = listOf("黑板/大屏", "课间自习首选"),
        ),
        StudyBuildingInfo(
            campus = HautCampus.LIANHUAJIE,
            name = "莲 8 号教学楼（8号楼）",
            floors = "1F–5F",
            roomsHint = "8-102 ~ 8-420 公共教室",
            features = listOf("靠北区食堂", "采光佳"),
        ),
        StudyBuildingInfo(
            campus = HautCampus.LIANHUAJIE,
            name = "莲 32 号教学楼（土建楼）",
            floors = "1F–5F",
            roomsHint = "32-201 ~ 32-528",
            features = listOf("靠近实验区", "座位宽敞"),
        ),
        StudyBuildingInfo(
            campus = HautCampus.LIANHUAJIE,
            name = "莲 1 号教学楼（1号楼）",
            floors = "1F–4F",
            roomsHint = "1-104 ~ 1-416",
            features = listOf("近南门", "空调覆盖"),
        ),
        StudyBuildingInfo(
            campus = HautCampus.SONGSHANLU,
            name = "嵩山路教学楼（主楼/西楼）",
            floors = "1F–6F",
            roomsHint = "201 ~ 512 公共自习教室",
            features = listOf("老校区核心", "安静"),
        ),
        StudyBuildingInfo(
            campus = HautCampus.SONGSHANLU,
            name = "嵩山路校区图书馆阅览室",
            floors = "2F–4F",
            roomsHint = "综合阅览室 · 电子阅览室",
            features = listOf("电源插座", "空调开放"),
        ),
    )

    val canteens: List<CanteenInfo> = listOf(
        CanteenInfo(HautCampus.LIANHUAJIE, "第一餐厅（一餐）", "风味小吃 · 刀削面 · 瓦罐汤", "06:30 - 21:00"),
        CanteenInfo(HautCampus.LIANHUAJIE, "第四餐厅（四餐）", "大众自选 · 黄焖鸡 · 麻辣烫", "06:30 - 21:30"),
        CanteenInfo(HautCampus.LIANHUAJIE, "第五餐厅（五餐）", "教工窗口 · 盖浇饭 · 清真风味", "06:40 - 21:00"),
        CanteenInfo(HautCampus.LIANHUAJIE, "第六餐厅（六餐）", "北区主力 · 烤盘饭 · 轻食沙拉", "06:30 - 22:00"),
        CanteenInfo(HautCampus.SONGSHANLU, "嵩山路学生餐厅", "家常热炒 · 面食窗口", "06:30 - 20:30"),
    )

    val hotlines: List<CampusHotline> = listOf(
        CampusHotline("校园网与信息化中心", "0371-67756150", "校园网开户、密码重置与网关故障"),
        CampusHotline("教务处考务与学籍", "0371-67756210", "选课、成绩核查与考务咨询"),
        CampusHotline("莲花街校医院急诊", "0371-67756120", "校医院 24 小时值班与报销咨询"),
        CampusHotline("后勤水电与宿舍报修", "0371-67756114", "宿舍水电故障、空调与门锁报修"),
        CampusHotline("学校总值班 / 保卫处", "0371-67756110", "校园紧急求助与失物招领"),
    )

    /** 从教室名称提取教学楼标识，例如 "莲32号教学楼528" -> "莲32号楼" */
    fun extractBuilding(room: String?): String? {
        if (room.isNullOrBlank()) return null
        val r = room.trim()
        val m = Regex("""^(莲?\d{1,2})\s*号?\s*教学?楼?""").find(r)
        if (m != null) {
            val num = m.groupValues[1]
            return if (num.startsWith("莲")) "${num}号楼" else "${num}号楼"
        }
        return when {
            r.contains("实验楼") -> "实验楼"
            r.contains("图书馆") -> "图书馆"
            r.contains("网球场") || r.contains("体育") -> "体育场馆"
            else -> r.take(5)
        }
    }

    /** 检测相邻两节课是否需要跨楼栋赶课 */
    fun detectBuildingSwitch(current: Course, next: Course?): BuildingSwitchHint? {
        if (next == null) return null
        val b1 = extractBuilding(current.room) ?: return null
        val b2 = extractBuilding(next.room) ?: return null
        if (b1 == b2) return null
        return BuildingSwitchHint(
            fromBuilding = b1,
            toBuilding = b2,
            message = "下节课需换楼：$b1 → $b2，请提前预留步行时间",
        )
    }

    /** 判断某大节（如 1..2 节）个人课表是否无课 */
    fun isUserFreeAt(courses: List<Course>, week: Int, day: Int, periodStart: Int, periodEnd: Int): Boolean {
        return courses.none { c ->
            c.day == day && c.activeIn(week) && !(c.endPeriod < periodStart || c.startPeriod > periodEnd)
        }
    }
}
