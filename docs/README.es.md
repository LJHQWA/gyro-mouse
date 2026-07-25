# GyroMouse — ratón virtual giroscópico

[English](../README.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | **Español** | [Italiano](README.it.md) | [Português](README.pt.md) | [Русский](README.ru.md)

**Devuelve a la vida un teléfono con la pantalla táctil rota.**

GyroMouse es una aplicación de accesibilidad que permite manejar por completo un teléfono Android sin tocar nunca la pantalla: **inclina el teléfono** para mover un puntero, usa las **teclas de volumen** para tocar y arrastrar, y **sacude el teléfono** para activar Atrás e Inicio. Funciona en cualquier dispositivo Android 8.0+ con la pantalla táctil rota pero la imagen intacta, siempre que la configuración inicial pueda hacerse con un ratón externo o ADB.

## Características

| Acción | Gesto |
|--------|-------|
| Mover el puntero | Inclinar el teléfono (el puntero rueda hacia el lado bajado; más inclinación = más rápido) |
| Tocar | Subir volumen, pulsación corta |
| Pulsación prolongada | Subir volumen, pulsación larga (≥ 0,45 s) |
| Arrastrar / deslizar | **Mantener bajar volumen + inclinar** (soltar = levantar el dedo) |
| Recentrar | Bajar volumen, pulsación corta (el agarre actual pasa a ser neutro; el puntero vuelve al centro) |
| Atrás | Sacudir el teléfono a la izquierda |
| Inicio | Sacudir el teléfono hacia abajo |

Otros puntos destacados:

- **Independiente del dispositivo**: el tamaño y la velocidad del puntero se escalan por densidad de pantalla (dp): misma sensación en cualquier resolución; compatible con vertical y horizontal
- **Ajustes en la app**: sensibilidad (30–300 %), gestos de sacudida on/off, fuerza de activación (50–200 %) — efecto inmediato
- **Multilingüe**: 17 idiomas, con respaldo en inglés
- **Supervivencia agresiva**: notificación permanente + wake lock + watchdog (reactiva el servicio si el sistema lo mata) + arranque automático
- **Compatible con Direct Boot**: tras un reinicio el puntero funciona **antes del primer desbloqueo** — esencial para introducir el PIN
- **Cero dependencias**: Java puro, sin bibliotecas de terceros, APK diminuto

## Cómo funciona

- **Superposición del puntero**: una ventana de accesibilidad `TYPE_ACCESSIBILITY_OVERLAY` que no intercepta eventos táctiles
- **Detección de postura**: `TYPE_GAME_ROTATION_VECTOR` (fusión giroscopio + acelerómetro, sin deriva de magnetómetro; respaldo en `TYPE_ROTATION_VECTOR`); la inclinación respecto a la postura neutra calibrada se convierte en velocidad mediante zona muerta y ganancia
- **Inyección de entrada**: `AccessibilityService.dispatchGesture()` para toques, pulsaciones largas y arrastres continuos (`StrokeDescription.continueStroke`) — sin root
- **Captura de teclas de volumen**: filtrado de eventos de tecla de accesibilidad (`FLAG_REQUEST_FILTER_KEY_EVENTS`)
- **Detección de sacudidas**: un oyente giroscópico permanente vigila la velocidad angular; pico positivo en Z = sacudida a la izquierda (Atrás), pico negativo en X = sacudida hacia abajo (Inicio). Los umbrales por defecto provienen de datos de gestos reales grabados y quedan muy por encima del uso normal; tras activarse, el puntero se congela 0,7 s y un período refractario de 0,9 s evita dobles activaciones

## Requisitos

- Android 8.0 (API 26) o superior
- Sensor de vector de rotación (casi todos los teléfonos; las sacudidas requieren además giroscopio)
- **Una** de estas opciones para la configuración inicial:
  - Un ratón USB-C / OTG (lo más sencillo: plug-and-play, compatible de forma nativa con Android)
  - Un ordenador con ADB (la depuración USB debía estar activada antes de romperse la pantalla)

## Instalación

### Opción A: ratón externo (sin ordenador)

1. Instala el APK con el ratón (compílalo o descárgalo de Releases)
2. Abre GyroMouse, toca «Abrir ajustes de accesibilidad» y activa el servicio **Puntero GyroMouse**
3. Cuando aparezca el puntero, desconecta el ratón: inclinación + teclas de volumen toman el control

### Opción B: ADB (sin hardware adicional)

```bash
# Instalar
adb install app-debug.apk

# Activar el servicio sin tocar la pantalla
adb shell settings put secure enabled_accessibility_services com.gyromouse.app/com.gyromouse.app.GyroMouseService
adb shell settings put secure accessibility_enabled 1
```

### Muy recomendado: refuerzo por ADB (supervivencia y autorresurrección)

Estos comandos de una sola vez permiten al watchdog reactivar el servicio tras un cierre forzado y eximen a la app de los cierres por ahorro de batería. Sobreviven a las actualizaciones:

```bash
# Permitir a la app reescribir el ajuste de accesibilidad
adb shell pm grant com.gyromouse.app android.permission.WRITE_SECURE_SETTINGS

# Mostrar la notificación permanente
adb shell pm grant com.gyromouse.app android.permission.POST_NOTIFICATIONS

# Lista blanca de optimización de batería + exenciones en segundo plano
adb shell dumpsys deviceidle whitelist +com.gyromouse.app
adb shell cmd appops set com.gyromouse.app RUN_ANY_IN_BACKGROUND allow
adb shell cmd appops set com.gyromouse.app RUN_IN_BACKGROUND allow
```

### Sistemas Android muy personalizados

Algunos fabricantes incluyen gestores de arranque de aplicaciones agresivos que matan servicios en segundo plano pese a los ajustes anteriores. Si tu sistema tiene una pantalla de «gestión de inicio de aplicaciones» / «inicio automático», cambia GyroMouse a **gestión manual** y permite inicio automático, inicio secundario y actividad en segundo plano.

## Consejos

- Tras cambiar la forma de sujetar el teléfono, pulsación corta de bajar volumen para recentrar con el nuevo agarre
- ¿Las sacudidas se activan sin querer (o no se activan)? Ajusta la «fuerza de activación» en la app o desactívalas
- Entrada de texto: pulsa el teclado en pantalla con el puntero; el dictado por voz va bien para textos largos
- En el escritorio, [scrcpy](https://github.com/Genymobile/scrcpy) refleja y controla el teléfono desde el ordenador; GyroMouse te cubre lejos de él

## Compilar desde el código fuente

Un proyecto Android Gradle estándar: ábrelo en Android Studio, o:

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Sin dependencias de terceros; `compileSdk 36 / minSdk 26 / targetSdk 34`.

## Ajuste de las sacudidas (avanzado)

Los umbrales varían según la persona. El servicio puede grabar datos brutos de sensores para análisis sin conexión:

```bash
# Iniciar grabación (giroscopio + aceleración lineal, ~400 Hz, CSV)
adb shell am broadcast -a com.gyromouse.RECORD_START --es label mygesture
# ... realiza tu gesto varias veces ...
adb shell am broadcast -a com.gyromouse.RECORD_STOP

# Recuperar los datos (formato: timestamp_ns,type(G/A),x,y,z)
adb pull /storage/emulated/0/Android/data/com.gyromouse.app/files/
```

Analiza el eje dominante y el pico de cada sacudida y ajusta `FLICK_BACK_Z` / `FLICK_HOME_X` en `GyroMouseService.java`. Durante la grabación se suspenden el arrastre y la detección de sacudidas.

## Limitaciones conocidas

- La autorización inicial de accesibilidad no puede eludirse por completo: es el diseño de seguridad de Android; un teléfono sin depuración USB ni ratón OTG no puede configurarse
- Los eventos de teclas de volumen inyectados por ADB (`input keyevent`) esquivan el filtro de teclas: prueba con los botones físicos
- El wake lock permanente prioriza «no morir nunca» sobre la batería; el dispositivo objetivo suele estar enchufado
- El puntero funciona en el teclado PIN de la pantalla de bloqueo (Direct Boot), pero algunas pantallas de bloqueo de fabricante pueden restringir los gestos inyectados

## Licencia

[MIT License](../LICENSE)
