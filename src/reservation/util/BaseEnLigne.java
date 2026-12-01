package reservation.util;

import java.net.URI;
import java.sql.*;

/**
 * Site en ligne : les données sont gardées dans une base PostgreSQL (Render),
 * dont l'adresse est donnée par la variable d'environnement DATABASE_URL
 * (forme postgres://utilisateur:motdepasse@hote:port/base).
 * Sans DATABASE_URL, l'application garde ses données dans un fichier (mode local).
 */
public class BaseEnLigne {
    private static final String URL_BASE = System.getenv("DATABASE_URL");
    private static Connection cnx;

    public static boolean active() { return URL_BASE != null && !URL_BASE.isBlank(); }

    private static synchronized Connection connexion() throws Exception {
        if (cnx == null || !cnx.isValid(2)) {
            Class.forName("org.postgresql.Driver");
            URI u = new URI(URL_BASE.replaceFirst("^postgres(ql)?://", "http://"));
            String[] id = u.getUserInfo().split(":", 2);
            String jdbc = "jdbc:postgresql://" + u.getHost() + (u.getPort() > 0 ? ":" + u.getPort() : "") + u.getPath()
                    + (u.getHost().contains(".") ? "?sslmode=require" : "");
            cnx = DriverManager.getConnection(jdbc, id[0], id.length > 1 ? id[1] : "");
            try (Statement st = cnx.createStatement()) {
                st.execute("CREATE TABLE IF NOT EXISTS donnees_application (id INT PRIMARY KEY, contenu BYTEA NOT NULL, maj TIMESTAMP DEFAULT now())");
            }
        }
        return cnx;
    }

    public static synchronized byte[] lire() {
        try (PreparedStatement ps = connexion().prepareStatement("SELECT contenu FROM donnees_application WHERE id = 1");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getBytes(1) : null;
        } catch (Exception e) {
            throw new IllegalStateException("Base en ligne inaccessible : " + e.getMessage(), e);
        }
    }

    public static synchronized void ecrire(byte[] contenu) throws Exception {
        try (PreparedStatement ps = connexion().prepareStatement(
                "INSERT INTO donnees_application (id, contenu) VALUES (1, ?) ON CONFLICT (id) DO UPDATE SET contenu = EXCLUDED.contenu, maj = now()")) {
            ps.setBytes(1, contenu);
            ps.executeUpdate();
        }
    }
}
