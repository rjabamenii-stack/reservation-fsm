package reservation;

import reservation.util.DBConnection;
import reservation.view.LoginFrame;

import javax.swing.*;

public class Main {
    public static void main(String[] args) {
        // Oracle si la base existe, sinon mode local (fichier) : l'application démarre toujours.
        System.out.println(DBConnection.estLocal()
                ? "Mode local : données enregistrées dans un fichier (Oracle non disponible)."
                : "Connecté à la base Oracle.");
        SwingUtilities.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}
