# Green Apple: che cosa migliorare

> Fotografia di allora. Molto è già stato corretto: lo stato di oggi è nel [README](../../README.md) e nella [parte tecnica](../tecnica.md).

Analisi del 23/12/2026, solo lettura: non è stato cambiato niente. Il codice letto è la 0.5 **in lavorazione**, non ancora pubblicata; `Volto.kt` è cambiato tre volte mentre lo leggevo, quindi le righe possono essersi spostate di poco.

## I 5 miglioramenti che consiglio per primi

1. **Voce che non resta mai muta.** Se Google non risponde, dopo 4 secondi parla la voce del telefono. Oggi può restare zitto fino a 2 minuti. (bug 1)
2. **Orecchio pronto subito dopo aver parlato.** Oggi, dopo ogni sua risposta, sente peggio per 8-14 secondi. (bug 2)
3. **Occhi vivi.** Palpebre che seguono lo sguardo, scatti veloci con la testa che segue piano, battito naturale, risata ad arco. Costa quanto oggi. (grafica A)
4. **L'emozione la sceglie Gemini, non un elenco di parole**, con 6 espressioni nuove: tenerezza, preoccupato, fiero, imbarazzato, confuso, affetto. (grafica B)
5. **Notte gentile.** Di notte si accende piano e poco, e resta più tranquillo. (bug 3)

## 1. Bug e punti deboli

### Certi, verificati nel codice

| N. | Che cosa succede | Dove | Correzione |
|---|---|---|---|
| 1 | **Può restare muto fino a 2 minuti.** Si passa alla voce Samsung solo se Google dà errore. Se Google resta appeso senza errore, il bot ha la faccia di chi parla ma non esce niente, e intanto non ascolta. | `Voce.kt:50-55`, `MainActivity.kt:192` | Se entro 4 secondi non arriva `onStart`, passare a `di(samsung)`. |
| 2 | **Dopo aver parlato sente meno.** L'amplificazione del microfono si regola anche sulla voce del bot, poi risale piano. Con un'eco di 6.000-10.000 nel microfono resta spenta 4-7 secondi e torna piena dopo 11-14; con 3.000, dopo 8. Colpisce proprio chi risponde a una sua domanda. | `Orecchio.kt:60`, `Logica.kt:22-28` | Non chiamare `alza` quando il modo è `FERMO`. Una riga. |
| 3 | **Di notte abbaglia.** Chi passa al buio lo sveglia alla luminosità piena impostata in plancia. | `MainActivity.kt:168` | La telecamera misura già la luce della stanza (`Logica.luce`), usata solo per riflessi e pupille: usarla anche per lo schermo. |
| 4 | **Una risposta lunga viene tagliata a 2 minuti**, per esempio una favola: il limite parte dall'inizio, non dall'ultimo suono. | `MainActivity.kt:192` | Contare dal momento in cui smette di arrivare audio. |
| 5 | **La faccia parla prima della voce.** Passa a «parla» quando arriva il testo, ma l'audio di Google arriva dopo. | `MainActivity.kt:271`, `Voce.kt:33` | Restare in «pensa» fino a `onStart`. Si fa insieme al punto 1. |
| 6 | **La prima sillaba spalanca sempre la bocca** e accende tutta la barra: il volume massimo riparte da quasi zero a ogni frase. | `Voce.kt:74, 78` | Ricordare il massimo della frase prima. |
| 7 | **Se il bot muore, in casa non lo sa nessuno.** Home Assistant non riceve alcun segno di vita. | `Casa.kt` | Ogni tanto scrivere l'ora in una voce di Home Assistant e avvisare se manca da 10 minuti. |
| 8 | **Sorride anche alle brutte notizie.** L'espressione dipende da poche parole; tutto il resto è «contento», anche «l'allarme è scattato». E «non posso» scatta anche dentro «non possono». | `Logica.kt:56-65` | Vedi grafica B. |
| 9 | **Pagina di accesso bloccata.** Se al primo accesso Home Assistant è spento, resta la pagina di errore finché non si riavvia l'app. Caso raro. | `MainActivity.kt`, `serveAccesso` | Ricaricare da sola la pagina in caso di errore. |
| 10 | **La chiave di accesso viaggia in chiaro** sulla rete di casa (http). Rischio basso, solo per chi è già sul Wi-Fi. | `Casa.kt:236` | Tenere per il bot un utente non amministratore. |

### Sospetti, da confermare sul telefono

| N. | Che cosa potrebbe succedere | Dove | Come verificarlo |
|---|---|---|---|
| 11 | **Un comando detto tutto d'un fiato perde l'inizio.** La conferma del nome arriva circa mezzo secondo dopo, ma si tengono solo gli ultimi 300 ms. | `Orecchio.kt:66` | Registrazione «Green Apple accendi la luce» senza pausa, con `--es senti`. Rimedio: tenere 800 ms. |
| 12 | **TV, tende o luci dell'albero lo tengono sveglio.** Basta che cambi il 3% dell'immagine. | `Logica.kt:101` | Contare nel diario i risvegli a casa vuota. Rimedio: due movimenti di fila per svegliarlo. |
| 13 | **Se Android chiude l'app a schermo spento, forse non riparte da sola**: il servizio è `START_NOT_STICKY`. | `Guardia.kt:34` | Chiudere il processo a schermo spento e aspettare. |
| 14 | **Pipeline sbagliata dopo un riavvio di Home Assistant.** Se l'elenco non è pronto, usa l'assistente predefinito fino al collegamento successivo. | `Casa.kt:118-126` | Riavviare Home Assistant e guardare il diario. |

**Batteria:** il telefono è del 2017 e resta sempre al 100% e al caldo, la condizione in cui le batterie vecchie si gonfiano. Consiglio una presa comandata che lo tenga fra il 40 e il 70%, e di controllare ogni tanto che il retro non si sollevi.

## 2. Il volto

### Che cosa lo fa sembrare ancora finto

- **Le palpebre non seguono lo sguardo.** Se guarda in basso, la palpebra resta ferma (`Volto.kt:273`). È il difetto che si nota di più.
- **Occhi troppo lenti.** Scivolano in circa un terzo di secondo (`:144` e seguenti); quelli veri scattano, ed è la testa a seguire piano.
- **Tutto si muove alla stessa velocità** (`:151`). La regola «prima sopracciglia e sguardo, poi le palpebre» oggi vale solo per sonno e risveglio.
- **Battito simmetrico** di 160 ms (`:148`). Quello vero chiude in fretta e riapre piano, e accompagna i cambi di sguardo.
- **Quando pensa, l'iride gira** a velocità costante e lo sguardo oscilla (`:144, 162`): sembra una macchina che carica.
- **Quando ride gli occhi restano socchiusi**, mentre una risata vera li chiude ad arco.
- **Annuisce a tempo fisso**, non nelle pause di chi parla.
- **Non respira**, e l'ora del giorno non cambia il suo umore.

Già a posto nella 0.5: ascolto con testa inclinata e cenni, bocca chiusa mentre ascolta, riflessi dalla luce vera della stanza, scenette di sonno e risveglio. Le ho tenute.

### Direzione proposta

**Una creatura notturna, dagli occhi umidi e profondi, che si muove come un essere vivo.** Occhi più grandi e rotondi, palpebre con volume, iride smorzata con la stella della mela e un anello caldo attorno alla pupilla, un riflesso a finestra. L'emozione si legge da sguardo, palpebre e sopracciglia; la bocca la rinforza soltanto.

Due versioni, da scegliere nell'anteprima alla riga **Viso**:

- **Solo occhi sul nero:** fedele alla scelta attuale, schermo quasi tutto spento.
- **In penombra:** il viso affiora appena dal buio, come velluto. È la più bella, ma costa di più e accende più schermo. Nella 0.5 un viso in penombra c'era ed è stato tolto: se è stata una scelta, vale la prima.

**A. Movimento.** Palpebre legate allo sguardo; occhi a scatto e testa lenta; battito 70 ms giù e 170 su; molle che superano di poco e tornano; cenni nelle pause; respiro; sguardo che ogni tanto si distoglie mentre parla.

**B. Emozioni.** Gemini mette all'inizio della risposta una parola fra parentesi, per esempio `[tenerezza]`; l'app la toglie prima di leggere e la usa per il volto. Se manca, resta l'elenco di parole di oggi. Nessun costo sul telefono.

**C. Supercar.** Alone attorno alle luci, scia che si spegne piano, cime che restano un attimo, due scie incrociate quando pensa.

## 3. Quanto pesa

Tempo per disegnare un fotogramma **su questo PC, senza scheda grafica**. Conta il rapporto fra le colonne, non il numero: sul Note 8 va misurato.

| Volto | Oggi | Solo occhi sul nero | In penombra |
|---|---|---|---|
| Occhi | 1,82 ms | 1,64 ms (0,9 volte) | 3,28 ms (1,8 volte) |
| Occhi e bocca | 1,56 ms | 1,48 ms (0,9 volte) | 2,92 ms (1,9 volte) |
| Bocca | 0,32 ms | 0,62 ms (1,9 volte) | 0,68 ms (2,1 volte) |
| Supercar | 0,48 ms | 1,2 ms (2,5 volte) | come a sinistra |

Il respiro obbliga a ridisegnare anche a riposo: 10 volte al secondo invece delle circa 7 di oggi. Regola per accettare la modifica: processore e chiamate riconosciute non peggiori di oggi, con le stesse registrazioni prima e dopo.

## 4. Piano

| Ordine | Che cosa | Effetto | Fatica | Costo sul telefono (stima) |
|---|---|---|---|---|
| 1 | Bug 1, 2, 4, 5, 6 | Grande | Piccola | Nessuno |
| 2 | Movimento (A) sugli occhi di oggi | Grande | Media | Circa come oggi |
| 3 | Notte gentile (bug 3) | Medio | Piccola | Nessuno |
| 4 | Emozioni da Gemini e 6 espressioni nuove (B, bug 8) | Grande | Media | Nessuno |
| 5 | Nuovo disegno, solo occhi sul nero | Grande | Media | Circa come oggi |
| 6 | Segno di vita in Home Assistant (bug 7) | Medio | Piccola | Nessuno |
| 7 | Prove sui sospetti 11-14 | Da vedere | Piccola | Nessuno |
| 8 | Supercar con aloni (C) | Medio | Piccola | 2-2,5 volte la barra di oggi |
| 9 | Viso in penombra | Grande | Media | Circa 2 volte gli occhi di oggi |

## Che cosa non ho verificato

- Niente è stato provato sul Note 8: i bug vengono dalla lettura del codice e, per il 2 e il 6, da un calcolo con le stesse formule.
- «Oggi» nell'anteprima è una copia delle formule di `Volto.kt`, non un filmato del telefono; il riflesso dalla luce vera della stanza lì è fisso.
- L'anteprima è stata provata in 504 combinazioni di volto, stato ed espressione, senza errori.

## Quali applico?

I primi 5, solo una parte, o tutto il piano? E per il viso: solo occhi sul nero o in penombra?
