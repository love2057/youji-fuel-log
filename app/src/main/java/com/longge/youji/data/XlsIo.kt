package com.longge.youji.data

import com.longge.youji.domain.buildSegments
import jxl.Cell
import jxl.CellType
import jxl.DateCell
import jxl.Workbook
import jxl.WorkbookSettings
import jxl.write.Label
import jxl.write.WritableSheet
import jxl.write.WritableWorkbook
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * 小熊油耗 Excel（.xls / BIFF8）读写。
 *
 * 表结构照抄小熊导出的样子，一辆车两个工作表：
 *   「车名-油耗记录」13 列：日期时间 总里程 机显单价 加油量 机显金额 实付金额 油号 加满 亮灯 漏记 油耗 加油站名称 备注
 *   「车名-费用记录」 4 列：日期时间 费用类型名称 金额 备注
 * 这样导出的文件能直接喂给小熊，小熊导出的文件也能原样读回来。
 */
object XlsIo {

    private const val ENERGY_SUFFIX = "-油耗记录"
    private const val EXPENSE_SUFFIX = "-费用记录"

    private val ENERGY_HEADER = listOf(
        "日期时间", "总里程", "机显单价", "加油量", "机显金额", "实付金额",
        "油号", "加满", "亮灯", "漏记", "油耗", "加油站名称", "备注",
    )
    private val EXPENSE_HEADER = listOf("日期时间", "费用类型名称", "金额", "备注")

    private val TIME_PATTERNS = listOf(
        "yyyy-MM-dd HH:mm:ss",
        "yyyy/MM/dd HH:mm:ss",
        "yyyy-MM-dd HH:mm",
        "yyyy/MM/dd HH:mm",
        "yyyy-MM-dd",
        "yyyy/MM/dd",
        "yyyy年M月d日",
    )

    /** 导入结果，用于给用户一句人话反馈 */
    data class Summary(
        val vehicles: Int = 0,
        val energy: Int = 0,
        val expenses: Int = 0,
        val skipped: Int = 0,
    ) {
        val touched: Boolean get() = vehicles > 0 || energy > 0 || expenses > 0
        fun text(): String = buildString {
            if (vehicles > 0) append("新增 $vehicles 辆车，")
            append("导入油费记录 $energy 条、支出 $expenses 条")
            if (skipped > 0) append("，跳过重复 $skipped 条")
        }
    }

    // ------------------------------------------------------------------ 导出

    fun write(out: OutputStream, data: AppData) {
        val settings = WorkbookSettings().apply { encoding = "UTF-8" }
        val wb: WritableWorkbook = Workbook.createWorkbook(out, settings)
        val used = HashSet<String>()
        var index = 0

        // 没有任何车辆时也给一个空表，避免生成非法文件
        val vehicles = data.vehicles.ifEmpty {
            listOf(Vehicle(id = "", name = "我的车", type = VehicleType.GASOLINE))
        }

        vehicles.forEach { v ->
            val recs = data.energyRecords
                .filter { v.id.isEmpty() || it.vehicleId == v.id }
                .sortedBy { it.time }
            val exps = data.expenses
                .filter { v.id.isEmpty() || it.vehicleId == v.id }
                .sortedBy { it.time }

            val name = sanitize(v.name).ifBlank { "车辆" }
            val perHundred = buildSegments(recs).associate { it.toTime to it.fuelPer100 }

            run {
                val ws = wb.createSheet(unique(used, "$name$ENERGY_SUFFIX"), index++)
                writeHeader(ws, ENERGY_HEADER)
                recs.forEachIndexed { i, r ->
                    val row = i + 1
                    ws.addCell(Label(0, row, formatTime(r.time)))
                    ws.addCell(Label(1, row, num0(r.odometer)))
                    ws.addCell(Label(2, row, num2(r.unitPrice)))
                    ws.addCell(Label(3, row, num2(r.volume)))
                    ws.addCell(Label(4, row, num2(r.displayAmount)))
                    ws.addCell(Label(5, row, num2(r.actualAmount)))
                    ws.addCell(Label(6, row, r.grade))
                    ws.addCell(Label(7, row, if (r.isFull) "是" else "否"))
                    ws.addCell(Label(8, row, if (r.isLowWarning) "是" else "否"))
                    ws.addCell(Label(9, row, if (r.prevRecorded) "否" else "是"))
                    val p = perHundred[r.time]
                    ws.addCell(Label(10, row, if (p != null && p > 0.0) num2(p) else ""))
                    ws.addCell(Label(11, row, r.station))
                    ws.addCell(Label(12, row, r.note))
                }
                widths(ws, intArrayOf(20, 10, 10, 10, 11, 11, 8, 7, 7, 7, 8, 26, 24))
            }

            run {
                val ws = wb.createSheet(unique(used, "$name$EXPENSE_SUFFIX"), index++)
                writeHeader(ws, EXPENSE_HEADER)
                exps.forEachIndexed { i, e ->
                    val row = i + 1
                    ws.addCell(Label(0, row, formatTime(e.time)))
                    ws.addCell(Label(1, row, toXiaoXiongCategory(e.category)))
                    ws.addCell(Label(2, row, num2(e.amount)))
                    ws.addCell(Label(3, row, e.note))
                }
                widths(ws, intArrayOf(20, 18, 10, 28))
            }
        }

        wb.write()
        wb.close()
    }

    private fun writeHeader(ws: WritableSheet, header: List<String>) {
        header.forEachIndexed { c, h -> ws.addCell(Label(c, 0, h)) }
    }

    private fun widths(ws: WritableSheet, widths: IntArray) {
        widths.forEachIndexed { c, w ->
            runCatching { ws.setColumnView(c, w) }
        }
    }

    // ------------------------------------------------------------------ 导入

    fun read(input: InputStream, current: AppData): Pair<AppData, Summary> {
        val wb = Workbook.getWorkbook(input)
        val vehicles = current.vehicles.toMutableList()
        val energy = current.energyRecords.toMutableList()
        val expenses = current.expenses.toMutableList()

        var newVehicles = 0
        var addEnergy = 0
        var addExpenses = 0
        var skipped = 0

        val energyKeys = energy.map { "${it.vehicleId}|${it.time}|${it.odometer}" }.toHashSet()
        val expenseKeys = expenses.map { "${it.vehicleId}|${it.time}|${it.category}|${it.amount}" }.toHashSet()

        try {
            wb.sheetNames.forEach { rawName ->
                val sheetName = rawName.trim()
                val isEnergy = sheetName.endsWith(ENERGY_SUFFIX)
                val isExpense = sheetName.endsWith(EXPENSE_SUFFIX)
                if (!isEnergy && !isExpense) return@forEach

                val vName = sheetName
                    .removeSuffix(if (isEnergy) ENERGY_SUFFIX else EXPENSE_SUFFIX)
                    .trim()
                    .ifBlank { "导入车辆" }

                var vehicle = vehicles.firstOrNull { it.name.trim() == vName }
                if (vehicle == null) {
                    vehicle = Vehicle(
                        id = UUID.randomUUID().toString(),
                        name = vName,
                        type = VehicleType.GASOLINE,
                        createdAt = 0L,
                    )
                    vehicles += vehicle
                    newVehicles++
                }
                val vid = vehicle.id
                val sheet = wb.getSheet(rawName)
                val rows = sheet.rows

                if (isEnergy) {
                    for (r in 1 until rows) {
                        val time = readTime(sheet.getRow(r)) ?: run { skipped++; continue }
                        val odo = readNum(sheet, r, 1)
                        if (odo <= 0.0) {
                            skipped++
                            continue
                        }
                        val key = "$vid|$time|$odo"
                        if (!energyKeys.add(key)) {
                            skipped++
                            continue
                        }
                        energy += EnergyRecord(
                            id = UUID.randomUUID().toString(),
                            vehicleId = vid,
                            kind = EnergyKind.FUEL,
                            time = time,
                            odometer = odo,
                            unitPrice = readNum(sheet, r, 2),
                            volume = readNum(sheet, r, 3),
                            displayAmount = readNum(sheet, r, 4),
                            actualAmount = readNum(sheet, r, 5).let {
                                if (it > 0.0) it else readNum(sheet, r, 4)
                            },
                            isFull = readBool(sheet, r, 7),
                            isLowWarning = readBool(sheet, r, 8),
                            grade = readText(sheet, r, 6),
                            station = readText(sheet, r, 11),
                            prevRecorded = !readBool(sheet, r, 9),
                            note = readText(sheet, r, 12),
                        )
                        addEnergy++
                    }
                } else {
                    for (r in 1 until rows) {
                        val time = readTime(sheet.getRow(r)) ?: run { skipped++; continue }
                        val amount = readNum(sheet, r, 2)
                        if (amount <= 0.0) {
                            skipped++
                            continue
                        }
                        val category = fromXiaoXiongCategory(readText(sheet, r, 1))
                        val key = "$vid|$time|$category|$amount"
                        if (!expenseKeys.add(key)) {
                            skipped++
                            continue
                        }
                        expenses += ExpenseRecord(
                            id = UUID.randomUUID().toString(),
                            vehicleId = vid,
                            time = time,
                            category = category,
                            amount = amount,
                            note = readText(sheet, r, 3),
                        )
                        addExpenses++
                    }
                }
            }
        } finally {
            runCatching { wb.close() }
        }

        // 记录最早时间回填成车辆的创建时间，「相伴天数」才不会从今天开始算
        val patched = vehicles.map { v ->
            val first = energy.filter { it.vehicleId == v.id }.minOfOrNull { it.time }
            if (v.createdAt == 0L && first != null) v.copy(createdAt = first) else v
        }

        val result = current.copy(
            vehicles = patched,
            energyRecords = energy,
            expenses = expenses,
        )
        return result to Summary(newVehicles, addEnergy, addExpenses, skipped)
    }

    // ------------------------------------------------------------------ 单元格取值

    private fun readText(sheet: jxl.Sheet, row: Int, col: Int): String {
        if (col >= sheet.columns) return ""
        return runCatching { sheet.getCell(col, row).contents?.trim() ?: "" }.getOrDefault("")
    }

    private fun readNum(sheet: jxl.Sheet, row: Int, col: Int): Double {
        val raw = readText(sheet, row, col)
            .replace(",", "")
            .replace("¥", "")
            .replace("元", "")
            .trim()
        return raw.toDoubleOrNull() ?: 0.0
    }

    private fun readBool(sheet: jxl.Sheet, row: Int, col: Int): Boolean {
        val raw = readText(sheet, row, col)
        return raw == "是" || raw == "1" || raw.equals("true", true) || raw == "TRUE"
    }

    private fun readTime(row: Array<Cell>): Long? {
        val cell = row.firstOrNull() ?: return null
        if (cell.type == CellType.DATE) {
            return (cell as DateCell).date.time
        }
        val text = cell.contents?.trim().orEmpty()
        if (text.isEmpty()) return null
        TIME_PATTERNS.forEach { pattern ->
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.CHINA).parse(text)
            }.getOrNull()
            if (parsed != null) return parsed.time
        }
        return null
    }

    // ------------------------------------------------------------------ 杂项

    private fun formatTime(ms: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date(ms))

    private fun num0(v: Double): String = String.format(Locale.CHINA, "%.0f", v)

    private fun num2(v: Double): String = String.format(Locale.CHINA, "%.2f", v)

    /** 工作表名最长 31 字，且不能带这几个符号 */
    private fun sanitize(name: String): String =
        name.replace(Regex("[\\\\/\\[\\]:*?]"), "_").take(24)

    private fun unique(used: MutableSet<String>, name: String): String {
        var candidate = name.take(31)
        var i = 2
        while (!used.add(candidate)) {
            val suffix = "($i)"
            candidate = name.take(31 - suffix.length) + suffix
            i++
        }
        return candidate
    }

    /** 我方类别 → 小熊的费用类型名称 */
    private fun toXiaoXiongCategory(ours: String): String = when (ours) {
        "保险", "保险和交通规费" -> "保险和交通规费"
        "维修保养" -> "维修保养"
        "交通罚款" -> "交通罚款"
        "高速费" -> "高速费"
        "其他" -> "其他"
        else -> ours
    }

    /** 小熊的费用类型名称 → 我方类别 */
    private fun fromXiaoXiongCategory(theirs: String): String = when {
        theirs.contains("保险") -> "保险"
        theirs.contains("保养") || theirs.contains("维修") -> "维修保养"
        theirs.contains("罚款") -> "交通罚款"
        theirs.contains("高速") -> "高速费"
        theirs.isBlank() -> "其他"
        else -> theirs
    }
}
