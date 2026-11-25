package fr.umontpellier.hai704i.agence.domaine.exceptions;

/** L'hôtel n'a pas rendu de réponse exploitable : une panne, pas une décision. */
public abstract class IncidentHotel extends RuntimeException {

    private final String hotel;
    private final String raison;

    protected IncidentHotel(String hotel, String raison, Throwable cause) {
        super("hôtel " + hotel + " : " + raison, cause);
        this.hotel = hotel;
        this.raison = raison;
    }

    public String hotel() {
        return hotel;
    }

    /** La cause seule, sans le nom de l'hôtel : « pas de réponse en 2000 ms ». */
    public String raison() {
        return raison;
    }
}
