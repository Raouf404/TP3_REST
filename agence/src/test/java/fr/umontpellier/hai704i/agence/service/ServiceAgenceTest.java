package fr.umontpellier.hai704i.agence.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.net.ConnectException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import fr.umontpellier.hai704i.agence.domaine.Hotel;
import fr.umontpellier.hai704i.agence.domaine.Offre;
import fr.umontpellier.hai704i.agence.domaine.Reservation;
import fr.umontpellier.hai704i.agence.domaine.ResultatRecherche;
import fr.umontpellier.hai704i.agence.domaine.ResultatReservation;
import fr.umontpellier.hai704i.agence.domaine.exceptions.AucunHotelDisponible;
import fr.umontpellier.hai704i.agence.domaine.exceptions.HotelInjoignable;
import fr.umontpellier.hai704i.agence.domaine.exceptions.Introuvable;
import fr.umontpellier.hai704i.agence.domaine.exceptions.RefusHotel;

/** Composition des hôtels, marge et identifiants, avec des hôtels simulés : ni réseau, ni Spring. */
class ServiceAgenceTest {

    private static final LocalDate J5 = LocalDate.of(2026, 12, 5);
    private static final LocalDate J8 = LocalDate.of(2026, 12, 8);

    /** Un hôtel en mémoire, qui note ce qu'on lui demande ; « enPanne » simule un hôtel éteint. */
    static class FauxHotel implements Hotel {
        final String nom;
        final boolean enPanne;
        final List<String> appels = new ArrayList<>();

        FauxHotel(String nom, boolean enPanne) {
            this.nom = nom;
            this.enPanne = enPanne;
        }

        private void panne() {
            if (enPanne) {
                throw new HotelInjoignable(nom, new ConnectException());
            }
        }

        private Offre offre() {
            return new Offre("1", nom, "Montpellier", J5.minusDays(4), J8.plusDays(20), 2, 3,
                    new BigDecimal("89.00"), null);
        }

        private Reservation reservation(String ref, String version) {
            return new Reservation(ref, "1", nom, "Ada", J5, J8, "CONFIRMEE", version);
        }

        public String nom() {
            return nom;
        }

        public List<Offre> rechercher(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {
            panne();
            return List.of(offre());
        }

        public Optional<Offre> consulter(String id) {
            panne();
            return id.equals("1") ? Optional.of(offre()) : Optional.empty();
        }

        public ResultatReservation reserver(String offreId, String client, LocalDate arrivee, LocalDate depart,
                                            String cle) {
            panne();
            appels.add("reserver " + offreId + " " + cle);
            return new ResultatReservation(reservation("R-1", "\"v1\""), true);
        }

        public Reservation consulterReservation(String reference) {
            panne();
            appels.add("consulter " + reference);
            return reservation(reference, "\"v1\"");
        }

        public Reservation modifierReservation(String reference, String version, String client,
                                               LocalDate arrivee, LocalDate depart) {
            panne();
            appels.add("modifier " + reference + " " + version);
            if (!"\"v1\"".equals(version)) {
                throw new RefusHotel(nom, 412, "version périmée");
            }
            return reservation(reference, "\"v2\"");
        }

        public void annulerReservation(String reference) {
            panne();
            appels.add("annuler " + reference);
        }
    }

    private final FauxHotel peyrou = new FauxHotel("peyrou", false);
    private final FauxHotel antigone = new FauxHotel("antigone", false);
    private final FauxHotel comedie = new FauxHotel("comedie", true);

    private ServiceAgence agence(Hotel... hotels) {
        return new ServiceAgence(List.of(hotels), new BigDecimal("0.10"));
    }

    @Test
    void appliqueSaMargeEtPrefixeLesIdentifiantsParLHotel() {
        ResultatRecherche r = agence(peyrou, antigone).rechercher("Montpellier", J5, J8, 2);
        assertEquals(List.of("peyrou-1", "antigone-1"), r.offres().stream().map(Offre::id).toList());
        assertEquals(new BigDecimal("97.90"), r.offres().get(0).prix());   // 89.00 + 10 %, arrondi au centime
    }

    @Test
    void unHotelEnPanneNEmpechePasDeRendreLesAutresEtIlEstNomme() {
        ResultatRecherche r = agence(peyrou, comedie).rechercher("Montpellier", J5, J8, 2);
        assertEquals(1, r.offres().size());
        assertEquals("comedie", r.incidents().get(0).hotel());
    }

    @Test
    void aucunHotelNeRepondCEstUnePanneEnAmont() {
        assertThrows(AucunHotelDisponible.class, () -> agence(comedie).rechercher("Montpellier", J5, J8, 2));
    }

    @Test
    void laReservationVaAuBonHotelAvecLIdLocalEtLaMemeCle() {
        ResultatReservation r = agence(peyrou, antigone).reserver("antigone-1", "Ada", J5, J8, "cle-1");
        assertEquals(List.of("reserver 1 cle-1"), antigone.appels);
        assertTrue(peyrou.appels.isEmpty());
        assertEquals("antigone-R-1", r.reservation().reference());
        assertEquals("antigone-1", r.reservation().offreId());
        assertEquals("\"v1\"", r.reservation().version());
    }

    @Test
    void modifierEtAnnulerSontRelayesAvecLaVersionTelleQuelle() {
        ServiceAgence agence = agence(peyrou, antigone);
        assertEquals("\"v2\"", agence.modifierReservation("peyrou-R-1", "\"v1\"", "Bob", null, null).version());
        RefusHotel refus = assertThrows(RefusHotel.class,
                () -> agence.modifierReservation("peyrou-R-1", "\"v0\"", "Bob", null, null));
        assertEquals(412, refus.statut());
        agence.annulerReservation("peyrou-R-1");
        assertEquals(List.of("modifier R-1 \"v1\"", "modifier R-1 \"v0\"", "annuler R-1"), peyrou.appels);
    }

    @Test
    void unIdentifiantSansHotelConnuEstIntrouvable() {
        ServiceAgence agence = agence(peyrou);
        assertThrows(Introuvable.class, () -> agence.consulter("inconnu-1"));
        assertThrows(Introuvable.class, () -> agence.consulterReservation("R-1"));
    }
}
