package fr.umontpellier.hai704i.hotel.depot.memoire;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import fr.umontpellier.hai704i.hotel.depot.ReservationDepot;
import fr.umontpellier.hai704i.hotel.domaine.Reservation;

/** Réalisation en mémoire : les réservations sont perdues à l'arrêt. Profil « memoire » seulement. */
@Repository
@Profile("memoire")
public class ReservationDepotMemoire implements ReservationDepot {

    private final Map<String, Reservation> reservations = new ConcurrentHashMap<>();

    @Override
    public Optional<Reservation> parReference(String reference) {
        return Optional.ofNullable(reservations.get(reference));
    }

    @Override
    public List<Reservation> pourOffre(String offreId) {
        return reservations.values().stream()
                .filter(r -> r.offreId().equals(offreId))
                .toList();
    }

    @Override
    public Reservation enregistrer(Reservation reservation) {
        reservations.put(reservation.reference(), reservation);
        return reservation;
    }
    @Override
    public Optional<Reservation> parCle(String agence, String cleIdempotence){
        return reservations.values().stream()
            .filter(r -> agence.equals(r.agence()) && cleIdempotence.equals(r.cleIdempotence()))
            .findFirst();}
}