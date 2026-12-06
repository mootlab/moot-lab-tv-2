# MOOT LAB TV 2.0 — guida

App Android TV per Xiaomi TV Stick: Home minimal + Hellas, Sport, Notizie, Meteo scooter, Webcam, The Singletracks, Corsa.
Funziona subito come **app**; quando ti convince la attivi come **schermata Home** (un interruttore, nessun root).

## Cosa c'è

| Pagina | Contenuto | Fonte |
|---|---|---|
| **Home** | Orologio grande, data, meteo, semaforo scooter del prossimo tragitto, Hellas (prossima partita o LIVE), stato del sito, BTC/ETH, 7 app preferite centrate, scorciatoie. Tutto dentro i margini sicuri della TV (48/27 dp), nessun testo tagliato. Lo schermo resta acceso. | Open-Meteo, ESPN, CoinGecko |
| **Hellas** | Classifica completa con stemmi (Hellas evidenziato), posizione, punti, forma ultime 5, prossime 2 partite con data, ora, stadio e **dove vederla**, ultimi risultati, notizie Hellas (HellasLive, sito ufficiale, Sky Sport, L'Arena, VeronaSera). Durante la partita si aggiorna ogni minuto. | ESPN + Google News |
| **Sport** | Serie B, Serie A, Premier, LaLiga, Champions, Bundesliga, NBA, F1: partite di ieri/oggi/prossimi giorni con loghi e punteggi live + classifica. | ESPN |
| **Notizie** | 8 sezioni (Verona, Italia, Mondo, Hellas, Eventi & bimbi, Montagna, Tech & gaming, Ospedale). Una notizia grande + 10 compatte, senza scorrere. OK = riassunto + **QR code** per leggere tutto sul telefono. | ANSA RSS + Google News |
| **Meteo** | Semaforo per i prossimi 4 tragitti (andata 7–8, ritorno 15:30–16:30): ghiaccio, neve, temporali, pioggia, vento, nebbia. Prossime 24 ore, 10 giorni, avvisi meteo Veneto. | Open-Meteo + Meteoalarm |
| **Webcam** | 15 webcam in griglia, aggiornate ogni 2 minuti, schermo intero con ← →. Fraccaroli, Cima Telegrafo, Bardolino, Malcesine, Fittanze = immagini dirette. Arena, Bra, Erbe, Signori, Castelvecchio, Bosco Chiesanuova, Malga San Giorgio, Cisano, Malcesine = anteprima live SkylineWebcams, OK apre il loro video ufficiale. | gestori delle webcam |
| **The Singletracks** | ONLINE/OFFLINE controllato ogni minuto, tempo di risposta, uptime 24 h e 7 giorni, utenti ora / oggi / 7 / 30 giorni / da sempre, grafico mensile, più letti, ultimi articoli e commenti. | sito + Worker |
| **Corsa** | Profilo Strava, totali anno / 4 settimane / sempre, km a settimana, ultime 10 uscite con passo, dislivello e battito. Garmin sincronizza già su Strava. | Worker + Strava |
| **Tutte le app** | Griglia completa. Tieni premuto OK (o tasto Menu) = aggiungi/togli dai preferiti. Interruttore "Usa come schermata Home". | — |

## 1 · Mettere il codice su GitHub

Consiglio un **repository nuovo e privato**, ad esempio `mootlab/moot-lab-tv-2`, così la vecchia versione resta intatta.

1. Su GitHub: **New repository** → nome `moot-lab-tv-2` → **Private** → Create.
2. **Add file → Upload files** → trascina **tutto il contenuto** della cartella `mootlab-tv` (non la cartella stessa) → Commit.
3. Se GitHub non ha caricato la cartella nascosta `.github`, crea il file a mano: **Add file → Create new file**, nome `.github/workflows/build.yml`, incolla il contenuto del file con lo stesso nome → Commit.
4. Scheda **Actions**: parte "Build MOOT LAB TV". In circa 3 minuti trovi l'APK in fondo alla pagina, sotto **Artifacts**.

Ogni modifica che fai su GitHub, anche da telefono, genera da sola un nuovo APK.

## 2 · Installare sulla Xiaomi

- **La prima volta disinstalla la vecchia MOOT LAB TV**: la nuova ha una firma diversa e Android non installa una sopra l'altra. Si perdono solo i preferiti, che vengono ricreati da soli.
- Da qui in poi tutte le versioni si installano una sopra l'altra: la chiave di firma `app/mootlab.keystore` è fissa nel repository privato.
- Installa l'APK con il metodo che già usi (Send Files to TV, Downloader, chiavetta USB).

## 3 · Personalizzare (file `app/src/main/java/lab/moot/tv/Config.java`)

- `OWNER_NAME` → il tuo nome e cognome per la sezione Corsa.
- `LAT` / `LON` → la posizione per il meteo (ora tra Borgo Venezia e Borgo Trento).
- Orari scooter `GO_FROM`, `GO_TO`, `BACK_FROM`, `BACK_TO`.
- `FAVORITE_KEYWORDS` → le app preferite trovate al primo avvio (poi le cambi dalla TV).
- `WORKER_URL` e `WORKER_KEY` → dopo il punto 4.

## 4 · Backend gratuito (statistiche sito, uptime 24/7, Strava, avvisi)

Senza backend l'app funziona già: stato del sito, articoli, Hellas, sport, notizie, meteo e webcam.
Il backend aggiunge visitatori, storico, controllo continuo anche a TV spenta, Strava e avvisi meteo.

1. **Cloudflare** (gratis) → Workers & Pages → **Create Worker** → nome `mootlab-tv` → Deploy → **Edit code** → incolla tutto `worker/index.js` → Deploy.
2. **Storage & Databases → KV → Create**: nome `mootlab`. Nel Worker: **Settings → Bindings → Add → KV namespace**, nome variabile `KV`, scegli `mootlab`.
3. **Settings → Triggers → Cron**: `*/5 * * * *`.
4. **Settings → Variables and Secrets** (tipo *Secret*):
   - `APP_KEY` = una parola lunga inventata. La stessa va in `Config.WORKER_KEY`.
   - `GA_PROPERTY_ID` = `538056756`
   - `GA_SA_JSON` = la chiave JSON del service account `mootlab-tv-analytics@…` (Google Cloud → IAM → Account di servizio → Chiavi → Aggiungi chiave → JSON). Incolla tutto il contenuto del file. La chiave resta solo dentro Cloudflare, mai nell'APK o su GitHub.
   - `SITE_SINCE` = data di apertura del sito, es. `2023-03-01`.
   - facoltativi: `TELEGRAM_BOT_TOKEN` + `TELEGRAM_CHAT_ID` per ricevere un messaggio sul telefono se il sito va giù.
5. In `Config.java` metti `WORKER_URL = "https://mootlab-tv.<tuo-account>.workers.dev"` e `WORKER_KEY`.
6. Prova dal PC: `https://mootlab-tv.<tuo-account>.workers.dev/api/refresh?key=LA_TUA_APP_KEY` deve mostrare i dati.

### Strava (una volta sola)
1. https://www.strava.com/settings/api → crea un'app. **Authorization Callback Domain** = `mootlab-tv.<tuo-account>.workers.dev`.
2. Nel Worker aggiungi i secret `STRAVA_CLIENT_ID` e `STRAVA_CLIENT_SECRET`.
3. Dal PC apri `https://mootlab-tv.<tuo-account>.workers.dev/strava/connect?key=LA_TUA_APP_KEY` → Autorizza. Fatto: il Worker rinnova da solo l'accesso.

### Garmin
Garmin Connect sincronizza le attività su Strava, quindi le corse compaiono già. Garmin ha aperto da poco un'API personale (sola lettura dei propri dati): in futuro si può aggiungere sonno, battito a riposo e Body Battery.

## Note oneste

- **ESPN** è un'API non ufficiale, molto usata e stabile ma senza garanzie. Se un giorno non risponde, l'app mostra l'ultimo dato salvato con l'orario in arancione.
- **Dove vederla**: regole dei contratti 2026/27. Serie B = DAZN + LaB Channel (Prime Video / OneFootball); in più una partita a giornata è in chiaro, ma non si sa in anticipo quale. Serie A = DAZN, più Sky per 3 gare a giornata.
- **Avvisi meteo**: Meteoalarm/MeteoAM indica l'intensità dei fenomeni; l'allerta ufficiale è quella della Protezione Civile del Veneto (QR nella pagina Meteo).
- **Webcam Skyline**: si usa la loro anteprima live e il loro player ufficiale. Il flusso video ha codici che scadono, non si può estrarre in modo stabile.
- **Serie C**: ESPN non la copre in modo affidabile, per questo non c'è la scheda.
- **Instagram**: non incluso. Le API Meta non permettono di leggere profili altrui.

## Diventare launcher
Tutte le app → **Usa come schermata Home** → premi Home sul telecomando → scegli MOOT LAB → Sempre.
Su Google TV (Xiaomi Stick 2ª gen) il tasto Home può restare legato a Google: in quel caso serve il comando ADB reversibile `cmd package set-home-activity lab.moot.tv/.HomeAlias` oppure un'app di rimappatura dei tasti.

## Avvio automatico e launcher
- **Avvio all'accensione** (Tutte le app → chip): apre MOOT LAB quando si accende la chiavetta. Da Android 10 serve il permesso "Mostra sopra altre app"; se la TV non ha la schermata, via ADB:
  `adb shell appops set lab.moot.tv SYSTEM_ALERT_WINDOW allow`
- **Usa come schermata Home**: rende MOOT LAB selezionabile come Home. Se Android TV non chiede quale Home usare, via ADB si può spegnere il launcher Google (reversibile):
  `adb shell pm disable-user --user 0 com.google.android.tvlauncher`
  Per tornare indietro: `adb shell pm enable com.google.android.tvlauncher`
