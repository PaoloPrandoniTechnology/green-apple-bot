# Capire la voce senza Google

*25 dicembre 2026. Misure fatte in casa, nessuna ricerca in rete.*

## Il guasto

Gli si parlava, comparivano i tre puntini nelle pupille e poi niente. Il ragionamento funzionava: mancava il testo. Le 500 richieste gratuite del giorno erano finite su tutti e due i modelli che trascrivono, fra prove, chiacchiere e televisione, e la terza strada non c'era. Se la frase non cominciava col suo nome taceva del tutto, come fa con la TV.

## La riserva

[faster-whisper](https://github.com/SYSTRAN/faster-whisper), modello `small` a 8 bit, su un computer di casa con un processore del 2014 (Intel i5-4590S, quattro core, niente scheda grafica). Era già installato per controllare le voci del telegiornale di casa.

| Dieci frasi brevi, voci sintetiche | |
|---|---|
| Tempo per frase | 2,0-2,6 s, quasi uguale per frasi corte e lunghe |
| Prima frase dopo un riavvio | 3,2 s |
| Frasi col senso giusto, audio pulito | 10 su 10 (due con una parola storpiata) |
| Con rumore a 10 dB | 8 su 10 |
| Silenzio e rumore soli | testo vuoto, giusto |
| Memoria occupata | circa 700-800 MB, liberata mentre si prepara il telegiornale |

Cercare più strade (`beam_size` 5 invece di 1) non ha migliorato niente.

## Sul telefono, con Google davvero bloccato

| Dalla fine della frase alla voce | |
|---|---|
| Prima frase | circa 6 s |
| Le successive, partendo subito dalla casa | circa 4 s |

## Le scelte

- **Resta una riserva**: Google in genere capisce in 1,2 secondi e regge meglio il rumore.
- **L'audio non esce e non si salva**: passa dal telefono alla memoria e al trascrittore, e nei registri non finisce il testo.
- Whisper sul rumore a volte inventa frasi da sottotitoli: si scartano i pezzi che lui stesso giudica «non voce».

**Non ancora provato:** con persone vere e con la televisione accesa. Le voci erano sintetiche e il rumore artificiale.

## Con la TV accesa e da lontano (1.23)

Otto frasi per caso, quattro voci sintetiche, stanza simulata. «Sbagliate» conta anche i numeri scritti in cifre («12» per «dodici»), quindi è un po' pessimista:

| | Parole sbagliate | Frasi tornate vuote |
|---|---|---|
| Stanza quieta | 8% | 0 |
| Da lontano | 18% | 0 |
| TV accesa sotto | 43% | 2 |

- Una parte delle frasi vuote era colpa nostra: si scartava ogni pezzo che Whisper giudica «non voce» sopra 0,6. Con la TV dà quel voto anche a frasi capite bene, per esempio 0,61 e 0,65.
  Ora il pezzo si tiene se Whisper è sicuro delle parole (`avg_logprob` sopra −0,7). Su dieci rumori senza voce le due sole frasi inventate, da sottotitoli, restano scartate (−0,9 e −0,89).
- Suggerirgli le parole di casa (`hotwords`) aiuta con la TV (34%) ma peggiora da lontano (24%), e storpia frasi che prima capiva: non usato.
- La vera soluzione resta Google, che regge meglio il rumore: questa è la riserva di quando ha finito le richieste gratuite.
