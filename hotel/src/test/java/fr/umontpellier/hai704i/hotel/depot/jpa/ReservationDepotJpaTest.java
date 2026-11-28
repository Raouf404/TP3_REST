package fr.umontpellier.hai704i.hotel.depot.jpa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import fr.umontpellier.hai704i.hotel.domaine.Reservation;
import fr.umontpellier.hai704i.hotel.domaine.StatutReservation;

/** La réalisation JPA rend exactement ce qu'on lui a confié (H2 en mémoire, isolée par test). */
@DataJpaTest
class ReservationDepotJpaTest {

    @Autowired
    ReservationTable table;

    private static Reservation reservation(String ref, String cle) {
        return new Reservation(ref, "1", "Ada", LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 8),
                "a1", cle, 1, StatutReservation.CONFIRMEE);
    }

    @Test
    void allerRetourSansPerte() {
        ReservationDepotJpa depot = new ReservationDepotJpa(table);
        Reservation r = reservation("R-1", "cle-1");
        depot.enregistrer(r);
        assertEquals(r, depot.parReference("R-1").orElseThrow());
        assertEquals(r, depot.parCle("a1", "cle-1").orElseThrow());
        assertEquals(1, depot.pourOffre("1").size());

        Reservation v2 = depot.enregistrer(r.annulee());
        assertEquals(v2, depot.parReference("R-1").orElseThrow());
    }

    @Test
    void laBaseRefuseDeuxReservationsPourLaMemeCleEtLaMemeAgence() {
        ReservationDepotJpa depot = new ReservationDepotJpa(table);
        depot.enregistrer(reservation("R-1", "cle-1"));
        assertThrows(DataIntegrityViolationException.class, () -> {
            depot.enregistrer(reservation("R-2", "cle-1"));
            table.flush();
        });
    }
}
