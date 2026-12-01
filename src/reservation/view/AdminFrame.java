package reservation.view;

import reservation.controller.AdminController;
import reservation.controller.ReservationController;
import reservation.controller.ReservationException;
import reservation.model.*;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Espace administrateur. */
public class AdminFrame extends JFrame {
    private final ReservationController resCtrl = new ReservationController();
    private final AdminController adminCtrl = new AdminController();

    private final DefaultTableModel mDemandes = UI.modele("Demandeur", "Rôle", "Salle", "Date", "Début", "Fin", "Participants", "Motif");
    private final JTable tDemandes = UI.table(mDemandes);
    private List<Reservation> demandes = new ArrayList<>();

    private final DefaultTableModel mSalles = UI.modele("Nom", "Type", "Capacité", "Équipements", "État");
    private final JTable tSalles = UI.table(mSalles);
    private List<Salle> salles = new ArrayList<>();

    private final DefaultTableModel mUsers = UI.modele("Nom", "Prénom", "Email", "Rôle", "État");
    private final JTable tUsers = UI.table(mUsers);
    private List<Utilisateur> users = new ArrayList<>();

    private final DefaultTableModel mToutes = UI.modele("Utilisateur", "Salle", "Date", "Début", "Fin", "Statut");
    private final JTable tToutes = UI.table(mToutes);

    private final DefaultTableModel mStats = UI.modele("Salle", "Réservations acceptées", "Heures réservées");
    private final StatistiquesPanel graphique = new StatistiquesPanel();

    public AdminFrame(Utilisateur admin) {
        setTitle("Réservation de salles - Administration");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1050, 620);
        setLocationRelativeTo(null);

        JButton btnDeco = UI.bouton("Déconnexion", UI.ROUGE);
        btnDeco.addActionListener(e -> { dispose(); new LoginFrame().setVisible(true); });
        add(UI.entete("Administration", "Connecté : " + admin.getNomComplet(), btnDeco), BorderLayout.NORTH);

        JTabbedPane onglets = new JTabbedPane();
        onglets.addTab("Demandes en attente", ongletDemandes());
        onglets.addTab("Salles", ongletSalles());
        onglets.addTab("Utilisateurs", ongletUtilisateurs());
        onglets.addTab("Toutes les réservations", new JScrollPane(tToutes));
        onglets.addTab("Statistiques", ongletStats());
        onglets.addTab("Mon profil", new ProfilPanel(admin));
        onglets.addChangeListener(e -> charger(onglets.getSelectedIndex()));
        add(onglets, BorderLayout.CENTER);
        charger(0);
    }

    private JPanel avecBoutons(JComponent centre, JButton... boutons) {
        JPanel b = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        for (JButton x : boutons) b.add(x);
        JPanel p = new JPanel(new BorderLayout());
        p.add(new JScrollPane(centre), BorderLayout.CENTER);
        p.add(b, BorderLayout.SOUTH);
        return p;
    }

    private interface Action { void executer() throws Exception; }

    private void essayer(Action a) {
        try { a.executer(); }
        catch (ReservationException ex) { UI.erreur(this, ex.getMessage()); }
        catch (Exception ex) { UI.erreur(this, "Erreur base de données : " + ex.getMessage()); }
    }

    private void charger(int onglet) {
        essayer(() -> {
            switch (onglet) {
                case 0:
                    demandes = resCtrl.demandesEnAttente();
                    mDemandes.setRowCount(0);
                    for (Reservation r : demandes)
                        mDemandes.addRow(new Object[]{r.getUtilisateur().getNomComplet(), r.getUtilisateur().getRole(),
                                r.getSalle().getNom(), r.getDate().format(UI.FD), r.getHeureDebut(), r.getHeureFin(),
                                r.getNbParticipants(), r.getMotif()});
                    break;
                case 1:
                    salles = adminCtrl.listerSalles();
                    mSalles.setRowCount(0);
                    for (Salle s : salles)
                        mSalles.addRow(new Object[]{s.getNom(), s.getType(), s.getCapacite(), s.getEquipements(),
                                s.isEnMaintenance() ? "<html><b style='color:#be3232'>Maintenance</b></html>"
                                                    : "<html><b style='color:#288c46'>Disponible</b></html>"});
                    break;
                case 2:
                    users = adminCtrl.listerUtilisateurs();
                    mUsers.setRowCount(0);
                    for (Utilisateur u : users)
                        mUsers.addRow(new Object[]{u.getNom(), u.getPrenom(), u.getEmail(), u.getRole(),
                                u.isActif() ? "<html><b style='color:#288c46'>Actif</b></html>"
                                            : "<html><b style='color:#be3232'>Bloqué</b></html>"});
                    break;
                case 3:
                    mToutes.setRowCount(0);
                    for (Reservation r : resCtrl.toutesLesReservations())
                        mToutes.addRow(new Object[]{r.getUtilisateur().getNomComplet(), r.getSalle().getNom(),
                                r.getDate().format(UI.FD), r.getHeureDebut(), r.getHeureFin(), UI.statutHtml(r.getStatut())});
                    break;
                case 4:
                    Map<String, double[]> st = resCtrl.statistiques();
                    mStats.setRowCount(0);
                    for (Map.Entry<String, double[]> e : st.entrySet())
                        mStats.addRow(new Object[]{e.getKey(), (int) e.getValue()[0], String.format("%.1f h", e.getValue()[1])});
                    graphique.setDonnees(st);
                    break;
                default:
            }
        });
    }

    private JPanel ongletDemandes() {
        JButton btnValider = UI.bouton("Valider", UI.VERT);
        JButton btnRefuser = UI.bouton("Refuser", UI.ROUGE);
        btnValider.addActionListener(e -> {
            int l = tDemandes.getSelectedRow();
            if (l < 0) { UI.erreur(this, "Sélectionnez une demande."); return; }
            essayer(() -> { resCtrl.valider(demandes.get(l)); UI.info(this, "Demande validée."); });
            charger(0);
        });
        btnRefuser.addActionListener(e -> {
            int l = tDemandes.getSelectedRow();
            if (l < 0) { UI.erreur(this, "Sélectionnez une demande."); return; }
            String motif = JOptionPane.showInputDialog(this, "Motif du refus :");
            if (motif == null) return;
            essayer(() -> resCtrl.refuser(demandes.get(l), motif));
            charger(0);
        });
        return avecBoutons(tDemandes, btnValider, btnRefuser);
    }

    private JPanel ongletSalles() {
        JButton btnAjout = UI.bouton("Ajouter", UI.VERT);
        JButton btnModif = UI.bouton("Modifier", UI.BLEU);
        JButton btnSupp = UI.bouton("Supprimer", UI.ROUGE);
        btnAjout.addActionListener(e -> {
            Salle s = new SalleDialog(this, null).afficher();
            if (s != null) essayer(() -> adminCtrl.ajouterSalle(s));
            charger(1);
        });
        btnModif.addActionListener(e -> {
            int l = tSalles.getSelectedRow();
            if (l < 0) { UI.erreur(this, "Sélectionnez une salle."); return; }
            Salle s = new SalleDialog(this, salles.get(l)).afficher();
            if (s != null) essayer(() -> adminCtrl.modifierSalle(s));
            charger(1);
        });
        btnSupp.addActionListener(e -> {
            int l = tSalles.getSelectedRow();
            if (l < 0) { UI.erreur(this, "Sélectionnez une salle."); return; }
            if (JOptionPane.showConfirmDialog(this, "Supprimer la salle et ses réservations ?", "Confirmation",
                    JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)
                essayer(() -> adminCtrl.supprimerSalle(salles.get(l)));
            charger(1);
        });
        return avecBoutons(tSalles, btnAjout, btnModif, btnSupp);
    }

    private JPanel ongletUtilisateurs() {
        JButton btnActiver = UI.bouton("Activer", UI.VERT);
        JButton btnBloquer = UI.bouton("Bloquer", UI.ROUGE);
        JButton btnSupp = UI.bouton("Supprimer", UI.ROUGE);
        btnActiver.addActionListener(e -> etatCompte(true));
        btnBloquer.addActionListener(e -> etatCompte(false));
        btnSupp.addActionListener(e -> {
            int l = tUsers.getSelectedRow();
            if (l < 0) { UI.erreur(this, "Sélectionnez un utilisateur."); return; }
            if (JOptionPane.showConfirmDialog(this, "Supprimer cet utilisateur ?", "Confirmation",
                    JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)
                essayer(() -> adminCtrl.supprimerUtilisateur(users.get(l)));
            charger(2);
        });
        return avecBoutons(tUsers, btnActiver, btnBloquer, btnSupp);
    }

    private void etatCompte(boolean actif) {
        int l = tUsers.getSelectedRow();
        if (l < 0) { UI.erreur(this, "Sélectionnez un utilisateur."); return; }
        essayer(() -> adminCtrl.changerEtatCompte(users.get(l), actif));
        charger(2);
    }

    private JPanel ongletStats() {
        JPanel p = new JPanel(new GridLayout(1, 2));
        p.add(new JScrollPane(UI.table(mStats)));
        graphique.setBackground(Color.WHITE);
        p.add(graphique);
        return p;
    }
}
