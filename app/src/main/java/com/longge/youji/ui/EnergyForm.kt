package com.longge.youji.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.longge.youji.data.AppData
import com.longge.youji.data.EnergyKind
import com.longge.youji.data.EnergyRecord
import com.longge.youji.data.Options
import com.longge.youji.data.VehicleType
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * 记一笔（加油 / 充电）。
 * 版式全部纵向铺满：一屏一个字段，手指不用横向找，保存键固定在键盘上方。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnergyFormScreen(
    data: AppData,
    vehicleId: String,
    editId: String?,
    startKind: EnergyKind? = null,
    onNewId: () -> String,
    onSave: (EnergyRecord) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
) {
    val vehicle = data.vehicles.firstOrNull { it.id == vehicleId }
    val existing = editId?.let { id -> data.energyRecords.firstOrNull { it.id == id } }
    val isEvCar = vehicle?.type == VehicleType.EV
    val isHybrid = vehicle?.type == VehicleType.HYBRID

    var kind by remember {
        mutableStateOf(
            existing?.kind
                ?: startKind
                ?: if (isEvCar) EnergyKind.ELECTRIC else EnergyKind.FUEL
        )
    }
    val isFuel = kind == EnergyKind.FUEL
    val word = if (isFuel) "加油" else "充电"
    val unitWord = if (isFuel) "升" else "度"

    // 上一笔只参考「同类」记录：混动车加油时不该被上一条充电记录的「电 / 家用桩」带偏
    val prevRecord = remember(data, vehicleId, editId, kind) {
        data.energyRecords
            .filter { it.vehicleId == vehicleId && it.id != editId && it.kind == kind }
            .maxByOrNull { it.time }
    }

    // 更早版本可能把「电 / 家用桩」写进了加油记录，这里挡掉明显属于另一类的取值，
    // 自定义标号 / 自定义加油站名不受影响
    val gradeOptions = if (isFuel) Options.FUEL_GRADES else listOf(Options.EV_GRADE)
    val foreignGrades = if (isFuel) listOf(Options.EV_GRADE) else Options.FUEL_GRADES
    val stationOptions = if (isFuel) Options.STATIONS else Options.EV_STATIONS
    val foreignStations = if (isFuel) Options.EV_STATIONS else Options.STATIONS

    var time by remember { mutableStateOf(existing?.time ?: System.currentTimeMillis()) }
    var odometer by remember { mutableStateOf(existing?.let { Fmt.plain(it.odometer) } ?: "") }
    var unitPrice by remember { mutableStateOf(existing?.let { Fmt.plain(it.unitPrice) } ?: "") }
    var volume by remember { mutableStateOf(existing?.let { Fmt.plain(it.volume) } ?: "") }
    var displayAmount by remember { mutableStateOf(existing?.let { Fmt.plain(it.displayAmount) } ?: "") }
    var actualAmount by remember { mutableStateOf(existing?.let { Fmt.plain(it.actualAmount) } ?: "") }
    var isFull by remember { mutableStateOf(existing?.isFull ?: true) }
    var isLow by remember { mutableStateOf(existing?.isLowWarning ?: false) }
    var grade by remember {
        mutableStateOf(
            existing?.grade
                ?: prevRecord?.grade?.takeIf { it.isNotBlank() && it !in foreignGrades }
                ?: gradeOptions.first()
        )
    }
    var station by remember {
        mutableStateOf(
            existing?.station
                ?: prevRecord?.station?.takeIf { it !in foreignStations }
                ?: stationOptions.first()
        )
    }
    var prevRecorded by remember { mutableStateOf(existing?.prevRecorded ?: true) }
    var note by remember { mutableStateOf(existing?.note ?: "") }

    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var firstRun by remember { mutableStateOf(true) }

    // 单价或量变化时自动算机显金额
    LaunchedEffect(unitPrice, volume) {
        if (firstRun) {
            firstRun = false
            return@LaunchedEffect
        }
        val p = Fmt.parseDouble(unitPrice) ?: 0.0
        val v = Fmt.parseDouble(volume) ?: 0.0
        displayAmount = if (p > 0.0 && v > 0.0) Fmt.n2(p * v) else ""
    }

    val volVal = Fmt.parseDouble(volume) ?: 0.0
    val displayVal = Fmt.parseDouble(displayAmount) ?: 0.0
    val actualVal = Fmt.parseDouble(actualAmount) ?: 0.0
    val odoVal = Fmt.parseDouble(odometer) ?: 0.0

    val actualUnit = if (volVal > 0.0) actualVal / volVal else 0.0
    val discount = displayVal - actualVal

    val odoTooSmall = prevRecord != null && odoVal > 0.0 && odoVal <= prevRecord.odometer
    val canSave = odoVal > 0.0 && volVal > 0.0 && actualVal > 0.0

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (editId == null) "记一笔$word" else "编辑${word}记录",
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (editId != null) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "删除")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                ),
            )
        },
        bottomBar = {
            SaveBar(enabled = canSave, text = if (editId == null) "保存" else "保存修改") {
                val rec = EnergyRecord(
                    id = existing?.id ?: onNewId(),
                    vehicleId = vehicleId,
                    kind = kind,
                    time = time,
                    odometer = odoVal,
                    unitPrice = Fmt.parseDouble(unitPrice) ?: 0.0,
                    volume = volVal,
                    displayAmount = if (displayVal > 0.0) {
                        displayVal
                    } else {
                        (Fmt.parseDouble(unitPrice) ?: 0.0) * volVal
                    },
                    actualAmount = actualVal,
                    isFull = isFull,
                    isLowWarning = isLow,
                    grade = grade,
                    station = station,
                    prevRecorded = prevRecorded,
                    note = note.trim(),
                )
                onSave(rec)
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isHybrid) {
                SectionCard {
                    Segmented(
                        options = listOf("加油", "充电"),
                        selectedIndex = if (isFuel) 0 else 1,
                        onSelect = { idx ->
                            val next = if (idx == 0) EnergyKind.FUEL else EnergyKind.ELECTRIC
                            if (next != kind) {
                                kind = next
                                grade = if (next == EnergyKind.FUEL) Options.FUEL_GRADES.first() else Options.EV_GRADE
                                station = if (next == EnergyKind.FUEL) Options.STATIONS.first() else Options.EV_STATIONS.first()
                            }
                        },
                    )
                }
            }

            SectionCard {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clickable { showDatePicker = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${word}时间", style = MaterialTheme.typography.bodyLarge)
                    Text(" *", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.weight(1f))
                    Text(
                        Fmt.full(time),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Hairline(verticalPadding = 0)

                Spacer(Modifier.height(14.dp))
                FieldBox(
                    label = "当前总里程",
                    value = odometer,
                    onValueChange = { odometer = Fmt.sanitizeDecimal(it) },
                    suffix = "km",
                    placeholder = "仪表盘读数",
                    required = true,
                    emphasize = true,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    buildString {
                        if (prevRecord != null) {
                            append("上一条 ")
                            append(Fmt.short(prevRecord.time))
                            append(" · ")
                            append(Fmt.n0(prevRecord.odometer))
                            append(" km")
                        } else {
                            append("这是第一笔记录，填当前仪表盘读数就行")
                        }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (odoTooSmall) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                if (odoTooSmall) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "里程没有比上一条大，请确认一下是不是输错了",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            SectionCard {
                FieldBox(
                    label = if (isFuel) "机显单价" else "电价",
                    value = unitPrice,
                    onValueChange = { unitPrice = Fmt.sanitizeDecimal(it) },
                    suffix = "元/$unitWord",
                    placeholder = "0.00",
                    required = true,
                )
                Spacer(Modifier.height(14.dp))
                FieldBox(
                    label = if (isFuel) "加油量" else "充电量",
                    value = volume,
                    onValueChange = { volume = Fmt.sanitizeDecimal(it) },
                    suffix = unitWord,
                    placeholder = "0.00",
                    required = true,
                    emphasize = true,
                )
                Spacer(Modifier.height(14.dp))
                FieldBox(
                    label = "机显金额（单价 × 量，自动算）",
                    value = displayAmount,
                    onValueChange = { displayAmount = Fmt.sanitizeDecimal(it) },
                    suffix = "元",
                    placeholder = "自动",
                    readOnly = true,
                )

                Hairline()

                FieldBox(
                    label = "实付金额",
                    value = actualAmount,
                    onValueChange = { actualAmount = Fmt.sanitizeDecimal(it) },
                    suffix = "元",
                    placeholder = "填实际付了多少钱",
                    required = true,
                    emphasize = true,
                )
                Spacer(Modifier.height(10.dp))
                ComputedRow(
                    label = "实付单价",
                    value = if (volVal > 0.0 && actualVal > 0.0) Fmt.n2(actualUnit) + " 元/$unitWord" else "—",
                    highlight = true,
                )
                ComputedRow(
                    label = "优惠金额",
                    value = if (discount > 0.005) Fmt.n2(discount) + " 元" else "—",
                )
            }

            if (isFuel) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            "如果不是正好加满油箱，请不要选「加满」，否则油耗会算不准。",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 19.sp,
                        )
                    }
                }
            }

            SectionCard {
                CardTitle("属性")
                Spacer(Modifier.height(14.dp))

                SegmentedField(label = if (isFuel) "是否加满" else "是否充满", required = true) {
                    Segmented(
                        options = if (isFuel) listOf("加满", "没加满") else listOf("充满", "没充满"),
                        selectedIndex = if (isFull) 0 else 1,
                        onSelect = { isFull = it == 0 },
                    )
                }
                Spacer(Modifier.height(14.dp))
                SegmentedField(label = if (isFuel) "油量警告灯" else "电量告警") {
                    Segmented(
                        options = if (isFuel) listOf("油灯亮", "没有亮") else listOf("低电告警", "没有告警"),
                        selectedIndex = if (isLow) 0 else 1,
                        onSelect = { isLow = it == 0 },
                    )
                }

                Hairline()
                if (isFuel) {
                    SelectRow(
                        label = "燃油标号",
                        value = grade,
                        options = Options.FUEL_GRADES,
                        onSelect = { grade = it },
                    )
                    Hairline(verticalPadding = 0)
                }
                SelectRow(
                    label = if (isFuel) "加油站" else "充电站",
                    value = station,
                    options = if (isFuel) Options.STATIONS else Options.EV_STATIONS,
                    onSelect = { station = it },
                )

                Hairline()
                SegmentedField(label = "上次${word}记录了吗", required = true) {
                    Segmented(
                        options = listOf("记录了", "没记录"),
                        selectedIndex = if (prevRecorded) 0 else 1,
                        onSelect = { prevRecorded = it == 0 },
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "选「没记录」这一笔就不参与油耗计算，因为上次加满的位置不知道了。",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionCard {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注") },
                    placeholder = { Text("可选，比如跑了趟长途") },
                    shape = RoundedCornerShape(12.dp),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                )
            }

            Spacer(Modifier.height(6.dp))
        }
    }

    if (showDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = time)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { picked ->
                        // 日期选择器给的是 UTC 零点，只取「年月日」，时分沿用原来那条记录
                        val zone = ZoneId.systemDefault()
                        val date = Instant.ofEpochMilli(picked).atZone(ZoneOffset.UTC).toLocalDate()
                        val time0 = Instant.ofEpochMilli(time).atZone(zone).toLocalTime()
                        time = date.atTime(time0).atZone(zone).toInstant().toEpochMilli()
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            },
        ) {
            DatePicker(state = dpState)
        }
    }

    if (showDeleteConfirm && editId != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除这条记录？") },
            text = { Text("删除后无法恢复，相关统计会重新计算。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(editId)
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
        )
    }
}

/** 带小标题的分段控件块 */
@Composable
private fun SegmentedField(
    label: String,
    required: Boolean = false,
    content: @Composable () -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (required) {
                Text(" *", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(Modifier.height(8.dp))
        content()
    }
}
