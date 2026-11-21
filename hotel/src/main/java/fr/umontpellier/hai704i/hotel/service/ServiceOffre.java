package fr.umontpellier.hai704i.hotel.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;

import fr.umontpellier.hai704i.hotel.depot.OffreDepot;
import fr.umontpellier.hai704i.hotel.domaine.Offre;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.CriteresInvalides;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.Introuvable;


@Service
public class ServiceOffre {

    private final OffreDepot depot;

    ServiceOffre(OffreDepot depot) {
        this.depot = depot;
    }

    public List<Offre> rechercher(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {

        verifierCriteres(ville, arrivee, depart, personnes);
        return depot.rechercher(ville, arrivee, depart, personnes);
    }

    public Offre consulter(String id) {
        return depot.parId(id)
                .orElseThrow(() -> new Introuvable("aucune offre d'identifiant " + id));
    }

    public byte[] photo(String id) {
        consulter(id); // offre inconnue -> Introuvable
        return depot.photo(id)
                .orElseThrow(() -> new Introuvable("l'offre " + id + " n'a pas de photo"));
    }

    /** Les filtres sont facultatifs (collection filtrable) ; seuls des filtres incohérents sont refusés. */
    private void verifierCriteres(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {
        if (ville != null && ville.isBlank()) {
            throw new CriteresInvalides("La ville, si elle est indiquée, ne peut pas être vide");
        }
        if (arrivee != null && depart != null && !arrivee.isBefore(depart)) {
            throw new CriteresInvalides("La date de départ doit être après la date d'arrivée");
        }
        if (personnes != null && personnes < 1) {
            throw new CriteresInvalides("Il faut au moins une personne");
        }
    }

}
