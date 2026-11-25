package fr.umontpellier.hai704i.agence.api;

import java.net.URI;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import fr.umontpellier.hai704i.agence.api.vue.IncidentVue;
import fr.umontpellier.hai704i.agence.domaine.exceptions.AucunHotelDisponible;
import fr.umontpellier.hai704i.agence.domaine.exceptions.HotelTropLent;
import fr.umontpellier.hai704i.agence.domaine.exceptions.IncidentHotel;
import fr.umontpellier.hai704i.agence.domaine.exceptions.Introuvable;
import fr.umontpellier.hai704i.agence.domaine.exceptions.RefusHotel;

@RestControllerAdvice
public class GestionErreurs extends ResponseEntityExceptionHandler {

    private static final String BASE = "https://hai704i.umontpellier.fr/probleme/";
    private static final Logger JOURNAL = LoggerFactory.getLogger(GestionErreurs.class);

    private static ProblemDetail probleme(HttpStatusCode statut, String type, String titre, String detail) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(statut, detail);
        p.setType(URI.create(BASE + type));
        p.setTitle(titre);
        return p;
    }

    @ExceptionHandler(Introuvable.class)
    ProblemDetail introuvable(Introuvable e) {
        return probleme(HttpStatus.NOT_FOUND, "ressource-inconnue", "Ressource inconnue", e.getMessage());
    }

    /** L'hôtel a refusé : on relaie son code et sa raison, la faute est dans la demande. */
    @ExceptionHandler(RefusHotel.class)
    ProblemDetail refus(RefusHotel e) {
        ProblemDetail p = probleme(HttpStatusCode.valueOf(e.statut()), "refus-hotel",
                "Demande refusée par l'hôtel", e.getMessage());
        p.setProperty("hotel", e.hotel());
        return p;
    }

    /** L'hôtel n'a pas répondu correctement : la faute est en amont, pas chez l'agence ni chez le client. */
    @ExceptionHandler(IncidentHotel.class)
    ProblemDetail incident(IncidentHotel e) {
        JOURNAL.warn(e.getMessage());
        boolean delai = e instanceof HotelTropLent;
        ProblemDetail p = probleme(delai ? HttpStatus.GATEWAY_TIMEOUT : HttpStatus.BAD_GATEWAY,
                delai ? "hotel-trop-lent" : "hotel-indisponible",
                delai ? "Hôtel trop lent" : "Hôtel indisponible", e.getMessage());
        p.setProperty("hotel", e.hotel());
        return p;
    }

    /** Aucun hôtel n'a répondu : 504 si tous ont dépassé le délai, 502 sinon ; chaque incident est nommé. */
    @ExceptionHandler(AucunHotelDisponible.class)
    ProblemDetail aucunHotel(AucunHotelDisponible e) {
        JOURNAL.warn("{} : {}", e.getMessage(), e.incidents());
        boolean delai = e.delaiDepasse();
        ProblemDetail p = probleme(delai ? HttpStatus.GATEWAY_TIMEOUT : HttpStatus.BAD_GATEWAY,
                delai ? "hotels-trop-lents" : "hotels-indisponibles",
                delai ? "Hôtels trop lents" : "Hôtels indisponibles", e.getMessage());
        p.setProperty("incidents", e.incidents().stream().map(IncidentVue::depuis).toList());
        return p;
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail imprevue(Exception e) {
        JOURNAL.error("Erreur non prévue", e);
        return probleme(HttpStatus.INTERNAL_SERVER_ERROR, "erreur-interne", "Erreur interne",
                "Une erreur inattendue s'est produite");
    }
}
