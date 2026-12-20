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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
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
import com.personal.finanzas.core.FinanceMath
import com.personal.finanzas.data.Card
import com.personal.finanzas.ui.components.FinCard
import com.personal.finanzas.ui.components.FinChip
import com.personal.finanzas.ui.components.FinPrimaryButton
import com.personal.finanzas.ui.components.FinScaffold
import com.personal.finanzas.ui.components.FinSwitchRow
import com.personal.finanzas.ui.components.FinTextField
import com.personal.finanzas.ui.components.FormError
import com.personal.finanzas.ui.components.FormLabel
import com.personal.finanzas.ui.components.InfoNote
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardFormScreen(
    existing: Card?,
    onBack: () -> Unit,
    onSave: (
        name: String,
        issuer: String,
        cutDay: Int,
        dueDay: Int,
        creditLimitCents: Long?,
        annualRateBps: Long?,
        lateFeeCents: Long?
    ) -> Unit
) {
    val isEdit = existing != null
    var issuer by remember { mutableStateOf(existing?.issuer ?: "") }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var cutDayText by remember { mutableStateOf(existing?.cutDay?.toString() ?: "") }
    var dueDayText by remember { mutableStateOf(existing?.dueDay?.toString() ?: "") }
    var limitText by remember { mutableStateOf(existing?.creditLimitCents?.let { FinanceMath.formatMoneyPlain(it) } ?: "") }
    var showSurcharge by remember {
        mutableStateOf(existing?.annualRateBps != null || existing?.lateFeeCents != null)
    }
    var rateText by remember {
        mutableStateOf(existing?.annualRateBps?.let { FinanceMath.formatRate(it).removeSuffix("%") } ?: "")
    }
    var feeText by remember {
        mutableStateOf(existing?.lateFeeCents?.let { FinanceMath.formatMoneyPlain(it) } ?: "")
    }

    var issuerError by remember { mutableStateOf<String?>(null) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var cutError by remember { mutableStateOf<String?>(null) }
    var dueError by remember { mutableStateOf<String?>(null) }
    var limitError by remember { mutableStateOf<String?>(null) }
    var rateError by remember { mutableStateOf<String?>(null) }
    var feeError by remember { mutableStateOf<String?>(null) }

    fun save() {
        val finalIssuer = issuer.trim()
        val cut = cutDayText.trim().toIntOrNull()
        val due = dueDayText.trim().toIntOrNull()
        val limit = if (limitText.isBlank()) null else FinanceMath.parseMoneyToCents(limitText)
        val rate = if (showSurcharge && rateText.isNotBlank()) FinanceMath.parseRateToBps(rateText) else null
        val fee = if (showSurcharge && feeText.isNotBlank()) FinanceMath.parseMoneyToCents(feeText) else null

        issuerError = if (finalIssuer.isEmpty()) "Escribe el nombre del banco o emisor." else null
        nameError = if (name.trim().isEmpty()) "Ponle un nombre a la tarjeta." else null
        cutError = if (cut == null || cut !in 1..31) "Ingresa un día del 1 al 31." else null
        dueError = if (due == null || due !in 1..31) "Ingresa un día del 1 al 31." else null
        limitError = if (limitText.isNotBlank() && limit == null) "Ingresa un monto válido o déjalo vacío." else null
        when {
            showSurcharge && rateText.isNotBlank() && rate == null ->
                rateError = "Ingresa una tasa entre 0 y 100, por ejemplo 45."
            showSurcharge && rateText.isNotBlank() && rate != null && rate > 10_000L ->
                rateError = "La tasa no puede ser mayor a 100%."
            else -> rateError = null
        }
        feeError = if (showSurcharge && feeText.isNotBlank() && fee == null) "Ingresa un monto válido o déjalo vacío." else null

        if (issuerError == null && nameError == null && cutError == null && dueError == null &&
            limitError == null && rateError == null && feeError == null
        ) {
            onSave(
                name.trim(),
                finalIssuer,
                cut ?: 1,
                due ?: 1,
                limit,
                if (showSurcharge) rate else null,
                if (showSurcharge) fee else null
            )
        }
    }

    val previewCut = cutDayText.trim().toIntOrNull()?.takeIf { it in 1..31 }
    val previewDue = dueDayText.trim().toIntOrNull()?.takeIf { it in 1..31 }
    val today = LocalDate.now()

    FinScaffold(
        title = if (isEdit) "Editar tarjeta" else "Nueva tarjeta",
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
                value = issuer,
                onValueChange = { issuer = it; issuerError = null },
                label = "Banco o emisor",
                placeholder = "Ej. Nu, BBVA, Klar, Banorte",
                isError = issuerError != null,
                supportingText = issuerError ?: "Escribe el nombre del banco o emisor de la tarjeta."
            )

            FinTextField(
                value = name,
                onValueChange = { name = it; nameError = null },
                label = "Nombre de la tarjeta",
                placeholder = "Ej. Nu Crédito",
                isError = nameError != null,
                supportingText = nameError ?: "Un alias para identificar la tarjeta."
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FinTextField(
                    value = cutDayText,
                    onValueChange = { input ->
                        cutDayText = input.filter { it.isDigit() }.take(2)
                        cutError = null
                    },
                    label = "Día de corte",
                    placeholder = "15",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = cutError != null,
                    modifier = Modifier.weight(1f)
                )
                FinTextField(
                    value = dueDayText,
                    onValueChange = { input ->
                        dueDayText = input.filter { it.isDigit() }.take(2)
                        dueError = null
                    },
                    label = "Día límite de pago",
                    placeholder = "10",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = dueError != null,
                    modifier = Modifier.weight(1f)
                )
            }
            FormError(cutError ?: dueError)
            Text(
                text = "Usa el día del mes (1 al 31). Si un mes es más corto, se toma su último día. " +
                    "Si tu fecha límite es antes del corte, el pago cae el mes siguiente.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (previewCut != null && previewDue != null) {
                FinCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    borderColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    val nextCut = FinanceMath.nextCutDate(today, previewCut)
                    val nextDue = FinanceMath.nextDueDate(today, previewDue)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.height(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Próximo corte: ${FinanceMath.formatDayMonth(nextCut)} · ${FinanceMath.relativeEventLabel(nextCut, today).lowercase()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Spacer(Modifier.height(7.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.height(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Próximo límite de pago: ${FinanceMath.formatDayMonth(nextDue)} · ${FinanceMath.relativeEventLabel(nextDue, today).lowercase()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            FinTextField(
                value = limitText,
                onValueChange = { limitText = it; limitError = null },
                label = "Límite de crédito (opcional)",
                prefix = "$",
                placeholder = "20000",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = limitError != null,
                supportingText = limitError ?: "Sirve para mostrar cuánto crédito te queda disponible."
            )

            FinCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                FinSwitchRow(
                    title = "Configurar recargo por pago tardío",
                    subtitle = "Opcional. Se usa para estimar cuánto más deberías si no pagas a tiempo.",
                    checked = showSurcharge,
                    onCheckedChange = {
                        showSurcharge = it
                        rateError = null
                        feeError = null
                    }
                )
                if (showSurcharge) {
                    Spacer(Modifier.height(4.dp))
                    FinTextField(
                        value = rateText,
                        onValueChange = { rateText = it; rateError = null },
                        label = "Tasa anual de la tarjeta",
                        suffix = "%",
                        placeholder = "45",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = rateError != null,
                        supportingText = rateError ?: "Interés anual que cobra tu tarjeta sobre saldo no pagado."
                    )
                    Spacer(Modifier.height(12.dp))
                    FinTextField(
                        value = feeText,
                        onValueChange = { feeText = it; feeError = null },
                        label = "Comisión por pago tardío (sin IVA)",
                        prefix = "$",
                        placeholder = "300",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = feeError != null,
                        supportingText = feeError ?: "Déjala vacía si tu tarjeta no cobra comisión."
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

            InfoNote(
                text = "El recargo estimado es interés de un mes + comisión + IVA 16% sobre ambos. " +
                    "Es una aproximación para advertirte; tu banco puede calcularlo distinto.",
                icon = Icons.Rounded.Info
            )

            if (isEdit) {
                InfoNote(
                    text = "Si cambias el día de corte o de pago, las fechas de las compras ya registradas se recalcularán.",
                    icon = Icons.Rounded.Info
                )
            }

            Spacer(Modifier.height(4.dp))
            FinPrimaryButton(
                text = if (isEdit) "Guardar cambios" else "Guardar tarjeta",
                onClick = { save() },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
