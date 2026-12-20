package com.personal.finanzas.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personal.finanzas.Graph
import com.personal.finanzas.data.AccountType
import com.personal.finanzas.data.AppSettings
import com.personal.finanzas.data.IncomeFrequency
import com.personal.finanzas.data.FinanceOverview
import com.personal.finanzas.data.LoanDirection
import com.personal.finanzas.data.LoanFrequency
import com.personal.finanzas.data.PaymentSource
import com.personal.finanzas.notify.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

enum class AppTab(val key: String, val label: String) {
    HOME("inicio", "Inicio"),
    ACCOUNTS("cuentas", "Cuentas"),
    DEBTS("deudas", "Deudas"),
    PAYMENTS("pagos", "Agenda"),
    SETTINGS("ajustes", "Ajustes")
}

enum class DebtsTab(val label: String) {
    CARDS("Tarjetas"),
    OWED("Préstamos"),
    LENT("Por cobrar"),
    RECURRING("Recurrentes")
}

enum class PaymentsView(val label: String) {
    MOVEMENTS("Movimientos"),
    INCOMES("Ingresos"),
    CALENDAR("Calendario")
}

enum class PaymentsFilter(val label: String) {
    ALL("Todos"),
    PAYABLE("Por pagar"),
    RECEIVABLE("Por cobrar"),
    INCOME("Ingresos"),
    OVERDUE("Vencidos")
}

sealed interface AppScreen {
    data class AccountForm(val accountId: Long? = null) : AppScreen
    data class CardForm(val cardId: Long? = null) : AppScreen
    data class CardDetail(val cardId: Long) : AppScreen
    data class PurchaseForm(val cardId: Long, val purchaseId: Long? = null) : AppScreen
    data class PaymentForm(val source: PaymentSource, val sourceId: Long) : AppScreen
    data class LoanForm(val direction: LoanDirection, val loanId: Long? = null) : AppScreen
    data class LoanDetail(val loanId: Long) : AppScreen
    data class IncomeForm(val incomeId: Long? = null) : AppScreen
    data class RecurringForm(val recurringId: Long? = null) : AppScreen
}

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val repository get() = Graph.repository
    private val mutex = Mutex()

    private val _overview = MutableStateFlow<FinanceOverview?>(null)
    val overview: StateFlow<FinanceOverview?> = _overview.asStateFlow()

    private val _loading = MutableStateFlow(true)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val backStack = mutableStateListOf<AppScreen>()
    var selectedTab by mutableStateOf(AppTab.HOME)
    var debtsTab by mutableStateOf(DebtsTab.CARDS)
    var paymentsView by mutableStateOf(PaymentsView.MOVEMENTS)
    var paymentsFilter by mutableStateOf(PaymentsFilter.ALL)

    init {
        viewModelScope.launch {
            mutex.withLock {
                reloadLocked(reschedule = true)
                _loading.value = false
            }
        }
    }

    private suspend fun reloadLocked(reschedule: Boolean): Boolean {
        val result = withContext(Dispatchers.IO) {
            runCatching { repository.getOverview(recordSnapshot = true) }
        }
        result.onSuccess { _overview.value = it }
            .onFailure { emit(it.message ?: "No se pudieron cargar tus datos.") }
        if (reschedule) {
            withContext(Dispatchers.IO) {
                runCatching { ReminderScheduler.rescheduleAll(getApplication()) }
            }
        }
        return result.isSuccess
    }

    fun onAppResume() {
        viewModelScope.launch {
            mutex.withLock { reloadLocked(reschedule = true) }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            mutex.withLock { reloadLocked(reschedule = false) }
        }
    }

    private fun launchMutation(block: () -> Unit) {
        viewModelScope.launch {
            mutex.withLock {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        block()
                        repository.getOverview(recordSnapshot = true)
                    }
                }
                result.onSuccess { _overview.value = it }
                    .onFailure { emit(it.message ?: "No se pudo guardar el cambio.") }
                withContext(Dispatchers.IO) {
                    runCatching { ReminderScheduler.rescheduleAll(getApplication()) }
                }
            }
        }
    }

    private fun emit(message: String) {
        _events.tryEmit(message)
    }

    // ---------------------------------------------------------------------
    // Navegación
    // ---------------------------------------------------------------------

    fun navigate(screen: AppScreen) {
        backStack.add(screen)
    }

    fun back() {
        if (backStack.isNotEmpty()) backStack.removeAt(backStack.lastIndex)
    }

    fun selectTab(tab: AppTab) {
        selectedTab = tab
        backStack.clear()
    }

    fun openDebtsTab(tab: DebtsTab) {
        debtsTab = tab
        selectedTab = AppTab.DEBTS
        backStack.clear()
    }

    fun openIncomes() {
        paymentsView = PaymentsView.INCOMES
        selectedTab = AppTab.PAYMENTS
        backStack.clear()
    }

    fun handleTabKey(key: String) {
        when (key.lowercase()) {
            "inicio", "home" -> selectTab(AppTab.HOME)
            "cuentas", "accounts" -> selectTab(AppTab.ACCOUNTS)
            "deudas", "debts" -> selectTab(AppTab.DEBTS)
            "pagos", "payments" -> {
                paymentsView = PaymentsView.MOVEMENTS
                selectTab(AppTab.PAYMENTS)
            }
            "ajustes", "settings" -> selectTab(AppTab.SETTINGS)
        }
    }

    // ---------------------------------------------------------------------
    // Cuentas
    // ---------------------------------------------------------------------

    fun saveAccount(
        id: Long?,
        name: String,
        institution: String,
        type: AccountType,
        newBalanceCents: Long,
        hasYield: Boolean,
        annualRateBps: Long
    ) = launchMutation {
        if (id == null) {
            repository.addAccount(name, institution, type, newBalanceCents, hasYield, annualRateBps)
        } else {
            repository.updateAccount(id, name, institution, type, newBalanceCents, hasYield, annualRateBps)
        }
    }

    fun deleteAccount(id: Long) = launchMutation { repository.deleteAccount(id) }

    // ---------------------------------------------------------------------
    // Tarjetas, compras y pagos
    // ---------------------------------------------------------------------

    fun saveCard(
        id: Long?,
        name: String,
        issuer: String,
        cutDay: Int,
        dueDay: Int,
        creditLimitCents: Long?,
        annualRateBps: Long?,
        lateFeeCents: Long?
    ) = launchMutation {
        if (id == null) {
            repository.addCard(name, issuer, cutDay, dueDay, creditLimitCents, annualRateBps, lateFeeCents)
        } else {
            repository.updateCard(id, name, issuer, cutDay, dueDay, creditLimitCents, annualRateBps, lateFeeCents)
        }
    }

    fun deleteCard(id: Long) = launchMutation { repository.deleteCard(id) }

    fun savePurchase(
        cardId: Long,
        purchaseId: Long?,
        description: String,
        purchaseDate: LocalDate,
        totalCents: Long,
        isMsi: Boolean,
        months: Int,
        openingPaidCount: Int,
        notes: String
    ) = launchMutation {
        if (purchaseId == null) {
            repository.addPurchase(cardId, description, purchaseDate, totalCents, isMsi, months, openingPaidCount, notes)
        } else {
            repository.updatePurchase(purchaseId, description, purchaseDate, totalCents, isMsi, months, openingPaidCount, notes)
        }
    }

    fun deletePurchase(purchaseId: Long) = launchMutation { repository.deletePurchase(purchaseId) }

    fun addCardPayment(cardId: Long, amountCents: Long, paymentDate: LocalDate, note: String) = launchMutation {
        repository.addCardPayment(cardId, amountCents, paymentDate, note)
    }

    fun deleteCardPayment(paymentId: Long) = launchMutation { repository.deleteCardPayment(paymentId) }

    // ---------------------------------------------------------------------
    // Préstamos
    // ---------------------------------------------------------------------

    fun saveLoan(
        direction: LoanDirection,
        loanId: Long?,
        counterparty: String,
        description: String,
        principalCents: Long,
        firstPaymentDate: LocalDate,
        frequency: LoanFrequency,
        amounts: List<Long>,
        openingPaidCount: Int,
        notes: String
    ) = launchMutation {
        if (loanId == null) {
            repository.addLoan(
                direction, counterparty, description, principalCents, firstPaymentDate, frequency, amounts, openingPaidCount, notes
            )
        } else {
            repository.updateLoan(
                loanId, counterparty, description, principalCents, firstPaymentDate, frequency, amounts, openingPaidCount, notes
            )
        }
    }

    fun deleteLoan(id: Long) = launchMutation { repository.deleteLoan(id) }

    fun addLoanPayment(loanId: Long, amountCents: Long, paymentDate: LocalDate, note: String) = launchMutation {
        repository.addLoanPayment(loanId, amountCents, paymentDate, note)
    }

    fun deleteLoanPayment(paymentId: Long) = launchMutation { repository.deleteLoanPayment(paymentId) }

    // ---------------------------------------------------------------------
    // Ingresos y deudas recurrentes
    // ---------------------------------------------------------------------

    fun saveIncome(
        id: Long?,
        name: String,
        monthlyAmountCents: Long,
        frequency: IncomeFrequency,
        nextPaymentDate: LocalDate
    ) = launchMutation {
        if (id == null) {
            repository.addIncome(name, monthlyAmountCents, frequency, nextPaymentDate)
        } else {
            repository.updateIncome(id, name, monthlyAmountCents, frequency, nextPaymentDate)
        }
    }

    fun deleteIncome(id: Long) = launchMutation { repository.deleteIncome(id) }

    fun saveRecurringExpense(id: Long?, name: String, amountCents: Long, paymentDay: Int, notes: String) = launchMutation {
        if (id == null) {
            repository.addRecurringExpense(name, amountCents, paymentDay, notes)
        } else {
            repository.updateRecurringExpense(id, name, amountCents, paymentDay, notes)
        }
    }

    fun deleteRecurringExpense(id: Long) = launchMutation { repository.deleteRecurringExpense(id) }

    // ---------------------------------------------------------------------
    // Ajustes y respaldo
    // ---------------------------------------------------------------------

    fun updateSettings(transform: (AppSettings) -> AppSettings) = launchMutation {
        repository.saveSettings(transform(repository.getSettings()))
    }

    fun rescheduleReminders() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { ReminderScheduler.rescheduleAll(getApplication()) }
            }
        }
    }

    suspend fun exportBackup(): Result<String> = withContext(Dispatchers.IO) {
        runCatching { repository.exportJson() }
    }

    suspend fun importBackup(json: String): Result<Unit> {
        return mutex.withLock {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    repository.importJson(json)
                    repository.getOverview(recordSnapshot = true)
                }
            }
            result.onSuccess { _overview.value = it }
            if (result.isSuccess) {
                withContext(Dispatchers.IO) {
                    runCatching { ReminderScheduler.rescheduleAll(getApplication()) }
                }
            }
            result.map { }
        }
    }
}
