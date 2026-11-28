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

    /** Modifie à condition que la réservation soit encore dans la version lue ; null = champ inchangé. */
    Reservation modifierReservation(String reference, String version, String client,
                                    LocalDate arrivee, LocalDate depart);

    /** Annule ; annuler une réservation déjà annulée ne change rien. */
    void annulerReservation(String reference);
}
