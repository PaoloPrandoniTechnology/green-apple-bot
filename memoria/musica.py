"""Le canzoni sentite in casa: una riga per canzone, con la copertina accanto. L'audio non si salva mai."""
import json, os, re, subprocess, threading, time, urllib.parse, urllib.request
from eventi import piano

QUI = os.path.dirname(os.path.abspath(__file__))
PYTHON = os.environ.get("SHAZAM", "/opt/memoria/shazam/bin/python")          # lo prepara installa.sh, se si vuole la musica
RIPROVA = 35, 600          # secondi fra i due ascolti che confermano: una pubblicità o una sigla di mezzo minuto non ci arriva
STESSA = 600          # risentita entro dieci minuti è lo stesso ascolto
SCHEMA = """create table if not exists canzoni(id integer primary key autoincrement, chiave text unique, titolo text, artista text, album text default '', anno text default '',
  copertina integer default 0, volte integer default 1, prima real, ultima real);"""
CHIEDE = re.compile(r"\b(canzon\w*|music\w*|bran[oi])\b")
PASSATO = re.compile(r"\b(era|erano|sentit\w*|ascoltat\w*|prima|poco fa|oggi|ieri|stamattina|stasera|ultim\w*|suonat\w*|riconosciut\w*)\b")
una = threading.Semaphore(1)          # una alla volta: il computer è piccolo


def riconosci(wav):
    """Quello che dice Shazam, {} se non la conosce, None se non si può chiedere adesso."""
    if not wav.startswith(b"RIFF") or not os.path.exists(PYTHON) or not una.acquire(timeout=8):
        return None
    try:
        r = subprocess.run([PYTHON, os.path.join(QUI, "riconosci.py")], input=wav, capture_output=True, timeout=20)
        return json.loads(r.stdout) if r.returncode == 0 else None
    except (subprocess.TimeoutExpired, ValueError):
        return None
    finally:
        una.release()


def scarica(indirizzo):
    """La copertina, solo dai server di Apple che usa Shazam; None se non si può."""
    u = urllib.parse.urlsplit(indirizzo)
    if u.scheme != "https" or not (u.hostname or "").endswith(".mzstatic.com"):
        return None
    try:
        with urllib.request.urlopen(indirizzo, timeout=8) as r:
            b = r.read(1_000_001)
        return b if len(b) <= 1_000_000 and b.startswith((b"\xff\xd8", b"\x89PNG")) else None
    except OSError:
        return None


class Musica:
    def __init__(self, db, cartella, adesso=time.time):
        self.db, self.cartella, self.adesso = db, cartella, adesso
        self.forse = ("", 0.0)          # sentita da solo una volta, aspetta conferma
        db.executescript(SCHEMA)
        os.makedirs(cartella, exist_ok=True)

    def _file(self, n):
        return os.path.join(self.cartella, f"{int(n)}.jpg")

    def sentita(self, c, chiesta):
        """[c] viene da Shazam. Se l'hanno chiesta si segna subito; se no solo quando la stessa torna dopo un po'. Dice anche se manca la copertina."""
        ora = self.adesso(); chiave, da = self.forse
        if not chiesta:
            if c["chiave"] != chiave or ora - da > RIPROVA[1]:
                self.forse = (c["chiave"], ora)
                return {"stato": "forse"}
            if ora - da < RIPROVA[0]:
                return {"stato": "forse"}
        self.forse = (c["chiave"], ora - RIPROVA[0])          # finché suona è già confermata
        r = self.db.execute("select * from canzoni where chiave=?", (c["chiave"],)).fetchone()
        with self.db:
            if r:
                self.db.execute("update canzoni set volte=volte+?, ultima=? where id=?", (ora - r["ultima"] > STESSA, ora, r["id"]))
            n = r["id"] if r else self.db.execute("insert into canzoni(chiave,titolo,artista,album,anno,prima,ultima) values(?,?,?,?,?,?,?)",
                                                  (c["chiave"][:60], *(str(c[k])[:200] for k in ("titolo", "artista", "album", "anno")), ora, ora)).lastrowid
        return {"stato": "salvata", "id": n, "nuova": not r, "manca": not (r and r["copertina"])}

    def copertina(self, n, b):
        with open(self._file(n), "wb") as f:
            f.write(b)
        with self.db:
            self.db.execute("update canzoni set copertina=1 where id=?", (int(n),))

    def lista(self, salta=0, quante=40):
        righe = self.db.execute("select * from canzoni order by ultima desc, id desc limit ? offset ?", (quante, salta)).fetchall()
        return {"canzoni": [{k: r[k] for k in r.keys() if k != "chiave"} for r in righe], "tutte": self.db.execute("select count(*) from canzoni").fetchone()[0]}

    def file(self, n):
        try:
            with open(self._file(n), "rb") as f:
                b = f.read()
            return "image/png" if b.startswith(b"\x89PNG") else "image/jpeg", b
        except FileNotFoundError:
            return None

    def togli(self, n=None):
        """Una, o tutte se [n] manca."""
        righe = self.db.execute("select id from canzoni where ? is null or id=?", (n, n)).fetchall()
        for r in righe:
            try:
                os.remove(self._file(r["id"]))
            except FileNotFoundError:
                pass
        with self.db:
            self.db.execute("delete from canzoni where ? is null or id=?", (n, n))
        return len(righe)

    def ricordo(self, domanda):
        """Le ultime canzoni, se la domanda ne parla; se no ""."""
        d = piano(domanda)
        if not CHIEDE.search(d) or not PASSATO.search(d):
            return ""
        righe = self.lista(quante=8)["canzoni"]
        if not righe:
            return "non hai ancora riconosciuto nessuna canzone."
        return "le ultime canzoni che hai riconosciuto in casa, dalla più recente: " + "; ".join(f"{time.strftime('%d/%m alle %H:%M', time.localtime(r['ultima']))} «{r['titolo']}» di {r['artista']}" for r in righe) + "."
