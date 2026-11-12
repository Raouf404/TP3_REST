package fr.umontpellier.hai704i.hotel.depot.memoire;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Repository;

import fr.umontpellier.hai704i.hotel.depot.OffreDepot;
import fr.umontpellier.hai704i.hotel.domaine.Offre;

@Repository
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
        return parId(id)
                .map(Offre::fichierPhoto)
                .map(fichier -> new ClassPathResource("photos/" + fichier))
                .filter(ClassPathResource::exists)
                .map(ressource -> {
                    try (InputStream in = ressource.getInputStream()) {
                        return in.readAllBytes();
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                });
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
