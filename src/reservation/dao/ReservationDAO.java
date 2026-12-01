package reservation.dao;

import reservation.model.*;
import reservation.util.DBConnection;
import reservation.util.LocalStore;
import reservation.util.Sequence;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ReservationDAO {

    private static final String SELECT =
        "SELECT r.*, " +
        "u.id u_id, u.nom u_nom, u.prenom u_prenom, u.email u_email, u.mot_de_passe u_mot_de_passe, u.role u_role, u.actif u_actif, " +
        "s.id s_id, s.nom s_nom, s.type s_type, s.capacite s_capacite, s.equipements s_equipements, s.en_maintenance s_en_maintenance " +
        "FROM reservation r JOIN utilisateur u ON r.id_utilisateur = u.id JOIN salle s ON r.id_salle = s.id ";

    /** Mode local : filtre les réservations du fichier. */
    private List<Reservation> filtrer(java.util.function.Predicate<Reservation> condition) {
        List<Reservation> l = new ArrayList<>();
        for (Reservation r : LocalStore.get().reservations) if (condition.test(r)) l.add(r);
        l.sort(java.util.Comparator.comparing(Reservation::getDate).reversed().thenComparing(Reservation::getHeureDebut));
        return l;
    }

    private Reservation lire(ResultSet rs) throws SQLException {
        return new Reservation(rs.getInt("id"), UtilisateurDAO.lire(rs, "u_"), SalleDAO.lire(rs, "s_"),
                rs.getDate("date_res").toLocalDate(), LocalTime.parse(rs.getString("heure_debut")),
                LocalTime.parse(rs.getString("heure_fin")), rs.getInt("nb_participants"), rs.getString("motif"),
                Statut.valueOf(rs.getString("statut")), rs.getString("motif_refus"));
    }

    private Reservation lireAvecPresence(ResultSet rs) throws SQLException {
        Reservation r = lire(rs);
        r.setPresenceConfirmee(rs.getInt("presence_confirmee") == 1);
        return r;
    }

    public void confirmerPresence(Reservation r) throws SQLException {
        r.setPresenceConfirmee(true);
        if (DBConnection.estLocal()) { LocalStore.get().sauvegarder(); return; }
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(
                "UPDATE reservation SET presence_confirmee=1 WHERE id=?")) {
            ps.setInt(1, r.getId());
            ps.executeUpdate();
        }
    }

    private List<Reservation> executer(String sql, Object... params) throws SQLException {
        List<Reservation> liste = new ArrayList<>();
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) liste.add(lireAvecPresence(rs));
            }
        }
        return liste;
    }

    public void ajouter(Reservation r) throws SQLException {
        if (DBConnection.estLocal()) { LocalStore L = LocalStore.get(); r.setId(L.nouvelId()); L.reservations.add(r); L.sauvegarder(); return; }
        r.setId(Sequence.suivant("seq_reservation"));
        String sql = "INSERT INTO reservation (id, id_utilisateur, id_salle, date_res, heure_debut, heure_fin, " +
                     "nb_participants, motif, statut) VALUES (?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(sql)) {
            ps.setInt(1, r.getId());
            ps.setInt(2, r.getUtilisateur().getId());
            ps.setInt(3, r.getSalle().getId());
            ps.setDate(4, Date.valueOf(r.getDate()));
            ps.setString(5, r.getHeureDebut().toString());
            ps.setString(6, r.getHeureFin().toString());
            ps.setInt(7, r.getNbParticipants());
            ps.setString(8, r.getMotif());
            ps.setString(9, r.getStatut().name());
            ps.executeUpdate();
        }
    }

    public void changerStatut(int id, Statut statut, String motifRefus) throws SQLException {
        if (DBConnection.estLocal()) { LocalStore L = LocalStore.get(); for (Reservation r : L.reservations) if (r.getId() == id) { r.setStatut(statut); r.setMotifRefus(motifRefus); } L.sauvegarder(); return; }
        String sql = "UPDATE reservation SET statut=?, motif_refus=? WHERE id=?";
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(sql)) {
            ps.setString(1, statut.name());
            ps.setString(2, motifRefus);
            ps.setInt(3, id);
            ps.executeUpdate();
        }
    }

    public List<Reservation> listerParUtilisateur(int idUtilisateur) throws SQLException {
        if (DBConnection.estLocal()) { return filtrer(r -> r.getUtilisateur().getId() == idUtilisateur); }
        return executer(SELECT + "WHERE r.id_utilisateur=? ORDER BY r.date_res DESC, r.heure_debut", idUtilisateur);
    }

    public List<Reservation> listerParStatut(Statut statut) throws SQLException {
        if (DBConnection.estLocal()) { return filtrer(r -> r.getStatut() == statut); }
        return executer(SELECT + "WHERE r.statut=? ORDER BY r.date_res, r.heure_debut", statut.name());
    }

    public List<Reservation> listerToutes() throws SQLException {
        if (DBConnection.estLocal()) { return filtrer(r -> true); }
        return executer(SELECT + "ORDER BY r.date_res DESC, r.heure_debut");
    }

    /** Réservations encore actives (en attente ou acceptées) pour une date donnée. */
    public List<Reservation> listerActivesParDate(LocalDate date) throws SQLException {
        if (DBConnection.estLocal()) { return filtrer(r -> r.getDate().equals(date) && (r.getStatut() == Statut.EN_ATTENTE || r.getStatut() == Statut.ACCEPTEE)); }
        return executer(SELECT + "WHERE r.date_res=? AND r.statut IN ('EN_ATTENTE','ACCEPTEE')", Date.valueOf(date));
    }

    public int compterEnAttente(int idUtilisateur) throws SQLException {
        if (DBConnection.estLocal()) { return filtrer(r -> r.getUtilisateur().getId() == idUtilisateur && r.getStatut() == Statut.EN_ATTENTE).size(); }
        String sql = "SELECT COUNT(*) FROM reservation WHERE id_utilisateur=? AND statut='EN_ATTENTE'";
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(sql)) {
            ps.setInt(1, idUtilisateur);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /** Statistiques : nombre de réservations acceptées et heures réservées par salle. */
    public Map<String, double[]> statistiquesParSalle() throws SQLException {
        if (DBConnection.estLocal()) { LocalStore L = LocalStore.get(); Map<String, double[]> st = new LinkedHashMap<>(); for (Salle s : new SalleDAO().listerToutes()) st.put(s.getNom(), new double[]{0, 0}); for (Reservation r : L.reservations) if (r.getStatut() == Statut.ACCEPTEE && st.containsKey(r.getSalle().getNom())) { double[] v = st.get(r.getSalle().getNom()); v[0]++; v[1] += java.time.Duration.between(r.getHeureDebut(), r.getHeureFin()).toMinutes() / 60.0; } List<Map.Entry<String, double[]>> e = new ArrayList<>(st.entrySet()); e.sort((a, b) -> Double.compare(b.getValue()[0], a.getValue()[0])); Map<String, double[]> res = new LinkedHashMap<>(); for (Map.Entry<String, double[]> x : e) res.put(x.getKey(), x.getValue()); return res; }
        String sql = "SELECT s.nom, COUNT(r.id), " +
                     "NVL(SUM((TO_DATE(r.heure_fin,'HH24:MI') - TO_DATE(r.heure_debut,'HH24:MI')) * 24), 0) " +
                     "FROM salle s LEFT JOIN reservation r ON r.id_salle = s.id AND r.statut = 'ACCEPTEE' " +
                     "GROUP BY s.id, s.nom ORDER BY COUNT(r.id) DESC";
        Map<String, double[]> stats = new LinkedHashMap<>();
        try (Statement st = DBConnection.getConnexion().createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) stats.put(rs.getString(1), new double[]{rs.getInt(2), rs.getDouble(3)});
        }
        return stats;
    }
}
