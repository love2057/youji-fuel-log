package com.longge.youji.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.longge.youji.data.AppData
import com.longge.youji.data.THEME_DARK
import com.longge.youji.data.THEME_LIGHT
import com.longge.youji.data.THEME_SYSTEM
import com.longge.youji.data.Vehicle
import com.longge.youji.data.VehicleType
import com.longge.youji.data.XlsIo
import com.longge.youji.domain.computeCumulative
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 我的：车辆管理 + 外观 + 数据导入导出 + 口径说明 */
@Composable
fun ProfileScreen(
    data: AppData,
    selectedId: String?,
    onSelectVehicle: (String) -> Unit,
    onAddVehicle: (String, String, VehicleType) -> Unit,
    onUpdateVehicle: (Vehicle) -> Unit,
    onDeleteVehicle: (String) -> Unit,
    onThemeChange: (String) -> Unit,
    onImportXls: suspend (android.net.Uri) -> XlsIo.Summary?,
    onExportXls: suspend (android.net.Uri) -> Boolean,
) {
    var editing by remember { mutableStateOf<Vehicle?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Vehicle?>(null) }
    var busy by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val cum = remember(data) { computeCumulative(data.energyRecords, data.expenses) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.ms-excel"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                val ok = onExportXls(uri)
                busy = false
                toast(context, if (ok) "已导出为小熊油耗 Excel 格式" else "导出失败")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                val summary = onImportXls(uri)
                busy = false
                toast(
                    context,
                    if (summary == null) {
                        "读取失败，请确认是小熊油耗导出的 .xls"
                    } else {
                        "导入完成：" + summary.text()
                    },
                )
            }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "我的",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 2.dp),
            )
        }

        item {
            SectionCard(Modifier.padding(horizontal = 16.dp)) {
                CardTitle("车辆") {
                    Row(
                        Modifier
                            .clickable { showAdd = true }
                            .padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            "添加",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                if (data.vehicles.isEmpty()) {
                    EmptyHint("还没有车辆")
                } else {
                    data.vehicles.forEach { v ->
                        VehicleRow(
                            vehicle = v,
                            selected = v.id == selectedId,
                            onSelect = { onSelectVehicle(v.id) },
                            onEdit = { editing = v },
                            onDelete = { pendingDelete = v },
                        )
                    }
                }
            }
        }

        item {
            SectionCard(Modifier.padding(horizontal = 16.dp)) {
                CardTitle("外观")
                Spacer(Modifier.height(12.dp))
                Segmented(
                    options = listOf("跟随系统", "浅色", "深色"),
                    selectedIndex = when (data.themeMode) {
                        THEME_LIGHT -> 1
                        THEME_DARK -> 2
                        else -> 0
                    },
                    onSelect = {
                        onThemeChange(
                            when (it) {
                                1 -> THEME_LIGHT
                                2 -> THEME_DARK
                                else -> THEME_SYSTEM
                            }
                        )
                    },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "默认跟随系统，也可以固定成浅色或深色。",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SectionCard(Modifier.padding(horizontal = 16.dp)) {
                CardTitle("数据")
                Spacer(Modifier.height(10.dp))
                DataRow("车辆数", "${data.vehicles.size} 辆")
                DataRow("加油/充电记录", "${data.energyRecords.size} 条")
                DataRow("其他支出", "${data.expenses.size} 条")
                if (cum.firstTime != null && cum.lastTime != null) {
                    DataRow("数据跨度", Fmt.date(cum.firstTime!!) + " ~ " + Fmt.date(cum.lastTime!!))
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionButton(
                        text = if (busy) "处理中…" else "导入 .xls",
                        enabled = !busy,
                        filled = false,
                        modifier = Modifier.weight(1f),
                    ) {
                        importLauncher.launch(
                            arrayOf(
                                "application/vnd.ms-excel",
                                "application/octet-stream",
                                "*/*",
                            )
                        )
                    }
                    ActionButton(
                        text = if (busy) "处理中…" else "导出 .xls",
                        enabled = !busy,
                        filled = true,
                        modifier = Modifier.weight(1f),
                    ) {
                        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.CHINA).format(Date())
                        exportLauncher.launch("油迹可循-$stamp.xls")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "格式与小熊油耗导出的 Excel 一致：每辆车两个工作表（-油耗记录 / -费用记录），两边可以互相导入。",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (busy) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "正在处理表格，别退出",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            SectionCard(Modifier.padding(horizontal = 16.dp)) {
                CardTitle("星级怎么给")
                Spacer(Modifier.height(10.dp))
                Text(
                    "首页那五颗星只看最近一个完整周期的能耗，三种车各按各的口径算。",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 19.sp,
                )
                Spacer(Modifier.height(12.dp))
                StarRule(
                    tag = "燃油车",
                    unit = "L/100km",
                    rows = listOf(
                        5 to ("6.5 及以下" to "省油标杆"),
                        4 to ("8.0 及以下" to "黄金右脚"),
                        3 to ("9.5 及以下" to "稳中求进"),
                        2 to ("11.0 及以下" to "脚下留情"),
                        1 to ("更高" to "首席拖拉机手"),
                    ),
                )
                Spacer(Modifier.height(4.dp))
                StarRule(
                    tag = "纯电车",
                    unit = "kWh/100km",
                    rows = listOf(
                        5 to ("12.0 及以下" to "能耗标兵"),
                        4 to ("15.0 及以下" to "温柔电门"),
                        3 to ("18.0 及以下" to "正常水平"),
                        2 to ("22.0 及以下" to "略显激进"),
                        1 to ("更高" to "电耗大户"),
                    ),
                )
                Spacer(Modifier.height(4.dp))
                StarRule(
                    tag = "混动车",
                    unit = "元/km",
                    rows = listOf(
                        5 to ("0.30 及以下" to "省到极致"),
                        4 to ("0.45 及以下" to "油电双省"),
                        3 to ("0.60 及以下" to "均衡表现"),
                        2 to ("0.80 及以下" to "偏油偏费"),
                        1 to ("更高" to "成本偏高了"),
                    ),
                )
            }
        }

        item {
            SectionCard(Modifier.padding(horizontal = 16.dp)) {
                CardTitle("算账口径")
                Spacer(Modifier.height(10.dp))
                RuleText("真实油耗", "本次加满量 ÷ 两次加满之间的里程 × 100，也就是跳枪法。起点那箱油服务于上一段路，不计入本段。")
                RuleText("元/公里", "一律用实付金额计算，优惠券和会员价会真正体现在成本里。")
                RuleText("什么时候算不出来", "两端都要标记「加满」，且本次不能标「上次未记录」，否则区间不成立。")
                RuleText("同一天加两次", "间隔不足一天按 1 天计，避免日均行程被算成天文数字。")
                RuleText("混动车", "同一区间内油、电分别累加，得到 L/100km 与 kWh/100km，费用合并成元/公里。")
            }
        }

        item {
            Text(
                "油迹可循 v1.0.0 · 数据只存在本机，不联网",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                textAlign = TextAlign.Center,
            )
        }
    }

    if (showAdd) {
        VehicleDialog(
            initial = null,
            onDismiss = { showAdd = false },
            onConfirm = { name, plate, type ->
                onAddVehicle(name, plate, type)
                showAdd = false
            },
        )
    }

    editing?.let { v ->
        VehicleDialog(
            initial = v,
            onDismiss = { editing = null },
            onConfirm = { name, plate, type ->
                onUpdateVehicle(v.copy(name = name, plate = plate, type = type))
                editing = null
            },
        )
    }

    pendingDelete?.let { v ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除「${v.name}」？") },
            text = { Text("这辆车的加油、充电和支出记录都会一起删掉，无法恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteVehicle(v.id)
                    pendingDelete = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }
}

private fun toast(context: android.content.Context, msg: String) {
    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
}

@Composable
private fun ActionButton(
    text: String,
    enabled: Boolean,
    filled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = if (filled) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = modifier.height(50.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (filled) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}

@Composable
private fun VehicleRow(
    vehicle: Vehicle,
    selected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                when (vehicle.type) {
                    VehicleType.EV -> Icons.Filled.Bolt
                    VehicleType.HYBRID -> Icons.Filled.DirectionsCar
                    else -> Icons.Filled.LocalGasStation
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                vehicle.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(
                vehicleSubtitle(vehicle),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "当前",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Box(
            Modifier
                .size(40.dp)
                .clickable { onEdit() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Edit,
                contentDescription = "编辑",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp),
            )
        }
        Box(
            Modifier
                .size(40.dp)
                .clickable { onDelete() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = "删除",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun DataRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

/**
 * 一组星级档位：车种 + 单位 + 五档（星数、阈值、称号）。
 * 说明区只读，用最紧的行高把三套标准塞进一张卡。
 */
@Composable
private fun StarRule(
    tag: String,
    unit: String,
    rows: List<Pair<Int, Pair<String, String>>>,
) {
    Column(Modifier.padding(bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(6.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            )
            Spacer(Modifier.width(7.dp))
            Text(tag, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(7.dp))
            Text(
                unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(6.dp))
        rows.forEach { (stars, v) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(5) { i ->
                    Icon(
                        if (i < stars) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = null,
                        tint = if (i < stars) {
                            youji.series[2]
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                        },
                        modifier = Modifier.size(11.dp),
                    )
                    if (i < 4) Spacer(Modifier.width(1.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    v.first,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    v.second,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun RuleText(title: String, body: String) {
    Column(Modifier.padding(bottom = 10.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(3.dp))
        Text(
            body,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 19.sp,
        )
    }
}

/** 新增 / 编辑车辆共用同一个弹窗 */
@Composable
private fun VehicleDialog(
    initial: Vehicle?,
    onDismiss: () -> Unit,
    onConfirm: (String, String, VehicleType) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var plate by remember { mutableStateOf(initial?.plate ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: VehicleType.GASOLINE) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "添加车辆" else "编辑车辆") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("车辆名称") },
                    placeholder = { Text("比如 我的车 / 老婆的车") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = plate,
                    onValueChange = { plate = it },
                    label = { Text("车牌号") },
                    placeholder = { Text("可选") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))
                Text("动力类型", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Segmented(
                    options = listOf("燃油", "纯电", "混动"),
                    selectedIndex = when (type) {
                        VehicleType.GASOLINE -> 0
                        VehicleType.EV -> 1
                        VehicleType.HYBRID -> 2
                    },
                    onSelect = {
                        type = when (it) {
                            0 -> VehicleType.GASOLINE
                            1 -> VehicleType.EV
                            else -> VehicleType.HYBRID
                        }
                    },
                )
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        error!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank()) {
                    error = "给车起个名字吧"
                } else {
                    onConfirm(name.trim(), plate.trim(), type)
                }
            }) { Text(if (initial == null) "添加" else "保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
