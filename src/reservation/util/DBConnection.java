package reservation.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Connexion unique à la base Oracle (patron Singleton).
 * Si Oracle n'est pas disponible (base non créée, pilote absent),
 * l'application passe automatiquement en mode local (données dans un fichier).
 */
public class DBConnection {
    private static final String URL = "jdbc:oracle:thin:@localhost:1521:XE";
    private static final String USER = "resa";
    private static final String PASSWORD = "resa123";

    private static Connection connexion;
    private static Boolean modeLocal = null;

    private DBConnection() { }

    /** true si l'application fonctionne sans Oracle (stockage dans un fichier local). */
    public static boolean estLocal() {
        if (modeLocal == null) {
            try {
                Class.forName("oracle.jdbc.OracleDriver");
                DriverManager.setLoginTimeout(3);
                getConnexion();
                modeLocal = false;
            } catch (Throwable e) {
                modeLocal = true;
            }
        }
        return modeLocal;
    }

    public static Connection getConnexion() throws SQLException {
        if (connexion == null || connexion.isClosed()) {
            connexion = DriverManager.getConnection(URL, USER, PASSWORD);
        }
        return connexion;
    }
}
