package fr.umontpellier.hai704i.comparateur.domaine.exceptions;

/** Connexion impossible : l'agence est arrêtée, ou son adresse est fausse. */
public class AgenceInjoignable extends IncidentAgence {
    public AgenceInjoignable(String agence, Throwable cause) {
        super(agence, "injoignable (" + cause.getClass().getSimpleName() + ")", cause);
    }
}
