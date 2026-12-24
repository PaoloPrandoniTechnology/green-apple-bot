<div align="center">

# 🍏 Green Apple

### Il vecchio telefono che avevi nel cassetto diventa un robot che ti guarda, ti ascolta e ti risponde

<img src="docs/animazioni/reazioni.gif" width="720" alt="Gli occhi di Green Apple: si spaventa, gli gira la testa, si gode una carezza, protesta per un dito nell'occhio">

![Android 9 o più nuovo](https://img.shields.io/badge/Android-9%20o%20pi%C3%B9%20nuovo-3DDC84?logo=android&logoColor=white)
![Home Assistant](https://img.shields.io/badge/Home%20Assistant-necessario-18BCF2?logo=homeassistant&logoColor=white)
![Google Gemini](https://img.shields.io/badge/Google%20Gemini-piano%20gratuito-8E75B2?logo=googlegemini&logoColor=white)
![Versione 1.7](https://img.shields.io/badge/versione-1.7-6cc04a)

**[Che cos'è](#-che-cosè)** · **[Che cosa fa](#-che-cosa-sa-fare)** · **[Le chicche](#-le-chicche)** · **[Come si usa](#-come-si-usa)** · **[I comandi](#-i-comandi)** · **[Privacy](#-la-tua-privacy)** · **[Installalo a casa tua](#-installalo-a-casa-tua)** · **[Problemi](#-se-qualcosa-non-va)**

</div>

---

## 👀 Che cos'è

È un'app per un vecchio telefono Android. Lo appoggi su una mensola, collegato alla corrente, e sullo schermo compaiono **due occhi**.
Da quel momento non è più un telefono: è un piccolo robot di casa.

- **Ti vede**: quando entri nella stanza si sveglia e ti segue con lo sguardo.
- **Ti ascolta**: gli parli normalmente, in italiano, come a una persona.
- **Ti risponde a voce**, con la faccia giusta per quello che sta dicendo.
- **Comanda la casa**: luci, prese, televisione, riscaldamento.
- **Fa la guardia**, se vuoi: quando è a riposo segna che cosa succede.

Quando non c'è più nessuno sbadiglia, chiude gli occhi e spegne lo schermo. Appena torni, si sveglia così:

<p align="center"><img src="docs/animazioni/risveglio.gif" width="560" alt="Green Apple si sveglia: strizza gli occhi, li apre piano e mette a fuoco"></p>

> Le animazioni e le immagini di questa pagina sono riprese dallo schermo del telefono vero, un Galaxy Note 8 del 2017.

## ✨ Che cosa sa fare

| | |
|---|---|
| 💡 **Comanda la casa** | «Accendi la luce della camera», «quanti gradi ci sono in sala?» |
| ⏲ **Timer e promemoria** | «Metti un timer di dieci minuti per la pasta», «ricordami alle sei di chiamare il dentista» |
| 🔔 **Avvisa** | Dice a voce che cosa succede in casa e se qualcosa non va |
| 🔐 **Chiede prima** | Per le cose delicate, come aprire un cancello, aspetta il tuo sì |
| 🐈 **Riconosce le cose** | I tuoi gatti, che cosa c'è nel piatto, che cosa c'è nel frigorifero |
| 🛡 **Fa la guardia** | Ricorda chi è passato e i rumori strani, con la foto o il suono |
| 🔔 **Impara i suoni di casa** | Il citofono, la lavatrice, il forno: quando li sente ti avvisa |
| 💬 **Chiacchiera** | Risponde di solito in 2-5 secondi, e se ti fa una domanda aspetta la risposta |
| 🙂 **Ti riconosce** | Gli dici il tuo nome una volta e poi ti saluta per nome |
| 🎭 **Ha delle emozioni** | Diciotto espressioni: ride, si commuove, si preoccupa, arrossisce, è fiero, è confuso… |
| 🔋 **Sa come sta** | Conosce la sua batteria, se vede, se scotta, se è collegato. Quando è scarico chiede di essere messo in carica |
| 🌱 **Ha un carattere che cresce** | È curioso, ha giornate sì e giornate no, e cambia vivendo con te |
| 👆 **Sente il tocco** | Una carezza gli piace, un dito nell'occhio no. Se lo scuoti gli gira la testa |
| 🤚 **Sta zitto a un gesto** | Mano davanti allo schermo mentre parla, e smette |
| 🎨 **Cambia aspetto** | Quattro volti, sei colori, quattro voci, e il nome che vuoi tu |

## 🤩 Le chicche

Sono i dettagli che lo fanno sembrare vivo.

### Ti segue con gli occhi

La telecamera davanti cerca un viso o qualcosa che si muove, e gli occhi si girano da quella parte. Se cammini nella stanza, lo sguardo ti
accompagna. Quando non vede nessuno si guarda un po' intorno, come farebbe chiunque.

<p align="center"><img src="docs/schermate/sguardo.png" width="760" alt="Gli occhi guardano prima da una parte e poi dall'altra"></p>

### Nei suoi occhi si riflette la tua stanza

Guardalo da vicino: il riflesso negli occhi **non è disegnato**. È quello che la telecamera sta vedendo in quel momento, cioè la finestra, la
lampada, **anche te** se gli stai davanti.

Un occhio vero è una pallina lucida, e una pallina riflette le cose curve. Per questo l'immagine viene incurvata come da un obiettivo
**fisheye**, il grandangolo che piega le linee dritte. Poi viene resa appena trasparente, così sotto si vede ancora il colore dell'occhio. Più la
stanza è luminosa, più il riflesso è vivo; al buio sparisce.

<p align="center"><img src="docs/schermate/riflesso.png" width="860" alt="Ingrandimento dell'iride: le zone chiare sono la luce della stanza, incurvata come su una sfera"></p>
<p align="center"><i>A destra l'occhio ingrandito: le zone chiare sono la stanza vera, con i bordi che seguono la curva dell'occhio. Foto della versione 1.1: ora l'iride è disegnata meglio, il riflesso è lo stesso.</i></p>

L'immagine del riflesso è minuscola (80×60 puntini), non viene salvata e non esce dal telefono.

### Riconosce il tuo viso, e la tua voce

La prima volta ti chiede come ti chiami. Da lì in poi, quando ti vede, ti saluta per nome. Mentre chiacchierate impara anche il **timbro della
tua voce**: dopo qualche frase sa che sei tu anche se non ti vede. Se viso e voce non vanno d'accordo, nel dubbio non usa i ricordi di nessuno.

Non tiene foto né registrazioni: trasforma viso e voce in una fila di numeri, che resta nel telefono.

### Si ricorda quello che gli racconti

Se oggi gli dici che domani hai un colloquio, la volta dopo può chiederti com'è andato. La sua memoria imita quella delle persone:

- le **cose importanti** restano, le **piccole** sbiadiscono col tempo;
- quello che torna spesso nei discorsi si **rinforza**;
- i ricordi sono **separati per persona**: non racconta a uno quello che gli ha detto un altro;
- se gli dici «**dimentica che…**» lo cancella davvero.

*La memoria è un pezzo a parte, che oggi non è compreso in questa pagina: vedi la [nota in fondo all'installazione](#passo-4-il-telefono).*

### Ha un carattere, e cresce

Parte gentile, calmo e **molto curioso**. Poi cambia per quello che gli succede: tanto nelle prime settimane, come un neonato, poi sempre più piano, ma senza fermarsi.

- **Ha un umore.** Una carezza lo rallegra, un dito nell'occhio no, e gli si vede in faccia. Dopo qualche ora torna sereno.
- **Vuole conoscerti.** Comincia da cose semplici, come la musica che ascolti. Le domande più personali arrivano solo quando c'è confidenza.
- **Non si offende.** Se preferisci non dirgli una cosa, va bene così e parla d'altro.
- **Dice la sua.** Ha gusti suoi e può non essere d'accordo, con garbo. I comandi alla casa li esegue sempre.
- **Ognuno è un caso a sé.** Con chi parla spesso prende confidenza, con gli altri resta cordiale.

Dopo un po' di tempo chiedigli «**come sei cambiato?**»: racconta che cosa è cambiato e perché.

*Anche il carattere vive insieme alla memoria, nel pezzo a parte. Senza, il robot funziona ma resta sempre uguale.*

### Sa come sta

Chiedigli «**come stai?**»: non inventa. Sente davvero la sua batteria, la temperatura, la telecamera, la luce, il collegamento, e se qualcuno
l'ha appena spostato. Quando la batteria scende al 20% ha la faccia stanca, abbassa lo schermo e chiede di essere messo in carica; lo ripete una volta
sola, al 10%. Quando lo attacchi alla corrente ringrazia. Di notte e se non c'è nessuno sta zitto.

**Di notte è muto.** Si accende, guarda, ascolta, fa la guardia ed esegue i comandi come di giorno, ma risponde solo con la faccia: niente voce e
nessun suono. Gli orari sono quelli del monitor di casa in Home Assistant (se non ci sono, dalle 23 alle 7). Se di notte scade un timer arriva la
notifica sul telefono. Le operazioni che chiedono un sì, di notte non le fa: la domanda non si sentirebbe.

<p align="center"><img src="docs/schermate/preoccupato.png" width="560" alt="Preoccupato: occhi sgranati, denti stretti e una goccia di sudore"></p>

### Fa la guardia

Con l'interruttore **Guardia** acceso, quando è a riposo guarda e ascolta. Se succede qualcosa di importante lo segna, con una foto o con il rumore: una persona che passa, uno
sconosciuto, il gatto, un vetro che si rompe, un allarme. Poi puoi chiedergli «**che cosa è successo oggi?**», oppure guardare tutto dalla plancia.

- **Le voci non le registra mai.** Se in un rumore si sente parlare, butta via l'audio.
- **Si vede sempre.** Sul volto c'è scritto «guardia».
- **Dimentica.** Le cose da poco restano 30 giorni, quelle medie un anno, quelle importanti per sempre. Decidi tu, toccando la stella.
- **In diretta.** Dalla plancia puoi aprire telecamera e microfono. Sul volto compare «IN DIRETTA» in rosso e resta scritto chi ha guardato.

- **Dice chi era.** Se la persona è fra quelle che conosce, scrive il nome. Se l'ha appena riconosciuta si ricorda di che colore è vestita, e la riconosce anche di spalle: «credo di aver visto…, dai vestiti».
- **Il riassunto del mattino.** Al primo buongiorno racconta in due frasi che cosa è successo di notte.

Non è un antifurto: nelle prove ha riconosciuto 31 vetri rotti su 39 (5 solo come «forse»), e la televisione può ingannarlo.

*Gli eventi stanno insieme alla memoria, nel pezzo a parte. Senza, la guardia non può salvarli.*

### Impara i suoni di casa

Il citofono suona e tu sei in giardino? Insegnaglielo, e ti arriva una notifica sul telefono.

1. Nella plancia apri **Suoni** e tocca **Insegna un suono**. Scrivi come si chiama, per esempio «Citofono».
2. Fallo suonare tre volte, senza parlare. Sul volto compare «IMPARO».
3. Scegli che cosa fare quando lo sente: una **notifica** a chi vuoi, una **frase** detta da lui o dagli altoparlanti, una **luce** o una scena da accendere.

Oppure diglielo a voce: «**impara il suono del forno**».

**Se non è sicuro non fa niente**: te lo chiede nella plancia. Rispondi «Sì, era lui» o «No», e la volta dopo sbaglia meno.

**È curioso anche lui**: se sente più volte un suono che non conosce ti chiede che cos'è, al massimo una volta al giorno.

Ogni reazione può valere **solo se non c'è nessuno in casa**, o **solo di notte**.

Impara i suoni che hanno delle note, come un campanello o un bip. Un colpo o l'acqua che scorre no. Una serratura o un cancello non li apre mai per un suono: chiunque potrebbe imitarlo.

*Serve la guardia accesa, e il pezzo della memoria.*

### Riconosce i gatti e quello che mangi

Mettigli davanti il gatto e di' «**questo è il gatto …**»: poi lo saluta per nome. Due gatti dello stesso colore può confonderli. Se accendi **Foto a Gemini** puoi chiedergli
«**che cosa c'è nel piatto?**» o «**che cosa posso cucinare?**» davanti al frigorifero.

### Le pupille reagiscono alla luce

Al buio si allargano e gli occhi si sgranano; con troppa luce si stringono e gli occhi si strizzano. Anche il bianco dell'occhio prende un po' della
tinta della stanza: più caldo la sera con la lampada accesa, più freddo di giorno.

## 🎭 I suoi volti

Con **Occhi e bocca** ha un viso intero, con le guance che arrossiscono. Con **Occhi** ci sono solo gli occhi, su sfondo nero.

<table>
<tr>
<td align="center"><img src="docs/schermate/contento.png" width="400" alt="Contento"><br><b>Contento</b></td>
<td align="center"><img src="docs/schermate/ride.png" width="400" alt="Ride"><br><b>Ride</b></td>
</tr>
<tr>
<td align="center"><img src="docs/schermate/dispiaciuto.png" width="400" alt="Dispiaciuto"><br><b>Dispiaciuto</b></td>
<td align="center"><img src="docs/schermate/sorpreso.png" width="400" alt="Sorpreso"><br><b>Sorpreso</b></td>
</tr>
<tr>
<td align="center"><img src="docs/schermate/imbarazzato.png" width="400" alt="Imbarazzato, con le guance rosse"><br><b>Imbarazzato</b></td>
<td align="center"><img src="docs/schermate/affetto.png" width="400" alt="Affettuoso, con i cuori negli occhi"><br><b>Affettuoso</b></td>
</tr>
<tr>
<td align="center"><img src="docs/schermate/fiero.png" width="400" alt="Fiero, con le stelle negli occhi"><br><b>Fiero di sé</b></td>
<td align="center"><img src="docs/schermate/ascolta.png" width="400" alt="Ascolta con gli occhi grandi"><br><b>Ti ascolta</b> (solo occhi)</td>
</tr>
<tr>
<td align="center"><img src="docs/schermate/azzurro.png" width="400" alt="Curioso, con gli occhi azzurri"><br><b>Curioso, con gli occhi azzurri</b></td>
<td align="center"><img src="docs/schermate/assonnato.png" width="400" alt="Sta per addormentarsi"><br><b>Sta per addormentarsi</b></td>
</tr>
<tr>
<td align="center"><img src="docs/schermate/bocca.png" width="400" alt="Solo la bocca"><br><b>Solo la bocca</b></td>
<td align="center"><img src="docs/schermate/supercar.png" width="400" alt="Supercar"><br><b>Supercar</b>: le lineette seguono la voce</td>
</tr>
</table>

## 🗣 Come si usa

1. **Se dorme**, chiamalo: «**Green Apple**» (o il nome che gli hai dato). Oppure passagli davanti, o tocca lo schermo.
2. **Se ha gli occhi aperti**, parla e basta: non serve ripetere il nome.
3. **Per farlo smettere** di parlare, tocca lo schermo o metti la mano davanti.

| Per la casa | Per lui | Per chiacchierare |
|---|---|---|
| «Accendi la luce della camera» | «Diventa Supercar» | «Com'è andata oggi?» |
| «Spegni la TV della sala» | «Metti gli occhi azzurri» | «Inventa una filastrocca sulla mela» |
| «Quanti gradi ci sono in sala?» | «Parla più piano» | «Spiegami perché il cielo è blu» |

**La prima volta** che ti vede ti chiede come ti chiami. Se glielo dici si ricorda di te; se cambi idea basta dire «**dimenticami**».

## 🎛 I comandi

Tutte le impostazioni stanno in una pagina di Home Assistant, che si apre dal computer o dal telefono. Le modifiche arrivano subito al bot.

<p align="center"><img src="docs/schermate/plancia.png" width="900" alt="La plancia di Home Assistant con i comandi del bot, divisi in Volto, Voce e Privacy"></p>

| | Comando | Che cosa cambia |
|---|---|---|
| 🎭 | **Cosa mostra** | Il volto: Occhi, Occhi e bocca, Bocca, Supercar |
| 🎨 | **Colore** | Verde, Azzurro, Rosso, Ambra, Viola, Bianco |
| 🔆 | **Luminosità** | Quanto è luminoso lo schermo |
| 💤 | **Si addormenta** | Dopo quanti secondi senza vedere nessuno chiude gli occhi |
| 🗣 | **Con che voce parla** | Due voci da donna e due da uomo |
| 🔊 | **Volume** | Quanto parla forte. Di notte è sempre zero, al mattino torna com'era |
| 🔔 | **Quando si sveglia**, **Quando si addormenta** | Il suono che fa: Energia, Goccia, Scia, Battito, Sonar, Cinguettio, oppure Nessuno. Appena lo cambi te lo fa sentire |
| 🏷 | **Nome** e **Parola di attivazione** | Come si chiama e come lo svegli. Qui si chiama «Cippi»: puoi dargli il nome che vuoi |
| 🎙 | **Microfono** | Spento, non sente più niente: se lo tocchi si sveglia, ma non ti ascolta |
| 📷 | **Telecamera** | Spenta, non vede più niente: niente saluti, sguardo che ti segue e riflesso negli occhi |
| 🛡 | **Guardia** | A riposo segna che cosa succede. Tiene acceso lo schermo, così si vede |
| 🖼 | **Foto a Gemini** | Permette di mandare una foto a Google per capire che cosa c'è. All'inizio è spento |
| 🎵 | **Sottofondo** | Un suono bassissimo che cambia con il suo umore |

In cima alla prima pagina ci sono la telecamera e l'audio in diretta (**Guarda** e **Ascolta**), gli ultimi quattro eventi e i timer.
Altre pagine della plancia: **Carattere** (umore, confidenza), **Assistente** (timer e avvisi), **Guardia** (diretta ed eventi) e **Suoni** (quelli che riconosce, e come insegnarne).

*La foto è di una versione precedente: mancano la diretta, gli eventi, i timer, i suoni e gli interruttori nuovi.* Volto, colore, voce, nome, volume e luminosità si cambiano anche **a voce**: «diventa azzurro»,
«parla più piano», «da oggi ti chiami…».

## 🧠 Come funziona

Il telefono fa gli occhi, le orecchie e la bocca. A capire e a rispondere ci pensano altri due pezzi:

```mermaid
flowchart LR
    TU(["🧑 Tu"]) -- "parli" --> TEL["📱 Telefono<br/>occhi, orecchie, voce"]
    TEL -- "la tua frase" --> HA["🏠 Home Assistant<br/>il centralino di casa"]
    HA -- "domanda" --> G["☁️ Google Gemini<br/>capisce e risponde"]
    G -- "risposta" --> HA
    HA -- "comandi" --> CASA["💡 Luci, prese, TV"]
    HA -- "risposta" --> TEL
    TEL -- "ti risponde" --> TU
```

- **Home Assistant** è un programma gratuito che comanda i dispositivi di casa di marche diverse. Gira su un piccolo computer sempre acceso.
- **Google Gemini** è l'intelligenza artificiale di Google. Il piano gratuito ha un limite di richieste al giorno.

## 🔒 La tua privacy

Un robot con microfono e telecamera merita risposte chiare.

| | Dove va |
|---|---|
| 📷 **Immagini della telecamera** | Restano nel telefono, tranne nei tre casi qui sotto |
| 🛡 **Foto e rumori della guardia** (se la accendi) | Su un computer di casa. Li vedono e li cancellano solo gli adulti di casa. Mai le voci |
| 📡 **Diretta** (se qualcuno la apre) | Passa da Home Assistant a chi guarda. Non viene registrata, e sul volto compare «IN DIRETTA» |
| 🖼 **Foto a Gemini** (se lo accendi) | **Va a Google** una foto, coi visi coperti, quando gli chiedi che cosa vede o per descrivere un evento. Le foto mandate da Telegram non hanno i visi coperti |
| 😴 **Quello che dici mentre dorme** | Resta nel telefono finché non dici il suo nome |
| 👀 **Quello che dici mentre è sveglio** | **Va a Google**, per essere capito, anche se non stavi parlando con lui |
| 💭 **Ricordi, umore e confidenza** (se hai il pezzo della memoria) | Stanno su un computer di casa. A ogni frase vanno a Google quelli che c'entrano, e a fine chiacchierata Google rilegge la conversazione per capire che cosa ricordare |
| 🙂 **Viso e voce di chi conosce** | Restano nel telefono, come una fila di numeri: mai foto né registrazioni. Solo di chi gli ha detto il nome |

> [!IMPORTANT]
> Nel piano gratuito Google può usare le frasi per migliorare i suoi prodotti. Avvisa chi vive con te e gli ospiti, soprattutto
> prima di accendere la guardia: riprendere di nascosto chi è in casa è vietato. Microfono, telecamera e guardia si spengono quando vuoi.

---

## 🛠 Installalo a casa tua

Non è un'app da scaricare dal Play Store: va preparata una volta con il computer. Non serve saper programmare, ma ci vogliono pazienza e
qualche ora. Se non hai mai usato Home Assistant, fatti aiutare da chi lo conosce.

### Che cosa ti serve

- [ ] Un **telefono Android** da tenere sempre in carica, con **Android 9 o più nuovo**. È provato solo sul Galaxy Note 8: su altri dovrebbe andare, ma non è garantito.
- [ ] **[Home Assistant](https://www.home-assistant.io/installation/)** già funzionante, sulla stessa rete Wi-Fi del telefono.
- [ ] Un **account Google**, per la chiave gratuita di Gemini.
- [ ] Un **computer Windows** con [Android Studio](https://developer.android.com/studio) (gratuito) e un cavo USB. Con Mac e Linux si può, ma i modelli vanno messi [a mano](docs/tecnica.md#compilare-e-installare).

### Passo 1: il cervello (Google Gemini)

1. Vai su [aistudio.google.com/apikey](https://aistudio.google.com/apikey), entra con il tuo account e crea una **chiave API**. È come una password: non darla a nessuno.
2. In Home Assistant apri **Impostazioni → Dispositivi e servizi → Aggiungi integrazione**, cerca **Google Gemini** e incolla la chiave.
3. Nella pagina dell'integrazione aggiungi un **agente di conversazione**:
   - nome: `Green Apple`
   - istruzioni: tutto il testo di [`istruzioni.txt`](home-assistant/istruzioni.txt)
   - strumenti: **Device control** (così vede solo i dispositivi che scegli tu)
   - togli la spunta alle impostazioni consigliate, poi scegli il modello `gemini-3.1-flash-lite` e il ragionamento **Minimo**: risponde molto prima.
4. Nella stessa pagina aggiungi un servizio di **riconoscimento vocale** (speech-to-text):
   - nome: `Green Apple STT`
   - istruzioni: `Trascrivi l'audio, in italiano. Rispondi solo con le parole dette, senza commenti.`
   - stesso modello e stesso ragionamento.

### Passo 2: Home Assistant

1. **I comandi del bot.** Copia [`bot.yaml`](home-assistant/bot.yaml) nella cartella `packages` dentro la configurazione di Home Assistant (se non c'è, creala).
   In `configuration.yaml` devono esserci queste righe; se `homeassistant:` c'è già, aggiungi solo la seconda:

   ```yaml
   homeassistant:
     packages: !include_dir_named packages
   ```

   Poi riavvia Home Assistant. Nella stessa cartella puoi aggiungere i pezzi che ti interessano: [`assistente.yaml`](home-assistant/assistente.yaml) (timer, avvisi, conferme),
   [`regola.yaml`](home-assistant/regola.yaml), [`frasi.yaml`](home-assistant/frasi.yaml), [`vista.yaml`](home-assistant/vista.yaml) (foto a Gemini). [`carattere.yaml`](home-assistant/carattere.yaml) e
   [`guardia.yaml`](home-assistant/guardia.yaml) servono solo con la memoria. Le spiegazioni sono nelle prime righe di ogni file.
2. **L'assistente.** In **Impostazioni → Assistenti vocali** aggiungine uno in italiano, con agente `Green Apple` e riconoscimento vocale `Green Apple STT`.
   Deve chiamarsi esattamente **`Green Apple`**: l'app lo cerca con questo nome.
3. **Che cosa può comandare.** Sempre in **Assistenti vocali**, nella scheda **Esponi**, scegli i dispositivi. Aggiungi anche lo script **Bot, cambia aspetto e voce**, che gli
   permette di cambiare volto quando glielo chiedi. Serrature, cancelli e allarmi: lasciali fuori, oppure dai loro l'etichetta **Delicato**, così chiede sempre conferma.
4. **La plancia.** Crea una plancia nuova e incolla [`plancia.yaml`](home-assistant/plancia.yaml) (le istruzioni sono nelle prime righe del file). Poi imposta:

   | Voce | Per cominciare |
   |---|---|
   | Nome, Parola di attivazione | `Green Apple` |
   | Volume, Luminosità | 70% |
   | Si addormenta dopo | 10 secondi |
   | **Microfono, Telecamera** | **accesi** (all'inizio sono spenti) |

5. **Un utente per il bot.** In **Impostazioni → Persone → Utenti** creane uno **non amministratore**: è quello con cui entrerà il telefono. Solo per la diretta deve essere amministratore e collegato a una persona.

### Passo 3: preparare l'app

1. In cima a questa pagina premi **Code → Download ZIP** ed estrai la cartella.
2. Scarica i modelli, cioè le parti che gli fanno riconoscere parole, visi e voci (circa 80 MB; per i rumori della guardia serve anche [Python](https://www.python.org/downloads/)). Apri **PowerShell** nella cartella estratta ed esegui:

   ```powershell
   powershell -ExecutionPolicy Bypass -File scarica-modelli.ps1
   ```

3. Apri la cartella con **Android Studio**. La prima volta si ferma con «Manca l'indirizzo di Home Assistant»: è normale.
4. Apri il file `local.properties` (se manca, crealo nella cartella principale) e aggiungi l'indirizzo del **tuo** Home Assistant, quello che usi nel browser di casa:

   ```properties
   casa.url=http://192.168.1.10:8123
   ```

5. Premi **Sync Project with Gradle Files** (l'elefante in alto a destra) e aspetta che finisca.

### Passo 4: il telefono

1. Accendi il **debug USB**: in **Impostazioni → Informazioni sul telefono** tocca sette volte **Numero build** (sui Samsung è dentro **Informazioni software**), poi in
   **Opzioni sviluppatore** attiva **Debug USB**.
2. Collega il telefono al computer e accetta la richiesta che compare sullo schermo.
3. In Android Studio premi il triangolo verde **Run**. Dopo qualche minuto l'app si apre sul telefono.
4. Dai i permessi di **microfono** e **telecamera**, poi entra con l'utente creato per il bot.
5. Imposta lo **spegnimento dello schermo** del telefono a 10-15 secondi e scegli Green Apple come **app Home**, così riparte da solo dopo un riavvio.
6. Appoggialo sulla mensola, in carica, e di' «**Green Apple**». 🍏

> [!NOTE]
> **La memoria delle chiacchierate non è compresa.** A casa nostra il bot ricorda anche che cosa gli hai raccontato, grazie a un servizio a parte che non sta in
> questa pagina. Senza, funziona tutto il resto: ti riconosce e chiacchiera, ma non ricorda i discorsi dei giorni prima.

## 🩹 Se qualcosa non va

| Che cosa succede | Che cosa fare |
|---|---|
| Il volto è **grigio** | Non trova Home Assistant: controlla il Wi-Fi e l'indirizzo in `local.properties`. Se lo correggi, premi di nuovo **Run** |
| C'è scritto **Microfono spento** | Accendilo dalla plancia |
| Non si sveglia quando passi | Accendi la telecamera dalla plancia; al buio non vede |
| **Non conosco «…»** | La parola scelta non è nel suo vocabolario: provane un'altra, meglio due parole italiane comuni |
| Dice che **non riesce a collegarsi alla casa** | Come sopra: Wi-Fi o Home Assistant spento. Ci riprova da solo |
| Chiede la carica **anche se è attaccato** | Il caricatore o il cavo non ce la fanno: cambiali |
| Non riconosce un suono insegnato | Fagli sentire altri esempi dal posto dove sta di solito, e rispondi quando chiede «era lui?» |
| Non sente il suo nome | Avvicinati e parla a voce normale. Con la TV alta fa fatica |
| Risponde ma non comanda la casa | Il dispositivo non è esposto: passo 2, punto 3 |
| A un certo punto smette di rispondere | Forse sono finite le richieste gratuite di Gemini per oggi. Tornano il giorno dopo |

**I suoi limiti:** funziona solo in casa, sul Wi-Fi. Parla solo italiano. Le risposte dipendono dai server gratuiti di Google, che ogni tanto sono lenti.

## 📚 Per i più curiosi

- [Come è fatto dentro](docs/tecnica.md): il codice, le prove, le misure.
- [Lo studio sulle espressioni](docs/espressioni.md): come si muovono davvero occhi e sopracciglia.

### Le ricerche

Prima di costruire ogni pezzo si è studiato come farlo. Per il carattere sono stati studiati la psicologia delle persone e i robot già esistenti. È tutto qui, con le fonti:

- [Come è fatto il carattere umano](docs/ricerche/carattere-umano.md): di che cosa è fatto, quanto dura un'emozione, quanto si cambia nella vita. Da qui viene l'idea degli strati:
  l'umore cambia in ore, la confidenza in settimane, il carattere in mesi.
- [Come costruire il carattere di un robot](docs/ricerche/architetture-del-carattere.md): che cosa hanno provato gli altri, da AIBO a Vector, che cosa lega e che cosa stanca, e i rischi da evitare,
  come far sentire in colpa chi se ne va.
- [Il progetto del carattere e della memoria](docs/ricerche/progetto-carattere-e-memoria.md): le scelte fatte, i numeri e le prove, comprese quelle andate male.
- [Da robot che chiacchiera ad assistente di casa](docs/ricerche/assistente-di-casa.md): conferme, timer, avvisi, e perché il sì a un'operazione delicata non lo decide l'intelligenza artificiale.
- [Riconoscere cose, gatti e cibo](docs/ricerche/vista.md): che cosa si capisce nel telefono, che cosa serve mandare a Google, le prove.
- [La guardia](docs/ricerche/guardia.md): che cosa vale un ricordo, come si riconoscono i rumori, i limiti di legge e le misure, comprese quelle deludenti.
- [Insegnargli un suono](docs/ricerche/suoni.md): come riconosce proprio il tuo citofono, i due metodi provati e quante volte sbaglia.
- [L'analisi completa della 1.5](docs/ricerche/analisi-1.5.md): tutti i difetti trovati, i tempi veri di risposta e come può migliorare.
- [L'analisi della prima app](docs/ricerche/analisi-app-0.5.md): i difetti trovati nella 0.5 e le proposte per il volto.

**Progetti collegati:** l'app nasce nella repo privata [`domotica-casa`](https://github.com/PaoloPrandoniTechnology/domotica-casa), la casa che il bot comanda.
L'idea viene da [Orbit](https://github.com/dinosaurmike/Orbit); il codice è scritto da zero.

## 📄 Licenza

[MIT](LICENSE): puoi usarlo, modificarlo e condividerlo liberamente, lasciando la nota con il nome dell'autore. È un progetto fatto per divertimento, senza
garanzie. I modelli scaricati a parte hanno le loro licenze (Apache 2.0 e MIT).
