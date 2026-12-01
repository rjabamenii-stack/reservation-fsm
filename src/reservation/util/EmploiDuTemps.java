package reservation.util;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/**
 * Emplois du temps de la FSM (fichier emplois.json, relevé sur EduPage).
 * Format : {"classes":[noms], "seances":[[semaine "A"|"B", jour 0-5, "1,2", matière, salle, enseignant, [indices des classes]], ...]}
 * Semaine du 30/11/2026 = semaine A, puis A et B alternent.
 */
public class EmploiDuTemps {
    public static final LocalTime[][] SEANCES = {
        {LocalTime.of(8, 30), LocalTime.of(10, 0)}, {LocalTime.of(10, 15), LocalTime.of(11, 45)},
        {LocalTime.of(12, 0), LocalTime.of(13, 30)}, {LocalTime.of(13, 45), LocalTime.of(15, 15)},
        {LocalTime.of(15, 30), LocalTime.of(17, 0)}, {LocalTime.of(17, 15), LocalTime.of(18, 45)}};
    private static final LocalDate LUNDI_SEMAINE_A = LocalDate.of(2026, 11, 30);

    public static class Cours {
        public final char semaine; public final int jour; public final LocalTime debut, fin;
        public final String matiere, salle, enseignant; public final List<String> classes;
        Cours(char semaine, int jour, LocalTime debut, LocalTime fin, String matiere, String salle, String enseignant, List<String> classes) {
            this.semaine = semaine; this.jour = jour; this.debut = debut; this.fin = fin;
            this.matiere = matiere; this.salle = salle; this.enseignant = enseignant; this.classes = classes;
        }
    }

    private static EmploiDuTemps instance;
    private final Map<String, List<Cours>> parSalle = new TreeMap<>();
    private final Set<String> enseignants = new TreeSet<>();
    private String json = "{\"classes\":[],\"seances\":[]}";

    public static String normaliser(String salle) { return salle == null ? "" : salle.toUpperCase().replaceAll("\\s+", " ").trim(); }

    public static synchronized EmploiDuTemps get() {
        if (instance == null) {
            instance = new EmploiDuTemps();
            try (InputStream in = EmploiDuTemps.class.getResourceAsStream("/reservation/web/emplois.json")) {
                if (in != null) instance.charger(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (Exception e) {
                System.err.println("Emplois du temps non chargés : " + e.getMessage());
            }
        }
        return instance;
    }

    public String getJson() { return json; }
    public Set<String> getSalles() { return parSalle.keySet(); }
    public Set<String> getEnseignants() { return enseignants; }

    /** Noms d'enseignants d'un cours (un cours peut avoir plusieurs enseignants : « A.X, B.Y »). */
    public static List<String> enseignantsDe(Cours c) {
        List<String> l = new ArrayList<>();
        for (String p : c.enseignant.split(",")) if (!p.isBlank()) l.add(p.trim());
        return l;
    }

    /** Cours d'un enseignant à une date (semaine A ou B selon la date). */
    public List<Cours> coursDe(String enseignant, LocalDate date) {
        List<Cours> res = new ArrayList<>();
        int jour = date.getDayOfWeek().getValue() - 1;
        char sem = semaine(date);
        for (List<Cours> l : parSalle.values())
            for (Cours c : l)
                if (c.semaine == sem && c.jour == jour && enseignantsDe(c).contains(enseignant)) res.add(c);
        res.sort(Comparator.comparing(c -> c.debut));
        return res;
    }

    @SuppressWarnings("unchecked")
    private void charger(String texte) {
        json = texte;
        Map<String, Object> racine = (Map<String, Object>) new Lecteur(texte).valeur();
        List<Object> classes = (List<Object>) racine.get("classes");
        // quand la salle manque sur EduPage, le nom de l'enseignant prend sa place : on l'écarte
        Set<String> profs = new HashSet<>();
        for (Object o : (List<Object>) racine.get("seances"))
            for (String p : ((String) ((List<Object>) o).get(5)).split(",")) if (!p.isBlank()) profs.add(normaliser(p));
        for (Object o : (List<Object>) racine.get("seances")) {
            List<Object> s = (List<Object>) o;
            String salle = normaliser((String) s.get(4));
            if (salle.isEmpty() || Arrays.stream(salle.split(",")).allMatch(p -> profs.contains(normaliser(p)))) continue;
            String[] n = ((String) s.get(2)).split(",");
            int premiere = Integer.parseInt(n[0].trim()) - 1, derniere = Integer.parseInt(n[n.length - 1].trim()) - 1;
            List<String> cls = new ArrayList<>();
            for (Object i : (List<Object>) s.get(6)) cls.add((String) classes.get(((Number) i).intValue()));
            for (String p : ((String) s.get(5)).split(",")) if (!p.isBlank()) enseignants.add(p.trim());
            parSalle.computeIfAbsent(salle, k -> new ArrayList<>()).add(new Cours(((String) s.get(0)).charAt(0),
                    ((Number) s.get(1)).intValue(), SEANCES[premiere][0], SEANCES[derniere][1],
                    (String) s.get(3), salle, (String) s.get(5), cls));
        }
    }

    public static char semaine(LocalDate date) {
        LocalDate lundi = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        long n = ChronoUnit.WEEKS.between(LUNDI_SEMAINE_A, lundi);
        return Math.floorMod(n, 2) == 0 ? 'A' : 'B';
    }

    /** Cours prévus dans la salle, à cette date, qui chevauchent le créneau [debut, fin[. */
    public List<Cours> coursPendant(String salle, LocalDate date, LocalTime debut, LocalTime fin) {
        List<Cours> res = new ArrayList<>();
        int jour = date.getDayOfWeek().getValue() - 1;
        char sem = semaine(date);
        for (Cours c : parSalle.getOrDefault(normaliser(salle), List.of()))
            if (c.semaine == sem && c.jour == jour && c.debut.isBefore(fin) && debut.isBefore(c.fin)) res.add(c);
        return res;
    }

    /** Petit lecteur JSON (objets, tableaux, chaînes, nombres) : pas de bibliothèque externe. */
    private static class Lecteur {
        private final String s; private int i = 0;
        Lecteur(String s) { this.s = s; }
        private void blancs() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
        Object valeur() {
            blancs();
            char c = s.charAt(i);
            if (c == '{') { i++; Map<String, Object> m = new LinkedHashMap<>(); blancs();
                if (s.charAt(i) == '}') { i++; return m; }
                while (true) { blancs(); String k = chaine(); blancs(); i++; m.put(k, valeur()); blancs(); if (s.charAt(i++) == '}') return m; } }
            if (c == '[') { i++; List<Object> l = new ArrayList<>(); blancs();
                if (s.charAt(i) == ']') { i++; return l; }
                while (true) { l.add(valeur()); blancs(); if (s.charAt(i++) == ']') return l; } }
            if (c == '"') return chaine();
            if (s.startsWith("null", i)) { i += 4; return null; }
            if (s.startsWith("true", i)) { i += 4; return true; }
            if (s.startsWith("false", i)) { i += 5; return false; }
            int d = i; while (i < s.length() && "-+.eE0123456789".indexOf(s.charAt(i)) >= 0) i++;
            return Double.parseDouble(s.substring(d, i));
        }
        private String chaine() {
            StringBuilder b = new StringBuilder(); i++;
            while (true) { char c = s.charAt(i++);
                if (c == '"') return b.toString();
                if (c == '\\') { char e = s.charAt(i++);
                    switch (e) { case 'n': b.append('\n'); break; case 't': b.append('\t'); break; case 'r': b.append('\r'); break;
                        case 'b': b.append('\b'); break; case 'f': b.append('\f'); break;
                        case 'u': b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; break;
                        default: b.append(e); } }
                else b.append(c); }
        }
    }
}
