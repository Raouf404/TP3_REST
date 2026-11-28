#!/usr/bin/env bash
# Vérifie l'étape A5 et enregistre chaque échange dans releves/A5/.
# À lancer sur un hôtel qui vient de (re)démarrer, sur une base vide : depuis A8 l'hôtel persiste en H2,
# lancez-le donc avec --spring.profiles.active=memoire (le comportement de A3 à A7).
# Usage : bash verifierA5.sh 8101

PORT=${1:-8101}
H=http://localhost:$PORT
R=$H/api/v1/reservations
J="Content-Type: application/json"
A1="Authorization: Bearer secret-agence-1"
A2="Authorization: Bearer secret-agence-2"
ADA='{"offreId":"1","client":"Ada Lovelace","arrivee":"2026-12-05","depart":"2026-12-08"}'
mkdir -p releves/A5
ok=0; ko=0

test_code() {   # test_code <attendu> <fichier> <arguments curl...>
  local attendu=$1 nom=$2 fichier=releves/A5/$2; shift 2
  local cmd="curl -i" a
  for a in "$@"; do
    case $a in *[!A-Za-z0-9_./:=-]*) cmd+=" '$a'" ;; *) cmd+=" $a" ;; esac
  done
  { echo "\$ $cmd"; echo; curl -s -i "$@"; echo; } > "$fichier"
  local obtenu=$(grep -m1 -o 'HTTP/[0-9.]* [0-9]*' "$fichier" | awk '{print $2}')
  local format=""
  if [ "$attendu" -ge 400 ] && ! grep -qi '^content-type: application/problem+json' "$fichier"; then
    format="  (corps PAS en problem+json)"
  fi
  if [ "$obtenu" = "$attendu" ] && [ -z "$format" ]; then
    echo "OK     $attendu  $nom"; ok=$((ok+1))
  else
    echo "ÉCHEC  attendu $attendu, obtenu ${obtenu:-aucune réponse}$format  $nom"; ko=$((ko+1))
  fi
}

entete() {      # entete <fichier> <nom d'en-tête> : affiche sa valeur dans le relevé
  grep -i "^$2:" "releves/A5/$1" | head -1 | sed 's/^[^:]*: *//' | tr -d '\r'
}

verifier() {    # verifier <description> <valeur obtenue> <valeur attendue>
  if [ "$2" = "$3" ]; then echo "OK          $1"; ok=$((ok+1))
  else echo "ÉCHEC       $1 : attendu [$3], obtenu [$2]"; ko=$((ko+1)); fi
}

echo "== A5.1 Authentification =="
test_code 401 01-sans-secret.txt         -X POST -H "$J" -d "$ADA" "$R"
verifier "401 porte WWW-Authenticate" "$(entete 01-sans-secret.txt WWW-Authenticate)" 'Bearer realm="hotel"'
test_code 401 02-secret-errone.txt       -X POST -H "$J" -H "Authorization: Bearer faux" -d "$ADA" "$R"

echo "== A5.1 + A5.2 Création, puis rejeu de la même clé =="
test_code 201 03-creation.txt            -X POST -H "$J" -H "$A1" -H "Idempotency-Key: demo-42" -d "$ADA" "$R"
LOC=$(entete 03-creation.txt Location)
test_code 200 04-rejeu-meme-cle.txt      -X POST -H "$J" -H "$A1" -H "Idempotency-Key: demo-42" -d "$ADA" "$R"
verifier "le rejeu rend la même réservation" "$(entete 04-rejeu-meme-cle.txt Content-Location)" "$LOC"
test_code 409 05-meme-demande-sans-cle.txt -X POST -H "$J" -H "$A1" -d "$ADA" "$R"
test_code 409 06-meme-cle-autre-agence.txt -X POST -H "$J" -H "$A2" -H "Idempotency-Key: demo-42" -d "$ADA" "$R"

echo "== A5.1 Lecture à l'URI annoncée =="
test_code 200 07-lecture-location.txt    -H "$A1" "$LOC"
verifier "ETag initial" "$(entete 07-lecture-location.txt ETag)" '"v1"'
test_code 403 08-autre-agence.txt        -H "$A2" "$LOC"

echo "== A5.3 Modification sous condition =="
test_code 428 09-patch-sans-condition.txt -X PATCH -H "$J" -H "$A1" -d '{"client":"Grace Hopper"}' "$LOC"
test_code 200 10-patch-v1.txt            -X PATCH -H "$J" -H "$A1" -H 'If-Match: "v1"' -d '{"client":"Grace Hopper"}' "$LOC"
verifier "ETag après modification" "$(entete 10-patch-v1.txt ETag)" '"v2"'
test_code 412 11-patch-v1-perime.txt     -X PATCH -H "$J" -H "$A1" -H 'If-Match: "v1"' -d '{"client":"Alan Turing"}' "$LOC"
test_code 200 12-relecture.txt           -H "$A1" "$LOC"
verifier "la modification périmée n'a rien écrasé" \
  "$(grep -o '"client":"[^"]*"' releves/A5/12-relecture.txt)" '"client":"Grace Hopper"'
test_code 304 13-lecture-conditionnelle.txt -H "$A1" -H 'If-None-Match: "v2"' "$LOC"

echo "== A5.3 Annulation =="
test_code 204 14-annulation.txt          -X DELETE -H "$A1" "$LOC"
test_code 204 15-annulation-rejouee.txt  -X DELETE -H "$A1" "$LOC"
test_code 200 16-lecture-annulee.txt     -H "$A1" "$LOC"
verifier "statut après annulation" \
  "$(grep -o '"statut":"[^"]*"' releves/A5/16-lecture-annulee.txt)" '"statut":"ANNULEE"'
test_code 409 17-modifier-annulee.txt    -X PATCH -H "$J" -H "$A1" -H 'If-Match: "v3"' -d '{"client":"X Y"}' "$LOC"
test_code 201 18-chambre-liberee.txt     -X POST -H "$J" -H "$A1" -d "$ADA" "$R"
test_code 404 19-annuler-inconnue.txt    -X DELETE -H "$A1" "$R/R-INCONNUE"

echo; echo "Résultat : $ok OK, $ko ÉCHEC. Relevés dans releves/A5/"