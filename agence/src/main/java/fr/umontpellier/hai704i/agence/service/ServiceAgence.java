package fr.umontpellier.hai704i.agence.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;

import fr.umontpellier.hai704i.agence.domaine.Hotel;
import fr.umontpellier.hai704i.agence.domaine.Offre;
import fr.umontpellier.hai704i.agence.domaine.exceptions.OffreIntrouvable;

@Service
public class ServiceAgence {

    private final Hotel hotel;

    ServiceAgence(Hotel hotel) {
        this.hotel = hotel;
    }

    public List<Offre> rechercher(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {
        return hotel.rechercher(ville, arrivee, depart, personnes);
    }

    public Offre consulter(String id) {
        return hotel.consulter(id).orElseThrow(() -> new OffreIntrouvable(id));
    }
}
