package fr.umontpellier.hai704i.hotel.api;

import java.net.URI;

import fr.umontpellier.hai704i.hotel.api.vue.ModificationReservation;
import fr.umontpellier.hai704i.hotel.domaine.ResultatReservation;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import fr.umontpellier.hai704i.hotel.api.vue.DemandeReservation;
import fr.umontpellier.hai704i.hotel.api.vue.ReservationVue;
import fr.umontpellier.hai704i.hotel.domaine.Reservation;
import fr.umontpellier.hai704i.hotel.service.ServiceReservation;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/v1/reservations")
@SecurityRequirement(name = DocumentationApi.AGENCE)
@ApiResponse(responseCode = "401", description = "Secret d'agence absent ou erroné (WWW-Authenticate: Bearer)",
        headers = @Header(name = "WWW-Authenticate"))
public class ReservationsController {

    private final ServiceReservation service;

    ReservationsController(ServiceReservation service) {
        this.service = service;
    }

    private static String base() {
        return ServletUriComponentsBuilder.fromCurrentContextPath().toUriString();
    }

    /**
     * POST /api/v1/reservations
     * consumes JSON : un autre Content-Type donne 415.
     * @Valid : une valeur invalide donne 422 ; un JSON illisible donne 400.
     * Succès : 201 Created + Location.
     */
    @Operation(summary = "Réserver une offre (idempotent avec Idempotency-Key)")
    @ApiResponse(responseCode = "201", description = "Réservation créée",
            headers = {@Header(name = "Location", description = "Adresse de la réservation"), @Header(name = "ETag")})
    @ApiResponse(responseCode = "200", description = "Même Idempotency-Key déjà vue : la réservation existante, rien n'est créé",
            headers = {@Header(name = "Content-Location"), @Header(name = "ETag")})
    @ApiResponse(responseCode = "400", description = "JSON illisible")
    @ApiResponse(responseCode = "404", description = "Offre inconnue")
    @ApiResponse(responseCode = "409", description = "Chambre déjà réservée sur une partie du séjour")
    @ApiResponse(responseCode = "415", description = "Corps autre que application/json")
    @ApiResponse(responseCode = "422", description = "Champ manquant ou invalide, dates incohérentes ou hors de la période de l'offre")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReservationVue> reserver(
            @RequestAttribute(AuthentificationAgence.AGENCE) String agence,
            @RequestHeader(name = "Idempotency-Key", required = false) String cle,
            @Valid @RequestBody DemandeReservation d) {

        ResultatReservation resultat = service.reserver(agence, cle,
                d.offreId(), d.client(), d.arrivee(), d.depart());
        Reservation r = resultat.reservation();
        URI adresse = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/reservations/{reference}")
                .buildAndExpand(r.reference())
                .toUri();
        ReservationVue vue = ReservationVue.depuis(r, base());

        if (resultat.creee()) {
            return ResponseEntity.created(adresse).eTag(etag(r)).body(vue);                       // 201 + Location
        }
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_LOCATION, adresse.toString()).eTag(etag(r)).body(vue); // 200
    }

    @Operation(summary = "Consulter une réservation de l'agence")
    @ApiResponse(responseCode = "200", description = "La réservation", headers = @Header(name = "ETag"))
    @ApiResponse(responseCode = "304", description = "If-None-Match égal à l'ETag : pas de corps")
    @ApiResponse(responseCode = "403", description = "Réservation d'une autre agence")
    @ApiResponse(responseCode = "404", description = "Référence inconnue")
    @GetMapping("/{reference}")
    public ResponseEntity<ReservationVue> consulter(
            @RequestAttribute(AuthentificationAgence.AGENCE) String agence,
            @PathVariable String reference) {
        Reservation r = service.consulter(agence, reference);
        return ResponseEntity.ok().eTag(etag(r)).body(ReservationVue.depuis(r, base()));
    }
    /** La version de la réservation, écrite comme un ETag : "v1", "v2"... */
    private static String etag(Reservation r) {
        return "\"v" + r.version() + "\"";
    }

    /**
     * PATCH /api/v1/reservations/{reference}
     * Exige If-Match avec l'ETag lu : 428 s'il manque, 412 s'il est dépassé.
     * Succès : 200 et le nouvel ETag.
     */
    @Operation(summary = "Modifier une réservation, à condition de partir de sa version courante (If-Match)")
    @ApiResponse(responseCode = "200", description = "Réservation modifiée", headers = @Header(name = "ETag", description = "La nouvelle version"))
    @ApiResponse(responseCode = "403", description = "Réservation d'une autre agence")
    @ApiResponse(responseCode = "404", description = "Référence inconnue")
    @ApiResponse(responseCode = "409", description = "Réservation annulée, ou nouvelles dates déjà prises")
    @ApiResponse(responseCode = "412", description = "If-Match périmé : quelqu'un a modifié entre-temps ; rien n'est écrasé",
            headers = @Header(name = "ETag", description = "La version courante"))
    @ApiResponse(responseCode = "422", description = "Dates incohérentes ou hors période, client invalide")
    @ApiResponse(responseCode = "428", description = "If-Match absent")
    @PatchMapping(value = "/{reference}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReservationVue> modifier(
            @RequestAttribute(AuthentificationAgence.AGENCE) String agence,
            @PathVariable String reference,
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Valid @RequestBody ModificationReservation m) {
        Reservation r = service.modifier(agence, reference, version(ifMatch),
                m.client(), m.arrivee(), m.depart());
        return ResponseEntity.ok().eTag(etag(r)).body(ReservationVue.depuis(r, base()));
    }

    /**
     * Traduit l'en-tête If-Match en numéro de version pour le service :
     * absent → null (le service répondra 428) ; "v3" → 3 ; illisible → -1 (aucune version, donc 412).
     */
    private static Integer version(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank()) {
            return null;
        }
        String valeur = ifMatch.trim().replace("W/", "").replace("\"", "");
        try {
            return valeur.startsWith("v") ? Integer.valueOf(valeur.substring(1)) : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * DELETE /api/v1/reservations/{reference} : annule.
     * 204 que la réservation soit annulée maintenant ou l'ait déjà été : l'effet est le même.
     * 404 si elle n'a jamais existé, 403 si elle est à une autre agence.
     */
    @Operation(summary = "Annuler une réservation (idempotent)")
    @ApiResponse(responseCode = "204", description = "Annulée, maintenant ou déjà auparavant")
    @ApiResponse(responseCode = "403", description = "Réservation d'une autre agence")
    @ApiResponse(responseCode = "404", description = "Référence inconnue")
    @DeleteMapping("/{reference}")
    public ResponseEntity<Void> annuler(
            @RequestAttribute(AuthentificationAgence.AGENCE) String agence,
            @PathVariable String reference) {
        service.annuler(agence, reference);
        return ResponseEntity.noContent().build();
    }
}