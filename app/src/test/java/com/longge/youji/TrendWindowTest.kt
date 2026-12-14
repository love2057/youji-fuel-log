package com.longge.youji

import com.longge.youji.data.EnergyKind
import com.longge.youji.data.EnergyRecord
import com.longge.youji.domain.StatsRange
import com.longge.youji.domain.TrendPoint
import com.longge.youji.domain.computeRangeStats
import com.longge.youji.domain.rangeStart
import com.longge.youji.domain.trendWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * 趋势窗口口径测试。
 *
 * 「半年 / 一年」必须是自然月窗口，不是「最近 N 次加满」。
 * 这两条用例锁死 [trendWindow] 的行为，并保证它和 `computeRangeStats` 用同一把尺子。
 */
class TrendWindowTest {

    private val zone: ZoneId = ZoneId.systemDefault()

    private fun at(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun rec(id: String, time: Long, odo: Double, vol: Double, amount: Double) = EnergyRecord(
        id = id,
        vehicleId = "v",
        kind = EnergyKind.FUEL,
        time = time,
        odometer = odo,
        unitPrice = amount / vol,
        volume = vol,
        displayAmount = amount,
        actualAmount = amount,
        isFull = true,
        isLowWarning = false,
        grade = "92#",
        station = "中石油",
    )

    /** 8 个月前的点要被半年档裁掉，2 个月前的点要留下；一年档两个都留 */
    @Test
    fun halfYearKeepsOnlyPointsWithinSixMonths() {
        val now = at(2026, 6, 15)
        val old = at(2025, 10, 1) // 距 now 约 8.5 个月
        val recent = at(2026, 5, 1) // 距 now 约 1.5 个月
        val points = listOf(TrendPoint(old, 8.2), TrendPoint(recent, 7.4))

        val halfYear = trendWindow(points, StatsRange.HALF_YEAR, now, zone)
        assertEquals("半年档只能留下 6 个月内的点", listOf(recent), halfYear.map { it.time })

        val oneYear = trendWindow(points, StatsRange.ONE_YEAR, now, zone)
        assertEquals("一年档两个点都在窗口内", listOf(old, recent), oneYear.map { it.time })

        val all = trendWindow(points, StatsRange.ALL, now, zone)
        assertEquals("全部档不裁剪", 2, all.size)
    }

    /** 窗口起点与 computeRangeStats 完全一致：边界点保留，往前 1 毫秒就丢 */
    @Test
    fun windowMatchesComputeRangeStatsCutoff() {
        val now = at(2026, 6, 15)
        val cutoff = requireNotNull(rangeStart(StatsRange.HALF_YEAR, now, zone))

        // 1) 点集：cutoff - 1ms 被丢弃，正好落在 cutoff 的保留
        val justBefore = TrendPoint(cutoff - 1L, 9.0)
        val onEdge = TrendPoint(cutoff, 8.0)
        val kept = trendWindow(listOf(justBefore, onEdge), StatsRange.HALF_YEAR, now, zone)
        assertEquals(listOf(onEdge.time), kept.map { it.time })

        // 2) 同一把尺子：computeRangeStats 用同样的 cutoff 过滤记录
        val before = rec("before", cutoff - 86_400_000L, 1000.0, 40.0, 300.0)
        val edge = rec("edge", cutoff, 1500.0, 30.0, 230.0)
        val stats = computeRangeStats(listOf(before, edge), emptyList(), StatsRange.HALF_YEAR, now)
        assertTrue("窗口起点之前的记录不应计入", stats.fuelCount == 1)
        assertEquals("窗口内的记录要计入", 1, stats.fuelCount)

        // 3) 顺序无关的交叉校验：窗口起点落在「6 个自然月前那天的 00:00」
        val expected = LocalDate.of(2025, 12, 15).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals("半年窗口应从 6 个自然月前当天 00:00 起算", expected, cutoff)
    }
}
