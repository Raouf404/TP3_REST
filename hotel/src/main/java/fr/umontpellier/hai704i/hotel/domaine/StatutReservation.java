package fr.umontpellier.hai704i.hotel.domaine;

/** Une réservation est active, ou annulée (elle ne bloque alors plus la chambre). */
public enum StatutReservation {
    CONFIRMEE,
    ANNULEE
}