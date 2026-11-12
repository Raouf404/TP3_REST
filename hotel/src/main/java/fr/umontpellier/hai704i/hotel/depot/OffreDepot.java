package fr.umontpellier.hai704i.hotel.depot;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import fr.umontpellier.hai704i.hotel.domaine.Offre;

public interface OffreDepot {

    List<Offre> rechercher(String ville, LocalDate arrivee, LocalDate depart, Integer personnes);

    Optional<Offre> parId(String id);

    Optional<byte[]> photo(String id);

    Offre enregistrer(Offre offre);

    long compter();
}
