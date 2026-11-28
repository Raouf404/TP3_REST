package fr.umontpellier.hai704i.hotel.depot.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

/** Accès Spring Data à la table OFFRE ; seul OffreDepotJpa s'en sert. */
public interface OffreTable extends JpaRepository<OffreEntite, String> {
}
