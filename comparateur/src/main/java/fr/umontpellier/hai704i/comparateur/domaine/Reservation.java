package fr.umontpellier.hai704i.comparateur.domaine;

import java.time.LocalDate;

/** Une réservation, avec l'agence qui l'a passée. La source de vérité reste l'hôtel. */
public record Reservation(String reference, String agence, String offreId, String hotel, String client,
                          LocalDate arrivee, LocalDate depart, String statut) {
}
