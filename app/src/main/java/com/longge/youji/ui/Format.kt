package com.longge.youji.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Fmt {

    private val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.CHINA)
    private val shortFmt = DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.CHINA)
    private val fullFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.CHINA)
    private val monthDayFmt = DateTimeFormatter.ofPattern("M/d", Locale.CHINA)

    fun date(t: Long): String =
        Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(dateFmt)

    fun short(t: Long): String =
        Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(shortFmt)

    fun full(t: Long): String =
        Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(fullFmt)

    /** 图表轴用的短日期，如 12/14 */
    fun monthDay(t: Long): String =
        Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(monthDayFmt)

    /** 紧凑金额：上万折成「万」，用于柱子 / 大盘 */
    fun compact(v: Double): String = when {
        v >= 100_000_000 -> String.format(Locale.CHINA, "%.2f亿", v / 100_000_000)
        v >= 10_000 -> String.format(Locale.CHINA, "%.2f万", v / 10_000)
        v >= 1_000 -> String.format(Locale.CHINA, "%.0f", v)
        else -> String.format(Locale.CHINA, "%.1f", v)
    }

    /** 带符号的紧凑金额 */
    fun compactMoney(v: Double): String = "¥" + compact(v)

    /** 两位小数 */
    fun n2(v: Double): String = String.format(Locale.CHINA, "%.2f", v)

    /** 一位小数 */
    fun n1(v: Double): String = String.format(Locale.CHINA, "%.1f", v)

    /** 整数（四舍五入） */
    fun n0(v: Double): String = String.format(Locale.CHINA, "%.0f", v)

    /** 金额 */
    fun money(v: Double): String = "¥" + n2(v)

    /** 自适应小数位：大数少位，小数多位 */
    fun smart(v: Double): String = when {
        v == 0.0 -> "0"
        v < 0.01 -> String.format(Locale.CHINA, "%.4f", v)
        v < 1.0 -> String.format(Locale.CHINA, "%.3f", v)
        v < 100.0 -> String.format(Locale.CHINA, "%.2f", v)
        else -> String.format(Locale.CHINA, "%.1f", v)
    }

    fun parseDouble(s: String): Double? = s.trim().toDoubleOrNull()

    /** 数值回转成输入框文本：整数不带小数位 */
    fun plain(v: Double?): String = when {
        v == null -> ""
        v == v.toLong().toDouble() -> v.toLong().toString()
        else -> {
            val s = String.format(Locale.CHINA, "%.3f", v)
            s.trimEnd('0').trimEnd('.')
        }
    }

    /** 输入框里只允许数字与一个小数点 */
    fun sanitizeDecimal(input: String): String {
        var seenDot = false
        val sb = StringBuilder()
        for (c in input) {
            when {
                c.isDigit() -> sb.append(c)
                (c == '.' || c == '。') && !seenDot -> {
                    sb.append('.')
                    seenDot = true
                }
            }
            if (sb.length >= 9) break
        }
        return sb.toString()
    }
}
