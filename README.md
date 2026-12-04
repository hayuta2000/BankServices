# BankServices

Application web de gestion bancaire développée dans le cadre du module **Programming Paradigms** (Master 1 — GL1), avec un backend en **Java** (`HttpServer` + **JDBC** + `BigDecimal`), une base de données **MySQL** via **XAMPP** (port `3307`), et une interface web en **HTML / CSS / JavaScript**.

## Fonctionnalités
- Consultation des comptes (numéro de compte, titulaire, type, solde) sans exposition des identifiants techniques.
- Opérations bancaires par **numéro de compte** : dépôt, retrait, virement.
- Historique des transactions (date, compte, opération, montant, compte lié, description).
- Validation métier (montant positif, solde/plafond disponible, comptes source/cible distincts).
- Transactions SQL atomiques (`commit` / `rollback`) pour garantir la cohérence.

## Paradigmes de programmation
- **Orienté objet (POO)** : `Client`, classe abstraite `CompteBancaire`, spécialisations `CompteCourant` (découvert autorisé) et `CompteEpargne` (taux d'intérêt), `Transaction`.
- **Procédural / impératif** : validation (`verifierMontant`), calculs de soldes/totaux, enchaînement des opérations JDBC avec transactions.
- **Fonctionnel** : fonction pure de simulation des frais (`calculerFraisBancairesPurs`) et agrégation déclarative avec Streams (`calculerTotalFonctionnel`).

## Structure du projet
```text
BankServices/
├── src/bank/                 # Code source Java
│   ├── BankServer.java       # Serveur HTTP + routes /api
│   ├── Banque.java           # Logique métier + JDBC
│   ├── Client.java
│   ├── CompteBancaire.java
│   ├── CompteCourant.java
│   ├── CompteEpargne.java
│   ├── DatabaseConnection.java
│   ├── Main.java
│   └── Transaction.java
├── web/                      # Interface web
│   ├── index.html
│   ├── style.css
│   └── app.js
├── lib/                      # MySQL Connector/J
├── database.sql              # Script base de données + données initiales
├── diagram_classes.puml      # Diagramme de classes UML
├── Rapport_BankServices_Programming_Paradigms.pdf
└── README.md
```

## Prérequis
- Java JDK 8+ (JDK 21 testé)
- XAMPP / MySQL sur le port **3307**
- Pilote MySQL Connector/J dans `lib/`

## Installation et exécution
1. Démarrer MySQL dans XAMPP (port `3307`).
2. Importer/exécuter `database.sql` dans MySQL (base `bank_services`).
3. Compiler :
   ```powershell
   javac -encoding UTF-8 -cp "lib/*" -d bin src\bank\*.java
   ```
4. Lancer le serveur :
   ```powershell
   java -cp "bin;lib/*" bank.BankServer
   ```
5. Ouvrir : http://localhost:8080

## API (résumé)
- `GET /api/comptes` — liste des comptes
- `GET /api/transactions` — historique des transactions
- `POST /api/operations/depot` — `{ "numeroCompte", "montant", "description" }`
- `POST /api/operations/retrait` — `{ "numeroCompte", "montant", "description" }`
- `POST /api/operations/virement` — `{ "numeroCompteSource", "numeroCompteCible", "montant", "description" }`

## Notes
- Les identifiants techniques de base de données sont utilisés uniquement en interne (relations SQL) et ne sont pas affichés dans l'interface.
- Le rapport du projet est disponible dans `Rapport_BankServices_Programming_Paradigms.pdf`.
