package fr.umontpellier.hai704i.hotel.service;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.stereotype.Service;

import fr.umontpellier.hai704i.hotel.depot.ReservationDepot;
import fr.umontpellier.hai704i.hotel.domaine.Offre;
import fr.umontpellier.hai704i.hotel.domaine.Reservation;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.DemandeInvalide;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.Introuvable;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.OffreDejaReservee;

/** Règles métier des réservations. Ne connaît ni HTTP ni codes de statut. */
@Service
public class ServiceReservation {

    private final ServiceOffre offres;
    private final ReservationDepot depot;

    ServiceReservation(ServiceOffre offres, ReservationDepot depot) {
        this.offres = offres;
        this.depot = depot;
    }

    /**
     * Crée une réservation.
     * DemandeInvalide (422) si les dates sont incohérentes ou hors de la période de l'offre,
     * Introuvable (404) si l'offre n'existe pas, OffreDejaReservee (409) si la chambre est prise.
     * synchronized : deux demandes simultanées sur la même chambre passent l'une après l'autre.
     */
    public synchronized Reservation reserver(String offreId, String client,
                                             LocalDate arrivee, LocalDate depart) {
        if (!arrivee.isBefore(depart)) {
            throw new DemandeInvalide("La date de départ doit être après la date d'arrivée");
        }

        Offre offre = offres.consulter(offreId);

        if (arrivee.isBefore(offre.dateArrivee()) || depart.isAfter(offre.dateDepart())) {
            throw new DemandeInvalide("L'offre " + offreId + " n'est proposée que du "
                    + offre.dateArrivee() + " au " + offre.dateDepart());
        }

        boolean dejaPrise = depot.pourOffre(offreId).stream()
                .anyMatch(r -> r.chevauche(arrivee, depart));
        if (dejaPrise) {
            throw new OffreDejaReservee(offreId);
        }

        String reference = "R-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return depot.enregistrer(new Reservation(reference, offreId, client, arrivee, depart));
    }

    public Reservation consulter(String reference) {
        return depot.parReference(reference)
                .orElseThrow(() -> new Introuvable("aucune réservation de référence " + reference));
    }
}