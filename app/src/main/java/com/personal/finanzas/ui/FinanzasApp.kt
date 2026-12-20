package com.personal.finanzas.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personal.finanzas.Graph
import com.personal.finanzas.core.FinanceMath
import com.personal.finanzas.data.FinanceOverview
import com.personal.finanzas.data.LoanDirection
import com.personal.finanzas.data.PaymentSource
import com.personal.finanzas.data.ThemeMode
import com.personal.finanzas.data.ThemePalette
import com.personal.finanzas.notify.Notifications
import com.personal.finanzas.ui.screens.AccountFormScreen
import com.personal.finanzas.ui.screens.AccountsScreen
import com.personal.finanzas.ui.screens.CardDetailScreen
import com.personal.finanzas.ui.screens.CardFormScreen
import com.personal.finanzas.ui.screens.DashboardScreen
import com.personal.finanzas.ui.screens.DebtsScreen
import com.personal.finanzas.ui.screens.IncomeFormScreen
import com.personal.finanzas.ui.screens.LoanDetailScreen
import com.personal.finanzas.ui.screens.LoanFormScreen
import com.personal.finanzas.ui.screens.PaymentFormScreen
import com.personal.finanzas.ui.screens.PaymentsScreen
import com.personal.finanzas.ui.screens.PurchaseFormScreen
import com.personal.finanzas.ui.screens.RecurringFormScreen
import com.personal.finanzas.ui.screens.SettingsScreen
import com.personal.finanzas.ui.theme.FinanzasTheme
import kotlinx.coroutines.launch

@Composable
fun FinanzasApp(viewModel: AppViewModel) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val pendingTab by Graph.pendingTab.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var notificationsGranted by remember { mutableStateOf(Notifications.hasPermission(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsGranted = Notifications.hasPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsGranted = Notifications.hasPermission(context)
        if (granted || notificationsGranted) {
            viewModel.rescheduleReminders()
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Notificaciones activadas")
            }
        } else {
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Sin permiso de notificaciones no se mostrarán los avisos.")
            }
        }
    }

    val requestNotificationPermission: () -> Unit = {
        val needsRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsRuntimePermission) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // El permiso existe pero las notificaciones están desactivadas en el sistema.
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            runCatching { context.startActivity(intent) }
        }
    }

    val showMessage: (String) -> Unit = remember {
        { message ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(pendingTab) {
        val key = pendingTab
        if (key != null) {
            viewModel.handleTabKey(key)
            Graph.pendingTab.value = null
        }
    }

    val themeMode = overview?.settings?.themeMode ?: ThemeMode.SYSTEM
    val palette = overview?.settings?.palette ?: ThemePalette.FOREST

    FinanzasTheme(themeMode = themeMode, palette = palette) {
        BackHandler(enabled = viewModel.backStack.isNotEmpty()) { viewModel.back() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val data = overview
            if (loading || data == null) {
                LoadingScreen()
            } else {
                val currentScreen = viewModel.backStack.lastOrNull()
                if (currentScreen == null) {
                    RootScaffold(
                        viewModel = viewModel,
                        data = data,
                        showMessage = showMessage,
                        notificationsGranted = notificationsGranted,
                        onRequestNotificationPermission = requestNotificationPermission
                    )
                } else {
                    DetailHost(currentScreen, viewModel, data)
                }
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 96.dp)
            )
        }
    }
}

@Composable
private fun LoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F3D2E)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(Color(0xFFC7F27A), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$",
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 38.sp,
                    color = Color(0xFF0F3D2E)
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Finanzas",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                color = Color(0xFFF7FCF4)
            )
        }
    }
}

@Composable
private fun RootScaffold(
    viewModel: AppViewModel,
    data: FinanceOverview,
    showMessage: (String) -> Unit,
    notificationsGranted: Boolean,
    onRequestNotificationPermission: () -> Unit
) {
    val tab = viewModel.selectedTab
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { FinBottomBar(selected = tab, onSelect = viewModel::selectTab) },
        floatingActionButton = { RootFab(viewModel) },
        floatingActionButtonPosition = FabPosition.End
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val openMovements: () -> Unit = {
                viewModel.paymentsView = PaymentsView.MOVEMENTS
                viewModel.selectTab(AppTab.PAYMENTS)
            }
            when (tab) {
                AppTab.HOME -> DashboardScreen(
                    overview = data,
                    onOpenSettings = { viewModel.selectTab(AppTab.SETTINGS) },
                    onAddAccount = { viewModel.navigate(AppScreen.AccountForm()) },
                    onAddCard = { viewModel.navigate(AppScreen.CardForm()) },
                    onAddIncome = { viewModel.navigate(AppScreen.IncomeForm()) },
                    onSeePayments = openMovements,
                    onOpenAccount = { viewModel.navigate(AppScreen.AccountForm(it)) },
                    onOpenCard = { viewModel.navigate(AppScreen.CardDetail(it)) },
                    onOpenLoan = { viewModel.navigate(AppScreen.LoanDetail(it)) },
                    onOpenRecurring = { viewModel.navigate(AppScreen.RecurringForm(it)) },
                    onGoTab = viewModel::selectTab,
                    onOpenDebts = viewModel::openDebtsTab,
                    showNotificationPermissionBanner = !notificationsGranted &&
                        data.settings.notificationsEnabled && data.cards.isNotEmpty(),
                    onRequestNotificationPermission = onRequestNotificationPermission
                )

                AppTab.ACCOUNTS -> AccountsScreen(
                    overview = data,
                    onOpenAccount = { viewModel.navigate(AppScreen.AccountForm(it)) }
                )

                AppTab.DEBTS -> DebtsScreen(
                    overview = data,
                    selectedTab = viewModel.debtsTab,
                    onTabChange = { viewModel.debtsTab = it },
                    onOpenCard = { viewModel.navigate(AppScreen.CardDetail(it)) },
                    onOpenLoan = { viewModel.navigate(AppScreen.LoanDetail(it)) },
                    onOpenRecurring = { viewModel.navigate(AppScreen.RecurringForm(it)) }
                )

                AppTab.PAYMENTS -> PaymentsScreen(
                    overview = data,
                    view = viewModel.paymentsView,
                    filter = viewModel.paymentsFilter,
                    onViewChange = { viewModel.paymentsView = it },
                    onFilterChange = { viewModel.paymentsFilter = it },
                    onOpenPayment = { item ->
                        when (item.source) {
                            PaymentSource.CARD -> viewModel.navigate(AppScreen.CardDetail(item.sourceId))
                            PaymentSource.LOAN -> viewModel.navigate(AppScreen.LoanDetail(item.sourceId))
                            PaymentSource.RECURRING -> viewModel.navigate(AppScreen.RecurringForm(item.sourceId))
                        }
                    },
                    onOpenIncome = { viewModel.navigate(AppScreen.IncomeForm(it)) }
                )

                AppTab.SETTINGS -> SettingsScreen(
                    viewModel = viewModel,
                    overview = data,
                    showMessage = showMessage,
                    onOpenIncomes = viewModel::openIncomes
                )
            }
        }
    }
}

@Composable
private fun FinBottomBar(selected: AppTab, onSelect: (AppTab) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp
    ) {
        AppTab.entries.forEach { tab ->
            val icon: ImageVector = when (tab) {
                AppTab.HOME -> Icons.Rounded.Home
                AppTab.ACCOUNTS -> Icons.Rounded.AccountBalanceWallet
                AppTab.DEBTS -> Icons.Rounded.CreditCard
                AppTab.PAYMENTS -> Icons.Rounded.CalendarMonth
                AppTab.SETTINGS -> Icons.Rounded.Tune
            }
            NavigationBarItem(
                selected = selected == tab,
                onClick = { onSelect(tab) },
                icon = { Icon(icon, contentDescription = tab.label) },
                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
private fun RootFab(viewModel: AppViewModel) {
    val tab = viewModel.selectedTab
    data class FabAction(val label: String, val onClick: () -> Unit)

    val action: FabAction? = when (tab) {
        AppTab.ACCOUNTS -> FabAction("Agregar cuenta") { viewModel.navigate(AppScreen.AccountForm()) }
        AppTab.DEBTS -> when (viewModel.debtsTab) {
            DebtsTab.CARDS -> FabAction("Nueva tarjeta") { viewModel.navigate(AppScreen.CardForm()) }
            DebtsTab.OWED -> FabAction("Nuevo préstamo") { viewModel.navigate(AppScreen.LoanForm(LoanDirection.OWED)) }
            DebtsTab.LENT -> FabAction("Nuevo por cobrar") { viewModel.navigate(AppScreen.LoanForm(LoanDirection.LENT)) }
            DebtsTab.RECURRING -> FabAction("Nuevo recurrente") { viewModel.navigate(AppScreen.RecurringForm()) }
        }
        AppTab.PAYMENTS -> if (viewModel.paymentsView == PaymentsView.INCOMES) {
            FabAction("Agregar ingreso") { viewModel.navigate(AppScreen.IncomeForm()) }
        } else {
            null
        }
        else -> null
    }

    if (action != null) {
        ExtendedFloatingActionButton(
            onClick = action.onClick,
            shape = RoundedCornerShape(18.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp, pressedElevation = 6.dp),
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text(action.label, style = MaterialTheme.typography.labelLarge) }
        )
    }
}

@Composable
private fun DetailHost(
    screen: AppScreen,
    viewModel: AppViewModel,
    data: FinanceOverview
) {
    when (screen) {
        is AppScreen.AccountForm -> {
            val existing = screen.accountId?.let { data.accountById(it) }
            AccountFormScreen(
                existing = existing,
                onBack = viewModel::back,
                onSave = { name, institution, type, balanceCents, hasYield, rateBps ->
                    viewModel.saveAccount(screen.accountId, name, institution, type, balanceCents, hasYield, rateBps)
                    viewModel.back()
                },
                onDelete = { id ->
                    viewModel.deleteAccount(id)
                    viewModel.back()
                }
            )
        }

        is AppScreen.CardForm -> {
            val existing = screen.cardId?.let { data.cardById(it)?.card }
            CardFormScreen(
                existing = existing,
                onBack = viewModel::back,
                onSave = { name, issuer, cutDay, dueDay, limit, rate, fee ->
                    viewModel.saveCard(screen.cardId, name, issuer, cutDay, dueDay, limit, rate, fee)
                    viewModel.back()
                }
            )
        }

        is AppScreen.CardDetail -> {
            val card = data.cardById(screen.cardId)
            if (card == null) {
                LaunchedEffect(screen.cardId) { viewModel.back() }
            } else {
                CardDetailScreen(
                    card = card,
                    onBack = viewModel::back,
                    onEdit = { viewModel.navigate(AppScreen.CardForm(card.card.id)) },
                    onDelete = {
                        viewModel.deleteCard(card.card.id)
                        viewModel.back()
                    },
                    onNewPurchase = { viewModel.navigate(AppScreen.PurchaseForm(card.card.id)) },
                    onEditPurchase = { purchaseId ->
                        viewModel.navigate(AppScreen.PurchaseForm(card.card.id, purchaseId))
                    },
                    onDeletePurchase = { purchaseId -> viewModel.deletePurchase(purchaseId) },
                    onPay = { viewModel.navigate(AppScreen.PaymentForm(PaymentSource.CARD, card.card.id)) },
                    onDeletePayment = { paymentId -> viewModel.deleteCardPayment(paymentId) },
                    onConfigureCard = { viewModel.navigate(AppScreen.CardForm(card.card.id)) }
                )
            }
        }

        is AppScreen.PurchaseForm -> {
            val card = data.cardById(screen.cardId)
            if (card == null) {
                LaunchedEffect(screen.cardId) { viewModel.back() }
            } else {
                val purchase = screen.purchaseId?.let { id -> card.purchases.firstOrNull { it.purchase.id == id } }
                PurchaseFormScreen(
                    card = card,
                    existing = purchase,
                    onBack = viewModel::back,
                    onSave = { description, date, totalCents, isMsi, months, openingPaidCount, notes ->
                        viewModel.savePurchase(
                            cardId = card.card.id,
                            purchaseId = screen.purchaseId,
                            description = description,
                            purchaseDate = date,
                            totalCents = totalCents,
                            isMsi = isMsi,
                            months = months,
                            openingPaidCount = openingPaidCount,
                            notes = notes
                        )
                        viewModel.back()
                    }
                )
            }
        }

        is AppScreen.PaymentForm -> {
            PaymentFormScreen(
                overview = data,
                source = screen.source,
                sourceId = screen.sourceId,
                onBack = viewModel::back,
                onSave = { amountCents, date, note ->
                    if (screen.source == PaymentSource.CARD) {
                        viewModel.addCardPayment(screen.sourceId, amountCents, date, note)
                    } else {
                        viewModel.addLoanPayment(screen.sourceId, amountCents, date, note)
                    }
                    viewModel.back()
                }
            )
        }

        is AppScreen.LoanForm -> {
            val existing = screen.loanId?.let { data.loanById(it) }
            LoanFormScreen(
                direction = screen.direction,
                existing = existing?.loan,
                existingAmounts = existing?.installments?.map { it.amountCents } ?: emptyList(),
                existingOpeningPaidCount = existing?.openingPaidCount ?: 0,
                hasPayments = existing?.hasAppliedPayments ?: false,
                onBack = viewModel::back,
                onSave = { counterparty, description, principalCents, firstDate, frequency, amounts, openingPaidCount, notes ->
                    viewModel.saveLoan(
                        direction = screen.direction,
                        loanId = screen.loanId,
                        counterparty = counterparty,
                        description = description,
                        principalCents = principalCents,
                        firstPaymentDate = firstDate,
                        frequency = frequency,
                        amounts = amounts,
                        openingPaidCount = openingPaidCount,
                        notes = notes
                    )
                    viewModel.back()
                }
            )
        }

        is AppScreen.LoanDetail -> {
            val loan = data.loanById(screen.loanId)
            if (loan == null) {
                LaunchedEffect(screen.loanId) { viewModel.back() }
            } else {
                LoanDetailScreen(
                    loan = loan,
                    onBack = viewModel::back,
                    onEdit = { viewModel.navigate(AppScreen.LoanForm(loan.loan.direction, loan.loan.id)) },
                    onDelete = {
                        viewModel.deleteLoan(loan.loan.id)
                        viewModel.back()
                    },
                    onPay = { viewModel.navigate(AppScreen.PaymentForm(PaymentSource.LOAN, loan.loan.id)) },
                    onDeletePayment = { paymentId -> viewModel.deleteLoanPayment(paymentId) }
                )
            }
        }

        is AppScreen.IncomeForm -> {
            val existing = screen.incomeId?.let { data.incomeById(it) }
            IncomeFormScreen(
                existing = existing,
                onBack = viewModel::back,
                onSave = { name, monthlyAmountCents, frequency, nextPaymentDate ->
                    viewModel.saveIncome(screen.incomeId, name, monthlyAmountCents, frequency, nextPaymentDate)
                    viewModel.back()
                },
                onDelete = { id ->
                    viewModel.deleteIncome(id)
                    viewModel.back()
                }
            )
        }

        is AppScreen.RecurringForm -> {
            val existing = screen.recurringId?.let { data.recurringById(it) }
            RecurringFormScreen(
                existing = existing,
                onBack = viewModel::back,
                onSave = { name, amountCents, paymentDay, notes ->
                    viewModel.saveRecurringExpense(screen.recurringId, name, amountCents, paymentDay, notes)
                    viewModel.back()
                },
                onDelete = { id ->
                    viewModel.deleteRecurringExpense(id)
                    viewModel.back()
                }
            )
        }
    }
}
