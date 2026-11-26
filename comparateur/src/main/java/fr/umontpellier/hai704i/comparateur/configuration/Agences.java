package fr.umontpellier.hai704i.comparateur.configuration;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import fr.umontpellier.hai704i.comparateur.client.ClientAgence;
import fr.umontpellier.hai704i.comparateur.domaine.Agence;

/**
 * Les agences interrogées, lues dans la configuration : comparateur.agences.<nom>.url / .delai.
 * Ajouter une agence = ajouter une ligne, sans recompiler.
 */
@Configuration
@EnableConfigurationProperties(Agences.Proprietes.class)
public class Agences {

    @ConfigurationProperties("comparateur")
    public record Proprietes(Map<String, Acces> agences) {
        public Proprietes {
            agences = agences == null ? Map.of() : agences;
        }
    }

    /**
     * Délai de 8 s par défaut : une agence attend elle-même ses hôtels (2 s chacun, l'un après
     * l'autre). Si le comparateur attendait moins qu'elle, il perdrait sa réponse partielle.
     */
    public record Acces(String url, @DefaultValue("8s") Duration delai) {
    }

    @Bean
    List<Agence> clientsAgences(RestClient.Builder builder, Proprietes proprietes) {
        return proprietes.agences().entrySet().stream().map(e -> {
            if (e.getValue().url() == null) {
                throw new IllegalStateException("comparateur.agences." + e.getKey() + ".url est obligatoire");
            }
            return (Agence) new ClientAgence(builder, e.getKey(), e.getValue().url(), e.getValue().delai());
        }).toList();
    }
}