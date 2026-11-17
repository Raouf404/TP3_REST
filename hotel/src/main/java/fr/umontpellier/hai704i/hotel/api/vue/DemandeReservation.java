package fr.umontpellier.hai704i.hotel.api.vue;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corps du POST /api/v1/reservations. Pas de référence : c'est le serveur qui la choisit.
 * Les annotations sont vérifiées par @Valid ; un échec donne 422 (voir GestionErreurs).
 */
public record DemandeReservation(

        @NotBlank(message = "obligatoire")
        String offreId,

        @NotBlank(message = "obligatoire")
        @Size(min = 2, max = 80, message = "entre 2 et 80 caractères")
        String client,

        @NotNull(message = "obligatoire")
        LocalDate arrivee,

        @NotNull(message = "obligatoire")
        LocalDate depart) {
}