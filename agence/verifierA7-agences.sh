#!/usr/bin/env bash
# Vérifie la partie AGENCE de A7 (marge, deux agences, identifiants) et enregistre chaque
# échange dans releves/A7/. Lance lui-même 2 hôtels et 2 agences ; il faut les deux jars.
# Avant de lancer : aucun hôtel ni agence ne doit déjà tourner (ss -ltnp | grep java).
# Usage, depuis agence/ : bash verifierA7-agences.sh

HOTEL_JAR=../hotel/target/hotel.jar
AGENCE_JAR=target/agence.jar
A1=http://localhost:8201       # voyagessud, marge 10 %
A2=http://localhost:8202       # evasionplus, marge 25 %
Q="ville=Montpellier&arrivee=2026-12-05&depart=2026-12-08&personnes=2"
J="Content-Type: application/json"
JOURNAUX=$(mktemp -d)
mkdir -p releves/A7
ok=0; ko=0; PIDS=()

trap 'kill "${PIDS[@]}" 2>/dev/null' EXIT

attendre() {   # attendre <url> : jusqu'à ce que le port réponde (90 s au plus)
  for _ in $(seq 180); do curl -s -o /dev/null "$1" && return; sleep 0.5; done
  echo "rien ne répond sur $1 (journaux : $JOURNAUX)"; exit 1
}
lancer() {     # lancer <journal> <jar> <options...>
  local journal=$1 jar=$2; shift 2
  java -jar "$jar" "$@" > "$JOURNAUX/$journal.log" 2>&1 &
  PIDS+=($!)
}
test_code() {  # test_code <attendu> <fichier> <arguments curl...>
  local attendu=$1 nom=$2 fichier=releves/A7/$2; shift 2
  local cmd="curl -i" a
  for a in "$@"; do
    case $a in *[!A-Za-z0-9_./:=-]*) cmd+=" '$a'" ;; *) cmd+=" $a" ;; esac
  done
  { echo "\$ $cmd"; echo; curl -s -i "$@"; echo; } > "$fichier"
  local obtenu=$(grep -m1 -o 'HTTP/[0-9.]* [0-9]*' "$fichier" | awk '{print $2}')
  if [ "$obtenu" = "$attendu" ]; then echo "OK     $attendu  $nom"; ok=$((ok+1))
  else echo "ÉCHEC  attendu $attendu, obtenu ${obtenu:-aucune réponse}  $nom"; ko=$((ko+1)); fi
}
contient() {   # contient <description> <fichier> <motif>
  if grep -qE "$3" "releves/A7/$2"; then echo "OK          $1"; ok=$((ok+1))
  else echo "ÉCHEC       $1 : motif [$3] absent de $2"; ko=$((ko+1)); fi
}
absent() {     # absent <description> <fichier> <motif>
  if grep -qE "$3" "releves/A7/$2"; then echo "ÉCHEC       $1 : [$3] présent dans $2"; ko=$((ko+1))
  else echo "OK          $1"; ok=$((ok+1)); fi
}

echo "Démarrage : hôtels 8101 et 8102 ; agences voyagessud 8201 (10 %) et evasionplus 8202 (25 %)"
lancer hotel-8101 "$HOTEL_JAR" --spring.profiles.active=memoire --server.port=8101
lancer hotel-8102 "$HOTEL_JAR" --spring.profiles.active=memoire --server.port=8102
attendre http://localhost:8101/api/v1/offres/1
attendre http://localhost:8102/api/v1/offres/1
lancer voyagessud "$AGENCE_JAR"
lancer evasionplus "$AGENCE_JAR" --server.port=8202 --agence.nom=evasionplus --agence.marge=0.25 \
  --agence.hotels.peyrou.secret=secret-agence-2 --agence.hotels.antigone.secret=secret-agence-2 \
  --agence.hotels.comedie.secret=secret-agence-2
attendre "$A1/pret"
attendre "$A2/pret"

echo "== A7.2 + A7.5 : la même chambre à deux prix, sans fuite du prix de l'hôtel =="
test_code 200 01-voyagessud-recherche.txt   "$A1/api/v1/offres?$Q"
contient "voyagessud : peyrou-1 à 97.90"     01-voyagessud-recherche.txt '"id":"peyrou-1"[^}]*"prix":97\.90'
test_code 200 02-evasionplus-recherche.txt  "$A2/api/v1/offres?$Q"
contient "evasionplus : peyrou-1 à 111.25"   02-evasionplus-recherche.txt '"id":"peyrou-1"[^}]*"prix":111\.25'
absent   "voyagessud ne publie pas 89.00"    01-voyagessud-recherche.txt '89\.00'
absent   "evasionplus ne publie pas 89.00"   02-evasionplus-recherche.txt '89\.00'
test_code 200 03-voyagessud-consultation.txt "$A1/api/v1/offres/peyrou-1"
contient "consultation : prix de l'agence"   03-voyagessud-consultation.txt '"prix":97\.90'

echo "== A7.3 : deux hôtels ont une offre « 1 », l'agence les distingue =="
contient "peyrou-1 et antigone-1 coexistent" 01-voyagessud-recherche.txt '"id":"antigone-1"'

echo "== Chaque agence réserve avec SON secret =="
test_code 201 04-evasionplus-reservation.txt -X POST -H "$J" -H "Idempotency-Key: a7-1" \
  -d '{"offreId":"antigone-1","client":"Ada Lovelace","arrivee":"2026-12-05","depart":"2026-12-08"}' \
  "$A2/api/v1/reservations"

echo; echo "Résultat : $ok OK, $ko ÉCHEC. Relevés dans releves/A7/"
