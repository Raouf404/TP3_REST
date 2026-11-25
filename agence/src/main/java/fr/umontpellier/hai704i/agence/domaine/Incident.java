package fr.umontpellier.hai704i.agence.domaine;

/** Un hôtel qui n'a pas fourni sa part de la réponse, et pourquoi. */
public record Incident(String hotel, String cause) {
}
