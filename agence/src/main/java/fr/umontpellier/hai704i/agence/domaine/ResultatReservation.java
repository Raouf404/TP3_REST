package fr.umontpellier.hai704i.agence.domaine;

/** creee = false si l'hôtel a reconnu un réessai (même clé d'idempotence) : rien n'a été créé. */
public record ResultatReservation(Reservation reservation, boolean creee) {
}
