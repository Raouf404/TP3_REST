package fr.umontpellier.hai704i.comparateur.domaine.exceptions;

import java.time.Duration;

/** L'agence n'a pas répondu dans le délai fixé. */
public class AgenceTropLente extends IncidentAgence {
    public AgenceTropLente(String agence, Duration delai, Throwable cause) {
        super(agence, "pas de réponse en " + delai.toMillis() + " ms", cause);
    }
}
