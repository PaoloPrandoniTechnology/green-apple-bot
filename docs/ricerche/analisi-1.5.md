# Analisi completa della 1.5, e che cosa può diventare

*24 dicembre 2026. Letto tutto il codice (app, memoria, Home Assistant, plancia), il diario di due giorni d'uso e i registri. Le correzioni sono nella 1.6.*

## I difetti trovati e corretti

**I più seri**

| Difetto | Che cosa succedeva |
|---|---|
| La sveglia era un «allarme» | 14 sveglie su 14 davano un avviso importante. Ora 0; le sirene restano riconosciute 12 volte su 14 |
| Avvisi persi | un evento importante durante una caduta del Wi-Fi spariva. Ora aspetta e parte appena torna |
| Avvisi tenuti da parte persi al riavvio | ora restano salvati, con l'ora vera |
| Diceva «l'ho detto» senza averlo detto | di notte, a schermo coperto. Ora risponde la verità, e Home Assistant avvisa in un altro modo |
| «Dimenticami» non arrivava alle copie | i ricordi cancellati restavano nelle copie di sicurezza. Ora si puliscono anche quelle |
| La memoria si fermava durante un invio lento | una foto grande su una rete lenta bloccava tutti gli altri |
| Il lavoro della notte moriva per un errore | e il carattere smetteva di crescere fino al riavvio |

**Gli altri**

- Dopo una sua domanda senza risposta restava in ascolto; ora torna tranquillo.
- A chi non diceva il nome lo richiedeva ogni dieci minuti; ora ogni tre ore.
- Una foto chiesta prima poteva rispondere alla domanda dopo.
- «Questo è il gatto che…» imparava un gatto di nome «che»; il nome deve essere un nome.
- La diretta spegneva e riaccendeva la telecamera quando si aggiungeva l'audio; la plancia dava la colpa sbagliata quando cadeva.
- Se la trascrizione di Google falliva due volte il bot aspettava lo stesso fino in fondo.
- Se l'app si chiudeva per un errore non ne restava traccia: ora è nel diario.
- A riposo disegnava 20 volte al secondo anche movimenti lentissimi; ora 10-13, e i battiti di ciglia restano fluidi.
- Un'icona della plancia (`shield-eye`) non esiste in Home Assistant e lasciava un buco.

## Le misure

Due giorni di diario:

| | A metà delle volte entro | 9 volte su 10 entro |
|---|---|---|
| Trascrizione (Google) | 0,8 s | 1,6 s |
| Risposta (Gemini) | 0,7 s | 3,8 s |
| Da quando smetti di parlare a quando parla lui | **2,3 s** | **7,7 s** |

- 63 trascrizioni su 373 non sono riuscite al primo colpo (17%): quasi sempre rimedia la riserva.
- Processore: **35%** di un core quando dorme, cioè quando aspetta il suo nome; **105%** da sveglio con la guardia accesa. L'obiettivo resta sotto 100, e da sveglio non è ancora raggiunto. La
  percentuale dipende anche dalla frequenza del processore, che cala quando c'è poco da fare: lo stesso ascolto segnava 22% e poi 27%. In quella condizione ha risposto a 5 frasi su 5.

## Che cosa ne è stato fatto (1.7)

| Proposta | Com'è finita |
|---|---|
| 1. Batteria | rimandata: manca la presa comandata |
| 2, 3. Chiedere che suono è, insegnare a voce | fatte |
| 4. Risposte lente | le luci le capisce Home Assistant da solo: **0,7 secondi** fra la frase capita e la voce. Per il resto pesano le attese di Google: la riserva parte dopo 1,4 secondi invece di 1,6 |
| 5. Vetri | da 26 a 31 su 39, nessun falso su 120 ([misure](guardia.md)) |
| 6, 7. Condizioni, mattino | fatte |
| 8. Parola di attivazione | due «quasi» ravvicinati valgono una chiamata. Nel diario: 13 chiamate riuscite, 4 mancate per poco |
| 9. Processore | sveglio e tranquillo con qualcuno davanti: 61-76% (era 105%). Mentre parla qualcuno supera ancora il 100% |
| 10. Registro | corretto |
| 11, 12. Collo, secondo microfono | più avanti |

Tempi rifatti su 268 risposte vere: a metà 3,5 secondi, 9 su 10 entro 7,4. Far partire la voce dalla prima frase, prima che la risposta sia finita, è stato scartato: si guadagna poco e potrebbe dire «fatto» prima di averlo fatto.

## Come può migliorare

In ordine di quanto si sente la differenza rispetto alla fatica.

**Da fare per primi**

1. **Proteggere la batteria.** Sta sempre al 100% attaccato alla corrente: su un telefono del 2017 è il modo più sicuro per gonfiarla, e può essere pericoloso. Basta una presa comandata che
   la tenga fra 40 e 80%: Home Assistant conosce già la carica. Serve scegliere una presa.
2. **Chiedere che suono è.** Se sente più volte lo stesso suono sconosciuto, chiede «che cos'è questo suono che sento spesso?». Impara da solo che cosa gli manca. Il confronto delle note c'è già.
3. **Insegnare a voce.** «Impara questo suono: è il forno», senza aprire la plancia.
4. **Le risposte lente.** Una volta su dieci si aspettano più di 7 secondi. Per i comandi più comuni («accendi la luce della sala») Home Assistant sa capire da solo in pochi centesimi: Gemini
   solo se non capisce. Va provato bene: un comando non deve mai partire due volte.

**Poi**

5. **I vetri rotti**: ne riconosce 9 su 16. Si può unire il colpo secco iniziale al giudizio di YAMNet.
6. **Reazioni con condizioni**: «solo se non c'è nessuno», «solo di notte».
7. **Il riassunto del mattino**: chi è passato e che cosa ha sentito, in due frasi.
8. **La parola di attivazione** tarata sulle voci di casa, con le chiamate mancate segnate nel diario.
9. **Processore da sveglio** sotto un core: cercare i visi meno spesso quando la scena non cambia.

10. **Il registro**: il file dei timer (`assistente.yaml`) scrive avvisi innocui sulle chiavi ripetute a ogni ricarica. Si corregge scrivendo ogni voce per intero, alla prossima modifica del file.

**Più avanti**

11. Il collo motorizzato, perché si giri verso chi parla.
12. Un secondo microfono in un'altra stanza, per citofono ed elettrodomestici lontani.

**Che cosa non fare**: registrare le voci, far decidere a un suono una cosa delicata, aggiungere altri segni sul volto. Lo sguardo basta.
