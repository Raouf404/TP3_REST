package fr.umontpellier.hai704i.agence.api;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import fr.umontpellier.hai704i.agence.api.vue.IncidentVue;
import fr.umontpellier.hai704i.agence.api.vue.OffreVue;
import fr.umontpellier.hai704i.agence.api.vue.PageVue;
import fr.umontpellier.hai704i.agence.domaine.ResultatRecherche;
import fr.umontpellier.hai704i.agence.service.ServiceAgence;

@RestController
@RequestMapping("/api/v1/offres")
public class OffresController {

    private final ServiceAgence service;

    OffresController(ServiceAgence service) {
        this.service = service;
    }

    private static String base() {
        return ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
    }

    @GetMapping
    public PageVue<OffreVue> rechercher(
            @RequestParam(required = false) String ville,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate arrivee,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate depart,
            @RequestParam(required = false) Integer personnes) {
        String base = base();
        ResultatRecherche resultat = service.rechercher(ville, arrivee, depart, personnes);
        List<OffreVue> vues = resultat.offres().stream()
                .map(o -> OffreVue.depuis(o, base))
                .toList();
        // 200 même si des hôtels manquent : la réponse est vraie ET dit ce qui manque (incidents).
        return new PageVue<>(vues, vues.size(),
                resultat.incidents().stream().map(IncidentVue::depuis).toList());
    }

    @GetMapping("/{id}")
    public OffreVue consulter(@PathVariable String id) {
        return OffreVue.depuis(service.consulter(id), base());
    }
}
