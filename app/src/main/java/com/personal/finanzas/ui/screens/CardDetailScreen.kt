package com.personal.finanzas.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.finanzas.core.FinanceMath
import com.personal.finanzas.data.CardPayment
import com.personal.finanzas.data.CardView
import com.personal.finanzas.data.Installment
import com.personal.finanzas.data.PurchaseView
import com.personal.finanzas.data.SurchargeEstimate
import com.personal.finanzas.ui.components.AutoSizeText
import com.personal.finanzas.ui.components.ConfirmDialog
import com.personal.finanzas.ui.components.FinCard
import com.personal.finanzas.ui.components.FinPrimaryButton
import com.personal.finanzas.ui.components.FinScaffold
import com.personal.finanzas.ui.components.FinTonalButton
import com.personal.finanzas.ui.components.IconBadge
import com.personal.finanzas.ui.components.InfoNote
import com.personal.finanzas.ui.components.SectionHeader
import com.personal.finanzas.ui.components.StatusPill
import com.personal.finanzas.ui.theme.FinTheme
import java.time.LocalDate

@Composable
fun CardDetailScreen(
    card: CardView,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onNewPurchase: () -> Unit,
    onEditPurchase: (Long) -> Unit,
    onDeletePurchase: (Long) -> Unit,
    onPay: () -> Unit,
    onDeletePayment: (Long) -> Unit,
    onConfigureCard: () -> Unit
) {
    val today = remember { LocalDate.now() }
    val todayStr = today.toString()
    var expandedId by remember { mutableStateOf<Long?>(null) }
    var showDeleteCard by remember { mutableStateOf(false) }
    var purchaseToDelete by remember { mutableStateOf<PurchaseView?>(null) }
    var paymentToDelete by remember { mutableStateOf<CardPayment?>(null) }

    FinScaffold(
        title = card.card.name,
        onBack = onBack,
        actions = {
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Editar tarjeta")
            }
            IconButton(onClick = { showDeleteCard = true }) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar tarjeta")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { CardDebtHero(card) }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val cutDate = LocalDate.parse(card.nextCutDate)
                        StatTile(
                            label = "PRÓXIMO CORTE",
                            value = FinanceMath.capitalize(FinanceMath.formatDayMonth(cutDate)),
                            helper = FinanceMath.relativeEventLabel(cutDate, today),
                            modifier = Modifier.weight(1f)
                        )
                        val dueDate = LocalDate.parse(card.nextDueCalendarDate)
                        StatTile(
                            label = "PRÓXIMO LÍMITE",
                            value = FinanceMath.capitalize(FinanceMath.formatDayMonth(dueDate)),
                            helper = FinanceMath.relativeEventLabel(dueDate, today).lowercase().replaceFirstChar { it.uppercase() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val nextDebtDate = card.nextDueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                        StatTile(
                            label = if (card.overdueCents > 0L) "PAGO VENCIDO + PRÓXIMO" else "PAGO REQUERIDO",
                            value = FinanceMath.formatMoney(card.requiredNowCents),
                            helper = when {
                                card.requiredNowCents <= 0L -> "Sin pagos pendientes"
                                card.overdueCents > 0L -> "Vencido ${FinanceMath.formatMoney(card.overdueCents)}" +
                                    (nextDebtDate?.let { " · próximo ${FinanceMath.formatDayMonth(it)}" } ?: "")
                                nextDebtDate != null -> "Vence ${FinanceMath.formatDayMonth(nextDebtDate)}"
                                else -> ""
                            },
                            valueColor = when {
                                card.overdueCents > 0L -> MaterialTheme.colorScheme.error
                                card.requiredNowCents > 0L -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1f)
                        )
                        val msiEnd = card.msiEndDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                        StatTile(
                            label = "MSI ACTIVOS",
                            value = if (card.msiMonthlyCents > 0L) FinanceMath.formatMoney(card.msiMonthlyCents) else "—",
                            helper = when {
                                msiEnd != null -> "Mensualidad actual · terminan ${FinanceMath.formatMonthYear(msiEnd)}"
                                else -> "Sin meses sin intereses"
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (card.hasDebt) {
                item { SurchargeCard(card = card, onConfigureCard = onConfigureCard) }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FinPrimaryButton(
                        text = "Registrar pago",
                        onClick = onPay,
                        enabled = card.hasDebt,
                        modifier = Modifier.weight(1f)
                    )
                    FinTonalButton(
                        text = "Nueva compra",
                        onClick = onNewPurchase,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                SectionHeader(
                    title = "Compras y MSI",
                    subtitle = when {
                        card.purchases.isEmpty() -> null
                        card.activePurchases == 0 -> "Todas tus compras están pagadas"
                        else -> "${card.activePurchases} ${if (card.activePurchases == 1) "compra activa" else "compras activas"} de ${card.purchases.size}"
                    }
                )
            }

            if (card.purchases.isEmpty()) {
                item {
                    FinCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "Aún no hay compras registradas con esta tarjeta.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Usa «Nueva compra» para registrar una compra a contado o a meses sin intereses.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(card.purchases, key = { "purchase-${it.purchase.id}" }) { purchase ->
                    PurchaseCard(
                        purchase = purchase,
                        todayStr = todayStr,
                        expanded = expandedId == purchase.purchase.id,
                        onToggle = {
                            expandedId = if (expandedId == purchase.purchase.id) null else purchase.purchase.id
                        },
                        onEdit = { onEditPurchase(purchase.purchase.id) },
                        onDelete = { purchaseToDelete = purchase }
                    )
                }
            }

            item {
                SectionHeader(
                    title = "Historial de pagos",
                    subtitle = if (card.payments.isEmpty()) null else "${card.payments.size} ${if (card.payments.size == 1) "pago registrado" else "pagos registrados"}"
                )
            }

            if (card.payments.isEmpty()) {
                item {
                    FinCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "Aún no registras pagos para esta tarjeta.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(card.payments, key = { "payment-${it.id}" }) { payment ->
                    FinCard(contentPadding = PaddingValues(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(
                                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                tint = FinTheme.colors.success,
                                background = FinTheme.colors.successContainer,
                                modifier = Modifier.size(38.dp),
                                iconSize = 18.dp
                            )
                            Spacer(Modifier.width(11.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pago del ${FinanceMath.formatDayMonthYear(LocalDate.parse(payment.paymentDate))}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (payment.note.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = payment.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = FinanceMath.formatMoney(payment.amountCents),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { paymentToDelete = payment }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Eliminar pago",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                InfoNote(
                    text = "Los pagos se aplican primero a las mensualidades más antiguas. Si pagas más que tu pago requerido, se adelantan mensualidades futuras.",
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }

    if (showDeleteCard) {
        ConfirmDialog(
            title = "¿Eliminar esta tarjeta?",
            message = "Se eliminarán «${card.card.name}», sus compras, mensualidades e historial de pagos. " +
                "Esta acción no se puede deshacer.",
            confirmText = "Eliminar",
            destructive = true,
            onConfirm = {
                showDeleteCard = false
                onDelete()
            },
            onDismiss = { showDeleteCard = false }
        )
    }

    purchaseToDelete?.let { pv ->
        ConfirmDialog(
            title = "¿Eliminar esta compra?",
            message = "Se eliminará «${pv.purchase.description}» y sus mensualidades pendientes. " +
                "Esta acción no se puede deshacer.",
            confirmText = "Eliminar",
            destructive = true,
            onConfirm = {
                purchaseToDelete = null
                expandedId = null
                onDeletePurchase(pv.purchase.id)
            },
            onDismiss = { purchaseToDelete = null }
        )
    }

    paymentToDelete?.let { payment ->
        ConfirmDialog(
            title = "¿Eliminar este pago?",
            message = "Se quitará el pago de ${FinanceMath.formatMoney(payment.amountCents)} del historial y la deuda " +
                "de la tarjeta aumentará de nuevo.",
            confirmText = "Eliminar pago",
            destructive = true,
            onConfirm = {
                paymentToDelete = null
                onDeletePayment(payment.id)
            },
            onDismiss = { paymentToDelete = null }
        )
    }
}

@Composable
private fun CardDebtHero(card: CardView) {
    FinCard(containerColor = MaterialTheme.colorScheme.primaryContainer, borderColor = MaterialTheme.colorScheme.primaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DEUDA TOTAL",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                    letterSpacing = 1.1.sp
                )
                Spacer(Modifier.height(4.dp))
                AutoSizeText(
                    text = FinanceMath.formatMoney(card.totalDebtCents),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    minFontSize = 22.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.width(10.dp))
            if (card.overdueCents > 0L) {
                StatusPill(
                    text = "Vencido",
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    icon = Icons.Rounded.WarningAmber
                )
            } else {
                StatusPill(
                    text = if (card.hasDebt) "Al día" else "Sin deuda",
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        val limit = card.card.creditLimitCents
        if (limit != null && limit > 0L) {
            val fraction = (card.totalDebtCents.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50)),
                color = if (card.totalDebtCents > limit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Límite ${FinanceMath.formatMoney(limit)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (card.totalDebtCents > limit) {
                        "Excedido por ${FinanceMath.formatMoney(card.totalDebtCents - limit)}"
                    } else {
                        "Disponible ${FinanceMath.formatMoney(limit - card.totalDebtCents)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "${card.card.issuer} · Corte día ${card.card.cutDay} · Límite de pago día ${card.card.dueDay}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    helper: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.6.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = helper,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SurchargeCard(card: CardView, onConfigureCard: () -> Unit) {
    val surcharge: SurchargeEstimate? = card.surcharge
    when {
        surcharge == null -> {
            FinCard(
                containerColor = FinTheme.colors.warningContainer,
                borderColor = FinTheme.colors.warningContainer,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = FinTheme.colors.onWarningContainer,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "¿Cuánto más deberías si no pagas?",
                            style = MaterialTheme.typography.titleSmall,
                            color = FinTheme.colors.onWarningContainer
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Configura la tasa anual y la comisión por pago tardío de esta tarjeta para estimar el recargo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FinTheme.colors.onWarningContainer.copy(alpha = 0.85f)
                        )
                        TextButton(
                            onClick = onConfigureCard,
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
                        ) {
                            Text("Configurar tarjeta", color = FinTheme.colors.onWarningContainer)
                        }
                    }
                }
            }
        }

        surcharge.totalCents > 0L -> {
            FinCard(
                containerColor = FinTheme.colors.warningContainer,
                borderColor = FinTheme.colors.warningContainer,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = FinTheme.colors.onWarningContainer,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (card.overdueCents > 0L) "Si no pagas tu deuda vencida" else "Si no pagas tu próximo pago",
                            style = MaterialTheme.typography.titleSmall,
                            color = FinTheme.colors.onWarningContainer
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Podrías deber ~${FinanceMath.formatMoney(surcharge.totalWithSurchargeCents)} " +
                                "(+${FinanceMath.formatMoney(surcharge.totalCents)} est.)",
                            style = MaterialTheme.typography.titleMedium,
                            color = FinTheme.colors.onWarningContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Interés ${FinanceMath.formatMoney(surcharge.interestCents)} + comisión " +
                                "${FinanceMath.formatMoney(surcharge.lateFeeCents)} + IVA ${FinanceMath.formatMoney(surcharge.ivaCents)}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FinTheme.colors.onWarningContainer.copy(alpha = 0.88f)
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Cálculo estimado sobre ${FinanceMath.formatMoney(surcharge.baseCents)} por un mes. " +
                                "Tu banco puede calcularlo distinto.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FinTheme.colors.onWarningContainer.copy(alpha = 0.72f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PurchaseCard(
    purchase: PurchaseView,
    todayStr: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val p = purchase.purchase
    val isMsi = p.isMsi
    val progress = if (p.months > 0) purchase.paidInstallments.toFloat() / p.months.toFloat() else 0f
    val paidDate = runCatching { LocalDate.parse(p.purchaseDate) }.getOrNull()
    FinCard(onClick = onToggle, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = if (isMsi) Icons.Rounded.CalendarMonth else Icons.AutoMirrored.Rounded.ReceiptLong,
                tint = MaterialTheme.colorScheme.primary,
                background = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(42.dp),
                iconSize = 20.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = p.description,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(if (isMsi) "MSI ${p.months} meses" else "Contado")
                        if (paidDate != null) append(" · ${FinanceMath.formatDayMonthYear(paidDate)}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = FinanceMath.formatMoney(purchase.remainingCents),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (purchase.remainingCents > 0L) MaterialTheme.colorScheme.onSurface else FinTheme.colors.success,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when {
                        purchase.remainingCents <= 0L -> "Pagada"
                        isMsi -> "${purchase.paidInstallments} de ${p.months} pagadas"
                        else -> "Pendiente"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (isMsi) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (expanded) "Ocultar pagos" else if (isMsi) "Ver mensualidades" else "Ver detalle",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }

        if (expanded) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Spacer(Modifier.height(6.dp))
            purchase.installments.forEach { installment ->
                InstallmentRow(installment = installment, isMsi = isMsi, months = p.months, todayStr = todayStr)
            }
            if (p.notes.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Nota: ${p.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))
            if (!purchase.hasAppliedPayments) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("Editar")
                    }
                    TextButton(onClick = onDelete, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("Eliminar", color = MaterialTheme.colorScheme.error)
                    }
                }
            } else {
                Text(
                    text = "Esta compra ya tiene pagos aplicados; no se puede editar ni eliminar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun InstallmentRow(installment: Installment, isMsi: Boolean, months: Int, todayStr: String) {
    val overdue = installment.remainingCents > 0L && installment.dueDate < todayStr
    val partial = installment.paidCents > 0L && installment.remainingCents > 0L
    val openingPaid = installment.isOpeningPaid
    val dueDate = runCatching { LocalDate.parse(installment.dueDate) }.getOrNull()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isMsi) "Mensualidad ${installment.number} de $months" else "Pago único",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = buildString {
                    if (dueDate != null) append(FinanceMath.formatDayMonthYear(dueDate))
                    if (partial) append(" · pagado ${FinanceMath.formatMoney(installment.paidCents)}")
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = FinanceMath.formatMoney(installment.amountCents),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = when {
                    installment.remainingCents <= 0L -> if (openingPaid) "Pagada antes" else "Pagada"
                    overdue -> "Vencida"
                    partial -> "Parcial"
                    else -> "Pendiente"
                },
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    installment.remainingCents <= 0L -> FinTheme.colors.success
                    overdue -> MaterialTheme.colorScheme.error
                    partial -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontWeight = if (overdue) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}
