package reservation.model;

public enum TypeProbleme {
    CHAISES("Chaises manquantes"),
    TABLES("Tables manquantes"),
    DATA_SHOW("Data show en panne"),
    CLIMATISATION("Climatisation / chauffage"),
    ELECTRICITE("Électricité / prises"),
    PROPRETE("Propreté"),
    AUTRE("Autre problème");

    private final String libelle;
    TypeProbleme(String libelle) { this.libelle = libelle; }
    public String getLibelle() { return libelle; }
}
