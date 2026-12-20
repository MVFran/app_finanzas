package com.personal.finanzas.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class FinanceDatabase(
    context: Context,
    databaseName: String = DATABASE_NAME
) : SQLiteOpenHelper(context, databaseName, null, DATABASE_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE accounts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                institution TEXT NOT NULL,
                type TEXT NOT NULL,
                balance_cents INTEGER NOT NULL,
                has_yield INTEGER NOT NULL DEFAULT 0,
                annual_rate_bps INTEGER NOT NULL DEFAULT 0,
                last_accrual_date TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE cards (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                issuer TEXT NOT NULL,
                cut_day INTEGER NOT NULL,
                due_day INTEGER NOT NULL,
                credit_limit_cents INTEGER,
                annual_rate_bps INTEGER,
                late_fee_cents INTEGER,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE purchases (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                card_id INTEGER NOT NULL REFERENCES cards(id) ON DELETE CASCADE,
                description TEXT NOT NULL,
                purchase_date TEXT NOT NULL,
                total_cents INTEGER NOT NULL,
                is_msi INTEGER NOT NULL DEFAULT 0,
                months INTEGER NOT NULL DEFAULT 1,
                notes TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_purchases_card ON purchases(card_id)")
        db.execSQL(
            """
            CREATE TABLE installments (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                purchase_id INTEGER NOT NULL REFERENCES purchases(id) ON DELETE CASCADE,
                card_id INTEGER NOT NULL REFERENCES cards(id) ON DELETE CASCADE,
                number INTEGER NOT NULL,
                due_date TEXT NOT NULL,
                amount_cents INTEGER NOT NULL,
                paid_cents INTEGER NOT NULL DEFAULT 0,
                opening_paid_cents INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_installments_card_due ON installments(card_id, due_date)")
        db.execSQL("CREATE INDEX idx_installments_purchase ON installments(purchase_id)")
        db.execSQL(
            """
            CREATE TABLE card_payments (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                card_id INTEGER NOT NULL REFERENCES cards(id) ON DELETE CASCADE,
                amount_cents INTEGER NOT NULL,
                payment_date TEXT NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_card_payments_card ON card_payments(card_id)")
        db.execSQL(
            """
            CREATE TABLE loans (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                direction TEXT NOT NULL,
                counterparty TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                principal_cents INTEGER NOT NULL,
                first_payment_date TEXT NOT NULL,
                installments_count INTEGER NOT NULL,
                frequency TEXT NOT NULL,
                installment_cents INTEGER NOT NULL,
                notes TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE loan_installments (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                loan_id INTEGER NOT NULL REFERENCES loans(id) ON DELETE CASCADE,
                number INTEGER NOT NULL,
                due_date TEXT NOT NULL,
                amount_cents INTEGER NOT NULL,
                paid_cents INTEGER NOT NULL DEFAULT 0,
                opening_paid_cents INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_loan_installments_loan_due ON loan_installments(loan_id, due_date)")
        db.execSQL(
            """
            CREATE TABLE loan_payments (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                loan_id INTEGER NOT NULL REFERENCES loans(id) ON DELETE CASCADE,
                amount_cents INTEGER NOT NULL,
                payment_date TEXT NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_loan_payments_loan ON loan_payments(loan_id)")
        db.execSQL(
            """
            CREATE TABLE incomes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                monthly_amount_cents INTEGER NOT NULL,
                frequency TEXT NOT NULL,
                next_payment_date TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE recurring_expenses (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                amount_cents INTEGER NOT NULL,
                payment_day INTEGER NOT NULL,
                notes TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE snapshots (
                date TEXT PRIMARY KEY,
                liquid_cents INTEGER NOT NULL,
                debt_cents INTEGER NOT NULL,
                receivable_cents INTEGER NOT NULL,
                net_cents INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE installments ADD COLUMN opening_paid_cents INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE loan_installments ADD COLUMN opening_paid_cents INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS incomes (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL,
                    monthly_amount_cents INTEGER NOT NULL,
                    frequency TEXT NOT NULL,
                    next_payment_date TEXT NOT NULL,
                    created_at INTEGER NOT NULL,
                    updated_at INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS recurring_expenses (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL,
                    amount_cents INTEGER NOT NULL,
                    payment_day INTEGER NOT NULL,
                    notes TEXT NOT NULL DEFAULT '',
                    created_at INTEGER NOT NULL,
                    updated_at INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }
    }

    companion object {
        private const val DATABASE_NAME = "finanzas.db"
        private const val DATABASE_VERSION = 2
    }
}
