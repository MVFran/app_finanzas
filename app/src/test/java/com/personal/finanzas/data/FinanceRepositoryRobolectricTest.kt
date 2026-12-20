package com.personal.finanzas.data

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.personal.finanzas.core.FinanceMath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class FinanceRepositoryRobolectricTest {

    private lateinit var context: Context
    private val databases = ArrayList<FinanceDatabase>()
    private val databaseNames = ArrayList<String>()
    private val prefsList = ArrayList<SharedPreferences>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        databases.forEach { runCatching { it.close() } }
        databaseNames.forEach { context.deleteDatabase(it) }
        prefsList.forEach { it.edit().clear().commit() }
    }

    private fun newRepo(): FinanceRepository {
        val suffix = System.nanoTime().toString()
        val dbName = "test_finanzas_$suffix.db"
        val prefs = context.getSharedPreferences("test_settings_$suffix", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val db = FinanceDatabase(context, dbName)
        databases.add(db)
        databaseNames.add(dbName)
        prefsList.add(prefs)
        return FinanceRepository(db, prefs)
    }

    @Test
    fun accountYieldAccruesAndConsolidatesWhenBalanceChanges() {
        val repo = newRepo()
        val d0 = LocalDate.of(2026, 3, 1)
        val id = repo.addAccount("Nu", "Nu", AccountType.DEBIT, 1_000_000, true, 1450, d0)

        var overview = repo.getOverview(d0, recordSnapshot = false)
        assertEquals(1_000_000L, overview.liquidCents)
        assertEquals(0L, overview.pendingYieldCents)

        val d30 = d0.plusDays(30)
        overview = repo.getOverview(d30, recordSnapshot = false)
        assertEquals(11_918L, overview.pendingYieldCents)
        assertEquals(1_011_918L, overview.liquidCents)

        // Cambiar solo el nombre no debe alterar la base ni la fecha de acumulación.
        repo.updateAccount(id, "Nu Cajita", "Nu", AccountType.DEBIT, 1_011_918, true, 1450, d30)
        overview = repo.getOverview(d30, recordSnapshot = false)
        assertEquals(11_918L, overview.pendingYieldCents)
        assertEquals("Nu Cajita", overview.accounts.first().account.name)

        // Actualizar con el saldo real del banco consolida el rendimiento y reinicia el conteo.
        repo.updateAccount(id, "Nu Cajita", "Nu", AccountType.DEBIT, 1_012_000, true, 1450, d30)
        overview = repo.getOverview(d30, recordSnapshot = false)
        assertEquals(1_012_000L, overview.liquidCents)
        assertEquals(0L, overview.pendingYieldCents)

        val d31 = d30.plusDays(1)
        overview = repo.getOverview(d31, recordSnapshot = false)
        assertEquals(1_012_000L + FinanceMath.dailyYieldCents(1_012_000, 1450), overview.liquidCents)
    }

    @Test
    fun cardMsiPurchasesPaymentsAndReplayWork() {
        val repo = newRepo()
        val cardId = repo.addCard("Nu Crédito", "Nu", 15, 10, 5_000_000, 4500, 30_000)

        val msiId = repo.addPurchase(
            cardId, "Laptop", LocalDate.of(2026, 3, 10), 1_200_000, isMsi = true, months = 12, openingPaidCount = 0, notes = ""
        )
        val cashId = repo.addPurchase(
            cardId, "Supermercado", LocalDate.of(2026, 3, 20), 150_000, isMsi = false, months = 1, openingPaidCount = 0, notes = ""
        )

        val today = LocalDate.of(2026, 3, 17)
        var card = repo.getOverview(today, recordSnapshot = false).cardById(cardId)!!
        assertEquals(1_350_000L, card.totalDebtCents)
        assertEquals("2026-04-10", card.nextDueDate)
        assertEquals(100_000L, card.nextDueCents)
        assertEquals(100_000L, card.requiredNowCents)
        assertEquals(0L, card.overdueCents)
        assertEquals("2027-03-10", card.msiEndDate)
        assertEquals("2026-04-15", card.nextCutDate)
        assertEquals("2026-04-10", card.nextDueCalendarDate)
        val surcharge = card.surcharge!!
        assertEquals(3_750L, surcharge.interestCents)
        assertEquals(30_000L, surcharge.lateFeeCents)
        assertEquals(5_400L, surcharge.ivaCents)
        assertEquals(39_150L, surcharge.totalCents)

        val msiPurchase = card.purchases.first { it.purchase.id == msiId }
        assertEquals(12, msiPurchase.installments.size)
        assertEquals("2026-04-10", msiPurchase.installments.first().dueDate)
        assertEquals("2027-03-10", msiPurchase.installments.last().dueDate)
        assertEquals(1_200_000L, msiPurchase.installments.sumOf { it.amountCents })
        val cashPurchase = card.purchases.first { it.purchase.id == cashId }
        assertEquals("2026-05-10", cashPurchase.installments.single().dueDate)

        // Pago de $1,500: cubre la mensualidad de abril y deja $500 a la de mayo.
        val paymentId = repo.addCardPayment(cardId, 150_000, LocalDate.of(2026, 3, 25), "Pago")
        card = repo.getOverview(LocalDate.of(2026, 3, 26), recordSnapshot = false).cardById(cardId)!!
        assertEquals(1_200_000L, card.totalDebtCents)
        assertEquals("2026-05-10", card.nextDueDate)
        assertEquals(200_000L, card.nextDueCents)
        val msiAfterPayment = card.purchases.first { it.purchase.id == msiId }
        assertEquals(1, msiAfterPayment.paidInstallments)
        assertEquals(50_000L, msiAfterPayment.installments[1].paidCents)
        assertTrue(msiAfterPayment.hasAppliedPayments)

        assertThrows(IllegalStateException::class.java) {
            repo.updatePurchase(msiId, "Laptop", LocalDate.of(2026, 3, 10), 1_200_000, true, 12, 0, "")
        }
        assertThrows(IllegalStateException::class.java) { repo.deletePurchase(msiId) }
        assertThrows(IllegalArgumentException::class.java) {
            repo.addCardPayment(cardId, 2_000_000, LocalDate.of(2026, 3, 26), "")
        }

        // Eliminar el pago revierte la asignación.
        repo.deleteCardPayment(paymentId)
        card = repo.getOverview(today, recordSnapshot = false).cardById(cardId)!!
        assertEquals(1_350_000L, card.totalDebtCents)
        assertEquals(0, card.purchases.first { it.purchase.id == msiId }.paidInstallments)
        assertTrue(card.payments.isEmpty())

        // Cambiar el corte y el límite recalcula las fechas y conserva la asignación de pagos.
        repo.addCardPayment(cardId, 150_000, LocalDate.of(2026, 3, 25), "Pago 2")
        repo.updateCard(cardId, "Nu Crédito", "Nu", 20, 15, 5_000_000, 4500, 30_000)
        card = repo.getOverview(LocalDate.of(2026, 3, 26), recordSnapshot = false).cardById(cardId)!!
        val recalculated = card.purchases.first { it.purchase.id == msiId }
        assertEquals("2026-04-15", recalculated.installments.first().dueDate)
        assertEquals("2027-03-15", recalculated.installments.last().dueDate)
        assertEquals(1, recalculated.paidInstallments)
        assertEquals(1_200_000L, card.totalDebtCents)
    }

    @Test
    fun cardOpeningPaidInstallmentsCanBeEditedAndPaidLater() {
        val repo = newRepo()
        val cardId = repo.addCard("Nu Crédito", "Nu", 15, 10, 5_000_000, 4500, 30_000)
        // Compra a 14 meses con 5 mensualidades ya pagadas antes de registrar la app.
        val purchaseId = repo.addPurchase(
            cardId, "TV", LocalDate.of(2026, 2, 10), 1_400_000,
            isMsi = true, months = 14, openingPaidCount = 5, notes = "Compra previa"
        )
        val today = LocalDate.of(2026, 7, 17)
        var card = repo.getOverview(today, recordSnapshot = false).cardById(cardId)!!
        var purchase = card.purchases.first { it.purchase.id == purchaseId }
        assertEquals(14, purchase.installments.size)
        assertEquals(5, purchase.openingPaidCount)
        assertEquals(5, purchase.paidInstallments)
        assertEquals(900_000L, purchase.remainingCents)
        assertEquals(900_000L, card.totalDebtCents)
        assertEquals("2026-08-10", card.nextDueDate)
        assertEquals(100_000L, card.requiredNowCents)
        assertFalse(purchase.hasAppliedPayments)
        assertTrue(purchase.installments[0].isOpeningPaid)
        assertTrue(purchase.installments[4].isPaid)
        assertFalse(purchase.installments[5].isPaid)
        assertTrue(card.payments.isEmpty())

        // Con solo pagos iniciales, la compra todavía se puede editar.
        assertTrue(
            repo.updatePurchase(
                purchaseId, "TV nueva", LocalDate.of(2026, 2, 10), 1_400_000,
                isMsi = true, months = 14, openingPaidCount = 6, notes = "Compra previa"
            )
        )
        card = repo.getOverview(today, recordSnapshot = false).cardById(cardId)!!
        purchase = card.purchases.first { it.purchase.id == purchaseId }
        assertEquals(6, purchase.openingPaidCount)
        assertEquals(800_000L, card.totalDebtCents)
        assertEquals("2026-09-10", card.nextDueDate)

        // Un pago posterior se aplica a la mensualidad 7 (agosto) y parte de la 8 (septiembre).
        val paymentId = repo.addCardPayment(cardId, 150_000, LocalDate.of(2026, 7, 20), "Pago")
        card = repo.getOverview(today, recordSnapshot = false).cardById(cardId)!!
        purchase = card.purchases.first { it.purchase.id == purchaseId }
        assertEquals(650_000L, card.totalDebtCents)
        assertEquals(7, purchase.paidInstallments)
        assertEquals(50_000L, purchase.installments[7].paidCents)
        assertTrue(purchase.hasAppliedPayments)
        assertThrows(IllegalStateException::class.java) {
            repo.updatePurchase(purchaseId, "TV nueva", LocalDate.of(2026, 2, 10), 1_400_000, true, 14, 6, "")
        }
        assertThrows(IllegalStateException::class.java) { repo.deletePurchase(purchaseId) }

        // Al eliminar el pago, vuelve a quedar editable y se conservan los pagos iniciales.
        repo.deleteCardPayment(paymentId)
        card = repo.getOverview(today, recordSnapshot = false).cardById(cardId)!!
        purchase = card.purchases.first { it.purchase.id == purchaseId }
        assertEquals(800_000L, purchase.remainingCents)
        assertFalse(purchase.hasAppliedPayments)
        assertTrue(
            repo.updatePurchase(
                purchaseId, "TV", LocalDate.of(2026, 2, 10), 1_400_000,
                isMsi = true, months = 14, openingPaidCount = 5, notes = ""
            )
        )
        card = repo.getOverview(today, recordSnapshot = false).cardById(cardId)!!
        assertEquals(900_000L, card.totalDebtCents)
        assertEquals(5, card.purchases.first { it.purchase.id == purchaseId }.openingPaidCount)

        // Cambiar el corte y el límite conserva las mensualidades pagadas de inicio.
        repo.updateCard(cardId, "Nu Crédito", "Nu", 20, 15, 5_000_000, 4500, 30_000)
        card = repo.getOverview(today, recordSnapshot = false).cardById(cardId)!!
        purchase = card.purchases.first { it.purchase.id == purchaseId }
        assertEquals("2026-03-15", purchase.installments.first().dueDate)
        assertEquals("2026-08-15", purchase.installments[5].dueDate)
        assertEquals(5, purchase.openingPaidCount)
        assertEquals(900_000L, card.totalDebtCents)
        assertEquals("2026-08-15", card.nextDueDate)
    }

    @Test
    fun loansReceivablesPaymentsAndProjectionsWithSalary() {
        val repo = newRepo()
        val today = LocalDate.of(2026, 3, 17)
        repo.addAccount("Efectivo", "Efectivo", AccountType.CASH, 80_000, false, 0, today)
        repo.saveSettings(AppSettings(bufferCents = 10_000))
        repo.addIncome("Sueldo", 100_000, IncomeFrequency.MONTHLY, LocalDate.of(2026, 3, 25))

        val owedId = repo.addLoan(
            direction = LoanDirection.OWED,
            counterparty = "BBVA",
            description = "Préstamo personal",
            principalCents = 100_000,
            firstPaymentDate = LocalDate.of(2026, 3, 20),
            frequency = LoanFrequency.MONTHLY,
            amounts = listOf(50_000, 50_000),
            openingPaidCount = 0,
            notes = ""
        )
        val lentId = repo.addLoan(
            direction = LoanDirection.LENT,
            counterparty = "Carlos",
            description = "",
            principalCents = 20_000,
            firstPaymentDate = LocalDate.of(2026, 3, 20),
            frequency = LoanFrequency.BIWEEKLY,
            amounts = listOf(10_000, 10_000),
            openingPaidCount = 0,
            notes = ""
        )

        var overview = repo.getOverview(today, recordSnapshot = false)
        assertEquals(80_000L, overview.liquidCents)
        assertEquals(100_000L, overview.totalDebtCents)
        assertEquals(100_000L, overview.owedLoansCents)
        assertEquals(20_000L, overview.receivableCents)
        assertEquals(0L, overview.netWorthCents) // 80,000 + 20,000 - 100,000
        assertEquals(-20_000L, overview.liquidNetCents)
        assertEquals(20_000L, overview.safeToSpend.safeCents)
        assertEquals(50_000L, overview.safeToSpend.obligationsCents)
        assertTrue(overview.safeToSpend.usingIncome)
        assertEquals("2026-03-25", overview.safeToSpend.horizonEndDate)

        assertTrue(overview.runway.hasIncomes)
        assertTrue(overview.runway.withIncomes.coversHorizon)
        assertFalse(overview.runway.withoutIncomes.coversHorizon)
        assertEquals("2026-04-20", overview.runway.withoutIncomes.endDate)
        assertEquals(-20_000L, overview.runway.withoutIncomes.remainingCents)

        // Flujo proyectado: primero el pago del 20, luego el sueldo del 25.
        assertEquals(5, overview.cashFlowPreview.size)
        val firstEvent = overview.cashFlowPreview[0]
        assertEquals("2026-03-20", firstEvent.date)
        assertEquals(CashFlowKind.PAYMENT, firstEvent.kind)
        assertEquals(-50_000L, firstEvent.signedAmountCents)
        assertEquals(30_000L, firstEvent.balanceAfterCents)
        val secondEvent = overview.cashFlowPreview[1]
        assertEquals("2026-03-25", secondEvent.date)
        assertEquals(CashFlowKind.INCOME, secondEvent.kind)
        assertEquals(100_000L, secondEvent.signedAmountCents)
        assertEquals(130_000L, secondEvent.balanceAfterCents)
        val thirdEvent = overview.cashFlowPreview[2]
        assertEquals("2026-04-20", thirdEvent.date)
        assertEquals(80_000L, thirdEvent.balanceAfterCents)

        // Al pasar el 25, el siguiente ingreso es el 25 de abril y el horizonte avanza.
        overview = repo.getOverview(LocalDate.of(2026, 3, 26), recordSnapshot = false)
        assertTrue(overview.safeToSpend.usingIncome)
        assertEquals("2026-04-25", overview.safeToSpend.horizonEndDate)
        assertEquals(100_000L, overview.safeToSpend.obligationsCents)
        assertEquals(0L, overview.safeToSpend.safeCents)
        assertEquals(30_000L, overview.safeToSpend.overrunCents)

        // Pagos del préstamo.
        val paymentId = repo.addLoanPayment(owedId, 60_000, LocalDate.of(2026, 3, 20), "Abono")
        overview = repo.getOverview(today, recordSnapshot = false)
        val owed = overview.loanById(owedId)!!
        assertEquals(60_000L, owed.paidCents)
        assertEquals(40_000L, owed.remainingCents)
        assertEquals(1, owed.installments.count { it.isPaid })
        assertEquals(10_000L, owed.installments[1].paidCents)
        assertThrows(IllegalStateException::class.java) {
            repo.updateLoan(owedId, "BBVA", "", 100_000, LocalDate.of(2026, 3, 20), LoanFrequency.MONTHLY, listOf(50_000, 50_000), 0, "")
        }
        assertThrows(IllegalArgumentException::class.java) {
            repo.addLoanPayment(owedId, 50_000, LocalDate.of(2026, 3, 21), "")
        }

        repo.deleteLoanPayment(paymentId)
        overview = repo.getOverview(today, recordSnapshot = false)
        assertEquals(100_000L, overview.loanById(owedId)!!.remainingCents)
        assertTrue(repo.updateLoan(owedId, "BBVA México", "", 100_000, LocalDate.of(2026, 3, 20), LoanFrequency.MONTHLY, listOf(50_000, 50_000), 0, ""))
        assertEquals("BBVA México", repo.getOverview(today, recordSnapshot = false).loanById(owedId)!!.loan.counterparty)

        assertTrue(overview.paymentItems.any { it.sourceId == lentId && it.isReceivable })
        assertTrue(overview.paymentItems.none { it.sourceId == lentId && !it.isReceivable })
    }

    @Test
    fun loanOpeningPaidInstallmentsCanBeEditedAndPaidLater() {
        val repo = newRepo()
        val today = LocalDate.of(2026, 7, 17)
        val loanId = repo.addLoan(
            direction = LoanDirection.OWED,
            counterparty = "BBVA",
            description = "Préstamo a 14 meses",
            principalCents = 1_400_000,
            firstPaymentDate = LocalDate.of(2026, 2, 10),
            frequency = LoanFrequency.MONTHLY,
            amounts = List(14) { 100_000L },
            openingPaidCount = 5,
            notes = ""
        )
        var loan = repo.getOverview(today, recordSnapshot = false).loanById(loanId)!!
        assertEquals(5, loan.openingPaidCount)
        assertEquals(500_000L, loan.paidCents)
        assertEquals(900_000L, loan.remainingCents)
        assertEquals("2026-08-10", loan.nextDueDate)
        // La mensualidad de julio ya venció (no estaba entre las 5 pagadas) y se suma al próximo pago.
        assertEquals(100_000L, loan.overdueCents)
        assertEquals(200_000L, loan.requiredNowCents)
        assertFalse(loan.hasAppliedPayments)
        assertTrue(loan.installments[0].isOpeningPaid)
        assertTrue(loan.installments[4].isPaid)
        assertFalse(loan.installments[5].isPaid)

        // Editable mientras solo tenga pagos iniciales.
        assertTrue(
            repo.updateLoan(
                loanId, "BBVA", "Préstamo a 14 meses", 1_400_000, LocalDate.of(2026, 2, 10),
                LoanFrequency.MONTHLY, List(14) { 100_000L }, openingPaidCount = 6, notes = ""
            )
        )
        loan = repo.getOverview(today, recordSnapshot = false).loanById(loanId)!!
        assertEquals(6, loan.openingPaidCount)
        assertEquals(800_000L, loan.remainingCents)
        assertEquals(0L, loan.overdueCents)
        assertEquals("2026-08-10", loan.nextDueDate)

        val paymentId = repo.addLoanPayment(loanId, 150_000, LocalDate.of(2026, 7, 20), "Abono")
        loan = repo.getOverview(today, recordSnapshot = false).loanById(loanId)!!
        assertEquals(650_000L, loan.remainingCents)
        assertEquals(750_000L, loan.paidCents)
        assertEquals(50_000L, loan.installments[7].paidCents)
        assertTrue(loan.hasAppliedPayments)
        assertThrows(IllegalStateException::class.java) {
            repo.updateLoan(loanId, "BBVA", "", 1_400_000, LocalDate.of(2026, 2, 10), LoanFrequency.MONTHLY, List(14) { 100_000L }, 6, "")
        }

        repo.deleteLoanPayment(paymentId)
        loan = repo.getOverview(today, recordSnapshot = false).loanById(loanId)!!
        assertEquals(800_000L, loan.remainingCents)
        assertEquals(600_000L, loan.paidCents)
        assertFalse(loan.hasAppliedPayments)
        assertTrue(
            repo.updateLoan(
                loanId, "BBVA", "", 1_400_000, LocalDate.of(2026, 2, 10),
                LoanFrequency.MONTHLY, List(14) { 100_000L }, openingPaidCount = 5, notes = ""
            )
        )
        assertEquals(900_000L, repo.getOverview(today, recordSnapshot = false).loanById(loanId)!!.remainingCents)
    }

    @Test
    fun recurringExpensesAreProjectedMonthlyWithoutCountingAsDebt() {
        val repo = newRepo()
        val today = LocalDate.of(2026, 3, 17)
        repo.addAccount("Efectivo", "Efectivo", AccountType.CASH, 1_000_000, false, 0, today)
        val rentaId = repo.addRecurringExpense("Renta", 500_000, 5, "Casa")
        val spotifyId = repo.addRecurringExpense("Spotify", 11_900, 20, "")

        var overview = repo.getOverview(today, recordSnapshot = false)
        assertEquals(0L, overview.totalDebtCents)
        assertEquals(1_000_000L, overview.netWorthCents)
        assertEquals(511_900L, overview.recurringMonthlyCents)
        assertEquals(2, overview.recurringExpenses.size)
        assertEquals("2026-04-05", overview.recurringById(rentaId)!!.nextDate)
        assertEquals("2026-03-20", overview.recurringById(spotifyId)!!.nextDate)

        val recurringItems = overview.paymentItems.filter { it.source == PaymentSource.RECURRING }
        assertEquals(48, recurringItems.size) // 24 meses por cada recurrente
        assertEquals("2026-03-20", recurringItems.first().dueDate)
        assertEquals("Spotify", recurringItems.first().sourceName)
        assertEquals(11_900L, recurringItems.first().amountCents)
        assertTrue(recurringItems.any { it.sourceId == rentaId && it.dueDate == "2026-04-05" && it.amountCents == 500_000L })

        // Horizonte sin ingresos de 30 días (hasta 16 abr): entra Spotify (20 mar y 20 abr? no) y Renta (5 abr).
        assertEquals(30, overview.settings.horizonDays)
        assertFalse(overview.safeToSpend.usingIncome)
        assertEquals("2026-04-16", overview.safeToSpend.horizonEndDate)
        assertEquals(511_900L, overview.safeToSpend.obligationsCents)
        assertEquals(488_100L, overview.safeToSpend.safeCents)

        // Sin ingresos, el dinero deja de alcanzar el 5 de mayo.
        assertFalse(overview.runway.withoutIncomes.coversHorizon)
        assertEquals("2026-05-05", overview.runway.withoutIncomes.endDate)
        assertEquals(-23_800L, overview.runway.withoutIncomes.remainingCents)

        assertTrue(repo.updateRecurringExpense(rentaId, "Renta", 520_000, 10, "Casa"))
        overview = repo.getOverview(today, recordSnapshot = false)
        assertEquals("2026-04-10", overview.recurringById(rentaId)!!.nextDate)
        assertEquals(531_900L, overview.recurringMonthlyCents)

        repo.deleteRecurringExpense(spotifyId)
        overview = repo.getOverview(today, recordSnapshot = false)
        assertEquals(1, overview.recurringExpenses.size)
        assertEquals(520_000L, overview.recurringMonthlyCents)
    }

    @Test
    fun backupRoundTripRestoresDataAndSettings() {
        val repo = newRepo()
        val today = LocalDate.of(2026, 7, 17)
        repo.addAccount("Nu", "Nu", AccountType.DEBIT, 1_000_000, true, 1450, today.minusDays(10))
        repo.addAccount("Efectivo", "Efectivo", AccountType.CASH, 50_000, false, 0, today)
        val cardId = repo.addCard("Nu Crédito", "Nu", 15, 10, 5_000_000, 4500, 30_000)
        repo.addPurchase(cardId, "Laptop", LocalDate.of(2026, 2, 10), 1_200_000, isMsi = true, months = 12, openingPaidCount = 5, notes = "MSI")
        repo.addPurchase(cardId, "Súper", LocalDate.of(2026, 7, 10), 150_000, isMsi = false, months = 1, openingPaidCount = 0, notes = "")
        repo.addCardPayment(cardId, 150_000, LocalDate.of(2026, 3, 25), "Pago")
        val owedId = repo.addLoan(LoanDirection.OWED, "BBVA", "Personal", 300_000, LocalDate.of(2026, 6, 10), LoanFrequency.MONTHLY, listOf(100_000, 100_000, 100_000), openingPaidCount = 1, notes = "")
        repo.addLoanPayment(owedId, 20_000, LocalDate.of(2026, 7, 10), "Abono")
        repo.addLoan(LoanDirection.LENT, "Carlos", "", 20_000, LocalDate.of(2026, 7, 20), LoanFrequency.BIWEEKLY, listOf(10_000, 10_000), openingPaidCount = 0, notes = "")
        repo.addIncome("Sueldo", 1_500_000, IncomeFrequency.MONTHLY, LocalDate.of(2026, 7, 25))
        repo.addIncome("Freelance", 300_000, IncomeFrequency.BIWEEKLY, LocalDate.of(2026, 7, 24))
        repo.addRecurringExpense("Renta", 500_000, 5, "Casa")
        repo.addRecurringExpense("Netflix", 21_900, 20, "")
        repo.saveSettings(
            AppSettings(
                notificationsEnabled = true,
                cutDaysBefore = setOf(2, 1),
                dueDaysBefore = setOf(3),
                notifyOnDueDay = false,
                notifyOverdue = false,
                reminderHour = 8,
                bufferCents = 10_000,
                horizonDays = 45,
                themeMode = ThemeMode.DARK,
                palette = ThemePalette.OCEAN
            )
        )
        val before = repo.getOverview(today, recordSnapshot = false)
        val json = repo.exportJson()
        assertTrue(json.contains("\"version\": 2"))
        assertTrue(json.contains("\"openingPaidCents\""))

        val restored = newRepo()
        restored.importJson(json)
        val after = restored.getOverview(today, recordSnapshot = false)

        assertEquals(before.liquidCents, after.liquidCents)
        assertEquals(before.pendingYieldCents, after.pendingYieldCents)
        assertEquals(before.totalDebtCents, after.totalDebtCents)
        assertEquals(before.receivableCents, after.receivableCents)
        assertEquals(before.netWorthCents, after.netWorthCents)
        assertEquals(before.recurringMonthlyCents, after.recurringMonthlyCents)
        assertEquals(before.totalIncomeMonthlyCents, after.totalIncomeMonthlyCents)
        assertEquals(before.safeToSpend, after.safeToSpend)
        assertEquals(before.runway, after.runway)
        assertEquals(before.cashFlowPreview, after.cashFlowPreview)
        assertEquals(before.paymentItems.map { it.key to it.amountCents }, after.paymentItems.map { it.key to it.amountCents })
        assertEquals(before.settings, after.settings)
        assertEquals(ThemePalette.OCEAN, after.settings.palette)
        assertEquals(before.cards.first().installments.sumOf { it.openingPaidCents }, after.cards.first().installments.sumOf { it.openingPaidCents })
        assertEquals(before.cards.first().installments.sumOf { it.paidCents }, after.cards.first().installments.sumOf { it.paidCents })
        assertEquals(before.cards.first().payments.size, after.cards.first().payments.size)
        assertEquals(before.accounts.size, after.accounts.size)
        assertEquals(before.incomes.size, after.incomes.size)
        assertEquals(before.incomeOccurrences, after.incomeOccurrences)
        assertEquals(before.recurringExpenses, after.recurringExpenses)
        assertEquals(before.loans.first { it.loan.direction == LoanDirection.OWED }.openingPaidCount, after.loans.first { it.loan.direction == LoanDirection.OWED }.openingPaidCount)
        assertEquals(before.loans.first { it.loan.direction == LoanDirection.OWED }.paidCents, after.loans.first { it.loan.direction == LoanDirection.OWED }.paidCents)

        // Un archivo inválido no debe alterar los datos existentes.
        assertThrows(IllegalArgumentException::class.java) { restored.importJson("{\"app\":\"otra\"}") }
        assertEquals(after.liquidCents, restored.getOverview(today, recordSnapshot = false).liquidCents)
        assertThrows(IllegalArgumentException::class.java) { restored.importJson("no es json") }
    }

    @Test
    fun versionOneBackupIsAcceptedAndLegacyIncomeIsMigrated() {
        val repo = newRepo()
        val v1 = """
            {
              "app": "finanzas",
              "version": 1,
              "settings": {
                "nextIncomeDate": "2026-04-01",
                "nextIncomeCents": 500000,
                "nextIncomeRecurrence": "BIWEEKLY",
                "themeMode": "DARK"
              },
              "accounts": [],
              "cards": [],
              "purchases": [],
              "installments": [],
              "cardPayments": [],
              "loans": [],
              "loanInstallments": [],
              "loanPayments": []
            }
        """.trimIndent()
        repo.importJson(v1)
        val settings = repo.getSettings()
        assertEquals(ThemeMode.DARK, settings.themeMode)
        assertEquals(ThemePalette.FOREST, settings.palette)
        val overview = repo.getOverview(LocalDate.of(2026, 3, 17), recordSnapshot = false)
        assertEquals(1, overview.incomes.size)
        val income = overview.incomes.first().income
        assertEquals("Sueldo", income.name)
        assertEquals(IncomeFrequency.BIWEEKLY, income.frequency)
        assertEquals(1_000_000L, income.monthlyAmountCents)
        assertEquals("2026-04-01", overview.incomeOccurrences.first().dueDate)
        assertTrue(overview.safeToSpend.usingIncome)
    }

    @Test
    fun incomeRollsForwardAndSnapshotsAreRecorded() {
        val repo = newRepo()
        val today = LocalDate.of(2026, 3, 5)
        repo.addAccount("Nu", "Nu", AccountType.DEBIT, 500_000, false, 0, today)
        repo.addIncome("Sueldo", 1_000_000, IncomeFrequency.MONTHLY, LocalDate.of(2026, 1, 31))
        repo.saveSettings(AppSettings(horizonDays = 30))

        val overview = repo.getOverview(today, recordSnapshot = true)
        assertEquals("2026-03-31", overview.nextIncomeDate)
        assertEquals("2026-03-31", overview.safeToSpend.horizonEndDate)
        assertTrue(overview.safeToSpend.usingIncome)
        assertNotNull(overview.snapshots.firstOrNull { it.date == today.toString() })
        assertEquals(500_000L, overview.snapshots.first { it.date == today.toString() }.netCents)

        // Si el ingreso es quincenal, el total mensual se divide en 2 pagos.
        val weeklyRepo = newRepo()
        weeklyRepo.addIncome("Sueldo", 1_200_000, IncomeFrequency.WEEKLY, LocalDate.of(2026, 3, 2))
        val weeklyOverview = weeklyRepo.getOverview(LocalDate.of(2026, 3, 3), recordSnapshot = false)
        assertEquals(4, weeklyOverview.incomeOccurrences.count { it.dueDate.startsWith("2026-03") })
        assertTrue(weeklyOverview.incomeOccurrences.all { it.amountCents == 300_000L })
    }
}
