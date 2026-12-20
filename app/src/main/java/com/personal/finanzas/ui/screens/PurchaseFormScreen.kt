package com.personal.finanzas.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.finanzas.core.FinanceMath
import com.personal.finanzas.data.CardView
import com.personal.finanzas.data.PurchaseView
import com.personal.finanzas.ui.components.DatePickerField
import com.personal.finanzas.ui.components.FinCard
import com.personal.finanzas.ui.components.FinChip
import com.personal.finanzas.ui.components.FinPrimaryButton
import com.personal.finanzas.ui.components.FinScaffold
import com.personal.finanzas.ui.components.FinSegmented
import com.personal.finanzas.ui.components.FinSwitchRow
import com.personal.finanzas.ui.components.FinTextField
import com.personal.finanzas.ui.components.FormError
import com.personal.finanzas.ui.components.FormLabel
import com.personal.finanzas.ui.components.InfoNote
import java.time.LocalDate

private val MSI_PRESETS = listOf(3, 6, 9, 12, 18, 24)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PurchaseFormScreen(
    card: CardView,
    existing: PurchaseView?,
    onBack: () -> Unit,
    onSave: (
        description: String,
        purchaseDate: LocalDate,
        totalCents: Long,
        isMsi: Boolean,
        months: Int,
        openingPaidCount: Int,
        notes: String
    ) -> Unit
) {
    val purchase = existing?.purchase
    val isEdit = purchase != null
    val locked = existing?.hasAppliedPayments == true
    val today = remember { LocalDate.now() }

    var description by remember { mutableStateOf(purchase?.description ?: "") }
    var amountText by remember { mutableStateOf(purchase?.let { FinanceMath.formatMoneyPlain(it.totalCents) } ?: "") }
    var purchaseDate by remember {
        mutableStateOf(
            purchase?.let { runCatching { LocalDate.parse(it.purchaseDate) }.getOrNull() } ?: today
        )
    }
    var dateTouched by remember { mutableStateOf(isEdit || purchase != null) }
    var isMsi by remember { mutableStateOf(purchase?.isMsi ?: false) }
    var monthsText by remember { mutableStateOf(if (purchase?.isMsi == true) purchase.months.toString() else "12") }

    val initialOpening = existing?.openingPaidCount ?: 0
    var alreadyPaidMsi by remember { mutableStateOf(purchase?.isMsi == true && initialOpening > 0) }
    var paidMonthsText by remember {
        mutableStateOf(if (purchase?.isMsi == true && initialOpening > 0) initialOpening.toString() else "1")
    }
    var contadoPaid by remember { mutableStateOf(purchase?.isMsi == false && initialOpening > 0) }

    var notes by remember { mutableStateOf(purchase?.notes ?: "") }

    var descriptionError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var monthsError by remember { mutableStateOf<String?>(null) }
    var paidMonthsError by remember { mutableStateOf<String?>(null) }

    val amountCents = FinanceMath.parseMoneyToCents(amountText)
    val months = monthsText.trim().toIntOrNull()
    val validMonths = if (isMsi) months?.takeIf { it in 2..60 } else 1
    val effectiveMonths = validMonths ?: 1
    val parsedPaidMonths = paidMonthsText.trim().toIntOrNull()
    val openingPaidCount: Int = when {
        !isMsi -> if (contadoPaid) 1 else 0
        alreadyPaidMsi && validMonths != null && parsedPaidMonths != null && parsedPaidMonths in 1..validMonths -> parsedPaidMonths
        else -> 0
    }

    fun suggestDateForPaidMonths(paidMonths: Int) {
        if (!dateTouched && isMsi) {
            purchaseDate = if (paidMonths <= 0) today else today.minusMonths(paidMonths.toLong())
        }
    }

    fun save() {
        descriptionError = if (description.trim().isEmpty()) "Describe la compra, por ejemplo «Supermercado»." else null
        amountError = if (amountCents == null || amountCents <= 0L) "Ingresa un monto mayor a 0, por ejemplo 1250.50." else null
        monthsError = if (isMsi && validMonths == null) "Ingresa entre 2 y 60 meses." else null
        paidMonthsError = if (isMsi && alreadyPaidMsi &&
            (parsedPaidMonths == null || validMonths == null || parsedPaidMonths !in 1..validMonths)
        ) {
            "Ingresa cuántas mensualidades ya pagaste (de 1 a ${validMonths ?: 60})."
        } else {
            null
        }
        if (descriptionError == null && amountError == null && monthsError == null && paidMonthsError == null) {
            onSave(
                description.trim(),
                purchaseDate,
                amountCents ?: 0L,
                isMsi,
                if (isMsi) validMonths ?: 1 else 1,
                if (isMsi) openingPaidCount else if (contadoPaid) 1 else 0,
                notes.trim()
            )
        }
    }

    FinScaffold(
        title = if (isEdit) "Editar compra" else "Nueva compra",
        onBack = onBack
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            FinCard(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(card.card.name, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Corte día ${card.card.cutDay} · Límite de pago día ${card.card.dueDay}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (locked) {
                InfoNote("Esta compra ya tiene pagos aplicados desde el historial. Para modificarla, elimina primero esos pagos desde el detalle de la tarjeta.")
            }

            FinTextField(
                value = description,
                onValueChange = { description = it; descriptionError = null },
                label = "Descripción",
                placeholder = "Ej. Supermercado, laptop, regalo",
                isError = descriptionError != null,
                supportingText = descriptionError,
                enabled = !locked
            )

            FinTextField(
                value = amountText,
                onValueChange = { amountText = it; amountError = null },
                label = "Monto total de la compra",
                prefix = "$",
                placeholder = "0.00",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = amountError != null,
                supportingText = amountError ?: "Lo que costó la compra en total.",
                enabled = !locked
            )

            DatePickerField(
                label = "Fecha de la compra",
                date = purchaseDate,
                onDateChange = {
                    dateTouched = true
                    purchaseDate = it
                },
                maxDate = today,
                helper = if (isMsi && !dateTouched) {
                    "La fecha se sugiere según las mensualidades ya pagadas para que el próximo pago caiga donde corresponde. Puedes cambiarla."
                } else {
                    "La fecha define el corte al que pertenece la compra."
                }
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FormLabel("¿Cómo la pagaste?")
                FinSegmented(
                    options = listOf("Contado", "Meses sin intereses"),
                    selectedIndex = if (isMsi) 1 else 0,
                    onSelect = { index ->
                        if (!locked) {
                            isMsi = index == 1
                            monthsError = null
                            paidMonthsError = null
                        }
                    }
                )
            }

            if (isMsi) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FormLabel("Número de mensualidades")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MSI_PRESETS.forEach { preset ->
                            FinChip(
                                text = "$preset meses",
                                selected = monthsText.trim().toIntOrNull() == preset,
                                onClick = {
                                    if (!locked) {
                                        monthsText = preset.toString()
                                        monthsError = null
                                        if (alreadyPaidMsi) {
                                            val paid = paidMonthsText.trim().toIntOrNull()
                                            if (paid != null && paid > preset) paidMonthsText = preset.toString()
                                        }
                                    }
                                }
                            )
                        }
                    }
                    FinTextField(
                        value = monthsText,
                        onValueChange = { input ->
                            monthsText = input.filter { it.isDigit() }.take(2)
                            monthsError = null
                            if (alreadyPaidMsi) {
                                val newMonths = monthsText.toIntOrNull()
                                val paid = paidMonthsText.trim().toIntOrNull()
                                if (newMonths != null && newMonths in 2..60) {
                                    if (paid != null && paid > newMonths) paidMonthsText = newMonths.toString()
                                    suggestDateForPaidMonths(paidMonthsText.toIntOrNull() ?: 0)
                                }
                            }
                        },
                        label = "Meses (2 a 60)",
                        placeholder = "12",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = monthsError != null,
                        supportingText = monthsError ?: "El monto total se reparte en pagos mensuales iguales.",
                        enabled = !locked
                    )
                }

                FinCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    FinSwitchRow(
                        title = "Ya pagué algunas mensualidades",
                        subtitle = "Actívalo si esta compra ya se empezó a pagar antes de registrarla.",
                        checked = alreadyPaidMsi,
                        onCheckedChange = { checked ->
                            if (!locked) {
                                alreadyPaidMsi = checked
                                paidMonthsError = null
                                if (checked) {
                                    val parsed = paidMonthsText.trim().toIntOrNull()
                                    if (parsed == null || parsed <= 0) paidMonthsText = "1"
                                    suggestDateForPaidMonths(paidMonthsText.trim().toIntOrNull() ?: 1)
                                } else {
                                    suggestDateForPaidMonths(0)
                                }
                            }
                        }
                    )
                    if (alreadyPaidMsi) {
                        Spacer(Modifier.height(4.dp))
                        FinTextField(
                            value = paidMonthsText,
                            onValueChange = { input ->
                                if (!locked) {
                                    paidMonthsText = input.filter { it.isDigit() }.take(2)
                                    paidMonthsError = null
                                    suggestDateForPaidMonths(paidMonthsText.trim().toIntOrNull() ?: 0)
                                }
                            },
                            label = "Mensualidades ya pagadas",
                            suffix = "de ${validMonths ?: "…"}",
                            placeholder = "0",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = paidMonthsError != null,
                            supportingText = paidMonthsError
                                ?: "Ejemplo: compraste a 14 meses y ya pagaste 5; escribe 5 y quedarán 9.",
                            enabled = !locked
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
            } else {
                FinCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    FinSwitchRow(
                        title = "Esta compra ya está pagada",
                        subtitle = "Si la marcas, quedará como historial y no sumará deuda.",
                        checked = contadoPaid,
                        onCheckedChange = { checked ->
                            if (!locked) contadoPaid = checked
                        }
                    )
                }
            }

            val previewAmount = amountCents?.takeIf { it > 0L }
            val previewMonths = if (isMsi) validMonths else 1
            if (previewAmount != null && previewMonths != null) {
                val dueDates = FinanceMath.purchaseDueDates(purchaseDate, previewMonths, card.card.cutDay, card.card.dueDay)
                val installments = FinanceMath.defaultInstallmentAmounts(previewAmount, previewMonths)
                val previewPaid = if (isMsi) {
                    openingPaidCount.coerceIn(0, previewMonths)
                } else {
                    if (contadoPaid) 1 else 0
                }
                val remainingCount = previewMonths - previewPaid
                val remainingAmount = installments.drop(previewPaid).sum()
                FinCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    borderColor = MaterialTheme.colorScheme.primaryContainer,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    val contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    Text(
                        text = when {
                            previewPaid > 0 && remainingCount > 0 -> "Compra ya iniciada"
                            remainingCount == 0 -> "Compra pagada"
                            else -> "Así se repartirá tu compra"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = contentColor
                    )
                    Spacer(Modifier.height(6.dp))
                    if (!isMsi) {
                        if (previewPaid > 0) {
                            Text(
                                text = "Pago único de ${FinanceMath.formatMoney(installments.first())} marcado como pagado.",
                                style = MaterialTheme.typography.titleMedium,
                                color = contentColor
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "No sumará deuda a la tarjeta.",
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.82f)
                            )
                        } else {
                            Text(
                                text = "Pago único de ${FinanceMath.formatMoney(installments.first())}",
                                style = MaterialTheme.typography.titleMedium,
                                color = contentColor
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Vence el ${FinanceMath.formatDayMonthYear(dueDates.first())}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.82f)
                            )
                        }
                    } else if (previewPaid > 0) {
                        Text(
                            text = if (remainingCount == 0) {
                                "$previewMonths mensualidades marcadas como pagadas"
                            } else {
                                "$previewPaid pagadas · quedan $remainingCount mensualidades"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = contentColor
                        )
                        if (remainingCount > 0) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Saldo pendiente: ${FinanceMath.formatMoney(remainingAmount)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = contentColor
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Próximo pago: ${FinanceMath.formatDayMonthYear(dueDates[previewPaid])} · " +
                                    "Último: ${FinanceMath.formatDayMonthYear(dueDates.last())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.82f)
                            )
                        } else {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "No sumará deuda a la tarjeta.",
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor.copy(alpha = 0.82f)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Monto original: ${FinanceMath.formatMoney(previewAmount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.82f)
                        )
                    } else {
                        val first = installments.first()
                        val last = installments.last()
                        Text(
                            text = if (installments.distinct().size == 1) {
                                "$previewMonths pagos de ${FinanceMath.formatMoney(first)}"
                            } else {
                                "$previewMonths pagos: primero ${FinanceMath.formatMoney(first)}, después ${FinanceMath.formatMoney(last)}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = contentColor
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Primer pago: ${FinanceMath.formatDayMonthYear(dueDates.first())} · " +
                                "Último: ${FinanceMath.formatDayMonthYear(dueDates.last())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.82f)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Total: ${FinanceMath.formatMoney(previewAmount)}",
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
                placeholder = "Ej. Compra en 12 MSI sin intereses",
                singleLine = false,
                minLines = 2,
                enabled = !locked
            )

            if (!locked) {
                FormError(descriptionError ?: amountError ?: monthsError ?: paidMonthsError)
                Spacer(Modifier.height(2.dp))
                FinPrimaryButton(
                    text = if (isEdit) "Guardar cambios" else "Agregar compra",
                    onClick = { save() },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
