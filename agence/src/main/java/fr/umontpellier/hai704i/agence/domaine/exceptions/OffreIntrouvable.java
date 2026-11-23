package fr.umontpellier.hai704i.agence.domaine.exceptions;

public class OffreIntrouvable extends RuntimeException {
    public OffreIntrouvable(String id) {
        super("aucune offre d'identifiant " + id);
    }
}
