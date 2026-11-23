package fr.umontpellier.hai704i.agence.domaine;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Ce que l'agence attend d'un hôtel, sans rien savoir du transport. */
public interface Hotel {

    String nom();

    List<Offre> rechercher(String ville, LocalDate arrivee, LocalDate depart, Integer personnes);

    Optional<Offre> consulter(String id);

    /** Réserve en transmettant la clé d'idempotence telle quelle ; creee = false si l'hôtel a reconnu un réessai. */
    ResultatReservation reserver(String offreId, String client, LocalDate arrivee, LocalDate depart,
                                 String cleIdempotence);

    Reservation consulterReservation(String reference);
}
