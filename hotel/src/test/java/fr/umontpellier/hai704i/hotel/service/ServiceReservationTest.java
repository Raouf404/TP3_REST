package fr.umontpellier.hai704i.hotel.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.umontpellier.hai704i.hotel.depot.memoire.OffreDepotMemoire;
import fr.umontpellier.hai704i.hotel.depot.memoire.ReservationDepotMemoire;
import fr.umontpellier.hai704i.hotel.domaine.Offre;
import fr.umontpellier.hai704i.hotel.domaine.Reservation;
import fr.umontpellier.hai704i.hotel.domaine.ResultatReservation;
import fr.umontpellier.hai704i.hotel.domaine.StatutReservation;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.AccesRefuse;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.DemandeInvalide;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.Introuvable;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.OffreDejaReservee;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.VersionManquante;
import fr.umontpellier.hai704i.hotel.domaine.exceptions.VersionPerimee;

/** Règles métier des réservations, sur les dépôts en mémoire : ni réseau, ni base, ni Spring. */
class ServiceReservationTest {

    private static final LocalDate J5 = LocalDate.of(2026, 12, 5);
    private static final LocalDate J8 = LocalDate.of(2026, 12, 8);

    private ReservationDepotMemoire reservations;
    private ServiceReservation service;

    @BeforeEach
    void preparer() {
        OffreDepotMemoire offres = new OffreDepotMemoire();
        offres.enregistrer(new Offre("1", "Montpellier", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31),
                2, 3, new BigDecimal("89.00"), null));
        reservations = new ReservationDepotMemoire();
        service = new ServiceReservation(new ServiceOffre(offres), reservations);
    }

    @Test
    void creeUneReservationConfirmeeEnVersion1() {
        ResultatReservation r = service.reserver("a1", null, "1", "Ada", J5, J8);
        assertTrue(r.creee());
        assertEquals(1, r.reservation().version());
        assertEquals(StatutReservation.CONFIRMEE, r.reservation().statut());
    }

    @Test
    void leRejeuDUneMemeCleRendLaMemeReservationSansEnCreerUneSeconde() {
        Reservation premiere = service.reserver("a1", "cle-1", "1", "Ada", J5, J8).reservation();
        ResultatReservation rejeu = service.reserver("a1", "cle-1", "1", "Ada", J5, J8);
        assertFalse(rejeu.creee());
        assertEquals(premiere.reference(), rejeu.reservation().reference());
        assertEquals(1, reservations.pourOffre("1").size());
    }

    @Test
    void laMemeCleChezUneAutreAgenceEstUneAutreDemande() {
        service.reserver("a1", "cle-1", "1", "Ada", J5, J8);
        // même clé, autre agence : nouvelle demande, mais la chambre est déjà prise
        assertThrows(OffreDejaReservee.class, () -> service.reserver("a2", "cle-1", "1", "Ada", J5, J8));
    }

    @Test
    void refuseUnSejourQuiChevaucheUnSejourConfirme() {
        service.reserver("a1", null, "1", "Ada", J5, J8);
        assertThrows(OffreDejaReservee.class,
                () -> service.reserver("a1", null, "1", "Bob", J8.minusDays(1), J8.plusDays(2)));
        // séjour qui commence le jour du départ : pas de chevauchement
        assertTrue(service.reserver("a1", null, "1", "Bob", J8, J8.plusDays(2)).creee());
    }

    @Test
    void refuseDesDatesIncoherentesOuHorsPeriodeEtUneOffreInconnue() {
        assertThrows(DemandeInvalide.class, () -> service.reserver("a1", null, "1", "Ada", J8, J5));
        assertThrows(DemandeInvalide.class,
                () -> service.reserver("a1", null, "1", "Ada", LocalDate.of(2026, 11, 28), J5));
        assertThrows(Introuvable.class, () -> service.reserver("a1", null, "99", "Ada", J5, J8));
    }

    @Test
    void uneAgenceNeLitPasLaReservationDUneAutre() {
        String ref = service.reserver("a1", null, "1", "Ada", J5, J8).reservation().reference();
        assertThrows(AccesRefuse.class, () -> service.consulter("a2", ref));
    }

    @Test
    void laModificationExigeLaVersionCouranteEtLIncremente() {
        String ref = service.reserver("a1", null, "1", "Ada", J5, J8).reservation().reference();
        assertThrows(VersionManquante.class, () -> service.modifier("a1", ref, null, "Bob", null, null));

        Reservation v2 = service.modifier("a1", ref, 1, "Bob", null, null);
        assertEquals(2, v2.version());
        assertEquals("Bob", v2.client());
        assertEquals(J5, v2.arrivee());   // champ absent : valeur gardée

        // un second client qui s'appuie encore sur v1 est refusé, rien n'est écrasé
        assertThrows(VersionPerimee.class, () -> service.modifier("a1", ref, 1, "Eve", null, null));
        assertEquals("Bob", service.consulter("a1", ref).client());
    }

    @Test
    void lAnnulationEstIdempotenteEtLibereLaChambre() {
        String ref = service.reserver("a1", null, "1", "Ada", J5, J8).reservation().reference();
        Reservation annulee = service.annuler("a1", ref);
        Reservation encore = service.annuler("a1", ref);
        assertEquals(StatutReservation.ANNULEE, encore.statut());
        assertEquals(annulee.version(), encore.version());   // la seconde annulation ne change rien
        assertTrue(service.reserver("a1", null, "1", "Bob", J5, J8).creee());
    }
}
