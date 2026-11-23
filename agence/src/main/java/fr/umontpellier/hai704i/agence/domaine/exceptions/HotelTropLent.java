package fr.umontpellier.hai704i.agence.domaine.exceptions;

import java.time.Duration;

public class HotelTropLent extends IncidentHotel {
    public HotelTropLent(String hotel, Duration delai, Throwable cause) {
        super(hotel, "pas de réponse en " + delai.toMillis() + " ms", cause);
    }
}
