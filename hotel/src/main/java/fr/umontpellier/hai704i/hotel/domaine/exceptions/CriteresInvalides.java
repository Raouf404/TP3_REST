package fr.umontpellier.hai704i.hotel.domaine.exceptions;

/** Les critères de recherche sont incohérents entre eux. */
public class CriteresInvalides extends RuntimeException {
    public CriteresInvalides(String message) {
        super(message);
    }
}