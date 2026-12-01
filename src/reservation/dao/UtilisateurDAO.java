package reservation.dao;

import reservation.model.*;
import reservation.util.DBConnection;
import reservation.util.LocalStore;
import reservation.util.Sequence;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class UtilisateurDAO {

    public static Utilisateur creer(int id, String nom, String prenom, String email, String mdp, Role role, boolean actif) {
        switch (role) {
            case ETUDIANT:   return new Etudiant(id, nom, prenom, email, mdp, actif);
            case ENSEIGNANT: return new Enseignant(id, nom, prenom, email, mdp, actif);
            case TECHNICIEN: return new Technicien(id, nom, prenom, email, mdp, actif);
            default:         return new Administrateur(id, nom, prenom, email, mdp, actif);
        }
    }

    static Utilisateur lire(ResultSet rs, String prefixe) throws SQLException {
        return creer(rs.getInt(prefixe + "id"), rs.getString(prefixe + "nom"), rs.getString(prefixe + "prenom"),
                rs.getString(prefixe + "email"), rs.getString(prefixe + "mot_de_passe"),
                Role.valueOf(rs.getString(prefixe + "role")), rs.getBoolean(prefixe + "actif"));
    }

    public Utilisateur trouverParEmail(String email) throws SQLException {
        if (DBConnection.estLocal()) { LocalStore L = LocalStore.get(); for (Utilisateur u : L.utilisateurs) if (u.getEmail().equalsIgnoreCase(email)) return u; return null; }
        String sql = "SELECT * FROM utilisateur WHERE email = ?";
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? lire(rs, "") : null;
            }
        }
    }

    public void ajouter(Utilisateur u) throws SQLException {
        if (DBConnection.estLocal()) { LocalStore L = LocalStore.get(); u.setId(L.nouvelId()); L.utilisateurs.add(u); L.sauvegarder(); return; }
        u.setId(Sequence.suivant("seq_utilisateur"));
        String sql = "INSERT INTO utilisateur (id, nom, prenom, email, mot_de_passe, role, actif) VALUES (?,?,?,?,?,?,?)";
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(sql)) {
            ps.setInt(7, u.isActif() ? 1 : 0);
            ps.setInt(1, u.getId());
            ps.setString(2, u.getNom());
            ps.setString(3, u.getPrenom());
            ps.setString(4, u.getEmail());
            ps.setString(5, u.getMotDePasse());
            ps.setString(6, u.getRole().name());
            ps.executeUpdate();
        }
    }

    public void modifier(Utilisateur u) throws SQLException {
        if (DBConnection.estLocal()) { LocalStore L = LocalStore.get(); for (int i = 0; i < L.utilisateurs.size(); i++) if (L.utilisateurs.get(i).getId() == u.getId()) L.utilisateurs.set(i, u); L.sauvegarder(); return; }
        String sql = "UPDATE utilisateur SET nom=?, prenom=?, email=?, mot_de_passe=?, actif=? WHERE id=?";
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement(sql)) {
            ps.setString(1, u.getNom());
            ps.setString(2, u.getPrenom());
            ps.setString(3, u.getEmail());
            ps.setString(4, u.getMotDePasse());
            ps.setInt(5, u.isActif() ? 1 : 0);
            ps.setInt(6, u.getId());
            ps.executeUpdate();
        }
    }

    public void supprimer(int id) throws SQLException {
        if (DBConnection.estLocal()) { LocalStore L = LocalStore.get(); L.utilisateurs.removeIf(u -> u.getId() == id); L.reservations.removeIf(r -> r.getUtilisateur().getId() == id); L.reclamations.removeIf(c -> c.getUtilisateur().getId() == id); L.sauvegarder(); return; }
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement("DELETE FROM utilisateur WHERE id=?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    public List<Utilisateur> listerTous() throws SQLException {
        if (DBConnection.estLocal()) { LocalStore L = LocalStore.get(); List<Utilisateur> l = new ArrayList<>(L.utilisateurs); l.sort(java.util.Comparator.comparing((Utilisateur u) -> u.getRole().name()).thenComparing(Utilisateur::getNom)); return l; }
        List<Utilisateur> liste = new ArrayList<>();
        try (Statement st = DBConnection.getConnexion().createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM utilisateur ORDER BY role, nom")) {
            while (rs.next()) liste.add(lire(rs, ""));
        }
        return liste;
    }
}
