package fr.umontpellier.hai704i.agence.domaine.exceptions;

public class HotelEnPanne extends IncidentHotel {
    public HotelEnPanne(String hotel, String raison) {
        super(hotel, raison, null);
    }
}
