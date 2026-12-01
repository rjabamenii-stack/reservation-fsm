package reservation.view;

import reservation.controller.AuthController;
import reservation.controller.ReservationException;
import reservation.model.Role;

import javax.swing.*;
import java.awt.*;

public class InscriptionDialog extends JDialog {
    private final JTextField txtNom = new JTextField(18);
    private final JTextField txtPrenom = new JTextField(18);
    private final JTextField txtEmail = new JTextField(18);
    private final JPasswordField txtMdp = new JPasswordField(18);
    private final JComboBox<Role> cbRole = new JComboBox<>(new Role[]{Role.ETUDIANT, Role.ENSEIGNANT});

    public InscriptionDialog(JFrame parent) {
        super(parent, "Créer un compte", true);
        JPanel p = new JPanel(new GridLayout(0, 2, 8, 8));
        p.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        p.add(new JLabel("Nom :"));          p.add(txtNom);
        p.add(new JLabel("Prénom :"));       p.add(txtPrenom);
        p.add(new JLabel("Email :"));        p.add(txtEmail);
        p.add(new JLabel("Mot de passe :")); p.add(txtMdp);
        p.add(new JLabel("Je suis :"));      p.add(cbRole);
        JButton btn = UI.bouton("S'inscrire", UI.VERT);
        p.add(new JLabel());                 p.add(btn);
        add(p);

        btn.addActionListener(e -> {
            try {
                new AuthController().inscrire(txtNom.getText(), txtPrenom.getText(), txtEmail.getText(),
                        new String(txtMdp.getPassword()), (Role) cbRole.getSelectedItem());
                UI.info(this, "Compte créé avec succès. Vous pouvez vous connecter.");
                dispose();
            } catch (ReservationException ex) {
                UI.erreur(this, ex.getMessage());
            } catch (Exception ex) {
                UI.erreur(this, "Erreur base de données : " + ex.getMessage());
            }
        });
        pack();
        setLocationRelativeTo(parent);
    }
}
