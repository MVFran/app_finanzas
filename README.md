# Finanzas 1.1.0

App Android personal para llevar el control de tu dinero: cuentas con rendimiento, tarjetas de crédito con compras y MSI (incluidas compras ya iniciadas), préstamos por pagar y por cobrar, ingresos recurrentes (sueldo), deudas recurrentes, agenda, gasto seguro, flujo proyectado y recordatorios locales.

- **Tecnología:** Kotlin + Jetpack Compose + Material 3, SQLite nativo, WorkManager y `AlarmManager`.
- **Android:** `minSdk 26` (Android 8.0), `targetSdk 36`, probada en Android 15.
- **Datos:** 100 % locales. La app no declara permiso de `INTERNET`, no se conecta a bancos y no envía información a ningún servidor.
- **Moneda:** pesos mexicanos (MXN).
- **Base de datos:** versión 2 (migra automáticamente desde la 1.0.0 sin perder datos).

## Compilar e instalar

Requisitos en este equipo:

- Android Studio con su JDK incluido (`/Applications/Android Studio.app/Contents/jbr/Contents/Home`).
- Android SDK con plataforma `android-36.1` y build-tools instalados.
- No hace falta instalar Gradle: se usa el wrapper incluido (`gradlew`).

```bash
cd /Users/epadigital/Desktop/app_finanzas
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export PATH="$JAVA_HOME/bin:$PATH"

# APK de depuración
./gradlew :app:assembleDebug

# APK de release firmado (requiere keystore.properties y keystore/finanzas-release.jks)
./gradlew :app:assembleRelease

# Pruebas automatizadas (JVM + Robolectric, sin emulador)
./gradlew :app:testDebugUnitTest
```

Salidas:

- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release.apk`
- Copia lista para compartir: `dist/finanzas-1.1.0.apk`

Instalar o actualizar en un teléfono conectado por USB con depuración USB activa:

```bash
adb install -r dist/finanzas-1.1.0.apk
```

La actualización conserva los datos de la versión 1.0.0. Las actualizaciones deben firmarse con la misma llave.

> **Importante:** guarda `keystore/finanzas-release.jks` y `keystore.properties` en un lugar seguro. Sin esa llave no podrás publicar actualizaciones que instalen encima de la versión actual. Ambos están en `.gitignore`.

## Qué incluye

### Inicio
- Total disponible en grande con botón para ocultar montos.
- Rendimiento estimado acumulado, rendimiento de hoy y estado de cobertura de pagos.
- **Gasto seguro:** dinero disponible − pagos del periodo − colchón, hasta el próximo ingreso (o el horizonte configurado si no hay ingresos).
- **Duración del dinero:** simulación a 12 meses con tus ingresos y comparación sin ingresos nuevos.
- **Flujo proyectado:** próximos movimientos (pagos vencidos, pagos, deudas recurrentes e ingresos) con el saldo resultante después de cada uno. Ejemplo: *22 dic: BBVA −$2,000 → saldo $19,592.47*.
- Próximos pagos, cuentas, patrimonio (deudas, por cobrar, neto) y gráfica de evolución diaria.

### Cuentas
- Captura libre del **banco o institución** (sin botones predefinidos) y un alias para la cuenta.
- Saldo, tipo de cuenta y rendimiento opcional con tasa anual.
- Rendimiento diario estimado: `saldo × tasa anual × días / 365`. Se muestra aparte y se consolida cuando actualizas el saldo con el que te muestra el banco.
- Los bancos conocidos (Nu, Mercado Pago, Klar, BBVA, etc.) conservan su color e iniciales; los nombres nuevos reciben un color propio.

### Tarjetas de crédito
- Captura libre del **banco o emisor**, nombre/alias, día de corte, día límite de pago, límite de crédito opcional, tasa anual y comisión por pago tardío opcionales.
- Próximas fechas de corte y pago con meses cortos (por ejemplo, día 31 en febrero) y cuando el pago cae el mes siguiente al corte.
- **Libro de compras:**
  - Compra a contado: genera un pago único; puedes marcarla como **“ya pagada”** para que quede como historial sin sumar deuda.
  - Compra MSI: genera N mensualidades; las fechas se calculan a partir del corte de la compra.
  - **Compras ya iniciadas:** puedes indicar cuántas mensualidades ya se pagaron (por ejemplo, 5 de 14). La app marca esas mensualidades como **pagadas de inicio**, calcula las restantes (9), el saldo pendiente y la fecha del próximo pago. La fecha de compra se sugiere automáticamente según las mensualidades pagadas, pero puedes cambiarla.
  - Los pagos que registres después se aplican siempre a lo más antiguo de lo que falta. Las mensualidades pagadas de inicio no se mezclan con el historial de pagos.
  - Editar o eliminar una compra se permite mientras no tenga pagos adicionales registrados desde la app; los pagos iniciales sí se pueden ajustar.
- Aviso de recargo estimado si no pagas: interés mensual simple + comisión + IVA 16 % sobre ambos. Es una aproximación; tu banco puede calcularlo distinto.

### Préstamos
- **Debo:** préstamos bancarios, personales o con amigos. Se descuentan del dinero disponible y del gasto seguro.
- **Me deben:** dinero que prestaste. Se muestra en «Por cobrar», no se suma al dinero disponible y sí cuenta en el patrimonio neto.
- Monto original, **número de pagos**, **pagos ya realizados** (por ejemplo, 5 de 14), frecuencia (pago único, semanal, quincenal o mensual), monto por pago personalizable, primer pago, abonos e historial.
- Los pagos ya realizados cuentan como pagados de inicio y no hace falta registrarlos uno por uno; la fecha del primer pago original se sugiere automáticamente.
- Si hay pagos registrados desde la app, primero hay que eliminarlos para editar el préstamo; los pagos iniciales no bloquean la edición.

### Deudas recurrentes
- Nueva pestaña **Recurrentes** dentro de Deudas.
- Concepto libre (Renta, Netflix, Spotify, gym, etc.), monto mensual y día de pago (1 al 31; si el mes es más corto se usa el último día).
- Funcionan **automáticamente mes a mes**: no hay que marcarlas como pagadas; si el día ya pasó, la próxima fecha salta al siguiente mes.
- Se incluyen en pagos próximos, agenda, calendario, gasto seguro, flujo proyectado, duración del dinero y recordatorios (días antes y el día de pago).
- No suman a la deuda total ni al patrimonio porque son compromisos mensuales, no saldos pendientes.
- En la agenda se proyectan los próximos 24 meses.

### Agenda (antes Pagos)
- Tres vistas: **Movimientos / Ingresos / Calendario**.
- **Movimientos:** pagos de tarjetas, préstamos, deudas recurrentes, dinero por cobrar e ingresos, con filtros Todos, Por pagar, Por cobrar, Ingresos y Vencidos. Encabezado con próximo pago y próximo ingreso.
- **Ingresos:** registro y edición de sueldo u otros ingresos recurrentes.
  - Capturas el **total mensual** y la frecuencia: **mensual**, **quincenal** (se divide entre 2) o **semanal** (se divide entre 4).
  - Fecha de próximo pago; los pagos se proyectan cada 14 días (quincenal) o 7 días (semanal) a partir de esa fecha, por lo que algunos meses pueden tener un pago extra.
  - La app muestra el monto por pago, el total mensual y la próxima fecha.
- **Calendario:** movimientos del mes con puntos por tipo (por pagar, vencido, por cobrar e ingreso) y detalle del día seleccionado.
- El antiguo “Próximo ingreso” de Ajustes se migra automáticamente a esta sección si era recurrente.

### Gasto seguro, duración del dinero y flujo
- **Con ingresos registrados:** el gasto seguro se calcula hasta la fecha del próximo ingreso (el más cercano entre todos los ingresos). El ingreso no se suma al saldo disponible antes de recibirlo; solo define el horizonte y alimenta las proyecciones.
- **Sin ingresos:** se usa el horizonte configurable de 15, 30, 45 o 60 días (30 por defecto).
- **Duración del dinero:** simulación de 12 meses con ingresos y comparación sin ingresos nuevos. Si un pago deja el saldo en negativo, se muestra la fecha límite.
- **Flujo proyectado:** proyecta 90 días con saldo después de cada evento; los pagos vencidos se aplican al inicio y los ingresos se suman en su fecha.

### Notificaciones locales
- Días configurables antes del corte (1, 2, 3, 5, 7; por defecto 3 y 1) y aviso el día del corte.
- Días configurables antes del límite de pago (por defecto 5, 3 y 1), aviso el día límite y avisos de vencido (al día siguiente, a los 3 y 7 días).
- Recordatorios para deudas recurrentes con los mismos días de anticipación y el día de pago.
- Hora configurable (por defecto 9:00 a. m.).
- La notificación de pago de tarjeta incluye el monto estimado y cuánto más deberías si no pagas (o invita a configurar tasa y comisión).
- Notificación de prueba en Ajustes y aviso en Inicio para activar el permiso de notificaciones en Android 15.
- Se reprograman al abrir la app, al cambiar datos/ajustes, al reiniciar el teléfono, al cambiar hora/zona y con una revisión diaria de WorkManager.
- **Android 15:** las alarmas exactas requieren permiso especial; si no está concedido se usan alarmas inexactas, que pueden llegar con algunos minutos de diferencia pero conservan el día. Si fuerzas la detención de la app desde Ajustes del sistema, Android cancela las alarmas hasta que la vuelvas a abrir. El ahorro de batería de algunos fabricantes también puede retrasar avisos.

### Apariencia
- Modo claro, oscuro o según el sistema.
- **6 paletas de colores:** Bosque (actual), Océano, Ciruela, Terracota, Rosa y Grafito. Cada una tiene variantes clara y oscura ajustadas para mantener buen contraste en botones, chips, tarjetas, calendario, totales y textos.
- El selector está en **Ajustes → Apariencia** con muestras de color; el cambio se aplica al instante y se guarda en ajustes y respaldo.
- Los colores de marca de cada banco y los colores semánticos (rojo de vencido, verde de éxito, azul de por cobrar) se mantienen.

### Respaldo
- Exportar un archivo JSON legible con cuentas, tarjetas, compras, mensualidades (incluidos pagos iniciales), pagos, préstamos, abonos, ingresos, deudas recurrentes, paleta y ajustes. **Formato versión 2.**
- Importar respalda la compatibilidad con archivos versión 1 de la app 1.0.0: si tenían un próximo ingreso recurrente, se convierte en un ingreso.
- Importar reemplaza todos los datos actuales, valida el formato y recalcula la aplicación de pagos.
- No se incluye historial de snapshots en el respaldo; se reconstruye con el uso diario.

## Pruebas

```bash
./gradlew :app:testDebugUnitTest
```

La suite corre en la JVM sin emulador (34 pruebas):

- `FinanceMathTest`: dinero, rendimiento diario, fechas de corte y pago, MSI, préstamos, sueldo mensual dividido por frecuencia, ocurrencias de ingresos, fechas de recurrentes y recargo estimado.
- `FinanceRepositoryRobolectricTest`: base SQLite real bajo Robolectric; cuentas, rendimiento, compras MSI, compras y préstamos con pagos iniciales, aplicación/reversión de pagos, recálculo al cambiar corte/límite, préstamos, recurrentes, ingresos, gasto seguro, flujo proyectado, duración del dinero, respaldo v2/v1 y snapshots.
- `ReminderTest`: ventana de 60 días de alarmas de tarjetas y recurrentes, cancelación sin duplicados, ajustes de notificaciones y textos de recargo.
- `AppUiFlowTest` y `AppUiScreensTest`: flujos completos de interfaz con Compose + Robolectric (cuenta, tarjeta, compra MSI, compra y préstamo parcialmente pagados, pago, préstamo, abono, ingreso, recurrente, tema oscuro, paletas, edición/eliminación y ajustes). Generan capturas en `app/build/screenshots/`.

## Estructura del proyecto

```
app_finanzas/
├── app/src/main/java/com/personal/finanzas/
│   ├── core/FinanceMath.kt          # Cálculos puros: dinero, rendimiento, fechas, MSI, ingresos, recurrentes, recargos
│   ├── data/                        # Modelos, SQLite v2, repositorio y respaldo JSON v2
│   ├── notify/                      # Canales, alarmas de tarjetas y recurrentes, receptor, worker diario
│   ├── ui/                          # ViewModel, navegación, tema con paletas y pantallas Compose
│   └── MainActivity.kt / FinanzasApp.kt
├── app/src/test/                    # Pruebas JVM + Robolectric
├── keystore/ + keystore.properties  # Firma local (no versionar)
└── dist/                            # APK listo para instalar
```

## Notas de mantenimiento

- `FinanceDatabase` está en la versión 2. `onUpgrade` migra desde la versión 1 agregando `opening_paid_cents`, `incomes` y `recurring_expenses`.
- Los montos se guardan en centavos (`Long`) y las tasas en puntos base (`1 % = 100 bps`).
- Los pagos iniciales se guardan en `opening_paid_cents`; `paid_cents` siempre es `opening_paid_cents + pagos aplicados`.
- Para cambiar la versión: actualiza `versionCode` y `versionName` en `app/build.gradle.kts` y vuelve a compilar el release.
- El ícono de notificación y el ícono adaptativo están en `app/src/main/res/drawable/` y `mipmap-anydpi-v26/`.
