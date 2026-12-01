package reservation.controller;

import reservation.dao.NotificationDAO;
import reservation.model.*;
import reservation.util.LocalStore;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Clubs de la FSM (règle 14) : un étudiant ou un enseignant demande la création d'un club,
 * l'administration le valide ; le responsable organise des événements dans les salles
 * (réservations soumises aux mêmes règles), les membres sont prévenus et les étudiants s'inscrivent.
 */
public class ClubController {
    private final LocalStore st = LocalStore.get();
    private final NotificationDAO notif = new NotificationDAO();
    private final ReservationController resCtrl = new ReservationController();
    private static final DateTimeFormatter FR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public Club club(int id) throws ReservationException {
        for (Club c : st.clubs) if (c.getId() == id) return c;
        throw new ReservationException("Club introuvable.");
    }

    public List<Club> clubs() { return st.clubs; }

    public Club demander(Utilisateur u, String nom, String description) throws ReservationException, SQLException {
        if (u.getRole() != Role.ETUDIANT && u.getRole() != Role.ENSEIGNANT)
            throw new ReservationException("Seuls les étudiants et les enseignants peuvent créer un club.");
        nom = nom == null ? "" : nom.trim(); description = description == null ? "" : description.trim();
        if (nom.length() < 3) throw new ReservationException("Le nom du club doit contenir au moins 3 caractères.");
        if (description.length() < 10) throw new ReservationException("Décrivez le club en une phrase (au moins 10 caractères).");
        for (Club c : st.clubs) if (c.getNom().equalsIgnoreCase(nom)) throw new ReservationException("Un club porte déjà ce nom.");
        Club c;
        synchronized (st) { c = new Club(st.nouvelId(), nom, description, u.getId()); st.clubs.add(c); st.sauvegarder(); }
        for (Utilisateur a : st.utilisateurs) if (a.getRole() == Role.ADMIN)
            notif.envoyer(a.getId(), "Nouvelle demande de club : « " + nom + " », par " + u.getNomComplet() + ".");
        return c;
    }

    public void valider(Club c) throws SQLException {
        c.setValide(true); st.sauvegarder();
        notif.envoyer(c.getResponsableId(), "Votre club « " + c.getNom() + " » est validé. Vous pouvez organiser des événements.");
    }

    public void refuser(Club c, String motif) throws SQLException {
        synchronized (st) { st.clubs.remove(c); st.sauvegarder(); }
        notif.envoyer(c.getResponsableId(), "Votre demande de club « " + c.getNom() + " » est refusée"
                + (motif == null || motif.isBlank() ? "." : " : " + motif.trim() + "."));
    }

    public boolean rejoindre(Utilisateur u, Club c) throws ReservationException {
        if (!c.isValide()) throw new ReservationException("Ce club n'est pas encore validé.");
        if (c.getResponsableId() == u.getId()) throw new ReservationException("Vous êtes le responsable de ce club.");
        boolean membre = !c.getMembres().remove(u.getId());
        if (membre) c.getMembres().add(u.getId());
        st.sauvegarder();
        return membre;
    }

    /** Le responsable réserve une salle pour un événement du club. */
    public Statut organiser(Utilisateur u, Club c, Salle salle, LocalDate date, LocalTime debut, LocalTime fin,
                            int places, String titre) throws ReservationException, SQLException {
        if (c.getResponsableId() != u.getId()) throw new ReservationException("Seul le responsable du club peut organiser un événement.");
        if (!c.isValide()) throw new ReservationException("Le club doit d'abord être validé par l'administration.");
        titre = titre == null ? "" : titre.trim();
        if (titre.length() < 3) throw new ReservationException("Donnez un titre à l'événement.");
        Statut s = resCtrl.reserver(u, salle, date, debut, fin, places, libelle(c) + " : " + titre);
        Reservation r = null;
        for (Reservation x : resCtrl.mesReservations(u))
            if (x.getUtilisateur().getId() == u.getId() && x.getSalle().getId() == salle.getId() && x.getDate().equals(date)
                    && x.getHeureDebut().equals(debut) && (r == null || x.getId() > r.getId())) r = x;
        if (r != null) {
            st.reservClub.put(r.getId(), c.getId());
            st.sauvegarder();
            if (s == Statut.ACCEPTEE) prevenirMembres(r);
        }
        return s;
    }

    /** Appelée quand l'administration accepte une réservation : si c'est un événement de club, les membres sont prévenus. */
    public void apresValidation(Reservation r) throws SQLException {
        if (st.reservClub.containsKey(r.getId())) prevenirMembres(r);
    }

    private void prevenirMembres(Reservation r) throws SQLException {
        Club c = clubDe(r); if (c == null) return;
        String msg = libelle(c) + " : « " + titre(r) + " », le " + r.getDate().format(FR) + " de "
                + r.getHeureDebut() + " à " + r.getHeureFin() + ", salle " + r.getSalle().getNom() + ".";
        for (int id : c.getMembres()) if (id != c.getResponsableId()) notif.envoyer(id, msg);
    }

    public Club clubDe(Reservation r) {
        Integer id = st.reservClub.get(r.getId());
        if (id == null) return null;
        for (Club c : st.clubs) if (c.getId() == id) return c;
        return null;
    }

    /** « Club Robotique » plutôt que « Club Club Robotique ». */
    public static String libelle(Club c) {
        return c.getNom().toLowerCase().startsWith("club") ? c.getNom() : "Club " + c.getNom();
    }

    public static String titre(Reservation r) {
        String m = r.getMotif() == null ? "" : r.getMotif();
        int i = m.indexOf(" : ");
        return i >= 0 ? m.substring(i + 3) : m;
    }

    /** Événements à venir (acceptés ou en attente), du plus proche au plus lointain. */
    public List<Reservation> evenements() throws SQLException {
        List<Reservation> res = new ArrayList<>();
        LocalDate auj = LocalDate.now();
        for (Reservation r : resCtrl.toutesLesReservations())
            if (st.reservClub.containsKey(r.getId()) && clubDe(r) != null && !r.getDate().isBefore(auj)
                    && (r.getStatut() == Statut.ACCEPTEE || r.getStatut() == Statut.EN_ATTENTE)) res.add(r);
        res.sort(Comparator.comparing(Reservation::getDebut));
        return res;
    }

    public Set<Integer> inscrits(Reservation r) {
        return st.participants.computeIfAbsent(r.getId(), k -> new LinkedHashSet<>());
    }

    /** Un utilisateur s'inscrit à un événement (ou se désinscrit), dans la limite des places réservées. */
    public boolean participer(Utilisateur u, Reservation r) throws ReservationException {
        if (!st.reservClub.containsKey(r.getId())) throw new ReservationException("Ce n'est pas un événement de club.");
        if (r.getStatut() != Statut.ACCEPTEE) throw new ReservationException("L'événement n'est pas encore confirmé par l'administration.");
        Set<Integer> ins = inscrits(r);
        if (ins.remove(u.getId())) { st.sauvegarder(); return false; }
        if (ins.size() >= r.getNbParticipants()) throw new ReservationException("L'événement est complet (" + r.getNbParticipants() + " places).");
        ins.add(u.getId()); st.sauvegarder();
        return true;
    }
}
