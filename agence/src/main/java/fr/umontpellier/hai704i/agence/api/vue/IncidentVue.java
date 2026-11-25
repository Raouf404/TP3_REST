package fr.umontpellier.hai704i.agence.api.vue;

import fr.umontpellier.hai704i.agence.domaine.Incident;

public record IncidentVue(String hotel, String cause) {

    public static IncidentVue depuis(Incident i) {
        return new IncidentVue(i.hotel(), i.cause());
    }
}
