# Le espressioni di Green Apple: studio e applicazione

Ricerca del 23/12/2026 su muscoli del viso, microespressioni ed emozioni, e come ogni risultato è finito nei movimenti del bot.
Il codice è in `Volto.kt` (movimenti e disegno) e in `Logica.kt` (`Umore`, le espressioni).

## 1. I muscoli

Gli studiosi descrivono il viso con il **FACS**, un elenco numerato di movimenti elementari («unità d'azione», AU). Il bot ne ha una
versione ridotta: sette muscoli principali, più altri dalla 1.2 (bocca aperta, larga, storta o tremante, guance, rossore, occhi lucidi, testa, sguardo).

| Muscolo | Unità | Che cosa fa | Nel bot (`Umore`, in ordine) |
|---|---|---|---|
| Elevatore della palpebra, orbicolare | AU5, AU43 | apre, socchiude, chiude l'occhio | 1. palpebra di sopra |
| Orbicolare dell'occhio | AU6 | alza la guancia: il sorriso «degli occhi» | 2. guancia |
| Frontale | AU1, AU2 | alza le sopracciglia | 3. sopracciglia su |
| Frontale interno (+) / corrugatore (−) | AU1 / AU4 | angolo interno su (tristezza) / fronte aggrottata | 4. inclinazione |
| Frontale di un lato solo | AU2 | un sopracciglio alzato: dubbio, furbizia | 5. un sopracciglio |
| Zigomatico (+) / depressore dell'angolo (−) | AU12 / AU15 | angoli della bocca su o giù | 6. bocca |
| Sfintere e dilatatore dell'iride | — | pupilla stretta o larga | 7. pupilla |

## 2. Emozioni e movimenti

| Emozione | Combinazione più citata | Nel bot |
|---|---|---|
| Gioia | AU6 + AU12 | guancia e bocca salgono insieme; se ride gli occhi si chiudono ad arco |
| Tristezza | AU1 + AU4 + AU15 (ne esistono varianti) | sopracciglia alte al centro, sguardo in basso, bocca che trema, lacrime |
| Sorpresa | AU1 + AU2 + AU5, bocca aperta | occhi spalancati, pupilla piccola, bocca tonda |
| Concentrazione | AU4 leggera | fronte appena aggrottata, sguardo in alto di lato |
| Imbarazzo | sguardo in basso di lato, sorriso trattenuto | testa girata, guance rosse, bocca che trema, ogni tanto sbircia |
| Preoccupazione | AU1 + AU4, occhi aperti | sopracciglia alte al centro, pupille strette, denti stretti, sguardo che cerca di qua e di là |
| Interesse | occhi più aperti | ascolto: occhi aperti, pupilla larga, sopracciglia che seguono la voce |

**Attenzione al limite di questi elenchi.** Una grande revisione del 2019 (Barrett e altri) mostra che la stessa faccia non vuol dire
sempre la stessa emozione: conta il contesto. Per questo il bot lega l'espressione a quello che sta succedendo (ascolta, pensa, dice una
brutta notizia) e la rinforza con i segni dei manga, che sono una convenzione e quindi non lasciano dubbi.

## 3. Tempi: è qui che un volto sembra vivo o finto

| Che cosa dice la ricerca | Come è applicato |
|---|---|
| **Microespressioni**: durano meno di 500 ms, e arrivano al massimo in meno di 260 ms | un lampo di 450 ms (120 per arrivare) nei passaggi: *chiamato*, *ho capito*, *sono spiazzato* (`lampo`) |
| Il **sorriso** spontaneo dura di più di quello finto: apertura 1,2 s contro 0,6, e si spegne piano (sull'apertura gli studi non sono tutti d'accordo) | il sorriso si apre e si spegne lentamente; la sorpresa scatta (`passo`) |
| Nel **battito** la palpebra scende più in fretta di quanto risalga; 50-130 ms per scendere, circa un terzo di secondo in tutto, 11-19 al minuto | 80 ms giù, risalita lenta, 270 ms in tutto, circa 14 al minuto |
| Chi **ascolta** batte le palpebre più a lungo insieme ai cenni: chi parla lo legge come «ho capito» | col cenno della testa un battito lungo, 480 ms |
| Le **sopracciglia aggrottate** di chi ascolta vogliono dire «non capisco» | mentre ascolta non le aggrotta mai |
| Un assistente deve far **vedere** che sta ascoltando (scelta nostra, non da uno studio) | nelle pupille cinque barrette che seguono la voce di chi parla, dal centro verso i lati; nel silenzio restano basse ma sono barre, mai puntini: quelli sono di chi pensa (dalla 1.23) |
| Occhi **aperti** = interesse, attesa; occhi **stretti** = sospetto, giudizio. È l'indizio che pesa di più | ascolto con gli occhi più aperti che a riposo; stretti solo quando fa il furbo |
| Chi pensa **distoglie lo sguardo**, di solito in alto | mentre pensa guarda in alto di lato, con la pupilla larga e tre puntini che si accendono uno dopo l'altro (dalla 1.9) |
| Essere fissati mette a disagio dopo **3-5 secondi** | mentre parla distoglie lo sguardo per un attimo ogni 3-5 secondi |

- Le **sopracciglia** hanno tre muscoli separati: la punta interna sale da sola (tristezza), scende verso il naso raddrizzando la linea (fronte
  aggrottata), l'arco intero si alza e si incurva (sorpresa) o uno solo (curiosità). Parlando seguono le sillabe; a riposo ogni tanto guizzano.
- La **pupilla** segue la luce vera (sensore del telefono): si stringe in fretta, si allarga piano, e dopo qualche secondo l'occhio si abitua.
  Al buio occhi sgranati e pupille larghe; con troppa luce, o accesa di colpo, pupille a spillo e occhi strizzati. Quanto, è una scelta nostra.

- **Reazioni al tocco e al movimento** (scelte nostre): urto = occhi sgranati e pupille a spillo in 80 ms, poi cerca a destra e a sinistra e batte gli
  occhi; sollevato = guarda giù, di qua, di là e in alto; scosso = spirale negli occhi che girano sempre più piano, poi strizza; carezza = occhi ad
  arco `^`, guance su, testa verso la mano; dito nell'occhio = si chiude solo quello, poi sopracciglia aggrottate.

Scelte nostre, non misurate da questi studi: l'ordine dei muscoli (sopracciglia, palpebre, guancia, bocca, pupilla), gli occhi che scattano
con la testa che segue piano, le palpebre che accompagnano lo sguardo, la testa inclinata durante l'ascolto.

## 4. Il linguaggio dei manga

- Occhi chiusi con un significato: `‿` dorme, `^` ride, `> <` strizza.
- Pochi segni, uno per emozione: **rossore** sulle guance (contento, imbarazzato, affettuoso), **cuori** negli occhi (affetto), **stelle** (fiero),
  **lacrima** (dispiaciuto), **goccia di sudore** alla tempia (preoccupato). La lacrima nasce dall'occhio e gli resta attaccata; il sudore sta lontano
  dall'occhio, così non si confondono.
- Dalla 1.2 ogni espressione è spinta fino in fondo e diversa dalle altre anche per testa, sguardo e bocca: prima alcune sembravano uguali.
- Il **riflesso** negli occhi è vero: è la stanza vista dalla telecamera, nitida e curva come su una sfera, con un limite di forza per non coprire l'iride. Resta nella memoria del telefono.
  In una stanza buia, o a telecamera spenta, non c'è nessun riflesso.

## Fonti

- [Facial Action Coding System, Wikipedia](https://en.wikipedia.org/wiki/Facial_Action_Coding_System)
- [Combinazioni FACS per emozione, tabella](https://pmc.ncbi.nlm.nih.gov/articles/PMC7264164/table/T3)
- [Yan e altri 2013, durata delle microespressioni](https://doi.org/10.1007/s10919-013-0159-8)
- [Dinamica dei sorrisi veri e finti, 2018](https://www.frontiersin.org/journals/psychology/articles/10.3389/fpsyg.2018.00202/epub)
- [Barrett e altri 2019, che cosa non si può leggere in un viso](https://pmc.ncbi.nlm.nih.gov/articles/PMC6640856)
- [Hömke, Holler, Levinson 2018, i battiti di chi ascolta](https://pmc.ncbi.nlm.nih.gov/articles/PMC6291193/)
- [Hömke e altri 2025, le sopracciglia di chi ascolta](https://pmc.ncbi.nlm.nih.gov/articles/PMC11896710/)
- [Movimento della palpebra nel battito spontaneo](https://pubmed.ncbi.nlm.nih.gov/18565090/)
- [Lee e Anderson 2017, occhi aperti e occhi stretti](https://www.psychologicalscience.org/news/releases/we-read-emotions-based-on-how-the-eye-sees.html)
- [Mishra e altri 2023, lo sguardo dei robot](https://www.frontiersin.org/articles/10.3389/frobt.2023.1127626)
- [Andrist e altri 2014, distogliere lo sguardo](https://www.microsoft.com/en-us/research/?p=557574)

Letti nei riassunti e nelle pagine di ricerca, non negli articoli completi.
