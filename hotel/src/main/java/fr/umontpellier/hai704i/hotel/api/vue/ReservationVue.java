package fr.umontpellier.hai704i.hotel.api.vue;

import java.time.LocalDate;

import fr.umontpellier.hai704i.hotel.domaine.Reservation;

public record ReservationVue(String reference,
                             String offreId,
                             String client,
                             LocalDate arrivee,
                             LocalDate depart,
                             String statut,
                             String self,
                             String offre) {

    public static ReservationVue depuis(Reservation r, String base) {
        return new ReservationVue(r.reference(), r.offreId(), r.client(), r.arrivee(), r.depart(),
                r.statut().name(),
                base + "/api/v1/reservations/" + r.reference(),
                base + "/api/v1/offres/" + r.offreId());
    }
}