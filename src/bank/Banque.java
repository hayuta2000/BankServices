package bank;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class Banque {
    private final String nomBanque;

    public Banque(String nomBanque) {
        this.nomBanque = nomBanque;
    }

    public String getNomBanque() {
        return nomBanque;
    }

    /* ==================== UTILITAIRES ==================== */

    public boolean verifierMontant(BigDecimal montant) {
        return montant != null && montant.compareTo(BigDecimal.ZERO) > 0;
    }

    public BigDecimal calculerSolde(BigDecimal soldeInitial, List<Transaction> operations) {
        BigDecimal soldeCalcule = soldeInitial != null
                ? soldeInitial.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        if (operations == null) {
            return soldeCalcule;
        }

        for (Transaction tx : operations) {
            String type = tx.getTypeOperation();
            if ("DEPOT".equals(type) || "VIREMENT_ENTRANT".equals(type)) {
                soldeCalcule = soldeCalcule.add(tx.getMontant());
            } else if ("RETRAIT".equals(type) || "VIREMENT_SORTANT".equals(type)) {
                soldeCalcule = soldeCalcule.subtract(tx.getMontant());
            }
        }
        return soldeCalcule.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculerTotalOperations(List<Transaction> operations, String typeCible) {
        BigDecimal total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (operations == null || typeCible == null) {
            return total;
        }
        for (Transaction tx : operations) {
            if (typeCible.equalsIgnoreCase(tx.getTypeOperation())) {
                total = total.add(tx.getMontant());
            }
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Fonction pure : calcule les frais simulés (1% avec minimum 50.00 DA)
     * pour les retraits et virements sortants.
     */
    public BigDecimal calculerFraisBancairesPurs(BigDecimal montant, String typeOperation) {
        if (montant == null || montant.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        if ("RETRAIT".equalsIgnoreCase(typeOperation) || "VIREMENT_SORTANT".equalsIgnoreCase(typeOperation)) {
            BigDecimal frais = montant.multiply(new BigDecimal("0.01")).setScale(2, RoundingMode.HALF_UP);
            BigDecimal minimum = new BigDecimal("50.00");
            return frais.compareTo(minimum) < 0 ? minimum : frais;
        }
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculerTotalFonctionnel(List<Transaction> operations, String typeCible) {
        if (operations == null || typeCible == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return operations.stream()
                .filter(tx -> typeCible.equalsIgnoreCase(tx.getTypeOperation()))
                .map(Transaction::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /* ==================== CLIENTS ==================== */

    public List<Client> getAllClients(String recherche) throws SQLException {
        List<Client> clients = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT id, nom, prenom, telephone, email FROM clients");
        boolean hasSearch = recherche != null && !recherche.trim().isEmpty();

        if (hasSearch) {
            sql.append(" WHERE LOWER(nom) LIKE ? OR LOWER(prenom) LIKE ? OR LOWER(email) LIKE ? OR telephone LIKE ?");
        }
        sql.append(" ORDER BY nom ASC, prenom ASC");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            if (hasSearch) {
                String pattern = "%" + recherche.trim().toLowerCase() + "%";
                ps.setString(1, pattern);
                ps.setString(2, pattern);
                ps.setString(3, pattern);
                ps.setString(4, "%" + recherche.trim() + "%");
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    clients.add(new Client(
                            rs.getInt("id"),
                            rs.getString("nom"),
                            rs.getString("prenom"),
                            rs.getString("telephone"),
                            rs.getString("email")));
                }
            }
        }
        return clients;
    }

    public Client ajouterClient(String nom, String prenom, String telephone, String email) throws SQLException {
        validerClient(nom, prenom, email);

        String sql = "INSERT INTO clients (nom, prenom, telephone, email) VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, nom.trim());
            ps.setString(2, prenom.trim());
            ps.setString(3, telephone == null ? "" : telephone.trim());
            ps.setString(4, email.trim());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                int newId = keys.next() ? keys.getInt(1) : 0;
                return new Client(newId, nom.trim(), prenom.trim(), telephone == null ? "" : telephone.trim(), email.trim());
            }
        }
    }

    public void modifierClient(int id, String nom, String prenom, String telephone, String email) throws SQLException {
        validerClient(nom, prenom, email);

        String sql = "UPDATE clients SET nom = ?, prenom = ?, telephone = ?, email = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, nom.trim());
            ps.setString(2, prenom.trim());
            ps.setString(3, telephone == null ? "" : telephone.trim());
            ps.setString(4, email.trim());
            ps.setInt(5, id);

            int updated = ps.executeUpdate();
            if (updated == 0) {
                throw new IllegalArgumentException("Client introuvable.");
            }
        }
    }

    private void validerClient(String nom, String prenom, String email) {
        if (nom == null || nom.trim().isEmpty()
                || prenom == null || prenom.trim().isEmpty()
                || email == null || email.trim().isEmpty()) {
            throw new IllegalArgumentException("Le nom, le prénom et l'email sont obligatoires.");
        }
    }

    /* ==================== COMPTES ==================== */

    public List<CompteBancaire> getAllComptes() throws SQLException {
        List<CompteBancaire> comptes = new ArrayList<>();
        String sql = "SELECT c.id, c.numero_compte, c.client_id, c.type_compte, c.solde, "
                + "c.decouvert_autorise, c.taux_interet, c.date_ouverture, "
                + "CONCAT(cl.prenom, ' ', cl.nom) AS nom_client "
                + "FROM comptes c "
                + "JOIN clients cl ON c.client_id = cl.id "
                + "ORDER BY c.numero_compte ASC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                comptes.add(mapCompte(rs));
            }
        }
        return comptes;
    }

    public CompteBancaire getCompteByNumero(String numeroCompte) throws SQLException {
        if (numeroCompte == null || numeroCompte.trim().isEmpty()) {
            throw new IllegalArgumentException("Le numéro de compte est obligatoire.");
        }
        try (Connection conn = DatabaseConnection.getConnection()) {
            return getCompteByNumeroInternal(conn, numeroCompte.trim());
        }
    }

    private CompteBancaire getCompteByNumeroInternal(Connection conn, String numeroCompte) throws SQLException {
        String sql = "SELECT c.id, c.numero_compte, c.client_id, c.type_compte, c.solde, "
                + "c.decouvert_autorise, c.taux_interet, c.date_ouverture, "
                + "CONCAT(cl.prenom, ' ', cl.nom) AS nom_client "
                + "FROM comptes c "
                + "JOIN clients cl ON c.client_id = cl.id "
                + "WHERE c.numero_compte = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, numeroCompte);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Compte introuvable : " + numeroCompte);
                }
                return mapCompte(rs);
            }
        }
    }

    private CompteBancaire getCompteByIdInternal(Connection conn, int compteId) throws SQLException {
        String sql = "SELECT c.id, c.numero_compte, c.client_id, c.type_compte, c.solde, "
                + "c.decouvert_autorise, c.taux_interet, c.date_ouverture, "
                + "CONCAT(cl.prenom, ' ', cl.nom) AS nom_client "
                + "FROM comptes c "
                + "JOIN clients cl ON c.client_id = cl.id "
                + "WHERE c.id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, compteId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new IllegalArgumentException("Compte introuvable.");
                }
                return mapCompte(rs);
            }
        }
    }

    private CompteBancaire mapCompte(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String numero = rs.getString("numero_compte");
        int clientId = rs.getInt("client_id");
        String nomClient = rs.getString("nom_client");
        String type = rs.getString("type_compte");
        BigDecimal solde = rs.getBigDecimal("solde");
        String dateOuverture = String.valueOf(rs.getDate("date_ouverture"));

        if ("EPARGNE".equalsIgnoreCase(type)) {
            return new CompteEpargne(id, numero, clientId, nomClient, solde, rs.getBigDecimal("taux_interet"), dateOuverture);
        }
        return new CompteCourant(id, numero, clientId, nomClient, solde, rs.getBigDecimal("decouvert_autorise"), dateOuverture);
    }

    public CompteBancaire creerCompte(String numeroCompte, int clientId, String typeCompte,
                                      BigDecimal soldeInitial, BigDecimal decouvert, BigDecimal tauxInteret) throws SQLException {
        if (numeroCompte == null || numeroCompte.trim().isEmpty()) {
            throw new IllegalArgumentException("Le numéro de compte est obligatoire.");
        }

        BigDecimal solde = soldeInitial != null ? soldeInitial.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (solde.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Le solde initial ne peut pas être négatif.");
        }

        String type = "EPARGNE".equalsIgnoreCase(typeCompte) ? "EPARGNE" : "COURANT";
        BigDecimal dec = "COURANT".equals(type) && decouvert != null ? decouvert.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal taux = "EPARGNE".equals(type) && tauxInteret != null ? tauxInteret.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        String sql = "INSERT INTO comptes (numero_compte, client_id, type_compte, solde, decouvert_autorise, taux_interet, date_ouverture) "
                + "VALUES (?, ?, ?, ?, ?, ?, CURDATE())";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, numeroCompte.trim());
            ps.setInt(2, clientId);
            ps.setString(3, type);
            ps.setBigDecimal(4, solde);
            ps.setBigDecimal(5, dec);
            ps.setBigDecimal(6, taux);
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                int newId = keys.next() ? keys.getInt(1) : 0;
                if (solde.compareTo(BigDecimal.ZERO) > 0) {
                    enregistrerTransaction(conn, newId, null, "DEPOT", solde, BigDecimal.ZERO, "Ouverture de compte avec dépôt initial");
                }
                return getCompteByIdInternal(conn, newId);
            }
        }
    }

    /* ==================== OPERATIONS ==================== */

    public BigDecimal effectuerDepot(String numeroCompte, BigDecimal montant, String description) throws SQLException {
        validerOperation(numeroCompte, montant, "dépôt");

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                CompteBancaire compte = getCompteByNumeroInternal(conn, numeroCompte.trim());
                compte.deposer(montant);
                mettreAJourSolde(conn, compte.getId(), compte.getSolde());

                String desc = normaliserDescription(description, "Dépôt en espèces");
                enregistrerTransaction(conn, compte.getId(), null, "DEPOT", montant, BigDecimal.ZERO, desc);

                conn.commit();
                return compte.getSolde();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public BigDecimal effectuerRetrait(String numeroCompte, BigDecimal montant, String description) throws SQLException {
        validerOperation(numeroCompte, montant, "retrait");

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                CompteBancaire compte = getCompteByNumeroInternal(conn, numeroCompte.trim());
                compte.retirer(montant);
                mettreAJourSolde(conn, compte.getId(), compte.getSolde());

                BigDecimal fraisSimules = calculerFraisBancairesPurs(montant, "RETRAIT");
                String desc = normaliserDescription(description, "Retrait bancaire");
                enregistrerTransaction(conn, compte.getId(), null, "RETRAIT", montant, fraisSimules, desc);

                conn.commit();
                return compte.getSolde();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public void effectuerVirement(String numeroSource, String numeroCible, BigDecimal montant, String description) throws SQLException {
        if (numeroSource == null || numeroSource.trim().isEmpty() || numeroCible == null || numeroCible.trim().isEmpty()) {
            throw new IllegalArgumentException("Les numéros des comptes source et destinataire sont obligatoires.");
        }
        if (numeroSource.trim().equalsIgnoreCase(numeroCible.trim())) {
            throw new IllegalArgumentException("Le compte source et le compte destinataire doivent être différents.");
        }
        if (!verifierMontant(montant)) {
            throw new IllegalArgumentException("Le montant du virement doit être strictement positif.");
        }

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                CompteBancaire source = getCompteByNumeroInternal(conn, numeroSource.trim());
                CompteBancaire cible = getCompteByNumeroInternal(conn, numeroCible.trim());

                source.retirer(montant);
                cible.deposer(montant);

                mettreAJourSolde(conn, source.getId(), source.getSolde());
                mettreAJourSolde(conn, cible.getId(), cible.getSolde());

                BigDecimal fraisSimules = calculerFraisBancairesPurs(montant, "VIREMENT_SORTANT");
                String desc = normaliserDescription(description, "Virement bancaire");

                enregistrerTransaction(conn, source.getId(), cible.getId(), "VIREMENT_SORTANT", montant, fraisSimules,
                        desc + " -> " + cible.getNumeroCompte());
                enregistrerTransaction(conn, cible.getId(), source.getId(), "VIREMENT_ENTRANT", montant, BigDecimal.ZERO,
                        desc + " <- " + source.getNumeroCompte());

                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    private void validerOperation(String numeroCompte, BigDecimal montant, String libelle) {
        if (numeroCompte == null || numeroCompte.trim().isEmpty()) {
            throw new IllegalArgumentException("Le numéro de compte est obligatoire.");
        }
        if (!verifierMontant(montant)) {
            throw new IllegalArgumentException("Le montant du " + libelle + " doit être strictement positif.");
        }
    }

    private String normaliserDescription(String description, String valeurParDefaut) {
        return (description != null && !description.trim().isEmpty()) ? description.trim() : valeurParDefaut;
    }

    private void mettreAJourSolde(Connection conn, int compteId, BigDecimal nouveauSolde) throws SQLException {
        String sql = "UPDATE comptes SET solde = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, nouveauSolde.setScale(2, RoundingMode.HALF_UP));
            ps.setInt(2, compteId);
            ps.executeUpdate();
        }
    }

    private void enregistrerTransaction(Connection conn, int compteId, Integer cibleId, String typeOp,
                                        BigDecimal montant, BigDecimal frais, String description) throws SQLException {
        String sql = "INSERT INTO transactions (compte_id, compte_cible_id, type_operation, montant, frais_simules, description) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, compteId);
            if (cibleId == null) {
                ps.setNull(2, Types.INTEGER);
            } else {
                ps.setInt(2, cibleId);
            }
            ps.setString(3, typeOp);
            ps.setBigDecimal(4, montant.setScale(2, RoundingMode.HALF_UP));
            ps.setBigDecimal(5, frais.setScale(2, RoundingMode.HALF_UP));
            ps.setString(6, description);
            ps.executeUpdate();
        }
    }

    /* ==================== TRANSACTIONS ==================== */

    public List<Transaction> getTransactions(String numeroCompte, String typeOperation, String dateDebut, String dateFin) throws SQLException {
        List<Transaction> transactions = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT t.id, t.compte_id, t.compte_cible_id, t.type_operation, t.montant, t.frais_simules, "
                        + "t.description, t.date_operation, c.numero_compte AS numero_compte, cc.numero_compte AS numero_compte_cible "
                        + "FROM transactions t "
                        + "JOIN comptes c ON t.compte_id = c.id "
                        + "LEFT JOIN comptes cc ON t.compte_cible_id = cc.id "
                        + "WHERE 1=1");

        List<Object> params = new ArrayList<>();

        if (numeroCompte != null && !numeroCompte.trim().isEmpty()) {
            sql.append(" AND c.numero_compte = ?");
            params.add(numeroCompte.trim());
        }
        if (typeOperation != null && !typeOperation.trim().isEmpty() && !"ALL".equalsIgnoreCase(typeOperation.trim())) {
            sql.append(" AND t.type_operation = ?");
            params.add(typeOperation.trim());
        }
        if (dateDebut != null && !dateDebut.trim().isEmpty()) {
            sql.append(" AND DATE(t.date_operation) >= ?");
            params.add(Date.valueOf(dateDebut.trim()));
        }
        if (dateFin != null && !dateFin.trim().isEmpty()) {
            sql.append(" AND DATE(t.date_operation) <= ?");
            params.add(Date.valueOf(dateFin.trim()));
        }

        sql.append(" ORDER BY t.date_operation DESC, t.id DESC");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                Object param = params.get(i);
                if (param instanceof Date) {
                    ps.setDate(i + 1, (Date) param);
                } else {
                    ps.setObject(i + 1, param);
                }
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    transactions.add(new Transaction(
                            rs.getInt("id"),
                            rs.getInt("compte_id"),
                            rs.getString("numero_compte"),
                            (Integer) rs.getObject("compte_cible_id"),
                            rs.getString("numero_compte_cible"),
                            rs.getString("type_operation"),
                            rs.getBigDecimal("montant"),
                            rs.getBigDecimal("frais_simules"),
                            rs.getString("description"),
                            String.valueOf(rs.getTimestamp("date_operation"))));
                }
            }
        }
        return transactions;
    }
}
