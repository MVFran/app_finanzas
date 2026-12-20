package com.personal.finanzas.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.finanzas.core.FinanceMath
import com.personal.finanzas.data.FinanceOverview
import com.personal.finanzas.data.IncomeOccurrence
import com.personal.finanzas.data.IncomeView
import com.personal.finanzas.data.PaymentItem
import com.personal.finanzas.ui.PaymentsFilter
import com.personal.finanzas.ui.PaymentsView
import com.personal.finanzas.ui.components.EmptyState
import com.personal.finanzas.ui.components.FinCard
import com.personal.finanzas.ui.components.FinChip
import com.personal.finanzas.ui.components.FinSegmented
import com.personal.finanzas.ui.components.IconBadge
import com.personal.finanzas.ui.components.InfoNote
import com.personal.finanzas.ui.components.PageHeader
import com.personal.finanzas.ui.components.PaymentItemRow
import com.personal.finanzas.ui.components.SectionHeader
import com.personal.finanzas.ui.components.StatusPill
import com.personal.finanzas.ui.theme.FinTheme
import java.time.LocalDate
import java.time.YearMonth

private data class AgendaRow(
    val date: LocalDate,
    val payment: PaymentItem? = null,
    val income: IncomeOccurrence? = null
)

@Composable
fun PaymentsScreen(
    overview: FinanceOverview,
    view: PaymentsView,
    filter: PaymentsFilter,
    onViewChange: (PaymentsView) -> Unit,
    onFilterChange: (PaymentsFilter) -> Unit,
    onOpenPayment: (PaymentItem) -> Unit,
    onOpenIncome: (Long) -> Unit
) {
    val today = overview.today
    val filteredPayments = remember(overview.paymentItems, filter, today) {
        overview.paymentItems.filter { paymentMatchesFilter(it, filter, today) }
    }
    val filteredIncomes = remember(overview.incomeOccurrences, filter) {
        if (filter == PaymentsFilter.ALL || filter == PaymentsFilter.INCOME) overview.incomeOccurrences else emptyList()
    }
    val currentMonth = YearMonth.from(today)
    var monthText by rememberSaveable { mutableStateOf(currentMonth.toString()) }
    var selectedDateText by rememberSaveable { mutableStateOf(today.toString()) }
    val calMonth = runCatching { YearMonth.parse(monthText) }.getOrDefault(currentMonth)
    val selectedDate = runCatching { LocalDate.parse(selectedDateText) }.getOrDefault(today)
    val paymentsByDay = remember(filteredPayments) { filteredPayments.groupBy { it.due } }
    val incomesByDay = remember(filteredIncomes) { filteredIncomes.groupBy { it.due } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PageHeader(
                title = "Agenda",
                subtitle = "Pagos, ingresos y calendario."
            )
        }

        item { AgendaSummaryCard(overview) }

        item {
            FinSegmented(
                options = PaymentsView.entries.map { it.label },
                selectedIndex = view.ordinal,
                onSelect = { onViewChange(PaymentsView.entries[it]) }
            )
        }

        if (view != PaymentsView.INCOMES) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PaymentsFilter.entries.forEach { option ->
                        FinChip(
                            text = option.label,
                            selected = filter == option,
                            onClick = { onFilterChange(option) }
                        )
                    }
                }
            }
        }

        when (view) {
            PaymentsView.INCOMES -> {
                val nextIncome = overview.incomes.minByOrNull { it.nextOccurrenceDate }
                if (overview.incomes.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Rounded.Payments,
                            title = "Aún no registras ingresos",
                            body = "Agrega tu sueldo u otros ingresos recurrentes con su monto mensual y frecuencia. " +
                                "Así la app podrá decirte cuánto tendrás disponible en cada fecha. Usa el botón «Agregar ingreso»."
                        )
                    }
                } else {
                    item {
                        IncomeSummaryCard(
                            monthlyTotalCents = overview.totalIncomeMonthlyCents,
                            count = overview.incomes.size,
                            nextIncome = nextIncome
                        )
                    }
                    items(overview.incomes, key = { "income-${it.income.id}" }) { income ->
                        IncomeCard(income = income, onClick = { onOpenIncome(income.income.id) })
                    }
                    item {
                        InfoNote(
                            text = "Capturas el total mensual y la app lo divide entre 2 (quincenal) o 4 (semanal). " +
                                "Los pagos se proyectan cada 14 o 7 días desde la fecha indicada; algunos meses pueden tener un pago extra. " +
                                "Los ingresos no se suman a tu saldo hasta que los recibes y actualizas tus cuentas."
                        )
                    }
                }
            }

            PaymentsView.MOVEMENTS -> {
                val entries = ArrayList<AgendaRow>()
                filteredPayments.forEach { entries.add(AgendaRow(date = it.due, payment = it)) }
                filteredIncomes.forEach { entries.add(AgendaRow(date = it.due, income = it)) }
                if (entries.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Rounded.CheckCircle,
                            title = "Sin movimientos en esta vista",
                            body = filterEmptyMessage(filter)
                        )
                    }
                } else {
                    val overdue = entries
                        .filter { it.payment != null && !it.payment.isReceivable && it.date.isBefore(today) }
                        .sortedWith(compareBy<AgendaRow> { it.date }.thenBy { it.payment?.sourceName?.lowercase() ?: "" })
                    val upcoming = entries
                        .filterNot { it.payment != null && !it.payment.isReceivable && it.date.isBefore(today) }
                        .sortedWith(
                            compareBy<AgendaRow> { it.date }
                                .thenBy { if (it.income != null) 0 else 1 }
                                .thenBy { (it.income?.name ?: it.payment?.sourceName ?: "").lowercase() }
                        )
                    if (overdue.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Vencidos",
                                subtitle = if (overdue.size == 1) "1 pago requiere atención" else "${overdue.size} pagos requieren atención"
                            )
                        }
                        items(overdue, key = { "overdue-${it.payment?.key}" }) { row ->
                            val payment = row.payment ?: return@items
                            PaymentItemRow(item = payment, today = today, onClick = { onOpenPayment(payment) }, includeDate = true)
                        }
                    }
                    val byMonth = upcoming.groupBy { YearMonth.from(it.date) }.toSortedMap()
                    byMonth.forEach { (month, rows) ->
                        item(key = "month-$month") {
                            MonthHeader(month = month, rows = rows)
                        }
                        items(rows, key = { row ->
                            if (row.income != null) "inc-${row.income.incomeId}-${row.income.dueDate}"
                            else "pay-${row.payment?.key}"
                        }) { row ->
                            if (row.income != null) {
                                IncomeOccurrenceRow(occurrence = row.income, today = today, onClick = { onOpenIncome(row.income.incomeId) })
                            } else {
                                val payment = row.payment ?: return@items
                                PaymentItemRow(item = payment, today = today, onClick = { onOpenPayment(payment) }, includeDate = true)
                            }
                        }
                    }
                }
            }

            PaymentsView.CALENDAR -> {
                item {
                    CalendarCard(
                        month = calMonth,
                        today = today,
                        selectedDate = selectedDate,
                        paymentsByDay = paymentsByDay,
                        incomesByDay = incomesByDay,
                        onPrevMonth = {
                            val prev = calMonth.minusMonths(1)
                            monthText = prev.toString()
                            selectedDateText = if (prev == currentMonth) today.toString() else prev.atDay(1).toString()
                        },
                        onNextMonth = {
                            val next = calMonth.plusMonths(1)
                            monthText = next.toString()
                            selectedDateText = if (next == currentMonth) today.toString() else next.atDay(1).toString()
                        },
                        onSelectDate = { selectedDateText = it.toString() }
                    )
                }
                item {
                    SectionHeader(
                        title = "Movimientos del ${FinanceMath.formatDayMonthYear(selectedDate)}",
                        subtitle = FinanceMath.capitalize(FinanceMath.formatWeekdayDate(selectedDate))
                    )
                }
                val dayPayments = paymentsByDay[selectedDate].orEmpty()
                val dayIncomes = incomesByDay[selectedDate].orEmpty()
                if (dayPayments.isEmpty() && dayIncomes.isEmpty()) {
                    item {
                        FinCard(contentPadding = PaddingValues(16.dp)) {
                            Text(
                                text = "Sin movimientos para este día.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(dayIncomes, key = { "cal-inc-${it.incomeId}-${it.dueDate}" }) { income ->
                        IncomeOccurrenceRow(occurrence = income, today = today, onClick = { onOpenIncome(income.incomeId) }, includeDate = false)
                    }
                    items(dayPayments, key = { "cal-pay-${it.key}" }) { payment ->
                        PaymentItemRow(item = payment, today = today, onClick = { onOpenPayment(payment) }, includeDate = false)
                    }
                }
            }
        }

        item {
            InfoNote(
                text = "Toca cualquier movimiento para ver la tarjeta, el préstamo, la deuda recurrente o el ingreso completo.",
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

private fun paymentMatchesFilter(item: PaymentItem, filter: PaymentsFilter, today: LocalDate): Boolean {
    return when (filter) {
        PaymentsFilter.ALL -> true
        PaymentsFilter.PAYABLE -> !item.isReceivable
        PaymentsFilter.RECEIVABLE -> item.isReceivable
        PaymentsFilter.INCOME -> false
        PaymentsFilter.OVERDUE -> !item.isReceivable && item.due.isBefore(today)
    }
}

private fun filterEmptyMessage(filter: PaymentsFilter): String = when (filter) {
    PaymentsFilter.ALL -> "Cuando registres compras, MSI, préstamos, recurrentes o ingresos, aquí verás tus fechas."
    PaymentsFilter.PAYABLE -> "No tienes pagos pendientes por pagar."
    PaymentsFilter.RECEIVABLE -> "No tienes pagos por cobrar registrados."
    PaymentsFilter.INCOME -> "Registra tu sueldo en la vista Ingresos para verlo aquí."
    PaymentsFilter.OVERDUE -> "No tienes pagos vencidos. ¡Vas al día!"
}

@Composable
private fun AgendaSummaryCard(overview: FinanceOverview) {
    val today = overview.today
    val owed = overview.paymentItems.filter { !it.isReceivable }
    val overdueTotal = owed.filter { it.due.isBefore(today) }.sumOf { it.amountCents }
    val next = owed.firstOrNull { !it.due.isBefore(today) }
    val nextIncome = overview.incomeOccurrences.firstOrNull()

    FinCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PRÓXIMO PAGO",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.1.sp
                )
                Spacer(Modifier.height(4.dp))
                if (next != null) {
                    Text(
                        text = FinanceMath.formatMoney(next.amountCents),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${next.sourceName} · ${FinanceMath.formatDayMonthYear(next.due)} · " +
                            FinanceMath.relativeDueLabel(next.due, today).lowercase().replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Sin pagos pendientes",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "Cuando tengas próximos vencimientos, los verás aquí.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            IconBadge(
                icon = Icons.Rounded.CalendarMonth,
                tint = MaterialTheme.colorScheme.primary,
                background = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(46.dp)
            )
        }
        if (nextIncome != null) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(FinTheme.colors.successContainer)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBadge(
                    icon = Icons.Rounded.Payments,
                    tint = FinTheme.colors.success,
                    background = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                    modifier = Modifier.size(34.dp),
                    iconSize = 17.dp
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Próximo ingreso: ${nextIncome.name}",
                        style = MaterialTheme.typography.titleSmall,
                        color = FinTheme.colors.onSuccessContainer
                    )
                    Text(
                        text = "${FinanceMath.formatDayMonthYear(nextIncome.due)} · " +
                            FinanceMath.relativeEventLabel(nextIncome.due, today).lowercase().replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.bodySmall,
                        color = FinTheme.colors.onSuccessContainer.copy(alpha = 0.8f)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = FinanceMath.formatMoney(nextIncome.amountCents, showPlus = true),
                    style = MaterialTheme.typography.titleMedium,
                    color = FinTheme.colors.success
                )
            }
        }
        if (overdueTotal > 0L) {
            Spacer(Modifier.height(12.dp))
            InfoNote(
                text = "Tienes ${FinanceMath.formatMoney(overdueTotal)} en pagos vencidos. Regularízalos para evitar más intereses y comisiones.",
                icon = Icons.Rounded.WarningAmber,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

@Composable
private fun IncomeSummaryCard(monthlyTotalCents: Long, count: Int, nextIncome: IncomeView?) {
    FinCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        borderColor = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "INGRESOS MENSUALES",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                    letterSpacing = 1.1.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = FinanceMath.formatMoney(monthlyTotalCents),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.width(10.dp))
            IconBadge(
                icon = Icons.Rounded.Payments,
                tint = MaterialTheme.colorScheme.primary,
                background = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                modifier = Modifier.size(44.dp),
                iconSize = 21.dp
            )
        }
        Spacer(Modifier.height(6.dp))
        val helper = if (nextIncome == null) {
            "$count ${if (count == 1) "ingreso registrado" else "ingresos registrados"}"
        } else {
            "$count ${if (count == 1) "ingreso" else "ingresos"} · próximo: ${nextIncome.income.name} el " +
                "${FinanceMath.formatDayMonthYear(LocalDate.parse(nextIncome.nextOccurrenceDate))} por " +
                FinanceMath.formatMoney(nextIncome.nextPaymentCents)
        }
        Text(
            text = helper,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
        )
    }
}

@Composable
private fun IncomeCard(income: IncomeView, onClick: () -> Unit) {
    val data = income.income
    val displayAmount = if (data.frequency.paymentsPerMonth == 1) data.monthlyAmountCents else income.perPaymentCents
    FinCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Rounded.Payments,
                tint = MaterialTheme.colorScheme.primary,
                background = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = data.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        text = data.frequency.label,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = buildString {
                        append("Total mensual ${FinanceMath.formatMoney(data.monthlyAmountCents)}")
                        if (data.frequency.paymentsPerMonth > 1) {
                            append(" · ${data.frequency.paymentsPerMonth} pagos de ${FinanceMath.formatMoney(income.perPaymentCents)}")
                            if (income.perPaymentVaries) append(" (aprox.)")
                        }
                        append(" · Próximo ${FinanceMath.formatDayMonthYear(LocalDate.parse(income.nextOccurrenceDate))}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = FinanceMath.formatMoney(displayAmount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = if (data.frequency.paymentsPerMonth == 1) "al mes" else "por pago",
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
    }
}

@Composable
private fun IncomeOccurrenceRow(
    occurrence: IncomeOccurrence,
    today: LocalDate,
    onClick: () -> Unit,
    includeDate: Boolean = true
) {
    val relative = FinanceMath.relativeDueLabel(occurrence.due, today, receivable = true)
    val secondary = buildString {
        append("Ingreso · ${occurrence.frequency.label} · $relative")
        if (includeDate) append(" · ${FinanceMath.formatDayMonth(occurrence.due)}")
    }
    FinCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = Icons.Rounded.Payments,
                tint = FinTheme.colors.success,
                background = FinTheme.colors.successContainer,
                modifier = Modifier.size(42.dp),
                iconSize = 20.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = occurrence.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = secondary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = FinanceMath.formatMoney(occurrence.amountCents, showPlus = true),
                style = MaterialTheme.typography.titleMedium,
                color = FinTheme.colors.success,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MonthHeader(month: YearMonth, rows: List<AgendaRow>) {
    val owed = rows.filter { it.payment != null && !it.payment.isReceivable }.sumOf { it.payment?.amountCents ?: 0L }
    val receivable = rows.filter { it.payment != null && it.payment.isReceivable }.sumOf { it.payment?.amountCents ?: 0L }
    val income = rows.filter { it.income != null }.sumOf { it.income?.amountCents ?: 0L }
    val totals = buildList {
        if (owed > 0L) add("Por pagar ${FinanceMath.formatMoney(owed)}")
        if (receivable > 0L) add("Por cobrar ${FinanceMath.formatMoney(receivable)}")
        if (income > 0L) add("Ingresos ${FinanceMath.formatMoney(income)}")
    }.joinToString(" · ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = FinanceMath.capitalize(FinanceMath.formatMonthYear(month)),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f)
        )
        if (totals.isNotEmpty()) {
            Text(
                text = totals,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 2,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

@Composable
private fun CalendarCard(
    month: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate,
    paymentsByDay: Map<LocalDate, List<PaymentItem>>,
    incomesByDay: Map<LocalDate, List<IncomeOccurrence>>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (LocalDate) -> Unit
) {
    val firstDay = month.atDay(1)
    val leadingEmpty = firstDay.dayOfWeek.value - 1 // lunes = 0
    val daysInMonth = month.lengthOfMonth()
    val cells: List<LocalDate?> = buildList {
        repeat(leadingEmpty) { add(null) }
        for (day in 1..daysInMonth) add(month.atDay(day))
        while (size % 7 != 0) add(null)
    }
    val weeks = cells.chunked(7)
    val weekdayLabels = listOf("L", "M", "M", "J", "V", "S", "D")

    FinCard(contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevMonth) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Mes anterior")
            }
            Text(
                text = FinanceMath.capitalize(FinanceMath.formatMonthYear(month)),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onNextMonth) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Mes siguiente")
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            weekdayLabels.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        weeks.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (date != null) {
                            CalendarDayCell(
                                date = date,
                                today = today,
                                isSelected = date == selectedDate,
                                payments = paymentsByDay[date].orEmpty(),
                                incomes = incomesByDay[date].orEmpty(),
                                onClick = { onSelectDate(date) }
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = MaterialTheme.colorScheme.primary, label = "Por pagar")
            Spacer(Modifier.width(10.dp))
            LegendDot(color = MaterialTheme.colorScheme.error, label = "Vencido")
            Spacer(Modifier.width(10.dp))
            LegendDot(color = FinTheme.colors.receivable, label = "Por cobrar")
            Spacer(Modifier.width(10.dp))
            LegendDot(color = FinTheme.colors.success, label = "Ingreso")
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    today: LocalDate,
    isSelected: Boolean,
    payments: List<PaymentItem>,
    incomes: List<IncomeOccurrence>,
    onClick: () -> Unit
) {
    val isToday = date == today
    val hasOverduePayable = payments.any { !it.isReceivable && it.due.isBefore(today) }
    val hasPayable = payments.any { !it.isReceivable }
    val hasReceivable = payments.any { it.isReceivable }
    val hasIncome = incomes.isNotEmpty()
    val shape = CircleShape
    val background = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        else -> Color.Transparent
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(background)
            .border(1.2.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(3.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (hasOverduePayable) {
                Box(Modifier.size(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error))
            }
            if (hasPayable) {
                Box(Modifier.size(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            }
            if (hasReceivable) {
                Box(Modifier.size(4.dp).clip(CircleShape).background(FinTheme.colors.receivable))
            }
            if (hasIncome) {
                Box(Modifier.size(4.dp).clip(CircleShape).background(FinTheme.colors.success))
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
