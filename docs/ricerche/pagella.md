# La pagella e l'allenamento

*26 dicembre 2026, versione 1.25. Secondo passo di [Migliorare di continuo](miglioramento-continuo.md): prima di migliorare serve sapere se si migliora.*

## Risposta breve

- Il bot cercava i ricordi per parole: «che mestiere faccio?» non trovava «di professione cuce vestiti».
- Ora per ogni ricordo si prepara sei domande con parole diverse. Quando gliene arriva una simile, il ricordo torna. Il lavoro si fa prima, con calma: la ricerca resta sotto il millesimo di secondo e non serve nessun modello acceso.
- Sulla stessa memoria, con 53 domande scritte a mano: **da 32 a 39 ritrovate**, senza tirare fuori più ricordi a sproposito (7 frasi su 30, prima 6).
- Si fa anche un esame, con domande che non usa mai per allenarsi, e il voto va in plancia.

## Come funziona

1. **Allenamento.** Claude Haiku riceve dodici ricordi per volta e scrive sei modi di chiedere ognuno. Un giro al minuto finché ce ne sono di nuovi, poi un controllo ogni ora.
2. **Esame.** Una richiesta separata scrive due domande per ricordo. Quelle servono solo per il voto. Chi non viene ritrovato riceve al massimo altri due giri, con parole ancora diverse.
3. **Domande vere.** Se un ricordo è servito davvero a rispondere, la frase detta entra in un elenco a parte: sono risposte che non deve più perdere. Non contano nel voto, perché nascono già giuste e lo gonfierebbero.
4. **Pagella.** Solo numeri: esame, domande vere, risposte quando attacca discorso, persone viste con un nome, ricordi fuori tema, «non posso» di cose che sa fare, ricordi quasi doppi. Accanto c'è il voto di una settimana prima.

È l'idea di [doc2query](https://arxiv.org/abs/1904.08375) (aggiungere a un testo le domande a cui risponde) unita a quella di [Sleep-time Compute](https://arxiv.org/abs/2504.13171) (lavorare quando nessuno aspetta).

## Le misure

Copia dei ricordi veri: 45 ricordi, 53 domande scritte a mano senza guardare quelle preparate, 30 frasi qualunque che non riguardano nessun ricordo.

| Come cerca | Ritrovati su 53 | Fuori tema su 30 |
|---|---|---|
| Solo per parole (1.24) | 32 | 6 |
| Domande unite alle parole del ricordo | 44 | 14 |
| Domande confrontate una per una, somiglianza 0,35 | 41-43 | 8 |
| Somiglianza 0,30 | 44 | 13 |
| Somiglianza 0,45 | 39 | 8 |
| Solo se le parole in comune sono almeno due | 36 | 6 |

Questa tabella è del primo giro, 270 domande preparate. Dopo i giri in più sono diventate 342, con parole più lontane, e 0,35 non bastava più:

| Con 342 domande preparate | Esame su 119 | A mano su 53 | Fuori tema su 30 |
|---|---|---|---|
| Solo per parole | 91 | 32 | 6 |
| Somiglianza 0,35 | 104 | 40 | 14 |
| **Somiglianza 0,40** (scelta) | 103 | 39 | 7 |
| Somiglianza 0,50 | 100 | 37 | 7 |

Venti frasi qualunque scritte dopo, mai usate per scegliere, confermano: 6 fuori tema con 0,40, come senza allenamento. **Lezione**: più ci si allena, più la soglia va ricontrollata; per questo i fuori tema stanno nella pagella.

Unire tutto ritrova di più, ma tira fuori un ricordo a sproposito una volta su due. Escludere le parole dei comandi (luce, timer, minuti) non cambiava quasi niente: scartato.

**Due conti diversi.** Le domande d'esame scritte da Haiku sono più facili di quelle scritte a mano: senza allenamento ne ritrovava già 34 su 38. Il voto in plancia mescola le due, quindi va letto per come **cambia**, non come percentuale assoluta.

## Quando attacca discorso

Su 45 volte in tre giorni gli hanno risposto 23 o 24 volte, e certe mattine parlava ogni pochi minuti. Rifacendo la storia vera con regole diverse:

| Regola | Avrebbe parlato | Con risposta |
|---|---|---|
| Com'era | 45 | 24 |
| Mezz'ora, che raddoppia a ogni silenzio | 21 | 16 |
| **Un'ora, che raddoppia** (scelta) | 17 | 14 |
| Due ore, che raddoppiano | 12 | 11 |

È una stima: se avesse taciuto prima, le persone si sarebbero comportate in un altro modo. Molte di quelle volte erano prove.

## Provato e scartato

- **Dire a chi legge la conversazione di non salvare le cose di un giorno solo.** Con le stesse otto conversazioni i ricordi sono passati da 8 a 11, non di meno. Tolto.
- **Far scrivere l'esame a un modello più grande.** Quel modello è riservato alla correzione notturna del programma: il limite è voluto e resta.

## Un difetto trovato per strada

Il modello ragiona prima di rispondere, e il ragionamento conta nel limite di lunghezza. Con 4.000 pezzi di parola a volte la risposta usciva tagliata e andava persa. Ora il limite è 12.000.

## Che cosa non è stato verificato

- Le 53 domande le ha scritte chi conosceva i ricordi: dal vivo il valore può essere più basso.
- Sono 45 ricordi: con migliaia le domande simili fra loro aumentano, e la soglia va rimisurata.
- Gli obiettivi (9 su 10 nell'esame, 7 su 10 quando attacca discorso) si guardano dopo qualche settimana di uso vero.
- Degli articoli citati abbiamo letto solo il riassunto.
