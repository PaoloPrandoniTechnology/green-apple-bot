"""I controlli dell'officina: che cosa deve rifiutare. Uso: python prova.py"""
import os, sys, tempfile
os.environ["OFFICINA"] = tempfile.mkdtemp()
import officina as o
M, L = "memoria/memoria.py", o.KT + "Logica.kt"
prima = "import re\ndef f(x):\n    return x\n# cancella per sempre: dimentica\n"
no = lambda dopo, prova="assert True\n", nome=M: o.controlla("memoria", {nome: (prima, dopo)}, prova)
ok = prima.replace("return x", "return x + 1")
assert no(ok) == "", no(ok)
for male in ("import os\n" + ok, "import requests\n" + ok, ok + "open('x')\n", ok + "a = f.__class__\n", ok + "db.execute('DROP TABLE fatti')\n", ok + "u = 'https://esempio.it'\n", ok.replace("dimentica", "tieni"), ok + "def (\n", ok + "x = 1\n" * 200, prima, ok + "eval('1')\n", ok + "getattr(f, 'a')\n"):
    assert no(male) or male == prima, male[:80]
assert o.controlla("memoria", {}, "assert 1") and no(ok, "print(1)") and no(ok, "import subprocess\nassert 1") and no(ok, nome="memoria/servizio.py") and no(ok, nome="officina/officina.py") and no(ok, nome="memoria/prova.py")
k = "package x\nfun f() = 1\n"; kt = lambda d, p="import org.junit.Test\nclass NotteProvaTest { @Test fun a() { assert(true) } }\n", n=L: o.controlla("app", {n: (k, d)}, p)
assert kt(k.replace("= 1", "= 2")) == "", kt(k.replace("= 1", "= 2"))
for male in ("import java.net.URL\n", "val a = Runtime.getRuntime()\n", "val b = java.io.File(\"x\")\n", "val chiave_x = 1\n"): assert kt(k + male), male
assert kt(k.replace("= 1", "= 2"), n=o.KT + "Casa.kt") and kt(k.replace("= 1", "= 2"), "import java.io.File\nassert")
r = "TITOLO: Conta bene\nSPIEGA: Prima sbagliava.\nFILE: memoria/memoria.py\n<<<<<<< PRIMA\n    return x\n=======\n    return x + 1\n>>>>>>> DOPO\nPROVA:\n```python\nassert 1 == 1\n```"
t, s, f, p = o.capisci(r, {M: prima}); assert t == "Conta bene" and f[M][1] == ok and p == "assert 1 == 1\n", (t, f, p)
due = "FILE: a.py\n<<<<<<< PRIMA\nuno\n=======\n1\n>>>>>>> DOPO\n<<<<<<< PRIMA\ndue\n=======\n2\n>>>>>>> DOPO\nPROVA:\nassert 1"          # due pezzi sotto lo stesso file: vanno applicati tutti e due
assert o.capisci(due, {"a.py": "uno\ndue\n"})[2]["a.py"][1] == "1\n2\n"
for male in (r.replace("return x\n===", "return y\n==="), r.replace("FILE: memoria/memoria.py", "FILE: ../../etc/passwd"), r.replace(">>>>>>> DOPO", ">>>>> DOPO")):
    try: o.capisci(male, {M: prima}); assert False
    except ValueError: pass
r = {"tentati": ["Non ritrova un ricordo"] * 2, "versioni": [{"versione": "1.22.1", "stato": "in uso"}, {"versione": "1.22", "stato": "conservata"}]}
assert o.gia_tentato(r, "Non ritrova i ricordi") and not o.gia_tentato(r, "Parla troppo") and o.successiva(r) == "1.22.2"
assert o.quando("righe a caso") == 0 and o.quando("01/01 03:00:00.000 x") > 0
print("prove superate")
