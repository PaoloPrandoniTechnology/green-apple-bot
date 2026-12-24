# Insegnargli un suono: il citofono, la lavatrice, il forno

*24 dicembre 2026, versione 1.6. Richiesta: vedere l'elenco dei suoni che riconosce, insegnarne di nuovi, scegliere che cosa fare quando ne sente uno. E non sbagliarsi.*

## Il problema

La [guardia](guardia.md) riconosce già 521 tipi di suono, ma generici: sa che «suona un campanello», non che è **il tuo** citofono. Serviva imparare un suono preciso da due o tre esempi,
in casa, senza mandare niente a Google.

## Due strade, misurate

**1. Le impronte di YAMNet.** Il modello che c'è già produce 1024 numeri per ogni pezzo di suono: due suoni simili hanno numeri simili. È il metodo più usato, e non costa niente in più.
Risultato deludente: per non dare mai un falso allarme ne riconosceva **solo dal 17 al 32%**. Quei numeri dicono *che cosa* suona («una suoneria»), non *quale*: due campanelli diversi gli sembrano uguali.

**2. Confrontare le note.** Il suono diventa una specie di spartito: due secondi, 62 colonne, 117 note da 250 a 7300 Hz (24 per ottava). Prima si toglie il colore costante della stanza, così
contano le note e non l'eco o il volume. Poi si fa scorrere il nuovo suono sull'esempio e si misura quanto coincidono. Ne riconosce **circa il 94%** con zero falsi. È quella scelta.

## Quando è sicuro, e quando chiede

| Somiglianza | Che cosa fa |
|---|---|
| almeno 0,75, e più che agli esempi sbagliati | **è lui**: segna l'evento e fa partire la reazione |
| fra 0,55 e 0,75 | **forse**: segna l'evento e chiede in plancia «Sì, era lui / No». Non fa nient'altro |
| meno | niente |

**Migliora con le correzioni.** Ogni «sì» diventa un esempio in più, ogni «no» un esempio di che cosa *non* è: se il suono somiglia di più a uno sbagliato, tace. Tiene i primi tre esempi e gli ultimi, al massimo
12 giusti e 20 sbagliati per suono. Si correggono anche i suoni che sa da solo: se scambia sempre lo stesso rumore per un allarme, smette.

## Il banco di prova

170 registrazioni di ESC-50 e suonerie, più copie peggiorate apposta: lontane, con l'eco, con l'aspirapolvere sotto. 56 suoni insegnati **tutti insieme**, ognuno con due sole registrazioni brutte:

| | Risultato |
|---|---|
| Riconosciuti con certezza | 104 su 120 |
| Riconosciuti col dubbio | 4 su 120 |
| Non sentiti | 12 su 120, quasi tutti troppo deboli per essere insegnati |
| Scambiati fra loro con certezza | 3, bip davvero identici |
| Rumori di casa scambiati per un suono insegnato | **0 su 118** (16 «forse», che chiedono e basta) |

Poi dal vivo sul Note 8, con le registrazioni al posto del microfono: tre esempi presi e salvati, coi cani che abbaiano nessun errore, lo stesso suono pulito riconosciuto, notifica arrivata sul telefono.
Con l'aspirapolvere acceso, in quella prova, **non** l'ha riconosciuto. **Il citofono vero non è ancora stato provato.**

Costa il 2-3% di un core.

## Dalla 1.7

- **Chiede lui.** Un suono con delle note che nessuno gli ha insegnato, sentito tre volte in momenti diversi, diventa una domanda: «che cos'è?». Al massimo una al giorno; se nessuno risponde lascia stare.
- **Si insegna a voce**: «impara il suono del forno».
- **Condizioni**: «solo se non c'è nessuno in casa», «solo di notte» (22-7). Se non si sa quanta gente c'è, la prima non vale.
- La voce «Citofono» esiste già ma è vuota: servono i tre squilli veri.

## Limiti

- Servono **note**: citofono, campanello, bip, suonerie. Un colpo, l'acqua, un motore non si possono insegnare, e lo dice.
- Due apparecchi con lo stesso identico bip per lui sono lo stesso.
- Un suono si può imitare, anche dalla televisione. Per questo una reazione può accendere solo luci, scene e script normali: **mai** serrature, cancelli o altro segnato come delicato.
- Mentre il bot parla, e per un secondo dopo, non riconosce i suoni: sentirebbe sé stesso.
- Le voci non si salvano mai, nemmeno qui: se in un esempio c'è una voce si scarta tutto.

## Errori trovati provando

- Il telefono e il server non erano d'accordo su quante note ci sono (117 e 118): gli esempi venivano rifiutati. Ora una prova automatica lo controlla.
- Mentre imparava, il bot prendeva il suono per qualcuno che parlava e si metteva a rispondere. Ora in quel momento non fa conversazione.
- Gli esempi erano quattro invece di tre: ne partiva un altro mentre il server salvava il terzo.
- Un «forse» faceva tacere per 45 secondi anche il riconoscimento sicuro che arrivava subito dopo.

## Fonti

- [ESC-50](https://github.com/karolpiczak/ESC-50), 2000 suoni in 50 categorie (CC BY-NC: usato solo per misurare, poi cancellato).
- [YAMNet](https://github.com/tensorflow/models/tree/master/research/audioset/yamnet), codice ed elenco dei suoni (Apache 2.0).
- Il confronto delle note e tutte le misure sono fatti da noi: il codice è in [`Campioni.kt`](../../app/src/main/java/org/prandoni/bot/Campioni.kt), la prova in
  [`CampioniTest.kt`](../../app/src/test/java/org/prandoni/bot/CampioniTest.kt).
