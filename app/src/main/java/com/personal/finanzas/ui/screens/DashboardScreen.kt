package com.personal.finanzas.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.finanzas.core.FinanceMath
import com.personal.finanzas.data.AccountView
import com.personal.finanzas.data.CashFlowEvent
import com.personal.finanzas.data.CashFlowKind
import com.personal.finanzas.data.FinanceOverview
import com.personal.finanzas.data.PaymentSource
import com.personal.finanzas.data.RunwayResult
import com.personal.finanzas.data.SafeToSpend
import com.personal.finanzas.data.Snapshot
import com.personal.finanzas.ui.AppTab
import com.personal.finanzas.ui.DebtsTab
import com.personal.finanzas.ui.components.AutoSizeText
import com.personal.finanzas.ui.components.FinCard
import com.personal.finanzas.ui.components.FinChip
import com.personal.finanzas.ui.components.IconBadge
import com.personal.finanzas.ui.components.InfoNote
import com.personal.finanzas.ui.components.InstitutionBadge
import com.personal.finanzas.ui.components.PaymentItemRow
import com.personal.finanzas.ui.components.SectionHeader
import com.personal.finanzas.ui.components.StatusPill
import com.personal.finanzas.ui.components.accountSubtitle
import com.personal.finanzas.ui.components.maskedMoney
import com.personal.finanzas.ui.theme.FinTheme
import java.time.LocalDate

@Composable
fun DashboardScreen(
    overview: FinanceOverview,
    onOpenSettings: () -> Unit,
    onAddAccount: () -> Unit,
    onAddCard: () -> Unit,
    onAddIncome: () -> Unit,
    onSeePayments: () -> Unit,
    onOpenAccount: (Long) -> Unit,
    onOpenCard: (Long) -> Unit,
    onOpenLoan: (Long) -> Unit,
    onOpenRecurring: (Long) -> Unit,
    onGoTab: (AppTab) -> Unit,
    onOpenDebts: (DebtsTab) -> Unit,
    showNotificationPermissionBanner: Boolean = false,
    onRequestNotificationPermission: () -> Unit = {}
) {
    var hidden by rememberSaveable { mutableStateOf(false) }
    val data = overview

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FINANZAS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 2.sp
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = FinanceMath.formatWeekdayDate(data.today),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Ajustes",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        item { HeroBalanceCard(data, hidden) { hidden = !hidden } }

        if (showNotificationPermissionBanner) {
            item { NotificationPermissionBanner(onActivate = onRequestNotificationPermission) }
        }

        if (data.overduePayableCents > 0L) {
            item { OverdueBanner(amountCents = data.overduePayableCents, onSeePayments = onSeePayments) }
        }

        if (data.accounts.isEmpty() && data.cards.isEmpty() && data.loans.isEmpty() &&
            data.incomes.isEmpty() && data.recurringExpenses.isEmpty()
        ) {
            item { GettingStartedCard() }
        }

        item { SafeToSpendCard(data, hidden) }

        item { CashFlowPreviewSection(data = data, hidden = hidden, onSeePayments = onSeePayments) }

        item {
            QuickActionsRow(
                onAddAccount = onAddAccount,
                onAddCard = onAddCard,
                onAddIncome = onAddIncome,
                onSeePayments = onSeePayments
            )
        }

        item {
            UpcomingSection(
                data = data,
                hidden = hidden,
                onSeePayments = onSeePayments,
                onOpenCard = onOpenCard,
                onOpenLoan = onOpenLoan,
                onOpenRecurring = onOpenRecurring
            )
        }

        item {
            AccountsPreview(
                data = data,
                hidden = hidden,
                onOpenAccount = onOpenAccount,
                onSeeAll = { onGoTab(AppTab.ACCOUNTS) },
                onAddAccount = onAddAccount
            )
        }

        item {
            PatrimonyCard(
                data = data,
                hidden = hidden,
                onOpenDebts = onOpenDebts
            )
        }

        if (!hidden && data.snapshots.size >= 2) {
            item { NetWorthChartCard(data.snapshots) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroBalanceCard(
    data: FinanceOverview,
    hidden: Boolean,
    onToggleHidden: () -> Unit
) {
    val extra = FinTheme.colors
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(extra.heroStart, extra.heroEnd)))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = extra.heroAccent.copy(alpha = 0.10f),
                radius = size.width * 0.48f,
                center = Offset(size.width * 1.0f, size.height * 0.05f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.width * 0.34f,
                center = Offset(size.width * 0.92f, size.height * 0.25f)
            )
        }
        Column(modifier = Modifier.padding(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "DISPONIBLE TOTAL",
                    style = MaterialTheme.typography.labelMedium,
                    color = extra.heroMuted,
                    letterSpacing = 1.2.sp
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onToggleHidden, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (hidden) "Mostrar montos" else "Ocultar montos",
                        tint = extra.heroOn.copy(alpha = 0.9f),
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            AutoSizeText(
                text = maskedMoney(data.liquidCents, hidden),
                style = MaterialTheme.typography.displayLarge,
                color = extra.heroOn,
                minFontSize = 24.sp,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            val subtitle = if (data.accounts.isEmpty()) {
                "Agrega tu primera cuenta para ver tu dinero aquí."
            } else {
                val countText = "En ${data.accounts.size} ${if (data.accounts.size == 1) "cuenta" else "cuentas"}"
                if (data.pendingYieldCents > 0L) {
                    "$countText · +${maskedMoney(data.pendingYieldCents, hidden)} de rendimiento est."
                } else {
                    countText
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = extra.heroMuted
            )
            Spacer(Modifier.height(16.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (data.todayYieldCents > 0L) {
                    StatusPill(
                        text = "Hoy +${maskedMoney(data.todayYieldCents, hidden)} est.",
                        containerColor = Color.White.copy(alpha = 0.10f),
                        contentColor = extra.heroAccent,
                        icon = Icons.AutoMirrored.Rounded.TrendingUp
                    )
                }
                val runway = data.runway.withIncomes
                val hasOwedPayments = data.paymentItems.any { !it.isReceivable }
                if (runway.coversHorizon) {
                    StatusPill(
                        text = when {
                            !hasOwedPayments -> "Sin pagos pendientes"
                            data.incomes.isNotEmpty() -> "Pagos cubiertos con ingresos"
                            else -> "Pagos cubiertos 12 meses"
                        },
                        containerColor = Color.White.copy(alpha = 0.10f),
                        contentColor = extra.heroOn.copy(alpha = 0.9f),
                        icon = Icons.Rounded.CheckCircle
                    )
                } else {
                    val end = runway.endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    StatusPill(
                        text = if (end == data.today) "Pagos al límite hoy" else "Pagos hasta ${end?.let { FinanceMath.formatDayMonth(it) } ?: ""}",
                        containerColor = Color.White.copy(alpha = 0.10f),
                        contentColor = extra.heroAccent,
                        icon = Icons.Rounded.Schedule
                    )
                }
            }
        }
    }
}

@Composable
private fun OverdueBanner(amountCents: Long, onSeePayments: () -> Unit) {
    FinCard(
        containerColor = MaterialTheme.colorScheme.errorContainer,
        borderColor = MaterialTheme.colorScheme.errorContainer,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tienes pagos vencidos",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = "${FinanceMath.formatMoney(amountCents)} pendientes por regularizar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                )
            }
            TextButton(onClick = onSeePayments) {
                Text("Ver pagos", color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}

@Composable
private fun NotificationPermissionBanner(onActivate: () -> Unit) {
    FinCard(
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        borderColor = MaterialTheme.colorScheme.secondaryContainer,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Rounded.Notifications,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                background = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                modifier = Modifier.size(40.dp),
                iconSize = 20.dp
            )
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Activa los recordatorios",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Permite las notificaciones para recibir avisos de cortes, pagos y recargos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.82f)
                )
            }
            Spacer(Modifier.width(8.dp))
            FinChip(text = "Activar", selected = true, onClick = onActivate)
        }
    }
}

@Composable
private fun GettingStartedCard() {
    FinCard(containerColor = MaterialTheme.colorScheme.primaryContainer, borderColor = MaterialTheme.colorScheme.primaryContainer) {
        Text(
            text = "Empieza en tres pasos",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Spacer(Modifier.height(10.dp))
        listOf(
            "Agrega tus cuentas: Nu, Mercado Pago, Klar y efectivo.",
            "Registra tarjetas, compras (con o sin MSI) y deudas recurrentes.",
            "Anota préstamos, tu sueldo y activa los recordatorios."
        ).forEachIndexed { index, text ->
            Row(
                modifier = Modifier.padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun SafeToSpendCard(data: FinanceOverview, hidden: Boolean) {
    val safe: SafeToSpend = data.safeToSpend
    val runwayProjection = data.runway
    val withRunway: RunwayResult = runwayProjection.withIncomes
    val withoutRunway: RunwayResult = runwayProjection.withoutIncomes
    val hasIncomes = runwayProjection.hasIncomes
    val hasOwedPayments = data.paymentItems.any { !it.isReceivable }
    val primaryRunway = withRunway
    val primaryEnd = primaryRunway.endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val withoutEnd = withoutRunway.endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val contextText = if (safe.usingIncome) {
        "Hasta tu próximo ingreso · ${FinanceMath.formatDayMonthYear(LocalDate.parse(safe.horizonEndDate))}"
    } else {
        "Próximos ${data.settings.horizonDays} días"
    }
    val paymentsLabel = if (safe.usingIncome) {
        "Pagos hasta el ${FinanceMath.formatDayMonth(LocalDate.parse(safe.horizonEndDate))}"
    } else {
        "Pagos de los próximos ${data.settings.horizonDays} días"
    }
    val runwayTitle: String
    val runwaySubtitle: String
    val runwayOk: Boolean
    when {
        !hasOwedPayments -> {
            runwayTitle = "Sin pagos pendientes registrados"
            runwaySubtitle = "Cuando agregues compras, préstamos o recurrentes te diremos hasta cuándo alcanza."
            runwayOk = true
        }
        hasIncomes -> {
            runwayOk = primaryRunway.coversHorizon
            runwayTitle = when {
                primaryRunway.coversHorizon -> "Con tus ingresos cubres los próximos 12 meses"
                primaryEnd == data.today -> "Con tus ingresos, hoy no se cubren los pagos"
                primaryEnd != null -> "Con tus ingresos, alcanza hasta antes del ${FinanceMath.formatDayMonthYear(primaryEnd)}"
                else -> "Con tus ingresos, cubres los próximos 12 meses"
            }
            runwaySubtitle = when {
                withoutRunway.coversHorizon -> "Sin ingresos nuevos también cubrirías los próximos 12 meses."
                withoutEnd == data.today -> "Sin ingresos nuevos, hoy ya no se cubrirían los pagos."
                withoutEnd != null -> "Sin ingresos nuevos, alcanzaría hasta antes del ${FinanceMath.formatDayMonthYear(withoutEnd)}."
                else -> "Proyección de los próximos 12 meses."
            }
        }
        else -> {
            runwayOk = withoutRunway.coversHorizon
            runwayTitle = when {
                withoutRunway.coversHorizon -> "Cubre los pagos de los próximos 12 meses"
                withoutEnd == data.today -> "Hoy ya no se cubren los pagos"
                withoutEnd != null -> "Alcanza hasta antes del ${FinanceMath.formatDayMonthYear(withoutEnd)}"
                else -> "Sin fecha límite"
            }
            runwaySubtitle = "Sin contar ingresos nuevos. Registra tu sueldo en Agenda → Ingresos para proyectar con ingresos."
        }
    }

    FinCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PUEDES GASTAR",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.1.sp
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = contextText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconBadge(
                icon = Icons.Rounded.Savings,
                tint = MaterialTheme.colorScheme.primary,
                background = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(42.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        AutoSizeText(
            text = maskedMoney(safe.safeCents, hidden),
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.primary,
            minFontSize = 24.sp,
            modifier = Modifier.fillMaxWidth()
        )

        if (safe.overrunCents > 0L) {
            Spacer(Modifier.height(10.dp))
            InfoNote(
                text = "Tus compromisos del periodo superan tu dinero disponible por ${maskedMoney(safe.overrunCents, hidden)}. " +
                    "Revisa tus pagos o ajusta tu colchón en Ajustes.",
                icon = Icons.Rounded.WarningAmber,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        Spacer(Modifier.height(12.dp))

        BreakdownRow(label = "Disponible", value = maskedMoney(safe.liquidCents, hidden))
        Spacer(Modifier.height(7.dp))
        BreakdownRow(label = "− $paymentsLabel", value = maskedMoney(safe.obligationsCents, hidden))
        Spacer(Modifier.height(7.dp))
        BreakdownRow(label = "− Colchón", value = maskedMoney(safe.bufferCents, hidden))
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(
                icon = if (runwayOk) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
                tint = if (runwayOk) FinTheme.colors.success else MaterialTheme.colorScheme.tertiary,
                background = if (runwayOk) FinTheme.colors.successContainer else MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.size(38.dp),
                iconSize = 19.dp
            )
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DURACIÓN DE TU DINERO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.8.sp
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = runwayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = runwaySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CashFlowPreviewSection(
    data: FinanceOverview,
    hidden: Boolean,
    onSeePayments: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = "Flujo proyectado",
            subtitle = if (data.incomes.isEmpty()) {
                "Próximos movimientos · registra tu sueldo para incluir ingresos"
            } else {
                "Próximos movimientos con tus ingresos"
            },
            actionText = "Ver agenda",
            onAction = onSeePayments
        )
        FinCard(contentPadding = PaddingValues(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Hoy",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(52.dp)
                )
                Text(
                    text = "Saldo disponible",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = maskedMoney(data.liquidCents, hidden),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            if (data.cashFlowPreview.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Sin movimientos próximos en los siguientes 90 días.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                data.cashFlowPreview.forEach { event ->
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(Modifier.height(10.dp))
                    CashFlowRow(event = event, today = data.today, hidden = hidden)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Proyección de 90 días. Los ingresos se suman en su fecha y los pagos vencidos se aplican hoy.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CashFlowRow(event: CashFlowEvent, today: LocalDate, hidden: Boolean) {
    val isIncome = event.kind == CashFlowKind.INCOME
    val isOverdue = event.subtitle.startsWith("Vencido")
    val dateLabel = if (isOverdue || event.due == today) "Hoy" else FinanceMath.formatDayMonth(event.due)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = FinanceMath.capitalize(dateLabel),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(52.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = event.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = event.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = if (hidden) "••••••" else if (isIncome) {
                    FinanceMath.formatMoney(event.amountCents, showPlus = true)
                } else {
                    "-${FinanceMath.formatMoney(event.amountCents)}"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isIncome) FinTheme.colors.success else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = "Saldo ${maskedMoney(event.balanceAfterCents, hidden)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BreakdownRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun QuickActionsRow(
    onAddAccount: () -> Unit,
    onAddCard: () -> Unit,
    onAddIncome: () -> Unit,
    onSeePayments: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QuickAction(
            icon = Icons.Rounded.AccountBalanceWallet,
            label = "Cuenta",
            onClick = onAddAccount,
            modifier = Modifier.weight(1f)
        )
        QuickAction(
            icon = Icons.Rounded.CreditCard,
            label = "Tarjeta",
            onClick = onAddCard,
            modifier = Modifier.weight(1f)
        )
        QuickAction(
            icon = Icons.Rounded.Payments,
            label = "Ingreso",
            onClick = onAddIncome,
            modifier = Modifier.weight(1f)
        )
        QuickAction(
            icon = Icons.Rounded.CalendarMonth,
            label = "Agenda",
            onClick = onSeePayments,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun QuickAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconBadge(
            icon = icon,
            tint = MaterialTheme.colorScheme.primary,
            background = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(38.dp),
            iconSize = 19.dp,
            shape = CircleShape
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun UpcomingSection(
    data: FinanceOverview,
    hidden: Boolean,
    onSeePayments: () -> Unit,
    onOpenCard: (Long) -> Unit,
    onOpenLoan: (Long) -> Unit,
    onOpenRecurring: (Long) -> Unit
) {
    val items = (data.overduePayable + data.upcomingPayable).take(3)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = "Próximos pagos",
            subtitle = if (items.isEmpty()) null else "Lo que viene en tu agenda",
            actionText = if (data.paymentItems.any { !it.isReceivable }) "Ver todos" else null,
            onAction = if (data.paymentItems.any { !it.isReceivable }) onSeePayments else null
        )
        if (items.isEmpty()) {
            FinCard(contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        icon = Icons.Rounded.CheckCircle,
                        tint = FinTheme.colors.success,
                        background = FinTheme.colors.successContainer,
                        modifier = Modifier.size(40.dp),
                        iconSize = 20.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Sin pagos próximos", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Cuando registres compras, MSI o préstamos verás aquí sus vencimientos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items.forEach { item ->
                PaymentItemRow(
                    item = item,
                    today = data.today,
                    onClick = {
                        when (item.source) {
                            PaymentSource.CARD -> onOpenCard(item.sourceId)
                            PaymentSource.LOAN -> onOpenLoan(item.sourceId)
                            PaymentSource.RECURRING -> onOpenRecurring(item.sourceId)
                        }
                    },
                    masked = hidden
                )
            }
        }
    }
}

@Composable
private fun AccountsPreview(
    data: FinanceOverview,
    hidden: Boolean,
    onOpenAccount: (Long) -> Unit,
    onSeeAll: () -> Unit,
    onAddAccount: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            title = "Tus cuentas",
            subtitle = if (data.accounts.isEmpty()) null else "${FinanceMath.formatMoney(data.liquidCents)} disponibles",
            actionText = if (data.accounts.isEmpty()) null else "Ver todas",
            onAction = if (data.accounts.isEmpty()) null else onSeeAll
        )
        if (data.accounts.isEmpty()) {
            FinCard(onClick = onAddAccount, contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        icon = Icons.Rounded.Add,
                        tint = MaterialTheme.colorScheme.primary,
                        background = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp),
                        iconSize = 20.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Agregar tu primera cuenta", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Nu, Mercado Pago, Klar, efectivo o donde guardes dinero.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            FinCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
                data.accounts.take(4).forEachIndexed { index, account ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                    AccountPreviewRow(account = account, hidden = hidden, onClick = { onOpenAccount(account.account.id) })
                }
                if (data.accounts.size > 4) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Text(
                        text = "y ${data.accounts.size - 4} cuentas más",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountPreviewRow(account: AccountView, hidden: Boolean, onClick: () -> Unit) {
    val a = account.account
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        InstitutionBadge(name = a.institution, size = 38.dp)
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = a.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (a.hasYield) "${accountSubtitle(a.name, a.institution, a.type.label)} · ${FinanceMath.formatRate(a.annualRateBps)} anual" else accountSubtitle(a.name, a.institution, a.type.label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = maskedMoney(account.totalCents, hidden),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (a.hasYield) {
                Text(
                    text = if (account.pendingYieldCents > 0L) "+${maskedMoney(account.pendingYieldCents, hidden)} est." else "Hoy +${maskedMoney(account.todayYieldCents, hidden)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = FinTheme.colors.success
                )
            }
        }
    }
}

@Composable
private fun PatrimonyCard(
    data: FinanceOverview,
    hidden: Boolean,
    onOpenDebts: (DebtsTab) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title = "Patrimonio", subtitle = "Lo que tienes menos lo que debes")
        FinCard {
            Text(
                text = "PATRIMONIO NETO",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(4.dp))
            AutoSizeText(
                text = maskedMoney(data.netWorthCents, hidden),
                style = MaterialTheme.typography.headlineLarge,
                color = if (data.netWorthCents >= 0L) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                minFontSize = 20.sp,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "Disponible + por cobrar − deudas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PatrimonyTile(
                    label = "DEUDAS TOTALES",
                    value = maskedMoney(data.totalDebtCents, hidden),
                    helper = "Tarjetas ${maskedMoney(data.cardDebtCents, hidden)} · Préstamos ${maskedMoney(data.owedLoansCents, hidden)}",
                    valueColor = if (data.totalDebtCents > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    onClick = { onOpenDebts(DebtsTab.CARDS) },
                    modifier = Modifier.weight(1f)
                )
                PatrimonyTile(
                    label = "POR COBRAR",
                    value = maskedMoney(data.receivableCents, hidden),
                    helper = "Dinero que prestaste",
                    valueColor = FinTheme.colors.receivable,
                    onClick = { onOpenDebts(DebtsTab.LENT) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PatrimonyTile(
    label: String,
    value: String,
    helper: String,
    valueColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 0.6.sp
        )
        Spacer(Modifier.height(4.dp))
        AutoSizeText(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            minFontSize = 13.sp,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(4.dp))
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
private fun NetWorthChartCard(snapshots: List<Snapshot>) {
    val lineColor = MaterialTheme.colorScheme.primary
    FinCard {
        Text("Evolución del patrimonio", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Tus últimos ${snapshots.size} registros diarios",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        val values = snapshots.map { it.netCents.toFloat() }
        val rawMin = values.minOrNull() ?: 0f
        val rawMax = values.maxOrNull() ?: 1f
        val range = (rawMax - rawMin).let { if (it == 0f) 1f else it }
        val min = rawMin - range * 0.15f
        val max = rawMax + range * 0.15f
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
        ) {
            val w = size.width
            val h = size.height
            val pad = 6.dp.toPx()
            val usable = h - pad * 2
            val stepX = if (values.size > 1) w / (values.size - 1) else 0f
            fun point(index: Int): Offset {
                val x = if (values.size > 1) index * stepX else w / 2f
                val normalized = (values[index] - min) / (max - min)
                return Offset(x, pad + usable * (1f - normalized))
            }
            if (values.size == 1) {
                drawCircle(color = lineColor, radius = 5.dp.toPx(), center = point(0))
            } else {
                val line = Path()
                val fill = Path()
                for (i in values.indices) {
                    val p = point(i)
                    if (i == 0) {
                        line.moveTo(p.x, p.y)
                        fill.moveTo(p.x, h)
                        fill.lineTo(p.x, p.y)
                    } else {
                        line.lineTo(p.x, p.y)
                        fill.lineTo(p.x, p.y)
                    }
                }
                fill.lineTo(w, h)
                fill.close()
                drawPath(
                    path = fill,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.22f), lineColor.copy(alpha = 0.0f)),
                        startY = pad,
                        endY = h
                    )
                )
                drawPath(
                    path = line,
                    color = lineColor,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                val last = point(values.lastIndex)
                drawCircle(color = lineColor.copy(alpha = 0.18f), radius = 8.dp.toPx(), center = last)
                drawCircle(color = lineColor, radius = 4.dp.toPx(), center = last)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = runCatching { FinanceMath.formatDayMonth(LocalDate.parse(snapshots.first().date)) }.getOrDefault(""),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = runCatching { FinanceMath.formatDayMonth(LocalDate.parse(snapshots.last().date)) }.getOrDefault(""),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
