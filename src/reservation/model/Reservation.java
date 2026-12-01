package reservation.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class Reservation implements java.io.Serializable {
    private int id;
    private Utilisateur utilisateur;
    private Salle salle;
    private LocalDate date;
    private LocalTime heureDebut;
    private LocalTime heureFin;
    private int nbParticipants;
    private String motif;
    private Statut statut;
    private String motifRefus;
    private boolean presenceConfirmee;

    public Reservation(int id, Utilisateur utilisateur, Salle salle, LocalDate date, LocalTime heureDebut,
                       LocalTime heureFin, int nbParticipants, String motif, Statut statut, String motifRefus) {
        this.id = id;
        this.utilisateur = utilisateur;
        this.salle = salle;
        this.date = date;
        this.heureDebut = heureDebut;
        this.heureFin = heureFin;
        this.nbParticipants = nbParticipants;
        this.motif = motif;
        this.statut = statut;
        this.motifRefus = motifRefus;
    }

    /** Deux réservations sont en conflit si même salle, même date et créneaux qui se chevauchent. */
    public boolean chevauche(Reservation r) {
        return salle.getId() == r.salle.getId()
                && date.equals(r.date)
                && heureDebut.isBefore(r.heureFin)
                && r.heureDebut.isBefore(heureFin);
    }

    public LocalDateTime getDebut() { return LocalDateTime.of(date, heureDebut); }
    public LocalDateTime getFinConfirmation() { return getDebut().plusMinutes(15); }
    public boolean isPresenceConfirmee() { return presenceConfirmee; }
    public void setPresenceConfirmee(boolean p) { this.presenceConfirmee = p; }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public Utilisateur getUtilisateur() { return utilisateur; }
    public void setUtilisateur(Utilisateur utilisateur) { this.utilisateur = utilisateur; }
    public Salle getSalle() { return salle; }
    public void setSalle(Salle salle) { this.salle = salle; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public LocalTime getHeureDebut() { return heureDebut; }
    public void setHeureDebut(LocalTime heureDebut) { this.heureDebut = heureDebut; }
    public LocalTime getHeureFin() { return heureFin; }
    public void setHeureFin(LocalTime heureFin) { this.heureFin = heureFin; }
    public int getNbParticipants() { return nbParticipants; }
    public void setNbParticipants(int nbParticipants) { this.nbParticipants = nbParticipants; }
    public String getMotif() { return motif; }
    public void setMotif(String motif) { this.motif = motif; }
    public Statut getStatut() { return statut; }
    public void setStatut(Statut statut) { this.statut = statut; }
    public String getMotifRefus() { return motifRefus; }
    public void setMotifRefus(String motifRefus) { this.motifRefus = motifRefus; }
}
