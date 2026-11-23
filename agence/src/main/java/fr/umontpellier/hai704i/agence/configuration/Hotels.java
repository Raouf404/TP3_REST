package fr.umontpellier.hai704i.agence.configuration;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import fr.umontpellier.hai704i.agence.client.ClientHotel;
import fr.umontpellier.hai704i.agence.domaine.Hotel;

@Configuration
public class Hotels {

    @Bean
    Hotel hotel(RestClient.Builder builder,
                @Value("${agence.hotel.nom}") String nom,
                @Value("${agence.hotel.url}") String url,
                @Value("${agence.hotel.delai}") Duration delai,
                @Value("${agence.hotel.secret}") String secret) {
        return new ClientHotel(builder, nom, url, delai, secret);
    }
}
