#!/usr/bin/env bash
# Vérifie les codes de l'étape A3 et enregistre chaque échange dans releves/A3/.
# À lancer sur un hôtel qui vient de (re)démarrer, sur une base vide : depuis A8 l'hôtel persiste en H2,
# lancez-le donc avec --spring.profiles.active=memoire (le comportement de A3 à A7).
# Usage : bash verifierA3.sh 8101    (mettre le port affiché au démarrage)
A1="Authorization: Bearer secret-agence-1"
PORT=${1:-8101}
H=http://localhost:$PORT
J="Content-Type: application/json"
Q="ville=Montpellier&arrivee=2026-12-05&depart=2026-12-08&personnes=2"
mkdir -p releves/A3
ok=0; ko=0

test_code() {   # test_code <attendu> <fichier> <arguments curl...>
  local attendu=$1 nom=$2 fichier=releves/A3/$2; shift 2
    case "$*" in *"/api/v1/reservations"*) set -- -H "$A1" "$@" ;; esac
  local cmd="curl -i" a
  for a in "$@"; do   # met entre apostrophes ce que le shell interpréterait (&, ?, espaces, JSON)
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

echo "== Recherche et consultation =="
test_code 200 01-recherche.txt          "$H/api/v1/offres?$Q"
test_code 200 02-sans-filtre.txt        "$H/api/v1/offres"
test_code 400 03-dates-inversees.txt    "$H/api/v1/offres?ville=Montpellier&arrivee=2026-12-08&depart=2026-12-05&personnes=2"
test_code 400 04-date-illisible.txt     "$H/api/v1/offres?ville=Montpellier&arrivee=pas-une-date&depart=2026-12-08&personnes=2"
test_code 400 05-page-negative.txt      "$H/api/v1/offres?$Q&page=-1"
test_code 400 22-personnes-zero.txt     "$H/api/v1/offres?ville=Montpellier&personnes=0"
test_code 404 06-offre-inconnue.txt     "$H/api/v1/offres/999"
test_code 200 07-photo.txt              -o /dev/null -D - "$H/api/v1/offres/1/photo"
test_code 404 08-sans-photo.txt         "$H/api/v1/offres/4/photo"
test_code 405 09-methode.txt            -X DELETE "$H/api/v1/offres"
test_code 406 10-photo-en-json.txt      -H "Accept: application/json" "$H/api/v1/offres/1/photo"

echo "== Réservation =="
test_code 201 11-creation.txt           -X POST -H "$J" -d '{"offreId":"1","client":"Ada Lovelace","arrivee":"2026-12-05","depart":"2026-12-08"}' "$H/api/v1/reservations"
LOC=$(grep -i '^location:' releves/A3/11-creation.txt | sed 's/^[^:]*: *//' | tr -d '\r')
test_code 200 12-lecture-location.txt   "$LOC"
test_code 409 13-deja-reservee.txt      -X POST -H "$J" -d '{"offreId":"1","client":"Alan Turing","arrivee":"2026-12-07","depart":"2026-12-10"}' "$H/api/v1/reservations"
test_code 201 14-sejour-suivant.txt     -X POST -H "$J" -d '{"offreId":"1","client":"Alan Turing","arrivee":"2026-12-08","depart":"2026-12-10"}' "$H/api/v1/reservations"
test_code 404 15-offre-inconnue.txt     -X POST -H "$J" -d '{"offreId":"999","client":"Alan Turing","arrivee":"2026-12-07","depart":"2026-12-10"}' "$H/api/v1/reservations"
test_code 404 16-reservation-inconnue.txt "$H/api/v1/reservations/R-INCONNUE"
test_code 400 17-json-casse.txt         -X POST -H "$J" -d '{"offreId":' "$H/api/v1/reservations"
test_code 415 18-format.txt             -X POST -H "Content-Type: text/plain" -d 'bonjour' "$H/api/v1/reservations"
test_code 422 19-validation.txt         -X POST -H "$J" -d '{"offreId":"1","client":"A","arrivee":"2026-12-12","depart":"2026-12-14"}' "$H/api/v1/reservations"
test_code 422 20-hors-periode.txt       -X POST -H "$J" -d '{"offreId":"1","client":"Grace Hopper","arrivee":"2027-02-01","depart":"2027-02-03"}' "$H/api/v1/reservations"
test_code 422 21-depart-avant.txt       -X POST -H "$J" -d '{"offreId":"1","client":"Grace Hopper","arrivee":"2026-12-14","depart":"2026-12-12"}' "$H/api/v1/reservations"

echo; echo "Résultat : $ok OK, $ko ÉCHEC. Relevés dans releves/A3/"