package fr.umontpellier.hai704i.comparateur.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.springframework.stereotype.Service;

import fr.umontpellier.hai704i.comparateur.domaine.Agence;
import fr.umontpellier.hai704i.comparateur.domaine.Incident;
import fr.umontpellier.hai704i.comparateur.domaine.Offre;
import fr.umontpellier.hai704i.comparateur.domaine.ResultatAgence;
import fr.umontpellier.hai704i.comparateur.domaine.ResultatComparaison;
import fr.umontpellier.hai704i.comparateur.domaine.ResultatReservation;
import fr.umontpellier.hai704i.comparateur.domaine.exceptions.AgenceInconnue;
import fr.umontpellier.hai704i.comparateur.domaine.exceptions.IncidentAgence;
import fr.umontpellier.hai704i.comparateur.domaine.exceptions.RefusAgence;

/**
 * Compose plusieurs agences, exactement comme l'agence compose plusieurs hôtels :
 * une agence absente n'empêche pas de rendre les offres des autres, et elle est nommée.
 * Ne connaît ni HTTP ni console.
 */
@Service
public class ServiceComparateur {

    private final List<Agence> agences;

    ServiceComparateur(List<Agence> agences) {
        this.agences = agences;
    }

    /**
     * Interroge toutes les agences EN PARALLÈLE : une agence lente ne retarde pas les autres.
     * - au moins une a répondu : ses offres, classées par prix, + les absentes nommées ;
     * - aucune n'a répondu mais l'une a refusé la demande : la faute est dans la demande, on relaie le refus ;
     * - aucune n'a répondu du tout : un résultat vide qui nomme toutes les absentes.
     */
    public ResultatComparaison comparer(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {
        List<CompletableFuture<Reponse>> appels = agences.stream()
                .map(a -> CompletableFuture.supplyAsync(() -> interroger(a, ville, arrivee, depart, personnes)))
                .toList();

        List<Offre> offres = new ArrayList<>();
        List<Incident> agencesAbsentes = new ArrayList<>();
        List<Incident> hotelsAbsents = new ArrayList<>();
        RefusAgence refus = null;
        int reponses = 0;

        for (CompletableFuture<Reponse> appel : appels) {
            Reponse r = appel.join();
            if (r.resultat() != null) {
                reponses++;
                offres.addAll(r.resultat().offres());
                r.resultat().hotelsAbsents().forEach(h ->
                        hotelsAbsents.add(new Incident(r.agence() + " / " + h.source(), h.cause())));
            } else if (r.refus() != null) {
                refus = r.refus();
                agencesAbsentes.add(new Incident(r.agence(), "refus " + r.refus().statut() + " : "
                        + r.refus().getMessage()));
            } else {
                agencesAbsentes.add(new Incident(r.agence(), r.incident().raison()));
            }
        }

        if (reponses == 0 && refus != null) {
            throw refus;
        }
        offres.sort(Comparator.comparing(Offre::prix).thenComparing(Offre::agence).thenComparing(Offre::id));
        return new ResultatComparaison(offres, agencesAbsentes, hotelsAbsents);
    }

    /**
     * Réserve une offre auprès d'une agence. La clé d'idempotence est créée UNE fois, ici, avant
     * le premier envoi. Si l'agence ne répond pas (réponse perdue, délai dépassé), on réessaie
     * une fois avec la MÊME clé : si la première demande avait abouti, l'hôtel la reconnaît et
     * rend la même réservation (200), sans doublon.
     */
    public ResultatReservation reserver(String nomAgence, String offreId, String client,
                                        LocalDate arrivee, LocalDate depart) {
        Agence agence = agences.stream().filter(a -> a.nom().equals(nomAgence)).findFirst()
                .orElseThrow(() -> new AgenceInconnue(nomAgence));
        String cle = UUID.randomUUID().toString();
        try {
            return agence.reserver(offreId, client, arrivee, depart, cle);
        } catch (IncidentAgence premiereTentative) {
            return agence.reserver(offreId, client, arrivee, depart, cle);   // même clé : pas de doublon
        }
    }

    private Reponse interroger(Agence a, String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {
        try {
            return new Reponse(a.nom(), a.rechercher(ville, arrivee, depart, personnes), null, null);
        } catch (RefusAgence e) {
            return new Reponse(a.nom(), null, e, null);
        } catch (IncidentAgence e) {
            return new Reponse(a.nom(), null, null, e);
        }
    }

    private record Reponse(String agence, ResultatAgence resultat, RefusAgence refus, IncidentAgence incident) {
    }
}
