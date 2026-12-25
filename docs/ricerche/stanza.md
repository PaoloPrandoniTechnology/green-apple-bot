# Capire in che stanza è, e accendersi la luce per vedere

Analisi del 25/12/2026, chiesta dal proprietario. **Costruito nella versione 1.20**: sotto, l'analisi di partenza e poi [com'è fatto e le misure](#comè-fatto).

Fa parte della sua [consapevolezza](consapevolezza.md).

## Risposta breve

Sì, può capirlo, e l'indizio migliore non è la telecamera: è la **luce**. Home Assistant sa in che stanza sta ogni lampada e il bot misura la luce. Se si accende la lampada della cucina e lui la vede, è in cucina.

Misurato per caso durante una prova, con un cronometro vero:

| Ora | Che cosa succede | Sensore del bot |
|---|---|---|
| 16:37:28,9 | luci spente | 4-12 lux |
| 16:37:29,1 | si accendono due luci del soggiorno | **28 lux dopo 0,35 s** |
| 16:37:31,5 | si spengono | 4 lux subito dopo |

È la prova che ha fatto nascere l'idea.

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

## Com'è fatto

`Dove.kt` nell'app, provato da `DoveTest.kt`.

1. **Le lampade.** Quando una lampada cambia stato, confronta la luce di prima e di dopo. Se il salto è di almeno 3 lux e del 15%, la sua stanza prende un voto: con uno «crede», con due concordi «sa».
   Due stanze che cambiano insieme non contano, e neanche la poca luce che passa da una porta.
2. **Glielo dicono.** «Sei in cucina, sulla mensola», a voce o dalla plancia: vale subito, e più di due lampade.
3. **Lo riconosce guardando.** Quando sa dov'è si tiene un'impronta di quello che vede: da che parte vanno i bordi in 48 zone dell'immagine, 384 numeri. Resta nel telefono, e da quei numeri la stanza non si può ridisegnare.
   La vista da sola gli fa dire «credo»: due stanze possono somigliarsi.
4. **Se lo spostano** se ne accorge dall'accelerometro, o perché una lampada che lo illuminava non arriva più. Non azzera niente: ricorda dov'era e riparte dagli indizi. I posti imparati restano.

**La luce per guardare.** Se gli si chiede di guardare qualcosa e ci sono meno di 12 lux, accende la lampada della sua stanza che lo illumina di più, guarda e la rispegne.
Solo se è **sicuro** di dov'è, mai negli orari di silenzio, solo lampade con l'etichetta «Luce bot», e mai se la lampada è già accesa. Se intanto qualcuno la tocca, la lascia com'è. C'è un interruttore in plancia.

## Le misure

| Prova, sul telefono vero | Risultato |
|---|---|
| Seconda lampada accesa nella stessa stanza | da 20 a 24 lux: la prima soglia (40% in più) non la vedeva, ora basta il 15% |
| Lampada spenta, poi riaccesa | 20 → 0 lux «crede», 0 → 20 lux «sa» |
| Guardare una mela al buio | da 0 lux: lampada accesa, mela descritta, lampada rispenta |
| Il posto vero, dopo averlo spostato e rimesso | somiglianza 0,92 e 0,84 |
| Lo stesso posto con luce diversa | mediana 0,84; il 5% peggiore 0,54 |
| 37 immagini di altre scene contro il posto vero | al massimo 0,22 |
| Girato di poco (2 punti su 80) e di più (6 su 80) | 0,89 e 0,57 |

La soglia per riconoscere un posto è 0,6. Se lo si gira molto non lo riconosce, e lo reimpara la volta dopo.

**Non ancora provato:** le altre stanze vere, di giorno, con le porte aperte, e la lampada che si accende in ritardo (scritta, non riprovata). Di giorno le lampade cambiano poco la luce, quindi lì contano la vista e quello che gli si dice.

## Fonti

- [Deep Room Recognition Using Inaudible Echos](https://arxiv.org/pdf/1809.00531.pdf) e [Infrastructure-Free Smartphone Indoor Localization Using Room Acoustic Responses](https://ntu.edu.sg/scale/research-capabilities/research-highlights/infrastructure-free-smartphone-indoor-localization-using-room-acoustic-responses) (letti nei riassunti).
- Sensori elencati dal telefono (`dumpsys sensorservice`), luce e orari delle lampade dal telefono e da Home Assistant.
