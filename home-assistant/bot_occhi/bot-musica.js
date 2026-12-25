// Le canzoni che il bot ha riconosciuto: titolo, artista e copertina. L'audio non esiste. Va in www, risorsa /local/bot-musica.js di tipo modulo.
const api = "bot_occhi/musica/";
const testo = (t) => { const d = document.createElement("span"); d.textContent = t; return d.innerHTML; };
const STILE = `<style>
  [hidden] { display: none !important }
  ha-card { padding: 16px }
  .brani { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(100%, 300px), 1fr)); gap: 16px }
  .brano { display: flex; gap: 12px; align-items: center; min-width: 0 } .brano > div { flex: 1; min-width: 0; overflow-wrap: anywhere; line-height: 1.35 } b { font-weight: 500 }
  .disco { width: 72px; height: 72px; flex: none; border-radius: 8px; object-fit: cover; background: var(--secondary-background-color); display: grid; place-items: center; color: var(--secondary-text-color) }
  .nota { color: var(--secondary-text-color) } .fila { display: flex; gap: 8px; flex-wrap: wrap }
  button { font: inherit; min-height: 44px; padding: 0 16px; border-radius: 22px; border: 1px solid var(--divider-color); background: var(--secondary-background-color); color: var(--primary-text-color); cursor: pointer }
  button.butta { min-width: 44px; padding: 0; background: none; border: 0; color: var(--secondary-text-color) } button:focus-visible { outline: 3px solid var(--primary-color); outline-offset: 2px }
</style>`;

/** Le canzoni riconosciute, dalla più recente. */
class BotMusica extends HTMLElement {
  setConfig() { if (!this.shadowRoot) this.attachShadow({ mode: "open" }); }
  getCardSize() { return 6; }
  getGridOptions() { return { columns: "full" }; }
  set hass(h) { const primo = !this._hass; this._hass = h; if (primo) this.leggi(); }
  connectedCallback() { if (this._hass) this.leggi(); clearInterval(this.giro); this.giro = setInterval(() => !document.hidden && this.viste <= 40 && this.leggi(), 60000); }
  disconnectedCallback() { clearInterval(this.giro); this.via(); this.come = ""; }
  via() { for (const u of this.immagini || []) URL.revokeObjectURL(u); this.immagini = []; }
  async leggi() {
    const r = this.shadowRoot; let d;
    try { d = await this._hass.callApi("GET", api + "canzoni/0"); } catch (e) { r.innerHTML = `${STILE}<ha-card><span class="nota" role="status">${e.status_code === 403 ? "Le canzoni le vedono solo gli adulti di casa." : "La memoria del bot non risponde."}</span></ha-card>`; return; }
    const come = JSON.stringify(d); if (come === this.come && r.querySelector(".brani")) return; this.come = come; this.via(); this.viste = 0;
    r.innerHTML = `${STILE}
      <ha-card><div class="brani"></div><p class="nota" role="status"></p><div class="fila"><button class="altre">Mostra le più vecchie</button><button class="tutte">Cancella tutte</button></div></ha-card>`;
    r.querySelector(".altre").onclick = async () => this.metti(await this._hass.callApi("GET", `${api}canzoni/${this.viste}`));
    r.querySelector(".tutte").onclick = () => confirm("Cancello tutte le canzoni dall'elenco?") && this.togli("tutte");
    this.metti(d);
  }
  metti(d) {
    const r = this.shadowRoot; this.viste += d.canzoni.length;
    for (const c of d.canzoni) {
      const x = document.createElement("div"), quando = new Date(c.ultima * 1000).toLocaleString("it-IT", { weekday: "short", day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" }); x.className = "brano";
      x.innerHTML = `<span class="disco"><ha-icon icon="mdi:music"></ha-icon></span><div><b>${testo(c.titolo)}</b><br>${testo(c.artista)}<br><small class="nota">${testo([c.album, c.anno].filter(Boolean).join(", "))}${c.album || c.anno ? "<br>" : ""}${testo(quando)}${c.volte > 1 ? ` · sentita ${c.volte} volte` : ""}</small></div><button class="butta"><ha-icon icon="mdi:delete-outline"></ha-icon></button>`;
      const b = x.querySelector(".butta"); b.setAttribute("aria-label", `Togli ${c.titolo}`); b.onclick = () => confirm(`Tolgo «${c.titolo}» dall'elenco?`) && this.togli(c.id); r.querySelector(".brani").append(x);
      if (c.copertina) this._hass.fetchWithAuth(`/api/${api}copertina/${c.id}`).then(async (q) => { if (!q.ok || !x.isConnected) return; const u = URL.createObjectURL(await q.blob()), i = new Image(); this.immagini.push(u); i.className = "disco"; i.alt = `Copertina di ${c.album || c.titolo}`; i.src = u; x.querySelector(".disco").replaceWith(i); }).catch(() => {});
    }
    r.querySelector(".altre").hidden = this.viste >= d.tutte; r.querySelector(".tutte").hidden = !d.tutte;
    r.querySelector("p.nota").textContent = d.tutte ? (d.tutte === 1 ? "1 canzone" : `${d.tutte} canzoni`) : "Ancora nessuna canzone. Metti un po' di musica, oppure chiedigli «che canzone è?».";
  }
  async togli(quale) { await this._hass.callApi("POST", `${api}togli/${quale}`); this.come = ""; this.leggi(); }
}
customElements.get("bot-musica") || customElements.define("bot-musica", BotMusica);
(window.customCards ||= []).push({ type: "bot-musica", name: "Musica del bot", description: "Le canzoni riconosciute" });
