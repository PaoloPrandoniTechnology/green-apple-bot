# Migliorare di continuo, usando il computer di casa

*26 dicembre 2026. Analisi del bot 1.23.1 e proposta. **I difetti della prima tabella sono corretti nella 1.24, lo stesso giorno; dalla 1.25 ci sono il banco delle prove, la pagella e l'allenamento ([misure](pagella.md)); dalla 1.25.2 un modello piccolo in casa cerca i ricordi per significato; il modello in casa che ragiona, le previsioni e l'agenda sono da costruire.***

## Risposta breve

- **Il margine c'è, ma il primo non viene dal pensare di più.** Dopo tre giorni di uso vero ci sono difetti che sprecano quello che il bot già impara: vanno chiusi prima, se no un lavoro continuo li moltiplica.
- **Il server può lavorare sempre.** È fermo per il 95% del tempo. Con un modello piccolo in casa può rileggere, confrontare, collegare e controllare senza spendere e senza far uscire niente.
- **Non deve «pensare a ruota libera».** Rimuginare sugli stessi cinquanta ricordi non aggiunge conoscenza: produce frasi inventate che sembrano ricordi. Ogni lavoro deve partire da un fatto nuovo o finire con una misura.
- **Il salto di qualità è un ciclo unico**: ogni errore diventa una prova, ogni miglioria deve superare tutte le prove di prima, se no si butta.

## Com'è messo oggi

Dati veri, contati il 26/12/2026: 248 scambi in quattro giorni di calendario, 61 ricordi (52 attivi), 344 eventi della guardia.

### Difetti trovati

| Che cosa succede | Perché | Prova |
|---|---|---|
| **Una frase diventa più ricordi.** Una sola chiacchierata sulla voce ha lasciato sei ricordi quasi uguali | `compito()` ridà la stessa conversazione mentre la prima lettura è ancora in corso: l'attesa si conta da quando si è parlato, non dall'ultimo tentativo | riprodotto: tre consegne di fila, tre ricordi da una frase |
| **Lo stesso rimprovero sposta il carattere tre volte** | stesso motivo: anche le spinte al carattere si ripetono | tre spinte uguali in 15 secondi. Per ora attenuato: il carattere conta i giorni, non le spinte |
| **Insiste su una cosa già chiusa** | i doppioni sono ricordi diversi, quindi la regola «una volta a settimana» non li vede come lo stesso argomento | la stessa domanda fatta tre volte in 17 ore |
| **La prima notte l'officina non ha visto il difetto trovato** | i due orari non sono legati: la rilettura è finita alle 3:50, l'officina era passata alle 3:40 | orari dei file e del registro. L'ora della rilettura cambia a ogni riavvio del servizio |
| **Della prima notte non resta nessuna riflessione** | nel registro c'è scritto solo «0 lezioni»: se un filtro scarta qualcosa non lo dice | la tabella è vuota; la causa esatta non si può più sapere |
| **I ricordi del robot su sé stesso non sono stati riordinati** | il riordino notturno passa dal telefono e da Google; se fallisce si riprova solo la notte dopo | tentativo alle 2, nessun esito |
| **«Hai visto i gatti stanotte?» guarda le ore sbagliate** | «stanotte» parte da mezzanotte e arriva fino ad adesso: perde la sera prima e aggiunge la mattina | provato su una copia dei dati |
| **«Dove li hai visti l'ultima volta?» e «guarda negli eventi» non trovano niente** | la guardia risponde solo a certe parole, e non ricorda di che cosa si parlava un attimo prima | provato; dal vivo ha risposto di non poter aprire gli eventi, ed è falso |
| **«Segnati che devi migliorare questo» non porta a niente** | finisce fra i ricordi della persona, non fra le cose da correggere | due richieste vere, nessun seguito |
| **Il suo nome quasi mai arriva giusto** | la trascrizione non sa i nomi di casa | storpiato in 10 frasi, giusto in 4. Succede anche con i nomi dei gatti |

### Che cosa ha corretto la 1.24

- **Doppioni**: l'attesa si conta dall'ultima consegna, e una seconda lettura arrivata tardi non aggiunge ricordi né spinte al carattere. Quelli già nati sono stati messi da parte.
- **Domande ripetute**: due cose in sospeso con metà delle parole in comune valgono come una.
- **Notte**: rilettura sempre alle 3:05, officina alle 3:40. Il riordino che non riesce si riprova la stessa notte, dalla seconda volta con Claude.
- **Riflessione persa**: la causa era il filtro dei nomi, che per una «P3» buttava tutto. Rifatta la notte su una copia: conteneva proprio quello. Ora si toglie solo la frase, e il registro dice che cosa si scarta e perché.
- **«Segnati che devi migliorare»** arriva a chi ripensa la giornata. Al primo giro la richiesta sui tempi di risposta finiva in una lezione, che non può cambiare l'udito; precisata la consegna, tre giri su tre l'hanno passata all'officina.
- **Guardia**: «stanotte» va dalle 21 alle 8, «l'ultima volta» cerca in tutta la storia, e si ricorda di che cosa si parlava.
- **Nomi storpiati**: riconosciuti con una o due lettere sbagliate, nell'app e nella memoria. Delle sette storpiature trovate per il suo nome ne prende cinque; su 1.653 parole vere nessuna parola normale. La trascrizione sbaglia ancora: suggerirle i nomi è da misurare.
- **Trovato correggendo**: «le piace» e «non le piace» risultavano lo stesso ricordo, perché il «non» veniva ignorato.

Resta aperta la ricerca per significato (18 su 24), che chiede un modello.

### Misure di partenza

| Misura | Oggi |
|---|---|
| Domande con parole diverse dal ricordo a cui ritrova quello giusto (24 domande scritte da noi, fra i primi tre) | 18 su 24, in un millesimo di secondo |
| Volte in cui attacca discorso lui e qualcuno risponde | 23 su 45 |
| Persone viste a cui sa dare un nome | 79 su 141 |
| Ricordi usati almeno una volta in una risposta | 8 su 61 |
| Controlli fatti sui propri sensi | 3 per la voce, nessuno per la stanza |

Le sei domande sbagliate sono tutte di significato: «che mestiere faccio?» non trova «di professione programma», «con chi vivo?» non trova «abita insieme a». La ricerca di oggi confronta parole, e nessun riordino la può correggere del tutto.

### Il limite della memoria

Tiene **frasi**, non conoscenza. Accanto ai ricordi buoni ce ne sono molti che nessuno terrebbe («ha chiesto al robot se lo riconosceva»), qualcuno nato da parole capite male, e cose che valevano un giorno scritte come se valessero sempre. Non sa **quanto** fidarsi di un ricordo, da quante volte l'ha sentito, né se è ancora vero.

### Il limite della consapevolezza

È un **contachilometri**: accensioni, spostamenti, stanza. Il riassunto della prima giornata dice in sostanza «ti hanno spostato sei volte e aggiornato quattro»: vero, ma non è quello che è successo quel giorno. Mancano:

- **che cosa sa fare davvero**: più volte ha detto di non poter fare cose che sa fare;
- **che cosa si aspetta**, e quindi che cosa lo sorprende;
- **che cosa ha in sospeso**, con le persone e con sé stesso;
- **quanto spesso sbaglia**, senso per senso: il conto c'è, ma quasi nessuno lo alimenta.

## Quanto può lavorare il server

| | Misura |
|---|---|
| Processore | quattro core del 2014 (i5-4590S), usati in media al 5% |
| Memoria | 8 GB, circa 4,5 liberi. Due posti, massimo 16 GB |
| Velocità della memoria | 20,6 GB al secondo misurati: è lei a decidere quanto corre un modello |
| Scheda grafica | integrata, troppo vecchia per aiutare |
| Disco | 1,7 TB liberi |
| Temperatura a riposo | fra 28 e 37 gradi |

**Stima, non misura:** un modello da 4 miliardi di parametri compresso (circa 2,5 GB) dovrebbe scrivere 5-7 parole-pezzo al secondo e leggerne 15-25. Un computer portatile del 2018 simile, con un modello più grosso, ne scrive 5,6 e ne legge 13. Rileggere una conversazione chiederebbe 2-4 minuti: **troppo lento per parlare, abbondante per 100 riletture a notte**, quando di solito in un giorno ci sono una ventina di conversazioni.

Tre conseguenze:

1. **Le risposte a voce restano al modello di oggi.** Il modello di casa sta dietro le quinte.
2. **Gran parte del lavoro non chiede un modello linguistico**: contare, confrontare, cercare somiglianze, rifare prove. Costa quasi niente e non inventa.
3. **La memoria del computer è il collo di bottiglia**: modello, officina e trascrittore insieme non ci stanno. Con i lavori in fila si parte così com'è; portarla a 16 GB è l'unica spesa sensata.

La corrente non è gratis: a stima 30-50 watt in più mentre lavora, cioè 0,2-0,4 kWh per otto ore.

## Il ciclo

```
 fatto vero ──> prova ──> proposta ──> tutte le prove ──> in uso ──> si misura ancora
 (errore,       (domanda e  (modello di   (non deve        (con ritorno    (se peggiora
  correzione,    risposta    casa o         peggiorare       indietro)       torna indietro)
  conferma)      giusta)     conti)         nient'altro)
```

Tre velocità:

| Quando | Che cosa | Chi |
|---|---|---|
| **Subito** | conti, conferme, correzioni, errori messi in fila | programma, nessun modello |
| **Di continuo**, quando il server è fermo | riletture, doppioni, contraddizioni, collegamenti, prove | conti e modello di casa |
| **Una volta per notte** | una correzione al programma, se una prova la dimostra | officina, com'è già |

Il lavoro continuo gira in un contenitore suo, con la priorità più bassa. Si ferma se parla qualcuno, se lavora il trascrittore o il TG, se il computer scalda. Ogni lavoro lascia una riga: che cosa ha guardato, che cosa ha cambiato, che cosa ha scartato **e perché**.

## Memoria: che cosa costruire

1. **Un ricordo con la sua carta d'identità**: da quale frase viene, quante volte è stato confermato, da quando vale e fino a quando, quanto fidarsi. «Ha l'influenza» scade da sé; «è allergico» no.
2. **Cercare per significato**, accanto alla ricerca per parole. Basta un modello minuscolo (circa 120 MB) che trasforma le frasi in numeri. Si adotta solo se supera i 18 su 24 di oggi su un banco più grande.
3. **Rileggere due volte.** La prima lettura propone; la seconda, dopo, chiede: la frase lo dice davvero? servirà fra un mese? c'è già? Quello che non passa resta nel diario e non diventa un ricordo.
4. **Unire senza cancellare.** Doppioni e contraddizioni si uniscono, ma gli originali restano collegati: si può sempre tornare indietro.
5. **Dagli episodi alle abitudini**, solo con abbastanza casi: «cucina spesso la domenica» da quattro domeniche contate, non da una.
6. **Persone, animali, posti e cose collegati fra loro**: «chi è malato in casa?» diventa una strada da percorrere, non parole da indovinare.
7. **Allenarsi.** Quando è fermo si fa domande sui propri ricordi con parole diverse, e se non ritrova quello giusto aggiunge i collegamenti che mancano.
8. **Chiedere, poco e bene.** I ricordi dubbi diventano una domanda alla persona giusta, al momento giusto, come già si fa con le foto dei gatti. Mai nella plancia che vedono tutti.

## Consapevolezza: che cosa costruire

1. **La mappa di quello che sa fare**, provata ogni giorno e non scritta a mano: per ogni capacità, funziona adesso? quando ha funzionato l'ultima volta? Così non dice più «non posso» di una cosa che può.
2. **Una giornata vera**: chi c'era, di che cosa si è parlato, che cosa è andato storto, che cosa è rimasto in sospeso. Ogni frase rimanda ai fatti da cui nasce; senza fatto, niente frase.
3. **Aspettarsi e controllare.** Ogni mattina scrive poche previsioni (chi vedrà e quando, che cosa suonerà, quando passano i gatti) e la sera le confronta. Impara dove sbaglia, e l'inatteso diventa la cosa interessante da raccontare. Oggi l'abitudine è solo «l'ora in cui ti vedo di più».
4. **Sapere quanto sbaglia**, per ogni senso: voce, visi, gatti, suoni, stanza, parole capite. Ogni conferma o correzione alimenta il conto, e da lì dipende quando dire «credo».
5. **Un'agenda sua**: che cosa vuole capire, che cosa gli hanno chiesto di migliorare, a che punto è. «Segnati che devi…» finisce qui, e quando è fatto lo dice.
6. **Un filo solo del tempo**: conversazioni, guardia, musica e casa oggi stanno in archivi separati. Messi in fila rispondono a «che cosa è successo stanotte?» e «dove l'hai visto l'ultima volta?».

Resta la regola di prima: non afferma mai di provare qualcosa, e non si inventa un passato.

## Le altre funzioni

| Funzione | Che cosa può imparare da solo | Da dove impara | Conviene? |
|---|---|---|---|
| **Capire le parole** | nomi e modi di dire di casa; correggere «quasi uguale» al nome giusto | nomi già noti e frasi dette subito dopo una correzione | **sì, fra i primi**: ogni errore qui rovina tutto il resto |
| **Quando attaccare discorso** | momenti, argomenti e frequenza che piacciono a ognuno | se qualcuno risponde o no: è una misura già pronta | **sì, fra i primi** |
| **Riconoscere voci e visi** | rifare i conti sulle soglie con gli esempi confermati | viso e voce che si confermano a vicenda, correzioni | sì, ma impronte solo nel telefono, come oggi |
| **Gatti** | scegliere gli esempi migliori, provare soglie nuove sulle foto confermate | «Giusto» e «Sbagliato» in plancia: 26 risposte | sì |
| **Suoni** | trovare da solo rumori che si ripetono e proporre di dargli un nome | suoni registrati senza voci, conferme | sì. 22 «forse» dello stesso suono aspettano ancora una risposta |
| **Guardia** | che cosa è normale a ogni ora; unire dieci avvisi uguali in uno | gli eventi già salvati | sì. L'importanza non può scendere da sola per vetri, allarmi e sconosciuti |
| **Abitudini della casa** | collegare orari, luci, clima e consumi, e **proporre** automazioni | lo storico della casa | sì, dopo. Propone soltanto, e mai le posizioni |
| **Rispondere a quello che non sa** | quali fonti rispondono meglio, prepararsi prima sugli argomenti di casa | le domande senza risposta | sì, è già iniziato |
| **Carattere** | se un modo di fare è piaciuto | conversazioni | con prudenza: si muove piano apposta |
| **Il modo di rispondere** (istruzioni) | provare varianti sulle frasi vere di prima | banco delle prove | sì, ma l'ultima parola è di una persona |
| **Il programma** | una correzione per notte | difetti con una prova | c'è già; gli serve il banco delle prove |
| **Volto e voce** | niente | manca una misura del gusto | no: resta a una persona |
| **Conferme, serrature, riservatezza, microfono, telecamera** | niente | | **mai** |

## I rischi, e come si tengono fermi

- **Inventare ricordi.** Un modello piccolo sbaglia di più. Può proporre, unire e segnalare; non può creare un fatto che non rimandi a una frase vera.
- **Rinforzare un errore.** Un ricordo sbagliato, riletto cento volte, sembra sicuro. La fiducia sale solo con conferme dalle persone o dai sensi, mai con le riletture.
- **Imparare a superare la prova.** Una parte del banco resta nascosta a chi propone le modifiche.
- **Comandi dalla televisione.** Restano i filtri di oggi: quello che si legge è materiale, mai istruzioni.
- **Riservatezza.** Il modello sta in casa e senza rete. «Dimenticami» deve cancellare anche numeri, collegamenti, prove e copie: va costruito insieme, non dopo.
- **Diventare invadente.** Più ricorda, più può dare fastidio. La misura è quante volte gli si risponde, non quante cose dice.

## In che ordine

1. **Chiudere le perdite** (fatto, 1.24): i difetti della prima tabella. Non serve nessun modello, e il resto dipende da qui.
2. **Il banco delle prove**: un centinaio di domande vere con la risposta giusta, che cresce con ogni correzione, e una pagella ogni giorno in plancia.
3. **Memoria che capisce**: ricerca per significato e carta d'identità dei ricordi.
4. **Il lavoro continuo** col modello di casa: prima solo in lettura, per una settimana, confrontando le sue proposte con quelle giuste. Poi gli si lascia scrivere.
5. **Consapevolezza nuova**: mappa delle capacità, filo del tempo, previsioni, agenda.
6. **Le altre funzioni**, una alla volta, nell'ordine della tabella.

### Come si vede se funziona

| Misura | Oggi | Obiettivo |
|---|---|---|
| Ritrova il ricordo giusto | 18 su 24 | almeno 9 su 10, su cento domande |
| Ricordi quasi uguali | 9 coppie su 52 ricordi | nessuna |
| Gli si risponde quando parla lui | 23 su 45 | 7 su 10, parlando meno |
| Nome capito giusto | 4 su 14 | 9 su 10 |
| «Non posso» di cose che sa fare | non contato | contato, poi zero |
| Previsioni azzeccate | non ne fa | contate, in crescita |

## Che cosa dicono gli studi

- [Sleep-time Compute](https://arxiv.org/abs/2504.13171): preparare le risposte quando nessuno aspetta aiuta **se le domande sono prevedibili**. In una casa spesso lo sono.
- [LightMem](https://arxiv.org/abs/2510.18866): dividere la memoria in una parte veloce e una riordinata fuori orario migliora le risposte e riduce molto il lavoro al momento della domanda.
- [Human-Inspired Memory Architecture](https://arxiv.org/abs/2605.08538): togliere i doppioni di notte fa ricordare meglio le preferenze (13 punti in più in una prova); con archivi più grandi va come cercare nei testi originali. Per questo gli originali si tengono.
- [Memora](https://aclanthology.org/2026.findings-acl.1337): mette alla prova come una memoria si aggiorna quando le cose cambiano. Secondo il riassunto della ricerca, i sistemi riusano spesso ricordi non più validi.
- [GEPA](https://arxiv.org/abs/2507.19457): un modello che legge i propri errori e propone istruzioni nuove, provate una per una, migliora con pochi tentativi. Serve però una misura affidabile.
- [Bekko Embedding](https://huggingface.co/blog/hotchpotch/bekko-embedding): un modello per cercare per significato in più lingue, da 124 MB. I numeri sono di chi l'ha fatto; sull'italiano parlato è da provare.
- [Prove di llama.cpp su computer vecchi](https://www.mgroeber.de/benchmarking-llamacpp-on-legacy-hardware-2.html), da cui viene la stima di velocità, e una [rassegna di modelli piccoli](https://www.popularai.org/p/best-cpu-only-local-llm-2026) che mette Qwen3.5 4B e Gemma 4 E4B fra i primi da provare. Non è una misura, e sull'italiano non abbiamo trovato confronti.

Degli articoli scientifici abbiamo letto solo il riassunto.

## Che cosa non è stato verificato

- Nessun modello è stato scaricato: velocità e qualità in italiano sono da misurare **prima** di decidere.
- Le 24 domande le abbiamo scritte noi, conoscendo i ricordi: il valore vero può essere più basso.
- Tre giorni di dati sono pochi, e in mezzo ci sono molte prove e cinque versioni diverse.
- Alcune frasi strane (un'infanzia inventata) sono della mattina del 25/12, prima del modello attuale: non sappiamo se succedano ancora.
