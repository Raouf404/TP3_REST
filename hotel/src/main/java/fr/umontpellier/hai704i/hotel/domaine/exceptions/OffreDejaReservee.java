package fr.umontpellier.hai704i.hotel.domaine.exceptions;

public class OffreDejaReservee extends RuntimeException {
    public OffreDejaReservee(String offreId) {
        super("L'offre " + offreId + " est déjà réservée sur cette période");
    }
}
