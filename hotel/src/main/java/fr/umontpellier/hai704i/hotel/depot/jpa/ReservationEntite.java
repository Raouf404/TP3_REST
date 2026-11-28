package fr.umontpellier.hai704i.hotel.depot.jpa;

import java.time.LocalDate;

import fr.umontpellier.hai704i.hotel.domaine.Reservation;
import fr.umontpellier.hai704i.hotel.domaine.StatutReservation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Ligne de la table RESERVATION. La version est celle du métier (l'ETag), pas un @Version JPA :
 * c'est le service qui décide quand elle change. La contrainte d'unicité garantit en base
 * qu'une même clé d'idempotence ne crée jamais deux réservations pour une agence.
 */
@Entity
@Table(name = "reservation",
        uniqueConstraints = @UniqueConstraint(columnNames = {"agence", "cleIdempotence"}),
        indexes = @Index(columnList = "offreId"))
class ReservationEntite {

    @Id
    private String reference;
    @Column(nullable = false)
    private String offreId;
    @Column(nullable = false)
    private String client;
    @Column(nullable = false)
    private LocalDate arrivee;
    @Column(nullable = false)
    private LocalDate depart;
    @Column(nullable = false)
    private String agence;
    private String cleIdempotence;
    private int version;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutReservation statut;

    protected ReservationEntite() {   // pour JPA
    }

    static ReservationEntite depuis(Reservation r) {
        ReservationEntite e = new ReservationEntite();
        e.reference = r.reference();
        e.offreId = r.offreId();
        e.client = r.client();
        e.arrivee = r.arrivee();
        e.depart = r.depart();
        e.agence = r.agence();
        e.cleIdempotence = r.cleIdempotence();
        e.version = r.version();
        e.statut = r.statut();
        return e;
    }

    Reservation versDomaine() {
        return new Reservation(reference, offreId, client, arrivee, depart, agence, cleIdempotence, version, statut);
    }
}
