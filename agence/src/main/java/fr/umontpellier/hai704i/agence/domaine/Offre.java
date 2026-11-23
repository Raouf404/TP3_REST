package fr.umontpellier.hai704i.agence.domaine;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Offre(String id,
                    String hotelId,
                    String ville,
                    LocalDate dateArrivee,
                    LocalDate dateDepart,
                    int nbrPersonne,
                    int nbrEtoiles,
                    BigDecimal prix,
                    String photo) {
}
