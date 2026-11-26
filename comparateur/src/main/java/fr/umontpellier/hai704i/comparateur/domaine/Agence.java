package fr.umontpellier.hai704i.comparateur.domaine;

import java.time.LocalDate;

/** Ce que le comparateur attend d'une agence, sans rien savoir du transport. */
public interface Agence {

    String nom();

    ResultatAgence rechercher(String ville, LocalDate arrivee, LocalDate depart, Integer personnes);
}