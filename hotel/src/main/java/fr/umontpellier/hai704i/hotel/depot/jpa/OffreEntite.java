package fr.umontpellier.hai704i.hotel.depot.jpa;

import java.math.BigDecimal;
import java.time.LocalDate;

import fr.umontpellier.hai704i.hotel.domaine.Offre;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Ligne de la table OFFRE. Ne sort jamais du paquetage depot : le métier ne voit que Offre. */
@Entity
@Table(name = "offre")
class OffreEntite {

    @Id
    private String id;
    @Column(nullable = false)
    private String ville;
    @Column(nullable = false)
    private LocalDate dateArrivee;
    @Column(nullable = false)
    private LocalDate dateDepart;
    private int nbrPersonne;
    private int nbrEtoiles;
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal prix;
    private String fichierPhoto;

    protected OffreEntite() {   // pour JPA
    }

    static OffreEntite depuis(Offre o) {
        OffreEntite e = new OffreEntite();
        e.id = o.id();
        e.ville = o.ville();
        e.dateArrivee = o.dateArrivee();
        e.dateDepart = o.dateDepart();
        e.nbrPersonne = o.nbrPersonne();
        e.nbrEtoiles = o.nbrEtoiles();
        e.prix = o.prix();
        e.fichierPhoto = o.fichierPhoto();
        return e;
    }

    Offre versDomaine() {
        return new Offre(id, ville, dateArrivee, dateDepart, nbrPersonne, nbrEtoiles, prix, fichierPhoto);
    }
}
