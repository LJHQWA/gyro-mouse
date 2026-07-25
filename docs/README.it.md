# GyroMouse — mouse virtuale giroscopico

[English](../README.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Español](README.es.md) | **Italiano** | [Português](README.pt.md) | [Русский](README.ru.md)

**Riporta in vita un telefono con il touch screen rotto.**

GyroMouse è un'app di accessibilità che consente di usare completamente un telefono Android senza mai toccare lo schermo: **inclina il telefono** per muovere un puntatore, usa i **tasti del volume** per toccare e trascinare, e **dai uno scatto** al telefono per attivare Indietro e Home. Funziona su qualsiasi dispositivo Android 8.0+ con touch screen rotto ma display funzionante, purché la configurazione iniziale sia possibile con un mouse esterno o ADB.

## Funzionalità

| Azione | Gesto |
|--------|-------|
| Muovere il puntatore | Inclinare il telefono (il puntatore rotola verso il lato abbassato; più inclinazione = più veloce) |
| Tocco | Volume su, pressione breve |
| Pressione prolungata | Volume su, pressione lunga (≥ 0,45 s) |
| Trascinare / scorrere | **Tenere premuto volume giù + inclinare** (rilasciare = alzare il dito) |
| Ricentrare | Volume giù, pressione breve (l'impugnatura attuale diventa neutra; il puntatore torna al centro) |
| Indietro | Scatto del telefono a sinistra |
| Home | Scatto del telefono in basso |

Altri punti di forza:

- **Indipendente dal dispositivo**: dimensione e velocità del puntatore sono scalate per densità (dp) — stessa sensazione su ogni risoluzione; supporta verticale e orizzontale
- **Impostazioni nell'app**: sensibilità (30–300%), gesti a scatto on/off, forza di attivazione (50–200%) — effetto immediato
- **Multilingue**: 17 lingue, con fallback in inglese
- **Keep-alive aggressivo**: notifica permanente + wake lock + watchdog (riattiva il servizio se il sistema lo termina) + avvio automatico al boot
- **Compatibile Direct Boot**: dopo un riavvio il puntatore funziona **prima del primo sblocco** — essenziale per inserire il PIN
- **Zero dipendenze**: Java puro, nessuna libreria di terze parti, APK minuscolo

## Come funziona

- **Overlay del puntatore**: una finestra di accessibilità `TYPE_ACCESSIBILITY_OVERLAY` che non intercetta gli eventi touch
- **Rilevamento della postura**: `TYPE_GAME_ROTATION_VECTOR` (fusione giroscopio + accelerometro, senza deriva del magnetometro; fallback su `TYPE_ROTATION_VECTOR`); l'inclinazione rispetto alla posizione neutra calibrata diventa velocità tramite zona morta e guadagno
- **Iniezione di input**: `AccessibilityService.dispatchGesture()` per tocchi, pressioni prolungate e trascinamenti continui (`StrokeDescription.continueStroke`) — senza root
- **Cattura dei tasti volume**: filtraggio degli eventi tastiera dell'accessibilità (`FLAG_REQUEST_FILTER_KEY_EVENTS`)
- **Rilevamento degli scatti**: un listener giroscopico permanente sorveglia la velocità angolare; picco positivo su Z = scatto a sinistra (Indietro), picco negativo su X = scatto in basso (Home). Le soglie predefinite derivano da dati di gesti reali registrati e sono ben oltre l'uso normale; dopo l'attivazione il puntatore si blocca per 0,7 s e un periodo refrattario di 0,9 s evita doppie attivazioni

## Requisiti

- Android 8.0 (API 26) o successivo
- Un sensore vettore di rotazione (presente su quasi tutti i telefoni; gli scatti richiedono anche il giroscopio)
- **Una** delle seguenti opzioni per la configurazione iniziale:
  - Un mouse USB-C / OTG (il più semplice — plug-and-play, supportato nativamente da Android)
  - Un computer con ADB (il debug USB deve essere stato attivato prima della rottura dello schermo)

## Installazione

### Opzione A: mouse esterno (senza computer)

1. Installa l'APK con il mouse (compilalo o scaricalo dalle Releases)
2. Apri GyroMouse, tocca «Apri le impostazioni di accessibilità» e attiva il servizio **Puntatore GyroMouse**
3. Quando appare il puntatore, scollega il mouse — inclinazione + tasti volume prendono il controllo

### Opzione B: ADB (nessun hardware aggiuntivo)

```bash
# Installare
adb install app-debug.apk

# Attivare il servizio senza toccare lo schermo
adb shell settings put secure enabled_accessibility_services com.gyromouse.app/com.gyromouse.app.GyroMouseService
adb shell settings put secure accessibility_enabled 1
```

### Fortemente consigliato: rafforzamento ADB (keep-alive e auto-resurrezione)

Questi comandi una tantum consentono al watchdog di riattivare il servizio dopo un'uccisione e esentano l'app dai risparmi energetici. Sopravvivono agli aggiornamenti:

```bash
# Consentire all'app di riscrivere l'impostazione di accessibilità
adb shell pm grant com.gyromouse.app android.permission.WRITE_SECURE_SETTINGS

# Mostrare la notifica permanente
adb shell pm grant com.gyromouse.app android.permission.POST_NOTIFICATIONS

# Whitelist ottimizzazione batteria + esenzioni in background
adb shell dumpsys deviceidle whitelist +com.gyromouse.app
adb shell cmd appops set com.gyromouse.app RUN_ANY_IN_BACKGROUND allow
adb shell cmd appops set com.gyromouse.app RUN_IN_BACKGROUND allow
```

### Sistemi Android pesantemente personalizzati

Alcuni produttori includono gestori di avvio app aggressivi che terminano i servizi in background nonostante le impostazioni sopra. Se il tuo sistema ha una schermata «gestione avvio app» / «avvio automatico», imposta GyroMouse su **gestione manuale** e consenti avvio automatico, avvio secondario e attività in background.

## Suggerimenti

- Dopo aver cambiato impugnatura, pressione breve di volume giù per ricentrare sulla nuova presa
- Scatti attivati per sbaglio (o mai)? Regola la «forza di attivazione» nell'app, o disattivali
- Inserimento testo: clicca la tastiera su schermo con il puntatore; la dettatura vocale è comoda per testi lunghi
- Alla scrivania [scrcpy](https://github.com/Genymobile/scrcpy) rispecchia e controlla il telefono dal computer; GyroMouse copre il resto

## Compilazione dai sorgenti

Un progetto Android Gradle standard — aprilo in Android Studio, oppure:

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Nessuna dipendenza di terze parti; `compileSdk 36 / minSdk 26 / targetSdk 34`.

## Taratura degli scatti (avanzato)

Le soglie variano da persona a persona. Il servizio può registrare i dati grezzi dei sensori per l'analisi offline:

```bash
# Avviare la registrazione (giroscopio + accelerazione lineare, ~400 Hz, CSV)
adb shell am broadcast -a com.gyromouse.RECORD_START --es label mygesture
# ... esegui il gesto più volte ...
adb shell am broadcast -a com.gyromouse.RECORD_STOP

# Recuperare i dati (formato: timestamp_ns,type(G/A),x,y,z)
adb pull /storage/emulated/0/Android/data/com.gyromouse.app/files/
```

Analizza l'asse dominante e il picco di ogni scatto, poi regola `FLICK_BACK_Z` / `FLICK_HOME_X` in `GyroMouseService.java`. Durante la registrazione trascinamento e rilevamento degli scatti sono sospesi.

## Limitazioni note

- L'autorizzazione iniziale di accessibilità non può essere del tutto aggirata — è il design di sicurezza di Android; un telefono senza debug USB né mouse OTG non può essere configurato
- Gli eventi dei tasti volume iniettati via ADB (`input keyevent`) bypassano il filtro tasti — per i test premere i pulsanti fisici
- Il wake lock permanente privilegia «mai terminato» rispetto alla batteria; il dispositivo di destinazione resta di solito in carica
- Il puntatore funziona sul tastierino PIN della schermata di blocco (Direct Boot), ma alcune schermate di blocco dei produttori possono limitare i gesti iniettati

## Licenza

[MIT License](../LICENSE)
