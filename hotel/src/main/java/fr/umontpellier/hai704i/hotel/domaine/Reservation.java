package fr.umontpellier.hai704i.hotel.domaine;

import java.time.LocalDate;

/** Une réservation : le séjour d'un client dans une offre. Type du métier, sans Spring. */
public record Reservation(String reference,
                          String offreId,
                          String client,
                          LocalDate arrivee,
                          LocalDate depart) {

    /**
     * Deux séjours se chevauchent si chacun commence avant la fin de l'autre.
     * Le jour du départ de l'un peut être le jour d'arrivée de l'autre.
     */
    public boolean chevauche(LocalDate autreArrivee, LocalDate autreDepart) {
        return arrivee.isBefore(autreDepart) && autreArrivee.isBefore(depart);
    }
}