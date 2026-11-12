package fr.umontpellier.hai704i.hotel.api.vue;

import java.util.List;
import java.util.Map;

public record PageVue<T>(List<T> elements, int page, int taille, long total,
                         Map<String, String> liens) {
}
