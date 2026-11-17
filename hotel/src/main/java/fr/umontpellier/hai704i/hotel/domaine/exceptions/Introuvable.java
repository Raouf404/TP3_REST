package fr.umontpellier.hai704i.hotel.domaine.exceptions;

/** La ressource demandée n'existe pas. Se traduit par un 404. */
public class Introuvable extends RuntimeException {
    public Introuvable(String message) {
        super(message);
    }
}
