package reservation.model;

import java.util.LinkedHashSet;
import java.util.Set;

/** Club de la FSM : créé par un étudiant ou un enseignant, validé par l'administration. */
public class Club implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private final int id;
    private String nom;
    private String description;
    private int responsableId;
    private boolean valide;
    private final Set<Integer> membres = new LinkedHashSet<>();

    public Club(int id, String nom, String description, int responsableId) {
        this.id = id; this.nom = nom; this.description = description; this.responsableId = responsableId;
        membres.add(responsableId);
    }

    public int getId() { return id; }
    public String getNom() { return nom; }
    public String getDescription() { return description; }
    public int getResponsableId() { return responsableId; }
    public boolean isValide() { return valide; }
    public void setValide(boolean valide) { this.valide = valide; }
    public Set<Integer> getMembres() { return membres; }
}
