#!/usr/bin/env bash
# Bonus D : requêtes conditionnelles et cache, sur la photo d'une offre (la plus grosse ressource).
# Relève une lecture (200), la même avec If-None-Match (304, sans corps), mesure l'économie
# sur N lectures de chaque sorte, et vérifie l'en-tête Cache-Control.
# Prérequis : hotel.jar construit, rien sur le port 8101. Usage, depuis hotel/ : bash verifierD.sh

JAR=target/hotel.jar
URL=http://localhost:8101/api/v1/offres/1/photo
N=50
JOURNAUX=$(mktemp -d)
mkdir -p releves/D
ok=0; ko=0
java -jar "$JAR" --spring.profiles.active=memoire > "$JOURNAUX/hotel.log" 2>&1 & PID=$!
trap 'kill $PID 2>/dev/null' EXIT
for _ in $(seq 180); do curl -s -o /dev/null "$URL" && break; sleep 0.5; done

contient() { if grep -qE "$3" "releves/D/$2"; then echo "OK          $1"; ok=$((ok+1))
             else echo "ÉCHEC       $1 : motif [$3] absent de $2"; ko=$((ko+1)); fi; }

# Le corps binaire n'est pas recopié dans le relevé : on garde les en-têtes et la taille reçue.
{ echo "\$ curl -i $URL"; echo
  curl -s -D - -o /dev/null -w '\n[corps reçu : %{size_download} octets]\n' "$URL"; } > releves/D/01-lecture.txt
ETAG=$(grep -i '^ETag:' releves/D/01-lecture.txt | cut -d' ' -f2 | tr -d '\r')
{ echo "\$ curl -i -H 'If-None-Match: $ETAG' $URL"; echo
  curl -s -D - -o /dev/null -w '\n[corps reçu : %{size_download} octets]\n' -H "If-None-Match: $ETAG" "$URL"; } > releves/D/02-lecture-conditionnelle.txt

contient "première lecture : 200"           01-lecture.txt '^HTTP/1.1 200'
contient "Cache-Control posé"               01-lecture.txt '^Cache-Control: max-age=3600, public'
contient "lecture conditionnelle : 304"     02-lecture-conditionnelle.txt '^HTTP/1.1 304'
contient "304 sans corps"                   02-lecture-conditionnelle.txt 'corps reçu : 0 octets'
contient "304 redonne l'ETag"               02-lecture-conditionnelle.txt "^ETag: $ETAG"

# Mesure : N lectures de chaque sorte, octets totaux reçus (en-têtes + corps) et temps moyen.
mesurer() { for _ in $(seq $N); do curl -s -o /dev/null -w '%{size_header} %{size_download} %{time_total}\n' "$@"; done |
            awk -v n=$N '{o+=$1+$2; t+=$3} END {printf "%d octets par réponse, %.2f ms en moyenne", o/n, t/n*1000}'; }
mesurer "$URL" > /dev/null   # chauffe de la JVM, non comptée
{ echo "Mesure sur $N lectures de $URL (même machine, hôtel chaud)"; echo
  echo "sans condition       : $(mesurer "$URL")"
  echo "If-None-Match (304)  : $(mesurer -H "If-None-Match: $ETAG" "$URL")"; } > releves/D/03-mesure.txt
cat releves/D/03-mesure.txt

echo; echo "Résultat : $ok OK, $ko ÉCHEC. Relevés dans releves/D/"
