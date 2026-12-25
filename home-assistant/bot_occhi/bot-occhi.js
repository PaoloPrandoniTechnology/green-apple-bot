// Carta «bot-occhi» per la plancia del bot: diretta ed eventi della guardia. Va in /config/www/bot-occhi.js, risorsa di tipo modulo.
const api = "bot_occhi/";
const testo = (t) => { const d = document.createElement("span"); d.textContent = t; return d.innerHTML.replace(/"/g, "&quot;"); };
const ICONE = { persona: "mdi:account", sconosciuto: "mdi:account-question", gatto: "mdi:cat", oggetto: "mdi:package-variant", voci: "mdi:account-voice", suono: "mdi:music-note", ignoto: "mdi:help-circle-outline", rumore: "mdi:volume-medium", gatto_voce: "mdi:cat", segnale: "mdi:alarm", insiste: "mdi:alarm-light", vetro: "mdi:glass-fragile", allarme: "mdi:alarm-light", urlo: "mdi:bullhorn", cane: "mdi:dog", pianto: "mdi:emoticon-cry", campanello: "mdi:bell-ring", telefono: "mdi:phone-ring", porta: "mdi:door", colpo: "mdi:flash", diretta: "mdi:broadcast", falso: "mdi:eye-off-outline" };
const LIVELLI = { 1: ['mdi:star-outline', 'Poco importante, resta 30 giorni'], 2: ['mdi:star-half-full', 'Medio, resta un anno'], 3: ['mdi:star', 'Importante, resta per sempre'] };
const STILE = `<style>
  [hidden] { display: none !important }
  ha-card { padding: 16px; overflow: hidden }
  .fila { display: flex; gap: 8px; flex-wrap: wrap; align-items: center }
  button { font: inherit; min-height: 44px; padding: 0 16px; border-radius: 22px; border: 1px solid var(--divider-color); background: var(--secondary-background-color); color: var(--primary-text-color); cursor: pointer; display: inline-flex; align-items: center; gap: 8px }
  button.si { background: var(--error-color, #c62828); color: #fff; border-color: transparent }
  button:focus-visible { outline: 3px solid var(--primary-color); outline-offset: 2px }
  .vetro { position: relative; aspect-ratio: 4 / 3; background: #000; border-radius: 12px; margin-bottom: 12px; overflow: hidden; display: grid; place-items: center; color: #bbb; text-align: center }
  .vetro canvas { position: absolute; inset: 0; width: 100%; height: 100% } .vetro p { padding: 0 24px }
  .suono { height: 6px; border-radius: 3px; background: var(--divider-color); margin-top: 12px; overflow: hidden } .suono i { display: block; height: 100%; width: 0; background: var(--primary-color) }
  .ev { display: grid; grid-template-columns: 72px 1fr 44px; gap: 0 12px; align-items: center; padding: 6px 0 } .ev.forte b { color: var(--error-color) }
  .ev b { font-weight: 500; line-height: 1.3 } .ev small ha-icon { --mdc-icon-size: 14px; vertical-align: -2px; margin-left: 6px } .ev .fila { gap: 6px; margin-top: 6px } .ev .fila button, .foto .fila button { min-height: 40px; padding: 0 14px }
  .ev .img { width: 72px; min-height: 54px; height: 54px; border-radius: 10px; background: var(--secondary-background-color); display: grid; place-items: center; overflow: hidden; padding: 0; border: 0 } .ev img { width: 100%; height: 100%; object-fit: cover }
  .ev.voce { grid-template-columns: 48px 1fr 44px } .ev.voce .img { width: 48px; height: 48px; min-height: 48px; border-radius: 50% } .ev.voce .img.suona { background: color-mix(in srgb, var(--primary-color) 16%, transparent); color: var(--primary-color) }
  .ev small, .nota { color: var(--secondary-text-color) } .ev audio { width: 100%; height: 36px; margin-top: 6px }
  .ev .via, .via { min-width: 44px; padding: 0; justify-content: center; background: none; border: 0; color: var(--secondary-text-color) }
  .ev .quale button ha-icon { display: none }
  .livelli { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin: 8px 0 16px } .livelli button { flex-direction: column; justify-content: center; gap: 2px; min-height: 72px; padding: 6px; border-radius: 12px; font-size: .85em } .livelli button[aria-pressed=true] { background: color-mix(in srgb, var(--primary-color) 18%, transparent); border-color: var(--primary-color) }
  .foglio .rosso { color: var(--error-color) }
  h3 { margin: 12px 0 4px; font-size: .9em; font-weight: 500; color: var(--secondary-text-color) } .lista h3:first-child { margin-top: 0 } .fila + .lista { margin-top: 16px }
  .foglio { background: var(--card-background-color, #fff); color: var(--primary-text-color); padding: 20px; border-radius: 16px; width: min(480px, 92vw); max-width: none; max-height: 86vh; box-sizing: border-box; overflow: auto } .foglio h2 { margin: 0 0 12px; font-size: 1.25em; font-weight: 500 } .foglio::backdrop { background: rgba(0, 0, 0, .55) }
  .foglio label { display: flex; align-items: center; gap: 10px; min-height: 44px } .foglio label.su { display: block; margin: 8px 0 } .foglio input[type=checkbox] { width: 22px; height: 22px; accent-color: var(--primary-color) }
  .foglio input[type=text], .foglio select { font: inherit; width: 100%; box-sizing: border-box; min-height: 44px; margin-top: 4px; padding: 0 12px; border-radius: 8px; border: 1px solid var(--divider-color); background: var(--secondary-background-color); color: var(--primary-text-color) }
  .foglio h3 { margin-top: 16px } .es { display: flex; align-items: center; gap: 8px; border-top: 1px solid var(--divider-color); padding: 4px 0 } .es span { flex: 1 } .punti { display: flex; gap: 12px; justify-content: center; margin: 20px 0 } .punti i { width: 22px; height: 22px; border-radius: 50%; border: 2px solid var(--primary-color) } .punti i.fatto { background: var(--primary-color) }
  .suo { display: grid; grid-template-columns: 40px 1fr auto; gap: 12px; align-items: center; width: 100%; min-height: 64px; padding: 8px 0; border: 0; border-top: 1px solid var(--divider-color); border-radius: 0; background: none; text-align: left } .suo b { font-weight: 500 } button.ok { background: var(--primary-color); color: var(--text-primary-color, #fff); border-color: transparent }
  dialog { border: 0; padding: 0; background: #000; max-width: 96vw } dialog img { display: block; max-width: 96vw; max-height: 90vh }
</style>`;

const ore = (q) => q.toLocaleTimeString("it-IT", { hour: "2-digit", minute: "2-digit" });
const giorno = (q) => { const ieri = new Date(); ieri.setDate(ieri.getDate() - 1); const g = q.toDateString(); return g === new Date().toDateString() ? "Oggi" : g === ieri.toDateString() ? "Ieri" : q.toLocaleDateString("it-IT", { weekday: "long", day: "numeric", month: "long" }).replace(/^./, (x) => x.toUpperCase()); };
/** Le due liste separate: che cosa ha visto e che cosa ha sentito. Senza [solo], tutto insieme. */
const LISTE = { "": ["evento", "eventi", "Ancora nessun evento.", "tutti gli eventi, visti e sentiti"], visti: ["rilevazione", "rilevazioni", "Non ha ancora visto niente.", "tutto quello che ha visto la telecamera"], sentiti: ["suono sentito", "suoni sentiti", "Non ha ancora sentito niente.", "tutti i suoni sentiti"] };
class BotOcchi extends HTMLElement {
  setConfig(c) { this.cosa = c.mostra === "diretta" ? "diretta" : "eventi"; this.quanti = c.quanti || 0; this.solo = LISTE[c.solo] ? c.solo : ""; if (!this.shadowRoot) this.attachShadow({ mode: "open" }); else if (this._hass) this.cosa === "diretta" ? this.diretta() : this.eventi(); }
  getCardSize() { return 6; }
  getGridOptions() { return { columns: "full" }; }
  set hass(h) { const primo = !this._hass; this._hass = h; if (primo) this.cosa === "diretta" ? this.diretta() : this.eventi(); }
  // un evento nuovo compare da solo, ma non mentre si ascolta un audio o si guarda una foto grande
  async novita() {
    if (this.cosa !== "eventi" || document.hidden || !this._hass || !this.$(".lista") || this.$("dialog").open || this.$("audio") || this.vecchie) return;
    try { const r = await this._hass.callApi("GET", this.dove(0)); if (r.tutti !== this.totale || (r.eventi[0]?.id ?? 0) !== this.primo) this.eventi(); } catch { /* si riprova fra un minuto */ }
  }
  connectedCallback() { this.ogni = setInterval(() => this.novita(), 30000); this.vedi = () => { if (document.hidden) this.chiudi(); else this.novita(); }; document.addEventListener("visibilitychange", this.vedi); if (this._hass && this.cosa === "eventi") this.eventi(); }
  disconnectedCallback() { clearInterval(this.ogni); document.removeEventListener("visibilitychange", this.vedi); this.chiudi(); (this.url || []).forEach(URL.revokeObjectURL); this.url = []; }
  $(q) { return this.shadowRoot.querySelector(q); }

  // ---- diretta
  diretta() {
    this.vuole = { video: false, audio: false };
    this.shadowRoot.innerHTML = `${STILE}<ha-card><div class="vetro"><canvas hidden></canvas><p role="status">La diretta è chiusa.</p></div>
      <div class="fila"><button data-c="video" aria-pressed="false"><ha-icon icon="mdi:video"></ha-icon><span>Guarda</span></button><button data-c="audio" aria-pressed="false"><ha-icon icon="mdi:microphone"></ha-icon><span>Ascolta</span></button></div>
      <div class="suono" hidden><i></i></div></ha-card>`;
    this.shadowRoot.querySelectorAll("button").forEach((b) => (b.onclick = () => { this.vuole[b.dataset.c] = !this.vuole[b.dataset.c]; this.apri(); }));
  }
  async apri() {
    const { video, audio } = this.vuole, giro = (this.giro = (this.giro || 0) + 1);
    const prima = this.ws; this.ws = null; clearTimeout(this.attesa);          // quella di prima si chiude quando è pronta la nuova, se no il bot spegne e riaccende tutto
    const via = () => prima?.close();
    for (const b of this.shadowRoot.querySelectorAll("button")) { const si = this.vuole[b.dataset.c]; b.classList.toggle("si", si); b.setAttribute("aria-pressed", si); b.querySelector("span").textContent = b.dataset.c === "video" ? (si ? "Smetti di guardare" : "Guarda") : si ? "Smetti di ascoltare" : "Ascolta"; }
    this.$("canvas").hidden = true; this.$(".suono").hidden = !audio;
    if (audio && !this.ctx) { this.ctx = new (window.AudioContext || window.webkitAudioContext)({ latencyHint: "interactive" }); this.voce = this.ctx.createDynamicsCompressor(); const g = this.ctx.createGain(); g.gain.value = 5; g.connect(this.voce); this.voce.connect(this.ctx.destination); this.entra = g; }
    if (!audio && this.ctx) { this.ctx.close(); this.ctx = null; }
    this.ctx?.resume(); this.poi = 0;
    if (!video && !audio) { via(); return this.dico("La diretta è chiusa."); }
    this.dico(video ? "Apro la telecamera…" : "Apro il microfono…");
    try {
      const { path } = await this._hass.callWS({ type: "auth/sign_path", path: `/api/${api}diretta/${video && audio ? "tutto" : video ? "video" : "audio"}` });
      if (giro !== this.giro) return via();
      const ws = (this.ws = new WebSocket(new URL(path, location.href).href.replace(/^http/, "ws")));
      let aperta = false; const da = Date.now();
      ws.binaryType = "arraybuffer"; ws.onopen = () => { aperta = true; via(); };
      ws.onmessage = (m) => { if (ws === this.ws) this.pezzo(m.data); };
      ws.onclose = () => { via(); if (ws === this.ws) { this.vuole = { video: false, audio: false }; this.apri(); this.dico(!aperta ? "La diretta la vedono solo gli adulti di casa." : Date.now() - da > 29 * 60000 ? "È passata mezz'ora e la diretta si è chiusa da sola. Puoi riaprirla." : "Il collegamento è caduto. Riprova."); } };
      this.attesa = setTimeout(() => this.dico("Il bot non risponde. Controlla che sia acceso e che microfono e telecamera siano attivi qui in plancia."), 15000);
    } catch { via(); this.dico("Non riesco a collegarmi."); }
  }
  dico(t) { const p = this.$(".vetro p"); if (p) p.textContent = t; }
  async pezzo(b) {
    clearTimeout(this.attesa);
    const tipo = new Uint8Array(b, 0, 1)[0];
    if (tipo === 3) return this.suona(new Int16Array(b.slice(1)));
    const img = await createImageBitmap(new Blob([new Uint8Array(b, 1)], { type: "image/jpeg" })).catch(() => null), c = this.$("canvas");
    if (!img || !c || !this.vuole.video) return;
    c.width = img.width; c.height = img.height; c.hidden = false; this.dico("");
    const d = c.getContext("2d"); if (tipo === 2) { d.translate(c.width, c.height); d.rotate(Math.PI); } d.drawImage(img, 0, 0);
  }
  suona(s) {
    if (!this.ctx) return;
    if (!this.vuole.video) this.dico("In ascolto.");
    const buf = this.ctx.createBuffer(1, s.length, 16000), f = buf.getChannelData(0); let q = 0;
    for (let i = 0; i < s.length; i++) { f[i] = s[i] / 32768; q += f[i] * f[i]; }
    this.$(".suono i").style.width = Math.min(100, Math.sqrt(q / s.length) * 900) + "%";
    const ora = this.ctx.currentTime; if (this.poi < ora || this.poi > ora + 1.5) this.poi = ora + 0.25;
    const n = this.ctx.createBufferSource(); n.buffer = buf; n.connect(this.entra); n.start(this.poi); this.poi += buf.duration;
  }
  chiudi() { if (this.cosa === "diretta" && this.vuole && (this.vuole.video || this.vuole.audio)) { this.vuole = { video: false, audio: false }; this.apri(); } }

  // ---- eventi
  dove(n) { return `${api}eventi/${n}${this.solo ? "?cosa=" + this.solo : ""}`; }
  async eventi() {
    if (this.leggo) return; this.leggo = true;
    this.shadowRoot.innerHTML = `${STILE}<ha-card><div class="lista"></div><div class="fila"><span class="nota" role="status" style="flex:1">Leggo gli eventi…</span><button class="altri" hidden>Mostra i precedenti</button><button class="tutti" hidden>Cancella tutto</button></div><dialog><img alt="Foto dell'evento, ingrandita"></dialog></ha-card>`;
    this.giorno = ""; this.ultimo = 0; this.vecchie = false; (this.url || []).forEach(URL.revokeObjectURL); this.url = []; this.$(".altri").onclick = () => { this.vecchie = true; this.pagina(); }; this.$("dialog").onclick = () => this.$("dialog").close();
    this.$(".tutti").onclick = async () => { if (confirm(`Cancello per sempre ${LISTE[this.solo][3]}, con foto e audio?`)) { await this._hass.callApi("POST", api + "cancella/" + (this.solo || "tutti")); this.eventi(); } };
    this.leggo = false; await this.pagina();
  }
  async pagina() {
    const l = this.$(".lista"); let r; try { r = await this._hass.callApi("GET", this.dove(this.ultimo)); } catch (e) { this.$(".nota").textContent = e.status_code === 403 ? "Gli eventi li vedono solo gli adulti di casa." : "La memoria del bot non risponde."; return; }
    if (l !== this.$(".lista")) return;          // intanto è ricominciato da capo
    if (!this.ultimo) { this.totale = r.tutti; this.primo = r.eventi[0]?.id ?? 0; }
    this.$(".nota").textContent = r.tutti ? `${r.tutti} ${LISTE[this.solo][r.tutti === 1 ? 0 : 1]}` : LISTE[this.solo][2];
    this.$(".nota").parentElement.hidden = this.quanti && r.tutti; this.animali = r.animali || [];
    for (const e of this.quanti ? r.eventi.slice(0, this.quanti) : r.eventi) this.riga(e);
    this.ultimo = r.eventi.at(-1)?.id ?? 0; this.$(".altri").hidden = this.quanti || r.eventi.length < 40; this.$(".tutti").hidden = this.quanti || !r.tutti;
  }
  riga(e) {
    const q = new Date(e.quando * 1000), l = this.$(".lista"), g = giorno(q), suono = this.solo === "sentiti";
    if (g !== this.giorno) { this.giorno = g; const h = document.createElement("h3"); h.textContent = g; l.append(h); }
    const d = document.createElement("div"), detto = e.testo.charAt(0).toUpperCase() + e.testo.slice(1); d.className = "ev" + (suono ? " voce" : "");
    d.innerHTML = `<button class="img" disabled aria-hidden="true"><ha-icon icon="${ICONE[e.tipo] || "mdi:eye"}"></ha-icon></button><div><b>${testo(detto)}</b><br><small>${ore(q)}<span class="segni"></span></small></div><button class="via altro" aria-label="Altro su: ${testo(detto)}"><ha-icon icon="mdi:dots-vertical"></ha-icon></button>`;
    l.append(d); const img = d.querySelector(".img"), dove = d.children[1];
    const segni = () => { d.classList.toggle("forte", e.importanza > 2); d.querySelector(".segni").innerHTML = (e.sicuro === 2 ? `<ha-icon icon="mdi:check-circle" title="Confermato da voi"></ha-icon>` : "") + (e.importanza > 1 ? `<ha-icon icon="${LIVELLI[e.importanza][0]}" title="${LIVELLI[e.importanza][1]}"></ha-icon>` : ""); }; segni();
    const usa = (b, nome, fai) => { b.disabled = false; b.removeAttribute("aria-hidden"); b.setAttribute("aria-label", nome); b.onclick = fai; };
    // il cerchio di un suono è il tasto per ascoltarlo
    if (e.audio && suono) { img.classList.add("suona"); img.firstChild.setAttribute("icon", "mdi:play"); usa(img, "Ascolta: " + detto, async () => { dove.querySelector("audio")?.remove(); const u = await this.scarica(e.id, "audio"); if (!u) return; const a = document.createElement("audio"); a.controls = true; a.src = u; dove.append(a); a.play(); }); }
    if (e.foto) { const grande = async () => { const u = await this.scarica(e.id, "foto"); if (u) { this.$("dialog img").src = u; this.$("dialog").showModal(); } }; if (suono) e.vedi = grande; else { const o = new IntersectionObserver(async (v) => { if (!v[0].isIntersecting) return; o.disconnect(); const u = await this.scarica(e.id, "foto"); if (!u) return; img.innerHTML = `<img alt="">`; img.firstChild.src = u; usa(img, "Ingrandisci la foto", grande); }); o.observe(d); } }
    // ogni risposta è un esempio in più: così la volta dopo si sbaglia meno. In vista solo quando c'è da rispondere
    const gatto = (e.tipo === "gatto" && !e.suono || e.tipo === "falso") && !e.testo.startsWith("ho sentito");
    let correggi = null;
    if (gatto) { if (e.sicuro === 2 || e.tipo === "falso") correggi = () => quale(this._hass, this.animali, e, dove, null, true); else quale(this._hass, this.animali, e, dove); }
    else if (e.suono || e.impara) {
      const f = document.createElement("div"); f.className = "fila"; f.setAttribute("role", "status"); dove.append(f);
      const di = async (n) => { f.textContent = "Un attimo…"; try { const r = await suoni(this._hass, "etichetta", { evento: e.id, suono: n }); f.textContent = r.impara ? "Grazie, ora lo riconosco meglio." : "Corretto. Senza audio però non posso impararlo."; } catch { f.textContent = "Non ci sono riuscito, riprova."; } };
      const b = (t, c, fai) => { const x = document.createElement("button"); x.textContent = t; x.className = c; x.onclick = fai; f.append(x); }, cerca = async () => { const n = await scegli(this.shadowRoot, this._hass, e.suono); if (n !== null) di(n); };
      if (e.sicuro) correggi = cerca; else if (e.suono) { b("Sì", "ok", () => di(e.suono)); b("No", "", () => di(0)); b("Era un altro", "", cerca); } else b("Dimmi che cos'è", "", cerca);
    }
    d.querySelector(".altro").onclick = () => {
      const m = foglio(this.shadowRoot, `<h2>${testo(detto)}</h2><p class="nota">${g}, ${ore(q)}</p><h3>Quanto conta</h3><div class="livelli">${[1, 2, 3].map((n) => `<button data-n="${n}" aria-pressed="${n === e.importanza}"><ha-icon icon="${LIVELLI[n][0]}"></ha-icon>${["Poco, 30 giorni", "Medio, un anno", "Molto, per sempre"][n - 1]}</button>`).join("")}</div><div class="fila">${e.vedi ? `<button class="vedi">Guarda la foto</button>` : ""}${correggi ? `<button class="corr">Correggi</button>` : ""}<button class="togli rosso">Cancella</button><button class="chiudi">Chiudi</button></div>`), $ = (x) => m.querySelector(x);
      m.querySelectorAll(".livelli button").forEach((b) => (b.onclick = async () => { const n = +b.dataset.n; await this._hass.callApi("POST", `${api}pesa/${e.id}/${n}`); e.importanza = n; segni(); m.close(); }));
      $(".chiudi").onclick = () => m.close(); if (correggi) $(".corr").onclick = () => { m.close(); correggi(); }; if (e.vedi) $(".vedi").onclick = () => { m.close(); e.vedi(); };
      $(".togli").onclick = async () => { if (!confirm("Cancello questo evento per sempre?")) return; await this._hass.callApi("POST", api + "cancella/" + e.id); m.close(); d.remove(); };
    };
  }
  async scarica(n, cosa) { const r = await this._hass.fetchWithAuth(`/api/${api}evento/${n}/${cosa}`); if (!r.ok) return null; const u = URL.createObjectURL(await r.blob()); (this.url ||= []).push(u); return u; }
}
// una pagina rimasta aperta ha già la carta di prima: definirla due volte fermerebbe tutto il file, e «bot-suoni» darebbe errore di configurazione
customElements.get("bot-occhi") || customElements.define("bot-occhi", BotOcchi);

// ---- suoni: elenco, insegnamento e reazioni
const suoni = (h, cosa, d) => h.callApi("POST", `${api}suoni/${cosa}`, d);
const animali = (h, cosa, d) => h.callApi("POST", `${api}animali/${cosa}`, d);
/** Era giusto? Ogni risposta, anche «non è un gatto», è un esempio in più con la luce di quel momento. [dopo] = ha risposto. */
const quale = (h, tutti, e, dove, dopo, subito) => {
  dove.querySelector(".quale")?.remove();
  const f = document.createElement("div"); f.className = "fila quale"; f.setAttribute("role", "status"); dove.append(f);
  const di = async (n) => { f.textContent = "Un attimo…"; try { const r = await animali(h, "etichetta", { evento: e.id, animale: n }); f.textContent = r.impara ? "Grazie, ho imparato." : "Segnato. Questa foto è vecchia e non mi insegna i colori."; window.dispatchEvent(new Event("bot-gatti")); dopo?.(); } catch { f.textContent = "Non ci sono riuscito, riprova."; } };
  const b = (t, icona, fai, si) => { const x = document.createElement("button"); x.innerHTML = icona ? `<ha-icon icon="${icona}"></ha-icon>` : ""; x.append(t); x.onclick = fai; if (si) x.className = "ok"; f.append(x); };
  const chiedi = () => { f.textContent = ""; for (const a of tutti) if (a.nome !== e.chi) b(`È ${a.nome}`, "", () => di(a.id), true); if (!tutti.length) b("Dagli un nome", "", () => { location.href = "/bot-casa/gatti"; }); if (e.tipo !== "falso") b("Non è un gatto", "", () => di(0)); };
  const lui = tutti.find((a) => a.nome === e.chi);
  if (subito) chiedi();
  else if (e.tipo === "falso" || e.sicuro === 2) { const t = document.createElement("small"); t.className = "nota"; t.textContent = e.tipo === "falso" ? "Corretto da voi" : "✓ Confermato"; f.append(t); b("Cambia", "", chiedi); }
  else if (lui) { b("Giusto", "mdi:check", () => di(lui.id), true); b("Sbagliato", "mdi:close", chiedi); }
  else chiedi();
};
const foglio = (dove, html) => { const d = document.createElement("dialog"); d.className = "foglio"; d.innerHTML = html; dove.append(d); d.addEventListener("close", () => d.remove()); d.showModal(); return d; };
/** Che suono era? Il numero, 0 = nessuno di questi, null = ci ha ripensato. */
const scegli = async (dove, h, adesso) => {
  const l = (await h.callApi("GET", api + "suoni")).suoni;
  return new Promise((fatto) => {
    const d = foglio(dove, `<h2>Che suono era?</h2><label class="su">Scegli<select><option value="0">Nessuno di questi: un rumore qualunque</option>${l.map((s) => `<option value="${s.id}" ${s.id === adesso ? "selected" : ""}>${testo(s.nome)}</option>`).join("")}<option value="n">Un suono nuovo…</option></select></label><label class="su" hidden>Come si chiama?<input type="text" maxlength="40" placeholder="Citofono"></label><p class="nota" role="status"></p><div class="fila"><button class="ok">Conferma</button><button class="no">Annulla</button></div>`);
    const s = d.querySelector("select"), n = d.querySelector("input"); let r = null;
    s.onchange = () => { n.parentElement.hidden = s.value !== "n"; if (s.value === "n") n.focus(); };
    d.querySelector(".no").onclick = () => d.close(); d.addEventListener("close", () => fatto(r));
    d.querySelector(".ok").onclick = async () => { try { r = s.value === "n" ? (await suoni(h, "nuovo", { nome: n.value })).id : +s.value; d.close(); } catch { d.querySelector(".nota").textContent = "Serve un nome che non ci sia già."; } };
  });
};

class BotSuoni extends HTMLElement {
  setConfig() { if (!this.shadowRoot) this.attachShadow({ mode: "open" }); }
  getCardSize() { return 6; }
  getGridOptions() { return { columns: "full" }; }
  set hass(h) { const primo = !this._hass; this._hass = h; if (primo) this.leggi(); }
  connectedCallback() { if (this._hass) this.leggi(); }
  async leggi() {
    const r = this.shadowRoot;
    try { this.d = await this._hass.callApi("GET", api + "suoni"); } catch (e) { r.innerHTML = `${STILE}<ha-card><span class="nota" role="status">${e.status_code === 403 ? "I suoni li vedono solo gli adulti di casa." : "La memoria del bot non risponde."}</span></ha-card>`; return; }
    r.innerHTML = `${STILE}<ha-card><div class="fila"><button class="ok"><ha-icon icon="mdi:ear-hearing"></ha-icon>Insegna un suono</button></div><div class="lista"></div></ha-card>`;
    r.querySelector(".ok").onclick = () => this.insegna(); const l = r.querySelector(".lista");
    for (const [titolo, quali] of [["Insegnati da voi", this.d.suoni.filter((s) => !s.tipo)], ["Li sa da solo", this.d.suoni.filter((s) => s.tipo)]]) {
      const h = document.createElement("h3"); h.textContent = titolo; l.append(h);
      if (!quali.length) { const p = document.createElement("p"); p.className = "nota"; p.textContent = "Ancora nessuno. Comincia dal citofono."; l.append(p); }
      for (const s of quali) { const b = document.createElement("button"); b.className = "suo"; b.innerHTML = `<ha-icon icon="${ICONE[s.tipo] || "mdi:music-note"}"></ha-icon><span><b>${testo(s.nome)}</b><br><small class="nota">${testo(this.stato(s))}</small></span><ha-icon icon="mdi:chevron-right"></ha-icon>`; b.onclick = () => this.apri(s); l.append(b); }
    }
  }
  stato(s) {
    const si = s.esempi.filter((e) => e.giusto).length, no = s.esempi.length - si, r = s.reazione, p = [];
    if (!s.tipo) p.push(si ? (si === 1 ? "1 esempio" : `${si} esempi`) : "da insegnare"); if (no) p.push(no === 1 ? "1 correzione" : `${no} correzioni`);
    p.push(s.volte ? `sentito ${s.volte === 1 ? "una volta" : s.volte + " volte"}, l'ultima ${new Date(s.ultimo * 1000).toLocaleString("it-IT", { day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" })}` : "mai sentito");
    const f = [r.avvisa && "notifica a " + r.avvisa.map((x) => this.d.persone.find((q) => q.id === x)?.nome || "?").join(" e "), r.frase && `dice «${r.frase}»`, r.azione && "accende " + (this.d.azioni.find((a) => a.id === r.azione)?.nome || r.azione)].filter(Boolean);
    const solo = [r.solo_vuota && "se non c'è nessuno in casa", r.solo_notte && "di notte"].filter(Boolean);
    return p.join(" · ") + (f.length ? ". Quando lo sente: " + f.join(", ") + (solo.length ? ", solo " + solo.join(" e ") : "") : "");
  }
  apri(s) {
    const r = s.reazione, tipi = { scene: "Scene", script: "Script", light: "Luci" };
    const d = foglio(this.shadowRoot, `<h2>${testo(s.nome)}</h2>${s.tipo ? "" : `<label class="su">Nome<input type="text" class="nome" maxlength="40"></label>`}
      <h3>Quando lo sente</h3>${this.d.persone.map((p) => `<label><input type="checkbox" class="chi" value="${testo(p.id)}" ${r.avvisa?.includes(p.id) ? "checked" : ""}>Notifica sul telefono di ${testo(p.nome)}</label>`).join("")}
      <label class="su">Il bot dice<input type="text" class="frase" maxlength="200" placeholder="Niente. Per esempio: suonano al citofono!"></label><label><input type="checkbox" class="casse" ${r.casse ? "checked" : ""}>Lo dice anche dai Google Home</label>
      <label class="su">Accende<select class="azione"><option value="">Niente</option>${Object.entries(tipi).map(([k, t]) => `<optgroup label="${t}">${this.d.azioni.filter((a) => a.id.startsWith(k + ".")).map((a) => `<option value="${testo(a.id)}" ${a.id === r.azione ? "selected" : ""}>${testo(a.nome)}</option>`).join("")}</optgroup>`).join("")}</select></label>
      <label><input type="checkbox" class="vuota" ${r.solo_vuota ? "checked" : ""}>Solo se non c'è nessuno in casa</label><label><input type="checkbox" class="notte" ${r.solo_notte ? "checked" : ""}>Solo di notte, dalle 22 alle 7</label>
      <p class="nota" role="status"></p><div class="fila"><button class="ok salva">Salva</button><button class="prova">Prova la reazione</button><button class="chiudi">Chiudi</button></div>
      <h3>Esempi</h3><p class="nota">${s.tipo ? "Questo lo sa da solo. Se si sbaglia correggilo dagli eventi: impara dalle correzioni." : "Più esempi ha, meno si sbaglia. Conferma o correggi quando te lo chiede negli eventi."}</p><div class="esempi"></div><div class="fila" style="margin-top:12px">${s.tipo ? "" : `<button class="altri">Fagli sentire altri esempi</button>`}<button class="togli">${s.tipo ? "Dimentica le correzioni" : "Elimina il suono"}</button></div>`);
    const $ = (q) => d.querySelector(q), dico = (t) => ($(".nota").textContent = t); $(".frase").value = r.frase || ""; if ($(".nome")) $(".nome").value = s.nome;
    const nuova = () => ({ avvisa: [...d.querySelectorAll(".chi:checked")].map((x) => x.value), frase: $(".frase").value, casse: $(".casse").checked, azione: $(".azione").value, solo_vuota: $(".vuota").checked, solo_notte: $(".notte").checked });
    $(".chiudi").onclick = () => d.close();
    $(".salva").onclick = async () => { try { await suoni(this._hass, "cambia", { id: s.id, nome: $(".nome") ? $(".nome").value : undefined, reazione: nuova() }); d.close(); this.leggi(); } catch { dico("Non ci sono riuscito. Controlla il nome."); } };
    $(".prova").onclick = async () => { await suoni(this._hass, "prova", { nome: s.nome, reazione: nuova() }); dico("Fatto: deve essere arrivato adesso."); };
    $(".togli").onclick = async () => { if (!confirm(s.tipo ? "Dimentico le correzioni fatte su questo suono?" : `Elimino «${s.nome}» con i suoi esempi?`)) return; await suoni(this._hass, "togli", { id: s.id }); d.close(); this.leggi(); };
    if ($(".altri")) $(".altri").onclick = () => { d.close(); this.ascolta(s); };
    for (const e of s.esempi) {
      const x = document.createElement("div"); x.className = "es"; x.innerHTML = `<ha-icon icon="${e.giusto ? "mdi:check-circle-outline" : "mdi:close-circle-outline"}"></ha-icon><span>${e.giusto ? "Era lui" : "Non era lui"}<small class="nota"> · ${new Date(e.quando * 1000).toLocaleDateString("it-IT")}${e.giusto && e.simile > 0 && e.simile < 0.55 ? " · diverso dagli altri" : ""}</small></span>${e.audio ? `<button class="via senti" aria-label="Ascolta"><ha-icon icon="mdi:play"></ha-icon></button>` : ""}<button class="via butta" aria-label="Togli questo esempio"><ha-icon icon="mdi:delete-outline"></ha-icon></button>`;
      if (e.audio) x.querySelector(".senti").onclick = async () => { const q = await this._hass.fetchWithAuth(`/api/${api}suono/${e.id}`); if (!q.ok) return dico("L'audio non c'è più."); const u = URL.createObjectURL(await q.blob()), a = new Audio(u); a.onended = () => URL.revokeObjectURL(u); a.play(); };
      x.querySelector(".butta").onclick = async () => { await suoni(this._hass, "esempio", { id: e.id }); x.remove(); this.leggi(); }; $(".esempi").append(x);
    }
  }
  insegna() {
    const d = foglio(this.shadowRoot, `<h2>Insegna un suono</h2><label class="su">Come si chiama?<input type="text" maxlength="40" placeholder="Citofono"></label><p class="nota" role="status">Poi glielo farai sentire tre volte.</p><div class="fila"><button class="ok">Avanti</button><button class="no">Annulla</button></div>`);
    d.querySelector(".no").onclick = () => d.close(); const n = d.querySelector("input"); n.focus(); n.onkeydown = (e) => { if (e.key === "Enter") d.querySelector(".ok").click(); };
    d.querySelector(".ok").onclick = async () => { try { const { id } = await suoni(this._hass, "nuovo", { nome: n.value }); d.close(); this.ascolta({ id, nome: n.value.trim() }); } catch { d.querySelector(".nota").textContent = "Serve un nome che non ci sia già."; } };
  }
  /** Il telefono ascolta e prende tre esempi; qui si vede a che punto è. */
  async ascolta(s) {
    const DICE = { ascolto: "Fallo suonare vicino al bot, senza parlare.", preso: "Preso! Aspetta un secondo di silenzio, poi di nuovo.", voce: "C'era una voce: le voci non le tengo. Riprova in silenzio.", vuoto: "Non ho sentito note chiare. Avvicinalo un po'.", spento: "Il microfono del bot è spento: accendilo nella pagina Green Apple.", errore: "Non sono riuscito a salvarlo. Riprova.", finito: "" };
    const d = foglio(this.shadowRoot, `<h2>${testo(s.nome)}</h2><div class="punti"><i></i><i></i><i></i></div><p class="stato" role="status">Chiamo il bot…</p><div class="fila"><button class="no">Smetti</button></div>`), da = Date.now(); let presi = 0, giro;
    d.querySelector(".no").onclick = () => d.close();
    d.addEventListener("close", () => { clearInterval(giro); if (presi < 3) suoni(this._hass, "impara", { id: 0 }); this.leggi().then(() => { const x = this.d?.suoni.find((q) => q.id === s.id); if (x?.esempi.some((e) => e.giusto)) this.apri(x); }); });
    await suoni(this._hass, "impara", { id: s.id });
    giro = setInterval(async () => {
      let i; try { i = (await this._hass.callApi("GET", api + "suoni")).imparo; } catch { return; }
      const p = d.querySelector(".stato");
      if (i.id !== s.id) { if (Date.now() - da > 8000) p.textContent = "Il bot non risponde. Controlla che sia acceso e collegato."; return; }
      if (i.quanti > presi) presi = i.quanti; d.querySelectorAll(".punti i").forEach((x, n) => x.classList.toggle("fatto", n < presi));
      if (i.come === "finito" || presi >= 3) { clearInterval(giro); if (presi >= 3) { p.textContent = "Imparato! Ora scegli che cosa deve fare."; setTimeout(() => d.close(), 1400); } else p.textContent = "Ho smesso di ascoltare. " + (presi ? "Quelli presi li tengo." : "Riprova quando vuoi."); return; }
      p.textContent = DICE[i.come] || "";
    }, 1200);
  }
}
/** Gli animali di casa: chi sono, quando sono passati negli ultimi sette giorni, avviso se uno manca. */
class BotGatti extends HTMLElement {
  setConfig() { if (!this.shadowRoot) this.attachShadow({ mode: "open" }); }
  getCardSize() { return 8; }
  getGridOptions() { return { columns: "full" }; }
  set hass(h) { const primo = !this._hass; this._hass = h; if (primo) this.leggi(); }
  connectedCallback() { this.ogni = setInterval(() => { if (!document.hidden && !this.shadowRoot.querySelector("dialog[open]")) this.leggi(); }, 60000); this.cambia = () => setTimeout(() => this.leggi(), 800); window.addEventListener("bot-gatti", this.cambia); if (this._hass) this.leggi(); }
  disconnectedCallback() { clearInterval(this.ogni); window.removeEventListener("bot-gatti", this.cambia); Object.values(this.foto || {}).forEach(URL.revokeObjectURL); this.foto = {}; }
  quando(t) {
    if (!t) return "ancora nessun passaggio";
    const m = Math.round((Date.now() / 1000 - t) / 60); if (m < 2) return "davanti al bot adesso"; if (m < 60) return `ultimo passaggio ${m} minuti fa`;
    const g = new Date(t * 1000), oggi = new Date().toDateString() === g.toDateString(), ora = g.toLocaleTimeString("it-IT", { hour: "2-digit", minute: "2-digit" });
    return oggi ? `ultimo passaggio oggi alle ${ora}` : `ultimo passaggio ${g.toLocaleDateString("it-IT", { weekday: "long", day: "numeric", month: "long" })} alle ${ora}`;
  }
  async leggi() {
    const r = this.shadowRoot; let d;
    try { d = await this._hass.callApi("GET", api + "animali"); } catch (e) { r.innerHTML = `${STILE}<ha-card><span class="nota" role="status">${e.status_code === 403 ? "Li vedono solo gli adulti di casa." : "La memoria del bot non risponde."}</span></ha-card>`; return; }
    const uguale = JSON.stringify(d); if (uguale === this.prima && r.querySelector(".tutti")) return this.quandi(d);          // niente di nuovo: non si tocca quello che si sta guardando
    this.prima = uguale; this.persone = d.persone; this.d = d;
    r.innerHTML = `${STILE}<style>.passaggi{grid-column:1/-1}.passaggi summary{min-height:44px;display:flex;align-items:center;gap:8px;cursor:pointer;font-weight:500}.passaggi summary:focus-visible{outline:3px solid var(--primary-color)}.gatto{display:grid;grid-template-columns:96px 1fr;gap:12px;padding:16px 0;border-top:1px solid var(--divider-color)}.gatto:first-child{border:0;padding-top:0}.viso{width:96px;height:96px;border-radius:12px;background:var(--secondary-background-color);display:grid;place-items:center;overflow:hidden}.viso img{width:100%;height:100%;object-fit:cover}.gatto h2{margin:0;font-size:1.25rem}.gatto p{margin:4px 0}.settimana{grid-column:1/-1;display:grid;grid-template-columns:auto 1fr;gap:4px 8px;align-items:center;font-size:.8rem}.riga{position:relative;height:14px;border-radius:7px;background:var(--secondary-background-color)}.riga i{position:absolute;top:0;bottom:0;min-width:6px;border-radius:3px;background:var(--primary-color)}.ore{display:flex;justify-content:space-between;color:var(--secondary-text-color)}</style><ha-card><div class="tutti"></div><div class="fila" style="margin-top:12px"><button class="ok nuovo"><ha-icon icon="mdi:plus"></ha-icon>Aggiungi un animale</button></div></ha-card>`;
    r.querySelector(".nuovo").onclick = () => this.apri(null); const l = r.querySelector(".tutti");
    if (!d.animali.length) l.innerHTML = `<p class="nota">Ancora nessuno. Aggiungi un nome, poi nella vista Telecamera indicalo nelle foto.</p>`;
    for (const a of d.animali) {
      const x = document.createElement("div"); x.className = "gatto";
      x.innerHTML = `<div class="viso"><ha-icon icon="${a.specie === "cane" ? "mdi:dog" : a.specie === "gatto" ? "mdi:cat" : "mdi:paw"}"></ha-icon></div><div><h2>${testo(a.nome)}</h2><p><b class="ultimo">${testo(this.quando(a.ultimo).replace(/^./, (c) => c.toUpperCase()))}</b></p><p class="nota">${testo([a.aspetto, a.solito.length && "di solito passa verso le " + a.solito.join(" e le "), a.esempi ? (a.esempi === 1 ? "1 esempio" : a.esempi + " esempi") + " per riconoscerlo" : "da insegnare: indicalo nelle foto della Telecamera"].filter(Boolean).join(" · "))}</p>${a.scheda ? `<p>${testo(a.scheda)}</p>` : ""}<button class="mod">Modifica</button></div><div class="settimana"></div>`;
      x.querySelector(".mod").onclick = () => this.apri(a); const s = x.querySelector(".settimana");
      for (let g = 6; g >= 0; g--) {
        const da = new Date(); da.setHours(0, 0, 0, 0); da.setDate(da.getDate() - g); const i = da / 1000, p = a.passaggi.filter((q) => q.a >= i && q.da < i + 86400);
        s.insertAdjacentHTML("beforeend", `<span>${g ? da.toLocaleDateString("it-IT", { weekday: "short", day: "numeric" }) : "Oggi"}</span><div class="riga" role="img" aria-label="${p.length === 1 ? "1 passaggio" : p.length + " passaggi"}">${p.map((q) => { const u = Math.max(0, (q.da - i) / 864), z = Math.min(100, (q.a - i) / 864); return `<i style="left:${u}%;width:${z - u}%" title="${new Date(q.da * 1000).toLocaleTimeString("it-IT", { hour: "2-digit", minute: "2-digit" })}"></i>`; }).join("")}</div>`);
      }
      s.insertAdjacentHTML("beforeend", `<span></span><div class="ore"><span>0</span><span>6</span><span>12</span><span>18</span><span>24</span></div>`); l.append(x);
      if (a.foto) this.viso(a.foto, x.querySelector(".viso"));
      if (a.passaggi.some((p) => !p.foto.length)) x.append(this.passaggi(a));
    }
  }
  quandi(d) { this.shadowRoot.querySelectorAll(".ultimo").forEach((b, i) => (b.textContent = this.quando(d.animali[i].ultimo).replace(/^./, (c) => c.toUpperCase()))); }
  /** I passaggi della settimana rimasti senza foto: si possono togliere. Gli altri si guardano nella galleria. */
  passaggi(a) {
    const s = document.createElement("details"), l = a.passaggi.filter((p) => !p.foto.length).reverse(); s.className = "passaggi"; this.aperti ||= new Set(); s.open = this.aperti.has(a.id);
    s.innerHTML = `<summary>${l.length === 1 ? "1 passaggio" : l.length + " passaggi"} senza foto</summary>`; s.ontoggle = () => this.aperti[s.open ? "add" : "delete"](a.id);
    for (const p of l) {
      const x = document.createElement("div"), da = new Date(p.da * 1000), fino = new Date(p.a * 1000); x.className = "fila";
      x.innerHTML = `<span style="flex:1">${giorno(da)}, ${ore(da)}${ore(da) === ore(fino) ? "" : "–" + ore(fino)}</span><button class="via" aria-label="Togli questo passaggio"><ha-icon icon="mdi:delete-outline"></ha-icon></button>`;
      x.lastChild.onclick = async () => { if (!confirm("Tolgo questo passaggio?")) return; try { await animali(this._hass, "togli", { passaggio: p.id }); this.leggi(); } catch { x.firstChild.textContent = "Non ci sono riuscito, riprova."; } }; s.append(x);
    }
    return s;
  }
  async viso(n, dove) {
    this.foto ||= {}; if (!this.foto[n]) { const r = await this._hass.fetchWithAuth(`/api/${api}evento/${n}/foto`); if (!r.ok) return; this.foto[n] = URL.createObjectURL(await r.blob()); }
    const i = document.createElement("img"); i.alt = ""; i.src = this.foto[n]; dove.replaceChildren(i);
  }
  apri(a) {
    const d = foglio(this.shadowRoot, `<h2>${a ? testo(a.nome) : "Un animale di casa"}</h2><label class="su">Nome<input type="text" class="nome" maxlength="40"></label>${a ? "" : `<label class="su">Che animale è<select class="specie"><option value="gatto">Gatto</option><option value="cane">Cane</option><option value="altro">Altro</option></select></label>`}<label class="su">Com'è fatto<input type="text" class="aspetto" maxlength="80" placeholder="Nero, con una macchia bianca"></label>
      ${a ? `<label class="su">Avvisa se il bot non lo vede da<select class="ore">${[[0, "Mai"], [12, "12 ore"], [24, "24 ore"], [36, "un giorno e mezzo"], [48, "due giorni"], [72, "tre giorni"]].map(([v, t]) => `<option value="${v}" ${v === a.ore ? "selected" : ""}>${t}</option>`).join("")}</select></label>${this.persone.map((p) => `<label><input type="checkbox" class="chi" value="${testo(p.id)}" ${a.avvisa.includes(p.id) ? "checked" : ""}>Notifica sul telefono di ${testo(p.nome)}</label>`).join("")}` : ""}
      <p class="nota" role="status">${a ? "Il bot vede solo la stanza dove sta: può essere semplicemente altrove." : "Poi indicalo nelle foto della vista Telecamera, così impara a riconoscerlo."}</p><div class="fila"><button class="ok salva">Salva</button><button class="chiudi">Chiudi</button>${a ? `<button class="togli">Elimina</button>` : ""}</div>`);
    const $ = (q) => d.querySelector(q); $(".nome").value = a?.nome || ""; $(".aspetto").value = a?.aspetto || ""; $(".chiudi").onclick = () => d.close();
    $(".salva").onclick = async () => { const v = { nome: $(".nome").value, aspetto: $(".aspetto").value }; try { await (a ? animali(this._hass, "cambia", { ...v, id: a.id, ore: +$(".ore").value, avvisa: [...d.querySelectorAll(".chi:checked")].map((x) => x.value) }) : animali(this._hass, "nuovo", { ...v, specie: $(".specie").value })); d.close(); this.leggi(); } catch { $(".nota").textContent = "Non ci sono riuscito. Serve un nome che non abbia già qualcun altro."; } };
    if (a) $(".togli").onclick = async () => { if (!confirm(`Elimino ${a.nome}, con i suoi ricordi e il registro?`)) return; await animali(this._hass, "togli", { id: a.id }); d.close(); this.leggi(); };
  }
}
/** Tutte le foto degli animali, dalla più recente: chi è, quando, e se il nome è giusto. */
class BotFoto extends HTMLElement {
  setConfig() { if (!this.shadowRoot) this.attachShadow({ mode: "open" }); }
  getCardSize() { return 10; }
  getGridOptions() { return { columns: "full" }; }
  set hass(h) { const primo = !this._hass; this._hass = h; if (primo) this.leggi(); }
  connectedCallback() { this.ogni = setInterval(() => this.novita(), 30000); if (this._hass) this.leggi(); }
  disconnectedCallback() { clearInterval(this.ogni); this.via(); }
  via() { for (const u of Object.values(this.url || {})) URL.revokeObjectURL(u); this.url = {}; }
  $(q) { return this.shadowRoot.querySelector(q); }
  chiedi(n) { return this._hass.callApi("GET", `${api}eventi/${n}?cosa=gatti`); }
  async novita() { if (document.hidden || !this.l || this.vecchie || this.$("dialog")) return; try { const r = await this.chiedi(0); if (r.tutti !== this.tutti || r.eventi[0]?.id !== this.l[0]?.id) this.metti(r); } catch { /* si riprova fra poco */ } }
  async leggi() { try { this.metti(await this.chiedi(0)); } catch (e) { this.shadowRoot.innerHTML = `${STILE}<ha-card><span class="nota" role="status">${e.status_code === 403 ? "Le foto le vedono solo gli adulti di casa." : "La memoria del bot non risponde."}</span></ha-card>`; } }
  metti(r) { this.via(); this.l = r.eventi; this.tutti = r.tutti; this.animali = r.animali || []; this.vecchie = false; this.disegna(); }
  /** Vuoto = tutti, "?" = quelle ancora senza nome, se no il nome. */
  scelte() { const f = this.filtro || ""; return this.l.filter((e) => !f || (f === "?" ? !e.chi : e.chi === f)); }
  disegna() {
    const l = this.scelte(), filtri = [["", "Tutte"], ...this.animali.map((a) => [a.nome, a.nome]), ["?", "Chi è?"]];
    this.shadowRoot.innerHTML = `${STILE}<style>.filtri{margin-bottom:12px}.filtri button{min-height:40px;padding:0 16px}.filtri button[aria-pressed=true]{background:var(--primary-color);color:var(--text-primary-color,#fff);border-color:transparent}
      .griglia{display:grid;grid-template-columns:repeat(auto-fill,minmax(104px,1fr));gap:12px 8px;margin-bottom:16px}.scatto{display:block;min-height:0;padding:0;border:0;border-radius:10px;background:none;text-align:left;min-width:0}.scatto .q{display:grid;place-items:center;aspect-ratio:4/3;border-radius:10px;overflow:hidden;background:var(--secondary-background-color);color:var(--secondary-text-color)}.scatto img{width:100%;height:100%;object-fit:cover}
      .scatto b{display:block;font-weight:500;margin-top:4px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.scatto small{color:var(--secondary-text-color)}.scatto small ha-icon{--mdc-icon-size:14px;vertical-align:-2px}
      .foto{width:min(640px,94vw);padding:0}.foto img{display:block;width:100%;max-width:none;max-height:60vh;object-fit:contain;background:#000}.foto .sotto{padding:16px 20px 20px}.foto h2{margin:0}.foto .gira{justify-content:space-between;margin-top:16px}</style>
      <ha-card><div class="fila filtri" role="group" aria-label="Quali foto">${filtri.map(([k, n]) => `<button data-k="${testo(k)}" aria-pressed="${k === (this.filtro || "")}">${testo(n)}</button>`).join("")}</div><div class="giorni"></div><div class="fila"><span class="nota" role="status" style="flex:1"></span><button class="altre">Mostra le precedenti</button></div></ha-card>`;
    this.shadowRoot.querySelectorAll(".filtri button").forEach((b) => (b.onclick = () => { this.filtro = b.dataset.k; this.disegna(); }));
    const finite = this.l.length >= this.tutti; this.$(".altre").hidden = finite;
    this.$(".nota").textContent = l.length ? `${l.length} foto${finite ? "" : " fra le ultime " + this.l.length}` : this.filtro === "?" ? "Nessuna foto da riconoscere." : "Ancora nessuna foto.";
    this.$(".altre").onclick = async () => { const r = await this.chiedi(this.l.at(-1).id); this.vecchie = true; this.l.push(...r.eventi); this.disegna(); };
    let g = "", griglia;
    l.forEach((e, i) => {
      const q = new Date(e.quando * 1000); if (giorno(q) !== g) { g = giorno(q); this.$(".giorni").insertAdjacentHTML("beforeend", `<h3>${g}</h3><div class="griglia"></div>`); griglia = this.$(".giorni").lastChild; }
      const b = document.createElement("button"); b.className = "scatto"; b.innerHTML = `<span class="q"><ha-icon icon="mdi:cat"></ha-icon></span><b>${testo(e.chi || "Chi è?")}</b><small>${ore(q)}${e.sicuro === 2 ? ` <ha-icon icon="mdi:check-circle" title="Confermato da voi"></ha-icon>` : ""}</small>`; b.onclick = () => this.apri(l, i); griglia.append(b);
      const o = new IntersectionObserver(async (v) => { if (!v[0].isIntersecting) return; o.disconnect(); const u = await this.scarica(e.id); if (u) b.firstChild.innerHTML = `<img alt="" src="${u}">`; }, { rootMargin: "200px" }); o.observe(b);
    });
  }
  async scarica(n) { if (this.url[n]) return this.url[n]; const r = await this._hass.fetchWithAuth(`/api/${api}evento/${n}/foto`); return r.ok ? (this.url[n] = URL.createObjectURL(await r.blob())) : null; }
  /** Una foto grande; con le frecce si passa alla prossima senza chiudere. */
  apri(l, i) {
    const d = foglio(this.shadowRoot, `<img alt=""><div class="sotto"><h2></h2><p class="nota"></p><div class="qui"></div><div class="fila gira"><button class="dopo"><ha-icon icon="mdi:chevron-left"></ha-icon>Più recente</button><button class="prima">Precedente<ha-icon icon="mdi:chevron-right"></ha-icon></button></div><div class="fila" style="margin-top:12px"><button class="togli rosso">Cancella la foto</button><button class="chiudi">Chiudi</button></div></div>`); d.classList.add("foto");
    const $ = (q) => d.querySelector(q), mostra = async () => {
      const e = l[i], q = new Date(e.quando * 1000); $("h2").textContent = e.chi || "Chi è?"; $(".nota").textContent = `${giorno(q)}, ${ore(q)}`; $("img").alt = `Foto di ${e.chi || "un animale"}`; $("img").removeAttribute("src");
      $(".dopo").disabled = i === 0; $(".prima").disabled = i === l.length - 1; $(".qui").replaceChildren(); quale(this._hass, this.animali, e, $(".qui"), () => (this.cambiata = true));
      const u = await this.scarica(e.id); if (l[i] === e && u) $("img").src = u;
    };
    const va = (n) => { if (l[i + n]) { i += n; mostra(); } }; $(".dopo").onclick = () => va(-1); $(".prima").onclick = () => va(1); d.onkeydown = (e) => { if (e.key === "ArrowLeft") va(-1); if (e.key === "ArrowRight") va(1); };
    $(".chiudi").onclick = () => d.close(); d.addEventListener("close", () => { if (this.cambiata) { this.cambiata = false; this.leggi(); } });
    $(".togli").onclick = async () => { if (!confirm("Cancello questa foto per sempre?")) return; await this._hass.callApi("POST", api + "cancella/" + l[i].id); this.cambiata = true; window.dispatchEvent(new Event("bot-gatti")); d.close(); };
    mostra();
  }
}
/** Il bot com'è adesso: i suoi occhi, come sta e i quattro interruttori che si usano di più. */
const IRIDI = { Verde: "#7ddc8a", Azzurro: "#6fc3e8", Rosso: "#ff8a80", Ambra: "#ffc45c", Viola: "#c5a3ff", Bianco: "#e6e6e6" };
const TASTI = [["sorveglia", "Guardia", "mdi:shield-home", "mdi:shield-off-outline"], ["telecamera", "Telecamera", "mdi:video", "mdi:video-off"], ["microfono", "Microfono", "mdi:microphone", "mdi:microphone-off"], ["musica", "Canzoni", "mdi:music", "mdi:music-off"]];
class BotVolto extends HTMLElement {
  setConfig() { if (!this.shadowRoot) this.attachShadow({ mode: "open" }); }
  getCardSize() { return 4; }
  getGridOptions() { return { columns: "full" }; }
  set hass(h) { this._hass = h; const s = ["binary_sensor.bot_acceso", "input_select.bot_colore", "input_text.bot_nome", "sensor.umore_del_bot", ...TASTI.map((t) => "input_boolean.bot_" + t[0])].map((e) => h.states[e]), come = s.map((x) => x?.last_updated + x?.state).join(); if (come !== this.come) { this.come = come; this.disegna(...s); } }
  disegna(acceso, colore, nome, umore, ...tasti) {
    const vivo = acceso?.state === "on", a = acceso?.attributes || {}, iride = IRIDI[colore?.state] || IRIDI.Azzurro, u = +umore?.state, giu = vivo ? (u < 0 ? 16 : 4) : 40;
    const occhio = (x, s) => `<g transform="translate(${x} 58) scale(${s} 1)"><clipPath id="o${x}"><path d="M-46 8Q-24 ${-44 + giu} 6 ${-42 + giu}T46 14Q20 36-8 34T-46 8Z"/></clipPath>${vivo ? `<g clip-path="url(#o${x})"><path fill="#b9aea9" d="M-50-50h100v100h-100z"/><circle r="27" cy="-2" fill="#0a0f12"/><circle r="21" cy="-2" fill="none" stroke="${iride}" stroke-width="9" opacity=".85"/><circle r="14" cy="-2"/><circle cx="${-9 * s}" cy="-12" r="4.5" fill="#fff" opacity=".9"/></g>` : ""}<path d="${vivo ? `M-46 8Q-24 ${-44 + giu} 6 ${-42 + giu}T46 14` : "M-46 8Q0 34 46 14"}" fill="none" stroke="#8d918d" stroke-width="5" stroke-linecap="round"/><path d="M-40 ${-34 + giu / 3}Q-6 ${-58 + giu / 3} 40 ${-36 + giu / 3}" fill="none" stroke="#6f726f" stroke-width="6" stroke-linecap="round"/></g>`;
    const come = umore?.attributes.come, dice = vivo ? `${come ? come[0].toUpperCase() + come.slice(1) : "Collegato"}. Batteria al ${a.carica}%${a.in_carica ? ", in carica" : ""}.` : "Non dà segni di vita da più di dieci minuti. Controlla che il telefono sia acceso e collegato al Wi-Fi.";
    this.shadowRoot.innerHTML = `<style>
      ha-card{background:#000;color:#fff;border-color:#000;padding:20px 24px;display:flex;flex-wrap:wrap;align-items:center;gap:16px 32px}
      svg{width:200px;flex:none}.chi{flex:1 1 200px;min-width:0}h2{margin:0;font-size:1.5em;font-weight:500;line-height:1.2;overflow-wrap:anywhere}p{margin:6px 0 0;color:#c4c4c4;line-height:1.4}
      .tasti{display:grid;grid-template-columns:repeat(4,minmax(64px,88px));flex:0 1 auto;justify-content:space-between}button{font:inherit;font-size:.85em;color:#fff;background:none;border:0;padding:4px 0;cursor:pointer;display:grid;justify-items:center;gap:6px;border-radius:12px}
      button span{width:56px;height:56px;border-radius:50%;display:grid;place-items:center;background:#262626;color:#a8a8a8}button[aria-checked=true] span{background:${iride};color:#000}button:focus-visible{outline:3px solid ${iride};outline-offset:2px}
      @media(max-width:600px){ha-card{padding:16px;gap:14px 16px}svg{width:124px}.chi{flex:1 1 150px}h2{font-size:1.25em}.tasti{flex:1 1 100%;grid-template-columns:repeat(4,1fr)}}</style>
      <ha-card><svg viewBox="0 0 240 108" role="img" aria-label="${vivo ? "Il bot è acceso" : "Il bot è spento"}">${occhio(60, 1)}${occhio(180, -1)}</svg><div class="chi"><h2>${testo(nome?.state && nome.state !== "unknown" ? nome.state : "Green Apple")}</h2><p>${testo(dice)}</p></div>
      <div class="tasti">${TASTI.map(([k, n, si, no], i) => { const on = tasti[i]?.state === "on"; return tasti[i] ? `<button role="switch" aria-checked="${on}" data-k="${k}"><span><ha-icon icon="${on ? si : no}"></ha-icon></span>${n}</button>` : ""; }).join("")}</div></ha-card>`;
    this.shadowRoot.querySelectorAll("button").forEach((b) => (b.onclick = () => this._hass.callService("input_boolean", "toggle", { entity_id: "input_boolean.bot_" + b.dataset.k })));
  }
}
/** I timer: quanto manca, annullarli, metterne uno nuovo, e fermare quello che suona. */
class BotTimer extends HTMLElement {
  setConfig() { if (!this.shadowRoot) this.attachShadow({ mode: "open" }); }
  getCardSize() { return 3; }
  getGridOptions() { return { columns: "full" }; }
  connectedCallback() { this.ogni = setInterval(() => this.conta(), 1000); }
  disconnectedCallback() { clearInterval(this.ogni); }
  set hass(h) {
    this._hass = h; const s = h.states, l = [1, 2, 3, 4, 5].map((n) => ({ id: "timer.bot_" + n, stato: s["timer.bot_" + n]?.state, fine: s["timer.bot_" + n]?.attributes.finishes_at, resta: s["timer.bot_" + n]?.attributes.remaining, nome: s["input_text.bot_timer_" + n]?.state })).filter((t) => t.stato === "active" || t.stato === "paused").sort((a, b) => (a.fine || "~").localeCompare(b.fine || "~"));
    const suona = s["input_boolean.bot_allarme"]?.state === "on", come = JSON.stringify([l, suona]); if (come === this.come) return; this.come = come; this.disegna(l, suona);
  }
  disegna(l, suona) {
    this.shadowRoot.innerHTML = `${STILE}<style>.t{display:grid;grid-template-columns:1fr auto 44px;gap:0 12px;align-items:center;padding:4px 0}.t b{font-weight:500}.t .manca{font-size:1.5em;font-variant-numeric:tabular-nums}.suona{display:flex;align-items:center;gap:12px;padding:12px 16px;margin-bottom:12px;border-radius:12px;background:color-mix(in srgb,var(--error-color) 16%,transparent)}.suona b{flex:1;font-weight:500}.vuoto{margin:0 0 12px}.nuovi button{flex:1 1 0;justify-content:center;padding:0 8px;white-space:nowrap}label{display:block;margin-top:12px}label input{display:block;box-sizing:border-box;width:100%;margin-top:4px}</style>
      <ha-card>${suona ? `<div class="suona" role="alert"><ha-icon icon="mdi:alarm-light"></ha-icon><b>Tempo scaduto</b><button class="ok ferma">Ferma</button></div>` : ""}${l.map((t) => `<div class="t"><div><b>${testo((t.nome || "timer").replace(/^promemoria: /, "").replace(/^./, (x) => x.toUpperCase()))}</b><br><small class="nota">${t.fine ? `${giorno(new Date(t.fine)) === "Oggi" ? "" : giorno(new Date(t.fine)) + " "}alle ${ore(new Date(t.fine))}` : "in pausa"}</small></div><span class="manca" data-fine="${t.fine || ""}">${testo(t.resta || "")}</span><button class="via" data-id="${t.id}" aria-label="Annulla ${testo(t.nome || "il timer")}"><ha-icon icon="mdi:close"></ha-icon></button></div>`).join("") || (suona ? "" : `<p class="nota vuoto">Nessun timer. Mettilo qui, o diglielo a voce: «dieci minuti per la pasta».</p>`)}
      <div class="fila nuovi" style="margin-top:8px">${[5, 10, 15].map((n) => `<button data-m="${n}">${n} min</button>`).join("")}<button class="altro">Altro…</button></div><span class="nota" role="status"></span></ha-card>`;
    const $ = (q) => this.shadowRoot.querySelector(q), chiama = (d, s, x) => this._hass.callService(d, s, x).catch(() => ($("[role=status]").textContent = "Non ci sono riuscito, riprova."));
    const metti = (minuti, nome) => chiama("script", "bot_timer", { cosa: "metti", minuti, ...(nome ? { nome } : {}) });
    if (suona) $(".ferma").onclick = () => chiama("input_boolean", "turn_off", { entity_id: "input_boolean.bot_allarme" });
    this.shadowRoot.querySelectorAll("[data-id]").forEach((b) => (b.onclick = () => chiama("timer", "cancel", { entity_id: b.dataset.id })));
    this.shadowRoot.querySelectorAll("[data-m]").forEach((b) => (b.onclick = () => metti(+b.dataset.m)));
    $(".altro").onclick = () => {
      const d = foglio(this.shadowRoot, `<h2>Nuovo timer</h2><label>Per che cosa<input class="nome" maxlength="80" placeholder="Pasta"></label><label>Minuti<input class="min" type="number" inputmode="decimal" min="0.5" max="1440" step="0.5" value="20"></label><div class="fila" style="margin-top:20px"><button class="ok via-ora">Avvia</button><button class="chiudi">Chiudi</button></div>`);
      d.querySelector(".chiudi").onclick = () => d.close(); d.querySelector(".via-ora").onclick = () => { const m = d.querySelector(".min"); if (!m.reportValidity() || !+m.value) return; metti(+m.value, d.querySelector(".nome").value.trim()); d.close(); };
    };
    this.conta();
  }
  conta() { this.shadowRoot?.querySelectorAll("[data-fine]").forEach((x) => { if (!x.dataset.fine) return; const s = Math.max(0, Math.round((new Date(x.dataset.fine) - Date.now()) / 1000)), d = (n) => String(n).padStart(2, "0"); x.textContent = s >= 3600 ? `${Math.floor(s / 3600)}:${d(Math.floor(s / 60) % 60)}:${d(s % 60)}` : `${Math.floor(s / 60)}:${d(s % 60)}`; }); }
}
/** Con chi è in confidenza, una barra a persona. */
class BotLegami extends HTMLElement {
  setConfig() { if (!this.shadowRoot) this.attachShadow({ mode: "open" }); }
  getCardSize() { return 3; }
  getGridOptions() { return { columns: "full" }; }
  set hass(h) {
    const l = h.states["sensor.umore_del_bot"]?.attributes.legami || [], come = JSON.stringify(l); if (come === this.come) return; this.come = come;
    this.shadowRoot.innerHTML = `${STILE}<style>.leg+.leg{margin-top:16px}.leg div{display:flex;justify-content:space-between;gap:12px}.leg b{font-weight:500}.barra{height:8px;margin-top:6px;border-radius:4px;background:var(--secondary-background-color);overflow:hidden}.barra i{display:block;height:100%;border-radius:4px;background:var(--primary-color)}</style><ha-card>${l.map((p) => `<div class="leg"><div><b>${testo(p.nome)}</b><span class="nota">${p.quanto < 20 ? "vi conoscete da poco" : p.quanto < 45 ? "cominciate a conoscervi" : p.quanto < 70 ? "in confidenza" : "amici stretti"}</span></div><p class="barra" role="img" aria-label="${p.quanto}%" style="margin-bottom:0"><i style="width:${+p.quanto}%"></i></p></div>`).join("") || `<span class="nota">Non conosce ancora nessuno.</span>`}</ha-card>`;
  }
}
for (const [n, c] of [["bot-foto", BotFoto], ["bot-volto", BotVolto], ["bot-timer", BotTimer], ["bot-legami", BotLegami]]) customElements.get(n) || customElements.define(n, c);
customElements.get("bot-gatti") || customElements.define("bot-gatti", BotGatti);
customElements.get("bot-suoni") || customElements.define("bot-suoni", BotSuoni);
(window.customCards ||= []).push({ type: "bot-occhi", name: "Occhi e orecchie del bot", description: "Diretta ed eventi della guardia" }, { type: "bot-suoni", name: "Suoni del bot", description: "I suoni che riconosce, insegnarne di nuovi, che cosa fare quando li sente" }, { type: "bot-gatti", name: "Animali di casa", description: "Chi sono, quando sono passati davanti al bot, avviso se uno manca" }, { type: "bot-foto", name: "Foto degli animali", description: "Tutte le foto, da confermare o correggere" }, { type: "bot-volto", name: "Il bot adesso", description: "Occhi, stato e interruttori" }, { type: "bot-timer", name: "Timer del bot", description: "Quanto manca, nuovo timer, ferma allarme" }, { type: "bot-legami", name: "Confidenza del bot", description: "Con chi è in confidenza" });
