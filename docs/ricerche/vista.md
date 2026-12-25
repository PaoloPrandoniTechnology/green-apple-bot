# Riconoscere cose, gatti e cibo

> Dalla 1.18 le foto le guarda Claude Haiku, e Gemini fa da riserva: [misure](haiku.md). L'interruttore ora si chiama **Foto fuori casa**.

Ricerca e progetto della versione 1.4 (24/12/2026). La richiesta: riconoscere quello che la telecamera vede, i due gatti di casa, che cosa c'è nel piatto e nel frigorifero.

## Due strade, usate insieme

| | Nel telefono | Con Gemini |
|---|---|---|
| Che cosa | persone, gatti e 80 oggetti comuni (NanoDet, 3,8 MB) | qualunque cosa: «che cosa c'è nel piatto?», «che cosa posso cucinare?» |
| Quando | da solo, quando qualcosa si muove | solo se glielo chiedi, o per descrivere un evento della guardia |
| Privacy | non esce niente | la foto va a Google, **solo se l'interruttore è acceso** (all'inizio è spento) e **coi visi coperti** |

Nel piano gratuito Google può usare quello che riceve per migliorare i suoi prodotti: per questo l'interruttore. Se è spento il robot spiega che gli manca il permesso.

## I gatti

> Dalla 1.10 è cambiato: vedi [gli animali di casa](gatti.md).

NanoDet trova il gatto; per dire **quale** gatto si confrontano i colori del mantello, in un'impronta di numeri che resta nel telefono. Si insegna mettendogli il gatto davanti e
dicendo «questo è il gatto …». La luce si pareggia prima del confronto.

| Prova sul Note 8 (foto libere di Wikimedia, poi cancellate) | Risultato |
|---|---|
| Gatti trovati | 3 su 3, in circa 200 ms |
| Cane, frigorifero e piatto scambiati per un gatto | mai |
| Stesso gatto con luce diversa | somiglia almeno 0,94 |
| Gatti diversi | al massimo 0,88 |

Due gatti di colore simile si possono confondere: va bene per due mantelli diversi. Un gatto va visto due volte in otto secondi, se no può essere un cuscino.

## Piatti e frigorifero

Con l'interruttore acceso ha riconosciuto «spaghetti con sugo di carne» e l'elenco di pomodori e carote in un frigorifero. Per il frigorifero si può portarci il telefono, oppure mandare la foto dalla chat di Telegram:
in quel caso **i visi non vengono coperti**, perché la foto non passa dal telefono del robot.

## Errori trovati provando

- Il cercatore di visi vedeva una faccia negli spaghetti (81% di sicurezza): ora copre solo se c'è anche una persona, o se è sicuro almeno al 90%.
- Home Assistant rifiuta di ricevere immagini con un indirizzo firmato: serve l'accesso vero dell'app.

## Fonti

- [OpenCV Zoo](https://github.com/opencv/opencv_zoo/tree/main/models): NanoDet (Apache 2.0), YuNet (MIT), SFace (Apache 2.0).
- Home Assistant: [AI Task](https://www.home-assistant.io/integrations/ai_task/), [Google Gemini](https://www.home-assistant.io/integrations/google_generative_ai_conversation),
  [Image Upload](https://www.home-assistant.io/integrations/image_upload), [bot di Telegram](https://www.home-assistant.io/integrations/telegram_bot/) e [download dei file](https://www.home-assistant.io/actions/telegram_bot.download_file/).
- [Termini delle API Gemini](https://ai.google.dev/gemini-api/terms), sull'uso dei dati nel piano gratuito.
