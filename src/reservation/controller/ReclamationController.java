package reservation.controller;

import reservation.dao.NotificationDAO;
import reservation.dao.ReclamationDAO;
import reservation.model.*;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

/** Gestion des réclamations sur l'état des salles. */
public class ReclamationController {
    public static final int DESCRIPTION_MIN = 10;
    private final ReclamationDAO reclamationDAO = new ReclamationDAO();
    private final NotificationDAO notificationDAO = new NotificationDAO();

    /** Règles : salle et type obligatoires, description d'au moins 10 caractères,
     *  quantité positive pour les chaises/tables, et pas de doublon d'un problème déjà signalé et non résolu. */
    public Reclamation signaler(Utilisateur u, Salle salle, TypeProbleme type, int quantite, String description)
            throws ReservationException, SQLException {
        if (salle == null || type == null) throw new ReservationException("Choisissez la salle et le type de problème.");
        if (description == null || description.trim().length() < DESCRIPTION_MIN)
            throw new ReservationException("Décrivez le problème (au moins " + DESCRIPTION_MIN + " caractères).");
        boolean avecQuantite = type == TypeProbleme.CHAISES || type == TypeProbleme.TABLES;
        if (avecQuantite && quantite <= 0)
            throw new ReservationException("Indiquez le nombre de " + (type == TypeProbleme.CHAISES ? "chaises" : "tables") + " manquantes.");
        for (Reclamation c : reclamationDAO.listerNonResolues())
            if (c.getSalle().getId() == salle.getId() && c.getType() == type)
                throw new ReservationException("Ce problème est déjà signalé pour " + salle.getNom() + " et il est en cours de traitement.");
        Reclamation c = new Reclamation(0, u, salle, type, avecQuantite ? quantite : 0, description.trim(),
                LocalDateTime.now(), StatutReclamation.OUVERTE, null);
        reclamationDAO.ajouter(c);
        return c;
    }

    /** L'administrateur fait avancer la réclamation : OUVERTE -> EN_COURS -> RESOLUE. L'auteur est notifié. */
    public void changerStatut(Reclamation c, StatutReclamation statut, String reponse)
            throws ReservationException, SQLException {
        if (c.getStatut() == StatutReclamation.RESOLUE) throw new ReservationException("Cette réclamation est déjà résolue.");
        if (statut == StatutReclamation.OUVERTE || statut == c.getStatut())
            throw new ReservationException("Changement de statut impossible.");
        reclamationDAO.changerStatut(c, statut, reponse);
        String msg = "Votre réclamation (" + c.getType().getLibelle() + ", " + c.getSalle().getNom() + ") est "
                + (statut == StatutReclamation.EN_COURS ? "prise en charge." : "résolue.")
                + (reponse != null && !reponse.isBlank() ? " Réponse : " + reponse.trim() : "");
        notificationDAO.envoyer(c.getUtilisateur().getId(), msg);
    }

    public List<Reclamation> mesReclamations(Utilisateur u) throws SQLException { return reclamationDAO.listerParUtilisateur(u.getId()); }
    public List<Reclamation> toutes() throws SQLException { return reclamationDAO.listerToutes(); }
    public List<Reclamation> nonResolues() throws SQLException { return reclamationDAO.listerNonResolues(); }
}
