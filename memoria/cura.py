"""Guarda o rimette a posto il carattere. Sul computer della memoria:
runuser -u memoria -- python3 /opt/memoria/cura.py [stato | nasci | torna AAAA-MM-GG]"""
import os, sys, time
from memoria import Memoria

c = Memoria(os.path.join(os.environ.get("MEMORIA", "/opt/memoria/dati"), "memoria.db")).carattere
cosa = sys.argv[1] if len(sys.argv) > 1 else "stato"
if cosa == "nasci":
    c.nasci()
elif cosa == "torna":
    c.torna(time.mktime(time.strptime(sys.argv[2], "%Y-%m-%d")))
elif cosa != "stato":
    sys.exit(__doc__)
print(f"giorno {int(c.mesi() * 30.4)}, umore {c.umore()[0]:+.2f}, legami {[round(r[0]) for r in c.db.execute('select confidenza from legami')]}")
for n, v, da in c.db.execute("select * from tratti"):
    print(f"{n:12} {v:5.1f}  ({v - da:+.1f} dalla nascita)")
