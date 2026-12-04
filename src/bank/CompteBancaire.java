package bank;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public abstract class CompteBancaire {
    protected final int id;
    protected final String numeroCompte;
    protected final int clientId;
    protected final String nomClient;
    protected BigDecimal solde;
    protected final String dateOuverture;

    protected CompteBancaire(int id, String numeroCompte, int clientId, String nomClient,
                             BigDecimal solde, String dateOuverture) {
        this.id = id;
        this.numeroCompte = numeroCompte;
        this.clientId = clientId;
        this.nomClient = nomClient;
        this.solde = solde != null ? solde.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        this.dateOuverture = dateOuverture;
    }

    public abstract String getTypeCompte();
    public abstract boolean peutRetirer(BigDecimal montant);
    public abstract BigDecimal getPlafondDisponible();

    public void deposer(BigDecimal montant) {
        if (montant == null || montant.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Le montant du dépôt doit être strictement positif.");
        }
        this.solde = this.solde.add(montant).setScale(2, RoundingMode.HALF_UP);
    }

    public void retirer(BigDecimal montant) {
        if (montant == null || montant.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Le montant du retrait doit être strictement positif.");
        }
        if (!peutRetirer(montant)) {
            throw new IllegalArgumentException("Solde insuffisant ou limite autorisée dépassée pour le compte " + numeroCompte + ".");
        }
        this.solde = this.solde.subtract(montant).setScale(2, RoundingMode.HALF_UP);
    }

    public int getId() { return id; }
    public String getNumeroCompte() { return numeroCompte; }
    public int getClientId() { return clientId; }
    public String getNomClient() { return nomClient; }
    public BigDecimal getSolde() { return solde; }
    public String getDateOuverture() { return dateOuverture; }

    public String toJson() {
        return String.format(
                Locale.US,
                "{\"numeroCompte\":\"%s\",\"nomClient\":\"%s\",\"typeCompte\":\"%s\",\"solde\":%s,\"dateOuverture\":\"%s\"}",
                escape(numeroCompte),
                escape(nomClient),
                escape(getTypeCompte()),
                solde.toPlainString(),
                escape(dateOuverture)
        );
    }

    protected String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
