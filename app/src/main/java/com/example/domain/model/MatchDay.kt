package com.example.domain.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class MatchDay(
  val year: Int,
  val month: Int, // 1..12
  val dayOfMonth: Int,
) : Comparable<MatchDay> {

  fun toCalendar(): Calendar {
    return Calendar.getInstance(MAKKAH_TIMEZONE).apply {
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, month - 1)
      set(Calendar.DAY_OF_MONTH, dayOfMonth)
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
  }

  fun plusDays(days: Int): MatchDay {
    val cal = toCalendar()
    cal.add(Calendar.DAY_OF_YEAR, days)
    return fromCalendar(cal)
  }

  fun toApiDateParam(): String {
    return String.format(Locale.US, "%04d%02d%02d", year, month, dayOfMonth)
  }

  fun toUtcMillis(): Long {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, month - 1)
      set(Calendar.DAY_OF_MONTH, dayOfMonth)
      set(Calendar.HOUR_OF_DAY, 12)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
  }

  fun shortDayLabel(today: MatchDay = today()): String {
    return when (this) {
      today -> "اليوم"
      today.plusDays(-1) -> "أمس"
      today.plusDays(1) -> "غداً"
      else -> {
        val arabicLocale = Locale.forLanguageTag("ar")
        val fmt = SimpleDateFormat("EEE", arabicLocale).apply {
          timeZone = MAKKAH_TIMEZONE
        }
        fmt.format(toCalendar().time)
      }
    }
  }

  fun dayMonthNumeric(): String {
    return String.format(Locale.US, "%02d/%02d", dayOfMonth, month)
  }

  fun fullArabicHeader(today: MatchDay = today()): String {
    val arabicLocale = Locale.forLanguageTag("ar")
    val fmt = SimpleDateFormat("EEEE، d MMMM yyyy", arabicLocale).apply {
      timeZone = MAKKAH_TIMEZONE
    }
    val dateStr = fmt.format(toCalendar().time)
    return when (this) {
      today -> "اليوم • $dateStr"
      today.plusDays(-1) -> "أمس • $dateStr"
      today.plusDays(1) -> "غداً • $dateStr"
      else -> dateStr
    }
  }

  fun daysUntil(other: MatchDay): Int {
    val diffMillis = other.toUtcMillis() - toUtcMillis()
    return kotlin.math.round(diffMillis / 86_400_000.0).toInt()
  }

  override fun compareTo(other: MatchDay): Int {
    if (year != other.year) return year.compareTo(other.year)
    if (month != other.month) return month.compareTo(other.month)
    return dayOfMonth.compareTo(other.dayOfMonth)
  }

  companion object {
    val MAKKAH_TIMEZONE: TimeZone = TimeZone.getTimeZone("Asia/Riyadh")

    fun today(): MatchDay = fromCalendar(Calendar.getInstance(MAKKAH_TIMEZONE))

    fun fromCalendar(cal: Calendar): MatchDay {
      return MatchDay(
        year = cal.get(Calendar.YEAR),
        month = cal.get(Calendar.MONTH) + 1,
        dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
      )
    }

    fun fromUtcMillis(millis: Long): MatchDay {
      val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = millis
      }
      return fromCalendar(cal)
    }
  }
}
