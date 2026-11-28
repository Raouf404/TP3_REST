package fr.umontpellier.hai704i.comparateur.domaine;

import java.time.LocalDate;

/** Ce que le comparateur attend d'une agence, sans rien savoir du transport. */
public interface Agence {

    String nom();

    ResultatAgence rechercher(String ville, LocalDate arrivee, LocalDate depart, Integer personnes);

    /** Réserve en transmettant la clé d'idempotence ; creee = false si la demande avait déjà abouti. */
    ResultatReservation reserver(String offreId, String client, LocalDate arrivee, LocalDate depart,
                                 String cleIdempotence);
}
