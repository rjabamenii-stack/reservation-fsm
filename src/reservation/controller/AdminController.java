package reservation.controller;

import reservation.dao.SalleDAO;
import reservation.dao.UtilisateurDAO;
import reservation.model.*;

import java.sql.SQLException;
import java.util.List;

public class AdminController {
    private final SalleDAO salleDAO = new SalleDAO();
    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAO();

    private void verifierSalle(Salle s) throws ReservationException {
        if (s.getNom() == null || s.getNom().isBlank()) throw new ReservationException("Le nom de la salle est obligatoire.");
        if (s.getCapacite() <= 0) throw new ReservationException("La capacité doit être positive.");
    }

    public void ajouterSalle(Salle s) throws ReservationException, SQLException { verifierSalle(s); salleDAO.ajouter(s); }
    public void modifierSalle(Salle s) throws ReservationException, SQLException { verifierSalle(s); salleDAO.modifier(s); }
    public void supprimerSalle(Salle s) throws SQLException { salleDAO.supprimer(s.getId()); }
    public List<Salle> listerSalles() throws SQLException { return salleDAO.listerToutes(); }

    /** L'administrateur crée les comptes techniciens (pas d'inscription libre pour ce rôle). */
    public void creerTechnicien(String nom, String prenom, String email, String motDePasse) throws ReservationException, SQLException {
        new AuthController().inscrire(nom, prenom, email, motDePasse, Role.TECHNICIEN);
    }

    public List<Utilisateur> listerUtilisateurs() throws SQLException { return utilisateurDAO.listerTous(); }

    public void changerEtatCompte(Utilisateur u, boolean actif) throws ReservationException, SQLException {
        if (u.getRole() == Role.ADMIN) throw new ReservationException("Impossible de bloquer un administrateur.");
        u.setActif(actif);
        utilisateurDAO.modifier(u);
    }

    public void supprimerUtilisateur(Utilisateur u) throws ReservationException, SQLException {
        if (u.getRole() == Role.ADMIN) throw new ReservationException("Impossible de supprimer un administrateur.");
        utilisateurDAO.supprimer(u.getId());
    }
}
