# Progetto del carattere e della memoria

Scritto il 24/12/2026, per la versione 1.3. Parte da due ricerche: [il carattere umano](carattere-umano.md) e [le architetture](architetture-del-carattere.md).

## L'idea

Il carattere **non lo decide il modello linguistico**: un modello tende a tornare uguale a sé stesso dopo poche decine di frasi e a dare ragione a tutti. Lo tiene un
piccolo programma con un database, che gira in casa. Gemini riceve una riga con lo stato di adesso e la recita.

| Strato | Cambia in | Dove sta |
|---|---|---|
| Emozione | secondi, minuti | telefono: volto e sottofondo |
| Umore | ore | server: ogni fatto lo sposta, poi torna da solo verso una base serena |
| Legame, uno per persona | settimane | server: confidenza da 0 a 100 |
| Tratti | mesi | server: gentilezza, curiosità, calma, costanza, esuberanza |
| Valori | mai | istruzioni: sincerità, cura, niente sensi di colpa |

## La crescita: come un neonato

Cambia molto all'inizio e poi si stabilizza in una crescita che non si ferma mai. La distanza massima di un tratto dal punto di partenza, dopo *m* mesi, è:

`tetto(m) = 12 × (1 − e^(−m / 0,7)) + m`

| Dopo | 1 settimana | 1 mese | 3 mesi | 6 mesi | 1 anno |
|---|---|---|---|---|---|
| Punti su 100, al massimo | 4 | 10 | 15 | 18 | 24 |

Un singolo fatto non cambia un tratto: la stessa spinta deve tornare in giorni diversi, 2 nel primo mese e 3 dopo. Ogni passo ha un motivo scritto, così a «come sei cambiato?»
risponde con fatti veri. I tratti restano fra 15 e 95. Il carattere si può riportare com'era a una certa data.

Punto di partenza: gentilezza 80, curiosità 90, calma 70, costanza 70, esuberanza 45. È molto curioso perché così impara prima.

## La curiosità e la confidenza

Ha 26 argomenti che vuole scoprire, in quattro gradini. I più personali si aprono solo quando la confidenza è cresciuta.

| Confidenza | Esempi | Parlandoci ogni giorno |
|---|---|---|
| da 0 | musica, cibo, tempo libero | subito |
| da 20 | lavoro, amici, progetti | dopo circa 8 giorni |
| da 45 | famiglia, che cosa lo preoccupa | dopo circa 20 giorni |
| da 70 | paure, momenti difficili, sogni | dopo circa 40 giorni |

**Conta anche di che cosa si parla** (dal 24/12/2026): un discorso personale avvicina più in fretta di uno leggero. In punti di confidenza, dallo scambio più
leggero al più intimo: 0, 0,9, 2,7, 6,3 e 10,8 a conversazione. I giorni della tabella valgono per chi chiacchiera del più e del meno.

- Se uno preferisce non dirlo **non si offende**: umore e confidenza non calano. Per tre battute non fa domande, poi passa ad altro. Ci riprova dopo almeno 60 giorni,
  e solo se la confidenza è salita di 25 punti.
- Mai due domande di fila. Niente domande quando l'umore è basso o quando l'altro sta andando via.
- Ogni persona è un caso a sé. Se è giù per una cosa detta da uno, a un altro non dice il perché. «Dimenticami» cancella anche il legame e quello che ne è nato.

## La memoria: com'era e che cosa è cambiato

| Che cosa mancava | Adesso |
|---|---|
| Teneva poco: la domanda fatta a Gemini gli suggeriva che spesso non c'era niente da ricordare | Domanda riscritta: ogni cosa detta di sé è un ricordo separato |
| Le cose in sospeso non nascevano mai | Gliele si chiede in modo esplicito: «di che cosa domanderesti com'è andata?» |
| Quello che diceva lui veniva scartato | Un quaderno suo: gusti, opinioni, prime volte, senza nomi |
| Nessun tono | Da −2 a +2; il tono sbiadisce, più in fretta se brutto (45 giorni contro 135), il fatto resta |
| Ogni conversazione capita da sola | Di notte rilegge i ricordi nuovi e cerca le abitudini |
| Cerca per parole, non per significato | Uguale: trova 37 ricordi giusti su 39, ma su 20 frasi che non c'entrano ne tira fuori uno 9 volte. Gemini ha l'istruzione di non usarlo |

## Le prove

- **Un anno simulato**, con orologio finto. Spingendo l'esuberanza ogni giorno: 3,0 punti dopo 7 giorni, 9,6 dopo 30, 14,2 dopo 91, 17,3 dopo 182, 23,3 dopo un anno. In un anno
  misto i tratti si spostano di circa un punto e l'umore resta fra −0,41 e +0,45.
- **Otto conversazioni inventate** rilette da Gemini, sette delle quali con il giro completo di server, telefono e Gemini. La più ricca ha dato 7 ricordi separati. Nessun ricordo dai soli comandi alla casa,
  password non salvata, argomento rifiutato riconosciuto, compleanno e allergia fissati per sempre, lutto segnato come doloroso. Due sbavature: un insegnamento fuori posto (ha preso per «meno domande» il non voler sapere una
  password) e la musica segnata come argomento rifiutato per un «sono cose mie» generico. Per questo un insegnamento da solo non cambia niente: deve tornare in giorni diversi.
- **Frasi della televisione** con la nota del carattere accanto: 4 su 4 ignorate (3 col modello principale, una con la riserva).
- **Prime risposte sbagliate, e il rimedio.** Con le sole istruzioni il modello faceva una domanda anche a chi usciva di casa («Mi spiace che tu debba già uscire. Com'è il tempo fuori?») e
  subito dopo un «preferisco non dirtelo». Ora è il programma a riconoscere questi casi e a scrivere «niente domande» nella nota: riprovati, rispettati.

## Che cosa non è dimostrato

Non ho trovato studi di mesi su un robot di casa fatto così: i numeri sono un punto di partenza, da tarare vivendoci. L'anno simulato prova il motore, non quanto il carattere si senta parlando.
