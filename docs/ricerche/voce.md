# Una voce più naturale

Analisi del 25/12/2026, chiesta dal proprietario: si può dare al bot la voce con cui parla Claude, restando immediato? **Per ora la voce del bot non è cambiata.**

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

**Proposta**: Chirp 3 HD, con la voce di adesso di riserva se non parte. Prima si ascoltano due o tre voci e si misura dal telefono. Se cambia, il filtro dell'eco va riprovato: impara la voce del bot.

## Fonti

- [The Decoder: Claude usa ElevenLabs](https://the-decoder.com/anthropics-claude-uses-elevenlabs-technology-for-speech-features-rather-than-an-in-house-model/), [guida alla voce di Claude](https://support.claude.com/en/articles/11101966-use-voice-mode).
- Prezzi e tempi: [AssemblyAI](https://www.assemblyai.com/blog/tts-api-pricing), [Fora Soft](https://forasoft.medium.com/text-to-speech-in-2026-six-apis-a-25x-price-gap-374356821315), [Cekura](https://www.cekura.ai/blogs/text-to-speech-api).
