package fr.umontpellier.hai704i.comparateur.domaine;

import java.util.List;

/**
 * Le résultat d'une comparaison : les offres classées par prix, les agences qui n'ont pas répondu,
 * et les hôtels que les agences n'ont pas pu joindre. Une liste incomplète le dit toujours.
 */
public record ResultatComparaison(List<Offre> offres, List<Incident> agencesAbsentes,
                                  List<Incident> hotelsAbsents) {
}
