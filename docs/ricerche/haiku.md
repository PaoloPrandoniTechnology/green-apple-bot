# Claude Haiku al posto di Gemini per rispondere e guardare le foto

Prove del 25/12/2026 (versione 1.18). La richiesta del proprietario: risposte e immagini migliori e più veloci, spendendo pochissimo.

## Com'è adesso

| Lavoro | Chi lo fa | Se non risponde |
|---|---|---|
| Trascrivere la voce | Gemini `gemini-3.1-flash-lite` (Claude non trascrive l'audio) | Gemini `gemini-3.5-transcribe`, che ha un limite gratuito suo |
| Rispondere e comandare la casa | **Claude Haiku 5.5**, ragionamento adattivo, sforzo basso | Gemini `gemini-3.5-flash-lite` |
| Guardare una foto | **Claude Haiku 5.5** | Gemini |
| Rileggere le chiacchierate per la memoria | Gemini | si riprova più tardi |

## Le misure

Dentro Home Assistant, con le istruzioni e i dispositivi veri, una frase alla volta. Tempo della sola risposta, senza trascrizione e voce.

| | Haiku che ragiona | Haiku senza ragionamento |
|---|---|---|
| Domande e comandi con uno strumento | 2,0-3,1 s | 1,2-3,1 s |
| Chiacchiere | 1,1-2,9 s | 0,6-1,8 s |
| Dati della casa | tutti giusti | 2 volte su 3 dice che il sensore della camera manca o non risponde, e non è vero |
| Frasi della TV e telefonate | zittito 5 volte su 5 | risponde a 3 su 5 |
| Operazione delicata | la prepara e chiede conferma | la prepara e chiede conferma |

**Senza ragionamento è più svelto di circa un secondo ma non va bene.** Con due regole in più nelle istruzioni gli errori sui dati spariscono, però 3 volte su 14 ha detto ad alta voce i suoi pensieri («Il messaggio arriva
con la marca [ascolto], quindi devo decidere…»). Si è scelto quello che ragiona.

**Non è più veloce di Gemini.** Lo stesso giorno, nelle chiacchierate vere, Gemini rispondeva in 1,0 s (mediana su 28), Haiku in circa 3 s nelle prime due frasi vere. Quello che si guadagna:

- le risposte sono più precise, e due comandi in una frase vanno a segno (provato: due luci accese, spente entrambe);
- **non si ferma più a fine quota**: quel pomeriggio tutti e due i modelli gratuiti di Gemini avevano finito le 500 richieste e il bot non capiva più niente;
- Gemini ora serve solo a trascrivere, quindi la quota dura almeno il doppio.

Il confronto diretto con Gemini sulle stesse frasi manca: la quota era finita.

**Foto**: 1,3 s per una foto di prova, 2,4 s dalla domanda alla risposta. Prima, con Gemini, 1,9 e 3,1 s nelle ultime due foto.

**Provato e scartato**: togliere l'ora dalle istruzioni, perché cambia ogni minuto e il testo già letto non si riusa. In dodici frasi alternate nessun guadagno.

## Quanto costa

Claude Haiku 5.5 costa 0,10 $ per milione di token letti e 0,50 $ per milione scritti. Una domanda è venuta 0,0002-0,0003 $, una foto circa 0,0003 $: con cento domande al giorno, circa un dollaro al mese; la stima prudente è meno di cinque.
Se il credito finisce risponde Gemini.

## Che cosa esce di casa

A Claude (Anthropic) vanno il testo di quello che si dice, i ricordi che c'entrano e lo stato dei dispositivi esposti; le foto solo con l'interruttore acceso e coi visi coperti. L'audio va solo a Google.

## Tornare indietro

In **Impostazioni → Assistenti vocali → Green Apple** rimetti l'agente di Gemini `Green Apple`: è rimasto com'era.

## Fonti

- Home Assistant: [Anthropic](https://www.home-assistant.io/integrations/anthropic), [AI Task](https://www.home-assistant.io/integrations/ai_task/), [Google Gemini](https://www.home-assistant.io/integrations/google_generative_ai_conversation); codice della [2026.12.3](https://github.com/home-assistant/core/tree/2026.12.3/homeassistant/components/anthropic).
- [Prezzi di Claude](https://platform.claude.com/docs/en/about-claude/pricing).
