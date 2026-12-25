# Da robot che chiacchiera ad assistente di casa

Analisi e progetto della versione 1.4 (24/12/2026). La richiesta: accesso a tutte le funzioni di casa tranne le posizioni, conferma prima delle operazioni sensibili, timer, avvisi su quello
che succede e sulle anomalie.

## Che cosa mancava, e la scelta

| Che cosa | Scelta | Perché |
|---|---|---|
| Vedere e comandare tutto | Assist di Home Assistant per luci, prese, tende, clima; `bot_regola` per modalità, valori e orari, che Assist non sa scegliere | si usa quello che c'è già, si aggiunge solo il pezzo mancante |
| Posizioni | Mai esposte: il robot non le ha, quindi non può dirle nemmeno per sbaglio | un divieto scritto nelle istruzioni si aggira, un dato che non c'è no |
| Operazioni sensibili | Etichette «Delicato» e «Delicato da acceso» in Home Assistant. `bot_delicato` **prepara soltanto**; il sì lo riconosce l'app, non Gemini, entro un minuto e mezzo | un modello linguistico può convincersi di aver avuto un sì |
| Una frase sentita per caso | Per le operazioni delicate non basta: chi parla deve averlo chiamato o essere riconosciuto | la televisione non deve aprire un cancello |
| Timer e promemoria | Cinque timer veri di Home Assistant, che sopravvivono ai riavvii | quelli di Assist vivono nel dispositivo e l'app non li vede |
| Avvisi | Le notifiche del telefono scelte vengono dette anche a voce; se non c'è nessuno davanti le tiene da parte | un avviso detto a una stanza vuota è perso |
| Anomalie | Dispositivo importante muto, casa troppo fredda o calda, consumo notturno fuori dal solito, robot spento | nessuno guardava questi casi |

Un comando non può partire due volte: si ripete solo la trascrizione, mai la domanda. Dopo un'azione delicata il robot controlla lo stato e dice «fatto» solo se è vero.

## Provato e non provato

Provati: timer messi, annullati e scaduti, conferme sì e no, comandi, regolazioni, istruzioni con le frasi della TV. **Non provati dal vivo**: gli avvisi tenuti da parte per chi rientra, il rifiuto della conferma
a chi non è riconosciuto, l'annuncio insieme agli altoparlanti. Nessuna prova ha mosso serrature o cancelli veri.

## Errori trovati provando

- «Annulla tutti i timer» lo capiva Home Assistant prima di Gemini, e annullava i timer sbagliati: ora c'è una frase dedicata ([`frasi.yaml`](../../home-assistant/frasi.yaml)).
- «È» in fondo a una frase non era riconosciuta come parola intera, e l'apostrofo curvo spezzava le frasi.

## I timer che non si sentivano (1.13)

Il 25/12/2026 un timer è scaduto senza che nessuno se ne accorgesse. Cause trovate:

| Causa | Rimedio |
|---|---|
| L'avviso era una frase sola, detta una volta | un allarme che suona e ripete per un minuto, finché qualcuno non lo ferma |
| Con qualcuno davanti l'avviso non andava mai al telefono | se nessuno lo ferma, dopo 70 secondi va anche lì |
| Un timer avviato dalla plancia non aveva un nome e veniva ignorato | riceve il nome «timer» |
| Un timer annullato lasciava il suo nome, e al riavvio diceva «tempo scaduto» | il nome si toglie quando si annulla |
| Il volume del telefono era rimasto a zero dopo una prova | la versione di prova è muta da sola e non tocca più il volume di casa |

Provati in silenzio sul telefono: timer a voce e dalla plancia; stop col tocco, a voce nella pausa, a voce sopra la frase, dalla plancia; frase della televisione (non lo ferma); notte (solo la faccia); fine da solo dopo un minuto.

## Fonti

- Home Assistant: [Assist e strumenti per i modelli](https://developers.home-assistant.io/docs/core/llm/), [Google Gemini](https://www.home-assistant.io/integrations/google_generative_ai_conversation),
  [timer](https://www.home-assistant.io/integrations/timer/), [codice 2026.12.3](https://github.com/home-assistant/core/tree/2026.12.3).
