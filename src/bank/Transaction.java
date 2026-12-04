package bank;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public class Transaction {
    private final int id;
    private final int compteId;
    private final String numeroCompte;
    private final Integer compteCibleId;
    private final String numeroCompteCible;
    private final String typeOperation;
    private final BigDecimal montant;
    private final BigDecimal fraisSimules;
    private final String description;
    private final String dateOperation;

    public Transaction(int id, int compteId, String numeroCompte, Integer compteCibleId, String numeroCompteCible,
                       String typeOperation, BigDecimal montant, BigDecimal fraisSimules,
                       String description, String dateOperation) {
        this.id = id;
        this.compteId = compteId;
        this.numeroCompte = numeroCompte;
        this.compteCibleId = compteCibleId;
        this.numeroCompteCible = numeroCompteCible;
        this.typeOperation = typeOperation;
        this.montant = montant != null ? montant.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        this.fraisSimules = fraisSimules != null ? fraisSimules.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        this.description = description;
        this.dateOperation = dateOperation;
    }

    public int getId() { return id; }
    public int getCompteId() { return compteId; }
    public String getNumeroCompte() { return numeroCompte; }
    public Integer getCompteCibleId() { return compteCibleId; }
    public String getNumeroCompteCible() { return numeroCompteCible; }
    public String getTypeOperation() { return typeOperation; }
    public BigDecimal getMontant() { return montant; }
    public BigDecimal getFraisSimules() { return fraisSimules; }
    public String getDescription() { return description; }
    public String getDateOperation() { return dateOperation; }

    public String toJson() {
        String cibleJson = numeroCompteCible == null ? "null" : "\"" + escape(numeroCompteCible) + "\"";
        return String.format(
                Locale.US,
                "{\"numeroCompte\":\"%s\",\"numeroCompteCible\":%s,\"typeOperation\":\"%s\",\"montant\":%s,\"fraisSimules\":%s,\"description\":\"%s\",\"dateOperation\":\"%s\"}",
                escape(numeroCompte),
                cibleJson,
                escape(typeOperation),
                montant.toPlainString(),
                fraisSimules.toPlainString(),
                escape(description),
                escape(dateOperation)
        );
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
