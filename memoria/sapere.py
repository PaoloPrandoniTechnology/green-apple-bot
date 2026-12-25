"""Quello che il bot va a cercare fuori: internet, Wikipedia, notizie, guida TV, calcio, meteo di altri posti, parole, cambi, terremoti.
Solo fonti gratuite e senza registrazione. Restituisce testo corto da raccontare, sempre con la fonte: a rispondere ci pensa il modello.
Fuori di casa esce soltanto quello che si cerca, mai chi lo chiede. Scelta delle fonti: docs/ricerche/sapere.md"""
import gzip, html, io, json, os, re, sqlite3, threading, time, unicodedata, urllib.error, urllib.parse, urllib.request
import xml.etree.ElementTree as ET
from datetime import datetime, timedelta

CHI = {"User-Agent": "Mozilla/5.0 (compatible; assistente-domestico)"}
GUIDA = "https://epgshare01.online/epgshare01/epg_ripper_IT1.xml.gz"
NOTIZIE = {"prima pagina": "https://www.ansa.it/sito/ansait_rss.xml", **{k: f"https://www.ansa.it/sito/notizie/{k}/{k}_rss.xml" for k in "cronaca politica mondo economia sport calcio cultura tecnologia".split()},
           "rai": "https://www.rainews.it/rss/tutti"}
SDB = "https://www.thesportsdb.com/api/v1/json/123/"
# i nomi che si dicono a voce, nell'ordine del telecomando; il resto della guida si trova col suo nome
CANALI = {"Rai 1": "Rai1.it", "Rai 2": "Rai2.it", "Rai 3": "Rai3.it", "Rete 4": "Rete.4.it", "Canale 5": "Canale.5.it", "Italia 1": "Italia.1.it", "La7": "LA7.HD.it", "TV8": "TV8.HD.it", "Nove": "Nove.it",
          "20": "20.it", "Rai 4": "Rai4.it", "Iris": "Iris.it", "Rai 5": "Rai5.it", "Rai Movie": "RaiMovie.it", "Rai Premium": "RaiPremium.it", "Cielo": "cielo.it", "Twentyseven": "27.Twentyseven.it",
          "La7 Cinema": "LA7.CINEMA.it", "La5": "La.5.it", "Real Time": "Real.Time.it", "Food Network": "Food.Network.it", "Cine34": "Cine34.it", "Focus": "Focus.it", "Giallo": "Giallo.TV.it", "Top Crime": "Top.Crime.it",
          "Boing": "Boing.it", "Rai Gulp": "RaiGulp.it", "Rai Yoyo": "RaiYoyo.it", "Cartoonito": "Cartoonito.it", "Rai News 24": "RaiNews24.it", "Rai Storia": "RaiStoria.it", "Rai Sport": "RaiSport.it", "DMAX": "DMAX.it", "Italia 2": "Italia.2.it", "HGTV": "HGTV.it"}
CIELI = {0: "sereno", 1: "quasi sereno", 2: "poco nuvoloso", 3: "nuvoloso", 45: "nebbia", 48: "nebbia gelata", 51: "pioviggine", 53: "pioviggine", 55: "pioviggine", 61: "pioggia debole", 63: "pioggia", 65: "pioggia forte",
         66: "pioggia gelata", 67: "pioggia gelata", 71: "neve debole", 73: "neve", 75: "neve forte", 77: "neve", 80: "rovesci", 81: "rovesci", 82: "rovesci forti", 85: "neve", 86: "neve forte", 95: "temporale", 96: "temporale con grandine", 99: "temporale con grandine"}
GIORNI = "lunedì martedì mercoledì giovedì venerdì sabato domenica".split()
VUOTE = set("il lo la i gli le un uno una di a da in con su per tra fra e o che chi cosa come quando dove del della dei delle al alla sul sulla nel nella ultime ultima ultimi ultimo notizie notizia oggi programma film serie stasera adesso ora tv televisione".split())


def liscio(t):
    return "".join(c for c in unicodedata.normalize("NFD", str(t).lower()) if not unicodedata.combining(c))


def parole(t):
    return [p for p in re.findall(r"[a-z0-9]+", liscio(t)) if len(p) > 1 and p not in VUOTE]


def pulito(t, n=400):
    t = re.sub(r"\s+", " ", re.sub(r"<[^>]+>", " ", html.unescape(html.unescape(str(t or ""))))).strip()
    return t if len(t) <= n else t[:n].rsplit(" ", 1)[0] + "…"


class Sapere:
    def __init__(self, dati, ora=time.time, apri=urllib.request.urlopen):
        self.dati, self.ora, self.apri, self.tenute, self.un_giro = dati, ora, apri, {}, threading.Lock()

    def _prendi(self, u, corpo=None, testa=None, dura=600, attesa=6, massimo=3_000_000):
        """Una pagina, tenuta da parte per [dura] secondi: a voce si richiede spesso la stessa cosa."""
        chiave = (u, corpo)
        t = self.tenute.get(chiave)
        if t and self.ora() - t[0] < dura:
            return t[1]
        with self.apri(urllib.request.Request(u, corpo, CHI | (testa or {})), timeout=attesa) as x:
            b = x.read(massimo + 1)
        if len(b) > massimo:
            raise ValueError("troppo grande")
        if dura:
            self.tenute[chiave] = (self.ora(), b)
            while len(self.tenute) > 40:
                self.tenute.pop(next(iter(self.tenute)))
        return b

    def _json(self, u, **k):
        return json.loads(self._prendi(u, **k))

    def cerca(self, dove, cosa, quando=""):
        """{trovato, fonte}. Mai un'eccezione: se la fonte non risponde lo si dice."""
        cosa, quando = str(cosa or "").strip()[:200], str(quando or "").strip()[:40]
        fonti = {"internet": self.internet, "wikipedia": self.wikipedia, "notizie": self.notizie, "tv": self.tv, "meteo": self.meteo, "calcio": self.calcio, "dizionario": self.dizionario,
                 "cambio": self.cambio, "terremoti": self.terremoti, "accadde oggi": self.accadde}
        if dove not in fonti:
            raise ValueError("dove")
        try:
            r = fonti[dove](cosa, quando)
        except (OSError, ValueError, KeyError, TypeError, IndexError, AttributeError, ET.ParseError, sqlite3.Error) as e:          # URLError è un OSError
            print("sapere:", dove, getattr(e, "code", type(e).__name__), flush=True)          # mai che cosa si cercava
            r = None
            if dove == "internet":          # finite le ricerche gratuite: l'enciclopedia c'è sempre
                r = self.cerca("wikipedia", cosa)
                return r | {"avviso": "la ricerca su internet adesso non risponde: questo viene da Wikipedia e può non bastare"} if "trovato" in r else r
            return {"errore": "questa fonte adesso non risponde: dillo, non inventare"}
        return r or {"niente": "non ho trovato niente: dillo, non inventare"}

    # ---- fonti

    def internet(self, cosa, quando, notizie=False):
        if not cosa:
            return None
        try:
            with open(os.path.join(self.dati, "chiave-tavily")) as f:          # facoltativa: con la chiave gratuita le ricerche sono 1000 al mese garantite
                testa = {"Authorization": "Bearer " + f.read().strip()}
        except OSError:
            testa = {"X-Tavily-Access-Mode": "keyless"}
        d = {"query": cosa, "max_results": 5, "search_depth": "basic", "include_published_date": True} | ({"topic": "news", "time_range": "month"} if notizie else {"country": "italy"})
        r = self._json("https://api.tavily.com/search", corpo=json.dumps(d).encode(), testa=testa | {"Content-Type": "application/json"}, attesa=8)
        l = [f"{urllib.parse.urlsplit(x['url']).hostname.removeprefix('www.')}: {pulito(x['title'], 90)}. {pulito(x.get('content'), 500)}" + (f" (del {str(x['published_date'])[:16]})" if x.get("published_date") else "") for x in r["results"][:5]]
        return {"trovato": l, "fonte": "internet"} if l else None

    def wikipedia(self, cosa, quando):
        u = "https://it.wikipedia.org/w/api.php?" + urllib.parse.urlencode({"action": "query", "format": "json", "generator": "search", "gsrsearch": cosa, "gsrlimit": 3, "prop": "extracts", "exintro": 1, "explaintext": 1, "exlimit": 3})
        p = sorted(self._json(u, dura=86400).get("query", {}).get("pages", {}).values(), key=lambda x: x["index"])
        l = [f"{x['title']}: {pulito(x.get('extract'), 1100 if i == 0 else 250)}" for i, x in enumerate(p)]
        return {"trovato": l, "fonte": "Wikipedia"} if l else None

    def notizie(self, cosa, quando):
        c = liscio(cosa)
        scelte = [k for k in NOTIZIE if k in c]
        resto = [p for p in parole(cosa) if p not in {q for k in scelte for q in parole(k)}]
        visti, l = set(), []
        for k in list(NOTIZIE) if resto else scelte or ["prima pagina"]:
            try:
                radice = ET.fromstring(self._prendi(NOTIZIE[k], dura=900))
            except (OSError, ET.ParseError):
                continue
            for i in radice.iter("item"):
                t, s = pulito(i.findtext("title"), 160), pulito(i.findtext("description"), 220)
                punti = sum(1 for p in resto if re.search(rf"\b{re.escape(p[:-1] if len(p) > 4 else p)}", liscio(t + " " + s)))
                if t and t not in visti and (not resto or punti >= max(min(2, len(resto)), len(resto) * 2 / 3)):
                    visti.add(t); l.append((-punti, len(l), t + (". " + s if s and s != t else "")))
        l.sort()
        return {"trovato": [x[2] for x in l[:6]], "fonte": "ANSA e RaiNews"} if l else self.internet(cosa, "", True)

    def meteo(self, cosa, quando):
        g = self._json("https://geocoding-api.open-meteo.com/v1/search?" + urllib.parse.urlencode({"name": cosa, "language": "it", "count": 1}), dura=86400).get("results")
        if not g:
            return None
        g = g[0]
        m = self._json("https://api.open-meteo.com/v1/forecast?" + urllib.parse.urlencode({"latitude": g["latitude"], "longitude": g["longitude"], "timezone": "auto", "forecast_days": 7,
                       "current": "temperature_2m,weather_code", "daily": "weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum"}), dura=1800)
        d = m["daily"]; oggi = datetime.strptime(d["time"][0], "%Y-%m-%d")
        l = [f"{('oggi', 'domani')[i] if i < 2 else GIORNI[(oggi + timedelta(i)).weekday()]}: {CIELI.get(d['weather_code'][i], 'variabile')}, da {round(d['temperature_2m_min'][i])} a {round(d['temperature_2m_max'][i])} gradi, pioggia {d['precipitation_sum'][i]} mm" for i in range(len(d["time"]))]
        return {"dove": f"{g['name']}, {g.get('admin1') or g.get('country', '')}", "adesso": f"{round(m['current']['temperature_2m'])} gradi, {CIELI.get(m['current']['weather_code'], 'variabile')}", "trovato": l, "fonte": "Open-Meteo"}

    def calcio(self, cosa, quando):
        """Della Serie A la classifica in testa e la squadra chiesta con l'ultima partita e la prossima."""
        o = datetime.fromtimestamp(self.ora()); anno = o.year - (o.month < 7)
        t = self._json(f"{SDB}lookuptable.php?l=4332&s={anno}-{anno + 1}", dura=1800).get("table") or []
        l = ["Serie A, prime cinque: " + ", ".join(f"{x['strTeam']} {x['intPoints']} punti" for x in t[:5])] if t else []
        nome = " ".join(p for p in parole(cosa) if p not in {"serie", "classifica", "calcio", "partita", "risultato", "risultati", "campionato", "gioca", "giocato", "squadra", "prossima", "fatto"})
        nome = {"inter": "Inter Milan", "milan": "AC Milan", "verona": "Hellas Verona"}.get(nome, nome)
        s = [x for x in (self._json(SDB + "searchteams.php?" + urllib.parse.urlencode({"t": nome}), dura=86400).get("teams") or []) if x.get("strSport") == "Soccer"] if nome else []
        def riga(e):
            q = datetime.strptime(e["strTimestamp"][:16], "%Y-%m-%dT%H:%M") + timedelta(seconds=time.localtime(self.ora()).tm_gmtoff)
            esito = f" {e['intHomeScore']} a {e['intAwayScore']}" if e.get("intHomeScore") not in (None, "") else ""
            return f"{e['strHomeTeam']} contro {e['strAwayTeam']}{esito}, {GIORNI[q.weekday()]} {q:%d/%m alle %H:%M} ({e['strLeague']})"
        if s:
            for file, che in (("eventslast", "ultima partita"), ("eventsnext", "prossima partita")):
                e = self._json(f"{SDB}{file}.php?id={s[0]['idTeam']}", dura=900); e = (e.get("results") or e.get("events") or [])[:1]
                l += [f"{s[0]['strTeam']}, {che}: {riga(e[0])}"] if e else []
        else:
            for file, che in (("eventspastleague", "ultima partita giocata"), ("eventsnextleague", "prossima partita")):
                e = (self._json(f"{SDB}{file}.php?id=4332", dura=900).get("events") or [])[:1]
                l += [f"Serie A, {che}: {riga(e[0])}"] if e else []
        return {"trovato": l, "fonte": "TheSportsDB", "avviso": "se serve altro, come tutti i risultati della giornata, cerca su internet"} if l else None

    def dizionario(self, cosa, quando):
        u = "https://it.wiktionary.org/w/api.php?" + urllib.parse.urlencode({"action": "query", "format": "json", "titles": cosa.lower(), "prop": "extracts", "explaintext": 1})
        t = next(iter(self._json(u, dura=86400)["query"]["pages"].values())).get("extract")
        return {"trovato": [pulito(re.sub(r"=+([^=]+)=+", r"\1:", t), 900)], "fonte": "Wikizionario"} if t else self.wikipedia(cosa, "")

    def cambio(self, cosa, quando):
        sigle = {"dollar": "USD", "sterlin": "GBP", "franc": "CHF", "yen": "JPY", "yuan": "CNY", "zloty": "PLN", "coron": "SEK"}
        c = next((v for k, v in sigle.items() if k in liscio(cosa)), None) or next(iter(re.findall(r"\b[A-Z]{3}\b", cosa.replace("EUR", ""))), "USD")
        r = self._json(f"https://api.frankfurter.dev/v1/latest?base=EUR&symbols={c}", dura=3600); v = r["rates"][c]
        return {"trovato": [f"1 euro vale {v:.4g} {c}, 1 {c} vale {1 / v:.4g} euro, al {r['date']}"], "fonte": "Banca Centrale Europea"}

    def terremoti(self, cosa, quando):
        da = datetime.fromtimestamp(self.ora() - 3 * 86400).strftime("%Y-%m-%d")
        l = []
        for x in self._prendi(f"https://webservices.ingv.it/fdsnws/event/1/query?format=text&minmag=2.5&limit=6&orderby=time&starttime={da}", dura=120).decode().splitlines()[1:]:
            p = x.split("|"); q = datetime.strptime(p[1][:16], "%Y-%m-%dT%H:%M") + timedelta(seconds=time.localtime(self.ora()).tm_gmtoff)
            l.append(f"magnitudo {p[10]}, {p[12]}, {q:%d/%m alle %H:%M}, profondo {round(float(p[4]))} km")
        return {"trovato": l or ["nessuna scossa sopra 2,5 in Italia negli ultimi tre giorni"], "fonte": "INGV"}

    def accadde(self, cosa, quando):
        e = self._json(datetime.fromtimestamp(self.ora()).strftime("https://it.wikipedia.org/api/rest_v1/feed/onthisday/events/%m/%d"), dura=43200)["events"]
        return {"trovato": [f"{x['year']}: {pulito(x['text'], 200)}" for x in e[:: max(1, len(e) // 6)][:6]], "fonte": "Wikipedia"}

    # ---- guida TV

    def aggiorna_guida(self, ogni=20 * 3600):
        """Scarica la settimana di programmi e la mette in un file suo, sostituito tutto insieme. Vero se c'è una guida buona."""
        f = os.path.join(self.dati, "tv.db")
        with self.un_giro:
            if os.path.exists(f) and self.ora() - os.path.getmtime(f) < ogni:
                return True
            n = f + ".n"
            try:
                if os.path.exists(n):
                    os.remove(n)
                b = self._prendi(GUIDA, dura=0, attesa=40, massimo=8_000_000)
                db = sqlite3.connect(n); db.execute("create table p(canale text, dalle real, alle real, titolo text, testo text, genere text)")
                q = lambda s: datetime.strptime(s, "%Y%m%d%H%M%S %z").timestamp()
                quanti, radice = 0, None
                for ev, x in ET.iterparse(io.BufferedReader(_Corto(gzip.GzipFile(fileobj=io.BytesIO(b)))), ("start", "end")):
                    radice = x if radice is None else radice
                    if ev == "end" and x.tag == "programme":
                        db.execute("insert into p values(?,?,?,?,?,?)", (x.get("channel"), q(x.get("start")), q(x.get("stop")), pulito(x.findtext("title"), 120), pulito(x.findtext("desc"), 260), pulito(x.findtext("category"), 40)))
                        quanti += 1; radice.clear()
                db.execute("create index quando on p(canale, dalle)")
                # la Rai c'è due volte: una coi titoli buoni, l'altra coi generi
                for (doppio,) in db.execute("select distinct canale from p where canale like 'Rai.%..%'").fetchall():
                    vero = re.sub(r"\.HD|\.\..*|\.", "", doppio) + ".it"
                    db.execute("update p set genere=coalesce((select q.genere from p q where q.canale=? and q.dalle between p.dalle-600 and p.dalle+600 limit 1),'') where canale=?", (doppio, vero))
                    db.execute("delete from p where canale=? and exists(select 1 from p where canale=?)", (doppio, vero))
                db.commit(); db.close()
                if quanti < 500:
                    raise ValueError("guida vuota")
                os.replace(n, f)
            except (OSError, ValueError, TypeError, EOFError, ET.ParseError, sqlite3.Error) as e:
                print("guida tv:", type(e).__name__, flush=True)
            return os.path.exists(f) and self.ora() - os.path.getmtime(f) < 6 * 86400

    def tv(self, cosa, quando):
        """«stasera», «adesso», un'ora o un giorno; un canale; un titolo o un genere. Insieme o da soli."""
        if not self.aggiorna_guida():
            raise OSError
        ora = self.ora(); o = datetime.fromtimestamp(ora); t = liscio(quando + " " + cosa)
        nomi = {v: k for k, v in CANALI.items()}; tutto = re.sub(r"\W", "", t)
        db = sqlite3.connect("file:" + os.path.join(self.dati, "tv.db").replace("\\", "/") + "?mode=ro", uri=True)
        try:
            suoi = {liscio(re.sub(r"\.it$|\.HD|\.{2}.*", "", c).replace(".", " ")).strip(): c for (c,) in db.execute("select distinct canale from p") if c not in nomi}
            detti = sorted(((k, c) for k, c in list({liscio(k): c for k, c in CANALI.items()}.items()) + list(suoi.items()) if re.search(rf"\b{re.escape(k)}\b", t) or not k.isdigit() and len(k) > 3 and re.sub(r"\W", "", k) in tutto), key=lambda x: -len(x[0]))[:1]
            if detti and detti[0][0] == "20" and not re.search(r"\b(canale|sul|su) 20\b", t):
                detti = []          # «alle 20» è un'ora
            g = next((n for p, n in (("dopodomani", 2), ("domani", 1)) if p in t), None)
            if g is None:
                g = next(((i - o.weekday()) % 7 for i, n in enumerate(GIORNI) if re.search(rf"\b{liscio(n)}\b", t)), 0)
            h = re.search(r"\balle (\d{1,2})(?:[:.](\d\d))?", t); giorno = (o + timedelta(g)).replace(hour=0, minute=0, second=0, microsecond=0)
            sera = giorno + timedelta(hours=20, minutes=50), giorno + timedelta(hours=22, minutes=15)
            via = {"stasera", "sera", "domani", "dopodomani", "adesso", "ora", "oggi", "seconda", "prima", "serata", "alle", "fanno", "fa", "danno", "cosa", "canale", "guida", "programmi", "guardare", "vedere", "bello", "consigli", *map(liscio, GIORNI)} | set(re.findall(r"\w+", detti[0][0] if detti else ""))
            cerca = [p for p in parole(cosa) if p not in via and not p.isdigit()]
            genere = "film" if re.search(r"\bfilm\b", t) else None
            dove, v = ["alle > ?"], [ora]
            if detti:
                dove.append("canale = ?"); v.append(detti[0][1])
            if cerca:          # un titolo si cerca in tutta la settimana e in tutti i canali
                if g or "oggi" in t or "stasera" in t:
                    dove.append("dalle between ? and ?"); v += [giorno.timestamp(), giorno.timestamp() + 30 * 3600]
            elif re.search(r"\b(adesso|in questo momento|in onda)\b", t) or h:
                q = giorno.replace(hour=min(23, int(h[1])), minute=min(59, int(h[2] or 0))).timestamp() if h else ora
                dove.append("dalle <= ? and alle > ?"); v += [q, q]
            elif detti and not re.search(r"\bsera|stasera|serata", t):
                da = max(ora, giorno.timestamp()); dove.append("dalle < ?" if not g else "dalle >= ? and dalle < ? and alle - dalle > 1200"); v += [da + 8 * 3600] if not g else [da + 7 * 3600, da + 24 * 3600]
            else:
                dove.append("dalle between ? and ? and alle - dalle > 1500"); v += [x.timestamp() for x in sera]
            r = db.execute(f"select canale, dalle, alle, titolo, testo, genere from p where {' and '.join(dove)} order by dalle", v).fetchall()
        finally:
            db.close()
        if genere and not cerca:
            r = [x for x in r if "film" in liscio(x[5]) or "cinema" in liscio(x[5])]
        if cerca:
            m = lambda x: all(re.search(rf"\b{re.escape(p)}", liscio(x)) for p in cerca)
            r = [x for x in r if m(x[3])] or [x for x in r if m(x[3] + " " + x[4] + " " + x[5])]
        ordine = {c: i for i, c in enumerate(CANALI.values())}
        visti, l = set(), []
        for c, da, a, titolo, testo, gen in sorted(r, key=lambda x: (ordine.get(x[0], 99), x[1]) if not cerca and not detti else (x[1], ordine.get(x[0], 99))):
            if not cerca and not detti and c not in ordine or (c, titolo) in visti:
                continue
            visti.add((c, titolo)); q = datetime.fromtimestamp(da); d = (q.date() - o.date()).days
            l.append(f"{nomi.get(c) or re.sub(r'[.]it$', '', c).replace('.', ' ')}, {'' if d == 0 else 'domani ' if d == 1 else GIORNI[q.weekday()] + ' '}dalle {q:%H:%M} alle {datetime.fromtimestamp(a):%H:%M}: {titolo}" + (f" ({gen})" if gen else "") + (f". {pulito(testo, 160)}" if testo and len(l) < 12 else ""))
        return {"trovato": l[:14], "fonte": "guida TV"} if l else None


class _Corto(io.RawIOBase):
    """La guida aperta è di 14 MB: oltre 80 c'è qualcosa che non va, e questo computer ha poca memoria."""
    def __init__(self, f):
        self.f, self.resta = f, 80_000_000

    def readable(self):
        return True

    def readinto(self, b):
        x = self.f.read(min(len(b), 65536)); self.resta -= len(x)
        if self.resta < 0:
            raise ValueError("guida troppo grande")
        b[:len(x)] = x
        return len(x)
