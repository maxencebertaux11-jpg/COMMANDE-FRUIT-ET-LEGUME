// Essai sur tablette virtuelle : exécute du JavaScript dans l'appli (WebView de débogage) via le protocole DevTools.
// Usage : node cdp.cjs <port> "<code JS>"
const [port, code, cible = "https://localhost"] = process.argv.slice(2);
(async () => {
  const pages = await (await fetch(`http://127.0.0.1:${port}/json`)).json();
  const page = pages.find((p) => p.url.startsWith(cible)) ?? pages[0];
  console.log("pages :", pages.map((p) => p.url).join(" | "));
  const ws = new WebSocket(page.webSocketDebuggerUrl);
  await new Promise((r) => ws.addEventListener("open", r));
  ws.send(JSON.stringify({ id: 1, method: "Runtime.evaluate", params: { expression: code, awaitPromise: true, returnByValue: true } }));
  const rep = await new Promise((r) => ws.addEventListener("message", (m) => r(JSON.parse(m.data))));
  console.log("résultat :", JSON.stringify(rep.result ?? rep.error));
  ws.close();
})().catch((e) => { console.log("erreur :", e.message); process.exit(0); });
