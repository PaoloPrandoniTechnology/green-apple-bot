"""Da YAMNet di Google (TFLite, Apache 2.0) a un ONNX che OpenCV sa leggere: entrano 15600 campioni a 16 kHz (da -1 a 1), escono 521 punteggi.
Lo spettro si calcola dentro il modello, con una convoluzione al posto della trasformata di Fourier: così l'app non ha niente da imparare.
Serve solo numpy e onnx:  python converti-suoni.py yamnet.tflite suoni.onnx"""
import struct, sys
import numpy as np, onnx
from onnx import TensorProto, helper, numpy_helper


class Tab:
    """Quel poco di FlatBuffers che serve per leggere un file TFLite."""
    def __init__(s, b, p): s.b, s.p = b, p
    def off(s, i):
        v = s.p - struct.unpack_from("<i", s.b, s.p)[0]
        return struct.unpack_from("<H", s.b, v + 4 + 2 * i)[0] if 4 + 2 * i < struct.unpack_from("<H", s.b, v)[0] else 0
    def num(s, i, f, d=0): o = s.off(i); return struct.unpack_from("<" + f, s.b, s.p + o)[0] if o else d
    def ind(s, q): return q + struct.unpack_from("<I", s.b, q)[0]
    def tab(s, i): o = s.off(i); return Tab(s.b, s.ind(s.p + o)) if o else None
    def vec(s, i, dt):
        o = s.off(i)
        if not o: return np.array([], dt)
        q = s.ind(s.p + o); return np.frombuffer(s.b, dt, struct.unpack_from("<I", s.b, q)[0], q + 4)
    def tabs(s, i):
        o = s.off(i)
        if not o: return []
        q = s.ind(s.p + o); return [Tab(s.b, s.ind(q + 4 + 4 * k)) for k in range(struct.unpack_from("<I", s.b, q)[0])]


b = open(sys.argv[1], "rb").read(); m = Tab(b, struct.unpack_from("<I", b, 0)[0])
codici = [max(c.num(0, "b"), c.num(3, "i")) for c in m.tabs(1)]; g = m.tabs(2)[0]; dati = m.tabs(4); tensori = g.tabs(0)
def forma(i): return tensori[i].vec(0, np.int32).tolist()
def scala(i): q = tensori[i].tab(4); return q.vec(2, np.float32), q.vec(3, np.int64), q.num(6, "i")
def numeri(i):
    """Il contenuto vero di un tensore: i pesi sono a 8 bit, qui tornano decimali."""
    t = tensori[i]; tipo = t.num(1, "b"); x = dati[t.num(2, "I")].vec(0, np.uint8).tobytes()
    x = np.frombuffer(x, {0: np.float32, 2: np.int32, 9: np.int8}[tipo]).reshape(forma(i))
    if tipo == 0 or not t.tab(4) or not len(scala(i)[0]): return x
    s, z, d = scala(i)
    if len(s) > 1: s, z = (a.reshape([-1 if k == d else 1 for k in range(x.ndim)]) for a in (s, z))
    return ((x.astype(np.float64) - z) * s).astype(np.float32)

nodi, pesi, conta = [], [], [0]
def peso(x): conta[0] += 1; n = f"p{conta[0]}"; pesi.append(numpy_helper.from_array(np.asarray(x), n)); return n
def nodo(op, *entra, **a): conta[0] += 1; n = f"n{conta[0]}"; nodi.append(helper.make_node(op, list(entra), [n], **a)); return n

ops = [(codici[o.num(0, "I")], o.vec(1, np.int32).tolist(), o.vec(2, np.int32).tolist(), o.tab(4)) for o in g.tabs(3)]
finestra = numeri(next(a[1] for c, a, _, _ in ops if c == 18)).astype(np.float64)          # Hann, 400 campioni
mel = next(a for c, a, _, _ in ops if c == 9)
k = np.arange(257)[:, None] * np.arange(400)[None] * 2 * np.pi / 512
onda = np.concatenate([np.cos(k), np.sin(k)]) * finestra
x = nodo("Conv", "suono", peso(onda[:, None, None].astype(np.float32)), kernel_shape=[1, 400], strides=[1, 160])          # 1, 514, 1, 96
q = nodo("Mul", x, x)
somma = np.concatenate([np.eye(257), np.eye(257)], 1).astype(np.float32)
x = nodo("Sqrt", nodo("Add", nodo("Conv", q, peso(somma[:, :, None, None]), kernel_shape=[1, 1]), peso(np.full((1, 1, 1, 1), 1e-12, np.float32))))
x = nodo("Log", nodo("Conv", x, peso(numeri(mel[1])[:, :, None, None]), peso(numeri(mel[2]).astype(np.float32).ravel()), kernel_shape=[1, 1]))          # 1, 64, 1, 96
x = nodo("Transpose", x, perm=[0, 2, 3, 1])          # 1, 1, tempi, frequenze
lato = (96, 64)
for c, a, u, o in ops:
    if c not in (3, 4): continue
    w = numeri(a[1]); passo = o.num(1, "i", 1); gruppi = 1
    if c == 4: w, gruppi = w.transpose(3, 0, 1, 2), w.shape[3]          # 1,h,w,c -> c,1,h,w
    else: w = w.transpose(0, 3, 1, 2)
    kh = w.shape[2]; bias = numeri(a[2]).astype(np.float32).ravel()
    pad = [max((-(-l // passo) - 1) * passo + kh - l, 0) for l in lato]
    if any(p % 2 for p in pad): x = nodo("Pad", x, peso(np.array([0, 0, pad[0] // 2, pad[1] // 2, 0, 0, pad[0] - pad[0] // 2, pad[1] - pad[1] // 2], np.int64)), mode="constant"); pad = [0, 0]
    x = nodo("Conv", x, peso(w.astype(np.float32).copy()), peso(bias), kernel_shape=[kh, kh], strides=[passo, passo], pads=[pad[0] // 2, pad[1] // 2] * 2, group=gruppi)
    s, z, _ = scala(u[0]); tetto = float((127 - z[0]) * s[0])          # l'attivazione è chiusa dentro la scala a 8 bit
    x = nodo("Clip", x, peso(np.array(0, np.float32)), peso(np.array(tetto, np.float32)))
    lato = tuple(-(-l // passo) for l in lato)
fine = [a for c, a, _, _ in ops if c == 9][-1]
x = nodo("Flatten", nodo("GlobalAveragePool", x), axis=1)
x = nodo("Gemm", x, peso(numeri(fine[1]).copy()), peso(numeri(fine[2]).astype(np.float32).ravel()), transB=1)
nodi.append(helper.make_node("Sigmoid", [x], ["voti"]))
grafo = helper.make_graph(nodi, "yamnet", [helper.make_tensor_value_info("suono", TensorProto.FLOAT, [1, 1, 1, 15600])], [helper.make_tensor_value_info("voti", TensorProto.FLOAT, [1, 521])], pesi)
mod = helper.make_model(grafo, opset_imports=[helper.make_opsetid("", 13)]); mod.ir_version = 7
onnx.checker.check_model(mod, full_check=True); onnx.save(mod, sys.argv[2]); print("pronto:", sys.argv[2])
