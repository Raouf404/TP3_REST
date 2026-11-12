package fr.umontpellier.hai704i.hotel.api.vue;

import java.math.BigDecimal;
import java.time.LocalDate;

import fr.umontpellier.hai704i.hotel.domaine.Offre;

public record OffreVue(String id,
                       String ville,
                       LocalDate dateArrivee,
                       LocalDate dateDepart,
                       int nbrPersonne,
                       int nbrEtoiles,
                       BigDecimal prix,
                       String self,
                       String photo) {

    public static OffreVue depuis(Offre o, String base) {
        String self = base + "/api/v1/offres/" + o.id();
        return new OffreVue(o.id(), o.ville(), o.dateArrivee(), o.dateDepart(),
                o.nbrPersonne(), o.nbrEtoiles(), o.prix(),
                self, self + "/photo");
    }
}
