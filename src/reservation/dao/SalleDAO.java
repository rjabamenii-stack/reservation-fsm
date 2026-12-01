package reservation.dao;

import reservation.model.Salle;
import reservation.model.TypeSalle;
import reservation.util.DBConnection;
import reservation.util.LocalStore;
import reservation.util.Sequence;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class SalleDAO {

    static Salle lire(ResultSet rs, String p) throws SQLException {
        return new Salle(rs.getInt(p + "id"), rs.getString(p + "nom"), TypeSalle.valueOf(rs.getString(p + "type")),
                rs.getInt(p + "capacite"), rs.getString(p + "equipements"), rs.getBoolean(p + "en_maintenance"));
    }

    public void ajouter(Salle s) throws SQLException {
        if (DBConnection.estLocal()) { LocalStore L = LocalStore.get(); s.setId(L.nouvelId()); L.salles.add(s); L.sauvegarder(); return; }
        s.setId(Sequence.suivant("seq_salle"));
        String sql = "INSERT INTO salle (id, nom, type, capacite, equipements, en_maintenance) VALUES (?,?,?,?,?,?)";
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(sql)) {
            ps.setInt(1, s.getId());
            ps.setString(2, s.getNom());
            ps.setString(3, s.getType().name());
            ps.setInt(4, s.getCapacite());
            ps.setString(5, s.getEquipements());
            ps.setInt(6, s.isEnMaintenance() ? 1 : 0);
            ps.executeUpdate();
        }
    }

    public void modifier(Salle s) throws SQLException {
        if (DBConnection.estLocal()) { LocalStore L = LocalStore.get(); for (int i = 0; i < L.salles.size(); i++) if (L.salles.get(i).getId() == s.getId()) L.salles.set(i, s); for (reservation.model.Reservation r : L.reservations) if (r.getSalle().getId() == s.getId()) r.setSalle(s); for (reservation.model.Reclamation c : L.reclamations) if (c.getSalle().getId() == s.getId()) c.setSalle(s); L.sauvegarder(); return; }
        String sql = "UPDATE salle SET nom=?, type=?, capacite=?, equipements=?, en_maintenance=? WHERE id=?";
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(sql)) {
            ps.setString(1, s.getNom());
            ps.setString(2, s.getType().name());
            ps.setInt(3, s.getCapacite());
            ps.setString(4, s.getEquipements());
            ps.setInt(5, s.isEnMaintenance() ? 1 : 0);
            ps.setInt(6, s.getId());
            ps.executeUpdate();
        }
    }

    public void supprimer(int id) throws SQLException {
        if (DBConnection.estLocal()) { LocalStore L = LocalStore.get(); L.salles.removeIf(s -> s.getId() == id); L.reservations.removeIf(r -> r.getSalle().getId() == id); L.reclamations.removeIf(c -> c.getSalle().getId() == id); L.sauvegarder(); return; }
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement("DELETE FROM salle WHERE id=?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    public List<Salle> listerToutes() throws SQLException {
        if (DBConnection.estLocal()) { LocalStore L = LocalStore.get(); List<Salle> l = new ArrayList<>(L.salles); l.sort(java.util.Comparator.comparing(Salle::getNom)); return l; }
        List<Salle> liste = new ArrayList<>();
        try (Statement st = DBConnection.getConnexion().createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM salle ORDER BY nom")) {
            while (rs.next()) liste.add(lire(rs, ""));
        }
        return liste;
    }
}
