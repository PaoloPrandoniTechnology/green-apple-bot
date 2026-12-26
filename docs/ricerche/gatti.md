# Gli animali di casa, come persone di famiglia

Ricerca e progetto della versione 1.10 (25/12/2026). La richiesta: il robot dimenticava i nomi dei gatti poco dopo averli imparati; deve trattarli come le persone di casa, riconoscerli e seguirli.
I nomi in questa pagina sono inventati.

## Perché li dimenticava

| Causa trovata | Rimedio |
|---|---|
| Il nome era il ricordo di **una persona**: se chiedeva un altro, o se la voce non era riconosciuta, il ricordo non si usava | gli animali sono **di tutti**: valgono per chiunque chieda |
| Senza sapere chi parlava non si salvava niente | la frase che presenta un animale si salva subito, chiunque la dica |
| Il ricordo si ripescava solo se la domanda conteneva le parole giuste: «e come si chiamano?» non trovava nulla | nomi e aspetto sono nella nota di ogni conversazione; una domanda corta continua il discorso di prima |
| Era un ricordo come gli altri, che sbiadisce | la scheda di un animale non scade mai |
| I colori insegnati stavano solo nel telefono, separati dal nome ricordato | nome, ricordi, colori e passaggi sono un'unica scheda, nel server della memoria |

## Come si riconosce un gatto

Gli studi sul riconoscimento di gatti singoli usano reti addestrate su migliaia di foto: 97% di risposte giuste su 69 gatti con 2.796 foto [1]; su foto di negozi e all'aperto le reti già addestrate e adattate
vanno meglio delle reti siamesi [2]; con le fototrappole il primo nome proposto è giusto nel 95% dei casi [3]. Chiedono molte foto per ogni animale e un modello in più nel telefono.

In casa il problema è più facile: pochi animali, spesso di colori diversi. Si è tenuta l'**impronta del mantello** (28 numeri: le tinte, più chiaro e scuro) e si sono migliorati esempi e controlli:

- **Fino a 24 esempi per animale**, presi con luci diverse. Si insegnano toccando il nome sotto le foto, o a voce. Vale l'esempio più somigliante. Quando sono troppi si butta il doppione
  più inutile, non il più vecchio: così restano le luci diverse.
- **Il nome si dice solo se è sicuro**: somiglianza almeno 0,65 e almeno 0,10 più del secondo. Se no è «un gatto».
- **Dove c'è una persona non c'è un gatto**: se i due riquadri coincidono per più del 35% il gatto si scarta. Capelli e maglioni scuri lo ingannavano.
- **Al buio non decide**: sotto una luminosità media di 20 su 255 non cerca gatti.
- **Più gatti insieme**: fino a tre nella stessa immagine, ognuno col suo nome.
- **Ogni passaggio si può controllare**: nella plancia ha le sue foto, con «Giusto» e «Sbagliato». Se tutte le foto di un passaggio sono sbagliate, il passaggio sparisce dal registro.
- **Un miagolio non è una foto da riconoscere** (dal 26/12/2026): sta solo fra i suoni. Prima la sua foto compariva in «Chi è?», ma la risposta veniva rifiutata e la foto tornava sempre.
- **«Non è un gatto» insegna**: i colori dello sbaglio si tengono, e quello che gli somiglia si scarta. Ma solo se somiglia nettamente di più allo sbaglio che ai gatti di casa (almeno 0,10): un maglione nero
  non deve far sparire il gatto nero. Questa regola è provata coi conti, non ancora con sbagli veri.

| Prova sul Note 8, 63 foto della stanza vera (poi cancellate) | Risultato |
|---|---|
| Foto con un gatto | 10 su 10 trovate |
| Foto senza gatti scambiate per un gatto | 0 su 53 |
| Tempo | circa 186 ms a foto |

Sono foto di una stanza sola e di due mantelli molto diversi, e una parte è servita a scegliere le soglie: il risultato non vale per due gatti dello stesso colore.

## Se se li ricorda davvero

Dodici domande diverse («come si chiamano i miei gatti?», «hai visto Luna?»…) su una copia dei ricordi, spostando l'orologio in avanti.

| Chi chiede | Subito | Dopo 30 giorni | Dopo un anno |
|---|---|---|---|
| Chi li ha insegnati | 12 su 12 | 12 su 12 | 12 su 12 |
| Un'altra persona di casa | 12 su 12 | 12 su 12 | 12 su 12 |
| Una voce non riconosciuta | 11 su 12 | 11 su 12 | 11 su 12 |

La dodicesima è «chi vive in questa casa?»: a uno sconosciuto non si risponde, apposta.

**Con frasi della televisione** la nota sui gatti non cambia niente: su otto frasi, con una persona nota davanti, il robot ha risposto a sproposito 6 volte con la nota e 6 senza. È un difetto che c'era già:
prende per sua una frase della TV quando davanti c'è qualcuno che conosce.

## Il registro e l'avviso

- Un **passaggio** dura finché il gatto si rivede entro 15 minuti. Il registro non scade.
- Dai passaggi escono l'ultima volta che è stato visto, quante volte oggi e le ore abituali.
- **Avviso se non si vede da troppo**: 24 ore, regolabili o disattivabili per ogni animale. Le guide per chi ha un gatto indicano un giorno senza traccia, o senza mangiare né usare la lettiera,
  come il momento di preoccuparsi [4][5]; nascondersi qualche ora è normale. L'avviso è uno solo finché non torna, e non parte se la guardia è spenta o se il robot non ha visto niente nemmeno lui.
- **Non è un parere veterinario e non è un localizzatore**: vede solo la stanza dove sta. Un miagolio non dice quale gatto è.

## Fonti

1. T. Trein, L. Garcia, [Siamese Networks for Cat Re-Identification](https://arxiv.org/abs/2501.02112) (letto il riassunto).
2. Li, Zhou, [riconoscimento di gatti singoli con reti convolutive](https://www.arxiv.org/abs/2410.02305) (letto il riassunto).
3. Caquilpan, Università di Adelaide, [riconoscere i gatti selvatici dalle fototrappole](https://arxiv.org/abs/2507.11575) (letto il riassunto).
4. Catster, [How to tell if your cat is missing](https://www.catster.com/guides/how-to-tell-if-your-cat-is-missing/) (guida per proprietari, non uno studio; letto un estratto).
5. Chewy, [Why is my cat hiding?](https://www.chewy.com/education/cat/training-and-behavior/why-is-my-cat-hiding) (come sopra).
6. [OpenCV Zoo](https://github.com/opencv/opencv_zoo/tree/main/models): NanoDet, che trova il gatto nell'immagine.
