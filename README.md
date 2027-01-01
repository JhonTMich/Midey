# Midey

App Android para trabajadores de caja: qué días trabajaste, en qué turno y cuánto faltó o sobró al cerrar.

## Qué hace

- **Registro:** calendario del mes con una casilla de color por turno. Se cambia de mes deslizando, con las flechas o eligiéndolo en una cuadrícula, y avisa de los días sin registrar. Cada día puede ser un turno trabajado, más de uno, o un día no trabajado.
- **Turnos nocturnos:** un turno cuenta para el día en que empieza. El del lunes 7 p. m. al martes 7 a. m. es del lunes, y si abres la app el martes de madrugada te propone registrar el lunes.
- **Caja:** el efectivo y la tarjeta se cierran por separado, y en un mismo turno puede faltar en uno y sobrar en el otro. Faltantes y excedentes se suman aparte: lo que sobra no descuenta lo que falta.
- **Extra y feriado:** se marcan por turno y pueden combinarse.
- **Resumen:** faltante acumulado y comparación con el mes anterior, gráfico de caja por día, días, horas y reparto por turno. Se puede compartir en PDF.
- **Turnos:** crea los tuyos con nombre, horario y color. Cambiarlos o eliminarlos no altera los días ya registrados.
- **Recordatorio:** opcional. Avisa al terminar un turno si falta anotar la caja.
- **Cuenta:** opcional, con usuario y contraseña. Guarda turnos y registros en la nube y los recupera al reinstalar la app o cambiar de teléfono. Cada persona ve solo lo suyo.
- **Actualizaciones:** al abrirse con internet, busca la última versión publicada en GitHub. Si aceptas, la descarga y abre el instalador; Android pide confirmarlo.
- **Configuración:** cuenta, tema claro, oscuro o del sistema, moneda y recordatorio. El tema, la moneda y el recordatorio se guardan solo en el teléfono.

Funciona sin cuenta y sin internet. Con cuenta, los cambios hechos sin conexión se suben al recuperarla. Para iniciar o cerrar sesión sí hace falta conexión.

## Abrir el proyecto

Necesitas Android Studio con el SDK de Android 37.1. Abre la carpeta y ejecuta la configuración `app`. Requiere Android 8.0 o superior en el teléfono.

```powershell
./gradlew assembleDebug            # APK en app/build/outputs/apk/debug
./gradlew testDebugUnitTest        # reglas de turnos, dinero y resumen
./gradlew connectedDebugAndroidTest # base de datos, con un dispositivo conectado
```

## Nube (Firebase)

Usa Authentication y Firestore en el plan gratuito. Sin `app/google-services.json`, que no está en el repositorio, la app compila y funciona sin cuenta. Para obtenerlo, desde la carpeta `firebase` y con la CLI de Firebase:

```powershell
firebase apps:sdkconfig ANDROID --out ../app/google-services.json --project ID_DEL_PROYECTO
firebase deploy --project ID_DEL_PROYECTO   # reglas de privacidad y acceso con contraseña
```

**Crear un usuario:** en la consola de Firebase, Authentication > Usuarios > Agregar usuario. El correo es `nombre@ID_DEL_PROYECTO.firebaseapp.com`; en la app basta con escribir `nombre`. Ese correo no recibe mensajes: quien olvide la contraseña necesita que el administrador le cree otra cuenta, así que conviene anotarla. No borres un usuario con datos: al volver a crearlo recibe otro identificador y deja de verlos.

**Registro cerrado:** en Authentication > Configuración > Acciones del usuario, desactiva la creación de cuentas para que solo el administrador las cree.

**Probar en local:** `firebase emulators:start --only auth,firestore --project ID_DEL_PROYECTO` y `./gradlew assembleDebug "-PfirebaseEmulator=10.0.2.2"`.

## Publicar una versión

`./gradlew assembleRelease` firma el APK con la clave descrita en `~/Android/claves/midey.properties` (`storeFile`, `storePassword` y `keyAlias`), o en el archivo que indique `MIDEY_SIGNING_FILE`. Todas las versiones deben usar la misma clave. Sube `versionCode` y `versionName` en cada una.

Para que la app avise de ella, publícala en GitHub con la etiqueta `vX.Y.Z` y el APK adjunto. Las marcadas como borrador o preliminares no se anuncian.

## Código

Kotlin, Jetpack Compose (Material 3) y Room, en `app/src/main/java/com/midey/app`:

- `domain`: reglas puras (horarios, dinero, resumen del mes).
- `data`: base de datos, preferencias y copia en la nube. El teléfono es siempre la fuente de lo que se ve; `CloudAccount` sube los cambios e incorpora los de otros teléfonos (gana el más reciente).
- `ui`: tema, navegación y una carpeta por pantalla.
