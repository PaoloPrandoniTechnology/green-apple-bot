# Una voce più naturale

Analisi del 25/12/2026, chiesta dal proprietario: si può dare al bot la voce con cui parla Claude, restando immediato? **Dalla 1.20 parla con Google Chirp 3 HD.**

- **Proprio quella no.** La voce dell'app Claude non è offerta a chi fa programmi: nella documentazione delle API non c'è nessuna sintesi vocale. Secondo The Decoder la fa ElevenLabs.
- **Il modo di rispondere sì**: dalla 1.18 le risposte le scrive Claude.
- **Una voce dello stesso livello sì**, e in fretta.

| Voce | Quando parte | Costo |
|---|---|---|
| Quella di adesso (voci Google del telefono) | 0,15-0,74 s nelle ultime tre risposte | gratis |
| **Google Chirp 3 HD** | frase intera pronta in **0,56 s** (mediana di 6; da 0,51 a 0,78) | gratis fino a un milione di caratteri al mese |
| Google Neural2 | 0,29 s (0,19-0,42), meno naturale | non verificato |
| ElevenLabs Flash | dichiarati 0,075 s, misurati da altri 0,29-0,49 s | gratis 10-20 mila caratteri al mese, poi 40-60 $ al milione |

I tempi di Google sono misurati da un computer di casa, con tre frasi del bot dette due volte. Quelli di ElevenLabs e i prezzi vengono dalle fonti qui sotto, che fra loro non concordano del tutto.

## Com'è fatto

- Il telefono chiede l'audio alla [memoria](../../memoria/README.md), che lo chiede a Google: la chiave non sta nel telefono. L'audio non viene salvato e il testo non finisce in nessun registro.
- Le frasi si chiedono una dopo l'altra mentre la prima suona. Se la prima è lunga si parte dalla virgola.
- Se Google non risponde, o la memoria è spenta, parla la voce di prima.
- Tetto di 700.000 caratteri al mese: il milione gratuito non si supera.
- In plancia: **Naturale uomo** (Fenrir) e **Naturale donna** (Zephyr), più le quattro voci di prima.

| Misura, sul telefono vero | |
|---|---|
| Quando comincia a parlare | 0,6-1,2 s |
| Buchi in 18 secondi di discorso | nessuno |
| Tenere aperto il collegamento con Google | 0,45 → 0,35 s sulle frasi corte, ma peggio nei casi lenti: non adottato |

È un po' più lenta di quella di prima (0,15-0,74 s), in cambio di una voce molto più viva.

Dal vivo, in quattro scambi con una persona (25/12/2026), ha cominciato a parlare dopo 0,7-1 s.

Il filtro che gli permette di farsi interrompere impara la sua voce, quindi è stato riprovato: [le misure](parlare-sopra.md#con-la-voce-nuova-120).

## Fonti

- [The Decoder: Claude usa ElevenLabs](https://the-decoder.com/anthropics-claude-uses-elevenlabs-technology-for-speech-features-rather-than-an-in-house-model/), [guida alla voce di Claude](https://support.claude.com/en/articles/11101966-use-voice-mode).
- Prezzi e tempi: [AssemblyAI](https://www.assemblyai.com/blog/tts-api-pricing), [Fora Soft](https://forasoft.medium.com/text-to-speech-in-2026-six-apis-a-25x-price-gap-374356821315), [Cekura](https://www.cekura.ai/blogs/text-to-speech-api).
