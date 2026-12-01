package reservation.model;

import java.time.LocalDateTime;

public class Notification implements java.io.Serializable {
    private int id;
    private int idUtilisateur;
    private String message;
    private LocalDateTime dateEnvoi;
    private boolean lue;

    public Notification(int id, int idUtilisateur, String message, LocalDateTime dateEnvoi, boolean lue) {
        this.id = id;
        this.idUtilisateur = idUtilisateur;
        this.message = message;
        this.dateEnvoi = dateEnvoi;
        this.lue = lue;
    }

    public int getId() { return id; }
    public int getIdUtilisateur() { return idUtilisateur; }
    public String getMessage() { return message; }
    public LocalDateTime getDateEnvoi() { return dateEnvoi; }
    public boolean isLue() { return lue; }
    public void setLue(boolean lue) { this.lue = lue; }
}
