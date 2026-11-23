package fr.umontpellier.hai704i.agence.api.vue;

import java.math.BigDecimal;
import java.time.LocalDate;

import fr.umontpellier.hai704i.agence.domaine.Offre;

public record OffreVue(String id,
                       String hotelId,
                       String ville,
                       LocalDate dateArrivee,
                       LocalDate dateDepart,
                       int nbrPersonne,
                       int nbrEtoiles,
                       BigDecimal prix,
                       String photo,
                       String self) {

    public static OffreVue depuis(Offre o, String base) {
        return new OffreVue(o.id(), o.hotelId(), o.ville(), o.dateArrivee(), o.dateDepart(),
                o.nbrPersonne(), o.nbrEtoiles(), o.prix(), o.photo(),
                base + "/api/v1/offres/" + o.id());
    }
}
