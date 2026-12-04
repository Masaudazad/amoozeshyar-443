package com.amozeshyar.app.util

import java.util.Calendar

object Jalali {
    val MONTHS = arrayOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    fun toJalali(gy0: Int, gm: Int, gd: Int): IntArray {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        var jy = if (gy0 <= 1600) 0 else 979
        val gy = if (gy0 <= 1600) gy0 - 621 else gy0 - 1600
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = (365 * gy) + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 - 80 + gd + gdm[gm - 1]
        jy += 33 * (days / 12053)
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm = if (days < 186) 1 + days / 31 else 7 + (days - 186) / 30
        val jd = 1 + if (days < 186) days % 31 else (days - 186) % 30
        return intArrayOf(jy, jm, jd)
    }

    fun toGregorian(jy0: Int, jm: Int, jd: Int): IntArray {
        var jy = jy0
        var gy = if (jy <= 979) 621 else 1600
        jy = if (jy <= 979) jy else jy - 979
        var days = (365 * jy) + (jy / 33) * 8 + ((jy % 33) + 3) / 4 + 78 + jd +
                (if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186)
        gy += 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            days -= 1
            gy += 100 * (days / 36524)
            days %= 36524
            if (days >= 365) days += 1
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val leap = (gy % 4 == 0 && gy % 100 != 0) || gy % 400 == 0
        val salA = intArrayOf(0, 31, if (leap) 29 else 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        var gm = 0
        while (gm < 13 && gd > salA[gm]) {
            gd -= salA[gm]
            gm += 1
        }
        return intArrayOf(gy, gm, gd)
    }

    fun isLeap(jy: Int): Boolean {
        return intArrayOf(1, 5, 9, 13, 17, 22, 26, 30).contains(jy % 33)
    }

    fun monthDays(jy: Int, jm: Int): Int {
        if (jm <= 6) return 31
        if (jm <= 11) return 30
        return if (isLeap(jy)) 30 else 29
    }

    fun isoToJalali(iso: String): IntArray? {
        return try {
            val parts = iso.split("-")
            if (parts.size < 3) return null
            toJalali(parts[0].toInt(), parts[1].toInt(), parts[2].toInt())
        } catch (e: Exception) {
            null
        }
    }

    fun jalaliToIso(jy: Int, jm: Int, jd: Int): String {
        val g = toGregorian(jy, jm, jd)
        return String.format("%04d-%02d-%02d", g[0], g[1], g[2])
    }

    fun todayIso(): String {
        val c = Calendar.getInstance()
        return String.format("%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    fun faJalali(iso: String): String {
        if (iso.isBlank()) return "—"
        val j = isoToJalali(iso) ?: return "—"
        return "${toFa(j[2])} ${MONTHS[j[1] - 1]} ${toFa(j[0])}"
    }

    fun faJalaliShort(iso: String): String {
        if (iso.isBlank()) return "—"
        val j = isoToJalali(iso) ?: return "—"
        return "${toFa(j[2])} ${MONTHS[j[1] - 1]}"
    }

    fun faWeekday(iso: String): String {
        return try {
            val p = iso.split("-")
            val cal = Calendar.getInstance()
            cal.set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt())
            when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.SUNDAY -> "یکشنبه"
                Calendar.MONDAY -> "دوشنبه"
                Calendar.TUESDAY -> "سه‌شنبه"
                Calendar.WEDNESDAY -> "چهارشنبه"
                Calendar.THURSDAY -> "پنجشنبه"
                Calendar.FRIDAY -> "جمعه"
                else -> "شنبه"
            }
        } catch (e: Exception) {
            ""
        }
    }
}

fun toFa(value: Any?): String {
    val s = value?.toString() ?: ""
    val digits = "۰۱۲۳۴۵۶۷۸۹"
    val sb = StringBuilder()
    for (ch in s) {
        sb.append(if (ch in '0'..'9') digits[ch - '0'] else ch)
    }
    return sb.toString()
}
