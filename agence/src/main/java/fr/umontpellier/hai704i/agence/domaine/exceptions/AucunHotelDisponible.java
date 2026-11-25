package fr.umontpellier.hai704i.agence.domaine.exceptions;

import java.util.List;

import fr.umontpellier.hai704i.agence.domaine.Incident;

/** Aucun hôtel n'a répondu : l'agence n'a rien à rendre, et la faute est en amont. */
public class AucunHotelDisponible extends RuntimeException {

    private final List<Incident> incidents;
    private final boolean delaiDepasse;

    public AucunHotelDisponible(List<Incident> incidents, boolean delaiDepasse) {
        super("aucun hôtel n'a répondu (interrogés : " + incidents.size() + ")");
        this.incidents = List.copyOf(incidents);
        this.delaiDepasse = delaiDepasse;
    }

    public List<Incident> incidents() {
        return incidents;
    }

    /** Vrai si TOUS ont dépassé le délai : 504 plutôt que 502. */
    public boolean delaiDepasse() {
        return delaiDepasse;
    }
}
