package reservation.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import reservation.controller.*;
import reservation.model.*;
import reservation.util.BaseEnLigne;
import reservation.util.DBConnection;
import reservation.util.EmploiDuTemps;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/**
 * Version Web de la plateforme : serveur HTTP intégré à Java (aucune bibliothèque à installer).
 * Lancer cette classe puis ouvrir http://localhost:8080 dans le navigateur.
 */
public class WebServer {
    private final AuthController auth = new AuthController();
    private final ReservationController resCtrl = new ReservationController();
    private final AdminController adminCtrl = new AdminController();
    private final ReclamationController reclCtrl = new ReclamationController();
    private final ClubController clubCtrl = new ClubController();
    private final PresenceCoursController presence = new PresenceCoursController();
    private final Map<String, Integer> sessions = new HashMap<>();   // jeton -> id utilisateur
    private final SecureRandom random = new SecureRandom();

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(Optional.ofNullable(System.getenv("PORT")).orElse("8080"));
        System.out.println(BaseEnLigne.active() ? "Site en ligne : données dans la base PostgreSQL"
                : DBConnection.estLocal() ? "Mode local (fichier)" : "Base Oracle connectée");
        HttpServer serveur = HttpServer.create(new InetSocketAddress(port), 0);
        serveur.createContext("/", new WebServer()::traiter);
        serveur.start();
        System.out.println("Site disponible sur http://localhost:" + port);
    }

    // ---------------------------------------------------------------- utilitaires HTTP
    private static class Erreur extends Exception {
        final int code;
        Erreur(int code, String msg) { super(msg); this.code = code; }
    }

    private String reclamationJson(Reclamation c) {
        String j = Json.reclamation(c);
        return j.substring(0, j.length() - 1) + reclCtrl.infosTechnicien(c) + "}";
    }

    private Reclamation reclamationParId(int id) throws Exception {
        for (Reclamation x : reclCtrl.toutes()) if (x.getId() == id) return x;
        throw new Erreur(404, "Réclamation introuvable.");
    }

    private Map<String, String> parametres(HttpExchange ex) throws IOException {
        Map<String, String> p = new HashMap<>();
        String q = ex.getRequestURI().getRawQuery();
        lire(q, p);
        if ("POST".equals(ex.getRequestMethod())) {
            lire(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8), p);
        }
        return p;
    }

    private void lire(String s, Map<String, String> p) {
        if (s == null || s.isEmpty()) return;
        for (String paire : s.split("&")) {
            int i = paire.indexOf('=');
            if (i < 0) continue;
            p.put(URLDecoder.decode(paire.substring(0, i), StandardCharsets.UTF_8),
                  URLDecoder.decode(paire.substring(i + 1), StandardCharsets.UTF_8));
        }
    }

    private void envoyer(HttpExchange ex, int code, String type, byte[] corps) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        if ("HEAD".equals(ex.getRequestMethod())) { ex.sendResponseHeaders(code, -1); ex.close(); return; }   // vérification de Render
        ex.sendResponseHeaders(code, corps.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(corps); }
    }

    private void json(HttpExchange ex, int code, String json) throws IOException {
        envoyer(ex, code, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8));
    }

    private String jeton(HttpExchange ex) {
        String c = ex.getRequestHeaders().getFirst("Cookie");
        if (c == null) return null;
        for (String part : c.split(";")) {
            String t = part.trim();
            if (t.startsWith("session=")) return t.substring(8);
        }
        return null;
    }

    private Utilisateur connecte(HttpExchange ex) throws Exception {
        Integer id = sessions.get(jeton(ex));
        if (id == null) throw new Erreur(401, "Veuillez vous connecter.");
        for (Utilisateur u : adminCtrl.listerUtilisateurs())
            if (u.getId() == id && u.isActif()) return u;
        throw new Erreur(401, "Session expirée.");
    }

    private Utilisateur admin(HttpExchange ex) throws Exception {
        Utilisateur u = connecte(ex);
        if (u.getRole() != Role.ADMIN) throw new Erreur(403, "Accès réservé à l'administrateur.");
        return u;
    }

    private static int entier(Map<String, String> p, String cle) throws Erreur {
        try { return Integer.parseInt(p.get(cle)); }
        catch (Exception e) { throw new Erreur(400, "Valeur invalide : " + cle); }
    }

    private static String texte(Map<String, String> p, String cle) {
        return p.getOrDefault(cle, "");
    }

    private Reservation reservationParId(int id) throws Exception {
        for (Reservation r : resCtrl.toutesLesReservations()) if (r.getId() == id) return r;
        throw new Erreur(404, "Réservation introuvable.");
    }

    private Salle salleParId(int id) throws Exception {
        for (Salle s : adminCtrl.listerSalles()) if (s.getId() == id) return s;
        throw new Erreur(404, "Salle introuvable.");
    }

    private Utilisateur utilisateurParId(int id) throws Exception {
        for (Utilisateur u : adminCtrl.listerUtilisateurs()) if (u.getId() == id) return u;
        throw new Erreur(404, "Utilisateur introuvable.");
    }

    // ----- clubs
    private String clubJson(Club c, Utilisateur u) throws Exception {
        String resp = "";
        for (Utilisateur x : adminCtrl.listerUtilisateurs()) if (x.getId() == c.getResponsableId()) resp = x.getNomComplet();
        return "{\"id\":" + c.getId() + ",\"nom\":" + Json.str(c.getNom()) + ",\"description\":" + Json.str(c.getDescription())
                + ",\"responsable\":" + Json.str(resp) + ",\"valide\":" + c.isValide() + ",\"membres\":" + c.getMembres().size()
                + ",\"membre\":" + c.getMembres().contains(u.getId()) + ",\"estResponsable\":" + (c.getResponsableId() == u.getId()) + "}";
    }

    private String evenementJson(Reservation r, Utilisateur u) {
        Club c = clubCtrl.clubDe(r);
        java.util.Set<Integer> ins = clubCtrl.inscrits(r);
        return "{\"id\":" + r.getId() + ",\"club\":" + Json.str(c.getNom()) + ",\"clubId\":" + c.getId() + ",\"titre\":" + Json.str(ClubController.titre(r))
                + ",\"salle\":" + Json.str(r.getSalle().getNom()) + ",\"date\":" + Json.str(r.getDate().toString())
                + ",\"debut\":" + Json.str(r.getHeureDebut().toString()) + ",\"fin\":" + Json.str(r.getHeureFin().toString())
                + ",\"statut\":" + Json.str(r.getStatut().name()) + ",\"places\":" + r.getNbParticipants()
                + ",\"inscrits\":" + ins.size() + ",\"inscrit\":" + ins.contains(u.getId())
                + ",\"organisateur\":" + (c.getResponsableId() == u.getId()) + "}";
    }

    private static final String OK = "{\"ok\":true}";

    // ---------------------------------------------------------------- routes
    private void traiter(HttpExchange ex) throws IOException {
        String chemin = ex.getRequestURI().getPath();
        try {
            if (chemin.endsWith("/emplois.json")) {
                envoyer(ex, 200, "application/json; charset=utf-8", EmploiDuTemps.get().getJson().getBytes(StandardCharsets.UTF_8));
                return;
            }
            if (chemin.equals("/fsm.jpg") || chemin.matches("/img/[a-z0-9_-]+\\.jpg")) {   // images de la page d'accueil
                try (InputStream in = WebServer.class.getResourceAsStream(chemin.substring(1))) {
                    if (in != null) { envoyer(ex, 200, "image/jpeg", in.readAllBytes()); return; }
                }
            }
            if (!chemin.startsWith("/api/")) { page(ex); return; }
            Map<String, String> p = parametres(ex);
            String reponse = api(ex, chemin, p);
            json(ex, 200, reponse);
        } catch (Erreur e) {
            json(ex, e.code, "{\"erreur\":" + Json.str(e.getMessage()) + "}");
        } catch (ReservationException e) {
            json(ex, 400, "{\"erreur\":" + Json.str(e.getMessage()) + "}");
        } catch (Exception e) {
            e.printStackTrace();
            json(ex, 500, "{\"erreur\":" + Json.str("Erreur serveur : " + e.getMessage()) + "}");
        }
    }

    private void page(HttpExchange ex) throws IOException {
        try (InputStream in = WebServer.class.getResourceAsStream("index.html")) {
            if (in == null) { envoyer(ex, 404, "text/plain", "index.html introuvable".getBytes()); return; }
            envoyer(ex, 200, "text/html; charset=utf-8", in.readAllBytes());
        }
    }

    private String api(HttpExchange ex, String chemin, Map<String, String> p) throws Exception {
        presence.notifierLiberes();   // enseignants absents : prévenir et libérer les salles
        switch (chemin) {
            // ----- authentification
            case "/api/connexion": {
                Utilisateur u = auth.connecter(texte(p, "email"), texte(p, "motDePasse"));
                byte[] b = new byte[24];
                random.nextBytes(b);
                String t = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
                sessions.put(t, u.getId());
                ex.getResponseHeaders().add("Set-Cookie", "session=" + t + "; Path=/; HttpOnly; SameSite=Strict");
                return Json.utilisateur(u);
            }
            case "/api/inscription": {
                Role role = "ENSEIGNANT".equals(p.get("role")) ? Role.ENSEIGNANT : Role.ETUDIANT;
                auth.inscrire(texte(p, "nom"), texte(p, "prenom"), texte(p, "email"), texte(p, "motDePasse"), role);
                return OK;
            }
            case "/api/deconnexion":
                sessions.remove(jeton(ex));
                return OK;
            case "/api/moi":
                return Json.utilisateur(connecte(ex));
            case "/api/profil": {
                Utilisateur u = connecte(ex);
                auth.modifierProfil(u, texte(p, "nom"), texte(p, "prenom"), texte(p, "motDePasse"));
                return Json.utilisateur(u);
            }

            // ----- étudiant / enseignant
            case "/api/salles-libres": {
                connecte(ex);
                LocalDate d; LocalTime deb, fin;
                try {
                    d = LocalDate.parse(p.get("date"));
                    deb = LocalTime.parse(p.get("debut"));
                    fin = LocalTime.parse(p.get("fin"));
                } catch (Exception e) { throw new Erreur(400, "Date ou heure invalide."); }
                if (!deb.isBefore(fin)) throw new Erreur(400, "L'heure de début doit être avant l'heure de fin.");
                String t = texte(p, "type");
                TypeSalle type = t.isEmpty() ? null : TypeSalle.valueOf(t);
                int nb = p.containsKey("participants") ? entier(p, "participants") : 1;
                return Json.liste(resCtrl.rechercherSallesLibres(d, deb, fin, type, nb), Json::salle);
            }
            case "/api/reserver": {
                Utilisateur u = connecte(ex);
                LocalDate d; LocalTime deb, fin;
                try {
                    d = LocalDate.parse(p.get("date"));
                    deb = LocalTime.parse(p.get("debut"));
                    fin = LocalTime.parse(p.get("fin"));
                } catch (Exception e) { throw new Erreur(400, "Date ou heure invalide."); }
                Statut s = resCtrl.reserver(u, salleParId(entier(p, "salle")), d, deb, fin,
                        entier(p, "participants"), texte(p, "motif"));
                return "{\"statut\":" + Json.str(s.name()) + "}";
            }
            case "/api/mes-reservations":
                return Json.liste(resCtrl.mesReservations(connecte(ex)), Json::reservation);
            case "/api/annuler": {
                Utilisateur u = connecte(ex);
                Reservation r = reservationParId(entier(p, "id"));
                if (r.getUtilisateur().getId() != u.getId() && u.getRole() != Role.ADMIN)
                    throw new Erreur(403, "Cette réservation ne vous appartient pas.");
                resCtrl.annuler(r);
                return OK;
            }
            case "/api/confirmer-presence": {
                Utilisateur u = connecte(ex);
                resCtrl.confirmerPresence(u, reservationParId(entier(p, "id")));
                return OK;
            }
            case "/api/notifications":
                return Json.liste(resCtrl.notifications(connecte(ex)), Json::notification);

            // ----- réclamations (état des salles)
            case "/api/salles": {
                connecte(ex);
                return Json.liste(adminCtrl.listerSalles(), Json::salle);
            }
            case "/api/reservations-salle": {
                connecte(ex);
                LocalDate du, au;
                try { du = LocalDate.parse(p.get("du")); au = LocalDate.parse(p.get("au")); } catch (Exception e) { throw new Erreur(400, "Dates invalides."); }
                StringBuilder sb = new StringBuilder("[");
                for (Reservation r : resCtrl.reservationsSalle(texte(p, "salle"), du, au)) {
                    if (sb.length() > 1) sb.append(',');
                    sb.append("{\"date\":").append(Json.str(r.getDate().toString())).append(",\"debut\":").append(Json.str(r.getHeureDebut().toString()))
                      .append(",\"fin\":").append(Json.str(r.getHeureFin().toString())).append(",\"statut\":").append(Json.str(r.getStatut().name()))
                      .append(",\"motif\":").append(Json.str(r.getMotif())).append('}');
                }
                return sb.append(']').toString();
            }
            // ----- présence des enseignants à leurs cours (règle 11)
            case "/api/enseignants-emploi": {
                connecte(ex);
                StringBuilder sb = new StringBuilder("[");
                for (String n : presence.enseignants()) { if (sb.length() > 1) sb.append(','); sb.append(Json.str(n)); }
                return sb.append(']').toString();
            }
            case "/api/lier-emploi": {
                presence.lier(connecte(ex), texte(p, "nom"));
                return OK;
            }
            case "/api/mes-cours": {
                Utilisateur u = connecte(ex);
                LocalDate jour = LocalDate.now();
                LocalDateTime maintenant = LocalDateTime.now();
                String nom = presence.nomEmploi(u);
                StringBuilder sb = new StringBuilder("{\"nom\":").append(nom == null ? "null" : Json.str(nom))
                        .append(",\"date\":").append(Json.str(jour.toString())).append(",\"cours\":[");
                boolean premier = true;
                for (EmploiDuTemps.Cours c : presence.mesCours(u, jour)) {
                    if (!premier) sb.append(',');
                    premier = false;
                    sb.append("{\"salle\":").append(Json.str(c.salle)).append(",\"debut\":").append(Json.str(c.debut.toString()))
                      .append(",\"fin\":").append(Json.str(c.fin.toString())).append(",\"matiere\":").append(Json.str(c.matiere))
                      .append(",\"classes\":").append(Json.str(String.join(", ", c.classes)))
                      .append(",\"etat\":").append(Json.str(presence.etat(c, jour, maintenant).name())).append('}');
                }
                return sb.append("]}").toString();
            }
            case "/api/confirmer-cours": {
                LocalTime deb;
                try { deb = LocalTime.parse(p.get("debut")); } catch (Exception e) { throw new Erreur(400, "Heure invalide."); }
                presence.confirmer(connecte(ex), texte(p, "salle"), deb);
                return OK;
            }
            case "/api/presence-qr": {
                Utilisateur u = connecte(ex);
                String salle = texte(p, "salle");
                if (!presence.jetonValide(salle, texte(p, "k")))
                    throw new Erreur(400, "QR code invalide. Scannez le QR code collé sur la porte de la salle.");
                String msg = presence.confirmerParQr(u, salle);           // 1) cours de l'emploi du temps (enseignant)
                if (msg == null) {                                       // 2) réservation faite sur la plateforme
                    ReservationException derniere = null;
                    for (Reservation r : resCtrl.mesReservations(u)) {
                        if (!EmploiDuTemps.normaliser(r.getSalle().getNom()).equals(EmploiDuTemps.normaliser(salle))
                                || !r.getDate().equals(LocalDate.now()) || r.getStatut() != Statut.ACCEPTEE) continue;
                        if (r.isPresenceConfirmee()) { msg = "Présence déjà confirmée pour votre réservation de " + r.getHeureDebut() + " à " + r.getHeureFin() + "."; break; }
                        try {
                            resCtrl.confirmerPresence(u, r);
                            msg = "Présence confirmée pour votre réservation de " + r.getHeureDebut() + " à " + r.getHeureFin() + " en " + r.getSalle().getNom() + ".";
                            break;
                        } catch (ReservationException e) { derniere = e; }
                    }
                    if (msg == null && derniere != null) throw derniere;
                }
                if (msg == null) throw new ReservationException("Vous n'avez ni cours ni réservation à confirmer maintenant en " + EmploiDuTemps.normaliser(salle) + ".");
                return "{\"message\":" + Json.str(msg) + "}";
            }
            case "/api/admin/qr-salles": {
                admin(ex);
                StringBuilder sb = new StringBuilder("[");
                for (Salle s : adminCtrl.listerSalles()) {
                    if (sb.length() > 1) sb.append(',');
                    sb.append("{\"salle\":").append(Json.str(s.getNom())).append(",\"k\":").append(Json.str(presence.jetonSalle(s.getNom()))).append('}');
                }
                return sb.append(']').toString();
            }
            case "/api/cours-liberes": {
                connecte(ex);
                LocalDate du, au;
                try { du = LocalDate.parse(p.get("du")); au = LocalDate.parse(p.get("au")); } catch (Exception e) { throw new Erreur(400, "Dates invalides."); }
                StringBuilder sb = new StringBuilder("[");
                for (LocalDate d = du; !d.isAfter(au); d = d.plusDays(1))
                    for (EmploiDuTemps.Cours c : presence.coursLiberes(texte(p, "salle"), d)) {
                        if (sb.length() > 1) sb.append(',');
                        sb.append("{\"date\":").append(Json.str(d.toString())).append(",\"debut\":").append(Json.str(c.debut.toString()))
                          .append(",\"fin\":").append(Json.str(c.fin.toString())).append('}');
                    }
                return sb.append(']').toString();
            }
            case "/api/problemes": {   // problèmes non résolus, affichés dans la recherche de salles
                connecte(ex);
                return Json.liste(reclCtrl.nonResolues(), Json::reclamation);
            }
            case "/api/reclamer": {
                Utilisateur u = connecte(ex);
                TypeProbleme type;
                try { type = TypeProbleme.valueOf(texte(p, "type")); } catch (Exception e) { throw new Erreur(400, "Type de problème invalide."); }
                int q = texte(p, "quantite").isEmpty() ? 0 : entier(p, "quantite");
                reclCtrl.signaler(u, salleParId(entier(p, "salle")), type, q, texte(p, "description"));
                return OK;
            }
            case "/api/mes-reclamations":
                return Json.liste(reclCtrl.mesReclamations(connecte(ex)), this::reclamationJson);
            case "/api/admin/reclamations":
                admin(ex);
                return Json.liste(reclCtrl.toutes(), this::reclamationJson);

            // ----- technicien (règle 13)
            case "/api/tech/reclamations": {
                Utilisateur u = connecte(ex);
                if (u.getRole() != Role.TECHNICIEN) throw new Erreur(403, "Accès réservé aux techniciens.");
                return Json.liste(reclCtrl.toutes(), this::reclamationJson);
            }
            case "/api/tech/prendre": {
                Utilisateur u = connecte(ex);
                reclCtrl.prendreEnCharge(reclamationParId(entier(p, "id")), u);
                return OK;
            }
            case "/api/tech/repare": {
                Utilisateur u = connecte(ex);
                reclCtrl.marquerRepare(reclamationParId(entier(p, "id")), u, texte(p, "commentaire"), p.get("photo"));
                return OK;
            }
            case "/api/reclamation-photo": {
                Utilisateur u = connecte(ex);
                Reclamation c = reclamationParId(entier(p, "id"));
                if (u.getRole() == Role.ETUDIANT || u.getRole() == Role.ENSEIGNANT)
                    if (c.getUtilisateur().getId() != u.getId()) throw new Erreur(403, "Accès refusé.");
                String ph = reclCtrl.photoApres(c);
                if (ph == null) throw new Erreur(404, "Pas de photo.");
                return "{\"photo\":" + Json.str(ph) + "}";
            }
            case "/api/admin/creer-technicien": {
                admin(ex);
                adminCtrl.creerTechnicien(texte(p, "nom"), texte(p, "prenom"), texte(p, "email"), texte(p, "motDePasse"));
                return OK;
            }
            case "/api/admin/reclamation-statut": {
                admin(ex);
                int id = entier(p, "id");
                Reclamation c = null;
                for (Reclamation x : reclCtrl.toutes()) if (x.getId() == id) c = x;
                if (c == null) throw new Erreur(404, "Réclamation introuvable.");
                StatutReclamation st;
                try { st = StatutReclamation.valueOf(texte(p, "statut")); } catch (Exception e) { throw new Erreur(400, "Statut invalide."); }
                reclCtrl.changerStatut(c, st, texte(p, "reponse"));
                return OK;
            }

            // ----- clubs (règle 14)
            case "/api/clubs": {
                Utilisateur u = connecte(ex);
                StringBuilder sb = new StringBuilder("[");
                for (Club c : clubCtrl.clubs())
                    if (c.isValide() || c.getResponsableId() == u.getId() || u.getRole() == Role.ADMIN) {
                        if (sb.length() > 1) sb.append(',');
                        sb.append(clubJson(c, u));
                    }
                return sb.append(']').toString();
            }
            case "/api/clubs/evenements": {
                Utilisateur u = connecte(ex);
                StringBuilder sb = new StringBuilder("[");
                for (Reservation r : clubCtrl.evenements()) {
                    if (r.getStatut() != Statut.ACCEPTEE && u.getRole() != Role.ADMIN && clubCtrl.clubDe(r).getResponsableId() != u.getId()) continue;
                    if (sb.length() > 1) sb.append(',');
                    sb.append(evenementJson(r, u));
                }
                return sb.append(']').toString();
            }
            case "/api/clubs/creer": {
                Utilisateur u = connecte(ex);
                clubCtrl.demander(u, texte(p, "nom"), texte(p, "description"));
                return OK;
            }
            case "/api/clubs/rejoindre": {
                Utilisateur u = connecte(ex);
                return "{\"membre\":" + clubCtrl.rejoindre(u, clubCtrl.club(entier(p, "id"))) + "}";
            }
            case "/api/clubs/organiser": {
                Utilisateur u = connecte(ex);
                LocalDate d; LocalTime deb, fin;
                try { d = LocalDate.parse(p.get("date")); deb = LocalTime.parse(p.get("debut")); fin = LocalTime.parse(p.get("fin")); }
                catch (Exception e) { throw new Erreur(400, "Date ou heure invalide."); }
                Statut s = clubCtrl.organiser(u, clubCtrl.club(entier(p, "club")), salleParId(entier(p, "salle")), d, deb, fin,
                        entier(p, "participants"), texte(p, "titre"));
                return "{\"statut\":" + Json.str(s.name()) + "}";
            }
            case "/api/clubs/participer": {
                Utilisateur u = connecte(ex);
                return "{\"inscrit\":" + clubCtrl.participer(u, reservationParId(entier(p, "id"))) + "}";
            }
            case "/api/admin/club-valider":
                admin(ex);
                clubCtrl.valider(clubCtrl.club(entier(p, "id")));
                return OK;
            case "/api/admin/club-refuser":
                admin(ex);
                clubCtrl.refuser(clubCtrl.club(entier(p, "id")), texte(p, "motif"));
                return OK;

            // ----- administrateur
            case "/api/admin/demandes":
                admin(ex);
                return Json.liste(resCtrl.demandesEnAttente(), Json::reservation);
            case "/api/admin/valider":
                admin(ex);
                { Reservation r = reservationParId(entier(p, "id")); resCtrl.valider(r); clubCtrl.apresValidation(r); }
                return OK;
            case "/api/admin/refuser":
                admin(ex);
                resCtrl.refuser(reservationParId(entier(p, "id")), texte(p, "motif"));
                return OK;
            case "/api/admin/reservations":
                admin(ex);
                return Json.liste(resCtrl.toutesLesReservations(), Json::reservation);
            case "/api/admin/salles":
                admin(ex);
                return Json.liste(adminCtrl.listerSalles(), Json::salle);
            case "/api/admin/salle-enregistrer": {
                admin(ex);
                int id = p.containsKey("id") && !p.get("id").isEmpty() ? entier(p, "id") : 0;
                TypeSalle type;
                try { type = TypeSalle.valueOf(texte(p, "type")); } catch (Exception e) { throw new Erreur(400, "Type de salle invalide."); }
                Salle s = new Salle(id, texte(p, "nom").trim(), type, entier(p, "capacite"),
                        texte(p, "equipements").trim(), "true".equals(p.get("enMaintenance")));
                if (id == 0) adminCtrl.ajouterSalle(s); else { salleParId(id); adminCtrl.modifierSalle(s); }
                return OK;
            }
            case "/api/admin/salle-supprimer":
                admin(ex);
                adminCtrl.supprimerSalle(salleParId(entier(p, "id")));
                return OK;
            case "/api/admin/utilisateurs":
                admin(ex);
                return Json.liste(adminCtrl.listerUtilisateurs(), Json::utilisateur);
            case "/api/admin/utilisateur-etat":
                admin(ex);
                adminCtrl.changerEtatCompte(utilisateurParId(entier(p, "id")), "true".equals(p.get("actif")));
                return OK;
            case "/api/admin/utilisateur-supprimer":
                admin(ex);
                adminCtrl.supprimerUtilisateur(utilisateurParId(entier(p, "id")));
                return OK;
            default:
                throw new Erreur(404, "Page introuvable.");
        }
    }
}
