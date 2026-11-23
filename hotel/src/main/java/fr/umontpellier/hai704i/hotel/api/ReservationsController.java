package fr.umontpellier.hai704i.hotel.api;

import java.net.URI;

import fr.umontpellier.hai704i.hotel.api.vue.ModificationReservation;
import fr.umontpellier.hai704i.hotel.domaine.ResultatReservation;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import fr.umontpellier.hai704i.hotel.api.vue.DemandeReservation;
import fr.umontpellier.hai704i.hotel.api.vue.ReservationVue;
import fr.umontpellier.hai704i.hotel.domaine.Reservation;
import fr.umontpellier.hai704i.hotel.service.ServiceReservation;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationsController {

    private final ServiceReservation service;

    ReservationsController(ServiceReservation service) {
        this.service = service;
    }

    private static String base() {
        return ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
    }

    /**
     * POST /api/v1/reservations
     * consumes JSON : un autre Content-Type donne 415.
     * @Valid : une valeur invalide donne 422 ; un JSON illisible donne 400.
     * Succès : 201 Created + Location.
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReservationVue> reserver(
            @RequestAttribute(AuthentificationAgence.AGENCE) String agence,
            @RequestHeader(name = "Idempotency-Key", required = false) String cle,
            @Valid @RequestBody DemandeReservation d) {

        ResultatReservation resultat = service.reserver(agence, cle,
                d.offreId(), d.client(), d.arrivee(), d.depart());
        Reservation r = resultat.reservation();
        URI adresse = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/reservations/{reference}")
                .buildAndExpand(r.reference())
                .toUri();
        ReservationVue vue = ReservationVue.depuis(r, base());

        if (resultat.creee()) {
            return ResponseEntity.created(adresse).eTag(etag(r)).body(vue);                       // 201 + Location
        }
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_LOCATION, adresse.toString()).eTag(etag(r)).body(vue); // 200
    }

    @GetMapping("/{reference}")
    public ResponseEntity<ReservationVue> consulter(
            @RequestAttribute(AuthentificationAgence.AGENCE) String agence,
            @PathVariable String reference) {
        Reservation r = service.consulter(agence, reference);
        return ResponseEntity.ok().eTag(etag(r)).body(ReservationVue.depuis(r, base()));
    }
    /** La version de la réservation, écrite comme un ETag : "v1", "v2"... */
    private static String etag(Reservation r) {
        return "\"v" + r.version() + "\"";
    }

    /**
     * PATCH /api/v1/reservations/{reference}
     * Exige If-Match avec l'ETag lu : 428 s'il manque, 412 s'il est dépassé.
     * Succès : 200 et le nouvel ETag.
     */
    @PatchMapping(value = "/{reference}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReservationVue> modifier(
            @RequestAttribute(AuthentificationAgence.AGENCE) String agence,
            @PathVariable String reference,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody ModificationReservation m) {
        Reservation r = service.modifier(agence, reference, version(ifMatch),
                m.client(), m.arrivee(), m.depart());
        return ResponseEntity.ok().eTag(etag(r)).body(ReservationVue.depuis(r, base()));
    }

    /**
     * Traduit l'en-tête If-Match en numéro de version pour le service :
     * absent → null (le service répondra 428) ; "v3" → 3 ; illisible → -1 (aucune version, donc 412).
     */
    private static Integer version(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank()) {
            return null;
        }
        String valeur = ifMatch.trim().replace("W/", "").replace("\"", "");
        try {
            return valeur.startsWith("v") ? Integer.valueOf(valeur.substring(1)) : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * DELETE /api/v1/reservations/{reference} : annule.
     * 204 que la réservation soit annulée maintenant ou l'ait déjà été : l'effet est le même.
     * 404 si elle n'a jamais existé, 403 si elle est à une autre agence.
     */
    @DeleteMapping("/{reference}")
    public ResponseEntity<Void> annuler(
            @RequestAttribute(AuthentificationAgence.AGENCE) String agence,
            @PathVariable String reference) {
        service.annuler(agence, reference);
        return ResponseEntity.noContent().build();
    }
}