package fr.umontpellier.hai704i.hotel.domaine.exceptions;

/** L'agence est identifiée, mais la réservation appartient à une autre agence. */
public class AccesRefuse extends RuntimeException {
    public AccesRefuse(String reference) {
        super("La réservation " + reference + " appartient à une autre agence");
    }
}