package fr.umontpellier.hai704i.agence.api;

import java.net.URI;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import fr.umontpellier.hai704i.agence.api.vue.DemandeReservation;
import fr.umontpellier.hai704i.agence.api.vue.ModificationReservation;
import fr.umontpellier.hai704i.agence.api.vue.ReservationVue;
import fr.umontpellier.hai704i.agence.domaine.Reservation;
import fr.umontpellier.hai704i.agence.domaine.ResultatReservation;
import fr.umontpellier.hai704i.agence.service.ServiceAgence;
import jakarta.validation.Valid;

/** L'agence, serveur pour son client : elle relaie les réservations à l'hôtel. */
@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationsController {

    private final ServiceAgence service;

    ReservationsController(ServiceAgence service) {
        this.service = service;
    }

    private static String base() {
        return ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
    }

    /**
     * POST /api/v1/reservations : relaie à l'hôtel avec la MÊME Idempotency-Key.
     * Reflète ce que l'hôtel a fait : 201 + Location s'il a créé, 200 s'il a reconnu un réessai.
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReservationVue> reserver(
            @RequestHeader(name = "Idempotency-Key", required = false) String cle,
            @Valid @RequestBody DemandeReservation d) {
        ResultatReservation resultat = service.reserver(d.offreId(), d.client(), d.arrivee(), d.depart(), cle);
        ReservationVue vue = ReservationVue.depuis(resultat.reservation(), base());
        URI adresse = URI.create(vue.self());
        String etag = resultat.reservation().version();
        if (resultat.creee()) {
            return ResponseEntity.created(adresse).eTag(etag).body(vue);
        }
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_LOCATION, adresse.toString()).eTag(etag).body(vue);
    }

    /** GET /api/v1/reservations/{reference} : l'adresse annoncée par Location se relit, avec son ETag. */
    @GetMapping("/{reference}")
    public ResponseEntity<ReservationVue> consulter(@PathVariable String reference) {
        return avecEtag(service.consulterReservation(reference));
    }

    /**
     * PATCH /api/v1/reservations/{reference} : If-Match est relayé tel quel à l'hôtel.
     * 428 sans If-Match, 412 s'il est périmé : ce sont les refus de l'hôtel, relayés avec leur code.
     */
    @PatchMapping(value = "/{reference}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReservationVue> modifier(
            @PathVariable String reference,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody ModificationReservation m) {
        return avecEtag(service.modifierReservation(reference, ifMatch, m.client(), m.arrivee(), m.depart()));
    }

    /** DELETE /api/v1/reservations/{reference} : annule ; 204 aussi si elle l'était déjà (idempotent). */
    @DeleteMapping("/{reference}")
    public ResponseEntity<Void> annuler(@PathVariable String reference) {
        service.annulerReservation(reference);
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<ReservationVue> avecEtag(Reservation r) {
        return ResponseEntity.ok().eTag(r.version()).body(ReservationVue.depuis(r, base()));
    }
}
