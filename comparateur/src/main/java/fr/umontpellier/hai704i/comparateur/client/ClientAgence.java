package fr.umontpellier.hai704i.comparateur.client;

import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import fr.umontpellier.hai704i.comparateur.domaine.Agence;
import fr.umontpellier.hai704i.comparateur.domaine.Incident;
import fr.umontpellier.hai704i.comparateur.domaine.Offre;
import fr.umontpellier.hai704i.comparateur.domaine.Reservation;
import fr.umontpellier.hai704i.comparateur.domaine.ResultatAgence;
import fr.umontpellier.hai704i.comparateur.domaine.ResultatReservation;
import fr.umontpellier.hai704i.comparateur.domaine.exceptions.AgenceEnPanne;
import fr.umontpellier.hai704i.comparateur.domaine.exceptions.AgenceInjoignable;
import fr.umontpellier.hai704i.comparateur.domaine.exceptions.AgenceTropLente;
import fr.umontpellier.hai704i.comparateur.domaine.exceptions.RefusAgence;

/**
 * Seule classe du comparateur qui parle HTTP à une agence. Aucune exception de Spring ne la quitte :
 * l'appelant ne voit que RefusAgence (l'agence a décidé) ou un IncidentAgence (elle n'a pas répondu).
 *
 *   connexion impossible        -> AgenceInjoignable
 *   délai dépassé               -> AgenceTropLente
 *   5xx (dont 502/504), illisible -> AgenceEnPanne
 *   4xx                         -> RefusAgence
 */
public class ClientAgence implements Agence {

    private final String nom;
    private final Duration delai;
    private final RestClient client;

    public ClientAgence(RestClient.Builder builder, String nom, String url, Duration delai) {
        this.nom = nom;
        this.delai = delai;
        this.client = builder.clone()
                .baseUrl(url)
                .requestFactory(ClientHttpRequestFactoryBuilder.detect()
                        .build(HttpClientSettings.defaults().withTimeouts(delai, delai)))
                .build();
    }

    @Override
    public String nom() {
        return nom;
    }

    @Override
    public ResultatAgence rechercher(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {
        ResponseEntity<PageAgence> reponse = appeler(() -> client.get()
                .uri(u -> u.path("/api/v1/offres")
                        .queryParamIfPresent("ville", Optional.ofNullable(ville))
                        .queryParamIfPresent("arrivee", Optional.ofNullable(arrivee))
                        .queryParamIfPresent("depart", Optional.ofNullable(depart))
                        .queryParamIfPresent("personnes", Optional.ofNullable(personnes))
                        .build())
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .toEntity(PageAgence.class));

        PageAgence page = verifier(reponse, 200);
        List<Offre> offres = page.elements() == null ? List.of()
                : page.elements().stream().map(this::versDomaine).toList();
        List<Incident> absents = page.incidents() == null ? List.of()
                : page.incidents().stream().map(i -> new Incident(i.hotel(), i.cause())).toList();
        return new ResultatAgence(offres, absents);
    }

    @Override
    public Offre consulter(String offreId) {
        ResponseEntity<OffreAgence> reponse = appeler(() -> client.get()
                .uri("/api/v1/offres/{id}", offreId)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .toEntity(OffreAgence.class));
        return versDomaine(verifier(reponse, 200));
    }

    @Override
    public ResultatReservation reserver(String offreId, String nomClient, LocalDate arrivee, LocalDate depart,
                                        String cleIdempotence) {
        ResponseEntity<ReservationAgence> reponse = appeler(() -> client.post()
                .uri("/api/v1/reservations")
                .header("Idempotency-Key", cleIdempotence)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(new DemandeAgence(offreId, nomClient, arrivee, depart))
                .retrieve()
                .toEntity(ReservationAgence.class));

        int statut = reponse.getStatusCode().value();
        verifier(reponse, statut == 201 ? 201 : 200);
        // 201 : l'agence (donc l'hôtel) a créé. 200 : la demande avait déjà abouti, rien n'a été recréé.
        return new ResultatReservation(versDomaine(reponse), statut == 201);
    }

    @Override
    public Reservation consulterReservation(String reference) {
        ResponseEntity<ReservationAgence> reponse = appeler(() -> client.get()
                .uri("/api/v1/reservations/{reference}", reference)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .toEntity(ReservationAgence.class));
        verifier(reponse, 200);
        return versDomaine(reponse);
    }

    @Override
    public Reservation modifierReservation(String reference, String version, String nomClient,
                                           LocalDate arrivee, LocalDate depart) {
        ResponseEntity<ReservationAgence> reponse = appeler(() -> client.patch()
                .uri("/api/v1/reservations/{reference}", reference)
                .headers(h -> {
                    if (version != null) {
                        h.setIfMatch(version);   // la version lue : un état périmé sera refusé (412)
                    }
                })
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(new ModificationAgence(nomClient, arrivee, depart))
                .retrieve()
                .toEntity(ReservationAgence.class));
        verifier(reponse, 200);
        return versDomaine(reponse);
    }

    @Override
    public void annulerReservation(String reference) {
        ResponseEntity<Void> reponse = appeler(() -> client.delete()
                .uri("/api/v1/reservations/{reference}", reference)
                .retrieve()
                .toBodilessEntity());
        if (reponse.getStatusCode().value() != 204) {
            throw new AgenceEnPanne(nom, "statut inattendu " + reponse.getStatusCode().value() + " à une annulation");
        }
    }

    /** Le corps et l'ETag : la version vit dans l'en-tête, pas dans la représentation. */
    private Reservation versDomaine(ResponseEntity<ReservationAgence> reponse) {
        ReservationAgence r = reponse.getBody();
        return new Reservation(r.reference(), nom, r.offreId(), r.hotel(), r.client(),
                r.arrivee(), r.depart(), r.statut(), reponse.getHeaders().getETag());
    }

    /** Lit le code et l'en-tête Content-Type, pas seulement le corps. */
    private <T> T verifier(ResponseEntity<T> reponse, int attendu) {
        int statut = reponse.getStatusCode().value();
        if (statut != attendu) {
            throw new AgenceEnPanne(nom, "statut inattendu " + statut);
        }
        MediaType type = reponse.getHeaders().getContentType();
        if (type == null || !MediaType.APPLICATION_JSON.isCompatibleWith(type)) {
            throw new AgenceEnPanne(nom, "réponse en " + type + " au lieu de JSON");
        }
        if (reponse.getBody() == null) {
            throw new AgenceEnPanne(nom, "réponse sans corps");
        }
        return reponse.getBody();
    }

    /** Exécute un appel et traduit TOUT échec HTTP ou réseau dans le vocabulaire du comparateur. */
    private <T> T appeler(Supplier<T> appel) {
        try {
            return appel.get();
        } catch (RestClientResponseException e) {
            int statut = e.getStatusCode().value();
            if (e.getStatusCode().is5xxServerError()) {
                // 502/504 : l'agence elle-même dit que ses hôtels sont en panne ; 500 : elle a planté.
                throw new AgenceEnPanne(nom, "a répondu " + statut + " (" + detail(e) + ")");
            }
            throw new RefusAgence(nom, statut, detail(e));
        } catch (ResourceAccessException e) {
            Throwable cause = e.getMostSpecificCause();
            // HttpConnectTimeoutException hérite de HttpTimeoutException, mais c'est une connexion impossible.
            if (cause instanceof HttpConnectTimeoutException) {
                throw new AgenceInjoignable(nom, cause);
            }
            if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException) {
                throw new AgenceTropLente(nom, delai, cause);
            }
            throw new AgenceInjoignable(nom, e.getCause() != null ? e.getCause() : e);
        } catch (RestClientException e) {
            // L'agence a répondu 2xx, mais avec un corps que le comparateur ne sait pas lire.
            throw new AgenceEnPanne(nom, "réponse illisible");
        }
    }

    /** Le champ « detail » du problem+json (RFC 9457) de l'agence, s'il est lisible. */
    private static String detail(RestClientResponseException e) {
        try {
            ProblemDetail p = e.getResponseBodyAs(ProblemDetail.class);
            if (p != null && p.getDetail() != null) {
                return p.getDetail();
            }
        } catch (RuntimeException corpsNonProblemJson) {
            // on garde le texte du statut
        }
        return e.getStatusText();
    }

    private Offre versDomaine(OffreAgence o) {
        return new Offre(o.id(), nom, o.hotelId(), o.ville(), o.dateArrivee(), o.dateDepart(),
                o.nbrPersonne(), o.nbrEtoiles(), o.prix());
    }

    // Le JSON tel que l'AGENCE le renvoie. Copie propre au comparateur : aucun code partagé.
    record PageAgence(List<OffreAgence> elements, long total, List<IncidentAgenceJson> incidents) {
    }

    record OffreAgence(String id, String hotelId, String ville, LocalDate dateArrivee, LocalDate dateDepart,
                       int nbrPersonne, int nbrEtoiles, BigDecimal prix) {
    }

    record IncidentAgenceJson(String hotel, String cause) {
    }

    record DemandeAgence(String offreId, String client, LocalDate arrivee, LocalDate depart) {
    }

    record ModificationAgence(String client, LocalDate arrivee, LocalDate depart) {
    }

    record ReservationAgence(String reference, String offreId, String hotel, String client,
                             LocalDate arrivee, LocalDate depart, String statut) {
    }
}
