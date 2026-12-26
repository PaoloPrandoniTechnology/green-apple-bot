"""Quello che il bot vede e sente facendo la guardia: una riga per evento, con la foto e il rumore accanto. Le voci non arrivano mai fin qui."""
import base64, os, re, time, unicodedata

GIORNO = 86400
TIENE = {1: 30 * GIORNO, 2: 365 * GIORNO}          # poco importanti un mese, medi un anno, importanti (3) per sempre
SPAZIO = 2_000_000_000          # oltre, si buttano i più vecchi fra i poco importanti, poi fra i medi; gli importanti mai
FILE = {"foto": ("jpg", "image/jpeg", b"\xff\xd8"), "audio": ("wav", "audio/wav", b"RIFF")}
SCHEMA = """create table if not exists guardia(id integer primary key autoincrement, quando real, tipo text, testo text, chi text default '',
  foto integer default 0, audio integer default 0, importanza integer default 1);
create index if not exists guardia_quando on guardia(quando);"""
# «che è successo oggi?», «hai visto il gatto?», «è passato qualcuno?», «hai sentito dei rumori?»
CHIEDE = re.compile(r"success|novita|\b(hai|avete) (vist[oaie]|sentit[oaie]|notat[oaie])|\b(memoria|registro|elenco|lista|negli|tuoi) (degli |di )?eventi\b|e (passat|venut|entrat|cadut)|chi (c e stat|e stat|ha (suonat|bussat|apert|rott|chiam))|rumor|mentre (non c er|ero|dormiv)|fatto la guardia|cosa hai fatto")
TIPI = {"gatto": "gatt mici", "cane": "cane cani abbai", "rumore": "rumor sentit suon", "vetro": "vetr rott", "allarme": "allarm siren", "sconosciuto": "sconosciut estrane", "persona": "qualcun person", "campanello": "campanell suonat", "oggetto": "oggett comparso",
        "urlo": "urlo urla urlat grid", "pianto": "piant piang", "telefono": "telefon squill", "porta": "porta porte bussat", "colpo": "colpo colpi bott tonf cadut", "voci": "voci televis",
        "segnale": "svegli bip suoneri", "insiste": "allarm bip", "ignoto": "rumor suon", "gatto_voce": "gatt miagol"}
# in plancia la telecamera e i suoni hanno liste separate; un miagolio è un «gatto» sentito, non visto
VISTI = "(tipo in ('persona','sconosciuto','oggetto','falso','diretta') or tipo='gatto' and suono=0 and testo not like 'ho sentito%')"
COSE = {"": "1", "visti": VISTI, "sentiti": f"not {VISTI}", "gatti": f"tipo='gatto' and foto=1 and {VISTI}"}
VAGO = re.compile(r"\b(qualcosa|qualcuno|niente|nulla|nessuno|cosa|chi|oggi|ieri|stanotte|stamattina|settimana|guardia|casa)\b")          # «hai visto il film?» non chiede della guardia


def piano(t):
    t = unicodedata.normalize("NFD", t.lower())
    return re.sub(r"[^a-z0-9]+", " ", "".join(c for c in t if not unicodedata.combining(c))).strip()


class Eventi:
    def __init__(self, db, cartella, adesso=time.time):
        self.db, self.cartella, self.adesso = db, cartella, adesso
        db.executescript(SCHEMA)
        ci_sono = {r[1] for r in db.execute("pragma table_info(guardia)")}
        for c, t in (("suono", "integer default 0"), ("credeva", "integer default 0"), ("sicuro", "integer default 1"), ("impronta", "blob")):          # dal 24/12/2026: vedi suoni.py
            if c not in ci_sono:
                db.execute(f"alter table guardia add column {c} {t}")
        os.makedirs(cartella, exist_ok=True)

    def _file(self, n, cosa):
        return os.path.join(self.cartella, f"{int(n)}.{FILE[cosa][0]}")

    def aggiungi(self, d):
        crudi = {}
        for cosa, (_, _, inizio) in FILE.items():
            if d.get(cosa):
                crudi[cosa] = base64.b64decode(d[cosa], validate=True)
                if not crudi[cosa].startswith(inizio):
                    raise ValueError(cosa)
        impronta = base64.b64decode(d["impronta"], validate=True) if d.get("impronta") else None
        with self.db:
            n = self.db.execute("insert into guardia(quando,tipo,testo,chi,foto,audio,importanza,suono,sicuro,impronta) values(?,?,?,?,?,?,?,?,?,?)", (self.adesso(), str(d["tipo"])[:30], str(d["testo"])[:300],
                                str(d.get("chi") or "")[:60], "foto" in crudi, "audio" in crudi, self.livello(d.get("importanza", 1)), int(d.get("suono") or 0), d.get("sicuro", True) is not False, impronta)).lastrowid
            for cosa, b in crudi.items():
                with open(self._file(n, cosa), "wb") as f:
                    f.write(b)
        return n

    @staticmethod
    def livello(x):
        if type(x) is not int or not 1 <= x <= 3:
            raise ValueError("importanza")
        return x

    def pesa(self, n, quanto):
        with self.db:
            self.db.execute("update guardia set importanza=? where id=?", (self.livello(quanto), int(n)))

    def descrivi(self, n, testo):
        with self.db:
            self.db.execute("update guardia set testo=testo || '. ' || ? where id=? and length(testo)<300", (str(testo).strip()[:400], int(n)))

    def identifica(self, n, chi):
        """Un attimo dopo si è capito chi era: vale per lo stesso evento, e l'eventuale descrizione resta."""
        chi = str(chi).strip()[:60]
        if not chi:
            raise ValueError("chi")
        r = self.db.execute("select testo from guardia where id=? and tipo='persona' and quando>?", (int(n), self.adesso() - 120)).fetchone()
        if r:
            _, punto, resto = r["testo"].partition(". ")
            with self.db:
                self.db.execute("update guardia set testo=?, chi=?, importanza=1 where id=?", (f"ho visto {chi}{punto}{resto}", chi, int(n)))

    def mattino(self, persona=""):
        """La notte in due frasi, da dire a [persona] al primo saluto; "" se non è successo niente."""
        ora = self.adesso(); g = time.localtime(ora); da = time.mktime((g.tm_year, g.tm_mon, g.tm_mday, 0, 0, 0, 0, 0, -1)) - 3600
        fatti = {}          # una riga per ogni cosa diversa; gli ultimi minuti sono già adesso, dopo le 8 è giorno
        for r in self.db.execute("select * from guardia where quando>=? and quando<? and tipo not in ('diretta','ignoto','falso') and (?='' or chi!=? collate nocase) order by quando", (da, min(ora - 600, da + 9 * 3600), persona, persona)):
            fatti.setdefault(re.sub(r" \(.*?\)", "", r["testo"].split(". ")[0]), r)
        if not fatti:
            return ""
        def verso(r):
            h = time.localtime(r["quando"] + 1800).tm_hour; return "verso mezzanotte" if h == 0 else "verso l'una" if h == 1 else f"verso le {h}"
        scelti = sorted(sorted(fatti.items(), key=lambda x: -x[1]["importanza"])[:3], key=lambda x: x[1]["quando"])
        ore = [verso(r) for _, r in scelti]
        frasi = [t if i and ore[i] == ore[i - 1] else f"{ore[i]} {t}" for i, (t, _) in enumerate(scelti)]
        detto = ", ".join(frasi[:-1]) + (" e " if len(frasi) > 1 else "") + frasi[-1]
        return f"Stanotte, {detto}." + (" Il resto è nella plancia." if len(fatti) > len(scelti) else "")

    def lista(self, prima=0, quanti=40, cosa=""):
        """[cosa]: «visti», «sentiti» o tutto. Fra i suoni la foto c'è solo per quelli importanti: se no le due liste sembrano la stessa."""
        righe = self.db.execute(f"select * from guardia where {COSE[cosa]} and (?=0 or id<?) order by id desc limit ?", (prima, prima, min(quanti, 100))).fetchall()
        return {"eventi": [{k: r[k] for k in r.keys() if k != "impronta"} | {"impara": r["impronta"] is not None} | ({"foto": 0} if cosa == "sentiti" and r["importanza"] < 3 else {}) for r in righe], "tutti": self.db.execute(f"select count(*) from guardia where {COSE[cosa]}").fetchone()[0]}

    def file(self, n, cosa):
        if cosa not in FILE or not self.db.execute(f"select 1 from guardia where id=? and {cosa}=1", (int(n),)).fetchone():
            return None
        try:
            with open(self._file(n, cosa), "rb") as f:
                return FILE[cosa][1], f.read()
        except FileNotFoundError:
            return None

    def _via(self, righe):
        for r in righe:
            for cosa in FILE:
                if r[cosa]:
                    try:
                        os.remove(self._file(r["id"], cosa))
                    except FileNotFoundError:
                        pass
            with self.db:
                self.db.execute("delete from guardia where id=?", (r["id"],))
        return len(righe)

    def cancella(self, n=None, cosa=""):
        """Uno, o tutti se [n] manca: con [cosa] solo quelli di una lista."""
        return self._via(self.db.execute(f"select * from guardia where {COSE[cosa]} and (? is null or id=?)", (n, n)).fetchall())

    def dimentica(self, persona):
        return self._via(self.db.execute("select * from guardia where chi=? collate nocase", (persona,)).fetchall())

    def pulizia(self):
        for quanto, tempo in TIENE.items():
            self._via(self.db.execute("select * from guardia where importanza=? and quando<?", (quanto, self.adesso() - tempo)).fetchall())
        pesi = {f: os.path.getsize(os.path.join(self.cartella, f)) for f in os.listdir(self.cartella)}
        troppo = sum(pesi.values()) - SPAZIO
        for r in self.db.execute("select * from guardia where importanza<3 order by importanza, id").fetchall():
            if troppo <= 0:
                break
            troppo -= sum(pesi.get(f"{r['id']}.{FILE[c][0]}", 0) for c in FILE)
            self._via([r])

    def ricordo(self, domanda, prima=""):
        """Gli eventi che servono per rispondere, dal più recente; "" se la domanda non li riguarda. [prima]: di che cosa si stava parlando."""
        d = piano(domanda); ultima = "ultima volta" in d
        if ultima and not any(p.startswith(x) for p in d.split() for v in TIPI.values() for x in v.split()):          # «dove li hai visti l'ultima volta?»
            d += " " + piano(prima)
        # «ha suonato il citofono?»: i suoni insegnati si trovano per nome
        suoni = {r["id"] for r in self.db.execute("select id,nome from suoni where tipo=''") if piano(r["nome"]) and f" {piano(r['nome'])} " in f" {d} "} if self.db.execute("select 1 from sqlite_master where name='suoni'").fetchone() else set()
        if not CHIEDE.search(d) and not (suoni and re.search(r"suon|sentit|squill", d)):
            return ""
        ora = self.adesso(); g = time.localtime(ora); oggi = time.mktime((g.tm_year, g.tm_mon, g.tm_mday, 0, 0, 0, 0, 0, -1))
        # la notte va dalle 21 alle 8: di sera tardi e prima dell'alba è quella in corso, se no è quella appena passata
        notte = bool(re.search(r"\bstanotte\b|\bquesta notte\b|\bnotte scorsa\b", d)); sera = oggi + 21 * 3600
        da, a = (0, ora + 1) if ultima else (sera if ora >= sera else sera - GIORNO, min(ora + 1, oggi + 8 * 3600) if ora < sera else ora + 1) if notte else (oggi - GIORNO, oggi) if "ieri" in d.split() else (oggi - 7 * GIORNO, ora + 1) if "settimana" in d else (oggi if g.tm_hour >= 6 else oggi - GIORNO / 2, ora + 1)
        righe = self.db.execute("select * from guardia where quando>=? and quando<? and tipo not in ('diretta','falso') order by id desc", (da, a)).fetchall()
        cerca = [t for t, radici in TIPI.items() if any(p.startswith(x) for p in d.split() for x in radici.split())]
        nomi = [r for r in righe if r["chi"] and piano(r["chi"]) in d.split()]
        scelti = [r for r in righe if r["suono"] in suoni] if suoni else nomi or [r for r in righe if r["tipo"] in cerca or "rumore" in cerca and (r["audio"] or "ho sentito" in r["testo"]) or "persona" in cerca and r["tipo"] == "sconosciuto"] or ([] if cerca and "successo" not in d else righe)
        if not cerca and not nomi and not suoni and re.search(r"\b(hai|avete) (visto|sentito|notato)", d) and not VAGO.search(d):
            return ""
        quando = "l'ultima volta" if ultima else "stanotte, dalle 21 alle 8," if notte else "ieri" if "ieri" in d.split() else "negli ultimi sette giorni" if "settimana" in d else "oggi"
        if not scelti:
            return f"{'da quando fai la guardia' if ultima else quando + ' facendo la guardia'} non hai notato niente del genere."
        if ultima:
            scelti = scelti[:1]
        def ora_di(r):
            t = time.localtime(r["quando"]); return time.strftime("%H:%M" if not ultima and quando != "negli ultimi sette giorni" else "%d/%m %H:%M", t)
        return f"quello che hai notato {quando} facendo la guardia{'' if ultima else f' ({len(scelti)} in tutto)'}: " + "; ".join(f"{ora_di(r)} {r['testo']}" for r in sorted(sorted(scelti, key=lambda r: -r["importanza"])[:8], key=lambda r: -r["id"]))          # se sono troppi restano i più importanti
