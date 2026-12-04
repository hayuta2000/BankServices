package bank;

public class Client {
    private int id;
    private String nom;
    private String prenom;
    private String telephone;
    private String email;

    public Client() {}

    public Client(int id, String nom, String prenom, String telephone, String email) {
        this.id = id;
        this.nom = nom;
        this.prenom = prenom;
        this.telephone = telephone;
        this.email = email;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getNomComplet() {
        return (prenom != null ? prenom : "") + " " + (nom != null ? nom : "");
    }

    public String toJson() {
        return String.format(
            "{\"id\":%d,\"nom\":\"%s\",\"prenom\":\"%s\",\"telephone\":\"%s\",\"email\":\"%s\",\"nomComplet\":\"%s\"}",
            id, escape(nom), escape(prenom), escape(telephone), escape(email), escape(getNomComplet().trim())
        );
    }

    private String escape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
