package reservation.dao;

import reservation.model.*;
import reservation.util.DBConnection;
import reservation.util.LocalStore;
import reservation.util.Sequence;

import java.sql.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class ReclamationDAO {

    private static final String SELECT =
        "SELECT c.*, " +
        "u.id u_id, u.nom u_nom, u.prenom u_prenom, u.email u_email, u.mot_de_passe u_mot_de_passe, u.role u_role, u.actif u_actif, " +
        "s.id s_id, s.nom s_nom, s.type s_type, s.capacite s_capacite, s.equipements s_equipements, s.en_maintenance s_en_maintenance " +
        "FROM reclamation c JOIN utilisateur u ON c.id_utilisateur = u.id JOIN salle s ON c.id_salle = s.id ";

    private Reclamation lire(ResultSet rs) throws SQLException {
        return new Reclamation(rs.getInt("id"), UtilisateurDAO.lire(rs, "u_"), SalleDAO.lire(rs, "s_"),
                TypeProbleme.valueOf(rs.getString("type_probleme")), rs.getInt("quantite"), rs.getString("description"),
                rs.getTimestamp("date_creation").toLocalDateTime(), StatutReclamation.valueOf(rs.getString("statut")),
                rs.getString("reponse"));
    }

    private List<Reclamation> executer(String sql, Object... params) throws SQLException {
        List<Reclamation> l = new ArrayList<>();
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) l.add(lire(rs)); }
        }
        return l;
    }

    private List<Reclamation> filtrer(java.util.function.Predicate<Reclamation> condition) {
        List<Reclamation> l = new ArrayList<>();
        for (Reclamation c : LocalStore.get().reclamations) if (condition.test(c)) l.add(c);
        l.sort(Comparator.comparing(Reclamation::getDateCreation).reversed());
        return l;
    }

    public void ajouter(Reclamation c) throws SQLException {
        if (DBConnection.estLocal()) {
            LocalStore L = LocalStore.get();
            c.setId(L.nouvelId()); L.reclamations.add(c); L.sauvegarder(); return;
        }
        c.setId(Sequence.suivant("seq_reclamation"));
        String sql = "INSERT INTO reclamation (id, id_utilisateur, id_salle, type_probleme, quantite, description, statut) VALUES (?,?,?,?,?,?,?)";
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(sql)) {
            ps.setInt(1, c.getId());
            ps.setInt(2, c.getUtilisateur().getId());
            ps.setInt(3, c.getSalle().getId());
            ps.setString(4, c.getType().name());
            ps.setInt(5, c.getQuantite());
            ps.setString(6, c.getDescription());
            ps.setString(7, c.getStatut().name());
            ps.executeUpdate();
        }
    }

    public void changerStatut(Reclamation c, StatutReclamation statut, String reponse) throws SQLException {
        c.setStatut(statut);
        if (reponse != null && !reponse.isBlank()) c.setReponse(reponse.trim());
        if (DBConnection.estLocal()) { LocalStore.get().sauvegarder(); return; }
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(
                "UPDATE reclamation SET statut=?, reponse=? WHERE id=?")) {
            ps.setString(1, statut.name());
            ps.setString(2, c.getReponse());
            ps.setInt(3, c.getId());
            ps.executeUpdate();
        }
    }

    public List<Reclamation> listerParUtilisateur(int idUtilisateur) throws SQLException {
        if (DBConnection.estLocal()) return filtrer(c -> c.getUtilisateur().getId() == idUtilisateur);
        return executer(SELECT + "WHERE c.id_utilisateur=? ORDER BY c.date_creation DESC", idUtilisateur);
    }

    public List<Reclamation> listerToutes() throws SQLException {
        if (DBConnection.estLocal()) return filtrer(c -> true);
        return executer(SELECT + "ORDER BY c.date_creation DESC");
    }

    /** Réclamations encore ouvertes ou en cours (problèmes non réglés). */
    public List<Reclamation> listerNonResolues() throws SQLException {
        if (DBConnection.estLocal()) return filtrer(c -> c.getStatut() != StatutReclamation.RESOLUE);
        return executer(SELECT + "WHERE c.statut <> 'RESOLUE' ORDER BY c.date_creation DESC");
    }
}
