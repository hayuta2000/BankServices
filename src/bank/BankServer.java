package bank;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class BankServer {
    private static final int PORT = 8080;
    private static final Banque banque = new Banque("BankServices");

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);

        server.createContext("/", BankServer::handleStaticFiles);
        server.createContext("/api/clients", BankServer::handleClients);
        server.createContext("/api/comptes", BankServer::handleComptes);
        server.createContext("/api/operations/depot", BankServer::handleDepot);
        server.createContext("/api/operations/retrait", BankServer::handleRetrait);
        server.createContext("/api/operations/virement", BankServer::handleVirement);
        server.createContext("/api/transactions", BankServer::handleTransactions);

        server.setExecutor(null);
        server.start();

        System.out.println("===================================================");
        System.out.println("  BankServices démarré sur : http://localhost:" + PORT);
        System.out.println("===================================================");
    }

    private static void handleStaticFiles(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        if ("/".equals(path)) {
            path = "/index.html";
        }

        Path webRoot = Paths.get("web").normalize().toAbsolutePath();
        Path filePath = webRoot.resolve(path.substring(1)).normalize();

        if (!filePath.startsWith(webRoot) || !Files.exists(filePath) || Files.isDirectory(filePath)) {
            sendJson(exchange, 404, "{\"error\":\"Fichier non trouvé\"}");
            return;
        }

        byte[] bytes = Files.readAllBytes(filePath);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", guessContentType(filePath.toString()) + "; charset=UTF-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String guessContentType(String filename) {
        String lower = filename.toLowerCase();
        if (lower.endsWith(".html")) return "text/html";
        if (lower.endsWith(".css")) return "text/css";
        if (lower.endsWith(".js")) return "application/javascript";
        if (lower.endsWith(".json")) return "application/json";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }

    private static void handleClients(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        try {
            if ("GET".equalsIgnoreCase(method)) {
                Map<String, String> query = parseQuery(exchange.getRequestURI().getRawQuery());
                List<Client> clients = banque.getAllClients(query.get("search"));
                String json = clients.stream().map(Client::toJson).collect(Collectors.joining(",", "[", "]"));
                sendJson(exchange, 200, json);
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                Map<String, String> body = parseSimpleJson(readBody(exchange));
                Client client = banque.ajouterClient(body.get("nom"), body.get("prenom"), body.get("telephone"), body.get("email"));
                sendJson(exchange, 201, client.toJson());
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                Map<String, String> body = parseSimpleJson(readBody(exchange));
                int id = Integer.parseInt(body.get("id"));
                banque.modifierClient(id, body.get("nom"), body.get("prenom"), body.get("telephone"), body.get("email"));
                sendJson(exchange, 200, "{\"message\":\"Client mis à jour avec succès\"}");
                return;
            }

            sendJson(exchange, 405, "{\"error\":\"Méthode non autorisée\"}");
        } catch (Exception e) {
            sendError(exchange, e);
        }
    }

    private static void handleComptes(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        try {
            if ("GET".equalsIgnoreCase(method)) {
                List<CompteBancaire> comptes = banque.getAllComptes();
                String json = comptes.stream().map(CompteBancaire::toJson).collect(Collectors.joining(",", "[", "]"));
                sendJson(exchange, 200, json);
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                Map<String, String> body = parseSimpleJson(readBody(exchange));
                String numero = body.get("numeroCompte");
                int clientId = Integer.parseInt(body.get("clientId"));
                String type = body.get("typeCompte");
                BigDecimal soldeInitial = parseDecimalOrZero(body.get("soldeInitial"));
                BigDecimal decouvert = parseDecimalOrZero(body.get("decouvertAutorise"));
                BigDecimal taux = parseDecimalOrZero(body.get("tauxInteret"));

                CompteBancaire created = banque.creerCompte(numero, clientId, type, soldeInitial, decouvert, taux);
                sendJson(exchange, 201, created.toJson());
                return;
            }

            sendJson(exchange, 405, "{\"error\":\"Méthode non autorisée\"}");
        } catch (Exception e) {
            sendError(exchange, e);
        }
    }

    private static void handleDepot(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"Méthode non autorisée\"}");
            return;
        }
        try {
            Map<String, String> body = parseSimpleJson(readBody(exchange));
            String numeroCompte = body.get("numeroCompte");
            BigDecimal montant = parseDecimalRequired(body.get("montant"), "Le montant est obligatoire.");
            String description = body.get("description");

            BigDecimal nouveauSolde = banque.effectuerDepot(numeroCompte, montant, description);
            sendJson(exchange, 200, "{\"message\":\"Dépôt effectué avec succès\",\"numeroCompte\":\""
                    + escapeJson(numeroCompte) + "\",\"nouveauSolde\":\"" + nouveauSolde.toPlainString() + "\"}");
        } catch (Exception e) {
            sendError(exchange, e);
        }
    }

    private static void handleRetrait(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"Méthode non autorisée\"}");
            return;
        }
        try {
            Map<String, String> body = parseSimpleJson(readBody(exchange));
            String numeroCompte = body.get("numeroCompte");
            BigDecimal montant = parseDecimalRequired(body.get("montant"), "Le montant est obligatoire.");
            String description = body.get("description");

            BigDecimal nouveauSolde = banque.effectuerRetrait(numeroCompte, montant, description);
            sendJson(exchange, 200, "{\"message\":\"Retrait effectué avec succès\",\"numeroCompte\":\""
                    + escapeJson(numeroCompte) + "\",\"nouveauSolde\":\"" + nouveauSolde.toPlainString() + "\"}");
        } catch (Exception e) {
            sendError(exchange, e);
        }
    }

    private static void handleVirement(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"Méthode non autorisée\"}");
            return;
        }
        try {
            Map<String, String> body = parseSimpleJson(readBody(exchange));
            String source = body.get("numeroCompteSource");
            String cible = body.get("numeroCompteCible");
            BigDecimal montant = parseDecimalRequired(body.get("montant"), "Le montant est obligatoire.");
            String description = body.get("description");

            banque.effectuerVirement(source, cible, montant, description);
            sendJson(exchange, 200, "{\"message\":\"Virement effectué avec succès\"}");
        } catch (Exception e) {
            sendError(exchange, e);
        }
    }

    private static void handleTransactions(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"Méthode non autorisée\"}");
            return;
        }
        try {
            Map<String, String> query = parseQuery(exchange.getRequestURI().getRawQuery());
            List<Transaction> transactions = banque.getTransactions(
                    query.get("numeroCompte"),
                    query.get("type"),
                    query.get("dateDebut"),
                    query.get("dateFin")
            );
            String json = transactions.stream().map(Transaction::toJson).collect(Collectors.joining(",", "[", "]"));
            sendJson(exchange, 200, json);
        } catch (Exception e) {
            sendError(exchange, e);
        }
    }

    private static BigDecimal parseDecimalOrZero(String value) {
        if (value == null || value.trim().isEmpty()) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(value.trim().replace(',', '.'));
    }

    private static BigDecimal parseDecimalRequired(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(message);
        }
        return new BigDecimal(value.trim().replace(',', '.'));
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody();
             BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            return br.lines().collect(Collectors.joining("\n"));
        }
    }

    private static Map<String, String> parseQuery(String rawQuery) throws IOException {
        Map<String, String> map = new HashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) {
            return map;
        }
        for (String pair : rawQuery.split("&")) {
            String[] parts = pair.split("=", 2);
            String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8.name());
            String value = parts.length > 1 ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8.name()) : "";
            map.put(key, value);
        }
        return map;
    }

    private static Map<String, String> parseSimpleJson(String json) {
        Map<String, String> map = new HashMap<>();
        if (json == null) {
            return map;
        }
        String trimmed = json.trim();
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            trimmed = trimmed.substring(1, trimmed.length() - 1).trim();
        }
        if (trimmed.isEmpty()) {
            return map;
        }

        List<String> tokens = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (ch == '"' && (i == 0 || trimmed.charAt(i - 1) != '\\')) {
                inQuotes = !inQuotes;
                current.append(ch);
            } else if (ch == ',' && !inQuotes) {
                tokens.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        tokens.add(current.toString());

        for (String token : tokens) {
            int colon = token.indexOf(':');
            if (colon <= 0) {
                continue;
            }
            String key = cleanJsonToken(token.substring(0, colon));
            String value = cleanJsonToken(token.substring(colon + 1));
            map.put(key, value);
        }
        return map;
    }

    private static String cleanJsonToken(String value) {
        String trimmed = value.trim();
        if (trimmed.startsWith("\"") && trimmed.endsWith("\"") && trimmed.length() >= 2) {
            trimmed = trimmed.substring(1, trimmed.length() - 1);
        }
        trimmed = trimmed.replace("\\\"", "\"").replace("\\\\", "\\");
        if ("null".equals(trimmed)) {
            return "";
        }
        return trimmed;
    }

    private static void sendError(HttpExchange exchange, Exception e) throws IOException {
        String message = e.getMessage();
        if (message == null || message.trim().isEmpty()) {
            message = "Une erreur inattendue est survenue.";
        }
        sendJson(exchange, 400, "{\"error\":\"" + escapeJson(message) + "\"}");
    }

    private static void sendJson(HttpExchange exchange, int statusCode, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "application/json; charset=UTF-8");
        headers.set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ");
    }
}
