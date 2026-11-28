package fr.umontpellier.hai704i.hotel.depot.jpa;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import fr.umontpellier.hai704i.hotel.depot.OffreDepot;
import fr.umontpellier.hai704i.hotel.depot.Photos;
import fr.umontpellier.hai704i.hotel.domaine.Offre;

/** Réalisation JPA/H2 de OffreDepot, active par défaut (le profil « memoire » reprend l'ancienne). */
@Repository
@Profile("!memoire")
public class OffreDepotJpa implements OffreDepot {


    private final OffreTable table;

    OffreDepotJpa(OffreTable table) {
        this.table = table;
    }

    @Override
    public List<Offre> rechercher(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {
        // shortcut: filtre en Java avec la règle du métier (Offre.correspond) ; passer à une requête si le catalogue grossit.
        return table.findAll(Sort.by("id")).stream()
                .map(OffreEntite::versDomaine)
                .filter(o -> o.correspond(ville, arrivee, depart, personnes))
                .toList();
    }

    @Override
    public Optional<Offre> parId(String id) {
        return table.findById(id).map(OffreEntite::versDomaine);
    }

    @Override
    public Optional<byte[]> photo(String id) {
        return parId(id).flatMap(o -> Photos.lire(o.fichierPhoto()));
    }

    @Override
    public Offre enregistrer(Offre offre) {
        return table.save(OffreEntite.depuis(offre)).versDomaine();
    }

    @Override
    public long compter() {
        return table.count();
    }
}
