package fr.umontpellier.hai704i.comparateur.cli;

import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import fr.umontpellier.hai704i.comparateur.domaine.Incident;
import fr.umontpellier.hai704i.comparateur.domaine.Offre;
import fr.umontpellier.hai704i.comparateur.domaine.ResultatComparaison;
import fr.umontpellier.hai704i.comparateur.domaine.exceptions.RefusAgence;
import fr.umontpellier.hai704i.comparateur.service.ServiceComparateur;

/**
 * Affichage de A7 : une comparaison, avec des critères modifiables au lancement
 * (--comparateur.recherche.ville=... etc.). Ne connaît ni URL ni code HTTP.
 * Deviendra une CLI interactive (menus, saisie) en A8.
 */
@Component
public class Console implements CommandLineRunner {

    private final ServiceComparateur comparateur;
    private final String ville;
    private final LocalDate arrivee;
    private final LocalDate depart;
    private final int personnes;

    Console(ServiceComparateur comparateur,
            @Value("${comparateur.recherche.ville:Montpellier}") String ville,
            @Value("${comparateur.recherche.arrivee:2026-12-05}") LocalDate arrivee,
            @Value("${comparateur.recherche.depart:2026-12-08}") LocalDate depart,
            @Value("${comparateur.recherche.personnes:2}") int personnes) {
        this.comparateur = comparateur;
        this.ville = ville;
        this.arrivee = arrivee;
        this.depart = depart;
        this.personnes = personnes;
    }

    @Override
    public void run(String... args) {
        System.out.printf("%nRecherche : %s, du %s au %s, %d personne(s)%n%n", ville, arrivee, depart, personnes);
        ResultatComparaison r;
        try {
            r = comparateur.comparer(ville, arrivee, depart, personnes);
        } catch (RefusAgence e) {
            System.out.println("REFUS de " + e.agence() + " (" + e.statut() + ") : " + e.getMessage());
            return;
        }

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
        System.out.println();
    }
}
