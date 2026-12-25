# Riconoscere le canzoni

Studio del 25/12/2026, prima di costruire la funzione. **Non è ancora nell'app.**

## Il bot sente la musica?

Sì, ma piano. Con la musica dall'impianto di casa, il riconoscitore di rumori del telefono (YAMNet) dà «Musica» come suono più probabile per buona parte del tempo, con sicurezza 0,2-0,5:
sotto quella che serve per fidarsi di una finestra sola. Bisogna guardare molti secondi di fila.

## Shazam ci riesce con quello che sente questo microfono?

Una prova: 12 secondi, volume medio −52 dB, nessuno che parlava. **Brano riconosciuto**, con album, anno, etichetta, genere e copertina. Alzare il volume prima non cambia niente.
È una prova sola: quante volte sbaglia o non trova è da misurare. L'audio è stato cancellato subito.

## Le strade

| Strada | Costo | Pro e contro |
|---|---|---|
| **ShazamIO** (libreria libera, non ufficiale) | gratis | riconosce anche piano, dà la copertina. Manda solo l'impronta della musica, non l'audio. Shazam può cambiare e smettere di rispondere |
| ShazamKit di Apple per Android | serve un token da sviluppatore Apple | ufficiale, ma va rinnovato ogni tre mesi |
| AudD | fonti discordi sulla parte gratuita, poi 5 dollari al mese | ufficiale |
| ACRCloud | solo 14 giorni di prova | ufficiale |
| AcoustID | gratis | pensato per file puliti, non per un microfono in una stanza |

Per il brano mandato dal telefono all'impianto il titolo a volte arriva già via Bluetooth, ma nella prova era vuoto: non basta.

## Fonti

[ShazamIO](https://github.com/shazamio/ShazamIO) · [ShazamKit per Android](https://developer.apple.com/shazamkit/android/) · [scelta di un servizio, secondo ACRCloud](https://blog.acrcloud.com/choosing-audio-fingerprinting-service) ·
[piani di ACRCloud](https://apis.io/plans/acrcloud/acrcloud-plans-pricing/) · [AudD](https://github.com/AudDMusic). Lette nei risultati di ricerca, non per intero.
