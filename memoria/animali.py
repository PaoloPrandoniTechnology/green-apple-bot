"""Gli animali di casa, trattati come le persone di casa: un nome che non si dimentica, i loro ricordi (in «fatti», col loro nome al posto della persona),
i colori del mantello con cui il telefono li riconosce e il registro di quando sono passati davanti al bot. Valgono per chiunque parli."""
import json, re, struct, time

GIORNO = 86400
COLORI = 28          # numeri di un mantello: vedi mantello() in Logica.kt
ESEMPI = 24          # per animale: luci diverse, di giorno e di sera
FALSO = 0            # l'«animale» dei mantelli che non erano un animale: capelli, cuscini, maglioni
SOSTA = 15 * 60      # visto di nuovo entro un quarto d'ora: è ancora lo stesso passaggio
SCHEMA = """create table if not exists animali(id integer primary key autoincrement, nome text collate nocase unique, specie text default 'gatto', aspetto text default '', ore integer default 24, avvisa text default '[]', avvisato real default 0);
create table if not exists mantelli(id integer primary key autoincrement, animale integer, colori blob, evento integer default 0, quando real);
create table if not exists passaggi(id integer primary key autoincrement, animale integer, da real, a real);
create index if not exists passaggi_di on passaggi(animale, a);"""
def simile(parola, nome):
    """Un nome trascritto male: una lettera di differenza, o due se le prime quattro sono uguali, da cinque lettere in su. La stessa regola è in Logica.kt."""
    a, b = parola.lower(), nome.lower()
    if a == b or len(b) < 5 or len(a) < 4 or abs(len(a) - len(b)) > 2:
        return a == b
    riga = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        nuova = [i]
        for j, y in enumerate(b, 1):
            nuova.append(min(riga[j] + 1, nuova[-1] + 1, riga[j - 1] + (x != y)))
        riga = nuova
    return riga[-1] <= (2 if a[:4] == b[:4] else 1)


# chi può leggere un ricordo: la persona che parla, più quello che è di tutti
DI_TUTTI = "persona in (?, 'casa', 'robot') or persona in (select nome from animali)"
SPECIE = {"gatt": "gatto", "mici": "gatto", "cagn": "cane", "cane": "cane", "cani": "cane", "conigli": "coniglio", "criceto": "criceto", "pappagall": "pappagallo", "tartarug": "tartaruga"}
UNO = r"(?:gatt[oa]|gattin[oa]|mici[oa]|cane|cagn[a-z]*|coniglio|coniglietta|criceto|pappagallo|tartaruga)"
NE_PARLA = re.compile(rf"\b(?:{UNO}|gatt[ie]|gattin[ie]|mici|cani|conigli|animal[ei]|bestiol[ae])\b", re.I)
NOME = r"([A-ZÀ-Ý][a-zà-ÿ]{1,20})\b"
TINTE = re.compile(r"\b(?:più )?(?:ner|bianc|grigi|ross|tigrat|chiar|scur|marron|arancion|bicolor|tricolor|maculat|piccol|grand|gross|giovan|anzian)[a-z]*\b(?: e (?:ner|bianc|grigi|ross|tigrat|marron)[a-z]*\b)?", re.I)
RIPRENDE = re.compile(r"^\W*(?:e|ma|allora|sì)\b|\bl[aeio] (?:hai|avete) vist|\bchiam\w+|\b(?:lui|lei|loro|quell[aoie]|quei)\b", re.I)          # «e come si chiamano?» continua il discorso di prima
QUANDO = re.compile(r"\bvist|\bvede|\bdov|passat|\bquando|\boggi|\bieri|combinat|\bfatto|\bfanno|\bsta(?:nno)?\b|spess|abitudin", re.I)


def presenta(testo, prima=""):
    """[(nome, specie, aspetto)] degli animali che la frase presenta: «quello nero si chiama Micio, quella più chiara Luna». [prima] = di che cosa si parlava. Le domande non presentano nessuno."""
    trovati = {}
    def metti(nome, dove, intorno):
        tinta = TINTE.search(intorno); s = next((v for k, v in SPECIE.items() if k in dove.lower()), None)
        if s and nome not in trovati:
            trovati[nome] = (s, tinta.group().lower() if tinta else "")
    for frase in re.findall(r"[^.!?;]+[.!?;]?", testo):
        if frase.endswith("?") or re.search(r"\bnon si chiam|\bse si chiam", frase):
            continue
        contesto = frase if NE_PARLA.search(frase) else testo if NE_PARLA.search(testo) else prima
        if not NE_PARLA.search(contesto):
            continue
        for m in re.finditer(rf"\b(?:gatt[ie]|gattin[ie]|mici|cani|conigli)\b[a-zà-ù ]{{0,20}}?\b(?:si chiamano|sono|di nome) {NOME}((?:, {NOME})*) e (?:l'altr[oa] )?{NOME}", frase):
            for n in [m.group(1), *re.findall(NOME, m.group(2)), m.groups()[-1]]:
                metti(n, m.group(), "")
        for m in re.finditer(rf"\b({UNO}|quell[oa]|l'altr[oa]|un[oa]|lui|lei)((?: [a-zà-ù]+){{0,4}}?),? (?:che )?(?:si chiama|di nome|(è)) (?:invece )?{NOME}", frase, re.I):
            # senza «gatto» un «è» non basta («lui è Marco»); IGNORECASE serve al soggetto, il nome dev'essere maiuscolo davvero
            if m.group(4)[0].isupper() and not re.search(r"\b(?:di|del|della) ", m.group(2) + " ") and (not m.group(3) or NE_PARLA.search(m.group(1))):
                metti(m.group(4), m.group(1) if NE_PARLA.search(m.group(1)) else contesto, m.group(2))
        for m in re.finditer(rf"\b{NOME} (?:è|sarebbe) (?:il |la |l'|un |una )?(?:mio |mia |nostro |nostra )?({UNO})((?: [a-zà-ù]+){{0,3}})", frase):
            metti(m.group(1), m.group(2), m.group(3))
    return [(n, *x) for n, x in trovati.items()]


def passato(nome):
    return f"è passat{'a' if nome.endswith('a') else 'o'} {nome}"          # come in Vedetta.kt


class Animali:
    def __init__(self, db, adesso=time.time):
        self.db, self.adesso = db, adesso

    def tutti(self):
        return self.db.execute("select * from animali order by nome").fetchall()

    def _c_e(self, n):
        r = self.db.execute("select * from animali where id=?", (int(n),)).fetchone()
        if not r:
            raise ValueError("animale")
        return r

    def chiamato(self, nome):
        return self.db.execute("select * from animali where nome=?", (str(nome).strip(),)).fetchone()

    @staticmethod
    def _nome(x):
        x = " ".join(str(x).split())[:40]
        if not x or x.lower() in ("casa", "robot"):
            raise ValueError("nome")
        return x

    def nuovo(self, nome, specie="gatto", aspetto=""):
        """Il suo numero, anche se c'era già. Una persona e un animale con lo stesso nome mescolerebbero i ricordi."""
        nome = self._nome(nome); c = self.chiamato(nome)
        with self.db:
            if c:
                if aspetto and not c["aspetto"]:
                    self.db.execute("update animali set aspetto=? where id=?", (str(aspetto)[:80], c["id"]))
                return c["id"]
            if self.db.execute("select 1 from legami where persona=? collate nocase union select 1 from schede where persona=? collate nocase", (nome, nome)).fetchone():
                raise ValueError("nome di una persona")
            return self.db.execute("insert into animali(nome,specie,aspetto) values(?,?,?)", (nome, str(specie or "gatto")[:20], str(aspetto or "")[:80])).lastrowid

    def cambia(self, n, d):
        a = self._c_e(n); nome = self._nome(d.get("nome", a["nome"])); altro = self.chiamato(nome)
        ore, avvisa = d.get("ore", a["ore"]), d.get("avvisa", json.loads(a["avvisa"]))
        if altro and altro["id"] != a["id"] or type(ore) is not int or not 0 <= ore <= 720 or not isinstance(avvisa, list):
            raise ValueError("animale")
        with self.db:
            self.db.execute("update animali set nome=?, aspetto=?, ore=?, avvisa=? where id=?", (nome, str(d.get("aspetto", a["aspetto"]))[:80], ore, json.dumps(avvisa), a["id"]))
            for t, c in (("fatti", "persona"), ("schede", "persona"), ("guardia", "chi")):
                if nome != a["nome"] and self.db.execute("select 1 from sqlite_master where name=?", (t,)).fetchone():
                    self.db.execute(f"update {t} set {c}=? where {c}=? collate nocase", (nome, a["nome"]))

    def togli(self, n):
        """Via l'animale, i colori e il registro. I ricordi li toglie Memoria.dimentica, col nome."""
        a = self._c_e(n)
        with self.db:
            for t in ("mantelli", "passaggi"):
                self.db.execute(f"delete from {t} where animale=?", (a["id"],))
            self.db.execute("delete from animali where id=?", (a["id"],))
        return a["nome"]

    # ---- riconoscerlo

    def esempio(self, n, colori, evento=0):
        if n != FALSO:
            self._c_e(n)
        if len(colori) != 4 * COLORI or not .5 < sum(x * x for x in struct.unpack(f"<{COLORI}f", colori)) < 1.5:          # è una radice di percentuali: i quadrati fanno 1
            raise ValueError("colori")
        with self.db:
            self.db.execute("insert into mantelli(animale,colori,evento,quando) values(?,?,?,?)", (int(n), colori, int(evento), self.adesso()))
            # se sono troppi via prima quelli presi a voce, poi il doppione più inutile: restano le luci diverse
            tutti = [(r["id"], r["evento"], struct.unpack(f"<{COLORI}f", r["colori"])) for r in self.db.execute("select * from mantelli where animale=?", (int(n),))]
            while len(tutti) > ESEMPI:
                via = max(tutti, key=lambda r: (not r[1], max(sum(x * y for x, y in zip(r[2], q[2])) for q in tutti if q is not r), -r[0]))
                tutti.remove(via); self.db.execute("delete from mantelli where id=?", (via[0],))

    def etichetta(self, evento, n):
        """«È lui» su una foto della guardia; 0 = non era un animale, e anche questo insegna. Cambiare idea si può. Con sicuro=2 si sa che ha risposto qualcuno."""
        e = self.db.execute("select * from guardia where id=? and tipo in ('gatto','falso') and suono=0 and testo not like 'ho sentito%'", (int(evento),)).fetchone()
        if not e:
            raise ValueError("evento")
        a = self._c_e(n) if n else None; prima = self.chiamato(e["chi"]) if e["chi"] else None
        impara = len(e["impronta"] or b"") == 4 * COLORI
        with self.db:
            self.db.execute("delete from mantelli where evento=?", (e["id"],))
            _, punto, resto = e["testo"].partition(". ")
            self.db.execute("update guardia set tipo=?, chi=?, sicuro=2, testo=? where id=?", ("gatto" if a else "falso", a["nome"] if a else "", (passato(a["nome"]) if a else "non era un animale") + punto + resto, e["id"]))
            if prima and (not a or a["id"] != prima["id"]):          # il passaggio era solo quella foto: non c'è mai stato
                for p in self.db.execute("select * from passaggi where animale=? and da<=? and a>=?", (prima["id"], e["quando"] + 60, e["quando"] - 60)).fetchall():
                    if not self._foto(prima["nome"], p["da"], p["a"]):
                        self.db.execute("delete from passaggi where id=?", (p["id"],))
        if impara:
            self.esempio(a["id"] if a else FALSO, e["impronta"], e["id"])
        if a:
            self.visto(a["id"], e["quando"])
        return impara

    def falsi(self):
        return [list(struct.unpack(f"<{COLORI}f", m[0])) for m in self.db.execute("select colori from mantelli where animale=? order by id", (FALSO,))]

    # ---- quando è passato

    def _foto(self, nome, da, a):
        """Le foto di un passaggio, dalla prima; ok = qualcuno ha detto che è giusta. Il minuto in più: la foto arriva un attimo dopo."""
        return [{"id": r["id"], "ok": r["sicuro"] == 2} for r in self.db.execute("select id,sicuro from guardia where chi=? collate nocase and tipo='gatto' and foto=1 and quando between ? and ? order by id", (nome, da - 60, a + 60))]

    def dubbi(self):
        """Gli ultimi gatti visti senza capire quale."""
        return [r[0] for r in self.db.execute("select id from guardia where tipo='gatto' and chi='' and foto=1 and suono=0 and testo not like 'ho sentito%' and quando>=? order by id desc limit 12", (self._oggi() - 6 * GIORNO,))]

    def togli_passaggio(self, n):
        with self.db:
            self.db.execute("delete from passaggi where id=?", (int(n),))

    def visto(self, n, quando=None):
        """Allunga il passaggio in corso, o ne comincia uno. [quando] nel passato: una foto riconosciuta dopo."""
        t = quando or self.adesso(); n = self._c_e(n)["id"]
        p = self.db.execute("select * from passaggi where animale=? and da<=? and a>=? order by a desc", (n, t + SOSTA, t - SOSTA)).fetchone()
        with self.db:
            if p:
                self.db.execute("update passaggi set da=min(da,?), a=max(a,?) where id=?", (t, t, p["id"]))
            else:
                self.db.execute("insert into passaggi(animale,da,a) values(?,?,?)", (n, t, t))

    def _oggi(self):
        g = time.localtime(self.adesso())
        return time.mktime((g.tm_year, g.tm_mon, g.tm_mday, 0, 0, 0, 0, 0, -1))

    def solito(self, n):
        """Le ore del giorno in cui passa di solito: almeno tre giorni diversi nelle ultime due settimane, al massimo tre."""
        giorni = {}
        for (da,) in self.db.execute("select da from passaggi where animale=? and da>?", (n, self.adesso() - 14 * GIORNO)):
            g = time.localtime(da); giorni.setdefault(g.tm_hour, set()).add(g.tm_yday)
        return sorted(sorted((h for h in giorni if len(giorni[h]) >= 3), key=lambda h: -len(giorni[h]))[:3])

    def lista(self, impronte=False):
        """Per la plancia; con [impronte] quello che serve al telefono."""
        if impronte:
            return [{"nome": a["nome"], "colori": [list(struct.unpack(f"<{COLORI}f", m[0])) for m in self.db.execute("select colori from mantelli where animale=? order by id", (a["id"],))]} for a in self.tutti()]
        da = self._oggi() - 6 * GIORNO; fuori = []
        for a in self.tutti():
            p = [dict(x) | {"foto": self._foto(a["nome"], x["da"], x["a"])} for x in self.db.execute("select id,da,a from passaggi where animale=? and a>=? order by da", (a["id"], da))]
            foto = self.db.execute("select id from guardia where chi=? collate nocase and tipo='gatto' and foto=1 order by id desc limit 1", (a["nome"],)).fetchone()
            scheda = self.db.execute("select testo from schede where persona=? collate nocase", (a["nome"],)).fetchone()
            fuori.append({k: a[k] for k in ("id", "nome", "specie", "aspetto", "ore")} | {"avvisa": json.loads(a["avvisa"]), "passaggi": p, "solito": self.solito(a["id"]), "foto": foto and foto[0], "scheda": scheda[0] if scheda else "",
                "esempi": self.db.execute("select count(*) from mantelli where animale=?", (a["id"],)).fetchone()[0], "ultimo": self.db.execute("select max(a) from passaggi where animale=?", (a["id"],)).fetchone()[0] or 0})
        return fuori

    def assenti(self):
        """Chi non si vede da più ore del suo limite: una volta sola, finché non torna. Se il bot in quel tempo non ha visto proprio niente era spento, e non vuol dire nulla."""
        ora = self.adesso(); fuori = []
        for a in self.tutti():
            u = self.db.execute("select max(a) from passaggi where animale=?", (a["id"],)).fetchone()[0]
            if not a["ore"] or not u or ora - u < a["ore"] * 3600 or a["avvisato"] > u or not self.db.execute("select 1 from guardia where foto=1 and quando>?", (ora - a["ore"] * 1800,)).fetchone():
                continue
            with self.db:
                self.db.execute("update animali set avvisato=? where id=?", (ora, a["id"]))
            fuori.append({"nome": a["nome"], "avvisa": json.loads(a["avvisa"]), "ore": int((ora - u) // 3600)})
        return fuori

    # ---- parlarne

    def nomina(self, testo):
        parole = re.findall(r"[^\W\d_]+", testo)
        return [a for a in self.tutti() if re.search(rf"\b{re.escape(a['nome'])}\b", testo, re.I) or any(simile(p, a["nome"]) for p in parole)]

    def chi_sono(self):
        return "in casa vivono anche " + " e ".join(f"{a['nome']} ({a['specie']}{', ' + a['aspetto'] if a['aspetto'] else ''})" for a in self.tutti())

    def stato(self, a):
        """Quello che il bot sa di dov'è: solo quando gli è passato davanti."""
        oggi = self._oggi(); ora = lambda t: time.strftime("%H:%M", time.localtime(t))
        u = self.db.execute("select max(a) from passaggi where animale=?", (a["id"],)).fetchone()[0]
        if not u:
            return f"{a['nome']}: dalla tua mensola non l'hai ancora mai riconosciuto"
        if self.adesso() - u < 120:
            quando = "adesso"
        else:
            g = round((oggi - time.mktime(time.strptime(time.strftime("%Y%m%d", time.localtime(u)), "%Y%m%d"))) / GIORNO)
            quando = ("oggi" if g == 0 else "ieri" if g == 1 else f"{g} giorni fa") + f" alle {ora(u)}"
        n = self.db.execute("select count(*) from passaggi where animale=? and a>=?", (a["id"], oggi)).fetchone()[0]; s = self.solito(a["id"])
        return f"{a['nome']}: ultimo passaggio {quando}, oggi {n} {'volta' if n == 1 else 'volte'}" + (", di solito passa verso le " + " e le ".join(map(str, s)) if s else "")
