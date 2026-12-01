package reservation.view;

import reservation.model.Salle;
import reservation.model.TypeSalle;

import javax.swing.*;
import java.awt.*;

/** Formulaire d'ajout / modification d'une salle. */
public class SalleDialog extends JDialog {
    private Salle resultat;

    public SalleDialog(JFrame parent, Salle s) {
        super(parent, s == null ? "Ajouter une salle" : "Modifier la salle", true);
        JTextField txtNom = new JTextField(s == null ? "" : s.getNom(), 18);
        JComboBox<TypeSalle> cbType = new JComboBox<>(TypeSalle.values());
        JSpinner spCap = new JSpinner(new SpinnerNumberModel(s == null ? 30 : s.getCapacite(), 1, 1000, 1));
        JTextField txtEq = new JTextField(s == null ? "" : s.getEquipements(), 18);
        JCheckBox chMaint = new JCheckBox("En maintenance", s != null && s.isEnMaintenance());
        if (s != null) cbType.setSelectedItem(s.getType());

        JPanel p = new JPanel(new GridLayout(0, 2, 8, 8));
        p.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        p.add(new JLabel("Nom :"));          p.add(txtNom);
        p.add(new JLabel("Type :"));         p.add(cbType);
        p.add(new JLabel("Capacité :"));     p.add(spCap);
        p.add(new JLabel("Équipements :"));  p.add(txtEq);
        p.add(new JLabel());                 p.add(chMaint);
        JButton btn = UI.bouton("Valider", UI.VERT);
        p.add(new JLabel());                 p.add(btn);
        add(p);

        btn.addActionListener(e -> {
            resultat = new Salle(s == null ? 0 : s.getId(), txtNom.getText().trim(), (TypeSalle) cbType.getSelectedItem(),
                    (Integer) spCap.getValue(), txtEq.getText().trim(), chMaint.isSelected());
            dispose();
        });
        pack();
        setLocationRelativeTo(parent);
    }

    /** Affiche le formulaire et retourne la salle saisie (null si fermé). */
    public Salle afficher() { setVisible(true); return resultat; }
}
