package com.longge.youji.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.longge.youji.domain.MonthBucket
import com.longge.youji.domain.Slice
import com.longge.youji.domain.TrendPoint
import kotlin.math.roundToInt

/**
 * 油耗趋势折线。单调灰阶：线用主文字色，填充用同色低透明度渐变，
 * 网格线极淡，尽量让数据本身成为画面里唯一的深色。
 */
@Composable
fun TrendLineChart(
    points: List<TrendPoint>,
    modifier: Modifier = Modifier,
    height: Dp = 156.dp,
    avg: Double = 0.0,
    emptyHint: String = "至少两个完整加满周期才能画出趋势",
) {
    if (points.size < 2) {
        Box(
            modifier
                .fillMaxWidth()
                .height(height),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                emptyHint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val measurer = rememberTextMeasurer()
    val lineColor = youji.chartLine
    val accent = youji.series.getOrElse(1) { lineColor }
    val gridColor = youji.chartGrid
    val surfaceColor = MaterialTheme.colorScheme.surface
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = TextStyle(fontSize = 9.sp, color = labelColor)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val leftPad = 32.dp.toPx()
        val rightPad = 10.dp.toPx()
        val topPad = 14.dp.toPx()
        val bottomPad = 20.dp.toPx()
        val plotW = size.width - leftPad - rightPad
        val plotH = size.height - topPad - bottomPad
        if (plotW <= 0f || plotH <= 0f) return@Canvas

        val values = points.map { it.value }
        var minV = values.min()
        var maxV = values.max()
        if (avg > 0.0) {
            minV = minOf(minV, avg)
            maxV = maxOf(maxV, avg)
        }
        if (maxV - minV < 0.6) {
            val c = (maxV + minV) / 2.0
            minV = c - 0.4
            maxV = c + 0.4
        }
        val span = (maxV - minV)
        val lo = (minV - span * 0.12).coerceAtLeast(0.0)
        val hi = maxV + span * 0.12

        fun yOf(v: Double): Float =
            topPad + plotH * (1f - ((v - lo) / (hi - lo)).toFloat())

        fun xOf(i: Int): Float =
            if (points.size == 1) leftPad + plotW / 2f
            else leftPad + plotW * (i.toFloat() / (points.size - 1))

        // 网格 + y 轴刻度
        val gridCount = 4
        for (g in 0..gridCount) {
            val v = lo + (hi - lo) * (g.toFloat() / gridCount)
            val y = yOf(v)
            drawLine(
                color = gridColor,
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = 1f,
            )
            val t = measurer.measure(fmtAxis(v), labelStyle)
            drawText(
                textLayoutResult = t,
                topLeft = Offset(leftPad - t.size.width - 5.dp.toPx(), y - t.size.height / 2f),
            )
        }

        // 平均线
        if (avg > 0.0) {
            val y = yOf(avg)
            drawLine(
                // 用折线本体的深绿而不是青色 accent：青色压在玻璃卡上只有 2.67:1，是这一屏的结论线不能糊
                color = lineColor.copy(alpha = 0.8f),
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = 1.4.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f)),
            )
        }

        // 折线
        val path = Path()
        points.forEachIndexed { i, p ->
            val x = xOf(i)
            val y = yOf(p.value)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        // 线下渐变填充
        val fill = Path().apply {
            addPath(path)
            lineTo(xOf(points.lastIndex), topPad + plotH)
            lineTo(xOf(0), topPad + plotH)
            close()
        }
        drawPath(
            fill,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.26f), lineColor.copy(alpha = 0.02f)),
                startY = topPad,
                endY = topPad + plotH,
            ),
        )
        // 折线本身走 绿 → 青 的横向渐变，比单一深色更有生气
        drawPath(
            path,
            brush = Brush.horizontalGradient(
                colors = listOf(lineColor, accent),
                startX = leftPad,
                endX = size.width - rightPad,
            ),
            style = Stroke(
                width = 2.4.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )

        // 数据点：末尾一点用青色强调
        points.forEachIndexed { i, p ->
            val x = xOf(i)
            val y = yOf(p.value)
            val last = i == points.lastIndex
            val dot = if (last) accent else lineColor
            drawCircle(surfaceColor, radius = if (last) 5.dp.toPx() else 3.2.dp.toPx(), center = Offset(x, y))
            drawCircle(dot, radius = if (last) 3.6.dp.toPx() else 1.9.dp.toPx(), center = Offset(x, y))
        }

        // x 轴标签：首、中、尾
        val idxs = listOf(0, points.size / 2, points.lastIndex).distinct()
        idxs.forEach { i ->
            val t = measurer.measure(Fmt.monthDay(points[i].time), labelStyle)
            var x = xOf(i) - t.size.width / 2f
            x = x.coerceIn(leftPad - 4.dp.toPx(), size.width - rightPad - t.size.width + 4.dp.toPx())
            drawText(t, topLeft = Offset(x, size.height - t.size.height - 2.dp.toPx()))
        }
    }
}

private fun fmtAxis(v: Double): String {
    val s = String.format(java.util.Locale.CHINA, "%.1f", v)
    return if (s == "-0.0") "0.0" else s
}

/**
 * 月度费用堆叠柱状图。深色段是能源费，浅色段是其他支出，
 * 虚线是月均线，一眼看出哪个月超支。
 */
@Composable
fun MonthlyBarChart(
    buckets: List<MonthBucket>,
    modifier: Modifier = Modifier,
    height: Dp = 168.dp,
) {
    if (buckets.isEmpty() || buckets.all { it.total <= 0.0 }) {
        Box(
            modifier
                .fillMaxWidth()
                .height(height),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "还没有费用数据",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val measurer = rememberTextMeasurer()
    val series = youji.series
    val energyColor = series.first()
    val expenseColor = series.getOrElse(2) { series.last() }
    val labelStyle = TextStyle(
        fontSize = 8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val gridColor = youji.chartGrid
    val avgColor = youji.negative

    Canvas(
        modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val leftPad = 6.dp.toPx()
        val rightPad = 6.dp.toPx()
        val topPad = 26.dp.toPx()
        val bottomPad = 20.dp.toPx()
        val plotW = size.width - leftPad - rightPad
        val plotH = size.height - topPad - bottomPad
        if (plotW <= 0f || plotH <= 0f) return@Canvas

        val maxV = buckets.maxOf { it.total }.coerceAtLeast(1.0)
        val totalSum = buckets.sumOf { it.total }
        val nonZero = buckets.count { it.total > 0.0 }
        val avg = if (nonZero > 0) totalSum / nonZero else 0.0

        val slot = plotW / buckets.size
        val barW = (slot * 0.56f).coerceAtMost(22.dp.toPx())

        // 基线
        drawLine(
            color = gridColor,
            start = Offset(leftPad, topPad + plotH),
            end = Offset(leftPad + plotW, topPad + plotH),
            strokeWidth = 1f,
        )

        buckets.forEachIndexed { i, b ->
            val cx = leftPad + slot * i + slot / 2f
            val h = (b.total / maxV * plotH).toFloat()
            if (h <= 0f) return@forEachIndexed
            val energyH = (b.energyCost / maxV * plotH).toFloat()
            val expenseH = (b.expenseCost / maxV * plotH).toFloat()
            val baseY = topPad + plotH

            // 能源段（下部）：底部深、顶部亮
            if (energyH > 0f) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            energyColor.copy(alpha = 0.95f),
                            energyColor.copy(alpha = 0.62f),
                        ),
                        startY = baseY - energyH,
                        endY = baseY,
                    ),
                    topLeft = Offset(cx - barW / 2f, baseY - energyH),
                    size = Size(barW, energyH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                        if (expenseH > 0f) 0f else 4.dp.toPx(),
                    ),
                )
            }
            // 支出段（上部）
            if (expenseH > 0f) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            expenseColor.copy(alpha = 0.95f),
                            expenseColor.copy(alpha = 0.70f),
                        ),
                        startY = baseY - energyH - expenseH,
                        endY = baseY - energyH,
                    ),
                    topLeft = Offset(cx - barW / 2f, baseY - energyH - expenseH),
                    size = Size(barW, expenseH + 1f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                )
            }
        }

        // 月均虚线
        if (avg > 0.0) {
            val y = topPad + plotH - (avg / maxV * plotH).toFloat()
            drawLine(
                color = avgColor.copy(alpha = 0.45f),
                start = Offset(leftPad, y),
                end = Offset(leftPad + plotW, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f)),
            )
        }

        // 月份标签：12 个月也全部标出，免得柱子和标签对不上
        buckets.forEachIndexed { i, b ->
            val t = measurer.measure(b.label, labelStyle)
            val cx = leftPad + slot * i + slot / 2f
            val x = (cx - t.size.width / 2f).coerceIn(0f, size.width - t.size.width)
            drawText(t, topLeft = Offset(x, size.height - t.size.height))
        }
    }
}

/**
 * 费用构成环形图。灰阶梯度 + 中心总量，右侧图例由调用方排。
 */
@Composable
fun CompositionDonut(
    slices: List<Slice>,
    centerTop: String,
    centerBottom: String,
    modifier: Modifier = Modifier,
    height: Dp = 168.dp,
) {
    if (slices.isEmpty() || slices.sumOf { it.amount } <= 0.0) {
        Box(
            modifier
                .fillMaxWidth()
                .height(height),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "还没有费用数据",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val total = slices.sumOf { it.amount }
    val series = youji.series

    Box(
        modifier
            .fillMaxWidth()
            .height(height),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val diameter = minOf(size.width, size.height)
            val stroke = (diameter * 0.19f).coerceAtMost(26.dp.toPx())
            val inset = stroke / 2f + diameter * 0.02f
            val arcSize = Size(diameter - inset * 2, diameter - inset * 2)
            val topLeft = Offset((size.width - arcSize.width) / 2f, (size.height - arcSize.height) / 2f)

            var start = -90f
            slices.forEachIndexed { i, s ->
                val frac = (s.amount / total).toFloat()
                val sweep = frac * 360f
                val gap = if (sweep > 6f) 2.2f else 0f
                drawArc(
                    color = series[i % series.size],
                    startAngle = start + gap / 2f,
                    sweepAngle = (sweep - gap).coerceAtLeast(0.6f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt),
                )
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                centerTop,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                centerBottom,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 图例一行 */
@Composable
fun LegendList(
    slices: List<Slice>,
    total: Double,
    modifier: Modifier = Modifier,
) {
    val series = youji.series
    Column(modifier.fillMaxWidth()) {
        slices.forEachIndexed { i, s ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(26.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(series[i % series.size], CircleShape),
                )
                Text(
                    s.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
                    maxLines = 1,
                )
                Text(
                    Fmt.money(s.amount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    if (total > 0.0) ((s.amount / total) * 100).roundToInt().toString() + "%" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .width(38.dp)
                        .padding(start = 10.dp),
                )
            }
        }
    }
}
