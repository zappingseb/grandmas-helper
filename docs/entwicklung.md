---
title: Für Entwickler
section: Mehr
lead: Die App selbst bauen und ohne WhatsApp testen.
---

## Aufbau

| Modul | Inhalt |
| --- | --- |
| `app` | Grandma's Helper: Startbildschirm, Widgets, Einstellungen, Sprachanruf |
| `wa-simulator` | WhatsApp-Simulator zum Testen der Nachrichtenliste |
| `docs` | Diese Seiten |

Die App ist in Kotlin geschrieben, ohne iOS-Teil. Voraussetzung ist ein JDK 21 und das Android SDK.

## Bauen

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Die APK-Dateien liegen danach unter `app/build/outputs/apk/debug/` und `wa-simulator/build/outputs/apk/debug/`. GitHub Actions baut bei jedem Push dieselben Dateien und stellt sie als Artefakt `apks` bereit.

## Ohne WhatsApp testen

Der Simulator verhält sich für Grandma's Helper wie WhatsApp: Er erzeugt Benachrichtigungen und öffnet Gespräche. Eine Testnachricht sendest du in der Simulator-App über „Neue Testnachricht“ oder per `adb`:

```bash
adb shell am broadcast -n com.zappingseb.wasimulator/.SimReceiver \
  -a com.zappingseb.wasimulator.RECEIVE \
  --es from "Julia" --es phone "+491515550102" --es text "Bis morgen!"
```

## Diese Seiten ändern

Die Seiten liegen als Markdown im Ordner `docs`. GitHub Actions baut sie mit Jekyll und veröffentlicht sie bei jedem Push auf `main`.
