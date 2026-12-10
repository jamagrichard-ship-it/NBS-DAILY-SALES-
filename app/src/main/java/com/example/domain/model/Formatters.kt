package com.example.domain.model

import com.example.data.local.BranchEntity
import com.example.data.local.DailyReportWithItems
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object Formatters {
    const val NO_SOLD_ITEM_NOTE = "NO_SOLD_ITEM"
    const val PROMODISER_DISPLAY_NAME = "Richard Janiaco Jamag (Promodiser)"

    val manilaTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Manila")
    private val usSymbols = DecimalFormatSymbols(Locale.US)
    private val pesoDecimalFormat = DecimalFormat("#,##0.00", usSymbols)
    private val integerFormat = DecimalFormat("#,##0", usSymbols)

    private fun isoDateFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = manilaTimeZone
            isLenient = false
        }

    private fun displayDateFormat(): SimpleDateFormat =
        SimpleDateFormat("MMMM d, yyyy", Locale.US).apply {
            timeZone = manilaTimeZone
        }

    private fun shortDateFormat(): SimpleDateFormat =
        SimpleDateFormat("MMM d", Locale.US).apply {
            timeZone = manilaTimeZone
        }

    private fun monthYearFormat(): SimpleDateFormat =
        SimpleDateFormat("MMMM yyyy", Locale.US).apply {
            timeZone = manilaTimeZone
        }

    private fun shortMonthFormat(): SimpleDateFormat =
        SimpleDateFormat("MMM yy", Locale.US).apply {
            timeZone = manilaTimeZone
        }

    fun todayIsoManila(nowMillis: Long = System.currentTimeMillis()): String {
        return isoDateFormat().format(Date(nowMillis))
    }

    fun dateToIsoManila(utcPickerMillis: Long): String {
        // Material3 DatePicker returns UTC midnight for the chosen calendar date.
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcPickerMillis
        }
        val manilaCal = Calendar.getInstance(manilaTimeZone).apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return isoDateFormat().format(manilaCal.time)
    }

    fun isoManilaToUtcPickerMillis(isoDate: String): Long {
        val date = parseIsoDate(isoDate) ?: return System.currentTimeMillis()
        val manilaCal = Calendar.getInstance(manilaTimeZone).apply { time = date }
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                manilaCal.get(Calendar.YEAR),
                manilaCal.get(Calendar.MONTH),
                manilaCal.get(Calendar.DAY_OF_MONTH),
                0,
                0,
                0
            )
        }
        return utcCal.timeInMillis
    }

    fun parseIsoDate(isoDate: String): Date? {
        return try {
            isoDateFormat().parse(isoDate)
        } catch (_: Exception) {
            null
        }
    }

    fun addDaysIso(isoDate: String, days: Int): String {
        val parsed = parseIsoDate(isoDate) ?: return isoDate
        val cal = Calendar.getInstance(manilaTimeZone).apply {
            time = parsed
            add(Calendar.DAY_OF_MONTH, days)
        }
        return isoDateFormat().format(cal.time)
    }

    fun monthStartIso(isoDate: String): String {
        return if (isoDate.length >= 7) "${isoDate.substring(0, 7)}-01" else isoDate
    }

    fun yearMonthOf(isoDate: String): String {
        return if (isoDate.length >= 7) isoDate.substring(0, 7) else isoDate
    }

    fun previousYearMonth(yearMonth: String): String {
        val parsed = parseIsoDate("$yearMonth-01") ?: return yearMonth
        val cal = Calendar.getInstance(manilaTimeZone).apply {
            time = parsed
            add(Calendar.MONTH, -1)
        }
        return isoDateFormat().format(cal.time).substring(0, 7)
    }

    fun lastNYearMonths(endYearMonth: String, count: Int): List<String> {
        val parsed = parseIsoDate("$endYearMonth-01") ?: return listOf(endYearMonth)
        val result = mutableListOf<String>()
        val cal = Calendar.getInstance(manilaTimeZone).apply {
            time = parsed
            add(Calendar.MONTH, -(count - 1))
        }
        repeat(count) {
            result.add(isoDateFormat().format(cal.time).substring(0, 7))
            cal.add(Calendar.MONTH, 1)
        }
        return result
    }

    fun weekStartIso(isoDate: String): String {
        val parsed = parseIsoDate(isoDate) ?: return isoDate
        val cal = Calendar.getInstance(manilaTimeZone).apply {
            time = parsed
            firstDayOfWeek = Calendar.MONDAY
            val dayOfWeek = get(Calendar.DAY_OF_WEEK)
            val diff = (dayOfWeek - Calendar.MONDAY + 7) % 7
            add(Calendar.DAY_OF_MONTH, -diff)
        }
        return isoDateFormat().format(cal.time)
    }

    fun formatPeso(centavos: Long): String {
        val sign = if (centavos < 0) "-" else ""
        val absValue = kotlin.math.abs(centavos) / 100.0
        return "${sign}₱${pesoDecimalFormat.format(absValue)}"
    }

    fun formatPesoCompact(centavos: Long): String {
        val absPesos = kotlin.math.abs(centavos) / 100.0
        val sign = if (centavos < 0) "-" else ""
        return when {
            absPesos >= 1_000_000.0 -> "${sign}₱${String.format(Locale.US, "%.2fM", absPesos / 1_000_000.0)}"
            absPesos >= 10_000.0 -> "${sign}₱${String.format(Locale.US, "%.1fK", absPesos / 1_000.0)}"
            else -> formatPeso(centavos)
        }
    }

    fun formatQuantity(quantity: Int): String = integerFormat.format(quantity)

    fun formatDisplayDate(isoDate: String): String {
        val date = parseIsoDate(isoDate) ?: return isoDate
        return displayDateFormat().format(date)
    }

    fun formatReportDateUppercase(isoDate: String): String {
        return formatDisplayDate(isoDate).uppercase(Locale.US)
    }

    fun formatShortDate(isoDate: String): String {
        val date = parseIsoDate(isoDate) ?: return isoDate
        return shortDateFormat().format(date)
    }

    fun formatMonthYear(yearMonth: String): String {
        val date = parseIsoDate("$yearMonth-01") ?: return yearMonth
        return monthYearFormat().format(date)
    }

    fun formatShortMonth(yearMonth: String): String {
        val date = parseIsoDate("$yearMonth-01") ?: return yearMonth
        return shortMonthFormat().format(date)
    }

    fun parsePesoToCentavos(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "").replace("₱", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP)
            if (bd <= BigDecimal.ZERO) return null
            bd.multiply(BigDecimal(100)).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun centavosToInputString(centavos: Long): String {
        val bd = BigDecimal(centavos).divide(BigDecimal(100), 2, RoundingMode.HALF_UP)
        return bd.toPlainString()
    }

    fun generateDailyReportText(
        reportWithItems: DailyReportWithItems,
        branch: BranchEntity,
        mtdSalesCentavos: Long
    ): String {
        val report = reportWithItems.report
        val builder = StringBuilder()
        builder.appendLine("DAILY SALES REPORT")
        builder.appendLine()
        builder.appendLine("DATE: ${formatReportDateUppercase(report.reportDate)}")
        builder.appendLine()
        builder.appendLine("BRANCH: ${branch.code} ${branch.name}")
        builder.appendLine()
        builder.appendLine("ITEMS SOLD:")
        if (reportWithItems.items.isEmpty()) {
            builder.appendLine("• NO SOLD ITEM FOR TODAY")
        } else {
            for (item in reportWithItems.items) {
                builder.appendLine(
                    "• ${item.productCode} - ${item.quantity} PCS (${formatPeso(item.amountCentavos)})"
                )
            }
        }
        builder.appendLine()
        builder.appendLine("TOTAL UNOFFICIAL QUANTITY SOLD: ${report.totalQuantity} PCS TOTAL")
        builder.appendLine()
        builder.appendLine("TOTAL UNOFFICIAL DAILY SALES: ${formatPeso(report.totalAmountCentavos)}")
        builder.appendLine()
        builder.append("MTD SALES: ${formatPeso(mtdSalesCentavos)}")
        return builder.toString()
    }
}
