"use strict";

const equipmentPanel = (() => {
  const elements = Object.fromEntries(["equipment-form", "equipment-fields", "equipment-id", "equipment-code",
    "generate-equipment-id", "refresh-equipment", "equipment-content", "equipment-message",
    "equipment-operation-message", "check-equipment-creation"].map(id => [id, byId(id)]));
  const uncertainCreations = new Map();
  let actionButtons = [];
  const canMutate = () => !busy && active && !pendingMovement;
  const base = () => `/api/adventurers/${active.id}/equipment`;
  const operationMessage = (text, kind = "") => message(elements["equipment-operation-message"], text, kind);

  function setDisabled(disabled, refreshDisabled) {
    elements["equipment-fields"].disabled = disabled;
    elements["refresh-equipment"].disabled = refreshDisabled;
    elements["check-equipment-creation"].disabled = refreshDisabled;
    elements["check-equipment-creation"].hidden = !active || !uncertainCreations.has(active.id);
    for (const { button, locked } of actionButtons) button.disabled = disabled || locked;
  }

  function clear() {
    actionButtons = [];
    elements["equipment-content"].replaceChildren();
    message(elements["equipment-message"], "");
    operationMessage("");
    elements["equipment-id"].value = "";
    elements["equipment-code"].value = "";
    setDisabled(true, true);
  }

  function errorMessage(error) {
    switch (error.type) {
      case "urn:idleinventory:problem:equipment-duplicate":
        return "Ya existe una pieza con ese UUID. No se ha sustituido. Actualiza el equipo para consultarla.";
      case "urn:idleinventory:problem:equipment-not-found":
        return "La pieza ya no existe en este aventurero. Pulsa Actualizar equipo.";
      case "urn:idleinventory:problem:equipment-locked":
        return "La pieza está bloqueada y no puede borrarse. Pulsa Actualizar equipo para consultar su estado.";
      case "urn:idleinventory:problem:concurrent-modification":
        return "El aventurero ha cambiado desde otra operación. Pulsa Actualizar equipo antes de decidir un nuevo cambio.";
      default:
        return error.status === 409 ? "La operación de equipo fue rechazada. Actualiza la consulta."
          : errorText(error, "equipment");
    }
  }

  async function refresh() {
    elements["equipment-content"].replaceChildren();
    actionButtons = [];
    elements["equipment-content"].setAttribute("aria-busy", "true");
    message(elements["equipment-message"], "Consultando equipo…", "pending");
    try {
      const response = await request(base());
      const inventory = await response.json();
      if (inventory.adventurerId !== active.id || !Array.isArray(inventory.equipment)
          || inventory.equipment.some(item => item.adventurerId !== active.id || !uuidPattern.test(item.equipmentId)
            || typeof item.equipmentCode !== "string" || typeof item.locked !== "boolean")) throw new Error("Invalid equipment");
      render(inventory.equipment);
      message(elements["equipment-message"], inventory.equipment.length ? "Equipo actualizado." : "Sin piezas de equipo.");
      return true;
    } catch (error) {
      message(elements["equipment-message"], `No se pudo consultar el equipo. ${errorMessage(error)} Pulsa Actualizar equipo para consultar de nuevo.`, "error");
      return false;
    } finally {
      elements["equipment-content"].setAttribute("aria-busy", "false");
      setDisabled(busy || !active || !!pendingMovement, busy || !active);
    }
  }

  function render(items) {
    if (!items.length) return;
    const table = document.createElement("table");
    table.className = "equipment-table";
    const caption = document.createElement("caption");
    caption.textContent = "Piezas del aventurero activo";
    caption.hidden = true;
    const head = document.createElement("thead");
    const header = document.createElement("tr");
    for (const title of ["UUID", "CÓDIGO", "ESTADO", "ACCIONES"]) {
      const cell = document.createElement("th"); cell.scope = "col"; cell.textContent = title; header.append(cell);
    }
    head.append(header);
    const body = document.createElement("tbody");
    for (const item of items) {
      const row = document.createElement("tr");
      for (const value of [item.equipmentId, item.equipmentCode, item.locked ? "Bloqueada" : "Desbloqueada"]) {
        const cell = document.createElement("td"); cell.textContent = value; row.append(cell);
      }
      const actions = document.createElement("td");
      const lock = document.createElement("button");
      lock.type = "button"; lock.className = "secondary"; lock.textContent = item.locked ? "Desbloquear" : "Bloquear";
      lock.setAttribute("aria-label", `${lock.textContent} ${item.equipmentCode}, UUID ${item.equipmentId}`);
      lock.addEventListener("click", async () => {
        if (canMutate()) await mutate(item.locked ? "DELETE" : "PUT", `${base()}/${item.equipmentId}/lock`, "Estado de bloqueo actualizado.");
      });
      const remove = document.createElement("button");
      remove.type = "button"; remove.className = "secondary danger"; remove.textContent = "Borrar";
      remove.setAttribute("aria-label", `Borrar ${item.equipmentCode}, UUID ${item.equipmentId}`);
      remove.addEventListener("click", async () => {
        if (!canMutate() || item.locked) return;
        if (window.confirm(`¿Borrar la pieza ${item.equipmentCode} con UUID ${item.equipmentId}?`)) {
          await mutate("DELETE", `${base()}/${item.equipmentId}`, "Pieza borrada.");
        }
      });
      actionButtons.push({ button: lock, locked: false }, { button: remove, locked: item.locked });
      actions.append(lock, remove); row.append(actions); body.append(row);
    }
    table.append(caption, head, body);
    elements["equipment-content"].replaceChildren(table);
  }

  async function mutate(method, path, success, creation = null) {
    setBusy(true);
    operationMessage("Aplicando cambio de equipo…", "pending");
    try {
      await request(path, { method, ...(creation ? { headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ equipmentId: creation.id, equipmentCode: creation.code }) } : {}) });
      if (creation && uncertainCreations.get(active.id)?.id === creation.id) uncertainCreations.delete(active.id);
      const updated = await refresh();
      operationMessage(updated ? success : `${success} No se pudo actualizar el listado. Pulsa Actualizar equipo; no repitas la operación.`, updated ? "" : "warning");
    } catch (error) {
      const unknown = error.status === 0 || error.status >= 500;
      if (unknown && creation) {
        uncertainCreations.set(active.id, creation);
        elements["equipment-id"].value = creation.id;
      }
      operationMessage(unknown
        ? `Resultado desconocido: el cambio puede haberse aplicado. No se ha repetido la operación. ${creation
          ? `Conserva el UUID ${creation.id} y pulsa Consultar alta pendiente antes de volver a crear.` : "Pulsa Actualizar equipo para comprobar el estado."}`
        : errorMessage(error), "error");
    } finally { setBusy(false); }
  }

  elements["generate-equipment-id"].addEventListener("click", () => {
    if (canMutate()) elements["equipment-id"].value = crypto.randomUUID();
  });
  elements["equipment-form"].addEventListener("submit", async event => {
    event.preventDefault();
    if (!canMutate()) return;
    const id = elements["equipment-id"].value.trim().toLowerCase();
    const code = elements["equipment-code"].value;
    if (!uuidPattern.test(id) || !code.trim()) {
      operationMessage("Introduce un UUID válido y un código no vacío ni en blanco.", "error"); return;
    }
    await mutate("POST", base(), "Pieza creada.", { id, code });
  });
  elements["refresh-equipment"].addEventListener("click", async () => {
    if (busy || !active) return;
    setBusy(true);
    try { await refresh(); } finally { setBusy(false); }
  });
  elements["check-equipment-creation"].addEventListener("click", async () => {
    if (busy || !active) return;
    const creation = uncertainCreations.get(active.id);
    if (!creation) return;
    setBusy(true);
    try {
      const response = await request(`${base()}/${creation.id}`);
      const piece = await response.json();
      if (piece.equipmentId !== creation.id || piece.adventurerId !== active.id || typeof piece.equipmentCode !== "string") throw new Error("Invalid equipment");
      uncertainCreations.delete(active.id);
      const updated = await refresh();
      operationMessage(`Existe una pieza con UUID ${creation.id} y código ${piece.equipmentCode}. No vuelvas a crearla.${updated ? "" : " Pulsa Actualizar equipo para consultar el listado."}`, updated ? "" : "warning");
    } catch (error) {
      operationMessage(error.type === "urn:idleinventory:problem:equipment-not-found"
        ? `No se encuentra la pieza ${creation.id} en esta consulta. El alta anterior sigue sin confirmar; comprueba de nuevo antes de decidir otro envío.`
        : errorMessage(error), "error");
    } finally { setBusy(false); }
  });
  return { clear, refresh, setDisabled };
})();
