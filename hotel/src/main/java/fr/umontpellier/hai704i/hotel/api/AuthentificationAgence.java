package fr.umontpellier.hai704i.hotel.api;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import fr.umontpellier.hai704i.hotel.configuration.AgencesAutorisees;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Contrôle l'en-tête « Authorization: Bearer <secret> » sur CHAQUE requête (sans état :
 * aucune session). Si le secret est connu, le nom de l'agence est rangé dans la requête
 * pour le contrôleur ; sinon, NonAuthentifie, traduite en 401 par GestionErreurs.
 */
@Component
public class AuthentificationAgence implements HandlerInterceptor {

    public static final String AGENCE = "agence";
    private static final String PREFIXE = "Bearer ";

    private final Map<String, String> secrets;

    AuthentificationAgence(AgencesAutorisees autorisees) {
        this.secrets = autorisees.agences();
    }

    @Override
    public boolean preHandle(HttpServletRequest requete, HttpServletResponse reponse, Object handler) {
        String entete = requete.getHeader(HttpHeaders.AUTHORIZATION);
        if (entete == null || !entete.startsWith(PREFIXE)) {
            throw new NonAuthentifie("En-tête « Authorization: Bearer <secret> » attendu");
        }
        byte[] presente = entete.substring(PREFIXE.length()).trim().getBytes(StandardCharsets.UTF_8);

        for (Map.Entry<String, String> agence : secrets.entrySet()) {
            byte[] attendu = agence.getValue().getBytes(StandardCharsets.UTF_8);
            // isEqual compare en temps constant : la durée ne trahit pas les bons caractères.
            if (MessageDigest.isEqual(presente, attendu)) {
                requete.setAttribute(AGENCE, agence.getKey());
                return true;   // on laisse passer vers le contrôleur
            }
        }
        throw new NonAuthentifie("Secret d'agence inconnu");
    }
}