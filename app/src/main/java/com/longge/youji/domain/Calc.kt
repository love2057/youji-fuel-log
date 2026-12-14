package com.longge.youji.domain

import com.longge.youji.data.EnergyKind
import com.longge.youji.data.EnergyRecord
import com.longge.youji.data.ExpenseRecord
import com.longge.youji.data.VehicleType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * 最近一个「加满到加满」周期的统计结果。
 * 计算口径（跳枪法）：本次加满量 ÷ 两次加满之间的里程 × 100
 */
data class PeriodStats(
    val mileage: Double = 0.0,
    val days: Double = 0.0,
    val fuelVolume: Double = 0.0,
    val elecVolume: Double = 0.0,
    val fuelCost: Double = 0.0,
    val elecCost: Double = 0.0,
    val fuelPer100: Double = 0.0,
    val elecPer100: Double = 0.0,
    val costPerKm: Double = 0.0,
    val fromOdometer: Double = 0.0,
    val toOdometer: Double = 0.0,
    val fromTime: Long = 0L,
    val toTime: Long = 0L,
) {
    val dailyKm: Double get() = if (days > 0.0) mileage / days else 0.0
    val totalCost: Double get() = fuelCost + elecCost
}

/** 累计统计 */
data class CumulativeStats(
    val fuelVolume: Double = 0.0,
    val fuelCost: Double = 0.0,
    val elecVolume: Double = 0.0,
    val elecCost: Double = 0.0,
    val totalKm: Double = 0.0,
    val expenseTotal: Double = 0.0,
    val energyRecordCount: Int = 0,
    val fuelCount: Int = 0,
    val elecCount: Int = 0,
    val expenseCount: Int = 0,
    val discountTotal: Double = 0.0,
    val firstTime: Long? = null,
    val lastTime: Long? = null,
) {
    val energyCost: Double get() = fuelCost + elecCost
    val grandTotal: Double get() = energyCost + expenseTotal
}

data class PeriodResult(
    val stats: PeriodStats? = null,
    val reason: String? = null,
)

/** 一个「满油到满油」的可信区间 */
data class Segment(
    val fromTime: Long,
    val toTime: Long,
    val fromOdometer: Double,
    val toOdometer: Double,
    val mileage: Double,
    val days: Double,
    val fuelVolume: Double,
    val elecVolume: Double,
    val fuelCost: Double,
    val elecCost: Double,
) {
    val totalCost: Double get() = fuelCost + elecCost
    val fuelPer100: Double get() = if (mileage > 0.0) fuelVolume / mileage * 100.0 else 0.0
    val elecPer100: Double get() = if (mileage > 0.0) elecVolume / mileage * 100.0 else 0.0
    val costPerKm: Double get() = if (mileage > 0.0) totalCost / mileage else 0.0
}

/** 统计时间范围 */
enum class StatsRange(val label: String, val months: Int) {
    HALF_YEAR("半年", 6),
    ONE_YEAR("一年", 12),
    ALL("全部", 0),
}

/** 范围内的汇总统计，对应首页「统计」网格 */
data class RangeStats(
    val hasData: Boolean = false,
    val avgFuelPer100: Double = 0.0,
    val avgElecPer100: Double = 0.0,
    val avgCostPerKm: Double = 0.0,
    val avgKmPerDay: Double = 0.0,
    val totalKm: Double = 0.0,
    val totalDays: Double = 0.0,
    val fuelCost: Double = 0.0,
    val elecCost: Double = 0.0,
    val expenseTotal: Double = 0.0,
    val discountTotal: Double = 0.0,
    val fuelVolume: Double = 0.0,
    val elecVolume: Double = 0.0,
    val fuelCount: Int = 0,
    val elecCount: Int = 0,
    val expenseCount: Int = 0,
) {
    val energyCost: Double get() = fuelCost + elecCost
    val grandTotal: Double get() = energyCost + expenseTotal
    val costPerDay: Double get() = if (totalDays > 0.0) grandTotal / totalDays else 0.0
    val expensePerKm: Double get() = if (totalKm > 0.0) expenseTotal / totalKm else 0.0
    val fuelPerKm: Double get() = if (totalKm > 0.0) energyCost / totalKm else 0.0
}

/** 月度柱状图的一根柱 */
data class MonthBucket(
    val year: Int,
    val month: Int,
    val fuelCost: Double = 0.0,
    val elecCost: Double = 0.0,
    val expenseCost: Double = 0.0,
) {
    val energyCost: Double get() = fuelCost + elecCost
    val total: Double get() = energyCost + expenseCost
    val label: String get() = "${month}月"
    val shortYear: String get() = (year % 100).toString()
}

/** 环形图的一块 */
data class Slice(val label: String, val amount: Double)

/** 趋势图可选的口径 */
enum class TrendMode { FUEL, ELEC, COST }

/** 趋势图的一个点 */
data class TrendPoint(val time: Long, val value: Double)

/** 星级与称号 */
data class Rating(val stars: Int, val title: String)

private const val DAY_MS = 86_400_000.0

/**
 * 区间天数。不足一天一律按 1 天算。
 * 同一天加两次油时真实间隔可能只有几小时，直接相除会把「日均行程」放大成天文数字，
 * 所以这里给分母兜一个下限。
 */
private fun spanDays(fromTime: Long, toTime: Long): Double {
    val raw = (toTime - fromTime) / DAY_MS
    return if (raw > 1.0) raw else 1.0
}

// ---------------------------------------------------------------- 区间与统计

/**
 * 把记录切成若干「满 → 满」区间。
 * 只有两端都加满、且终点标记「上次已记录」的区间才可信。
 */
fun buildSegments(records: List<EnergyRecord>): List<Segment> {
    if (records.size < 2) return emptyList()
    val sorted = records.sortedWith(compareBy({ it.odometer }, { it.time }))
    val out = ArrayList<Segment>(sorted.size)
    var i = 0
    while (i < sorted.size) {
        if (!sorted[i].isFull) {
            i++
            continue
        }
        var j = i + 1
        while (j < sorted.size && !sorted[j].isFull) j++
        if (j >= sorted.size) break

        val from = sorted[i]
        val to = sorted[j]
        val mileage = to.odometer - from.odometer
        if (mileage > 0.0 && to.prevRecorded) {
            val mid = sorted.subList(i + 1, j + 1)
            val fuel = mid.filter { it.kind == EnergyKind.FUEL }
            val elec = mid.filter { it.kind == EnergyKind.ELECTRIC }
            out += Segment(
                fromTime = from.time,
                toTime = to.time,
                fromOdometer = from.odometer,
                toOdometer = to.odometer,
                mileage = mileage,
                days = spanDays(from.time, to.time),
                fuelVolume = fuel.sumOf { it.volume },
                elecVolume = elec.sumOf { it.volume },
                fuelCost = fuel.sumOf { it.actualAmount },
                elecCost = elec.sumOf { it.actualAmount },
            )
        }
        i = j
    }
    return out
}

/**
 * 统计窗口的起点：以 now 所在自然日的 00:00 为基准，往前推 [StatsRange.months] 个自然月。
 * [StatsRange.ALL]（months <= 0）表示不限时间，返回 null。
 *
 * 「统计」网格与「趋势」折线共用这一把尺子，避免点集和均值各算一套区间。
 */
fun rangeStart(
    range: StatsRange,
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): Long? {
    if (range.months <= 0) return null
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return today.minusMonths(range.months.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
}

/** 指定时间范围内的汇总；没有任何可信区间时给出基于全量的近似值 */
fun computeRangeStats(
    records: List<EnergyRecord>,
    expenses: List<ExpenseRecord>,
    range: StatsRange,
    now: Long = System.currentTimeMillis(),
): RangeStats {
    if (records.isEmpty() && expenses.isEmpty()) return RangeStats()

    val start = rangeStart(range, now)
    val inRange = records.filter { start == null || it.time >= start }
    val expInRange = expenses.filter { start == null || it.time >= start }
    val segs = buildSegments(records).filter { start == null || it.toTime >= start }

    val fuel = inRange.filter { it.kind == EnergyKind.FUEL }
    val elec = inRange.filter { it.kind == EnergyKind.ELECTRIC }

    val segKm = segs.sumOf { it.mileage }
    val segDays = segs.sumOf { it.days }
    val segFuel = segs.sumOf { it.fuelVolume }
    val segElec = segs.sumOf { it.elecVolume }
    val segCost = segs.sumOf { it.totalCost }

    // 区间不足时（只加过一次油），退回「首末里程差 + 除首笔外的总量」的粗略估算
    val fallbackKm = if (inRange.size >= 2) {
        (inRange.maxOf { it.odometer } - inRange.minOf { it.odometer }).coerceAtLeast(0.0)
    } else 0.0
    val useFallback = segs.isEmpty() && fallbackKm > 0.0
    val km = if (useFallback) fallbackKm else segKm
    val days = if (useFallback) {
        spanDays(inRange.minOf { it.time }, inRange.maxOf { it.time })
    } else segDays

    val fuelVolume = if (useFallback) {
        val sorted = inRange.sortedWith(compareBy({ it.odometer }, { it.time }))
        sorted.drop(1).filter { it.kind == EnergyKind.FUEL }.sumOf { it.volume }
    } else segFuel
    val elecVolume = if (useFallback) {
        val sorted = inRange.sortedWith(compareBy({ it.odometer }, { it.time }))
        sorted.drop(1).filter { it.kind == EnergyKind.ELECTRIC }.sumOf { it.volume }
    } else segElec

    val energyCostForKm = if (useFallback) {
        val sorted = inRange.sortedWith(compareBy({ it.odometer }, { it.time }))
        sorted.drop(1).sumOf { it.actualAmount }
    } else segCost

    return RangeStats(
        hasData = inRange.isNotEmpty() || expInRange.isNotEmpty(),
        avgFuelPer100 = if (km > 0.0) fuelVolume / km * 100.0 else 0.0,
        avgElecPer100 = if (km > 0.0) elecVolume / km * 100.0 else 0.0,
        avgCostPerKm = if (km > 0.0) energyCostForKm / km else 0.0,
        avgKmPerDay = if (days > 0.0) km / days else 0.0,
        totalKm = km,
        totalDays = days,
        fuelCost = fuel.sumOf { it.actualAmount },
        elecCost = elec.sumOf { it.actualAmount },
        expenseTotal = expInRange.sumOf { it.amount },
        discountTotal = inRange.sumOf { it.discountAmount },
        fuelVolume = fuel.sumOf { it.volume },
        elecVolume = elec.sumOf { it.volume },
        fuelCount = fuel.size,
        elecCount = elec.size,
        expenseCount = expInRange.size,
    )
}

/** 近 N 个月的柱状数据，返回按时间升序 */
fun buildMonthly(
    records: List<EnergyRecord>,
    expenses: List<ExpenseRecord>,
    months: Int = 12,
    now: Long = System.currentTimeMillis(),
): List<MonthBucket> {
    val zone = ZoneId.systemDefault()
    val current = YearMonth.from(Instant.ofEpochMilli(now).atZone(zone))
    val buckets = LinkedHashMap<YearMonth, MonthBucket>()
    for (k in months - 1 downTo 0) {
        val ym = current.minusMonths(k.toLong())
        buckets[ym] = MonthBucket(ym.year, ym.monthValue)
    }
    records.forEach { r ->
        val ym = YearMonth.from(Instant.ofEpochMilli(r.time).atZone(zone))
        val b = buckets[ym] ?: return@forEach
        buckets[ym] = if (r.kind == EnergyKind.FUEL) {
            b.copy(fuelCost = b.fuelCost + r.actualAmount)
        } else {
            b.copy(elecCost = b.elecCost + r.actualAmount)
        }
    }
    expenses.forEach { e ->
        val ym = YearMonth.from(Instant.ofEpochMilli(e.time).atZone(zone))
        val b = buckets[ym] ?: return@forEach
        buckets[ym] = b.copy(expenseCost = b.expenseCost + e.amount)
    }
    return buckets.values.toList()
}

/** 费用构成：能源费按油/电拆开，再加所有支出类别 */
fun buildComposition(
    records: List<EnergyRecord>,
    expenses: List<ExpenseRecord>,
    range: StatsRange,
    now: Long = System.currentTimeMillis(),
): List<Slice> {
    val start = rangeStart(range, now)
    val recs = records.filter { start == null || it.time >= start }
    val exps = expenses.filter { start == null || it.time >= start }

    val map = LinkedHashMap<String, Double>()
    val fuelSum = recs.filter { it.kind == EnergyKind.FUEL }.sumOf { it.actualAmount }
    val elecSum = recs.filter { it.kind == EnergyKind.ELECTRIC }.sumOf { it.actualAmount }
    if (fuelSum > 0.0) map["油费"] = fuelSum
    if (elecSum > 0.0) map["电费"] = elecSum
    exps.groupBy { it.category }.forEach { (cat, list) ->
        map[cat] = (map[cat] ?: 0.0) + list.sumOf { it.amount }
    }
    return map.map { Slice(it.key, it.value) }
        .filter { it.amount > 0.0 }
        .sortedByDescending { it.amount }
}

/** 每个满油区间的能耗点，用于趋势折线 */
fun buildTrend(records: List<EnergyRecord>, mode: TrendMode = TrendMode.FUEL): List<TrendPoint> =
    buildSegments(records).map {
        TrendPoint(
            time = it.toTime,
            value = when (mode) {
                TrendMode.FUEL -> it.fuelPer100
                TrendMode.ELEC -> it.elecPer100
                TrendMode.COST -> it.costPerKm
            },
        )
    }

/**
 * 合并最近若干个区间，得到一个平滑的「最近能耗」。
 * 混动车轮流加油/充电时，单个区间经常会缺油或缺电，
 * 只截一段算出来的元/公里没有参考意义，所以合并统计。
 */
fun computePeriodMerged(records: List<EnergyRecord>, maxSegments: Int = 3): PeriodResult {
    val segs = buildSegments(records)
    if (segs.isEmpty()) return computePeriod(records)
    val use = segs.takeLast(maxSegments)
    val mileage = use.sumOf { it.mileage }
    if (mileage <= 0.0) return computePeriod(records)
    val fuelVolume = use.sumOf { it.fuelVolume }
    val elecVolume = use.sumOf { it.elecVolume }
    val fuelCost = use.sumOf { it.fuelCost }
    val elecCost = use.sumOf { it.elecCost }
    val days = use.sumOf { it.days }
    return PeriodResult(
        stats = PeriodStats(
            mileage = mileage,
            days = days,
            fuelVolume = fuelVolume,
            elecVolume = elecVolume,
            fuelCost = fuelCost,
            elecCost = elecCost,
            fuelPer100 = fuelVolume / mileage * 100.0,
            elecPer100 = elecVolume / mileage * 100.0,
            costPerKm = (fuelCost + elecCost) / mileage,
            fromOdometer = use.first().fromOdometer,
            toOdometer = use.last().toOdometer,
            fromTime = use.first().fromTime,
            toTime = use.last().toTime,
        )
    )
}

/** 相伴天数 */
fun companionSince(createdAt: Long, now: Long = System.currentTimeMillis()): Triple<Int, Int, Int> {
    val zone = ZoneId.systemDefault()
    val from = Instant.ofEpochMilli(if (createdAt > 0L) createdAt else now).atZone(zone).toLocalDate()
    val to = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    if (to.isBefore(from)) return Triple(0, 0, 0)
    var years = to.year - from.year
    var months = to.monthValue - from.monthValue
    var days = to.dayOfMonth - from.dayOfMonth
    if (days < 0) {
        months -= 1
        val prev = to.minusMonths(1)
        days += prev.lengthOfMonth()
    }
    if (months < 0) {
        years -= 1
        months += 12
    }
    return Triple(years, months, days)
}

/** 星级与称号，纯按能耗水平给，不做社交比较 */
fun ratingOf(
    type: VehicleType,
    fuelPer100: Double,
    elecPer100: Double,
    costPerKm: Double,
): Rating = when (type) {
    VehicleType.GASOLINE -> when {
        fuelPer100 <= 0.0 -> Rating(0, "暂无数据")
        fuelPer100 <= 6.5 -> Rating(5, "省油标杆")
        fuelPer100 <= 8.0 -> Rating(4, "黄金右脚")
        fuelPer100 <= 9.5 -> Rating(3, "稳中求进")
        fuelPer100 <= 11.0 -> Rating(2, "脚下留情")
        else -> Rating(1, "首席拖拉机手")
    }
    VehicleType.EV -> when {
        elecPer100 <= 0.0 -> Rating(0, "暂无数据")
        elecPer100 <= 12.0 -> Rating(5, "能耗标兵")
        elecPer100 <= 15.0 -> Rating(4, "温柔电门")
        elecPer100 <= 18.0 -> Rating(3, "正常水平")
        elecPer100 <= 22.0 -> Rating(2, "略显激进")
        else -> Rating(1, "电耗大户")
    }
    VehicleType.HYBRID -> when {
        costPerKm <= 0.0 -> Rating(0, "暂无数据")
        costPerKm <= 0.30 -> Rating(5, "省到极致")
        costPerKm <= 0.45 -> Rating(4, "油电双省")
        costPerKm <= 0.60 -> Rating(3, "均衡表现")
        costPerKm <= 0.80 -> Rating(2, "偏油偏费")
        else -> Rating(1, "成本偏高了")
    }
}

// ---------------------------------------------------------------- 单周期

/**
 * 计算最近一个满油周期。
 *
 * 规则：
 * 1. 记录按 里程 → 时间 升序排列
 * 2. 最后一条为周期终点；从倒数第二条往前找最近一条「已加满」的记录作为起点
 * 3. 如果最后一条标记「上次加油未记录」，则无法建立周期
 * 4. 区间取 (起点, 终点]，起点那次加的油是给上一段路用的，不计入本段消耗
 */
fun computePeriod(records: List<EnergyRecord>): PeriodResult {
    if (records.isEmpty()) return PeriodResult(reason = "还没有任何记录")
    if (records.size < 2) return PeriodResult(reason = "至少需要两次记录才能算能耗")

    val sorted = records.sortedWith(compareBy({ it.odometer }, { it.time }))
    val last = sorted.last()

    if (!last.prevRecorded) {
        return PeriodResult(reason = "本次标记为「上次加油未记录」，无法建立周期")
    }

    var anchorIdx = -1
    for (i in sorted.size - 2 downTo 0) {
        if (sorted[i].isFull) {
            anchorIdx = i
            break
        }
    }
    if (anchorIdx < 0) {
        return PeriodResult(reason = "找不到上一次「加满」记录，无法计算真实能耗")
    }

    val anchor = sorted[anchorIdx]
    val mileage = last.odometer - anchor.odometer
    if (mileage <= 0.0) {
        return PeriodResult(reason = "里程数异常：本次里程没有大于上次加满时的里程")
    }

    val inRange = sorted.subList(anchorIdx + 1, sorted.size)
    val fuelRecs = inRange.filter { it.kind == EnergyKind.FUEL }
    val elecRecs = inRange.filter { it.kind == EnergyKind.ELECTRIC }

    val fuelVolume = fuelRecs.sumOf { it.volume }
    val elecVolume = elecRecs.sumOf { it.volume }
    val fuelCost = fuelRecs.sumOf { it.actualAmount }
    val elecCost = elecRecs.sumOf { it.actualAmount }

    val days = spanDays(anchor.time, last.time)

    return PeriodResult(
        stats = PeriodStats(
            mileage = mileage,
            days = days,
            fuelVolume = fuelVolume,
            elecVolume = elecVolume,
            fuelCost = fuelCost,
            elecCost = elecCost,
            fuelPer100 = if (fuelVolume > 0.0) fuelVolume / mileage * 100.0 else 0.0,
            elecPer100 = if (elecVolume > 0.0) elecVolume / mileage * 100.0 else 0.0,
            costPerKm = (fuelCost + elecCost) / mileage,
            fromOdometer = anchor.odometer,
            toOdometer = last.odometer,
            fromTime = anchor.time,
            toTime = last.time,
        )
    )
}

/** 累计统计 */
fun computeCumulative(
    records: List<EnergyRecord>,
    expenses: List<ExpenseRecord>,
): CumulativeStats {
    val sorted = records.sortedWith(compareBy({ it.odometer }, { it.time }))
    val fuel = sorted.filter { it.kind == EnergyKind.FUEL }
    val elec = sorted.filter { it.kind == EnergyKind.ELECTRIC }

    val totalKm = if (sorted.size >= 2) {
        (sorted.last().odometer - sorted.first().odometer).coerceAtLeast(0.0)
    } else 0.0

    val allTimes = (sorted.map { it.time } + expenses.map { it.time })

    return CumulativeStats(
        fuelVolume = fuel.sumOf { it.volume },
        fuelCost = fuel.sumOf { it.actualAmount },
        elecVolume = elec.sumOf { it.volume },
        elecCost = elec.sumOf { it.actualAmount },
        totalKm = totalKm,
        expenseTotal = expenses.sumOf { it.amount },
        energyRecordCount = sorted.size,
        fuelCount = fuel.size,
        elecCount = elec.size,
        expenseCount = expenses.size,
        discountTotal = sorted.sumOf { it.discountAmount },
        firstTime = allTimes.minOrNull(),
        lastTime = allTimes.maxOrNull(),
    )
}

/** 供「记录」页按月分组使用 */
fun monthKey(time: Long, zone: ZoneId = ZoneId.systemDefault()): Pair<Int, Int> {
    val d: LocalDate = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
    return d.year to d.monthValue
}
