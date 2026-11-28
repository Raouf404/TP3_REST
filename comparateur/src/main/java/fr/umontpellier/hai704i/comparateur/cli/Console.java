package fr.umontpellier.hai704i.comparateur.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import fr.umontpellier.hai704i.comparateur.domaine.DemandeReservation;
import fr.umontpellier.hai704i.comparateur.domaine.Incident;
import fr.umontpellier.hai704i.comparateur.domaine.Offre;
import fr.umontpellier.hai704i.comparateur.domaine.Reservation;
import fr.umontpellier.hai704i.comparateur.domaine.ResultatComparaison;
import fr.umontpellier.hai704i.comparateur.domaine.ResultatReservation;
import fr.umontpellier.hai704i.comparateur.domaine.exceptions.AgenceInconnue;
import fr.umontpellier.hai704i.comparateur.domaine.exceptions.IncidentAgence;
import fr.umontpellier.hai704i.comparateur.domaine.exceptions.RefusAgence;
import fr.umontpellier.hai704i.comparateur.service.ServiceComparateur;

/**
 * La CLI du comparateur : un dialogue, pas un scénario. Elle ne parle qu'à ServiceComparateur ;
 * elle ne construit aucune URL et ne connaît aucun code de statut. Elle vérifie seulement la FORME
 * des saisies (une date, un nombre) ; les règles (dates cohérentes, chambre libre...) sont celles
 * de l'hôtel, et un refus est affiché tel que l'agence l'a motivé.
 *
 * comparateur.cli.echo=true réaffiche chaque saisie : utile quand l'entrée est un fichier (relevés).
 */
@Component
public class Console implements CommandLineRunner {

    private final ServiceComparateur service;
    private final boolean echo;
    private final BufferedReader entree = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));

    private List<Offre> dernieresOffres = List.of();
    private LocalDate derniereArrivee;
    private LocalDate dernierDepart;
    private DemandeReservation derniereDemande;
    /** Les réservations obtenues pendant cette session : référence → agence. */
    private final Map<String, String> reservationsDeLaSession = new LinkedHashMap<>();

    Console(ServiceComparateur service, @Value("${comparateur.cli.echo:false}") boolean echo) {
        this.service = service;
        this.echo = echo;
    }

    /** L'entrée est fermée (Ctrl-D, fin de fichier) : on quitte proprement. */
    private static class FinDeSaisie extends RuntimeException {
    }

    @Override
    public void run(String... args) {
        System.out.println();
        System.out.println("Comparateur — agences interrogées : " + String.join(", ", service.agences()));
        boolean continuer = true;
        while (continuer) {
            System.out.println();
            System.out.println("1. Rechercher et comparer des offres");
            System.out.println("2. Consulter une offre de la dernière recherche");
            System.out.println("3. Réserver une offre de la dernière recherche");
            System.out.println("4. Rejouer la dernière demande de réservation (même demande, sans doublon)");
            System.out.println("5. Retrouver une réservation (puis la modifier ou l'annuler)");
            System.out.println("0. Quitter");
            try {
                switch (lire("Choix : ")) {
                    case "1" -> rechercher();
                    case "2" -> consulterOffre();
                    case "3" -> reserver();
                    case "4" -> rejouer();
                    case "5" -> retrouver();
                    case "0" -> continuer = false;
                    default -> System.out.println("Choix inconnu.");
                }
            } catch (RefusAgence e) {
                System.out.println("Refusé par " + e.agence() + " : " + e.getMessage());
            } catch (IncidentAgence e) {
                System.out.println("L'agence " + e.agence() + " n'a pas répondu : " + e.raison());
            } catch (AgenceInconnue e) {
                System.out.println(e.getMessage());
            } catch (FinDeSaisie e) {
                continuer = false;
            }
        }
        System.out.println("Au revoir.");
    }

    // ---------------------------------------------------------------- les actions

    private void rechercher() {
        String ville = lireNonVide("Ville : ");
        LocalDate arrivee = lireDate("Arrivée (AAAA-MM-JJ) : ", null);
        LocalDate depart = lireDate("Départ (AAAA-MM-JJ) : ", null);
        int personnes = lireEntier("Nombre de personnes : ", 1, 99);
        System.out.println("Interrogation des agences...");

        ResultatComparaison r = service.comparer(ville, arrivee, depart, personnes);
        dernieresOffres = r.offres();
        derniereArrivee = arrivee;
        dernierDepart = depart;

        System.out.println();
        if (r.offres().isEmpty()) {
            System.out.println("Aucune offre obtenue.");
        } else {
            System.out.printf("%-3s %-12s %-12s %-10s %-12s %-6s %10s%n",
                    "N°", "Agence", "Offre", "Hôtel", "Ville", "Pers.", "Prix/nuit");
            int n = 1;
            for (Offre o : r.offres()) {
                System.out.printf("%-3d %-12s %-12s %-10s %-12s %-6d %8s €%n",
                        n++, o.agence(), o.id(), o.hotel(), o.ville(), o.nbrPersonne(), o.prix());
            }
        }
        // On ne cache jamais une défaillance : la liste peut être incomplète, et on dit pourquoi.
        for (Incident i : r.agencesAbsentes()) {
            System.out.println("Agence sans réponse : " + i.source() + " (" + i.cause() + ")");
        }
        for (Incident i : r.hotelsAbsents()) {
            System.out.println("Hôtel sans réponse : " + i.source() + " (" + i.cause() + ")");
        }
    }

    private void consulterOffre() {
        Offre choisie = choisirOffre();
        if (choisie == null) {
            return;
        }
        Offre o = service.consulterOffre(choisie.agence(), choisie.id());
        System.out.println("Offre " + o.id() + " chez " + o.agence() + " — hôtel " + o.hotel() + ", " + o.ville());
        System.out.println("  " + o.nbrEtoiles() + " étoile(s), jusqu'à " + o.nbrPersonne() + " personne(s)");
        System.out.println("  disponible du " + o.dateArrivee() + " au " + o.dateDepart());
        System.out.println("  " + o.prix() + " € la nuit");
    }

    private void reserver() {
        Offre o = choisirOffre();
        if (o == null) {
            return;
        }
        String client = lireNonVide("Nom du client : ");
        LocalDate arrivee = lireDate("Arrivée [" + derniereArrivee + "] : ", derniereArrivee);
        LocalDate depart = lireDate("Départ [" + dernierDepart + "] : ", dernierDepart);
        derniereDemande = DemandeReservation.nouvelle(o.agence(), o.id(), client, arrivee, depart);
        envoyer(derniereDemande);
    }

    private void rejouer() {
        if (derniereDemande == null) {
            System.out.println("Aucune demande de réservation à rejouer.");
            return;
        }
        System.out.println("Nouvel envoi de la demande : " + derniereDemande.offreId() + " chez "
                + derniereDemande.agence() + " pour " + derniereDemande.client() + "...");
        envoyer(derniereDemande);
    }

    private void envoyer(DemandeReservation d) {
        ResultatReservation r;
        try {
            r = service.reserver(d);
        } catch (IncidentAgence e) {
            System.out.println("L'agence " + e.agence() + " n'a pas répondu : " + e.raison());
            System.out.println("La réservation a peut-être été faite : rejouez-la (choix 4), sans risque de doublon.");
            return;
        }
        reservationsDeLaSession.put(r.reservation().reference(), d.agence());
        System.out.println(r.creee() ? "Réservation confirmée."
                : "Cette demande avait déjà abouti : la réservation existante est rendue, aucune n'a été créée.");
        afficher(r.reservation());
    }

    private void retrouver() {
        String agence;
        String reference;
        List<String> connues = List.copyOf(reservationsDeLaSession.keySet());
        int choix = 0;
        if (!connues.isEmpty()) {
            System.out.println("Réservations de cette session :");
            for (int i = 0; i < connues.size(); i++) {
                System.out.printf("  %d. %s (%s)%n", i + 1, connues.get(i), reservationsDeLaSession.get(connues.get(i)));
            }
            choix = lireEntierOuZero("Numéro (vide = saisir une autre référence) : ", connues.size());
        }
        if (choix > 0) {
            reference = connues.get(choix - 1);
            agence = reservationsDeLaSession.get(reference);
        } else {
            agence = choisirAgence();
            reference = lireNonVide("Référence : ");
        }

        Reservation r = service.consulterReservation(agence, reference);
        while (true) {
            afficher(r);
            System.out.println("1. Modifier   2. Annuler   0. Retour au menu");
            String action = lire("Choix : ");
            try {
                switch (action) {
                    case "1" -> {
                        System.out.println("Laissez vide ce qui ne change pas.");
                        String client = lire("Client [" + r.client() + "] : ");
                        LocalDate arrivee = lireDateOuRien("Arrivée [" + r.arrivee() + "] : ");
                        LocalDate depart = lireDateOuRien("Départ [" + r.depart() + "] : ");
                        r = service.modifierReservation(r, client.isEmpty() ? null : client, arrivee, depart);
                        System.out.println("Réservation modifiée.");
                    }
                    case "2" -> {
                        if (lire("Annuler " + r.reference() + " ? (o/n) : ").equalsIgnoreCase("o")) {
                            service.annulerReservation(r);
                            System.out.println("Réservation annulée.");
                            r = service.consulterReservation(agence, reference);
                        }
                    }
                    case "0" -> {
                        return;
                    }
                    default -> System.out.println("Choix inconnu.");
                }
            } catch (RefusAgence e) {
                // Par exemple : quelqu'un l'a modifiée entre-temps. On montre l'état actuel, rien n'a été écrasé.
                System.out.println("Refusé par " + e.agence() + " : " + e.getMessage());
                r = service.consulterReservation(agence, reference);
            }
        }
    }

    private static void afficher(Reservation r) {
        System.out.println("Réservation " + r.reference() + " (agence " + r.agence() + ", hôtel " + r.hotel() + ")");
        System.out.println("  " + r.client() + ", offre " + r.offreId() + ", du " + r.arrivee() + " au " + r.depart()
                + " — " + r.statut());
    }

    // ---------------------------------------------------------------- les choix

    private Offre choisirOffre() {
        if (dernieresOffres.isEmpty()) {
            System.out.println("Aucune offre : faites d'abord une recherche (choix 1).");
            return null;
        }
        return dernieresOffres.get(lireEntier("N° de l'offre (1 à " + dernieresOffres.size() + ") : ",
                1, dernieresOffres.size()) - 1);
    }

    private String choisirAgence() {
        List<String> agences = service.agences();
        for (int i = 0; i < agences.size(); i++) {
            System.out.printf("  %d. %s%n", i + 1, agences.get(i));
        }
        return agences.get(lireEntier("Agence (1 à " + agences.size() + ") : ", 1, agences.size()) - 1);
    }

    // ---------------------------------------------------------------- les saisies (forme seulement)

    private String lire(String invite) {
        System.out.print(invite);
        System.out.flush();
        String ligne;
        try {
            ligne = entree.readLine();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (ligne == null) {
            System.out.println();
            throw new FinDeSaisie();
        }
        if (echo) {
            System.out.println(ligne);
        }
        return ligne.trim();
    }

    private String lireNonVide(String invite) {
        String s = lire(invite);
        while (s.isEmpty()) {
            s = lire(invite);
        }
        return s;
    }

    /** Une date AAAA-MM-JJ ; vide = la valeur par défaut, si elle existe. */
    private LocalDate lireDate(String invite, LocalDate parDefaut) {
        while (true) {
            String s = lire(invite);
            if (s.isEmpty() && parDefaut != null) {
                return parDefaut;
            }
            try {
                return LocalDate.parse(s);
            } catch (DateTimeParseException e) {
                System.out.println("Date attendue au format AAAA-MM-JJ, par exemple 2026-12-05.");
            }
        }
    }

    /** Une date AAAA-MM-JJ, ou null si on laisse vide. */
    private LocalDate lireDateOuRien(String invite) {
        while (true) {
            String s = lire(invite);
            if (s.isEmpty()) {
                return null;
            }
            try {
                return LocalDate.parse(s);
            } catch (DateTimeParseException e) {
                System.out.println("Date attendue au format AAAA-MM-JJ, par exemple 2026-12-05.");
            }
        }
    }

    private int lireEntier(String invite, int min, int max) {
        while (true) {
            String s = lire(invite);
            try {
                int n = Integer.parseInt(s);
                if (n >= min && n <= max) {
                    return n;
                }
            } catch (NumberFormatException e) {
                // redemander
            }
            System.out.println("Nombre attendu, de " + min + " à " + max + ".");
        }
    }

    /** Un numéro de 1 à max, ou 0 si on laisse vide. */
    private int lireEntierOuZero(String invite, int max) {
        while (true) {
            String s = lire(invite);
            if (s.isEmpty()) {
                return 0;
            }
            try {
                int n = Integer.parseInt(s);
                if (n >= 1 && n <= max) {
                    return n;
                }
            } catch (NumberFormatException e) {
                // redemander
            }
            System.out.println("Numéro attendu, de 1 à " + max + ", ou vide.");
        }
    }
}
