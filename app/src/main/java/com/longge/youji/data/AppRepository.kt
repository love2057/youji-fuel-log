package com.longge.youji.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/**
 * 极简持久化：整个数据模型序列化成一个 JSON 文件。
 * 数据量在几百条量级，比 Room 轻，改字段也不用写 migration。
 */
class AppRepository(context: Context) {

    private val file = File(context.filesDir, "youji_data.json")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data.asStateFlow()

    private fun load(): AppData = runCatching {
        if (file.exists()) json.decodeFromString(AppData.serializer(), file.readText()) else AppData()
    }.getOrElse { AppData() }

    private fun commit(newData: AppData) {
        _data.value = newData
        scope.launch {
            runCatching {
                file.writeText(json.encodeToString(AppData.serializer(), newData))
            }
        }
    }

    private fun newId(): String = UUID.randomUUID().toString()

    // ---------- 车辆 ----------

    fun addVehicle(name: String, plate: String, type: VehicleType): String {
        val id = newId()
        val v = Vehicle(
            id = id,
            name = name.trim(),
            plate = plate.trim(),
            type = type,
            createdAt = System.currentTimeMillis(),
        )
        commit(_data.value.copy(vehicles = _data.value.vehicles + v))
        return id
    }

    fun updateVehicle(vehicle: Vehicle) {
        commit(_data.value.copy(
            vehicles = _data.value.vehicles.map { if (it.id == vehicle.id) vehicle else it }
        ))
    }

    fun deleteVehicle(id: String) {
        val d = _data.value
        commit(
            d.copy(
                vehicles = d.vehicles.filterNot { it.id == id },
                energyRecords = d.energyRecords.filterNot { it.vehicleId == id },
                expenses = d.expenses.filterNot { it.vehicleId == id },
            )
        )
    }

    // ---------- 加油 / 充电 ----------

    fun addEnergy(record: EnergyRecord) {
        commit(_data.value.copy(energyRecords = _data.value.energyRecords + record))
    }

    fun updateEnergy(record: EnergyRecord) {
        commit(_data.value.copy(
            energyRecords = _data.value.energyRecords.map { if (it.id == record.id) record else it }
        ))
    }

    fun deleteEnergy(id: String) {
        commit(_data.value.copy(
            energyRecords = _data.value.energyRecords.filterNot { it.id == id }
        ))
    }

    // ---------- 其他支出 ----------

    fun addExpense(record: ExpenseRecord) {
        commit(_data.value.copy(expenses = _data.value.expenses + record))
    }

    fun updateExpense(record: ExpenseRecord) {
        commit(_data.value.copy(
            expenses = _data.value.expenses.map { if (it.id == record.id) record else it }
        ))
    }

    fun deleteExpense(id: String) {
        commit(_data.value.copy(
            expenses = _data.value.expenses.filterNot { it.id == id }
        ))
    }

    fun newRecordId(): String = newId()

    // ---------- 外观 ----------

    fun setThemeMode(mode: String) {
        if (_data.value.themeMode == mode) return
        commit(_data.value.copy(themeMode = mode))
    }

    // ---------- 导入 ----------

    /** 用导入结果整体替换，保留当前的外观设置 */
    fun replaceAll(newData: AppData) {
        commit(newData.copy(themeMode = _data.value.themeMode))
    }
}
