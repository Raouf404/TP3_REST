#!/usr/bin/env bash
# Vérifie l'étape A6 et enregistre chaque échange dans releves/A6/.
# Lance lui-même les hôtels et l'agence ; il faut avoir construit les deux jars :
#   (cd ../hotel && ./mvnw -q package -DskipTests) && ./mvnw -q package -DskipTests
# L'agence garde sa configuration par défaut (application.properties) :
#   peyrou -> 8101 (normal), antigone -> 8102 (lent : 5 s > délai de 2 s), comedie -> 8103 (arrêté, puis 500).
# Usage : bash verifierA6.sh

HOTEL_JAR=../hotel/target/hotel.jar
AGENCE_JAR=target/agence.jar
A=http://localhost:8201
Q="ville=Montpellier&arrivee=2026-12-05&depart=2026-12-08&personnes=2"
JOURNAUX=$(mktemp -d)
mkdir -p releves/A6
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

agence() {     # agence <options...> : (re)démarre l'agence sur 8201
  [ -n "$AGENCE" ] && kill "$AGENCE" 2>/dev/null && wait "$AGENCE" 2>/dev/null
  java -jar "$AGENCE_JAR" "$@" > "$JOURNAUX/agence.log" 2>&1 &
  AGENCE=$!; PIDS+=($AGENCE)
  attendre "$A/pret"
}

test_code() {  # test_code <attendu> <fichier> <arguments curl...>
  local attendu=$1 nom=$2 fichier=releves/A6/$2; shift 2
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

contient() {   # contient <description> <fichier> <motif grep -E> : le relevé contient-il le motif ?
  if grep -qE "$3" "releves/A6/$2"; then echo "OK          $1"; ok=$((ok+1))
  else echo "ÉCHEC       $1 : motif [$3] absent de $2"; ko=$((ko+1)); fi
}

rapide() {     # rapide <fichier> <secondes> : l'agence a-t-elle répondu en moins de <secondes> ?
  local t=$(grep -o 'durée totale : [0-9.]*' "releves/A6/$1" | grep -o '[0-9.]*$')
  if awk "BEGIN{exit !($t < $2)}"; then echo "OK          réponse en $t s (< $2 s)"; ok=$((ok+1))
  else echo "ÉCHEC       réponse en $t s (attendu < $2 s)"; ko=$((ko+1)); fi
}

echo "Démarrage : peyrou 8101 normal, antigone 8102 lent (5 s), comedie 8103 arrêté"
hotel 8101
hotel 8102 --hotel.latence-ms=5000
attendre http://localhost:8101/api/v1/offres/1
agence

echo "== Un hôtel debout, un lent, un arrêté : résultat partiel =="
test_code 200 01-resultat-partiel.txt        "$A/api/v1/offres?$Q"
rapide 01-resultat-partiel.txt 4
contient "offres de peyrou, préfixées"        01-resultat-partiel.txt '"id":"peyrou-1"'
contient "antigone nommé : trop lent"         01-resultat-partiel.txt '"hotel":"antigone","cause":"pas de réponse en 2000 ms"'
contient "comedie nommé : injoignable"        01-resultat-partiel.txt '"hotel":"comedie","cause":"injoignable'
test_code 200 02-consultation.txt            "$A/api/v1/offres/peyrou-1"
test_code 502 03-consultation-hotel-arrete.txt "$A/api/v1/offres/comedie-1"
test_code 404 04-prefixe-inconnu.txt         "$A/api/v1/offres/inconnu-1"
test_code 400 05-refus-dates.txt             "$A/api/v1/offres?ville=Montpellier&arrivee=2026-12-08&depart=2026-12-05"

echo "== comedie répond 500 : incident de CE fournisseur, pas de l'agence =="
hotel 8103 --hotel.panne=true
attendre http://localhost:8103/api/v1/offres/1
test_code 200 06-hotel-500.txt               "$A/api/v1/offres?$Q"
contient "comedie nommé : 500"                06-hotel-500.txt '"hotel":"comedie","cause":"a répondu 500'

echo "== Aucun hôtel ne répond : l'agence dit que le problème est en amont =="
agence --agence.hotels.peyrou.url=http://localhost:8104
test_code 502 07-tous-en-panne.txt           "$A/api/v1/offres?$Q"
contient "les trois incidents sont nommés"    07-tous-en-panne.txt '"hotel":"peyrou".*"hotel":"antigone".*"hotel":"comedie"|"hotel":"antigone".*"hotel":"comedie".*"hotel":"peyrou"'
agence --agence.hotels.peyrou.url=http://localhost:8102 --agence.hotels.comedie.url=http://localhost:8102
test_code 504 08-tous-trop-lents.txt         "$A/api/v1/offres?$Q"

echo "== Ajouter un hôtel sans recompiler =="
hotel 8104
attendre http://localhost:8104/api/v1/offres/1
agence --agence.hotels.ecusson.url=http://localhost:8104 --agence.hotels.ecusson.secret=secret-agence-1
test_code 200 09-hotel-ajoute.txt            "$A/api/v1/offres?$Q"
contient "offres d'ecusson présentes"         09-hotel-ajoute.txt '"id":"ecusson-1"'

echo; echo "Résultat : $ok OK, $ko ÉCHEC. Relevés dans releves/A6/"
