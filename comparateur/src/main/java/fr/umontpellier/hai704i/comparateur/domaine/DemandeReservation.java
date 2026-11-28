package fr.umontpellier.hai704i.comparateur.domaine;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Une demande de réservation, avec son identité (la clé d'idempotence) fixée UNE fois à sa création.
 * Renvoyer la même demande, c'est la rejouer : l'hôtel la reconnaît et ne réserve pas deux fois.
 */
public record DemandeReservation(String agence, String offreId, String client,
                                 LocalDate arrivee, LocalDate depart, String cle) {

    public static DemandeReservation nouvelle(String agence, String offreId, String client,
                                              LocalDate arrivee, LocalDate depart) {
        return new DemandeReservation(agence, offreId, client, arrivee, depart, UUID.randomUUID().toString());
    }
}
