package fr.umontpellier.hai704i.comparateur.domaine;

/** Une source (hôtel ou agence) qui n'a pas fourni sa part de la réponse, et pourquoi. */
public record Incident(String source, String cause) {
}