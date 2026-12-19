---
title: Anleitung – re.list
permalink: /
---

# re.list

Einkaufslisten mit Rubriken und Notizzettel im Post-it-Stil, mit Widgets für den Startbildschirm und Abgleich über
OneDrive, Nextcloud oder Synology. Ohne Werbung, ohne Tracking, ohne eigenen Server.

[Datenschutzerklärung](datenschutz/) · [Quellcode auf GitHub](https://github.com/olidoh/re.list)

## Listen anlegen

Auf der Startseite legen Sie neue Listen an und geben ihnen einen beliebigen Namen. Es gibt zwei Arten:

- **Einkaufsliste mit Rubriken**, zum Beispiel „Einkaufen bei A“ und „Einkaufen bei B“. Rubriken lassen sich
  umbenennen, verschieben und löschen.
- **Notizzettel** wie ein Post-it: einfach drauflos schreiben, alles wird sofort gespeichert. Sechs Farben stehen zur
  Auswahl.

## Abhaken

- Ein abgehakter Eintrag wird durchgestrichen und wandert ans Ende seiner Rubrik.
- Nochmal antippen holt ihn an seinen alten Platz zurück.
- Tippen Sie einen erledigten Eintrag neu ein, wird er wieder geöffnet statt doppelt angelegt.
- **Erledigte entfernen** räumt eine Rubrik oder die ganze Liste auf.

## Widgets

Jede Liste kann ein eigenes Widget auf dem Startbildschirm bekommen: in der Liste über das Menü
**Widget auf Startbildschirm** oder wie gewohnt über das Widget-Menü des Startbildschirms.

- Einkaufslisten zeigen die offenen Einträge je Rubrik; Sie können direkt im Widget abhaken.
- Notizzettel zeigen ihren Text in ihrer Farbe.
- Tippen auf den Titel öffnet genau diese Liste. Über **Widget anpassen** wählen Sie eine andere Liste.

## Synchronisieren (freiwillig)

Ohne Anmeldung funktioniert alles offline auf dem Gerät. Unter **Einstellungen › Synchronisieren** wählen Sie einen
Speicher (immer nur einer zur Zeit):

- **OneDrive** mit privatem oder geschäftlichem Microsoft-Konto. Die Listen liegen im Ordner `Apps › re.list`.
- **Nextcloud**: Serveradresse, Benutzername und App-Passwort.
- **Synology NAS**: Paket „WebDAV Server“ mit HTTPS (Port 5006), Adresse samt freigegebenem Ordner, zum Beispiel
  `nas.example.de:5006/home`. Das Zertifikat muss gültig sein (zum Beispiel Let's Encrypt).

Abgeglichen wird beim Öffnen der App, wenige Sekunden nach jeder Änderung und auf Knopfdruck, die Widgets zusätzlich
etwa alle 30 Minuten.

## Listen teilen (nur mit OneDrive)

1. In der Liste das Menü **Teilen** wählen. Die App erstellt einen OneDrive-Link und öffnet das Teilen-Menü, zum
   Beispiel für einen Messenger.
2. Die andere Person teilt die Nachricht an re.list oder fügt den Link auf der Startseite über
   **Geteilte Liste hinzufügen** ein.

Geteilte Listen haben ein Personen-Symbol. Ändern mehrere Personen gleichzeitig, gewinnt je Eintrag die neueste Fassung;
gelöschte Einträge kommen nicht zurück. **Nicht mehr folgen** entfernt eine geteilte Liste nur vom eigenen Gerät.
