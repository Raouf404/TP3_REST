#!/usr/bin/env bash
# Bonus C : la description OpenAPI engendrée dit-elle la vérité ?
# Pour trois points d'accès (consulter une offre, sa photo, réserver), chaque appel réel est relevé,
# puis comparé à /v3/api-docs : le code obtenu est-il déclaré, le Content-Type est-il celui annoncé,
# et les champs du JSON sont-ils exactement ceux du schéma publié ?
# Prérequis : hotel.jar construit, rien sur le port 8101. Usage, depuis hotel/ : bash verifierC.sh

JAR=target/hotel.jar
H=http://localhost:8101
A="Authorization: Bearer secret-agence-1"
J="Content-Type: application/json"
JOURNAUX=$(mktemp -d)
mkdir -p releves/C
java -jar "$JAR" --spring.profiles.active=memoire > "$JOURNAUX/hotel.log" 2>&1 & PID=$!
trap 'kill $PID 2>/dev/null' EXIT
for _ in $(seq 180); do curl -s -o /dev/null "$H/v3/api-docs" && break; sleep 0.5; done

curl -s "$H/v3/api-docs" | python3 -m json.tool > releves/C/openapi.json
echo "Swagger UI : $(curl -s -L -o /dev/null -w '%{http_code}' "$H/swagger-ui.html")  ($H/swagger-ui.html)"

# appel <fichier> <méthode> <chemin décrit> <url> [options curl] : relève l'échange (corps binaire omis).
appel() { local f=releves/C/$1 m=$2 p=$3 u=$4; shift 4
          { echo "# $m $p"; echo "\$ curl -i -X $m ${*:+$(printf '%q ' "$@")}$u"; echo
            curl -s -i -X "$m" "$@" "$u" | LC_ALL=C sed '/^\xff\xd8/,$d'; echo; } > "$f"; }

appel 01-offre.txt               GET  /api/v1/offres/{id}       $H/api/v1/offres/1
appel 02-offre-inconnue.txt      GET  /api/v1/offres/{id}       $H/api/v1/offres/99
appel 03-photo.txt               GET  /api/v1/offres/{id}/photo $H/api/v1/offres/1/photo -o /dev/null -D -
ETAG=$(grep -i '^ETag:' releves/C/03-photo.txt | cut -d' ' -f2 | tr -d '\r')
appel 04-photo-304.txt           GET  /api/v1/offres/{id}/photo $H/api/v1/offres/1/photo -H "If-None-Match: $ETAG"
appel 05-photo-en-json.txt       GET  /api/v1/offres/{id}/photo $H/api/v1/offres/1/photo -H 'Accept: application/json'
D='{"offreId":"1","client":"Ada Lovelace","arrivee":"2026-12-05","depart":"2026-12-08"}'
appel 06-reserver.txt            POST /api/v1/reservations      $H/api/v1/reservations -H "$A" -H "$J" -H 'Idempotency-Key: c-1' -d "$D"
appel 07-rejeu.txt               POST /api/v1/reservations      $H/api/v1/reservations -H "$A" -H "$J" -H 'Idempotency-Key: c-1' -d "$D"
appel 08-deja-prise.txt          POST /api/v1/reservations      $H/api/v1/reservations -H "$A" -H "$J" -d "$D"
appel 09-sans-secret.txt         POST /api/v1/reservations      $H/api/v1/reservations -H "$J" -d "$D"
appel 10-invalide.txt            POST /api/v1/reservations      $H/api/v1/reservations -H "$A" -H "$J" -d '{"offreId":"1"}'

python3 -I - releves/C <<'PY'
import json, sys, pathlib, re
rep = pathlib.Path(sys.argv[1])
api = json.loads((rep / "openapi.json").read_text())
schemas = api["components"]["schemas"]
ok = ko = 0
for f in sorted(rep.glob("[0-9]*.txt")):
    texte = f.read_bytes().decode(errors="replace")   # garder les \r\n de HTTP
    methode, chemin = texte.splitlines()[0][2:].split(" ", 1)
    code = re.search(r"^HTTP/1.1 (\d+)", texte, re.M).group(1)
    type_ = re.search(r"^Content-Type: ([^;\r\n]+)", texte, re.M | re.I)
    type_ = type_.group(1).strip() if type_ else None
    decrites = api["paths"][chemin][methode.lower()]["responses"]
    erreurs = []
    if code not in decrites:
        erreurs.append(f"code {code} non décrit (décrits : {', '.join(decrites)})")
    else:
        contenu = decrites[code].get("content") or {}
        if type_ not in (contenu or {None: 0}):
            erreurs.append(f"Content-Type {type_} au lieu de {list(contenu) or 'aucun corps'}")
        elif type_ == "application/json":
            ref = contenu[type_]["schema"]["$ref"].split("/")[-1]
            corps = json.loads(texte.split("\r\n\r\n", 1)[1].strip())   # le corps suit la ligne vide des en-têtes
            attendus, obtenus = set(schemas[ref]["properties"]), set(corps)
            if attendus != obtenus:
                erreurs.append(f"champs {sorted(obtenus ^ attendus)} en écart avec le schéma {ref}")
    if erreurs:
        ko += 1; print(f"ÉCART  {f.name:26} {methode} {chemin} -> {code} : " + " ; ".join(erreurs))
    else:
        ok += 1; print(f"OK     {f.name:26} {methode} {chemin} -> {code} {type_ or '(sans corps)'}")
print(f"\nRésultat : {ok} conformes, {ko} écarts. Relevés et description dans {rep}/")
PY
