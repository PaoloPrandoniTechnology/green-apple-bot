"""I suoni che il bot riconosce: quelli che sa da solo e quelli insegnati in plancia. Ogni conferma è un esempio in più, ogni correzione un esempio di che cosa NON è:
così diventa sempre più preciso. Il confronto lo fa il telefono (Campioni.kt); qui stanno esempi e reazioni. Mai voci: il telefono non le manda."""
import base64, json, os, time

IMPRONTA = 62 * 117          # due secondi, 117 note: vedi Note in Campioni.kt
GIUSTI, SBAGLIATI = 12, 20          # esempi tenuti per suono
SCHEMA = """create table if not exists suoni(id integer primary key autoincrement, tipo text default '', nome text, reazione text default '{}', volte integer default 0, ultimo real default 0);
create table if not exists esempi(id integer primary key autoincrement, suono integer, giusto integer, impronta blob, simile real default 0, audio integer default 0, evento integer default 0, quando real);
create index if not exists esempi_suono on esempi(suono);"""
SA_GIA = {"vetro": "Vetro che si rompe", "allarme": "Sirena o allarme", "insiste": "Segnale che non smette", "segnale": "Sveglia o segnale acustico", "campanello": "Campanello", "telefono": "Telefono che squilla",
          "porta": "Porta, o qualcuno che bussa", "colpo": "Colpo forte", "urlo": "Urlo", "pianto": "Pianto", "gatto_voce": "Gatto che miagola", "cane": "Cane che abbaia"}


class Suoni:
    def __init__(self, db, cartella, eventi, adesso=time.time):
        self.db, self.cartella, self.eventi, self.adesso = db, cartella, eventi, adesso
        db.executescript(SCHEMA)
        os.makedirs(cartella, exist_ok=True)
        with db:
            for tipo, nome in SA_GIA.items():
                if not db.execute("select 1 from suoni where tipo=?", (tipo,)).fetchone():
                    db.execute("insert into suoni(tipo,nome) values(?,?)", (tipo, nome))

    def _wav(self, n):
        return os.path.join(self.cartella, f"{int(n)}.wav")

    def _c_e(self, n):
        r = self.db.execute("select * from suoni where id=?", (int(n),)).fetchone()
        if not r:
            raise ValueError("suono")
        return r

    @staticmethod
    def _nome(x):
        x = " ".join(str(x).split())[:40]
        if not x:
            raise ValueError("nome")
        return x

    def lista(self, impronte=False):
        esempi = {}
        for e in self.db.execute("select * from esempi order by id"):
            d = {k: e[k] for k in ("id", "giusto", "simile", "audio", "quando")}
            if impronte:
                d = {"giusto": e["giusto"], "impronta": base64.b64encode(e["impronta"]).decode()}
            esempi.setdefault(e["suono"], []).append(d)
        return {"suoni": [dict(r) | {"reazione": json.loads(r["reazione"]), "esempi": esempi.get(r["id"], [])} for r in self.db.execute("select * from suoni order by tipo!='', nome collate nocase")]}

    def nuovo(self, nome):
        nome = self._nome(nome)
        if self.db.execute("select 1 from suoni where nome=? collate nocase", (nome,)).fetchone():
            raise ValueError("nome")
        with self.db:
            return self.db.execute("insert into suoni(nome) values(?)", (nome,)).lastrowid

    def cambia(self, n, nome=None, reazione=None, frase=None):
        """[frase] da sola, detta a voce, si aggiunge: le altre reazioni scelte in plancia restano."""
        r = self._c_e(n)
        if frase is not None:
            reazione = json.loads(r["reazione"]) | {"frase": " ".join(str(frase).split())[:200]}
        with self.db:
            if nome is not None:
                self.db.execute("update suoni set nome=? where id=?", (self._nome(nome), n))
            if reazione is not None:
                if not isinstance(reazione, dict):
                    raise ValueError("reazione")
                self.db.execute("update suoni set reazione=? where id=?", (json.dumps(reazione, ensure_ascii=False)[:2000], n))

    def togli(self, n):
        """Uno insegnato sparisce; di uno che sa da solo si dimenticano solo le correzioni."""
        r = self._c_e(n)
        self._via(self.db.execute("select id from esempi where suono=?", (n,)).fetchall())
        if not r["tipo"]:
            with self.db:
                self.db.execute("delete from suoni where id=?", (n,))
                self.db.execute("update guardia set suono=0 where suono=?", (n,))

    def _via(self, righe):
        for r in righe:
            try:
                os.remove(self._wav(r["id"]))
            except FileNotFoundError:
                pass
            with self.db:
                self.db.execute("delete from esempi where id=?", (r["id"],))

    def togli_esempio(self, n):
        self._via(self.db.execute("select id from esempi where id=?", (int(n),)).fetchall())

    def esempio(self, suono, impronta, giusto=True, audio=None, simile=0, evento=0):
        self._c_e(suono)
        if len(impronta) != IMPRONTA or not any(impronta) or audio and not audio.startswith(b"RIFF"):
            raise ValueError("impronta")
        with self.db:
            n = self.db.execute("insert into esempi(suono,giusto,impronta,simile,audio,evento,quando) values(?,?,?,?,?,?,?)",
                                (int(suono), int(giusto), impronta, float(simile), bool(audio), int(evento), self.adesso())).lastrowid
        if audio:
            with open(self._wav(n), "wb") as f:
                f.write(audio)
        # i primi tre, registrati apposta, restano; poi contano i più recenti
        tutti = self.db.execute("select id from esempi where suono=? and giusto=? order by id", (int(suono), int(giusto))).fetchall()
        fermi, tetto = (3, GIUSTI) if giusto else (0, SBAGLIATI)
        self._via(tutti[fermi:max(fermi, len(tutti) - tetto + fermi)])
        return n

    def audio(self, n):
        try:
            with open(self._wav(n), "rb") as f:
                return "audio/wav", f.read()
        except FileNotFoundError:
            return None

    def sentito(self, n):
        with self.db:
            self.db.execute("update suoni set volte=volte+1, ultimo=? where id=?", (self.adesso(), int(n)))

    def etichetta(self, evento, suono):
        """«Era questo» o, con 0, «non era nessuno di questi». Cambiare idea si può: gli esempi di prima si tolgono."""
        e = self.db.execute("select * from guardia where id=?", (int(evento),)).fetchone()
        if not e:
            raise ValueError("evento")
        giusto = self._c_e(suono) if suono else None
        self._via(self.db.execute("select id from esempi where evento=?", (e["id"],)).fetchall())
        prima = e["credeva"] or e["suono"]          # che cosa aveva capito il telefono, anche se poi è già stato corretto
        impara = bool(e["impronta"])
        if impara:
            audio = self.eventi.file(e["id"], "audio")
            if giusto:
                self.esempio(giusto["id"], e["impronta"], True, audio and audio[1], 0, e["id"])
            if prima and prima != suono and self.db.execute("select 1 from suoni where id=?", (prima,)).fetchone():
                self.esempio(prima, e["impronta"], False, None, 0, e["id"])
        testo = f"ho sentito: {giusto['nome']}" if giusto else "un rumore qualunque"
        with self.db:
            self.db.execute("update guardia set suono=?, credeva=?, sicuro=1, tipo=?, testo=? where id=?", (int(suono), prima, (giusto["tipo"] or "suono") if giusto else "rumore", testo, e["id"]))
        return impara
