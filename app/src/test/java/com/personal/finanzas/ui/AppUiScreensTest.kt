package com.personal.finanzas.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.core.app.ApplicationProvider
import com.personal.finanzas.FinanzasApp
import com.personal.finanzas.Graph
import com.personal.finanzas.data.AccountType
import com.personal.finanzas.data.AppSettings
import com.personal.finanzas.data.FinanceRepository
import com.personal.finanzas.data.IncomeFrequency
import com.personal.finanzas.data.LoanDirection
import com.personal.finanzas.data.LoanFrequency
import com.personal.finanzas.data.ThemeMode
import com.personal.finanzas.data.ThemePalette
import org.junit.After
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
class AppUiScreensTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var rootView: View
    private lateinit var repository: FinanceRepository
    private var viewModelRef: AppViewModel? = null
    private val today = LocalDate.now()

    @Before
    fun seedData() {
        Graph.resetForTests()
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("finanzas.db")
        context.getSharedPreferences("finanzas_settings", Context.MODE_PRIVATE).edit().clear().commit()
        Graph.init(context)
        repository = Graph.repository
        seed(repository)
    }

    @After
    fun tearDown() {
        Graph.resetForTests()
    }

    private fun seed(repo: FinanceRepository) {
        val t = today
        repo.addAccount("Nu Cajita", "Nu", AccountType.DEBIT, 1_800_000, true, 1450, t.minusDays(20))
        repo.addAccount("Mercado Pago", "Mercado Pago", AccountType.WALLET, 420_000, true, 1500, t.minusDays(5))
        repo.addAccount("Klar", "Klar", AccountType.DEBIT, 230_000, true, 1300, t.minusDays(12))
        repo.addAccount("Efectivo", "Efectivo", AccountType.CASH, 125_000, false, 0, t)

        val nuCard = repo.addCard(
            "Nu Crédito", "Nu",
            cutDay = t.plusDays(3).dayOfMonth,
            dueDay = t.plusDays(11).dayOfMonth,
            creditLimitCents = 4_000_000,
            annualRateBps = 4500,
            lateFeeCents = 30_000
        )
        repo.addPurchase(nuCard, "Laptop", t.minusDays(5), 1_800_000, true, 12, 0, "Compra en MSI")
        repo.addPurchase(nuCard, "Celular", t.minusDays(3), 600_000, true, 6, 0, "")
        repo.addPurchase(nuCard, "Supermercado", t.minusDays(8), 185_000, false, 1, 0, "")
        repo.addPurchase(nuCard, "TV", t.minusMonths(3), 840_000, true, 12, 3, "Compra previa")
        repo.addCardPayment(nuCard, 650_000, t.minusDays(1), "Pago quincenal")

        val mpCard = repo.addCard(
            "Mercado Pago Crédito", "Mercado Pago",
            cutDay = t.plusDays(7).dayOfMonth,
            dueDay = t.plusDays(15).dayOfMonth,
            creditLimitCents = 1_500_000,
            annualRateBps = null,
            lateFeeCents = null
        )
        repo.addPurchase(mpCard, "Restaurante", t.minusMonths(2), 120_000, false, 1, 0, "Pendiente de pago")
        repo.addPurchase(mpCard, "Audífonos", t.minusDays(5), 300_000, true, 6, 0, "")

        repo.addLoan(
            LoanDirection.OWED, "BBVA", "Préstamo personal", 1_200_000, t.minusMonths(1).plusDays(5),
            LoanFrequency.MONTHLY, listOf(200_000, 200_000, 200_000, 200_000, 200_000, 200_000), 1, ""
        )
        val carlosLoan = repo.addLoan(
            LoanDirection.LENT, "Carlos", "Préstamo para un auto", 450_000, t.plusDays(7),
            LoanFrequency.MONTHLY, listOf(150_000, 150_000, 150_000), 0, ""
        )
        repo.addLoanPayment(carlosLoan, 150_000, t.minusDays(1), "Transferencia")
        repo.addLoan(
            LoanDirection.LENT, "Andrea", "Préstamo para un viaje", 200_000, t.plusDays(20),
            LoanFrequency.ONCE, listOf(200_000), 0, ""
        )

        repo.addIncome("Sueldo", 1_500_000, IncomeFrequency.MONTHLY, t.plusDays(8))
        repo.addIncome("Freelance", 300_000, IncomeFrequency.BIWEEKLY, t.plusDays(3))
        repo.addRecurringExpense("Renta", 450_000, t.plusDays(4).dayOfMonth, "Casa")
        repo.addRecurringExpense("Spotify", 11_900, t.plusDays(2).dayOfMonth, "")
        repo.addRecurringExpense("Netflix", 21_900, t.plusDays(8).dayOfMonth, "Plan familiar")

        repo.saveSettings(
            AppSettings(
                bufferCents = 300_000,
                horizonDays = 30,
                themeMode = ThemeMode.LIGHT
            )
        )
        // Historial sintético para la gráfica de evolución.
        for (i in 13 downTo 1) {
            repo.getOverview(t.minusDays(i.toLong()), recordSnapshot = true)
        }
    }

    private fun launchApp() {
        composeRule.setContent {
            rootView = LocalView.current
            val vm: AppViewModel = viewModel()
            viewModelRef = vm
            FinanzasApp(vm)
        }
        waitForText("DISPONIBLE TOTAL")
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(15_000) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun clickText(text: String) {
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text).performClick()
        composeRule.waitForIdle()
    }

    private fun verticalScrollNode() = composeRule.onNode(
        SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
    )

    private fun scrollDown() {
        composeRule.waitForIdle()
        verticalScrollNode().performTouchInput { swipeUp() }
        composeRule.waitForIdle()
    }

    private fun scrollToTop(times: Int = 2) {
        composeRule.waitForIdle()
        repeat(times) {
            verticalScrollNode().performTouchInput { swipeDown() }
            composeRule.waitForIdle()
        }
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
    fun captureMainTabs() {
        launchApp()
        capture("01_dashboard_top")
        runCatching { verticalScrollNode().performScrollToNode(hasText("Flujo proyectado")) }
        composeRule.waitForIdle()
        capture("01b_flujo_proyectado")
        scrollDown()
        capture("02_dashboard_mid")
        scrollDown()
        capture("03_dashboard_bottom")

        clickText("Cuentas")
        waitForText("TOTAL DISPONIBLE")
        capture("04_cuentas")
        scrollDown()
        capture("05_cuentas_bottom")

        clickText("Deudas")
        waitForText("DEUDA TOTAL EN TARJETAS")
        capture("06_deudas_tarjetas")
        scrollDown()
        capture("07_deudas_tarjetas_bottom")

        scrollToTop()
        clickText("Préstamos")
        scrollToTop()
        waitForText("DEBO EN PRÉSTAMOS")
        capture("08_prestamos")

        clickText("Por cobrar")
        scrollToTop()
        waitForText("ME DEBEN")
        capture("09_por_cobrar")

        clickText("Recurrentes")
        scrollToTop()
        waitForText("DEUDAS RECURRENTES AL MES")
        capture("09b_recurrentes")

        clickText("Agenda")
        waitForText("PRÓXIMO PAGO")
        capture("10_agenda_movimientos")
        scrollDown()
        capture("11_agenda_movimientos_2")
        scrollDown()
        capture("12_agenda_movimientos_3")

        scrollToTop(times = 3)
        composeRule.onAllNodesWithText("Ingresos")[0].performClick()
        composeRule.waitForIdle()
        waitForText("INGRESOS MENSUALES")
        capture("12b_agenda_ingresos")

        clickText("Calendario")
        scrollToTop(times = 3)
        capture("13_agenda_calendario")
        scrollDown()
        capture("14_agenda_calendario_2")

        clickText("Ajustes")
        waitForText("Permiso de notificaciones")
        capture("15_ajustes_top")
        scrollDown()
        capture("16_ajustes_mid")
        scrollDown()
        capture("17_ajustes_mid2")
        scrollDown()
        capture("18_ajustes_bottom")
    }

    @Test
    fun captureCardAndLoanDetails() {
        launchApp()
        clickText("Deudas")
        waitForText("DEUDA TOTAL EN TARJETAS")
        clickText("Nu Crédito")
        waitForText("Compras y MSI")
        capture("20_card_detail_top")
        scrollDown()
        capture("21_card_detail_mid")
        scrollDown()
        capture("22_card_detail_bottom")
        composeRule.onNodeWithContentDescription("Volver").performClick()
        composeRule.waitForIdle()
        clickText("Mercado Pago Crédito")
        waitForText("Compras y MSI")
        capture("23_card_detail_mp")
        composeRule.onNodeWithContentDescription("Volver").performClick()
        composeRule.waitForIdle()

        clickText("Por cobrar")
        waitForText("ME DEBEN")
        clickText("Carlos")
        waitForText("Pagos esperados")
        capture("24_loan_lent_detail")
        composeRule.onNodeWithContentDescription("Volver").performClick()
        composeRule.waitForIdle()
        clickText("Préstamos")
        waitForText("DEBO EN PRÉSTAMOS")
        clickText("BBVA")
        waitForText("Pagos programados")
        capture("25_loan_owed_detail")
    }
    @Test
    fun capturePaletteVariants() {
        launchApp()
        val palettes = listOf(
            ThemePalette.OCEAN, ThemePalette.PLUM, ThemePalette.TERRACOTTA, ThemePalette.ROSE, ThemePalette.SLATE
        )
        for (palette in palettes) {
            composeRule.runOnIdle { viewModelRef!!.updateSettings { it.copy(palette = palette) } }
            composeRule.waitForIdle()
            composeRule.waitUntil(15_000) { Graph.repository.getSettings().palette == palette }
            waitForText("DISPONIBLE TOTAL")
            capture("palette_${palette.name.lowercase()}")
        }
        composeRule.runOnIdle {
            viewModelRef!!.updateSettings { it.copy(palette = ThemePalette.PLUM, themeMode = ThemeMode.DARK) }
        }
        composeRule.waitUntil(8_000) {
            Graph.repository.getSettings().palette == ThemePalette.PLUM &&
                Graph.repository.getSettings().themeMode == ThemeMode.DARK
        }
        composeRule.waitForIdle()
        waitForText("DISPONIBLE TOTAL")
        capture("palette_plum_dark")
    }

}
