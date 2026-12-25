# Ascoltare nel rumore

*25 dicembre 2026, versione 1.8. Richiesta: con un po' di rumore non individua la domanda e non risponde; deve distinguere meglio la voce e rispondere anche se è disturbato.*

## Che cosa succedeva davvero

Letti il codice, il diario di due giorni e gli ultimi venti giri di Home Assistant.

| Causa | Prova |
|---|---|
| **Richieste gratuite finite** | il primo modello ha un limite di 500 al giorno: gli ultimi 10 ascolti su 10 rifiutati in un decimo di secondo, fino al rinnovo delle 9 |
| **Le consumava anche la televisione** | tra le ultime frasi trascritte c'erano pubblicità e parole sciolte. Bastava una voce qualsiasi sopra un volume fisso |
| **Mentre pensava alla TV era sordo** | la domanda vera, detta in quei secondi, andava persa. È il difetto più grave, ripetuto anche al banco |
| **Non trovava la fine della frase** | con voci continue sotto, Home Assistant non sente il silenzio: si arrivava ai 10 secondi di limite |
| **La domanda si mescolava alla TV** | «…il 49% Che ore sono adesso? è finito lì…»: Gemini la prendeva per televisione e taceva |

**Il volume da solo non basta**: nel diario le 90 frasi a cui ha risposto e le 51 ignorate hanno quasi lo stesso volume (a metà 340 e 352). Conta quanto la voce supera il rumore di quel momento.

## Perché niente filtro antirumore

Sembra la soluzione ovvia, ma i modelli di oggi hanno imparato su audio sporco, e il filtro toglie proprio i dettagli che usano.

- [When De-noising Hurts](https://arxiv.org/pdf/2512.17562): 500 registrazioni mediche, quattro sistemi. L'audio pulito dal filtro va peggio in tutte le 40 combinazioni; con Gemini 2.0 Flash e rumore forte gli errori passano dall'11,2% al 57,8%.
- [When Audio Separation Hurts Zero-Shot ASR](https://arxiv.org/pdf/2603.04710): stesso risultato con Whisper e un separatore di voci moderno, in bengalese e inglese.
- Anche Home Assistant offre un filtro ([documentazione](https://developers.home-assistant.io/docs/voice/pipelines/)): non usato per lo stesso motivo.

Limiti: sono lavori non ancora rivisti da altri studiosi, letti nel riassunto, e provano filtri precisi, non tutti.

## Le soglie, simulate

12 domande (due voci sintetiche) in tre punti di ogni rumore: 36 prove per casella. Il fondo è il volume sotto cui sta il 75% degli ultimi 20 secondi.

| Quanto sopra il fondo | TV 10 / 5 / 0 dB | Musica | Aspirapolvere | Aperture al minuto con la sola TV |
|---|---|---|---|---|
| 1,6 volte | 36 / 35 / 12 | 36 / 35 / 12 | 36 / 36 / 0 | 0,4 |
| **1,4 volte (scelta)** | **36 / 36 / 29** | **36 / 36 / 12** | **36 / 36 / 21** | **0,4** |
| 1,3 volte | 36 / 36 / 33 | 36 / 36 / 13 | 36 / 36 / 35 | 1,6 |

«5 dB» vuol dire voce quasi doppia del rumore, «0 dB» forte uguale. Con un viso noto davanti si scende a 1,2 volte.

## Sul telefono vero

Registrazioni al posto del microfono, Home Assistant e Gemini veri:

| Prova | Risultato |
|---|---|
| Domanda con TV a 5 dB, partenza a freddo | capita e risposta |
| Domanda con TV forte uguale | capita e risposta |
| Domanda con musica a 5 dB, aspirapolvere a 5 dB, TV a 15 dB | capite e risposte, 3 su 3 |
| Voce piano in silenzio | capita e risposta |
| Nome detto mentre pensava alla TV | si interrompe e risponde |
| Sola TV, 40 secondi | quattro aperture nei primi 25 secondi, tutte ignorate; poi l'ha imparata e non si è più aperto |

Le istruzioni per la trascrizione sono state cambiate due volte: «scrivi solo la voce più vicina» **buttava via la domanda** quando la TV parlava più a lungo. Funziona «se c'è una domanda o una richiesta al robot, scrivi solo quella».

## Frasi della TV con un viso noto davanti (1.11)

Con davanti qualcuno che conosce, rispondeva anche alla televisione, e a una ricetta («lasciate riposare l'impasto per mezz'ora») ha messo **un timer vero**. La causa era la nota aggiunta in fondo alla frase:
diceva a Gemini «probabilmente parla con te: capisci il senso e rispondi». Prove: frasi scritte al posto dell'audio, Home Assistant e Gemini veri, conversazione nuova ogni volta.

| Nota | Risponde alla TV | Ignora una frase vera |
|---|---|---|
| Prima (1.10) | 14 su 26 | 0 su 26 |
| Severa: «prima decidi da dove viene» | 0 su 10 | 5 su 10 |
| Sospettosa: «direbbe questa frase a te?» | 1 su 18 | 2 su 18 |
| Permissiva, TV in fondo | 2 su 26 | 5 su 26 |
| **Scelta**: prima che cosa è per lui, poi l'elenco di che cosa è TV | 0 su 26 | 1 su 26 |

Quelle 26 coppie sono servite anche a scriverla. Su 8 frasi di TV e 8 vere **mai viste prima**: 1 e 0. Aggiunto «mi racconti…» per l'unica persa, il testo finale nell'app, sugli ultimi due gruppi: TV 1 su 16, vere ignorate 0 su 16.
Le risposte cambiano un po' da una volta all'altra: una frase di differenza non vuol dire niente.

**Attenzione alle prove**: la modalità finta non scrive nei ricordi, ma gli strumenti di Home Assistant li usa davvero. Dopo ogni giro guardare i timer.

## Le pause di chi parla (1.23)

Dal vivo, 5 ascolti su 18 si chiudevano in meno di un secondo: chi parlava aveva solo preso fiato. La seconda metà interrompeva la risposta, e la prima andava persa. Due frasi lunghe erano state tagliate al limite di 10 secondi.

Banco al computer col codice vero dell'app: 16 frasi con quattro voci sintetiche, stanza simulata, una pausa a metà. Quante volte la frase viene tagliata alla pausa:

| Pausa di chi parla | Prima, stanza quieta | 1.23, stanza quieta | Prima, TV accesa | 1.23, TV accesa |
|---|---|---|---|---|
| 0,6 s | 3 su 16 | 0 | 3 | 0 |
| 1,0 s | 16 | 2 | 12 | 0 |
| 1,3 s | 16 | 4 | 12 | 0 |
| 1,6 s | 16 | 11 | 14 | 6 |

Da lontano è quasi uguale alla stanza quieta. Il prezzo è mezzo secondo di attesa in più alla fine di ogni frase (da 0,6 a 1,1; con la TV da 0,9 a 1,7).
Per le pause più lunghe, se si riprende a parlare mentre sta ancora trascrivendo, le due metà si uniscono in una frase sola. Provato sul telefono con una pausa di 1,6 secondi.

## Che cosa resta

- Voci sintetiche: da confermare con quelle vere, leggendo nel diario «qualcuno parla» e «voce lontana».
- Ogni tanto scambia per sua una domanda detta in TV («Dove va la corrente?») e risponde.
- Con un rumore forte quanto la voce e nessun viso riconosciuto può servire il nome.
- Processore mentre qualcuno ci parla: 92-115% di un core, sopra l'obiettivo come già nella 1.7.
- La 1.7 non è stata ripassata sulle stesse registrazioni: il confronto viene dal diario.
