import assert from "node:assert/strict";
import { harness } from "./app-checks.mjs";

const owner = "550e8400-e29b-41d4-a716-446655440000";
const pieceId = "00000000-0000-0000-0000-000000000001";
const piece = (locked = false, code = " SWORD ") => ({ adventurerId: owner, equipmentId: pieceId, equipmentCode: code, locked });
const inventory = items => ({ adventurerId: owner, equipment: items });
const row = h => h.el("equipment-content").children[0].children[2].children[0];
const actions = h => row(h).children[3].children;
async function add(h, code = " SWORD ", id = pieceId) {
  h.el("equipment-id").value = id; h.el("equipment-code").value = code;
  await h.el("equipment-form").events.submit({ preventDefault() {} }); await h.finish();
}
async function list(h, items = [piece()]) {
  h.respond(200, inventory(items)); await h.el("refresh-equipment").events.click();
}

export async function runEquipmentChecks() {
  const passed = [];
  const check = async (name, fn) => { await fn(); passed.push(name); };
  await check("equipment starts disabled and loads empty after identity selection", async () => {
    const h = harness(true); await h.activate();
    assert.equal(h.calls[2].path, `/api/adventurers/${owner}/equipment`);
    assert.match(h.el("equipment-message").textContent, /Sin piezas/);
    assert.equal(h.el("equipment-fields").disabled, false);
  });
  await check("equipment POST preserves code and refreshes only by GET", async () => {
    const h = harness(true); await h.activate();
    h.el("generate-equipment-id").events.click();
    assert.match(h.el("equipment-id").value, /^[0-9a-f-]{36}$/);
    h.respond(201, {}); h.respond(200, inventory([piece()])); await add(h);
    assert.deepEqual(JSON.parse(h.calls[3].options.body), { equipmentId: pieceId, equipmentCode: " SWORD " });
    assert.equal(h.calls[3].options.headers["Idempotency-Key"], undefined);
    assert.equal(h.calls[4].options.method, undefined);
    assert.equal(row(h).children[1].textContent, " SWORD ");
  });
  await check("invalid equipment forms make no request", async () => {
    const h = harness(true); await h.activate();
    for (const id of ["", "bad", "1-1-1-1-1"]) await add(h, "SWORD", id);
    for (const code of ["", " ", "\t\n"]) await add(h, code);
    assert.equal(h.calls.length, 3);
  });
  await check("equipment renders hostile code as text and preserves server order", async () => {
    const h = harness(true); await h.activate();
    const second = { ...piece(), equipmentId: "80000000-0000-0000-0000-000000000002" };
    await list(h, [second, piece(false, "<img src=x onerror=alert(1)>")]);
    const rows = h.el("equipment-content").children[0].children[2].children;
    assert.equal(rows[0].children[0].textContent, second.equipmentId);
    assert.equal(rows[1].children[1].textContent, "<img src=x onerror=alert(1)>");
    assert.equal(rows[1].children[1].children.length, 0);
  });
  await check("lock and unlock call exact methods without automatic repeats", async () => {
    const h = harness(true); await h.activate(); await list(h);
    h.respond(200, {}); h.respond(200, inventory([piece(true)])); await actions(h)[0].events.click();
    assert.equal(h.calls[4].options.method, "PUT");
    assert.ok(h.calls[4].path.endsWith(`/${pieceId}/lock`));
    assert.equal(actions(h)[1].disabled, true);
    h.respond(200, {}); h.respond(200, inventory([piece()])); await actions(h)[0].events.click();
    assert.equal(h.calls[6].options.method, "DELETE");
    assert.equal(actions(h)[1].disabled, false);
  });
  await check("delete cancellation sends nothing and confirmation identifies exact piece", async () => {
    const h = harness(true); await h.activate(); await list(h);
    h.setConfirm(false); await actions(h)[1].events.click();
    assert.equal(h.calls.length, 4);
    assert.ok(h.confirmations[0].includes(pieceId));
    assert.ok(h.confirmations[0].includes(" SWORD "));
    h.setConfirm(true); h.respond(204); h.respond(200, inventory([])); await actions(h)[1].events.click();
    assert.equal(h.calls[4].options.method, "DELETE");
    assert.ok(h.calls[4].path.endsWith(`/${pieceId}`));
    assert.match(h.el("equipment-operation-message").textContent, /borrada/);
  });
  await check("locked deletion cannot be triggered even through event handler", async () => {
    const h = harness(true); await h.activate(); await list(h, [piece(true)]);
    assert.equal(actions(h)[1].disabled, true); await actions(h)[1].events.click();
    assert.equal(h.calls.length, 4); assert.equal(h.confirmations.length, 0);
  });
  for (const [type, message] of [["equipment-duplicate", /Ya existe/], ["equipment-not-found", /ya no existe/],
    ["equipment-locked", /bloqueada/], ["concurrent-modification", /ha cambiado/]]) {
    await check(`specific equipment problem: ${type}`, async () => {
      const h = harness(true); await h.activate(); await list(h);
      h.respond(type === "equipment-not-found" ? 404 : 409, { type: `urn:idleinventory:problem:${type}` }); await add(h);
      assert.match(h.el("equipment-operation-message").textContent, message);
      assert.equal(h.calls.length, 5);
    });
  }
  await check("accepted equipment operation survives failed follow-up GET", async () => {
    const h = harness(true); await h.activate();
    h.respond(201, {}); h.replies.push(new Error("offline")); await add(h);
    assert.match(h.el("equipment-operation-message").textContent, /Pieza creada/);
    assert.match(h.el("equipment-operation-message").textContent, /no repitas/);
    await list(h);
    assert.equal(h.calls.filter(c => c.options.method === "POST").length, 2);
  });
  for (const failure of ["network", 500]) {
    await check(`unknown equipment creation retains original UUID: ${failure}`, async () => {
      const h = harness(true); await h.activate();
      if (failure === "network") h.replies.push(new Error("offline")); else h.respond(failure, {});
      await add(h);
      assert.match(h.el("equipment-operation-message").textContent, /desconocido/);
      assert.equal(h.el("equipment-id").value, pieceId);
      assert.equal(h.el("check-equipment-creation").hidden, false);
      h.el("equipment-id").value = "00000000-0000-0000-0000-000000000099";
      h.respond(200, piece()); h.respond(200, inventory([piece()]));
      await h.el("check-equipment-creation").events.click();
      assert.ok(h.calls[4].path.endsWith(`/${pieceId}`));
      assert.equal(h.calls[4].options.method, undefined);
      assert.equal(h.el("check-equipment-creation").hidden, true);
      assert.equal(h.calls.filter(c => c.options.method === "POST").length, 2);
    });
  }
  await check("unknown creation missing on GET is not silently resent", async () => {
    const h = harness(true); await h.activate(); h.replies.push(new Error("offline")); await add(h);
    h.respond(404, { type: "urn:idleinventory:problem:equipment-not-found" });
    await h.el("check-equipment-creation").events.click();
    assert.match(h.el("equipment-operation-message").textContent, /sigue sin confirmar/);
    assert.equal(h.el("check-equipment-creation").hidden, false);
    assert.equal(h.calls.length, 5);
  });
  for (const action of [0, 1]) {
    await check(`unknown equipment ${action === 0 ? "lock" : "deletion"} is never automatically repeated`, async () => {
      const h = harness(true); await h.activate(); await list(h);
      h.replies.push(new Error("offline")); await actions(h)[action].events.click();
      assert.match(h.el("equipment-operation-message").textContent, /desconocido/);
      assert.equal(h.calls.length, 5);
      await list(h);
      assert.equal(h.calls.length, 6);
      assert.equal(h.calls[5].options.method, undefined);
    });
  }
  await check("uppercase UUID is retained canonically for an uncertain creation lookup", async () => {
    const h = harness(true); await h.activate();
    const upper = "ABCDEF00-0000-0000-0000-000000000001";
    h.replies.push(new Error("offline")); await add(h, "SWORD", upper);
    assert.equal(JSON.parse(h.calls[3].options.body).equipmentId, upper.toLowerCase());
    assert.equal(h.el("equipment-id").value, upper.toLowerCase());
  });
  await check("failed equipment refresh clears stale table and does not affect materials", async () => {
    const h = harness(true); await h.activate(); await list(h);
    h.replies.push(new Error("offline")); await h.el("refresh-equipment").events.click();
    assert.equal(h.el("equipment-content").children.length, 0);
    assert.match(h.el("equipment-message").textContent, /No se pudo consultar/);
    h.respond(200, { materials: [] }); await h.el("refresh").events.click();
    assert.match(h.el("inventory-message").textContent, /actualizadas/);
  });
  await check("failed materials query still allows equipment load on identity selection", async () => {
    const h = harness(true);
    h.respond(200, { id: owner, name: "Ada" }); h.replies.push(new Error("offline")); h.respond(200, inventory([piece()]));
    await h.select("load");
    assert.equal(row(h).children[0].textContent, pieceId);
    assert.match(h.el("inventory-message").textContent, /No hay respuesta/);
  });
  await check("failed identity switch immediately clears equipment from previous adventurer", async () => {
    const h = harness(true); await h.activate(); await list(h);
    h.respond(404, {}); await h.select("load");
    assert.equal(h.el("equipment-content").children.length, 0);
    assert.equal(h.el("equipment-fields").disabled, true);
  });
  await check("pending materials result blocks equipment mutations but not GET", async () => {
    const h = harness(true); await h.activate(); await list(h);
    h.replies.push(new Error("offline")); await h.movement("entries");
    const calls = h.calls.length;
    assert.equal(h.el("equipment-fields").disabled, true);
    assert.equal(actions(h)[0].disabled, true);
    await actions(h)[0].events.click(); await add(h);
    assert.equal(h.calls.length, calls);
    await list(h);
    assert.equal(actions(h)[0].disabled, true);
    h.respond(200, {}); h.respond(200, { materials: [] }); await h.el("retry-movement").events.click();
    assert.equal(h.el("equipment-fields").disabled, false);
    assert.equal(actions(h)[0].disabled, false);
  });
  await check("pending equipment request blocks simultaneous submits and identity changes", async () => {
    const h = harness(true); await h.activate();
    let release;
    h.replies.push(() => new Promise(resolve => { release = resolve; }));
    h.el("equipment-id").value = pieceId; h.el("equipment-code").value = "SWORD";
    const pending = h.el("equipment-form").events.submit({ preventDefault() {} });
    assert.equal(h.el("identity-fields").disabled, true);
    assert.equal(h.el("movement-fields").disabled, true);
    await h.el("equipment-form").events.submit({ preventDefault() {} });
    h.el("adventurer-form").events.submit({ preventDefault() {}, submitter: { value: "load" } });
    await h.el("movement-form").events.submit({ preventDefault() {} });
    assert.equal(h.calls.length, 4);
    h.respond(200, inventory([])); release({ ok: true, status: 201 }); await pending;
    assert.equal(h.el("identity-fields").disabled, false);
  });
  return passed;
}
