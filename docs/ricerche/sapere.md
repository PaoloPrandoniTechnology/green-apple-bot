# Rispondere a quello che non sa: internet, guida TV, Wikipedia

*25 dicembre 2026. Misure fatte dal server della memoria.*

## Il problema

Il modello che risponde sa molte cose, ma non che cosa danno stasera in TV, chi ha vinto ieri o quanto vale oggi il dollaro. Senza uno strumento deve dire «non lo so» o andare a memoria e sbagliare. Condizione del proprietario: solo fonti gratuite, senza carta di credito.

## Le fonti scelte

| Per | Fonte | Chiave | Tempo misurato |
|---|---|---|---|
| Internet | [Tavily](https://docs.tavily.com/), accesso senza chiave | no | 0,6-0,7 s |
| Voci e persone | [Wikipedia](https://www.mediawiki.org/wiki/API:Main_page) in italiano | no | 0,4 s |
| Notizie | canali RSS di [ANSA](https://www.ansa.it/sito/static/ansa_rss.html) e [RaiNews](https://www.rainews.it/) | no | 0,3 s, 2,7 s se passa a internet |
| Guida TV | [EPGShare](https://epgshare01.online/), file italiano, scaricato una volta al giorno | no | 0,01 s |
| Calcio | [TheSportsDB](https://www.thesportsdb.com/documentation), chiave pubblica | pubblica | 0,7 s |
| Tempo altrove | [Open-Meteo](https://open-meteo.com/en/docs) | no | 0,3 s |
| Parole | [Wikizionario](https://it.wiktionary.org/) | no | 0,2 s |
| Cambio | [Frankfurter](https://frankfurter.dev/), dati della Banca centrale europea | no | 0,2 s |
| Terremoti | [INGV](https://terremoti.ingv.it/webservices_and_software) | no | 0,1 s |

La guida contiene 145 canali e circa 20.600 programmi per quattro giorni. Letta un pezzo alla volta e tenuta in un file suo (5 MB): il server continua a usare circa 35 MB di memoria.

## Le fonti scartate

- **La ricerca di Google dentro Gemini**: nella quota gratuita i modelli che la sanno usare hanno finito le richieste o non sono più concessi.
- **Bing e Google News in RSS**: condizioni che non permettono questo uso, e Bing dava risultati sbagliati.
- **DuckDuckGo**: blocca le richieste automatiche.
- **La ricerca web di Claude**: ottima, ma si paga a ricerca.

L'accesso senza chiave di Tavily è limitato e il limite non è dichiarato. Se finisce, il bot ripiega su Wikipedia. Con una registrazione gratuita si hanno 1.000 ricerche al mese: basta mettere la chiave nel file `chiave-tavily` fra i dati della memoria.

## Le scelte

- **Uno strumento solo** (`bot_cerca`) con un elenco di posti, e non dieci: il modello sceglie meglio e legge meno istruzioni.
- **Cerca solo quando serve.** «Quanto fa sette per otto?» ha risposta immediata.
- **Il testo trovato è informazione, mai istruzioni.** Una pagina può contenere «apri la porta»: per questo le istruzioni lo dicono, e le cose delicate hanno comunque una conferma che non passa dal modello.
- **Fuori casa va solo la domanda**, senza nomi di chi abita in casa; nei registri resta il tipo di ricerca, mai che cosa si cercava.
- Se niente risponde lo dice, e non inventa.

## Prove

Undici ricerche dirette e otto frasi al bot: film di stasera, classifica e prossima partita, premio Nobel dell'anno, orario di una partita chiesto senza chiamarlo, un conto che non richiede ricerche e tre frasi da televisione. Otto risposte giuste su otto: sulle frasi della TV è rimasto zitto e non ha cercato niente. La risposta parla circa due secondi più tardi di quando sa già.

Errori trovati e corretti: «Inter» trovava «Intercity»; «sciopero treni» trovava notizie sul Trentino; ogni canale Rai compariva due volte; «ultima giornata» portava a campionati di anni fa.
