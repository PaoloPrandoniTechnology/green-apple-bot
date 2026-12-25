# Riconoscere le canzoni

Studio e misure del 25/12/2026. La funzione c'è dalla versione **1.12**: usa ShazamIO, scelta dal proprietario.

## Il bot sente la musica?

Sì, ma piano. Con la musica dall'impianto di casa, il riconoscitore di rumori del telefono (YAMNet) dà «Musica» come suono più probabile per buona parte del tempo, con sicurezza 0,2-0,5:
sotto quella che serve per fidarsi di una finestra sola. Bisogna guardare molti secondi di fila.

Per questo `Suona` guarda dodici secondi: almeno il 60% delle finestre deve avere «Musica» da 0,15 in su, e non più del 30% deve avere del parlato (da 0,5). Se qualcuno parla non parte niente.

## Shazam ci riesce con quello che sente questo microfono?

Prove con le anteprime ufficiali di otto brani scelti per generi diversi, 12 secondi l'una, abbassate a circa −53 dB, il volume con cui il bot sente l'impianto. File cancellati alla fine.

| Prova | Riconosciute |
|---|---|
| sette brani puliti (canzoni italiane e straniere, jazz) | 6 su 7. La settima era un remix elettronico quasi sconosciuto |
| tre di questi con un fruscio di fondo | 3 su 3 |
| solo fruscio | nessuna, giusto così |

L'ottavo brano non aveva un'anteprima. Una delle sei (*Bohemian Rhapsody*, sezione centrale) è arrivata senza album né copertina: la plancia lo prevede.
Alzare il volume prima non cambia niente. Una risposta arriva in 0,5-1 secondo.

**Troppe domande e Shazam si chiude**: tre di fila sono andate, dalla quarta ha rifiutato. Una ogni 30 secondi è andata sempre. Da qui le attese di `Pazienza`: 40 secondi per la conferma, 150 dopo una canzone segnata,
da 60 a 600 se non la conosce, 600 se rifiuta.

## Sul telefono vero

Registrazioni al posto del microfono, in silenzio:

| Prova | Che cosa ha fatto |
|---|---|
| 110 secondi di musica, senza chiedere | prima «forse», 41 secondi dopo **segnata**, con la copertina |
| «Che canzone stai sentendo?» | titolo, artista e album a voce, **6 secondi** dopo la domanda |
| 40 secondi di telegiornale (voce sintetica) | non ha chiesto niente a Shazam |
| processore, stessa musica, funzione accesa / spenta / riaccesa | 140% / 134% / 119% di un core con la versione di prova: la differenza è casuale, la funzione non pesa |

Da vedere con l'uso: quante canzoni vere, dalla stanza e con gente in casa, trova o sbaglia; pubblicità più lunghe di mezzo minuto; film con la colonna sonora.

## Parlare con la musica accesa (1.13)

Il problema: il canto è voce, e il bot provava a rispondere alle canzoni. Ora una finestra con musica e quasi nessun parlato non fa partire l'ascolto. La soglia del parlato è un compromesso, misurata mescolando dodici brani e frasi sintetiche:

| Soglia del parlato | Musica scambiata per voce |
|---|---|
| 0,1 | 4,8% |
| **0,2** ← scelta | 2,2% |
| 0,3 | 0,9% |
| 0,4 | 0,6% |
| 0,5 | 0,4% |

Con 0,2 le frasi si sentono ancora: 86% se la voce è forte come la musica, 98% se è 4 dB sopra, 100% a 8 dB. Sul telefono: 90 secondi di sole canzoni, nessuna partenza a vuoto; quattro domande su cinque capite sopra la musica.

Una canzone nuova la annuncia da solo quando nessuno parla. Il riconoscimento funziona solo nelle pause: se si chiacchiera fitto, aspetta.

## Perché due volte

Una pubblicità o una sigla dura meno di mezzo minuto. Da solo il bot segna una canzone solo se la ritrova fra 35 secondi e 10 minuti dopo. Se gliela chiedono, basta una volta. Risentita entro dieci minuti è lo stesso ascolto.

## Che cosa esce di casa

L'audio va dal telefono al server di casa, resta in memoria qualche istante e non viene mai scritto. A Shazam arriva l'impronta: i punti più forti dello spettro, da cui non si può riascoltare niente. Controllato nel codice di ShazamIO 0.9.0.
La copertina si scarica una volta dai server di Apple e poi si legge da casa.

## Le strade

| Strada | Costo | Pro e contro |
|---|---|---|
| **ShazamIO** (libreria libera, non ufficiale) ← scelta | gratis | riconosce anche piano, dà la copertina. Manda solo l'impronta della musica, non l'audio. Shazam può cambiare e smettere di rispondere |
| ShazamKit di Apple per Android | serve un token da sviluppatore Apple | ufficiale, ma va rinnovato ogni tre mesi |
| AudD | fonti discordi sulla parte gratuita, poi 5 dollari al mese | ufficiale |
| ACRCloud | solo 14 giorni di prova | ufficiale |
| AcoustID | gratis | pensato per file puliti, non per un microfono in una stanza |

Per il brano mandato dal telefono all'impianto il titolo a volte arriva già via Bluetooth, ma nella prova era vuoto: non basta.

## Fonti

[ShazamIO](https://github.com/shazamio/ShazamIO) (letto il codice della 0.9.0) · [ShazamKit per Android](https://developer.apple.com/shazamkit/android/) · [scelta di un servizio, secondo ACRCloud](https://blog.acrcloud.com/choosing-audio-fingerprinting-service) ·
[piani di ACRCloud](https://apis.io/plans/acrcloud/acrcloud-plans-pricing/) · [AudD](https://github.com/AudDMusic). A parte ShazamIO, lette nei risultati di ricerca, non per intero.
