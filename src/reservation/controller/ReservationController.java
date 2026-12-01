package reservation.controller;

import reservation.dao.NotificationDAO;
import reservation.dao.ReservationDAO;
import reservation.dao.SalleDAO;
import reservation.model.*;
import reservation.util.EmploiDuTemps;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class ReservationController {
    private final ReservationDAO reservationDAO = new ReservationDAO();
    private final SalleDAO salleDAO = new SalleDAO();
    private final NotificationDAO notificationDAO = new NotificationDAO();
    private static final DateTimeFormatter FD = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private String decrire(Reservation r) {
        return r.getSalle().getNom() + " le " + r.getDate().format(FD) + " de "
                + r.getHeureDebut() + " à " + r.getHeureFin();
    }

    /** Règle 10 : pas de réservation pendant un cours prévu dans l'emploi du temps de la FSM. */
    private void verifierEmploi(Reservation r) throws ReservationException {
        List<EmploiDuTemps.Cours> c = EmploiDuTemps.get().coursPendant(r.getSalle().getNom(), r.getDate(), r.getHeureDebut(), r.getHeureFin());
        if (!c.isEmpty())
            throw new ReservationException("Conflit avec l'emploi du temps : " + c.get(0).matiere + " (" + c.get(0).enseignant + ") de "
                    + c.get(0).debut + " à " + c.get(0).fin + " dans " + r.getSalle().getNom() + ".");
    }

    /** Réservations (en attente ou acceptées) d'une salle entre deux dates, pour le planning. */
    public List<Reservation> reservationsSalle(String nomSalle, LocalDate du, LocalDate au) throws SQLException {
        libererAbsents();
        List<Reservation> l = new ArrayList<>();
        for (Reservation r : reservationDAO.listerToutes())
            if (r.getSalle().getNom().equals(nomSalle) && !r.getDate().isBefore(du) && !r.getDate().isAfter(au)
                    && (r.getStatut() == Statut.ACCEPTEE || r.getStatut() == Statut.EN_ATTENTE)) l.add(r);
        return l;
    }

    /** Règle 9 : libère les réservations acceptées dont la présence n'a pas été confirmée à temps. */
    public void libererAbsents() throws SQLException {
        LocalDateTime maintenant = LocalDateTime.now();
        for (Reservation r : reservationDAO.listerParStatut(Statut.ACCEPTEE)) {
            if (ReglesReservation.doitEtreLiberee(r, maintenant)) {
                reservationDAO.changerStatut(r.getId(), Statut.LIBEREE, null);
                r.setStatut(Statut.LIBEREE);
                notificationDAO.envoyer(r.getUtilisateur().getId(), "Votre réservation " + decrire(r)
                        + " a été libérée : présence non confirmée dans les " + ReglesReservation.DELAI_CONFIRMATION_MIN + " minutes.");
            }
        }
    }

    public void confirmerPresence(Utilisateur u, Reservation r) throws ReservationException, SQLException {
        libererAbsents();
        ReglesReservation.verifierConfirmation(r, u, LocalDateTime.now());
        reservationDAO.confirmerPresence(r);
    }

    /** Recherche les salles libres (non en maintenance, capacité suffisante, sans réservation acceptée). */
    public List<Salle> rechercherSallesLibres(LocalDate date, LocalTime debut, LocalTime fin,
                                              TypeSalle type, int capaciteMin) throws SQLException {
        libererAbsents();
        List<Reservation> actives = reservationDAO.listerActivesParDate(date);
        List<Salle> libres = new ArrayList<>();
        for (Salle s : salleDAO.listerToutes()) {
            if (s.isEnMaintenance() || s.getCapacite() < capaciteMin) continue;
            if (type != null && s.getType() != type) continue;
            Reservation test = new Reservation(0, null, s, date, debut, fin, 0, null, null, null);
            if (ReglesReservation.conflits(test, actives, Statut.ACCEPTEE).isEmpty()
                    && EmploiDuTemps.get().coursPendant(s.getNom(), date, debut, fin).isEmpty()) libres.add(s);
        }
        return libres;
    }

    /** Crée une réservation en appliquant toutes les règles de gestion. Retourne le statut obtenu. */
    public Statut reserver(Utilisateur u, Salle salle, LocalDate date, LocalTime debut, LocalTime fin,
                           int nbParticipants, String motif) throws ReservationException, SQLException {
        Reservation r = new Reservation(0, u, salle, date, debut, fin, nbParticipants, motif, Statut.EN_ATTENTE, null);
        ReglesReservation.verifierNouvelle(r, reservationDAO.compterEnAttente(u.getId()), LocalDateTime.now());

        List<Reservation> actives = reservationDAO.listerActivesParDate(date);
        if (!ReglesReservation.conflits(r, actives, Statut.ACCEPTEE).isEmpty())          // règle 1
            throw new ReservationException("Conflit : la salle est déjà réservée sur ce créneau.");
        verifierEmploi(r);                                                             // règle 10

        if (u.getRole() == Role.ENSEIGNANT) {                                           // règle 5
            r.setStatut(Statut.ACCEPTEE);
            reservationDAO.ajouter(r);
            // Priorité enseignant : les demandes étudiantes en conflit sont refusées
            for (Reservation e : ReglesReservation.conflits(r, actives, Statut.EN_ATTENTE)) {
                refuser(e, "Salle attribuée en priorité à un enseignant");
            }
        } else {
            reservationDAO.ajouter(r);
        }
        return r.getStatut();
    }

    public void annuler(Reservation r) throws ReservationException, SQLException {
        ReglesReservation.verifierAnnulation(r, LocalDateTime.now());                    // règle 7
        reservationDAO.changerStatut(r.getId(), Statut.ANNULEE, null);
        r.setStatut(Statut.ANNULEE);
    }

    public void valider(Reservation r) throws ReservationException, SQLException {
        if (r.getStatut() != Statut.EN_ATTENTE)
            throw new ReservationException("Seules les demandes en attente peuvent être validées.");
        if (r.getSalle().isEnMaintenance())
            throw new ReservationException("La salle est en maintenance.");
        List<Reservation> actives = reservationDAO.listerActivesParDate(r.getDate());
        if (!ReglesReservation.conflits(r, actives, Statut.ACCEPTEE).isEmpty())
            throw new ReservationException("Conflit : la salle est déjà réservée sur ce créneau.");
        verifierEmploi(r);
        reservationDAO.changerStatut(r.getId(), Statut.ACCEPTEE, null);
        r.setStatut(Statut.ACCEPTEE);
        notificationDAO.envoyer(r.getUtilisateur().getId(), "Votre réservation " + decrire(r) + " est acceptée.");
        // Les autres demandes sur le même créneau sont refusées automatiquement
        for (Reservation e : ReglesReservation.conflits(r, actives, Statut.EN_ATTENTE)) {
            refuser(e, "Salle déjà attribuée sur ce créneau");
        }
    }

    public void refuser(Reservation r, String motif) throws ReservationException, SQLException {
        if (r.getStatut() != Statut.EN_ATTENTE)
            throw new ReservationException("Seules les demandes en attente peuvent être refusées.");
        if (motif == null || motif.isBlank()) throw new ReservationException("Veuillez indiquer le motif du refus.");
        reservationDAO.changerStatut(r.getId(), Statut.REFUSEE, motif);
        r.setStatut(Statut.REFUSEE);
        notificationDAO.envoyer(r.getUtilisateur().getId(),
                "Votre réservation " + decrire(r) + " est refusée. Motif : " + motif);
    }

    public List<Reservation> mesReservations(Utilisateur u) throws SQLException {
        libererAbsents();
        return reservationDAO.listerParUtilisateur(u.getId());
    }

    public List<Reservation> demandesEnAttente() throws SQLException {
        return reservationDAO.listerParStatut(Statut.EN_ATTENTE);
    }

    public List<Reservation> toutesLesReservations() throws SQLException {
        libererAbsents();
        return reservationDAO.listerToutes();
    }

    public List<Notification> notifications(Utilisateur u) throws SQLException {
        List<Notification> l = new ArrayList<>();
        for (Notification n : notificationDAO.listerParUtilisateur(u.getId()))   // copie : garder l'état « non lue » à l'affichage
            l.add(new Notification(n.getId(), n.getIdUtilisateur(), n.getMessage(), n.getDateEnvoi(), n.isLue()));
        notificationDAO.marquerToutesLues(u.getId());
        return l;
    }

    public java.util.Map<String, double[]> statistiques() throws SQLException {
        libererAbsents();
        return reservationDAO.statistiquesParSalle();
    }
}
