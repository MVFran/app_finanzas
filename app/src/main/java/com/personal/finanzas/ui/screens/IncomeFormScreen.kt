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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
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
import com.personal.finanzas.data.IncomeFrequency
import com.personal.finanzas.data.IncomeView
import com.personal.finanzas.ui.components.ConfirmDialog
import com.personal.finanzas.ui.components.DatePickerField
import com.personal.finanzas.ui.components.FinCard
import com.personal.finanzas.ui.components.FinChip
import com.personal.finanzas.ui.components.FinOutlinedButton
import com.personal.finanzas.ui.components.FinPrimaryButton
import com.personal.finanzas.ui.components.FinScaffold
import com.personal.finanzas.ui.components.FinTextField
import com.personal.finanzas.ui.components.FormError
import com.personal.finanzas.ui.components.FormLabel
import com.personal.finanzas.ui.components.InfoNote
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IncomeFormScreen(
    existing: IncomeView?,
    onBack: () -> Unit,
    onSave: (name: String, monthlyAmountCents: Long, frequency: IncomeFrequency, nextPaymentDate: LocalDate) -> Unit,
    onDelete: (Long) -> Unit
) {
    val income = existing?.income
    val isEdit = income != null
    val today = remember { LocalDate.now() }
    var name by remember { mutableStateOf(income?.name ?: "Sueldo") }
    var amountText by remember {
        mutableStateOf(income?.let { FinanceMath.formatMoneyPlain(it.monthlyAmountCents) } ?: "")
    }
    var frequency by remember { mutableStateOf(income?.frequency ?: IncomeFrequency.MONTHLY) }
    var nextDate by remember {
        mutableStateOf(
            existing?.nextOccurrenceDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today
        )
    }
    var nameError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val amountCents = FinanceMath.parseMoneyToCents(amountText)
    val paymentAmounts = if (amountCents != null && amountCents > 0L) {
        FinanceMath.incomePaymentAmounts(amountCents, frequency)
    } else {
        emptyList()
    }
    val perPayment = paymentAmounts.firstOrNull() ?: 0L
    val varies = paymentAmounts.distinct().size > 1

    fun save() {
        nameError = if (name.trim().isEmpty()) "Escribe el concepto, por ejemplo «Sueldo»." else null
        amountError = if (amountCents == null || amountCents <= 0L) {
            "Ingresa un monto mensual mayor a 0, por ejemplo 15000."
        } else {
            null
        }
        if (nameError == null && amountError == null && amountCents != null) {
            onSave(name.trim(), amountCents, frequency, nextDate)
        }
    }

    FinScaffold(
        title = if (isEdit) "Editar ingreso" else "Nuevo ingreso",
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
            FinTextField(
                value = name,
                onValueChange = { name = it; nameError = null },
                label = "Concepto",
                placeholder = "Ej. Sueldo, Freelance, Renta",
                isError = nameError != null,
                supportingText = nameError ?: "Puedes registrar varios ingresos con distinto nombre."
            )

            FinTextField(
                value = amountText,
                onValueChange = { amountText = it; amountError = null },
                label = "Monto mensual",
                prefix = "$",
                placeholder = "15000.00",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = amountError != null,
                supportingText = amountError ?: "Total que recibes al mes. La app lo divide según la frecuencia."
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FormLabel("¿Cada cuándo lo recibes?")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IncomeFrequency.entries.forEach { option ->
                        FinChip(
                            text = option.label,
                            selected = frequency == option,
                            onClick = { frequency = option }
                        )
                    }
                }
                Text(
                    text = when (frequency) {
                        IncomeFrequency.MONTHLY -> "Se recibe una vez al mes."
                        IncomeFrequency.BIWEEKLY -> "Se divide en 2 pagos al mes (cada 14 días)."
                        IncomeFrequency.WEEKLY -> "Se divide en 4 pagos al mes (cada 7 días)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            DatePickerField(
                label = "Próximo pago",
                date = nextDate,
                onDateChange = { nextDate = it },
                minDate = today,
                helper = "Si la fecha ya pasó, la app calcula automáticamente la siguiente."
            )

            if (amountCents != null && amountCents > 0L) {
                FinCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    borderColor = MaterialTheme.colorScheme.primaryContainer,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    val contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    Text(
                        text = "Así se proyectará tu ingreso",
                        style = MaterialTheme.typography.titleSmall,
                        color = contentColor
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = when (frequency) {
                            IncomeFrequency.MONTHLY -> "Recibirás ${FinanceMath.formatMoney(perPayment)} cada mes."
                            IncomeFrequency.BIWEEKLY -> "Recibirás ${FinanceMath.formatMoney(perPayment)} cada quincena (2 pagos al mes)."
                            IncomeFrequency.WEEKLY -> "Recibirás ${FinanceMath.formatMoney(perPayment)} cada semana (4 pagos al mes)."
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor
                    )
                    if (varies) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "El primer pago incluye el ajuste de centavos para completar exactamente el total mensual.",
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.82f)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "Próximo pago: ${FinanceMath.formatDayMonthYear(nextDate)} · Total mensual: ${FinanceMath.formatMoney(amountCents)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.82f)
                    )
                    if (frequency != IncomeFrequency.MONTHLY) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Los pagos se proyectan cada ${if (frequency == IncomeFrequency.BIWEEKLY) "14" else "7"} días a partir de esa fecha; algunos meses pueden tener un pago extra.",
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.82f)
                        )
                    }
                }
            }

            InfoNote(
                text = "Tu ingreso se usa para proyectar tu flujo, tu gasto seguro y la duración de tu dinero. " +
                    "No se suma a tu saldo disponible hasta que lo recibas y actualices tus cuentas."
            )

            if (!isEdit) {
                FormError(nameError ?: amountError)
            }
            FinPrimaryButton(
                text = if (isEdit) "Guardar cambios" else "Guardar ingreso",
                onClick = { save() },
                modifier = Modifier.fillMaxWidth()
            )

            if (isEdit && income != null) {
                FinOutlinedButton(
                    text = "Eliminar ingreso",
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.DeleteOutline,
                    contentColor = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    if (showDeleteDialog && income != null) {
        ConfirmDialog(
            title = "¿Eliminar este ingreso?",
            message = "Se dejará de proyectar «${income.name}» en tu flujo y en tu gasto seguro. " +
                "Tus cuentas y saldos no cambian.",
            confirmText = "Eliminar",
            destructive = true,
            onConfirm = {
                showDeleteDialog = false
                onDelete(income.id)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}
