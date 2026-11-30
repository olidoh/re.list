# Hinweise für Claude

## Bauen und testen
- In der Cloud-Umgebung gibt es kein Android SDK. Build und Unit-Tests laufen in GitHub Actions (`build.yml`) bei jedem Pull Request; dort prüfen.

## Veröffentlichen der internen App (Intune / Managed Google Play)
- Ablauf und feste Werte: `docs/Veroeffentlichung.md`. Nur diesen Weg nutzen: Pull Request mergen → Build auf `main` erzeugt Release `build-N` → Workflow `release-intern.yml` per API starten (`upload=true`, `track=production`). Tags nicht selbst anlegen, das macht der Workflow.
- Niemals ändern: `applicationId`, `signingConfigs`, `EXPECTED_CERT_SHA256` und `PACKAGE_NAME` im Workflow, Entra-Redirect-URI `de.olidoh.relist://auth`.
- Niemals lesen, ausgeben oder committen: `keystore.properties`, `*.jks`, `_schluessel/`, Dienstkonto-JSON.
- Schlägt die Signaturprüfung fehl: abbrechen und dem Nutzer melden, nichts „reparieren“.
- Nach dem Start den Workflow-Lauf verfolgen und Ergebnis (Version, Track oder Fehlermeldung) berichten.
