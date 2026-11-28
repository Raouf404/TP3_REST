package fr.umontpellier.hai704i.comparateur.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.net.ConnectException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.umontpellier.hai704i.comparateur.domaine.Agence;
import fr.umontpellier.hai704i.comparateur.domaine.DemandeReservation;
import fr.umontpellier.hai704i.comparateur.domaine.Incident;
import fr.umontpellier.hai704i.comparateur.domaine.Offre;
import fr.umontpellier.hai704i.comparateur.domaine.Reservation;
import fr.umontpellier.hai704i.comparateur.domaine.ResultatAgence;
import fr.umontpellier.hai704i.comparateur.domaine.ResultatComparaison;
import fr.umontpellier.hai704i.comparateur.domaine.ResultatReservation;
import fr.umontpellier.hai704i.comparateur.domaine.exceptions.AgenceInconnue;
import fr.umontpellier.hai704i.comparateur.domaine.exceptions.AgenceInjoignable;
import fr.umontpellier.hai704i.comparateur.domaine.exceptions.RefusAgence;

/** Agrégation, classement, défaillance partielle et rejeu, avec des agences simulées : ni réseau, ni Spring. */
class ServiceComparateurTest {

    private static final LocalDate J5 = LocalDate.of(2026, 12, 5);
    private static final LocalDate J8 = LocalDate.of(2026, 12, 8);

    /**
     * Une agence en mémoire qui se comporte comme la chaîne réelle : une clé déjà vue rend la même
     * réservation. pannesAvantReponse simule des réponses perdues (la demande, elle, a abouti).
     */
    static class FausseAgence implements Agence {
        final String nom;
        final BigDecimal prix;
        boolean eteinte;
        int pannesAvantReponse;
        final Map<String, Reservation> parCle = new HashMap<>();
        final List<String> envois = new ArrayList<>();

        FausseAgence(String nom, String prix) {
            this.nom = nom;
            this.prix = new BigDecimal(prix);
        }

        public String nom() {
            return nom;
        }

        private Offre offre(String id) {
            return new Offre(id, nom, "peyrou", "Montpellier", J5, J8, 2, 3, prix);
        }

        public ResultatAgence rechercher(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {
            if (eteinte) {
                throw new AgenceInjoignable(nom, new ConnectException());
            }
            if (!arrivee.isBefore(depart)) {
                throw new RefusAgence(nom, 400, "La date de départ doit être après la date d'arrivée");
            }
            return new ResultatAgence(List.of(offre("peyrou-1")), List.of(new Incident("comedie", "injoignable")));
        }

        public Offre consulter(String offreId) {
            return offre(offreId);
        }

        public ResultatReservation reserver(String offreId, String client, LocalDate arrivee, LocalDate depart,
                                            String cle) {
            envois.add(cle);
            boolean nouvelle = !parCle.containsKey(cle);
            Reservation r = parCle.computeIfAbsent(cle, k -> new Reservation("peyrou-R-" + parCle.size(), nom,
                    offreId, "peyrou", client, arrivee, depart, "CONFIRMEE", "\"v1\""));
            if (pannesAvantReponse > 0) {
                pannesAvantReponse--;
                throw new AgenceInjoignable(nom, new ConnectException());   // la réponse s'est perdue
            }
            return new ResultatReservation(r, nouvelle);
        }

        public Reservation consulterReservation(String reference) {
            return parCle.values().stream().filter(r -> r.reference().equals(reference)).findFirst()
                    .orElseThrow(() -> new RefusAgence(nom, 404, "inconnue"));
        }

        public Reservation modifierReservation(String reference, String version, String client,
                                               LocalDate arrivee, LocalDate depart) {
            envois.add("modifier " + reference + " " + version);
            return consulterReservation(reference);
        }

        public void annulerReservation(String reference) {
            envois.add("annuler " + reference);
        }
    }

    private final FausseAgence voyagessud = new FausseAgence("voyagessud", "97.90");
    private final FausseAgence evasionplus = new FausseAgence("evasionplus", "111.25");
    private final ServiceComparateur service = new ServiceComparateur(List.of(evasionplus, voyagessud));

    @Test
    void agregeLesAgencesEtClasseDuMoinsCherAuPlusCher() {
        ResultatComparaison r = service.comparer("Montpellier", J5, J8, 2);
        assertEquals(List.of("voyagessud", "evasionplus"), r.offres().stream().map(Offre::agence).toList());
        assertEquals(List.of("evasionplus / comedie", "voyagessud / comedie"),
                r.hotelsAbsents().stream().map(Incident::source).sorted().toList());
    }

    @Test
    void uneAgenceAbsenteNEmpechePasDeRendreLesAutresEtElleEstNommee() {
        evasionplus.eteinte = true;
        ResultatComparaison r = service.comparer("Montpellier", J5, J8, 2);
        assertEquals(1, r.offres().size());
        assertEquals("evasionplus", r.agencesAbsentes().get(0).source());
    }

    @Test
    void siToutesRefusentLaDemandeLeRefusEstRelaye() {
        assertThrows(RefusAgence.class, () -> service.comparer("Montpellier", J8, J5, 2));
    }

    @Test
    void uneReponsePerdueEstRetenteeAvecLaMemeCleSansDoublon() {
        voyagessud.pannesAvantReponse = 1;
        DemandeReservation d = DemandeReservation.nouvelle("voyagessud", "peyrou-1", "Ada", J5, J8);
        ResultatReservation r = service.reserver(d);
        assertEquals(List.of(d.cle(), d.cle()), voyagessud.envois);
        assertFalse(r.creee());                  // la première avait abouti : rien de recréé
        assertEquals(1, voyagessud.parCle.size());
    }

    @Test
    void rejouerUneDemandeRendLaMemeReservation() {
        DemandeReservation d = DemandeReservation.nouvelle("voyagessud", "peyrou-1", "Ada", J5, J8);
        ResultatReservation premiere = service.reserver(d);
        ResultatReservation rejeu = service.reserver(d);
        assertTrue(premiere.creee());
        assertFalse(rejeu.creee());
        assertEquals(premiere.reservation().reference(), rejeu.reservation().reference());
        // deux demandes distinctes ont deux clés distinctes
        DemandeReservation autre = DemandeReservation.nouvelle("voyagessud", "peyrou-1", "Ada", J5, J8);
        assertFalse(autre.cle().equals(d.cle()));
    }

    @Test
    void laModificationPartDeLaVersionLueEtVaALAgenceDeLaReservation() {
        Reservation r = service.reserver(DemandeReservation.nouvelle("evasionplus", "peyrou-1", "Ada", J5, J8))
                .reservation();
        service.modifierReservation(r, "Bob", null, null);
        service.annulerReservation(r);
        assertEquals(List.of("modifier " + r.reference() + " \"v1\"", "annuler " + r.reference()),
                evasionplus.envois.subList(1, 3));
        assertTrue(voyagessud.envois.isEmpty());
    }

    @Test
    void uneAgenceNonConfigureeEstSignalee() {
        assertThrows(AgenceInconnue.class, () -> service.consulterReservation("inconnue", "R-1"));
    }
}
