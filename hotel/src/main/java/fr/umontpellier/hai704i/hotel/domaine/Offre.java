package fr.umontpellier.hai704i.hotel.domaine;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Offre(String id,
                    String ville,
                    LocalDate dateArrivee,
                    LocalDate dateDepart,
                    int nbrPersonne,
                    int nbrEtoiles,
                    BigDecimal prix,
                    String fichierPhoto) {

    public boolean correspond(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {
        return (ville == null || this.ville.equalsIgnoreCase(ville))
                && (arrivee == null || !arrivee.isBefore(dateArrivee))
                && (depart == null || !depart.isAfter(dateDepart))
                && (personnes == null || nbrPersonne >= personnes);
    }
}
