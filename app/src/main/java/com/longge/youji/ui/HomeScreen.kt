package com.longge.youji.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.longge.youji.data.AppData
import com.longge.youji.data.Vehicle
import com.longge.youji.data.VehicleType
import com.longge.youji.domain.StatsRange
import com.longge.youji.domain.TrendMode
import com.longge.youji.domain.buildTrend
import com.longge.youji.domain.companionSince
import com.longge.youji.domain.computePeriod
import com.longge.youji.domain.computePeriodMerged
import com.longge.youji.domain.computeRangeStats
import com.longge.youji.domain.ratingOf
import com.longge.youji.domain.trendWindow

/** 首页：最新能耗大盘 + 范围统计 + 能耗趋势 */
@Composable
fun HomeScreen(
    data: AppData,
    vehicle: Vehicle?,
    onSelectVehicle: (String) -> Unit,
    onAddVehicle: () -> Unit,
    onManageVehicles: () -> Unit,
) {
    if (vehicle == null) {
        NoVehicleState(onAddVehicle)
        return
    }

    // 两块卡片各记各的范围，切 Tab 回来都还在；页面级状态由 App 的 SaveableStateProvider 兜住
    var range by rememberSaveable { mutableStateOf(StatsRange.ONE_YEAR) }
    // 均值必须和折线上的点落在同一区间：趋势自己一档范围，和「统计」网格互不影响
    var trendRange by rememberSaveable { mutableStateOf(StatsRange.ONE_YEAR) }

    val records = remember(data, vehicle.id) {
        data.energyRecords.filter { it.vehicleId == vehicle.id }
    }
    val expenses = remember(data, vehicle.id) {
        data.expenses.filter { it.vehicleId == vehicle.id }
    }

    val period = remember(records, vehicle.type) {
        if (vehicle.type == VehicleType.HYBRID) computePeriodMerged(records, 3) else computePeriod(records)
    }
    val rangeStats = remember(records, expenses, range) { computeRangeStats(records, expenses, range) }

    val trendMode = when (vehicle.type) {
        VehicleType.EV -> TrendMode.ELEC
        VehicleType.HYBRID -> TrendMode.COST
        else -> TrendMode.FUEL
    }
    val trendTitle = when (trendMode) {
        TrendMode.ELEC -> "电耗变化趋势"
        TrendMode.COST -> "能耗成本趋势"
        else -> "油耗变化趋势"
    }
    // 均值必须和折线上的点落在同一区间，所以单独按 trendRange 再算一次
    // now 只取一次：两个函数各取一次的话，恰好跨午夜会出现均值比点晚一天
    val trendNow = remember(trendRange) { System.currentTimeMillis() }
    val trendStats = remember(records, expenses, trendRange, trendNow) {
        computeRangeStats(records, expenses, trendRange, trendNow)
    }
    val trendAvg = when (trendMode) {
        TrendMode.ELEC -> trendStats.avgElecPer100
        TrendMode.COST -> trendStats.avgCostPerKm
        else -> trendStats.avgFuelPer100
    }
    // 「半年 / 一年」是自然月窗口，不是「最近 N 次加满」，裁剪逻辑统一走 domain
    val trendPoints = remember(records, trendMode) { buildTrend(records, trendMode) }
    val trend = remember(trendPoints, trendRange, trendNow) {
        trendWindow(trendPoints, trendRange, trendNow)
    }
    val companion = remember(vehicle.id) { companionSince(vehicle.createdAt) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            VehicleHeader(
                vehicle = vehicle,
                vehicles = data.vehicles,
                companion = companion,
                onSelect = onSelectVehicle,
                onManage = onManageVehicles,
            )
        }
        item {
            HeroCard(
                vehicle = vehicle,
                result = period,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item {
            StatsCard(
                vehicle = vehicle,
                stats = rangeStats,
                range = range,
                onRangeChange = { range = it },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item {
            SectionCard(Modifier.padding(horizontal = 16.dp)) {
                CardTitle(trendTitle)
                Spacer(Modifier.height(10.dp))
                // 标题行右侧放不下三段胶囊（会把标题挤换行），单独占一行
                TrendRangeSegmented(range = trendRange, onRangeChange = { trendRange = it })
                Spacer(Modifier.height(10.dp))
                TrendLineChart(
                    points = trend,
                    avg = trendAvg,
                    height = 160.dp,
                    emptyHint = "这个区间内还不足两个完整加满周期",
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    when (trendMode) {
                        TrendMode.COST -> "每个点是一个完整周期，纵轴是每公里能源成本（元/km），虚线是区间均值"
                        else -> "每个点是一个「加满到加满」的完整周期，虚线是区间均值"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun NoVehicleState(onAdd: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Filled.DirectionsCar,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            )
            Spacer(Modifier.height(16.dp))
            Text("还没有添加车辆", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "油车 / 电车 / 混动都能记",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            Surface(
                onClick = onAdd,
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary,
            ) {
                Text(
                    "添加车辆",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
            }
        }
    }
}

/** 顶部车头：车名 + 车型 + 相伴时长。点车名或下三角就地弹出车辆列表，不跳页面 */
@Composable
private fun VehicleHeader(
    vehicle: Vehicle,
    vehicles: List<Vehicle>,
    companion: Triple<Int, Int, Int>,
    onSelect: (String) -> Unit,
    onManage: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                Row(
                    Modifier
                        .clickable { expanded = true }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        vehicle.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        Icons.Filled.ArrowDropDown,
                        contentDescription = "切换车辆",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(28.dp)
                            .clickable { expanded = true },
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    vehicles.forEach { v ->
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        v.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (v.id == vehicle.id) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        vehicleTypeShort(v.type),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            trailingIcon = if (v.id == vehicle.id) {
                                {
                                    Icon(
                                        Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else null,
                            onClick = {
                                expanded = false
                                onSelect(v.id)
                            },
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    )
                    DropdownMenuItem(
                        text = { Text("管理车辆", style = MaterialTheme.typography.bodyLarge) },
                        onClick = {
                            expanded = false
                            onManage()
                        },
                    )
                }
            }
        }
        Text(
            vehicleSubtitle(vehicle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "爱车已相伴 " +
                buildString {
                    val (y, m, d) = companion
                    if (y > 0) append("${y}年")
                    if (m > 0) append("${m}个月")
                    append("${d}天")
                },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        )
    }
}

private fun vehicleTypeShort(type: VehicleType): String = when (type) {
    VehicleType.EV -> "纯电"
    VehicleType.HYBRID -> "混动"
    else -> "燃油"
}

/** 最新能耗大盘：数字最大，星级与称号给出直觉评价 */
@Composable
private fun HeroCard(
    vehicle: Vehicle,
    result: com.longge.youji.domain.PeriodResult,
    modifier: Modifier = Modifier,
) {
    val onHero = youji.onHero
    val muted = youji.heroMuted

    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(youji.heroTop, youji.heroBottom)))
            // 顶部一道白色高光，玻璃面的反光感
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                ),
            ),
    ) {
        Column(Modifier.padding(18.dp)) {
            val s = result.stats
            if (s == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("最新能耗", style = MaterialTheme.typography.labelLarge, color = muted)
                }
                Spacer(Modifier.height(12.dp))
                Text("—", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = onHero)
                Spacer(Modifier.height(6.dp))
                Text(
                    result.reason ?: "数据不足",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                )
                return@Column
            }

            val rating = ratingOf(vehicle.type, s.fuelPer100, s.elecPer100, s.costPerKm)
            val label = when (vehicle.type) {
                VehicleType.EV -> "最近电耗"
                VehicleType.HYBRID -> "最近能耗 · 近 3 个完整周期"
                else -> "最近油耗"
            }

            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = muted)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        when (vehicle.type) {
                            VehicleType.EV -> {
                                Text(Fmt.n2(s.elecPer100), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = onHero)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "kWh/100km",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = muted,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }
                            VehicleType.GASOLINE -> {
                                Text(Fmt.n2(s.fuelPer100), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = onHero)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "升/百公里",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = muted,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                            }
                            VehicleType.HYBRID -> {
                                val hasFuel = s.fuelVolume > 0.0
                                val hasElec = s.elecVolume > 0.0
                                if (hasFuel) {
                                    Text(Fmt.n2(s.fuelPer100), fontSize = 32.sp, fontWeight = FontWeight.Bold, color = onHero)
                                    Text(
                                        "L",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = muted,
                                        modifier = Modifier.padding(bottom = 6.dp, start = 2.dp),
                                    )
                                }
                                if (hasFuel && hasElec) Spacer(Modifier.width(10.dp))
                                if (hasElec) {
                                    Text(Fmt.n1(s.elecPer100), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = onHero)
                                    Text(
                                        "kWh",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = muted,
                                        modifier = Modifier.padding(bottom = 4.dp, start = 2.dp),
                                    )
                                }
                                Text(
                                    " /100km",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = muted,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (rating.stars > 0) {
                    repeat(5) { i ->
                        Icon(
                            if (i < rating.stars) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = null,
                            tint = if (i < rating.stars) youji.series[2] else onHero.copy(alpha = 0.30f),
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(1.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = onHero.copy(alpha = 0.14f),
                    ) {
                        Text(
                            rating.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = onHero,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                Fmt.date(s.fromTime) + " 起 · " + Fmt.n0(s.fromOdometer) + " → " + Fmt.n0(s.toOdometer) + " km",
                style = MaterialTheme.typography.labelSmall,
                color = muted,
            )

            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(onHero.copy(alpha = 0.16f)),
            )
            Spacer(Modifier.height(12.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroMetric("每公里", Fmt.money(s.costPerKm), Modifier.weight(1f))
                HeroMetric("行程里程", Fmt.n0(s.mileage) + " km", Modifier.weight(1f))
                HeroMetric("行程天数", Fmt.n1(s.days) + " 天", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HeroMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = youji.heroMuted)
        Spacer(Modifier.height(3.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = youji.onHero,
            maxLines = 1,
        )
    }
}

/** 范围统计：3 × 2 网格，切换半年/一年/全部 */
@Composable
private fun StatsCard(
    vehicle: Vehicle,
    stats: com.longge.youji.domain.RangeStats,
    range: StatsRange,
    onRangeChange: (StatsRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    SectionCard(modifier) {
        CardTitle("统计") {
            RangePicker(range = range, onRangeChange = onRangeChange)
        }
        Spacer(Modifier.height(14.dp))

        if (vehicle.type == VehicleType.HYBRID) {
            // 混动：油电各一格，不重复也不遗漏
            Row(Modifier.fillMaxWidth()) {
                MetricCell(
                    "平均油耗",
                    if (stats.hasData) Fmt.n2(stats.avgFuelPer100) else "—",
                    "L/100km",
                    emphasis = true,
                    modifier = Modifier.weight(1f),
                )
                MetricCell(
                    "平均电耗",
                    if (stats.hasData) Fmt.n2(stats.avgElecPer100) else "—",
                    "kWh/100km",
                    emphasis = true,
                    modifier = Modifier.weight(1f),
                )
                MetricCell(
                    "平均费用",
                    if (stats.hasData) Fmt.n2(stats.avgCostPerKm) else "—",
                    "元/km",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                MetricCell(
                    "统计里程",
                    if (stats.hasData) Fmt.n0(stats.totalKm) else "—",
                    "km",
                    modifier = Modifier.weight(1f),
                )
                MetricCell(
                    "累计油费",
                    if (stats.hasData) Fmt.compact(stats.fuelCost) else "—",
                    "元",
                    modifier = Modifier.weight(1f),
                )
                MetricCell(
                    "累计电费",
                    if (stats.hasData) Fmt.compact(stats.elecCost) else "—",
                    "元",
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            val isEv = vehicle.type == VehicleType.EV
            Row(Modifier.fillMaxWidth()) {
                MetricCell(
                    if (isEv) "平均电耗" else "平均油耗",
                    if (stats.hasData) Fmt.n2(if (isEv) stats.avgElecPer100 else stats.avgFuelPer100) else "—",
                    if (isEv) "kWh/100km" else "L/100km",
                    emphasis = true,
                    modifier = Modifier.weight(1f),
                )
                MetricCell(
                    "日均行程",
                    if (stats.hasData) Fmt.n0(stats.avgKmPerDay) else "—",
                    "km/天",
                    modifier = Modifier.weight(1f),
                )
                MetricCell(
                    if (isEv) "平均电费" else "平均油费",
                    if (stats.hasData) Fmt.n2(stats.avgCostPerKm) else "—",
                    "元/km",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                MetricCell(
                    "统计里程",
                    if (stats.hasData) Fmt.n0(stats.totalKm) else "—",
                    "km",
                    modifier = Modifier.weight(1f),
                )
                MetricCell(
                    "累计" + if (isEv) "电费" else "油费",
                    if (stats.hasData) Fmt.compact(stats.fuelCost + stats.elecCost) else "—",
                    "元",
                    modifier = Modifier.weight(1f),
                )
                MetricCell(
                    "累计优惠",
                    if (stats.hasData) Fmt.compact(stats.discountTotal) else "—",
                    "元",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun RangePicker(
    range: StatsRange,
    onRangeChange: (StatsRange) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.clickable { expanded = true },
        ) {
            Row(
                Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    range.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                    Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            StatsRange.entries.forEach { r ->
                DropdownMenuItem(
                    text = { Text(r.label, style = MaterialTheme.typography.bodySmall) },
                    onClick = {
                        onRangeChange(r)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** 趋势卡片的范围胶囊：半年 / 一年 / 全部，文案直接取 StatsRange.label */
@Composable
private fun TrendRangeSegmented(
    range: StatsRange,
    onRangeChange: (StatsRange) -> Unit,
) {
    val options = StatsRange.entries
    Segmented(
        options = options.map { it.label },
        selectedIndex = options.indexOf(range).coerceAtLeast(0),
        onSelect = { index ->
            options.getOrNull(index)?.let(onRangeChange)
        },
    )
}

/** 卡片里的一行提示 */
@Composable
fun HintRow(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}

/** 保留给外部使用的空色 */
internal val TransparentColor = Color.Transparent
