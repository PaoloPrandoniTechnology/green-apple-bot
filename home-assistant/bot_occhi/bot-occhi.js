// Carta «bot-occhi» per la plancia del bot: diretta ed eventi della guardia. Va in /config/www/bot-occhi.js, risorsa di tipo modulo.
const api = "bot_occhi/";
const testo = (t) => { const d = document.createElement("span"); d.textContent = t; return d.innerHTML; };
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
  .ev { display: grid; grid-template-columns: 96px 1fr auto auto; gap: 12px; align-items: center; padding: 10px 0; border-top: 1px solid var(--divider-color) }
  .ev:first-child { border-top: 0 } .ev.forte b { color: var(--error-color) }
  .ev .img { width: 96px; height: 72px; border-radius: 8px; background: var(--secondary-background-color); display: grid; place-items: center; overflow: hidden; padding: 0; border: 0 } .ev img { width: 100%; height: 100%; object-fit: cover }
  .ev small, .nota { color: var(--secondary-text-color) } .ev audio { width: 100%; height: 36px; margin-top: 6px }
  .ev .via { min-width: 44px; padding: 0; justify-content: center; background: none; border: 0; color: var(--secondary-text-color) }
  h3 { margin: 12px 0 0; font-size: 1em; font-weight: 500 }
  .foglio { background: var(--card-background-color, #fff); color: var(--primary-text-color); padding: 20px; border-radius: 16px; width: min(480px, 92vw); max-width: none; max-height: 86vh; box-sizing: border-box; overflow: auto } .foglio h2 { margin: 0 0 12px; font-size: 1.25em; font-weight: 500 } .foglio::backdrop { background: rgba(0, 0, 0, .55) }
  .foglio label { display: flex; align-items: center; gap: 10px; min-height: 44px } .foglio label.su { display: block; margin: 8px 0 } .foglio input[type=checkbox] { width: 22px; height: 22px; accent-color: var(--primary-color) }
  .foglio input[type=text], .foglio select { font: inherit; width: 100%; box-sizing: border-box; min-height: 44px; margin-top: 4px; padding: 0 12px; border-radius: 8px; border: 1px solid var(--divider-color); background: var(--secondary-background-color); color: var(--primary-text-color) }
  .foglio h3 { margin-top: 16px } .es { display: flex; align-items: center; gap: 8px; border-top: 1px solid var(--divider-color); padding: 4px 0 } .es span { flex: 1 } .punti { display: flex; gap: 12px; justify-content: center; margin: 20px 0 } .punti i { width: 22px; height: 22px; border-radius: 50%; border: 2px solid var(--primary-color) } .punti i.fatto { background: var(--primary-color) }
  .suo { display: grid; grid-template-columns: 40px 1fr auto; gap: 12px; align-items: center; width: 100%; min-height: 64px; padding: 8px 0; border: 0; border-top: 1px solid var(--divider-color); border-radius: 0; background: none; text-align: left } .suo b { font-weight: 500 } button.ok { background: var(--primary-color); color: var(--text-primary-color, #fff); border-color: transparent }
  dialog { border: 0; padding: 0; background: #000; max-width: 96vw } dialog img { display: block; max-width: 96vw; max-height: 90vh }
</style>`;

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
    this.shadowRoot.innerHTML = `${STILE}<ha-card><div class="fila" style="justify-content:space-between"><span class="nota" role="status">Leggo gli eventi…</span><button class="agg"><ha-icon icon="mdi:refresh"></ha-icon>Aggiorna</button></div><div class="lista"></div><div class="fila" style="margin-top:12px"><button class="altri" hidden>Mostra i precedenti</button><button class="tutti" hidden>Cancella tutto</button></div><dialog><img alt="Foto dell'evento, ingrandita"></dialog></ha-card>`;
    this.giorno = ""; this.ultimo = 0; this.vecchie = false; (this.url || []).forEach(URL.revokeObjectURL); this.url = []; this.$(".agg").onclick = () => this.eventi(); this.$(".altri").onclick = () => { this.vecchie = true; this.pagina(); }; this.$("dialog").onclick = () => this.$("dialog").close();
    this.$(".tutti").onclick = async () => { if (confirm(`Cancello per sempre ${LISTE[this.solo][3]}, con foto e audio?`)) { await this._hass.callApi("POST", api + "cancella/" + (this.solo || "tutti")); this.eventi(); } };
    this.leggo = false; await this.pagina();
  }
  async pagina() {
    const l = this.$(".lista"); let r; try { r = await this._hass.callApi("GET", this.dove(this.ultimo)); } catch (e) { this.$(".nota").textContent = e.status_code === 403 ? "Gli eventi li vedono solo gli adulti di casa." : "La memoria del bot non risponde."; return; }
    if (l !== this.$(".lista")) return;          // intanto è ricominciato da capo
    if (!this.ultimo) { this.totale = r.tutti; this.primo = r.eventi[0]?.id ?? 0; }
    this.$(".nota").textContent = r.tutti ? `${r.tutti} ${LISTE[this.solo][r.tutti === 1 ? 0 : 1]}` : LISTE[this.solo][2];
    this.animali = r.animali || [];
    for (const e of this.quanti ? r.eventi.slice(0, this.quanti) : r.eventi) this.riga(e);
    this.ultimo = r.eventi.at(-1)?.id ?? 0; this.$(".altri").hidden = this.quanti || r.eventi.length < 40; this.$(".tutti").hidden = this.quanti || !r.tutti;
  }
  riga(e) {
    const q = new Date(e.quando * 1000), g = q.toLocaleDateString("it-IT", { weekday: "long", day: "numeric", month: "long" }), l = this.$(".lista");
    if (g !== this.giorno) { this.giorno = g; const h = document.createElement("h3"); h.textContent = g; l.append(h); }
    const d = document.createElement("div"); d.className = "ev" + (e.importanza > 2 ? " forte" : "");
    d.innerHTML = `<button class="img" ${e.foto ? 'aria-label="Ingrandisci la foto"' : "disabled aria-hidden=true"}><ha-icon icon="${ICONE[e.tipo] || "mdi:eye"}"></ha-icon></button><div><b>${testo(e.testo.charAt(0).toUpperCase() + e.testo.slice(1))}</b><br><small>${q.toLocaleTimeString("it-IT", { hour: "2-digit", minute: "2-digit" })}</small></div><button class="via stella"><ha-icon></ha-icon></button><button class="via butta" aria-label="Cancella questo evento"><ha-icon icon="mdi:delete-outline"></ha-icon></button>`;
    l.append(d);
    if (e.foto) { const b = d.querySelector(".img"); const o = new IntersectionObserver(async (v) => { if (!v[0].isIntersecting) return; o.disconnect(); const u = await this.scarica(e.id, "foto"); if (!u) return; b.innerHTML = `<img alt="">`; b.firstChild.src = u; b.onclick = () => { this.$("dialog img").src = u; this.$("dialog").showModal(); }; }); o.observe(d); }
    if (e.audio) { const b = document.createElement("button"); b.innerHTML = `<ha-icon icon="mdi:play"></ha-icon>Ascolta`; b.style.cssText = "display:flex;margin-top:6px"; b.onclick = async () => { const u = await this.scarica(e.id, "audio"); if (!u) return; const a = document.createElement("audio"); a.controls = true; a.src = u; b.replaceWith(a); a.play(); }; d.children[1].append(b); }
    // ogni risposta è un esempio in più: così la volta dopo si sbaglia meno
    if ((e.tipo === "gatto" && !e.suono || e.tipo === "falso") && !e.testo.startsWith("ho sentito")) quale(this._hass, this.animali, e, d.children[1]);
    else if (e.suono || e.impara) {
      const f = document.createElement("div"); f.className = "fila"; f.style.marginTop = "6px"; d.children[1].append(f);
      const di = async (n) => { f.textContent = "Un attimo…"; try { const r = await suoni(this._hass, "etichetta", { evento: e.id, suono: n }); f.textContent = r.impara ? "Grazie, ora lo riconosco meglio." : "Corretto. Senza audio però non posso impararlo."; } catch { f.textContent = "Non ci sono riuscito, riprova."; } };
      const b = (t, c, fai) => { const x = document.createElement("button"); x.textContent = t; x.className = c; x.onclick = fai; f.append(x); };
      if (!e.sicuro && e.suono) { b("Sì, era lui", "ok", () => di(e.suono)); b("No", "", () => di(0)); }
      b(e.tipo === "ignoto" ? "Dimmi che cos'è" : e.sicuro ? "Correggi" : "Era un altro", "", async () => { const n = await scegli(this.shadowRoot, this._hass, e.suono); if (n !== null) di(n); });
    }
    const s = d.querySelector(".stella"), stella = () => { const [i, t] = LIVELLI[e.importanza]; s.firstChild.setAttribute("icon", i); s.title = t; s.setAttribute("aria-label", t + ". Tocca per cambiare"); d.classList.toggle("forte", e.importanza > 2); }; stella();
    s.onclick = async () => { const n = (e.importanza % 3) + 1; await this._hass.callApi("POST", `${api}pesa/${e.id}/${n}`); e.importanza = n; stella(); this.$(".nota").textContent = LIVELLI[n][1]; };
    d.querySelector(".butta").onclick = async () => { if (!confirm("Cancello questo evento?")) return; await this._hass.callApi("POST", api + "cancella/" + e.id); d.remove(); };
  }
  async scarica(n, cosa) { const r = await this._hass.fetchWithAuth(`/api/${api}evento/${n}/${cosa}`); if (!r.ok) return null; const u = URL.createObjectURL(await r.blob()); (this.url ||= []).push(u); return u; }
}
// una pagina rimasta aperta ha già la carta di prima: definirla due volte fermerebbe tutto il file, e «bot-suoni» darebbe errore di configurazione
customElements.get("bot-occhi") || customElements.define("bot-occhi", BotOcchi);

// ---- suoni: elenco, insegnamento e reazioni
const suoni = (h, cosa, d) => h.callApi("POST", `${api}suoni/${cosa}`, d);
const animali = (h, cosa, d) => h.callApi("POST", `${api}animali/${cosa}`, d);
/** Era giusto? Ogni risposta, anche «non è un gatto», è un esempio in più con la luce di quel momento. [dopo] = ha risposto. */
const quale = (h, tutti, e, dove, dopo) => {
  const f = document.createElement("div"); f.className = "fila"; f.style.marginTop = "6px"; f.setAttribute("role", "status"); dove.append(f);
  const di = async (n) => { f.textContent = "Un attimo…"; try { const r = await animali(h, "etichetta", { evento: e.id, animale: n }); f.textContent = r.impara ? "Grazie, ho imparato." : "Segnato. Questa foto è vecchia e non mi insegna i colori."; dopo?.(); } catch { f.textContent = "Non ci sono riuscito, riprova."; } };
  const b = (t, icona, fai, si) => { const x = document.createElement("button"); x.innerHTML = icona ? `<ha-icon icon="${icona}"></ha-icon>` : ""; x.append(t); x.onclick = fai; if (si) x.className = "ok"; f.append(x); };
  const chiedi = () => { f.textContent = ""; for (const a of tutti) if (a.nome !== e.chi) b(`È ${a.nome}`, "", () => di(a.id), true); if (!tutti.length) b("Dagli un nome", "", () => { location.href = "/bot-casa/gatti"; }); if (e.tipo !== "falso") b("Non è un gatto", "", () => di(0)); };
  const lui = tutti.find((a) => a.nome === e.chi);
  if (e.tipo === "falso" || e.sicuro === 2) { const t = document.createElement("small"); t.className = "nota"; t.textContent = e.tipo === "falso" ? "Corretto da voi" : "✓ Confermato"; f.append(t); b("Cambia", "", chiedi); }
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
  connectedCallback() { this.ogni = setInterval(() => { if (!document.hidden && !this.shadowRoot.querySelector("dialog[open]")) this.leggi(); }, 60000); if (this._hass) this.leggi(); }
  disconnectedCallback() { clearInterval(this.ogni); Object.values(this.foto || {}).forEach(URL.revokeObjectURL); this.foto = {}; }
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
    r.innerHTML = `${STILE}<style>.dubbi:not(:empty){padding-bottom:16px;margin-bottom:16px;border-bottom:1px solid var(--divider-color)}.passaggi{grid-column:1/-1}.passaggi summary{min-height:44px;display:flex;align-items:center;gap:8px;cursor:pointer;font-weight:500}.passaggi summary:focus-visible{outline:3px solid var(--primary-color)}.pas{padding:10px 0;border-top:1px solid var(--divider-color)}.scatto{display:grid;grid-template-columns:132px 1fr;gap:12px;align-items:center;margin-top:8px}.scatto .viso{width:132px;height:99px;padding:0;border:0;border-radius:12px}.gatto{display:grid;grid-template-columns:96px 1fr;gap:12px;padding:16px 0;border-top:1px solid var(--divider-color)}.gatto:first-child{border:0;padding-top:0}.viso{width:96px;height:96px;border-radius:12px;background:var(--secondary-background-color);display:grid;place-items:center;overflow:hidden}.viso img{width:100%;height:100%;object-fit:cover}.gatto h2{margin:0;font-size:1.25rem}.gatto p{margin:4px 0}.settimana{grid-column:1/-1;display:grid;grid-template-columns:auto 1fr;gap:4px 8px;align-items:center;font-size:.8rem}.riga{position:relative;height:14px;border-radius:7px;background:var(--secondary-background-color)}.riga i{position:absolute;top:0;bottom:0;min-width:6px;border-radius:3px;background:var(--primary-color)}.ore{display:flex;justify-content:space-between;color:var(--secondary-text-color)}</style><ha-card><div class="dubbi"></div><div class="tutti"></div><div class="fila" style="margin-top:12px"><button class="ok nuovo"><ha-icon icon="mdi:plus"></ha-icon>Aggiungi un animale</button></div><dialog class="grande"><img alt="Foto del passaggio, ingrandita"></dialog></ha-card>`;
    r.querySelector(".grande").onclick = (e) => e.currentTarget.close();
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
      if (a.passaggi.length) x.append(this.passaggi(a));
    }
    if (d.dubbi?.length && d.animali.length) {
      const x = r.querySelector(".dubbi"); x.innerHTML = `<h3>Chi è?</h3><p class="nota">Questi non li ha riconosciuti. Dimmi tu chi sono, così impara.</p>`;
      for (const n of d.dubbi) x.append(this.scatto({ id: n, chi: "", tipo: "gatto" }));
    }
  }
  quandi(d) { this.shadowRoot.querySelectorAll(".ultimo").forEach((b, i) => (b.textContent = this.quando(d.animali[i].ultimo).replace(/^./, (c) => c.toUpperCase()))); }
  /** I passaggi della settimana, dal più recente: le foto, e se il nome è giusto. */
  passaggi(a) {
    const s = document.createElement("details"), fare = a.passaggi.flatMap((p) => p.foto).filter((f) => !f.ok).length; s.className = "passaggi"; this.aperti ||= new Set(); s.open = this.aperti.has(a.id);
    s.innerHTML = `<summary><ha-icon icon="mdi:image-multiple"></ha-icon>${a.passaggi.length === 1 ? "1 passaggio" : a.passaggi.length + " passaggi"}${fare ? ` · ${fare} foto da controllare` : ""}</summary>`;
    s.ontoggle = () => { this.aperti[s.open ? "add" : "delete"](a.id); if (s.open && s.children.length === 1) riempi(); };
    const ora = (t) => new Date(t * 1000).toLocaleTimeString("it-IT", { hour: "2-digit", minute: "2-digit" });
    const riempi = () => { for (const p of [...a.passaggi].reverse()) {
      const x = document.createElement("div"); x.className = "pas"; const g = new Date(p.da * 1000).toLocaleDateString("it-IT", { weekday: "long", day: "numeric", month: "long" });
      x.innerHTML = `<b>${testo(g[0].toUpperCase() + g.slice(1))}, ${ora(p.da)}${ora(p.a) === ora(p.da) ? "" : "–" + ora(p.a)}</b>`; s.append(x);
      for (const f of p.foto) x.append(this.scatto({ id: f.id, chi: a.nome, tipo: "gatto", sicuro: f.ok ? 2 : 1 }));
      if (!p.foto.length) { const q = document.createElement("div"); q.className = "fila"; q.innerHTML = `<span class="nota">Senza foto</span><button>Togli questo passaggio</button>`; q.lastChild.onclick = async () => { try { await animali(this._hass, "togli", { passaggio: p.id }); this.leggi(); } catch { q.firstChild.textContent = "Non ci sono riuscito, riprova."; } }; x.append(q); }
    } };
    if (s.open) riempi();
    return s;
  }
  scatto(e) {
    const x = document.createElement("div"); x.className = "scatto"; x.innerHTML = `<button class="viso" aria-label="Ingrandisci la foto"><ha-icon icon="mdi:cat"></ha-icon></button><div></div>`;
    const v = x.firstChild, o = new IntersectionObserver((q) => { if (q[0].isIntersecting) { o.disconnect(); this.viso(e.id, v); } }); o.observe(x);
    v.onclick = () => { const u = this.foto?.[e.id], g = this.shadowRoot.querySelector(".grande"); if (u) { g.firstChild.src = u; g.showModal(); } };
    quale(this._hass, this.d.animali, e, x.lastChild, () => setTimeout(() => { if (!this.shadowRoot.querySelector("dialog[open]")) this.leggi(); }, 1500));
    return x;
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
customElements.get("bot-gatti") || customElements.define("bot-gatti", BotGatti);
customElements.get("bot-suoni") || customElements.define("bot-suoni", BotSuoni);
(window.customCards ||= []).push({ type: "bot-occhi", name: "Occhi e orecchie del bot", description: "Diretta ed eventi della guardia" }, { type: "bot-suoni", name: "Suoni del bot", description: "I suoni che riconosce, insegnarne di nuovi, che cosa fare quando li sente" }, { type: "bot-gatti", name: "Animali di casa", description: "Chi sono, quando sono passati davanti al bot, avviso se uno manca" });
