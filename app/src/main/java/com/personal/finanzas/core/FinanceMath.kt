package com.personal.finanzas.core

import com.personal.finanzas.data.IncomeFrequency
import com.personal.finanzas.data.LoanFrequency
import com.personal.finanzas.data.SurchargeEstimate
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * Toda la lógica financiera y de fechas de la app. Es código Kotlin puro para poder
 * probarlo con tests de JVM sin depender de Android.
 */
object FinanceMath {

    private val MONEY_REGEX = Regex("^\\d{1,10}(\\.\\d{1,2})?$")
    private val RATE_REGEX = Regex("^\\d{1,3}(\\.\\d{1,2})?$")
    private val DAYS_PER_YEAR = BigDecimal(365)
    private val BPS_DIVISOR = BigDecimal(10_000)
    private val IVA_RATE = BigDecimal("0.16")

    private val SHORT_MONTHS = arrayOf(
        "ene", "feb", "mar", "abr", "may", "jun",
        "jul", "ago", "sep", "oct", "nov", "dic"
    )
    private val LONG_MONTHS = arrayOf(
        "enero", "febrero", "marzo", "abril", "mayo", "junio",
        "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"
    )
    private val WEEKDAYS = arrayOf(
        "lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"
    )

    // ---------------------------------------------------------------------
    // Dinero y tasas
    // ---------------------------------------------------------------------

    fun formatMoney(cents: Long, showPlus: Boolean = false): String {
        val negative = cents < 0
        val absolute = if (cents == Long.MIN_VALUE) Long.MAX_VALUE else abs(cents)
        val whole = absolute / 100
        val fraction = absolute % 100
        val grouped = groupThousands(whole)
        val sign = when {
            negative -> "-"
            showPlus && cents > 0 -> "+"
            else -> ""
        }
        return "$sign$$grouped.${fraction.toString().padStart(2, '0')}"
    }

    /** Formato sin símbolo ni separadores, pensado para precargar campos de texto. */
    fun formatMoneyPlain(cents: Long): String {
        val negative = cents < 0
        val absolute = if (cents == Long.MIN_VALUE) Long.MAX_VALUE else abs(cents)
        val whole = absolute / 100
        val fraction = absolute % 100
        return "${if (negative) "-" else ""}$whole.${fraction.toString().padStart(2, '0')}"
    }

    private fun groupThousands(value: Long): String {
        val raw = value.toString()
        val builder = StringBuilder()
        for (i in raw.indices) {
            if (i > 0 && (raw.length - i) % 3 == 0) builder.append(',')
            builder.append(raw[i])
        }
        return builder.toString()
    }

    fun parseMoneyToCents(raw: String): Long? {
        var cleaned = raw.trim()
            .replace("$", "")
            .replace("\u00A0", "")
            .replace(" ", "")
        if (cleaned.isEmpty()) return null
        // Acepta "1,234.56", "1,234", "1234,56" y "1.234,56" (formatos mx y es).
        cleaned = when {
            cleaned.contains(',') && cleaned.contains('.') -> {
                if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
                    // Formato 1.234,56: puntos de miles y coma decimal.
                    cleaned.replace(".", "").replace(',', '.')
                } else {
                    // Formato 1,234.56: comas de miles y punto decimal.
                    cleaned.replace(",", "")
                }
            }
            cleaned.contains(',') -> {
                val parts = cleaned.split(',')
                when {
                    parts.size == 2 && parts[0].isNotEmpty() && parts[1].length in 1..2 ->
                        parts[0] + "." + parts[1]
                    parts.all { it.isNotEmpty() } && parts.drop(1).all { it.length == 3 } ->
                        parts.joinToString("")
                    else -> return null
                }
            }
            else -> cleaned
        }
        if (!MONEY_REGEX.matches(cleaned)) return null
        return runCatching {
            BigDecimal(cleaned).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
        }.getOrNull()
    }

    fun parseRateToBps(raw: String): Long? {
        val cleaned = raw.trim().replace("%", "").replace(",", ".").replace(" ", "")
        if (cleaned.isEmpty() || !RATE_REGEX.matches(cleaned)) return null
        return runCatching {
            val value = BigDecimal(cleaned)
            if (value > BigDecimal(100)) null
            else value.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
        }.getOrNull()
    }

    fun formatRate(bps: Long): String {
        val value = BigDecimal.valueOf(bps).movePointLeft(2).stripTrailingZeros()
        return "${value.toPlainString()}%"
    }

    // ---------------------------------------------------------------------
    // Rendimientos
    // ---------------------------------------------------------------------

    /**
     * Rendimiento simple diario: saldo * tasa anual * días / 365.
     * No capitaliza automáticamente: el interés estimado se consolida cuando el usuario
     * actualiza el saldo o cambia la tasa.
     */
    fun pendingYieldCents(
        balanceCents: Long,
        annualRateBps: Long,
        lastAccrualDate: LocalDate,
        today: LocalDate
    ): Long {
        if (balanceCents <= 0 || annualRateBps <= 0) return 0
        val days = ChronoUnit.DAYS.between(lastAccrualDate, today)
        if (days <= 0) return 0
        val numerator = BigDecimal.valueOf(balanceCents)
            .multiply(BigDecimal.valueOf(annualRateBps))
            .multiply(BigDecimal.valueOf(days))
        val denominator = BPS_DIVISOR.multiply(DAYS_PER_YEAR)
        return numerator.divide(denominator, 0, RoundingMode.HALF_UP).toLong()
    }

    fun dailyYieldCents(balanceCents: Long, annualRateBps: Long): Long {
        if (balanceCents <= 0 || annualRateBps <= 0) return 0
        val numerator = BigDecimal.valueOf(balanceCents).multiply(BigDecimal.valueOf(annualRateBps))
        val denominator = BPS_DIVISOR.multiply(DAYS_PER_YEAR)
        return numerator.divide(denominator, 0, RoundingMode.HALF_UP).toLong()
    }

    // ---------------------------------------------------------------------
    // Fechas de tarjetas y MSI
    // ---------------------------------------------------------------------

    fun clampDate(yearMonth: YearMonth, day: Int): LocalDate {
        val safeDay = day.coerceIn(1, yearMonth.lengthOfMonth())
        return yearMonth.atDay(safeDay)
    }

    /** Fecha de corte a la que pertenece una compra (el corte incluye compras de ese día). */
    fun cutDateForPurchase(purchaseDate: LocalDate, cutDay: Int): LocalDate {
        val month = YearMonth.from(purchaseDate)
        val candidate = clampDate(month, cutDay)
        return if (candidate < purchaseDate) clampDate(month.plusMonths(1), cutDay) else candidate
    }

    /** Fecha límite de pago que corresponde a una fecha de corte. */
    fun dueDateForCut(cutDate: LocalDate, cutDay: Int, dueDay: Int): LocalDate {
        val month = YearMonth.from(cutDate)
        return if (dueDay > cutDay) {
            clampDate(month, dueDay)
        } else {
            clampDate(month.plusMonths(1), dueDay)
        }
    }

    fun firstDueDateForPurchase(purchaseDate: LocalDate, cutDay: Int, dueDay: Int): LocalDate {
        return dueDateForCut(cutDateForPurchase(purchaseDate, cutDay), cutDay, dueDay)
    }

    fun addMonthsClamped(date: LocalDate, months: Int, preferredDay: Int): LocalDate {
        return clampDate(YearMonth.from(date).plusMonths(months.toLong()), preferredDay)
    }

    /** Fechas de pago de una compra: una por mes si es MSI, una sola si es de contado. */
    fun purchaseDueDates(purchaseDate: LocalDate, months: Int, cutDay: Int, dueDay: Int): List<LocalDate> {
        val first = firstDueDateForPurchase(purchaseDate, cutDay, dueDay)
        return (0 until months).map { index -> addMonthsClamped(first, index, dueDay) }
    }

    /** Próxima fecha de corte, incluyendo hoy si hoy es el día de corte. */
    fun nextCutDate(today: LocalDate, cutDay: Int): LocalDate {
        val month = YearMonth.from(today)
        val candidate = clampDate(month, cutDay)
        return if (candidate < today) clampDate(month.plusMonths(1), cutDay) else candidate
    }

    /** Próxima fecha límite de pago, incluyendo hoy si hoy es el día límite. */
    fun nextDueDate(today: LocalDate, dueDay: Int): LocalDate {
        val month = YearMonth.from(today)
        val candidate = clampDate(month, dueDay)
        return if (candidate < today) clampDate(month.plusMonths(1), dueDay) else candidate
    }

    // ---------------------------------------------------------------------
    // Préstamos
    // ---------------------------------------------------------------------

    fun scheduleForLoan(firstPaymentDate: LocalDate, count: Int, frequency: LoanFrequency): List<LocalDate> {
        if (count <= 0) return emptyList()
        val preferredDay = firstPaymentDate.dayOfMonth
        return (0 until count).map { index ->
            when (frequency) {
                LoanFrequency.ONCE -> firstPaymentDate
                LoanFrequency.WEEKLY -> firstPaymentDate.plusWeeks(index.toLong())
                LoanFrequency.BIWEEKLY -> firstPaymentDate.plusDays(14L * index)
                LoanFrequency.MONTHLY -> addMonthsClamped(firstPaymentDate, index, preferredDay)
            }
        }
    }

    /** Reparte un monto en cuotas iguales; el residuo en centavos va en las primeras cuotas. */
    fun defaultInstallmentAmounts(totalCents: Long, count: Int): List<Long> {
        if (count <= 0 || totalCents <= 0) return emptyList()
        val base = totalCents / count
        val remainder = totalCents % count
        return (0 until count).map { index -> base + if (index < remainder) 1L else 0L }
    }

    // ---------------------------------------------------------------------
    // Ingresos recurrentes, deudas recurrentes y recargos
    // ---------------------------------------------------------------------

    fun incomePaymentAmounts(monthlyCents: Long, frequency: IncomeFrequency): List<Long> {
        if (monthlyCents <= 0L) return emptyList()
        return defaultInstallmentAmounts(monthlyCents, frequency.paymentsPerMonth)
    }

    private fun incomeDateAt(anchor: LocalDate, frequency: IncomeFrequency, index: Int): LocalDate {
        return when (frequency) {
            IncomeFrequency.MONTHLY -> addMonthsClamped(anchor, index, anchor.dayOfMonth)
            IncomeFrequency.BIWEEKLY -> anchor.plusDays(14L * index)
            IncomeFrequency.WEEKLY -> anchor.plusDays(7L * index)
        }
    }

    private fun firstIncomeIndex(anchor: LocalDate, frequency: IncomeFrequency, today: LocalDate): Int {
        if (!anchor.isBefore(today)) return 0
        return when (frequency) {
            IncomeFrequency.MONTHLY -> {
                var index = 1
                while (index < 2400) {
                    if (!incomeDateAt(anchor, frequency, index).isBefore(today)) return index
                    index++
                }
                index
            }
            IncomeFrequency.BIWEEKLY -> {
                val elapsedDays = ChronoUnit.DAYS.between(anchor, today)
                ((elapsedDays + 13) / 14).toInt()
            }
            IncomeFrequency.WEEKLY -> {
                val elapsedDays = ChronoUnit.DAYS.between(anchor, today)
                ((elapsedDays + 6) / 7).toInt()
            }
        }
    }

    /** Próxima ocurrencia de un ingreso recurrente, rodando automáticamente si la fecha ya pasó. */
    fun nextIncomeSlot(anchor: LocalDate, frequency: IncomeFrequency, today: LocalDate): IncomeSlot {
        val index = firstIncomeIndex(anchor, frequency, today)
        return IncomeSlot(index, incomeDateAt(anchor, frequency, index))
    }

    /** Ocurrencias de un ingreso entre hoy y [horizonEnd], con su índice de secuencia. */
    fun incomeSlots(
        anchor: LocalDate,
        frequency: IncomeFrequency,
        today: LocalDate,
        horizonEnd: LocalDate
    ): List<IncomeSlot> {
        val result = ArrayList<IncomeSlot>()
        var index = firstIncomeIndex(anchor, frequency, today)
        while (result.size < 5000) {
            val date = incomeDateAt(anchor, frequency, index)
            if (date.isAfter(horizonEnd)) break
            result.add(IncomeSlot(index, date))
            index++
        }
        return result
    }

    /** Próxima fecha de pago de una deuda recurrente (incluye hoy si hoy es el día de pago). */
    fun nextRecurringDate(paymentDay: Int, today: LocalDate): LocalDate = nextDueDate(today, paymentDay)

    /** Próximas [count] fechas de una deuda recurrente mensual. */
    fun recurringOccurrenceDates(paymentDay: Int, today: LocalDate, count: Int = 24): List<LocalDate> {
        val result = ArrayList<LocalDate>()
        val currentMonth = YearMonth.from(today)
        var offset = 0
        while (result.size < count && offset < count + 3) {
            val date = clampDate(currentMonth.plusMonths(offset.toLong()), paymentDay)
            if (!date.isBefore(today)) result.add(date)
            offset++
        }
        return result
    }

    /**
     * Estimación de lo que se sumaría a la deuda si no se paga el requerimiento actual:
     * interés mensual simple + comisión por pago tardío + IVA 16% sobre ambos.
     * Devuelve null si no hay tasa ni comisión capturada.
     */
    fun surchargeEstimate(
        baseCents: Long,
        annualRateBps: Long?,
        lateFeeCents: Long?
    ): SurchargeEstimate? {
        if (baseCents <= 0 || (annualRateBps == null && lateFeeCents == null)) return null
        val interest = if (annualRateBps != null && annualRateBps > 0) {
            BigDecimal.valueOf(baseCents)
                .multiply(BigDecimal.valueOf(annualRateBps))
                .divide(BigDecimal.valueOf(120_000L), 0, RoundingMode.HALF_UP)
                .toLong()
        } else {
            0L
        }
        val fee = (lateFeeCents ?: 0L).coerceAtLeast(0L)
        val taxable = BigDecimal.valueOf(interest + fee)
        val iva = taxable.multiply(IVA_RATE).setScale(0, RoundingMode.HALF_UP).toLong()
        return SurchargeEstimate(
            baseCents = baseCents,
            interestCents = interest,
            lateFeeCents = fee,
            ivaCents = iva,
            totalCents = interest + fee + iva
        )
    }

    // ---------------------------------------------------------------------
    // Etiquetas de fecha
    // ---------------------------------------------------------------------

    fun formatDayMonth(date: LocalDate): String =
        "${date.dayOfMonth} ${SHORT_MONTHS[date.monthValue - 1]}"

    fun formatDayMonthYear(date: LocalDate): String =
        "${date.dayOfMonth} ${SHORT_MONTHS[date.monthValue - 1]} ${date.year}"

    fun formatMonthYear(date: LocalDate): String =
        "${LONG_MONTHS[date.monthValue - 1]} ${date.year}"

    fun formatMonthYear(month: YearMonth): String =
        "${LONG_MONTHS[month.monthValue - 1]} ${month.year}"

    fun formatMonthShort(month: YearMonth): String =
        "${SHORT_MONTHS[month.monthValue - 1]} ${month.year}"

    fun formatFullDate(date: LocalDate): String =
        "${date.dayOfMonth} de ${LONG_MONTHS[date.monthValue - 1]} de ${date.year}"

    fun formatWeekdayDate(date: LocalDate): String {
        val weekday = WEEKDAYS[date.dayOfWeek.value - 1].replaceFirstChar { it.uppercase() }
        return "$weekday, ${date.dayOfMonth} de ${LONG_MONTHS[date.monthValue - 1]}"
    }

    fun capitalize(text: String): String =
        text.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }

    /** Etiqueta relativa para un vencimiento. */
    fun relativeDueLabel(dueDate: LocalDate, today: LocalDate, receivable: Boolean = false): String {
        val diff = ChronoUnit.DAYS.between(today, dueDate)
        return when {
            diff < 0 -> {
                val days = -diff
                if (receivable) {
                    if (days == 1L) "Venció ayer" else "Venció hace $days días"
                } else {
                    if (days == 1L) "Venció ayer" else "Vencido hace $days días"
                }
            }
            diff == 0L -> if (receivable) "Cobro hoy" else "Vence hoy"
            diff == 1L -> if (receivable) "Se cobra mañana" else "Vence mañana"
            else -> if (receivable) "En $diff días" else "Vence en $diff días"
        }
    }

    fun relativeEventLabel(date: LocalDate, today: LocalDate): String {
        val diff = ChronoUnit.DAYS.between(today, date)
        return when {
            diff == 0L -> "Hoy"
            diff == 1L -> "Mañana"
            diff > 1L -> "En $diff días"
            diff == -1L -> "Ayer"
            else -> "Hace ${-diff} días"
        }
    }

    fun isOverdue(dueDate: String, today: LocalDate): Boolean =
        LocalDate.parse(dueDate).isBefore(today)
}


data class IncomeSlot(val sequence: Int, val date: LocalDate)
