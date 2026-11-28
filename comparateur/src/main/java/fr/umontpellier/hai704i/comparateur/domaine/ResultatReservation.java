package fr.umontpellier.hai704i.comparateur.domaine;

/** creee = false si l'agence a répondu 200 : la demande avait déjà abouti, rien n'a été recréé. */
public record ResultatReservation(Reservation reservation, boolean creee) {
}
