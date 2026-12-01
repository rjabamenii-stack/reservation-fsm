# Plateforme de réservation de salles

Projet de Génie Logiciel, FSM, LGLSI2, 2026–2027
Groupe : **Ameni Rjab, Youssef Jebabli, Sirine Azzouzi**

Application Java en deux versions : **site web** (serveur HTTP intégré à Java) et **application bureau** (Swing). Architecture **MVC**, base Oracle ou fichier local.

## Version Web (site)

1. Dans Eclipse, ouvrir `src/reservation/web/WebServer.java`, puis **Run** (bouton vert ▶).
2. Ouvrir le navigateur sur **http://localhost:8080**.

Le site marche sur PC et sur téléphone (étudiant, enseignant et administrateur).

### Mettre le site en ligne (Render, gratuit)
1. Mettre le projet sur GitHub (compte `rjabamenii-stack`).
2. Sur **render.com** : *New → Web Service* → choisir le dépôt GitHub → Render détecte le `Dockerfile` → *Create Web Service*.
3. Après quelques minutes, le site est accessible avec un lien du type `https://reservation-salles.onrender.com`.

Attention : sur l'offre gratuite de Render, les données (fichier) sont effacées à chaque redémarrage du serveur.
Pour garder les données définitivement, il faut brancher une vraie base de données (étape suivante du projet).

## Version bureau (Java Swing)

Ouvrir `src/reservation/Main.java`, puis **Run** (bouton vert ▶). C'est tout.

L'application fonctionne de deux façons :
- **Mode local (par défaut)** : sans base à installer, les données sont enregistrées dans le fichier
  `reservation_salles_data.ser` (dans le dossier de l'utilisateur Windows).
- **Mode Oracle** : si la base Oracle existe, l'application l'utilise automatiquement.
  1. Run SQL Command Line : `connect system`, puis
     `@C:\Users\USER\Downloads\ReservationSalles\ReservationSalles\sql\reservation_salles.sql`
  2. Eclipse : clic droit sur le projet → Build Path → Add External Archives →
     `C:\oraclexe\app\oracle\product\11.2.0\server\jdbc\lib\ojdbc6.jar`

## Comptes de test

| Rôle | Email | Mot de passe |
|---|---|---|
| Administrateur | admin@fsm.tn | admin123 |
| Enseignant | prof@fsm.tn | prof123 |
| Étudiant | ameni@fsm.tn | etud123 |
| Étudiant | youssef@fsm.tn | etud123 |
| Étudiant | sirine@fsm.tn | etud123 |

## Structure (MVC)

```
src/reservation/
  Main.java
  model/       Utilisateur (abstraite), Etudiant, Enseignant, Administrateur,
               Salle, Reservation, Notification, Role, TypeSalle, Statut
  dao/         UtilisateurDAO, SalleDAO, ReservationDAO, NotificationDAO   (accès BD Oracle, JDBC)
  controller/  AuthController, ReservationController, AdminController,
               ReglesReservation (règles de gestion), ReservationException
  web/         WebServer (serveur + API), Json, index.html (interface du site)
  view/        LoginFrame, InscriptionDialog, UtilisateurFrame, AdminFrame,
               SalleDialog, ProfilPanel, StatistiquesPanel, UI
  util/        DBConnection (Singleton), PasswordUtil (SHA-256), Sequence, LocalStore (mode local)
sql/reservation_salles.sql   (script Oracle)
```

## Règles de gestion appliquées

1. Pas deux réservations acceptées sur la même salle et le même créneau.
2. Heure de début avant l'heure de fin.
3. Nombre de participants inférieur ou égal à la capacité.
4. Pas de réservation dans le passé.
5. Enseignant : acceptée automatiquement si la salle est libre, et ses demandes sont prioritaires (les demandes étudiantes en conflit sont refusées). Étudiant : validation par l'admin.
6. Un étudiant a au maximum 2 demandes en attente.
7. Annulation au plus tard 2 h avant le début.
8. Salle en maintenance non réservable.

## Réclamations sur l'état des salles

Un étudiant ou un enseignant peut signaler un problème dans une salle : chaises ou tables manquantes (avec le nombre),
data show en panne, climatisation, électricité, propreté ou autre. L'administrateur la prend en charge puis la marque
résolue avec une réponse ; l'auteur reçoit une notification à chaque étape. Les problèmes non résolus s'affichent
à côté de la salle dans la recherche de salles libres.

Règles : description d'au moins 10 caractères, nombre obligatoire pour les chaises et les tables, et un même problème
ne peut pas être signalé deux fois pour la même salle tant qu'il n'est pas résolu.

## Planning des salles et emplois du temps FSM
- `src/reservation/web/emplois.json` contient les emplois du temps de la FSM (198 classes, semaines A et B), relevés sur https://fsm.edupage.org/timetable/.
- Format : `{"classes":[...], "seances":[[semaine, jour 0-5, "séances", matière, salle, enseignant, [classes]]]}` ; séances : 1 = 08:30–10:00 … 6 = 17:15–18:45. La semaine du 30/11/2026 est la semaine A.
- Règle 10 : impossible de réserver une salle pendant un cours prévu (recherche de salles libres, réservation et validation par l'admin).
- Onglet « Planning des salles » : la semaine d'une salle (cours, réservations, créneaux libres → clic pour réserver).
- Au premier lancement en mode local, les salles réelles de la FSM sont créées à partir des emplois du temps (capacité estimée).

## Présence des enseignants à leurs cours (règle 11)
- Chaque enseignant relie son compte à son nom dans l'emploi du temps (onglet « Mes cours du jour »).
- Le jour du cours, il clique sur « Je suis là » (de 10 minutes avant à 15 minutes après le début).
- Sans confirmation 15 minutes après le début, le cours est considéré comme non assuré : la salle devient libre jusqu'à la fin de la séance,
  elle apparaît « Cours libéré » dans le planning et peut être réservée. L'enseignant et l'administration reçoivent une notification.
- Seuls les cours des enseignants inscrits sur la plateforme sont concernés.

## QR code de présence (règle 12)
- Onglet admin « QR codes des salles » : un QR code par salle, à imprimer et coller sur la porte (bouton « Imprimer »).
- Chaque QR code contient un lien secret propre à la salle. En le scannant, l'enseignant (ou l'étudiant qui a réservé) ouvre le site,
  se connecte si besoin, et sa présence est confirmée automatiquement pour son cours ou sa réservation en cours dans cette salle.
- Un QR code d'une autre salle ou un lien inventé est refusé : il faut être devant la bonne salle.

## Technicien (règle 13)
- Nouveau rôle TECHNICIEN : les comptes sont créés par l'administrateur (onglet « Utilisateurs » → « Créer un compte technicien »).
- Espace technicien : « À traiter » (nouvelles réclamations), « Mes interventions », « Terminées ».
- Le technicien prend en charge une réclamation (l'étudiant est prévenu), répare, puis la marque « réparée » avec un commentaire
  et une photo de la salle après réparation (prise avec le téléphone). L'étudiant et l'administration reçoivent une notification
  et peuvent voir la photo.


## Règle 14 : les clubs de la FSM

- Un étudiant ou un enseignant demande la création d'un club (nom + description) ; l'administration le valide ou le refuse (onglet **Clubs**).
- Les étudiants rejoignent un club en un clic et sont prévenus de ses événements.
- Le responsable organise un événement : il choisit une salle libre ; la réservation suit toutes les règles (conflits, emploi du temps, capacité, validation par l'administration).
- Une fois l'événement accepté, les membres reçoivent une notification et chacun peut s'inscrire, dans la limite des places prévues.

## Recherche « Où est… ? »

Onglet pour les étudiants et les enseignants : on cherche dans les emplois du temps de la FSM par nom d'enseignant, de classe (ex. 2BTD5TP09), de filière (licence, prépa MP/PC, mastère), de matière ou de salle, pour un jour et une heure (« Maintenant » par défaut). Le site répond directement : « BOUKADIDA.A est en INF.307, de 10:15 à 11:45, pour génie logiciel TP ».
