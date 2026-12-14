package com.longge.youji.domain

import java.time.ZoneId

/**
 * 按统计档位裁剪趋势点。
 *
 * 「半年 / 一年」在语义上是**自然月**窗口，不是「最近 6 / 12 次加满」。
 * 所以这里不按点数 `takeLast(months)`，而是按 [TrendPoint.time]（即区间的 toTime）
 * 与 [rangeStart] 算出的窗口起点比较，和 `computeRangeStats` 用的是同一把尺子，
 * 保证折线上的点和虚线均值落在同一个区间里。
 *
 * @param points 全量趋势点，时间升序（`buildTrend` 的输出）
 * @param range 统计档位，[StatsRange.ALL] 表示不裁剪
 * @param nowMillis 计算窗口起点的基准时刻，默认当前时间；测试里显式传入以保证确定性
 * @param zone 计算自然月用的时区
 * @return 落在窗口内的点，顺序保持不变
 */
fun trendWindow(
    points: List<TrendPoint>,
    range: StatsRange,
    nowMillis: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): List<TrendPoint> {
    val start = rangeStart(range, nowMillis, zone) ?: return points
    return points.filter { it.time >= start }
}
