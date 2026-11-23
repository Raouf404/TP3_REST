package fr.umontpellier.hai704i.hotel.domaine;

/**
 * Ce que rend une demande de réservation : la réservation, et si elle vient d'être créée.
 * creee = false quand la demande était un réessai (même clé d'idempotence) : rien n'a été créé.
 */
public record ResultatReservation(Reservation reservation, boolean creee) {
}