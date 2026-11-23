package fr.umontpellier.hai704i.agence.domaine;

import java.time.LocalDate;

/** Une réservation telle que l'agence la connaît. La source de vérité reste l'hôtel. */
public record Reservation(String reference, String offreId, String hotel, String client,
                          LocalDate arrivee, LocalDate depart, String statut) {
}
