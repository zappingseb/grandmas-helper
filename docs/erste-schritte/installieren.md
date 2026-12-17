---
title: Installieren
section: Erste Schritte
lead: Die App kommt als APK-Datei auf das Tablet. Das dauert wenige Minuten.
---

## Bevor du beginnst

Du brauchst das Tablet, eine Internetverbindung und ein GitHub-Konto, um die fertige APK-Datei herunterzuladen. Alternativ baust du die App selbst, siehe [Für Entwickler]({{ '/entwicklung/' | relative_url }}).

## APK herunterladen und installieren

1. Öffne auf GitHub die Seite [Actions]({{ site.repository_url }}/actions/workflows/build.yml) des Projekts und wähle den neuesten Lauf mit grünem Haken.
2. Lade unten unter „Artifacts“ das Paket `apks` herunter und entpacke es. Es enthält `app-debug.apk`.
3. Übertrage die Datei auf das Tablet, zum Beispiel per USB-Kabel oder über einen Cloud-Speicher.
4. Tippe auf dem Tablet auf die Datei. Android fragt, ob die App aus dieser Quelle installiert werden darf. Erlaube das und tippe auf „Installieren“.
{: .steps}

Das Paket enthält auch `wa-simulator-debug.apk`. Das ist ein WhatsApp-Simulator nur zum Testen. Auf dem Tablet deiner Angehörigen brauchst du ihn nicht.
{: .note}

## Eingeschränkte Einstellungen zulassen

Android sperrt für Apps, die nicht aus einem App-Store stammen, zwei Berechtigungen, die Grandma's Helper braucht: den Zugriff auf Benachrichtigungen und die Bedienungshilfe für die großen Tasten. Wenn Android beim Einschalten „App wurde Zugriff verweigert“ meldet, gib die Sperre einmalig frei:

1. Öffne die Einstellungen des Tablets und dort „Apps“.
2. Wähle „Grandma's Helper“.
3. Tippe oben rechts auf die drei Punkte und dann auf „Eingeschränkte Einstellungen zulassen“.
{: .steps}

Je nach Hersteller heißt der Menüpunkt etwas anders. Auf Xiaomi- und Redmi-Geräten kann er an einer anderen Stelle der App-Info stehen.
{: .tip}

## Nächster Schritt

Weiter mit [Einrichten]({{ '/erste-schritte/einrichten/' | relative_url }}).
