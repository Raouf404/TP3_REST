package fr.umontpellier.hai704i.agence.client;

import java.math.BigDecimal;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import fr.umontpellier.hai704i.agence.domaine.Hotel;
import fr.umontpellier.hai704i.agence.domaine.Offre;
import fr.umontpellier.hai704i.agence.domaine.Reservation;
import fr.umontpellier.hai704i.agence.domaine.ResultatReservation;
import fr.umontpellier.hai704i.agence.domaine.exceptions.HotelEnPanne;
import fr.umontpellier.hai704i.agence.domaine.exceptions.HotelInjoignable;
import fr.umontpellier.hai704i.agence.domaine.exceptions.HotelTropLent;
import fr.umontpellier.hai704i.agence.domaine.exceptions.RefusHotel;

/**
 * Seule classe de l'agence qui parle HTTP à un hôtel. Aucune exception de Spring ne la quitte :
 * l'appelant ne voit que RefusHotel (l'hôtel a décidé) ou un IncidentHotel (l'hôtel n'a pas répondu).
 */
public class ClientHotel implements Hotel {

    private final String nom;
    private final Duration delai;
    private final String secret;
    private final RestClient client;

    public ClientHotel(RestClient.Builder builder, String nom, String url, Duration delai, String secret) {
        this.nom = nom;
        this.delai = delai;
        this.secret = secret;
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
    public List<Offre> rechercher(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {
        ResponseEntity<PageHotel> reponse = appeler(() -> client.get()
                .uri(u -> u.path("/api/v1/offres")
                        .queryParamIfPresent("ville", Optional.ofNullable(ville))
                        .queryParamIfPresent("arrivee", Optional.ofNullable(arrivee))
                        .queryParamIfPresent("depart", Optional.ofNullable(depart))
                        .queryParamIfPresent("personnes", Optional.ofNullable(personnes))
                        .build())
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .toEntity(PageHotel.class));
        return verifier(reponse).elements().stream().map(this::versDomaine).toList();
    }

    @Override
    public Optional<Offre> consulter(String id) {
        try {
            ResponseEntity<OffreHotel> reponse = appeler(() -> client.get()
                    .uri("/api/v1/offres/{id}", id)
                    .accept(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .toEntity(OffreHotel.class));
            return Optional.of(versDomaine(verifier(reponse)));
        } catch (RefusHotel e) {
            if (e.statut() == HttpStatus.NOT_FOUND.value()) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @Override
    public ResultatReservation reserver(String offreId, String nomClient, LocalDate arrivee, LocalDate depart,
                                        String cleIdempotence) {
        ResponseEntity<ReservationHotel> reponse = appeler(() -> client.post()
                .uri("/api/v1/reservations")
                .headers(h -> {
                    h.setBearerAuth(secret);                              // Authorization: Bearer <secret>
                    if (cleIdempotence != null && !cleIdempotence.isBlank()) {
                        h.set("Idempotency-Key", cleIdempotence);         // transmise TELLE QUELLE
                    }
                })
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(new DemandeHotel(offreId, nomClient, arrivee, depart))
                .retrieve()
                .toEntity(ReservationHotel.class));

        int statut = reponse.getStatusCode().value();
        if ((statut != 201 && statut != 200) || reponse.getBody() == null) {
            throw new HotelEnPanne(nom, "réponse inattendue " + statut + " à une réservation");
        }
        // 201 : l'hôtel a créé. 200 : il a reconnu un réessai et rend la réservation existante.
        return new ResultatReservation(versDomaine(reponse), statut == 201);
    }

    @Override
    public Reservation consulterReservation(String reference) {
        ResponseEntity<ReservationHotel> reponse = appeler(() -> client.get()
                .uri("/api/v1/reservations/{reference}", reference)
                .headers(h -> h.setBearerAuth(secret))
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .toEntity(ReservationHotel.class));
        verifier(reponse);
        return versDomaine(reponse);
    }

    @Override
    public Reservation modifierReservation(String reference, String version, String nomClient,
                                           LocalDate arrivee, LocalDate depart) {
        ResponseEntity<ReservationHotel> reponse = appeler(() -> client.patch()
                .uri("/api/v1/reservations/{reference}", reference)
                .headers(h -> {
                    h.setBearerAuth(secret);
                    if (version != null && !version.isBlank()) {
                        h.setIfMatch(version);   // sans condition, l'hôtel répondra 428 : on ne l'invente pas
                    }
                })
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(new ModificationHotel(nomClient, arrivee, depart))
                .retrieve()
                .toEntity(ReservationHotel.class));
        verifier(reponse);
        return versDomaine(reponse);
    }

    @Override
    public void annulerReservation(String reference) {
        ResponseEntity<Void> reponse = appeler(() -> client.delete()
                .uri("/api/v1/reservations/{reference}", reference)
                .headers(h -> h.setBearerAuth(secret))
                .retrieve()
                .toBodilessEntity());
        if (reponse.getStatusCode().value() != HttpStatus.NO_CONTENT.value()) {
            throw new HotelEnPanne(nom, "statut inattendu " + reponse.getStatusCode().value() + " à une annulation");
        }
    }

    private <T> T verifier(ResponseEntity<T> reponse) {
        if (reponse.getStatusCode().value() != HttpStatus.OK.value()) {
            throw new HotelEnPanne(nom, "statut inattendu " + reponse.getStatusCode().value());
        }
        MediaType type = reponse.getHeaders().getContentType();
        if (type == null || !MediaType.APPLICATION_JSON.isCompatibleWith(type)) {
            throw new HotelEnPanne(nom, "réponse en " + type + " au lieu de JSON");
        }
        if (reponse.getBody() == null) {
            throw new HotelEnPanne(nom, "réponse sans corps");
        }
        return reponse.getBody();
    }

    private <T> T appeler(Supplier<T> appel) {
        try {
            return appel.get();
        } catch (RestClientResponseException e) {
            int statut = e.getStatusCode().value();
            if (statut == 401) {
                // L'hôtel refuse le secret de l'agence : c'est l'agence qui est mal configurée,
                // pas son client qui doit s'authentifier. On ne relaie pas ce code : ce sera un 502.
                throw new HotelEnPanne(nom, "identifiants de l'agence refusés (" + statut + ")");
            }
            // 403 n'est pas une panne : l'agence est reconnue, mais la réservation est à une autre agence.
            if (e.getStatusCode().is5xxServerError()) {
                throw new HotelEnPanne(nom, "a répondu " + statut + " (" + detail(e) + ")");
            }
            throw new RefusHotel(nom, statut, detail(e));
        } catch (ResourceAccessException e) {
            Throwable cause = e.getMostSpecificCause();
            // HttpConnectTimeoutException hérite de HttpTimeoutException, mais c'est une connexion impossible.
            if (cause instanceof HttpConnectTimeoutException) {
                throw new HotelInjoignable(nom, cause);
            }
            if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException) {
                throw new HotelTropLent(nom, delai, cause);
            }
            throw new HotelInjoignable(nom, e.getCause() != null ? e.getCause() : e);
        }
    }

    private static String detail(RestClientResponseException e) {
        try {
            ProblemDetail p = e.getResponseBodyAs(ProblemDetail.class);
            if (p != null && p.getDetail() != null) {
                return p.getDetail();
            }
        } catch (RuntimeException corpsNonProblemJson) {
        }
        return e.getStatusText();
    }

    private Offre versDomaine(OffreHotel o) {
        return new Offre(o.id(), nom, o.ville(), o.dateArrivee(), o.dateDepart(),
                o.nbrPersonne(), o.nbrEtoiles(), o.prix(), o.photo());
    }

    /** Le corps et l'ETag : la version vit dans l'en-tête, pas dans la représentation. */
    private Reservation versDomaine(ResponseEntity<ReservationHotel> reponse) {
        ReservationHotel r = reponse.getBody();
        return new Reservation(r.reference(), r.offreId(), nom, r.client(), r.arrivee(), r.depart(), r.statut(),
                reponse.getHeaders().getETag());
    }

    record DemandeHotel(String offreId, String client, LocalDate arrivee, LocalDate depart) {
    }

    record ModificationHotel(String client, LocalDate arrivee, LocalDate depart) {
    }

    record ReservationHotel(String reference, String offreId, String client,
                            LocalDate arrivee, LocalDate depart, String statut) {
    }

    record PageHotel(List<OffreHotel> elements, long total) {
    }

    record OffreHotel(String id, String ville, LocalDate dateArrivee, LocalDate dateDepart,
                      int nbrPersonne, int nbrEtoiles, BigDecimal prix, String photo) {
    }
}
