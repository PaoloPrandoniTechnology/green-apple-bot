"""La voce naturale: chiede a Google (Chirp 3 HD) di leggere una frase. L'audio non tocca il disco, il testo non finisce in nessun registro."""
import json, os, time, urllib.error, urllib.request

GOOGLE = "https://texttospeech.googleapis.com/v1/text:synthesize"
VOCI = {"uomo": "it-IT-Chirp3-HD-Fenrir", "donna": "it-IT-Chirp3-HD-Zephyr"}
TETTO = 700_000          # caratteri al mese: Google ne regala un milione, il resto è margine


def _leggi(f):
    try:
        with open(f) as x:
            return x.read().strip()
    except OSError:
        return ""


class Voce:
    """In [dati] sta `chiave-google`, oppure `voce-indirizzo` se la chiave ce l'ha un altro computer di casa che risponde come Google."""
    def __init__(self, dati, ora=time.time, apri=urllib.request.urlopen):
        self.dati, self.ora, self.apri = dati, ora, apri
        self.conto = os.path.join(dati, "voce.json")

    def usati(self):
        try:
            c = json.loads(_leggi(self.conto))
            return c["caratteri"] if c["mese"] == time.strftime("%Y-%m", time.localtime(self.ora())) else 0
        except (ValueError, KeyError, TypeError):
            return 0

    def prenota(self, testo):
        """Vero se ci sta nel mese. Da chiamare dentro il blocco: si conta prima di chiedere, così il tetto non si supera mai."""
        n = self.usati() + len(testo.encode())          # Google conta i caratteri; i byte sono di più, quindi si sta larghi
        if n > TETTO:
            return False
        with open(self.conto + ".n", "w") as f:
            json.dump({"mese": time.strftime("%Y-%m", time.localtime(self.ora())), "caratteri": n}, f)
        os.replace(self.conto + ".n", self.conto)
        return True

    def ascolta(self, pcm):
        """Che cosa dice l'audio (16 kHz mono 16 bit), da un computer di casa: `ascolta-indirizzo` in [dati]. None se non c'è o non riesce."""
        dove = _leggi(os.path.join(self.dati, "ascolta-indirizzo"))
        if not dove:
            return None
        try:
            with self.apri(urllib.request.Request(dove, pcm, {"Content-Type": "application/octet-stream"}), timeout=12) as x:
                return str(json.loads(x.read())["testo"])
        except (OSError, ValueError, KeyError) as e:
            print("ascolta:", getattr(e, "code", type(e).__name__), flush=True)
            return None

    def audio(self, testo, chi):
        """Il WAV in base64, 24 kHz mono; None se non riesce. Fuori dal blocco."""
        dove, chiave = _leggi(os.path.join(self.dati, "voce-indirizzo")), _leggi(os.path.join(self.dati, "chiave-google"))
        if not dove and not chiave:
            return None
        corpo = {"input": {"text": testo}, "voice": {"languageCode": "it-IT", "name": VOCI[chi]}, "audioConfig": {"audioEncoding": "LINEAR16", "sampleRateHertz": 24000}}
        r = urllib.request.Request(dove or GOOGLE, json.dumps(corpo).encode(), {"Content-Type": "application/json"} | ({} if dove else {"X-Goog-Api-Key": chiave}))
        try:
            with self.apri(r, timeout=8) as x:
                return json.loads(x.read())["audioContent"]
        except (OSError, ValueError, KeyError) as e:          # URLError è un OSError
            print("voce:", getattr(e, "code", type(e).__name__), flush=True)
            return None
