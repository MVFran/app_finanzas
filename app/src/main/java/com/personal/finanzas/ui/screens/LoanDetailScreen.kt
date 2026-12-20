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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.personal.finanzas.data.LoanInstallment
import com.personal.finanzas.data.LoanPayment
import com.personal.finanzas.data.LoanView
import com.personal.finanzas.ui.components.AutoSizeText
import com.personal.finanzas.ui.components.ConfirmDialog
import com.personal.finanzas.ui.components.FinCard
import com.personal.finanzas.ui.components.FinPrimaryButton
import com.personal.finanzas.ui.components.FinScaffold
import com.personal.finanzas.ui.components.IconBadge
import com.personal.finanzas.ui.components.InfoNote
import com.personal.finanzas.ui.components.SectionHeader
import com.personal.finanzas.ui.components.StatusPill
import com.personal.finanzas.ui.theme.FinTheme
import java.time.LocalDate

@Composable
fun LoanDetailScreen(
    loan: LoanView,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onPay: () -> Unit,
    onDeletePayment: (Long) -> Unit
) {
    val today = remember { LocalDate.now() }
    val colors = FinTheme.colors
    val receivable = loan.isReceivable
    val accent = if (receivable) colors.receivable else MaterialTheme.colorScheme.tertiary
    val accentContainer = if (receivable) colors.receivableContainer else MaterialTheme.colorScheme.tertiaryContainer
    val onAccentContainer = if (receivable) colors.onReceivableContainer else MaterialTheme.colorScheme.onTertiaryContainer
    var showDeleteLoan by remember { mutableStateOf(false) }
    var paymentToDelete by remember { mutableStateOf<LoanPayment?>(null) }
    val pendingInstallments = loan.installments.count { !it.isPaid }
    val progress = if (loan.totalCents > 0L) (loan.paidCents.toFloat() / loan.totalCents.toFloat()).coerceIn(0f, 1f) else 0f

    FinScaffold(
        title = loan.loan.counterparty,
        onBack = onBack,
        actions = {
            IconButton(onClick = onEdit, enabled = !loan.hasAppliedPayments) {
                Icon(Icons.Rounded.Edit, contentDescription = "Editar préstamo")
            }
            IconButton(onClick = { showDeleteLoan = true }) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar préstamo")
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
            item {
                FinCard(containerColor = accentContainer, borderColor = accentContainer) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (receivable) "ME DEBE" else "DEBO A",
                                style = MaterialTheme.typography.labelMedium,
                                color = onAccentContainer.copy(alpha = 0.72f),
                                letterSpacing = 1.1.sp
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = loan.loan.counterparty,
                                style = MaterialTheme.typography.titleLarge,
                                color = onAccentContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        IconBadge(
                            icon = if (receivable) Icons.Rounded.Payments else Icons.Rounded.Person,
                            tint = accent,
                            background = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            modifier = Modifier.size(44.dp)
                        )
                    }
                    if (loan.loan.description.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = loan.loan.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = onAccentContainer.copy(alpha = 0.8f)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = if (receivable) "POR COBRAR" else "SALDO PENDIENTE",
                        style = MaterialTheme.typography.labelSmall,
                        color = onAccentContainer.copy(alpha = 0.68f),
                        letterSpacing = 0.9.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    AutoSizeText(
                        text = FinanceMath.formatMoney(loan.remainingCents),
                        style = MaterialTheme.typography.displayMedium,
                        color = onAccentContainer,
                        minFontSize = 22.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                        color = if (receivable) colors.receivable else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Pagado ${FinanceMath.formatMoney(loan.paidCents)} de ${FinanceMath.formatMoney(loan.totalCents)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = onAccentContainer.copy(alpha = 0.8f),
                            modifier = Modifier.weight(1f)
                        )
                        if (loan.overdueCents > 0L) {
                            StatusPill(
                                text = "Vencido",
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                icon = Icons.Rounded.WarningAmber
                            )
                        } else if (loan.isSettled) {
                            StatusPill(
                                text = if (receivable) "Cobrado" else "Liquidado",
                                containerColor = colors.successContainer,
                                contentColor = colors.onSuccessContainer,
                                icon = Icons.Rounded.CheckCircle
                            )
                        } else {
                            StatusPill(
                                text = "Al día",
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                contentColor = onAccentContainer
                            )
                        }
                    }
                    if (loan.totalCents != loan.loan.principalCents) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Monto original ${FinanceMath.formatMoney(loan.loan.principalCents)} · " +
                                "total ${if (receivable) "a cobrar" else "a pagar"} ${FinanceMath.formatMoney(loan.totalCents)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = onAccentContainer.copy(alpha = 0.78f)
                        )
                    }
                }
            }

            if (loan.hasAppliedPayments) {
                item {
                    InfoNote(
                        if (receivable) {
                            "Para editar el préstamo, elimina primero los abonos registrados desde el historial. Puedes seguir registrando abonos sin problema."
                        } else {
                            "Para editar el préstamo, elimina primero los pagos registrados desde el historial. Puedes seguir abonando sin problema."
                        }
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val next = loan.nextDueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    LoanStatTile(
                        label = when {
                            loan.overdueCents > 0L -> "VENCIDO + PRÓXIMO"
                            receivable -> "PRÓXIMO COBRO"
                            else -> "PRÓXIMO PAGO"
                        },
                        value = if (loan.requiredNowCents > 0L) FinanceMath.formatMoney(loan.requiredNowCents) else "—",
                        helper = when {
                            loan.isSettled -> "Sin pagos pendientes"
                            next != null -> "Vence ${FinanceMath.formatDayMonthYear(next)}"
                            loan.overdueCents > 0L -> "Tienes pagos vencidos"
                            else -> "Sin fechas futuras"
                        },
                        valueColor = if (loan.overdueCents > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    LoanStatTile(
                        label = "FIN ESTIMADO",
                        value = loan.endDate?.let { runCatching { FinanceMath.formatMonthShort(java.time.YearMonth.from(LocalDate.parse(it))) }.getOrNull() } ?: "—",
                        helper = if (loan.isSettled) "Préstamo terminado" else "$pendingInstallments ${if (pendingInstallments == 1) "pago pendiente" else "pagos pendientes"}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                if (loan.isSettled) {
                    InfoNote(
                        text = if (receivable) "Ya te pagaron todo este préstamo." else "Ya liquidaste este préstamo. ¡Bien hecho!",
                        icon = Icons.Rounded.CheckCircle,
                        containerColor = colors.successContainer,
                        contentColor = colors.onSuccessContainer
                    )
                } else {
                    FinPrimaryButton(
                        text = if (receivable) "Registrar abono recibido" else "Registrar pago",
                        onClick = onPay,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                SectionHeader(
                    title = if (receivable) "Pagos esperados" else "Pagos programados",
                    subtitle = "${loan.installments.size} ${if (loan.installments.size == 1) "pago" else "pagos"} · ${loan.loan.frequency.label}"
                )
            }

            item {
                FinCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                    loan.installments.forEachIndexed { index, installment ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                        LoanInstallmentRow(
                            installment = installment,
                            totalCount = loan.installments.size,
                            todayStr = today.toString()
                        )
                    }
                }
            }

            item {
                SectionHeader(
                    title = if (receivable) "Abonos recibidos" else "Pagos registrados",
                    subtitle = if (loan.payments.isEmpty()) null else "${loan.payments.size} ${if (loan.payments.size == 1) "registro" else "registros"}"
                )
            }

            if (loan.payments.isEmpty()) {
                item {
                    FinCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = if (receivable) "Aún no registras abonos de este préstamo." else "Aún no registras pagos de este préstamo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(loan.payments, key = { "loan-payment-${it.id}" }) { payment ->
                    FinCard(contentPadding = PaddingValues(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(
                                icon = Icons.Rounded.CheckCircle,
                                tint = if (receivable) colors.receivable else colors.success,
                                background = if (receivable) colors.receivableContainer else colors.successContainer,
                                modifier = Modifier.size(38.dp),
                                iconSize = 18.dp
                            )
                            Spacer(Modifier.width(11.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (receivable) "Abono" else "Pago"} del ${FinanceMath.formatDayMonthYear(LocalDate.parse(payment.paymentDate))}",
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
                                    contentDescription = "Eliminar registro",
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
                    text = if (receivable) {
                        "Los abonos se aplican a los pagos más esperados primero. Lo que te deben no se suma a tu dinero disponible."
                    } else {
                        "Los pagos se aplican a las cuotas más antiguas primero. Si pagas más, se adelantan cuotas futuras."
                    },
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }

    if (showDeleteLoan) {
        ConfirmDialog(
            title = "¿Eliminar este préstamo?",
            message = "Se eliminarán el préstamo con ${loan.loan.counterparty}, sus pagos programados y todo el historial. " +
                "Esta acción no se puede deshacer.",
            confirmText = "Eliminar",
            destructive = true,
            onConfirm = {
                showDeleteLoan = false
                onDelete()
            },
            onDismiss = { showDeleteLoan = false }
        )
    }

    paymentToDelete?.let { payment ->
        ConfirmDialog(
            title = if (receivable) "¿Eliminar este abono?" else "¿Eliminar este pago?",
            message = "Se quitará el registro de ${FinanceMath.formatMoney(payment.amountCents)} y el saldo pendiente aumentará de nuevo.",
            confirmText = "Eliminar",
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
private fun LoanStatTile(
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
            fontWeight = FontWeight.Bold,
            color = valueColor,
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
private fun LoanInstallmentRow(installment: LoanInstallment, totalCount: Int, todayStr: String) {
    val overdue = installment.remainingCents > 0L && installment.dueDate < todayStr
    val partial = installment.paidCents > 0L && installment.remainingCents > 0L
    val paid = installment.isPaid
    val dueDate = runCatching { LocalDate.parse(installment.dueDate) }.getOrNull()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(
            icon = if (paid) Icons.Rounded.CheckCircle else Icons.Rounded.CalendarMonth,
            tint = when {
                paid -> FinTheme.colors.success
                overdue -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            },
            background = when {
                paid -> FinTheme.colors.successContainer
                overdue -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.primaryContainer
            },
            modifier = Modifier.size(36.dp),
            iconSize = 18.dp
        )
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (totalCount == 1) "Pago único" else "Pago ${installment.number} de $totalCount",
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(Modifier.height(2.dp))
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
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = when {
                    paid -> if (installment.isOpeningPaid) "Pagado antes" else "Pagado"
                    overdue -> "Vencido"
                    partial -> "Parcial"
                    else -> "Pendiente"
                },
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    paid -> FinTheme.colors.success
                    overdue -> MaterialTheme.colorScheme.error
                    partial -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontWeight = if (overdue) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}
