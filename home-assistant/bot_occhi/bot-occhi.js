// Carta «bot-occhi» per la plancia del bot: diretta ed eventi della guardia. Va in /config/www/bot-occhi.js, risorsa di tipo modulo.
const api = "bot_occhi/";
const testo = (t) => { const d = document.createElement("span"); d.textContent = t; return d.innerHTML; };
const ICONE = { persona: "mdi:account", sconosciuto: "mdi:account-question", gatto: "mdi:cat", oggetto: "mdi:package-variant", voci: "mdi:account-voice", vetro: "mdi:glass-fragile", allarme: "mdi:alarm-light", urlo: "mdi:bullhorn", cane: "mdi:dog", pianto: "mdi:emoticon-cry", campanello: "mdi:bell-ring", telefono: "mdi:phone-ring", porta: "mdi:door", colpo: "mdi:flash", diretta: "mdi:broadcast" };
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
  dialog { border: 0; padding: 0; background: #000; max-width: 96vw } dialog img { display: block; max-width: 96vw; max-height: 90vh }
</style>`;

class BotOcchi extends HTMLElement {
  setConfig(c) { this.cosa = c.mostra === "diretta" ? "diretta" : "eventi"; this.quanti = c.quanti || 0; this.attachShadow({ mode: "open" }); }
  getCardSize() { return 6; }
  getGridOptions() { return { columns: "full" }; }
  set hass(h) { const primo = !this._hass; this._hass = h; if (primo) this.cosa === "diretta" ? this.diretta() : this.eventi(); }
  connectedCallback() { this.vedi = () => { if (document.hidden) this.chiudi(); }; document.addEventListener("visibilitychange", this.vedi); if (this._hass && this.cosa === "eventi") this.eventi(); }
  disconnectedCallback() { document.removeEventListener("visibilitychange", this.vedi); this.chiudi(); (this.url || []).forEach(URL.revokeObjectURL); this.url = []; }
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
    this.ws?.close(); this.ws = null; clearTimeout(this.attesa);
    for (const b of this.shadowRoot.querySelectorAll("button")) { const si = this.vuole[b.dataset.c]; b.classList.toggle("si", si); b.setAttribute("aria-pressed", si); b.querySelector("span").textContent = b.dataset.c === "video" ? (si ? "Smetti di guardare" : "Guarda") : si ? "Smetti di ascoltare" : "Ascolta"; }
    this.$("canvas").hidden = true; this.$(".suono").hidden = !audio;
    if (audio && !this.ctx) { this.ctx = new (window.AudioContext || window.webkitAudioContext)({ latencyHint: "interactive" }); this.voce = this.ctx.createDynamicsCompressor(); const g = this.ctx.createGain(); g.gain.value = 5; g.connect(this.voce); this.voce.connect(this.ctx.destination); this.entra = g; }
    if (!audio && this.ctx) { this.ctx.close(); this.ctx = null; }
    this.ctx?.resume(); this.poi = 0;
    if (!video && !audio) return this.dico("La diretta è chiusa.");
    this.dico(video ? "Apro la telecamera…" : "Apro il microfono…");
    try {
      const { path } = await this._hass.callWS({ type: "auth/sign_path", path: `/api/${api}diretta/${video && audio ? "tutto" : video ? "video" : "audio"}` });
      if (giro !== this.giro) return;
      const ws = (this.ws = new WebSocket(new URL(path, location.href).href.replace(/^http/, "ws")));
      ws.binaryType = "arraybuffer";
      ws.onmessage = (m) => this.pezzo(m.data);
      ws.onclose = () => { if (ws === this.ws) { this.vuole = { video: false, audio: false }; this.apri(); this.dico("La diretta si è chiusa. Per vederla serve essere un adulto di casa."); } };
      this.attesa = setTimeout(() => this.dico("Il bot non risponde. Controlla che sia acceso e che microfono e telecamera siano attivi qui in plancia."), 15000);
    } catch { this.dico("Non riesco a collegarmi."); }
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
  async eventi() {
    if (this.leggo) return; this.leggo = true;
    this.shadowRoot.innerHTML = `${STILE}<ha-card><div class="fila" style="justify-content:space-between"><span class="nota" role="status">Leggo gli eventi…</span><button class="agg"><ha-icon icon="mdi:refresh"></ha-icon>Aggiorna</button></div><div class="lista"></div><div class="fila" style="margin-top:12px"><button class="altri" hidden>Mostra i precedenti</button><button class="tutti" hidden>Cancella tutto</button></div><dialog><img alt="Foto dell'evento, ingrandita"></dialog></ha-card>`;
    this.giorno = ""; this.ultimo = 0; this.$(".agg").onclick = () => this.eventi(); this.$(".altri").onclick = () => this.pagina(); this.$("dialog").onclick = () => this.$("dialog").close();
    this.$(".tutti").onclick = async () => { if (confirm("Cancello per sempre tutti gli eventi, con foto e audio?")) { await this._hass.callApi("POST", api + "cancella/tutti"); this.eventi(); } };
    this.leggo = false; await this.pagina();
  }
  async pagina() {
    const l = this.$(".lista"); let r; try { r = await this._hass.callApi("GET", api + "eventi/" + this.ultimo); } catch (e) { this.$(".nota").textContent = e.status_code === 403 ? "Gli eventi li vedono solo gli adulti di casa." : "La memoria del bot non risponde."; return; }
    if (l !== this.$(".lista")) return;          // intanto è ricominciato da capo
    this.$(".nota").textContent = r.tutti ? `${r.tutti} event${r.tutti === 1 ? "o" : "i"}` : "Ancora nessun evento.";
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
    const s = d.querySelector(".stella"), stella = () => { const [i, t] = LIVELLI[e.importanza]; s.firstChild.setAttribute("icon", i); s.title = t; s.setAttribute("aria-label", t + ". Tocca per cambiare"); d.classList.toggle("forte", e.importanza > 2); }; stella();
    s.onclick = async () => { const n = (e.importanza % 3) + 1; await this._hass.callApi("POST", `${api}pesa/${e.id}/${n}`); e.importanza = n; stella(); this.$(".nota").textContent = LIVELLI[n][1]; };
    d.querySelector(".butta").onclick = async () => { if (!confirm("Cancello questo evento?")) return; await this._hass.callApi("POST", api + "cancella/" + e.id); d.remove(); };
  }
  async scarica(n, cosa) { const r = await this._hass.fetchWithAuth(`/api/${api}evento/${n}/${cosa}`); if (!r.ok) return null; const u = URL.createObjectURL(await r.blob()); (this.url ||= []).push(u); return u; }
}
customElements.define("bot-occhi", BotOcchi);
(window.customCards ||= []).push({ type: "bot-occhi", name: "Occhi e orecchie del bot", description: "Diretta ed eventi della guardia" });
