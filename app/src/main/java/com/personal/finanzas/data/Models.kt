package com.personal.finanzas.data

import com.personal.finanzas.core.FinanceMath
import java.time.LocalDate

enum class AccountType(val label: String) {
    DEBIT("Débito"),
    WALLET("Billetera"),
    CASH("Efectivo"),
    INVESTMENT("Inversión")
}

data class Account(
    val id: Long,
    val name: String,
    val institution: String,
    val type: AccountType,
    val balanceCents: Long,
    val hasYield: Boolean,
    val annualRateBps: Long,
    val lastAccrualDate: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class AccountView(
    val account: Account,
    val pendingYieldCents: Long,
    val totalCents: Long,
    val todayYieldCents: Long
)

data class Card(
    val id: Long,
    val name: String,
    val issuer: String,
    val cutDay: Int,
    val dueDay: Int,
    val creditLimitCents: Long?,
    val annualRateBps: Long?,
    val lateFeeCents: Long?,
    val createdAt: Long,
    val updatedAt: Long
)

data class Purchase(
    val id: Long,
    val cardId: Long,
    val description: String,
    val purchaseDate: String,
    val totalCents: Long,
    val isMsi: Boolean,
    val months: Int,
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class Installment(
    val id: Long,
    val purchaseId: Long,
    val cardId: Long,
    val number: Int,
    val dueDate: String,
    val amountCents: Long,
    val paidCents: Long,
    /** Parte marcada como ya pagada al registrar la compra (sin recibo en el historial). */
    val openingPaidCents: Long = 0L
) {
    val remainingCents: Long get() = (amountCents - paidCents).coerceAtLeast(0L)
    val isPaid: Boolean get() = remainingCents <= 0L
    val appliedPaymentCents: Long get() = (paidCents - openingPaidCents).coerceAtLeast(0L)
    val hasAppliedPayment: Boolean get() = appliedPaymentCents > 0L
    val isOpeningPaid: Boolean get() = openingPaidCents > 0L && appliedPaymentCents <= 0L
}

data class PurchaseView(
    val purchase: Purchase,
    val installments: List<Installment>
) {
    val remainingCents: Long get() = installments.sumOf { it.remainingCents }
    val paidCents: Long get() = installments.sumOf { it.paidCents }
    val paidInstallments: Int get() = installments.count { it.isPaid }
    val openingPaidCount: Int get() = installments.count { it.openingPaidCents > 0L }
    /** Pagos aplicados desde el historial de pagos de la tarjeta. */
    val hasAppliedPayments: Boolean get() = installments.any { it.hasAppliedPayment }
    val nextInstallment: Installment? get() = installments.firstOrNull { !it.isPaid }
    val lastDueDate: String? get() = installments.maxOfOrNull { it.dueDate }
}

data class CardPayment(
    val id: Long,
    val cardId: Long,
    val amountCents: Long,
    val paymentDate: String,
    val note: String,
    val createdAt: Long
)

data class SurchargeEstimate(
    val baseCents: Long,
    val interestCents: Long,
    val lateFeeCents: Long,
    val ivaCents: Long,
    val totalCents: Long
) {
    val totalWithSurchargeCents: Long get() = baseCents + totalCents
}

data class CardView(
    val card: Card,
    val purchases: List<PurchaseView>,
    val payments: List<CardPayment>,
    val installments: List<Installment>,
    val totalDebtCents: Long,
    val overdueCents: Long,
    val nextDueDate: String?,
    val nextDueCents: Long,
    val requiredNowCents: Long,
    val nextCutDate: String,
    val nextDueCalendarDate: String,
    val msiMonthlyCents: Long,
    val msiEndDate: String?,
    val surcharge: SurchargeEstimate?
) {
    val hasDebt: Boolean get() = totalDebtCents > 0L
    val activePurchases: Int get() = purchases.count { it.remainingCents > 0L }
}

enum class LoanDirection(val label: String) {
    OWED("Debo"),
    LENT("Me deben")
}

enum class LoanFrequency(val label: String) {
    ONCE("Pago único"),
    WEEKLY("Semanal"),
    BIWEEKLY("Quincenal"),
    MONTHLY("Mensual")
}

data class Loan(
    val id: Long,
    val direction: LoanDirection,
    val counterparty: String,
    val description: String,
    val principalCents: Long,
    val firstPaymentDate: String,
    val installmentsCount: Int,
    val frequency: LoanFrequency,
    val installmentCents: Long,
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class LoanInstallment(
    val id: Long,
    val loanId: Long,
    val number: Int,
    val dueDate: String,
    val amountCents: Long,
    val paidCents: Long,
    val openingPaidCents: Long = 0L
) {
    val remainingCents: Long get() = (amountCents - paidCents).coerceAtLeast(0L)
    val isPaid: Boolean get() = remainingCents <= 0L
    val appliedPaymentCents: Long get() = (paidCents - openingPaidCents).coerceAtLeast(0L)
    val hasAppliedPayment: Boolean get() = appliedPaymentCents > 0L
    val isOpeningPaid: Boolean get() = openingPaidCents > 0L && appliedPaymentCents <= 0L
}

data class LoanPayment(
    val id: Long,
    val loanId: Long,
    val amountCents: Long,
    val paymentDate: String,
    val note: String,
    val createdAt: Long
)

data class LoanView(
    val loan: Loan,
    val installments: List<LoanInstallment>,
    val payments: List<LoanPayment>,
    val totalCents: Long,
    val paidCents: Long,
    val remainingCents: Long,
    val openingPaidCount: Int,
    val overdueCents: Long,
    val nextDueDate: String?,
    val nextDueCents: Long,
    val requiredNowCents: Long,
    val endDate: String?
) {
    val isReceivable: Boolean get() = loan.direction == LoanDirection.LENT
    /** Pagos registrados desde el historial (distintos de los pagos iniciales). */
    val hasAppliedPayments: Boolean get() = installments.any { it.hasAppliedPayment }
    val isSettled: Boolean get() = remainingCents <= 0L
}

// ---------------------------------------------------------------------------
// Ingresos recurrentes (sueldo, etc.)
// ---------------------------------------------------------------------------

enum class IncomeFrequency(val label: String, val paymentsPerMonth: Int) {
    MONTHLY("Mensual", 1),
    BIWEEKLY("Quincenal", 2),
    WEEKLY("Semanal", 4)
}

data class Income(
    val id: Long,
    val name: String,
    /** Total mensual capturado por el usuario. */
    val monthlyAmountCents: Long,
    val frequency: IncomeFrequency,
    val nextPaymentDate: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class IncomeView(
    val income: Income,
    val perPaymentCents: Long,
    val perPaymentVaries: Boolean,
    val nextOccurrenceDate: String,
    val nextPaymentCents: Long
)

data class IncomeOccurrence(
    val incomeId: Long,
    val name: String,
    val dueDate: String,
    val amountCents: Long,
    val frequency: IncomeFrequency
) {
    val due: LocalDate get() = LocalDate.parse(dueDate)
}

// ---------------------------------------------------------------------------
// Deudas / gastos recurrentes
// ---------------------------------------------------------------------------

data class RecurringExpense(
    val id: Long,
    val name: String,
    val amountCents: Long,
    val paymentDay: Int,
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class RecurringExpenseView(
    val expense: RecurringExpense,
    val nextDate: String
)

// ---------------------------------------------------------------------------
// Agenda y proyecciones
// ---------------------------------------------------------------------------

enum class PaymentSource { CARD, LOAN, RECURRING }

data class PaymentItem(
    val key: String,
    val source: PaymentSource,
    val sourceId: Long,
    val sourceName: String,
    val direction: LoanDirection,
    val dueDate: String,
    val amountCents: Long,
    val conceptCount: Int,
    val isMsi: Boolean = false
) {
    val isReceivable: Boolean get() = direction == LoanDirection.LENT
    val isRecurring: Boolean get() = source == PaymentSource.RECURRING
    val due: LocalDate get() = LocalDate.parse(dueDate)
}

enum class CashFlowKind { INCOME, PAYMENT }

data class CashFlowEvent(
    val date: String,
    val title: String,
    val subtitle: String,
    val kind: CashFlowKind,
    val amountCents: Long,
    val balanceAfterCents: Long
) {
    val due: LocalDate get() = LocalDate.parse(date)
    val signedAmountCents: Long get() = if (kind == CashFlowKind.INCOME) amountCents else -amountCents
}

data class Snapshot(
    val date: String,
    val liquidCents: Long,
    val debtCents: Long,
    val receivableCents: Long,
    val netCents: Long
)

enum class Recurrence(val label: String) {
    NONE("No se repite"),
    MONTHLY("Cada mes"),
    BIWEEKLY("Cada quincena")
}

enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Oscuro")
}

enum class ThemePalette(val label: String) {
    FOREST("Bosque"),
    OCEAN("Océano"),
    PLUM("Ciruela"),
    TERRACOTTA("Terracota"),
    ROSE("Rosa"),
    SLATE("Grafito")
}

data class AppSettings(
    val notificationsEnabled: Boolean = true,
    val cutDaysBefore: Set<Int> = setOf(3, 1),
    val notifyOnCutDay: Boolean = true,
    val dueDaysBefore: Set<Int> = setOf(5, 3, 1),
    val notifyOnDueDay: Boolean = true,
    val notifyOverdue: Boolean = true,
    val reminderHour: Int = 9,
    val bufferCents: Long = 0L,
    val horizonDays: Int = 30,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val palette: ThemePalette = ThemePalette.FOREST
)

data class SafeToSpend(
    val horizonEndDate: String,
    val usingIncome: Boolean,
    val obligationsCents: Long,
    val bufferCents: Long,
    val liquidCents: Long,
    val safeCents: Long,
    val overrunCents: Long
)

/** Resultado de simular pagos (y opcionalmente ingresos) durante los próximos 12 meses. */
data class RunwayResult(
    val endDate: String?,
    val coversHorizon: Boolean,
    val horizonEndDate: String,
    val remainingCents: Long
)

data class RunwayProjection(
    val withIncomes: RunwayResult,
    val withoutIncomes: RunwayResult,
    val hasIncomes: Boolean
)

data class FinanceOverview(
    val today: LocalDate,
    val accounts: List<AccountView>,
    val cards: List<CardView>,
    val loans: List<LoanView>,
    val incomes: List<IncomeView>,
    val recurringExpenses: List<RecurringExpenseView>,
    val incomeOccurrences: List<IncomeOccurrence>,
    val paymentItems: List<PaymentItem>,
    val cashFlowPreview: List<CashFlowEvent>,
    val settings: AppSettings,
    val snapshots: List<Snapshot>,
    val liquidCents: Long,
    val pendingYieldCents: Long,
    val todayYieldCents: Long,
    val cardDebtCents: Long,
    val owedLoansCents: Long,
    val totalDebtCents: Long,
    val recurringMonthlyCents: Long,
    val totalIncomeMonthlyCents: Long,
    val receivableCents: Long,
    val netWorthCents: Long,
    val liquidNetCents: Long,
    val safeToSpend: SafeToSpend,
    val runway: RunwayProjection,
    val nextIncomeDate: String?
) {
    val owedLoans: List<LoanView> get() = loans.filter { it.loan.direction == LoanDirection.OWED }
    val lentLoans: List<LoanView> get() = loans.filter { it.loan.direction == LoanDirection.LENT }

    fun cardById(id: Long): CardView? = cards.firstOrNull { it.card.id == id }
    fun loanById(id: Long): LoanView? = loans.firstOrNull { it.loan.id == id }
    fun accountById(id: Long): AccountView? = accounts.firstOrNull { it.account.id == id }
    fun incomeById(id: Long): IncomeView? = incomes.firstOrNull { it.income.id == id }
    fun recurringById(id: Long): RecurringExpenseView? = recurringExpenses.firstOrNull { it.expense.id == id }

    val overduePayableCents: Long
        get() = paymentItems.filter { !it.isReceivable && it.due.isBefore(today) }.sumOf { it.amountCents }

    val upcomingPayable: List<PaymentItem>
        get() = paymentItems.filter { !it.isReceivable && !it.due.isBefore(today) }

    val overduePayable: List<PaymentItem>
        get() = paymentItems.filter { !it.isReceivable && it.due.isBefore(today) }

    val nextIncome: IncomeOccurrence?
        get() = incomeOccurrences.firstOrNull()
}

fun pendingYieldFor(account: Account, today: LocalDate): Long {
    if (!account.hasYield) return 0L
    return FinanceMath.pendingYieldCents(
        balanceCents = account.balanceCents,
        annualRateBps = account.annualRateBps,
        lastAccrualDate = LocalDate.parse(account.lastAccrualDate),
        today = today
    )
}
