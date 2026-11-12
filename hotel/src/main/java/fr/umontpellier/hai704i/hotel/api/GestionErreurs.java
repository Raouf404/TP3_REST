package fr.umontpellier.hai704i.hotel.api;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import fr.umontpellier.hai704i.hotel.service.Introuvable;

@RestControllerAdvice
public class GestionErreurs extends ResponseEntityExceptionHandler {

    private static final String BASE = "https://hai704i.umontpellier.fr/probleme/";

    private static ProblemDetail probleme(HttpStatus statut, String type, String titre,
                                          String detail) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(statut, detail);
        p.setType(URI.create(BASE + type));
        p.setTitle(titre);
        return p;
    }

    @ExceptionHandler(Introuvable.class)
    ProblemDetail introuvable(Introuvable e) {
        return probleme(HttpStatus.NOT_FOUND, "ressource-inconnue",
                "Ressource inconnue", e.getMessage());
    }
}
