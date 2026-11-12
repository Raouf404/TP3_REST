package fr.umontpellier.hai704i.hotel.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;

import fr.umontpellier.hai704i.hotel.depot.OffreDepot;
import fr.umontpellier.hai704i.hotel.domaine.Offre;

@Service
public class ServiceOffre {

    private final OffreDepot depot;

    ServiceOffre(OffreDepot depot) {
        this.depot = depot;
    }

    public List<Offre> rechercher(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {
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
}
