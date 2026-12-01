package reservation.util;

import java.util.*;

import reservation.model.*;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

/** Stockage local des données dans un fichier (utilisé quand Oracle n'est pas disponible). */
public class LocalStore implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final File FICHIER = new File(
            System.getenv("DATA_DIR") != null ? System.getenv("DATA_DIR") : System.getProperty("user.home"),
            "reservation_salles_data.ser");
    private static LocalStore instance;

    public final List<Utilisateur> utilisateurs = new ArrayList<>();
    public final List<Salle> salles = new ArrayList<>();
    public final List<Reservation> reservations = new ArrayList<>();
    public final List<Notification> notifications = new ArrayList<>();
    public List<Reclamation> reclamations = new ArrayList<>();
    /** Enseignant -> son nom dans l'emploi du temps de la FSM (ex. « F.OUAJA »). */
    public Map<Integer, String> nomsEmploi = new HashMap<>();
    /** Cours où l'enseignant a confirmé sa présence : « date|salle|début ». */
    public Set<String> presencesCours = new HashSet<>();
    /** Cours libérés déjà signalés par une notification. */
    public Set<String> coursLiberesNotifies = new HashSet<>();
    /** Salle -> jeton secret de son QR code de présence. */
    public Map<String, String> jetonsSalles = new HashMap<>();
    /** Réclamation -> technicien qui la traite ; photo après réparation ; date de réparation. */
    public Map<Integer, Integer> reclamTechnicien = new HashMap<>();
    public Map<Integer, String> reclamPhoto = new HashMap<>();
    public Map<Integer, String> reclamRepareLe = new HashMap<>();
    /** Clubs de la FSM ; réservation -> club qui organise l'événement ; événement -> étudiants inscrits. */
    public List<Club> clubs = new ArrayList<>();
    public Map<Integer, Integer> reservClub = new HashMap<>();
    public Map<Integer, Set<Integer>> participants = new HashMap<>();
    private int compteur = 0;

    private LocalStore() { }

    public static synchronized LocalStore get() {
        if (instance == null) {
            byte[] donnees = BaseEnLigne.active() ? BaseEnLigne.lire() : null;
            if (donnees == null && FICHIER.exists()) {
                try { donnees = java.nio.file.Files.readAllBytes(FICHIER.toPath()); } catch (IOException e) { donnees = null; }
            }
            if (donnees != null) {
                try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(donnees))) {
                    instance = (LocalStore) in.readObject();
                    if (instance.reclamations == null) instance.reclamations = new ArrayList<>();   // ancien fichier
                    if (instance.nomsEmploi == null) instance.nomsEmploi = new HashMap<>();
                    if (instance.presencesCours == null) instance.presencesCours = new HashSet<>();
                    if (instance.coursLiberesNotifies == null) instance.coursLiberesNotifies = new HashSet<>();
                    if (instance.jetonsSalles == null) instance.jetonsSalles = new HashMap<>();
                    if (instance.reclamTechnicien == null) instance.reclamTechnicien = new HashMap<>();
                    if (instance.reclamPhoto == null) instance.reclamPhoto = new HashMap<>();
                    if (instance.reclamRepareLe == null) instance.reclamRepareLe = new HashMap<>();
                    if (instance.clubs == null) instance.clubs = new ArrayList<>();
                    if (instance.reservClub == null) instance.reservClub = new HashMap<>();
                    if (instance.participants == null) instance.participants = new HashMap<>();
                } catch (Exception e) {
                    instance = null;
                }
            }
            if (instance == null) {
                instance = new LocalStore();
                instance.donneesDeTest();
                instance.sauvegarder();
            }
        }
        return instance;
    }

    public synchronized int nouvelId() { return ++compteur; }

    public synchronized void sauvegarder() {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            try (ObjectOutputStream out = new ObjectOutputStream(b)) { out.writeObject(this); }
            if (BaseEnLigne.active()) BaseEnLigne.ecrire(b.toByteArray());     // site en ligne : base PostgreSQL
            else java.nio.file.Files.write(FICHIER.toPath(), b.toByteArray());
        } catch (Exception e) {
            System.err.println("Sauvegarde impossible : " + e.getMessage());
        }
    }

    private void donneesDeTest() {
        String mdpAdmin = System.getenv("ADMIN_PASSWORD");
        String admin = PasswordUtil.hacher(mdpAdmin != null && !mdpAdmin.isBlank() ? mdpAdmin : "admin123"),
               prof = PasswordUtil.hacher("prof123"), etud = PasswordUtil.hacher("etud123");
        utilisateurs.add(new Administrateur(nouvelId(), "Admin", "FSM", "admin@fsm.tn", admin, true));
        if (!BaseEnLigne.active()) {   // comptes d'exemple seulement en local ; en ligne, chacun crée son compte
        utilisateurs.add(new Enseignant(nouvelId(), "Ben Ali", "Mohamed", "prof@fsm.tn", prof, true));
        utilisateurs.add(new Etudiant(nouvelId(), "Rjab", "Ameni", "ameni@fsm.tn", etud, true));
        utilisateurs.add(new Etudiant(nouvelId(), "Jebabli", "Youssef", "youssef@fsm.tn", etud, true));
        utilisateurs.add(new Etudiant(nouvelId(), "Azzouzi", "Sirine", "sirine@fsm.tn", etud, true));
        }
        // salles réelles de la FSM, tirées des emplois du temps (capacité estimée, modifiable par l'admin)
        for (String n : EmploiDuTemps.get().getSalles()) {
            TypeSalle t = n.contains("AMPHI") ? TypeSalle.AMPHI
                    : n.matches(".*(LABO|TP|INFO|PHYS|CHIM|SIGNAL|LAB|ELEC).*") ? TypeSalle.LABO : TypeSalle.SALLE_COURS;
            salles.add(new Salle(nouvelId(), n, t, t == TypeSalle.AMPHI ? 200 : t == TypeSalle.LABO ? 25 : 40, "Capacité estimée", false));
        }
        if (salles.isEmpty()) {   // pas d'emplois du temps : salles d'exemple
            salles.add(new Salle(nouvelId(), "Salle A1", TypeSalle.SALLE_COURS, 40, "Tableau, Data show", false));
            salles.add(new Salle(nouvelId(), "Salle A2", TypeSalle.SALLE_COURS, 30, "Tableau", false));
            salles.add(new Salle(nouvelId(), "Labo Info 1", TypeSalle.LABO, 25, "25 PC, Data show", false));
            salles.add(new Salle(nouvelId(), "Amphi B", TypeSalle.AMPHI, 200, "Micro, Data show", false));
        }
    }
}
