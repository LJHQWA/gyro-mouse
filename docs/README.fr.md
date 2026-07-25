# GyroMouse — souris virtuelle gyroscopique

[English](../README.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [Deutsch](README.de.md) | **Français** | [Español](README.es.md) | [Italiano](README.it.md) | [Português](README.pt.md) | [Русский](README.ru.md)

**Redonnez vie à un téléphone dont l'écran tactile est cassé.**

GyroMouse est une application d'accessibilité qui permet de contrôler entièrement un téléphone Android sans jamais toucher l'écran : **inclinez le téléphone** pour déplacer un pointeur, utilisez les **touches de volume** pour toucher et glisser, et **donnez un coup sec** au téléphone pour déclencher Retour et Accueil. Fonctionne sur tout appareil Android 8.0+ dont l'écran tactile est cassé mais dont l'affichage fonctionne, à condition de pouvoir effectuer la configuration initiale avec une souris externe ou ADB.

## Fonctionnalités

| Action | Geste |
|--------|-------|
| Déplacer le pointeur | Incliner le téléphone (le pointeur roule vers le côté abaissé ; plus incliné = plus rapide) |
| Toucher | Volume +, appui court |
| Appui prolongé | Volume +, appui long (≥ 0,45 s) |
| Glisser / balayer | **Maintenir volume − + incliner** (relâcher = lever le doigt) |
| Recentrer | Volume −, appui court (la prise en main actuelle devient neutre ; le pointeur revient au centre) |
| Retour | Coup sec vers la gauche |
| Accueil | Coup sec vers le bas |

Autres points forts :

- **Indépendant de l'appareil** : taille et vitesse du pointeur sont calculées en densité d'écran (dp) — même sensation sur toute résolution ; portrait et paysage pris en charge
- **Réglages dans l'application** : sensibilité (30–300 %), gestes rapides on/off, force de déclenchement (50–200 %) — effet immédiat
- **Multilingue** : 17 langues, repli sur l'anglais
- **Maintien en vie agressif** : notification permanente + wake lock + chien de garde (réactive le service si le système le tue) + démarrage automatique au boot
- **Compatible Direct Boot** : après un redémarrage, le pointeur fonctionne **avant le premier déverrouillage** — indispensable pour saisir le code PIN
- **Zéro dépendance** : Java pur, aucune bibliothèque tierce, APK minuscule

## Fonctionnement

- **Superposition du pointeur** : une fenêtre d'accessibilité `TYPE_ACCESSIBILITY_OVERLAY` qui n'intercepte aucun événement tactile
- **Détection de posture** : `TYPE_GAME_ROTATION_VECTOR` (fusion gyroscope + accéléromètre, sans dérive magnétique ; repli sur `TYPE_ROTATION_VECTOR`) ; l'inclinaison par rapport à la position neutre calibrée est convertie en vitesse via zone morte et gain
- **Injection d'entrées** : `AccessibilityService.dispatchGesture()` pour les touchers, appuis prolongés et glissements continus (`StrokeDescription.continueStroke`) — pas de root requis
- **Capture des touches de volume** : filtrage des événements clavier d'accessibilité (`FLAG_REQUEST_FILTER_KEY_EVENTS`)
- **Détection des coups secs** : un écouteur gyroscopique permanent surveille la vitesse angulaire ; pic positif sur Z = coup à gauche (Retour), pic négatif sur X = coup vers le bas (Accueil). Les seuils par défaut proviennent de données de gestes réels enregistrés et se situent bien au-dessus de l'usage normal ; après déclenchement, le pointeur est gelé 0,7 s et une période réfractaire de 0,9 s évite les doubles déclenchements

## Prérequis

- Android 8.0 (API 26) ou plus récent
- Un capteur de vecteur de rotation (présent sur presque tous les téléphones ; les coups secs nécessitent en plus un gyroscope)
- **Une** des options suivantes pour la configuration initiale :
  - Une souris USB-C / OTG (le plus simple — plug-and-play, prise en charge nativement par Android)
  - Un ordinateur avec ADB (le débogage USB doit avoir été activé avant la casse de l'écran)

## Installation

### Option A : souris externe (sans ordinateur)

1. Installez l'APK avec la souris (compilez-le ou téléchargez-le depuis les Releases)
2. Ouvrez GyroMouse, touchez « Ouvrir les paramètres d'accessibilité » et activez le service **Pointeur GyroMouse**
3. Une fois le pointeur affiché, débranchez la souris — inclinaison + touches de volume prennent le relais

### Option B : ADB (aucun matériel supplémentaire)

```bash
# Installer
adb install app-debug.apk

# Activer le service sans toucher l'écran
adb shell settings put secure enabled_accessibility_services com.gyromouse.app/com.gyromouse.app.GyroMouseService
adb shell settings put secure accessibility_enabled 1
```

### Fortement recommandé : renforcement ADB (maintien en vie et auto-résurrection)

Ces commandes à exécuter une seule fois permettent au chien de garde de réactiver le service après un arrêt forcé et exemptent l'application des optimisations de batterie. Elles survivent aux mises à jour :

```bash
# Autoriser l'application à réécrire le réglage d'accessibilité
adb shell pm grant com.gyromouse.app android.permission.WRITE_SECURE_SETTINGS

# Afficher la notification permanente
adb shell pm grant com.gyromouse.app android.permission.POST_NOTIFICATIONS

# Liste blanche d'optimisation de batterie + exemptions d'arrière-plan
adb shell dumpsys deviceidle whitelist +com.gyromouse.app
adb shell cmd appops set com.gyromouse.app RUN_ANY_IN_BACKGROUND allow
adb shell cmd appops set com.gyromouse.app RUN_IN_BACKGROUND allow
```

### Systèmes Android fortement personnalisés

Certains constructeurs livrent des gestionnaires de démarrage d'applications agressifs qui tuent les services d'arrière-plan malgré les réglages ci-dessus. Si votre système propose un écran « gestion du lancement des applications » / « démarrage automatique », passez GyroMouse en **gestion manuelle** et autorisez le démarrage automatique, le démarrage secondaire et l'activité en arrière-plan.

## Astuces

- Après avoir changé de prise en main, appui court sur volume − pour recentrer sur la nouvelle position
- Gestes rapides déclenchés par erreur (ou pas du tout) ? Ajustez la « force de déclenchement » dans l'application, ou désactivez-les
- Saisie de texte : cliquez sur le clavier à l'écran avec le pointeur ; la dictée vocale convient bien aux textes longs
- Au bureau, [scrcpy](https://github.com/Genymobile/scrcpy) permet de contrôler le téléphone depuis un ordinateur ; GyroMouse prend le relais ailleurs

## Compilation depuis les sources

Un projet Android Gradle standard — ouvrez-le dans Android Studio, ou :

```bash
./gradlew assembleDebug
# APK : app/build/outputs/apk/debug/app-debug.apk
```

Aucune dépendance tierce ; `compileSdk 36 / minSdk 26 / targetSdk 34`.

## Réglage des coups secs (avancé)

Les seuils varient d'une personne à l'autre. Le service peut enregistrer les données brutes des capteurs pour analyse hors ligne :

```bash
# Démarrer l'enregistrement (gyroscope + accélération linéaire, ~400 Hz, CSV)
adb shell am broadcast -a com.gyromouse.RECORD_START --es label mygesture
# ... effectuez votre geste plusieurs fois ...
adb shell am broadcast -a com.gyromouse.RECORD_STOP

# Récupérer les données (format : timestamp_ns,type(G/A),x,y,z)
adb pull /storage/emulated/0/Android/data/com.gyromouse.app/files/
```

Analysez l'axe dominant et l'amplitude de chaque geste, puis ajustez `FLICK_BACK_Z` / `FLICK_HOME_X` dans `GyroMouseService.java`. Le glissement et la détection des gestes sont suspendus pendant l'enregistrement.

## Limitations connues

- L'autorisation initiale d'accessibilité ne peut pas être totalement contournée — c'est la conception de sécurité d'Android ; un téléphone sans débogage USB ni souris OTG ne peut pas être configuré
- Les événements de touches de volume injectés par ADB (`input keyevent`) contournent le filtre clavier — testez avec les boutons physiques
- Le wake lock permanent privilégie « ne jamais être tué » sur l'autonomie ; l'appareil cible reste généralement branché
- Le pointeur fonctionne sur le pavé PIN de l'écran de verrouillage (Direct Boot), mais certains écrans de verrouillage constructeur peuvent restreindre les gestes injectés

## Licence

[MIT License](../LICENSE)
