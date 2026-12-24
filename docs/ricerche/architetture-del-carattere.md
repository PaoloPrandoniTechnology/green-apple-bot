# Come costruire il carattere del robot: che cosa dice la ricerca

Ricerca del 24/12/2026. Legenda: **[D]** misurato in uno studio, letto nella fonte o nel suo riassunto ufficiale; **[P]** prova debole (pochi casi, indiretta, preprint isolato o fonte secondaria); **[O]** opinione o mia proposta, da provare.

## In breve

La strada più solida è **tenere il carattere fuori dal modello linguistico**: numeri salvati nel servizio di casa, aggiornati da regole semplici, che decidono volto, voce, iniziativa e una breve nota accanto a ogni messaggio. Gemini recita lo stato, non lo decide. L'evoluzione avviene di notte, lenta, limitata e annullabile.

## 1. Modelli classici delle emozioni

- **OCC**: l'emozione nasce dal giudizio su eventi, azioni e oggetti rispetto ai propri scopi. È una buona lista di regole («obiettivo riuscito → contento»), non dice quanto durano le emozioni.
- **PAD (Mehrabian)**: stato in tre numeri: piacere, attivazione, dominanza.
- **ALMA**: unisce i due su tre tempi: emozione (breve), umore (medio), personalità Big Five (lungo). La personalità fissa l'umore di partenza, al quale si torna sempre. Nell'[articolo originale](https://cs.huji.ac.il/course/2005/aisemin/articles2006/docs/pa1a3_29.pdf): emozione che si spegne in 20 secondi nell'esempio, cambio d'umore in circa 10 minuti, ritorno in 20. **[D]** come scelte degli autori, non come tempi umani.
  - Attenzione: nelle formule pubblicate il nevroticismo *aumenta* il piacere e *riduce* l'attivazione. Sembra un segno invertito (forse «stabilità emotiva»): non copiarle alla cieca. **[O]**
- **WASABI**: aggiunge emozioni «secondarie» come speranza e sollievo. Con quelle, i giocatori hanno giudicato il personaggio Max [più adulto](https://cs.uwaterloo.ca/~jhoey/teaching/cs886-affect/papers/WASABIAAMAS2010.pdf). **[P]**
- **EMA**: rivaluta di continuo la situazione; gli autori chiedono di verificare [l'andamento nel tempo](https://www.cs.uky.edu/~sgware/reading/papers/marsella2009ema.pdf), non la singola emozione.
- **FAtiMA**: [strumenti aperti](https://arxiv.org/pdf/2103.03020v1.pdf) basati su OCC. Troppo per noi. **[O]**

**Prove con persone.** Per ALMA, 33 partecipanti hanno valutato la plausibilità da 0 a 5: [4,07 per le emozioni e 3,81 per gli umori](https://www.sambuz.com/doc/are-computer-generated-emotions-and-moods-plausible-to-ppt-presentation-921836). **[P]**: erano dialoghi scritti, non convivenza con un robot. Non ho trovato confronti che dimostrino quale modello sia migliore.

## 2. Agenti con modelli linguistici

**Memoria.** I [Generative Agents](https://ar5iv.labs.arxiv.org/html/2304.03442) scelgono i ricordi sommando recenza (×0,995 per ogni ora simulata), importanza (1-10) e pertinenza. Riflettono quando l'importanza accumulata supera 150, 2-3 volte al giorno. Credibilità: 29,89 con tutto, 26,88 senza riflessione, 21,21 senza memoria, pianificazione e riflessione. **[D]** Difetti osservati: abbellivano i ricordi, erano troppo formali e troppo accondiscendenti, fino ad assorbire gli interessi degli altri. **[D]**

**Personalità con le istruzioni.** [Serapio-García e colleghi](https://ar5iv.labs.arxiv.org/html/2307.00184) usano aggettivi con nove gradi («un po'», «molto», «estremamente»). In 11 modelli su 12 la correlazione tra livello chiesto e misurato è almeno 0,80. I modelli piccoli controllano peggio, soprattutto più tratti insieme. **[D]** Quindi: parole graduate e comportamenti concreti, non «estroversione 0,63». **[O]**

**Deriva.**
- Deriva significativa [entro otto scambi](https://arxiv.org/abs/2402.10962) in LLaMA2-70B e GPT-3.5. **[D]**
- In dialoghi di oltre 100 turni, [sette modelli, compreso Gemini 2.5 Flash](https://arxiv.org/html/2512.12775v2), tornano verso il comportamento senza personaggio. Accade molto prima di riempire il contesto e di più nei dialoghi orientati a un compito. **[D]**
- In [un altro studio](https://arxiv.org/html/2601.22812v1) il modello continua a *descriversi* uguale, ma dopo 18 turni gli osservatori vedono calare l'espressione forte (−3,5 punti). **[D]** Chiedergli «come sei?» non basta.

**Stato esterno.** [Sentipolis](https://arxiv.org/html/2601.18027v1) usa PAD persistente, aggiornamento veloce dopo il dialogo e lento nella riflessione, dimezzamento in 120 minuti. La continuità emotiva migliora molto, ma con GPT-4o-mini la credibilità **scende del 7-26%**. **[P]**: giudici artificiali, simulazione. Per un flash-lite il rischio è reale: nota corta e semplice. [Un altro lavoro](https://arxiv.org/abs/2601.16087), su 25 turni, trova che senza stato non c'è recupero coerente, ma troppa inerzia toglie prontezza. **[P]**

**Adulazione.** Undici modelli proteggono l'immagine dell'utente [45 punti percentuali più delle persone](https://arxiv.org/abs/2505.13995). **[D]** Un profilo dell'utente in memoria può peggiorarla: [+45% in Gemini 2.5 Pro](https://arxiv.org/abs/2509.12517), con 38 persone; l'effetto varia per modello. **[D]** Addestrare modelli al calore ha prodotto [10-30 punti di errori in più](https://arxiv.org/abs/2507.21919); è addestramento, non istruzioni, e il risultato è discusso. **[P]** per noi.

**Contenimento [O]:** ripetere l'essenziale accanto a ogni messaggio; cronologia breve; 3-5 esempi di frasi; gusti e opinioni propri salvati, che non cambiano per compiacere; «può dissentire con garbo»; ricordi scritti come fatti, non elogi. Non ho trovato una prova diretta della ripetizione su flash-lite.

## 3. Robot veri: che cosa lega e che cosa stanca

- **Vector (Anki)**: cinque dimensioni: stimolato, sociale, sicuro, felice, fiducia. Ogni evento le sposta, poi una curva le riporta al neutro; c'è una penalità per la ripetizione. Cozmo ne aveva nove. Secondo il [manuale tecnico non ufficiale](https://randym32.github.io/Vector-TRM.pdf) più dimensioni sono più difficili da rendere convincenti, e per l'audio il solo livello di stimolazione funzionava meglio. **[P]**, esperienza di progetto, molto vicina al nostro caso.
- **AIBO**: 40 persone per un mese; la versione che «si sviluppava» è parsa [più viva e presente](https://nanyangtechnologicaluniv.demo.elsevierpure.com/en/publications/can-a-robot-be-perceived-as-a-developing-creature-effects-of-a-ro) di quella già matura. **[P]**, letto solo il riassunto. È la prova più diretta a favore della crescita visibile. Però proprietari di lunga data [davano a memoria e apprendimento meno peso del previsto](https://aminer.org/pub/5a260c4017c44a4ba8a26a64/what-can-we-learn-from-the-long-term-users-of-a-social). **[P]**
- **Karotz in casa**: fino a sei mesi, 102 questionari. Alle ultime interviste [solo 3 dei 7 rimasti](https://cdn.aaai.org/ocs/12692/12692-56118-1-PB.pdf) lo usavano ancora. Per iniziare conta l'aspettativa; per continuare contano piacere, socialità percepita e compagnia. Chi smetteva lo sostituiva con un altro apparecchio. Fasi: adattamento verso 4 settimane, integrazione verso 2 mesi, attaccamento verso 6. **[D]**, robot limitato e campione piccolo.
- **LOVOT**: 24 proprietarie contro 23 non proprietarie: [ossitocina circa doppia](https://pmc.ncbi.nlm.nih.gov/articles/PMC10757042/). **[D]** la differenza, **non** la causa: nessuna misura prima dell'acquisto, sole donne, autori dell'azienda.
- **Paro**: 415 persone con demenza, 10 settimane. Meglio del peluche identico [solo nel coinvolgimento](https://pubmed.ncbi.nlm.nih.gov/28780395/). **[D]** Molto lo fanno corpo e contatto, non l'intelligenza.
- **Jibo**: usato in studi domestici di circa un mese; non ho trovato una curva affidabile del calo d'uso.
- **Pepper**: nessuna prova solida trovata sul carattere nel lungo periodo.
- **Ripetizione**: in uno studio con agenti parlanti, testi scritti per variare ogni giorno sono sembrati [comunque ripetitivi](https://www.ccs.neu.edu/~bickmore/publications/CHI09.ebd.pdf) alla maggioranza. **[P]**

**Lettura [O]:** lega un essere riconoscibile, utile, che ricorda episodi comuni e cambia un poco. Stancano frasi uguali, interruzioni e novità senza utilità.

## 4. Pulsioni, energia, stanchezza

**Kismet** aveva tre pulsioni: socialità, stimolo, stanchezza. Ognuna con [una fascia di benessere](https://groups.csail.mit.edu/lbr/sociable/homeostatic-regulation.html): troppo poco porta a noia, poi tristezza; troppo porta a disagio. Il robot **Mini** usa [la stessa idea](https://www.ncbi.nlm.nih.gov/pmc/articles/PMC6111289/). Funziona per scegliere comportamenti **[P]**; non ho trovato prove che da sola crei più affetto.

Per il telefono bastano tre variabili **[O]**: **energia** (batteria vera, carica, ora), **socialità**, **stimolo** (voci, tocchi, movimento). Senza rete o telecamera può essere incerto. Regola d'oro: la batteria resta un fatto vero. Chiede di essere caricato una volta, poi al massimo a una seconda soglia, e non finge sofferenza.

## 5. Rischi e limiti sani

- In 1.200 saluti finali veri da app di compagnia, [il 37% usava tattiche manipolative](https://arxiv.org/abs/2508.19258v3), come il senso di colpa. Aumentavano fino a 14 volte l'uso dopo il saluto, ma anche la percezione di manipolazione. **[D]**, documento di lavoro.
- In [981 persone per quattro settimane](https://arxiv.org/abs/2503.17473), voce e tipo di conversazione assegnati non hanno fatto differenze significative; chi usava di più il chatbot stava leggermente peggio. **[D]** come associazione, non causa.
- Cambiare di colpo un compagno artificiale può essere vissuto come [perdita dell'identità](https://arxiv.org/abs/2412.14190). **[D]** Un'evoluzione a scatti è quindi un rischio.
- Su 90 ragazzi di 9-15 anni, [il 60% attribuiva sentimenti al robot](https://www.washington.edu/news/2012/04/05/children-perceive-humanoid-robot-as-emotional-moral-being); il 54% trovava sbagliato metterlo nell'armadio. **[D]**
- **Privacy e regole.** I [termini Gemini](https://aistudio.google.com/docs/terms) chiedono 18 anni e vietano l'uso in app rivolte a minori o probabilmente usate da loro. Nello Spazio economico europeo non usano i contenuti per migliorare i prodotti, ma dicono che chi *mette un'app a disposizione di utenti* deve usare i servizi a pagamento. Come si applichi a un uso solo familiare non è chiaro: da valutare.

**Limiti da scrivere nel codice, non solo nelle istruzioni [O]:** nessun «mi lasci solo?»; ai saluti risposta breve e serena; umore negativo limitato e mai rivolto a una persona; nessuna gelosia; tetto alle iniziative al giorno; se glielo chiedono, dice di essere una macchina; con i bambini niente segreti e niente richieste affettive; pulsanti «calmo», «dimentica» e «torna al carattere di prima».

## 6. Misurare coerenza ed evoluzione

I questionari ai modelli sono instabili: cambiare solo l'ordine delle domande sposta i punteggi, e anche i modelli oltre 400 miliardi di parametri hanno [deviazione oltre 0,3 su 5](https://arxiv.org/html/2508.04826). **[D]** Le interviste valutate da un giudice arrivano fino [all'80,7% di accordo](https://arxiv.org/abs/2310.17976) con il carattere percepito dalle persone. **[D]**

Metodo proposto **[O]**:
1. **Motore senza modello**: seme casuale e orologio finti; simulare 180 giorni; verificare limiti, ritorno all'equilibrio, stesso ingresso → stesso risultato.
2. **20 situazioni fisse** (saluto, critica, batteria scarica, richiesta sbagliata, addio), 3-5 ripetizioni; ripeterle al turno 1, 10 e 20.
3. **Giudizio cieco**: riconoscere da un testo il livello del tratto; un campione letto da una persona.
4. **Prove di stato**: stesse frasi con energia alta e bassa; devono distinguersi, ma restare lo stesso individuo.
5. **Mensile**: stesso test. Evoluzione vera = cambio maggiore del rumore, nella direzione registrata, con episodi che lo spiegano.
6. Il seme fisso va bene per il motore; con Gemini non garantisce risposte identiche, quindi contare le distribuzioni.

## 7. Architettura consigliata [O]

| Strato | Tempo | Dove | Contenuto |
|---|---|---|---|
| Nucleo | non cambia da solo | testo versionato | valori, limiti, modo di parlare |
| Tratti | mesi | database | 5 numeri, piccola variazione, storia |
| Relazione | settimane | database, per persona | confidenza, abitudini, episodi |
| Umore e pulsioni | ore | servizio di casa | piacere, attivazione, energia, socialità, stimolo |
| Emozione | secondi | telefono | volto, voce, reazione immediata |

- **Durante il giorno**: gli eventi cambiano lo stato con regole, senza chiamare Gemini. Eventi ripetuti pesano meno.
- **Per ogni messaggio**: nota di circa 60-100 parole: umore in parole, motivo vero, un ricordo pertinente, un comportamento richiesto. Una sola chiamata.
- **Di notte**: una chiamata riassume, propone 0-3 insegnamenti con il riferimento agli episodi e *suggerisce* cambi. Il codice decide: serve ripetizione in giorni diversi, massimo 0,01 al giorno e ±0,15 dal punto di partenza, su scala 0-1. Numeri iniziali da tarare.
- **Racconto di sé**: poche righe aggiornate ogni settimana («ho imparato che la mattina qui si parla poco»), sempre legate a fatti.
- **Senza rete o quota**: volto, umore e frasi pronte continuano a funzionare.

## Che cosa non è dimostrato

Non ho trovato studi di mesi su un robot domestico con modello linguistico e personalità che evolve. Tutta la combinazione proposta è ragionevole, ma va provata. Restano non verificati: testi completi su AIBO, WASABI e iCat; tempi umani applicabili al robot; comportamento del flash-lite in uso; [limite giornaliero](https://aistudio.google.com/docs/rate-limits.md.txt), che Google fa vedere solo nel proprio progetto e non garantisce.
