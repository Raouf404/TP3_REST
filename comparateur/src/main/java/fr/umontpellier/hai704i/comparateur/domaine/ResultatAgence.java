package fr.umontpellier.hai704i.comparateur.domaine;

import java.util.List;

/** Ce qu'une agence a rendu : ses offres, et les hôtels qu'ELLE n'a pas pu joindre. */
public record ResultatAgence(List<Offre> offres, List<Incident> hotelsAbsents) {
}