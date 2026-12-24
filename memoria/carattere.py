"""Carattere del bot Green Apple: numeri e regole, nello stesso database dei ricordi. Gemini lo recita, non lo decide.
Emozione (nel telefono), umore (ore), legami (settimane), tratti (mesi). Il perché delle scelte: 08-bot/docs/ricerche/."""
import math, re, time

GIORNO, MESE = 86400, 30.4 * 86400
SCHEMA = """
create table if not exists stato(chiave text primary key, valore real);
create table if not exists tratti(nome text primary key, valore real, partenza real);
create table if not exists passi(id integer primary key, quando real, tratto text, delta real, motivo text, persona text);
create table if not exists spinte(id integer primary key, quando real, tratto text, verso integer, motivo text, persona text, usata integer default 0);
create table if not exists eventi(id integer primary key, quando real, tipo text, persona text, peso real);
create table if not exists legami(persona text primary key, confidenza real default 0, scambi integer default 0, dal real, ultimo real, oggi integer default 0);
create table if not exists temi(persona text, tema text, esito text, quando real, volte integer default 0, confidenza real default 0, primary key(persona, tema));
"""
TRATTI = {"gentilezza": 80, "curiosità": 90, "calma": 70, "costanza": 70, "esuberanza": 45}          # il punto di partenza
AGGETTIVI = {"gentilezza": "gentile", "curiosità": "curioso", "calma": "calmo", "costanza": "costante", "esuberanza": "esuberante"}
BASSO, ALTO = 15, 95          # oltre diventerebbe una caricatura
# quanto sposta l'umore (-1..1) e il motivo, da dire se glielo chiedono
EVENTI = {"carezza": (.12, "ti hanno fatto una carezza"), "grazie": (.12, "ti hanno detto una cosa gentile"), "caricato": (.12, "ti hanno messo in carica"),
          "occhio": (-.12, "ti hanno messo un dito nell'occhio"), "urto": (-.1, "hai preso una botta"), "scosso": (-.15, "ti hanno scosso"),
          "scarico": (-.25, "sei rimasto quasi senza batteria"), "chiacchierata": (.12, "avete chiacchierato")}
DURA = 5 * 3600          # in quanto si spegne l'effetto di un evento
# (di cosa vuole sapere, quanta confidenza serve per chiederlo): prima le cose leggere, poi quelle personali
TEMI = [("che musica ascolta", 0), ("cosa gli piace mangiare", 0), ("come passa il tempo libero", 0), ("film, serie o libri preferiti", 0), ("che animali gli piacciono", 0),
        ("se fa sport o si muove", 0), ("com'è la sua giornata tipo", 0), ("cosa lo fa ridere", 0), ("che stagione preferisce", 0), ("cosa sa fare bene con le mani", 0),
        ("che lavoro fa e se gli piace", 20), ("un viaggio che ricorda o che sogna", 20), ("chi sono i suoi amici", 20), ("un bel ricordo di quando era piccolo", 20),
        ("un progetto a cui tiene", 20), ("cosa lo rilassa quando è stanco", 20), ("cosa lo fa arrabbiare", 20),
        ("la sua famiglia", 45), ("di cosa va fiero", 45), ("cosa vorrebbe cambiare", 45), ("cosa lo preoccupa in questo periodo", 45), ("chi è stato importante per lui", 45),
        ("di cosa ha paura", 70), ("un momento difficile che ha superato", 70), ("cosa conta davvero per lui", 70), ("un sogno che non ha detto a molti", 70)]
LIVELLO = dict(TEMI)
# quanto avvicina una chiacchierata, secondo quanto si è aperto (0 = comandi e frasi di servizio); una battuta qualsiasi vale .002
APERTURA = (0, .01, .03, .07, .12)
RIFIUTO = re.compile(r"\b(non (te lo |ve lo |lo )?(voglio|vorrei) (dir|raccontar|parlar)|non ne voglio parlare|non mi va di (parlar|dir|raccontar)|preferisco non|preferirei non|affari miei|(è|e'|sono cose?) privat[aoe]|troppo personale|non ti riguarda|fatti (i fatti|gli affari) tuoi|non insistere)", re.I)
GENTILE = re.compile(r"\b(grazie|sei (molto |proprio |davvero )?(brav|gentil|simpatic|carin|fort)\w*|ti voglio bene|mi piaci)\b", re.I)
VIA = re.compile(r"\b(devo (uscire|andare|scappare)|(io )?(esco|vado (via|a (letto|dormire|lavor\w*))|scappo)|a (dopo|domani|presto|più tardi)|ci (vediamo|sentiamo)|buona ?notte|arrivederci)\b", re.I)
DI_LUI = re.compile(r"(come sei cambiat|cosa hai imparat|che carattere|com'è il tuo carattere|come sei fatto|che tipo sei|come sei di carattere|parlami di te|raccontami di te|cosa ti piace|sei cambiat|sei cresciut)", re.I)


def tetto(mesi):
    """Quanto un tratto può essersi allontanato dalla partenza: 4 punti in una settimana, 10 in un mese, 18 in sei, 24 in un anno, poi uno al mese."""
    return 12 * (1 - math.exp(-mesi / .7)) + mesi


def ripido(mesi):
    """Punti al giorno in quel momento della curva: 0,6 appena nato, 0,03 da grande."""
    return (12 / .7 * math.exp(-mesi / .7) + 1) / 30.4


def grado(v):
    return next(p for soglia, p in ((30, "poco"), (50, "un po'"), (65, "abbastanza"), (78, "piuttosto"), (90, "molto"), (101, "estremamente")) if v < soglia)


class Carattere:
    def __init__(self, db, adesso):
        self.db, self.adesso = db, adesso
        db.executescript(SCHEMA)
        self.parla = {}          # conversazione -> {tema proposto, scambi dall'ultima domanda, se ha detto di no}
        if self._stato("nascita") is None:
            self.nasci()

    def _stato(self, k):
        r = self.db.execute("select valore from stato where chiave=?", (k,)).fetchone()
        return r[0] if r else None

    def nasci(self):
        """Da capo: carattere di partenza, nessun legame, curva dal primo giorno. I ricordi non si toccano."""
        with self.db:
            for t in ("tratti", "passi", "spinte", "eventi", "legami", "temi"):
                self.db.execute(f"delete from {t}")
            self.db.executemany("insert into tratti values(?,?,?)", [(n, v, v) for n, v in TRATTI.items()])
            self.db.execute("insert or replace into stato values('nascita',?)", (self.adesso(),))

    def torna(self, quando):
        """Disfa i cambiamenti di carattere successivi a [quando]."""
        with self.db:
            for p in self.db.execute("select * from passi where quando>?", (quando,)).fetchall():
                self.db.execute("update tratti set valore=valore-? where nome=?", (p["delta"], p["tratto"]))
            self.db.execute("delete from passi where quando>?", (quando,))
            self.db.execute("delete from spinte where quando>?", (quando,))

    def calma(self):
        """Chiude la giornata storta (o troppo su): l'umore riparte da quello di sempre."""
        with self.db:
            self.db.execute("delete from eventi")

    def plancia(self):
        """Per la plancia di casa, che la vedono tutti: un motivo nato da una persona diventa «una chiacchierata»."""
        u, perche, _ = self.umore()
        giorni = lambda q: time.strftime("%d/%m", time.localtime(q))
        return {"giorni": int((self.adesso() - self._stato("nascita")) / GIORNO), "umore": round(u * 100), "come": "su di giri" if u > .45 else "di buonumore" if u > .25 else "sereno" if u > .05 else
                "quieto" if u > -.2 else "giù", "perche": perche, "tratti": {n: round(v, 1) for n, v in self.tratti().items()},
                "partenza": dict(self.db.execute("select nome, partenza from tratti").fetchall()), "limite": round(tetto(self.mesi()), 1),
                "passi": [{"quando": giorni(p["quando"]), "tratto": p["tratto"], "delta": round(p["delta"], 1), "motivo": "una chiacchierata" if p["persona"] else p["motivo"]}
                          for p in self.db.execute("select * from passi order by quando desc limit 8")],
                "maturano": self.db.execute("select count(*) from spinte where usata=0").fetchone()[0],
                "legami": [{"nome": r["persona"], "quanto": round(r["confidenza"]), "scambi": r["scambi"], "dal": giorni(r["dal"])}
                           for r in self.db.execute("select * from legami order by confidenza desc limit 6")]}

    def mesi(self):
        return max(0, self.adesso() - self._stato("nascita")) / MESE

    def tratti(self):
        return dict(self.db.execute("select nome, valore from tratti").fetchall())

    # ---- umore

    def evento(self, tipo, persona="", tono=1):
        """Una cosa successa. Se si ripete pesa sempre meno; [tono] -2..2 vale per le chiacchierate."""
        if tipo not in EVENTI:
            raise ValueError("evento sconosciuto")
        gia = self.db.execute("select count(*) from eventi where tipo=? and quando>?", (tipo, self.adesso() - GIORNO / 2)).fetchone()[0]
        with self.db:
            self.db.execute("insert into eventi(quando,tipo,persona,peso) values(?,?,?,?)", (self.adesso(), tipo, persona, EVENTI[tipo][0] * tono / (1 + gia)))
            self.db.execute("delete from eventi where quando<?", (self.adesso() - 30 * GIORNO,))

    def umore(self, persona=""):
        """(umore -1..1, il motivo principale o "", se il motivo è una confidenza di un altro)."""
        ora, t = self.adesso(), self.tratti()
        forte, fragile = .55 + t["esuberanza"] / 100, 1.7 - t["calma"] / 100
        cause = []
        for e in self.db.execute("select * from eventi where quando>?", (ora - 6 * DURA,)):
            v = e["peso"] * math.exp(-(ora - e["quando"]) / DURA) * forte * (fragile if e["peso"] < 0 else 1)
            m = EVENTI[e["tipo"]][1] + (("" if v > 0 else " di cose pesanti") if e["tipo"] == "chiacchierata" else "")
            cause.append((v, m, e["tipo"] == "chiacchierata" and e["persona"] != persona))
        ultimo = self.db.execute("select max(ultimo) from legami").fetchone()[0] or self._stato("nascita")
        giorni = (ora - ultimo) / GIORNO
        if giorni > 1:
            cause.append((-min(.25, .08 * giorni), "sono state giornate silenziose", False))
        h = time.localtime(ora).tm_hour
        base = .15 + (t["esuberanza"] - 45) / 300 + (.04 if 8 <= h < 13 else -.06 if h >= 21 or h < 7 else 0)
        u = max(-1, min(1, base + sum(c[0] for c in cause)))
        # il motivo è quello che spinge di più nella direzione in cui è andato
        verso = [c for c in cause if abs(c[0]) >= .06 and (c[0] > 0) == (u > base)]
        c = max(verso, key=lambda c: abs(c[0]), default=(0, "", False))
        return u, "" if c[2] else c[1], c[2]

    # ---- legami

    def ritrova(self):
        """Chi ha parlato col bot prima che nascesse il carattere lo conosce già: il legame si ricostruisce dal diario, con la regola di [scambio]."""
        with self.db:
            for chi in [r[0] for r in self.db.execute("select distinct persona from diario where persona<>'' and persona not in (select persona from legami)").fetchall()]:
                volte = self.db.execute("select count(*), min(quando), max(quando) from diario where persona=?", (chi,)).fetchone()
                contate = sum(min(15, r[0]) for r in self.db.execute("select count(*) from diario where persona=? and detto<>'' group by date(quando,'unixepoch','localtime')", (chi,)).fetchall())
                self.db.execute("insert into legami values(?,?,?,?,?,0)", (chi, 100 * (1 - .998 ** contate), *volte))

    def confidenza(self, persona):
        r = self.db.execute("select confidenza from legami where persona=?", (persona,)).fetchone()
        return r[0] if r else 0

    def scambio(self, persona, conv, detto, risposta):
        """Ogni battuta avvicina un po', al massimo quindici al giorno: contano i giorni insieme, non le raffiche. Un «non te lo dico» non allontana."""
        ora, p = self.adesso(), self.parla.setdefault(conv, {"da": 9})
        if len(self.parla) > 50:
            self.parla.pop(next(iter(self.parla)))
        r = self.db.execute("select * from legami where persona=?", (persona,)).fetchone()
        oggi = r["oggi"] if r and time.localtime(r["ultimo"])[:3] == time.localtime(ora)[:3] else 0
        vicina = (r["confidenza"] if r else 0)
        if detto and oggi < 15:
            vicina += (100 - vicina) * .002
        with self.db:
            self.db.execute("insert or replace into legami values(?,?,?,?,?,?)", (persona, vicina, (r["scambi"] if r else 0) + 1, r["dal"] if r else ora, ora, oggi + (1 if detto else 0)))
            if RIFIUTO.search(detto):
                p["no"] = 4
                u = self.db.execute("select tema from temi where persona=? and esito='chiesto' and quando>? order by quando desc", (persona, ora - 900)).fetchone()
                if u:
                    self._tema(persona, u[0], "rifiutato")
            elif "?" in risposta and p.get("tema"):
                self._tema(persona, p.pop("tema"), "chiesto")
        p["da"] = 0 if "?" in risposta else p["da"] + 1
        p["no"] = max(0, p.get("no", 0) - 1)          # per tre battute lascia stare, poi torna curioso di altro
        if GENTILE.search(detto):
            self.evento("grazie", persona)

    def _tema(self, persona, tema, esito):
        if tema not in LIVELLO:
            return
        self.db.execute("""insert into temi values(?,?,?,?,1,?) on conflict(persona,tema) do update set esito=excluded.esito, quando=excluded.quando,
            volte=volte+1, confidenza=excluded.confidenza""", (persona, tema, esito, self.adesso(), self.confidenza(persona)))

    def curiosita(self, persona):
        """La prossima cosa che vuole sapere di questa persona: solo se c'è abbastanza confidenza, e mai due volte una cosa che non gli hanno voluto dire
        (ci ripensa solo se nel frattempo la confidenza è cresciuta molto)."""
        vicina, ora = self.confidenza(persona), self.adesso()
        visti = {t["tema"]: t for t in self.db.execute("select * from temi where persona=?", (persona,))}
        for tema, serve in TEMI:
            v = visti.get(tema)
            if vicina < serve or v and (v["esito"] == "saputo" or v["esito"] == "rifiutato" and (vicina < v["confidenza"] + 25 or ora - v["quando"] < 60 * GIORNO)
                                        or v["esito"] == "chiesto" and (ora - v["quando"] < 5 * GIORNO or v["volte"] >= 3)):
                continue
            return tema
        return None

    # ---- quello che arriva a Gemini

    def nota(self, persona, conv, domanda="", iniziativa=False):
        t, (u, perche, altrui) = self.tratti(), self.umore(persona)
        p = self.parla.setdefault(conv, {"da": 9})
        if len(self.parla) > 50:
            self.parla.pop(next(iter(self.parla)))
        sei = ", ".join(f"{grado(t[n])} {a}" for n, a in AGGETTIVI.items())
        come = ("hai voglia di parlare, si sente dal tono" if u > .45 else "sei di buonumore" if u > .25 else "sei sereno" if u > .05 else
                "sei più quieto del solito: poche parole, sempre gentile" if u > -.2 else "è una giornata no: parli poco e piano, sempre gentile, senza lamentarti")
        note = [f"sei {sei}", come + (f", perché {perche}" if perche else ", e il motivo lo tieni per te: se chiede, è solo una giornata così" if altrui else "")]
        if persona:
            v = self.confidenza(persona)
            note.append(f"con {persona} " + ("vi conoscete da poco: sii cordiale, niente domande personali" if v < 20 else "cominciate a conoscervi bene" if v < 45 else
                        "siete in confidenza" if v < 70 else "siete amici stretti: puoi essere diretto e affettuoso"))
            p.pop("tema", None)
            if VIA.search(domanda):
                note.append("sta andando via: salutalo sereno in una frase, contento per lui, senza domande e senza dispiacerti")
            elif RIFIUTO.search(domanda) or p.get("no"):
                note.append("una cosa preferisce non dirtela: va benissimo così, non tornarci sopra, e stavolta niente domande")
            elif u <= .05 and not iniziativa:
                note.append("niente domande")
            elif iniziativa or p["da"] >= (1 if t["curiosità"] >= 80 else 2 if t["curiosità"] >= 55 else 4):
                tema = self.curiosita(persona)
                if tema:
                    p["tema"] = tema
                    note.append(f"vuoi sapere: {tema}" if iniziativa else f"se il discorso lo permette, sei curioso di sapere {tema}")
            else:
                note.append("hai appena fatto una domanda: stavolta commenta e basta, niente domande")
        if DI_LUI.search(domanda):
            note.append(self.racconto(persona))
        return "; ".join(note)

    def racconto(self, persona=""):
        """Com'è cambiato, con i motivi veri; quelli che vengono da un altro restano fuori."""
        giorni = int((self.adesso() - self._stato("nascita")) / GIORNO)
        fuori = [f"il tuo carattere si forma da {giorni} giorni" if giorni != 1 else "il tuo carattere si forma da un giorno"]
        for n, v, da in self.db.execute("select * from tratti").fetchall():
            if abs(v - da) >= 1:
                m = self.db.execute("select motivo from passi where tratto=? and persona in ('', ?) and motivo<>'' and delta*?>0 order by quando desc", (n, persona, v - da)).fetchone()
                fuori.append(f"sei diventato {'più' if v > da else 'meno'} {AGGETTIVI[n]}" + (f" ({m[0]})" if m else ""))
        return "; ".join(fuori if len(fuori) > 1 else fuori + ["non sei ancora cambiato molto"])

    # ---- imparare

    def impara(self, persona, d):
        """Quello che Gemini ha capito di una conversazione finita: tono, cose sapute, cose non volute dire, spinte sul carattere."""
        def lista(nome):
            return [x for x in d.get(nome) if isinstance(x, (str, dict))][:12] if isinstance(d.get(nome), list) else []
        tono = d.get("tono")
        if isinstance(tono, (int, float)) and -2 <= tono <= 2 and tono:
            self.evento("chiacchierata", persona, tono)
        with self.db:
            for tema, esito in [(x, "saputo") for x in lista("saputi")] + [(x, "rifiutato") for x in lista("rifiutati")]:
                if isinstance(tema, str):
                    self._tema(persona, tema.strip(), esito)
            aperto = d.get("confidenza")
            if type(aperto) is int and 0 < aperto < len(APERTURA):
                self.db.execute("update legami set confidenza=confidenza+(100-confidenza)*? where persona=?", (APERTURA[aperto], persona))
            for s in lista("segni"):
                if isinstance(s, dict) and s.get("tratto") in TRATTI and s.get("verso") in (1, -1):
                    self.db.execute("insert into spinte(quando,tratto,verso,motivo,persona) values(?,?,?,?,?)", (self.adesso(), s["tratto"], s["verso"], str(s.get("perche") or "")[:120], persona))

    def notte(self):
        """Il carattere si sposta solo qui: serve la stessa esperienza in giorni diversi (due appena nato, tre dopo il primo mese), e i giorni contrari si sottraggono."""
        m, ora, fatti = self.mesi(), self.adesso(), 0
        limite, serve = tetto(m), 2 if m < 1 else 3
        with self.db:
            for n, v, da in self.db.execute("select * from tratti").fetchall():
                spinte = self.db.execute("select * from spinte where tratto=? and usata=0 and quando>? order by quando", (n, ora - (14 if m < 1 else 45) * GIORNO)).fetchall()
                giorni = {}
                for s in spinte:
                    g = time.localtime(s["quando"])[:3]
                    giorni[g] = giorni.get(g, 0) + s["verso"]
                netto = sum((x > 0) - (x < 0) for x in giorni.values())
                if abs(netto) < serve:
                    continue
                nuovo = max(BASSO, da - limite, min(ALTO, da + limite, v + ripido(m) * netto))
                ultima = [s for s in spinte if s["verso"] * netto > 0][-1]
                if abs(nuovo - v) > .001:
                    self.db.execute("update tratti set valore=? where nome=?", (nuovo, n))
                    self.db.execute("insert into passi(quando,tratto,delta,motivo,persona) values(?,?,?,?,?)", (ora, n, nuovo - v, ultima["motivo"], ultima["persona"]))
                    fatti += 1
                self.db.executemany("update spinte set usata=1 where id=?", [(s["id"],) for s in spinte])
            self.db.execute("delete from spinte where quando<?", (ora - 90 * GIORNO,))
        return fatti

    def dimentica(self, persona):
        """Il carattere resta com'è, ma di quella persona non rimane né il legame né un motivo."""
        with self.db:
            for t in ("legami", "temi", "eventi", "spinte"):
                self.db.execute(f"delete from {t} where persona=?", (persona,))
            self.db.execute("update passi set motivo='', persona='' where persona=?", (persona,))
        self.parla.clear()
