package reservation.dao;

import reservation.model.Notification;
import reservation.util.DBConnection;
import reservation.util.LocalStore;
import reservation.util.Sequence;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class NotificationDAO {

    public void envoyer(int idUtilisateur, String message) throws SQLException {
        if (DBConnection.estLocal()) { LocalStore L = LocalStore.get(); L.notifications.add(new Notification(L.nouvelId(), idUtilisateur, message, java.time.LocalDateTime.now(), false)); L.sauvegarder(); return; }
        String sql = "INSERT INTO notification (id, id_utilisateur, message) VALUES (?,?,?)";
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(sql)) {
            ps.setInt(1, Sequence.suivant("seq_notification"));
            ps.setInt(2, idUtilisateur);
            ps.setString(3, message);
            ps.executeUpdate();
        }
    }

    public List<Notification> listerParUtilisateur(int idUtilisateur) throws SQLException {
        if (DBConnection.estLocal()) { LocalStore L = LocalStore.get(); List<Notification> l = new ArrayList<>(); for (Notification n : L.notifications) if (n.getIdUtilisateur() == idUtilisateur) l.add(0, n); return l; }
        List<Notification> liste = new ArrayList<>();
        String sql = "SELECT * FROM notification WHERE id_utilisateur=? ORDER BY date_envoi DESC";
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(sql)) {
            ps.setInt(1, idUtilisateur);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    liste.add(new Notification(rs.getInt("id"), rs.getInt("id_utilisateur"), rs.getString("message"),
                            rs.getTimestamp("date_envoi").toLocalDateTime(), rs.getBoolean("lue")));
                }
            }
        }
        return liste;
    }

    public void marquerToutesLues(int idUtilisateur) throws SQLException {
        if (DBConnection.estLocal()) { LocalStore L = LocalStore.get(); for (Notification n : L.notifications) if (n.getIdUtilisateur() == idUtilisateur) n.setLue(true); L.sauvegarder(); return; }
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(
                "UPDATE notification SET lue=1 WHERE id_utilisateur=?")) {
            ps.setInt(1, idUtilisateur);
            ps.executeUpdate();
        }
    }
}
