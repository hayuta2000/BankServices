var API_BASE = "/api";

function escapeHtml(value) {
  if (value === null || value === undefined) {
    return "";
  }
  return String(value)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function formatAmount(amount) {
  var num = Number(amount);
  if (isNaN(num)) {
    return "0,00 DA";
  }
  return num.toLocaleString("fr-DZ", { minimumFractionDigits: 2, maximumFractionDigits: 2 }) + " DA";
}

function formatDate(value) {
  if (!value) return "-";
  var date = new Date(String(value).replace(" ", "T"));
  if (isNaN(date.getTime())) {
    return escapeHtml(value);
  }
  return date.toLocaleString("fr-FR");
}

function setMessage(text, type) {
  var el = document.getElementById("status-msg");
  if (!el) return;
  el.textContent = text;
  el.className = "status-msg " + (type || "");
}

function clearMessage() {
  var el = document.getElementById("status-msg");
  if (!el) return;
  el.textContent = "";
  el.className = "status-msg";
}

function getTypeLabel(type) {
  var labels = {
    COURANT: "Compte courant",
    EPARGNE: "Compte épargne",
    DEPOT: "Dépôt",
    RETRAIT: "Retrait",
    VIREMENT: "Virement",
    VIREMENT_SORTANT: "Virement sortant",
    VIREMENT_ENTRANT: "Virement entrant"
  };
  return labels[type] || type || "-";
}

function getCompteLabel(compte) {
  var numero = compte.numeroCompte || "";
  var nom = compte.nomClient || "Client";
  var type = getTypeLabel(compte.typeCompte);
  return numero + " - " + nom + " (" + type + ")";
}

function renderComptes(comptes) {
  var container = document.getElementById("comptes-list");
  if (!container) return;

  if (!Array.isArray(comptes) || comptes.length === 0) {
    container.innerHTML = '<p class="empty-state">Aucun compte disponible.</p>';
    return;
  }

  var rows = comptes.map(function (compte) {
    return (
      "<tr>" +
        "<td><span class=\"badge badge-neutral\">" + escapeHtml(compte.numeroCompte || "-") + "</span></td>" +
        "<td>" + escapeHtml(compte.nomClient || "-") + "</td>" +
        "<td>" + escapeHtml(getTypeLabel(compte.typeCompte)) + "</td>" +
        "<td class=\"amount\">" + formatAmount(compte.solde) + "</td>" +
      "</tr>"
    );
  }).join("");

  container.innerHTML =
    '<table class="data-table">' +
      "<thead>" +
        "<tr>" +
          "<th>Numéro de compte</th>" +
          "<th>Titulaire</th>" +
          "<th>Type</th>" +
          "<th>Solde</th>" +
        "</tr>" +
      "</thead>" +
      "<tbody>" + rows + "</tbody>" +
    "</table>";
}

function renderTransactions(transactions) {
  var container = document.getElementById("tx-list");
  if (!container) return;

  if (!Array.isArray(transactions) || transactions.length === 0) {
    container.innerHTML = '<p class="empty-state">Aucune transaction enregistrée.</p>';
    return;
  }

  var rows = transactions.map(function (tx) {
    var type = tx.typeOperation || "";
    var badgeClass = "badge-neutral";
    if (type === "DEPOT" || type === "VIREMENT_ENTRANT") badgeClass = "badge-success";
    if (type === "RETRAIT" || type === "VIREMENT_SORTANT") badgeClass = "badge-warning";

    var cible = tx.numeroCompteCible ? escapeHtml(tx.numeroCompteCible) : "-";
    return (
      "<tr>" +
        "<td>" + formatDate(tx.dateOperation) + "</td>" +
        "<td>" + escapeHtml(tx.numeroCompte || "-") + "</td>" +
        "<td><span class=\"badge " + badgeClass + "\">" + escapeHtml(getTypeLabel(type)) + "</span></td>" +
        "<td class=\"amount\">" + formatAmount(tx.montant) + "</td>" +
        "<td>" + cible + "</td>" +
        "<td>" + escapeHtml(tx.description || "-") + "</td>" +
      "</tr>"
    );
  }).join("");

  container.innerHTML =
    '<table class="data-table">' +
      "<thead>" +
        "<tr>" +
          "<th>Date</th>" +
          "<th>Compte</th>" +
          "<th>Opération</th>" +
          "<th>Montant</th>" +
          "<th>Compte lié</th>" +
          "<th>Description</th>" +
        "</tr>" +
      "</thead>" +
      "<tbody>" + rows + "</tbody>" +
    "</table>";
}

function fillCompteSelects(comptes) {
  var sourceSelect = document.getElementById("compte-select");
  var cibleSelect = document.getElementById("compte-cible-select");
  if (!sourceSelect || !cibleSelect) return;

  var previousSource = sourceSelect.value;
  var previousCible = cibleSelect.value;
  var options = '<option value="">Sélectionner un compte</option>';

  (comptes || []).forEach(function (compte) {
    var numero = compte.numeroCompte || "";
    options += '<option value="' + escapeHtml(numero) + '">' + escapeHtml(getCompteLabel(compte)) + '</option>';
  });

  sourceSelect.innerHTML = options;
  cibleSelect.innerHTML = options;

  if (previousSource && comptes.some(function (c) { return c.numeroCompte === previousSource; })) {
    sourceSelect.value = previousSource;
  }
  if (previousCible && comptes.some(function (c) { return c.numeroCompte === previousCible; })) {
    cibleSelect.value = previousCible;
  }
}

function updateCibleVisibility() {
  var type = document.getElementById("type-op").value;
  var cibleField = document.getElementById("cible-field");
  var cibleSelect = document.getElementById("compte-cible-select");
  var isVirement = type === "VIREMENT";

  cibleField.style.display = isVirement ? "block" : "none";
  cibleSelect.required = isVirement;
  if (!isVirement) {
    cibleSelect.value = "";
  }
}

function loadComptes() {
  return fetch(API_BASE + "/comptes", { cache: "no-store" })
    .then(function (res) { return res.json().then(function (data) { return { ok: res.ok, data: data }; }); })
    .then(function (result) {
      if (!result.ok) {
        throw new Error(result.data && result.data.error ? result.data.error : "Impossible de charger les comptes.");
      }
      renderComptes(result.data);
      fillCompteSelects(result.data);
      return result.data;
    })
    .catch(function (err) {
      var container = document.getElementById("comptes-list");
      if (container) {
        container.innerHTML = '<p class="empty-state error-text">Erreur : ' + escapeHtml(err.message) + '</p>';
      }
      fillCompteSelects([]);
    });
}

function loadTransactions() {
  return fetch(API_BASE + "/transactions", { cache: "no-store" })
    .then(function (res) { return res.json().then(function (data) { return { ok: res.ok, data: data }; }); })
    .then(function (result) {
      if (!result.ok) {
        throw new Error(result.data && result.data.error ? result.data.error : "Impossible de charger les transactions.");
      }
      renderTransactions(result.data);
      return result.data;
    })
    .catch(function (err) {
      var container = document.getElementById("tx-list");
      if (container) {
        container.innerHTML = '<p class="empty-state error-text">Erreur : ' + escapeHtml(err.message) + '</p>';
      }
    });
}

function refreshAll() {
  return Promise.all([loadComptes(), loadTransactions()]);
}

function submitOperation(event) {
  event.preventDefault();
  clearMessage();

  var type = document.getElementById("type-op").value;
  var numeroCompte = document.getElementById("compte-select").value;
  var numeroCompteCible = document.getElementById("compte-cible-select").value;
  var montantValue = document.getElementById("montant").value;
  var description = document.getElementById("description").value.trim();
  var montant = Number(montantValue);

  if (!numeroCompte) {
    setMessage("Veuillez sélectionner un compte.", "error");
    return;
  }
  if (!montantValue || isNaN(montant) || montant <= 0) {
    setMessage("Le montant doit être supérieur à zéro.", "error");
    return;
  }
  if (type === "VIREMENT") {
    if (!numeroCompteCible) {
      setMessage("Veuillez sélectionner un compte destinataire.", "error");
      return;
    }
    if (numeroCompteCible === numeroCompte) {
      setMessage("Le compte source et le compte destinataire doivent être différents.", "error");
      return;
    }
  }

  var url = "";
  var payload = {};

  if (type === "DEPOT") {
    url = API_BASE + "/operations/depot";
    payload = { numeroCompte: numeroCompte, montant: montantValue, description: description };
  } else if (type === "RETRAIT") {
    url = API_BASE + "/operations/retrait";
    payload = { numeroCompte: numeroCompte, montant: montantValue, description: description };
  } else {
    url = API_BASE + "/operations/virement";
    payload = {
      numeroCompteSource: numeroCompte,
      numeroCompteCible: numeroCompteCible,
      montant: montantValue,
      description: description
    };
  }

  fetch(url, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(payload)
  })
    .then(function (res) {
      return res.json().then(function (data) {
        return { ok: res.ok, data: data };
      }).catch(function () {
        return { ok: res.ok, data: { error: "Réponse invalide du serveur." } };
      });
    })
    .then(function (result) {
      if (!result.ok) {
        throw new Error(result.data && result.data.error ? result.data.error : "L'opération a échoué.");
      }
      setMessage((result.data && result.data.message) || "Opération effectuée avec succès.", "success");
      document.getElementById("op-form").reset();
      updateCibleVisibility();
      return refreshAll();
    })
    .catch(function (err) {
      setMessage(err.message || "Erreur de connexion au serveur.", "error");
    });
}

window.addEventListener("DOMContentLoaded", function () {
  var form = document.getElementById("op-form");
  var typeSelect = document.getElementById("type-op");
  var refreshBtn = document.getElementById("refresh-btn");

  if (form) form.addEventListener("submit", submitOperation);
  if (typeSelect) typeSelect.addEventListener("change", updateCibleVisibility);
  if (refreshBtn) refreshBtn.addEventListener("click", function () {
    clearMessage();
    refreshAll();
  });

  updateCibleVisibility();
  refreshAll();
});
