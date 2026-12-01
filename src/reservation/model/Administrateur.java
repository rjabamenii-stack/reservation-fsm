package reservation.model;

public class Administrateur extends Utilisateur {
    public Administrateur(int id, String nom, String prenom, String email, String motDePasse, boolean actif) {
        super(id, nom, prenom, email, motDePasse, actif);
    }

    @Override
    public Role getRole() { return Role.ADMIN; }
}
