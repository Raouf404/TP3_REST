package fr.umontpellier.hai704i.hotel.depot.memoire;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

import fr.umontpellier.hai704i.hotel.depot.OffreDepot;
import fr.umontpellier.hai704i.hotel.depot.Photos;
import fr.umontpellier.hai704i.hotel.domaine.Offre;

/** Réalisation en mémoire, gardée pour les essais : --spring.profiles.active=memoire. */
@Repository
@Profile("memoire")
public class OffreDepotMemoire implements OffreDepot {

    private final Map<String, Offre> offres = new ConcurrentHashMap<>();

    @Override
    public List<Offre> rechercher(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {
        return offres.values().stream()
                .filter(o -> o.correspond(ville, arrivee, depart, personnes))
                .sorted(Comparator.comparing(Offre::id))
                .toList();
    }

    @Override
    public Optional<Offre> parId(String id) {
        return Optional.ofNullable(offres.get(id));
    }

    @Override
    public Optional<byte[]> photo(String id) {
        return parId(id).flatMap(o -> Photos.lire(o.fichierPhoto()));
    }

    @Override
    public Offre enregistrer(Offre offre) {
        offres.put(offre.id(), offre);
        return offre;
    }

    @Override
    public long compter() {
        return offres.size();
    }
}
