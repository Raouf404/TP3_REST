package fr.umontpellier.hai704i.hotel.domaine.exceptions;

/** La version lue par le client n'est plus la version courante : rien n'a été modifié. */
public class VersionPerimee extends RuntimeException {

    private final int versionCourante;

    public VersionPerimee(int versionCourante) {
        super("La réservation a été modifiée depuis votre dernière lecture ; relisez-la");
        this.versionCourante = versionCourante;
    }

    public int versionCourante() {
        return versionCourante;
    }
}