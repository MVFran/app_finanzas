package com.personal.finanzas.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.finanzas.core.FinanceMath
import com.personal.finanzas.data.Loan
import com.personal.finanzas.data.LoanDirection
import com.personal.finanzas.data.LoanFrequency
import com.personal.finanzas.ui.components.DatePickerField
import com.personal.finanzas.ui.components.FinCard
import com.personal.finanzas.ui.components.FinChip
import com.personal.finanzas.ui.components.FinPrimaryButton
import com.personal.finanzas.ui.components.FinScaffold
import com.personal.finanzas.ui.components.FinTextField
import com.personal.finanzas.ui.components.FormError
import com.personal.finanzas.ui.components.FormLabel
import com.personal.finanzas.ui.components.InfoNote
import java.time.LocalDate

private val COUNT_PRESETS = listOf(1, 3, 6, 12, 24)

private fun defaultFirstDate(frequency: LoanFrequency, today: LocalDate): LocalDate = when (frequency) {
    LoanFrequency.ONCE, LoanFrequency.MONTHLY -> today.plusMonths(1)
    LoanFrequency.WEEKLY -> today.plusWeeks(1)
    LoanFrequency.BIWEEKLY -> today.plusDays(14)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoanFormScreen(
    direction: LoanDirection,
    existing: Loan?,
    existingAmounts: List<Long>,
    existingOpeningPaidCount: Int,
    hasPayments: Boolean,
    onBack: () -> Unit,
    onSave: (
        counterparty: String,
        description: String,
        principalCents: Long,
        firstPaymentDate: LocalDate,
        frequency: LoanFrequency,
        amounts: List<Long>,
        openingPaidCount: Int,
        notes: String
    ) -> Unit
) {
    val isEdit = existing != null
    val locked = isEdit && hasPayments
    val receivable = direction == LoanDirection.LENT
    val today = remember { LocalDate.now() }
    val initialCustomInstallment = remember {
        if (existing == null || existingAmounts.isEmpty()) {
            false
        } else {
            val defaults = FinanceMath.defaultInstallmentAmounts(existing.principalCents, existing.installmentsCount)
            existingAmounts != defaults
        }
    }

    var counterparty by remember { mutableStateOf(existing?.counterparty ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var principalText by remember {
        mutableStateOf(existing?.let { FinanceMath.formatMoneyPlain(it.principalCents) } ?: "")
    }
    var countText by remember { mutableStateOf(existing?.installmentsCount?.toString() ?: "1") }
    var paidCountText by remember {
        mutableStateOf(if (isEdit && existingOpeningPaidCount > 0) existingOpeningPaidCount.toString() else "0")
    }
    var frequency by remember { mutableStateOf(existing?.frequency ?: LoanFrequency.ONCE) }
    var firstDate by remember {
        mutableStateOf(
            existing?.let { runCatching { LocalDate.parse(it.firstPaymentDate) }.getOrNull() }
                ?: defaultFirstDate(existing?.frequency ?: LoanFrequency.ONCE, today)
        )
    }
    var firstDateTouched by remember { mutableStateOf(isEdit) }
    var installmentTouched by remember { mutableStateOf(initialCustomInstallment) }
    var installmentText by remember {
        mutableStateOf(
            if (initialCustomInstallment) {
                existing?.let { FinanceMath.formatMoneyPlain(it.installmentCents) } ?: ""
            } else {
                ""
            }
        )
    }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }

    var counterpartyError by remember { mutableStateOf<String?>(null) }
    var principalError by remember { mutableStateOf<String?>(null) }
    var countError by remember { mutableStateOf<String?>(null) }
    var paidCountError by remember { mutableStateOf<String?>(null) }
    var installmentError by remember { mutableStateOf<String?>(null) }

    val principalCents = FinanceMath.parseMoneyToCents(principalText)
    val parsedCount = countText.trim().toIntOrNull()
    val validCount = parsedCount?.takeIf { it in 1..120 }
    val defaultAmounts = if (principalCents != null && principalCents > 0L && validCount != null) {
        FinanceMath.defaultInstallmentAmounts(principalCents, validCount)
    } else {
        emptyList()
    }
    val suggestedInstallmentText = if (defaultAmounts.isNotEmpty()) FinanceMath.formatMoneyPlain(defaultAmounts.first()) else ""
    val shownInstallmentText = if (installmentTouched) installmentText else suggestedInstallmentText
    val effectiveFrequency = if (validCount == 1) LoanFrequency.ONCE else frequency
    val parsedPaidCount = paidCountText.trim().toIntOrNull()
    val validPaidCount = if (validCount != null && parsedPaidCount != null && parsedPaidCount in 0..validCount) {
        parsedPaidCount
    } else {
        null
    }
    val previewPaidCount = if (validPaidCount != null && validCount != null) {
        validPaidCount.coerceIn(0, validCount)
    } else {
        0
    }

    fun suggestedFirstDate(forFrequency: LoanFrequency, paidCount: Int): LocalDate {
        if (paidCount <= 0) return defaultFirstDate(forFrequency, today)
        val previous = (paidCount - 1).coerceAtLeast(0).toLong()
        return when (forFrequency) {
            LoanFrequency.ONCE, LoanFrequency.MONTHLY -> today.minusMonths(previous)
            LoanFrequency.WEEKLY -> today.minusWeeks(previous)
            LoanFrequency.BIWEEKLY -> today.minusDays(14L * previous)
        }
    }

    fun refreshSuggestedDate() {
        if (firstDateTouched) return
        // Leer directo de los estados: los valores calculados en la composición anterior
        // todavía no reflejan los cambios hechos dentro de este mismo evento.
        val count = countText.trim().toIntOrNull()?.takeIf { it in 1..120 } ?: 1
        val freq = if (count == 1) LoanFrequency.ONCE else frequency
        val paid = (paidCountText.trim().toIntOrNull() ?: 0).coerceIn(0, count)
        firstDate = suggestedFirstDate(freq, paid)
    }

    fun applyCount(newValue: String) {
        if (locked) return
        countText = newValue
        countError = null
        paidCountError = null
        val parsed = newValue.toIntOrNull()
        if (parsed == 1) {
            frequency = LoanFrequency.ONCE
        } else if (parsed != null && parsed > 1 && frequency == LoanFrequency.ONCE) {
            frequency = LoanFrequency.MONTHLY
        }
        if (parsed != null) {
            val paid = paidCountText.toIntOrNull()
            if (paid != null && paid > parsed) paidCountText = parsed.toString()
        }
        refreshSuggestedDate()
    }

    fun applyFrequency(newFrequency: LoanFrequency) {
        if (locked) return
        frequency = newFrequency
        refreshSuggestedDate()
    }

    fun applyPaidCount(newValue: String) {
        if (locked) return
        paidCountText = newValue
        paidCountError = null
        refreshSuggestedDate()
    }

    fun buildAmounts(): List<Long>? {
        val count = validCount ?: return null
        val principal = principalCents?.takeIf { it > 0L } ?: return null
        return if (installmentTouched) {
            val perPayment = FinanceMath.parseMoneyToCents(installmentText)?.takeIf { it > 0L } ?: return null
            List(count) { perPayment }
        } else {
            FinanceMath.defaultInstallmentAmounts(principal, count)
        }
    }

    fun save() {
        counterpartyError = if (counterparty.trim().isEmpty()) {
            if (receivable) "Escribe quién te debe." else "Escribe a quién le debes."
        } else {
            null
        }
        principalError = if (principalCents == null || principalCents <= 0L) {
            "Ingresa un monto original mayor a 0."
        } else {
            null
        }
        countError = if (validCount == null) "Ingresa entre 1 y 120 pagos." else null
        paidCountError = if (validCount != null && validPaidCount == null) {
            "Ingresa cuántos pagos ya realizaste (de 0 a $validCount)."
        } else {
            null
        }
        installmentError = if (installmentTouched) {
            val perPayment = FinanceMath.parseMoneyToCents(installmentText)
            if (perPayment == null || perPayment <= 0L) "Ingresa un monto por pago mayor a 0." else null
        } else {
            null
        }
        val amounts = buildAmounts()
        if (amounts != null && counterpartyError == null && principalError == null && countError == null &&
            paidCountError == null && installmentError == null
        ) {
            onSave(
                counterparty.trim(),
                description.trim(),
                principalCents ?: 0L,
                firstDate,
                effectiveFrequency,
                amounts,
                previewPaidCount,
                notes.trim()
            )
        }
    }

    val previewAmounts = buildAmounts()
    val previewTotal = previewAmounts?.sum()
    val previewDates = if (previewAmounts != null) {
        FinanceMath.scheduleForLoan(firstDate, previewAmounts.size, effectiveFrequency)
    } else {
        emptyList()
    }
    val previewPaidAmount = previewAmounts?.take(previewPaidCount)?.sum() ?: 0L
    val previewPendingCount = (previewAmounts?.size ?: 0) - previewPaidCount
    val previewPendingAmount = (previewTotal ?: 0L) - previewPaidAmount

    val title = when {
        isEdit && receivable -> "Editar préstamo por cobrar"
        isEdit -> "Editar préstamo"
        receivable -> "Dinero que presté"
        else -> "Préstamo que debo"
    }

    FinScaffold(title = title, onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (locked) {
                InfoNote("Este préstamo ya tiene pagos registrados. Para editarlo, elimina primero los pagos desde el detalle.")
            }

            FinTextField(
                value = counterparty,
                onValueChange = { counterparty = it; counterpartyError = null },
                label = if (receivable) "¿Quién te debe?" else "¿A quién le debes?",
                placeholder = if (receivable) "Ej. Carlos, Andrea" else "Ej. BBVA, Mamá, Juan",
                isError = counterpartyError != null,
                supportingText = counterpartyError,
                enabled = !locked
            )

            FinTextField(
                value = description,
                onValueChange = { description = it },
                label = "Descripción (opcional)",
                placeholder = if (receivable) "Ej. Préstamo para un auto" else "Ej. Préstamo personal a 12 meses",
                enabled = !locked
            )

            FinTextField(
                value = principalText,
                onValueChange = { principalText = it; principalError = null; installmentError = null },
                label = if (receivable) "Monto original que prestaste" else "Monto original del préstamo",
                prefix = "$",
                placeholder = "0.00",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = principalError != null,
                supportingText = principalError ?: if (receivable) "Lo que entregaste a esa persona." else "Lo que recibiste prestado.",
                enabled = !locked
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FinTextField(
                    value = countText,
                    onValueChange = { input -> applyCount(input.filter { it.isDigit() }.take(3)) },
                    label = "Número de pagos",
                    placeholder = "1",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = countError != null,
                    supportingText = countError ?: "Usa 1 si es un pago único.",
                    enabled = !locked
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    COUNT_PRESETS.forEach { preset ->
                        FinChip(
                            text = if (preset == 1) "1 pago" else "$preset pagos",
                            selected = parsedCount == preset,
                            onClick = { applyCount(preset.toString()) }
                        )
                    }
                }
            }

            FinTextField(
                value = paidCountText,
                onValueChange = { input -> applyPaidCount(input.filter { it.isDigit() }.take(3)) },
                label = "Pagos ya realizados",
                suffix = "de ${validCount ?: "…"}",
                placeholder = "0",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = paidCountError != null,
                supportingText = paidCountError
                    ?: "Si ya llevas 5 pagos de 14, escribe 5. Los pagos ya hechos cuentan como pagados y no necesitas registrarlos en el historial.",
                enabled = !locked
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FormLabel("Frecuencia de pago")
                if (validCount == 1) {
                    FinChip(text = "Pago único", selected = true, onClick = {})
                    Text(
                        text = "Con un solo pago, la fecha de pago es la fecha de vencimiento.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(LoanFrequency.WEEKLY, LoanFrequency.BIWEEKLY, LoanFrequency.MONTHLY).forEach { option ->
                            FinChip(
                                text = option.label,
                                selected = effectiveFrequency == option,
                                onClick = { applyFrequency(option) }
                            )
                        }
                    }
                }
            }

            DatePickerField(
                label = when {
                    previewPaidCount > 0 -> if (validCount == 1) "Fecha del pago" else "Primer pago original"
                    validCount == 1 -> "Fecha de pago"
                    else -> "Primer pago"
                },
                date = firstDate,
                onDateChange = {
                    firstDateTouched = true
                    firstDate = it
                },
                helper = if (previewPaidCount > 0 && !firstDateTouched) {
                    "La fecha se sugiere según los pagos ya realizados para que el próximo pago caiga donde corresponde. Puedes cambiarla."
                } else {
                    null
                }
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FinTextField(
                    value = shownInstallmentText,
                    onValueChange = { input ->
                        if (!locked) {
                            installmentTouched = true
                            installmentText = input
                            installmentError = null
                        }
                    },
                    label = "Monto por pago",
                    prefix = "$",
                    placeholder = "0.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = installmentError != null,
                    supportingText = installmentError ?: if (installmentTouched) {
                        "Se usará este mismo monto en los $validCount pagos."
                    } else {
                        "Sugerido: monto original ÷ pagos. Cámbialo si tu préstamo tiene intereses."
                    },
                    enabled = !locked
                )
                if (installmentTouched && defaultAmounts.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            installmentTouched = false
                            installmentText = ""
                            installmentError = null
                        },
                        enabled = !locked,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Text("Usar monto sugerido (${suggestedInstallmentText})")
                    }
                }
            }

            if (previewAmounts != null && previewTotal != null && previewDates.isNotEmpty()) {
                FinCard(
                    containerColor = if (receivable) com.personal.finanzas.ui.theme.FinTheme.colors.receivableContainer else MaterialTheme.colorScheme.primaryContainer,
                    borderColor = if (receivable) com.personal.finanzas.ui.theme.FinTheme.colors.receivableContainer else MaterialTheme.colorScheme.primaryContainer,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    val contentColor = if (receivable) {
                        com.personal.finanzas.ui.theme.FinTheme.colors.onReceivableContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                    Text(
                        text = if (receivable) "Así te pagarán" else "Así pagarás",
                        style = MaterialTheme.typography.titleSmall,
                        color = contentColor
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${if (receivable) "Total a cobrar" else "Total a pagar"}: ${FinanceMath.formatMoney(previewTotal)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor
                    )
                    Spacer(Modifier.height(3.dp))
                    if (previewPaidCount > 0) {
                        Text(
                            text = if (previewPendingCount <= 0) {
                                "$previewPaidCount pagos ya realizados · préstamo liquidado"
                            } else {
                                "$previewPaidCount pagos ya realizados · quedan $previewPendingCount"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentColor
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Pagado: ${FinanceMath.formatMoney(previewPaidAmount)} · " +
                                "Pendiente: ${FinanceMath.formatMoney(previewPendingAmount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.82f)
                        )
                        if (previewPendingCount > 0 && previewDates.size > previewPaidCount) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Próximo pago: ${FinanceMath.formatDayMonthYear(previewDates[previewPaidCount])} · " +
                                    "Último: ${FinanceMath.formatDayMonthYear(previewDates.last())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.82f)
                            )
                        }
                    } else {
                        Text(
                            text = if (previewDates.size == 1) {
                                "Pago único el ${FinanceMath.formatDayMonthYear(previewDates.first())}"
                            } else {
                                "${previewDates.size} pagos · primero ${FinanceMath.formatDayMonthYear(previewDates.first())} · " +
                                    "último ${FinanceMath.formatDayMonthYear(previewDates.last())}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.82f)
                        )
                    }
                    if (previewTotal != principalCents) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Monto original ${FinanceMath.formatMoney(principalCents ?: 0L)} · " +
                                "diferencia ${FinanceMath.formatMoney(previewTotal - (principalCents ?: 0L))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.82f)
                        )
                    }
                }
            }

            FinTextField(
                value = notes,
                onValueChange = { notes = it },
                label = "Notas (opcional)",
                placeholder = "Ej. Sin intereses, acordado con la familia",
                singleLine = false,
                minLines = 2,
                enabled = !locked
            )

            InfoNote(
                text = if (receivable) {
                    "Lo que te deben se muestra en «Por cobrar» y no se suma a tu dinero disponible. Sí cuenta en tu patrimonio neto."
                } else {
                    "Los pagos pendientes se descuentan de tu dinero disponible y de tu gasto seguro."
                }
            )

            if (!locked) {
                FormError(counterpartyError ?: principalError ?: countError ?: paidCountError ?: installmentError)
                Spacer(Modifier.height(2.dp))
                FinPrimaryButton(
                    text = if (isEdit) "Guardar cambios" else "Guardar préstamo",
                    onClick = { save() },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
