#!/usr/bin/env bash
# Point de contrôle A8 : la chaîne comparateur -> agence -> hôtel, tous processus séparés,
# parcourue avec la VRAIE CLI (les saisies sont lues dans un fichier et réaffichées) ;
# puis la persistance JPA/H2 : les hôtels sont arrêtés, relancés, et la réservation est toujours là.
# Prérequis : les trois jars construits, aucun serveur déjà lancé (ss -ltnp | grep java).
# Les bases H2 sont créées dans un dossier temporaire : chaque passage part d'une base vide.
# Usage, depuis comparateur/ : bash verifierA8.sh

HOTEL_JAR=../hotel/target/hotel.jar
AGENCE_JAR=../agence/target/agence.jar
COMP_JAR=target/comparateur.jar
JOURNAUX=$(mktemp -d)
BASES=$(mktemp -d)
mkdir -p releves/A8
ok=0; ko=0; PIDS=(); HOTELS=()
trap 'kill "${PIDS[@]}" 2>/dev/null' EXIT

attendre() { for _ in $(seq 180); do curl -s -o /dev/null "$1" && return; sleep 0.5; done
             echo "rien ne répond sur $1 (journaux : $JOURNAUX)"; exit 1; }
lancer()   { local j=$1 jar=$2; shift 2; java -jar "$jar" "$@" >> "$JOURNAUX/$j.log" 2>&1 & PIDS+=($!); DERNIER=$!; }
hotels()   { HOTELS=()
             for port in 8101 8102; do
               lancer hotel-$port "$HOTEL_JAR" --server.port=$port --spring.datasource.url=jdbc:h2:file:$BASES/hotel-$port
               HOTELS+=($DERNIER)
             done
             attendre http://localhost:8101/api/v1/offres/1; attendre http://localhost:8102/api/v1/offres/1; }
# session <fichier> : lance la CLI, saisies lues sur l'entrée standard, et garde tout le dialogue.
session()  { local f=releves/A8/$1
             { echo "\$ java -jar $COMP_JAR   (saisies réaffichées après chaque invite)"; echo
               java -jar "$COMP_JAR" --spring.main.banner-mode=off --logging.level.root=WARN \
                    --comparateur.cli.echo=true 2>&1; } > "$f"; }
releve()   { local f=releves/A8/$1; shift
             { echo "\$ curl -i $(printf '%q ' "$@")"; echo; curl -s -i "$@"; echo; } > "$f"; }
contient() { if grep -qE "$3" "releves/A8/$2"; then echo "OK          $1"; ok=$((ok+1))
             else echo "ÉCHEC       $1 : motif [$3] absent de $2"; ko=$((ko+1)); fi; }

echo "Démarrage : hôtels 8101 (peyrou) et 8102 (antigone), agences voyagessud 8201 (10 %) et evasionplus 8202 (25 %)"
hotels
lancer voyagessud "$AGENCE_JAR"
lancer evasionplus "$AGENCE_JAR" --server.port=8202 --agence.nom=evasionplus --agence.marge=0.25 \
  --agence.hotels.peyrou.secret=secret-agence-2 --agence.hotels.antigone.secret=secret-agence-2 \
  --agence.hotels.comedie.secret=secret-agence-2
attendre http://localhost:8201/pret
attendre http://localhost:8202/pret

echo "== Session 1 : chercher, consulter, réserver, rejouer, un refus métier, retrouver et modifier =="
#  1 recherche | 2 consulter l'offre 1 | 3 réserver l'offre 1 (dates de la recherche) | 4 rejouer
#  3 réserver la même chambre pour quelqu'un d'autre (refusé) | 5 retrouver, modifier, retour | 0 quitter
session 01-parcours.txt <<'SAISIES'
1
Montpellier
2026-12-05
2026-12-08
2
2
1
3
1
Ada Lovelace


4
3
1
Grace Hopper


5
1
1
Ada King

2026-12-09
0
0
SAISIES
REF=$(grep -oE '^Réservation [a-z0-9]+-R-[0-9A-F]+' releves/A8/01-parcours.txt | head -1 | cut -d' ' -f2)
contient "la recherche classe les offres"              01-parcours.txt '^1 +voyagessud .* 97\.90 €'
contient "la même chambre, plus chère chez evasionplus" 01-parcours.txt 'evasionplus .* 111\.25 €'
contient "l'hôtel absent est signalé"                  01-parcours.txt 'Hôtel sans réponse : .*comedie'
contient "consultation d'une offre"                    01-parcours.txt 'disponible du 2026-12-01 au 2026-12-31'
contient "réservation confirmée"                       01-parcours.txt 'Réservation confirmée'
contient "le rejeu ne crée rien"                       01-parcours.txt 'aucune n.a été créée'
contient "chambre déjà prise : refus métier motivé"    01-parcours.txt 'Refusé par voyagessud : .*déjà réservée'
contient "modification"                                01-parcours.txt 'Réservation modifiée'
contient "état modifié affiché"                        01-parcours.txt 'Ada King, .* au 2026-12-09'
echo "           référence obtenue : ${REF:-aucune}"

echo "== Une modification fondée sur un état périmé est refusée (412), à travers l'agence =="
releve 02-lecture.txt http://localhost:8201/api/v1/reservations/$REF
releve 03-modification-perimee.txt -X PATCH -H 'Content-Type: application/json' -H 'If-Match: "v1"' \
  -d '{"client":"Eve"}' http://localhost:8201/api/v1/reservations/$REF
contient "ETag relayé par l'agence"                    02-lecture.txt '^ETag: "v2"'
contient "412 sur une version périmée"                 03-modification-perimee.txt '^HTTP/1.1 412'

echo "== Persistance : arrêt des deux hôtels, redémarrage sur les mêmes bases =="
kill "${HOTELS[@]}"; wait "${HOTELS[@]}" 2>/dev/null
hotels

echo "== Session 2 (nouveau processus) : retrouver la réservation par sa référence, puis l'annuler =="
session 04-apres-redemarrage.txt <<SAISIES
5
1
$REF
2
o
0
0
SAISIES
contient "réservation retrouvée après redémarrage"     04-apres-redemarrage.txt "Réservation $REF .*"
contient "avec la modification d'avant l'arrêt"        04-apres-redemarrage.txt 'Ada King, .* au 2026-12-09 — CONFIRMEE'
contient "annulation"                                  04-apres-redemarrage.txt 'Réservation annulée'
contient "statut relu : ANNULEE"                       04-apres-redemarrage.txt '— ANNULEE'
contient "arrêt propre de la CLI"                      04-apres-redemarrage.txt 'Au revoir'

echo; echo "Résultat : $ok OK, $ko ÉCHEC. Relevés dans releves/A8/ (journaux : $JOURNAUX)"
