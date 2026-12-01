package reservation.util;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Récupère le prochain identifiant d'une séquence Oracle. */
public class Sequence {
    public static int suivant(String sequence) throws SQLException {
        try (PreparedStatement ps = DBConnection.getConnexion().prepareStatement("SELECT " + sequence + ".NEXTVAL FROM dual");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
