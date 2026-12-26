"""Servizio HTTP della memoria (porta 8098). L'app riceve la chiave una volta sola, al primo collegamento; poi serve sempre."""
import base64, glob, json, os, secrets, sqlite3, struct, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import crescita
from allenamento import FUORI
from eventi import COSE, Eventi
from memoria import Memoria
from musica import Musica, riconosci, scarica
from sapere import Sapere
from suoni import Suoni
from voce import VOCI, Voce

DATI = os.environ.get("MEMORIA", "/opt/memoria/dati")
COPIE = os.environ.get("COPIE", "/copie")
CHIAVE = os.path.join(DATI, "chiave")
USATA = CHIAVE + ".usata"
blocco = threading.Lock()
ultima = ["mai"]          # ultima copia riuscita da quando è acceso
OFFICINA = os.path.join(COPIE, "officina")
mem = Memoria(os.path.join(DATI, "memoria.db"), officina=OFFICINA)
eventi = Eventi(mem.db, os.path.join(COPIE, "eventi"))          # foto e rumori sul disco grande
suoni = Suoni(mem.db, os.path.join(COPIE, "suoni"), eventi)
voce = Voce(DATI)
sapere = Sapere(DATI)
musica = Musica(mem.db, os.path.join(COPIE, "musica"))
PLANCIA = ("/sapere", "/lezioni/togli", "/officina/torna", "/officina/acceso", "/calma", "/canzoni/togli", "/indietro", "/eventi/cancella", "/eventi/pesa", "/eventi/etichetta", "/suoni/nuovo", "/suoni/cambia", "/suoni/togli", "/suoni/esempio/togli", "/animali/nuovo", "/animali/cambia", "/animali/togli", "/animali/etichetta", "/animali/assenti")
CASA = os.environ.get("CASA", "")          # indirizzo di Home Assistant: solo da lì, senza chiave, si vede e si rimette a posto il carattere


def chiave():
    try:
        with open(CHIAVE) as f:
            return f.read()
    except FileNotFoundError:
        return ""


class Servizio(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    timeout = 60
    disable_nagle_algorithm = True

    def da_casa(self):
        return bool(CASA) and self.client_address[0] == CASA

    def do_GET(self):
        """Per la plancia: numeri e motivi generici, mai i ricordi né le parole di qualcuno. Gli eventi della guardia solo a Home Assistant, che controlla chi li chiede."""
        if not self.da_casa():
            return self.manda(404, {})
        dove, _, cosa = self.path.partition("?cosa=")
        pezzi = dove.strip("/").split("/")
        if pezzi[0] == "eventi" and cosa in COSE and all(p.isdecimal() for p in pezzi[1:2]):
            with blocco:          # si spedisce fuori dal blocco: uno scaricamento lento non deve far aspettare il bot
                f = eventi.file(pezzi[1], pezzi[2]) if len(pezzi) == 3 else None
                l = eventi.lista(int(pezzi[1]) if len(pezzi) == 2 else 0, cosa=cosa) | {"animali": [{"id": a["id"], "nome": a["nome"]} for a in mem.animali.tutti()]} if len(pezzi) < 3 else None
            return self.manda(200, l) if l else self.manda(200, f[1], f[0]) if f else self.manda(404, {})
        if pezzi[0] == "suoni" and len(pezzi) in (1, 2) and all(p.isdecimal() for p in pezzi[1:]):
            with blocco:
                f = suoni.audio(pezzi[1]) if len(pezzi) == 2 else None
                l = suoni.lista() if len(pezzi) == 1 else None
            return self.manda(200, l) if l else self.manda(200, f[1], f[0]) if f else self.manda(404, {})
        if pezzi[0] in ("canzoni", "copertina") and len(pezzi) == 2 and pezzi[1].isdecimal():
            with blocco:
                l = musica.lista(int(pezzi[1])) if pezzi[0] == "canzoni" else None
                f = None if l else musica.file(pezzi[1])
            return self.manda(200, l) if l else self.manda(200, f[1], f[0]) if f else self.manda(404, {})
        if self.path == "/animali":
            with blocco:
                l = {"animali": mem.animali.lista(), "dubbi": mem.animali.dubbi()}
            return self.manda(200, l)
        if self.path == "/crescita":
            with blocco:
                l = mem.crescita.plancia() | {"pagella": mem.allenamento.plancia()}
            return self.manda(200, l)
        if self.path == "/coscienza":
            with blocco:
                l = mem.coscienza.plancia()
            return self.manda(200, l)
        if self.path != "/plancia":
            return self.manda(404, {})
        with blocco:
            d = mem.carattere.plancia()
        self.manda(200, d)

    def do_POST(self):
        lunga = self.headers.get("Content-Length") or "0"
        if not lunga.isdecimal() or int(lunga) > (3_000_000 if self.path in ("/guardia", "/suoni/esempio", "/musica", "/ascolta") else 200_000):
            self.close_connection = True
            return self.manda(413, {})
        with blocco:
            abbina, buona = self.path == "/abbina", chiave()
            plancia = self.path in PLANCIA and self.da_casa()
            if not abbina and not plancia and not (buona and secrets.compare_digest(self.headers.get("Authorization", "").encode(), b"Bearer " + buona.encode())):
                self.close_connection = True          # prima la chiave, poi si legge il resto
                return self.manda(401, {})
        corpo = self.rfile.read(int(lunga))
        try:
            with blocco:
                if abbina:
                    # si ridà finché nessuno l'ha usata: la prima risposta può perdersi per strada
                    if os.path.exists(USATA):
                        return self.manda(403, {})
                    if not buona:
                        buona = secrets.token_urlsafe(32)
                        with open(os.open(CHIAVE, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600), "w") as f:
                            f.write(buona)
                    return self.manda(200, {"chiave": buona})
                if not plancia and not os.path.exists(USATA):
                    open(USATA, "w").close()
                d = json.loads(corpo or b"{}")
                if self.path == "/voce":
                    testo, chi = d["testo"], d["chi"]
                    if not isinstance(testo, str) or not 0 < len(testo) <= 1000 or chi not in VOCI:
                        raise ValueError
                    if not voce.prenota(testo):
                        return self.manda(429, {})
                esito = None if self.path in ("/musica", "/voce", "/ascolta", "/sapere") else self.fai(d)
            if self.path == "/voce":          # fuori dal blocco: Google risponde in mezzo secondo
                a = voce.audio(testo, chi)
                return self.manda(200, {"audio": a}) if a else self.manda(502, {})
            if self.path == "/sapere":
                return self.manda(200, sapere.cerca(*(str(d.get(k) or "") for k in ("dove", "cerca", "quando"))))
            if self.path == "/ascolta":
                t = voce.ascolta(base64.b64decode(d["audio"], validate=True))
                return self.manda(502, {}) if t is None else self.manda(200, {"testo": t})
            if esito is None:
                esito = self.canzone(d)
            self.manda(200, esito)
        except (ValueError, KeyError, TypeError, AttributeError, OverflowError, RecursionError, struct.error) as e:
            self.manda(400, {"errore": type(e).__name__})
        except (sqlite3.Error, OSError) as e:
            print("errore:", type(e).__name__, flush=True)
            self.manda(500, {})

    def canzone(self, d):
        """Fuori dal blocco: Shazam risponde in qualche secondo, e intanto il bot deve poter ricordare. L'audio non tocca mai il disco."""
        c = riconosci(base64.b64decode(d["audio"], validate=True))
        if not c:
            return {"stato": "ignota" if c is not None else "guasto"}
        with blocco:
            r = musica.sentita(c, d.get("chiesta") is True)
        if r.pop("manca", False) and c["copertina"]:
            threading.Thread(target=copertina, args=(r["id"], c["copertina"]), daemon=True).start()
        return r | {k: c[k] for k in ("titolo", "artista", "album")}

    def fai(self, d):
        if self.path == "/ricorda":
            chi, conv, vuole = d["persona"], d["conv"], bool(d.get("iniziativa"))
            prima = mem.discorso.get(conv, "")
            if vuole and mem.allenamento.taci(chi):          # ha appena parlato lui, o non gli rispondono: sta zitto
                return {"nota": "", "coscienza": "", "carattere": "", "eventi": "", "taci": True}
            nota = mem.ricorda(chi, d["domanda"], conv, vuole)
            return {"nota": nota, "coscienza": "" if vuole else "; ".join(filter(None, (mem.coscienza.nota(chi, d["domanda"]), mem.crescita.racconto(d["domanda"], mem.allenamento.in_parole())))), "carattere": "; ".join(filter(None, (mem.carattere.nota(chi, conv, d["domanda"], vuole and "in sospeso:" not in nota), mem.crescita.nota(conv)))), "eventi": musica.ricordo(d["domanda"]) or eventi.ricordo(d["domanda"], prima) if chi and not vuole else "", "umore": round(mem.carattere.umore()[0], 2)}
        if self.path == "/scambio":
            mem.scambio(d["persona"], d["conv"], d["detto"], d["risposta"])
            return {}
        if self.path == "/coscienza":
            mem.coscienza.vive(d)
            return {}
        if self.path == "/compito":
            c = mem.compito()
            if c.get("prove") and pensatore():          # il primo giro è di Gemini, che è gratis; se non risponde la conversazione la capisce Claude, senza aspettare domani
                threading.Thread(target=capisce, args=(c,), daemon=True).start()
                return {}
            return c
        if self.path == "/esito":
            return {"nuovi": mem.esito(d["conv"], d["fino"], d["testo"], d["persona"])}
        if self.path == "/evento":
            if d.get("tipo"):
                mem.carattere.evento(d["tipo"], d.get("persona") or "")
            return {"umore": round(mem.carattere.umore()[0], 2)}
        if self.path == "/guardia":
            if d.get("id") and d.get("chi"):
                eventi.identifica(d["id"], d["chi"])
                return {}
            if d.get("id"):
                eventi.descrivi(d["id"], d["testo"])
                return {}
            d["suono"] = int(d.get("suono") or 0)
            if d["suono"] and d.get("sicuro", True):
                suoni.sentito(d["suono"])
            n = eventi.aggiungi(d); a = d["tipo"] == "gatto" and d.get("chi") and mem.animali.chiamato(d["chi"])
            if a:          # la foto sta sempre dentro un passaggio
                mem.animali.visto(a["id"])
            return {"id": n}
        if self.path == "/mattino":
            return {"testo": eventi.mattino(str(d.get("persona") or ""))}
        if self.path == "/suoni":
            return suoni.lista(impronte=True) | {"animali": mem.animali.lista(impronte=True), "falsi": mem.animali.falsi()}
        if self.path == "/animali/visto":
            a = mem.animali.chiamato(d["nome"])
            if a:
                mem.animali.visto(a["id"])
            return {}
        if self.path == "/animali/esempio":          # insegnato a voce, con l'animale davanti
            n = mem.animali.nuovo(d["nome"], d.get("specie") or "gatto")
            for c in d.get("colori") or []:
                mem.animali.esempio(n, struct.pack("<28f", *c))
            return {"id": n}
        if self.path == "/animali/nuovo":
            return {"id": mem.animali.nuovo(d["nome"], d.get("specie") or "gatto", d.get("aspetto") or "")}
        if self.path == "/animali/cambia":
            mem.animali.cambia(d["id"], d)
            return {}
        if self.path == "/animali/togli":
            if "passaggio" in d:
                mem.animali.togli_passaggio(d["passaggio"])
                return {}
            a = mem.animali.chiamato(d["nome"]) if "nome" in d else None
            nome = mem.animali.togli(a["id"] if a else d["id"])
            mem.dimentica(nome)
            return {}
        if self.path == "/animali/etichetta":
            return {"impara": mem.animali.etichetta(d["evento"], d["animale"])}
        if self.path == "/animali/assenti":
            return {"assenti": mem.animali.assenti()}
        if self.path == "/suoni/esempio":
            return {"id": suoni.esempio(d["suono"], base64.b64decode(d["impronta"], validate=True), True, base64.b64decode(d["audio"], validate=True) if d.get("audio") else None, d.get("simile") or 0)}
        if self.path == "/suoni/nuovo":
            return {"id": suoni.nuovo(d["nome"])}
        if self.path == "/suoni/cambia":
            suoni.cambia(d["id"], d.get("nome"), d.get("reazione"), d.get("frase"))
            return {}
        if self.path == "/suoni/togli":
            suoni.togli(d["id"])
            return {}
        if self.path == "/suoni/esempio/togli":
            suoni.togli_esempio(d["id"])
            return {}
        if self.path == "/eventi/etichetta":
            return {"impara": suoni.etichetta(d["evento"], d["suono"])}
        if self.path == "/eventi/pesa":
            eventi.pesa(d["id"], d["importanza"])
            return {}
        if self.path == "/eventi/cancella":
            if not d.get("tutti"):
                int(d["id"])
            return {"tolti": eventi.cancella(None, d.get("cosa", "")) if d.get("tutti") else eventi.cancella(d["id"])}
        if self.path == "/dimentica":
            a = mem.animali.chiamato(d["persona"])
            if a:
                mem.animali.togli(a["id"])
            eventi.dimentica(d["persona"])
            mem.dimentica(d["persona"])
            threading.Thread(target=dimentica_copie, args=(d["persona"],), daemon=True).start()
            return {}
        if self.path == "/canzoni/togli":
            return {"tolte": musica.togli(None if d.get("tutte") is True else int(d["id"]))}
        if self.path == "/calma":
            mem.carattere.calma()
            return {}
        if self.path == "/indietro":
            giorni = float(d["giorni"])
            if not 1 <= giorni <= 90:
                raise ValueError("giorni")
            copia = sqlite3.connect(os.path.join(COPIE, "prima-di-tornare.db"))          # se ci si ripensa
            mem.db.backup(copia)
            copia.close()
            mem.carattere.torna(time.time() - giorni * 86400)
            return {}
        if self.path == "/lezioni/togli":
            mem.crescita.togli(int(d["id"]))
            return {}
        if self.path in ("/officina/torna", "/officina/acceso"):          # il Proxmox guarda questa cartella e fa il resto: da qui non si tocca il programma
            os.makedirs(OFFICINA, exist_ok=True)
            v = str(d["versione"]).removeprefix("v") if self.path.endswith("torna") else "si" if d["acceso"] is True else "no"
            if self.path.endswith("torna") and v not in [x["versione"] for x in mem.crescita.stato().get("versioni", [])]:
                raise ValueError("versione")
            nome = os.path.join(OFFICINA, "torna" if self.path.endswith("torna") else "acceso")
            with open(nome + ".n", "w") as f:
                f.write(v)
            os.replace(nome + ".n", nome)
            return {}
        if self.path == "/conta":
            return mem.conta() | {"copia": ultima[0]}
        raise KeyError(self.path)

    def manda(self, codice, d, tipo="application/json; charset=utf-8"):
        b = d if isinstance(d, bytes) else json.dumps(d, ensure_ascii=False).encode()
        self.send_response(codice)
        self.send_header("Content-Type", tipo)
        self.send_header("Content-Length", str(len(b)))
        self.end_headers()
        self.wfile.write(b)

    def log_message(self, *a):
        pass          # quello che si dice in casa non finisce nei registri


def copertina(n, indirizzo):
    b = scarica(indirizzo)
    if b:
        with blocco:
            musica.copertina(n, b)


def dimentica_copie(persona):
    """«Per sempre» vale anche per le copie di sicurezza, se no tornerebbe tutto col primo ripristino."""
    for f in glob.glob(os.path.join(COPIE, "*.db")):
        try:
            m = Memoria(f)
            Eventi(m.db, os.path.join(COPIE, "eventi")).dimentica(persona)
            m.dimentica(persona)
            m.db.close()
        except (sqlite3.Error, OSError) as e:
            print("copia non ripulita:", os.path.basename(f), type(e).__name__, flush=True)


def guida():
    while True:
        sapere.aggiorna_guida()
        time.sleep(3600)


def tutti():
    """I nomi di casa, che non devono uscire: persone e animali."""
    return [x[0] for x in mem.db.execute("select persona from legami union select persona from schede union select nome from animali")]


def pensatore(nome="pensa"):
    """L'indirizzo a cui chiedere a Claude (o al modello dei significati), o niente: senza `pensa-indirizzo` in [DATI] il bot non migliora da solo ma tutto il resto va."""
    try:
        with open(os.path.join(DATI, nome + "-indirizzo")) as f:
            return f.read().strip()
    except FileNotFoundError:
        return ""


def capisce(c):
    """La riserva di Gemini per capire una conversazione finita. Se non riesce resta da capire e si riprova."""
    try:
        testo = crescita.pensa(pensatore(), "Sei la memoria di un robot di casa. Rispondi solo con l'oggetto JSON richiesto, in italiano, senza altro testo.", c["domanda"])
        with blocco:
            n = mem.esito(c["conv"], c["fino"], testo, c["persona"])
        print("capita da Claude:", n, "ricordi", flush=True)
    except Exception as e:
        print("Claude non ha capito la conversazione:", type(e).__name__, flush=True)


def ripensa():
    dove = pensatore()
    if not dove:
        return
    try:
        print(crescita.notte(mem.crescita, blocco, sapere, tutti, lambda: "; ".join([f"{k}: {v} su 10" for k, v in mem.coscienza.fiducia().items()] + list(filter(None, [mem.allenamento.in_parole()]))), lambda s, t: crescita.pensa(dove, s, t)), flush=True)
    except Exception as e:          # il giorno dopo si riprova
        print("non è riuscito a ripensare:", type(e).__name__, flush=True)


def si_allena():
    """Si allena, se c'è un ricordo nuovo o uno che non ritrova, e il voto rifatto. Se non c'è niente da fare non chiede niente a nessuno."""
    while True:
        try:
            dove = pensatore()
            n = mem.allenamento.allena(lambda s, t: crescita.pensa(dove, s, t), blocco, mem.trova) if dove else 0
            mem.allenamento.prepara(blocco, FUORI)
            with blocco:
                mem.allenamento.giudica(mem.trova, {"nega": mem.crescita.nega(time.time() - 7 * 86400)})
            if n:
                print("allenato:", n, "domande;", mem.allenamento.in_parole(), flush=True)
        except Exception as e:          # fra un'ora si riprova
            n = 0; print("allenamento non riuscito:", type(e).__name__, flush=True)
        time.sleep(60 if n else 3600)          # finché c'è da imparare un giro dopo l'altro, poi ogni ora


def ogni_notte():
    """Toglie gli scambi vecchi e fa la copia del database (una per giorno della settimana)."""
    while True:
        time.sleep(crescita.prossima(time.time()) - time.time())
        try:
            with blocco:
                mem.pulizia()
                eventi.pulizia()
                mem.carattere.notte()
                mem.coscienza.notte()
                copia = sqlite3.connect(os.path.join(COPIE, f"memoria-{time.localtime().tm_wday}.db"))
                mem.db.backup(copia)
                copia.close()
                ultima[0] = time.strftime("%d/%m/%Y %H:%M")
        except Exception as e:          # qualunque cosa sia, domani notte si riprova: se il filo si ferma non si fanno più copie
            print("notte non riuscita:", type(e).__name__, e, flush=True)
        ripensa()


if __name__ == "__main__":
    os.umask(0o077)
    threading.Thread(target=ogni_notte, daemon=True).start()
    threading.Thread(target=guida, daemon=True).start()
    mem.allenamento.dove = lambda: pensatore("significato")
    threading.Thread(target=si_allena, daemon=True).start()
    ThreadingHTTPServer(("", 8098), Servizio).serve_forever()
