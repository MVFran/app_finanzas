package com.personal.finanzas.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.core.app.ApplicationProvider
import com.personal.finanzas.FinanzasApp
import com.personal.finanzas.Graph
import com.personal.finanzas.data.PaymentSource
import com.personal.finanzas.data.ThemePalette
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = FinanzasApp::class, qualifiers = "w411dp-h891dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppUiFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var rootView: View

    @Before
    fun cleanState() {
        Graph.resetForTests()
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("finanzas.db")
        context.getSharedPreferences("finanzas_settings", Context.MODE_PRIVATE).edit().clear().commit()
        Graph.init(context)
    }

    @After
    fun tearDown() {
        Graph.resetForTests()
    }

    private fun launchApp() {
        composeRule.setContent {
            rootView = LocalView.current
            val vm: AppViewModel = viewModel()
            FinanzasApp(vm)
        }
        waitForText("DISPONIBLE TOTAL")
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForSubstring(text: String) {
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun clickText(text: String) {
        composeRule.waitForIdle()
        val node = composeRule.onNodeWithText(text, useUnmergedTree = true)
        runCatching { node.performScrollTo() }
        node.performClick()
        composeRule.waitForIdle()
    }

    private fun enterText(label: String, value: String) {
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction() and hasText(label, substring = true))
            .performTextReplacement(value)
        composeRule.waitForIdle()
    }

    private fun scrollDown() {
        composeRule.waitForIdle()
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performTouchInput { swipeUp() }
        composeRule.waitForIdle()
    }

    private fun scrollUntilText(text: String) {
        runCatching {
            composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
                .performScrollToNode(hasText(text, substring = true))
        }
        composeRule.waitForIdle()
    }

    private fun capture(name: String) {
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            val view = rootView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val outDir = File("build/screenshots")
            outDir.mkdirs()
            FileOutputStream(File(outDir, "$name.png")).use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }

    @Test
    fun fullFlowFromEmptyState() {
        launchApp()

        // 1. Cuenta con rendimiento.
        clickText("Cuentas")
        waitForText("Aún no tienes cuentas")
        clickText("Agregar cuenta")
        waitForText("Nueva cuenta")
        enterText("Banco o institución", "Nu")
        enterText("Nombre de la cuenta", "Nu Cajita")
        enterText("Saldo actual", "15000")
        clickText("Genera rendimiento")
        enterText("Tasa anual", "14.5")
        capture("30_form_cuenta")
        clickText("Guardar cuenta")
        waitForText("TOTAL DISPONIBLE")
        waitForSubstring("15,000.00")

        // 2. Tarjeta con corte, límite y recargo.
        clickText("Deudas")
        waitForText("DEUDA TOTAL EN TARJETAS")
        clickText("Nueva tarjeta")
        waitForText("Nueva tarjeta")
        enterText("Banco o emisor", "Nu")
        enterText("Nombre de la tarjeta", "Nu Crédito")
        enterText("Día de corte", "20")
        enterText("Día límite de pago", "10")
        enterText("Límite de crédito", "40000")
        clickText("Configurar recargo por pago tardío")
        enterText("Tasa anual de la tarjeta", "45")
        enterText("Comisión por pago tardío", "300")
        capture("31_form_tarjeta")
        clickText("Guardar tarjeta")
        waitForText("DEUDA TOTAL EN TARJETAS")
        waitForText("Nu Crédito")

        // 3. Compra MSI.
        clickText("Nu Crédito")
        waitForText("Compras y MSI")
        clickText("Nueva compra")
        waitForText("Nueva compra")
        enterText("Descripción", "Laptop")
        enterText("Monto total de la compra", "12000")
        clickText("Meses sin intereses")
        capture("32_form_compra_msi")
        clickText("Agregar compra")
        waitForText("Laptop")
        waitForText("Historial de pagos")

        // 4. Pago de tarjeta.
        clickText("Registrar pago")
        waitForText("PAGO A")
        enterText("Monto del pago", "1500")
        clickText("Confirmar pago")
        waitForSubstring("Pago del")

        // 5. Préstamo que debo.
        composeRule.onNodeWithContentDescription("Volver").performClick()
        composeRule.waitForIdle()
        clickText("Préstamos")
        waitForText("DEBO EN PRÉSTAMOS")
        clickText("Nuevo préstamo")
        waitForText("Préstamo que debo")
        enterText("¿A quién le debes?", "BBVA")
        enterText("Monto original del préstamo", "6000")
        enterText("Número de pagos", "3")
        capture("33_form_prestamo")
        clickText("Guardar préstamo")
        waitForText("DEBO EN PRÉSTAMOS")
        waitForSubstring("6,000.00")
        clickText("BBVA")
        waitForText("Pagos programados")
        clickText("Registrar pago")
        waitForText("PAGO A")
        clickText("Confirmar pago")
        waitForSubstring("Pago del")

        // 6. Dinero que presté.
        composeRule.onNodeWithContentDescription("Volver").performClick()
        composeRule.waitForIdle()
        clickText("Por cobrar")
        waitForText("ME DEBEN")
        clickText("Nuevo por cobrar")
        waitForText("Dinero que presté")
        enterText("¿Quién te debe?", "Carlos")
        enterText("Monto original que prestaste", "1500")
        clickText("Guardar préstamo")
        waitForText("ME DEBEN")
        clickText("Carlos")
        waitForText("Pagos esperados")
        clickText("Registrar abono recibido")
        waitForText("ABONO PARA")
        clickText("Confirmar abono")
        waitForText("Cobrado")

        // 7. Tema oscuro.
        composeRule.onNodeWithContentDescription("Volver").performClick()
        composeRule.waitForIdle()
        clickText("Ajustes")
        waitForText("Permiso de notificaciones")
        scrollUntilText("Oscuro")
        clickText("Oscuro")
        clickText("Inicio")
        waitForText("DISPONIBLE TOTAL")
        capture("34_dashboard_oscuro")
        clickText("Deudas")
        waitForText("ME DEBEN")
        clickText("Tarjetas")
        waitForText("DEUDA TOTAL EN TARJETAS")
        capture("35_deudas_oscuro")
        assertTrue(composeRule.onAllNodesWithText("Nu Crédito").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun editAndDeleteAccountFlow() {
        launchApp()
        clickText("Cuentas")
        waitForText("Aún no tienes cuentas")
        clickText("Agregar cuenta")
        waitForText("Nueva cuenta")
        enterText("Banco o institución", "Nu")
        enterText("Nombre de la cuenta", "Nu Cajita")
        enterText("Saldo actual", "15000")
        clickText("Guardar cuenta")
        waitForText("TOTAL DISPONIBLE")
        waitForSubstring("15,000.00")

        clickText("Nu Cajita")
        waitForText("Editar cuenta")
        enterText("Nombre de la cuenta", "Nu Cajita 2")
        clickText("Guardar cambios")
        waitForText("TOTAL DISPONIBLE")
        waitForText("Nu Cajita 2")

        clickText("Nu Cajita 2")
        waitForText("Editar cuenta")
        clickText("Eliminar cuenta")
        waitForText("¿Eliminar esta cuenta?")
        clickText("Eliminar")
        waitForText("Aún no tienes cuentas")
    }

    @Test
    fun settingsOptionsAndHorizonDialog() {
        launchApp()
        clickText("Ajustes")
        waitForText("Permiso de notificaciones")

        // El primer chip "5 días antes" corresponde a cortes de tarjeta.
        composeRule.onAllNodesWithText("5 días antes", useUnmergedTree = true)[0].performClick()
        composeRule.waitUntil(5_000) { Graph.repository.getSettings().cutDaysBefore.contains(5) }

        scrollUntilText("Avisar si sigue vencido")
        clickText("Avisar si sigue vencido")
        composeRule.waitUntil(5_000) { !Graph.repository.getSettings().notifyOverdue }

        scrollUntilText("Horizonte sin ingresos")
        clickText("Horizonte sin ingresos")
        waitForText("45 días")
        clickText("45 días")
        composeRule.waitUntil(5_000) { Graph.repository.getSettings().horizonDays == 45 }

        scrollUntilText("Océano")
        clickText("Océano")
        composeRule.waitUntil(5_000) { Graph.repository.getSettings().palette == ThemePalette.OCEAN }

        scrollUntilText("Ingresos y sueldo")
        clickText("Ingresos y sueldo")
        waitForText("Aún no registras ingresos")
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Agregar ingreso", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }
    @Test
    fun partialPaidPurchaseAndLoanFlow() {
        val repo = Graph.repository
        repo.addCard("Nu Crédito", "Nu", 20, 10, 4_000_000, 4500, 30_000)
        launchApp()

        clickText("Deudas")
        waitForText("DEUDA TOTAL EN TARJETAS")
        clickText("Nu Crédito")
        waitForText("Compras y MSI")
        clickText("Nueva compra")
        waitForText("Nueva compra")
        enterText("Descripción", "TV")
        enterText("Monto total de la compra", "14000")
        clickText("Meses sin intereses")
        enterText("Meses (2 a 60)", "14")
        clickText("Ya pagué algunas mensualidades")
        enterText("Mensualidades ya pagadas", "5")
        waitForText("5 pagadas · quedan 9 mensualidades")
        capture("36_compra_parcial")
        clickText("Agregar compra")
        waitForText("Compras y MSI")
        composeRule.waitUntil(8_000) {
            val card = Graph.repository.getOverview(LocalDate.now(), recordSnapshot = false).cards.firstOrNull()
            card?.purchases?.any { it.purchase.description == "TV" && it.openingPaidCount == 5 } == true
        }
        val savedPurchase = Graph.repository.getOverview(LocalDate.now(), recordSnapshot = false)
            .cards.first().purchases.first { it.purchase.description == "TV" }
        assertEquals(5, savedPurchase.openingPaidCount)
        assertEquals(5, savedPurchase.paidInstallments)
        assertEquals(9, savedPurchase.installments.size - savedPurchase.openingPaidCount)
        assertEquals(900_000L, savedPurchase.remainingCents)
        assertFalse(savedPurchase.hasAppliedPayments)

        composeRule.onNodeWithContentDescription("Volver").performClick()
        composeRule.waitForIdle()
        clickText("Préstamos")
        waitForText("DEBO EN PRÉSTAMOS")
        clickText("Nuevo préstamo")
        waitForText("Préstamo que debo")
        enterText("¿A quién le debes?", "BBVA")
        enterText("Monto original del préstamo", "14000")
        enterText("Número de pagos", "14")
        enterText("Pagos ya realizados", "5")
        waitForText("5 pagos ya realizados · quedan 9")
        capture("37_prestamo_parcial")
        clickText("Guardar préstamo")
        waitForText("DEBO EN PRÉSTAMOS")
        composeRule.waitUntil(8_000) {
            Graph.repository.getOverview(LocalDate.now(), recordSnapshot = false)
                .loans.firstOrNull { it.loan.counterparty == "BBVA" }?.openingPaidCount == 5
        }
        val savedLoan = Graph.repository.getOverview(LocalDate.now(), recordSnapshot = false)
            .loans.first { it.loan.counterparty == "BBVA" }
        assertEquals(5, savedLoan.openingPaidCount)
        assertEquals(500_000L, savedLoan.paidCents)
        assertEquals(900_000L, savedLoan.remainingCents)
        assertFalse(savedLoan.hasAppliedPayments)
    }

    @Test
    fun newIncomeAndRecurringFlow() {
        launchApp()

        clickText("Agenda")
        waitForText("PRÓXIMO PAGO")
        composeRule.onAllNodesWithText("Ingresos")[0].performClick()
        composeRule.waitForIdle()
        waitForText("Aún no registras ingresos")
        clickText("Agregar ingreso")
        waitForText("Nuevo ingreso")
        enterText("Concepto", "Sueldo")
        enterText("Monto mensual", "15000")
        clickText("Quincenal")
        capture("38_form_ingreso")
        clickText("Guardar ingreso")
        waitForText("INGRESOS MENSUALES")
        composeRule.waitUntil(8_000) { Graph.repository.getOverview(LocalDate.now(), recordSnapshot = false).incomes.size == 1 }
        var overview = Graph.repository.getOverview(LocalDate.now(), recordSnapshot = false)
        assertEquals("Sueldo", overview.incomes.first().income.name)
        assertEquals(1_500_000L, overview.incomes.first().income.monthlyAmountCents)
        assertEquals(750_000L, overview.incomes.first().perPaymentCents)
        assertEquals(2, overview.incomes.first().income.frequency.paymentsPerMonth)
        assertTrue(overview.incomeOccurrences.isNotEmpty())
        assertTrue(overview.safeToSpend.usingIncome)

        clickText("Deudas")
        waitForText("DEUDA TOTAL EN TARJETAS")
        clickText("Recurrentes")
        waitForText("DEUDAS RECURRENTES AL MES")
        clickText("Nuevo recurrente")
        waitForText("Nueva deuda recurrente")
        enterText("Concepto", "Renta")
        enterText("Monto mensual", "5000")
        enterText("Día de pago", "5")
        capture("39_form_recurrente")
        clickText("Guardar recurrente")
        waitForText("DEUDAS RECURRENTES AL MES")
        composeRule.waitUntil(8_000) {
            Graph.repository.getOverview(LocalDate.now(), recordSnapshot = false).recurringExpenses.isNotEmpty()
        }
        overview = Graph.repository.getOverview(LocalDate.now(), recordSnapshot = false)
        assertEquals("Renta", overview.recurringExpenses.first().expense.name)
        assertEquals(500_000L, overview.recurringExpenses.first().expense.amountCents)
        assertEquals(5, overview.recurringExpenses.first().expense.paymentDay)
        assertTrue(overview.paymentItems.any { it.source == PaymentSource.RECURRING && it.sourceName == "Renta" })

        clickText("Inicio")
        waitForText("DISPONIBLE TOTAL")
        scrollUntilText("Flujo proyectado")
        waitForText("Flujo proyectado")
        capture("40_flujo_proyectado")
        assertTrue(composeRule.onAllNodesWithText("Renta").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("Sueldo").fetchSemanticsNodes().isNotEmpty())
    }

}
