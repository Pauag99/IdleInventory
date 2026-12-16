import { runUiChecks } from "./app-checks.mjs";
import { runEquipmentChecks } from "./equipment-checks.mjs";

const passed = [...await runUiChecks(), ...await runEquipmentChecks()];
console.log(`${passed.length} UI logic checks passed.`);
for (const name of passed) console.log(`  OK ${name}`);
