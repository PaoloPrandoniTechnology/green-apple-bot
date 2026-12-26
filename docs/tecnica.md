# Green Apple, la parte tecnica

Per chi vuole cambiare il codice: file, prove e misure. Gli schemi e le formule sono in [come è costruito](architettura.md); che cos'è e come si installa nel [README](../README.md).

App Android in Kotlin, scritta da zero. L'idea viene da [Orbit](https://github.com/dinosaurmike/Orbit); il codice è tutto nostro.

> Stato al 26/12/2026: versione 1.25 installata sul Note 8 e collegata a Home Assistant. **Da fare:** provare a voce la 1.20 (voce nuova, stanza, interruzione), confermare l'interruzione con una persona vera a volume normale (al computer, su una registrazione vera, 9 dB e 5 voci su 6), taratura con le voci di casa
> sulla mensola vera (parola di attivazione e riconoscimento della voce), verso dello sguardo (destra/sinistra) da controllare.

## Come funziona

1. Il telefono ascolta sempre. Quando dorme l'audio **resta nel telefono**: Vosk cerca solo la parola di attivazione ("Green Apple"). Quando è sveglio basta parlare.
2. Quando la sente, manda la frase a Home Assistant (pipeline Assist **Green Apple**): Gemini la trascrive, Claude Haiku risponde (dalla 1.18; Gemini di riserva)
   e se serve comanda la casa. Vede solo le entità esposte ad Assist.
3. La risposta torna a voce, con occhi, bocca o lineette che si muovono a tempo. Se il bot fa una domanda, riascolta da solo.
4. La telecamera frontale vede chi passa: il bot si sveglia e lo segue con lo sguardo. Le immagini restano nel telefono, tranne le foto degli eventi
   ([guardia](#la-guardia-e-la-diretta-dalla-15)) e quelle per Gemini ([vista](#la-vista-dalla-14)), ognuna col suo interruttore. Se non vede nessuno per 10 secondi si addormenta e, passato il tempo di spegnimento del telefono (10 secondi),
   lo schermo si spegne del tutto. Microfono e telecamera restano accesi: lo risveglia chi passa o chi lo chiama per nome.

**Chi è?** (`Volti.kt`, dalla 0.7): appena sveglio guarda il viso due volte al secondo. Con due conferme saluta per nome; dopo cinque sguardi
che non somigliano a nessuno chiede «come ti chiami?» e impara. Saluta la stessa persona al massimo ogni 10 minuti, e di notte
solo con gli occhi. Serve un po' di luce e il viso di fronte, entro circa un metro e mezzo. Il nome detto passa da Google come ogni
altra frase; l'impronta del viso no, resta nella cartella privata dell'app. «Dimentica Marco» toglie una persona, «dimenticami» chi ha davanti.

Finché la persona resta lì ricontrolla ogni 4 secondi: due visi di fila che non somigliano e ricomincia da capo, così i ricordi di uno non vanno a un altro.
Chi si presenta con un nome già preso ma con un altro viso viene rifiutato.

**Di chi è la voce?** (`Voci.kt`, dalla 1.1): mentre la persona parla, Vosk ricava dal timbro 128 numeri. Impara solo quando il viso dice chi è, da
almeno 4 frasi; riconosce dopo 2 frasi, se somigliano almeno 0,60 (0,65 se davanti c'è un viso sconosciuto) e staccano la seconda persona di 0,15.
Con «sì» e «no» non ci prova: serve quasi un secondo di voce. Ai numeri si toglie la «voce media» (`voce-media.txt`), se no tutti si somigliano.

| Prova del 23/12/2026, due frasi, solo voci sintetiche | Di casa riconosciuti | Estranei presi per uno di casa |
|---|---|---|
| 17 voci pulite, soglia 0,60 | 100% | 0,1% |
| 14 voci con eco e fruscio, soglia 0,60 | 100% | 0,2% |
| Le stesse con eco, soglia 0,50 | 100% | 6% |
| Sul telefono, 8 voci con eco, app vera | 56 su 56 | 0 su 168 |

Due persone di casa non sono mai state scambiate. Con voci vere sarà un po' peggio: il diario scrive quanto somigliano le frasi (`timbro: … somiglia 0,xx`,
mai i nomi) per ritoccare le soglie. Vosk deve usare tutto il vocabolario: con la lista corta scambiava le parole per rumore e riconosceva 3 frasi su 12.
Pesa circa 0,1-0,4 secondi a fine frase, mentre si aspetta comunque la trascrizione.

Si può anche toccare lo schermo per parlare. Spento col **tasto** del telefono, invece, resta spento anche se passa
qualcuno: si riaccende chiamandolo per nome o col tasto. Per non farsi sentire c'è l'interruttore del microfono in plancia.

**Tempi**: dalla fine della frase alla risposta passano 3-5 secondi. La trascrizione (`Green Apple STT`) usa
`gemini-3.1-flash-lite` con ragionamento **minimo**: con le impostazioni consigliate erano 4-8 secondi. Risponde `claude-haiku-5-5` (agente `Green Apple Haiku`, ragionamento adattivo, sforzo basso): perché, misure e come tornare a Gemini in [`ricerche/haiku.md`](ricerche/haiku.md).
La trascrizione gratuita di Google ogni tanto resta appesa senza dare errore (2 volte su 5 il 23/12/2026). Per questo la
trascrizione e la domanda a Gemini sono due richieste separate: se il testo non arriva in 1,4 secondi parte una seconda
trascrizione della stessa frase, dopo altri 1,5 una terza, e vince la prima. Il testo va a Gemini una volta sola, quindi un
comando non può partire due volte.

**Quando qualcosa cade**: senza Home Assistant il bot diventa grigio, dopo qualche minuto si addormenta e si ricollega da solo,
senza accendere lo schermo di notte. Microfono e telecamera si riaprono da soli e restano spenti finché Home Assistant non
conferma i loro interruttori. Un tocco sullo schermo lo zittisce mentre parla. Una parola di attivazione che Vosk non conosce
viene rifiutata con un avviso sullo schermo, e resta valida la precedente.
Se la voce di Google non parte entro 4 secondi, subentra quella del telefono.
Se Google è sovraccarico, resta muto per 6 secondi o il limite gratuito del modello è finito, domanda e trascrizione passano da sole alla pipeline **Green Apple riserva**
(risponde `gemini-3.5-flash-lite`, trascrive `gemini-3.5-transcribe`: gratuiti, limiti separati) e per dieci minuti si parte da quella: dalla 1.19 con due conti separati, uno per la trascrizione (`sttScortaFino`) e uno per le risposte (`scortaFino`). Tornando dalla riserva a Claude la conversazione ricomincia, se no dà errore 400 ([perché](ricerche/haiku.md)).
La stessa frase non torna mai al modello che l'ha appena rifiutata (`Logica.altroModello`, dalla 1.15): prima, a limite finito, la prima frase ogni dieci minuti andava persa.
Il limite gratuito è di **500 richieste al giorno per modello** e si azzera verso le 9: dalla 1.18 una frase ne usa una sola, per la trascrizione, di più quando è lenta (prima almeno due). Il 25/12/2026 l'ha finito un banco di prova da 347 domande.
 Se il primo modello aveva già toccato la
casa non si ripete niente.

Se qualcosa va storto lo dice a voce: non ha capito, Gemini non ha voluto rispondere, oppure non ha risposto in 25 secondi. Se
in quel momento aveva già mandato un comando dice di controllare, invece di «riprova».

**Sempre acceso** (`Guardia.kt`, dalla 0.5): un servizio con notifica tiene vivi microfono e app a schermo spento. Senza, il 23/12/2026
Android l'ha chiusa dopo 70 minuti dietro la finestra degli aggiornamenti Samsung. Il tasto Indietro non la chiude più, e se
un'altra finestra la copre (aggiornamenti, Bixby) torna davanti dopo 2 minuti, o subito se la si chiama. Per usare il telefono più
a lungo: `adb shell am force-stop org.prandoni.bot`.

## Il diario

`adb shell cat /sdcard/Android/data/org.prandoni.bot/files/diario.txt`: stati, errori e sicurezza di ogni chiamata, anche di quelle
mancate per poco («quasi chiamato»), per tarare `SOGLIA`. Mai quello che si dice in casa. Oltre 500 kB riparte e il
precedente resta in `diario-vecchio.txt`. Quello di Android si cancella dopo circa due ore e mezza.

## Il volto

Tutto disegnato dal codice (`Volto.kt`): iride a fibre sfumata, palpebre con volume, labbra, guance. Nel volto **Occhi e bocca** c'è anche la pelle, che
sfuma nel nero; negli altri lo sfondo è nero. Il colore scelto tinge l'iride, e appena il bordo del viso. Pelle, iride e aloni sono immagini preparate una
volta e riusate.

- **Espressioni**: 18, una per riga in `Umore` (`Logica.kt`), ognuna con 25 muscoli dal nome chiaro. A riposo cambiano da sole; mentre parla
  dipendono da quello che dice (`Logica.umore`). Muscoli, tempi e microespressioni vengono da uno studio: [`espressioni.md`](espressioni.md).
- **Ascolto**: bocca chiusa, occhi aperti, testa inclinata, cenni con un battito lungo, sopracciglia che seguono la voce di chi parla.
- **Sonno e risveglio**: `SONNO` e `RISVEGLIO` in `Volto.kt`, un fotogramma chiave per riga. Solo con lo sguardo; nei volti con la
  bocca c'è anche lo sbadiglio. Se lo si chiama per nome il risveglio va al doppio della velocità.
- **Riflesso**: la telecamera ridotta a 80×60 punti, deformata come su una sfera (`rifletti`). La forza segue la luce
  vera della stanza, si adatta in qualche secondo e ha un limite, così non copre mai l'iride (`Logica.riflesso` ed `esposizione`). In una stanza buia o a telecamera spenta non c'è nessun riflesso.
- **Bocca**: un solo disegno di labbra, aperto, largo, storto o tremante secondo l'espressione, che segue il volume della voce.

Il disegno va tenuto **leggero**: quando occupava più di un core il telefono sentiva 1 chiamata su 3. Per questo si disegna a
metà risoluzione e solo quando qualcosa si muove: 30 volte al secondo mentre parla, ascolta o pensa, 20 a riposo, 10-13 se il movimento è lentissimo (dalla 1.6). Fino alla 1.1 ogni ritocco da fuori
aggiungeva un ridisegno che non finiva più: ora l'appuntamento è uno solo (`fra`). Percentuale di un core, app in prova sul Note 8, 24/12/2026:

| | 1.1 | 1.2 |
|---|---|---|
| Parla, Occhi | 121% | 103% |
| Parla, Occhi e bocca | 113% | 115%, con la pelle |
| Riposo, Occhi e bocca | 86% | 75% |
| Pensa, Occhi e bocca | 109% | 115% |

## Come sta (dalla 1.2)

`Corpo` in `Logica.kt` raccoglie quello che il telefono misura davvero: batteria e carica, temperatura, telecamera, luce, collegamento appena tornato, se
l'hanno mosso, da quanto è sveglio. Serve a tre cose:

- **Conversazione**: accanto alla domanda va una riga `[corpo]`, così a «come stai?» non inventa. Va a Gemini insieme alla frase.
- **Comportamento**: al 20% senza corrente ha la faccia stanca, schermo più basso, niente sottofondo e non attacca discorso. Chiede la carica al 20% e al
  10%, una volta ciascuna; sopra 45 gradi chiede un posto più fresco; quando lo attaccano ringrazia. Parla solo di giorno, se ha qualcuno davanti e non sta
  facendo altro (`comeSto`).
- **Guasti**: chiamato per nome senza collegamento lo dice, invece di restare muto.

**Parlavano con lui?** Una nota accanto alla frase (`[corpo]`, ma anche `[memoria]`, che c'era già) convinceva Gemini che la frase fosse per lui: ha risposto
a 4 frasi estranee su 6, contro 0 su 3 senza note. Per questo a quello che sente senza essere chiamato si aggiunge in fondo `Logica.PER_ME`: 5 casi giusti
su 5. Sono poche prove: da ricontrollare nell'uso vero. Ogni tanto Gemini imita le note e ne scrive una sua: `Logica.senzaNote` la toglie prima della voce.

Prove: `--es carica 18` finge la batteria staccata al 18% (con l'app già aperta), `--es carica vera` torna a quella del telefono.

## Il carattere (dalla 1.3)

Vive nel [server della memoria](../memoria/README.md), non nell'app. Scelte, numeri e prove: [progetto del carattere e della memoria](ricerche/progetto-carattere-e-memoria.md).

- `/ricorda` restituisce, oltre ai ricordi, la nota `[carattere]` (tratti in parole, umore, confidenza, una curiosità) e l'umore da −1 a 1. L'app la mette accanto alla frase.
- `/evento` riceve quello che gli succede: carezza, dito nell'occhio, urto, scossone, batteria scarica, caricatore attaccato. Senza evento restituisce solo l'umore, che l'app chiede ogni 10 minuti a riposo.
- `Logica.facce` sceglie le facce a riposo secondo l'umore. Senza server restano quelle di sempre.
- Quando non deve fare domande (chi parla va via, non vuole rispondere, il bot ne ha appena fatta una) lo scrive la nota: con le sole istruzioni Gemini le faceva lo stesso.
- `Logica.senzaNote` toglie la nota se Gemini la copia nella risposta.

## L'assistente di casa (dalla 1.4)

Perché è fatto così: [assistente di casa](ricerche/assistente-di-casa.md). In Home Assistant: [`assistente.yaml`](../home-assistant/assistente.yaml) (timer, avvisi, conferme),
[`regola.yaml`](../home-assistant/regola.yaml) (modalità, valori, orari), [`frasi.yaml`](../home-assistant/frasi.yaml). Le etichette **Delicato**, **Delicato da acceso** e **Regolabile** decidono che cosa si può fare e come.
Un avviso arriva all'app con l'evento `bot_avviso`; l'app risponde `bot_ricevuto` dicendo se davanti c'è qualcuno, e se non c'è lo script `bot_avvisa` manda `bot_non_visto`.

### I timer che suonano (dalla 1.13)

- `bot_timer_scaduto` chiama `bot_avvisa` con `allarme: true`: accende `input_boolean.bot_allarme` e l'app suona a giri (`allarme` in `MainActivity.kt`): `Suoni.ALLARME`, la frase, 5 secondi di silenzio in cui ascolta, per un minuto. Spegnere l'interruttore lo ferma, quindi vale anche dalla plancia.
- Durante lo squillo (2,5 secondi su 10) non sente: «basta» va detto nella pausa o sopra la frase. Se qualcuno sta parlando il giro dopo aspetta, al massimo 4 secondi (`parlaQualcuno` in `Orecchio.kt`).
- Con qualcuno davanti Home Assistant aspetta 70 secondi prima di `bot_non_visto`; senza nessuno, o di notte, lo manda subito.
- `bot_timer_nome` dà un nome ai timer avviati dalla plancia e lo toglie a quelli annullati: senza nome un timer scadeva in silenzio, e un nome rimasto faceva dire «tempo scaduto» al riavvio.
- **Prove**: manda a mano solo l'evento `bot_avviso` con `allarme: true`. Un timer vero, senza nessuno davanti, avvisa telefono e altoparlanti.
- Dopo un riavvio di Home Assistant cerca le automazioni `unavailable`: il controllo della configurazione non vede un modello Jinja sbagliato.

## La vista (dalla 1.4)

`Cose.kt`: NanoDet con OpenCV, circa 200 ms per immagine, e impronta del mantello dei gatti. Le foto per Gemini passano da `copri` (visi coperti), poi
`script.bot_guarda` ([`vista.yaml`](../home-assistant/vista.yaml)); Home Assistant le cancella appena arriva la risposta. Tutto spento se `input_boolean.bot_foto` è spento. Prove: [vista](ricerche/vista.md).

## Gli animali di casa (dalla 1.10)

Scelte e misure: [gli animali di casa](ricerche/gatti.md). Il server tiene tutto in `memoria/animali.py`: scheda, esempi del mantello, passaggi. I loro ricordi stanno in `fatti`, col nome dell'animale al posto
della persona, e valgono per tutti (`DI_TUTTI`). `presenta()` capisce «il gatto nero si chiama …» senza passare da Gemini, così il nome è salvo subito.
Il telefono prende nomi e colori da `/suoni` (`Cose.noti`), decide in `Logica.gatto` e manda i passaggi a `/animali/visto`; la foto di un evento porta con sé l'impronta, così in plancia basta toccare il nome.
Un evento con un nome apre o allunga il passaggio, quindi la foto ci sta sempre dentro. `sicuro` = 2 vuol dire confermato da qualcuno; gli sbagli stanno in `mantelli` con `animale` = 0, vanno al telefono come `falsi` e li usa `Logica.falso`.
In Home Assistant la carta `bot-gatti` e `cerca_assenti` in `bot_occhi`, ogni 10 minuti e solo con la guardia accesa. Il server sa accordare solo i nomi che finiscono in «a» («è passata Luna»).

## La guardia e la diretta (dalla 1.5)

Scelte e misure: [la guardia](ricerche/guardia.md).

- `Vedetta.kt` decide che cosa è un evento (senza Android, provata da `LogicaTest`). `Rumori.kt` ascolta: sei secondi in memoria, una finestra ogni mezzo secondo se c'è un po' di rumore, YAMNet con OpenCV; se c'è una voce butta l'audio.
- L'evento va al server della memoria (`/guardia`), e a Home Assistant come evento `bot_evento` senza foto né suono, per gli avvisi. Il server risponde a `/ricorda` anche con gli eventi, se la domanda li riguarda.
- [`bot_occhi`](../home-assistant/bot_occhi/) è un'integrazione di Home Assistant: porta eventi e diretta alla plancia, solo agli utenti collegati a una persona. Il bot trasmette con un utente amministratore collegato a una persona. La carta è `bot-occhi.js`.
- Diretta: WebSocket, primo byte di ogni pezzo 1 immagine, 2 immagine capovolta, 3 suono (16 kHz, 16 bit). `bot_diretta` si ripete ogni 10 secondi: se per 25 non arriva, l'app chiude da sola.
- Prove (versione debug): `--es prova RIPOSO --es rumori x` passa i WAV della cartella esterna `suoni/`; `--es diretta video|audio|tutto` guarda la propria diretta per 9 secondi e conta i pezzi.

## I suoni insegnati (dalla 1.6)

Metodo e misure: [insegnargli un suono](ricerche/suoni.md).

- `Campioni.kt`: `Note` trasforma due secondi in 62×117 numeri e li confronta; `Udito` decide (sicuro da 0,75, forse da 0,55) e prende gli esempi. Lavora solo con la guardia accesa (o mentre impara), e tace mentre il bot parla. Gli esempi stanno nel server della memoria, una copia delle impronte nel telefono.
- Il server (`suoni.py`, `62 * 117` anche lì) tiene elenco, esempi, correzioni e reazioni. L'app manda `bot_suono` solo se è sicura; la reazione la esegue `bot_occhi`, che ricontrolla tutto: solo luci, scene e script senza etichette delicate.
- Eventi di Home Assistant: `bot_impara` (id, 0 = smetti), `bot_imparo` (a che punto è), `bot_suoni` (rileggi l'elenco), `bot_suono` (riconosciuto). La carta è `custom:bot-suoni`, nello stesso `bot-occhi.js`.
- Prove (versione debug): `--es impara <id>` e poi `--es senti file.wav` con `file.wav` in `files/frasi`. Se cambi le note o le soglie rifai il banco: `BANCO=cartella ./gradlew testDebugUnitTest --tests '*CampioniTest*'`.

## Le canzoni (dalla 1.12)

Scelte e misure: [riconoscere le canzoni](ricerche/musica.md).

- `Musica.kt`: `Musica` tiene gli ultimi 12 secondi del microfono, solo in memoria e solo con `input_boolean.bot_musica` acceso (non mentre il bot parla); `Suona` decide dai voti di `Rumori` se c'è musica e nessuno parla; `Pazienza` dice quanto aspettare fra una domanda e l'altra.
- **Musica mentre si parla** (dalla 1.13): `Orecchio` non prende per una frase il canto se `Rumori` sente musica e nessun parlato. La canzone nuova aspetta in `DaDire` finché la conversazione è finita, poi la dice; scade se passa troppo tempo. Misure in [musica](ricerche/musica.md).
- A richiesta: `Logica.canzone` riconosce la domanda nel telefono, senza Gemini, e solo da chi è `fidato()`. Ascolta altri 5 secondi in silenzio, e se non la trova riprova una volta. Le canzoni di prima («che canzone era?») sono ricordi: le racconta Gemini con la nota di `ricordo` in `musica.py`.
- Server: `/musica` riceve il WAV e lancia `riconosci.py` in un processo a parte, col Python di `/opt/memoria/shazam` (ShazamIO 0.9.0, circa 40 MB, solo se installato con `MUSICA=si`), **fuori dal blocco** del database. `musica.py` conferma, toglie i doppioni e scarica la copertina, solo da `mzstatic.com`.
- Plancia: carta `custom:bot-musica` in `bot-musica.js` (un file suo, con il suo `?v=`), dati da `/api/bot_occhi/musica/…`.
- Nel diario solo «musica: forse», «salvata», «ignota» o «guasto», mai quale. Prove: `--es senti musica.wav`, poi `--es scrivi "Che canzone è?"`; alla fine cancella dalla plancia le canzoni di prova.

## Parlargli sopra (dalla 1.13)

Scelte e misure: [parlargli sopra](ricerche/parlare-sopra.md).

- `Voce.kt`: la voce di Google passa da `synthesizeToFile` e la suona l'app (`Frase`, un `AudioTrack`), così si può fermare e riprendere. La voce Samsung di riserva parla come prima e non si interrompe.
- `Eco.kt`: toglie dal microfono quello che sta uscendo dall'altoparlante e dice se `sopra` c'è qualcuno. Vale solo dopo 3 secondi di parlato e con almeno 5 dB di resa, misurati solo fra 190 e 3200 Hz (dalla 1.16: a volume pieno l'altoparlante fischia fra 5 e 8 kHz e falsava la misura), o a volume zero.
- `Ritardo` (in `Eco.kt`, dalla 1.14): a ogni frase misura di quanto gli orari di `AudioTrack` e `AudioRecord` sono fuori tempo (GCC-PHAT, ±400 ms); `Orecchio` corregge `scarto` sempre, anche di un solo campione (dalla 1.17): fra una frase e l'altra cambia di 1-2 ms, e basta a rovinare tutto. Fino ad allora `Eco.pronto` è falso: non impara e non decide. Senza questa misura non si ferma; se non riesce ci riprova dopo un paio di secondi (dalla 1.15). `Frase.usciva` ricontrolla l'orario ogni secondo: se la rete fa arrivare la voce a singhiozzo scrive «eco: la voce ha saltato di N ms» e si riallinea.
- Prova in silenzio (solo debug): `--es eco 120` simula la sua voce che torna nel microfono 120 ms fuori tempo, `--es eco no` la toglie; poi `--es dici` e `--es senti`. Banco sul computer: `bancoEco` in `LogicaTest`, con `ECO` = cartelle separate da `;`.
- Si ferma al sospetto e controlla dopo: persona, ascolta; se no riprende. `Conferma` (`Logica.kt`, dalla 1.23) salta i primi 0,3 secondi, dove c'è ancora la coda della sua voce, e aspetta fino a 2,1. «Basta», «stop» e simili li cerca a parte un secondo riconoscitore (`FERMA` in `Orecchio.kt`), anche nell'audio di prima. Se il testo trascritto è fatto delle parole che stava dicendo lui (`Logica.suaVoce`), riprende.
- La misura del ritardo parte solo quando la voce esce davvero (dalla 1.23): quella naturale comincia con un silenzio, anche di 0,7 secondi, e misurando lì si allineava a caso. La voce sentita così non serve a imparare il timbro.
- Nel diario: «eco: fuori tempo di Z ms», «eco: X dB in meno, dopo Y ms, picco P» (si ferma da 3 in su), «eco: ritardo non trovato», «mi parlano sopra?», «interrotto mentre parlava», «riprendo da dov'ero», «zittito a voce», «era la mia voce».
- **La versione debug è muta**: volume sempre zero, così le prove non disturbano. La release riprende il volume da Home Assistant.

## Chi era, che suono è, il mattino (dalla 1.7)

- **Chi era**: `Vedetta` scrive il nome se il viso è fra quelli salvati, anche piccolo (`Volti.LONTANO`). Mentre il viso è riconosciuto, `Vestiti` tiene i colori di busto e gambe: solo in memoria, 4 ore, 20 minuti se nero o grigio.
  Se poi il viso non si vede confronta i colori, e scrive «credo». Un «qualcuno» scritto da meno di 20 secondi viene corretto col nome (`/guardia` con `id` e `chi`).
- **Suoni sconosciuti**: `Ignoti` in `Campioni.kt`. Alla terza volta, in momenti lontani almeno 10 minuti, chiede che cos'è; una domanda al giorno. Le impronte stanno in `ignoti.json`, solo nel telefono.
- **A voce**: `Logica.nomeSuono` («impara il suono del…»), poi tre esempi e «che cosa faccio quando lo sento?».
- **Condizioni**: `solo_vuota` e `solo_notte` nella reazione, controllate da `vale` in `bot_occhi`, non dalla plancia.
- **Mattino**: `/mattino` dà gli eventi fra le 23 e le 8, senza doppioni; una volta al giorno, prima di mezzogiorno.
- **Comandi semplici**: «accendi/spegni la luce in…» non riceve la nota «parlavano con lui?» se c'è una persona riconosciuta (`Logica.luce`): così la capisce Home Assistant da solo, in 0,2 secondi. Le luci devono avere in Home Assistant il nome che si dice a voce, o un alias.
- **Parola di attivazione**: due «quasi chiamato» fra 0,8 e 8 secondi valgono una chiamata (`Ripete`).
- **Suoni di risveglio e nanna**: `Suoni.LISTA`, con gli stessi nomi di `input_select.bot_suono_risveglio` e `bot_suono_nanna`; un nome che non c'è («Nessuno») vuol dire silenzio. Cambiandolo suona subito, ma non di notte.
- **Mentre pensa** (dalla 1.9): il suono è uno di `Suoni.PENSIERI`, scelto con `input_select.bot_suono_pensiero`, e si ripete finché arriva la risposta; se non è sicuro che parlassero con lui resta zitto, come prima. I tre puntini
  (`medita` in `Volto.kt`, giro di 1,5 secondi) si vedono sempre, anche di notte, sopra il riflesso, e nell'occhio socchiuso scendono sotto la palpebra; la pupilla intanto si allarga, se no con molta luce non ci starebbero. Solo nei volti con gli occhi: Supercar ha già la luce che corre, Bocca non ha segni. Processore invariato (25/12/2026, un core = 100%): Occhi 96% con e 97% senza, Occhi e bocca 109% e 111%.
- **La notte** (`Logica.notte`): da `input_datetime.postazione_schermo_spegnimento` a `postazione_schermo_accensione`; finché Home Assistant non risponde, o se non esistono, 23-7. Volume a zero e nessuna voce fatta partire: la risposta è due secondi di espressione (`risposta`), poi si lascia perdere ogni domanda in sospeso, perché nessuno l'ha sentita. Il resto non cambia. Un avviso urgente torna «non visto», così Home Assistant lo manda al telefono. In prova: `--es ora 23:00`, da dare ad app già aperta (all'avvio non viene letto).
- **La carta della plancia**: se cambia `bot-occhi.js` alza il numero `?v=`. Le due carte si definiscono solo se mancano: in una pagina rimasta aperta la seconda definizione fermava il file e la vista Suoni dava «Errore di configurazione».

## Come si configura

- **A voce**: «metti la barra di Supercar», «diventa azzurro», «cambia voce», «parla più piano», «da oggi ti chiami…».
- **Dalla plancia** Green Apple di Home Assistant (`/bot-casa`): volto (Occhi, Occhi e bocca, Bocca, Supercar), colore, nome,
  parola di attivazione, volume, luminosità, secondi prima di dormire, interruttori di microfono, telecamera e sottofondo.
  Viste, dalla 1.13: Green Apple (come sta, interruttori, timer, ultime cose viste e sentite), Telecamera (indirizzo `guardia`, com'era prima, così gli avvisi già arrivati si aprono), Suoni, Musica, Gatti (carta `bot-foto`: tutte le foto, `GET /eventi/N?cosa=gatti`), Carattere, Impostazioni. Assistente è confluita nella prima.
  Regole: spiegazioni chiuse finché non si toccano, un solo tasto pieno per riga, le azioni rare nei tre puntini.
  **Visti e sentiti sono liste separate**: opzione `solo: visti` o `solo: sentiti` della carta `bot-occhi` (`quanti: 3` per le ultime), che diventa `GET /eventi/N?cosa=…` nel server. Il filtro sta nel server (`COSE` in `eventi.py`), così numero e pagine tornano; un miagolio sta fra i suoni.
  Fra i suoni `lista` toglie la foto sotto l'importanza 3: con le foto le due liste sembravano la stessa (segnalato dal proprietario il 25/12/2026). Una pagina rimasta aperta con la carta vecchia ignora `solo` e mostra tutto: va ricaricata.
  «Cancella tutto» toglie solo la lista che si guarda. Le immagini della plancia nel README sono disegnate dalla carta vera con dati inventati, non fotografate in casa.

Le voci sono in [`home-assistant/bot.yaml`](../home-assistant/bot.yaml); a voce le cambia `script.bot_imposta`, esposto ad Assist (`voce: Prossima` passa alla voce seguente).
Le legge `script.bot_come_sono`; `script.bot_casa` dà il quadro della casa o, con `cerca`, fino a 40 voci fra dispositivi, regolazioni e automazioni ([`casa.yaml`](../home-assistant/casa.yaml)).
Leggono lo stato vero a ogni domanda: nelle istruzioni no, perché invecchia e perché Claude rifiuta una conversazione se le istruzioni cambiano.
La variabile `vietato` scarta posizioni, persone, telefoni e auto: se aggiungi un'integrazione che sa dove siete, controlla che ci rientri. Mai `last_triggered` delle automazioni: direbbe chi va e viene.
Il carattere del bot è in [`istruzioni.txt`](../home-assistant/istruzioni.txt), cioè nelle istruzioni degli agenti "Green Apple" e "Green Apple riserva", dentro l'integrazione Google Gemini di Home
Assistant: **se se ne cambia uno va cambiato anche l'altro**. È un amico di casa, non un assistente: chiacchierando ogni tanto fa lui una
domanda, mentre per comandi e dati della casa risponde in breve e senza domande.

## Compilare e installare

Passo per passo nel [README](../README.md#-installalo-a-casa-tua). In breve, per chi conosce già Android:

1. `scarica-modelli.ps1` mette in `app/src/main/assets/` i modelli, che stanno fuori da git: `modello-it/`
   ([`vosk-model-small-it-0.22`](https://alphacephei.com/vosk/models), 48 MB) e `modello-voci/` (`vosk-model-spk-0.4`, 14 MB), ognuno con un file
   `uuid` che contiene la versione; in `volti/`, da [OpenCV Zoo](https://github.com/opencv/opencv_zoo/tree/main/models), `trova.onnx` (YuNet, MIT)
   `riconosce.onnx` (SFace, Apache 2.0) e `oggetti.onnx` (NanoDet, Apache 2.0); `suoni.onnx` nasce da YAMNet (Apache 2.0) con `strumenti/converti-suoni.py`. Quelli di Vosk sono Apache 2.0. Senza `modello-it` il bot si usa solo toccando lo schermo; senza gli altri non riconosce voci o visi.
2. `local.properties` (fuori da git): `casa.url` obbligatorio, `memoria.url` facoltativo.
3. `./gradlew testDebugUnitTest assembleRelease`, poi `adb install -r app/build/outputs/apk/release/app-release.apk`. Senza la chiave di firma
   in `../chiavi` si usa quella di prova di Android.

Le schermate del README si rifanno così, con la versione debug, a ogni cambio di aspetto. Prova dei volti senza Home Assistant (solo versione debug):
`adb shell "am start -n org.prandoni.bot/.MainActivity --es prova PARLO --es volto Occhi --es colore Verde --es umore RIDE --es voce 0 --es lux 80"`
(`voce` da 0 a 1 apre la bocca, `lux` è la luce finta). In prova la telecamera è spenta: nessun viso può finire nelle immagini.

## Dove si trova e la sua storia (dalla 1.20)

- `Dove.kt` decide la stanza (lampade, «sei in…», vista): regole e misure in [stanza](ricerche/stanza.md). Lo stato sta in `files/dove.json`, nel telefono.
- `script.bot_luci` dà all'app le aree e le lampade con l'etichetta `luce_bot`, a ogni collegamento (sei tentativi). `script.bot_luce` accende per guardare e rispegne all'evento `bot_guardato`, o dopo 20 secondi.
- La storia sta nella memoria (`coscienza.py`, `POST` e `GET /coscienza`); `sensor.consapevolezza_del_bot` la legge ogni 5 minuti per la plancia. Studio: [consapevolezza](ricerche/consapevolezza.md).
- Alla domanda si aggiungono la stanza e chi ha davanti, dentro `[corpo]`; la nota `[coscienza]` solo se gli chiedono di lui.
- `script.bot_meteo` dà le previsioni: prima sapeva solo che tempo fa adesso.
- Prove, solo nella debug: `--es posto ora` confronta subito quello che vede, `--es mossa SOLLEVATO` finge uno spostamento, `--es lux 0` il buio.

## Le ricerche (dalla 1.22)

- `memoria/sapere.py`, `POST /sapere` con `cosa` (dove cercare) e `domanda`; dal modello si usa con `script.bot_cerca`. Fonti, tempi e scarti: [sapere](ricerche/sapere.md).
- La guida TV si scarica una volta al giorno in `dati/guida.db`, un pezzo alla volta. Chiave Tavily facoltativa in `dati/chiave-tavily`.

## Gli impegni e la ripresa (dalla 1.22)

- Un ricordo può avere una data (`quando`). `_ripresa()` in `memoria.py` aggiunge gli impegni di oggi, di domani e appena passati, e da quanto non ci si parlava. Un ricordo ne richiama un altro solo se vengono dalla stessa conversazione e hanno una parola in comune.

## Capire le conversazioni quando Google ha finito (dalla 1.22)

- Il primo tentativo è di Gemini, gratis. Dal secondo, otto minuti dopo la fine della conversazione, la capisce Claude Haiku direttamente dal server (`capisce` in `servizio.py`): prima i ricordi della giornata aspettavano anche il mattino dopo. Senza `pensa-indirizzo` si continua con Gemini, a intervalli sempre più lunghi, per quasi sei giorni.

## Le lezioni della notte (dalla 1.22)

- `memoria/crescita.py`, dopo `ogni_notte`: riflessione, al massimo due lezioni nuove (otto in tutto, 60 giorni), ricerche per le domande rimaste senza risposta. Usa Claude Haiku attraverso l'indirizzo in `dati/pensa-indirizzo`; senza quel file non fa niente.
- Il filtro `VIETATO` è un elenco di parole: se lo cambi, riprova con frasi che tentano di togliergli le conferme.
- Se trova un difetto lo scrive in `/copie/officina/problema.json`.

## L'officina (dalla 1.22)

Due pezzi: `officina/officina.py` in un contenitore Debian suo, acceso solo quando serve, e `officina/regista.sh` sul Proxmox. Che cosa può toccare e perché: [miglioramento notturno](ricerche/miglioramento-notturno.md).

| Comando sul Proxmox | Che cosa fa |
|---|---|
| `regista.sh notte` | quello che fa da solo alle 3:40. La memoria ripensa alle 3:05 (`prossima` in `crescita.py`): il difetto dev'essere già scritto |
| `regista.sh torna 1.22` | rimette quella versione |
| `regista.sh nuova 1.24 "titolo" < sorgenti.tgz` | registra una versione fatta a mano. **Sempre**, dopo averla installata |
| `regista.sh differenze` | che cosa ha cambiato da sola. **Sempre**, prima di rimettere mano al codice |

Per montarla: contenitore con 3 GB di memoria e 20 GB di disco, JDK 21, git, adb, apksigner, zipalign, un utente `prova`; in `/opt/officina` i file `officina.py`, `local.properties`, `pensa-indirizzo`, `telefono`, le cartelle `modelli` e `chiavi` (solo root); sul Proxmox `/etc/officina.conf` con `MEM`, `OFF`, `TG`, `HA`, `COPIE`. La prima compilazione va fatta con la rete, le altre ne fanno a meno.

- L'app si aggiorna via Wi-Fi: il telefono deve aver autorizzato l'officina («Consenti sempre»). Dopo un riavvio del telefono il collegamento va riaperto col cavo (`adb tcpip 5555`); intanto migliora solo la memoria.
- Prove dei controlli: `python officina/prova.py`.

## La voce

**Naturale uomo** e **Naturale donna** (dalla 1.20, Google Chirp 3 HD): l'app chiede il WAV a `/voce` della memoria, frase per frase. Parte in 0,6-1,2 s; se non arriva legge il telefono, come sotto. [Scelta e misure](ricerche/voce.md).

Le altre voci: la risposta la legge il telefono con le voci di Google (`it-it-x-…-network`): Donna 1 (predefinita, 242 Hz), Donna 2 (225 Hz),
Uomo 1 e Uomo 2 (circa 160 Hz), scelte da `input_select.bot_voce`. Il testo passa dai server di Google; se non rispondono
subentra la voce Samsung, tutta nel telefono (ripiego non ancora provato). Il TTS della pipeline non si usa più.

Le lineette di Supercar seguono la forma d'onda degli ultimi 23 ms, in proporzione al punto più forte della frase: il
volume già pronto di `Visualizer` è mediato e resta quasi piatto.

## Il microfono

Una voce normale arriva debole (volume medio 300-1000 su 32767, fondo della stanza 17). `Guadagno` la alza fino a 4 volte;
con 12 l'inizio della frase dopo un silenzio si deforma e la chiamata si perde. Chiamate vere attraverso l'aria, dalle casse
del PC, il 23/12/2026: 4 su 4 con la versione definitiva. Molto piano o da lontano può non sentire.

## Ascoltare nel rumore (dalla 1.8)

Perché, misure e fonti: [`ricerche/ascolto-nel-rumore.md`](ricerche/ascolto-nel-rumore.md). Nessun filtro antirumore: a Gemini fa sbagliare di più.

- `Vicino` (`Logica.kt`) guarda solo il volume, ogni 100 ms. Il **fondo** è il volume sotto cui sta il 75% degli ultimi 20 secondi. Da sveglio si apre l'ascolto se Vosk sente parole e
  la media di mezzo secondo supera 1,4 volte il fondo (1,2 con un viso noto davanti); in silenzio resta il minimo di prima, un picco di 150.
- **Nome scritto male** (dalla 1.24): `Logica.simile` e `simile` in `memoria/animali.py` sono la stessa regola, da cambiare insieme: una lettera diversa, o due se le prime quattro coincidono, da cinque lettere in su. Su 1.653 parole vere ha preso solo nomi storpiati.
- **Una conversazione si capisce una volta sola** (dalla 1.24): `compito()` conta l'attesa dall'ultima consegna (`diario.provato`) ed `esito()` ignora la seconda lettura. Il riordino notturno si riprova fino a tre volte nella stessa notte, dalla seconda con Claude.
- **Richieste di migliorare** (dalla 1.24): `MIGLIORA` in `crescita.py` riconosce «segnati che devi…» e la passa per tre notti a chi ripensa la giornata. Se riguarda udito, tempi o vista diventa un difetto per l'officina, non una lezione. Che cosa viene scartato, e perché, sta nel registro senza le parole.
- **«Stanotte»** per la guardia va dalle 21 alle 8.
- **Allenamento** (dalla 1.25): `memoria/allenamento.py`, filo `si_allena` in `servizio.py`. Un giro al minuto finché ci sono ricordi nuovi (12 per volta), poi un controllo ogni ora; chi all'esame non si ritrova riceve al massimo altri due giri. `trova` mette le domande simili (`SOMIGLIA`, 0,40) dopo il primo risultato per parole. Costa due chiamate a Haiku ogni 12 ricordi.
- **Ricerca per significato** (dalla 1.25.2, facoltativa): `significato/`, servizio a parte sulla porta 8100 con il modello bekko-embedding-v1-a8m. La memoria lo chiama da `confronta` in `allenamento.py` se c'è `dati/significato-indirizzo`: attesa 0,4 s, dopo un errore un minuto senza chiamarlo. `trova` mette fino a due suoi ricordi (`VICINO`, 0,50) dopo il primo per parole, poi quelli delle domande preparate. L'esame confronta tutto in una volta, fuori dal blocco (`prepara`). Risponde solo all'indirizzo della memoria e non scrive niente. Occupa 460 MB: se sullo stesso computer gira un lavoro pesante, va spento prima (da noi lo fa quel lavoro).
- **Tace** (dalla 1.25): `/ricorda` con `iniziativa` risponde `taci` se ha parlato lui da meno di un'ora, che raddoppia a ogni volta senza risposta; `Casa.accanto` chiude il giro senza chiedere niente al modello.
- **«Di che cosa abbiamo parlato?»**: `PARLATO` e `_parlato` in `memoria.py`, solo le frasi di chi chiede. **«Puoi…?»**: `CAPACITA` in `crescita.py`; se aggiungi una funzione aggiungila lì.
- **Risposta tagliata**: `crescita.pensa` chiede fino a 12.000 pezzi di parola. Con 4.000 il ragionamento li finiva e la risposta andava persa (errore 500, 4 volte nelle prove).
- **Fine della frase**: anche il telefono la decide, quando la voce resta sotto il 30% del suo picco, o vicina al fondo, per 1,4 secondi, o 1,8 se finora ha detto poco (dalla 1.23; prima 0,9). Uno scatto isolato della TV toglie mezzo secondo all'attesa invece di azzerarla. Decide solo il telefono: `no_vad` spegne il rilevatore di Home Assistant, che tagliava alla prima pausa. Al massimo 30 secondi se qualcuno sta parlando, 10 se non si sa chi è. Banco: `bancoPause` in `LogicaTest`, con `PAUSE` = cartella.
- **Mentre pensa** a una frase forse non sua (`incerto`) continua a sentire: il nome o una voce 1,5 volte più forte lo interrompono; una voce simile resta da parte in memoria (7 secondi) e si ascolta appena ha finito. Finché sta ancora trascrivendo (`Casa.trascrive`) basta una voce normale: l'audio nuovo si **unisce** a quello di prima («unisco le due metà»), una volta sola di fila. Dopo no, se no un comando partirebbe due volte.
- Se Gemini risponde coi tre puntini, il volume di quella frase diventa fondo (`eraRumore`).
- **Trascrizione di casa** (dalla 1.21): appena Google rifiuta o tarda, `daCasa()` in `Casa.kt` manda la stessa frase a `POST /ascolta` della memoria, che la passa all'indirizzo scritto in `dati/ascolta-indirizzo` (audio grezzo 16 kHz mono 16 bit → `{"testo"}`); senza quel file la funzione è spenta. Vince la prima risposta. Se ha vinto la casa, per mezz'ora parte subito insieme a Google; appena Google risponde si torna come prima. Prova senza microfono, solo nella debug: un WAV 16 kHz in `files/frasi/` e `--es trascrivi nome.wav`. [Misure](ricerche/ascolto-in-casa.md).
- **Limite del giorno finito**: se la trascrizione viene rifiutata, per dieci minuti si parte dall'altro modello, come già per le risposte.
- Con un viso noto davanti la nota è `Logica.DAVANTI`: capire il senso anche con parole storpiate, ma tacere su notizie, pubblicità, film e ricette (1.11: da 14 risposte sbagliate su 26 a 0). Se la cambi, rifai le 68 frasi. In queste prove gli strumenti di Home Assistant partono davvero: dopo, controlla i timer. Chiamato, se ha sentito una voce ma nessuna parola, chiede di ripetere.
- Nel diario: «qualcuno parla: volume, fondo» e «voce lontana: volume, fondo», per tarare le soglie. Mai le parole (solo la versione di prova le scrive nel log).

## Prove della parola di attivazione

Si fanno **in silenzio**, senza casse: registrazioni WAV (16 kHz mono) copiate in `files/frasi` dell'app, versione debug.

- `am start -n org.prandoni.bot/.MainActivity --es prova SONNO`: passa tutte le registrazioni e scrive nel log (`BotProva`)
  quante volte sente la parola e con che sicurezza.
- `am start -n org.prandoni.bot/.MainActivity --es senti nome.wav`: con il bot già acceso, la registrazione prende il posto del
  microfono e parte una conversazione vera, Home Assistant compreso (dalla 1.8 senza scrivere nei ricordi). `--es dici ok` subito prima lo sveglia, `--es ora 23:30` lo rende muto. Con `--es davanti Prova` finge di riconoscere una persona.
- `--es prova RIPOSO --es voci 1`: riconoscimento delle voci sulle registrazioni `persona_numero.wav` (almeno 6 a persona) in `files/voci-prova`
  della cartella esterna dell'app; risultato nel log, numeri in `impronte.txt`. **Alla fine riavviare l'app**: in prova non ascolta.

Risultati del 23/12/2026, voci sintetiche, con la lista corta di parole comuni:

| Prova | Sentita |
|---|---|
| Voce italiana, anche piano, con eco o con poco rumore | 8 su 8 in ogni caso |
| Voce italiana con rumore forte | 3 su 8 sopra la soglia di allora (0,75; ora 0,68) |
| Voce con pronuncia inglese | 3 su 8 sopra la soglia |
| 22 frasi senza la parola | 0 falsi allarmi (5 senza la lista) |
| Telegiornali di casa, circa 11 minuti | 0 falsi allarmi sopra la soglia (il più alto 0,63 su 0,68) |

Con una lista di 170 parole comuni i falsi sparivano, ma si perdeva anche la chiamata vera: per questo è corta.

## Com'è fatta

| File | Cosa fa |
|---|---|
| `MainActivity.kt` | mette insieme i pezzi e tiene lo stato (dorme, riposo, ascolta, pensa, parla) |
| `Volto.kt` | disegna i volti; si sposta piano per non segnare lo schermo AMOLED |
| `Memoria.kt` | collegamento alla [memoria](../memoria/README.md) |
| `Dove.kt` | in che stanza è, e i posti che riconosce |
| `Scossa.kt` | urto, sollevato, scosso dall'accelerometro |
| `Orecchio.kt` | microfono, voci nella stanza e parola di attivazione (soglia `SOGLIA`, da tarare) |
| `Vista.kt` | telecamera: movimento e visi |
| `Volti.kt` | riconosce le persone, tutto nel telefono (OpenCV) |
| `Voci.kt` | riconosce chi parla dal timbro, tutto nel telefono (Vosk) |
| `Impronte.kt` | archivio delle impronte di visi e voci (`volti.json`, `voci.json`) |
| `Suoni.kt` | l'allarme dei timer e i suoni di risveglio, nanna e pensiero, scelti in plancia; tutti zitti di notte, i primi due anche quando lo si chiama per nome |
| `Atmosfera.kt` | il sottofondo: un accordo per ogni emozione (`TINTE`) |
| `Voce.kt` | dice la risposta, con la voce naturale o con quelle del telefono, e ne misura il volume |
| `Eco.kt` | toglie la sua voce dal microfono e si accorge se gli parlano sopra |
| `Casa.kt` | accesso, impostazioni dal vivo e conversazione con Home Assistant |
| `Cose.kt` | persone, gatti e oggetti nelle immagini; copre i visi nelle foto |
| `Rumori.kt` | riconosce i rumori della guardia e scarta quelli con delle voci |
| `Campioni.kt` | riconosce i suoni insegnati, confrontando le note |
| `Musica.kt` | gli ultimi secondi per riconoscere una canzone, e quando chiedere |
| `Vedetta.kt` | decide che cosa, fra quello che vede e sente, è un evento |
| `Guardia.kt` | servizio che tiene acceso il bot, e diario su file |
| `Logica.kt` | conti provati da `LogicaTest.kt` |

## Più avanti

Collo motorizzato con ESP32.

## Le funzioni nel dettaglio

- **Ti ascolta e risponde a voce**, di solito in 2-5 secondi. Se ti fa una domanda, aspetta la risposta senza farsi richiamare.
- **Comanda la casa**: luci, prese, TV, clima e tutto quello che scegli di mostrargli in Home Assistant.
- **Ti vede arrivare**: si sveglia quando passi e ti segue con lo sguardo.
- **Ti riconosce e ti saluta per nome**: «Ciao Anna!». Se non ti ha mai visto ti chiede come ti chiami, e se glielo dici si ricorda di te.
- **Riconosce la voce** (dalla 1.1): dopo qualche frase detta davanti a lui impara anche il timbro di chi gli ha detto il nome, e lo riconosce quando
  il viso non si vede. Se viso e voce non vanno d'accordo non usa i ricordi di nessuno.
- **Ha un carattere**: è contento, curioso, sorpreso, pensoso, dispiaciuto, furbo, assonnato. La faccia segue quello che dice, con
  tempi presi dagli [studi sulle espressioni umane](espressioni.md).
- **Ha un'atmosfera**: un sottofondo bassissimo che cambia accordo con l'emozione, e un suono basso mentre pensa, a scelta. Il sottofondo si
  spegne dalla plancia, e tace sempre mentre ti ascolta e di notte.
- **Si ricorda di te** (dalla 1.0): impara cose nuove a ogni chiacchierata, tiene bene quelle importanti, le piccole sbiadiscono col tempo, e riprende
  le cose rimaste in sospeso. I ricordi stanno in un servizio a parte, facoltativo, separati per persona: [`memoria/`](../memoria/README.md). Se è spento il bot parla lo stesso, senza ricordare.
- **Ascolta finché è sveglio** (dalla 0.9): con gli occhi aperti non serve la parola di attivazione. Il telefono si accorge da solo che qualcuno
  parla (Vosk, in locale) e manda la frase; se era la TV o una chiacchiera fra persone, Gemini risponde con tre puntini e il bot resta zitto, senza
  restare sveglio per questo. Dopo cinque frasi a vuoto di fila per un minuto (15 secondi con un viso noto davanti) serve il nome: con la TV accesa finirebbe le richieste gratuite del giorno.
- **Si fa toccare** (dalla 0.9): strisciando il dito chiude gli occhi contento e piega la testa verso la mano; un dito nell'occhio glielo fa chiudere,
  aggrotta le sopracciglia e protesta (di notte solo con la faccia). Un tocco altrove lo chiama, e mentre parla lo zittisce.
- **Sente se lo muovono** (dalla 0.9, accelerometro): si spaventa e cerca chi è stato se urti la mensola, si guarda intorno se lo sollevi, gli gira la
  testa con la spirale negli occhi se lo scuoti.
- **Mano davanti = zitto** (dalla 0.9): il sensore di prossimità è acceso solo mentre parla, perché su un altro Samsung sempre acceso impediva allo
  schermo di riaccendersi.
- **Colore della luce** (dalla 0.9): lo stesso sensore dice se la luce è calda (lampada la sera) o fredda (giorno), e il bianco degli occhi e le ciglia
  prendono appena quella tinta, come un oggetto vero sotto quella lampada.
- **Attacca discorso** (dalla 0.8): dopo aver salutato per nome, al massimo una volta all'ora e mai di notte, comincia lui da uno spunto a caso
  (`Logica.SPUNTI`) e poi ascolta la risposta. A Google arriva solo lo spunto, non chi c'è davanti. Con il microfono spento non lo fa.
- **Si addormenta davvero**: palpebre pesanti, sbadiglio, la testa che ciondola, una vocina da robot che si sgonfia (e una che sale al risveglio). Quando torni strizza gli occhi e mette a fuoco.
- **Si trasforma a comando**: «diventa Supercar», «fai gli occhi azzurri», «cambia voce», «da oggi ti chiami…».
- **Risparmia**: da solo spegne lo schermo, e si riaccende con chi passa o col suo nome.
- **Non si arrende**: se cade la rete si ricollega, se Google si blocca riprova, se non capisce te lo dice.
