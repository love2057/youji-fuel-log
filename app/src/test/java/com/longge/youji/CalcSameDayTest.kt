package com.longge.youji

import com.longge.youji.data.EnergyKind
import com.longge.youji.data.EnergyRecord
import com.longge.youji.domain.StatsRange
import com.longge.youji.domain.buildSegments
import com.longge.youji.domain.computePeriod
import com.longge.youji.domain.computeRangeStats
import org.junit.Assert.assertEquals
import org.junit.Test

class CalcSameDayTest {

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

    /** 同一天加两次油：间隔只有 3 小时，日均行程必须按 1 天算 */
    @Test
    fun sameDayTwoFillUps() {
        val day = 1_766_000_000_000L // 任意基准时间
        val a = rec("a", day, 1000.0, 40.0, 300.0)
        val b = rec("b", day + 3 * 3600_000L, 1400.0, 30.0, 230.0)

        val seg = buildSegments(listOf(a, b)).single()
        assertEquals("不足一天要当成 1 天", 1.0, seg.days, 0.0001)
        assertEquals(400.0, seg.mileage, 0.0001)
        assertEquals(400.0, seg.mileage / seg.days, 0.0001)

        val period = computePeriod(listOf(a, b)).stats!!
        assertEquals(1.0, period.days, 0.0001)
        assertEquals(400.0, period.dailyKm, 0.0001)

        val range = computeRangeStats(listOf(a, b), emptyList(), StatsRange.ALL)
        assertEquals(400.0, range.avgKmPerDay, 0.0001)
    }

    /** 正常的 5 天周期不受影响 */
    @Test
    fun normalPeriodUnchanged() {
        val day = 1_766_000_000_000L
        val a = rec("a", day, 1000.0, 40.0, 300.0)
        val b = rec("b", day + 5 * 86_400_000L, 1500.0, 35.0, 260.0)

        val seg = buildSegments(listOf(a, b)).single()
        assertEquals(5.0, seg.days, 0.0001)
        assertEquals(100.0, seg.mileage / seg.days, 0.0001)
    }
}
