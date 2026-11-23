package fr.umontpellier.hai704i.agence.domaine.exceptions;

public class HotelInjoignable extends IncidentHotel {
    public HotelInjoignable(String hotel, Throwable cause) {
        super(hotel, "injoignable (" + cause.getClass().getSimpleName() + ")", cause);
    }
}
