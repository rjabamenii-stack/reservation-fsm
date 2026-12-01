package reservation.controller;

import reservation.dao.NotificationDAO;
import reservation.model.Role;
import reservation.model.Utilisateur;
import reservation.util.EmploiDuTemps;
import reservation.util.EmploiDuTemps.Cours;
import reservation.util.LocalStore;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Règle 11 : présence des enseignants à leurs cours de l'emploi du temps.
 * Un enseignant inscrit sur la plateforme relie son compte à son nom dans l'emploi du temps.
 * Le jour du cours, il confirme sa présence (« Je suis là ») au plus tard 15 minutes après le début.
 * Sinon, le cours est considéré comme non assuré : la salle devient libre pour le reste de la séance
 * et peut être réservée par d'autres.
 */
public class PresenceCoursController {
    public static final int DELAI_MIN = 15;
    public enum Etat { A_VENIR, A_CONFIRMER, CONFIRME, LIBERE, TERMINE }

    private final LocalStore st = LocalStore.get();
    private final NotificationDAO notifications = new NotificationDAO();

    public static String cle(LocalDate date, Cours c) { return date + "|" + c.salle + "|" + c.debut; }

    public String nomEmploi(Utilisateur u) { return st.nomsEmploi.get(u.getId()); }

    public List<String> enseignants() { return new ArrayList<>(EmploiDuTemps.get().getEnseignants()); }

    public void lier(Utilisateur u, String nom) throws ReservationException {
        if (u.getRole() != Role.ENSEIGNANT) throw new ReservationException("Réservé aux enseignants.");
        nom = nom == null ? "" : nom.trim();
        if (!EmploiDuTemps.get().getEnseignants().contains(nom))
            throw new ReservationException("Choisissez votre nom dans la liste de l'emploi du temps.");
        for (var e : st.nomsEmploi.entrySet())
            if (e.getValue().equals(nom) && e.getKey() != u.getId())
                throw new ReservationException("Ce nom est déjà relié à un autre compte. Contactez l'administrateur.");
        synchronized (st) { st.nomsEmploi.put(u.getId(), nom); st.sauvegarder(); }
    }

    /** Le cours a-t-il un enseignant inscrit sur la plateforme ? (seuls ces cours peuvent être libérés) */
    private boolean suivi(Cours c) {
        for (String n : EmploiDuTemps.enseignantsDe(c)) if (st.nomsEmploi.containsValue(n)) return true;
        return false;
    }

    public Etat etat(Cours c, LocalDate date, LocalDateTime maintenant) {
        LocalDateTime debut = date.atTime(c.debut), fin = date.atTime(c.fin);
        if (st.presencesCours.contains(cle(date, c))) return Etat.CONFIRME;
        if (maintenant.isBefore(debut.minusMinutes(10))) return Etat.A_VENIR;
        if (maintenant.isBefore(debut.plusMinutes(DELAI_MIN))) return Etat.A_CONFIRMER;
        if (maintenant.isBefore(fin)) return suivi(c) ? Etat.LIBERE : Etat.TERMINE;
        return Etat.TERMINE;
    }

    /** Le cours ne bloque plus la salle : enseignant inscrit, absent après 15 minutes. */
    public boolean estLibere(Cours c, LocalDate date, LocalDateTime maintenant) {
        return suivi(c) && !st.presencesCours.contains(cle(date, c))
                && !maintenant.isBefore(date.atTime(c.debut).plusMinutes(DELAI_MIN));
    }

    /** Cours qui occupent vraiment la salle sur ce créneau (les cours libérés sont ignorés). */
    public List<Cours> coursActifs(String salle, LocalDate date, LocalTime debut, LocalTime fin) {
        LocalDateTime maintenant = LocalDateTime.now();
        List<Cours> l = new ArrayList<>();
        for (Cours c : EmploiDuTemps.get().coursPendant(salle, date, debut, fin))
            if (!estLibere(c, date, maintenant)) l.add(c);
        return l;
    }

    /** Cours libérés d'une salle entre deux dates (pour le planning). */
    public List<Cours> coursLiberes(String salle, LocalDate date) {
        LocalDateTime maintenant = LocalDateTime.now();
        List<Cours> l = new ArrayList<>();
        for (Cours c : EmploiDuTemps.get().coursPendant(salle, date, LocalTime.MIN, LocalTime.MAX))
            if (estLibere(c, date, maintenant) && maintenant.isBefore(date.atTime(c.fin))) l.add(c);
        return l;
    }

    public List<Cours> mesCours(Utilisateur u, LocalDate date) {
        String nom = nomEmploi(u);
        return nom == null ? List.of() : EmploiDuTemps.get().coursDe(nom, date);
    }

    public void confirmer(Utilisateur u, String salle, LocalTime debut) throws ReservationException {
        LocalDate aujourdhui = LocalDate.now();
        LocalDateTime maintenant = LocalDateTime.now();
        for (Cours c : mesCours(u, aujourdhui)) {
            if (!c.salle.equals(EmploiDuTemps.normaliser(salle)) || !c.debut.equals(debut)) continue;
            switch (etat(c, aujourdhui, maintenant)) {
                case CONFIRME: return;
                case A_VENIR: throw new ReservationException("Vous pourrez confirmer à partir de " + c.debut.minusMinutes(10) + ".");
                case A_CONFIRMER:
                    synchronized (st) { st.presencesCours.add(cle(aujourdhui, c)); st.sauvegarder(); }
                    return;
                default: throw new ReservationException("Trop tard : le délai de " + DELAI_MIN + " minutes est dépassé, la salle a été libérée.");
            }
        }
        throw new ReservationException("Cours introuvable dans votre emploi du temps d'aujourd'hui.");
    }

    // ------------------------------------------------------------ QR code de présence (règle 12)
    private static final java.security.SecureRandom ALEA = new java.security.SecureRandom();

    /** Jeton secret du QR code collé sur la porte de la salle (créé une seule fois). */
    public String jetonSalle(String salle) {
        String n = EmploiDuTemps.normaliser(salle);
        synchronized (st) {
            String j = st.jetonsSalles.get(n);
            if (j == null) {
                byte[] b = new byte[9];
                ALEA.nextBytes(b);
                j = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b);
                st.jetonsSalles.put(n, j);
                st.sauvegarder();
            }
            return j;
        }
    }

    public boolean jetonValide(String salle, String jeton) {
        String j = st.jetonsSalles.get(EmploiDuTemps.normaliser(salle));
        return j != null && jeton != null && java.security.MessageDigest.isEqual(j.getBytes(), jeton.getBytes());
    }

    /** Scan du QR code par un enseignant : confirme son cours en cours dans cette salle. Retourne null s'il n'en a pas. */
    public String confirmerParQr(Utilisateur u, String salle) throws ReservationException {
        LocalDate aujourdhui = LocalDate.now();
        LocalDateTime maintenant = LocalDateTime.now();
        String n = EmploiDuTemps.normaliser(salle);
        for (Cours c : mesCours(u, aujourdhui)) {
            if (!c.salle.equals(n)) continue;
            Etat e = etat(c, aujourdhui, maintenant);
            String quoi = "« " + c.matiere + " » de " + c.debut + " à " + c.fin + " en " + c.salle;
            if (e == Etat.CONFIRME) return "Présence déjà confirmée pour " + quoi + ".";
            if (e == Etat.A_CONFIRMER) {
                synchronized (st) { st.presencesCours.add(cle(aujourdhui, c)); st.sauvegarder(); }
                return "Présence confirmée pour " + quoi + ".";
            }
            if (e == Etat.LIBERE)
                throw new ReservationException("Trop tard : plus de " + DELAI_MIN + " minutes après le début de " + quoi + ", la salle a été libérée.");
        }
        return null;
    }

    /** Prévient l'enseignant et l'administration quand un cours est libéré (une seule fois). */
    public void notifierLiberes() {
        LocalDate aujourdhui = LocalDate.now();
        LocalDateTime maintenant = LocalDateTime.now();
        for (var e : new ArrayList<>(st.nomsEmploi.entrySet())) {
            for (Cours c : EmploiDuTemps.get().coursDe(e.getValue(), aujourdhui)) {
                String k = cle(aujourdhui, c);
                if (!estLibere(c, aujourdhui, maintenant) || !maintenant.isBefore(aujourdhui.atTime(c.fin))
                        || st.coursLiberesNotifies.contains(k)) continue;
                synchronized (st) { st.coursLiberesNotifies.add(k); st.sauvegarder(); }
                String txt = "Cours « " + c.matiere + " » de " + c.debut + " en " + c.salle
                        + " : présence de l'enseignant non confirmée dans les " + DELAI_MIN + " minutes. La salle est libérée jusqu'à " + c.fin + ".";
                try {
                    notifications.envoyer(e.getKey(), txt);
                    for (Utilisateur a : st.utilisateurs) if (a.getRole() == Role.ADMIN) notifications.envoyer(a.getId(), txt);
                } catch (SQLException ignore) { }
            }
        }
    }
}
