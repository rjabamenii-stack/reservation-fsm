package reservation.controller;

/** Erreur levée quand une règle de gestion n'est pas respectée. */
public class ReservationException extends Exception {
    public ReservationException(String message) { super(message); }
}
