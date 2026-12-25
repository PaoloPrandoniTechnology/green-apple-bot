# Capire in che stanza è, e accendersi la luce per vedere

Analisi del 25/12/2026, chiesta dal proprietario. **È un progetto: non c'è ancora niente di costruito.**

## Risposta breve

Sì, può capirlo, e l'indizio migliore non è la telecamera: è la **luce**. Home Assistant sa in che stanza sta ogni lampada e il bot misura la luce. Se si accende la lampada della cucina e lui la vede, è in cucina.

Misurato per caso durante una prova, con un cronometro vero:

| Ora | Che cosa succede | Sensore del bot |
|---|---|---|
| 16:37:28,9 | luci spente | 4-12 lux |
| 16:37:29,1 | si accendono due luci del soggiorno | **28 lux dopo 0,35 s** |
| 16:37:31,5 | si spengono | 4 lux subito dopo |

È una prova sola, in una stanza: mancano le altre stanze, il giorno e le porte aperte.

## Gli indizi, dal più utile

| Indizio | Utile? | Perché |
|---|---|---|
| **Lampade + sensore di luce** | molto | funziona già con quello che c'è, non esce niente di casa. Di giorno si vede poco |
| **Glielo dice qualcuno** («sei in cucina») | molto | è sicuro, e insegna gli altri indizi |
| **Telecamera** | buono | mobili e finestre cambiano poco. Va insegnata una volta per posto; al buio non serve. Vede solo quello che ha davanti |
| **Eco della stanza** | da provare | ogni stanza suona diversa. Studi con un telefono: 95% dei posti ritrovati in un grande spazio pubblico, 81% fra 61 punti di un laboratorio. Il filtro dell'eco del bot misura già qualcosa di simile |
| **Wi-Fi** | debole | con un solo router in una casa piccola le stanze si somigliano. Per l'elenco delle reti Android chiede il permesso di posizione |
| **Bluetooth** | solo comprando qualcosa | servono oggetti fissi che trasmettono, uno per stanza (pochi euro l'uno). In casa non ce n'è, e sul telefono è spento |
| **Bussola** | poco | dice da che parte è girato, non dov'è; vicino a metallo e altoparlanti sbaglia |
| **Barometro** | no | distingue i piani, non le stanze |
| **Accelerometro** | indispensabile | non dice dove, ma **quando** ricominciare: si accorge già di essere sollevato |

## La planimetria 3D

Utile, ma non per confrontarla con quello che vede: è un disegno, senza i mobili e i colori veri, e il confronto con una foto sbaglierebbe spesso. Vale molto di più quello che ha dentro: **la posizione di ogni lampada, stanza per
stanza, in metri**. In uno spazio unico (soggiorno con cucina) dice anche da che parte è, da quale lampada lo illumina di più. E può mostrare il bot nel punto dov'è.

## Che cosa ha già e che cosa manca

- **Visione**: movimento, visi, gatti e 80 oggetti nel telefono; una foto a Claude se è permesso. Manca un ricordo dell'aspetto del posto.
- **Memoria**: persone, animali, eventi, suoni, canzoni. Non ha un'idea di «dove sono».
- **Luce**: conosce i lux e sa di vederci male sotto 3, ma non fa niente per rimediare.

## Come si può costruire

1. **Sa dov'è.** Ogni volta che una lampada cambia stato e entro un secondo cambia anche la luce che vede, quella stanza prende un voto. Bastano due voti concordi. Se lo spostano ricomincia da «non lo so». «Sei in cucina» vale subito.
   In plancia: la stanza, e il modo di correggerla. Se non è sicuro dice «credo».
2. **Si accende la luce.** Quando gli si chiede di guardare qualcosa e c'è poca luce, accende la lampada della sua stanza, aspetta un secondo, guarda, e **la rispegne se l'aveva accesa lui**.
   Mai negli orari di silenzio, mai da solo per curiosità, mai se non sa dov'è. Un interruttore in plancia per toglierlo. Con la guardia solo se in casa non c'è nessuno, e solo se il proprietario lo vuole.
3. **Riconosce i posti.** Quando sa dov'è, si tiene un'impronta della vista (numeri, nel telefono, mai una foto). Spostato, la confronta. Eco e Wi-Fi si aggiungono solo se le misure dicono che servono.

Il punto 1 si prova in ogni stanza, di sera e di giorno, prima di passare al 2.

## Fonti

- [Deep Room Recognition Using Inaudible Echos](https://arxiv.org/pdf/1809.00531.pdf) e [Infrastructure-Free Smartphone Indoor Localization Using Room Acoustic Responses](https://ntu.edu.sg/scale/research-capabilities/research-highlights/infrastructure-free-smartphone-indoor-localization-using-room-acoustic-responses) (letti nei riassunti).
- Sensori elencati dal telefono (`dumpsys sensorservice`), luce e orari delle lampade dal telefono e da Home Assistant.
