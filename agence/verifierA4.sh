#!/usr/bin/env bash
# Vérifie l'étape A4 et enregistre chaque échange dans releves/A4/.
# Lance lui-même les hôtels et l'agence ; il faut avoir construit les deux jars :
#   (cd ../hotel && ./mvnw -q package -DskipTests) && ./mvnw -q package -DskipTests
# Usage : bash verifierA4.sh

HOTEL_JAR=../hotel/target/hotel.jar
AGENCE_JAR=target/agence.jar
A=http://localhost:8201
Q="ville=Montpellier&arrivee=2026-12-05&depart=2026-12-08&personnes=2"
JOURNAUX=$(mktemp -d)
mkdir -p releves/A4
ok=0; ko=0; PIDS=()

trap 'kill "${PIDS[@]}" 2>/dev/null' EXIT

attendre() {   # attendre <url> : jusqu'à ce que le port réponde
  for _ in $(seq 60); do curl -s -o /dev/null "$1" && return; sleep 0.5; done
  echo "rien ne répond sur $1"; exit 1
}

hotel() {      # hotel <port> <options...>
  local port=$1; shift
  java -jar "$HOTEL_JAR" --spring.profiles.active=memoire --server.port="$port" "$@" > "$JOURNAUX/hotel-$port.log" 2>&1 &
  PIDS+=($!)
}

agence() {     # agence <url de l'hôtel> : (re)démarre l'agence sur 8201, avec ce SEUL hôtel
  [ -n "$AGENCE" ] && kill "$AGENCE" 2>/dev/null && wait "$AGENCE" 2>/dev/null
  # Depuis A6, application.properties déclare trois hôtels : A4 n'en veut qu'un, d'où un fichier à part.
  printf 'server.port=8201\nagence.hotels.peyrou.url=%s\nagence.hotels.peyrou.secret=secret-agence-1\n' "$1" \
    > "$JOURNAUX/a4.properties"
  java -jar "$AGENCE_JAR" --spring.config.location="file:$JOURNAUX/a4.properties" > "$JOURNAUX/agence.log" 2>&1 &
  AGENCE=$!; PIDS+=($AGENCE)
  attendre "$A/pret"
}

test_code() {  # test_code <attendu> <fichier> <arguments curl...>
  local attendu=$1 nom=$2 fichier=releves/A4/$2; shift 2
  local cmd="curl -i" a
  for a in "$@"; do
    case $a in *[!A-Za-z0-9_./:=-]*) cmd+=" '$a'" ;; *) cmd+=" $a" ;; esac
  done
  { echo "\$ $cmd"; echo; curl -s -i -w '\n\n# durée totale : %{time_total} s\n' "$@"; } > "$fichier"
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

journal_agence() {   # ajoute au relevé ce que l'agence a écrit dans son journal
  { echo; echo "# journal de l'agence :"
    grep -oE '(WARN|ERROR) .*' "$JOURNAUX/agence.log"
    echo "# lignes de pile d'exception dans le journal : $(grep -cE '^\s+at ' "$JOURNAUX/agence.log")"
  } >> "releves/A4/$1"
}

echo "Démarrage : hôtel normal 8101, lent 8102 (5 s), en panne 8103 ; rien sur 8104"
hotel 8101
hotel 8102 --hotel.latence-ms=5000
hotel 8103 --hotel.panne=true
attendre http://localhost:8101/api/v1/offres/1
attendre http://localhost:8103/api/v1/offres/1

echo "== Hôtel debout =="
agence http://localhost:8101
test_code 200 01-recherche.txt           "$A/api/v1/offres?$Q"
test_code 200 02-consultation.txt        "$A/api/v1/offres/peyrou-1"
test_code 404 03-offre-inconnue.txt      "$A/api/v1/offres/peyrou-999"
test_code 400 04-refus-dates.txt         "$A/api/v1/offres?ville=Montpellier&arrivee=2026-12-08&depart=2026-12-05"

echo "== Hôtel arrêté =="
agence http://localhost:8104
test_code 502 05-hotel-arrete.txt        "$A/api/v1/offres?$Q"
journal_agence 05-hotel-arrete.txt

echo "== Hôtel lent =="
agence http://localhost:8102
test_code 504 06-hotel-lent.txt          "$A/api/v1/offres?$Q"
journal_agence 06-hotel-lent.txt

echo "== Hôtel qui répond 500 =="
agence http://localhost:8103
test_code 502 07-hotel-500.txt           "$A/api/v1/offres?$Q"
journal_agence 07-hotel-500.txt

echo; echo "Résultat : $ok OK, $ko ÉCHEC. Relevés dans releves/A4/"
