package fr.umontpellier.hai704i.agence.domaine.exceptions;

/** L'hôtel a répondu et refuse la demande (4xx) : une décision, pas une panne. */
public class RefusHotel extends RuntimeException {

    private final String hotel;
    private final int statut;

    public RefusHotel(String hotel, int statut, String detail) {
        super(detail);
        this.hotel = hotel;
        this.statut = statut;
    }

    public String hotel() {
        return hotel;
    }

    public int statut() {
        return statut;
    }
}
