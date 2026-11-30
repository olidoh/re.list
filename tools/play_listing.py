"""Laedt den Store-Eintrag (Texte, Symbol, Feature-Grafik, Screenshots) ueber die Google Play Developer API hoch.

Quelle: play/store-text.md (de-DE, Hauptsprache) und play/store-text-en.md (en-US), Bilder aus play/.
Anmeldung: Dienstkonto-JSON in der Umgebungsvariable PLAY_SERVICE_ACCOUNT_JSON (GitHub-Secret).
Mit --dry-run werden nur die Texte geprueft und angezeigt.
"""
import argparse
import glob
import json
import os
import re
import sys

SCOPE = "https://www.googleapis.com/auth/androidpublisher"
SPRACHEN = {"de-DE": "play/store-text.md", "en-US": "play/store-text-en.md"}
HAUPTSPRACHE = "de-DE"


def lies_text(pfad):
    """Liest App-Name, Kurz- und vollstaendige Beschreibung (in dieser Reihenfolge, je hinter einer **Fett**-Zeile)."""
    zeilen = open(pfad, encoding="utf-8").read().splitlines()
    teile, aktuell = [], None
    for z in zeilen:
        m = re.match(r"^\*\*[^*]+\*\*\s*(.*)$", z)
        if m:
            aktuell = [m.group(1)] if m.group(1) else []
            teile.append(aktuell)
        elif aktuell is not None:
            aktuell.append(z)
    if len(teile) != 3:
        sys.exit(f"FEHLER: {pfad} braucht genau 3 Abschnitte (Name, Kurz, Voll), gefunden {len(teile)}")
    titel, kurz, voll = ("\n".join(t).strip() for t in teile)
    kurz = " ".join(kurz.split())
    # Zeilenumbrueche innerhalb eines Absatzes (nur fuer die Lesbarkeit im Repo) zusammenziehen
    absaetze = [" ".join(a.split("\n")) if not a.lstrip().startswith("•") else a for a in voll.split("\n\n")]
    voll = "\n\n".join(absaetze)
    for name, wert, maximum in (("App-Name", titel, 30), ("Kurzbeschreibung", kurz, 80), ("Beschreibung", voll, 4000)):
        if not wert or len(wert) > maximum:
            sys.exit(f"FEHLER: {pfad}: {name} hat {len(wert)} Zeichen (max. {maximum})")
    return {"title": titel, "shortDescription": kurz, "fullDescription": voll}


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--package", required=True)
    p.add_argument("--dry-run", action="store_true")
    a = p.parse_args()

    texte = {sprache: lies_text(pfad) for sprache, pfad in SPRACHEN.items()}
    bilder = {
        "icon": ["play/icon-512.png"],
        "featureGraphic": ["play/feature-graphic.png"],
        "phoneScreenshots": sorted(glob.glob("play/screenshots/*.png")),
    }
    for sprache, t in texte.items():
        print(f"--- {sprache}: {t['title']} | {t['shortDescription']} | Beschreibung {len(t['fullDescription'])} Zeichen")
    for art, dateien in bilder.items():
        print(f"{art}: {', '.join(dateien) or 'keine'}")
    if not bilder["phoneScreenshots"] or len(bilder["phoneScreenshots"]) > 8:
        sys.exit("FEHLER: 1 bis 8 Screenshots in play/screenshots/ noetig")
    if a.dry_run:
        return

    from google.oauth2 import service_account
    from googleapiclient.discovery import build
    from googleapiclient.http import MediaFileUpload

    info = json.loads(os.environ["PLAY_SERVICE_ACCOUNT_JSON"])
    creds = service_account.Credentials.from_service_account_info(info, scopes=[SCOPE])
    edits = build("androidpublisher", "v3", credentials=creds, cache_discovery=False).edits()

    edit_id = edits.insert(packageName=a.package, body={}).execute()["id"]
    try:
        edits.details().patch(packageName=a.package, editId=edit_id,
                              body={"defaultLanguage": HAUPTSPRACHE}).execute()
        print(f"Hauptsprache: {HAUPTSPRACHE}")
        for sprache, t in texte.items():
            edits.listings().update(packageName=a.package, editId=edit_id, language=sprache,
                                    body=dict(t, language=sprache)).execute()
            print(f"Texte {sprache} gesetzt")
            for art, dateien in bilder.items():
                edits.images().deleteall(packageName=a.package, editId=edit_id, language=sprache,
                                         imageType=art).execute()
                for datei in dateien:
                    edits.images().upload(packageName=a.package, editId=edit_id, language=sprache, imageType=art,
                                          media_body=MediaFileUpload(datei, mimetype="image/png")).execute()
                print(f"  {art} {sprache}: {len(dateien)} Bild(er)")
        edits.commit(packageName=a.package, editId=edit_id).execute()
        print("Store-Eintrag uebernommen.")
    except BaseException:
        try:
            edits.delete(packageName=a.package, editId=edit_id).execute()
        except Exception:
            pass
        raise


if __name__ == "__main__":
    main()
