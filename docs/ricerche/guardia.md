# La guardia: ricordare che cosa succede quando non c'è nessuno a parlare

Ricerca e progetto della versione 1.5 (24/12/2026). La richiesta: a riposo il robot sorveglia di continuo con telecamera e microfono, tiene un ricordo di ogni
fatto importante con la foto o il rumore, e dalla plancia si può vedere e ascoltare in diretta.

## Le scelte

| Domanda | Scelta | Perché |
|---|---|---|
| Registrare sempre? | No: solo fatti, uno per riga, con una foto o sei secondi di rumore | un filmato continuo non lo guarda nessuno, riempie i dischi e controlla chi vive in casa |
| E le voci? | Mai salvate. Se nel rumore si sente una voce l'audio si butta e resta scritto solo «c'erano anche voci» | registrare le conversazioni altrui in casa è vietato (art. 615-bis del codice penale) e comunque sgradevole |
| Dove si decide? | Tutto nel telefono: movimento, persone, gatti, oggetti e rumori | non esce niente finché non succede qualcosa |
| Dove stanno gli eventi? | Nel server della memoria, in una tabella loro | non vanno nel database di Home Assistant e non si mescolano ai ricordi delle persone |
| Chi li vede? | Solo gli adulti di casa, cioè gli utenti collegati a una «persona» in Home Assistant. Gli altri ricevono un rifiuto anche chiedendo a mano | chi può essere ripreso deve poter vedere e cancellare |
| Chi è in casa lo sa? | Sempre: sul volto c'è scritto «guardia», e «IN DIRETTA» in rosso quando qualcuno guarda. A schermo spento non fa la guardia | niente sorveglianza di nascosto |
| La diretta si registra? | No. Resta solo l'evento con il nome di chi l'ha aperta. Si chiude da sola dopo mezz'ora | |

## Quanto conta un evento

| Livello | Esempi | Quanto resta |
|---|---|---|
| ☆ poco importante | persona conosciuta, gatto, campanello, oggetto comparso, voci | 30 giorni |
| ⯪ medio | sconosciuto, colpo forte, pianto, diretta aperta | un anno |
| ★ importante | vetro che si rompe, allarme, urlo | per sempre |

Se in casa non c'è nessuno, lo stesso fatto sale di un livello (non i gatti e le persone conosciute). Il livello si cambia dalla plancia toccando la stella. Oltre 2 GB si buttano i più
vecchi fra i poco importanti, poi fra i medi; gli importanti mai.

**Un fatto è un evento solo.** Chi resta nella stanza non diventa un evento ogni due secondi: la stessa persona o lo stesso gatto si segnano di nuovo dopo 10 minuti di
assenza, lo stesso rumore dopo 5, le voci dopo 30. Una persona va vista due volte di fila, e prima di scrivere «qualcuno» si aspettano 8 secondi per riconoscerla.

## Riconoscere i rumori

Si usa **YAMNet** di Google: 521 tipi di suono, imparati dai video di AudioSet. È piccolo (4 MB) e con licenza Apache 2.0. È in formato TFLite, che avrebbe richiesto
una libreria in più nell'app: [`converti-suoni.py`](../../strumenti/converti-suoni.py) lo trasforma in ONNX, che OpenCV (già presente) sa leggere.

Banco di prova sul Note 8, 33 registrazioni di ESC-50 e voci sintetiche, usate solo per misurare e poi cancellate:

| Suono | Risultato |
|---|---|
| Gatti che miagolano | 4 su 4 |
| Allarmi e sirene | 6 su 6 (nella 1.6, su un banco più grande: 12 su 14) |
| Cani che abbaiano | 3 su 3 |
| Bussare | 3 su 3 |
| Vetri che si rompono | **2 su 4** |
| Pianti | 1 su 3 |
| Parlato e risate | sempre riconosciuti come voce, quindi audio scartato (5 su 5) |
| Aspirapolvere, lavatrice, tastiera | nessun falso evento (5 su 5) |

**Rifatto per la 1.6 con 170 registrazioni:** le sveglie davano tutte un falso allarme; ora 14 su 14 sono solo un «segnale». Un bip che va avanti da più di un minuto diventa importante: così si
prende anche un rilevatore di fumo lontano, che da solo YAMNet non riconosce. Vetri 9 su 16.

Ogni finestra di un secondo costa circa 20 ms. Limiti: un vetro su due sfugge, e la televisione può far nascere eventi falsi. **Non è un antifurto.**

## I vetri, rifatti per la 1.7

39 vetri rotti di ESC-50, gli stessi più deboli di 18 decibel, e 120 altri suoni di casa, sul Note 8:

| Regola | Vetri | Vetri lontani | Falsi |
|---|---|---|---|
| 1.6 | 26 su 39 | 24 su 39 | 0 su 120 |
| 1.7: se non è sicuro ma «vetro» e «colpo» salgono insieme scrive «forse» | 31 su 39 | 24 su 39 | 0 su 120 |
| Scartata: colpo secco iniziale | non serve misurarlo | | 32 su 120 |

Un «forse» è un evento da controllare, senza allarme. Non misurato: le stoviglie che si toccano, che in ESC-50 non ci sono.

## Chi era?

Dalla 1.7 il nome della persona entra nell'evento. Tre strade, dalla più sicura:

1. **Il viso**, se è fra quelli salvati. Si cerca anche più piccolo di prima, cioè più lontano, ma per dare il nome la soglia resta la stessa.
2. **Entro 20 secondi**: se il viso si vede solo dopo, «qualcuno» diventa il nome.
3. **I vestiti**: quando riconosce un viso guarda i colori di busto e gambe. Se poi passa qualcuno di spalle con gli stessi colori scrive «**credo** di aver visto…, dai vestiti».

I vestiti ingannano: due persone in nero sono uguali. Per questo nero e grigio valgono 20 minuti invece di 4 ore, due candidati troppo simili non danno nessun nome, e non si dà mai del «tu» a nessuno per i vestiti.
I colori restano nella memoria del telefono e spariscono quando l'app si riavvia. **Provato solo con le prove automatiche: con persone vere va ancora verificato.**

## Quanto pesa

Oltre un core di processore il robot sente male il suo nome. Con una persona seduta davanti la 1.5 in prova era salita al 120%; il colpevole era il riconoscimento del viso, che cercava
due volte al secondo senza smettere mai. Ora dopo venti secondi rallenta: 93%. Chiamato mentre dormiva con la guardia accesa ha risposto (una prova, sicurezza 1,00).

La diretta: primo pezzo dopo 0,1-0,2 secondi, 5 immagini al secondo da 640×480, circa 180 kB al secondo con l'audio, sulla rete di casa.

## Errori trovati provando

- «Che **cos**a hai visto oggi?» veniva preso per una domanda sugli oggetti, e rispondeva «niente». Corretto, con la prova automatica.
- Il miagolio «somiglia» al pianto: si buttava l'audio del gatto credendolo una voce.
- Le descrizioni di Gemini elencavano mobili e quadri: ora gli si chiede solo chi c'è e che cosa fa.

Per insegnargli un suono preciso, come il citofono: [Insegnargli un suono](suoni.md).

## Fonti

- YAMNet: [modello](https://storage.googleapis.com/mediapipe-models/audio_classifier/yamnet/float32/1/yamnet.tflite), [codice ed elenco dei 521 suoni](https://github.com/tensorflow/models/tree/master/research/audioset/yamnet) (Apache 2.0).
- [ESC-50](https://github.com/karolpiczak/ESC-50), i suoni del banco (licenza CC BY-NC: per questo non sono qui).
- [OpenCV Zoo](https://github.com/opencv/opencv_zoo/tree/main/models): NanoDet per persone, gatti e oggetti.
- Codice di Home Assistant [2026.12.3](https://github.com/home-assistant/core/tree/2026.12.3): viste web, accesso, WebSocket.
- Codice penale, art. 615-bis, interferenze illecite nella vita privata. È una lettura nostra, non un parere legale.
