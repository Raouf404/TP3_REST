package fr.umontpellier.hai704i.hotel.api;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import fr.umontpellier.hai704i.hotel.configuration.AgencesAutorisees;

/** Les offres restent publiques ; les réservations exigent une agence authentifiée. */
@Configuration
@EnableConfigurationProperties(AgencesAutorisees.class)
public class ConfigWeb implements WebMvcConfigurer {

    private final AuthentificationAgence authentification;

    ConfigWeb(AuthentificationAgence authentification) {
        this.authentification = authentification;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registre) {
        registre.addInterceptor(authentification)
                .addPathPatterns("/api/v1/reservations", "/api/v1/reservations/**");
    }
}