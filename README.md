# Grandma's Helper

[![Build](https://github.com/zappingseb/grandmas-helper/actions/workflows/build.yml/badge.svg)](https://github.com/zappingseb/grandmas-helper/actions/workflows/build.yml)
[![Docs](https://github.com/zappingseb/grandmas-helper/actions/workflows/docs.yml/badge.svg)](https://github.com/zappingseb/grandmas-helper/actions/workflows/docs.yml)

Grandma's Helper macht aus einem Android-Tablet ein Gerät mit wenigen großen Tasten: die Familie anrufen, WhatsApp-Nachrichten lesen und Hilfe holen. Entwickelt für ein Redmi Pad Pro im Hochformat, in Kotlin, nur für Android.

**Ausführliche Anleitung:** <https://zappingseb.github.io/grandmas-helper/>

<p>
  <img src="docs/assets/img/home.png" alt="Startbildschirm mit Sprachtaste, Hilfetaste, Familienkarten, letzten Nachrichten und drei großen App-Tasten" width="270">
  &nbsp;
  <img src="docs/assets/img/voice.png" alt="Sprachanruf: Wen möchtest du anrufen?" width="270">
  &nbsp;
  <img src="docs/assets/img/chat.png" alt="Gespräch in großer Schrift im WhatsApp-Simulator" width="270">
</p>

Die Namen und Nummern in den Bildern sind erfunden.

## Funktionen

| Bereich | Was er tut |
| --- | --- |
| Namen sagen und anrufen | Hört auf einen Namen und ruft die Person an. Erkannt werden nur die Namen der Familienkarten. |
| Meine Familie | Karten für bis zu acht Kontakte aus dem Adressbuch, jeweils mit „Anrufen“ (normaler Telefonanruf) und „WhatsApp“ (öffnet das Gespräch mit dieser Person). |
| Letzte Nachrichten | Die neuesten WhatsApp-Nachrichten, gelesen aus den Benachrichtigungen. Ein Tipp öffnet das Gespräch. |
| Hilfe holen | Ruft die Hilfsperson an, öffnet auf Wunsch eine Fernwartungs-App oder einen Google-Meet-Link. |
| Eigener Startbildschirm | Zeigt alles an festen Plätzen, dazu drei große Tasten für Telefon, WhatsApp und Fotos. Nichts lässt sich verschieben oder löschen. |
| Große Navigationstasten | Eine Bedienungshilfe legt zwei große Tasten, „Zurück“ und „Startseite“, über die kleinen Systemtasten. Sie liest keine Bildschirminhalte. |

Die vier Bereiche gibt es auch als Widgets für den vorhandenen Startbildschirm. Die Oberfläche ist auf Deutsch und Englisch verfügbar.

## Schnellstart

1. `app-debug.apk` aus dem neuesten grünen [Actions-Lauf](https://github.com/zappingseb/grandmas-helper/actions/workflows/build.yml) laden (Artefakt `apks`) und auf dem Tablet installieren.
2. In der App-Info von Android „Eingeschränkte Einstellungen zulassen“ wählen, weil die App nicht aus einem Store stammt.
3. Grandma's Helper öffnen und die Einstellungen von oben nach unten durchgehen: Familie, Berechtigungen, Hilfe aus der Ferne, Startbildschirm, große Navigationstasten.

Die einzelnen Schritte, die Einrichtung von TeamViewer Host für die Hilfe aus der Ferne und eine Fehlerbehebung stehen in der [Anleitung](https://zappingseb.github.io/grandmas-helper/).

<p>
  <img src="docs/assets/img/settings-help.png" alt="Einstellungen: Hilfe aus der Ferne" width="560">
</p>

## Module

- `app`: Startbildschirm, Widgets und Einstellungen (`com.zappingseb.grandmashelper`).
- `wa-simulator`: WhatsApp-Simulator nur zum Testen (`com.zappingseb.wasimulator`). Er erzeugt Benachrichtigungen und öffnet Gespräche über `https://wa.me/<Nummer>`.
- `docs`: die Anleitung. GitHub Actions baut sie mit Jekyll und veröffentlicht sie auf GitHub Pages.

## Bauen

Voraussetzung sind ein JDK 21 und das Android SDK (Plattform 37.2).

```
./gradlew testDebugUnitTest lintDebug assembleDebug
```

Die APK-Dateien liegen danach unter `app/build/outputs/apk/debug/` und `wa-simulator/build/outputs/apk/debug/`. GitHub Actions führt bei jedem Push dieselben Schritte aus und stellt die APK-Dateien als Artefakt `apks` bereit.

## Ohne WhatsApp testen

Beide APK-Dateien auf einem Emulator installieren und eine eingehende Nachricht simulieren:

```
adb shell pm grant com.zappingseb.wasimulator android.permission.POST_NOTIFICATIONS
adb shell 'am broadcast -n com.zappingseb.wasimulator/.SimReceiver -a com.zappingseb.wasimulator.RECEIVE --es from "Julia" --es phone "+491515550102" --es text "Hallo"'
adb shell 'am broadcast -n com.zappingseb.wasimulator/.SimReceiver -a com.zappingseb.wasimulator.CLEAR'
```

Der Name in `from` muss dem Kurznamen einer Familienkarte entsprechen, damit Foto und Gespräch zugeordnet werden.

Die Namenserkennung lässt sich in Debug-Builds ohne Mikrofon testen:

```
adb shell am start -n com.zappingseb.grandmashelper/.voice.VoiceActivity --es debug_spoken "ruf Julia an" --ez debug_no_call true
```
