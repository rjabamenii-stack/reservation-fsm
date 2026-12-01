package reservation.view;

import reservation.controller.AuthController;
import reservation.controller.ReservationException;
import reservation.model.Utilisateur;

import javax.swing.*;
import java.awt.*;

/** Onglet « Mon profil » commun à tous les utilisateurs. */
public class ProfilPanel extends JPanel {
    public ProfilPanel(Utilisateur u) {
        setLayout(new FlowLayout(FlowLayout.LEFT));
        JPanel p = new JPanel(new GridLayout(0, 2, 8, 8));
        p.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        JTextField txtNom = new JTextField(u.getNom(), 18);
        JTextField txtPrenom = new JTextField(u.getPrenom(), 18);
        JTextField txtEmail = new JTextField(u.getEmail(), 18);
        txtEmail.setEditable(false);
        JPasswordField txtMdp = new JPasswordField(18);
        p.add(new JLabel("Nom :"));    p.add(txtNom);
        p.add(new JLabel("Prénom :")); p.add(txtPrenom);
        p.add(new JLabel("Email :"));  p.add(txtEmail);
        p.add(new JLabel("Nouveau mot de passe (facultatif) :")); p.add(txtMdp);
        JButton btn = UI.bouton("Enregistrer", UI.BLEU);
        p.add(new JLabel()); p.add(btn);
        add(p);
        btn.addActionListener(e -> {
            try {
                new AuthController().modifierProfil(u, txtNom.getText(), txtPrenom.getText(), new String(txtMdp.getPassword()));
                txtMdp.setText("");
                UI.info(this, "Profil modifié.");
            } catch (ReservationException ex) {
                UI.erreur(this, ex.getMessage());
            } catch (Exception ex) {
                UI.erreur(this, "Erreur base de données : " + ex.getMessage());
            }
        });
    }
}
