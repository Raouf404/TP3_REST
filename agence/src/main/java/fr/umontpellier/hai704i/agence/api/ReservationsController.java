package fr.umontpellier.hai704i.agence.api;

import java.net.URI;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import fr.umontpellier.hai704i.agence.api.vue.DemandeReservation;
import fr.umontpellier.hai704i.agence.api.vue.ReservationVue;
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
        if (resultat.creee()) {
            return ResponseEntity.created(adresse).body(vue);
        }
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_LOCATION, adresse.toString()).body(vue);
    }

    /** GET /api/v1/reservations/{reference} : l'adresse annoncée par Location se relit. */
    @GetMapping("/{reference}")
    public ReservationVue consulter(@PathVariable String reference) {
        return ReservationVue.depuis(service.consulterReservation(reference), base());
    }
}
