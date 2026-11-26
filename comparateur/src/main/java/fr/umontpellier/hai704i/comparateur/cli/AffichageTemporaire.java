package fr.umontpellier.hai704i.comparateur.cli;

import java.time.LocalDate;
import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import fr.umontpellier.hai704i.comparateur.domaine.Agence;
import fr.umontpellier.hai704i.comparateur.domaine.Offre;
import fr.umontpellier.hai704i.comparateur.domaine.ResultatAgence;
/** PROVISOIRE (étape 4) : affiche ce que rend chaque agence. Remplacé à l'étape 6. */
@Component
public class AffichageTemporaire implements CommandLineRunner {

    private final List<Agence> agences;

    AffichageTemporaire(List<Agence> agences) {
        this.agences = agences;
    }

    @Override
    public void run(String... args) {
        for (Agence agence : agences) {
            System.out.println("== " + agence.nom() + " ==");
            ResultatAgence r = agence.rechercher("Montpellier",
                    LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 8), 2);
            for (Offre o : r.offres()) {
                System.out.printf("  %-12s %-10s %-12s %d pers. %8s €%n",
                        o.id(), o.hotel(), o.ville(), o.nbrPersonne(), o.prix());
            }
            r.hotelsAbsents().forEach(i ->
                    System.out.println("  hôtel sans réponse : " + i.source() + " (" + i.cause() + ")"));
        }
    }
}