package fr.umontpellier.hai704i.comparateur.domaine.exceptions;

/** L'agence a répondu et refuse la demande (4xx) : une décision, pas une panne. Réessayer ne sert à rien. */
public class RefusAgence extends RuntimeException {

    private final String agence;
    private final int statut;

    public RefusAgence(String agence, int statut, String detail) {
        super(detail);
        this.agence = agence;
        this.statut = statut;
    }

    public String agence() {
        return agence;
    }

    public int statut() {
        return statut;
    }
}
