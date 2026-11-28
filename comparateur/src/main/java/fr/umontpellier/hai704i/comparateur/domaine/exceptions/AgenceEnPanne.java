package fr.umontpellier.hai704i.comparateur.domaine.exceptions;

/** L'agence a répondu par une erreur 5xx (dont 502/504 : ses hôtels sont en panne), ou une réponse illisible. */
public class AgenceEnPanne extends IncidentAgence {
    public AgenceEnPanne(String agence, String raison) {
        super(agence, raison, null);
    }
}
