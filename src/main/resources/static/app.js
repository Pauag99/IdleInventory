"use strict";

const byId = (id) => document.getElementById(id);
const ui = Object.fromEntries(["adventurer-form", "identity-fields", "adventurer-id", "adventurer-name",
  "generate-id", "identity-message", "retry-identity", "active-name", "active-id", "refresh",
  "inventory-message", "inventory-content", "movement-form", "movement-fields", "material-code",
  "amount", "operation", "movement-message", "retry-movement", "new-movement"].map((id) => [id, byId(id)]));
let active = null;
let busy = false;
let retryId = null;
let pendingMovement = null;
const uuidPattern = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

class RequestError extends Error {
  constructor(status, detail, type) { super(detail); this.status = status; this.type = type; }
}

async function request(path, options = {}) {
  let response;
  try {
    response = await fetch(path, { ...options, signal: AbortSignal.timeout(15000),
      headers: { Accept: "application/json, application/problem+json", ...options.headers } });
  } catch {
    throw new RequestError(0, "No se pudo confirmar la respuesta del servidor.");
  }
  if (!response.ok) {
    const problem = await response.json().catch(() => ({}));
    throw new RequestError(response.status, problem.detail || "Respuesta inesperada del servidor.", problem.type);
  }
  // A successful POST is already accepted, even if its response body cannot be read.
  return response;
}

function message(element, text, kind = "") {
  element.textContent = text;
  element.className = `message ${kind}`;
}

function setBusy(value) {
  busy = value;
  ui["identity-fields"].disabled = value || !!pendingMovement;
  ui["movement-fields"].disabled = value || !active || !!pendingMovement;
  ui.refresh.disabled = value || !active;
  ui["retry-identity"].disabled = value || !!pendingMovement;
  ui["retry-movement"].disabled = value;
  ui["new-movement"].disabled = value;
  ui["retry-movement"].hidden = !pendingMovement;
  ui["new-movement"].hidden = !pendingMovement;
  if (typeof equipmentPanel !== "undefined") equipmentPanel.setDisabled(value || !active || !!pendingMovement, value || !active);
}

function empty(title, detail) {
  const box = document.createElement("div");
  box.className = "empty";
  const icon = document.createElement("span");
  icon.textContent = "◇";
  icon.setAttribute("aria-hidden", "true");
  const heading = document.createElement("h3");
  heading.textContent = title;
  const description = document.createElement("p");
  description.textContent = detail;
  box.append(icon, heading, description);
  ui["inventory-content"].replaceChildren(box);
}

function clearActive() {
  active = null;
  ui["active-name"].textContent = "Ninguno seleccionado";
  ui["active-id"].textContent = "Crea o carga un aventurero para continuar.";
  message(ui["inventory-message"], "");
  message(ui["movement-message"], "");
  empty("Un almacén por descubrir", "Selecciona un aventurero para ver sus existencias.");
  if (typeof equipmentPanel !== "undefined") equipmentPanel.clear();
}

function activate(adventurer) {
  active = adventurer;
  ui["active-name"].textContent = adventurer.name;
  ui["active-id"].textContent = adventurer.id;
}

function errorText(error, context) {
  if (error.type === "urn:idleinventory:problem:idempotency-conflict") {
    return "La clave de este movimiento ya corresponde a otros datos. No se ha aplicado este envío. Consulta el inventario antes de preparar otro movimiento.";
  }
  if (error.type === "urn:idleinventory:problem:concurrent-modification") {
    return "Las existencias han cambiado desde otra operación. Pulsa Actualizar para consultar el inventario antes de registrar un nuevo movimiento.";
  }
  if (error.status === 0) return "No hay respuesta confirmada. Comprueba la conexión.";
  if (error.status === 400) return "Datos no válidos. Comprueba el UUID y los campos del formulario.";
  if (error.status === 404) return "El aventurero no existe en el almacenamiento activo. Comprueba el UUID.";
  if (error.status === 409 && context === "identity") return "Ese UUID ya está registrado. Utiliza Cargar existente.";
  if (error.status === 409) return error.message.includes("maximum")
    ? "La entrada supera el máximo de existencias (2147483647)."
    : "No hay suficientes materiales para ese consumo.";
  return "No se pudo completar la petición. Inténtalo más tarde.";
}

async function refreshInventory() {
  ui["inventory-content"].setAttribute("aria-busy", "true");
  message(ui["inventory-message"], "Consultando existencias…", "pending");
  // Never present an old table as current after a refresh failure.
  ui["inventory-content"].replaceChildren();
  try {
    const response = await request(`/api/adventurers/${active.id}/materials`);
    const inventory = await response.json();
    if (!Array.isArray(inventory.materials)) throw new Error("Invalid inventory");
    renderInventory(inventory.materials);
    message(ui["inventory-message"], "Existencias actualizadas.");
    return true;
  } catch (error) {
    empty("No se pudo consultar el inventario", "Pulsa Actualizar para reintentar solo la consulta.");
    message(ui["inventory-message"], errorText(error, "inventory"), "error");
    return false;
  } finally {
    ui["inventory-content"].setAttribute("aria-busy", "false");
  }
}

function renderInventory(materials) {
  if (materials.length === 0) {
    empty("Todavía no hay materiales", "Registra una entrada para empezar a preparar tu aventura.");
    return;
  }
  const table = document.createElement("table");
  const caption = document.createElement("caption");
  caption.textContent = "Existencias del aventurero activo";
  caption.hidden = true;
  const head = document.createElement("thead");
  const header = document.createElement("tr");
  for (const text of ["MATERIAL", "CANTIDAD"]) {
    const cell = document.createElement("th");
    cell.scope = "col";
    cell.textContent = text;
    header.append(cell);
  }
  head.append(header);
  const body = document.createElement("tbody");
  for (const item of materials) {
    const row = document.createElement("tr");
    for (const text of [item.materialCode, item.quantity]) {
      const cell = document.createElement("td");
      cell.textContent = String(text);
      row.append(cell);
    }
    body.append(row);
  }
  table.append(caption, head, body);
  ui["inventory-content"].replaceChildren(table);
}

async function selectAdventurer(action, id, name) {
  if (busy || pendingMovement) return;
  clearActive();
  setBusy(true);
  retryId = null;
  ui["retry-identity"].hidden = true;
  message(ui["identity-message"], action === "create" ? "Creando aventurero…" : "Cargando aventurero…", "pending");
  let accepted = false;
  try {
    const response = action === "create"
      ? await request("/api/adventurers", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ id, name }) })
      : await request(`/api/adventurers/${id}`);
    accepted = action === "create";
    const adventurer = await response.json();
    if (!uuidPattern.test(adventurer.id) || typeof adventurer.name !== "string") throw new Error("Invalid adventurer");
    activate(adventurer);
    message(ui["identity-message"], action === "create" ? "Aventurero creado." : "Aventurero cargado.");
    await refreshInventory();
    if (typeof equipmentPanel !== "undefined") await equipmentPanel.refresh();
  } catch (error) {
    const uncertain = action === "create" && error.status === 0;
    const detail = accepted ? "El aventurero fue creado, pero no se pudo leer su respuesta. Consulta su UUID antes de crear de nuevo."
      : uncertain ? "No se pudo confirmar el alta. Consulta este UUID antes de intentar crear de nuevo."
      : errorText(error, "identity");
    message(ui["identity-message"], detail, "error");
    if (action === "load" || uncertain || accepted) {
      retryId = id;
      ui["retry-identity"].hidden = false;
    }
  } finally { setBusy(false); }
}

ui["generate-id"].addEventListener("click", () => { ui["adventurer-id"].value = crypto.randomUUID(); });
ui["adventurer-form"].addEventListener("submit", (event) => {
  event.preventDefault();
  const action = event.submitter?.value || "load";
  const id = ui["adventurer-id"].value.trim();
  const name = ui["adventurer-name"].value;
  if (!uuidPattern.test(id) || (action === "create" && !name.trim())) {
    message(ui["identity-message"], "Introduce un UUID válido y, para crear, un nombre no vacío.", "error");
    return;
  }
  selectAdventurer(action, id, name);
});
ui["retry-identity"].addEventListener("click", () => { if (retryId) selectAdventurer("load", retryId); });
ui.refresh.addEventListener("click", async () => {
  if (busy || !active) return;
  setBusy(true);
  try { await refreshInventory(); } finally { setBusy(false); }
});
async function sendMovement(movement) {
  setBusy(true);
  message(ui["movement-message"], "Registrando movimiento…", "pending");
  try {
    await request(`/api/adventurers/${movement.id}/materials/${encodeURIComponent(movement.code)}/${movement.operation}`, {
      method: "POST", headers: { "Content-Type": "application/json", "Idempotency-Key": movement.key },
      body: JSON.stringify({ amount: movement.amount }) });
    pendingMovement = null;
    const refreshed = await refreshInventory();
    message(ui["movement-message"], refreshed ? "Movimiento registrado. Existencias actualizadas."
      : "Movimiento aceptado, pero no se pudo actualizar el inventario. Pulsa Actualizar; no repitas el movimiento.", refreshed ? "" : "warning");
  } catch (error) {
    const uncertain = error.status === 0 || error.status >= 500;
    pendingMovement = uncertain ? movement : null;
    message(ui["movement-message"], uncertain
      ? `Resultado del movimiento desconocido: ${movement.operation === "entries" ? "entrada" : "consumo"} de ${movement.amount} ${movement.code}. Puede haberse aplicado. Actualiza la consulta o pulsa Reenviar el mismo movimiento para resolverlo sin duplicarlo. No cierres esta página si quieres conservar el reenvío.`
      : errorText(error, "movement"), "error");
  } finally { setBusy(false); }
}
ui["retry-movement"].addEventListener("click", async () => {
  if (!busy && pendingMovement) await sendMovement(pendingMovement);
});
ui["new-movement"].addEventListener("click", () => {
  if (busy || !pendingMovement) return;
  pendingMovement = null;
  setBusy(false);
  message(ui["movement-message"], "El movimiento anterior sigue sin confirmar. Consulta las existencias antes de registrar otro: una clave nueva no evita repetir su efecto.", "warning");
});
ui["movement-form"].addEventListener("submit", async (event) => {
  event.preventDefault();
  if (busy || !active || pendingMovement) return;
  const code = ui["material-code"].value;
  const amount = Number(ui.amount.value);
  if (!code.trim() || !Number.isInteger(amount) || amount <= 0 || amount > 2147483647) {
    message(ui["movement-message"], "Indica un código no vacío y una cantidad entera entre 1 y 2147483647.", "error");
    return;
  }
  const operation = ui.operation.value;
  await sendMovement(Object.freeze({ id: active.id, code, amount, operation, key: crypto.randomUUID() }));
});
