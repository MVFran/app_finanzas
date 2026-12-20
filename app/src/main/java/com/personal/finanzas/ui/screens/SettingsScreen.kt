package com.personal.finanzas.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.personal.finanzas.core.FinanceMath
import com.personal.finanzas.data.AppSettings
import com.personal.finanzas.data.FinanceOverview
import com.personal.finanzas.data.ThemeMode
import com.personal.finanzas.data.ThemePalette
import com.personal.finanzas.notify.Notifications
import com.personal.finanzas.ui.AppViewModel
import com.personal.finanzas.ui.components.ActionRow
import com.personal.finanzas.ui.components.ConfirmDialog
import com.personal.finanzas.ui.components.DatePickerField
import com.personal.finanzas.ui.components.FinCard
import com.personal.finanzas.ui.components.FinChip
import com.personal.finanzas.ui.components.FinOutlinedButton
import com.personal.finanzas.ui.components.FinSwitchRow
import com.personal.finanzas.ui.components.FinTextField
import com.personal.finanzas.ui.components.FormError
import com.personal.finanzas.ui.components.FormLabel
import com.personal.finanzas.ui.components.IconBadge
import com.personal.finanzas.ui.components.InfoNote
import com.personal.finanzas.ui.components.PageHeader
import com.personal.finanzas.ui.components.SectionHeader
import com.personal.finanzas.ui.theme.FinTheme
import com.personal.finanzas.ui.theme.paletteSwatchColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private val REMINDER_DAY_OPTIONS = listOf(1, 2, 3, 5, 7)
private val REMINDER_HOUR_OPTIONS = listOf(8, 9, 10, 12, 20)
private val HORIZON_OPTIONS = listOf(15, 30, 45, 60)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    overview: FinanceOverview,
    showMessage: (String) -> Unit,
    onOpenIncomes: () -> Unit
) {
    val settings = overview.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember { mutableStateOf(Notifications.hasPermission(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = Notifications.hasPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = Notifications.hasPermission(context)
        if (granted || hasPermission) {
            viewModel.rescheduleReminders()
            showMessage("Notificaciones activadas")
        } else {
            showMessage("Sin permiso de notificaciones no se mostrarán los avisos.")
        }
    }

    fun requestNotificationPermission() {
        val needsRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsRuntimePermission) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            runCatching { context.startActivity(intent) }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            scope.launch {
                val jsonResult = viewModel.exportBackup()
                jsonResult.onSuccess { json ->
                    val writeResult = withContext(Dispatchers.IO) {
                        runCatching {
                            val stream = context.contentResolver.openOutputStream(uri)
                                ?: error("No se pudo abrir el archivo de destino.")
                            stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                        }
                    }
                    writeResult.onSuccess { showMessage("Respaldo exportado") }
                        .onFailure { showMessage("No se pudo guardar el respaldo: ${it.message}") }
                }.onFailure {
                    showMessage("No se pudo generar el respaldo: ${it.message}")
                }
            }
        }
    }

    var pendingImport by remember { mutableStateOf<String?>(null) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val readResult = withContext(Dispatchers.IO) {
                    runCatching {
                        val stream = context.contentResolver.openInputStream(uri)
                            ?: error("No se pudo abrir el archivo.")
                        stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    }
                }
                readResult.onSuccess { pendingImport = it }
                    .onFailure { showMessage("No se pudo leer el archivo: ${it.message}") }
            }
        }
    }

    var showBufferDialog by remember { mutableStateOf(false) }
    var showHorizonDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PageHeader(
                title = "Ajustes",
                subtitle = "Notificaciones, gasto seguro y respaldo."
            )
        }

        item { SectionHeader(title = "Notificaciones") }
        item {
            FinCard(contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        icon = if (hasPermission) Icons.Rounded.Notifications else Icons.Rounded.NotificationsOff,
                        tint = if (hasPermission) FinTheme.colors.success else FinTheme.colors.warning,
                        background = if (hasPermission) FinTheme.colors.successContainer else FinTheme.colors.warningContainer,
                        modifier = Modifier.size(42.dp),
                        iconSize = 20.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Permiso de notificaciones", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (hasPermission) "Concedido. Android puede mostrarte los avisos." else "Android 15 necesita tu permiso para mostrar los avisos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasPermission) FinTheme.colors.success else MaterialTheme.colorScheme.error
                        )
                    }
                    if (!hasPermission) {
                        Spacer(Modifier.width(8.dp))
                        FinChip(text = "Permitir", selected = true, onClick = { requestNotificationPermission() })
                    }
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Spacer(Modifier.height(4.dp))

                FinSwitchRow(
                    title = "Recordatorios activos",
                    subtitle = "Avisos de cortes, pagos próximos y vencidos.",
                    checked = settings.notificationsEnabled,
                    onCheckedChange = { checked ->
                        viewModel.updateSettings { it.copy(notificationsEnabled = checked) }
                    }
                )

                if (settings.notificationsEnabled) {
                    Spacer(Modifier.height(4.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Spacer(Modifier.height(12.dp))

                    NotificationDaysSection(
                        title = "Cortes de tarjeta",
                        subtitle = "Elige con cuántos días de anticipación quieres el aviso.",
                        selectedDays = settings.cutDaysBefore,
                        onToggleDay = { day ->
                            viewModel.updateSettings { current ->
                                val newSet = if (current.cutDaysBefore.contains(day)) {
                                    current.cutDaysBefore - day
                                } else {
                                    current.cutDaysBefore + day
                                }
                                current.copy(cutDaysBefore = newSet)
                            }
                        }
                    )
                    Spacer(Modifier.height(4.dp))
                    FinSwitchRow(
                        title = "Avisar el día del corte",
                        checked = settings.notifyOnCutDay,
                        onCheckedChange = { checked -> viewModel.updateSettings { it.copy(notifyOnCutDay = checked) } }
                    )

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Spacer(Modifier.height(12.dp))

                    NotificationDaysSection(
                        title = "Límite de pago",
                        subtitle = "Avisos antes de cada fecha límite y el día del pago.",
                        selectedDays = settings.dueDaysBefore,
                        onToggleDay = { day ->
                            viewModel.updateSettings { current ->
                                val newSet = if (current.dueDaysBefore.contains(day)) {
                                    current.dueDaysBefore - day
                                } else {
                                    current.dueDaysBefore + day
                                }
                                current.copy(dueDaysBefore = newSet)
                            }
                        }
                    )
                    Spacer(Modifier.height(4.dp))
                    FinSwitchRow(
                        title = "Avisar el día límite",
                        checked = settings.notifyOnDueDay,
                        onCheckedChange = { checked -> viewModel.updateSettings { it.copy(notifyOnDueDay = checked) } }
                    )
                    FinSwitchRow(
                        title = "Avisar si sigue vencido",
                        subtitle = "Al día siguiente, a los 3 y a los 7 días del vencimiento.",
                        checked = settings.notifyOverdue,
                        onCheckedChange = { checked -> viewModel.updateSettings { it.copy(notifyOverdue = checked) } }
                    )

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Spacer(Modifier.height(12.dp))

                    FormLabel("Hora del aviso")
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        REMINDER_HOUR_OPTIONS.forEach { hour ->
                            FinChip(
                                text = "${hour}:00",
                                selected = settings.reminderHour == hour,
                                onClick = { viewModel.updateSettings { it.copy(reminderHour = hour) } }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Los avisos pueden llegar con algunos minutos de diferencia según el ahorro de batería de tu teléfono.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(14.dp))
                    FinOutlinedButton(
                        text = "Enviar notificación de prueba",
                        onClick = {
                            if (Notifications.hasPermission(context)) {
                                Notifications.showTestNotification(context)
                                showMessage("Notificación de prueba enviada")
                            } else {
                                showMessage("Primero activa el permiso de notificaciones.")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.NotificationsActive
                    )
                }

                Spacer(Modifier.height(12.dp))
                InfoNote(
                    text = "Los avisos se programan en tu teléfono, sin servidores. Si fuerzas la detención de la app, " +
                        "se vuelven a programar al abrirla o con la revisión diaria."
                )
            }
        }

        item { SectionHeader(title = "Gasto seguro") }
        item {
            FinCard(contentPadding = PaddingValues(start = 16.dp, end = 10.dp, top = 6.dp, bottom = 6.dp)) {
                ActionRow(
                    title = "Colchón mínimo",
                    subtitle = "Dinero que no quieres usar para gastar.",
                    value = FinanceMath.formatMoney(settings.bufferCents),
                    icon = Icons.Rounded.Savings,
                    onClick = { showBufferDialog = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ActionRow(
                    title = "Horizonte sin ingresos",
                    subtitle = "Días que se consideran cuando todavía no registras un ingreso.",
                    value = "${settings.horizonDays} días",
                    icon = Icons.Rounded.CalendarMonth,
                    onClick = { showHorizonDialog = true }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ActionRow(
                    title = "Ingresos y sueldo",
                    subtitle = "Registra tu sueldo y otros ingresos en Agenda → Ingresos.",
                    value = "Administrar",
                    icon = Icons.Rounded.Payments,
                    onClick = onOpenIncomes
                )
            }
        }

        item { SectionHeader(title = "Apariencia") }
        item {
            FinCard(contentPadding = PaddingValues(16.dp)) {
                FormLabel("Tema de la app")
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FinChip(
                            text = mode.label,
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.updateSettings { it.copy(themeMode = mode) } }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Elige Sistema para seguir el modo claro u oscuro de tu teléfono.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Spacer(Modifier.height(14.dp))
                FormLabel("Color de la app")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Toca una paleta para cambiar el aspecto de toda la app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                PaletteSelector(
                    selected = settings.palette,
                    onSelect = { palette -> viewModel.updateSettings { it.copy(palette = palette) } }
                )
            }
        }

        item { SectionHeader(title = "Datos") }
        item {
            FinCard(contentPadding = PaddingValues(start = 16.dp, end = 10.dp, top = 6.dp, bottom = 6.dp)) {
                ActionRow(
                    title = "Exportar respaldo",
                    subtitle = "Guarda un archivo JSON con tus cuentas, deudas, préstamos y ajustes.",
                    icon = Icons.Rounded.FileDownload,
                    onClick = {
                        exportLauncher.launch("finanzas-respaldo-${LocalDate.now()}.json")
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ActionRow(
                    title = "Importar respaldo",
                    subtitle = "Reemplaza los datos actuales por los de un archivo de Finanzas.",
                    icon = Icons.Rounded.FileUpload,
                    onClick = { importLauncher.launch(arrayOf("*/*")) }
                )
            }
        }
        item {
            InfoNote(
                text = "El respaldo se guarda donde tú elijas. La app no tiene permiso de internet ni envía tus datos a ningún servidor."
            )
        }

        item { SectionHeader(title = "Acerca de") }
        item {
            FinCard(contentPadding = PaddingValues(16.dp)) {
                Text("Finanzas 1.1.0", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "100% local y privada. Sin conexión a bancos, sin cuentas y sin internet. " +
                        "Tus datos viven solo en este teléfono. Si cambias de teléfono, exporta e importa tu respaldo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showBufferDialog) {
        BufferDialog(
            currentBufferCents = settings.bufferCents,
            onDismiss = { showBufferDialog = false },
            onSave = { cents ->
                viewModel.updateSettings { it.copy(bufferCents = cents) }
                showBufferDialog = false
            }
        )
    }

    if (showHorizonDialog) {
        AlertDialog(
            onDismissRequest = { showHorizonDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(26.dp),
            title = { Text("Horizonte sin próximo ingreso", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column {
                    Text(
                        "¿Cuántos días hacia adelante quieres considerar para tu gasto seguro cuando no tienes un próximo ingreso configurado?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HORIZON_OPTIONS.forEach { days ->
                            FinChip(
                                text = "$days días",
                                selected = settings.horizonDays == days,
                                onClick = {
                                    viewModel.updateSettings { it.copy(horizonDays = days) }
                                    showHorizonDialog = false
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHorizonDialog = false }) { Text("Cerrar") }
            }
        )
    }

    pendingImport?.let { json ->
        ConfirmDialog(
            title = "¿Importar respaldo?",
            message = "Se reemplazarán todas tus cuentas, tarjetas, préstamos y ajustes por los del archivo. " +
                "Esta acción no se puede deshacer.",
            confirmText = "Importar y reemplazar",
            destructive = true,
            onConfirm = {
                pendingImport = null
                scope.launch {
                    val result = viewModel.importBackup(json)
                    result.onSuccess { showMessage("Respaldo importado correctamente") }
                        .onFailure { showMessage("No se pudo importar: ${it.message}") }
                }
            },
            onDismiss = { pendingImport = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationDaysSection(
    title: String,
    subtitle: String,
    selectedDays: Set<Int>,
    onToggleDay: (Int) -> Unit
) {
    Column {
        FormLabel(title)
        Spacer(Modifier.height(3.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            REMINDER_DAY_OPTIONS.forEach { day ->
                FinChip(
                    text = if (day == 1) "1 día antes" else "$day días antes",
                    selected = selectedDays.contains(day),
                    onClick = { onToggleDay(day) }
                )
            }
        }
        if (selectedDays.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Sin días de anticipación seleccionados.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BufferDialog(
    currentBufferCents: Long,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var input by remember { mutableStateOf(FinanceMath.formatMoneyPlain(currentBufferCents)) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(26.dp),
        title = { Text("Colchón mínimo", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Text(
                    "Es el dinero que quieres mantener intacto. Se resta de tu gasto seguro. Usa 0 si no quieres reservar nada.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                FinTextField(
                    value = input,
                    onValueChange = { input = it; error = null },
                    label = "Monto del colchón",
                    prefix = "$",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = error != null,
                    supportingText = error
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cents = FinanceMath.parseMoneyToCents(input)
                if (cents == null) {
                    error = "Ingresa un monto válido, por ejemplo 2000."
                } else {
                    onSave(cents)
                }
            }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaletteSelector(
    selected: ThemePalette,
    onSelect: (ThemePalette) -> Unit
) {
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ThemePalette.entries.forEach { palette ->
            val isSelected = palette == selected
            val (primaryColor, accentColor) = paletteSwatchColors(palette, darkTheme)
            Column(
                modifier = Modifier
                    .width(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelect(palette) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(primaryColor)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Paleta seleccionada",
                            tint = accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = palette.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}
