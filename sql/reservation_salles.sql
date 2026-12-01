-- =========================================================
--  Projet Genie Logiciel - Plateforme de reservation de salles
--  FSM - LGLSI2 - 2026/2027
--  Groupe : Ameni Rjab, Youssef Jebabli, Sirine Azzouzi
--  SGBD : Oracle 11g XE
--
--  Execution : ouvrir "Run SQL Command Line" puis taper :
--     connect system
--     (mot de passe de SYSTEM choisi a l'installation d'Oracle)
--     @C:\Users\USER\Downloads\ReservationSalles\ReservationSalles\sql\reservation_salles.sql
-- =========================================================

-- ---------- Utilisateur Oracle du projet ----------
CREATE USER resa IDENTIFIED BY resa123;
GRANT CONNECT, RESOURCE TO resa;
CONNECT resa/resa123

-- ---------- Table UTILISATEUR ----------
CREATE TABLE utilisateur (
    id            NUMBER PRIMARY KEY,
    nom           VARCHAR2(50)  NOT NULL,
    prenom        VARCHAR2(50)  NOT NULL,
    email         VARCHAR2(100) NOT NULL UNIQUE,
    mot_de_passe  VARCHAR2(64)  NOT NULL,
    role          VARCHAR2(10)  NOT NULL CHECK (role IN ('ETUDIANT','ENSEIGNANT','ADMIN','TECHNICIEN')),
    actif         NUMBER(1) DEFAULT 1 NOT NULL CHECK (actif IN (0,1))
);

-- ---------- Table SALLE ----------
CREATE TABLE salle (
    id             NUMBER PRIMARY KEY,
    nom            VARCHAR2(50) NOT NULL UNIQUE,
    type           VARCHAR2(12) NOT NULL CHECK (type IN ('SALLE_COURS','LABO','AMPHI')),
    capacite       NUMBER NOT NULL CHECK (capacite > 0),
    equipements    VARCHAR2(255),
    en_maintenance NUMBER(1) DEFAULT 0 NOT NULL CHECK (en_maintenance IN (0,1))
);

-- ---------- Table RESERVATION ----------
CREATE TABLE reservation (
    id               NUMBER PRIMARY KEY,
    id_utilisateur   NUMBER NOT NULL REFERENCES utilisateur(id) ON DELETE CASCADE,
    id_salle         NUMBER NOT NULL REFERENCES salle(id) ON DELETE CASCADE,
    date_res         DATE NOT NULL,
    heure_debut      VARCHAR2(5) NOT NULL,
    heure_fin        VARCHAR2(5) NOT NULL,
    nb_participants  NUMBER NOT NULL,
    motif            VARCHAR2(255),
    presence_confirmee NUMBER(1) DEFAULT 0 NOT NULL,
    statut           VARCHAR2(10) DEFAULT 'EN_ATTENTE' NOT NULL
                     CHECK (statut IN ('EN_ATTENTE','ACCEPTEE','REFUSEE','ANNULEE','LIBEREE')),
    motif_refus      VARCHAR2(255),
    date_creation    TIMESTAMP DEFAULT SYSTIMESTAMP,
    CONSTRAINT ck_heures CHECK (heure_debut < heure_fin)
);

-- ---------- Table NOTIFICATION ----------
CREATE TABLE notification (
    id              NUMBER PRIMARY KEY,
    id_utilisateur  NUMBER NOT NULL REFERENCES utilisateur(id) ON DELETE CASCADE,
    message         VARCHAR2(255) NOT NULL,
    date_envoi      TIMESTAMP DEFAULT SYSTIMESTAMP,
    lue             NUMBER(1) DEFAULT 0 NOT NULL
);

-- ---------- Table RECLAMATION (problèmes signalés dans les salles) ----------
CREATE TABLE reclamation (
    id              NUMBER PRIMARY KEY,
    id_utilisateur  NUMBER NOT NULL REFERENCES utilisateur(id) ON DELETE CASCADE,
    id_salle        NUMBER NOT NULL REFERENCES salle(id) ON DELETE CASCADE,
    type_probleme   VARCHAR2(15) NOT NULL
                    CHECK (type_probleme IN ('CHAISES','TABLES','DATA_SHOW','CLIMATISATION','ELECTRICITE','PROPRETE','AUTRE')),
    quantite        NUMBER DEFAULT 0 NOT NULL CHECK (quantite >= 0),
    description     VARCHAR2(500) NOT NULL,
    date_creation   TIMESTAMP DEFAULT SYSTIMESTAMP,
    statut          VARCHAR2(10) DEFAULT 'OUVERTE' NOT NULL CHECK (statut IN ('OUVERTE','EN_COURS','RESOLUE')),
    reponse         VARCHAR2(255)
);
CREATE SEQUENCE seq_reclamation START WITH 1;

-- ---------- Sequences (identifiants automatiques) ----------
CREATE SEQUENCE seq_utilisateur START WITH 1;
CREATE SEQUENCE seq_salle START WITH 1;
CREATE SEQUENCE seq_reservation START WITH 1;
CREATE SEQUENCE seq_notification START WITH 1;

-- ---------- Donnees de test ----------
-- Mots de passe : admin123 / prof123 / etud123 (cryptes en SHA-256)
INSERT INTO utilisateur VALUES (seq_utilisateur.NEXTVAL, 'Admin', 'FSM', 'admin@fsm.tn', '240be518fabd2724ddb6f04eeb1da5967448d7e831c08c8fa822809f74c720a9', 'ADMIN', 1);
INSERT INTO utilisateur VALUES (seq_utilisateur.NEXTVAL, 'Ben Ali', 'Mohamed', 'prof@fsm.tn', '00624b02e1f9b996a3278f559d5d55313552ad2c0bafc82adfd975c12df61eaf', 'ENSEIGNANT', 1);
INSERT INTO utilisateur VALUES (seq_utilisateur.NEXTVAL, 'Rjab', 'Ameni', 'ameni@fsm.tn', '8285f134eeefb1b59dcde5eb4c322e5939f52e053480b9d3757517d3b93e20bb', 'ETUDIANT', 1);
INSERT INTO utilisateur VALUES (seq_utilisateur.NEXTVAL, 'Jebabli', 'Youssef', 'youssef@fsm.tn', '8285f134eeefb1b59dcde5eb4c322e5939f52e053480b9d3757517d3b93e20bb', 'ETUDIANT', 1);
INSERT INTO utilisateur VALUES (seq_utilisateur.NEXTVAL, 'Azzouzi', 'Sirine', 'sirine@fsm.tn', '8285f134eeefb1b59dcde5eb4c322e5939f52e053480b9d3757517d3b93e20bb', 'ETUDIANT', 1);

INSERT INTO salle VALUES (seq_salle.NEXTVAL, 'Salle A1', 'SALLE_COURS', 40, 'Tableau, Data show', 0);
INSERT INTO salle VALUES (seq_salle.NEXTVAL, 'Salle A2', 'SALLE_COURS', 30, 'Tableau', 0);
INSERT INTO salle VALUES (seq_salle.NEXTVAL, 'Labo Info 1', 'LABO', 25, '25 PC, Data show', 0);
INSERT INTO salle VALUES (seq_salle.NEXTVAL, 'Labo Info 2', 'LABO', 20, '20 PC', 1);
INSERT INTO salle VALUES (seq_salle.NEXTVAL, 'Amphi B', 'AMPHI', 200, 'Micro, Data show', 0);

COMMIT;

SELECT 'Base creee avec succes' AS resultat FROM dual;

