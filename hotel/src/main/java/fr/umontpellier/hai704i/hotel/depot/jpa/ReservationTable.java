package fr.umontpellier.hai704i.hotel.depot.jpa;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/** Accès Spring Data à la table RESERVATION ; seul ReservationDepotJpa s'en sert. */
public interface ReservationTable extends JpaRepository<ReservationEntite, String> {

    List<ReservationEntite> findByOffreId(String offreId);

    Optional<ReservationEntite> findByAgenceAndCleIdempotence(String agence, String cleIdempotence);
}
