package fr.umontpellier.hai704i.agence.api.vue;

import java.util.List;

/** L'enveloppe de A2 accueille les incidents sans casser les clients qui lisent elements/total. */
public record PageVue<T>(List<T> elements, long total, List<IncidentVue> incidents) {
}
