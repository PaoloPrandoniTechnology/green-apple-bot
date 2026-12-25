# Parlargli sopra: smettere di parlare e ascoltare

Studio e misure del 25/12/2026, versioni dalla **1.13** alla **1.17**. La richiesta: se il robot sta parlando e qualcuno gli parla sopra, deve fermarsi ad ascoltare. Se c'è una domanda nuova risponde a quella, se no riprende da dov'era.

## Il problema

L'altoparlante sta a pochi centimetri dal microfono. Mentre parla, il robot sente soprattutto sé stesso: per questo fino alla 1.12 teneva le orecchie chiuse. Per sentire una persona bisogna togliere dal microfono la sua voce.

## Le strade

| Strada | Esito |
|---|---|
| Filtro dell'eco di Android (`VOICE_COMMUNICATION`) | da solo non basta: quello che resta sembra ancora una voce |
| Alzare la soglia del volume mentre parla | la sua voce è più forte di chi gli parla da due metri |
| Riconoscere le parole di quello che resta | ci vuole più di un secondo, e intanto continua a parlare |
| **Filtro adattivo nostro**, sopra quello di Android ← scelta | sa esattamente che cosa sta dicendo, quindi può calcolare come gli torna indietro nella stanza e toglierlo |

La voce di Google viene quindi preparata come file e suonata dall'app: così si sa, campione per campione, che cosa esce, e si può fermare e riprendere.

## Come funziona

1. **Impara la stanza.** Un filtro adattivo a blocchi in frequenza (16 pezzi da 8 ms, 128 ms in tutto) impara come la sua voce arriva al microfono. Gli servono circa 3 secondi di parlato dopo ogni avvio.
2. **Cerca quello che non torna.** Divide il suono in 10 bande, da 190 a 3200 Hz. Se in tante bande insieme resta più di quello che la sua eco spiega, forse è una persona.
3. **Si ferma subito**, e solo dopo controlla: entro circa 1,3 secondi devono esserci parole, oppure una voce forte e continua. La sola musica non vale.
4. **Decide.** Una domanda nuova sostituisce la vecchia risposta; «basta», «zitto», «stop», «grazie» lo fanno tacere; «ok», «sì», «continua» lo fanno riprendere. Se era la televisione, o niente, riprende da dov'era.

Due freni: dopo due falsi allarmi nella stessa risposta non ci fa più caso, e una domanda di conferma per una cosa delicata non si può interrompere.
## Dal vivo la 1.13 non si fermava

Provata in casa col volume normale, la 1.13 ha continuato a parlare. Nel diario non c'era mai la riga «eco: X dB in meno»: con la voce che esce davvero il filtro non aveva mai tolto niente, e per prudenza il robot non si fidava di quello che sentiva.
Le prove non l'avevano visto perché a volume zero il confronto fra voce e microfono viene saltato.

Il sospetto principale era l'allineamento, poi confermato dalle misure. Il filtro cerca l'eco in una finestra di 128 ms, e si fidava degli orari che Android dà ai suoni in uscita e in entrata. Quegli orari arrivano regolarmente, ma se sbagliano di più l'eco cade fuori dalla finestra.

La 1.14 cambia tre cose:

1. **Il ritardo lo misura da solo**, a ogni frase: confronta un secondo e mezzo di microfono con quello che stava dicendo, da 0,4 secondi prima a 0,4 dopo (correlazione che guarda solo la fase, GCC-PHAT), si corregge e reimpara subito la stanza da quel pezzo.
2. **Soglie rifatte** sul banco: servono più indizi, e non bastano rumori debolissimi. Prima, in simulazione, si fermava anche da solo.
3. **Il diario scrive sempre** quanto ha filtrato e quanto è andato vicino a fermarsi, anche quando va male.

La 1.15 aggiunge due sicurezze: se la misura del ritardo non riesce la ripete nella stessa frase, invece di aspettare la successiva, e se la voce di Google arriva a singhiozzo si riallinea da sola.

Finché non ha misurato il ritardo (circa un secondo e mezzo dall'inizio di ogni frase, dalla 1.17) non si può interromperlo a voce.
Se il filtro toglie meno di 5 dB, il robot si comporta come prima della 1.13: finisce di parlare e poi ascolta.

## Le misure

**Sul computer**, con le soglie della 1.13 e la voce del robot registrata dal microfono del telefono vero e frasi sintetiche aggiunte sopra:

| Prova | Esito |
|---|---|
| Solo la voce del robot | nessun falso allarme |
| Persona a volume normale o forte (400-700, la metà alta delle voci sentite in casa) | riconosciuta 15 volte su 16, in 0,1-0,9 secondi |
| Persona che parla piano (250) | 3 volte su 8 |
| Quanto abbassa la sua voce | 8-10 dB, oltre al filtro di Android |

**Sul telefono**, dentro l'app, ma **col volume a zero** e frasi registrate al posto del microfono:

| Che cosa gli dicono sopra | Che cosa fa |
|---|---|
| «Basta così, grazie» | tace |
| «Ah, va bene, continua» | riprende da dov'era |
| una domanda nuova | risponde a quella |
| una frase della televisione | riprende |
| un colpo secco | riprende |

**Nella 1.14**, sul telefono, sempre a volume zero ma con un'eco simulata, 120 ms fuori tempo e con un rimbalzo:

| Prova | Esito |
|---|---|
| Ritardo trovato | alla prima frase, poi sempre lo stesso campione |
| Quanto abbassa la sua voce | 15-21 dB |
| Frasi intere senza nessuno | 5, nessuna fermata a vuoto; una volta l'indizio più alto è arrivato proprio alla soglia (2,2) |
| Persona sopra, a volume 150 e 300 | si è fermato 3 volte su 3 |

Con la 1.15 altre due prove uguali: fermato 2 volte su 2, nessun salto della voce, nessuna fermata a vuoto.

**Sul computer**, con stanze simulate (12 frasi per stanza, volume da 100 a 300): 11 su 12 in una stanza che rimbomba poco, 7 su 12 in una normale, 2 su 12 se in più l'altoparlante distorce molto. Nessun falso allarme.
Quindi più l'altoparlante distorce, più bisogna parlare forte.

L'ascolto mentre parla costa circa il 6% di un core. In tutto, mentre parla, l'app sta sul 112%: quasi tutto è il disegno del volto.

## Le prime misure a volume pieno

Il 25/12/2026, con la 1.15 e il volume al massimo:

| Frase | Fuori tempo | Quanto abbassa la sua voce |
|---|---|---|
| una risposta di 6 secondi | 253 ms, corretti | 3 dB |
| una frase di prova di 13 secondi | già a posto | 1 dB |

- **La causa sospettata è confermata**: gli orari di Android erano sbagliati di 253 ms, il doppio di quello che il filtro può coprire. Alla frase dopo il ritardo era rimasto lo stesso, quindi la correzione regge.
- **Non basta**: servono 5 dB, quindi il robot non si fida e non si ferma.
- Nella registrazione usata per la 1.13 il filtro toglieva 8-10 dB. Perché qui ne tolga così pochi non è ancora chiaro: può essere l'altoparlante che distorce al massimo del volume, oppure il filtro di Android che ha già tolto la parte facile. Per capirlo servono i segnali veri di voce e microfono.

## La seconda causa, trovata su una registrazione vera

Con il permesso del proprietario si è registrata una frase di 21 secondi a volume pieno (voce e microfono insieme), cancellata a fine lavoro.

- Il filtro funzionava: nelle bande della voce può togliere 9-12 dB.
- **Era sbagliata la misura.** «Quanto toglie» era calcolato su tutto il suono, ma a volume pieno il microfono sente soprattutto fischi fra 5 e 8 kHz, dove il filtro non guarda. Sembrava 1-2 dB, e il robot non si fidava.
- La 1.16 misura solo fra 190 e 3200 Hz: sulla stessa registrazione la resa passa da 1,5 a **9 dB**. La soglia per fermarsi sale da 2,2 a 3, perché la voce del robot da sola arrivava a 2,6.

Sulla registrazione vera, aggiungendo sopra frasi sintetiche in sei punti diversi:

| Volume di chi parla | 1.15 | 1.16 |
|---|---|---|
| nessuno (tre passaggi) | nessuna fermata | nessuna fermata |
| 150 | 0 su 6 | 0 su 6 |
| 250 | 0 su 6 | 1 su 6 |
| 400, normale | 1 su 6 | 5 su 6 |
| 700, forte | 1 su 6 | 6 su 6 |

Di solito si ferma in 0,2-0,5 secondi; il caso peggiore 1,4. Sul telefono, in silenzio e con l'eco simulata 250 ms fuori tempo, si è fermato 2 volte su 2.

## La terza causa: un millesimo di secondo

La prima conversazione vera con la 1.16 ha dato 7 dB nella prima frase e −4 nella seconda: il filtro peggiorava le cose.
A ogni frase Android sposta gli orari di uno o due millesimi di secondo, e la correzione scattava solo sopra i 5. Alle frequenze della voce basta un millesimo per sottrarre la voce fuori posto.

Dalla 1.17 il filtro si riallinea a ogni frase, e finché non l'ha fatto non impara e non decide. In silenzio, spostando l'eco simulata di 1-3 ms fra una frase e l'altra:

| | 1.16 | 1.17 |
|---|---|---|
| Quanto toglie | da 1 a 23 dB | da 21 a 23 dB |
| Indizio più alto senza nessuno (si ferma a 3) | 4,0, e una fermata a vuoto | 1,2, nessuna fermata |
| Persona che parla sopra, a volume 200 e 400 | non provata | fermato 3 volte su 3 |

## Con la voce nuova (1.20)

La [voce naturale](voce.md) arriva a 24.000 campioni al secondo, il filtro lavora a 16.000. Il passaggio, scritto per voci a 48.000, a 24.000 sporcava la copia della voce che il filtro deve togliere. Corretto: lo sporco è sotto i −40 dB, con una prova automatica.

Banco al computer, con la voce vera, l'eco di una stanza simulata e una persona che parla sopra a un quarto, metà e lo stesso volume dell'eco:

| | |
|---|---|
| Quanto toglie | 25 dB |
| Fermate a vuoto in 66 secondi da solo | nessuna |
| Persone che lo fermano | 6 prove su 6, dopo 0,8-1,6 s |

La stanza è simulata. Dal vivo, con la voce nuova (quattro risposte, 25/12/2026), il filtro ha tolto 6-10 dB, molto meno che al computer; non si è mai fermato a vuoto (picco 2,7, la soglia è 3), ma nessuno gli ha ancora parlato sopra.

## Si fermava per la sua stessa voce (1.23)

Dal vivo la 1.22 si è fermata a metà risposta senza che nessuno le parlasse. Il diario l'ha spiegato: fra «mi parlano sopra?» e «interrotto mentre parlava» c'erano 21 millesimi di secondo.
Il controllo cercava le parole anche nell'audio di *prima* della fermata, dove le parole erano le sue: la conferma arrivava sempre.

Cercando di riprodurlo è saltato fuori un secondo difetto. La voce naturale comincia con un silenzio variabile, fino a 0,7 secondi. Se la misura del ritardo cadeva lì trovava un valore a caso (−389, −414 ms), il filtro dimenticava la stanza e la sua voce passava per quella di una persona.

| Che cosa cambia nella 1.23 | |
|---|---|
| La conferma conta solo l'audio dopo la fermata | saltati i primi 0,3 secondi, poi fino a 2,1 per chi si interrompe e riprende |
| «Basta», «stop», «fermati», «aspetta» | li cerca a parte un secondo riconoscitore, anche nell'audio di prima, tranne se quella parola la stava dicendo lui |
| Il testo trascritto è fatto delle sue parole | «era la mia voce», e riprende |
| La misura del ritardo | parte quando la voce esce davvero |

Sul telefono, a volume zero, con l'eco simulata spostata di 1-3 ms a ogni frase:

| Prova | Prima di correggere la misura del ritardo | 1.23 |
|---|---|---|
| Ritardo giusto al primo colpo | 8 frasi su 13 | 10 su 10 |
| Quanto toglie quando il ritardo è giusto | 20 dB | 16-25 dB |
| Fermate a vuoto, senza nessuno | - | nessuna in 2 frasi intere |
| Persona che parla sopra (cinque frasi diverse) | - | fermato 8 volte su 8 |

Detto sopra la sua voce, «basta» si trascrive male («pasta», «alle 9»): se l'ha sentito anche il riconoscitore a parte, bastano al massimo quattro parole non sue per farlo tacere. Quest'ultima regola è provata solo in parte: nelle prove ha funzionato con «basta»; con «stop, fermati» la correzione è venuta dopo.

## Che cosa non è provato

- **Una persona vera che gli parla sopra a volume pieno**: le voci sono state aggiunte al computer. Il filtro di Android potrebbe abbassare anche chi parla, e allora servirebbe parlare più forte.
- La registrazione è una sola, in una stanza sola: il margine fra la voce del robot (2,6) e la soglia (3) è piccolo, quindi ogni tanto può fermarsi per niente e riprendere.

- Con musica nella stanza può fermarsi per poco più di un secondo e riprendere, al massimo due volte per risposta. Nelle prove a volume zero, in una stanza vera, ogni tanto è successo.
- La voce di riserva del telefono non si può interrompere così: resta il tocco o la mano davanti.

## Fonti

- C. Knapp, G. C. Carter, «The generalized correlation method for estimation of time delay», IEEE Transactions on Acoustics, Speech and Signal Processing, vol. 24, n. 4, pp. 320-327, 1976: la misura del ritardo guardando solo la fase. Metodo noto, citato a memoria, non riletto.
- J. S. Soo, K. K. Pang, «Multidelay block frequency domain adaptive filter», IEEE Transactions on Acoustics, Speech and Signal Processing, vol. 38, n. 2, pp. 373-376, 1990: il metodo del filtro a blocchi. Trovato citato in altri lavori, non letto per intero.
- [Auto-DSP: Learning to Optimize Acoustic Echo Cancellers](https://arxiv.org/abs/2110.04284): lo stesso filtro usato come base di confronto. Letto nei risultati di ricerca.
- [Android, elaborazione del microfono](https://source.android.com/docs/core/audio/implement-pre-processing): che cosa promette `VOICE_COMMUNICATION`.
- [Android, `AudioTimestamp`](https://developer.android.com/reference/android/media/AudioTimestamp): sapere quando un campione esce davvero, per allineare voce e microfono.
