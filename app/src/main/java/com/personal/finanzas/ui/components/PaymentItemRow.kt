package com.personal.finanzas.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personal.finanzas.core.FinanceMath
import com.personal.finanzas.data.PaymentItem
import com.personal.finanzas.data.PaymentSource
import com.personal.finanzas.ui.theme.FinTheme
import java.time.LocalDate

@Composable
fun PaymentItemRow(
    item: PaymentItem,
    today: LocalDate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    includeDate: Boolean = true,
    masked: Boolean = false
) {
    val overdue = item.due.isBefore(today)
    val receivable = item.isReceivable
    val colors = FinTheme.colors

    val badgeTint: androidx.compose.ui.graphics.Color
    val badgeBg: androidx.compose.ui.graphics.Color
    when {
        receivable -> {
            badgeTint = colors.receivable
            badgeBg = colors.receivableContainer
        }
        overdue -> {
            badgeTint = MaterialTheme.colorScheme.error
            badgeBg = MaterialTheme.colorScheme.errorContainer
        }
        item.isRecurring -> {
            badgeTint = MaterialTheme.colorScheme.tertiary
            badgeBg = MaterialTheme.colorScheme.tertiaryContainer
        }
        else -> {
            badgeTint = MaterialTheme.colorScheme.primary
            badgeBg = MaterialTheme.colorScheme.primaryContainer
        }
    }
    val icon = when {
        receivable -> Icons.Rounded.Payments
        item.isRecurring -> Icons.Rounded.Autorenew
        item.source == PaymentSource.CARD -> Icons.Rounded.CreditCard
        else -> Icons.Rounded.Person
    }
    val typeLabel = when {
        receivable -> "Te deben"
        item.isRecurring -> "Recurrente"
        item.source == PaymentSource.CARD && item.isMsi -> "Tarjeta · MSI"
        item.source == PaymentSource.CARD -> "Tarjeta"
        else -> "Préstamo"
    }
    val relative = FinanceMath.relativeDueLabel(item.due, today, receivable)
    val secondary = buildString {
        append(typeLabel)
        if (item.conceptCount > 1) append(" · ${item.conceptCount} pagos")
        append(" · $relative")
        if (includeDate) append(" · ${FinanceMath.formatDayMonth(item.due)}")
    }
    val secondaryColor = when {
        overdue && !receivable -> MaterialTheme.colorScheme.error
        overdue && receivable -> colors.receivable
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    FinCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(
                icon = icon,
                tint = badgeTint,
                background = badgeBg,
                modifier = Modifier.size(42.dp),
                iconSize = 20.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.sourceName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = secondary,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryColor,
                    fontWeight = if (overdue && !receivable) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            if (masked) {
                Text(
                    text = "••••••",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                PaymentAmountText(
                    cents = item.amountCents,
                    receivable = receivable,
                    overdue = overdue,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                )
            }
        }
    }
}
