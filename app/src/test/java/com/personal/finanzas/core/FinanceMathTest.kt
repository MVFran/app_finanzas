package com.personal.finanzas.core

import com.personal.finanzas.data.IncomeFrequency
import com.personal.finanzas.data.LoanFrequency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class FinanceMathTest {

    @Test
    fun moneyFormatAndParse() {
        assertEquals("$1,234.56", FinanceMath.formatMoney(123456))
        assertEquals("-$1,234.56", FinanceMath.formatMoney(-123456))
        assertEquals("+$10.00", FinanceMath.formatMoney(1000, showPlus = true))
        assertEquals(123456L, FinanceMath.parseMoneyToCents("1,234.56"))
        assertEquals(123456L, FinanceMath.parseMoneyToCents("$1234.56"))
        assertEquals(120000L, FinanceMath.parseMoneyToCents("1,200"))
        assertEquals(123456L, FinanceMath.parseMoneyToCents("1,234.56"))
        assertEquals(123456L, FinanceMath.parseMoneyToCents("1234,56"))
        assertNull(FinanceMath.parseMoneyToCents("1,234,56"))
        assertEquals(123400L, FinanceMath.parseMoneyToCents("1,234"))
        assertEquals(123456L, FinanceMath.parseMoneyToCents("1.234,56"))
        assertNull(FinanceMath.parseMoneyToCents("12.345"))
        assertNull(FinanceMath.parseMoneyToCents("-5"))
        assertNull(FinanceMath.parseMoneyToCents("abc"))
        assertEquals(1450L, FinanceMath.parseRateToBps("14.5"))
        assertEquals("14.5%", FinanceMath.formatRate(1450))
        assertEquals("15%", FinanceMath.formatRate(1500))
    }

    @Test
    fun dailyYieldIsProratedBy365() {
        val today = LocalDate.of(2026, 3, 31)
        val thirtyDaysAgo = LocalDate.of(2026, 3, 1)
        // $10,000 al 14.5% anual durante 30 días = 119.178... -> $119.18
        assertEquals(11918L, FinanceMath.pendingYieldCents(1_000_000, 1450, thirtyDaysAgo, today))
        assertEquals(397L, FinanceMath.dailyYieldCents(1_000_000, 1450))
        assertEquals(0L, FinanceMath.pendingYieldCents(1_000_000, 1450, today, today))
        assertEquals(0L, FinanceMath.pendingYieldCents(1_000_000, 0, thirtyDaysAgo, today))
    }

    @Test
    fun purchaseOnCutDayBelongsToCurrentStatement() {
        // Corte 15, pago 10 del mes siguiente.
        val due = FinanceMath.firstDueDateForPurchase(LocalDate.of(2026, 3, 15), 15, 10)
        assertEquals(LocalDate.of(2026, 4, 10), due)
        // Compra después del corte -> corte de abril, pago 10 de mayo.
        assertEquals(
            LocalDate.of(2026, 5, 10),
            FinanceMath.firstDueDateForPurchase(LocalDate.of(2026, 3, 16), 15, 10)
        )
        // Compra antes del corte -> pago 10 de abril.
        assertEquals(
            LocalDate.of(2026, 4, 10),
            FinanceMath.firstDueDateForPurchase(LocalDate.of(2026, 3, 10), 15, 10)
        )
    }

    @Test
    fun dueDayAfterCutDayIsSameMonth() {
        // Corte 15, pago 25 -> mismo mes.
        assertEquals(
            LocalDate.of(2026, 3, 25),
            FinanceMath.firstDueDateForPurchase(LocalDate.of(2026, 3, 10), 15, 25)
        )
        // Compra después del corte -> siguiente corte y pago en abril.
        assertEquals(
            LocalDate.of(2026, 4, 25),
            FinanceMath.firstDueDateForPurchase(LocalDate.of(2026, 3, 20), 15, 25)
        )
    }

    @Test
    fun msiScheduleClampsToMonthEnd() {
        val dates = FinanceMath.purchaseDueDates(LocalDate.of(2026, 1, 20), 4, 31, 31)
        // Compra 20 ene, corte 31 ene, pago 31 -> como dueDay <= cutDay, paga el último día del mes siguiente.
        assertEquals(
            listOf(
                LocalDate.of(2026, 2, 28),
                LocalDate.of(2026, 3, 31),
                LocalDate.of(2026, 4, 30),
                LocalDate.of(2026, 5, 31)
            ),
            dates
        )
    }

    @Test
    fun nextCutAndDueIncludeToday() {
        val cutDay = LocalDate.of(2026, 3, 15)
        assertEquals(cutDay, FinanceMath.nextCutDate(cutDay, 15))
        assertEquals(LocalDate.of(2026, 4, 15), FinanceMath.nextCutDate(LocalDate.of(2026, 3, 16), 15))
        assertEquals(LocalDate.of(2026, 3, 10), FinanceMath.nextDueDate(LocalDate.of(2026, 3, 5), 10))
        assertEquals(LocalDate.of(2026, 4, 10), FinanceMath.nextDueDate(LocalDate.of(2026, 3, 11), 10))
    }

    @Test
    fun loanScheduleFrequencies() {
        val first = LocalDate.of(2026, 1, 31)
        assertEquals(
            listOf(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31)),
            FinanceMath.scheduleForLoan(first, 3, LoanFrequency.MONTHLY)
        )
        assertEquals(
            listOf(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 7), LocalDate.of(2026, 2, 14)),
            FinanceMath.scheduleForLoan(first, 3, LoanFrequency.WEEKLY)
        )
        assertEquals(
            listOf(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 14)),
            FinanceMath.scheduleForLoan(first, 2, LoanFrequency.BIWEEKLY)
        )
        assertEquals(
            listOf(LocalDate.of(2026, 1, 31)),
            FinanceMath.scheduleForLoan(first, 1, LoanFrequency.ONCE)
        )
    }

    @Test
    fun defaultInstallmentsKeepExactTotal() {
        val amounts = FinanceMath.defaultInstallmentAmounts(10_000, 3)
        assertEquals(listOf(3334L, 3333L, 3333L), amounts)
        assertEquals(10_000L, amounts.sum())
    }

    @Test
    fun surchargeEstimateIncludesInterestFeeAndIva() {
        val estimate = FinanceMath.surchargeEstimate(100_000, 4500, 30_000)!!
        assertEquals(3_750L, estimate.interestCents)
        assertEquals(30_000L, estimate.lateFeeCents)
        assertEquals(5_400L, estimate.ivaCents)
        assertEquals(39_150L, estimate.totalCents)
        assertEquals(139_150L, estimate.totalWithSurchargeCents)
        assertNull(FinanceMath.surchargeEstimate(100_000, null, null))
        val noInterest = FinanceMath.surchargeEstimate(100_000, 0, 1_000)!!
        assertEquals(0L, noInterest.interestCents)
        assertEquals(160L, noInterest.ivaCents)
        assertEquals(1_160L, noInterest.totalCents)
    }

    @Test
    fun monthlySalaryIsSplitByFrequency() {
        assertEquals(listOf(1_500_000L), FinanceMath.incomePaymentAmounts(1_500_000, IncomeFrequency.MONTHLY))
        assertEquals(listOf(750_000L, 750_000L), FinanceMath.incomePaymentAmounts(1_500_000, IncomeFrequency.BIWEEKLY))
        assertEquals(
            listOf(375_000L, 375_000L, 375_000L, 375_000L),
            FinanceMath.incomePaymentAmounts(1_500_000, IncomeFrequency.WEEKLY)
        )
        // Los centavos sobrantes van en los primeros pagos para completar el total mensual.
        assertEquals(listOf(5_001L, 5_000L), FinanceMath.incomePaymentAmounts(10_001, IncomeFrequency.BIWEEKLY))
        assertEquals(10_001L, FinanceMath.incomePaymentAmounts(10_001, IncomeFrequency.WEEKLY).sum())
    }

    @Test
    fun nextIncomeSlotRollsForwardAutomatically() {
        val monthly = FinanceMath.nextIncomeSlot(
            LocalDate.of(2026, 1, 31), IncomeFrequency.MONTHLY, LocalDate.of(2026, 3, 5)
        )
        assertEquals(2, monthly.sequence)
        assertEquals(LocalDate.of(2026, 3, 31), monthly.date)

        val onPayday = FinanceMath.nextIncomeSlot(
            LocalDate.of(2026, 1, 31), IncomeFrequency.MONTHLY, LocalDate.of(2026, 3, 31)
        )
        assertEquals(LocalDate.of(2026, 3, 31), onPayday.date)

        val biweekly = FinanceMath.nextIncomeSlot(
            LocalDate.of(2026, 2, 28), IncomeFrequency.BIWEEKLY, LocalDate.of(2026, 3, 5)
        )
        assertEquals(1, biweekly.sequence)
        assertEquals(LocalDate.of(2026, 3, 14), biweekly.date)

        val weekly = FinanceMath.nextIncomeSlot(
            LocalDate.of(2026, 3, 1), IncomeFrequency.WEEKLY, LocalDate.of(2026, 3, 5)
        )
        assertEquals(1, weekly.sequence)
        assertEquals(LocalDate.of(2026, 3, 8), weekly.date)
    }

    @Test
    fun incomeSlotsRespectHorizonAndKeepSequence() {
        val slots = FinanceMath.incomeSlots(
            anchor = LocalDate.of(2026, 12, 25),
            frequency = IncomeFrequency.WEEKLY,
            today = LocalDate.of(2026, 12, 26),
            horizonEnd = LocalDate.of(2027, 1, 15)
        )
        // Ancla 25 dic (ya pasó); siguientes: 1, 8 y 15 de enero.
        assertEquals(listOf(1, 2, 3), slots.map { it.sequence })
        assertEquals(
            listOf(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 8), LocalDate.of(2027, 1, 15)),
            slots.map { it.date }
        )
    }

    @Test
    fun recurringDatesAreMonthlyAndClampToMonthEnd() {
        assertEquals(
            listOf(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31), LocalDate.of(2026, 4, 30)),
            FinanceMath.recurringOccurrenceDates(31, LocalDate.of(2026, 2, 10), count = 3)
        )
        assertEquals(
            LocalDate.of(2026, 2, 28),
            FinanceMath.recurringOccurrenceDates(31, LocalDate.of(2026, 2, 28), count = 1).first()
        )
        assertEquals(
            listOf(LocalDate.of(2026, 3, 31), LocalDate.of(2026, 4, 30), LocalDate.of(2026, 5, 31)),
            FinanceMath.recurringOccurrenceDates(31, LocalDate.of(2026, 3, 1), count = 3)
        )
        assertEquals(LocalDate.of(2026, 4, 5), FinanceMath.nextRecurringDate(5, LocalDate.of(2026, 3, 17)))
        assertEquals(LocalDate.of(2026, 3, 20), FinanceMath.nextRecurringDate(20, LocalDate.of(2026, 3, 17)))
    }

    @Test
    fun monthYearFormattingInSpanish() {
        assertEquals("diciembre 2026", FinanceMath.formatMonthYear(YearMonth.of(2026, 12)))
        assertEquals("17 dic 2026", FinanceMath.formatDayMonthYear(LocalDate.of(2026, 12, 17)))
        assertEquals("Vencido hace 2 días", FinanceMath.relativeDueLabel(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 17)))
        assertEquals("Vence en 3 días", FinanceMath.relativeDueLabel(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 17)))
        assertTrue(FinanceMath.isOverdue("2026-12-16", LocalDate.of(2026, 12, 17)))
    }
}
