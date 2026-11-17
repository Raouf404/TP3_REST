package fr.umontpellier.hai704i.hotel.api;

import java.net.URI;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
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
    public ResponseEntity<ReservationVue> reserver(@Valid @RequestBody DemandeReservation d) {
        Reservation r = service.reserver(d.offreId(), d.client(), d.arrivee(), d.depart());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{reference}")
                .buildAndExpand(r.reference())
                .toUri();
        return ResponseEntity.created(location).body(ReservationVue.depuis(r, base()));
    }

    /** GET /api/v1/reservations/{reference} : 200, ou 404 via Introuvable. */
    @GetMapping("/{reference}")
    public ReservationVue consulter(@PathVariable String reference) {
        return ReservationVue.depuis(service.consulter(reference), base());
    }
}