package fr.umontpellier.hai704i.hotel.depot.jpa;

import java.util.List;
import java.util.Optional;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import fr.umontpellier.hai704i.hotel.depot.ReservationDepot;
import fr.umontpellier.hai704i.hotel.domaine.Reservation;

/** Réalisation JPA/H2 de ReservationDepot : les réservations survivent au redémarrage. */
@Repository
@Profile("!memoire")
public class ReservationDepotJpa implements ReservationDepot {


    private final ReservationTable table;

    ReservationDepotJpa(ReservationTable table) {
        this.table = table;
    }

    @Override
    public Optional<Reservation> parReference(String reference) {
        return table.findById(reference).map(ReservationEntite::versDomaine);
    }

    @Override
    public List<Reservation> pourOffre(String offreId) {
        return table.findByOffreId(offreId).stream().map(ReservationEntite::versDomaine).toList();
    }

    @Override
    public Reservation enregistrer(Reservation reservation) {
        return table.save(ReservationEntite.depuis(reservation)).versDomaine();
    }

    @Override
    public Optional<Reservation> parCle(String agence, String cleIdempotence) {
        return table.findByAgenceAndCleIdempotence(agence, cleIdempotence).map(ReservationEntite::versDomaine);
    }
}
