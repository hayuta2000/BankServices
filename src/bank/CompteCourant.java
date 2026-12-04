package bank;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public class CompteCourant extends CompteBancaire {
    private final BigDecimal decouvertAutorise;

    public CompteCourant(int id, String numeroCompte, int clientId, String nomClient,
                         BigDecimal solde, BigDecimal decouvertAutorise, String dateOuverture) {
        super(id, numeroCompte, clientId, nomClient, solde, dateOuverture);
        this.decouvertAutorise = decouvertAutorise != null
                ? decouvertAutorise.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public String getTypeCompte() {
        return "COURANT";
    }

    @Override
    public BigDecimal getPlafondDisponible() {
        return solde.add(decouvertAutorise).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public boolean peutRetirer(BigDecimal montant) {
        return montant != null
                && montant.compareTo(BigDecimal.ZERO) > 0
                && montant.compareTo(getPlafondDisponible()) <= 0;
    }

    public BigDecimal getDecouvertAutorise() {
        return decouvertAutorise;
    }

    @Override
    public String toJson() {
        return String.format(
                Locale.US,
                "{\"numeroCompte\":\"%s\",\"nomClient\":\"%s\",\"typeCompte\":\"COURANT\",\"solde\":%s,\"decouvertAutorise\":%s,\"dateOuverture\":\"%s\"}",
                escape(numeroCompte),
                escape(nomClient),
                solde.toPlainString(),
                decouvertAutorise.toPlainString(),
                escape(dateOuverture)
        );
    }
}
