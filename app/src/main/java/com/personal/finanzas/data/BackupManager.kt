package com.personal.finanzas.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate

/**
 * Exporta e importa un respaldo JSON legible.
 * Versión 2: incluye pagos iniciales (openingPaidCents), ingresos, deudas recurrentes y paleta.
 * Acepta respaldos versión 1 (sin esos campos) para no perder datos anteriores.
 */
class BackupManager(private val helper: FinanceDatabase) {

    fun export(settings: AppSettings): String {
        val root = JSONObject()
        root.put("app", "finanzas")
        root.put("version", 2)
        root.put("exportedAt", Instant.now().toString())
        root.put("settings", settingsToJson(settings))
        root.put("accounts", exportAccounts())
        root.put("cards", exportCards())
        root.put("purchases", exportPurchases())
        root.put("installments", exportInstallments())
        root.put("cardPayments", exportCardPayments())
        root.put("loans", exportLoans())
        root.put("loanInstallments", exportLoanInstallments())
        root.put("loanPayments", exportLoanPayments())
        root.put("incomes", exportIncomes())
        root.put("recurringExpenses", exportRecurringExpenses())
        return root.toString(2)
    }

    private fun exportAccounts(): JSONArray {
        val array = JSONArray()
        helper.readableDatabase.rawQuery("SELECT * FROM accounts ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                array.put(
                    JSONObject()
                        .put("id", c.lng("id"))
                        .put("name", c.str("name"))
                        .put("institution", c.str("institution"))
                        .put("type", c.str("type"))
                        .put("balanceCents", c.lng("balance_cents"))
                        .put("hasYield", c.lng("has_yield") == 1L)
                        .put("annualRateBps", c.lng("annual_rate_bps"))
                        .put("lastAccrualDate", c.str("last_accrual_date"))
                        .put("createdAt", c.lng("created_at"))
                        .put("updatedAt", c.lng("updated_at"))
                )
            }
        }
        return array
    }

    private fun exportCards(): JSONArray {
        val array = JSONArray()
        helper.readableDatabase.rawQuery("SELECT * FROM cards ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                array.put(
                    JSONObject()
                        .put("id", c.lng("id"))
                        .put("name", c.str("name"))
                        .put("issuer", c.str("issuer"))
                        .put("cutDay", c.lng("cut_day"))
                        .put("dueDay", c.lng("due_day"))
                        .put("creditLimitCents", c.lngOrNull("credit_limit_cents") ?: JSONObject.NULL)
                        .put("annualRateBps", c.lngOrNull("annual_rate_bps") ?: JSONObject.NULL)
                        .put("lateFeeCents", c.lngOrNull("late_fee_cents") ?: JSONObject.NULL)
                        .put("createdAt", c.lng("created_at"))
                        .put("updatedAt", c.lng("updated_at"))
                )
            }
        }
        return array
    }

    private fun exportPurchases(): JSONArray {
        val array = JSONArray()
        helper.readableDatabase.rawQuery("SELECT * FROM purchases ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                array.put(
                    JSONObject()
                        .put("id", c.lng("id"))
                        .put("cardId", c.lng("card_id"))
                        .put("description", c.str("description"))
                        .put("purchaseDate", c.str("purchase_date"))
                        .put("totalCents", c.lng("total_cents"))
                        .put("isMsi", c.lng("is_msi") == 1L)
                        .put("months", c.lng("months"))
                        .put("notes", c.str("notes"))
                        .put("createdAt", c.lng("created_at"))
                        .put("updatedAt", c.lng("updated_at"))
                )
            }
        }
        return array
    }

    private fun exportInstallments(): JSONArray {
        val array = JSONArray()
        helper.readableDatabase.rawQuery("SELECT * FROM installments ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                array.put(
                    JSONObject()
                        .put("id", c.lng("id"))
                        .put("purchaseId", c.lng("purchase_id"))
                        .put("cardId", c.lng("card_id"))
                        .put("number", c.lng("number"))
                        .put("dueDate", c.str("due_date"))
                        .put("amountCents", c.lng("amount_cents"))
                        .put("openingPaidCents", c.lng("opening_paid_cents"))
                        .put("paidCents", c.lng("paid_cents"))
                )
            }
        }
        return array
    }

    private fun exportCardPayments(): JSONArray {
        val array = JSONArray()
        helper.readableDatabase.rawQuery("SELECT * FROM card_payments ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                array.put(
                    JSONObject()
                        .put("id", c.lng("id"))
                        .put("cardId", c.lng("card_id"))
                        .put("amountCents", c.lng("amount_cents"))
                        .put("paymentDate", c.str("payment_date"))
                        .put("note", c.str("note"))
                        .put("createdAt", c.lng("created_at"))
                )
            }
        }
        return array
    }

    private fun exportLoans(): JSONArray {
        val array = JSONArray()
        helper.readableDatabase.rawQuery("SELECT * FROM loans ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                array.put(
                    JSONObject()
                        .put("id", c.lng("id"))
                        .put("direction", c.str("direction"))
                        .put("counterparty", c.str("counterparty"))
                        .put("description", c.str("description"))
                        .put("principalCents", c.lng("principal_cents"))
                        .put("firstPaymentDate", c.str("first_payment_date"))
                        .put("installmentsCount", c.lng("installments_count"))
                        .put("frequency", c.str("frequency"))
                        .put("installmentCents", c.lng("installment_cents"))
                        .put("notes", c.str("notes"))
                        .put("createdAt", c.lng("created_at"))
                        .put("updatedAt", c.lng("updated_at"))
                )
            }
        }
        return array
    }

    private fun exportLoanInstallments(): JSONArray {
        val array = JSONArray()
        helper.readableDatabase.rawQuery("SELECT * FROM loan_installments ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                array.put(
                    JSONObject()
                        .put("id", c.lng("id"))
                        .put("loanId", c.lng("loan_id"))
                        .put("number", c.lng("number"))
                        .put("dueDate", c.str("due_date"))
                        .put("amountCents", c.lng("amount_cents"))
                        .put("openingPaidCents", c.lng("opening_paid_cents"))
                        .put("paidCents", c.lng("paid_cents"))
                )
            }
        }
        return array
    }

    private fun exportLoanPayments(): JSONArray {
        val array = JSONArray()
        helper.readableDatabase.rawQuery("SELECT * FROM loan_payments ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                array.put(
                    JSONObject()
                        .put("id", c.lng("id"))
                        .put("loanId", c.lng("loan_id"))
                        .put("amountCents", c.lng("amount_cents"))
                        .put("paymentDate", c.str("payment_date"))
                        .put("note", c.str("note"))
                        .put("createdAt", c.lng("created_at"))
                )
            }
        }
        return array
    }

    private fun exportIncomes(): JSONArray {
        val array = JSONArray()
        helper.readableDatabase.rawQuery("SELECT * FROM incomes ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                array.put(
                    JSONObject()
                        .put("id", c.lng("id"))
                        .put("name", c.str("name"))
                        .put("monthlyAmountCents", c.lng("monthly_amount_cents"))
                        .put("frequency", c.str("frequency"))
                        .put("nextPaymentDate", c.str("next_payment_date"))
                        .put("createdAt", c.lng("created_at"))
                        .put("updatedAt", c.lng("updated_at"))
                )
            }
        }
        return array
    }

    private fun exportRecurringExpenses(): JSONArray {
        val array = JSONArray()
        helper.readableDatabase.rawQuery("SELECT * FROM recurring_expenses ORDER BY id ASC", null).use { c ->
            while (c.moveToNext()) {
                array.put(
                    JSONObject()
                        .put("id", c.lng("id"))
                        .put("name", c.str("name"))
                        .put("amountCents", c.lng("amount_cents"))
                        .put("paymentDay", c.lng("payment_day"))
                        .put("notes", c.str("notes"))
                        .put("createdAt", c.lng("created_at"))
                        .put("updatedAt", c.lng("updated_at"))
                )
            }
        }
        return array
    }

    private fun settingsToJson(settings: AppSettings): JSONObject {
        return JSONObject()
            .put("notificationsEnabled", settings.notificationsEnabled)
            .put("cutDaysBefore", JSONArray(settings.cutDaysBefore.sorted()))
            .put("notifyOnCutDay", settings.notifyOnCutDay)
            .put("dueDaysBefore", JSONArray(settings.dueDaysBefore.sorted()))
            .put("notifyOnDueDay", settings.notifyOnDueDay)
            .put("notifyOverdue", settings.notifyOverdue)
            .put("reminderHour", settings.reminderHour)
            .put("bufferCents", settings.bufferCents)
            .put("horizonDays", settings.horizonDays)
            .put("themeMode", settings.themeMode.name)
            .put("palette", settings.palette.name)
    }

    @Throws(Exception::class)
    fun import(json: String): AppSettings {
        val root = runCatching { JSONObject(json) }.getOrElse {
            throw IllegalArgumentException("El archivo no contiene un respaldo JSON válido.")
        }
        if (root.optString("app") != "finanzas") {
            throw IllegalArgumentException("El archivo no es un respaldo de Finanzas.")
        }
        val version = root.optInt("version", -1)
        if (version !in 1..2) {
            throw IllegalArgumentException("La versión del respaldo no es compatible con esta app.")
        }

        val accounts = root.optJSONArray("accounts") ?: JSONArray()
        val cards = root.optJSONArray("cards") ?: JSONArray()
        val purchases = root.optJSONArray("purchases") ?: JSONArray()
        val installments = root.optJSONArray("installments") ?: JSONArray()
        val cardPayments = root.optJSONArray("cardPayments") ?: JSONArray()
        val loans = root.optJSONArray("loans") ?: JSONArray()
        val loanInstallments = root.optJSONArray("loanInstallments") ?: JSONArray()
        val loanPayments = root.optJSONArray("loanPayments") ?: JSONArray()
        val incomes = root.optJSONArray("incomes") ?: JSONArray()
        val recurringExpenses = root.optJSONArray("recurringExpenses") ?: JSONArray()
        val settingsObject = root.optJSONObject("settings")
        val settings = parseSettings(settingsObject)

        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.delete("installments", null, null)
            db.delete("purchases", null, null)
            db.delete("card_payments", null, null)
            db.delete("cards", null, null)
            db.delete("loan_installments", null, null)
            db.delete("loan_payments", null, null)
            db.delete("loans", null, null)
            db.delete("accounts", null, null)
            db.delete("incomes", null, null)
            db.delete("recurring_expenses", null, null)
            db.delete("snapshots", null, null)

            for (i in 0 until accounts.length()) {
                val o = accounts.getJSONObject(i)
                val values = ContentValues().apply {
                    put("id", o.reqLong("id"))
                    put("name", o.reqString("name"))
                    put("institution", o.optString("institution", "Otra"))
                    put("type", AccountType.valueOf(o.reqString("type")).name)
                    put("balance_cents", o.reqLong("balanceCents"))
                    put("has_yield", if (o.optBoolean("hasYield", false)) 1 else 0)
                    put("annual_rate_bps", o.optLong("annualRateBps", 0L))
                    put("last_accrual_date", o.reqString("lastAccrualDate"))
                    put("created_at", o.optLong("createdAt", System.currentTimeMillis()))
                    put("updated_at", o.optLong("updatedAt", System.currentTimeMillis()))
                }
                db.insertOrThrow("accounts", null, values)
            }

            for (i in 0 until cards.length()) {
                val o = cards.getJSONObject(i)
                val values = ContentValues().apply {
                    put("id", o.reqLong("id"))
                    put("name", o.reqString("name"))
                    put("issuer", o.optString("issuer", "Otra"))
                    put("cut_day", o.reqLong("cutDay"))
                    put("due_day", o.reqLong("dueDay"))
                    o.nullableLong("creditLimitCents")?.let { put("credit_limit_cents", it) }
                        ?: putNull("credit_limit_cents")
                    o.nullableLong("annualRateBps")?.let { put("annual_rate_bps", it) }
                        ?: putNull("annual_rate_bps")
                    o.nullableLong("lateFeeCents")?.let { put("late_fee_cents", it) }
                        ?: putNull("late_fee_cents")
                    put("created_at", o.optLong("createdAt", System.currentTimeMillis()))
                    put("updated_at", o.optLong("updatedAt", System.currentTimeMillis()))
                }
                db.insertOrThrow("cards", null, values)
            }

            for (i in 0 until purchases.length()) {
                val o = purchases.getJSONObject(i)
                val values = ContentValues().apply {
                    put("id", o.reqLong("id"))
                    put("card_id", o.reqLong("cardId"))
                    put("description", o.reqString("description"))
                    put("purchase_date", o.reqString("purchaseDate"))
                    put("total_cents", o.reqLong("totalCents"))
                    put("is_msi", if (o.optBoolean("isMsi", false)) 1 else 0)
                    put("months", o.optLong("months", 1L))
                    put("notes", o.optString("notes", ""))
                    put("created_at", o.optLong("createdAt", System.currentTimeMillis()))
                    put("updated_at", o.optLong("updatedAt", System.currentTimeMillis()))
                }
                db.insertOrThrow("purchases", null, values)
            }

            for (i in 0 until installments.length()) {
                val o = installments.getJSONObject(i)
                val values = ContentValues().apply {
                    put("id", o.reqLong("id"))
                    put("purchase_id", o.reqLong("purchaseId"))
                    put("card_id", o.reqLong("cardId"))
                    put("number", o.reqLong("number"))
                    put("due_date", o.reqString("dueDate"))
                    put("amount_cents", o.reqLong("amountCents"))
                    put("opening_paid_cents", o.optLong("openingPaidCents", 0L))
                    put("paid_cents", 0L)
                }
                db.insertOrThrow("installments", null, values)
            }

            for (i in 0 until cardPayments.length()) {
                val o = cardPayments.getJSONObject(i)
                val values = ContentValues().apply {
                    put("id", o.reqLong("id"))
                    put("card_id", o.reqLong("cardId"))
                    put("amount_cents", o.reqLong("amountCents"))
                    put("payment_date", o.reqString("paymentDate"))
                    put("note", o.optString("note", ""))
                    put("created_at", o.optLong("createdAt", System.currentTimeMillis()))
                }
                db.insertOrThrow("card_payments", null, values)
            }

            for (i in 0 until loans.length()) {
                val o = loans.getJSONObject(i)
                val values = ContentValues().apply {
                    put("id", o.reqLong("id"))
                    put("direction", LoanDirection.valueOf(o.reqString("direction")).name)
                    put("counterparty", o.reqString("counterparty"))
                    put("description", o.optString("description", ""))
                    put("principal_cents", o.reqLong("principalCents"))
                    put("first_payment_date", o.reqString("firstPaymentDate"))
                    put("installments_count", o.reqLong("installmentsCount"))
                    put("frequency", LoanFrequency.valueOf(o.reqString("frequency")).name)
                    put("installment_cents", o.optLong("installmentCents", 0L))
                    put("notes", o.optString("notes", ""))
                    put("created_at", o.optLong("createdAt", System.currentTimeMillis()))
                    put("updated_at", o.optLong("updatedAt", System.currentTimeMillis()))
                }
                db.insertOrThrow("loans", null, values)
            }

            for (i in 0 until loanInstallments.length()) {
                val o = loanInstallments.getJSONObject(i)
                val values = ContentValues().apply {
                    put("id", o.reqLong("id"))
                    put("loan_id", o.reqLong("loanId"))
                    put("number", o.reqLong("number"))
                    put("due_date", o.reqString("dueDate"))
                    put("amount_cents", o.reqLong("amountCents"))
                    put("opening_paid_cents", o.optLong("openingPaidCents", 0L))
                    put("paid_cents", 0L)
                }
                db.insertOrThrow("loan_installments", null, values)
            }

            for (i in 0 until loanPayments.length()) {
                val o = loanPayments.getJSONObject(i)
                val values = ContentValues().apply {
                    put("id", o.reqLong("id"))
                    put("loan_id", o.reqLong("loanId"))
                    put("amount_cents", o.reqLong("amountCents"))
                    put("payment_date", o.reqString("paymentDate"))
                    put("note", o.optString("note", ""))
                    put("created_at", o.optLong("createdAt", System.currentTimeMillis()))
                }
                db.insertOrThrow("loan_payments", null, values)
            }

            for (i in 0 until incomes.length()) {
                val o = incomes.getJSONObject(i)
                val values = ContentValues().apply {
                    put("id", o.reqLong("id"))
                    put("name", o.reqString("name"))
                    put("monthly_amount_cents", o.reqLong("monthlyAmountCents"))
                    put("frequency", IncomeFrequency.valueOf(o.reqString("frequency")).name)
                    put("next_payment_date", o.reqString("nextPaymentDate"))
                    put("created_at", o.optLong("createdAt", System.currentTimeMillis()))
                    put("updated_at", o.optLong("updatedAt", System.currentTimeMillis()))
                }
                db.insertOrThrow("incomes", null, values)
            }

            for (i in 0 until recurringExpenses.length()) {
                val o = recurringExpenses.getJSONObject(i)
                val values = ContentValues().apply {
                    put("id", o.reqLong("id"))
                    put("name", o.reqString("name"))
                    put("amount_cents", o.reqLong("amountCents"))
                    put("payment_day", o.reqLong("paymentDay"))
                    put("notes", o.optString("notes", ""))
                    put("created_at", o.optLong("createdAt", System.currentTimeMillis()))
                    put("updated_at", o.optLong("updatedAt", System.currentTimeMillis()))
                }
                db.insertOrThrow("recurring_expenses", null, values)
            }

            // Respaldos v1: si tenían un "próximo ingreso" recurrente, lo convertimos en ingreso.
            if (version == 1 && incomes.length() == 0 && settingsObject != null) {
                val legacyDate = settingsObject.nullableString("nextIncomeDate")
                val legacyCents = settingsObject.nullableLong("nextIncomeCents")
                val legacyRecurrence = settingsObject.optString("nextIncomeRecurrence", "NONE")
                if (legacyDate != null && legacyCents != null && legacyCents > 0L &&
                    (legacyRecurrence == "MONTHLY" || legacyRecurrence == "BIWEEKLY")
                ) {
                    val frequency = if (legacyRecurrence == "MONTHLY") IncomeFrequency.MONTHLY else IncomeFrequency.BIWEEKLY
                    val monthlyTotal = if (frequency == IncomeFrequency.BIWEEKLY) legacyCents * 2 else legacyCents
                    val now = System.currentTimeMillis()
                    val values = ContentValues().apply {
                        put("name", "Sueldo")
                        put("monthly_amount_cents", monthlyTotal)
                        put("frequency", frequency.name)
                        put("next_payment_date", legacyDate)
                        put("created_at", now)
                        put("updated_at", now)
                    }
                    db.insertOrThrow("incomes", null, values)
                }
            }

            val cardIds = ArrayList<Long>()
            db.rawQuery("SELECT id FROM cards", null).use { c -> while (c.moveToNext()) cardIds.add(c.getLong(0)) }
            for (cardId in cardIds) replayCardPaid(db, cardId)

            val loanIds = ArrayList<Long>()
            db.rawQuery("SELECT id FROM loans", null).use { c -> while (c.moveToNext()) loanIds.add(c.getLong(0)) }
            for (loanId in loanIds) replayLoanPaid(db, loanId)

            db.setTransactionSuccessful()
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (e: Exception) {
            throw IllegalArgumentException("El respaldo está dañado o incompleto (${e.message ?: "formato inválido"}).")
        } finally {
            db.endTransaction()
        }
        return settings
    }

    private fun parseSettings(o: JSONObject?): AppSettings {
        if (o == null) return AppSettings()
        val defaults = AppSettings()
        return AppSettings(
            notificationsEnabled = o.optBoolean("notificationsEnabled", defaults.notificationsEnabled),
            cutDaysBefore = o.optJSONArray("cutDaysBefore")?.let { parseDays(it) } ?: defaults.cutDaysBefore,
            notifyOnCutDay = o.optBoolean("notifyOnCutDay", defaults.notifyOnCutDay),
            dueDaysBefore = o.optJSONArray("dueDaysBefore")?.let { parseDays(it) } ?: defaults.dueDaysBefore,
            notifyOnDueDay = o.optBoolean("notifyOnDueDay", defaults.notifyOnDueDay),
            notifyOverdue = o.optBoolean("notifyOverdue", defaults.notifyOverdue),
            reminderHour = o.optInt("reminderHour", defaults.reminderHour).coerceIn(0, 23),
            bufferCents = o.optLong("bufferCents", defaults.bufferCents).coerceAtLeast(0L),
            horizonDays = o.optInt("horizonDays", defaults.horizonDays).coerceIn(1, 365),
            themeMode = runCatching {
                ThemeMode.valueOf(o.optString("themeMode", ThemeMode.SYSTEM.name))
            }.getOrDefault(ThemeMode.SYSTEM),
            palette = runCatching {
                ThemePalette.valueOf(o.optString("palette", ThemePalette.FOREST.name))
            }.getOrDefault(ThemePalette.FOREST)
        )
    }

    private fun parseDays(array: JSONArray): Set<Int> {
        val result = LinkedHashSet<Int>()
        for (i in 0 until array.length()) {
            val day = array.optInt(i, -1)
            if (day in 1..31) result.add(day)
        }
        return result
    }

    private fun replayCardPaid(db: SQLiteDatabase, cardId: Long) {
        data class Inst(val id: Long, val amount: Long, var paid: Long)
        val list = ArrayList<Inst>()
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
                list.add(Inst(c.getLong(0), c.getLong(1), opening.coerceAtMost(c.getLong(1))))
            }
        }
        val payments = ArrayList<Long>()
        db.rawQuery(
            "SELECT amount_cents FROM card_payments WHERE card_id = ? ORDER BY payment_date ASC, created_at ASC, id ASC",
            arrayOf(cardId.toString())
        ).use { c -> while (c.moveToNext()) payments.add(c.getLong(0)) }
        for (payment in payments) {
            var remaining = payment
            for (inst in list) {
                if (remaining <= 0L) break
                val need = inst.amount - inst.paid
                if (need <= 0L) continue
                val take = minOf(need, remaining)
                inst.paid += take
                remaining -= take
            }
        }
        for (inst in list) {
            val values = ContentValues().apply { put("paid_cents", inst.paid) }
            db.update("installments", values, "id = ?", arrayOf(inst.id.toString()))
        }
    }

    private fun replayLoanPaid(db: SQLiteDatabase, loanId: Long) {
        data class Inst(val id: Long, val amount: Long, var paid: Long)
        val list = ArrayList<Inst>()
        db.rawQuery(
            "SELECT id, amount_cents, opening_paid_cents FROM loan_installments WHERE loan_id = ? ORDER BY due_date ASC, id ASC",
            arrayOf(loanId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val opening = c.getLong(2)
                list.add(Inst(c.getLong(0), c.getLong(1), opening.coerceAtMost(c.getLong(1))))
            }
        }
        val payments = ArrayList<Long>()
        db.rawQuery(
            "SELECT amount_cents FROM loan_payments WHERE loan_id = ? ORDER BY payment_date ASC, created_at ASC, id ASC",
            arrayOf(loanId.toString())
        ).use { c -> while (c.moveToNext()) payments.add(c.getLong(0)) }
        for (payment in payments) {
            var remaining = payment
            for (inst in list) {
                if (remaining <= 0L) break
                val need = inst.amount - inst.paid
                if (need <= 0L) continue
                val take = minOf(need, remaining)
                inst.paid += take
                remaining -= take
            }
        }
        for (inst in list) {
            val values = ContentValues().apply { put("paid_cents", inst.paid) }
            db.update("loan_installments", values, "id = ?", arrayOf(inst.id.toString()))
        }
    }
}

private fun Cursor.lng(column: String): Long = getLong(getColumnIndexOrThrow(column))
private fun Cursor.str(column: String): String = getString(getColumnIndexOrThrow(column)) ?: ""
private fun Cursor.lngOrNull(column: String): Long? {
    val index = getColumnIndexOrThrow(column)
    return if (isNull(index)) null else getLong(index)
}

private fun JSONObject.reqString(key: String): String {
    if (!has(key) || isNull(key)) throw IllegalArgumentException("Falta el campo '$key' en el respaldo.")
    return getString(key)
}

private fun JSONObject.reqLong(key: String): Long {
    if (!has(key) || isNull(key)) throw IllegalArgumentException("Falta el campo '$key' en el respaldo.")
    return getLong(key)
}

private fun JSONObject.nullableLong(key: String): Long? =
    if (!has(key) || isNull(key)) null else getLong(key)

private fun JSONObject.nullableString(key: String): String? =
    if (!has(key) || isNull(key)) null else getString(key)
