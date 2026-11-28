package fr.umontpellier.hai704i.comparateur.domaine.exceptions;

/** Aucune agence de ce nom dans la configuration du comparateur. */
public class AgenceInconnue extends RuntimeException {
    public AgenceInconnue(String nom) {
        super("aucune agence nommée " + nom);
    }
}
