# 🔧 Come è costruito

Per chi vuole capirlo, cambiarlo o rifarlo. Prima il giro completo, poi i pezzi uno per uno. File, comandi di prova e misure sono nella [parte tecnica](tecnica.md); le scelte e le fonti nelle [ricerche](ricerche/README.md).

![Schema a blocchi](schemi/blocchi.svg)

## Chi fa che cosa

| Pezzo | Fatto con | Perché lì |
|---|---|---|
| App sul telefono | Kotlin, `View` e `Canvas`. Vosk (parola di attivazione e timbro), OpenCV (YuNet e SFace per i visi, NanoDet per gli oggetti, YAMNet per i rumori) | quello che riguarda visi e voci non deve uscire dal telefono |
| Home Assistant | pacchetti YAML più una piccola integrazione, `bot_occhi` | sa già comandare la casa e sa chi sono gli utenti |
| Memoria | Python 3 con la sola libreria standard, SQLite con ricerca FTS5 | resta accesa anche se il telefono dorme, e si copia con un file |
| Claude e Gemini | agenti dentro Home Assistant: Claude Haiku risponde (facoltativo), Gemini trascrive, fa da riserva e capisce i ricordi | le chiavi stanno solo sui computer di casa, mai nel telefono |
| Officina, facoltativa | un container acceso solo di notte: scrive una correzione, la prova e la installa ([come](ricerche/miglioramento-notturno.md)) | separata dal resto: se sbaglia non rompe niente |

L'app parla con Home Assistant con un solo WebSocket, quello della sua stessa interfaccia, ed entra con un utente non amministratore (amministratore solo se vuoi la diretta).

## Il viaggio di una frase

```mermaid
sequenceDiagram
    autonumber
    participant T as Telefono
    participant M as Memoria
    participant H as Home Assistant
    participant G as Gemini
    participant C as Claude (o Gemini)
    Note over T: dorme: l'audio resta qui.<br/>Sveglio: basta parlare
    T->>H: audio della frase
    H->>G: trascrivi
    Note over T,G: se in 1,4 s non arriva, parte una seconda<br/>trascrizione: vince la prima
    G-->>H: testo
    H-->>T: testo
    T->>M: chi parla e che cosa ha detto
    M-->>T: ricordi, carattere, eventi (al massimo 300 ms)
    T->>H: testo con le note, una volta sola
    H->>C: domanda
    C->>H: strumenti: accendi, timer, meteo, cerca…
    C-->>H: risposta
    H-->>T: risposta
    T->>T: sceglie la faccia e la dice a voce
    T->>M: lo scambio, da capire più tardi
```

- **Un comando non parte mai due volte.** Trascrizione e domanda sono due richieste separate: si ripete solo la prima.
- **Le note** accanto alla frase sono quattro: `[corpo]` (batteria, luce, telecamera), `[carattere]`, `[memoria]`, `[guardia]`. Chi risponde le legge, non le decide.
- **I comandi più semplici** («accendi la luce della camera») li capisce Home Assistant da solo, in circa 0,2 secondi.
- **Se chi risponde è sovraccarico** o ha finito le richieste, per dieci minuti si passa all'agente di riserva, che ha un limite separato.
- **Le ricerche** (internet, guida TV, notizie, Wikipedia) le chiede chi risponde, attraverso Home Assistant, e le fa la memoria: [fonti e prove](ricerche/sapere.md).

## Il sì non lo decide l'intelligenza artificiale

```mermaid
flowchart LR
    A["«Apri il cancello»"] --> B["Gemini può solo<br/>preparare la richiesta"]
    B --> C["Il robot chiede:<br/>lo apro?"]
    C --> D{"L'app sente un sì?"}
    D -- "sì" --> E["Home Assistant ricontrolla<br/>l'etichetta ed esegue"]
    D -- "no, silenzio o notte" --> F["Non succede niente"]
```

I dispositivi delicati hanno un'etichetta in Home Assistant e **non** sono visibili a Gemini. Così una frase capita male, o un testo letto da qualche parte, non può aprire niente.

## La memoria: la matematica

Per ogni ricordo si calcola quanto è facile che torni in mente, con il modello ACT-R usato in psicologia:

```
B = ln( Σ giorni_passati^(-d) )          una voce per la nascita e una per ogni richiamo
d = 0,6 − 0,05 × importanza               (+0,15 se l'importanza è 3 o meno)
facilità = 1 / (1 + e^((−2 − B) / 0,4))   fra 0 e 1; sempre 1 se «ricordati che…»
```

La ricerca è per parole ridotte alla radice, e le parole rare pesano di più:

```
punteggio = 0,6 × rilevanza + 0,25 × facilità + 0,015 × importanza
```

Sotto 0,25 di rilevanza, o 0,05 di facilità, il ricordo non esce. Con «ti ricordi…?» la facilità non conta più: è lo sforzo di ricordare. Al massimo tre ricordi per frase, mai due volte lo stesso nella
stessa conversazione.

```mermaid
flowchart LR
    S["Chiacchierata"] -- "2 minuti dopo" --> G1["Gemini propone:<br/>nuovi, superati, da dimenticare"]
    G1 --> V["Il programma controlla:<br/>può toccare solo i ricordi mostrati"]
    V --> DB[("SQLite")]
    DB -- "fra le 2 e le 6" --> G2["Gemini rilegge:<br/>doppioni e abitudini"]
    G2 --> V
    DB -- "ore 3" --> C[("Copia, una per<br/>giorno della settimana")]
```

## Il carattere: quattro velocità

| Strato | Quanto dura | Da che cosa nasce |
|---|---|---|
| **Emozione** | secondi | quello che sta dicendo |
| **Umore** | ore | carezze, chiacchierate, scossoni, batteria |
| **Confidenza** | settimane, una per persona | quanto si parla, e di che cosa: un tema personale vale di più |
| **Tratti** (gentilezza, curiosità, calma, costanza, esuberanza) | mesi | la stessa esperienza che si ripete in giorni diversi |

Un tratto non può allontanarsi dalla partenza più di così, dopo *m* mesi:

```
limite(m) = 12 × (1 − e^(−m / 0,7)) + m
```

Cioè circa 4 punti su 100 nella prima settimana, 10 in un mese, 18 in sei mesi, 24 in un anno, poi uno al mese: tanto all'inizio, poi piano, senza fermarsi. Gemini riceve il risultato in parole
(«molto curioso, piuttosto calmo») e lo recita. Se cambi i numeri, `prova.py` simula un anno intero e controlla che resti sé stesso.

## La guardia

```mermaid
flowchart TD
    TC["Telecamera"] --> VI["Persona, gatto, oggetto<br/>(NanoDet, visi con SFace)"]
    MI["Microfono"] --> RU["6 secondi in memoria<br/>(YAMNet e suoni insegnati)"]
    RU --> VO{"C'è una voce?"}
    VO -- "sì" --> BU["L'audio si butta"]
    VO -- "no" --> VE
    BU --> VE["Vedetta:<br/>è un evento?"]
    VI --> VE
    VE -- "sì" --> ME[("Memoria:<br/>30 giorni, un anno, per sempre")]
    VE -- "senza foto né suono" --> HA["Home Assistant:<br/>avvisi e reazioni"]
    ME --> PL["Plancia, solo gli adulti di casa"]
```

- **Che gatto era.** I colori del mantello, confrontati con gli esempi che stanno nella memoria; dove c'è una persona o è buio non si decide. Ogni passaggio finisce in un registro che non scade.
- **Chi era.** Prima il viso. Se non si vede, il colore dei vestiti di chi è stato riconosciuto da poco: resta solo nella memoria del telefono per 4 ore, e la frase comincia con «credo».
- **La diretta** è un WebSocket che passa da Home Assistant. Se la plancia smette di farsi viva per 25 secondi, l'app chiude da sola.

## Le canzoni

```mermaid
flowchart LR
    MI["Microfono:<br/>12 secondi in memoria"] --> CH{"Gliel'hanno chiesto,<br/>o suona musica<br/>e nessuno parla?"}
    CH -- "sì" --> SE["Server di casa:<br/>calcola l'impronta"]
    SE -- "solo l'impronta" --> SH["Shazam"]
    SH --> DU{"Chiesta, o ritrovata<br/>dopo 35 secondi?"}
    DU -- "sì" --> MU[("Titolo, artista,<br/>album, copertina")]
```

L'audio non viene mai scritto. Metodo e misure: [riconoscere le canzoni](ricerche/musica.md).

## Se gli parli sopra

```mermaid
flowchart LR
    MI["Microfono"] --> EC["Toglie la sua voce"]
    VO["Quello che sta dicendo"] --> EC
    EC --> SO{"Resta qualcosa<br/>che non è eco?"}
    SO -- "sì" --> FE["Si ferma"]
    FE --> PE{"È una persona<br/>che parla con lui?"}
    PE -- "sì" --> NU["Ascolta e risponde<br/>alla domanda nuova"]
    PE -- "no" --> RI["Riprende da dov'era"]
```

Metodo, misure e limiti: [parlargli sopra](ricerche/parlare-sopra.md).

## I suoni insegnati

Due secondi di suono diventano 62 × 117 numeri: quanto è forte ogni nota, istante per istante. Un suono nuovo si confronta con gli esempi, giusti e sbagliati:

| Somiglianza | Che cosa fa |
|---|---|
| da 0,75 | è sicuro: esegue la reazione |
| fra 0,55 e 0,75 | non fa niente, e chiede in plancia «era lui?» |
| sotto 0,55 | non è quel suono |

La reazione la esegue `bot_occhi`, che ricontrolla tutto: solo luci, scene e script senza etichette delicate. Un suono si può imitare, quindi non apre mai niente. Metodo e misure: [insegnargli un suono](ricerche/suoni.md).

## Rifarlo diverso

| Se vuoi… | Guarda |
|---|---|
| un'espressione nuova | `Umore` in `Logica.kt`: una riga, 25 muscoli |
| un altro suono di risveglio | `Suoni.LISTA`, e lo stesso nome in `bot.yaml` |
| un carattere di partenza diverso | `TRATTI` in `memoria/carattere.py`, poi `cura.py nasci` |
| un'altra personalità nel parlare | `home-assistant/istruzioni.txt`, negli agenti `Green Apple Haiku`, `Green Apple` e `Green Apple riserva` |
| un'altra intelligenza artificiale | l'agente dell'assistente `Green Apple` in Home Assistant: all'app interessa solo il nome. Provati Gemini e Claude |
| un'altra lingua | tanto lavoro: modello Vosk, istruzioni, e le parole italiane in `Logica.kt`, `memoria.py`, `carattere.py` |
