#!/usr/bin/env bash
# Démontre A5.2.3 côté agence : la clé d'idempotence traverse l'agence jusqu'à l'hôtel.
# curl joue le rôle du comparateur. Prérequis : hôtel sur 8101 et agence sur 8201,
# tous deux FRAÎCHEMENT redémarrés, l'hôtel avec --spring.profiles.active=memoire (depuis A8 il persiste en H2).
# Depuis A6, l'agence publie des références préfixées par l'hôtel : peyrou-R-XXXX chez elle, R-XXXX chez l'hôtel.
# Usage, depuis agence/ : bash verifierA5-agence.sh

AG=http://localhost:8201
HO=http://localhost:8101
J="Content-Type: application/json"
SECRET_HOTEL="Authorization: Bearer secret-agence-1"
ADA='{"offreId":"peyrou-1","client":"Ada Lovelace","arrivee":"2026-12-05","depart":"2026-12-08"}'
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
  if [ "$obtenu" = "$attendu" ]; then echo "OK     $attendu  $nom"; ok=$((ok+1))
  else echo "ÉCHEC  attendu $attendu, obtenu ${obtenu:-aucune réponse}  $nom"; ko=$((ko+1)); fi
}
entete() { grep -i "^$2:" "releves/A5/$1" | head -1 | sed 's/^[^:]*: *//' | tr -d '\r'; }
champ()  { grep -o "\"$2\":\"[^\"]*\"" "releves/A5/$1" | head -1 | sed 's/.*:"//; s/"$//'; }
verifier() {
  if [ "$2" = "$3" ]; then echo "OK          $1"; ok=$((ok+1))
  else echo "ÉCHEC       $1 : attendu [$3], obtenu [$2]"; ko=$((ko+1)); fi
}

echo "== La clé traverse l'agence =="
test_code 201 01-agence-creation.txt     -X POST -H "$J" -H "Idempotency-Key: cmp-42" -d "$ADA" "$AG/api/v1/reservations"
LOC=$(entete 01-agence-creation.txt Location)
REF=$(champ 01-agence-creation.txt reference)
test_code 200 02-agence-rejeu.txt        -X POST -H "$J" -H "Idempotency-Key: cmp-42" -d "$ADA" "$AG/api/v1/reservations"
verifier "le rejeu rend la même réservation" "$(champ 02-agence-rejeu.txt reference)" "$REF"
test_code 409 03-agence-sans-cle.txt     -X POST -H "$J" -d "$ADA" "$AG/api/v1/reservations"
test_code 200 04-agence-lecture.txt      "$LOC"

echo "== Côté hôtel : une seule réservation, faite pour agence1 =="
test_code 200 05-hotel-lecture.txt       -H "$SECRET_HOTEL" "$HO/api/v1/reservations/${REF#peyrou-}"
verifier "l'hôtel connaît la même référence" "peyrou-$(champ 05-hotel-lecture.txt reference)" "$REF"

echo; echo "Résultat : $ok OK, $ko ÉCHEC. Relevés dans releves/A5/"
echo "Test manuel restant : relancer l'agence avec --agence.hotels.peyrou.secret=faux, puis réserver -> 502 attendu."
