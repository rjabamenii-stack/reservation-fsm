package reservation.web;

import reservation.model.*;

import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Map;

/** Petit générateur JSON (sans bibliothèque externe). */
public class Json {
    private static final DateTimeFormatter FD = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter FDT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public static String str(String s) {
        if (s == null) return "null";
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c)); else sb.append(c);
            }
        }
        return sb.append('"').toString();
    }

    public static String utilisateur(Utilisateur u) {
        return "{\"id\":" + u.getId() + ",\"nom\":" + str(u.getNom()) + ",\"prenom\":" + str(u.getPrenom())
                + ",\"email\":" + str(u.getEmail()) + ",\"role\":" + str(u.getRole().name()) + ",\"actif\":" + u.isActif() + "}";
    }

    public static String salle(Salle s) {
        return "{\"id\":" + s.getId() + ",\"nom\":" + str(s.getNom()) + ",\"type\":" + str(s.getType().name())
                + ",\"capacite\":" + s.getCapacite() + ",\"equipements\":" + str(s.getEquipements())
                + ",\"enMaintenance\":" + s.isEnMaintenance() + "}";
    }

    public static String reservation(Reservation r) {
        return "{\"id\":" + r.getId() + ",\"utilisateur\":" + str(r.getUtilisateur().getNomComplet())
                + ",\"role\":" + str(r.getUtilisateur().getRole().name())
                + ",\"salle\":" + str(r.getSalle().getNom()) + ",\"date\":" + str(r.getDate().format(FD))
                + ",\"debut\":" + str(r.getHeureDebut().toString()) + ",\"fin\":" + str(r.getHeureFin().toString())
                + ",\"participants\":" + r.getNbParticipants() + ",\"motif\":" + str(r.getMotif())
                + ",\"statut\":" + str(r.getStatut().name()) + ",\"motifRefus\":" + str(r.getMotifRefus())
                + ",\"presence\":" + r.isPresenceConfirmee() + "}";
    }

    public static String notification(Notification n) {
        return "{\"id\":" + n.getId() + ",\"message\":" + str(n.getMessage()) + ",\"date\":"
                + str(n.getDateEnvoi().format(FDT)) + ",\"lue\":" + n.isLue() + "}";
    }

    public static String reclamation(Reclamation c) {
        return "{\"id\":" + c.getId() + ",\"utilisateur\":" + str(c.getUtilisateur().getNomComplet())
                + ",\"salleId\":" + c.getSalle().getId() + ",\"salle\":" + str(c.getSalle().getNom())
                + ",\"type\":" + str(c.getType().name()) + ",\"typeLibelle\":" + str(c.getType().getLibelle())
                + ",\"quantite\":" + c.getQuantite() + ",\"description\":" + str(c.getDescription())
                + ",\"date\":" + str(c.getDateCreation().format(FDT)) + ",\"statut\":" + str(c.getStatut().name())
                + ",\"reponse\":" + str(c.getReponse()) + "}";
    }

    public static <T> String liste(Collection<T> items, java.util.function.Function<T, String> f) {
        StringBuilder sb = new StringBuilder("[");
        for (T t : items) { if (sb.length() > 1) sb.append(','); sb.append(f.apply(t)); }
        return sb.append(']').toString();
    }

    public static String stats(Map<String, double[]> st) {
        StringBuilder sb = new StringBuilder("[");
        for (Map.Entry<String, double[]> e : st.entrySet()) {
            if (sb.length() > 1) sb.append(',');
            sb.append("{\"salle\":").append(str(e.getKey())).append(",\"nombre\":").append((int) e.getValue()[0])
              .append(",\"heures\":").append(String.format(java.util.Locale.US, "%.1f", e.getValue()[1])).append('}');
        }
        return sb.append(']').toString();
    }
}
