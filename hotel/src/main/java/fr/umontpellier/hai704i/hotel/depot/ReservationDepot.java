package fr.umontpellier.hai704i.hotel.depot;

import java.util.List;
import java.util.Optional;

import fr.umontpellier.hai704i.hotel.domaine.Reservation;

/** Frontière entre le métier et le stockage des réservations. */
public interface ReservationDepot {

    Optional<Reservation> parReference(String reference);

    List<Reservation> pourOffre(String offreId);

    Reservation enregistrer(Reservation reservation);
    Optional<Reservation> parCle(String agence, String cleIdempotence);
}