package bank;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public class CompteEpargne extends CompteBancaire {
    private final BigDecimal tauxInteret;

    public CompteEpargne(int id, String numeroCompte, int clientId, String nomClient,
                         BigDecimal solde, BigDecimal tauxInteret, String dateOuverture) {
        super(id, numeroCompte, clientId, nomClient, solde, dateOuverture);
        this.tauxInteret = tauxInteret != null
                ? tauxInteret.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public String getTypeCompte() {
        return "EPARGNE";
    }

    @Override
    public BigDecimal getPlafondDisponible() {
        return solde.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public boolean peutRetirer(BigDecimal montant) {
        return montant != null
                && montant.compareTo(BigDecimal.ZERO) > 0
                && montant.compareTo(solde) <= 0;
    }

    public BigDecimal getTauxInteret() {
        return tauxInteret;
    }

    @Override
    public String toJson() {
        return String.format(
                Locale.US,
                "{\"numeroCompte\":\"%s\",\"nomClient\":\"%s\",\"typeCompte\":\"EPARGNE\",\"solde\":%s,\"tauxInteret\":%s,\"dateOuverture\":\"%s\"}",
                escape(numeroCompte),
                escape(nomClient),
                solde.toPlainString(),
                tauxInteret.toPlainString(),
                escape(dateOuverture)
        );
    }
}
