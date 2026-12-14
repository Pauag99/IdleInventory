import { runUiChecks } from "./app-checks.mjs";

const passed = await runUiChecks();
console.log(`${passed.length} UI logic checks passed.`);
for (const name of passed) console.log(`  OK ${name}`);
