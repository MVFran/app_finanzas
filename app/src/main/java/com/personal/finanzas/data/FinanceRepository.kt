package com.personal.finanzas.data

import android.content.ContentValues
import android.content.SharedPreferences
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.personal.finanzas.core.FinanceMath
import java.time.LocalDate
import kotlin.math.max

class FinanceRepository(
    private val helper: FinanceDatabase,
    private val prefs: SharedPreferences
) {

    // ---------------------------------------------------------------------
    // Cuentas
    // ---------------------------------------------------------------------

    fun addAccount(
        name: String,
        institution: String,
        type: AccountType,
        balanceCents: Long,
        hasYield: Boolean,
        annualRateBps: Long,
        today: LocalDate = LocalDate.now()
    ): Long {
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("name", name.trim())
            put("institution", institution.trim())
            put("type", type.name)
            put("balance_cents", balanceCents.coerceAtLeast(0L))
            put("has_yield", if (hasYield) 1 else 0)
            put("annual_rate_bps", if (hasYield) annualRateBps.coerceAtLeast(0L) else 0L)
            put("last_accrual_date", today.toString())
            put("created_at", now)
            put("updated_at", now)
        }
        return helper.writableDatabase.insertOrThrow("accounts", null, values)
    }

    /**
     * Actualiza una cuenta. El saldo recibido es el saldo "de hoy" que ve el usuario
     * (incluye el rendimiento estimado si la cuenta ya generaba). Si solo cambian campos
     * que no afectan el saldo, se conserva la base y la fecha de acumulación.
     */
    fun updateAccount(
        id: Long,
        name: String,
        institution: String,
        type: AccountType,
        newBalanceCents: Long,
        hasYield: Boolean,
        annualRateBps: Long,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        val old = loadAccounts().firstOrNull { it.id == id } ?: return false
        val oldPending = pendingYieldFor(old, today)
        val oldTotal = old.balanceCents + oldPending
        val normalizedRate = if (hasYield) annualRateBps.coerceAtLeast(0L) else 0L
        val balanceOrYieldChanged = newBalanceCents != oldTotal ||
            hasYield != old.hasYield ||
            normalizedRate != old.annualRateBps

        val baseBalance = if (balanceOrYieldChanged) newBalanceCents.coerceAtLeast(0L) else old.balanceCents
        val accrualDate = if (balanceOrYieldChanged) today.toString() else old.lastAccrualDate

        val values = ContentValues().apply {
            put("name", name.trim())
            put("institution", institution.trim())
            put("type", type.name)
            put("balance_cents", baseBalance)
            put("has_yield", if (hasYield) 1 else 0)
            put("annual_rate_bps", normalizedRate)
            put("last_accrual_date", accrualDate)
            put("updated_at", System.currentTimeMillis())
        }
        return helper.writableDatabase.update("accounts", values, "id = ?", arrayOf(id.toString())) > 0
    }

    fun deleteAccount(id: Long) {
        helper.writableDatabase.delete("accounts", "id = ?", arrayOf(id.toString()))
    }

    private fun loadAccounts(): List<Account> {
        val result = ArrayList<Account>()
        helper.readableDatabase.rawQuery("SELECT * FROM accounts ORDER BY created_at ASC, id ASC", null).use { c ->
            while (c.moveToNext()) {
                result.add(
                    Account(
                        id = c.long("id"),
                        name = c.string("name"),
                        institution = c.string("institution"),
                        type = runCatching { AccountType.valueOf(c.string("type")) }.getOrDefault(AccountType.DEBIT),
                        balanceCents = c.long("balance_cents"),
                        hasYield = c.long("has_yield") == 1L,
                        annualRateBps = c.long("annual_rate_bps"),
                        lastAccrualDate = c.string("last_accrual_date"),
                        createdAt = c.long("created_at"),
                        updatedAt = c.long("updated_at")
                    )
                )
            }
        }
        return result
    }

    // ---------------------------------------------------------------------
    // Tarjetas
    // ---------------------------------------------------------------------

    fun addCard(
        name: String,
        issuer: String,
        cutDay: Int,
        dueDay: Int,
        creditLimitCents: Long?,
        annualRateBps: Long?,
        lateFeeCents: Long?
    ): Long {
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("name", name.trim())
            put("issuer", issuer.trim())
            put("cut_day", cutDay)
            put("due_day", dueDay)
            if (creditLimitCents == null) putNull("credit_limit_cents") else put("credit_limit_cents", creditLimitCents)
            if (annualRateBps == null) putNull("annual_rate_bps") else put("annual_rate_bps", annualRateBps)
            if (lateFeeCents == null) putNull("late_fee_cents") else put("late_fee_cents", lateFeeCents)
            put("created_at", now)
            put("updated_at", now)
        }
        return helper.writableDatabase.insertOrThrow("cards", null, values)
    }

    fun updateCard(
        id: Long,
        name: String,
        issuer: String,
        cutDay: Int,
        dueDay: Int,
        creditLimitCents: Long?,
        annualRateBps: Long?,
        lateFeeCents: Long?
    ): Boolean {
        return inTransaction { db ->
            val old = loadCards().firstOrNull { it.id == id } ?: return@inTransaction false
            val values = ContentValues().apply {
                put("name", name.trim())
                put("issuer", issuer.trim())
                put("cut_day", cutDay)
                put("due_day", dueDay)
                if (creditLimitCents == null) putNull("credit_limit_cents") else put("credit_limit_cents", creditLimitCents)
                if (annualRateBps == null) putNull("annual_rate_bps") else put("annual_rate_bps", annualRateBps)
                if (lateFeeCents == null) putNull("late_fee_cents") else put("late_fee_cents", lateFeeCents)
                put("updated_at", System.currentTimeMillis())
            }
            db.update("cards", values, "id = ?", arrayOf(id.toString()))

            if (old.cutDay != cutDay || old.dueDay != dueDay) {
                val purchases = loadPurchases().filter { it.cardId == id }
                if (purchases.isNotEmpty()) {
                    val openingByPurchase = loadInstallments()
                        .filter { it.cardId == id }
                        .groupBy { it.purchaseId }
                        .mapValues { (_, list) -> list.count { it.openingPaidCents > 0L } }
                    db.delete("installments", "card_id = ?", arrayOf(id.toString()))
                    for (purchase in purchases) {
                        insertPurchaseInstallments(
                            db = db,
                            cardId = id,
                            purchaseId = purchase.id,
                            purchaseDate = LocalDate.parse(purchase.purchaseDate),
                            totalCents = purchase.totalCents,
                            months = if (purchase.isMsi) purchase.months else 1,
                            openingPaidCount = openingByPurchase[purchase.id] ?: 0,
                            cutDay = cutDay,
                            dueDay = dueDay
                        )
                    }
                    replayCardPaid(db, id)
                }
            }
            true
        }
    }

    fun deleteCard(id: Long) {
        helper.writableDatabase.delete("cards", "id = ?", arrayOf(id.toString()))
    }

    private fun loadCards(): List<Card> {
        val result = ArrayList<Card>()
        helper.readableDatabase.rawQuery("SELECT * FROM cards ORDER BY created_at ASC, id ASC", null).use { c ->
            while (c.moveToNext()) {
                result.add(
                    Card(
                        id = c.long("id"),
                        name = c.string("name"),
                        issuer = c.string("issuer"),
                        cutDay = c.int("cut_day"),
                        dueDay = c.int("due_day"),
                        creditLimitCents = c.longOrNull("credit_limit_cents"),
                        annualRateBps = c.longOrNull("annual_rate_bps"),
                        lateFeeCents = c.longOrNull("late_fee_cents"),
                        createdAt = c.long("created_at"),
                        updatedAt = c.long("updated_at")
                    )
                )
            }
        }
        return result
    }

    // ---------------------------------------------------------------------
    // Compras, mensualidades y pagos de tarjeta
    // ---------------------------------------------------------------------

    fun addPurchase(
        cardId: Long,
        description: String,
        purchaseDate: LocalDate,
        totalCents: Long,
        isMsi: Boolean,
        months: Int,
        openingPaidCount: Int,
        notes: String
    ): Long {
        return inTransaction { db ->
            val card = loadCards().firstOrNull { it.id == cardId }
                ?: throw IllegalStateException("La tarjeta ya no existe.")
            val effectiveMonths = if (isMsi) months else 1
            val paidCount = openingPaidCount.coerceIn(0, effectiveMonths)
            val now = System.currentTimeMillis()
            val purchaseValues = ContentValues().apply {
                put("card_id", cardId)
                put("description", description.trim())
                put("purchase_date", purchaseDate.toString())
                put("total_cents", totalCents)
                put("is_msi", if (isMsi) 1 else 0)
                put("months", effectiveMonths)
                put("notes", notes.trim())
                put("created_at", now)
                put("updated_at", now)
            }
            val purchaseId = db.insertOrThrow("purchases", null, purchaseValues)
            insertPurchaseInstallments(
                db = db,
                cardId = cardId,
                purchaseId = purchaseId,
                purchaseDate = purchaseDate,
                totalCents = totalCents,
                months = effectiveMonths,
                openingPaidCount = paidCount,
                cutDay = card.cutDay,
                dueDay = card.dueDay
            )
            purchaseId
        }
    }

    /**
     * Edita una compra solo si ninguna de sus mensualidades tiene pagos aplicados desde el historial.
     * Las mensualidades marcadas como pagadas de inicio sí se pueden ajustar.
     */
    fun updatePurchase(
        purchaseId: Long,
        description: String,
        purchaseDate: LocalDate,
        totalCents: Long,
        isMsi: Boolean,
        months: Int,
        openingPaidCount: Int,
        notes: String
    ): Boolean {
        return inTransaction { db ->
            val old = loadPurchases().firstOrNull { it.id == purchaseId } ?: return@inTransaction false
            val applied = scalarLong(
                db,
                "SELECT COALESCE(SUM(paid_cents - opening_paid_cents), 0) FROM installments WHERE purchase_id = ?",
                purchaseId
            )
            if (applied > 0L) throw IllegalStateException("Esta compra ya tiene pagos aplicados; no se puede editar.")
            val card = loadCards().firstOrNull { it.id == old.cardId }
                ?: throw IllegalStateException("La tarjeta ya no existe.")
            val effectiveMonths = if (isMsi) months else 1
            val paidCount = openingPaidCount.coerceIn(0, effectiveMonths)
            db.delete("installments", "purchase_id = ?", arrayOf(purchaseId.toString()))
            val values = ContentValues().apply {
                put("description", description.trim())
                put("purchase_date", purchaseDate.toString())
                put("total_cents", totalCents)
                put("is_msi", if (isMsi) 1 else 0)
                put("months", effectiveMonths)
                put("notes", notes.trim())
                put("updated_at", System.currentTimeMillis())
            }
            db.update("purchases", values, "id = ?", arrayOf(purchaseId.toString()))
            insertPurchaseInstallments(
                db = db,
                cardId = old.cardId,
                purchaseId = purchaseId,
                purchaseDate = purchaseDate,
                totalCents = totalCents,
                months = effectiveMonths,
                openingPaidCount = paidCount,
                cutDay = card.cutDay,
                dueDay = card.dueDay
            )
            replayCardPaid(db, old.cardId)
            true
        }
    }

    fun deletePurchase(purchaseId: Long) {
        inTransaction { db ->
            val purchase = loadPurchases().firstOrNull { it.id == purchaseId } ?: return@inTransaction
            val applied = scalarLong(
                db,
                "SELECT COALESCE(SUM(paid_cents - opening_paid_cents), 0) FROM installments WHERE purchase_id = ?",
                purchaseId
            )
            if (applied > 0L) throw IllegalStateException("Esta compra ya tiene pagos aplicados; no se puede eliminar.")
            db.delete("purchases", "id = ?", arrayOf(purchaseId.toString()))
            replayCardPaid(db, purchase.cardId)
        }
    }

    fun addCardPayment(cardId: Long, amountCents: Long, paymentDate: LocalDate, note: String): Long {
        if (amountCents <= 0L) throw IllegalArgumentException("El monto del pago debe ser mayor a cero.")
        return inTransaction { db ->
            val outstanding = scalarLong(
                db,
                "SELECT COALESCE(SUM(amount_cents - paid_cents), 0) FROM installments WHERE card_id = ? AND amount_cents > paid_cents",
                cardId
            )
            if (amountCents > outstanding) {
                throw IllegalArgumentException("El pago excede la deuda pendiente de la tarjeta.")
            }
            val values = ContentValues().apply {
                put("card_id", cardId)
                put("amount_cents", amountCents)
                put("payment_date", paymentDate.toString())
                put("note", note.trim())
                put("created_at", System.currentTimeMillis())
            }
            val id = db.insertOrThrow("card_payments", null, values)
            replayCardPaid(db, cardId)
            id
        }
    }

    fun deleteCardPayment(paymentId: Long) {
        inTransaction { db ->
            val cardId = queryLongOrNull(db, "SELECT card_id FROM card_payments WHERE id = ?", paymentId) ?: return@inTransaction
            db.delete("card_payments", "id = ?", arrayOf(paymentId.toString()))
            replayCardPaid(db, cardId)
        }
    }

    private fun insertPurchaseInstallments(
        db: SQLiteDatabase,
        cardId: Long,
        purchaseId: Long,
        purchaseDate: LocalDate,
        totalCents: Long,
        months: Int,
        openingPaidCount: Int,
        cutDay: Int,
        dueDay: Int
    ) {
        val dueDates = FinanceMath.purchaseDueDates(purchaseDate, months, cutDay, dueDay)
        val amounts = FinanceMath.defaultInstallmentAmounts(totalCents, months)
        val paidCount = openingPaidCount.coerceIn(0, months)
        for (index in 0 until months) {
            val openingPaid = if (index < paidCount) amounts[index] else 0L
            val values = ContentValues().apply {
                put("purchase_id", purchaseId)
                put("card_id", cardId)
                put("number", index + 1)
                put("due_date", dueDates[index].toString())
                put("amount_cents", amounts[index])
                put("opening_paid_cents", openingPaid)
                put("paid_cents", openingPaid)
            }
            db.insertOrThrow("installments", null, values)
        }
    }

    /**
     * Recalcula paid_cents de todas las mensualidades: parte de lo pagado de inicio y luego
     * aplica los pagos del historial del más antiguo al más nuevo.
     */
    private fun replayCardPaid(db: SQLiteDatabase, cardId: Long) {
        data class Inst(val id: Long, val amount: Long, var paid: Long)
        val installments = ArrayList<Inst>()
        // Orden estable: vencimiento, fecha de compra, compra y mensualidad. Así el pago más antiguo
        // siempre se aplica igual, aunque las fechas se recalculen al editar la tarjeta.
        db.rawQuery(
            """
            SELECT i.id, i.amount_cents, i.opening_paid_cents
            FROM installments i
            JOIN purchases p ON p.id = i.purchase_id
            WHERE i.card_id = ?
            ORDER BY i.due_date ASC, p.purchase_date ASC, i.purchase_id ASC, i.number ASC
            """.trimIndent(),
            arrayOf(cardId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val opening = c.getLong(2)
                installments.add(Inst(c.getLong(0), c.getLong(1), opening.coerceAtMost(c.getLong(1))))
            }
        }
        val payments = ArrayList<Long>()
        db.rawQuery(
            "SELECT amount_cents FROM card_payments WHERE card_id = ? ORDER BY payment_date ASC, created_at ASC, id ASC",
            arrayOf(cardId.toString())
        ).use { c ->
            while (c.moveToNext()) payments.add(c.getLong(0))
        }
        for (payment in payments) {
            var remaining = payment
            for (inst in installments) {
                if (remaining <= 0L) break
                val need = inst.amount - inst.paid
                if (need <= 0L) continue
                val take = minOf(need, remaining)
                inst.paid += take
                remaining -= take
            }
        }
        for (inst in installments) {
            val values = ContentValues().apply { put("paid_cents", inst.paid) }
            db.update("installments", values, "id = ?", arrayOf(inst.id.toString()))
        }
    }

    private fun loadPurchases(): List<Purchase> {
        val result = ArrayList<Purchase>()
        helper.readableDatabase.rawQuery("SELECT * FROM purchases ORDER BY purchase_date DESC, id DESC", null).use { c ->
            while (c.moveToNext()) {
                result.add(
                    Purchase(
                        id = c.long("id"),
                        cardId = c.long("card_id"),
                        description = c.string("description"),
                        purchaseDate = c.string("purchase_date"),
                        totalCents = c.long("total_cents"),
                        isMsi = c.long("is_msi") == 1L,
                        months = c.int("months"),
                        notes = c.string("notes"),
                        createdAt = c.long("created_at"),
                        updatedAt = c.long("updated_at")
                    )
                )
            }
        }
        return result
    }

    private fun loadInstallments(): List<Installment> {
        val result = ArrayList<Installment>()
        helper.readableDatabase.rawQuery("SELECT * FROM installments ORDER BY due_date ASC, id ASC", null).use { c ->
            while (c.moveToNext()) {
                result.add(
                    Installment(
                        id = c.long("id"),
                        purchaseId = c.long("purchase_id"),
                        cardId = c.long("card_id"),
                        number = c.int("number"),
                        dueDate = c.string("due_date"),
                        amountCents = c.long("amount_cents"),
                        paidCents = c.long("paid_cents"),
                        openingPaidCents = c.long("opening_paid_cents")
                    )
                )
            }
        }
        return result
    }

    private fun loadCardPayments(): List<CardPayment> {
        val result = ArrayList<CardPayment>()
        helper.readableDatabase.rawQuery(
            "SELECT * FROM card_payments ORDER BY payment_date DESC, created_at DESC, id DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                result.add(
                    CardPayment(
                        id = c.long("id"),
                        cardId = c.long("card_id"),
                        amountCents = c.long("amount_cents"),
                        paymentDate = c.string("payment_date"),
                        note = c.string("note"),
                        createdAt = c.long("created_at")
                    )
                )
            }
        }
        return result
    }

    // ---------------------------------------------------------------------
    // Préstamos (debo / me deben)
    // ---------------------------------------------------------------------

    fun addLoan(
        direction: LoanDirection,
        counterparty: String,
        description: String,
        principalCents: Long,
        firstPaymentDate: LocalDate,
        frequency: LoanFrequency,
        amounts: List<Long>,
        openingPaidCount: Int,
        notes: String
    ): Long {
        if (amounts.isEmpty()) throw IllegalArgumentException("El préstamo necesita al menos un pago.")
        return inTransaction { db ->
            val effectiveFrequency = if (amounts.size == 1) LoanFrequency.ONCE else frequency
            if (effectiveFrequency == LoanFrequency.ONCE && amounts.size != 1) {
                throw IllegalArgumentException("Un pago único solo puede tener una cuota.")
            }
            val now = System.currentTimeMillis()
            val values = ContentValues().apply {
                put("direction", direction.name)
                put("counterparty", counterparty.trim())
                put("description", description.trim())
                put("principal_cents", principalCents)
                put("first_payment_date", firstPaymentDate.toString())
                put("installments_count", amounts.size)
                put("frequency", effectiveFrequency.name)
                put("installment_cents", amounts.first())
                put("notes", notes.trim())
                put("created_at", now)
                put("updated_at", now)
            }
            val loanId = db.insertOrThrow("loans", null, values)
            insertLoanInstallments(
                db, loanId, firstPaymentDate, effectiveFrequency, amounts,
                openingPaidCount.coerceIn(0, amounts.size)
            )
            loanId
        }
    }

    fun updateLoan(
        loanId: Long,
        counterparty: String,
        description: String,
        principalCents: Long,
        firstPaymentDate: LocalDate,
        frequency: LoanFrequency,
        amounts: List<Long>,
        openingPaidCount: Int,
        notes: String
    ): Boolean {
        if (amounts.isEmpty()) throw IllegalArgumentException("El préstamo necesita al menos un pago.")
        return inTransaction { db ->
            val old = loadLoans().firstOrNull { it.id == loanId } ?: return@inTransaction false
            val applied = scalarLong(
                db,
                "SELECT COALESCE(SUM(paid_cents - opening_paid_cents), 0) FROM loan_installments WHERE loan_id = ?",
                loanId
            )
            if (applied > 0L) throw IllegalStateException("Este préstamo ya tiene pagos registrados; elimina primero los pagos para editarlo.")
            val effectiveFrequency = if (amounts.size == 1) LoanFrequency.ONCE else frequency
            if (effectiveFrequency == LoanFrequency.ONCE && amounts.size != 1) {
                throw IllegalArgumentException("Un pago único solo puede tener una cuota.")
            }
            db.delete("loan_installments", "loan_id = ?", arrayOf(loanId.toString()))
            val values = ContentValues().apply {
                put("counterparty", counterparty.trim())
                put("description", description.trim())
                put("principal_cents", principalCents)
                put("first_payment_date", firstPaymentDate.toString())
                put("installments_count", amounts.size)
                put("frequency", effectiveFrequency.name)
                put("installment_cents", amounts.first())
                put("notes", notes.trim())
                put("updated_at", System.currentTimeMillis())
            }
            db.update("loans", values, "id = ?", arrayOf(loanId.toString()))
            insertLoanInstallments(
                db, loanId, firstPaymentDate, effectiveFrequency, amounts,
                openingPaidCount.coerceIn(0, amounts.size)
            )
            true
        }
    }

    fun deleteLoan(loanId: Long) {
        helper.writableDatabase.delete("loans", "id = ?", arrayOf(loanId.toString()))
    }

    fun addLoanPayment(loanId: Long, amountCents: Long, paymentDate: LocalDate, note: String): Long {
        if (amountCents <= 0L) throw IllegalArgumentException("El monto debe ser mayor a cero.")
        return inTransaction { db ->
            val outstanding = scalarLong(
                db,
                "SELECT COALESCE(SUM(amount_cents - paid_cents), 0) FROM loan_installments WHERE loan_id = ? AND amount_cents > paid_cents",
                loanId
            )
            if (amountCents > outstanding) {
                throw IllegalArgumentException("El pago excede el saldo pendiente del préstamo.")
            }
            val values = ContentValues().apply {
                put("loan_id", loanId)
                put("amount_cents", amountCents)
                put("payment_date", paymentDate.toString())
                put("note", note.trim())
                put("created_at", System.currentTimeMillis())
            }
            val id = db.insertOrThrow("loan_payments", null, values)
            replayLoanPaid(db, loanId)
            id
        }
    }

    fun deleteLoanPayment(paymentId: Long) {
        inTransaction { db ->
            val loanId = queryLongOrNull(db, "SELECT loan_id FROM loan_payments WHERE id = ?", paymentId) ?: return@inTransaction
            db.delete("loan_payments", "id = ?", arrayOf(paymentId.toString()))
            replayLoanPaid(db, loanId)
        }
    }

    private fun insertLoanInstallments(
        db: SQLiteDatabase,
        loanId: Long,
        firstPaymentDate: LocalDate,
        frequency: LoanFrequency,
        amounts: List<Long>,
        openingPaidCount: Int
    ) {
        val dueDates = FinanceMath.scheduleForLoan(firstPaymentDate, amounts.size, frequency)
        val paidCount = openingPaidCount.coerceIn(0, amounts.size)
        for (index in amounts.indices) {
            val openingPaid = if (index < paidCount) amounts[index] else 0L
            val values = ContentValues().apply {
                put("loan_id", loanId)
                put("number", index + 1)
                put("due_date", dueDates[index].toString())
                put("amount_cents", amounts[index])
                put("opening_paid_cents", openingPaid)
                put("paid_cents", openingPaid)
            }
            db.insertOrThrow("loan_installments", null, values)
        }
    }

    private fun replayLoanPaid(db: SQLiteDatabase, loanId: Long) {
        data class Inst(val id: Long, val amount: Long, var paid: Long)
        val installments = ArrayList<Inst>()
        db.rawQuery(
            "SELECT id, amount_cents, opening_paid_cents FROM loan_installments WHERE loan_id = ? ORDER BY due_date ASC, id ASC",
            arrayOf(loanId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val opening = c.getLong(2)
                installments.add(Inst(c.getLong(0), c.getLong(1), opening.coerceAtMost(c.getLong(1))))
            }
        }
        val payments = ArrayList<Long>()
        db.rawQuery(
            "SELECT amount_cents FROM loan_payments WHERE loan_id = ? ORDER BY payment_date ASC, created_at ASC, id ASC",
            arrayOf(loanId.toString())
        ).use { c ->
            while (c.moveToNext()) payments.add(c.getLong(0))
        }
        for (payment in payments) {
            var remaining = payment
            for (inst in installments) {
                if (remaining <= 0L) break
                val need = inst.amount - inst.paid
                if (need <= 0L) continue
                val take = minOf(need, remaining)
                inst.paid += take
                remaining -= take
            }
        }
        for (inst in installments) {
            val values = ContentValues().apply { put("paid_cents", inst.paid) }
            db.update("loan_installments", values, "id = ?", arrayOf(inst.id.toString()))
        }
    }

    private fun loadLoans(): List<Loan> {
        val result = ArrayList<Loan>()
        helper.readableDatabase.rawQuery("SELECT * FROM loans ORDER BY created_at ASC, id ASC", null).use { c ->
            while (c.moveToNext()) {
                result.add(
                    Loan(
                        id = c.long("id"),
                        direction = runCatching { LoanDirection.valueOf(c.string("direction")) }.getOrDefault(LoanDirection.OWED),
                        counterparty = c.string("counterparty"),
                        description = c.string("description"),
                        principalCents = c.long("principal_cents"),
                        firstPaymentDate = c.string("first_payment_date"),
                        installmentsCount = c.int("installments_count"),
                        frequency = runCatching { LoanFrequency.valueOf(c.string("frequency")) }.getOrDefault(LoanFrequency.MONTHLY),
                        installmentCents = c.long("installment_cents"),
                        notes = c.string("notes"),
                        createdAt = c.long("created_at"),
                        updatedAt = c.long("updated_at")
                    )
                )
            }
        }
        return result
    }

    private fun loadLoanInstallments(): List<LoanInstallment> {
        val result = ArrayList<LoanInstallment>()
        helper.readableDatabase.rawQuery("SELECT * FROM loan_installments ORDER BY due_date ASC, id ASC", null).use { c ->
            while (c.moveToNext()) {
                result.add(
                    LoanInstallment(
                        id = c.long("id"),
                        loanId = c.long("loan_id"),
                        number = c.int("number"),
                        dueDate = c.string("due_date"),
                        amountCents = c.long("amount_cents"),
                        paidCents = c.long("paid_cents"),
                        openingPaidCents = c.long("opening_paid_cents")
                    )
                )
            }
        }
        return result
    }

    private fun loadLoanPayments(): List<LoanPayment> {
        val result = ArrayList<LoanPayment>()
        helper.readableDatabase.rawQuery(
            "SELECT * FROM loan_payments ORDER BY payment_date DESC, created_at DESC, id DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                result.add(
                    LoanPayment(
                        id = c.long("id"),
                        loanId = c.long("loan_id"),
                        amountCents = c.long("amount_cents"),
                        paymentDate = c.string("payment_date"),
                        note = c.string("note"),
                        createdAt = c.long("created_at")
                    )
                )
            }
        }
        return result
    }

    // ---------------------------------------------------------------------
    // Ajustes
    // ---------------------------------------------------------------------

    fun getSettings(): AppSettings {
        return AppSettings(
            notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true),
            cutDaysBefore = parseIntSet(prefs.getString(KEY_CUT_DAYS, "3,1")),
            notifyOnCutDay = prefs.getBoolean(KEY_NOTIFY_CUT_DAY, true),
            dueDaysBefore = parseIntSet(prefs.getString(KEY_DUE_DAYS, "5,3,1")),
            notifyOnDueDay = prefs.getBoolean(KEY_NOTIFY_DUE_DAY, true),
            notifyOverdue = prefs.getBoolean(KEY_NOTIFY_OVERDUE, true),
            reminderHour = prefs.getInt(KEY_REMINDER_HOUR, 9).coerceIn(0, 23),
            bufferCents = prefs.getLong(KEY_BUFFER_CENTS, 0L).coerceAtLeast(0L),
            horizonDays = prefs.getInt(KEY_HORIZON_DAYS, 30).coerceIn(1, 365),
            themeMode = runCatching {
                ThemeMode.valueOf(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM),
            palette = runCatching {
                ThemePalette.valueOf(prefs.getString(KEY_PALETTE, ThemePalette.FOREST.name) ?: ThemePalette.FOREST.name)
            }.getOrDefault(ThemePalette.FOREST)
        )
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putBoolean(KEY_NOTIFICATIONS_ENABLED, settings.notificationsEnabled)
            .putString(KEY_CUT_DAYS, settings.cutDaysBefore.sorted().joinToString(","))
            .putBoolean(KEY_NOTIFY_CUT_DAY, settings.notifyOnCutDay)
            .putString(KEY_DUE_DAYS, settings.dueDaysBefore.sorted().joinToString(","))
            .putBoolean(KEY_NOTIFY_DUE_DAY, settings.notifyOnDueDay)
            .putBoolean(KEY_NOTIFY_OVERDUE, settings.notifyOverdue)
            .putInt(KEY_REMINDER_HOUR, settings.reminderHour)
            .putLong(KEY_BUFFER_CENTS, settings.bufferCents)
            .putInt(KEY_HORIZON_DAYS, settings.horizonDays)
            .putString(KEY_THEME_MODE, settings.themeMode.name)
            .putString(KEY_PALETTE, settings.palette.name)
            .apply()
    }

    private fun parseIntSet(raw: String?): Set<Int> {
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..31 }.toSet()
    }

    /**
     * Migra el antiguo ajuste "Próximo ingreso" de la versión 1.0.0 a la tabla de ingresos.
     * Solo se migra si era un ingreso recurrente (mensual o quincenal).
     */
    fun migrateLegacyNextIncomeIfNeeded() {
        val hasLegacy = prefs.contains(KEY_LEGACY_NEXT_INCOME_DATE) || prefs.contains(KEY_LEGACY_NEXT_INCOME_CENTS)
        if (!hasLegacy) return
        val dateRaw = prefs.getString(KEY_LEGACY_NEXT_INCOME_DATE, null)
        val cents = prefs.getLong(KEY_LEGACY_NEXT_INCOME_CENTS, 0L)
        val recurrence = prefs.getString(KEY_LEGACY_NEXT_INCOME_RECURRENCE, "NONE") ?: "NONE"
        if (dateRaw != null && cents > 0L && (recurrence == "MONTHLY" || recurrence == "BIWEEKLY")) {
            val date = runCatching { LocalDate.parse(dateRaw) }.getOrNull()
            if (date != null && loadIncomes().isEmpty()) {
                val frequency = if (recurrence == "MONTHLY") IncomeFrequency.MONTHLY else IncomeFrequency.BIWEEKLY
                val monthlyTotal = if (frequency == IncomeFrequency.BIWEEKLY) cents * 2 else cents
                runCatching { addIncome("Sueldo", monthlyTotal, frequency, date) }
            }
        }
        prefs.edit()
            .remove(KEY_LEGACY_NEXT_INCOME_DATE)
            .remove(KEY_LEGACY_NEXT_INCOME_CENTS)
            .remove(KEY_LEGACY_NEXT_INCOME_RECURRENCE)
            .apply()
    }

    // ---------------------------------------------------------------------
    // Ingresos recurrentes
    // ---------------------------------------------------------------------

    fun addIncome(
        name: String,
        monthlyAmountCents: Long,
        frequency: IncomeFrequency,
        nextPaymentDate: LocalDate
    ): Long {
        if (name.isBlank()) throw IllegalArgumentException("Ponle un nombre al ingreso.")
        if (monthlyAmountCents <= 0L) throw IllegalArgumentException("El monto mensual debe ser mayor a cero.")
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("name", name.trim())
            put("monthly_amount_cents", monthlyAmountCents)
            put("frequency", frequency.name)
            put("next_payment_date", nextPaymentDate.toString())
            put("created_at", now)
            put("updated_at", now)
        }
        return helper.writableDatabase.insertOrThrow("incomes", null, values)
    }

    fun updateIncome(
        id: Long,
        name: String,
        monthlyAmountCents: Long,
        frequency: IncomeFrequency,
        nextPaymentDate: LocalDate
    ): Boolean {
        if (name.isBlank()) throw IllegalArgumentException("Ponle un nombre al ingreso.")
        if (monthlyAmountCents <= 0L) throw IllegalArgumentException("El monto mensual debe ser mayor a cero.")
        val values = ContentValues().apply {
            put("name", name.trim())
            put("monthly_amount_cents", monthlyAmountCents)
            put("frequency", frequency.name)
            put("next_payment_date", nextPaymentDate.toString())
            put("updated_at", System.currentTimeMillis())
        }
        return helper.writableDatabase.update("incomes", values, "id = ?", arrayOf(id.toString())) > 0
    }

    fun deleteIncome(id: Long) {
        helper.writableDatabase.delete("incomes", "id = ?", arrayOf(id.toString()))
    }

    private fun loadIncomes(): List<Income> {
        val result = ArrayList<Income>()
        helper.readableDatabase.rawQuery("SELECT * FROM incomes ORDER BY created_at ASC, id ASC", null).use { c ->
            while (c.moveToNext()) {
                result.add(
                    Income(
                        id = c.long("id"),
                        name = c.string("name"),
                        monthlyAmountCents = c.long("monthly_amount_cents"),
                        frequency = runCatching { IncomeFrequency.valueOf(c.string("frequency")) }
                            .getOrDefault(IncomeFrequency.MONTHLY),
                        nextPaymentDate = c.string("next_payment_date"),
                        createdAt = c.long("created_at"),
                        updatedAt = c.long("updated_at")
                    )
                )
            }
        }
        return result
    }

    // ---------------------------------------------------------------------
    // Deudas recurrentes
    // ---------------------------------------------------------------------

    fun addRecurringExpense(name: String, amountCents: Long, paymentDay: Int, notes: String): Long {
        if (name.isBlank()) throw IllegalArgumentException("Escribe el concepto de la deuda recurrente.")
        if (amountCents <= 0L) throw IllegalArgumentException("El monto debe ser mayor a cero.")
        val day = paymentDay.coerceIn(1, 31)
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("name", name.trim())
            put("amount_cents", amountCents)
            put("payment_day", day)
            put("notes", notes.trim())
            put("created_at", now)
            put("updated_at", now)
        }
        return helper.writableDatabase.insertOrThrow("recurring_expenses", null, values)
    }

    fun updateRecurringExpense(id: Long, name: String, amountCents: Long, paymentDay: Int, notes: String): Boolean {
        if (name.isBlank()) throw IllegalArgumentException("Escribe el concepto de la deuda recurrente.")
        if (amountCents <= 0L) throw IllegalArgumentException("El monto debe ser mayor a cero.")
        val values = ContentValues().apply {
            put("name", name.trim())
            put("amount_cents", amountCents)
            put("payment_day", paymentDay.coerceIn(1, 31))
            put("notes", notes.trim())
            put("updated_at", System.currentTimeMillis())
        }
        return helper.writableDatabase.update("recurring_expenses", values, "id = ?", arrayOf(id.toString())) > 0
    }

    fun deleteRecurringExpense(id: Long) {
        helper.writableDatabase.delete("recurring_expenses", "id = ?", arrayOf(id.toString()))
    }

    private fun loadRecurringExpenses(): List<RecurringExpense> {
        val result = ArrayList<RecurringExpense>()
        helper.readableDatabase.rawQuery("SELECT * FROM recurring_expenses ORDER BY payment_day ASC, name COLLATE NOCASE ASC, id ASC", null).use { c ->
            while (c.moveToNext()) {
                result.add(
                    RecurringExpense(
                        id = c.long("id"),
                        name = c.string("name"),
                        amountCents = c.long("amount_cents"),
                        paymentDay = c.int("payment_day"),
                        notes = c.string("notes"),
                        createdAt = c.long("created_at"),
                        updatedAt = c.long("updated_at")
                    )
                )
            }
        }
        return result
    }

    // ---------------------------------------------------------------------
    // Resumen financiero
    // ---------------------------------------------------------------------

    fun getOverview(today: LocalDate = LocalDate.now(), recordSnapshot: Boolean = true): FinanceOverview {
        val todayStr = today.toString()
        val settings = getSettings()

        val accounts = loadAccounts()
        val accountViews = accounts.map { account ->
            val pending = pendingYieldFor(account, today)
            val todayYield = if (account.hasYield) {
                FinanceMath.dailyYieldCents(account.balanceCents, account.annualRateBps)
            } else {
                0L
            }
            AccountView(
                account = account,
                pendingYieldCents = pending,
                totalCents = account.balanceCents + pending,
                todayYieldCents = todayYield
            )
        }

        val cards = loadCards()
        val purchases = loadPurchases()
        val installments = loadInstallments()
        val cardPayments = loadCardPayments()
        val purchasesByCard = purchases.groupBy { it.cardId }
        val installmentsByPurchase = installments.groupBy { it.purchaseId }
        val installmentsByCard = installments.groupBy { it.cardId }
        val paymentsByCard = cardPayments.groupBy { it.cardId }
        val msiPurchaseIds = purchases.filter { it.isMsi }.map { it.id }.toSet()

        val cardViews = cards.map { card ->
            buildCardView(
                card = card,
                purchases = purchasesByCard[card.id].orEmpty(),
                installmentsByPurchase = installmentsByPurchase,
                cardInstallments = installmentsByCard[card.id].orEmpty(),
                payments = paymentsByCard[card.id].orEmpty(),
                today = today,
                todayStr = todayStr
            )
        }

        val loans = loadLoans()
        val loanInstallments = loadLoanInstallments()
        val loanPayments = loadLoanPayments()
        val loanInstallmentsByLoan = loanInstallments.groupBy { it.loanId }
        val loanPaymentsByLoan = loanPayments.groupBy { it.loanId }

        val loanViews = loans.map { loan ->
            buildLoanView(
                loan = loan,
                installments = loanInstallmentsByLoan[loan.id].orEmpty(),
                payments = loanPaymentsByLoan[loan.id].orEmpty(),
                todayStr = todayStr
            )
        }

        val recurringRaw = loadRecurringExpenses()
        val recurringViews = recurringRaw.map { expense ->
            RecurringExpenseView(
                expense = expense,
                nextDate = FinanceMath.nextRecurringDate(expense.paymentDay, today).toString()
            )
        }

        val paymentItems = buildPaymentItems(cardViews, loanViews, msiPurchaseIds, recurringRaw, today)

        val incomesRaw = loadIncomes()
        val incomeViews = incomesRaw.map { income ->
            val amounts = FinanceMath.incomePaymentAmounts(income.monthlyAmountCents, income.frequency)
            val slot = FinanceMath.nextIncomeSlot(
                LocalDate.parse(income.nextPaymentDate), income.frequency, today
            )
            IncomeView(
                income = income,
                perPaymentCents = amounts.firstOrNull() ?: 0L,
                perPaymentVaries = amounts.distinct().size > 1,
                nextOccurrenceDate = slot.date.toString(),
                nextPaymentCents = if (amounts.isEmpty()) 0L else amounts[slot.sequence % amounts.size]
            )
        }

        val incomeHorizonEnd = today.plusMonths(INCOME_PROJECTION_MONTHS.toLong())
        val incomeOccurrences = incomesRaw.flatMap { income ->
            val amounts = FinanceMath.incomePaymentAmounts(income.monthlyAmountCents, income.frequency)
            if (amounts.isEmpty()) return@flatMap emptyList()
            FinanceMath.incomeSlots(
                anchor = LocalDate.parse(income.nextPaymentDate),
                frequency = income.frequency,
                today = today,
                horizonEnd = incomeHorizonEnd
            ).map { slot ->
                IncomeOccurrence(
                    incomeId = income.id,
                    name = income.name,
                    dueDate = slot.date.toString(),
                    amountCents = amounts[slot.sequence % amounts.size],
                    frequency = income.frequency
                )
            }
        }.sortedWith(compareBy<IncomeOccurrence> { it.dueDate }.thenBy { it.name.lowercase() })

        val nextIncomeDate = incomeOccurrences.firstOrNull()?.dueDate

        val liquidCents = accountViews.sumOf { it.totalCents }
        val pendingYieldCents = accountViews.sumOf { it.pendingYieldCents }
        val todayYieldCents = accountViews.sumOf { it.todayYieldCents }
        val cardDebtCents = cardViews.sumOf { it.totalDebtCents }
        val owedLoansCents = loanViews.filter { it.loan.direction == LoanDirection.OWED }.sumOf { it.remainingCents }
        val receivableCents = loanViews.filter { it.loan.direction == LoanDirection.LENT }.sumOf { it.remainingCents }
        val totalDebtCents = cardDebtCents + owedLoansCents
        val netWorthCents = liquidCents + receivableCents - totalDebtCents
        val liquidNetCents = liquidCents - totalDebtCents

        val safeToSpend = computeSafeToSpend(
            today = today,
            liquidCents = liquidCents,
            settings = settings,
            nextIncome = nextIncomeDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            paymentItems = paymentItems
        )
        val runway = computeRunwayProjection(today, liquidCents, paymentItems, incomeOccurrences)
        val cashFlowPreview = computeCashFlowPreview(today, liquidCents, paymentItems, incomeOccurrences)

        if (recordSnapshot) {
            upsertSnapshot(todayStr, liquidCents, totalDebtCents, receivableCents, netWorthCents)
        }
        val snapshots = loadSnapshots()

        return FinanceOverview(
            today = today,
            accounts = accountViews,
            cards = cardViews,
            loans = loanViews,
            incomes = incomeViews,
            recurringExpenses = recurringViews,
            incomeOccurrences = incomeOccurrences,
            paymentItems = paymentItems,
            cashFlowPreview = cashFlowPreview,
            settings = settings,
            snapshots = snapshots,
            liquidCents = liquidCents,
            pendingYieldCents = pendingYieldCents,
            todayYieldCents = todayYieldCents,
            cardDebtCents = cardDebtCents,
            owedLoansCents = owedLoansCents,
            totalDebtCents = totalDebtCents,
            recurringMonthlyCents = recurringRaw.sumOf { it.amountCents },
            totalIncomeMonthlyCents = incomesRaw.sumOf { it.monthlyAmountCents },
            receivableCents = receivableCents,
            netWorthCents = netWorthCents,
            liquidNetCents = liquidNetCents,
            safeToSpend = safeToSpend,
            runway = runway,
            nextIncomeDate = nextIncomeDate
        )
    }

    private fun buildCardView(
        card: Card,
        purchases: List<Purchase>,
        installmentsByPurchase: Map<Long, List<Installment>>,
        cardInstallments: List<Installment>,
        payments: List<CardPayment>,
        today: LocalDate,
        todayStr: String
    ): CardView {
        val purchaseViews = purchases.map { purchase ->
            PurchaseView(
                purchase = purchase,
                installments = installmentsByPurchase[purchase.id].orEmpty().sortedWith(compareBy({ it.number }, { it.id }))
            )
        }.sortedWith(
            compareByDescending<PurchaseView> { it.remainingCents > 0L }
                .thenByDescending { it.purchase.purchaseDate }
                .thenByDescending { it.purchase.id }
        )

        val unpaid = cardInstallments.filter { it.remainingCents > 0L }
        val overdue = unpaid.filter { it.dueDate < todayStr }.sumOf { it.remainingCents }
        val future = unpaid.filter { it.dueDate >= todayStr }
        val nextDueDate = future.minOfOrNull { it.dueDate }
        val nextDueCents = if (nextDueDate == null) 0L else future.filter { it.dueDate == nextDueDate }.sumOf { it.remainingCents }
        val requiredNow = overdue + nextDueCents
        val activeMsi = purchaseViews.filter { it.purchase.isMsi && it.remainingCents > 0L }
        val msiMonthly = activeMsi.sumOf { it.nextInstallment?.amountCents ?: 0L }
        val msiEnd = activeMsi.flatMap { it.installments }.filter { !it.isPaid }.maxOfOrNull { it.dueDate }
        val surcharge = FinanceMath.surchargeEstimate(requiredNow, card.annualRateBps, card.lateFeeCents)

        return CardView(
            card = card,
            purchases = purchaseViews,
            payments = payments,
            installments = cardInstallments,
            totalDebtCents = unpaid.sumOf { it.remainingCents },
            overdueCents = overdue,
            nextDueDate = nextDueDate,
            nextDueCents = nextDueCents,
            requiredNowCents = requiredNow,
            nextCutDate = FinanceMath.nextCutDate(today, card.cutDay).toString(),
            nextDueCalendarDate = FinanceMath.nextDueDate(today, card.dueDay).toString(),
            msiMonthlyCents = msiMonthly,
            msiEndDate = msiEnd,
            surcharge = surcharge
        )
    }

    private fun buildLoanView(
        loan: Loan,
        installments: List<LoanInstallment>,
        payments: List<LoanPayment>,
        todayStr: String
    ): LoanView {
        val sorted = installments.sortedWith(compareBy({ it.number }, { it.id }))
        val unpaid = sorted.filter { it.remainingCents > 0L }
        val overdue = unpaid.filter { it.dueDate < todayStr }.sumOf { it.remainingCents }
        val future = unpaid.filter { it.dueDate >= todayStr }
        val nextDueDate = future.minOfOrNull { it.dueDate }
        val nextDueCents = if (nextDueDate == null) 0L else future.filter { it.dueDate == nextDueDate }.sumOf { it.remainingCents }
        val endDate = unpaid.maxOfOrNull { it.dueDate } ?: sorted.maxOfOrNull { it.dueDate }
        return LoanView(
            loan = loan,
            installments = sorted,
            payments = payments,
            totalCents = sorted.sumOf { it.amountCents },
            paidCents = sorted.sumOf { it.paidCents },
            remainingCents = sorted.sumOf { it.remainingCents },
            openingPaidCount = sorted.count { it.openingPaidCents > 0L },
            overdueCents = overdue,
            nextDueDate = nextDueDate,
            nextDueCents = nextDueCents,
            requiredNowCents = overdue + nextDueCents,
            endDate = endDate
        )
    }

    private fun buildPaymentItems(
        cards: List<CardView>,
        loans: List<LoanView>,
        msiPurchaseIds: Set<Long>,
        recurringExpenses: List<RecurringExpense>,
        today: LocalDate
    ): List<PaymentItem> {
        val items = ArrayList<PaymentItem>()
        for (card in cards) {
            val unpaid = card.installments.filter { it.remainingCents > 0L }
            unpaid.groupBy { it.dueDate }.forEach { (dueDate, list) ->
                items.add(
                    PaymentItem(
                        key = "card:${card.card.id}:$dueDate",
                        source = PaymentSource.CARD,
                        sourceId = card.card.id,
                        sourceName = card.card.name,
                        direction = LoanDirection.OWED,
                        dueDate = dueDate,
                        amountCents = list.sumOf { it.remainingCents },
                        conceptCount = list.size,
                        isMsi = list.any { it.purchaseId in msiPurchaseIds }
                    )
                )
            }
        }
        for (loan in loans) {
            val unpaid = loan.installments.filter { it.remainingCents > 0L }
            unpaid.groupBy { it.dueDate }.forEach { (dueDate, list) ->
                items.add(
                    PaymentItem(
                        key = "loan:${loan.loan.id}:$dueDate",
                        source = PaymentSource.LOAN,
                        sourceId = loan.loan.id,
                        sourceName = loan.loan.counterparty,
                        direction = loan.loan.direction,
                        dueDate = dueDate,
                        amountCents = list.sumOf { it.remainingCents },
                        conceptCount = list.size
                    )
                )
            }
        }
        for (expense in recurringExpenses) {
            for (date in FinanceMath.recurringOccurrenceDates(expense.paymentDay, today, RECURRING_PROJECTION_MONTHS)) {
                items.add(
                    PaymentItem(
                        key = "recurring:${expense.id}:$date",
                        source = PaymentSource.RECURRING,
                        sourceId = expense.id,
                        sourceName = expense.name,
                        direction = LoanDirection.OWED,
                        dueDate = date.toString(),
                        amountCents = expense.amountCents,
                        conceptCount = 1
                    )
                )
            }
        }
        return items.sortedWith(
            compareBy<PaymentItem> { it.dueDate }
                .thenBy { it.isReceivable }
                .thenBy { it.isRecurring }
                .thenBy { it.sourceName.lowercase() }
        )
    }

    private fun paymentTypeLabel(item: PaymentItem): String = when {
        item.isReceivable -> "Te deben"
        item.isRecurring -> "Recurrente"
        item.source == PaymentSource.CARD && item.isMsi -> "Tarjeta · MSI"
        item.source == PaymentSource.CARD -> "Tarjeta"
        else -> "Préstamo"
    }

    private fun computeSafeToSpend(
        today: LocalDate,
        liquidCents: Long,
        settings: AppSettings,
        nextIncome: LocalDate?,
        paymentItems: List<PaymentItem>
    ): SafeToSpend {
        val usingIncome = nextIncome != null
        val horizonEnd = nextIncome ?: today.plusDays(settings.horizonDays.toLong().coerceIn(1L, 365L))
        val obligations = paymentItems
            .filter { !it.isReceivable && !it.due.isAfter(horizonEnd) }
            .sumOf { it.amountCents }
        val raw = liquidCents - obligations - settings.bufferCents
        return SafeToSpend(
            horizonEndDate = horizonEnd.toString(),
            usingIncome = usingIncome,
            obligationsCents = obligations,
            bufferCents = settings.bufferCents,
            liquidCents = liquidCents,
            safeCents = max(0L, raw),
            overrunCents = max(0L, -raw)
        )
    }

    /**
     * Flujo proyectado para Inicio: aplica primero pagos vencidos y luego los próximos
     * movimientos (ingresos antes que pagos si caen el mismo día) hasta 90 días.
     */
    private fun computeCashFlowPreview(
        today: LocalDate,
        liquidCents: Long,
        paymentItems: List<PaymentItem>,
        incomeOccurrences: List<IncomeOccurrence>
    ): List<CashFlowEvent> {
        data class RawEvent(
            val date: LocalDate,
            val order: Int,
            val title: String,
            val subtitle: String,
            val kind: CashFlowKind,
            val amountCents: Long
        )

        val horizonEnd = today.plusDays(90)
        val events = ArrayList<RawEvent>()
        val owed = paymentItems.filter { !it.isReceivable }
        for (item in owed.filter { it.due.isBefore(today) }) {
            events.add(
                RawEvent(
                    date = today,
                    order = 1,
                    title = item.sourceName,
                    subtitle = "Vencido · ${paymentTypeLabel(item)}",
                    kind = CashFlowKind.PAYMENT,
                    amountCents = item.amountCents
                )
            )
        }
        for (item in owed.filter { !it.due.isBefore(today) && !it.due.isAfter(horizonEnd) }) {
            events.add(
                RawEvent(
                    date = item.due,
                    order = 1,
                    title = item.sourceName,
                    subtitle = paymentTypeLabel(item),
                    kind = CashFlowKind.PAYMENT,
                    amountCents = item.amountCents
                )
            )
        }
        for (income in incomeOccurrences.filter { !it.due.isBefore(today) && !it.due.isAfter(horizonEnd) }) {
            events.add(
                RawEvent(
                    date = income.due,
                    order = 0,
                    title = income.name,
                    subtitle = "Ingreso · ${income.frequency.label}",
                    kind = CashFlowKind.INCOME,
                    amountCents = income.amountCents
                )
            )
        }
        val sorted = events.sortedWith(
            compareBy<RawEvent> { it.date }
                .thenBy { it.order }
                .thenBy { it.title.lowercase() }
        )
        var balance = liquidCents
        val result = ArrayList<CashFlowEvent>()
        for (event in sorted) {
            balance += if (event.kind == CashFlowKind.INCOME) event.amountCents else -event.amountCents
            result.add(
                CashFlowEvent(
                    date = event.date.toString(),
                    title = event.title,
                    subtitle = event.subtitle,
                    kind = event.kind,
                    amountCents = event.amountCents,
                    balanceAfterCents = balance
                )
            )
            if (result.size >= CASH_FLOW_PREVIEW_MAX_EVENTS) break
        }
        return result
    }

    /** Simula 12 meses con y sin ingresos para saber hasta cuándo alcanza el dinero. */
    private fun computeRunwayProjection(
        today: LocalDate,
        liquidCents: Long,
        paymentItems: List<PaymentItem>,
        incomeOccurrences: List<IncomeOccurrence>
    ): RunwayProjection {
        val horizonEnd = today.plusMonths(RUNWAY_MONTHS.toLong())
        val owed = paymentItems.filter { !it.isReceivable }
        val owedByDate = owed.groupBy { it.due }.mapValues { (_, list) -> list.sumOf { it.amountCents } }
        val incomeByDate = incomeOccurrences
            .filter { !it.due.isBefore(today) && !it.due.isAfter(horizonEnd) }
            .groupBy { it.due }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } }

        fun simulate(includeIncomes: Boolean): RunwayResult {
            var balance = liquidCents
            if (includeIncomes) balance += incomeByDate[today] ?: 0L
            balance -= owedByDate.filterKeys { !it.isAfter(today) }.values.sumOf { it }
            if (balance < 0L) {
                return RunwayResult(today.toString(), coversHorizon = false, horizonEndDate = horizonEnd.toString(), remainingCents = balance)
            }
            val dates = sortedSetOf<LocalDate>()
            dates.addAll(owedByDate.keys.filter { it.isAfter(today) && !it.isAfter(horizonEnd) })
            if (includeIncomes) dates.addAll(incomeByDate.keys.filter { it.isAfter(today) })
            for (date in dates) {
                if (includeIncomes) balance += incomeByDate[date] ?: 0L
                balance -= owedByDate[date] ?: 0L
                if (balance < 0L) {
                    return RunwayResult(date.toString(), coversHorizon = false, horizonEndDate = horizonEnd.toString(), remainingCents = balance)
                }
            }
            return RunwayResult(null, coversHorizon = true, horizonEndDate = horizonEnd.toString(), remainingCents = balance)
        }

        return RunwayProjection(
            withIncomes = simulate(includeIncomes = true),
            withoutIncomes = simulate(includeIncomes = false),
            hasIncomes = incomeOccurrences.isNotEmpty()
        )
    }

    private fun upsertSnapshot(date: String, liquid: Long, debt: Long, receivable: Long, net: Long) {
        val values = ContentValues().apply {
            put("date", date)
            put("liquid_cents", liquid)
            put("debt_cents", debt)
            put("receivable_cents", receivable)
            put("net_cents", net)
        }
        helper.writableDatabase.insertWithOnConflict("snapshots", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun loadSnapshots(limit: Int = 60): List<Snapshot> {
        val result = ArrayList<Snapshot>()
        helper.readableDatabase.rawQuery(
            "SELECT * FROM snapshots ORDER BY date DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                result.add(
                    Snapshot(
                        date = c.string("date"),
                        liquidCents = c.long("liquid_cents"),
                        debtCents = c.long("debt_cents"),
                        receivableCents = c.long("receivable_cents"),
                        netCents = c.long("net_cents")
                    )
                )
            }
        }
        result.reverse()
        return result
    }

    // ---------------------------------------------------------------------
    // Respaldo JSON
    // ---------------------------------------------------------------------

    fun close() {
        helper.close()
    }

    fun exportJson(): String = BackupManager(helper).export(getSettings())

    @Throws(Exception::class)
    fun importJson(json: String) {
        val importedSettings = BackupManager(helper).import(json)
        saveSettings(importedSettings)
    }

    // ---------------------------------------------------------------------
    // Utilidades internas
    // ---------------------------------------------------------------------

    private inline fun <T> inTransaction(block: (SQLiteDatabase) -> T): T {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val result = block(db)
            db.setTransactionSuccessful()
            return result
        } finally {
            db.endTransaction()
        }
    }

    private fun scalarLong(db: SQLiteDatabase, sql: String, arg: Long): Long {
        db.rawQuery(sql, arrayOf(arg.toString())).use { c ->
            return if (c.moveToFirst()) c.getLong(0) else 0L
        }
    }

    private fun queryLongOrNull(db: SQLiteDatabase, sql: String, arg: Long): Long? {
        db.rawQuery(sql, arrayOf(arg.toString())).use { c ->
            return if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }
    }

    companion object {
        private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        private const val KEY_CUT_DAYS = "cut_days_before"
        private const val KEY_NOTIFY_CUT_DAY = "notify_on_cut_day"
        private const val KEY_DUE_DAYS = "due_days_before"
        private const val KEY_NOTIFY_DUE_DAY = "notify_on_due_day"
        private const val KEY_NOTIFY_OVERDUE = "notify_overdue"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_BUFFER_CENTS = "buffer_cents"
        private const val KEY_HORIZON_DAYS = "horizon_days"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_PALETTE = "palette"
        private const val KEY_LEGACY_NEXT_INCOME_DATE = "next_income_date"
        private const val KEY_LEGACY_NEXT_INCOME_CENTS = "next_income_cents"
        private const val KEY_LEGACY_NEXT_INCOME_RECURRENCE = "next_income_recurrence"

        private const val RECURRING_PROJECTION_MONTHS = 24
        private const val INCOME_PROJECTION_MONTHS = 12
        private const val RUNWAY_MONTHS = 12
        private const val CASH_FLOW_PREVIEW_MAX_EVENTS = 5
    }
}

private fun Cursor.long(column: String): Long = getLong(getColumnIndexOrThrow(column))
private fun Cursor.int(column: String): Int = getInt(getColumnIndexOrThrow(column))
private fun Cursor.string(column: String): String = getString(getColumnIndexOrThrow(column)) ?: ""
private fun Cursor.longOrNull(column: String): Long? {
    val index = getColumnIndexOrThrow(column)
    return if (isNull(index)) null else getLong(index)
}
