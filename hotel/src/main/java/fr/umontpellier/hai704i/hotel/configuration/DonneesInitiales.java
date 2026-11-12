package fr.umontpellier.hai704i.hotel.configuration;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import fr.umontpellier.hai704i.hotel.depot.OffreDepot;
import fr.umontpellier.hai704i.hotel.domaine.Offre;

@Configuration
public class DonneesInitiales {

    @Bean
    ApplicationRunner amorcer(OffreDepot depot) {
        return args -> {
            if (depot.compter() > 0) {
                return;
            }
            depot.enregistrer(new Offre("1", "Montpellier",
                    LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31),
                    2, 3, new BigDecimal("89.00"), "chambre-1.jpg"));
            depot.enregistrer(new Offre("2", "Montpellier",
                    LocalDate.of(2026, 12, 15), LocalDate.of(2027, 1, 15),
                    4, 4, new BigDecimal("145.00"), "chambre-2.jpg"));
            depot.enregistrer(new Offre("3", "Nîmes",
                    LocalDate.of(2026, 12, 1), LocalDate.of(2027, 2, 28),
                    1, 2, new BigDecimal("55.00"), "chambre-3.jpg"));
            depot.enregistrer(new Offre("4", "Sète",
                    LocalDate.of(2027, 1, 1), LocalDate.of(2027, 3, 31),
                    3, 5, new BigDecimal("210.00"), null));
        };
    }
}
