import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import vm from "node:vm";

const source = await readFile(new URL("../../main/resources/static/app.js", import.meta.url), "utf8");
const storageSource = await readFile(new URL("../../main/resources/static/storage.js", import.meta.url), "utf8");
const equipmentSource = await readFile(new URL("../../main/resources/static/equipment.js", import.meta.url), "utf8");
const id = "550e8400-e29b-41d4-a716-446655440000";

class Element {
  value = "";
  textContent = "";
  children = [];
  disabled = false;
  hidden = false;
  events = {};
  addEventListener(name, handler) { this.events[name] = handler; }
  setAttribute(name, value) { this[name] = value; }
  append(...children) { this.children.push(...children); }
  replaceChildren(...children) { this.children = children; }
}

export function harness(withEquipment = false) {
  const elements = new Map();
  const calls = [];
  const replies = [];
  let generated = 0;
  let confirmResult = true;
  const confirmations = [];
  const context = vm.createContext({
    document: {
      getElementById(key) { if (!elements.has(key)) elements.set(key, new Element()); return elements.get(key); },
      createElement() { return new Element(); }
    },
    crypto: { randomUUID: () => `550e8400-e29b-41d4-a716-${String(++generated).padStart(12, "0")}` },
    AbortSignal: { timeout: () => undefined },
    window: { confirm: text => { confirmations.push(text); return confirmResult; } },
    fetch: async (path, options) => {
      calls.push({ path, options });
      assert.ok(replies.length, `Unexpected request: ${path}`);
      const reply = replies.shift();
      if (reply instanceof Error) throw reply;
      if (typeof reply === "function") return reply();
      return reply;
    }
  });
  vm.runInContext(source, context);
  if (withEquipment) vm.runInContext(equipmentSource, context);
  const el = (key) => elements.get(key);
  const respond = (status, data) => replies.push({ ok: status >= 200 && status < 300, status, json: async () => data });
  const finish = async () => {
    for (let count = 0; count < 60 && vm.runInContext("busy", context); count++) await Promise.resolve();
    assert.equal(vm.runInContext("busy", context), false, "UI operation did not settle");
    assert.equal(replies.length, 0, "Not all expected requests were made");
  };
  const select = async (action = "create", name = "Ada") => {
    el("adventurer-id").value = id;
    el("adventurer-name").value = name;
    el("adventurer-form").events.submit({ preventDefault() {}, submitter: { value: action } });
    await finish();
  };
  const movement = async (operation, amount = "3", code = "ORE") => {
    el("operation").value = operation;
    el("amount").value = amount;
    el("material-code").value = code;
    await el("movement-form").events.submit({ preventDefault() {} });
    await finish();
  };
  const activate = async () => {
    respond(201, { id, name: "Ada" });
    respond(200, { materials: [] });
    if (withEquipment) respond(200, { adventurerId: id, equipment: [] });
    await select();
  };
  return { el, calls, replies, respond, select, movement, activate, finish, context,
    confirmations, setConfirm: value => { confirmResult = value; } };
}

export async function runUiChecks() {
  const passed = [];
  async function check(name, fn) { await fn(); passed.push(name); }

  await check("create and empty inventory", async () => {
    const h = harness(); await h.activate();
    assert.equal(h.el("active-name").textContent, "Ada");
    assert.equal(h.el("movement-fields").disabled, false);
    assert.equal(h.el("inventory-content").children[0].children[1].textContent, "Todavía no hay materiales");
  });
  await check("load and render untrusted names/codes as text", async () => {
    const h = harness();
    h.respond(200, { id, name: "<img src=x onerror=alert(1)>" });
    h.respond(200, { materials: [{ materialCode: "<script>", quantity: 5 }] });
    await h.select("load");
    assert.equal(h.calls[0].options.method, undefined);
    assert.equal(h.el("active-name").textContent, "<img src=x onerror=alert(1)>");
    const row = h.el("inventory-content").children[0].children[2].children[0];
    assert.equal(row.children[0].textContent, "<script>");
    assert.equal(row.children[0].children.length, 0);
  });
  await check("add and consume refresh by GET", async () => {
    const h = harness(); await h.activate();
    h.respond(200, {}); h.respond(200, { materials: [{ materialCode: " ORE ", quantity: 5 }] });
    await h.movement("entries", "5", " ORE ");
    assert.ok(h.calls[2].path.endsWith("/%20ORE%20/entries"));
    assert.equal(JSON.parse(h.calls[2].options.body).amount, 5);
    h.respond(200, {}); h.respond(200, { materials: [{ materialCode: "ORE", quantity: 2 }] });
    await h.movement("consumptions");
    assert.equal(h.el("movement-message").textContent, "Movimiento registrado. Existencias actualizadas.");
  });
  await check("rejected consumption preserves displayed table", async () => {
    const h = harness(); await h.activate();
    const previous = h.el("inventory-content").children[0];
    h.respond(409, { detail: "Insufficient material stock." }); await h.movement("consumptions");
    assert.match(h.el("movement-message").textContent, /suficientes/);
    assert.equal(h.el("inventory-content").children[0], previous);
  });
  await check("concurrent modification requests refresh without retrying movement", async () => {
    const h = harness(); await h.activate();
    const previous = h.el("inventory-content").children[0];
    h.respond(409, { type: "urn:idleinventory:problem:concurrent-modification", detail: "Refresh" });
    await h.movement("entries");
    assert.match(h.el("movement-message").textContent, /han cambiado/);
    assert.match(h.el("movement-message").textContent, /Actualizar/);
    assert.equal(h.el("inventory-content").children[0], previous);
    h.respond(200, { materials: [] }); await h.el("refresh").events.click();
    assert.equal(h.calls.filter(c => c.options.method === "POST").length, 2);
  });
  await check("accepted POST with failed refresh never repeats movement", async () => {
    const h = harness(); await h.activate();
    h.respond(200, {}); h.replies.push(new Error("offline")); await h.movement("entries");
    assert.match(h.el("movement-message").textContent, /Movimiento aceptado/);
    h.respond(200, { materials: [] }); await h.el("refresh").events.click();
    assert.equal(h.calls.filter(c => c.options.method === "POST").length, 2);
  });
  await check("unknown movement outcome does not retry POST", async () => {
    const h = harness(); await h.activate();
    h.replies.push(new Error("offline")); await h.movement("entries");
    assert.match(h.el("movement-message").textContent, /desconocido/);
    assert.equal(h.calls.length, 3);
  });
  await check("each new movement has a fresh idempotency key", async () => {
    const h = harness(); await h.activate();
    h.respond(200, {}); h.respond(200, { materials: [] }); await h.movement("entries");
    const first = h.calls[2].options.headers["Idempotency-Key"];
    h.respond(200, {}); h.respond(200, { materials: [] }); await h.movement("entries");
    assert.match(first, /^[0-9a-f-]{36}$/);
    assert.notEqual(h.calls[4].options.headers["Idempotency-Key"], first);
  });
  await check("explicit resend preserves frozen key and payload despite edited fields", async () => {
    const h = harness(); await h.activate();
    h.replies.push(new Error("lost response")); await h.movement("entries", "5", " ORE ");
    const original = h.calls[2];
    assert.equal(h.el("retry-movement").hidden, false);
    assert.equal(h.el("movement-fields").disabled, true);
    assert.equal(h.el("identity-fields").disabled, true);
    await h.movement("consumptions", "99", "WOOD");
    assert.equal(h.calls.length, 3);
    h.respond(200, { materials: [] }); await h.el("refresh").events.click();
    assert.equal(h.el("retry-movement").hidden, false);
    h.respond(200, {}); h.respond(200, { materials: [] }); await h.el("retry-movement").events.click();
    const resent = h.calls[4];
    assert.equal(resent.path, original.path);
    assert.equal(resent.options.body, original.options.body);
    assert.equal(resent.options.headers["Idempotency-Key"], original.options.headers["Idempotency-Key"]);
    assert.equal(h.el("retry-movement").hidden, true);
    assert.equal(h.el("movement-fields").disabled, false);
  });
  await check("server failure keeps resend but confirmed rejection clears it", async () => {
    const h = harness(); await h.activate();
    h.respond(500, {}); await h.movement("entries");
    assert.equal(h.el("retry-movement").hidden, false);
    const key = h.calls[2].options.headers["Idempotency-Key"];
    h.respond(409, { type: "urn:idleinventory:problem:idempotency-conflict" });
    await h.el("retry-movement").events.click();
    assert.equal(h.calls[3].options.headers["Idempotency-Key"], key);
    assert.match(h.el("movement-message").textContent, /otros datos/);
    assert.equal(h.el("retry-movement").hidden, true);
  });
  await check("preparing another movement explicitly abandons uncertain resend", async () => {
    const h = harness(); await h.activate();
    h.replies.push(new Error("lost response")); await h.movement("entries");
    const original = h.calls[2].options.headers["Idempotency-Key"];
    h.el("new-movement").events.click();
    assert.match(h.el("movement-message").textContent, /sigue sin confirmar/);
    assert.equal(h.el("retry-movement").hidden, true);
    h.respond(200, {}); h.respond(200, { materials: [] }); await h.movement("entries");
    assert.notEqual(h.calls[3].options.headers["Idempotency-Key"], original);
  });
  await check("failed adventurer switch clears old identity and inventory", async () => {
    const h = harness(); await h.activate();
    h.respond(404, {}); await h.select("load");
    assert.equal(h.el("active-name").textContent, "Ninguno seleccionado");
    assert.equal(h.el("movement-fields").disabled, true);
    assert.equal(h.el("retry-identity").hidden, false);
  });
  await check("duplicate creation explains how to load", async () => {
    const h = harness(); h.respond(409, {}); await h.select();
    assert.match(h.el("identity-message").textContent, /Cargar existente/);
  });
  await check("uncertain creation offers GET retry only", async () => {
    const h = harness(); h.replies.push(new Error("offline")); await h.select();
    assert.equal(h.el("retry-identity").hidden, false);
    h.respond(200, { id, name: "Ada" }); h.respond(200, { materials: [] });
    h.el("retry-identity").events.click(); await h.finish();
    assert.equal(h.calls.filter(c => c.options.method === "POST").length, 1);
  });
  await check("client rejects invalid amounts and blank codes without requests", async () => {
    const h = harness(); await h.activate();
    for (const amount of ["0", "-1", "1.5", "2147483648"]) await h.movement("entries", amount);
    await h.movement("entries", "1", " ");
    assert.equal(h.calls.length, 2);
  });
  await check("pending request disables controls and blocks simultaneous submit", async () => {
    const h = harness(); await h.activate();
    let release;
    h.replies.push(() => new Promise(resolve => { release = resolve; }));
    h.el("operation").value = "entries"; h.el("amount").value = "1"; h.el("material-code").value = "ORE";
    const first = h.el("movement-form").events.submit({ preventDefault() {} });
    assert.equal(h.el("identity-fields").disabled, true);
    assert.equal(h.el("movement-fields").disabled, true);
    await h.el("movement-form").events.submit({ preventDefault() {} });
    assert.equal(h.calls.length, 3);
    h.respond(200, { materials: [] });
    release({ ok: true, status: 200 }); await first;
    assert.equal(h.el("movement-fields").disabled, false);
  });
  for (const mode of [true, false, "unavailable"]) {
    await check(`storage notice: ${mode}`, async () => {
      const badge = new Element();
      const description = new Element();
      const storageContext = vm.createContext({
        document: { getElementById: key => key === "storage-mode" ? badge : description },
        AbortSignal: { timeout: () => undefined },
        fetch: async path => {
          assert.equal(path, "/api/config");
          if (mode === "unavailable") throw new Error("offline");
          return { ok: true, json: async () => ({ persistent: mode }) };
        }
      });
      await vm.runInContext(storageSource, storageContext);
      assert.equal(badge.textContent, mode === true ? "DATOS PERSISTENTES"
        : mode === false ? "SESIÓN EN MEMORIA" : "ALMACENAMIENTO SIN CONFIRMAR");
      assert.ok(description.textContent.length > 0);
    });
  }
  return passed;
}
