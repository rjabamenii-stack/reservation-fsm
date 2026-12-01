package reservation.model;

import java.time.LocalDateTime;

/** Réclamation sur l'état d'une salle (chaises manquantes, data show en panne...). */
public class Reclamation implements java.io.Serializable {
    private int id;
    private Utilisateur utilisateur;
    private Salle salle;
    private TypeProbleme type;
    private int quantite;              // nombre de chaises / tables manquantes (0 si sans objet)
    private String description;
    private LocalDateTime dateCreation;
    private StatutReclamation statut;
    private String reponse;            // réponse de l'administrateur

    public Reclamation(int id, Utilisateur utilisateur, Salle salle, TypeProbleme type, int quantite,
                       String description, LocalDateTime dateCreation, StatutReclamation statut, String reponse) {
        this.id = id;
        this.utilisateur = utilisateur;
        this.salle = salle;
        this.type = type;
        this.quantite = quantite;
        this.description = description;
        this.dateCreation = dateCreation;
        this.statut = statut;
        this.reponse = reponse;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public Utilisateur getUtilisateur() { return utilisateur; }
    public Salle getSalle() { return salle; }
    public void setSalle(Salle salle) { this.salle = salle; }
    public TypeProbleme getType() { return type; }
    public int getQuantite() { return quantite; }
    public String getDescription() { return description; }
    public LocalDateTime getDateCreation() { return dateCreation; }
    public StatutReclamation getStatut() { return statut; }
    public void setStatut(StatutReclamation statut) { this.statut = statut; }
    public String getReponse() { return reponse; }
    public void setReponse(String reponse) { this.reponse = reponse; }
}
