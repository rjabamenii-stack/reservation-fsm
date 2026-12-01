package reservation.view;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Couleurs, polices et petits composants communs à toutes les fenêtres. */
public class UI {
    public static final Color BLEU = new Color(30, 90, 160);
    public static final Color BLEU_CLAIR = new Color(232, 240, 251);
    public static final Color VERT = new Color(40, 140, 70);
    public static final Color ROUGE = new Color(190, 50, 50);
    public static final Font TITRE = new Font("SansSerif", Font.BOLD, 20);
    public static final Font NORMAL = new Font("SansSerif", Font.PLAIN, 14);
    public static final DateTimeFormatter FD = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public static JButton bouton(String texte, Color couleur) {
        JButton b = new JButton(texte);
        b.setBackground(couleur);
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setFont(new Font("SansSerif", Font.BOLD, 13));
        b.setOpaque(true);
        b.setBorderPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    public static DefaultTableModel modele(String... colonnes) {
        return new DefaultTableModel(colonnes, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
    }

    public static JTable table(DefaultTableModel m) {
        JTable t = new JTable(m);
        t.setRowHeight(26);
        t.setFont(NORMAL);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JTableHeader h = t.getTableHeader();
        h.setBackground(BLEU);
        h.setForeground(Color.WHITE);
        h.setFont(new Font("SansSerif", Font.BOLD, 13));
        return t;
    }

    /** Créneaux de 08:00 à 19:00 toutes les 15 minutes (séances FSM : 8:30, 10:15...). */
    public static JComboBox<LocalTime> creneaux(LocalTime defaut) {
        JComboBox<LocalTime> cb = new JComboBox<>();
        for (LocalTime t = LocalTime.of(8, 0); !t.isAfter(LocalTime.of(19, 0)); t = t.plusMinutes(15)) cb.addItem(t);
        cb.setSelectedItem(defaut);
        return cb;
    }

    public static void erreur(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Erreur", JOptionPane.ERROR_MESSAGE);
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Information", JOptionPane.INFORMATION_MESSAGE);
    }

    public static JPanel entete(String titre, String sousTitre, JButton action) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(BLEU);
        p.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        JLabel l = new JLabel("<html><span style='font-size:16pt'><b>" + titre + "</b></span><br>" + sousTitre + "</html>");
        l.setForeground(Color.WHITE);
        p.add(l, BorderLayout.WEST);
        if (action != null) p.add(action, BorderLayout.EAST);
        return p;
    }

    public static String statutHtml(reservation.model.Statut s) {
        String c;
        switch (s) {
            case ACCEPTEE: c = "#288c46"; break;
            case REFUSEE:  c = "#be3232"; break;
            case ANNULEE:  c = "#777777"; break;
            case LIBEREE:  c = "#777777"; break;
            default:       c = "#d08000";
        }
        return "<html><b style='color:" + c + "'>" + s.name().replace('_', ' ') + "</b></html>";
    }
}
