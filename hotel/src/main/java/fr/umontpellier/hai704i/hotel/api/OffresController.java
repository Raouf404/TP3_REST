package fr.umontpellier.hai704i.hotel.api;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.DigestUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import fr.umontpellier.hai704i.hotel.api.vue.OffreVue;
import fr.umontpellier.hai704i.hotel.api.vue.PageVue;
import fr.umontpellier.hai704i.hotel.domaine.Offre;
import fr.umontpellier.hai704i.hotel.service.ServiceOffre;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.CriteresInvalides;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

@RestController
@RequestMapping("/api/v1/offres")
public class OffresController {

    private final ServiceOffre service;

    OffresController(ServiceOffre service) {
        this.service = service;
    }

    private static String base() {
        return ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
    }

    /** GET /api/v1/offres?ville=&arrivee=&depart=&personnes=&page=&taille= */
    @Operation(summary = "Rechercher des offres (filtres facultatifs, paginé)")
    @ApiResponse(responseCode = "200", description = "Les offres qui correspondent, sous enveloppe paginée")
    @ApiResponse(responseCode = "400", description = "Critères invalides : date illisible, départ avant l'arrivée, page négative...")
    @GetMapping
    public PageVue<OffreVue> rechercher(
            @RequestParam(required = false) String ville,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate arrivee,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate depart,
            @RequestParam(required = false) Integer personnes,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int taille) {

        if (page < 0 || taille < 1 || taille > 100) {
            throw new CriteresInvalides("page doit être positif ou nul, et taille comprise entre 1 et 100");
        }
        List<Offre> trouvees = service.rechercher(ville, arrivee, depart, personnes);
        String base = base();
        int debut = Math.min(page * taille, trouvees.size());
        int fin = Math.min(debut + taille, trouvees.size());
        List<OffreVue> vues = trouvees.subList(debut, fin).stream()
                .map(o -> OffreVue.depuis(o, base))
                .toList();
        String self = ServletUriComponentsBuilder.fromCurrentRequest().toUriString();
        return new PageVue<>(vues, page, taille, trouvees.size(), Map.of("self", self));
    }

    /** GET /api/v1/offres/{id} : 200, ou 404 si l'offre est inconnue. */
    @Operation(summary = "Consulter une offre")
    @ApiResponse(responseCode = "200", description = "L'offre")
    @ApiResponse(responseCode = "404", description = "Aucune offre de cet identifiant")
    @GetMapping("/{id}")
    public OffreVue consulter(@PathVariable String id) {
        return OffreVue.depuis(service.consulter(id), base());
    }

    /**
     * GET /api/v1/offres/{id}/photo : la photo est une sous-ressource binaire,
     * pas un champ base64 dans le JSON.
     * Avec If-None-Match égal à l'ETag, Spring répond 304 sans corps (bonus D).
     * Cache-Control : la photo est publique et ne change presque jamais ; une heure de fraîcheur
     * borne le temps où un client peut garder une ancienne photo, ensuite il revalide par l'ETag.
     */
    @Operation(summary = "La photo de la chambre (sous-ressource binaire)")
    @ApiResponse(responseCode = "200", description = "La photo en JPEG",
            headers = {@Header(name = "ETag", description = "Empreinte des octets"),
                       @Header(name = "Cache-Control", description = "max-age=3600, public")})
    @ApiResponse(responseCode = "304", description = "If-None-Match égal à l'ETag : pas de corps")
    @ApiResponse(responseCode = "404", description = "Offre inconnue, ou offre sans photo")
    @ApiResponse(responseCode = "406", description = "Accept n'admet pas image/jpeg")
    @GetMapping(value = "/{id}/photo", produces = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<byte[]> photo(@PathVariable String id) {
        byte[] octets = service.photo(id);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .contentLength(octets.length)
                .eTag("\"" + DigestUtils.md5DigestAsHex(octets) + "\"")
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                .body(octets);
    }
}
