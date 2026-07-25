# GyroMouse — virtuelle Gyroskop-Maus

[English](../README.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | **Deutsch** | [Français](README.fr.md) | [Español](README.es.md) | [Italiano](README.it.md) | [Português](README.pt.md) | [Русский](README.ru.md)

**Erweckt ein Telefon mit defektem Touchscreen zu neuem Leben.**

GyroMouse ist eine Bedienungshilfen-App, mit der sich ein Android-Telefon vollständig bedienen lässt, ohne den Bildschirm je zu berühren: **Neigen Sie das Telefon**, um einen Zeiger zu bewegen, nutzen Sie die **Lautstärketasten** zum Tippen und Ziehen, und **schnellen Sie das Telefon**, um Zurück und Startbildschirm auszulösen. Funktioniert auf jedem Android-8.0+-Gerät mit defektem Touchscreen, aber intaktem Display — sofern die Ersteinrichtung mit einer externen Maus oder ADB möglich ist.

## Funktionen

| Aktion | Geste |
|--------|-------|
| Zeiger bewegen | Telefon neigen (der Zeiger rollt zur abgesenkten Seite; stärker = schneller) |
| Tippen | Lauter, kurz drücken |
| Langes Drücken | Lauter, lang drücken (≥ 0,45 s) |
| Ziehen / Wischen | **Leiser halten + neigen** (loslassen = Finger heben) |
| Zentrieren | Leiser, kurz drücken (aktuelle Haltung wird neutral; Zeiger springt zur Bildschirmmitte) |
| Zurück | Telefon nach links schnellen |
| Startbildschirm | Telefon nach unten schnellen |

Weitere Highlights:

- **Geräteunabhängig**: Zeigergröße und -geschwindigkeit sind dichteskaliert (dp) — gleiches Gefühl auf jeder Auflösung; Hoch- und Querformat werden unterstützt
- **Einstellungen in der App**: Empfindlichkeit (30–300 %), Schnell-Gesten ein/aus, Auslösekraft (50–200 %) — sofort wirksam
- **Mehrsprachig**: 17 Sprachen, Rückfall auf Englisch
- **Aggressives Keep-alive**: dauerhafte Benachrichtigung + Wake-Lock + Watchdog (reaktiviert den Dienst, wenn das System ihn beendet) + Autostart beim Booten
- **Direct-Boot-fähig**: Nach einem Neustart funktioniert der Zeiger **vor dem ersten Entsperren** — unverzichtbar für die PIN-Eingabe
- **Keine Abhängigkeiten**: reines Java, keine Drittanbieter-Bibliotheken, winzige APK

## Funktionsweise

- **Zeiger-Overlay**: ein `TYPE_ACCESSIBILITY_OVERLAY`-Fenster, das keine Touch-Ereignisse abfängt
- **Lageerkennung**: `TYPE_GAME_ROTATION_VECTOR` (Gyroskop + Beschleunigungssensor, keine Magnetometer-Drift; Rückfall auf `TYPE_ROTATION_VECTOR`); die Neigung relativ zur kalibrierten Neutrallage wird über Totzone und Verstärkung in Geschwindigkeit umgesetzt
- **Eingabe-Injektion**: `AccessibilityService.dispatchGesture()` für Tippen, langes Drücken und kontinuierliches Ziehen (`StrokeDescription.continueStroke`) — kein Root nötig
- **Lautstärketasten-Abfangen**: Tastenereignis-Filterung der Bedienungshilfen (`FLAG_REQUEST_FILTER_KEY_EVENTS`)
- **Schnell-Gesten-Erkennung**: ein permanenter Gyroskop-Listener überwacht die Winkelgeschwindigkeit; positiver Z-Peak = links (Zurück), negativer X-Peak = unten (Start). Die Standard-Schwellwerte stammen aus aufgezeichneten realen Gesten und liegen weit über dem Niveau normaler Bedienung; nach dem Auslösen friert der Zeiger 0,7 s ein, eine Refraktärzeit von 0,9 s verhindert Doppelauslösungen

## Voraussetzungen

- Android 8.0 (API 26) oder neuer
- Rotationsvektor-Sensor (praktisch alle Telefone; Schnell-Gesten benötigen zusätzlich ein Gyroskop)
- **Eine** der folgenden Möglichkeiten für die Ersteinrichtung:
  - USB-C-/OTG-Maus (am einfachsten — Plug-and-Play, nativ von Android unterstützt)
  - Computer mit ADB (USB-Debugging muss vor dem Displayschaden aktiviert worden sein)

## Installation

### Option A: externe Maus (kein Computer nötig)

1. APK mit der Maus installieren (selbst bauen oder aus den Releases laden)
2. GyroMouse öffnen, „Bedienungshilfen öffnen" antippen und den Dienst **GyroMouse-Zeiger** aktivieren
3. Sobald der Zeiger erscheint, Maus abziehen — Neigen + Lautstärketasten übernehmen

### Option B: ADB (keine zusätzliche Hardware)

```bash
# Installieren
adb install app-debug.apk

# Dienst ohne Bildschirmberührung aktivieren
adb shell settings put secure enabled_accessibility_services com.gyromouse.app/com.gyromouse.app.GyroMouseService
adb shell settings put secure accessibility_enabled 1
```

### Dringend empfohlen: ADB-Härtung (Keep-alive und Selbstwiederbelebung)

Diese einmaligen Befehle ermöglichen dem Watchdog, den Dienst nach einem Kill zu reaktivieren, und befreien die App von Energiespar-Kills. Sie überstehen App-Updates:

```bash
# Der App das Umschreiben der Bedienungshilfen-Einstellung erlauben
adb shell pm grant com.gyromouse.app android.permission.WRITE_SECURE_SETTINGS

# Dauerhafte Benachrichtigung anzeigen
adb shell pm grant com.gyromouse.app android.permission.POST_NOTIFICATIONS

# Akku-Optimierungs-Whitelist + Hintergrund-Ausnahmen
adb shell dumpsys deviceidle whitelist +com.gyromouse.app
adb shell cmd appops set com.gyromouse.app RUN_ANY_IN_BACKGROUND allow
adb shell cmd appops set com.gyromouse.app RUN_IN_BACKGROUND allow
```

### Stark angepasste Android-Systeme

Manche Hersteller liefern aggressive App-Start-Manager aus, die Hintergrunddienste trotz obiger Einstellungen beenden. Falls Ihr System einen Bildschirm „App-Start-Verwaltung"/„Autostart" hat, stellen Sie GyroMouse auf **manuelle Verwaltung** und erlauben Sie Autostart, sekundären Start und Hintergrundaktivität.

## Tipps

- Nach einem Wechsel der Handhaltung: Leiser kurz drücken, um auf die neue Haltung zu zentrieren
- Schnell-Gesten lösen versehentlich (oder gar nicht) aus? „Auslösekraft" in der App anpassen oder Gesten deaktivieren
- Texteingabe: Bildschirmtastatur mit dem Zeiger anklicken; für längere Texte bietet sich Spracheingabe an
- Am Schreibtisch spiegelt [scrcpy](https://github.com/Genymobile/scrcpy) das Telefon auf den Computer; unterwegs übernimmt GyroMouse

## Aus dem Quellcode bauen

Ein Standard-Android-Gradle-Projekt — in Android Studio öffnen oder:

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Keine Drittanbieter-Abhängigkeiten; `compileSdk 36 / minSdk 26 / targetSdk 34`.

## Schnell-Gesten abstimmen (fortgeschritten)

Schwellwerte sind individuell. Der Dienst kann Roh-Sensordaten zur Offline-Analyse aufzeichnen:

```bash
# Aufzeichnung starten (Gyroskop + lineare Beschleunigung, ~400 Hz, CSV)
adb shell am broadcast -a com.gyromouse.RECORD_START --es label mygesture
# ... Geste mehrmals ausführen ...
adb shell am broadcast -a com.gyromouse.RECORD_STOP

# Daten abholen (Format: timestamp_ns,type(G/A),x,y,z)
adb pull /storage/emulated/0/Android/data/com.gyromouse.app/files/
```

Dominante Achse und Spitzenwert jeder Geste analysieren, dann `FLICK_BACK_Z` / `FLICK_HOME_X` in `GyroMouseService.java` anpassen. Während der Aufzeichnung sind Ziehen und Gestenerkennung pausiert.

## Bekannte Einschränkungen

- Die erstmalige Bedienungshilfen-Freigabe lässt sich nicht vollständig umgehen — das ist Androids Sicherheitsdesign; ohne USB-Debugging und ohne OTG-Maus ist keine Einrichtung möglich
- Per ADB injizierte Lautstärketasten-Ereignisse (`input keyevent`) umgehen den Tastenfilter — zum Testen die physischen Tasten drücken
- Das permanente Wake-Lock stellt „wird nie beendet" über die Akkulaufzeit; das Zielgerät hängt üblicherweise am Ladegerät
- Der Zeiger funktioniert auf dem Sperrbildschirm-PIN-Feld (Direct Boot), aber manche Hersteller-Sperrbildschirme schränken injizierte Gesten ein

## Lizenz

[MIT License](../LICENSE)
