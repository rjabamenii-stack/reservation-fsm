package reservation.controller;

import reservation.dao.NotificationDAO;
import reservation.dao.ReclamationDAO;
import reservation.model.*;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import reservation.util.LocalStore;
import java.time.format.DateTimeFormatter;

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

    // ------------------------------------------------------------ technicien (règle 13)
    public static final int PHOTO_MAX = 600_000;          // photo compressée par le navigateur (data URL JPEG)
    private final LocalStore st = LocalStore.get();

    public Integer technicienDe(Reclamation c) { return st.reclamTechnicien.get(c.getId()); }
    public String photoApres(Reclamation c) { return st.reclamPhoto.get(c.getId()); }
    public String repareLe(Reclamation c) { return st.reclamRepareLe.get(c.getId()); }

    private String nomTechnicien(Reclamation c) {
        Integer id = technicienDe(c);
        if (id == null) return null;
        for (Utilisateur u : st.utilisateurs) if (u.getId() == id) return u.getNomComplet();
        return null;
    }

    /** Le technicien prend la réclamation : OUVERTE -> EN_COURS, elle lui est attribuée. */
    public void prendreEnCharge(Reclamation c, Utilisateur tech) throws ReservationException, SQLException {
        if (tech.getRole() != Role.TECHNICIEN) throw new ReservationException("Réservé aux techniciens.");
        if (c.getStatut() != StatutReclamation.OUVERTE) throw new ReservationException("Cette réclamation est déjà prise en charge.");
        synchronized (st) { st.reclamTechnicien.put(c.getId(), tech.getId()); st.sauvegarder(); }
        reclamationDAO.changerStatut(c, StatutReclamation.EN_COURS, "Prise en charge par le technicien " + tech.getNomComplet() + ".");
        notificationDAO.envoyer(c.getUtilisateur().getId(), "Votre réclamation (" + c.getType().getLibelle() + ", " + c.getSalle().getNom()
                + ") est prise en charge par le technicien " + tech.getNomComplet() + ".");
    }

    /** Le technicien termine la réparation, avec un commentaire et une photo « après ». L'auteur et l'administration sont prévenus. */
    public void marquerRepare(Reclamation c, Utilisateur tech, String commentaire, String photo) throws ReservationException, SQLException {
        if (tech.getRole() != Role.TECHNICIEN) throw new ReservationException("Réservé aux techniciens.");
        if (c.getStatut() == StatutReclamation.RESOLUE) throw new ReservationException("Cette réclamation est déjà résolue.");
        Integer t = technicienDe(c);
        if (t != null && t != tech.getId()) throw new ReservationException("Cette réclamation est traitée par un autre technicien.");
        if (commentaire == null || commentaire.trim().length() < 5) throw new ReservationException("Décrivez la réparation (au moins 5 caractères).");
        if (photo == null || !photo.startsWith("data:image/")) throw new ReservationException("Ajoutez une photo de la salle après réparation.");
        if (photo.length() > PHOTO_MAX) throw new ReservationException("Photo trop lourde.");
        synchronized (st) {
            st.reclamTechnicien.put(c.getId(), tech.getId());
            st.reclamPhoto.put(c.getId(), photo);
            st.reclamRepareLe.put(c.getId(), LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
            st.sauvegarder();
        }
        reclamationDAO.changerStatut(c, StatutReclamation.RESOLUE, "Réparé par " + tech.getNomComplet() + " : " + commentaire.trim());
        String msg = "Réparation terminée : " + c.getType().getLibelle() + " en " + c.getSalle().getNom()
                + " (technicien " + tech.getNomComplet() + "). " + commentaire.trim();
        notificationDAO.envoyer(c.getUtilisateur().getId(), msg);
        for (Utilisateur a : st.utilisateurs) if (a.getRole() == Role.ADMIN) notificationDAO.envoyer(a.getId(), msg);
    }

    /** Champs ajoutés au JSON d'une réclamation. */
    public String infosTechnicien(Reclamation c) {
        String n = nomTechnicien(c);
        return ",\"technicienId\":" + (technicienDe(c) == null ? "null" : technicienDe(c)) + ",\"technicien\":" + (n == null ? "null" : reservation.web.Json.str(n))
                + ",\"photo\":" + (photoApres(c) != null) + ",\"repareLe\":" + (repareLe(c) == null ? "null" : reservation.web.Json.str(repareLe(c)));
    }

    public List<Reclamation> mesReclamations(Utilisateur u) throws SQLException { return reclamationDAO.listerParUtilisateur(u.getId()); }
    public List<Reclamation> toutes() throws SQLException { return reclamationDAO.listerToutes(); }
    public List<Reclamation> nonResolues() throws SQLException { return reclamationDAO.listerNonResolues(); }
}
