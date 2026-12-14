package com.longge.youji.data

import kotlinx.serialization.Serializable

/** 车辆类型 */
enum class VehicleType { GASOLINE, EV, HYBRID }

/** 能源种类：加油 / 充电 */
enum class EnergyKind { FUEL, ELECTRIC }

@Serializable
data class Vehicle(
    val id: String,
    val name: String,
    val plate: String = "",
    val type: VehicleType = VehicleType.GASOLINE,
    val createdAt: Long = 0L,
)

/**
 * 一次能源补充记录（加油或充电，字段语义随 kind 切换）
 * kind = FUEL 时：volume = 升, unitPrice = 元/升
 * kind = ELECTRIC 时：volume = 度(kWh), unitPrice = 元/度
 */
@Serializable
data class EnergyRecord(
    val id: String,
    val vehicleId: String,
    val kind: EnergyKind,
    val time: Long,              // 加油/充电时间
    val odometer: Double,        // 当前总里程 km
    val unitPrice: Double,       // 机显单价
    val volume: Double,          // 加油量 / 充电量
    val displayAmount: Double,   // 机显金额 = 单价 × 量
    val actualAmount: Double,    // 实付金额（手输）
    val isFull: Boolean,         // 是否加满 / 是否充满
    val isLowWarning: Boolean,   // 是否亮灯 / 是否低电告警
    val grade: String,           // 92# / 95# / E92 / E95 / 98# 或 电
    val station: String,         // 中石油 / 中石化 / 壳牌 / 中化道达尔 / 其他
    val prevRecorded: Boolean = true, // 上次加油是否已记录
    val note: String = "",
) {
    /** 实付单价 = 实付金额 ÷ 量 */
    val actualUnitPrice: Double get() = if (volume > 0.0) actualAmount / volume else 0.0
    /** 优惠金额 = 机显金额 − 实付金额 */
    val discountAmount: Double get() = displayAmount - actualAmount
}

@Serializable
data class ExpenseRecord(
    val id: String,
    val vehicleId: String,
    val time: Long,
    val category: String,   // 维修保养 / 保险 / 交通罚款 / 高速费 / 其他
    val amount: Double,
    val note: String = "",
)

@Serializable
data class AppData(
    val vehicles: List<Vehicle> = emptyList(),
    val energyRecords: List<EnergyRecord> = emptyList(),
    val expenses: List<ExpenseRecord> = emptyList(),
    /** 外观：system / light / dark */
    val themeMode: String = THEME_SYSTEM,
)

const val THEME_SYSTEM = "system"
const val THEME_LIGHT = "light"
const val THEME_DARK = "dark"

/** 固定选项池 */
object Options {
    val FUEL_GRADES = listOf("92#", "95#", "E92", "E95", "98#")
    val EV_GRADE = "电"
    val STATIONS = listOf("中石油", "中石化", "壳牌", "中化道达尔", "其他")
    val EV_STATIONS = listOf("国家电网", "特来电", "星星充电", "家用桩", "其他")
    val EXPENSE_CATEGORIES = listOf("维修保养", "保险", "交通罚款", "高速费", "其他")
}
