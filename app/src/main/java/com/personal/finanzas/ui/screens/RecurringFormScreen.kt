package com.personal.finanzas.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.personal.finanzas.data.RecurringExpenseView
import com.personal.finanzas.ui.components.ConfirmDialog
import com.personal.finanzas.ui.components.FinCard
import com.personal.finanzas.ui.components.FinOutlinedButton
import com.personal.finanzas.ui.components.FinPrimaryButton
import com.personal.finanzas.ui.components.FinScaffold
import com.personal.finanzas.ui.components.FinTextField
import com.personal.finanzas.ui.components.FormError
import com.personal.finanzas.ui.components.FormLabel
import com.personal.finanzas.ui.components.InfoNote
import java.time.LocalDate

@Composable
fun RecurringFormScreen(
    existing: RecurringExpenseView?,
    onBack: () -> Unit,
    onSave: (name: String, amountCents: Long, paymentDay: Int, notes: String) -> Unit,
    onDelete: (Long) -> Unit
) {
    val expense = existing?.expense
    val isEdit = expense != null
    val today = remember { LocalDate.now() }

    var name by remember { mutableStateOf(expense?.name ?: "") }
    var amountText by remember { mutableStateOf(expense?.let { FinanceMath.formatMoneyPlain(it.amountCents) } ?: "") }
    var dayText by remember { mutableStateOf(expense?.paymentDay?.toString() ?: "") }
    var notes by remember { mutableStateOf(expense?.notes ?: "") }

    var nameError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var dayError by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val amountCents = FinanceMath.parseMoneyToCents(amountText)
    val paymentDay = dayText.trim().toIntOrNull()?.takeIf { it in 1..31 }

    fun save() {
        nameError = if (name.trim().isEmpty()) "Escribe el concepto, por ejemplo «Renta» o «Netflix»." else null
        amountError = if (amountCents == null || amountCents <= 0L) "Ingresa un monto mayor a 0, por ejemplo 350." else null
        dayError = if (paymentDay == null) "Ingresa un día del 1 al 31." else null
        if (nameError == null && amountError == null && dayError == null && amountCents != null && paymentDay != null) {
            onSave(name.trim(), amountCents, paymentDay, notes.trim())
        }
    }

    FinScaffold(
        title = if (isEdit) "Editar deuda recurrente" else "Nueva deuda recurrente",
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
                placeholder = "Ej. Renta, Netflix, Spotify, gym",
                isError = nameError != null,
                supportingText = nameError ?: "Escribe libremente el nombre de la deuda o servicio."
            )

            FinTextField(
                value = amountText,
                onValueChange = { amountText = it; amountError = null },
                label = "Monto mensual",
                prefix = "$",
                placeholder = "0.00",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = amountError != null,
                supportingText = amountError ?: "Lo que pagas cada mes por este concepto."
            )

            FinTextField(
                value = dayText,
                onValueChange = { input ->
                    dayText = input.filter { it.isDigit() }.take(2)
                    dayError = null
                },
                label = "Día de pago",
                placeholder = "Ej. 5",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = dayError != null,
                supportingText = dayError ?: "Del 1 al 31. Si el mes es más corto, se usa el último día."
            )

            if (paymentDay != null) {
                val nextDate = FinanceMath.nextRecurringDate(paymentDay, today)
                FinCard(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                    borderColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    val contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    Text(
                        text = "Se repetirá cada mes",
                        style = MaterialTheme.typography.titleSmall,
                        color = contentColor
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "Día de pago: ${paymentDay} de cada mes",
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "Próximo pago: ${FinanceMath.formatDayMonthYear(nextDate)}" +
                            if (amountCents != null && amountCents > 0L) " · ${FinanceMath.formatMoney(amountCents)}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.85f)
                    )
                }
            }

            FinTextField(
                value = notes,
                onValueChange = { notes = it },
                label = "Notas (opcional)",
                placeholder = "Ej. Se paga por transferencia",
                singleLine = false,
                minLines = 2
            )

            InfoNote(
                text = "Se considera mes a mes en tus pagos próximos, agenda, gasto seguro, flujo proyectado y recordatorios. " +
                    "No suma a tu deuda total ni al patrimonio porque es un compromiso mensual, no un saldo pendiente."
            )

            if (!isEdit) {
                FormError(nameError ?: amountError ?: dayError)
            }
            FinPrimaryButton(
                text = if (isEdit) "Guardar cambios" else "Guardar recurrente",
                onClick = { save() },
                modifier = Modifier.fillMaxWidth()
            )

            if (isEdit && expense != null) {
                FinOutlinedButton(
                    text = "Eliminar recurrente",
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.DeleteOutline,
                    contentColor = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    if (showDeleteDialog && expense != null) {
        ConfirmDialog(
            title = "¿Eliminar esta deuda recurrente?",
            message = "Se quitará «${expense.name}» de tus pagos mensuales, agenda y proyecciones. " +
                "Esta acción no se puede deshacer.",
            confirmText = "Eliminar",
            destructive = true,
            onConfirm = {
                showDeleteDialog = false
                onDelete(expense.id)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}
