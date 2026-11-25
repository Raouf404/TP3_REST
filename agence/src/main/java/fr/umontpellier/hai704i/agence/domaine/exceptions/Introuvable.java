package fr.umontpellier.hai704i.agence.domaine.exceptions;

/** L'identifiant ne désigne rien : préfixe d'hôtel inconnu, ou l'hôtel lui-même ne connaît pas. */
public class Introuvable extends RuntimeException {
    public Introuvable(String message) {
        super(message);
    }
}
