package fr.umontpellier.hai704i.hotel.configuration;

import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Les lignes hotel.agences.<nom>=<secret> de application.properties. */
@ConfigurationProperties("hotel")
public record AgencesAutorisees(Map<String, String> agences) {

    public AgencesAutorisees {
        agences = agences == null ? Map.of() : Map.copyOf(agences);
    }
}