package com.eid.wedjat.library

import java.time.Instant
import java.time.ZoneId

/** One day of visits, newest visit first. */
data class HistoryDay(val dayStart: Long, val items: List<HistoryItem>)

/**
 * Grouping and naming for the history screen: days newest first, and a label
 * that says «النهاردة» and «امبارح» instead of two dates.
 */
object HistoryDays {

    fun startOfDay(timestamp: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()

    fun group(items: List<HistoryItem>, zone: ZoneId): List<HistoryDay> {
        val byDay = LinkedHashMap<Long, MutableList<HistoryItem>>()
        items.sortedByDescending { it.visitedAt }.forEach { item ->
            val day = startOfDay(item.visitedAt, zone)
            byDay.getOrPut(day) { ArrayList() }.add(item)
        }
        return byDay.map { (day, list) -> HistoryDay(day, list) }
    }

    /** "النهاردة" / "امبارح" / "الأحد ٢١ ديسمبر" and their English twins. */
    fun label(dayStart: Long, now: Long, zone: ZoneId, arabic: Boolean): String {
        val today = startOfDay(now, zone)
        if (dayStart == today) return if (arabic) "النهاردة" else "Today"
        if (dayStart == startOfDay(today - 1, zone)) return if (arabic) "امبارح" else "Yesterday"
        val date = Instant.ofEpochMilli(dayStart).atZone(zone).toLocalDate()
        val todayDate = Instant.ofEpochMilli(today).atZone(zone).toLocalDate()
        val sameYear = date.year == todayDate.year
        return if (arabic) {
            val weekday = AR_WEEKDAYS[date.dayOfWeek.value - 1]
            val month = AR_MONTHS[date.monthValue - 1]
            val year = if (sameYear) "" else " ${arabicDigits(date.year)}"
            "$weekday ${arabicDigits(date.dayOfMonth)} $month$year"
        } else {
            val weekday = EN_WEEKDAYS[date.dayOfWeek.value - 1]
            val month = EN_MONTHS[date.monthValue - 1]
            val year = if (sameYear) "" else ", ${date.year}"
            "$weekday, ${date.dayOfMonth} $month$year"
        }
    }

    /** The clock time of one visit: "١٤:٣٢" in Arabic, "14:32" in English. */
    fun timeLabel(visitedAt: Long, zone: ZoneId, arabic: Boolean): String {
        val time = Instant.ofEpochMilli(visitedAt).atZone(zone).toLocalTime()
        val text = twoDigits(time.hour) + ":" + twoDigits(time.minute)
        return if (arabic) arabicDigitsText(text) else text
    }

    fun arabicDigits(number: Int): String = arabicDigitsText(number.toString())

    private fun twoDigits(value: Int): String = if (value < 10) "0$value" else value.toString()

    private fun arabicDigitsText(text: String): String = buildString(text.length) {
        text.forEach { ch -> append(if (ch in '0'..'9') ARABIC_DIGITS[ch - '0'] else ch) }
    }

    private const val ARABIC_DIGITS = "٠١٢٣٤٥٦٧٨٩"

    private val AR_WEEKDAYS = listOf(
        "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد",
    )
    private val AR_MONTHS = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
    )
    private val EN_WEEKDAYS = listOf(
        "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday",
    )
    private val EN_MONTHS = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )
}
