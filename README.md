# Midey

App Android para trabajadores de caja: qué días trabajaste, en qué turno y cuánto faltó o sobró al cerrar.

## Qué hace

- **Registro:** calendario del mes con una casilla de color por turno. Se cambia de mes deslizando, con las flechas o eligiéndolo en una cuadrícula, y avisa de los días sin registrar. Cada día puede ser un turno trabajado, más de uno, o un día no trabajado.
- **Turnos nocturnos:** un turno cuenta para el día en que empieza. El del lunes 7 p. m. al martes 7 a. m. es del lunes, y si abres la app el martes de madrugada te propone registrar el lunes.
- **Caja:** cada turno puede tener un faltante o un excedente. Se suman por separado: el excedente no descuenta el faltante.
- **Extra y feriado:** se marcan por turno y pueden combinarse.
- **Resumen:** faltante acumulado y comparación con el mes anterior, gráfico de caja por día, días, horas y reparto por turno. Se puede compartir en PDF.
- **Turnos:** crea los tuyos con nombre, horario y color. Cambiarlos o eliminarlos no altera los días ya registrados.
- **Recordatorio:** opcional. Avisa al terminar un turno si falta anotar la caja.
- **Configuración:** tema claro, oscuro o del sistema, moneda y recordatorio.

Funciona sin cuenta y sin internet.

## Abrir el proyecto

Necesitas Android Studio con el SDK de Android 37.1. Abre la carpeta y ejecuta la configuración `app`. Requiere Android 8.0 o superior en el teléfono.

```powershell
./gradlew assembleDebug            # APK en app/build/outputs/apk/debug
./gradlew testDebugUnitTest        # reglas de turnos, dinero y resumen
./gradlew connectedDebugAndroidTest # base de datos, con un dispositivo conectado
```

## Publicar una versión

`./gradlew assembleRelease` firma el APK con la clave descrita en `~/Android/claves/midey.properties` (`storeFile`, `storePassword` y `keyAlias`), o en el archivo que indique `MIDEY_SIGNING_FILE`. Todas las versiones deben usar la misma clave. Sube `versionCode` en cada una.

## Código

Kotlin, Jetpack Compose (Material 3) y Room, en `app/src/main/java/com/midey/app`:

- `domain`: reglas puras (horarios, dinero, resumen del mes).
- `data`: base de datos y preferencias.
- `ui`: tema, navegación y una carpeta por pantalla.
