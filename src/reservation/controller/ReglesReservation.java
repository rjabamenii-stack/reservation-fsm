package reservation.controller;

import reservation.model.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Règles de gestion du cahier des charges (indépendantes de la base de données). */
public class ReglesReservation {

    public static final int MAX_EN_ATTENTE_ETUDIANT = 2;
    public static final int DELAI_ANNULATION_HEURES = 2;
    public static final int DELAI_CONFIRMATION_MIN = 15;

    /** Vérifie les règles 2, 3, 4, 6 et 8 avant d'enregistrer une nouvelle réservation. */
    public static void verifierNouvelle(Reservation r, int nbEnAttente, LocalDateTime maintenant)
            throws ReservationException {
        if (r.getSalle() == null || r.getDate() == null || r.getHeureDebut() == null || r.getHeureFin() == null)
            throw new ReservationException("Veuillez choisir une salle, une date et un créneau.");
        if (!r.getHeureDebut().isBefore(r.getHeureFin()))                                   // règle 2
            throw new ReservationException("L'heure de début doit être avant l'heure de fin.");
        if (r.getSalle().isEnMaintenance())                                                 // règle 8
            throw new ReservationException("La salle " + r.getSalle().getNom() + " est en maintenance.");
        if (r.getNbParticipants() <= 0)
            throw new ReservationException("Le nombre de participants doit être positif.");
        if (r.getNbParticipants() > r.getSalle().getCapacite())                             // règle 3
            throw new ReservationException("Nombre de participants (" + r.getNbParticipants()
                    + ") supérieur à la capacité de la salle (" + r.getSalle().getCapacite() + ").");
        if (!r.getDebut().isAfter(maintenant))                                              // règle 4
            throw new ReservationException("Impossible de réserver une date ou une heure déjà passée.");
        if (r.getUtilisateur().getRole() == Role.ETUDIANT && nbEnAttente >= MAX_EN_ATTENTE_ETUDIANT) // règle 6
            throw new ReservationException("Vous avez déjà " + MAX_EN_ATTENTE_ETUDIANT
                    + " demandes en attente. Attendez leur traitement.");
    }

    /** Règle 1 : retourne les réservations de la liste qui ont le statut donné et chevauchent r. */
    public static List<Reservation> conflits(Reservation r, List<Reservation> existantes, Statut statut) {
        List<Reservation> res = new ArrayList<>();
        for (Reservation e : existantes) {
            if (e.getId() != r.getId() && e.getStatut() == statut && r.chevauche(e)) res.add(e);
        }
        return res;
    }

    /** Règle 9 : une réservation acceptée dont la présence n'est pas confirmée 15 minutes après le début est libérée. */
    public static boolean doitEtreLiberee(Reservation r, LocalDateTime maintenant) {
        return r.getStatut() == Statut.ACCEPTEE && !r.isPresenceConfirmee()
                && maintenant.isAfter(r.getDebut().plusMinutes(DELAI_CONFIRMATION_MIN));
    }

    /** La présence se confirme par l'auteur, entre le début et 15 minutes après. */
    public static void verifierConfirmation(Reservation r, Utilisateur u, LocalDateTime maintenant) throws ReservationException {
        if (r.getUtilisateur().getId() != u.getId()) throw new ReservationException("Cette réservation ne vous appartient pas.");
        if (r.getStatut() != Statut.ACCEPTEE) throw new ReservationException("Seule une réservation acceptée peut être confirmée.");
        if (r.isPresenceConfirmee()) throw new ReservationException("Votre présence est déjà confirmée.");
        if (maintenant.isBefore(r.getDebut()))
            throw new ReservationException("Vous pourrez confirmer votre présence à partir de " + r.getHeureDebut() + ".");
        if (maintenant.isAfter(r.getDebut().plusMinutes(DELAI_CONFIRMATION_MIN)))
            throw new ReservationException("Trop tard : la confirmation était possible jusqu'à " + r.getHeureDebut().plusMinutes(DELAI_CONFIRMATION_MIN) + ".");
    }

    /** Règle 7 : annulation au plus tard 2 heures avant le début. */
    public static void verifierAnnulation(Reservation r, LocalDateTime maintenant) throws ReservationException {
        if (r.getStatut() != Statut.EN_ATTENTE && r.getStatut() != Statut.ACCEPTEE)
            throw new ReservationException("Cette réservation ne peut plus être annulée.");
        if (maintenant.plusHours(DELAI_ANNULATION_HEURES).isAfter(r.getDebut()))
            throw new ReservationException("Annulation impossible : moins de "
                    + DELAI_ANNULATION_HEURES + " heures avant le début.");
    }
}
