package fr.umontpellier.hai704i.agence.domaine.exceptions;

/** L'hôtel n'a pas rendu de réponse exploitable : une panne, pas une décision. */
public abstract class IncidentHotel extends RuntimeException {

    private final String hotel;

    protected IncidentHotel(String hotel, String message, Throwable cause) {
        super("hôtel " + hotel + " : " + message, cause);
        this.hotel = hotel;
    }

    public String hotel() {
        return hotel;
    }
}
