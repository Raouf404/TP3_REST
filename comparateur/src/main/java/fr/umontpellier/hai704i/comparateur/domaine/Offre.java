package fr.umontpellier.hai704i.comparateur.domaine;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Une offre telle que le comparateur la connaît : elle porte le nom de l'agence qui la vend. */
public record Offre(String id,
                    String agence,
                    String hotel,
                    String ville,
                    LocalDate dateArrivee,
                    LocalDate dateDepart,
                    int nbrPersonne,
                    int nbrEtoiles,
                    BigDecimal prix) {
}