# re.list

Android-App für mehrere frei benennbare Listen: Einkaufslisten mit Rubriken und Notizzettel im Post-it-Stil.

## Funktionen (Version 0.1)

- **Einkaufslisten mit Rubriken**, z. B. „Einkaufen bei A“ und „Einkaufen bei B“. Rubriken lassen sich umbenennen,
  verschieben und löschen.
- **Abhaken**: Ein abgehakter Eintrag wird durchgestrichen und wandert ans Ende seiner Rubrik (zuletzt abgehakt ganz
  unten). Nochmal antippen holt ihn an seinen alten Platz zurück. Wird ein erledigter Eintrag neu eingetippt, wird er
  wieder geöffnet statt doppelt angelegt. „Erledigte entfernen“ räumt eine Rubrik oder die ganze Liste auf.
- **Notizzettel** wie ein Post-it: einfach drauflos schreiben, wird sofort gespeichert, sechs Farben.
- Alles wird lokal gespeichert und funktioniert offline (eine JSON-Datei je Liste).
- **OneDrive-Synchronisierung** mit privatem oder geschäftlichem Microsoft-Konto. Die Listen liegen im App-Ordner
  `OneDrive › Apps › re.list` (eine Datei `<id>.json` je Liste), wie bei modplayer und PicTresor. Listen aus dem
  früheren Ordner `OneDrive › re.list` verschiebt die App beim ersten Abgleich dorthin. Abgeglichen wird beim Öffnen der App, wenige Sekunden nach
  jeder Änderung und auf Knopfdruck.
- **Weitere Sync-Ziele** statt OneDrive (Einstellungen › Synchronisieren, immer ein Ziel zur Zeit):
  - **Google Drive**: Ordner `Meine Ablage › re.list`. Anmeldung über die Google-Play-Dienste, nur Bereich `drive.file`
    (re.list sieht nur selbst angelegte Dateien). Einrichtung siehe unten.
  - **Nextcloud**: Serveradresse, Benutzername und App-Passwort; Ordner `Apps › re.list` (WebDAV).
  - **Synology NAS**: Paket „WebDAV Server“ mit HTTPS (Port 5006), Adresse samt freigegebenem Ordner,
    z. B. `nas.example.de:5006/home`; Ordner `Apps › re.list`. Das Zertifikat muss gültig sein (z. B. Let’s Encrypt).
  Das Passwort für Nextcloud/Synology liegt mit einem Schlüssel aus dem Android-Keystore verschlüsselt auf dem Gerät.
  Teilen mit anderen Personen gibt es nur mit OneDrive.
- **Listen teilen**: Menü „Teilen“ erstellt einen OneDrive-Bearbeitungslink und öffnet das Android-Teilen-Menü
  (z. B. Messenger). Die andere Person teilt die Nachricht an re.list oder fügt den Link auf der Startseite über
  „Geteilte Liste hinzufügen“ ein. Geteilte Listen haben ein Personen-Symbol; „Nicht mehr folgen“ entfernt sie nur
  vom eigenen Gerät.
- **Zusammenführen je Eintrag**: Ändern mehrere Personen gleichzeitig, gewinnt je Eintrag die neueste Fassung;
  gelöschte Einträge kommen nicht zurück. Beim Hochladen schützt `If-Match` vor dem Überschreiben fremder Änderungen.
- **Widgets**: jede Liste kann ein eigenes Widget bekommen – in der Liste über das Menü „Widget auf Startbildschirm“
  oder wie gewohnt über das Widget-Menü des Startbildschirms (dann die Liste auswählen). Einkaufslisten zeigen die
  offenen Einträge je Rubrik und lassen sich direkt im Widget abhaken; Notizzettel zeigen ihren Text in ihrer Farbe.
  Tippen auf den Titel öffnet genau diese Liste. Widgets aktualisieren sich nach jeder Änderung und werden alle
  30 Minuten im Hintergrund mit OneDrive abgeglichen. Die angezeigte Liste lässt sich über „Widget anpassen“ ändern.

## Einmalige Einrichtung: Microsoft-App-Registrierung

Wie bei PicTresor und modplayer braucht die App eine eigene (kostenlose) App-ID von Microsoft.

1. Im [Microsoft Entra Admin Center](https://entra.microsoft.com) **App-Registrierungen › Neue Registrierung** öffnen.
2. Name: `re.list`.
3. Unterstützte Kontotypen: **„Konten in einem beliebigen Organisationsverzeichnis und persönliche Microsoft-Konten“**.
4. Umleitungs-URI: Plattform **„Öffentlicher Client/nativ (mobil und Desktop)“**, Wert `de.olidoh.relist://auth`.
5. **Registrieren** und die **Anwendungs-ID (Client-ID)** kopieren.
6. Unter **API-Berechtigungen › Berechtigung hinzufügen › Microsoft Graph › Delegierte Berechtigungen**:
   `Files.ReadWrite.All`, `offline_access`, `User.Read`. (Keine Administrator-Zustimmung nötig.)
7. Erledigt: Die Registrierung `re.list` existiert im Mandanten oliver-dohrenbusch.de, Client-ID
   `07d1c39d-a679-4ddb-8058-9c631e7137dd`, fest eingebaut in `app/build.gradle.kts`
   (überschreibbar mit der GitHub-Variable `MS_CLIENT_ID`).

`Files.ReadWrite.All` ist nötig, weil geteilte Listen im OneDrive der anderen Person liegen. re.list liest und
schreibt nur den eigenen App-Ordner `Apps › re.list` und Dateien, die jemand ausdrücklich geteilt hat.

## Einmalige Einrichtung: Google Drive

Google erkennt die App über Paketname und Signaturzertifikat; eine Client-ID im Code ist nicht nötig.

1. In der [Google Cloud Console](https://console.cloud.google.com) ein Projekt anlegen (z. B. `re.list`).
2. **APIs und Dienste › Bibliothek › Google Drive API › Aktivieren**.
3. **OAuth-Zustimmungsbildschirm** (Google Auth Platform): App-Name `re.list`, Zielgruppe **Extern**, Bereich
   `.../auth/drive.file` hinzufügen. Danach **App veröffentlichen** (drive.file ist kein sensibler Bereich, eine
   Prüfung durch Google ist nicht nötig). Im Status „Testen“ funktionieren nur eingetragene Testnutzer.
4. **Clients › Client erstellen › Android**: Paketname `de.olidoh.relist`, SHA-1-Fingerabdruck des
   Release-Zertifikats `FD:39:74:00:A8:66:04:E2:89:A3:B9:D6:DD:94:8B:E3:DF:09:3D:12`
   (aus `relist-23.apk` gelesen; SHA-256 passt zu `docs/Veroeffentlichung.md`).

Builds aus Pull Requests sind mit einem Debug-Schlüssel signiert; dort klappt die Google-Anmeldung nicht.

## Geplant

1. ~~Grundgerüst und Listen~~
2. ~~OneDrive-Synchronisierung und Teilen~~
3. ~~Widgets~~
4. ~~Verteilung über Intune / Managed Google Play~~ – siehe [docs/Veroeffentlichung.md](docs/Veroeffentlichung.md)

## APK bekommen

Jeder Push auf `main` baut über GitHub Actions eine signierte APK und veröffentlicht sie unter **Releases**
(`build-N`). Dafür werden diese Repository-Secrets gebraucht:

- `KEYSTORE_BASE64`: der Keystore `relist-release.jks` als Base64
- `KEYSTORE_PASSWORD` und `KEY_PASSWORD`: das Passwort (bei PKCS12 beide gleich)
- `KEY_ALIAS`: `relist`

Pull Requests werden ohne Release-Schlüssel gebaut und getestet.

Verteilung über Managed Google Play / Intune: siehe [docs/Veroeffentlichung.md](docs/Veroeffentlichung.md).

## Technik

Kotlin, Jetpack Compose (Material 3), kotlinx.serialization, AppAuth (OAuth 2.0 mit PKCE), OkHttp, Microsoft Graph, Google Drive API (Play-Dienste Identity), WebDAV, Jetpack Glance (Widgets), WorkManager. Paketname `de.olidoh.relist`.
Lokal bauen: `./gradlew assembleDebug` (Android SDK nötig), Tests: `./gradlew testDebugUnitTest`.

Lizenz: Apache 2.0
