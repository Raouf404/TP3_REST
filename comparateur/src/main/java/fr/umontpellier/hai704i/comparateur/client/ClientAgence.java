package fr.umontpellier.hai704i.comparateur.client;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import fr.umontpellier.hai704i.comparateur.domaine.Agence;
import fr.umontpellier.hai704i.comparateur.domaine.Incident;
import fr.umontpellier.hai704i.comparateur.domaine.Offre;
import fr.umontpellier.hai704i.comparateur.domaine.ResultatAgence;

/**
 * Seule classe du comparateur qui parle HTTP à une agence.
 * Étape 4 : le cas où tout va bien. La traduction des pannes viendra à l'étape 5.
 */
public class ClientAgence implements Agence {

    private final String nom;
    private final Duration delai;
    private final RestClient client;

    public ClientAgence(RestClient.Builder builder, String nom, String url, Duration delai) {
        this.nom = nom;
        this.delai = delai;
        this.client = builder.clone()
                .baseUrl(url)
                .requestFactory(ClientHttpRequestFactoryBuilder.detect()
                        .build(HttpClientSettings.defaults().withTimeouts(delai, delai)))
                .build();
    }

    @Override
    public String nom() {
        return nom;
    }

    @Override
    public ResultatAgence rechercher(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {
        ResponseEntity<PageAgence> reponse = client.get()
                .uri(u -> u.path("/api/v1/offres")
                        .queryParamIfPresent("ville", Optional.ofNullable(ville))
                        .queryParamIfPresent("arrivee", Optional.ofNullable(arrivee))
                        .queryParamIfPresent("depart", Optional.ofNullable(depart))
                        .queryParamIfPresent("personnes", Optional.ofNullable(personnes))
                        .build())
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .toEntity(PageAgence.class);

        PageAgence page = reponse.getBody();
        List<Offre> offres = page.elements().stream().map(this::versDomaine).toList();
        List<Incident> absents = page.incidents() == null ? List.of()
                : page.incidents().stream().map(i -> new Incident(i.hotel(), i.cause())).toList();
        return new ResultatAgence(offres, absents);
    }

    private Offre versDomaine(OffreAgence o) {
        return new Offre(o.id(), nom, o.hotelId(), o.ville(), o.dateArrivee(), o.dateDepart(),
                o.nbrPersonne(), o.nbrEtoiles(), o.prix());
    }

    // Le JSON tel que l'AGENCE le renvoie. Copie propre au comparateur : aucun code partagé.
    record PageAgence(List<OffreAgence> elements, long total, List<IncidentAgence> incidents) {
    }

    record OffreAgence(String id, String hotelId, String ville, LocalDate dateArrivee, LocalDate dateDepart,
                       int nbrPersonne, int nbrEtoiles, BigDecimal prix) {
    }

    record IncidentAgence(String hotel, String cause) {
    }
}