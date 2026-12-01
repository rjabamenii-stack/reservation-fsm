package reservation.model;

public class Salle implements java.io.Serializable {
    private int id;
    private String nom;
    private TypeSalle type;
    private int capacite;
    private String equipements;
    private boolean enMaintenance;

    public Salle(int id, String nom, TypeSalle type, int capacite, String equipements, boolean enMaintenance) {
        this.id = id;
        this.nom = nom;
        this.type = type;
        this.capacite = capacite;
        this.equipements = equipements;
        this.enMaintenance = enMaintenance;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public TypeSalle getType() { return type; }
    public void setType(TypeSalle type) { this.type = type; }
    public int getCapacite() { return capacite; }
    public void setCapacite(int capacite) { this.capacite = capacite; }
    public String getEquipements() { return equipements; }
    public void setEquipements(String equipements) { this.equipements = equipements; }
    public boolean isEnMaintenance() { return enMaintenance; }
    public void setEnMaintenance(boolean enMaintenance) { this.enMaintenance = enMaintenance; }

    @Override
    public String toString() { return nom + " (" + type + ", " + capacite + " places)"; }
}
