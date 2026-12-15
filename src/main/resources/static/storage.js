"use strict";

(async () => {
  const badge = document.getElementById("storage-mode");
  const description = document.getElementById("storage-description");
  try {
    const response = await fetch("/api/config", { signal: AbortSignal.timeout(15000), headers: { Accept: "application/json" } });
    if (!response.ok) throw new Error("Configuration unavailable");
    const config = await response.json();
    if (typeof config.persistent !== "boolean") throw new Error("Invalid configuration");
    badge.textContent = config.persistent ? "DATOS PERSISTENTES" : "SESIÓN EN MEMORIA";
    description.textContent = config.persistent
      ? "Los datos se guardan en PostgreSQL y se conservan al reiniciar el servidor. Guarda tu UUID para volver a cargar el aventurero."
      : "Sesión temporal. Los datos se pierden al reiniciar el servidor. Guarda tu UUID para volver a cargar el aventurero durante esta ejecución.";
  } catch {
    badge.textContent = "ALMACENAMIENTO SIN CONFIRMAR";
    description.textContent = "No se pudo confirmar el modo de almacenamiento. No des por hecho que los datos se conservarán al reiniciar.";
  }
})();
