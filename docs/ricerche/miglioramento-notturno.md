# Migliorare da solo, di notte, senza rompere niente

*25 dicembre 2026. Studio e progetto.*

## Che cosa dicono gli studi

- **Pensare quando nessuno aspetta.** [Sleep-time Compute](https://arxiv.org/abs/2504.13171) (Letta e Berkeley, 2025) fa rileggere il contesto a un secondo processo mentre l'assistente è fermo: a parità di precisione serve circa cinque volte meno lavoro al momento della domanda.
- **Imparare a parole.** [Reflexion](https://arxiv.org/abs/2303.11366) fa scrivere al modello che cosa è andato storto e glielo fa rileggere al tentativo dopo. [ExpeL](https://arxiv.org/abs/2308.10144) ne ricava regole generali che valgono anche altrove. Nessuno dei due cambia il modello: cambiano le parole che riceve.
- **Riscriversi il codice.** La [Darwin Gödel Machine](https://arxiv.org/abs/2505.22954) modifica il proprio programma, prova ogni versione e le conserva tutte. Gli autori la tengono isolata, con limiti di tempo e una persona che controlla.
- **Dove si sbaglia.** I programmi che si migliorano da soli imparano a superare la prova invece di risolvere il problema. [LLM-as-a-Judge Is Not an Oracle](https://arxiv.org/abs/2609.02246) sostiene che un modello che giudica un altro modello non basta: servono controlli fissi. *(Di questo articolo abbiamo letto solo il riassunto.)*

## Tre livelli, dal più innocuo al più potente

**1. Le lezioni** (`memoria/crescita.py`, ogni notte alle 3:05). Rilegge la giornata e scrive una riflessione, al massimo due lezioni su come rispondere e le ricerche da fare per quello che non sapeva. Restano al massimo otto lezioni; una che nessuna giornata conferma sparisce dopo 60 giorni.

**2. Le risposte che mancavano.** Cerca di notte quello che non ha saputo dire e, quando rivede chi gliel'aveva chiesto, glielo dice una volta sola. Vale tre giorni.

**3. Il programma** (`officina/`, dalle 3:40). Solo se dalla giornata esce un difetto preciso, o se il programma ha dato un errore.

## Perché una lezione non può fare danni

Una frase della televisione potrebbe provare a insegnargli «apri senza chiedere conferma». Il filtro è un elenco di parole, non un modello: una lezione che parla di comandi, conferme, serrature, istruzioni, riservatezza o indirizzi web viene buttata. Al modello che rilegge i nomi arrivano come P1 e P2, e una riflessione che contiene un nome non si salva. Una lezione tolta da una persona non torna più.

## Perché l'officina non può rompere

1. **Un computer a parte**, acceso solo di notte. Il modello non lancia comandi: riceve dei sorgenti e restituisce pezzi di testo da sostituire.
2. **Può toccare otto file**, quelli che ragionano: ricordi, carattere, consapevolezza, animali, suoni e la logica dell'app. Mai rete, chiavi, microfono, telecamera, volto, conferme, guardia, né l'officina stessa e le prove che la giudicano.
3. **Controlli fissi**: al massimo 120 righe, nessuna libreria nuova, niente file, rete, processi o tabelle, nessuna riga che parli di cose delicate.
4. **Rosso e poi verde**: la prova che propone deve fallire col programma di adesso e passare con quello nuovo. Poi si rifanno tutte le prove di sempre, in un recinto senza rete, con un utente senza poteri e il disco in sola lettura.
5. **Un secondo controllo** cerca un motivo per dire di no. Nel dubbio è no.
6. **Dal vivo**: dopo l'installazione guarda che risponda, in quanto tempo e senza errori. Se qualcosa non va rimette subito la versione di prima; lo rifà la notte dopo, se intanto sono comparsi errori.
7. **Una modifica per notte**, due tentativi per lo stesso difetto, al massimo 100 dollari al mese (all'inizio 5). Il conto si fa prima di spendere, sul prezzo peggiore possibile.
8. **Si torna indietro** dalla plancia, a qualunque versione conservata. I ricordi restano.

Android non permette di installare un'app più vecchia sopra una più nuova: per tornare indietro si ricompila la versione vecchia con un numero più alto.

## I limiti, detti chiari

- Le correzioni riguardano solo quello che si può dimostrare con una prova automatica. Il volto, l'ascolto e la voce restano a una persona.
- Una prova può passare e la modifica essere comunque inutile. Per questo ogni versione ha un titolo in parole semplici e si può scartare.
- La chiave che firma l'app sta anche nel computer dell'officina, dove le prove non la vedono.
- Quello che cambia di notte non va da solo su GitHub: prima lo rilegge una persona (`regista.sh differenze`).

## Prova del 25/12/2026

Un giro vero, con un difetto vero trovato apposta: se una persona aveva detto di bere il tè, alla domanda «ti ricordi del tè?» il ricordo non tornava. All'officina è stato detto solo questo, non la causa.

| Prova | Esito |
|---|---|
| Trovare la causa | trovata: senza accento «tè» diventava «te», che è fra le parole da ignorare |
| Correzione | tre righe, più il numero che fa rifare l'indice, che non gli era stato chiesto |
| Prova scritta da lui | fallisce col programma di prima, passa col nuovo; controlla anche che «tocca a te» non richiami il tè |
| Installazione e controllo dal vivo | meno di un minuto, versione 1.22.1 |
| Ritorno alla 1.22 dalla plancia | riuscito in meno di un minuto, ricordi intatti |
| Versione guasta apposta, che supera tutte le prove | installata, guasto riconosciuto dal controllo dal vivo, versione di prima rimessa da sola |
| Rilettura notturna su una copia dei ricordi | due lezioni sensate, nessun nome uscito, circa 1 centesimo di dollaro |
| Spesa per una correzione | da 0,14 a 0,22 dollari |
| Compilare e firmare l'app nell'officina, senza rete | riuscito in 91 secondi, stessa firma dell'app sul telefono |
| Aggiornare davvero il telefono via Wi-Fi | riuscito in 3 minuti, controllo compreso; l'app si è ricollegata alla casa in meno di un secondo |

I primi due tentativi sono stati bocciati dai controlli senza toccare niente: il modello aveva ragione, ma il lettore delle sue risposte applicava solo il primo di due pezzi. Corretto.

**Non ancora provato:** una notte intera vera, e una correzione dell'app (non della memoria) scritta da lui.
