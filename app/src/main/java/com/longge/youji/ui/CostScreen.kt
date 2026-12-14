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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.longge.youji.data.AppData
import com.longge.youji.data.Vehicle
import com.longge.youji.data.VehicleType
import com.longge.youji.domain.StatsRange
import com.longge.youji.domain.buildComposition
import com.longge.youji.domain.buildMonthly
import com.longge.youji.domain.computeRangeStats

/** 费用页：总支出拆解 + 月度柱状 + 构成环形。车辆统一由首页或「我的」切换 */
@Composable
fun CostScreen(
    data: AppData,
    vehicle: Vehicle?,
) {
    if (vehicle == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "先添加一辆车",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    var range by remember { mutableStateOf(StatsRange.ONE_YEAR) }

    val records = remember(data, vehicle.id) {
        data.energyRecords.filter { it.vehicleId == vehicle.id }
    }
    val expenses = remember(data, vehicle.id) {
        data.expenses.filter { it.vehicleId == vehicle.id }
    }
    val stats = remember(records, expenses, range) { computeRangeStats(records, expenses, range) }
    val months = remember(records, expenses, range) {
        buildMonthly(records, expenses, if (range.months <= 0) 12 else range.months)
    }
    val slices = remember(records, expenses, range) { buildComposition(records, expenses, range) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "费用",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        item {
            SectionCard(Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "总支出",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    CostRangePicker(range) { range = it }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    Fmt.money(stats.grandTotal),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(14.dp))

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    PartValue(
                        if (vehicle.type == VehicleType.EV) "电费总计" else "油费总计",
                        Fmt.money(stats.energyCost),
                        Modifier.weight(1f),
                    )
                    Text(
                        "+",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PartValue(
                        "支出总计",
                        Fmt.money(stats.expenseTotal),
                        Modifier
                            .weight(1f)
                            .padding(start = 14.dp),
                    )
                }

                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                )
                Spacer(Modifier.height(14.dp))

                Row(Modifier.fillMaxWidth()) {
                    MetricCell("支出/公里", Fmt.n2(stats.expensePerKm), "元/km", modifier = Modifier.weight(1f))
                    MetricCell(
                        if (vehicle.type == VehicleType.EV) "电费/公里" else "油费/公里",
                        Fmt.n2(stats.fuelPerKm),
                        "元/km",
                        modifier = Modifier.weight(1f),
                    )
                    MetricCell("成本/天", Fmt.n2(stats.costPerDay), "元", modifier = Modifier.weight(1f))
                }
            }
        }

        item {
            SectionCard(Modifier.padding(horizontal = 16.dp)) {
                CardTitle("支出月度统计") {
                    Text(
                        if (range == StatsRange.ALL) "近 12 个月" else "近 ${months.size} 个月",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(14.dp))
                MonthlyBarChart(buckets = months, height = 168.dp)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(youji.series.first())
                    Text(
                        if (vehicle.type == VehicleType.EV) "  电费" else "  油费",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(14.dp))
                    LegendDot(youji.series.getOrElse(2) { youji.series.last() })
                    Text(
                        "  其他支出",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "虚线为月均",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            SectionCard(Modifier.padding(horizontal = 16.dp)) {
                CardTitle("费用构成")
                Spacer(Modifier.height(8.dp))
                CompositionDonut(
                    slices = slices,
                    centerTop = Fmt.compact(stats.grandTotal),
                    centerBottom = "元 · 总支出",
                    height = 172.dp,
                )
                Spacer(Modifier.height(10.dp))
                LegendList(slices = slices, total = stats.grandTotal)
            }
        }
    }
}

@Composable
private fun PartValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color) {
    Box(
        Modifier
            .size(7.dp)
            .background(color, androidx.compose.foundation.shape.CircleShape),
    )
}

@Composable
private fun CostRangePicker(range: StatsRange, onSelect: (StatsRange) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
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
                        onSelect(r)
                        expanded = false
                    },
                )
            }
        }
    }
}
