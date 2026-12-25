import json
from memoria import Memoria

m = Memoria(adesso=lambda: 1.8e9)
m.scambio("Anna", "c1", "Anna beve il tè", "Va bene.")
m.esito("c1", 1, json.dumps({"nuovi": [{"testo": "Anna beve il tè", "importanza": 5}]}), "Anna")

nota = m.ricorda("Anna", "ti ricordi del tè?", "c2")
assert "Anna beve il tè" in nota, nota

# il pronome «te» non deve richiamare il ricordo
nota = m.ricorda("Anna", "tocca a te", "c3")
assert "Anna beve il tè" not in nota, nota
