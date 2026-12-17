// Essai : recharge la page B to Bio de la tablette virtuelle et note erreurs JavaScript, messages et requêtes ratées.
// Usage : node cdp-journal.cjs <port> <début d'adresse de la page>
const [port, cible] = process.argv.slice(2);
(async () => {
  const pages = await (await fetch(`http://127.0.0.1:${port}/json`)).json();
  const page = pages.find((p) => p.url.startsWith(cible));
  if (!page) { console.log("page introuvable :", pages.map((p) => p.url).join(" | ")); return; }
  const ws = new WebSocket(page.webSocketDebuggerUrl);
  await new Promise((r) => ws.addEventListener("open", r));
  let id = 0;
  const envoyer = (method, params = {}) => ws.send(JSON.stringify({ id: ++id, method, params }));
  const urls = new Map();
  ws.addEventListener("message", (m) => {
    const d = JSON.parse(m.data);
    if (d.method === "Runtime.exceptionThrown") console.log("EXCEPTION", JSON.stringify(d.params.exceptionDetails).slice(0, 1500));
    else if (d.method === "Runtime.consoleAPICalled") console.log("CONSOLE", d.params.type, d.params.args.map((a) => a.value ?? a.description).join(" ").slice(0, 600));
    else if (d.method === "Log.entryAdded") console.log("LOG", d.params.entry.level, d.params.entry.text.slice(0, 600), d.params.entry.url ?? "");
    else if (d.method === "Network.requestWillBeSent") urls.set(d.params.requestId, d.params.request.url);
    else if (d.method === "Network.loadingFailed") console.log("ECHEC", urls.get(d.params.requestId), d.params.errorText, d.params.blockedReason ?? "");
    else if (d.method === "Network.responseReceived" && d.params.response.status >= 400) console.log("HTTP", d.params.response.status, d.params.response.url);
  });
  envoyer("Runtime.enable"); envoyer("Log.enable"); envoyer("Network.enable");
  await new Promise((r) => setTimeout(r, 500));
  envoyer("Page.reload", { ignoreCache: true });
  await new Promise((r) => setTimeout(r, 20000));
  envoyer("Runtime.evaluate", { expression: "document.querySelector('b2bio-root')?.innerHTML.slice(0,800) ?? 'pas de racine'", returnByValue: true });
  await new Promise((r) => setTimeout(r, 1500));
  ws.close();
})().catch((e) => console.log("erreur :", e.message));
