package com.longge.youji

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import com.longge.youji.data.AppData
import com.longge.youji.data.AppRepository
import com.longge.youji.data.EnergyRecord
import com.longge.youji.data.ExpenseRecord
import com.longge.youji.data.Vehicle
import com.longge.youji.data.VehicleType
import com.longge.youji.data.XlsIo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = AppRepository(app)
    val data: StateFlow<AppData> = repo.data

    private val _selectedVehicleId = MutableStateFlow<String?>(null)
    val selectedVehicleId: StateFlow<String?> = _selectedVehicleId.asStateFlow()

    /** 当前选中车辆，没有选中则退回第一辆 */
    fun currentVehicle(d: AppData): Vehicle? =
        d.vehicles.firstOrNull { it.id == _selectedVehicleId.value } ?: d.vehicles.firstOrNull()

    fun selectVehicle(id: String) {
        _selectedVehicleId.value = id
    }

    fun addVehicle(name: String, plate: String, type: VehicleType) {
        val id = repo.addVehicle(name, plate, type)
        _selectedVehicleId.value = id
    }

    fun updateVehicle(v: Vehicle) = repo.updateVehicle(v)

    fun deleteVehicle(id: String) {
        repo.deleteVehicle(id)
        if (_selectedVehicleId.value == id) _selectedVehicleId.value = null
    }

    fun addEnergy(r: EnergyRecord) = repo.addEnergy(r)
    fun updateEnergy(r: EnergyRecord) = repo.updateEnergy(r)
    fun deleteEnergy(id: String) = repo.deleteEnergy(id)

    fun addExpense(r: ExpenseRecord) = repo.addExpense(r)
    fun updateExpense(r: ExpenseRecord) = repo.updateExpense(r)
    fun deleteExpense(id: String) = repo.deleteExpense(id)

    fun newId(): String = repo.newRecordId()

    // ---------- 外观 ----------

    fun setThemeMode(mode: String) = repo.setThemeMode(mode)

    // ---------- 小熊油耗 Excel（.xls） ----------

    /** 导出成小熊油耗格式，返回是否成功 */
    suspend fun exportToUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val app = getApplication<Application>()
            app.contentResolver.openOutputStream(uri)?.use { out ->
                XlsIo.write(out, data.value)
            } ?: return@runCatching false
            true
        }.getOrDefault(false)
    }

    /** 导入小熊油耗导出的 .xls，返回导入摘要；解析失败返回 null */
    suspend fun importFromUri(uri: Uri): XlsIo.Summary? = withContext(Dispatchers.IO) {
        runCatching {
            val app = getApplication<Application>()
            val result = app.contentResolver.openInputStream(uri)?.use { input ->
                XlsIo.read(input, data.value)
            } ?: return@runCatching null
            repo.replaceAll(result.first)
            _selectedVehicleId.value = result.first.vehicles.firstOrNull()?.id
            result.second
        }.getOrNull()
    }
}
