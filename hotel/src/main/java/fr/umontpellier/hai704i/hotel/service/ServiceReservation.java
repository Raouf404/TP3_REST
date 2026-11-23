package fr.umontpellier.hai704i.hotel.service;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import fr.umontpellier.hai704i.hotel.domaine.ResultatReservation;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.*;
import org.springframework.stereotype.Service;

import fr.umontpellier.hai704i.hotel.depot.ReservationDepot;
import fr.umontpellier.hai704i.hotel.domaine.Offre;
import fr.umontpellier.hai704i.hotel.domaine.Reservation;
import fr.umontpellier.hai704i.hotel.domaine.StatutReservation;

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
     * Crée une réservation pour le compte d'une agence.
     * 422 dates incohérentes ou hors période, 404 offre inconnue, 409 chambre déjà prise.
     */
    public synchronized ResultatReservation reserver(String agence, String cleIdempotence,
                                                     String offreId, String client,
                                                     LocalDate arrivee, LocalDate depart) {
        // 1. Réessai ? On le reconnaît AVANT toute autre vérification.
        if (cleIdempotence != null && !cleIdempotence.isBlank()) {
            Optional<Reservation> dejaFaite = depot.parCle(agence, cleIdempotence);
            if (dejaFaite.isPresent()) {
                return new ResultatReservation(dejaFaite.get(), false);   // rien n'est créé
            }
        }

        // 2. Nouvelle demande : les vérifications habituelles.
        if (!arrivee.isBefore(depart)) {
            throw new DemandeInvalide("La date de départ doit être après la date d'arrivée");
        }

        Offre offre = offres.consulter(offreId);

        if (arrivee.isBefore(offre.dateArrivee()) || depart.isAfter(offre.dateDepart())) {
            throw new DemandeInvalide("L'offre " + offreId + " n'est proposée que du "
                    + offre.dateArrivee() + " au " + offre.dateDepart());
        }

        boolean dejaPrise = depot.pourOffre(offreId).stream()
                .anyMatch(r -> r.estConfirmee() && r.chevauche(arrivee, depart));
        if (dejaPrise) {
            throw new OffreDejaReservee(offreId);
        }

        // 3. Création, en mémorisant la clé.
        String reference = "R-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String cle = (cleIdempotence == null || cleIdempotence.isBlank()) ? null : cleIdempotence;
        Reservation r = depot.enregistrer(new Reservation(reference, offreId, client, arrivee, depart,
                agence, cle, 1, StatutReservation.CONFIRMEE));
        return new ResultatReservation(r, true);
    }

    /** 404 si la référence n'existe pas, 403 si elle appartient à une autre agence. */
    public Reservation consulter(String agence, String reference) {
        Reservation r = depot.parReference(reference)
                .orElseThrow(() -> new Introuvable("aucune réservation de référence " + reference));
        if (!r.agence().equals(agence)) {
            throw new AccesRefuse(reference);
        }
        return r;
    }
    /**
     * Modifie une réservation à condition que le client parte de la version courante.
     * 404/403 comme consulter ; 428 sans version ; 412 version dépassée ; 409 si annulée ;
     * 422 dates incohérentes ou hors période ; 409 si les nouvelles dates sont prises.
     * Les champs à null gardent leur valeur.
     */
    public synchronized Reservation modifier(String agence, String reference, Integer versionAttendue,
                                             String client, LocalDate arrivee, LocalDate depart) {
        Reservation r = consulter(agence, reference);

        if (versionAttendue == null) {
            throw new VersionManquante();
        }
        if (versionAttendue != r.version()) {
            throw new VersionPerimee(r.version());
        }
        if (!r.estConfirmee()) {
            throw new ReservationAnnulee(reference);
        }

        String nouveauClient = client != null ? client : r.client();
        LocalDate nouvelleArrivee = arrivee != null ? arrivee : r.arrivee();
        LocalDate nouveauDepart = depart != null ? depart : r.depart();

        if (!nouvelleArrivee.isBefore(nouveauDepart)) {
            throw new DemandeInvalide("La date de départ doit être après la date d'arrivée");
        }
        Offre offre = offres.consulter(r.offreId());
        if (nouvelleArrivee.isBefore(offre.dateArrivee()) || nouveauDepart.isAfter(offre.dateDepart())) {
            throw new DemandeInvalide("L'offre " + r.offreId() + " n'est proposée que du "
                    + offre.dateArrivee() + " au " + offre.dateDepart());
        }
        // On ignore la réservation elle-même : elle ne peut pas être en conflit avec ses propres dates.
        boolean dejaPrise = depot.pourOffre(r.offreId()).stream()
                .filter(autre -> !autre.reference().equals(reference))
                .anyMatch(autre -> autre.estConfirmee() && autre.chevauche(nouvelleArrivee, nouveauDepart));
        if (dejaPrise) {
            throw new OffreDejaReservee(r.offreId());
        }

        return depot.enregistrer(r.modifiee(nouveauClient, nouvelleArrivee, nouveauDepart));
    }
    /**
     * Annule une réservation. 404 si elle n'existe pas, 403 si elle est à une autre agence.
     * Idempotent : annuler une réservation déjà annulée ne change rien.
     */
    public synchronized Reservation annuler(String agence, String reference) {
        Reservation r = consulter(agence, reference);
        if (!r.estConfirmee()) {
            return r;   // déjà annulée : rien à faire, l'état reste le même
        }
        return depot.enregistrer(r.annulee());
    }
}