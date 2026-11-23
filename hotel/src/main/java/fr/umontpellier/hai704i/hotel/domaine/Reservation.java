package fr.umontpellier.hai704i.hotel.domaine;

import java.time.LocalDate;

/** Une réservation : le séjour d'un client dans une offre. Type du métier, sans Spring. */
public record Reservation(String reference,
                          String offreId,
                          String client,
                          LocalDate arrivee,
                          LocalDate depart,
                          String agence,           // l'agence qui l'a créée
                          String cleIdempotence,   // pour reconnaître un réessai
                          int version,             // 1, puis +1 à chaque modification
                          StatutReservation statut) {

    /** Deux séjours se chevauchent si chacun commence avant la fin de l'autre. */
    public boolean chevauche(LocalDate autreArrivee, LocalDate autreDepart) {
        return arrivee.isBefore(autreDepart) && autreArrivee.isBefore(depart);
    }

    /** Seule une réservation confirmée occupe la chambre. */
    public boolean estConfirmee() {
        return statut == StatutReservation.CONFIRMEE;
    }
    /** Une nouvelle valeur avec les champs modifiés et la version suivante. Le record reste immuable. */
    public Reservation modifiee(String nouveauClient, LocalDate nouvelleArrivee, LocalDate nouveauDepart) {
        return new Reservation(reference, offreId, nouveauClient, nouvelleArrivee, nouveauDepart,
                agence, cleIdempotence, version + 1, statut);
    }
    /** La même réservation, annulée, avec la version suivante. */
    public Reservation annulee() {
        return new Reservation(reference, offreId, client, arrivee, depart,
                agence, cleIdempotence, version + 1, StatutReservation.ANNULEE);
    }

}