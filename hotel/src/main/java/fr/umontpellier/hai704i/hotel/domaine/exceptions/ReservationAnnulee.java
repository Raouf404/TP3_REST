package fr.umontpellier.hai704i.hotel.domaine.exceptions;

/** La réservation est annulée : son état interdit toute modification. */
public class ReservationAnnulee extends RuntimeException {
    public ReservationAnnulee(String reference) {
        super("La réservation " + reference + " est annulée et ne peut plus être modifiée");
    }
}