package reservation.model;

/** Technicien de maintenance : traite les réclamations sur l'état des salles. */
public class Technicien extends Utilisateur {
    public Technicien(int id, String nom, String prenom, String email, String motDePasse, boolean actif) {
        super(id, nom, prenom, email, motDePasse, actif);
    }

    @Override
    public Role getRole() { return Role.TECHNICIEN; }
}
