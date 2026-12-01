---
title: Datenschutzerklärung – re.list
permalink: /datenschutz/
---

# Datenschutzerklärung für re.list

## Verantwortlich

Marc-Oliver Dohrenbusch<br>
Zum Steinhof 9<br>
47259 Duisburg<br>
E-Mail: kontakt@oliver-dohrenbusch.de

## Kurz gesagt

- Ihre Listen, Notizzettel und Ihre Anmeldung bleiben zwischen Ihrem Gerät und Microsoft. Ich als Entwickler sehe davon nichts.
- Ohne Anmeldung funktioniert die App vollständig offline; dann verlassen keine Daten das Gerät.
- Keine Werbung, kein Tracking, kein eigener Server.

## Anmeldung und Synchronisierung über OneDrive (freiwillig)

Wenn Sie Ihre Listen auf mehreren Geräten nutzen oder mit anderen teilen möchten, melden Sie sich in den Einstellungen
bei Microsoft an (privates oder geschäftliches Konto). Die Anmeldung findet auf der Seite von Microsoft statt
(login.microsoftonline.com); Ihr Passwort bekommt die App nie zu sehen. Die App erhält von Microsoft ein Zugriffstoken
mit diesen Rechten:

- **Files.ReadWrite.All** – Dateien lesen und schreiben. Die App nutzt das nur für den Ordner **Apps › re.list** in Ihrem
  OneDrive (eine Datei je Liste) und für einzelne Listen, die eine andere Person ausdrücklich mit Ihnen geteilt hat.
  Andere Dateien liest oder ändert die App nicht. Das weitergehende Recht ist nötig, weil geteilte Listen im OneDrive
  der anderen Person liegen,
- **User.Read** – Ihr Name und Ihre Kontokennung (E-Mail-Adresse), um die Anmeldung in den Einstellungen anzuzeigen,
- **offline_access** – angemeldet bleiben, ohne dass Sie sich jedes Mal neu anmelden.

Mit diesem Token gleicht die App Ihre Listen über Microsoft Graph (graph.microsoft.com) ab: beim Öffnen der App, wenige
Sekunden nach jeder Änderung, auf Knopfdruck und für die Widgets etwa alle 30 Minuten im Hintergrund. Die Übertragung
ist verschlüsselt (HTTPS). Dabei verarbeitet Microsoft Ihre Daten nach der Datenschutzerklärung von Microsoft bzw. bei
einem Arbeitskonto nach den Regeln Ihrer Organisation. Rechtsgrundlage ist Art. 6 Abs. 1 lit. b DSGVO – Sie nutzen damit
die von Ihnen gewünschte Funktion.

## Synchronisierung über Google Drive, Nextcloud oder Synology (freiwillig)

Statt OneDrive können Sie in den Einstellungen einen anderen Speicher wählen. Es ist immer nur ein Ziel verbunden.

- **Google Drive:** Die Anmeldung läuft über die Google-Play-Dienste auf Ihrem Gerät; Ihr Passwort bekommt die App nie
  zu sehen. Die App erhält nur den Bereich „drive.file“: Sie sieht ausschließlich die Dateien, die sie selbst angelegt
  hat (Ordner **re.list** in „Meine Ablage“), und gleicht diese über die Google Drive API (www.googleapis.com) ab.
  Google verarbeitet die Daten nach der Datenschutzerklärung von Google.
- **Nextcloud oder Synology NAS:** Die App verbindet sich per WebDAV (HTTPS) mit dem Server, dessen Adresse Sie
  eingeben, und speichert die Listen dort im Ordner **Apps › re.list**. Benutzername und Passwort (bei Nextcloud am
  besten ein App-Passwort) bleiben verschlüsselt auf Ihrem Gerät und gehen nur an diesen Server. Für den Server ist
  dessen Betreiber verantwortlich, bei einer eigenen Synology also Sie selbst.

Auch hier sehe ich als Entwickler nichts von Ihren Daten. Teilen mit anderen Personen gibt es nur mit OneDrive.

## Listen teilen

Wenn Sie eine Liste teilen, erstellt die App in Ihrem OneDrive einen Bearbeitungslink für genau diese Datei und übergibt
ihn an das Teilen-Menü von Android. An wen der Link geht (zum Beispiel per Messenger), bestimmen Sie selbst. Wer den Link
hat, kann diese eine Liste lesen und ändern. Die Freigabe können Sie jederzeit in OneDrive beenden. Fügen Sie eine mit
Ihnen geteilte Liste hinzu, liest und schreibt die App nur diese Datei; „Nicht mehr folgen“ entfernt sie nur von Ihrem
Gerät.

## Daten auf Ihrem Gerät

Im privaten Speicherbereich der App, auf den andere Apps nicht zugreifen können, liegen:

- Ihre Listen und Notizzettel (eine Datei je Liste),
- die Anmeldedaten (Token) von Microsoft bzw. Benutzername und verschlüsseltes Passwort für Nextcloud/Synology und der
  Stand der Synchronisierung (die Google-Anmeldung verwalten die Google-Play-Dienste),
- die Einstellungen Ihrer Widgets (welches Widget welche Liste zeigt).

Diese Daten werden nicht in die Android-Sicherung übernommen. Beim Abmelden werden die Anmeldedaten gelöscht, beim
Deinstallieren alles auf dem Gerät.

Bei eingeschalteter Synchronisierung liegen Ihre Listen zusätzlich im Ordner **Apps › re.list** auf Ihrem eigenen OneDrive
(bei Google Drive: **re.list** in „Meine Ablage“, bei Nextcloud/Synology: **Apps › re.list** auf Ihrem Server).
Eine in der App gelöschte Liste bleibt dort als geleerte Löschmarkierung stehen, damit auch Ihre anderen Geräte die
Löschung übernehmen. Vollständig entfernen Sie die Daten, indem Sie den Ordner Apps › re.list in Ihrem OneDrive löschen.

## Widgets

Widgets zeigen die offenen Einträge bzw. den Text einer Liste auf Ihrem Startbildschirm. Bedenken Sie, dass diese
Inhalte für jeden sichtbar sind, der Ihren Startbildschirm sieht.

## Berechtigungen

| Berechtigung | Wofür |
|---|---|
| Internet, Netzwerkstatus | Anmeldung und Abgleich mit dem gewählten Speicher (OneDrive, Google Drive, Nextcloud, Synology); erkennen, ob eine Verbindung besteht. |
| Hintergrundarbeit (WorkManager), Start nach Neustart | Listen und Widgets im Hintergrund aktuell halten. |

Die App fragt nicht nach Standort, Kontakten, Kamera, Mikrofon oder Ihren Dateien auf dem Gerät.

## Bezug und Verteilung der App

Wird re.list über Google Play installiert, verarbeitet Google dabei Daten (zum Beispiel Ihr Google-Konto und
Geräteangaben) in eigener Verantwortung, siehe die Datenschutzerklärung von Google. Google stellt mir als Entwickler
lediglich zusammengefasste Statistiken und – sofern Sie das in Android erlaubt haben – anonyme Absturzberichte in der
Google Play Console bereit. Daraus kann ich keine einzelnen Personen erkennen.

Wird die App von einer Organisation (zum Beispiel Ihrem Arbeitgeber) über eine Geräteverwaltung wie Microsoft Intune
verteilt, verarbeitet diese Organisation die dafür nötigen Verwaltungsdaten in eigener Verantwortung. Ich erhalte darüber
keine personenbezogenen Daten.

## Keine Werbung, kein Tracking

Die App enthält keine Werbung und keine Analyse-, Tracking- oder Absturzmelde-Dienste von Drittanbietern. Ich betreibe
keinen eigenen Server, an den die App Nutzungsdaten sendet.

## Diese Webseite

Diese Seite wird über GitHub Pages bereitgestellt (GitHub, Inc., 88 Colin P. Kelly Jr. Street, San Francisco, CA 94107,
USA). Beim Aufruf verarbeitet GitHub technisch notwendige Daten wie Ihre IP-Adresse, um die Seite auszuliefern und vor
Missbrauch zu schützen, siehe die Datenschutzerklärung von GitHub. Ich setze auf dieser Seite keine Cookies und keine
Analysewerkzeuge ein.

## Ihre Rechte

Sie haben nach der DSGVO das Recht auf Auskunft (Art. 15), Berichtigung (Art. 16), Löschung (Art. 17), Einschränkung der
Verarbeitung (Art. 18), Datenübertragbarkeit (Art. 20) und Widerspruch (Art. 21). Da ich selbst keine personenbezogenen
Daten aus der App erhalte, betreffen solche Anfragen in der Regel die Daten auf Ihrem Gerät und in Ihrem OneDrive, die Sie
jederzeit selbst löschen können (in Android unter Einstellungen › Apps › re.list › Speicher › Daten löschen oder durch
Deinstallieren; in OneDrive durch Löschen des Ordners Apps › re.list).

Sie können sich außerdem bei einer Datenschutz-Aufsichtsbehörde beschweren, zum Beispiel bei der für mich zuständigen
Landesbeauftragten für Datenschutz und Informationsfreiheit Nordrhein-Westfalen.

## Änderungen

Ändert sich die App so, dass andere Daten verarbeitet werden, passe ich diese Erklärung an. Es gilt die jeweils hier
veröffentlichte Fassung.

Stand: November 2026
