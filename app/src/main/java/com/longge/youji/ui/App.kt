package com.longge.youji.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.longge.youji.AppViewModel
import com.longge.youji.data.Vehicle
import com.longge.youji.data.VehicleType

enum class Tab(val label: String, val icon: ImageVector) {
    OIL("油耗", Icons.Filled.LocalGasStation),
    COST("费用", Icons.Filled.AccountBalanceWallet),
    RECORDS("记录", Icons.Filled.ReceiptLong),
    PROFILE("我的", Icons.Filled.Person),
}

private sealed interface FormDest {
    val vehicleId: String
    val editId: String?

    data class Energy(
        override val vehicleId: String,
        override val editId: String? = null,
        val startKind: com.longge.youji.data.EnergyKind? = null,
    ) : FormDest
    data class Expense(override val vehicleId: String, override val editId: String? = null) : FormDest
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YoujiApp(vm: AppViewModel) {
    val data by vm.data.collectAsState()
    val selectedId by vm.selectedVehicleId.collectAsState()

    var tab by rememberSaveable { mutableStateOf(Tab.OIL) }
    var form by remember { mutableStateOf<FormDest?>(null) }
    var chooser by remember { mutableStateOf(false) }
    // 页面级状态保管器：切 Tab（when 分支销毁页面）时把 rememberSaveable 的筛选条件留住
    val tabStateHolder = rememberSaveableStateHolder()

    val vehicle: Vehicle? =
        data.vehicles.firstOrNull { it.id == selectedId } ?: data.vehicles.firstOrNull()

    fun openChooser() {
        if (vehicle == null) {
            tab = Tab.PROFILE
        } else {
            chooser = true
        }
    }

    // 「记一笔」：先选类型，整页展示，按钮贴在屏幕中上部，手指够得到
    if (chooser && vehicle != null) {
        BackHandler { chooser = false }
        RecordChooserScreen(
            vehicle = vehicle,
            onBack = { chooser = false },
            onPick = { dest ->
                chooser = false
                form = dest
            },
        )
        return
    }

    val f = form
    if (f != null) {
        BackHandler { form = null }
        when (f) {
            is FormDest.Energy -> EnergyFormScreen(
                data = data,
                vehicleId = f.vehicleId,
                editId = f.editId,
                startKind = f.startKind,
                onNewId = vm::newId,
                onSave = { rec ->
                    if (f.editId == null) vm.addEnergy(rec) else vm.updateEnergy(rec)
                    form = null
                },
                onDelete = { id ->
                    vm.deleteEnergy(id)
                    form = null
                },
                onBack = { form = null },
            )
            is FormDest.Expense -> ExpenseFormScreen(
                data = data,
                vehicleId = f.vehicleId,
                editId = f.editId,
                onNewId = vm::newId,
                onSave = { rec ->
                    if (f.editId == null) vm.addExpense(rec) else vm.updateExpense(rec)
                    form = null
                },
                onDelete = { id ->
                    vm.deleteExpense(id)
                    form = null
                },
                onBack = { form = null },
            )
        }
        return
    }

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            BottomBar(
                current = tab,
                onSelect = { tab = it },
                onRecord = { openChooser() },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            // 键里必须带车 id：rememberSaveable 首帧优先还原，光靠 inputs 拦不住「A 车的筛选被还原到 B 车」
            tabStateHolder.SaveableStateProvider("${tab.name}:${vehicle?.id ?: "-"}") {
                when (tab) {
                    Tab.OIL -> HomeScreen(
                        data = data,
                        vehicle = vehicle,
                        onSelectVehicle = vm::selectVehicle,
                        onAddVehicle = { tab = Tab.PROFILE },
                        onManageVehicles = { tab = Tab.PROFILE },
                    )
                    Tab.COST -> CostScreen(
                        data = data,
                        vehicle = vehicle,
                    )
                    Tab.RECORDS -> RecordsScreen(
                        data = data,
                        vehicle = vehicle,
                        onOpenEnergy = { form = FormDest.Energy(it.vehicleId, it.id) },
                        onOpenExpense = { form = FormDest.Expense(it.vehicleId, it.id) },
                    )
                    Tab.PROFILE -> ProfileScreen(
                        data = data,
                        selectedId = vehicle?.id,
                        onSelectVehicle = vm::selectVehicle,
                        onAddVehicle = vm::addVehicle,
                        onUpdateVehicle = vm::updateVehicle,
                        onDeleteVehicle = vm::deleteVehicle,
                        onThemeChange = vm::setThemeMode,
                        onImportXls = vm::importFromUri,
                        onExportXls = vm::exportToUri,
                    )
                }
            }
        }
    }
}

/** 「记一笔」类型选择：整页，三个大按钮，不再用小弹窗 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordChooserScreen(
    vehicle: Vehicle,
    onBack: () -> Unit,
    onPick: (FormDest) -> Unit,
) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("记一笔", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                ),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                vehicle.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
            )
            if (vehicle.type != VehicleType.EV) {
                BigActionRow(
                    icon = Icons.Filled.LocalGasStation,
                    title = "加油",
                    sub = "记录油量、金额与里程",
                ) { onPick(FormDest.Energy(vehicle.id, startKind = com.longge.youji.data.EnergyKind.FUEL)) }
            }
            if (vehicle.type != VehicleType.GASOLINE) {
                BigActionRow(
                    icon = Icons.Filled.Bolt,
                    title = "充电",
                    sub = "记录电量、电费与里程",
                ) { onPick(FormDest.Energy(vehicle.id, startKind = com.longge.youji.data.EnergyKind.ELECTRIC)) }
            }
            BigActionRow(
                icon = Icons.Filled.ReceiptLong,
                title = "其他支出",
                sub = "维修保养 / 保险 / 罚款 / 高速费",
            ) { onPick(FormDest.Expense(vehicle.id)) }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun BottomBar(
    current: Tab,
    onSelect: (Tab) -> Unit,
    onRecord: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(youji.glassBorder),
        )
        // 导航栏 padding 放在外层 Column，Row 才能稳稳占满 66dp
        Column(
            Modifier
                .fillMaxWidth()
                // 比卡片厚一点：底栏要压住下面滚过去的内容，太透会花
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.90f))
                .navigationBarsPadding(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(66.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 五项等宽，「记一笔」不再浮起，与其它四项站在同一条基线上
                TabItem(Tab.OIL, current, onSelect, Modifier.weight(1f))
                TabItem(Tab.COST, current, onSelect, Modifier.weight(1f))
                RecordTabItem(onRecord, Modifier.weight(1f))
                TabItem(Tab.RECORDS, current, onSelect, Modifier.weight(1f))
                TabItem(Tab.PROFILE, current, onSelect, Modifier.weight(1f))
            }
        }
    }
}

/** 底栏正中的「记一笔」：圆形强调，但仍在栏内，不越界 */
@Composable
private fun RecordTabItem(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .height(66.dp)
            .clickable { onClick() }
            .padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // 槽位与其它四项的图标同高（23dp），圆形允许外溢，
        // 这样五个 tab 的文字位置完全一致
        Box(Modifier.height(23.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(32.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = "记一笔",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            "记一笔",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun TabItem(
    tab: Tab,
    current: Tab,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = tab == current
    Column(
        modifier
            .height(66.dp)
            .clickable { onSelect(tab) }
            .padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            tab.icon,
            contentDescription = tab.label,
            tint = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            },
            modifier = Modifier.size(23.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            tab.label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            },
        )
    }
}

internal val Transparent: Color = Color.Transparent
