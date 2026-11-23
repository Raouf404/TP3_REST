package fr.umontpellier.hai704i.hotel.domaine.exceptions;

/** Une modification doit dire sur quelle version elle s'appuie. */
public class VersionManquante extends RuntimeException {
    public VersionManquante() {
        super("La modification exige la version lue (en-tête If-Match)");
    }
}