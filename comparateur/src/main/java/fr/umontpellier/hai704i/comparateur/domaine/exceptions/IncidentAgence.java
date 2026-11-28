package fr.umontpellier.hai704i.comparateur.domaine.exceptions;

/** L'agence n'a pas rendu de réponse exploitable : une panne, pas une décision. */
public abstract class IncidentAgence extends RuntimeException {

    private final String agence;
    private final String raison;

    protected IncidentAgence(String agence, String raison, Throwable cause) {
        super("agence " + agence + " : " + raison, cause);
        this.agence = agence;
        this.raison = raison;
    }

    public String agence() {
        return agence;
    }

    /** La cause seule, sans le nom de l'agence : « pas de réponse en 8000 ms ». */
    public String raison() {
        return raison;
    }
}
