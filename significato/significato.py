"""Trova i testi più vicini per significato a una domanda, con un modello piccolo che gira in casa (bekko-embedding-v1-a8m, licenza MIT).
POST / {domande: [..], testi: [..], minimo: 0.5} -> {vicini: [[[numero del testo, somiglianza], ..], ..]}. Risponde solo a CHI; non scrive niente, né su disco né nei registri.
In memoria restano solo i testi dell'ultima richiesta: quello che la memoria dimentica sparisce anche da qui."""
import json, os, threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import numpy as np, onnxruntime as ort
from tokenizers import Tokenizer

QUI = os.path.dirname(os.path.abspath(__file__))
CHI = os.environ["CHI"]
parole = Tokenizer.from_file(os.path.join(QUI, "tokenizer.json")); parole.enable_truncation(256)
o = ort.SessionOptions(); o.intra_op_num_threads = 2
modello = ort.InferenceSession(os.path.join(QUI, "model.onnx"), o, providers=["CPUExecutionProvider"])
blocco, tenuti = threading.Lock(), {}


def vettore(testo):
    i = np.array([parole.encode(testo).ids])
    v = modello.run(None, {"input_ids": i, "attention_mask": np.ones_like(i)})[0][0].mean(0)
    return v / np.linalg.norm(v)


def vicini(domande, testi, minimo):
    global tenuti
    with blocco:
        tenuti = {t: tenuti[t] if t in tenuti else vettore(t) for t in testi}
        d = np.array([vettore(x) for x in domande])
    if not testi or not domande:
        return [[] for _ in domande]
    p = d @ np.array([tenuti[t] for t in testi]).T
    return [[[int(i), round(float(r[i]), 3)] for i in np.argsort(-r)[:60] if r[i] >= minimo] for r in p]


class Servizio(BaseHTTPRequestHandler):
    timeout = 20

    def do_POST(self):
        lunga = self.headers.get("Content-Length") or "0"
        if self.client_address[0] != CHI or not lunga.isdecimal() or int(lunga) > 5_000_000:
            return self.manda(403, {})
        try:
            d = json.loads(self.rfile.read(int(lunga)))
            if not all(isinstance(x, str) for k in ("domande", "testi") for x in d[k]):
                raise ValueError
            self.manda(200, {"vicini": vicini(d["domande"], d["testi"], float(d["minimo"]))})
        except (ValueError, KeyError, TypeError):
            self.manda(400, {})

    def manda(self, codice, d):
        b = json.dumps(d).encode()
        self.send_response(codice); self.send_header("Content-Length", str(len(b))); self.end_headers(); self.wfile.write(b)

    def log_message(self, *a):
        pass


if __name__ == "__main__":
    ThreadingHTTPServer(("", 8100), Servizio).serve_forever()
