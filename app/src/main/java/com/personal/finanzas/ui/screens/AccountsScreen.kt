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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.finanzas.core.FinanceMath
import com.personal.finanzas.data.AccountType
import com.personal.finanzas.data.AccountView
import com.personal.finanzas.data.FinanceOverview
import com.personal.finanzas.ui.components.AutoSizeText
import com.personal.finanzas.ui.components.ConfirmDialog
import com.personal.finanzas.ui.components.EmptyState
import com.personal.finanzas.ui.components.FinCard
import com.personal.finanzas.ui.components.FinChip
import com.personal.finanzas.ui.components.FinOutlinedButton
import com.personal.finanzas.ui.components.FinPrimaryButton
import com.personal.finanzas.ui.components.FinScaffold
import com.personal.finanzas.ui.components.FinSwitchRow
import com.personal.finanzas.ui.components.FinTextField
import com.personal.finanzas.ui.components.FormError
import com.personal.finanzas.ui.components.FormLabel
import com.personal.finanzas.ui.components.InfoNote
import com.personal.finanzas.ui.components.InstitutionBadge
import com.personal.finanzas.ui.components.PageHeader
import com.personal.finanzas.ui.components.SectionHeader
import com.personal.finanzas.ui.components.StatusPill
import com.personal.finanzas.ui.components.accountSubtitle
import com.personal.finanzas.ui.theme.FinTheme

@Composable
fun AccountsScreen(
    overview: FinanceOverview,
    onOpenAccount: (Long) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PageHeader(
                title = "Cuentas",
                subtitle = "Todo tu dinero, en un solo lugar."
            )
        }
        if (overview.accounts.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = "Aún no tienes cuentas",
                    body = "Agrega Nu, Mercado Pago, Klar, efectivo o cualquier lugar donde guardes dinero. Usa el botón «Agregar cuenta» para empezar.",
                    modifier = Modifier.padding(top = 24.dp)
                )
            }
        } else {
            item { AccountsSummaryCard(overview) }
            item {
                SectionHeader(
                    title = "Tus cuentas",
                    subtitle = "${overview.accounts.size} ${if (overview.accounts.size == 1) "cuenta registrada" else "cuentas registradas"}"
                )
            }
            items(overview.accounts, key = { it.account.id }) { account ->
                AccountCard(account = account, onClick = { onOpenAccount(account.account.id) })
            }
            item {
                InfoNote(
                    text = "El rendimiento se estima por día con la tasa anual ÷ 365 sobre tu saldo. " +
                        "Al actualizar el saldo, el rendimiento estimado se consolida en tu cuenta."
                )
            }
        }
    }
}

@Composable
private fun AccountsSummaryCard(overview: FinanceOverview) {
    FinCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        borderColor = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TOTAL DISPONIBLE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                )
                Spacer(Modifier.height(4.dp))
                AutoSizeText(
                    text = FinanceMath.formatMoney(overview.liquidCents),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.width(12.dp))
            StatusPill(
                text = "${overview.accounts.size} ${if (overview.accounts.size == 1) "cuenta" else "cuentas"}",
                containerColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.08f),
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f))
        Spacer(Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Rendimiento estimado",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "+${FinanceMath.formatMoney(overview.pendingYieldCents)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = FinTheme.colors.success
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Rendimiento de hoy",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "+${FinanceMath.formatMoney(overview.todayYieldCents)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = FinTheme.colors.success
                )
            }
        }
    }
}

@Composable
private fun AccountCard(account: AccountView, onClick: () -> Unit) {
    val a = account.account
    FinCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InstitutionBadge(name = a.institution)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = a.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = accountSubtitle(a.name, a.institution, a.type.label),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "SALDO ACTUAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                AutoSizeText(
                    text = FinanceMath.formatMoney(account.totalCents),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.fillMaxWidth(),
                    minFontSize = 16.sp
                )
            }
            if (a.hasYield) {
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.End) {
                    StatusPill(
                        text = "${FinanceMath.formatRate(a.annualRateBps)} anual",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = if (account.pendingYieldCents > 0) {
                            "+${FinanceMath.formatMoney(account.pendingYieldCents)} est."
                        } else {
                            "Hoy +${FinanceMath.formatMoney(account.todayYieldCents)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = FinTheme.colors.success,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountFormScreen(
    existing: AccountView?,
    onBack: () -> Unit,
    onSave: (name: String, institution: String, type: AccountType, balanceCents: Long, hasYield: Boolean, rateBps: Long) -> Unit,
    onDelete: (Long) -> Unit
) {
    val account = existing?.account
    val isEdit = account != null
    var institution by remember { mutableStateOf(account?.institution ?: "") }
    var name by remember { mutableStateOf(account?.name ?: "") }
    var type by remember { mutableStateOf(account?.type ?: AccountType.DEBIT) }
    var balanceText by remember {
        mutableStateOf(if (existing != null) FinanceMath.formatMoneyPlain(existing.totalCents) else "")
    }
    var hasYield by remember { mutableStateOf(account?.hasYield ?: false) }
    var rateText by remember {
        mutableStateOf(
            if (account?.hasYield == true) FinanceMath.formatRate(account.annualRateBps).removeSuffix("%") else ""
        )
    }
    var institutionError by remember { mutableStateOf<String?>(null) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var balanceError by remember { mutableStateOf<String?>(null) }
    var rateError by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    fun save() {
        val finalInstitution = institution.trim()
        val cents = FinanceMath.parseMoneyToCents(balanceText)
        val bps = if (hasYield) FinanceMath.parseRateToBps(rateText) else 0L

        institutionError = if (finalInstitution.isEmpty()) "Escribe el nombre de la institución." else null
        nameError = if (name.trim().isEmpty()) "Ponle un nombre a la cuenta." else null
        balanceError = if (cents == null) "Ingresa un monto válido, por ejemplo 1500.50." else null
        rateError = if (hasYield && (bps == null || bps <= 0L)) {
            "Ingresa una tasa anual mayor a 0, por ejemplo 14.5."
        } else {
            null
        }

        if (institutionError == null && nameError == null && balanceError == null && rateError == null) {
            onSave(
                name.trim(),
                finalInstitution,
                type,
                cents ?: 0L,
                hasYield,
                bps ?: 0L
            )
        }
    }

    FinScaffold(
        title = if (isEdit) "Editar cuenta" else "Nueva cuenta",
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
                value = institution,
                onValueChange = { institution = it; institutionError = null },
                label = "Banco o institución",
                placeholder = "Ej. Nu, Mercado Pago, Klar, Efectivo",
                isError = institutionError != null,
                supportingText = institutionError ?: "Escribe el nombre del banco, billetera o institución."
            )

            FinTextField(
                value = name,
                onValueChange = { name = it; nameError = null },
                label = "Nombre de la cuenta",
                placeholder = "Ej. Nu Cajita",
                isError = nameError != null,
                supportingText = nameError ?: "Un alias para distinguirla, por ejemplo «Nu Cajita»."
            )

            FormLabel("Tipo de cuenta")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AccountType.entries.forEach { option ->
                    FinChip(
                        text = option.label,
                        selected = type == option,
                        onClick = { type = option }
                    )
                }
            }

            val balanceHelper = when {
                isEdit && account?.hasYield == true && (existing?.pendingYieldCents ?: 0L) > 0L ->
                    "Incluye ${FinanceMath.formatMoney(existing?.pendingYieldCents ?: 0L)} de rendimiento estimado. " +
                        "Ajusta el monto al saldo que te muestre tu banco."
                isEdit && account?.hasYield == true ->
                    "Este es tu saldo de hoy. Ajústalo al saldo que te muestre tu banco."
                else -> "¿Cuánto tienes hoy en esta cuenta?"
            }
            FinTextField(
                value = balanceText,
                onValueChange = { balanceText = it; balanceError = null },
                label = if (isEdit && account?.hasYield == true) "Saldo actual (con rendimiento est.)" else "Saldo actual",
                prefix = "$",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = balanceError != null,
                supportingText = balanceError ?: balanceHelper
            )

            FinCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                FinSwitchRow(
                    title = "Genera rendimiento",
                    subtitle = "Actívalo si esta cuenta te paga interés o rendimiento.",
                    checked = hasYield,
                    onCheckedChange = {
                        hasYield = it
                        rateError = null
                    }
                )
                if (hasYield) {
                    Spacer(Modifier.height(4.dp))
                    FinTextField(
                        value = rateText,
                        onValueChange = { rateText = it; rateError = null },
                        label = "Tasa anual",
                        prefix = null,
                        suffix = "%",
                        placeholder = "14.5",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = rateError != null,
                        supportingText = rateError ?: "Se aplica tasa anual ÷ 365 por día sobre el saldo."
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

            InfoNote(
                text = "El rendimiento es una estimación diaria sobre tu saldo. Se muestra aparte y se consolida " +
                    "cuando actualizas la cuenta con el saldo real de tu banco.",
                icon = Icons.Rounded.Savings
            )

            Spacer(Modifier.height(4.dp))
            FinPrimaryButton(
                text = if (isEdit) "Guardar cambios" else "Guardar cuenta",
                onClick = { save() },
                modifier = Modifier.fillMaxWidth()
            )

            if (account != null) {
                FinOutlinedButton(
                    text = "Eliminar cuenta",
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.DeleteOutline,
                    contentColor = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    if (showDeleteDialog && account != null) {
        ConfirmDialog(
            title = "¿Eliminar esta cuenta?",
            message = "Se borrará «${account.name}» y su saldo de ${FinanceMath.formatMoney(existing.totalCents)}. " +
                "Esta acción no se puede deshacer.",
            confirmText = "Eliminar",
            destructive = true,
            onConfirm = {
                showDeleteDialog = false
                onDelete(account.id)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}
