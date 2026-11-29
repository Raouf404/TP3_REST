# TP 3 · Réservation d'hôtels par services web REST

## 1. Le projet

Trois projets Maven (Spring Boot) indépendants, qui ne partagent aucun code :

- `hotel/` : **serveur REST**. Publie ses offres, leurs photos et ses réservations ; authentifie les agences
  (`Authorization: Bearer <secret>`) ; persiste ses données en JPA/H2. Un processus et un port **par hôtel**,
  tous lancés depuis le même jar.
- `agence/` : **client REST** des hôtels (`RestClient`) et **serveur REST** pour le comparateur. Interroge les
  hôtels configurés, applique sa marge, relaie les réservations. Un processus et un port par agence, même jar.
- `comparateur/` : **client REST** des agences, sans serveur web. Interroge les agences en parallèle, classe les
  offres par prix et réserve. S'utilise par une interface en ligne de commande (CLI).

Le seul lien entre les niveaux est HTTP et la forme JSON : chaque projet redéclare les représentations qu'il lit
(`PageHotel`, `OffreHotel` dans l'agence ; `PageAgence`, `OffreAgence` dans le comparateur).

```text
                          HTTP / JSON                                HTTP / JSON
+-------------------+                  +----------------------+  Bearer secret  +------------------------+
|  Comparateur      | ---------------> |  Agence voyagessud   | --------------> |  Hôtel peyrou    :8101 |
|  (CLI, sans port) |                  |  :8201, marge 10 %   |                 +------------------------+
|                   |                  +----------------------+                 +------------------------+
|                   |                  +----------------------+ --------------> |  Hôtel antigone  :8102 |
|                   | ---------------> |  Agence evasionplus  |                 +------------------------+
+-------------------+                  |  :8202, marge 25 %   | - - - - - - - > |  Hôtel comedie   :8103 |
                                       +----------------------+                 |  (configuré, éteint)   |
                                                                                +------------------------+
```

Règles métier principales :

- chaque agence applique **sa marge** au prix de l'hôtel : la même chambre (89.00 €) est publiée 97.90 € par
  voyagessud et 111.25 € par evasionplus ;
- l'hôtel **authentifie** l'agence par son secret : absent ou inconnu, `401` + `WWW-Authenticate` ; une agence
  qui touche à la réservation d'une autre, `403` ;
- toutes les erreurs sortent en **problem+json** (RFC 9457), avec un code justifié par situation
  (`400`, `404`, `405`, `406`, `409`, `415`, `422`, `428`, `412`…) ;
- une réservation porte un en-tête **`Idempotency-Key`** : rejouée avec la même clé, elle rend la réservation
  existante (`200`) au lieu d'en créer une seconde (`201`) ;
- une modification exige **`If-Match`** avec l'ETag de la version lue (`428` sans, `412` si périmé) ;
- un hôtel éteint, lent ou en erreur est **signalé** (`incidents`), et l'agence rend les offres des autres.

## 2. Environnement

| Élément  | Version                                                                                         |
|----------|-------------------------------------------------------------------------------------------------|
| JDK      | OpenJDK 27, code ciblant Java 17 (`<java.version>17</java.version>`). Java 17 au minimum.       |
| Maven    | Apache Maven 3.10.0 par le wrapper `./mvnw` fourni dans chaque projet (aucune installation requise) ; testé aussi avec Maven 3.9.9 |
| Système  | Ubuntu 26.04.1 LTS                                                                              |
| Outils   | `curl` (relevés et scripts de vérification), `bash`                                             |
| IDE      | IntelliJ IDEA Ultimate, avec Maven en ligne de commande                                         |

Le réseau n'est nécessaire qu'au premier build (téléchargement de Maven et des dépendances) et pour les relevés
de l'étape A0. L'exécution n'utilise que `localhost`.

## 3. Structure des sources

### L'archive rendue

```text
MAHDI_SAHNOUNE_HAI704I_TP3/
|-- Compte-Rendu.pdf
|-- README.pdf                    ce document
|-- liens.txt                     dépôt Git et vidéo
|-- video/
|   `-- liens.txt                 lien de la vidéo de démonstration
|-- releves/                      échanges HTTP des étapes A0, A3, A5
|   |-- releverA0.sh              rejoue l'étape A0 (IGN, GitHub, httpbingo) et écrit releves/A0/
|   |-- A0/                       relevés 01 à 15, et premiers-essais-2026-11-09/ (piège de l'ETag)
|   |-- A3/                       un relevé par code d'erreur de l'hôtel (copie de hotel/releves/A3/)
|   `-- A5/
|       |-- hotel/                authentification, rejeu, If-Match, annulation (copie de hotel/releves/A5/)
|       `-- agence/               les mêmes, à travers l'agence (copie de agence/releves/A5/)
`-- source/
    |-- README.md                 ce document, en Markdown
    |-- hotel/
    |-- agence/
    `-- comparateur/
```

Dans le dépôt Git, `releves/` (A0 seulement) est à la racine, à côté de `hotel/`, `agence/` et `comparateur/`.
Les relevés des autres étapes restent dans chaque projet, là où ses scripts de vérification les écrivent.

### Les trois projets

```text
source/
|-- hotel/
|   |-- pom.xml  mvnw  mvnw.cmd
|   |-- verifierA3.sh  verifierA5.sh  verifierC.sh  verifierD.sh     scripts de vérification
|   |-- releves/  A3/  A5/  C/  D/                                    relevés écrits par ces scripts
|   `-- src/main/
|       |-- resources/
|       |   |-- application.properties           port, base H2, secrets attendus des agences
|       |   |-- application-memoire.properties   profil « memoire » : dépôts en mémoire
|       |   `-- photos/                          photos des chambres
|       `-- java/fr/umontpellier/hai704i/hotel/
|           |-- domaine/        Offre, Reservation, statut, exceptions du métier (aucune dépendance web)
|           |-- service/        ServiceOffre (recherche), ServiceReservation (réserver, modifier, annuler)
|           |-- depot/          interfaces OffreDepot, ReservationDepot ; réalisations memoire/ et jpa/
|           |-- api/            contrôleurs, authentification des agences, GestionErreurs (problem+json)
|           |-- api/vue/        représentations JSON (DTO)
|           `-- configuration/  données initiales, agences autorisées, pannes simulées
|-- agence/
|   |-- pom.xml  mvnw  mvnw.cmd
|   |-- verifierA4.sh  verifierA5-agence.sh  verifierA6.sh  verifierA7-agences.sh
|   |-- releves/  A4/  A5/  A6/  A7/
|   `-- src/main/
|       |-- resources/application.properties     nom, marge, port, hôtels interrogés et leurs secrets
|       `-- java/fr/umontpellier/hai704i/agence/
|           |-- domaine/        Hotel (interface), Offre, Reservation, Incident, exceptions
|           |-- service/        ServiceAgence : composition, marge, refus ou défaillance
|           |-- client/         ClientHotel : seul endroit qui parle HTTP aux hôtels
|           |-- api/  api/vue/  contrôleurs et représentations publiées au comparateur
|           `-- configuration/  Hotels : liste des hôtels lue dans la configuration
`-- comparateur/
    |-- pom.xml  mvnw  mvnw.cmd
    |-- verifierA7.sh  verifierA8.sh
    |-- releves/  A7/  A8/
    `-- src/main/
        |-- resources/application.properties     agences interrogées
        `-- java/fr/umontpellier/hai704i/comparateur/
            |-- domaine/        Agence (interface), Offre, Reservation, DemandeReservation, exceptions
            |-- service/        ServiceComparateur : appels en parallèle, classement, rejeu
            |-- client/         ClientAgence : seul endroit qui parle HTTP aux agences
            |-- cli/            Console : menu, saisie, affichage
            `-- configuration/  Agences : liste des agences lue dans la configuration
```

Chaque projet a ses tests dans `src/test/java/` (26 tests en tout : service de l'hôtel, dépôt JPA, service de
l'agence avec de faux hôtels, service du comparateur avec de fausses agences).

### Organisation d'un client (agence ou comparateur)

```text
api / cli                 reçoit la demande (HTTP ou console), la valide, met en forme la réponse
   |
service                   compose les résultats, applique la règle (marge, tri, rejeu une fois avec la même clé),
   |                      transforme un hôtel ou une agence absente en incident
   |
domaine (interface)       Hotel / Agence : ce que le service attend d'un niveau inférieur
   |
client (RestClient)       réalise l'interface en HTTP : lit le statut, traduit 4xx en refus,
   |                      401 / 5xx / délai dépassé / connexion refusée en défaillance
   v
niveau inférieur
```

Le service ne connaît que l'interface du domaine : c'est ce qui permet de le tester sans réseau.

## 4. Dépendances

| Projet           | Dépendance                                       | Version          | Usage                                        |
|------------------|--------------------------------------------------|------------------|----------------------------------------------|
| les trois        | `spring-boot-starter-parent`                     | 4.1.2            | gestion des versions, plugin de construction |
| les trois        | `spring-boot-starter-restclient`                 | (Spring Boot)    | `RestClient`, client HTTP                    |
| hotel, agence    | `spring-boot-starter-webmvc`                     | (Spring Boot)    | serveur REST (Tomcat embarqué)               |
| hotel, agence    | `spring-boot-starter-validation`                 | (Spring Boot)    | validation des corps (`@NotBlank`, `@Size`…) |
| hotel            | `spring-boot-starter-data-jpa`, `h2`             | (Spring Boot)    | persistance JPA sur une base H2 fichier      |
| hotel            | `springdoc-openapi-starter-webmvc-ui`            | 3.2.1            | bonus C : `/v3/api-docs` et Swagger UI       |
| comparateur      | `spring-boot-starter-jackson`                    | (Spring Boot)    | lecture du JSON des agences                  |
| les trois        | starters `*-test` correspondants                 | (Spring Boot)    | tests JUnit 5                                |

## 5. Configuration

### Ports et adresses

| Processus            | Port | Lancement (options)                                                          | Données                     |
|----------------------|------|------------------------------------------------------------------------------|-----------------------------|
| Hôtel peyrou         | 8101 | (défaut)                                                                     | `hotel/donnees/hotel-8101`  |
| Hôtel antigone       | 8102 | `--server.port=8102`                                                         | `hotel/donnees/hotel-8102`  |
| Hôtel comedie        | 8103 | `--server.port=8103` (volontairement non lancé dans la démonstration)        | `hotel/donnees/hotel-8103`  |
| Agence voyagessud    | 8201 | (défaut) : marge 10 %, secret `secret-agence-1`                             | aucune                      |
| Agence evasionplus   | 8202 | `--server.port=8202 --agence.nom=evasionplus --agence.marge=0.25` + secrets  | aucune                      |
| Comparateur          | —    | aucun port (`spring.main.web-application-type=none`)                        | aucune                      |

Le nom d'un hôtel (`peyrou`, `antigone`…) est celui que lui donne l'agence dans sa configuration : il préfixe les
identifiants qu'elle publie (`peyrou-1`, `antigone-R-1A2B3C4D`), ce qui lui permet de savoir à quel hôtel relayer.

API de l'hôtel, sous `http://localhost:<port>/api/v1` :

| Méthode et URI                 | Rôle                                                        |
|--------------------------------|-------------------------------------------------------------|
| `GET /offres`                  | recherche (`ville`, `arrivee`, `depart`, `personnes`, `page`, `taille`) |
| `GET /offres/{id}`             | une offre                                                   |
| `GET /offres/{id}/photo`       | la photo (`image/jpeg`, ETag, `Cache-Control`)              |
| `POST /reservations`           | réserver (authentifié, `Idempotency-Key`)                   |
| `GET /reservations/{ref}`      | consulter (authentifié)                                     |
| `PATCH /reservations/{ref}`    | modifier (authentifié, `If-Match`)                          |
| `DELETE /reservations/{ref}`   | annuler (authentifié, idempotent : `204` à chaque fois)     |

L'agence publie les mêmes URI, sans la photo, sous `http://localhost:<port>/api/v1`. La description OpenAPI de
l'hôtel est sur `http://localhost:8101/v3/api-docs` et `http://localhost:8101/swagger-ui.html`.

### Hôtels interrogés par une agence

Dans `agence/src/main/resources/application.properties`, une entrée par hôtel :

```properties
agence.nom=voyagessud
agence.marge=0.10
agence.hotels.peyrou.url=http://localhost:8101
agence.hotels.peyrou.secret=${SECRET_AGENCE:secret-agence-1}
agence.hotels.antigone.url=http://localhost:8102
agence.hotels.antigone.secret=${SECRET_AGENCE:secret-agence-1}
agence.hotels.comedie.url=http://localhost:8103
agence.hotels.comedie.secret=${SECRET_AGENCE:secret-agence-1}
# facultatif : agence.hotels.<nom>.delai=2s  (délai d'attente de cet hôtel, 2 s par défaut)
```

Ajouter un hôtel sans recompiler : `--agence.hotels.<nom>.url=http://localhost:<port>` et
`--agence.hotels.<nom>.secret=<secret>` au lancement de l'agence.

### Agences interrogées par le comparateur

Dans `comparateur/src/main/resources/application.properties` :

```properties
comparateur.agences.voyagessud.url=http://localhost:8201
comparateur.agences.evasionplus.url=http://localhost:8202
# facultatif : comparateur.agences.<nom>.delai=8s
```

Ajouter une agence sans recompiler : `--comparateur.agences.<nom>.url=http://localhost:<port>`.

### Secret de l'agence

| Côté   | Fichier / propriété                                                | Contenu                                         |
|--------|--------------------------------------------------------------------|-------------------------------------------------|
| hôtel  | `hotel/.../application.properties` : `hotel.agences.<agence>=<secret>` | les agences autorisées et le secret attendu de chacune |
| agence | `agence/.../application.properties` : `agence.hotels.<nom>.secret`   | le secret que **cet hôtel** attend de l'agence |

```properties
# hôtel
hotel.agences.agence1=${SECRET_AGENCE1:secret-agence-1}
hotel.agences.agence2=${SECRET_AGENCE2:secret-agence-2}
```

Les valeurs livrées sont des **secrets de démonstration** ; en usage réel, ils se passent par variables
d'environnement (`SECRET_AGENCE1`, `SECRET_AGENCE2` côté hôtel, `SECRET_AGENCE` côté agence) ou en option
`--hotel.agences.agence1=...`. voyagessud utilise `secret-agence-1`, evasionplus `secret-agence-2`.

### Persistance

Par défaut, l'hôtel persiste en **JPA sur une base H2 fichier**, une par port : `hotel/donnees/hotel-<port>.mv.db`
(dossier créé au premier lancement, dans le dossier courant). Les réservations survivent à l'arrêt de l'hôtel.
Repartir d'une base vide : arrêter les hôtels et supprimer `hotel/donnees/`. L'ancienne réalisation en mémoire
reste disponible : `--spring.profiles.active=memoire`.

### Jeu de données fictif

Chaque hôtel charge les mêmes quatre offres au premier démarrage (`DonneesInitiales`) :

| Offre | Ville       | Disponible               | Pers. | Étoiles | Prix hôtel / nuit | voyagessud | evasionplus |
|-------|-------------|--------------------------|-------|---------|-------------------|------------|-------------|
| 1     | Montpellier | 2026-12-01 → 2026-12-31  | 2     | 3       | 89.00 €           | 97.90 €    | 111.25 €    |
| 2     | Montpellier | 2026-12-15 → 2027-01-15  | 4     | 4       | 145.00 €          | 159.50 €   | 181.25 €    |
| 3     | Nîmes       | 2026-12-01 → 2027-02-28  | 1     | 2       | 55.00 €           | 60.50 €    | 68.75 €     |
| 4     | Sète        | 2027-01-01 → 2027-03-31  | 3     | 5       | 210.00 €          | 231.00 €   | 262.50 €    |

### Pannes simulées (hôtel)

| Option                      | Effet                                              |
|-----------------------------|----------------------------------------------------|
| `--hotel.latence-ms=5000`   | l'hôtel répond après 5 s (l'agence abandonne à 2 s) |
| `--hotel.panne=true`        | l'hôtel répond `500` à toute requête               |

## 6. Construction

Depuis `source/`, dans cet ordre :

```bash
cd hotel       && ./mvnw -q package && cd ..
cd agence      && ./mvnw -q package && cd ..
cd comparateur && ./mvnw -q package && cd ..
```

Chaque commande compile, exécute les tests et produit `target/<projet>.jar`. Pour construire sans les tests :
`./mvnw -q package -DskipTests`. Les projets se construisent indépendamment, sans aucun serveur démarré.

## 7. Lancement

**Les hôtels d'abord, puis les agences, puis le comparateur**, chacun dans son terminal.

**1. Hôtels**, depuis `source/hotel/`, un terminal chacun :

```bash
java -jar target/hotel.jar
```
```bash
java -jar target/hotel.jar --server.port=8102
```

Attendre `Started HotelApplication`. Un hôtel de plus : `--server.port=8103` (ou tout autre port), qui aura sa
propre base `donnees/hotel-8103`.

**2. Agences**, depuis `source/agence/`, un terminal chacune :

```bash
java -jar target/agence.jar
```
```bash
java -jar target/agence.jar --server.port=8202 --agence.nom=evasionplus --agence.marge=0.25 \
  --agence.hotels.peyrou.secret=secret-agence-2 --agence.hotels.antigone.secret=secret-agence-2 \
  --agence.hotels.comedie.secret=secret-agence-2
```

Attendre `Started AgenceApplication`. Une agence de plus : un autre port, un autre `--agence.nom`, sa marge et
les secrets attendus par les hôtels, puis l'ajouter au comparateur (`--comparateur.agences.<nom>.url=...`).

**3. Comparateur**, depuis `source/comparateur/` :

```bash
java -jar target/comparateur.jar
```

**Ctrl+C** arrête proprement un hôtel ou une agence (« Graceful shutdown complete ») ; les réservations de
l'hôtel restent dans sa base H2. Le comparateur se quitte par le choix `0` ou **Ctrl+D**.

Depuis IntelliJ : importer les trois `pom.xml` comme projets Maven, puis créer une configuration *Spring Boot*
(ou *Application*) par processus, avec les mêmes options dans *Program arguments*.

## 8. Utilisation de la CLI

```text
Comparateur — agences interrogées : voyagessud, evasionplus

1. Rechercher et comparer des offres
2. Consulter une offre de la dernière recherche
3. Réserver une offre de la dernière recherche
4. Rejouer la dernière demande de réservation (même demande, sans doublon)
5. Retrouver une réservation (puis la modifier ou l'annuler)
0. Quitter
Choix :
```

- `1` : ville, arrivée et départ (`AAAA-MM-JJ`), nombre de personnes. Affiche les offres de toutes les agences
  classées par prix, puis une ligne `Hôtel sans réponse` / `Agence sans réponse` par défaillance.
- `2` : numéro de l'offre ; détail relu auprès de l'agence.
- `3` : numéro de l'offre, nom du client, dates (vide = celles de la recherche). Affiche la **référence**.
- `4` : renvoie la dernière demande avec la **même clé** d'idempotence : aucune seconde réservation.
- `5` : une réservation de la session, ou (vide) une agence et une référence ; puis `1` modifier (laisser vide ce
  qui ne change pas), `2` annuler (confirmation `o`), `0` retour.

Conventions :

- une saisie invalide est redemandée, sans revenir au menu ;
- un refus (chambre déjà prise, réservation annulée…) est affiché en clair (`Refusé par <agence> : ...`) ;
- une agence sans réponse lors d'une réservation est réessayée une fois avec la même clé, puis la CLI propose le
  choix `4`.

Exemple (Montpellier, 2026-12-05 au 2026-12-08, 2 personnes) :

```text
N°  Agence       Offre        Hôtel      Ville        Pers.   Prix/nuit
1   voyagessud   antigone-1   antigone   Montpellier  2         97.90 €
2   voyagessud   peyrou-1     peyrou     Montpellier  2         97.90 €
3   evasionplus  antigone-1   antigone   Montpellier  2        111.25 €
4   evasionplus  peyrou-1     peyrou     Montpellier  2        111.25 €
Hôtel sans réponse : voyagessud / comedie (injoignable (ConnectException))
Hôtel sans réponse : evasionplus / comedie (injoignable (ConnectException))
...
Réservation confirmée.
Réservation antigone-R-5B1200AC (agence voyagessud, hôtel antigone)
  Ada Lovelace, offre antigone-1, du 2026-12-05 au 2026-12-08 — CONFIRMEE
```

## 9. Scripts de vérification et relevés

Chaque script lance lui-même les processus dont il a besoin (jars construits, aucun serveur déjà lancé), rejoue
les échanges avec `curl` ou la CLI, écrit les relevés dans `releves/<étape>/` du projet et affiche `OK` ou `ÉCHEC`
pour chaque point vérifié.

| Script                                   | Étape | Ce qu'il vérifie                                               |
|------------------------------------------|-------|----------------------------------------------------------------|
| `releves/releverA0.sh`                   | A0    | IGN, GitHub, httpbingo : 200, 304, 400, 404, 409, 422, 503     |
| `hotel/verifierA3.sh`                    | A3    | un relevé par code d'erreur de l'hôtel                         |
| `hotel/verifierA5.sh`, `agence/verifierA5-agence.sh` | A5 | authentification, rejeu, `If-Match`, annulation      |
| `agence/verifierA4.sh`, `agence/verifierA6.sh` | A4, A6 | hôtel lent, en panne, éteint ; résultat partiel        |
| `agence/verifierA7-agences.sh`, `comparateur/verifierA7.sh` | A7 | deux agences, deux marges, comparaison     |
| `comparateur/verifierA8.sh`              | A8    | la vraie CLI de bout en bout, puis persistance après redémarrage |
| `hotel/verifierC.sh`, `hotel/verifierD.sh` | C, D | description OpenAPI contre les réponses réelles ; 200 puis 304 |

Exemple, depuis `source/comparateur/` : `bash verifierA8.sh`.

## 10. Liens

- Dépôt Git : <https://github.com/Raouf404/TP3_REST>
- Vidéo de démonstration : <https://drive.google.com/file/d/1zjnUdrAtYOcLlUnNHrjPPhb3mzsbbWIu/view?usp=sharing>
