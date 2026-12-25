"""Quello che il bot sa di sé nel tempo: da quando esiste, quante volte si è riacceso, dov'è stato, quanto si può fidare dei suoi sensi, quando vede di solito ogni persona.
Il presente (stanza, chi ha davanti, come sta) lo misura l'app; qui resta la storia, che sopravvive ai riavvii. Studio e scelte: docs/ricerche/consapevolezza.md"""
import json, re, time

GIORNO = 86400
COME = ("detto", "luce", "vista", "ricordo")
SENSI = {"voce": "riconoscere le persone dalla voce", "posto": "riconoscere la stanza guardandola"}
DOMANDA = re.compile(r"\b(coscien|consapevol|autocoscien|chi sei\b|(cosa|che) sai di te|ti (sei|eri) (mai )?(spent|riavviat|riacces)|riavvi|da quanto (tempo )?(esisti|sei (acceso|qui|in))|quand'?o? sei nato|quanti giorni hai|"
                     r"dove (eri|sei stato(?! tutto)|ti avevo|ti hanno)|dov'eri|in che stanze?|ti (hanno|ho|abbiamo) (spostat|moss|portat)|dove (sei|ti trovi)(?! stat)|come fai a (sapere|riconoscer|capire)|sei sicuro di (essere|trovarti|sapere)|ti (puoi|sei) sbagliat|"
                     r"sbagli (mai|spesso)|a che ora (mi vedi|arrivo)|quando mi vedi|mi vedi di solito|chi sono io|mi riconosci|con chi (stai parlando|parli)|(cosa|che) ti è successo)", re.I)


class Coscienza:
    def __init__(self, db, adesso):
        self.db, self.adesso = db, adesso
        db.executescript("""create table if not exists momenti(id integer primary key, quando real, tipo text, testo text);
            create table if not exists sensi(senso text primary key, giuste real, sbagliate real);
            create table if not exists incontri(persona text, festa int, ora int, quante real, ultimo real, primary key(persona, festa, ora));
            create table if not exists giorni(giorno text primary key, testo text);
            create table if not exists io(k text primary key, v text)""")
        if not self._io("nascita"):
            # esisteva già prima di saperlo: l'età vera è quella del carattere
            r = db.execute("select valore from stato where chiave='nascita'").fetchone() if db.execute("select 1 from sqlite_master where name='stato'").fetchone() else None
            with db:
                self._segna("nascita", r[0] if r else adesso())

    def _io(self, k):
        r = self.db.execute("select v from io where k=?", (k,)).fetchone()
        return r[0] if r else ""

    def _segna(self, k, v):
        self.db.execute("insert or replace into io values(?,?)", (k, str(v)))

    def _momento(self, tipo, testo):
        self.db.execute("insert into momenti(quando,tipo,testo) values(?,?,?)", (self.adesso(), tipo, testo))

    def _quando(self, t):
        mezzanotte = lambda x: time.mktime((*time.localtime(x)[:3], 0, 0, 0, 0, 0, -1))
        g = round((mezzanotte(self.adesso()) - mezzanotte(t)) / GIORNO)
        return time.strftime("alle %H:%M", time.localtime(t)) if g < 1 else "ieri" if g < 2 else f"{g} giorni fa"

    def vive(self, d):
        """Dall'app: si è acceso, l'hanno mosso, sa dov'è, ha controllato un senso. Ogni pezzo è facoltativo."""
        ora = self.adesso()
        with self.db:
            if d.get("avvio"):
                fermo = ora - float(self._io("ultimo") or ora)
                self._segna("accensioni", int(self._io("accensioni") or 0) + 1)
                v = str(d.get("versione") or "")[:20]
                if v and v != self._io("versione"):
                    if self._io("versione"):
                        self._momento("aggiornato", f"ti hanno aggiornato alla versione {v}")
                    self._segna("versione", v)
                elif fermo > 600:
                    self._momento("riacceso", "ti sei riacceso dopo " + (f"{int(fermo / 60)} minuti" if fermo < 7200 else f"{int(fermo / 3600)} ore") + " spento")
            if d.get("mosso"):
                r = self.db.execute("select max(quando) from momenti where tipo='mosso'").fetchone()[0]
                if not r or ora - r > 600:          # uno spostamento sono tante mosse di fila
                    self._momento("mosso", "ti hanno preso e spostato")
            if "stanza" in d:
                s, come = str(d["stanza"])[:40], d.get("come") or ""
                if come and come not in COME:
                    raise ValueError("come")
                if s and d.get("sicuro") is True and s != self._io("stanza sicura"):
                    if self._io("stanza sicura"):
                        self._momento("stanza", f"sei passato da {self._io('stanza sicura')} a {s}")
                    self._segna("stanza sicura", s)
                    self._segna("li dal", ora)
                self._segna("stanza", s); self._segna("come", come); self._segna("sicuro", int(d.get("sicuro") is True))
            if d.get("senso"):
                if d["senso"] not in SENSI:
                    raise ValueError("senso")
                self.db.execute("insert or ignore into sensi values(?,0,0)", (d["senso"],))
                self.db.execute(f"update sensi set {'giuste=giuste' if d.get('giusto') is True else 'sbagliate=sbagliate'}+1 where senso=?", (d["senso"],))
            self._segna("ultimo", ora)

    def incontra(self, persona):
        """Ha parlato con qualcuno che riconosce: una volta per ora. Così col tempo sa quando lo vede di solito."""
        ora = self.adesso(); l = time.localtime(ora); k = (persona, int(l.tm_wday > 4), l.tm_hour)
        r = self.db.execute("select ultimo from incontri where persona=? and festa=? and ora=?", k).fetchone()
        if r and ora - r[0] < 7200:
            return
        with self.db:
            self.db.execute("insert or ignore into incontri values(?,?,?,0,0)", k)
            self.db.execute("update incontri set quante=quante+1, ultimo=? where persona=? and festa=? and ora=?", (ora, *k))

    def abitudine(self, persona):
        """L'ora in cui lo vede più spesso, da almeno quattro incontri."""
        festa = int(time.localtime(self.adesso()).tm_wday > 4)
        r = self.db.execute("select ora, quante from incontri where persona=? and festa=? order by quante desc limit 1", (persona, festa)).fetchone()
        return f"{'nei fine settimana' if festa else 'nei giorni feriali'} di solito lo vedi verso le {r[0]}" if r and r[1] >= 4 else ""

    def fiducia(self):
        """Quante volte su dieci ci azzecca, senso per senso, quando ha potuto controllare."""
        return {s: round(10 * g / (g + n)) for s, g, n in self.db.execute("select * from sensi").fetchall() if g + n >= 8}

    def nota(self, persona, domanda):
        """Solo se gli chiedono di lui: accanto a ogni frase spingerebbe a parlarne sempre."""
        if persona:
            self.incontra(persona)
        if not DOMANDA.search(domanda):
            return ""
        g = int((self.adesso() - float(self._io("nascita"))) / GIORNO); n = int(self._io("accensioni") or 0)
        note = [f"esisti da {g} giorni" if g != 1 else "esisti da un giorno"]
        if n:
            note.append(f"da quando tieni il conto ti sei riacceso {n} volte, ma ricordi e carattere sono rimasti" if n > 1 else "ti sei riacceso da poco, ma ricordi e carattere sono rimasti")
        if self._io("li dal") and self._io("sicuro") == "1":
            note.append(f"sei in questa stanza da: {self._quando(float(self._io('li dal')))}")
        note += [f"nel {SENSI[s]} ci azzecchi circa {v} volte su 10" for s, v in self.fiducia().items()]
        if persona and self.abitudine(persona):
            note.append(self.abitudine(persona))
        g = self.db.execute("select testo from giorni order by giorno desc limit 2").fetchall()
        note += [f"{q}: {x[0]}" for q, x in zip(("l'ultima giornata che hai ripensato", "quella prima"), g)]
        m = self.db.execute("select * from momenti order by quando desc, id desc limit 4").fetchall()
        if m:
            note.append("le ultime cose successe a te: " + ", ".join(f"{x['testo']} ({self._quando(x['quando'])})" for x in m))
        return "; ".join(note)

    def plancia(self):
        """Per la plancia, che la vedono tutti: niente persone né abitudini."""
        return {"giorni": int((self.adesso() - float(self._io("nascita"))) / GIORNO), "accensioni": int(self._io("accensioni") or 0), "versione": self._io("versione"),
                "stanza": self._io("stanza"), "come": self._io("come"), "sicuro": self._io("sicuro") == "1", "sensi": [{"nome": SENSI[s], "su10": v} for s, v in self.fiducia().items()],
                "controlli": round(self.db.execute("select coalesce(sum(giuste+sbagliate),0) from sensi").fetchone()[0]),
                "ieri": (self.db.execute("select testo from giorni order by giorno desc limit 1").fetchone() or [""])[0],
                "momenti": [{"quando": time.strftime("%d/%m %H:%M", time.localtime(m["quando"])), "tipo": m["tipo"], "testo": m["testo"]} for m in self.db.execute("select * from momenti order by quando desc, id desc limit 10")]}

    def notte(self):
        """Il suo sogno: ripensa la giornata e ne tiene un riassunto, senza cancellare niente. Domani parte da lì.
        Il passato pesa sempre meno: se migliora, o se in casa cambiano gli orari, se ne accorge."""
        da = self.adesso() - GIORNO; n = lambda t: self.db.execute("select count(*) from momenti where tipo=? and quando>?", (t, da)).fetchone()[0]
        visti = self.db.execute("select count(distinct persona) from incontri where ultimo>?", (da,)).fetchone()[0]
        f = self.fiducia(); prima = json.loads(self._io("fiducia ieri") or "{}")
        volte = lambda n, uno, tanti: uno if n == 1 else tanti.format(n)
        fatti = [f"eri in questa stanza: {self._io('stanza')}" if self._io("stanza") else "non sapevi in che stanza eri",
                 volte(visti, "hai parlato con una persona che conosci", "hai parlato con {} persone che conosci") if visti else "non hai parlato con nessuno che conosci"]
        fatti += [volte(n(t), *x) for t, x in {"mosso": ("ti hanno spostato una volta", "ti hanno spostato {} volte"), "riacceso": ("ti sei riacceso una volta", "ti sei riacceso {} volte"),
                                              "aggiornato": ("ti hanno aggiornato", "ti hanno aggiornato {} volte")}.items() if n(t)]
        fatti += [f"nel {SENSI[s]} sei {'migliorato' if v > prima[s] else 'peggiorato'}" for s, v in f.items() if s in prima and v != prima[s]]
        with self.db:
            self.db.execute("insert or replace into giorni values(?,?)", (time.strftime("%Y-%m-%d", time.localtime(self.adesso() - GIORNO / 4)), ", ".join(fatti)))
            self._segna("fiducia ieri", json.dumps(f))
            self.db.execute("update sensi set giuste=giuste*.98, sbagliate=sbagliate*.98")
            self.db.execute("update incontri set quante=quante*.97")
            self.db.execute("delete from incontri where quante<.2")
            self.db.execute("delete from momenti where quando<?", (self.adesso() - 365 * GIORNO,))

    def dimentica(self, persona):
        with self.db:
            self.db.execute("delete from incontri where persona=? collate nocase", (persona,))
