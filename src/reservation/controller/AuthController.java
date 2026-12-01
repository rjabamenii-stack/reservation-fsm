package reservation.controller;

import reservation.dao.UtilisateurDAO;
import reservation.model.Role;
import reservation.model.Utilisateur;
import reservation.util.PasswordUtil;

import java.sql.SQLException;

public class AuthController {
    private final UtilisateurDAO utilisateurDAO = new UtilisateurDAO();

    public Utilisateur connecter(String email, String motDePasse) throws ReservationException, SQLException {
        if (email.isBlank() || motDePasse.isBlank())
            throw new ReservationException("Veuillez saisir l'email et le mot de passe.");
        Utilisateur u = utilisateurDAO.trouverParEmail(email.trim());
        if (u == null || !u.getMotDePasse().equals(PasswordUtil.hacher(motDePasse)))
            throw new ReservationException("Email ou mot de passe incorrect.");
        if (!u.isActif())
            throw new ReservationException("Votre compte est bloqué. Contactez l'administrateur.");
        return u;
    }

    public Utilisateur inscrire(String nom, String prenom, String email, String motDePasse, Role role)
            throws ReservationException, SQLException {
        if (nom.isBlank() || prenom.isBlank() || email.isBlank())
            throw new ReservationException("Tous les champs sont obligatoires.");
        if (!email.matches("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$"))
            throw new ReservationException("Adresse email invalide.");
        if (motDePasse.length() < 6)
            throw new ReservationException("Le mot de passe doit contenir au moins 6 caractères.");
        if (role == Role.ADMIN)
            throw new ReservationException("Inscription administrateur non autorisée.");
        if (utilisateurDAO.trouverParEmail(email.trim()) != null)
            throw new ReservationException("Cet email est déjà utilisé.");
        Utilisateur u = UtilisateurDAO.creer(0, nom.trim(), prenom.trim(), email.trim(),
                PasswordUtil.hacher(motDePasse), role, true);
        utilisateurDAO.ajouter(u);
        return u;
    }

    public void modifierProfil(Utilisateur u, String nom, String prenom, String nouveauMdp)
            throws ReservationException, SQLException {
        if (nom.isBlank() || prenom.isBlank()) throw new ReservationException("Nom et prénom obligatoires.");
        u.setNom(nom.trim());
        u.setPrenom(prenom.trim());
        if (!nouveauMdp.isEmpty()) {
            if (nouveauMdp.length() < 6)
                throw new ReservationException("Le mot de passe doit contenir au moins 6 caractères.");
            u.setMotDePasse(PasswordUtil.hacher(nouveauMdp));
        }
        utilisateurDAO.modifier(u);
    }
}
