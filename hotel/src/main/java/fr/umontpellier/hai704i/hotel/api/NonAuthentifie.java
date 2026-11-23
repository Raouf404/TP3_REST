package fr.umontpellier.hai704i.hotel.api;

/**
 * Identifiants absents ou invalides. Elle est dans api/ et pas dans domaine/ :
 * « montrez votre badge » est une affaire de protocole HTTP, pas une règle hôtelière.
 */
public class NonAuthentifie extends RuntimeException {
    public NonAuthentifie(String message) {
        super(message);
    }
}