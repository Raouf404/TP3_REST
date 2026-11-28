package fr.umontpellier.hai704i.comparateur.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.springframework.stereotype.Service;

import fr.umontpellier.hai704i.comparateur.domaine.Agence;
import fr.umontpellier.hai704i.comparateur.domaine.DemandeReservation;
import fr.umontpellier.hai704i.comparateur.domaine.Incident;
import fr.umontpellier.hai704i.comparateur.domaine.Offre;
import fr.umontpellier.hai704i.comparateur.domaine.Reservation;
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

    /** Les noms des agences configurées, dans l'ordre de la configuration. */
    public List<String> agences() {
        return agences.stream().map(Agence::nom).toList();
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

    public Offre consulterOffre(String nomAgence, String offreId) {
        return agence(nomAgence).consulter(offreId);
    }

    /**
     * Envoie une demande de réservation. Sa clé a été fixée à sa création (DemandeReservation.nouvelle) :
     * si l'agence ne répond pas (réponse perdue, délai dépassé), on réessaie une fois avec la MÊME clé ;
     * et renvoyer plus tard la même demande la rejoue. Dans les deux cas, si elle avait abouti, l'hôtel
     * la reconnaît et rend la même réservation (creee = false), sans doublon.
     */
    public ResultatReservation reserver(DemandeReservation d) {
        Agence agence = agence(d.agence());
        try {
            return agence.reserver(d.offreId(), d.client(), d.arrivee(), d.depart(), d.cle());
        } catch (IncidentAgence premiereTentative) {
            return agence.reserver(d.offreId(), d.client(), d.arrivee(), d.depart(), d.cle());
        }
    }

    public Reservation consulterReservation(String nomAgence, String reference) {
        return agence(nomAgence).consulterReservation(reference);
    }

    /** Modifie la réservation telle qu'elle a été lue : si quelqu'un l'a changée depuis, c'est refusé. */
    public Reservation modifierReservation(Reservation lue, String client, LocalDate arrivee, LocalDate depart) {
        return agence(lue.agence()).modifierReservation(lue.reference(), lue.version(), client, arrivee, depart);
    }

    public void annulerReservation(Reservation r) {
        agence(r.agence()).annulerReservation(r.reference());
    }

    private Agence agence(String nom) {
        return agences.stream().filter(a -> a.nom().equals(nom)).findFirst()
                .orElseThrow(() -> new AgenceInconnue(nom));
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
