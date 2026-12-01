package reservation.model;

public class Etudiant extends Utilisateur {
    public Etudiant(int id, String nom, String prenom, String email, String motDePasse, boolean actif) {
        super(id, nom, prenom, email, motDePasse, actif);
    }

    @Override
    public Role getRole() { return Role.ETUDIANT; }
}
