# 🧩 La memoria di Green Apple

Un piccolo programma che gira su un computer sempre acceso e tiene i **ricordi**, il **carattere**, gli **eventi della guardia**, i **suoni insegnati**, le **canzoni sentite** e **la storia del robot**: dov'è stato, che cosa gli è successo. Cerca anche le risposte su internet e ogni notte ripensa alla giornata. Il [robot](../README.md) funziona anche
senza: chiacchiera e comanda la casa, ma non si ricorda i discorsi di ieri.

È scritto in Python senza niente da scaricare a parte: usa solo quello che c'è già dentro Python 3, compreso il database SQLite. L'unica eccezione, facoltativa, è il riconoscimento delle canzoni.
Occupa **circa 35 MB di memoria** in tutto il container e risponde in pochi millesimi di secondo.

## Installarla

Ti serve un computer con Debian, Ubuntu o Raspberry Pi OS, oppure un Proxmox, sulla **stessa rete di casa**. Home Assistant deve avere un **indirizzo fisso**: la memoria lo riconosce da quello.
Negli esempi Home Assistant è `192.168.1.10`: metti il tuo.

**Con Proxmox.** Apri la Shell del nodo e incolla. Crea da solo un container Debian (256 MB di RAM, 3 GB di disco) e ci installa tutto, in meno di un minuto:

```sh
wget -qO- https://github.com/PaoloPrandoniTechnology/green-apple-bot/archive/refs/heads/main.tar.gz | tar xz
cd green-apple-bot-main/memoria
bash proxmox.sh 192.168.1.10
```

L'indirizzo lo dà il router: poi **bloccalo nel router**, così non cambia. Per sceglierlo tu: `bash proxmox.sh 192.168.1.10 192.168.1.20/24 192.168.1.1` (il tuo, poi il router).
Ponte di rete e disco diversi da quelli soliti: `PONTE=vmbr1 DISCO=local-zfs bash proxmox.sh …`

**Senza Proxmox.** Stesse prime due righe, poi:

```sh
sudo bash installa.sh 192.168.1.10
```

**Riconoscere le canzoni (facoltativo).** Metti `MUSICA=si` davanti: `MUSICA=si bash proxmox.sh …` oppure `sudo MUSICA=si bash installa.sh …`. Scarica [ShazamIO](https://github.com/shazamio/ShazamIO), circa 40 MB, e gli serve internet.
Si può aggiungere anche dopo, rilanciando `installa.sh`; se non si installa, tutto il resto funziona.

Alla fine scrive la riga da mettere in `local.properties`, per esempio `memoria.url=http://192.168.1.20:8098`. Il resto (Gemini, Home Assistant, app) è nel
[passo 5 del README](../README.md#passo-5-la-memoria-la-guardia-e-i-suoni-).

> [!IMPORTANT]
> La chiave d'accesso va **al primo telefono che si collega**: installa e apri subito l'app. Non aprire mai la porta 8098 verso internet.

## Usarla

| Che cosa | Comando, da `root` sul computer della memoria |
|---|---|
| Funziona? | `systemctl status memoria-bot` |
| Che cosa dice | `journalctl -u memoria-bot -n 50` |
| Come sta il robot: tratti, umore, legami | `runuser -u memoria -- python3 /opt/memoria/cura.py` |
| Rimettere il carattere di quel giorno | `runuser -u memoria -- python3 /opt/memoria/cura.py torna 2027-01-31` |
| Ricominciare il carattere da zero (i ricordi restano) | `runuser -u memoria -- python3 /opt/memoria/cura.py nasci` |
| Hai cambiato telefono | `rm /opt/memoria/dati/chiave /opt/memoria/dati/chiave.usata`, poi apri l'app |
| Aggiornare | scarica di nuovo la cartella e rilancia `installa.sh`: i ricordi non si toccano |

Con Proxmox si entra nel container con `pct enter` e il suo numero.

**Le copie.** Ogni notte alle 3:05 il database viene copiato in `/copie`, un file per giorno della settimana. Foto e rumori della guardia stanno solo lì, in `/copie/eventi`. Se puoi, fai in modo che `/copie`
sia su un altro disco: su un solo disco, se si rompe si perde tutto.

## Come ricorda

| Livello | Che cosa contiene | Quando torna in mente |
|---|---|---|
| **Scheda** della persona, al massimo 100 parole | chi è, gusti, lavoro, persone care, come parlarle | sempre, a inizio conversazione |
| **Ricordi** (fatti, episodi, cose in sospeso) | una frase, importanza 1-10, sinonimi, data, tono | quando la frase detta li richiama |
| **Impegni** | un ricordo con una data | il giorno prima, il giorno stesso e subito dopo |
| **Lezioni** | al massimo otto regole su come rispondere, nate dai suoi errori | sempre; spariscono dopo 60 giorni se niente le conferma |
| **Quaderno suo** | gusti, opinioni e prime volte del robot, senza nomi | come i ricordi |
| **Diario** degli scambi | le frasi vere | mai da solo: serve a capire i ricordi, e scade dopo 90 giorni |

1. Mentre si parla, l'app chiede i ricordi legati alla frase (aspetta al massimo 300 ms, poi va avanti senza) e li mette accanto alla domanda per Gemini.
2. Due minuti dopo la fine, Gemini rilegge la conversazione e propone che cosa tenere, che cosa non è più vero e che cosa gli è stato chiesto di dimenticare. Se Google è sovraccarico si riprova
   dopo 4, 8, 32 minuti, 2 e 8 ore, un giorno e mezzo. Se hai collegato Claude, dal secondo tentativo ci pensa lui.
3. **Dimentica come le persone**: ogni ricordo sbiadisce col tempo, più piano se è importante, e si rinforza quando serve davvero. Le cose da poco (1-3) spariscono dopo 3-7 mesi, quelle da 6 in su mai.
   Compleanni, allergie e «ricordati che…» non sbiadiscono. Con «ti ricordi…?» ripesca anche quello che è sbiadito.
4. Quando attacca discorso parte dalle **cose in sospeso**: «com'è andato il collaudo?». La stessa cosa la chiede al massimo una volta a settimana.
5. Di notte, fra le 2 e le 6, Gemini rilegge i ricordi nuovi e mette ordine: unisce i doppioni e riconosce le abitudini.
6. Se hai collegato Claude, alle 3:05 rilegge la giornata e le richieste di migliorare («segnati che devi…»): una riflessione, al massimo due lezioni nuove, e la ricerca di quello che non aveva saputo dire. I nomi non partono: diventano P1 e P2.

Le formule sono in [come è costruito](../docs/architettura.md#la-memoria-la-matematica); le ricerche da cui nascono in [`docs/ricerche/`](../docs/ricerche/README.md).

## I file

| File | Che cosa fa |
|---|---|
| `servizio.py` | il servizio HTTP, porta 8098: accessi, copie della notte |
| `memoria.py` | ricordi: ripescarli, salvarli, dimenticarli; le domande per Gemini |
| `carattere.py` | cinque tratti, umore, confidenza per persona, 26 curiosità |
| `eventi.py` | la guardia: eventi, foto, rumori, scadenze |
| `animali.py` | animali di casa: scheda, colori, passaggi, chi manca da troppo |
| `suoni.py` | suoni insegnati: esempi giusti e sbagliati, reazioni |
| `musica.py`, `riconosci.py` | canzoni sentite: conferma, elenco, copertine; la domanda a Shazam |
| `coscienza.py` | la sua storia: stanze, riavvii, abitudini, quanto ci azzecca, il riassunto della notte ([studio](../docs/ricerche/consapevolezza.md)) |
| `sapere.py` | le ricerche: internet, Wikipedia, notizie, guida TV, meteo, calcio, dizionario, cambio, terremoti ([studio](../docs/ricerche/sapere.md)) |
| `crescita.py` | le lezioni, le domande rimaste senza risposta, la riflessione della notte ([studio](../docs/ricerche/miglioramento-notturno.md)) |
| `allenamento.py` | le domande preparate per ogni ricordo, l'esame, la pagella, quando è meglio non attaccare discorso ([studio](../docs/ricerche/pagella.md)) |
| `prove_notte/` | le prove scritte dal robot insieme alle sue correzioni |
| `voce.py` | la voce naturale di Google, con il tetto mensile |
| `cura.py` | guarda o rimette a posto il carattere |
| `prova.py` | le prove; `installa.sh` le esegue prima di ripartire. `python3 prova.py peso` misura la velocità con 100.000 ricordi finti |
| `installa.sh`, `proxmox.sh`, `memoria-bot.service` | installazione e avvio automatico |

## La voce naturale (facoltativa)

Metti la chiave di Google Cloud Text-to-Speech in `/opt/memoria/dati/chiave-google` (proprietario `memoria`, permessi 600). Se la chiave ce l'ha un altro computer di casa che risponde come Google, scrivi il suo indirizzo in
`/opt/memoria/dati/voce-indirizzo`. Senza nessuno dei due il robot usa le voci del telefono. Si ferma a 700.000 caratteri al mese.

## Claude e le ricerche (facoltativi)

- Le ricerche funzionano subito e non chiedono chiavi. Se l'accesso libero di [Tavily](https://tavily.com/) non basta, metti una chiave gratuita in `/opt/memoria/dati/chiave-tavily`.
- Per le lezioni della notte serve un piccolo servizio di casa che abbia la chiave di Claude e tenga il conto della spesa. Riceve `{modello, sistema, testo, massimo}` e risponde `{testo, speso}`; il suo indirizzo va in `/opt/memoria/dati/pensa-indirizzo`. Senza, tutto il resto funziona.
- Per cercare i ricordi anche per significato c'è [`significato/`](../significato/): un modello piccolo e gratuito che gira in casa. Su un computer con 500 MB di memoria liberi: `sudo bash installa.sh INDIRIZZO_DELLA_MEMORIA`; alla fine dice quale indirizzo scrivere in `/opt/memoria/dati/significato-indirizzo`. Per toglierlo basta cancellare quel file.

## Chi può chiedere che cosa

Tutto è JSON. Le richieste dell'app sono `POST` con `Authorization: Bearer` e la chiave.

| Indirizzo | Chi | A che cosa serve |
|---|---|---|
| `/abbina` | il primo telefono, finché non ha usato la chiave | dà la chiave |
| `/ricorda`, `/scambio`, `/compito`, `/esito`, `/dimentica` | app | ricordi: prima, durante e dopo la chiacchierata |
| `/evento` | app | una carezza, uno scossone, la batteria; risponde con l'umore |
| `/guardia`, `/mattino` | app | segna o corregge un evento; il riassunto della notte |
| `/suoni`, `/suoni/esempio` | app | le impronte dei suoni, un esempio nuovo |
| `/musica` | app | 12 secondi di suono, tenuti solo in memoria; risponde che canzone è |
| `/animali/visto`, `/animali/esempio` | app | un gatto riconosciuto adesso, un esempio nuovo del mantello |
| `/coscienza` | app | si è acceso, l'hanno spostato, sa dov'è |
| `/voce` | app | legge una frase con la voce naturale; l'audio non viene salvato |
| `/coscienza` (`GET`) | solo l'indirizzo di Home Assistant | dove si trova e che cosa gli è successo, mai le persone |
| `/sapere`, `/crescita`, `/lezioni/togli`, `/officina/…` | solo l'indirizzo di Home Assistant (o l'app con la chiave) | le ricerche; lezioni, versioni e ritorno indietro |
| `/plancia` (`GET`) | solo l'indirizzo di Home Assistant | numeri del carattere, mai i ricordi |
| `/eventi…`, `/suoni/…`, `/animali…`, `/canzoni…`, `/copertina/…`, `/calma`, `/indietro` | solo l'indirizzo di Home Assistant (o l'app con la chiave) | la plancia; Home Assistant controlla chi è l'utente |
| `/conta` | app | quanti ricordi ci sono, quando è l'ultima copia |

## La riservatezza

- I ricordi di uno non vanno a un altro. Di chi non riconosce, dal viso o dalla voce, non tiene niente, tranne i nomi degli animali di casa.
- Ha l'istruzione di non salvare password, codici, soldi, indirizzi, diagnosi e cose intime.
- «**Dimentica che…**» cancella davvero il ricordo e lo scambio da cui veniva. «**Dimenticami**», dopo un sì, cancella tutto di quella persona.
- Per capire le conversazioni il testo passa da Gemini, o da Claude se Google ha finito le richieste, come già le domande al robot. Il database resta a casa tua.
- Sulla rete di casa le richieste viaggiano in chiaro (`http`): va bene in casa, non fuori.

**Limite noto:** cerca per parole, non per significato. Nelle prove, su 39 domande dette in modi diversi trova il ricordo giusto 37 volte; su 20 frasi che non c'entrano ne tira fuori uno lo stesso 9 volte,
e Gemini ha l'istruzione di non usarlo.
