#!/usr/bin/env bash
# Étape A0 : consommer à la main des API publiques que nous ne contrôlons pas.
#   01-04 géocodage IGN (200, requête vue avec -v, 400, 304 conditionnel)
#   05-07 API GitHub    (200 avec ETag / cache / quota, 304 conditionnel, 404 avec corps)
#   08-15 httpbingo     (le service renvoie la requête reçue ; puis 409, 422, 503 délibérés)
# Prérequis : curl et un accès Internet. Usage, de n'importe où : bash releves/releverA0.sh
# Les relevés sont écrits dans A0/, à côté du script (écrasés à chaque passage).

DOSSIER="$(dirname "$0")/A0"
mkdir -p "$DOSSIER"

IGN='https://data.geopf.fr/geocodage/search/?q=montpellier&limit=1'
IGN_SANS_Q='https://data.geopf.fr/geocodage/search/?limit=1'
GITHUB=https://api.github.com/repos/spring-projects/spring-boot
GITHUB_INCONNU=https://api.github.com/repos/spring-projects/depot-qui-n-existe-pas
BINGO=https://httpbingo.org
CORPS='{"client":"Ada"}'

# releve <fichier> <arguments de curl...> : la commande, une ligne vide, puis l'échange.
# httpbingo renvoie l'adresse IP publique du client : elle est masquée avant écriture.
releve() { local f=$DOSSIER/$1; shift
           { echo "\$ curl $(printf '%q ' "$@")"; echo; curl -s "$@" 2>&1; echo; } |
             sed -E 's/[0-9]{1,3}\.[0-9]{1,3}\.[0-9]{1,3}\.[0-9]{1,3}/x.x.x.x/g' > "$f"
           echo "$f : $(grep -m1 -E '^(< )?HTTP/' "$f" | sed 's/^< //' | tr -d '\r')"; }
etag()   { grep -i -m1 '^etag:' "$DOSSIER/$1" | cut -d' ' -f2- | tr -d '\r'; }

echo "== IGN (1 requête par seconde au plus)"
releve 01-ign-recherche.txt            -i "$IGN";                                          sleep 1.2
releve 02-ign-verbeux.txt              -v "$IGN";                                          sleep 1.2
releve 03-ign-sans-q.txt               -i "$IGN_SANS_Q";                                   sleep 1.2
releve 04-ign-conditionnelle.txt       -i -H "If-None-Match: $(etag 01-ign-recherche.txt)" "$IGN"

echo "== GitHub (60 requêtes par heure sans authentification)"
releve 05-github-depot.txt             -i "$GITHUB"
releve 06-github-conditionnelle.txt    -i -H "If-None-Match: $(etag 05-github-depot.txt)" "$GITHUB"
releve 07-github-inconnu.txt           -i "$GITHUB_INCONNU"

echo "== httpbingo"
releve 08-bingo-get.txt                -i "$BINGO/get?ville=Montpellier"
releve 09-bingo-post.txt               -i -X POST   -H 'Content-Type: application/json' -d "$CORPS" "$BINGO/post"
releve 10-bingo-put.txt                -i -X PUT    -H 'Content-Type: application/json' -d "$CORPS" "$BINGO/put"
releve 11-bingo-patch.txt              -i -X PATCH  -H 'Content-Type: application/json' -d "$CORPS" "$BINGO/patch"
releve 12-bingo-delete.txt             -i -X DELETE "$BINGO/delete"
releve 13-bingo-409.txt                -i "$BINGO/status/409"
releve 14-bingo-422.txt                -i "$BINGO/status/422"
releve 15-bingo-503.txt                -i "$BINGO/status/503"
