package fr.umontpellier.hai704i.agence.api.vue;

import java.time.LocalDate;

import jakarta.validation.constraints.Size;

/** Corps du PATCH reçu par l'agence : seulement ce qui change. Un champ absent (null) garde sa valeur. */
public record ModificationReservation(

        @Size(min = 2, max = 80, message = "entre 2 et 80 caractères")
        String client,

        LocalDate arrivee,

        LocalDate depart) {
}
