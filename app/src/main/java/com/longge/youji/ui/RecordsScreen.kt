package com.longge.youji.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.longge.youji.data.AppData
import com.longge.youji.data.EnergyRecord
import com.longge.youji.data.ExpenseRecord
import com.longge.youji.data.Vehicle
import com.longge.youji.domain.monthKey
import java.time.LocalDate

/** 记录页的三种类型视图 */
private enum class TypeFilter(val label: String, val chip: String) {
    ALL("全部", "全部类型"),
    ENERGY("加油/充电", "加油/充电"),
    EXPENSE("其他支出", "其他支出"),
}

/** 「全部年份 / 全部月份」用 null 表示，Bundle 里用 -1 代替，方便 rememberSaveable 存活过切 Tab */
private val NullableIntSaver = Saver<Int?, Int>(
    save = { it ?: -1 },
    restore = { if (it < 0) null else it },
)

/** 全部记录，按月分组；可按类型、按年份、按月份缩小范围 */
@Composable
fun RecordsScreen(
    data: AppData,
    vehicle: Vehicle?,
    onOpenEnergy: (EnergyRecord) -> Unit,
    onOpenExpense: (ExpenseRecord) -> Unit,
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

    var typeFilter by rememberSaveable(vehicle.id) { mutableStateOf(TypeFilter.ALL) }
    // 默认只显示本年度，避免一进页面就是几百条拉不到底；该年没数据时 effYear 会自动回落「全部年份」
    var yearFilter by rememberSaveable(vehicle.id, stateSaver = NullableIntSaver) {
        mutableStateOf<Int?>(LocalDate.now().year)
    }
    var monthFilter by rememberSaveable(vehicle.id, stateSaver = NullableIntSaver) {
        mutableStateOf<Int?>(null)
    }

    // 该车全部记录，时间倒序
    val all = remember(data, vehicle.id) {
        buildList<TimelineItem> {
            data.energyRecords.filter { it.vehicleId == vehicle.id }.forEach { add(TimelineItem.Energy(it)) }
            data.expenses.filter { it.vehicleId == vehicle.id }.forEach { add(TimelineItem.Expense(it)) }
        }.sortedByDescending { it.time }
    }

    // 年选项取全量，最新年在前
    val years = remember(all) {
        all.map { monthKey(it.time).first }.distinct().sortedDescending()
    }
    // 全部有数据的月份（1 → 12 升序），未选年份时用
    val allMonths = remember(all) {
        all.map { monthKey(it.time).second }.distinct().sorted()
    }
    // 还原/删除都可能让筛选项失效（换车、删掉该月最后一条），
    // 所以对外一律用「有效值」：失效的还原值自动回落「全部」，不用用户去点菜单
    val effYear = yearFilter?.takeIf { it in years }
    // 选了年份后，月份只列该年实际有数据的月份（收窄基准用 effYear）
    val monthOptions = remember(all, effYear) {
        val year = effYear
        if (year == null) {
            allMonths
        } else {
            all.filter { monthKey(it.time).first == year }
                .map { monthKey(it.time).second }
                .distinct()
                .sorted()
        }
    }
    val effMonth = monthFilter?.takeIf { it in monthOptions }

    val filtered = remember(all, typeFilter, effYear, effMonth) {
        all.filter { item ->
            val typeOk = when (typeFilter) {
                TypeFilter.ALL -> true
                TypeFilter.ENERGY -> item is TimelineItem.Energy
                TypeFilter.EXPENSE -> item is TimelineItem.Expense
            }
            val key = monthKey(item.time)
            val yearOk = effYear == null || key.first == effYear
            val monthOk = effMonth == null || key.second == effMonth
            typeOk && yearOk && monthOk
        }
    }

    // 年月范围内有没有记录（不看类型），用来判断空结果到底是月份荒还是类型被筛空
    val inScopeCount = remember(all, effYear, effMonth) {
        all.count { item ->
            val key = monthKey(item.time)
            (effYear == null || key.first == effYear) &&
                (effMonth == null || key.second == effMonth)
        }
    }

    val groups = remember(filtered) {
        val out = ArrayList<Pair<Pair<Int, Int>, List<TimelineItem>>>()
        var cursor: Pair<Int, Int>? = null
        var bucket = ArrayList<TimelineItem>()
        filtered.forEach { item ->
            val k = monthKey(item.time)
            if (cursor == null) {
                cursor = k
                bucket.add(item)
            } else if (k == cursor) {
                bucket.add(item)
            } else {
                out.add(cursor!! to bucket.toList())
                cursor = k
                bucket = ArrayList<TimelineItem>().also { it.add(item) }
            }
        }
        if (cursor != null) out.add(cursor!! to bucket.toList())
        out
    }

    // 当前筛选下的合计，方便对照
    val shownTotal = filtered.sumOf {
        when (it) {
            is TimelineItem.Energy -> it.rec.actualAmount
            is TimelineItem.Expense -> it.rec.amount
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("记录", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(8.dp))
                Text(
                    "${filtered.size} 条",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // 合计挪到标题行，不再和筛选胶囊抢同一行的横向空间
                if (filtered.isNotEmpty()) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        Fmt.money(shownTotal),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 168.dp),
                    )
                }
            }
        }

        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 胶囊多了会超出窄屏，横向滚动兜住；这一行不再放金额，避免和尾部胶囊挤在一起
                Row(
                    Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChipBox(
                        label = typeFilter.chip,
                        active = typeFilter != TypeFilter.ALL,
                    ) { expanded ->
                        TypeFilter.entries.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.label, style = MaterialTheme.typography.bodyMedium) },
                                onClick = {
                                    typeFilter = t
                                    expanded(false)
                                },
                            )
                        }
                    }
                    // 年份、月份各自独立一档，只要该车有数据就都露出来
                    if (years.isNotEmpty()) {
                        FilterChipBox(
                            label = effYear?.let { "${it}年" } ?: "全部年份",
                            active = effYear != null,
                        ) { expanded ->
                            DropdownMenuItem(
                                text = { Text("全部年份", style = MaterialTheme.typography.bodyMedium) },
                                onClick = {
                                    yearFilter = null
                                    expanded(false)
                                },
                            )
                            years.forEach { y ->
                                DropdownMenuItem(
                                    text = { Text("${y}年", style = MaterialTheme.typography.bodyMedium) },
                                    onClick = {
                                        // 自愈：当前月份在新年份里没数据，就退回「全部月份」
                                        val month = effMonth
                                        val stillHasData = month == null ||
                                            all.any { monthKey(it.time) == (y to month) }
                                        if (!stillHasData) monthFilter = null
                                        yearFilter = y
                                        expanded(false)
                                    },
                                )
                            }
                        }
                    }
                    if (allMonths.isNotEmpty()) {
                        FilterChipBox(
                            label = effMonth?.let { "${it}月" } ?: "全部月份",
                            active = effMonth != null,
                        ) { expanded ->
                            DropdownMenuItem(
                                text = { Text("全部月份", style = MaterialTheme.typography.bodyMedium) },
                                onClick = {
                                    monthFilter = null
                                    expanded(false)
                                },
                            )
                            monthOptions.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text("${m}月", style = MaterialTheme.typography.bodyMedium) },
                                    onClick = {
                                        monthFilter = m
                                        expanded(false)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (groups.isEmpty()) {
            item {
                EmptyHint(
                    if (all.isEmpty()) {
                        "还没有任何记录"
                    } else {
                        emptyFilterHint(typeFilter, effYear, effMonth, inScopeCount > 0)
                    },
                )
            }
        } else {
            groups.forEach { (ym, list) ->
                item(key = "h-${ym.first}-${ym.second}") {
                    val sum = list.sumOf {
                        when (it) {
                            is TimelineItem.Energy -> it.rec.actualAmount
                            is TimelineItem.Expense -> it.rec.amount
                        }
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${ym.first}年${ym.second}月",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            Fmt.money(sum),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 110.dp),
                        )
                    }
                }
                items(list.size, key = { i -> "i-${ym.first}-${ym.second}-$i" }) { idx ->
                    val item = list[idx]
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        when (item) {
                            is TimelineItem.Energy -> EnergyRow(
                                rec = item.rec,
                                onClick = { onOpenEnergy(item.rec) },
                            )
                            is TimelineItem.Expense -> ExpenseRow(
                                rec = item.rec,
                                onClick = { onOpenExpense(item.rec) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 空结果提示：说清是「哪段年月」+「哪类记录」没有，别只丢一句「没有记录」。
 *
 * @param hasInScope 该年月范围内是否有任意记录；有记录却筛空了，说明是被类型筛掉的
 */
private fun emptyFilterHint(
    type: TypeFilter,
    year: Int?,
    month: Int?,
    hasInScope: Boolean,
): String {
    val span = when {
        year != null && month != null -> "${year}年${month}月"
        year != null -> "${year}年"
        month != null -> "${month}月"
        else -> ""
    }
    val typeWord = when (type) {
        TypeFilter.ENERGY -> "加油、充电"
        TypeFilter.EXPENSE -> "其他支出"
        TypeFilter.ALL -> ""
    }
    // 年月内有记录但被类型筛空 → 归因到类型；年月内本来就空 → 归因到年月
    val kind = if (hasInScope) typeWord else ""
    return when {
        kind.isNotEmpty() -> "${span}没有${kind}记录"
        span.isNotEmpty() -> "${span}没有记录"
        else -> "这个筛选下没有记录"
    }
}

/**
 * 筛选小胶囊。active 时用主色描边 + 淡绿底，一眼看出当前打开了筛选。
 * 菜单内容由调用方填，胶囊只负责开合。
 */
@Composable
private fun FilterChipBox(
    label: String,
    active: Boolean,
    menu: @Composable (dismiss: (Boolean) -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (active) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                youji.glassFill
            },
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else youji.glassBorder,
            ),
            modifier = Modifier.clickable { expanded = true },
        ) {
            Row(
                Modifier.padding(start = 11.dp, end = 7.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    // 选中态用 onPrimaryContainer：13sp 小字放在淡绿底上也能达到 AA（10.0:1），
                    // 直接压主色只有 3.6:1
                    color = if (active) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    tint = if (active) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(14.dp),
        ) {
            menu { expanded = it }
        }
    }
}
