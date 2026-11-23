package fr.umontpellier.hai704i.agence.api.vue;

import java.util.List;

public record PageVue<T>(List<T> elements, long total) {
}
