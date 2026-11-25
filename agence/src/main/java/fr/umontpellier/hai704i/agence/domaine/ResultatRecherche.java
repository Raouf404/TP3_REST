package fr.umontpellier.hai704i.agence.domaine;

import java.util.List;

/** Résultat partiel : les offres obtenues, et la liste nommée de ce qui a échoué. */
public record ResultatRecherche(List<Offre> offres, List<Incident> incidents) {
}
