package fr.umontpellier.hai704i.hotel.api;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.WebRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.Introuvable;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.CriteresInvalides;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.OffreDejaReservee;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.DemandeInvalide;

@RestControllerAdvice
public class GestionErreurs extends ResponseEntityExceptionHandler {

    private static final String BASE = "https://hai704i.umontpellier.fr/probleme/";
    private static final Logger JOURNAL = LoggerFactory.getLogger(GestionErreurs.class);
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
    /** 400 : les paramètres de la requête sont absents ou incohérents. */
    @ExceptionHandler(CriteresInvalides.class)
    ProblemDetail criteres(CriteresInvalides e) {
        return probleme(HttpStatus.BAD_REQUEST, "criteres-invalides", "Critères invalides", e.getMessage());
    }

    /** 422 : le corps est lisible, mais ses valeurs sont incohérentes entre elles. */
    @ExceptionHandler(DemandeInvalide.class)
    ProblemDetail demandeInvalide(DemandeInvalide e) {
        return probleme(HttpStatus.UNPROCESSABLE_ENTITY, "demande-invalide", "Demande invalide", e.getMessage());
    }

    /** 409 : l'offre existe, mais son état courant s'oppose à la demande. */
    @ExceptionHandler(OffreDejaReservee.class)
    ProblemDetail dejaReservee(OffreDejaReservee e) {
        return probleme(HttpStatus.CONFLICT, "offre-deja-reservee", "Offre déjà réservée", e.getMessage());
    }

    /** 422 au lieu du 400 par défaut : le JSON est lisible, ce sont les valeurs qui sont refusées. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException e, HttpHeaders entetes,
            HttpStatusCode statut, WebRequest requete) {
        List<String> erreurs = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + " : " + f.getDefaultMessage())
                .sorted()
                .toList();
        ProblemDetail p = probleme(HttpStatus.UNPROCESSABLE_ENTITY, "demande-invalide",
                "Demande invalide", "Le corps est lisible mais certaines valeurs sont invalides");
        p.setProperty("erreurs", erreurs);
        return ResponseEntity.unprocessableEntity().body(p);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object corps, HttpHeaders entetes,
            HttpStatusCode statut, WebRequest requete) {

        ResponseEntity<Object> reponse = super.handleExceptionInternal(e, corps, entetes, statut, requete);
        if (reponse == null || !(reponse.getBody() instanceof ProblemDetail p)) {
            return reponse;
        }
        if (p.getType() != null && !"about:blank".equals(p.getType().toString())) {
            return reponse;   // déjà un type à nous : on n'y touche pas
        }

        if (e instanceof HttpMessageNotReadableException) {
            completer(p, "corps-illisible", "Corps illisible",
                    "Le corps de la requête n'est pas un JSON lisible");
        } else if (e instanceof HttpRequestMethodNotSupportedException m) {
            completer(p, "methode-non-supportee", "Méthode non supportée",
                    "La méthode " + m.getMethod() + " n'est pas supportée sur cette ressource ; "
                            + "méthodes autorisées : " + m.getSupportedHttpMethods());
        } else if (e instanceof HttpMediaTypeNotSupportedException m) {
            completer(p, "format-non-supporte", "Format non supporté",
                    "Le format " + m.getContentType() + " n'est pas accepté ; envoyer application/json");
        } else if (e instanceof HttpMediaTypeNotAcceptableException) {
            completer(p, "format-non-disponible", "Format non disponible",
                    "Cette ressource n'existe dans aucun des formats indiqués par l'en-tête Accept");
        } else if (e instanceof MethodArgumentTypeMismatchException m) {
            completer(p, "parametre-illisible", "Paramètre illisible",
                    "Le paramètre '" + m.getName() + "' a une valeur illisible : " + m.getValue());
        } else if (e instanceof MissingServletRequestParameterException m) {
            completer(p, "parametre-manquant", "Paramètre manquant",
                    "Le paramètre '" + m.getParameterName() + "' est obligatoire");
        } else {
            completer(p, "requete-refusee", "Requête refusée", p.getDetail());
        }
        return reponse;
    }

    private static void completer(ProblemDetail p, String type, String titre, String detail) {
        p.setType(URI.create(BASE + type));
        p.setTitle(titre);
        p.setDetail(detail);
    }



    /** Filet de sécurité : seules les vraies erreurs imprévues arrivent ici. */
    @ExceptionHandler(Exception.class)
    ProblemDetail imprevue(Exception e) {
        JOURNAL.error("Erreur non prévue", e);
        return probleme(HttpStatus.INTERNAL_SERVER_ERROR, "erreur-interne", "Erreur interne",
                "Une erreur inattendue s'est produite");
    }



}
