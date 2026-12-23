# Regole per il bot Green Apple

App Android (Kotlin, View/Canvas) per un Galaxy Note 8 su una mensola. Codice, prove e misure: `docs/tecnica.md`. `README.md` è per chi non è esperto (richiesta di Paolo, 23/12/2026): parole semplici, immagini, passi per installarlo.

## Le espressioni vengono prima di tutto (richieste di Paolo, 23/12/2026)

- **Stile manga su sfondo nero**: si vedono solo occhi, sopracciglia e (in alcuni volti) la bocca. Niente pelle, niente viso: provato e
  bocciato («si vede che è finto»). Linee artistiche e raffinate, niente cartoon pacchiano. Gli occhi attuali piacciono: non stravolgerli.
- Il bot si esprime prima di tutto **con lo sguardo**: ogni espressione deve capirsi dal volto **Occhi**; la bocca la rinforza. Niente mani.
- I **segni dei manga** (lacrima, stelline, rossore, colpi di pennino, puntini) sono ammessi, pochi e inequivocabili: la lacrima nasce
  dall'occhio e gli resta attaccata. La goccia di sudore è stata tolta perché si confondeva con una lacrima.
- **Riflesso negli occhi**: solo quello vero della telecamera, curvo come su una sfera (fisheye), **lucido**, con appena un velo di morbidezza (un viso si
  riconosce, ma non sembra una maschera), equilibrato con la luce
  della stanza **piano**, mai a ogni fotogramma, e senza soglie (sembra artefatto): non deve distrarre dalla forma dell'occhio. Stanza buia o telecamera spenta = nessun riflesso, mai uno disegnato.
- **Pupille vere**: larghe e occhi sgranati al buio, strette e occhi strizzati con troppa luce (sensore di luce, `Logica.pupilla` e `abbaglio`). Deve vedersi bene.
- **Mentre ascolta la bocca sta ferma**: la muove solo la sua voce. La faccia è quella di chi ascolta con interesse.
- Tempi e muscoli seguono lo studio in `docs/espressioni.md`: se cambi un movimento, aggiorna anche quello.
- Si lavora su: palpebra di sopra e di sotto, le due palpebre anche separate, pupilla, direzione dello sguardo, sopracciglia.
- Un'emozione è una piccola storia, non una faccia ferma: prima si muovono sopracciglia e sguardo, poi le palpebre; poi un attimo di assestamento.
- Mai abbaglianti: il colore scelto tinge solo l'iride.
- Prima di spegnere lo schermo si addormenta, quando si riaccende si sveglia (`SONNO` e `RISVEGLIO` in `Volto.kt`, un fotogramma chiave per riga).
  Se lo chiamano per nome il risveglio va al doppio della velocità: chi parla non deve aspettare.
- **Suoni** del risveglio e della nanna: dolci, moderni, da robottino. Devono trasudare tecnologia, corti (mezzo secondo) e d'impatto. Niente note di carillon («sembra la cassa di un supermercato»).
  Mentre pensa: solo il suono basso, niente bip acuti. Il sottofondo (`Atmosfera.kt`) resta bassissimo e segue l'emozione.
- **Carattere** (richiesta di Paolo): simpatico, socievole, curioso; ogni tanto è lui a fare una domanda. **Giusto un tocco di simpatia: niente battute né freddure**, e niente scherzi sull'essere un robot. Mai frasi da centralino. Sui comandi resta breve.
- Il volto **Supercar** non ha occhi: le stesse scene le fa con le lineette, che devono seguire le sillabe.
- Ogni modifica al volto si guarda **filmata dal telefono vero**, fotogramma per fotogramma, prima di dirla finita. Finita la prova, riavvia l'app normalmente:
  in modalità prova resta ferma sull'ultima posa.

## Vincoli tecnici

- **Memoria** (richiesta di Paolo): nel Proxmox (`04-proxmox/memoria-bot`), mai nel database di Home Assistant. Deve sembrare umana: usa i ricordi con naturalezza, senza
  elencarli, non inventa, non confida a uno quello che ha detto un altro. Il nome di chi c'è va solo alla memoria e, con i suoi ricordi, a Gemini.
- Gli agenti `Green Apple` e `Green Apple riserva` devono avere le stesse istruzioni.
- Voce: **Uomo 1 di Google**, scelta da Paolo; quella Samsung è solo di riserva (misurate nelle chiacchierate vere: Google parte dopo 0,5-0,8 s, Samsung dopo 0,04 s).
- Prossimità accesa **solo mentre parla** (sempre accesa blocca il risveglio dello schermo sui Samsung).
- Disegno leggero: sopra un core di processore il bot sente una chiamata su tre. Metà risoluzione, e si ridisegna solo se qualcosa si muove.
- Il volto si sposta sempre piano: lo schermo AMOLED si segna.
- **Finché è sveglio ascolta tutto senza parola di attivazione** (richiesta di Paolo, 23/12/2026): l'audio esce solo quando il telefono sente qualcuno parlare. Mentre dorme esce solo dopo la parola. Le immagini mai. Nel diario mai quello che si dice in casa.
- Impronte dei visi e delle voci (`volti.json`, `voci.json`): solo nel telefono, solo di chi ha detto il suo nome. Mai in rete, su GitHub o nel diario (neanche i nomi).
- Riconoscimento della voce (`Voci.kt`): la voce si impara solo quando il viso conferma chi è. Se viso e voce non concordano, nessun ricordo. Cambiando modello,
  vocabolario o soglie si rifà il banco `--es voci` e si ricalcola `voce-media.txt`.
- Un comando alla casa non deve poter partire due volte: si ripete solo la trascrizione, mai la domanda a Gemini.
- Solo servizi gratuiti. Nessuna dipendenza nuova senza chiedere.
- Le chiamate di prova si fanno in silenzio (`--es senti`), senza far suonare le casse.
- Se per una prova cambi un'impostazione in Home Assistant (volto, colore, voce), alla fine rimetti quella di Paolo.

## A ogni modifica

1. `./gradlew testDebugUnitTest assembleRelease`, versione nuova in `app/build.gradle.kts`, installa la **release** (la debug serve solo per le prove).
2. Aggiorna `README.md` (cosa fa e come si usa), `docs/tecnica.md` (come è fatto) e, se cambia l'aspetto, le schermate in `docs/schermate/` fatte dal telefono vero.
3. Commit nella repo `domotica-casa` (cartella `08-bot/`) e pubblicazione in `green-apple-bot`: comandi nel `CLAUDE.md` di `domotica-casa`.
   La repo del bot è una copia: non si modifica direttamente lì.
4. Se cambiano in Home Assistant, aggiorna le copie in `home-assistant/`: `bot.yaml`, `istruzioni.txt` (agente Green Apple), `plancia.yaml`. Niente di personale lì dentro.
5. Gli indirizzi di casa stanno solo in `local.properties` (`casa.url`, `memoria.url`), mai nel codice o nei documenti: la repo potrebbe diventare pubblica.
   Nel riflesso degli occhi si può riconoscere un viso: guardare ogni schermata prima di pubblicarla.
6. Mai su GitHub: password, token, coordinate, il modello vocale, gli APK.
