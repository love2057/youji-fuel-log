package com.longge.youji

import com.longge.youji.data.AppData
import com.longge.youji.data.XlsIo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream

/**
 * 用小熊油耗真实导出的 xls 验一遍：读得进来、导得出去、再读回来数据不丢。
 */
class XlsIoTest {

    private val sample = File("src/test/resources/sample.xls")

    @Test
    fun importXiaoXiongSample() {
        val result = sample.inputStream().use { XlsIo.read(it, AppData()) }
        val (data, summary) = result

        println("导入结果: ${summary.text()}")
        println("车辆: " + data.vehicles.joinToString { "${it.name}(${it.type})" })
        println("能源记录 ${data.energyRecords.size} 条，支出 ${data.expenses.size} 条")

        // 样例文件里两辆车（RX5 / 自由舰），一共 311 + 44 - 2 行表头 = 353 条加油记录
        assertEquals(2, data.vehicles.size)
        assertEquals(353, data.energyRecords.size)
        assertEquals(19, data.expenses.size)

        val first = data.energyRecords.minByOrNull { it.time }!!
        assertTrue("第一条记录时间应能解析", first.time > 0)
        // 全局最早的一条是自由舰 2017-07-17 那笔
        assertEquals(42.99, first.volume, 0.001)
        assertEquals(257.94, first.actualAmount, 0.001)

        val rong = data.energyRecords.filter { it.vehicleId == data.vehicles[0].id }
        assertTrue("加满/亮灯应被解析", rong.any { it.isFull && it.isLowWarning })
        assertTrue("加油站应被解析", rong.any { it.station.contains("中国石化") })

        // 重复导入不应产生重复数据
        val again = sample.inputStream().use { XlsIo.read(it, data) }
        assertEquals(353, again.first.energyRecords.size)
        assertTrue(again.second.skipped >= 353)
    }

    @Test
    fun roundTrip() {
        val imported = sample.inputStream().use { XlsIo.read(it, AppData()) }.first

        val out = File.createTempFile("youji-", ".xls")
        FileOutputStream(out).use { XlsIo.write(it, imported) }
        assertTrue("导出的文件要有内容", out.length() > 1024)

        val back = out.inputStream().use { XlsIo.read(it, AppData()) }.first
        assertEquals(imported.vehicles.size, back.vehicles.size)
        assertEquals(imported.energyRecords.size, back.energyRecords.size)
        assertEquals(imported.expenses.size, back.expenses.size)

        val origin = imported.energyRecords.maxByOrNull { it.time }!!
        val copy = back.energyRecords.maxByOrNull { it.time }!!
        assertEquals(origin.odometer, copy.odometer, 0.001)
        assertEquals(origin.actualAmount, copy.actualAmount, 0.001)
        assertEquals(origin.volume, copy.volume, 0.001)
        assertEquals(origin.isFull, copy.isFull)
        assertEquals(origin.prevRecorded, copy.prevRecorded)

        println("往返一致：${back.vehicles.size} 车 / ${back.energyRecords.size} 条油 / ${back.expenses.size} 条支出")
        out.delete()
    }
}
