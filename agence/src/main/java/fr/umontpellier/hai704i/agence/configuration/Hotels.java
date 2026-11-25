package fr.umontpellier.hai704i.agence.configuration;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import fr.umontpellier.hai704i.agence.client.ClientHotel;
import fr.umontpellier.hai704i.agence.domaine.Hotel;

/**
 * Les hôtels interrogés, lus dans la configuration : agence.hotels.<nom>.url / .secret / .delai.
 * Ajouter un hôtel = ajouter des lignes (ou des --agence.hotels.<nom>.url=... au lancement),
 * sans recompiler. Une Map plutôt qu'une liste : une ligne de commande peut modifier ou ajouter
 * UN hôtel sans réécrire tous les autres, et le nom est unique par construction.
 */
@Configuration
@EnableConfigurationProperties(Hotels.Proprietes.class)
public class Hotels {

    @ConfigurationProperties("agence")
    public record Proprietes(Map<String, Acces> hotels) {
        public Proprietes {
            hotels = hotels == null ? Map.of() : hotels;
        }
    }

    public record Acces(String url, String secret, @DefaultValue("2s") Duration delai) {
    }

    @Bean
    List<Hotel> clientsHotels(RestClient.Builder builder, Proprietes proprietes) {
        return proprietes.hotels().entrySet().stream().map(e -> {
            String nom = e.getKey();
            Acces a = e.getValue();
            // Le nom préfixe les identifiants publiés (« peyrou-1 ») : pas de tiret dedans.
            if (!nom.matches("[a-z0-9]+")) {
                throw new IllegalStateException("agence.hotels." + nom + " : nom attendu en [a-z0-9]+");
            }
            if (a.url() == null || a.secret() == null) {
                throw new IllegalStateException("agence.hotels." + nom + " : url et secret sont obligatoires");
            }
            return (Hotel) new ClientHotel(builder, nom, a.url(), a.delai(), a.secret());
        }).toList();
    }
}
