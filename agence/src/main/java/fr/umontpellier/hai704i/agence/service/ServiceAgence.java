package fr.umontpellier.hai704i.agence.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import fr.umontpellier.hai704i.agence.domaine.Hotel;
import fr.umontpellier.hai704i.agence.domaine.Incident;
import fr.umontpellier.hai704i.agence.domaine.Offre;
import fr.umontpellier.hai704i.agence.domaine.Reservation;
import fr.umontpellier.hai704i.agence.domaine.ResultatRecherche;
import fr.umontpellier.hai704i.agence.domaine.ResultatReservation;
import fr.umontpellier.hai704i.agence.domaine.exceptions.AucunHotelDisponible;
import fr.umontpellier.hai704i.agence.domaine.exceptions.HotelTropLent;
import fr.umontpellier.hai704i.agence.domaine.exceptions.IncidentHotel;
import fr.umontpellier.hai704i.agence.domaine.exceptions.Introuvable;
import fr.umontpellier.hai704i.agence.domaine.exceptions.RefusHotel;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.beans.factory.annotation.Value;
/**
 * Compose plusieurs hôtels. Deux hôtels peuvent avoir une offre « 1 » : l'agence publie donc
 * des identifiants préfixés par le nom de l'hôtel (« peyrou-1 », « peyrou-R-1A2B3C4D »),
 * ce qui lui permet de savoir à quel hôtel renvoyer une consultation ou une réservation.
 */
@Service
public class ServiceAgence {

    private static final String SEPARATEUR = "-";

    private final List<Hotel> hotels;
    private final BigDecimal marge;

    ServiceAgence(List<Hotel> hotels, @Value("${agence.marge}") BigDecimal marge) {
        this.hotels = hotels;
        this.marge = marge;
    }

    /**
     * Interroge chaque hôtel ; une panne n'empêche pas d'utiliser les autres réponses.
     * - au moins un hôtel a répondu : les offres obtenues + les incidents nommés ;
     * - aucun n'a répondu mais l'un a refusé la demande : la faute est dans la demande, on relaie le refus ;
     * - aucun n'a répondu du tout : AucunHotelDisponible (problème en amont).
     */
    public ResultatRecherche rechercher(String ville, LocalDate arrivee, LocalDate depart, Integer personnes) {
        List<Offre> offres = new ArrayList<>();
        List<Incident> incidents = new ArrayList<>();
        RefusHotel refus = null;
        int reponses = 0;
        int delaisDepasses = 0;

        // shortcut: appels séquentiels, durée = somme des délais des hôtels lents ; paralléliser s'il y en a plusieurs.
        for (Hotel hotel : hotels) {
            try {
                for (Offre o : hotel.rechercher(ville, arrivee, depart, personnes)) {
                    offres.add(publiee(o));
                }
                reponses++;
            } catch (RefusHotel e) {
                refus = e;
                incidents.add(new Incident(hotel.nom(), "refus " + e.statut() + " : " + e.getMessage()));
            } catch (IncidentHotel e) {
                if (e instanceof HotelTropLent) {
                    delaisDepasses++;
                }
                incidents.add(new Incident(hotel.nom(), e.raison()));
            }
        }

        if (reponses == 0 && refus != null) {
            throw refus;
        }
        if (reponses == 0 && !incidents.isEmpty()) {
            throw new AucunHotelDisponible(incidents, delaisDepasses == incidents.size());
        }
        return new ResultatRecherche(offres, incidents);
    }

    public Offre consulter(String id) {
        Hotel hotel = hotelDe(id, "aucune offre d'identifiant " + id);
        return hotel.consulter(local(id))
                .map(this::publiee)
                .orElseThrow(() -> new Introuvable("aucune offre d'identifiant " + id));
    }

    /** La clé reçue du client (le comparateur) est transmise TELLE QUELLE à l'hôtel concerné. */
    public ResultatReservation reserver(String offreId, String client, LocalDate arrivee, LocalDate depart,
                                        String cleIdempotence) {
        Hotel hotel = hotelDe(offreId, "aucune offre d'identifiant " + offreId);
        ResultatReservation r = hotel.reserver(local(offreId), client, arrivee, depart, cleIdempotence);
        return new ResultatReservation(publiee(r.reservation()), r.creee());
    }

    /** La version (ETag) est relayée telle quelle : c'est l'hôtel qui juge si elle est périmée. */
    public Reservation modifierReservation(String reference, String version, String client,
                                           LocalDate arrivee, LocalDate depart) {
        Hotel hotel = hotelDe(reference, "aucune réservation de référence " + reference);
        return publiee(hotel.modifierReservation(local(reference), version, client, arrivee, depart));
    }

    public void annulerReservation(String reference) {
        hotelDe(reference, "aucune réservation de référence " + reference).annulerReservation(local(reference));
    }

    public Reservation consulterReservation(String reference) {
        Hotel hotel = hotelDe(reference, "aucune réservation de référence " + reference);
        return publiee(hotel.consulterReservation(local(reference)));
    }

    /** « peyrou-1 » → l'hôtel peyrou ; préfixe absent ou inconnu → Introuvable (404). */
    private Hotel hotelDe(String id, String siInconnu) {
        int i = id.indexOf(SEPARATEUR);
        String nom = i < 0 ? "" : id.substring(0, i);
        return hotels.stream().filter(h -> h.nom().equals(nom)).findFirst()
                .orElseThrow(() -> new Introuvable(siInconnu));
    }

    /** « peyrou-1 » → « 1 », l'identifiant que l'hôtel connaît. */
    private static String local(String id) {
        return id.substring(id.indexOf(SEPARATEUR) + 1);
    }

    private Offre publiee(Offre o) {
        BigDecimal prixAgence = o.prix()
                .multiply(BigDecimal.ONE.add(marge))
                .setScale(2, RoundingMode.HALF_UP);
        return new Offre(o.hotelId() + SEPARATEUR + o.id(), o.hotelId(), o.ville(), o.dateArrivee(),
                o.dateDepart(), o.nbrPersonne(), o.nbrEtoiles(), prixAgence, o.photo());
    }
    private static Reservation publiee(Reservation r) {
        return new Reservation(r.hotel() + SEPARATEUR + r.reference(), r.hotel() + SEPARATEUR + r.offreId(),
                r.hotel(), r.client(), r.arrivee(), r.depart(), r.statut(), r.version());
    }
}
