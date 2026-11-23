package fr.umontpellier.hai704i.agence.api.vue;

import java.time.LocalDate;

import fr.umontpellier.hai704i.agence.domaine.Reservation;

/** Une réservation telle que l'agence la publie. L'adresse est celle de l'AGENCE, pas de l'hôtel. */
public record ReservationVue(String reference, String offreId, String hotel, String client,
                             LocalDate arrivee, LocalDate depart, String statut, String self) {

    public static ReservationVue depuis(Reservation r, String base) {
        return new ReservationVue(r.reference(), r.offreId(), r.hotel(), r.client(),
                r.arrivee(), r.depart(), r.statut(), base + "/api/v1/reservations/" + r.reference());
    }
}
