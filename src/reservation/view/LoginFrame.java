package reservation.view;

import reservation.controller.AuthController;
import reservation.controller.ReservationException;
import reservation.model.Role;
import reservation.model.Utilisateur;

import javax.swing.*;
import java.awt.*;

public class LoginFrame extends JFrame {
    private final JTextField txtEmail = new JTextField(20);
    private final JPasswordField txtMdp = new JPasswordField(20);
    private final AuthController auth = new AuthController();

    public LoginFrame() {
        setTitle("Réservation de salles - Connexion");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        add(UI.entete("Réservation de salles", "Faculté des Sciences de Monastir", null), BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(20, 30, 20, 30));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(8, 8, 8, 8);
        g.fill = GridBagConstraints.HORIZONTAL;

        g.gridx = 0; g.gridy = 0; form.add(new JLabel("Email :"), g);
        g.gridx = 1; form.add(txtEmail, g);
        g.gridx = 0; g.gridy = 1; form.add(new JLabel("Mot de passe :"), g);
        g.gridx = 1; form.add(txtMdp, g);

        JButton btnConnexion = UI.bouton("Se connecter", UI.BLEU);
        JButton btnInscription = UI.bouton("Créer un compte", UI.VERT);
        JPanel boutons = new JPanel(new FlowLayout());
        boutons.add(btnConnexion);
        boutons.add(btnInscription);
        g.gridx = 0; g.gridy = 2; g.gridwidth = 2; form.add(boutons, g);
        add(form, BorderLayout.CENTER);

        btnConnexion.addActionListener(e -> connecter());
        txtMdp.addActionListener(e -> connecter());
        btnInscription.addActionListener(e -> new InscriptionDialog(this).setVisible(true));

        getRootPane().setDefaultButton(btnConnexion);
        pack();
        setLocationRelativeTo(null);
    }

    private void connecter() {
        try {
            Utilisateur u = auth.connecter(txtEmail.getText(), new String(txtMdp.getPassword()));
            dispose();
            if (u.getRole() == Role.ADMIN) new AdminFrame(u).setVisible(true);
            else if (u.getRole() == Role.TECHNICIEN) {
                UI.info(this, "L'espace technicien (réclamations, photos des réparations) est sur le site web.");
                new LoginFrame().setVisible(true);
            }
            else new UtilisateurFrame(u).setVisible(true);
        } catch (ReservationException ex) {
            UI.erreur(this, ex.getMessage());
        } catch (Exception ex) {
            UI.erreur(this, "Erreur de connexion à la base de données :\n" + ex.getMessage());
        }
    }
}
