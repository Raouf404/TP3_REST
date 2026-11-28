#!/usr/bin/env bash
# Point de contrôle A7 : 2 hôtels, 2 agences, 1 comparateur, chacun dans son processus.
# Vérifie : la même chambre à deux prix, le classement, et la survie à une agence absente.
# Prérequis : les trois jars construits (hotel, agence, comparateur), aucun serveur déjà lancé.
# Usage, depuis comparateur/ : bash verifierA7.sh

HOTEL_JAR=../hotel/target/hotel.jar
AGENCE_JAR=../agence/target/agence.jar
COMP_JAR=target/comparateur.jar
JOURNAUX=$(mktemp -d)
mkdir -p releves/A7
ok=0; ko=0; PIDS=()
trap 'kill "${PIDS[@]}" 2>/dev/null' EXIT

attendre() { for _ in $(seq 180); do curl -s -o /dev/null "$1" && return; sleep 0.5; done
             echo "rien ne répond sur $1 (journaux : $JOURNAUX)"; exit 1; }
lancer()   { local j=$1 jar=$2; shift 2; java -jar "$jar" "$@" > "$JOURNAUX/$j.log" 2>&1 & PIDS+=($!); DERNIER=$!; }
# comparer <fichier> <arrivée> <départ> : une recherche à Montpellier pour 2, saisie dans la CLI (A8).
comparer() { local f=releves/A7/$1
             { echo "\$ java -jar $COMP_JAR   (recherche Montpellier, $2 -> $3, 2 personnes)"; echo
               printf '1\nMontpellier\n%s\n%s\n2\n0\n' "$2" "$3" | java -jar "$COMP_JAR" \
                 --spring.main.banner-mode=off --logging.level.root=WARN --comparateur.cli.echo=true 2>&1; } > "$f"; }
contient() { if grep -qE "$3" "releves/A7/$2"; then echo "OK          $1"; ok=$((ok+1))
             else echo "ÉCHEC       $1 : motif [$3] absent de $2"; ko=$((ko+1)); fi; }
avant()    { local a=$(grep -nE "$3" "releves/A7/$2" | head -1 | cut -d: -f1) b=$(grep -nE "$4" "releves/A7/$2" | head -1 | cut -d: -f1)
             if [ -n "$a" ] && [ -n "$b" ] && [ "$a" -lt "$b" ]; then echo "OK          $1"; ok=$((ok+1))
             else echo "ÉCHEC       $1"; ko=$((ko+1)); fi; }

echo "Démarrage : hôtels 8101 et 8102 ; agences voyagessud 8201 (10 %) et evasionplus 8202 (25 %)"
lancer hotel-8101 "$HOTEL_JAR" --spring.profiles.active=memoire --server.port=8101
lancer hotel-8102 "$HOTEL_JAR" --spring.profiles.active=memoire --server.port=8102
attendre http://localhost:8101/api/v1/offres/1
attendre http://localhost:8102/api/v1/offres/1
lancer voyagessud "$AGENCE_JAR"
lancer evasionplus "$AGENCE_JAR" --server.port=8202 --agence.nom=evasionplus --agence.marge=0.25 \
  --agence.hotels.peyrou.secret=secret-agence-2 --agence.hotels.antigone.secret=secret-agence-2 \
  --agence.hotels.comedie.secret=secret-agence-2
EVASIONPLUS=$DERNIER
attendre http://localhost:8201/pret
attendre http://localhost:8202/pret

echo "== Tout tourne : la même chambre à deux prix, classées =="
comparer 01-comparaison.txt 2026-12-05 2026-12-08
contient "peyrou-1 à 97.90 chez voyagessud"   01-comparaison.txt 'voyagessud +peyrou-1 .* 97\.90'
contient "peyrou-1 à 111.25 chez evasionplus" 01-comparaison.txt 'evasionplus +peyrou-1 .* 111\.25'
avant    "classées du moins cher au plus cher" 01-comparaison.txt '97\.90' '111\.25'
contient "l'hôtel absent est signalé"          01-comparaison.txt 'Hôtel sans réponse : .*comedie'

echo "== evasionplus arrêtée : le comparateur rend le reste et la nomme =="
kill "$EVASIONPLUS"; wait "$EVASIONPLUS" 2>/dev/null
comparer 02-agence-absente.txt 2026-12-05 2026-12-08
contient "les offres de voyagessud restent"   02-agence-absente.txt 'voyagessud +peyrou-1 .* 97\.90'
contient "evasionplus nommée comme absente"   02-agence-absente.txt 'Agence sans réponse : evasionplus'

echo "== Critères refusés par les agences : le refus est relayé, pas une panne =="
comparer 03-refus.txt 2026-12-08 2026-12-05
contient "refus affiché"                       03-refus.txt 'Refusé par'

echo; echo "Résultat : $ok OK, $ko ÉCHEC. Relevés dans releves/A7/"
