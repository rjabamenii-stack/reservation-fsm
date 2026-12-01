package reservation.view;

import reservation.controller.ReservationController;
import reservation.controller.ReservationException;
import reservation.model.*;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Espace de l'étudiant et de l'enseignant. */
public class UtilisateurFrame extends JFrame {
    private final Utilisateur utilisateur;
    private final ReservationController ctrl = new ReservationController();

    // Onglet réserver
    private final JSpinner spDate = new JSpinner(new SpinnerDateModel());
    private final JComboBox<LocalTime> cbDebut = UI.creneaux(LocalTime.of(8, 30));
    private final JComboBox<LocalTime> cbFin = UI.creneaux(LocalTime.of(10, 0));
    private final JComboBox<String> cbType = new JComboBox<>(new String[]{"Tous", "SALLE_COURS", "LABO", "AMPHI"});
    private final JSpinner spParticipants = new JSpinner(new SpinnerNumberModel(10, 1, 500, 1));
    private final JTextField txtMotif = new JTextField(25);
    private final DefaultTableModel mSalles = UI.modele("Salle", "Type", "Capacité", "Équipements");
    private final JTable tSalles = UI.table(mSalles);
    private List<Salle> sallesLibres = new ArrayList<>();

    // Onglet mes réservations
    private final DefaultTableModel mRes = UI.modele("Salle", "Date", "Début", "Fin", "Participants", "Motif", "Statut", "Motif du refus");
    private final JTable tRes = UI.table(mRes);
    private List<Reservation> mesRes = new ArrayList<>();

    // Onglet notifications
    private final DefaultListModel<String> mNotif = new DefaultListModel<>();

    public UtilisateurFrame(Utilisateur u) {
        this.utilisateur = u;
        setTitle("Réservation de salles - " + u.getNomComplet());
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 600);
        setLocationRelativeTo(null);

        JButton btnDeco = UI.bouton("Déconnexion", UI.ROUGE);
        btnDeco.addActionListener(e -> { dispose(); new LoginFrame().setVisible(true); });
        String role = u.getRole() == Role.ENSEIGNANT ? "Espace enseignant" : "Espace étudiant";
        add(UI.entete("Bienvenue " + u.getNomComplet(), role, btnDeco), BorderLayout.NORTH);

        JTabbedPane onglets = new JTabbedPane();
        onglets.addTab("Réserver une salle", ongletReserver());
        onglets.addTab("Mes réservations", ongletMesReservations());
        onglets.addTab("Notifications", ongletNotifications());
        onglets.addTab("Mon profil", new ProfilPanel(u));
        onglets.addChangeListener(e -> {
            if (onglets.getSelectedIndex() == 1) chargerMesReservations();
            if (onglets.getSelectedIndex() == 2) chargerNotifications();
        });
        add(onglets, BorderLayout.CENTER);
    }

    private JPanel ongletReserver() {
        JSpinner.DateEditor editeur = new JSpinner.DateEditor(spDate, "dd/MM/yyyy");
        editeur.getTextField().setColumns(8);
        spDate.setEditor(editeur);
        spDate.setValue(Date.from(LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant()));

        JPanel filtres = new JPanel(new FlowLayout(FlowLayout.LEFT));
        filtres.setBorder(BorderFactory.createTitledBorder("1. Rechercher une salle libre"));
        filtres.add(new JLabel("Date :"));   filtres.add(spDate);
        filtres.add(new JLabel("De :"));     filtres.add(cbDebut);
        filtres.add(new JLabel("à :"));      filtres.add(cbFin);
        filtres.add(new JLabel("Type :"));   filtres.add(cbType);
        filtres.add(new JLabel("Participants :")); filtres.add(spParticipants);
        JButton btnRech = UI.bouton("Rechercher", UI.BLEU);
        filtres.add(btnRech);

        JPanel bas = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bas.setBorder(BorderFactory.createTitledBorder("2. Choisir une salle puis réserver"));
        bas.add(new JLabel("Motif :")); bas.add(txtMotif);
        JButton btnRes = UI.bouton("Réserver", UI.VERT);
        bas.add(btnRes);

        btnRech.addActionListener(e -> rechercher());
        btnRes.addActionListener(e -> reserver());

        JPanel p = new JPanel(new BorderLayout());
        p.add(filtres, BorderLayout.NORTH);
        p.add(new JScrollPane(tSalles), BorderLayout.CENTER);
        p.add(bas, BorderLayout.SOUTH);
        return p;
    }

    private LocalDate dateChoisie() {
        return ((Date) spDate.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private void rechercher() {
        try {
            String t = (String) cbType.getSelectedItem();
            TypeSalle type = "Tous".equals(t) ? null : TypeSalle.valueOf(t);
            LocalTime d = (LocalTime) cbDebut.getSelectedItem(), f = (LocalTime) cbFin.getSelectedItem();
            if (!d.isBefore(f)) { UI.erreur(this, "L'heure de début doit être avant l'heure de fin."); return; }
            sallesLibres = ctrl.rechercherSallesLibres(dateChoisie(), d, f, type, (Integer) spParticipants.getValue());
            mSalles.setRowCount(0);
            for (Salle s : sallesLibres)
                mSalles.addRow(new Object[]{s.getNom(), s.getType(), s.getCapacite(), s.getEquipements()});
            if (sallesLibres.isEmpty()) UI.info(this, "Aucune salle libre pour ces critères.");
        } catch (Exception ex) {
            UI.erreur(this, "Erreur : " + ex.getMessage());
        }
    }

    private void reserver() {
        int ligne = tSalles.getSelectedRow();
        if (ligne < 0) { UI.erreur(this, "Recherchez puis sélectionnez une salle dans le tableau."); return; }
        try {
            Statut s = ctrl.reserver(utilisateur, sallesLibres.get(ligne), dateChoisie(),
                    (LocalTime) cbDebut.getSelectedItem(), (LocalTime) cbFin.getSelectedItem(),
                    (Integer) spParticipants.getValue(), txtMotif.getText());
            UI.info(this, s == Statut.ACCEPTEE ? "Réservation acceptée."
                    : "Demande envoyée. Elle est en attente de validation par l'administrateur.");
            txtMotif.setText("");
            rechercher();
        } catch (ReservationException ex) {
            UI.erreur(this, ex.getMessage());
        } catch (Exception ex) {
            UI.erreur(this, "Erreur base de données : " + ex.getMessage());
        }
    }

    private JPanel ongletMesReservations() {
        JButton btnAnnuler = UI.bouton("Annuler la réservation", UI.ROUGE);
        JButton btnActu = UI.bouton("Actualiser", UI.BLEU);
        JButton btnPresent = UI.bouton("Je suis là", UI.VERT);
        btnPresent.addActionListener(e -> {
            int l = tRes.getSelectedRow();
            if (l < 0) { UI.erreur(this, "Sélectionnez une réservation."); return; }
            try { ctrl.confirmerPresence(utilisateur, mesRes.get(l)); UI.info(this, "Présence confirmée."); chargerMesReservations(); }
            catch (ReservationException ex) { UI.erreur(this, ex.getMessage()); }
            catch (Exception ex) { UI.erreur(this, "Erreur : " + ex.getMessage()); }
        });
        btnActu.addActionListener(e -> chargerMesReservations());
        btnAnnuler.addActionListener(e -> {
            int l = tRes.getSelectedRow();
            if (l < 0) { UI.erreur(this, "Sélectionnez une réservation."); return; }
            if (JOptionPane.showConfirmDialog(this, "Annuler cette réservation ?", "Confirmation",
                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            try {
                ctrl.annuler(mesRes.get(l));
                chargerMesReservations();
            } catch (ReservationException ex) {
                UI.erreur(this, ex.getMessage());
            } catch (Exception ex) {
                UI.erreur(this, "Erreur : " + ex.getMessage());
            }
        });
        JPanel b = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        b.add(btnActu); b.add(btnPresent); b.add(btnAnnuler);
        JPanel p = new JPanel(new BorderLayout());
        p.add(new JScrollPane(tRes), BorderLayout.CENTER);
        p.add(b, BorderLayout.SOUTH);
        return p;
    }

    private void chargerMesReservations() {
        try {
            mesRes = ctrl.mesReservations(utilisateur);
            mRes.setRowCount(0);
            for (Reservation r : mesRes)
                mRes.addRow(new Object[]{r.getSalle().getNom(), r.getDate().format(UI.FD), r.getHeureDebut(),
                        r.getHeureFin(), r.getNbParticipants(), r.getMotif(), UI.statutHtml(r.getStatut()),
                        r.getMotifRefus() == null ? "" : r.getMotifRefus()});
        } catch (Exception ex) {
            UI.erreur(this, "Erreur : " + ex.getMessage());
        }
    }

    private JPanel ongletNotifications() {
        JList<String> liste = new JList<>(mNotif);
        liste.setFont(UI.NORMAL);
        JPanel p = new JPanel(new BorderLayout());
        p.add(new JScrollPane(liste), BorderLayout.CENTER);
        return p;
    }

    private void chargerNotifications() {
        try {
            mNotif.clear();
            List<Notification> l = ctrl.notifications(utilisateur);
            for (Notification n : l)
                mNotif.addElement((n.isLue() ? "   " : "● ") + n.getDateEnvoi().format(
                        java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) + "  —  " + n.getMessage());
            if (l.isEmpty()) mNotif.addElement("Aucune notification.");
        } catch (Exception ex) {
            UI.erreur(this, "Erreur : " + ex.getMessage());
        }
    }
}
