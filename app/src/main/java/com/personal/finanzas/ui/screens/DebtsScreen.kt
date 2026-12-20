package com.personal.finanzas.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.finanzas.core.FinanceMath
import com.personal.finanzas.data.CardView
import com.personal.finanzas.data.FinanceOverview
import com.personal.finanzas.data.LoanView
import com.personal.finanzas.data.RecurringExpenseView
import com.personal.finanzas.ui.DebtsTab
import com.personal.finanzas.ui.components.AutoSizeText
import com.personal.finanzas.ui.components.EmptyState
import com.personal.finanzas.ui.components.FinCard
import com.personal.finanzas.ui.components.FinSegmented
import com.personal.finanzas.ui.components.IconBadge
import com.personal.finanzas.ui.components.InfoNote
import com.personal.finanzas.ui.components.PageHeader
import com.personal.finanzas.ui.components.StatusPill
import com.personal.finanzas.ui.components.institutionColor
import com.personal.finanzas.ui.theme.FinTheme
import java.time.LocalDate

@Composable
fun DebtsScreen(
    overview: FinanceOverview,
    selectedTab: DebtsTab,
    onTabChange: (DebtsTab) -> Unit,
    onOpenCard: (Long) -> Unit,
    onOpenLoan: (Long) -> Unit,
    onOpenRecurring: (Long) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PageHeader(
                title = "Deudas",
                subtitle = "Tarjetas, préstamos y dinero por cobrar."
            )
        }
        item {
            FinSegmented(
                options = DebtsTab.entries.map { it.label },
                selectedIndex = selectedTab.ordinal,
                onSelect = { onTabChange(DebtsTab.entries[it]) }
            )
        }

        when (selectedTab) {
            DebtsTab.CARDS -> {
                val totalOverdue = overview.cards.sumOf { it.overdueCents }
                item {
                    DebtsSummaryCard(
                        label = "DEUDA TOTAL EN TARJETAS",
                        amountCents = overview.cardDebtCents,
                        helper = when {
                            overview.cards.isEmpty() -> "Aún no tienes tarjetas registradas"
                            totalOverdue > 0L -> "${overview.cards.size} ${if (overview.cards.size == 1) "tarjeta" else "tarjetas"} · ${FinanceMath.formatMoney(totalOverdue)} vencidos"
                            else -> "${overview.cards.size} ${if (overview.cards.size == 1) "tarjeta" else "tarjetas"} · al día"
                        },
                        icon = Icons.Rounded.CreditCard,
                        container = MaterialTheme.colorScheme.primaryContainer,
                        content = MaterialTheme.colorScheme.onPrimaryContainer,
                        accent = MaterialTheme.colorScheme.primary,
                        accentBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                    )
                }
                if (overview.cards.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Rounded.CreditCard,
                            title = "Sin tarjetas por ahora",
                            body = "Agrega tu primera tarjeta de crédito con su día de corte y fecha límite. " +
                                "Después podrás registrar compras, MSI y pagos. Usa el botón «Nueva tarjeta»."
                        )
                    }
                } else {
                    items(overview.cards, key = { it.card.id }) { card ->
                        CreditCardVisual(card = card, today = overview.today, onClick = { onOpenCard(card.card.id) })
                    }
                    item {
                        InfoNote(
                            text = "Cada compra a contado suma deuda corriente; cada compra MSI genera sus mensualidades. " +
                                "Los pagos se aplican siempre a lo más antiguo."
                        )
                    }
                }
            }

            DebtsTab.OWED -> {
                item {
                    DebtsSummaryCard(
                        label = "DEBO EN PRÉSTAMOS",
                        amountCents = overview.owedLoansCents,
                        helper = if (overview.owedLoans.isEmpty()) "Sin préstamos registrados" else "${overview.owedLoans.size} ${if (overview.owedLoans.size == 1) "préstamo activo" else "préstamos activos"}",
                        icon = Icons.Rounded.AccountBalance,
                        container = MaterialTheme.colorScheme.tertiaryContainer,
                        content = MaterialTheme.colorScheme.onTertiaryContainer,
                        accent = MaterialTheme.colorScheme.tertiary,
                        accentBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                    )
                }
                if (overview.owedLoans.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Rounded.AccountBalance,
                            title = "Sin préstamos que debas",
                            body = "Registra un préstamo bancario, personal o con un amigo. Anota a quién le debes, cuánto y cuándo pagarás. " +
                                "Usa el botón «Nuevo préstamo»."
                        )
                    }
                } else {
                    items(overview.owedLoans, key = { it.loan.id }) { loan ->
                        LoanListCard(loan = loan, today = overview.today, onClick = { onOpenLoan(loan.loan.id) })
                    }
                }
            }

            DebtsTab.LENT -> {
                item {
                    DebtsSummaryCard(
                        label = "ME DEBEN",
                        amountCents = overview.receivableCents,
                        helper = if (overview.lentLoans.isEmpty()) "Sin dinero por cobrar" else "${overview.lentLoans.size} ${if (overview.lentLoans.size == 1) "préstamo por cobrar" else "préstamos por cobrar"} · no es dinero disponible",
                        icon = Icons.Rounded.Payments,
                        container = FinTheme.colors.receivableContainer,
                        content = FinTheme.colors.onReceivableContainer,
                        accent = FinTheme.colors.receivable,
                        accentBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                    )
                }
                if (overview.lentLoans.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Rounded.Payments,
                            title = "No te deben dinero",
                            body = "Si prestaste dinero a alguien, regístralo aquí con la persona, el monto y la fecha. " +
                                "Lo que te deben se muestra aparte y no se suma a tu dinero disponible."
                        )
                    }
                } else {
                    items(overview.lentLoans, key = { it.loan.id }) { loan ->
                        LoanListCard(loan = loan, today = overview.today, onClick = { onOpenLoan(loan.loan.id) })
                    }
                    item {
                        InfoNote(
                            text = "Este dinero no forma parte de tu «Disponible total» porque todavía no está en tus cuentas. " +
                                "Sí se considera en tu patrimonio neto."
                        )
                    }
                }
            }

            DebtsTab.RECURRING -> {
                val next = overview.recurringExpenses.minByOrNull { it.nextDate }
                item {
                    DebtsSummaryCard(
                        label = "DEUDAS RECURRENTES AL MES",
                        amountCents = overview.recurringMonthlyCents,
                        helper = when {
                            overview.recurringExpenses.isEmpty() -> "Sin deudas recurrentes registradas"
                            next != null -> "${overview.recurringExpenses.size} ${if (overview.recurringExpenses.size == 1) "concepto" else "conceptos"} · próximo: ${next.expense.name} el ${FinanceMath.formatDayMonth(LocalDate.parse(next.nextDate))}"
                            else -> "${overview.recurringExpenses.size} conceptos"
                        },
                        icon = Icons.Rounded.Autorenew,
                        container = MaterialTheme.colorScheme.secondaryContainer,
                        content = MaterialTheme.colorScheme.onSecondaryContainer,
                        accent = MaterialTheme.colorScheme.primary,
                        accentBg = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                    )
                }
                if (overview.recurringExpenses.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Rounded.Autorenew,
                            title = "Sin deudas recurrentes",
                            body = "Registra renta, servicios, suscripciones o plataformas que pagas cada mes. " +
                                "Solo necesitas el concepto, el monto y el día de pago. Usa el botón «Nuevo recurrente»."
                        )
                    }
                } else {
                    items(overview.recurringExpenses, key = { "recurring-${it.expense.id}" }) { recurring ->
                        RecurringListCard(
                            recurring = recurring,
                            today = overview.today,
                            onClick = { onOpenRecurring(recurring.expense.id) }
                        )
                    }
                    item {
                        InfoNote(
                            text = "Las deudas recurrentes se consideran mes a mes en tu agenda, gasto seguro, flujo y recordatorios. " +
                                "Si el día de pago ya pasó este mes, la próxima fecha se calcula para el mes siguiente."
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DebtsSummaryCard(
    label: String,
    amountCents: Long,
    helper: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    container: Color,
    content: Color,
    accent: Color,
    accentBg: Color
) {
    FinCard(containerColor = container, borderColor = container) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = content.copy(alpha = 0.72f),
                    letterSpacing = 1.1.sp
                )
                Spacer(Modifier.height(4.dp))
                AutoSizeText(
                    text = FinanceMath.formatMoney(amountCents),
                    style = MaterialTheme.typography.displaySmall,
                    color = content,
                    minFontSize = 20.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.width(12.dp))
            IconBadge(
                icon = icon,
                tint = accent,
                background = accentBg,
                modifier = Modifier.size(44.dp),
                iconSize = 22.dp
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = helper,
            style = MaterialTheme.typography.bodySmall,
            color = content.copy(alpha = 0.78f)
        )
    }
}

@Composable
private fun CreditCardVisual(card: CardView, today: LocalDate, onClick: () -> Unit) {
    val base = institutionColor(card.card.issuer)
    val start = lerp(base, Color.Black, 0.38f)
    val shape = RoundedCornerShape(26.dp)
    val cutDate = runCatching { LocalDate.parse(card.nextCutDate) }.getOrNull()
    val dueDate = runCatching { LocalDate.parse(card.nextDueCalendarDate) }.getOrNull()
    val nextPaymentDate = card.nextDueDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(start, base)))
            .clickable(onClick = onClick)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = size.width * 0.45f,
                center = Offset(size.width * 1.02f, size.height * 0.08f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.width * 0.3f,
                center = Offset(size.width * 0.86f, size.height * 0.32f)
            )
        }
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(
                    text = card.card.issuer.uppercase(),
                    containerColor = Color.White.copy(alpha = 0.16f),
                    contentColor = Color.White
                )
                Spacer(Modifier.weight(1f))
                Icon(
                    imageVector = Icons.Rounded.CreditCard,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.82f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = card.card.name,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "DEUDA TOTAL",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.7f),
                letterSpacing = 1.1.sp
            )
            Spacer(Modifier.height(2.dp))
            AutoSizeText(
                text = FinanceMath.formatMoney(card.totalDebtCents),
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
                minFontSize = 20.sp,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "CORTE",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.62f),
                        letterSpacing = 0.8.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (cutDate != null) "${FinanceMath.formatDayMonth(cutDate)} · ${FinanceMath.relativeEventLabel(cutDate, today).lowercase()}" else "—",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "LÍMITE DE PAGO",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.62f),
                        letterSpacing = 0.8.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (dueDate != null) "${FinanceMath.formatDayMonth(dueDate)} · ${FinanceMath.relativeEventLabel(dueDate, today).lowercase()}" else "—",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (card.requiredNowCents > 0L) "PRÓXIMO PAGO" else "ESTADO",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.62f),
                        letterSpacing = 0.8.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (card.requiredNowCents > 0L) {
                            "${FinanceMath.formatMoney(card.requiredNowCents)} · ${nextPaymentDate?.let { FinanceMath.formatDayMonth(it) } ?: "pendiente"}"
                        } else {
                            "Sin pagos pendientes"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                if (card.overdueCents > 0L) {
                    StatusPill(
                        text = "Vencido ${FinanceMath.formatMoney(card.overdueCents)}",
                        containerColor = Color(0xFFFFE2A8),
                        contentColor = Color(0xFF5B2E00),
                        icon = Icons.Rounded.WarningAmber
                    )
                } else {
                    StatusPill(
                        text = "Al día",
                        containerColor = Color(0xFFC7F27A),
                        contentColor = Color(0xFF0F3D2E),
                        icon = Icons.Rounded.CheckCircle
                    )
                }
            }
        }
    }
}

@Composable
private fun LoanListCard(loan: LoanView, today: LocalDate, onClick: () -> Unit) {
    val colors = FinTheme.colors
    val receivable = loan.isReceivable
    val accent = if (receivable) colors.receivable else MaterialTheme.colorScheme.tertiary
    val accentBg = if (receivable) colors.receivableContainer else MaterialTheme.colorScheme.tertiaryContainer
    val progress = if (loan.totalCents > 0L) (loan.paidCents.toFloat() / loan.totalCents.toFloat()).coerceIn(0f, 1f) else 0f

    FinCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = if (receivable) Icons.Rounded.Payments else Icons.Rounded.Person,
                tint = accent,
                background = accentBg,
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = loan.loan.counterparty,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = loan.loan.description.ifBlank { if (receivable) "Préstamo que hiciste" else "Préstamo personal" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = FinanceMath.formatMoney(loan.remainingCents),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (receivable) colors.receivable else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = if (loan.isSettled) "Liquidado" else if (receivable) "por cobrar" else "pendiente",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(2.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (loan.totalCents > 0L) {
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = if (receivable) colors.receivable else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Pagado ${FinanceMath.formatMoney(loan.paidCents)} de ${FinanceMath.formatMoney(loan.totalCents)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                when {
                    loan.overdueCents > 0L -> StatusPill(
                        text = if (receivable) "Vencido ${FinanceMath.formatMoney(loan.overdueCents)}" else "Vencido ${FinanceMath.formatMoney(loan.overdueCents)}",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        icon = Icons.Rounded.WarningAmber
                    )
                    loan.nextDueDate != null && loan.nextDueCents > 0L -> Text(
                        text = "Próx. ${FinanceMath.formatDayMonth(LocalDate.parse(loan.nextDueDate))}: ${FinanceMath.formatMoney(loan.nextDueCents)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    loan.isSettled -> StatusPill(
                        text = if (receivable) "Cobrado" else "Liquidado",
                        containerColor = colors.successContainer,
                        contentColor = colors.onSuccessContainer,
                        icon = Icons.Rounded.CheckCircle
                    )
                }
            }
        }
    }
}


@Composable
private fun RecurringListCard(recurring: RecurringExpenseView, today: LocalDate, onClick: () -> Unit) {
    val expense = recurring.expense
    val nextDate = runCatching { LocalDate.parse(recurring.nextDate) }.getOrNull()
    FinCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Rounded.Autorenew,
                tint = MaterialTheme.colorScheme.tertiary,
                background = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = expense.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append("Cada mes el día ${expense.paymentDay}")
                        if (nextDate != null) {
                            append(" · próximo ${FinanceMath.formatDayMonth(nextDate)}")
                            val relative = FinanceMath.relativeEventLabel(nextDate, today)
                            if (relative != "Hoy") append(" (${relative.lowercase()})")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = FinanceMath.formatMoney(expense.amountCents),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = "al mes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(2.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (expense.notes.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = expense.notes,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
