# re.list über Managed Google Play / Intune verteilen

Jeder Push auf `main` baut ein signiertes APK und legt es als GitHub-Release `build-N` ab (Workflow `build.yml`,
versionCode = N). Der Workflow `release-intern.yml` lädt ein solches APK zu Managed Google Play hoch;
Intune verteilt es von dort auf die Geräte. Ablauf wie bei PicTresor und modplayer.

## Feste Werte – niemals ändern

| Was | Wert |
|---|---|
| Paketname | `de.olidoh.relist` |
| Signaturschlüssel | `relist-release.jks` (Sicherung in `HiDrive\Sync\Schluessel\relist`), Alias `relist`, CN=relist, gültig 30.11.2026 bis 17.04.2054 (eigener Schlüssel) |
| Zertifikat SHA-256 | `14:0A:AF:EE:23:18:ED:96:F5:98:84:0A:2C:27:68:EE:7C:D3:FA:37:3D:07:D9:83:21:F5:1E:CD:D0:66:E6:87` |
| Play App Signing | **nicht einschalten** – sonst passen Play-Version und Direkt-APK nicht mehr zusammen |
| Microsoft-App-Registrierung | `re.list`, Client-ID `07d1c39d-a679-4ddb-8058-9c631e7137dd`, Redirect-URI `de.olidoh.relist://auth` (hängt nicht von der Signatur ab) |

## Einmalige Einrichtung

1. **GitHub-Secrets** im Repo re.list (*Settings › Secrets and variables › Actions*):
   - `KEYSTORE_BASE64` = Inhalt von `relist-release.jks.base64.txt`
   - `KEYSTORE_PASSWORD` und `KEY_PASSWORD` = Passwort aus `keystore.properties`
   - `KEY_ALIAS` = `relist`
   - `PLAY_SERVICE_ACCOUNT_JSON` = JSON-Datei des Play-Dienstkontos (dasselbe wie bei PicTresor/modplayer)
2. **Ersten Build abwarten** (Actions › *APK bauen* auf `main`), APK unter Releases prüfen.
3. **Erste Version von Hand in Intune anlegen:** Intune Admin Center › *Apps › Android › Hinzufügen* ›
   **Managed Google Play-App** › *Private Apps* (Schloss) › **+** › Titel `re.list`, APK aus dem neuesten
   GitHub-Release hochladen › *Erstellen*. Nach einigen Minuten bis zu einer Stunde: App auswählen › **Genehmigen**,
   in Intune **Synchronisieren** und unter *Zuweisungen* Gruppen zuweisen (Erforderlich oder Verfügbar).
4. **Dienstkonto berechtigen:** In der Play Console (Entwicklerkonto der privaten Intune-Apps) unter
   *Nutzer und Berechtigungen* dem Dienstkonto Release-Rechte für re.list geben.

## Neue Version verteilen

- **Claude / API:** `gh api -X POST repos/olidoh/re.list/actions/workflows/release-intern.yml/dispatches -f ref=main -f 'inputs[upload]=true' -f 'inputs[track]=production'`
- **Von Hand:** GitHub › Actions › *Release intern (Managed Google Play)* › **Run workflow**.

Der Workflow prüft Signatur und Paketname und bricht ab, wenn der versionCode nicht höher ist als bei Google Play.

## Store-Eintrag und Datensicherheit

Texte: `play/store-text.md` (Deutsch, Hauptsprache) und `play/store-text-en.md` (Englisch) · Symbol 512×512: `play/icon-512.png` · Feature-Grafik 1024×500: `play/feature-graphic.png`
· Screenshots (1080×2160, Statusleiste und Navigationsleiste abgeschnitten, damit das Seitenverhältnis 2:1 nicht überschritten wird):
`play/screenshots/relist_1-startseite.png` bis `relist_5-notizzettel-menue.png`.

- **Datenschutzerklärung:** `docs/datenschutz.md`. Veröffentlichen über GitHub Pages (*Settings › Pages › Deploy from a
  branch › `main` / `docs`*), dann ist sie unter <https://olidoh.github.io/re.list/datenschutz/> erreichbar.
  Aufbau wie bei modplayer.
- **Datensicherheit:** `play/datensicherheit_relist.csv` in der Play Console unter *App-Inhalte › Datensicherheit ›
  Importieren* hochladen. Kurzfassung: kein eigenes Konto, keine Werbung, kein Tracking; optionale Microsoft-Anmeldung
  (Nutzer-ID für Funktionen/Kontoverwaltung) und Listen/Notizen als „Andere von Nutzern erstellte Inhalte“, nur erhoben,
  nicht geteilt, freiwillig, verschlüsselt übertragen, löschbar.

**Hochladen zu Google Play:** Workflow *Store-Eintrag (Managed Google Play)* (`store-eintrag.yml`) überträgt Texte
(de-DE als Hauptsprache, en-US), Symbol, Feature-Grafik und Screenshots in einem Schritt:
`gh api -X POST repos/olidoh/re.list/actions/workflows/store-eintrag.yml/dispatches -f ref=main -f 'inputs[upload]=true'`
