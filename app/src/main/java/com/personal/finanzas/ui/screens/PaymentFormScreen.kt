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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.finanzas.core.FinanceMath
import com.personal.finanzas.data.FinanceOverview
import com.personal.finanzas.data.PaymentSource
import com.personal.finanzas.ui.components.AutoSizeText
import com.personal.finanzas.ui.components.DatePickerField
import com.personal.finanzas.ui.components.FinCard
import com.personal.finanzas.ui.components.FinChip
import com.personal.finanzas.ui.components.FinPrimaryButton
import com.personal.finanzas.ui.components.FinScaffold
import com.personal.finanzas.ui.components.FinTextField
import com.personal.finanzas.ui.components.FormError
import com.personal.finanzas.ui.components.InfoNote
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaymentFormScreen(
    overview: FinanceOverview,
    source: PaymentSource,
    sourceId: Long,
    onBack: () -> Unit,
    onSave: (amountCents: Long, paymentDate: LocalDate, note: String) -> Unit
) {
    val card = if (source == PaymentSource.CARD) overview.cardById(sourceId) else null
    val loan = if (source == PaymentSource.LOAN) overview.loanById(sourceId) else null
    val today = remember { LocalDate.now() }

    val exists = card != null || loan != null
    val receivable = loan?.isReceivable == true
    val targetName = card?.card?.name ?: loan?.loan?.counterparty ?: ""
    val outstanding = card?.totalDebtCents ?: loan?.remainingCents ?: 0L
    val requiredNow = card?.requiredNowCents ?: loan?.requiredNowCents ?: 0L
    val overdueCents = card?.overdueCents ?: loan?.overdueCents ?: 0L
    val nextDate = card?.nextDueDate ?: loan?.nextDueDate
    val actionLabel = if (receivable) "Registrar abono" else "Registrar pago"
    val requiredLabel = when {
        receivable -> "Abono esperado"
        card != null -> "Pago requerido"
        else -> "Próximo pago"
    }
    val totalLabel = when {
        receivable -> "Total por cobrar"
        card != null -> "Deuda total"
        else -> "Saldo total"
    }
    val contextLine = when {
        card != null -> "${card.card.issuer} · ${if (overdueCents > 0L) "Tienes ${FinanceMath.formatMoney(overdueCents)} vencidos" else "Sin pagos vencidos"}"
        receivable -> "Préstamo que hiciste · te deben ${FinanceMath.formatMoney(outstanding)}"
        else -> "Préstamo · debes ${FinanceMath.formatMoney(outstanding)}"
    }

    val defaultAmount = if (requiredNow > 0L) requiredNow else outstanding
    var amountText by remember { mutableStateOf(if (defaultAmount > 0L) FinanceMath.formatMoneyPlain(defaultAmount) else "") }
    var paymentDate by remember { mutableStateOf(today) }
    var note by remember { mutableStateOf("") }
    var amountError by remember { mutableStateOf<String?>(null) }
    val parsedAmount = FinanceMath.parseMoneyToCents(amountText)

    fun save() {
        val cents = parsedAmount
        amountError = when {
            cents == null || cents <= 0L -> "Ingresa un monto mayor a 0."
            cents > outstanding -> "El monto excede el saldo pendiente de ${FinanceMath.formatMoney(outstanding)}."
            else -> null
        }
        if (amountError == null && cents != null) {
            onSave(cents, paymentDate, note.trim())
        }
    }

    FinScaffold(title = actionLabel, onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!exists) {
                InfoNote("No se encontró el destino de este pago. Es posible que se haya eliminado.")
            } else {
                FinCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    borderColor = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = if (receivable) "ABONO PARA" else "PAGO A",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = targetName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SALDO PENDIENTE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.68f)
                            )
                            Spacer(Modifier.height(2.dp))
                            AutoSizeText(
                                text = FinanceMath.formatMoney(outstanding),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                minFontSize = 18.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (requiredNow > 0L) {
                            Text(
                                text = "$requiredLabel: ${FinanceMath.formatMoney(requiredNow)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(start = 8.dp, bottom = 3.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = contextLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                    )
                }

                if (outstanding <= 0L) {
                    InfoNote(
                        text = if (receivable) "Ya no hay saldo por cobrar en este préstamo." else "No tienes saldo pendiente por pagar.",
                        containerColor = com.personal.finanzas.ui.theme.FinTheme.colors.successContainer,
                        contentColor = com.personal.finanzas.ui.theme.FinTheme.colors.onSuccessContainer
                    )
                } else {
                    FinTextField(
                        value = amountText,
                        onValueChange = { amountText = it; amountError = null },
                        label = "Monto del ${if (receivable) "abono" else "pago"}",
                        prefix = "$",
                        placeholder = "0.00",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = amountError != null,
                        supportingText = amountError
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (requiredNow > 0L) {
                                FinChip(
                                    text = "$requiredLabel · ${FinanceMath.formatMoney(requiredNow)}",
                                    selected = parsedAmount == requiredNow,
                                    onClick = {
                                        amountText = FinanceMath.formatMoneyPlain(requiredNow)
                                        amountError = null
                                    }
                                )
                            }
                            FinChip(
                                text = "$totalLabel · ${FinanceMath.formatMoney(outstanding)}",
                                selected = parsedAmount == outstanding,
                                onClick = {
                                    amountText = FinanceMath.formatMoneyPlain(outstanding)
                                    amountError = null
                                }
                            )
                        }
                        if (nextDate != null) {
                            Text(
                                text = "Próximo vencimiento: ${FinanceMath.formatDayMonthYear(LocalDate.parse(nextDate))}." +
                                    if (overdueCents > 0L) " Incluye ${FinanceMath.formatMoney(overdueCents)} vencidos." else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    DatePickerField(
                        label = "Fecha del ${if (receivable) "abono" else "pago"}",
                        date = paymentDate,
                        onDateChange = { paymentDate = it },
                        maxDate = today,
                        helper = "Puedes registrar un pago de hoy o de días anteriores."
                    )

                    FinTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = "Nota (opcional)",
                        placeholder = if (receivable) "Ej. Transferencia recibida" else "Ej. Pago desde Nu",
                        singleLine = false,
                        minLines = 2
                    )

                    InfoNote(
                        text = if (receivable) {
                            "El abono se aplica a los pagos más antiguos. El dinero recibido no se suma automáticamente a tus cuentas: " +
                                "si quieres reflejarlo, actualiza el saldo de la cuenta donde lo recibiste."
                        } else {
                            "El pago se aplica a lo más antiguo. Si cubres de más, se adelantan mensualidades futuras."
                        }
                    )

                    FormError(amountError)
                    FinPrimaryButton(
                        text = if (receivable) "Confirmar abono" else "Confirmar pago",
                        onClick = { save() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
