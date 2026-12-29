# TESTEN — alles wat getest moet worden voor een hoofdevent

Dit is de volledige lijst voor een echt event: elk systeem en elke game, ook wat eerder al een keer werkte. Loop hem van
boven naar beneden door, het liefst op een testserver met `/kmcbot add 8` (fake spelers) en `/kmctest <gameId>`.

**Afvinken:** `[V]` = werkt, `[X]` = werkt niet (zet er kort bij wat je ziet), `[?]` = twijfel of niet kunnen testen.
Bij een `[X]` of `[?]` zoek ik uit wat er misgaat; een regel mag een opmerking hebben achter het vinkje.
Regels met `[V]` staan niet meer in dit bestand maar in `TESTEN-GESLAAGD.md` (zelfde kopjes); dit bestand bevat alleen wat nog open staat of niet werkt.

| Blok | Wat | Tijd |
|---|---|---|
| 0 | Bouwen, deployen, opstarten | 15 min |
| 1 | Beheer: validatie, checklist, teams, menu's, bots | 30 min |
| 2 | Host, lore, teamshowcase, podium, awards | 40 min |
| 3 | Toernooiverloop van start tot einde | 45 min |
| 4 | Alle games (20): per game alles uitgeschreven (voorbereiding, start, scoreboard, tablist, spelverloop, wereldregels, game-specifiek) | 15-20 uur, verdeeld over meerdere sessies |
| 4B | Alle powerups, items, events en modifiers, elk apart | 2-3 uur |
| 5 | Lobby, data, platform, stream | 30 min |
| 6 | Randgevallen: pauze, stoppen, uitval, veel spelers | 30 min |

> Een **ronde** is `automation.games-per-round` games (standaard 1). "1/8 na één game" is dus geen fout.

---

## Laatste teststatus (29 december 2026)

| Soort | Hoe | Resultaat |
|---|---|---|
| Automatische tests | `mvn package` | 759 geslaagd, 0 mislukt |
| Opening, van lore tot start | Paper-server, 16 nagebootste spelers, half Nederlands en half Engels | geslaagd: 9,5 minuut speltijd, vuurwerk opent op nul, geen fouten, niets blijft achter |
| Opening overslaan (tijdens de lore en tijdens het aftellen) en zonder Pyro Engine | zelfde server | geslaagd |
| Slotceremonie | zelfde server | geslaagd: geen fouten, teksten in twee talen |
| Alle 20 games | zelfde server, spelers die rondlopen | 19 geslaagd: starten, 1 minuut spelen, stoppen, geen fouten, niets blijft achter. **Speed Build is niet getest**: die heeft tien schematics en WorldEdit nodig |
| Met echte clients, op het oog en op het gehoor | alleen jij kunt dit | **nog niet gedaan**: alles met `[ ]` hieronder |

Nagebootste spelers lopen, springen en slaan, maar zien niets. Of iets mooi, duidelijk, eerlijk of soepel is, zegt deze tabel dus niet.

---

## 0. Bouwen, deployen, opstarten

- [ ] **Eén core:** in `plugins/` staan 21 KMC-jars: KMCCore, kmc-game-api en 19 games. De oude jars van kmc-core (KMCCoreV2), kmc-stats en kmc-tournament-engine zijn weg. Staat er nog een, dan meldt de console dat in rood en geeft `/kmcvalidate` bij Database de fout "Oude plugins".
- [ ] **Eerste start met een bestaande database:** de console toont "Database backup before the migration" en "Database migrated to version 2"; de kopie staat in `plugins/KMCCore/backups/`. Teams, spelers, punten, Hall of Fame en achievements zijn hetzelfde als ervoor. De tweede start maakt geen nieuwe kopie.
- [ ] **Oude tweede database:** bestaat `plugins/KMCCoreV2/kmc_v2.db`, dan toont de console één keer "Imported … achievement(s)"; het bestand blijft staan.
- [ ] **Stoppen tijdens een toernooi:** deel punten uit en typ meteen `stop`; na het opstarten kloppen de punten van spelers en teams.

## 1. Beheer

- [ ] **Arena-systeem** (nieuw): zie sectie 1.4 hieronder. `/kmctest <game>` bouwt alleen nog een testarena als de game geen arena heeft; `/kmctest <game> rebuild` bouwt altijd een nieuwe (een eigen arena vraagt `confirm`).

### 1.1 Validatie en checklist
- [V] `/kmcvalidate` toont per game "geconfigureerd" of wat er mist.
- [V] `/kmcvalidate config` toont per bestand "OK" of afwijkingen; `arena.*` / `course.*` / `director` zijn **geen** "onbekende sleutel" meer; een bewuste typefout (`prestart-secnds`) → "bedoelde je 'prestart-seconds'?".
- [V] `/kmcchecklist` opent het menu met de standaard-voorbereidingen; klik vinkt af en het blijft bewaard na een herstart.
- [V] `/kmcchecklist add <tekst>`, `remove <nr>`, `toggle <nr>`, `reset`, `defaults`, `list` werken.
- [V] Config-doctor/validatie in het Validation Center (`/kmcauto` → Event-checklist).

### 1.2 Teams en spelers
- [ ] **`/kmc`:** `start`, `stop`, `pause`, `resume`, `skip` en `status` doen hetzelfde als `/kmcauto`, `end` hetzelfde als `/kmctournament end` en `host …` hetzelfde als `/kmchost`; zonder rechten wordt er niets aangevuld of uitgevoerd.
- [ ] **Offline speler uit een team halen** (`/kmcteam remove`), server herstarten: hij zit er nog steeds niet in.
- [ ] **Na het einde van een toernooi** staan de punten én de deaths van iedereen op 0, ook van spelers die offline zijn; hun beste winstreak blijft staan.
- [V] `/kmcteam` aanmaken, spelers toevoegen/verwijderen, teamgrootte (`teams.max-players-per-team`) wordt gehandhaafd.
- [ ] `/kmcteam add <naam> <team>` voor iemand die nog nooit online was: Mojang-opzoeking, echte UUID; hij staat meteen met zijn naam in de teamlijst, in het teamprofiel en in de tablist (grijs zolang hij offline is), en wordt dezelfde account als hij later joint.
- [V] `/kmcrandomteams` verdeelt iedereen eerlijk; `/teamprofile` toont alle 8 teams.
- [ ] Teamkleuren, armor en emblemen (`/kmcemblem`) kloppen overal (tablist, chat, sidebar); een speler die nog nooit online was heeft overal zijn echte naam (teamprofiel, `/kmcseason`, ceremonies, rapporten), nooit een code zoals "9aa7b125".
- [V] `/kmcbot add 8`, `/kmcbot info`: `invulnerable=false`; staat er `true`, plak de hele regel (hij noemt de "load"-leden van de server). `/kmcbot remove` ruimt op.

- [ ] **Bots die iets doen:** `/kmcbot act wander` laat bots rondlopen (niet door muren, niet van de rand), `follow` laat ze de dichtstbijzijnde echte speler volgen, `jump` laat ze springen, `hit` laat ze slaan op wie binnen 3 blokken staat (knockback/schade), `chaos` is alles tegelijk en `real_chaos` loopt ook van de rand; `idle` stopt; geesten (uitgeschakelde bots) blijven staan; probeer het in TNT Tag, Quake Craft en Knockout Kings.
- [ ] **Herstel na een crash:** start een game via `/kmcauto`, stop de server midden in de game (kill de server of `stop`), start hem weer: een admin krijgt bij het joinen de melding "De server is gestopt tijdens …"; `/kmcauto recover` zet punten, rondes en tellers terug naar vlak voor die game en speelt hem opnieuw; `/kmcauto discard` vergeet hem en laat de punten staan. Na een normaal einde van een game of `/kmcauto stop` is er niets te herstellen (`plugins/KMCCore/recovery.yml` bestaat dan niet).
- [ ] **Backup voor elke game:** er komt automatisch een snapshot `auto-pre-<game>-<n>` in `plugins/KMCCore/snapshots` voordat elke game start (bestond al; `/kmcauto rerun` en `recover` gebruiken hem).
- [ ] **HITW-seed:** `/hitw seed` toont de seed van de laatste ronde (staat ook in de console); `/hitw seed <getal>` of `last` zet hem vast: de volgende ronde bouwt dezelfde muren in dezelfde volgorde; `off` maakt hem weer willekeurig.
- [ ] **Testlijst in het spel:** `/kmctestlist` toont per game hoeveel testgevallen nog open, mislukt of twijfelachtig zijn en hoeveel geslaagd; `/kmctestlist spleef` toont de open gevallen (10 per pagina, `/kmctestlist spleef 2`); een TESTEN.md in `plugins/KMCCore` gaat voor die in de jar.

- [ ] **Puntenbudget en balans:** `/kmcbalance budget 32` toont per game de maximale plaatsingspunten (met `game-scale`), `/kmcbalance report` wat de laatste game echt uitkeerde (spelers, gemiddeld, middelste, hoogste + naam, totaal, teams), `/kmcbalance all` alle games naast elkaar met een waarschuwing bij een uitschieter, `/kmcbalance chart` de stand per team na elke game als balkjes; na elke game krijgen de admins één regel `[Balans] ...` (`balance-report.enabled`, `ratio-warn`).
- [ ] **Meest verbeterd:** na minstens 4 games met punten staat er in de prijsuitreiking een prijs MEEST VERBETERD (speler die van de eerste naar de tweede helft het meest steeg); de overige prijzen blijven zoals ze waren.
- [ ] **Discord:** maak een webhook (Serverinstellingen > Integraties > Webhooks > Nieuwe webhook > URL kopiëren), zet `discord.enabled: true` en `discord.webhook-url` in de config van KMCCore, herstart en doe `/kmcauto discord`: er komt een testbericht. Daarna komen de start van het toernooi, elke ronde, elke game (start) en de uitslag van elke game met de stand van de teams, en het eindklassement in het kanaal; een dry-run post niets.
- [ ] **Publieke scorepagina:** zet `live-api.enabled: true` en `live-api.public-scores: true` (voor anderen ook `bind: "0.0.0.0"` en de poort open); `http://<server>:8765/scores` toont op een telefoon de ronde, de game, de teams met leden en balkjes, de top spelers en een lijngrafiek van de punten na elke game; hij ververst elke 3 s; `/overlay` blijft achter de token.

- [ ] **Pauzefilm:** in de lange pauze halverwege vertelt de host een hoofdstuk van het eilandverhaal (`break-story-1..3` in host.yml, elke keer het volgende; uit te zetten met `host.break-story.enabled: false`); `/kmchost` toont de andere host-onderdelen.
- [ ] **Grootste stijger:** na een game noemt de host in de resultaten ook het team dat de meeste plekken is gestegen ("De grootste stijger: …"); als niemand steeg of het de eerste game is, ontbreekt de regel.
- [ ] **Winnaar-cameravlucht met confetti:** na elke game vliegt de camera een keer om de beste speler van die game (`winner-flyover.*`, 6 s) terwijl er confetti valt (meer bij een grotere marge tussen nr. 1 en 2) en daarna klinkt het deuntje van zijn team; een cinematic-route `winner-<gameId>` gaat voor; niets bij een dry-run, en niemand blijft in spectator hangen.
- [ ] **Commentator in de actionbar:** een clutch, bosskill of laatste overlevende verschijnt als één regel in de actionbar (`commentary.display`: ACTIONBAR, TITLE of BOTH) in de taal van elke speler.
- [ ] **Muziek en resource pack:** zet `.ogg`-bestanden in `plugins/KMCCore/pack/sounds/`, `/kmcmusic pack build` maakt `pack/kmc-pack.zip` en toont de tracks en de SHA-1; zet de zip online (of `http://<server>:8765/pack.zip` met de Live API aan), vul `music.pack-url` in en zet `music.enabled` aan: spelers krijgen de pack bij het joinen; `/kmcmusic play <naam>` speelt een track, `stop` stopt hem; `music.games.<gameId>` laat een track spelen zolang die game loopt en `music.lobby` tussen de games; zonder pack hoort een speler niets en gebeurt er niets geks.
- [ ] **Al bestaand en nu bevestigd:** het aftelbeeld (grote gekleurde cijfers met geluid, `flow`), de teamdeuntjes bij de teampresentatie en de winnaar, de intro van elke speler bij de teampresentatie, en de reacties van de host op de stand (nieuwe koploper, gelijkopgaand, ver voorop) zijn er al; kijk of ze goed klinken.

- [ ] **Killfeed en killstreaks:** SkyWars en Knockout Kings (games die `announceElimination` melden) tonen een regel `☠ slachtoffer ← killer` in de chat voor iedereen, met `🔥 N` vanaf 3 op rij; bij 3, 5, 7 en 10 op rij staat er een actionbar-melding en klinkt een geluid; een streak eindigt als de killer zelf wordt uitgeschakeld en begint opnieuw in de volgende game; Quake en TNT Tag hebben hun eigen feed en staan in `killfeed.skip-games`.
- [ ] **Quake killcam:** wie geraakt wordt kijkt 3 seconden (`game.killcam-seconds`) in spectatorbeeld mee met zijn killer en respawnt daarna op een veilige plek met spawnbescherming; 0 = meteen respawnen; de killstreak-melding komt ook in de actionbar en de killer hoort een geluid.
- [ ] **TGTTOS-twists:** naast Fog of War krijgt een map met kans `game.twist-chance` (0,3) een twist uit `game.twists`: SNEL (Speed), SPRING (Jump Boost), VEER (Slow Falling), DUISTER (Darkness) of ZWAAR (Slowness) voor iedereen die nog racet, met een titel; het effect stopt bij de finish en na de map.
- [ ] **Adventure Escape uitleg:** de host-uitleg en de tutorial zeggen nu dat het een rondjesrace met effect-blokken is (checkpoints in volgorde, kleuren: wit snelheid, rood springen, lichtblauw elytra, limoen dolfijn, cyaan waterlopen, paars zweven, oranje zacht vallen, sleutel-item = terug naar het checkpoint, extra tijd voor de anderen na de eerste finish); klopt dat met hoe het echt speelt?
- [ ] **Geest-camera (bestond al):** `/kmcspec` en het kompas laten een geest een speler volgen; de volgmodus teleporteert mee. Een echte derdepersoonscamera is niet gedaan, zeg het als je dat wilt.

- [ ] **Laser Logic-editor:** `/laser editor new <naam> <EASY|MEDIUM|HARD|EXPERT> <breedte> <hoogte>`, dan `place <x> <y> <emitter|mirror|splitter|absorber|filter|receiver|wall> [dir=EAST color=RED orient=SLASH id=m1 ...]`, `wall`, `clear`, `required`, `time`, `points`; `show` tekent het bord met coördinaten, `check` doet de controle van het spel (oplosbaar, niet al opgelost, geldige ids) en toont de oplossing; `save` zet hem in `plugins/LaserLogic/puzzles-custom.yml`; `load <naam>` (ook een puzzel uit config.yml), `list`, `delete`, `cancel`; opgeslagen puzzels doen mee in de volgende game en in `/laser puzzle list`.
- [ ] **Blockball herhaling en curl:** na een doelpunt toont een gloeiende kopie van de bal in de teamkleur met een spoor van deeltjes de laatste ~2,5 s van de bal op halve snelheid (de actionbar zegt HERHALING), terwijl het doelpunt gevierd wordt; daarna gaat de bal naar het midden (`replay.*`). Een schot of trap waarbij je tegelijk de camera snel draait krult de bal (naar rechts draaien = rechtsom); op de grond krult hij niet; `controls.curl-enabled: false` zet het uit.
- [ ] **Lobby-parkour:** `/kmcparkour setstart`, `addcheckpoint` (in volgorde) en `setfinish` op de plek waar je staat; wie op de start staat begint de klok (actionbar met de tijd), checkpoints in volgorde, vallen brengt je terug naar het laatste checkpoint, de finish toont je tijd en of het een record is; `/kmcparkour top` en `best`; het doet niets zolang er een game loopt of buiten de lobby-wereld; geen punten.

- [ ] **Taal per speler:** zet jezelf op Engels (taalmenu) en laat een toernooi lopen: de aankondigingen van de automatisering (start, pauze, tussenpauze, verrassingsgame, ranglijsten), de uitslag en teksten van Adventure Escape, de lobby-parkour, de MVP- en kampioenstitels, killcam en schild-meldingen van Quake, TNT Tag-powerups en de HITW-orbs verschijnen in het Engels; een Nederlandse speler ziet tegelijk Nederlands; de console krijgt Nederlands; er verschijnt nergens een kale sleutel zoals `auto.paused`. Commando's voor admins (setup en beheer) blijven Nederlands.
- [ ] **Geest-camera in derde persoon:** een geest (uitgeschakeld) volgt met `/kmcspec follow` een speler met een camera erachter en erboven die soepel meebeweegt en naar de speler kijkt (geen schokkerige sprongen); `/kmcspec view orbit` laat de camera rond de speler draaien, `view chase` zet hem weer erachter; `/kmcspec distance 2-14` zet de afstand; staat er een muur tussen, dan komt de camera dichterbij; dezelfde speler opnieuw kiezen (kompas) wisselt van doel; `/kmcspec stop` stopt; in de hoofdwereld van een andere arena werkt het ook (teleporteert mee).

### 1.3 Menu's
- [V] `/kmcauto` → setup-menu: aantal games, rondes, pauzes, ready-check, verrassingsgames (0-3), per game aan/uit.
- [V] Presets: er zijn geen standaard-presets; "Maak een preset" slaat je instellingen op, kiezen past ze toe, `/kmcauto preset delete <naam>` verwijdert.
- [V] `/kmcdirector`: pauze, rerun, dry-run, tijdschatting.
- [V] Taalmenu bij de eerste join; na een keuze sluit het menu meteen; `/kmclanguage` werkt.
- [ ] Tablist (MCC-stijl, ook met spelers die nog nooit online waren, teamnamen gecentreerd en vet, `➤` voor je team), sidebar "Top Teams", `/kmchud test` (15 s).

### 1.4 Arena-systeem (`/kmcarena`, `/kmctest`, void-werelden)
- [ ] Een bestaande game-arena (bv. `/skywars` was al ingesteld) staat na het opstarten in `/kmcarena list` onder die game, zonder iets opnieuw in te stellen; de console meldt "[Arena] registered".
- [ ] Wijzig een spawn met het eigen commando van een game (bv. `/sw addspawn`): binnen een paar seconden toont `/kmcarena info skywars` het nieuwe aantal spawns en een nieuwe "bijgewerkt"-tijd; `plugins/KMCCore/arenas/skywars/main/config.yml` bevat de wijziging, `config.prev.yml` de vorige.
- [ ] Twee games hebben aparte arena's en aparte werelden: `/kmctest skywars` en `/kmctest tgttos` (op een server zonder arena's) maken `kmc_skywars` en `kmc_tgttos`; `/kmcarena world skywars` en `world tgttos` tonen elk hun eigen wereld; de ene arena raakt de andere niet.
- [ ] Hergebruik: `/kmcarena world skywars create` of nogmaals `/kmctest skywars` maakt geen tweede wereld; na een herstart staat de wereld er nog en is hij geladen (`/kmcarena world skywars`).
- [ ] `/kmctest skywars` met een eigen (handgebouwde) arena bouwt niets maar valideert hem en teleporteert je erheen; `/kmctest skywars rebuild` vraagt `confirm` en bewaart eerst een backup in `arenas/skywars/main/backups`.
- [ ] Zonder arena en zonder testarena-ondersteuning meldt `/kmctest <game>` duidelijk wat er ontbreekt; `/kmcarena validate <game>` noemt per punt wat mist (wereld, spawns, grenzen, eigen game-validatie).
- [ ] Een ontbrekende of verwijderde wereld geeft bij `/kmcarena validate` en bij een start een duidelijke foutmelding (geen crash); een kapotte `registry.yml` wordt hernoemd naar `registry.corrupt-...yml` en opnieuw opgebouwd uit de game-configs.
- [ ] Meerdere arena's: `/kmcarena create skywars tweede` maakt `kmc_skywars_tweede`; `/kmcarena use skywars tweede` bewaart de huidige arena en laadt het (lege) profiel; terug met `use skywars main`: de oorspronkelijke instellingen staan er weer. Een test breken (`/kmcauto stop`) verliest niets.
- [ ] Blokken: `pos1`/`pos2` + `bounds skywars set`, `save skywars`, bouw iets stuk, `load skywars` vraagt `confirm` bij afwijkende blokken en zet de arena daarna terug; ontbrekende blokken worden zonder `confirm` aangevuld. `autorestore skywars on` herstelt vóór elke start.
- [ ] `/kmcarena download skywars`: een zip in `plugins/KMCCore/arenas/_exports/skywars/` (mapje per game) en een klikbare link in de chat; de link opent een download van precies dat bestand, werkt na 10 minuten of na 3 keer niet meer (404), en de webserver stopt daarna (console: "download server stopped"). Zonder open poort: het bestand staat wel in de map en de melding legt uit wat te doen (`arena-download.public-host`/poort 8766).
- [ ] **Download met omgeving:** bouw in de arena een armor stand, een item frame met item, een schilderij, een kist met spullen, een bord met tekst, een banner en een mob-spawner; `/kmcarena save skywars` meldt "Omgeving opgeslagen: N entities, M kisten/borden/etc."; `/kmcarena download skywars` meldt hetzelfde en de zip bevat `scenery.kmcarena`. Sloop de entities en maak de kist leeg, `/kmcarena load skywars` zet alles terug (entities die er nog staan worden NIET verdubbeld: laad twee keer en tel). De host-NPC en rang-NPC's (niet-persistent) zitten er niet in. Drop-in op een andere server (`_imports/`) plaatst de omgeving ook. `arena-snapshots.include-scenery: false` zet het uit.
- [ ] `/kmcarena download lobby`: bevat de lobby-instellingen, de blokken rond de lobby (straal `arena-snapshots.lobby-radius`) en podium.yml, presenter.yml, rank-npcs.yml en npcs.yml; `/kmcarena info lobby` en `validate lobby` werken.
- [ ] **Drop-in naar een andere server**: kopieer een zip uit `arenas/_exports/<game>/` naar `arenas/_imports/` van een server waar die game nog GEEN arena heeft en start (of `/kmcarena import`): de arena staat in `/kmcarena list`, is actief, de wereld `kmc_<game>` is aangemaakt, de blokken staan erin, de zip staat in `_imports/_done/`, en `/kmcarena validate <game>` is groen. Heeft de game al een arena: die blijft, de import komt erbij als extra arena met de melding hoe je hem activeert. Een zip voor een game die niet geïnstalleerd is, blijft in `_imports/` staan met een duidelijke melding. `arena-import.auto: false` slaat het opstarten over.
- [ ] `/kmcarena import <bestand.zip>` (zip in `arenas/_imports/`): komt binnen als NIEUWE arena (nooit over een bestaande, ook niet met een bestaande naam); een kapot of vreemd zip (pad-trucs, te groot) wordt geweigerd; daarna `use ... confirm` en `load` als aparte stappen.
- [ ] `/kmcarena tp skywars` brengt je naar de arena (of het veilige platform van de void-wereld); de oude subcommando'ds `setorigin`, `setteamspawn`, `addsolospawn`, `status`, `paste`, `reset` werken nog.
- [ ] **`/<game> tp`:** bij elke game (bijv. `/qc tp`, `/blockparty tp`; alleen precies `/<commando> tp`) teleporteert een admin naar de actieve arena van die game; een gewone speler krijgt het niet.
- [ ] `/kmcteam remove <speler>` meldt de teamnaam ("verwijderd uit team Rood"), geen `{team}`; `/kmcseason` toont de teams met een banner in teamkleur/embleem.
- [ ] Een dode speler (geest, nieuw doodssysteem) kan niemand meer slaan, schieten of iets aanraken, in elke game; het "Nieuwe recept ontgrendeld"-bericht komt nergens meer (`recipes.block-unlock-toasts`).

### 1.5 Statistieken, vrienden en doelen (nieuw)

- [ ] **Ranglijst per game over alle toernooien (`/kmcgamerank <game>`):** zonder game een overzicht met het record per game; met een game de top 10 (totaal aantal punten over alle toernooien, aantal keer gespeeld, beste game) met jouw eigen plek erbij en het record bovenaan; onbekende game geeft een melding; werkt na een herstart (bestand `game-records.yml`).
- [ ] **Records per game:** na elke game staat het resultaat van elke scorende speler in `game-records.yml`; een beter persoonlijk resultaat geeft aan die speler "Nieuw persoonlijk record" (~10 s na de score-uitleg); een nieuw gamerecord (hoger dan het oude, er moet al een record zijn) wordt aan iedereen getoond met de oude houder; de eerste keer dat een game gespeeld wordt is geen "record" in de chat.
- [ ] **Persoonlijke records (`/kmcmyrecords [speler]`) en het profiel (`/kmcprofile`):** per game het beste resultaat, het totaal, het aantal keer gespeeld en een ★ bij het gamerecord; het profiel toont de vijf beste in het "Records"-item (gouden helm).
- [ ] **Vergelijken (`/kmccompare <speler>` en `/kmccompare <a> <b>`):** punten, gewonnen games, kills, gespeelde games, gouden medailles, medailles en titels naast elkaar met groen bij de hoogste; daaronder maximaal 3 games die jullie allebei speelden met het grootste verschil; onbekende speler geeft een melding.
- [ ] **Vrienden (`/kmcfriend add|remove|list <speler>`):** toevoegen/verwijderen/lijst met teamkleur, punten en online-status (●); jezelf toevoegen of een dubbele geeft een melding; maximaal 30; als een vriend online komt krijg je "… is online gekomen"; blijft na een herstart (`friends.yml`).
- [ ] **Persoonlijke doelen (`/kmcgoal set points|wins|podiums|best <aantal>`, `list`, `remove <soort>`, `clear`):** maximaal 4; `list` toont voortgang met balk en ✔ bij een behaald doel; een behaald doel meldt zich één keer ("DOEL BEHAALD") direct na de game waarin het gehaald is; een nieuw toernooi (`/kmctournament start`) wist de doelen; blijft na een herstart binnen een toernooi (`goals.yml`).
- [ ] **Punten-heatmap (`/kmcheatmap`, `/heatmap` op de Live API):** rijen = teams (beste bovenaan), kolommen = games in volgorde, vakjes van koud (blauw) naar heet (rood) met totaal per team en de gamelijst eronder; aan het einde van een toernooi verschijnt dezelfde heatmap met je eigen doelen (stap "report", `end-sequence.report-seconds`) voordat de statsboeken komen.
- [ ] **Export (`/kmcexport [speler]`):** schrijft `plugins/KMCCore/exports/<naam>-<datum>.pdf` en `<naam>.pdf`; het PDF opent in een gewone viewer en bevat team, punten, medailles, records per game en doelen; admins kunnen een andere speler opgeven; met de Live API aan staat `/export/<naam>.pdf` klaar (token nodig als ingesteld).
- [ ] **Taalcontrole (`LangKeysUsedTest`):** `mvn verify` faalt als de code een taalsleutel gebruikt die niet in nl.yml én en.yml staat; probeer dat met een bewust verkeerde sleutel in een `tr(...)`-aanroep.

### 1.6 Teams, stemmen en menu's (herbouw stap 5)
- [ ] **Aanmelden:** `/kmcregister open`, twee spelers doen `/kmcregister`, daarna `/kmcrandomteams registered`: alleen zij worden verdeeld; na een herstart van de server staan aanmeldingen er nog.
- [ ] **Aanvoerder en uitnodigen:** `/kmcteam captain <speler>`; de aanvoerder doet `/kmcteam invite <speler>`, die speler `/kmcteam accept`; een ander teamlid kan niet uitnodigen en na 60 s is de uitnodiging verlopen.
- [ ] **Teammenu:** `/kmcteam info` toont de aanvoerder, de status van elk lid (online, speelt, uitgeschakeld, offline) en de geschiedenis; de status klopt ook tijdens een game.
- [ ] **Stemmenu:** `/kmcvote` opent een duidelijk menu met de stand; je stem veranderen kan tot het sluit, twee keer stemmen telt niet; heeft iedereen gestemd, dan springt de klok naar 5 s; bij gelijkspel wint een van de gelijke games.
- [ ] **Menu's in het Engels:** zet je taal op English en loop de menu's langs (profiel, stand, tutorial, help, seizoen, instellingen, regie): nergens Nederlands, geen afgekapte tekst.
- [ ] **Terug en sluiten:** elk menu heeft onderaan een pijl terug (als je uit een ander menu komt) of een sluitknop, en die doet wat hij zegt.
- [ ] **Punten niet dubbel:** speel een game en vergelijk `/kmcstandings` met `ledger.csv`: elke plaats en elke kill staat er één keer in; punten van `/kmcpoints add` worden niet vermenigvuldigd.
- [ ] **Kills in statistieken:** een kill in QuakeCraft, SkyWars, Spleef, Knockout Kings en Bomberman telt één keer mee in `/kmcstats`.
- [ ] **Bestaande database:** start met je oude `kmccore.db`: er komt een kopie in `backups/` en teams, punten en records zijn er nog.

### 1.7 Pyro Engine (`/pyro`)
- [ ] **Testarena:** `/pyro arena create`, `tp` en `leave`: je komt terug waar je was.
- [ ] **Alle 65 effecten bekijken:** `/pyro` → effecten; geef elk een oordeel met `/pyro rate`. De computer kan alleen zeggen dat ze technisch werken, niet of ze mooi zijn.
- [ ] **Geluid:** knal, fluit, knetter en sis passen bij het beeld en komen niet te vroeg.
- [ ] **Show:** `/pyro show play voorbeeld` (48 s) van begin tot eind; `/pyro show copy` en daarna een regel wijzigen in `/pyro edit`; `undo` werkt.
- [ ] **Prestaties:** met zoveel mogelijk echte spelers: FPS bij `/pyro profile balanced` en `high` tijdens de finale.

## 2. Host, lore, teamshowcase, podium, awards

### 2.1 De host zelf

### 2.2 Alles met de host testen (zonder toernooi)
Deze commando's draaien dezelfde flow als `/kmcauto` en het einde van het toernooi (camera, host, podium, titels, vuurwerk), met
testdata waar echte data ontbreekt. Ze weigeren als er een echte sessie of eindceremonie loopt. `/kmchost skip` stopt een testrun.
- [V] `/kmchost lore` (verhaal: neergestort op een eiland, stoelen = teamgrootte, camera + lopende host + hartslag).
- [V] `/kmchost opening`, `rules`, `overview`, `lineup`: één stap van de openingspresentatie, met de bossbar, de titel en de chatblokken van de echte stap, en de host als cutscene (shots, gebaren, effecten).
- [V] `/kmchost teams`: de echte teamshowcase (flyover, teams op het podium) met de host erachter; de teamintro's per team.
- [ ] **Dezelfde host-test twee keer achter elkaar:** typ `/kmchost teams` (of `lore`, `opening`, `awards` ...) terwijl hij nog loopt: de eerste test stopt en de tweede begint meteen (geen "Dat lukt niet"-melding meer), zo kun je grondig controleren.
- [ ] **Stoelen in de lore:** met teams van twee spelers zegt de lore "twee stoelen" (het aantal spelers van het grootste team), niet meer vier.
- [ ] **Geluiden van de host:** de lore, opening, uitleg en ceremonies hebben nu geluidseffecten uit meerdere geluiden (`cue:` in `host.yml`: golven, vliegtuig, radio, hartslag, drumroll, donder, fanfare ...) en een geluidsbed dat donkerder wordt als de spanning stijgt (`host.scene.ambience`); iedereen hoort ze op zijn eigen plek, ook ver van de host of zonder geplaatste host; klinkt het te veel of te weinig, zeg welke regel.
- [V] `/kmchost results`, `standings`: de host springt/wuift, de camera blijft uit (je ziet het scoreverslag nog).
- [V] `/kmchost podium`: de hele winnaarsceremonie: intro, derde, tweede, kampioenen, MVP, records, afsluiter, als één host-show met doorlopende camera. Spelers op het podium houden hun eigen beeld.
- [V] `/kmchost second` / `champion` / `mvp`: dezelfde ceremonie vanaf die plek (`third` is de hele ceremonie).
- [V] `/kmchost awards`: de hele awards-show met de online spelers als winnaars (teamgenoot, clutch, kills, team-prijs, MVP): per prijs opbouw, onthulling met chatkaart/titel/vuurwerk, andere camera per prijs, MVP met aftelling.
- [V] `/kmcauto start` tijdens een testrun stopt de testrun en begint de echte sessie.
- [V] `/kmchost intro <game>` toont de volledige introductie (lore, regels, besturing, punten, speelduur) van een game.
- [V] `/kmchost dialogue <id>`, `announce <tekst>`, `enable`/`disable`, `reload` (meldt waarschuwingen in host.yml).

- [ ] **Persoonlijkheden (`host.personality`, `/kmchost personality [id|random|none]`):** per sessie een stemming (enthousiast, rustig, sarcastisch, dramatisch); het praatgeluid krijgt de toonhoogte van de stemming; na een game-introductie, uitslag en pauze volgt (kans `host.personality.chance`) een korte opmerking die bij de stemming past; `none` zet het uit.
- [ ] **Chatreacties (`chat-reactions` in host.yml):** typ "gg", "host", "lag", "wie wint" of "wow" in een pauze: de host antwoordt met een korte regel met jouw naam (kans en wachttijd uit config, nooit terwijl hij praat en niet tijdens een game).
- [ ] **Onthulling (`/kmchost reveal <game>`):** voor iedereen verschijnt "VOLGENDE GAME" en de naam van de game onthult zich letter voor letter met trommelgeroffel en een fanfare; start vanzelf mee met de game-introductie (`host.reveal.enabled`).
- [ ] **Gebaren per game (`host.game-gestures`):** tijdens de introductie houdt de host een passend voorwerp vast (schep bij Spleef, zwaard bij SkyWars, TNT bij TNT Tag, ...) en maakt een gebaar; na de uitslag legt hij het neer; `games.<id>.hand` / `.act` in host.yml overschrijft het.
- [ ] **Trailer (`/kmchost trailer <game> [all]`):** titelkaarten met de naam, het doel, de eerste drie regels en de speelduur (`games.<id>.trailer` in host.yml vervangt de regels); alleen voor jou, of voor iedereen met `all`; `host.trailer.rules` en `card-seconds` regelen lengte.
- [ ] **Co-host (`host.co-host.enabled: true`, `/kmchost cohost <tekst>`):** een tweede NPC verschijnt 2,5 blok rechts van de host met eigen naam/skin, kijkt naar de host en zegt om de andere opmerking iets; verdwijnt als de sessie eindigt; de host moet geplaatst zijn.
- [ ] **Stemmen als geluid (`host.voice`):** met `record: true` schrijft de host elke vaste regel naar `plugins/KMCCore/host-voice/lines.txt`; `tools/host-voice/generate_host_voice.ps1 -PluginFolder <map>` maakt er `pack/sounds/host_<id>.ogg` van (ffmpeg en een Windows-stem voor die taal nodig); daarna `/kmcmusic pack build`, `host.voice.enabled: true`, `/kmchost reload`: de host speelt het geluid van elke regel die hij heeft; regels met een naam blijven tekst; `/kmchost voice` toont het aantal stemmen.

- [ ] **Record bij de introductie (`host.game-intros.record`):** zodra er een record voor een game in `game-records.yml` staat, noemt de host na de introductie de houder en de punten ("Het record staat op naam van …"); een game zonder record slaat de regel over; `record: false` zet het uit.
- [ ] **Eerste bloed en eerste doelpunt:** in een PvP-game (ook Quake/TNT Tag) noemt de host de eerste kill van die game bij naam, in Blockball het eerste doelpunt; maar één keer per game, binnen de live-regels (wachttijd 8 s, `host.live-announcements.types.first-blood` / `first-goal`).
- [ ] **Terugblik voor het podium:** aan het begin van het eindverslag zegt de host drie dingen uit het grootboek (beste prestatie van de avond, het team met de meeste gewonnen games vanaf 2, de grootste klim); een ontbrekend feit wordt overgeslagen; `host.recap.enabled: false` zet het uit; de eindreeks wacht er zo lang op als nodig.

### 2.2b De host in de arena (begin van elke game)
- [ ] `/kmchost arena <game>`: de host verschijnt in de arena van die game op een vrije plek (grond onder hem, kijkend naar het midden), de camera gaat naar hem, hij zegt de beschrijving, lore, het doel, de regels, de besturing, de waarschuwingen en de afsluiting uit `host.yml` en verdwijnt met een wolkje; alleen jij ziet het; `/kmchost skip` slaat over.
- (Dit wordt per game afgevinkt: zie "Host in de arena" onder "Start en presentatie" bij elke game in sectie 4.)
- [ ] **Met `/kmctest`-arena's en een handmatige start**: `/kmctest <game>` en dan `/<game> start dry` (zonder `/kmcauto`) laat de host-scène ook zien zolang de host geplaatst is (`/kmchost setspawn`) en aanstaat; `host.arena-scene.outside-session: false` zet dat uit.
- [ ] In een echte sessie (`/kmcauto start`): na het eerste ding in de arena (titel en flyover) komt de host-scène, daarna pas de countdown; de scène is nooit langer dan `host.arena-scene.max-seconds` (40 s, langere teksten worden ingekort met de afsluiting erbij).
- [ ] `/kmchost stage <game>` zet de host op jouw plek en kijkrichting in die arena (`stage list`, `stage <game> clear`); zonder eigen plek zoekt hij zelf een vrije plek, ook in een arena met een gat in het midden of in de lucht; staat er nergens een plek, dan slaat het spel de scène over zonder fout.
- [ ] Aan het eind van de scène staat de host weer op zijn plek (podium tijdens de sessie, anders de geplaatste plek) en is er geen camera, bubbel of vreemde rotatie van de host over.
- [ ] `/<game> stop` en `/kmcauto stop` midden in de scène: de host gaat terug, de camera stopt, de game start niet door.
- [ ] `host.arena-scene.enabled: false` of een game in `disabled-games` slaat de scène over; zonder host (niet geplaatst), zonder `/kmcauto`-sessie of met `/kmchost disable` gaat elke game gewoon verder zoals voorheen.
- [ ] `replace-tutorial: false` laat de tutorial-tips na de host-scène ook zien.

### 2.3 Lore en opening (`/kmcauto start`)
- [ ] De lore speelt eerst: titel NEERGESTORT, fly-over, lopende en springende host, hartslag, bliksem bij "DE OVERLEVINGSSTRIJD BEGINT!".
- [ ] Zet de teamgrootte op 3: "drie stoelen"; een regel met `{editions}`/`{last_champion}` valt weg zonder edities.
- [ ] Daarna direct de teamshowcase, dan opening, spelregels, rondes & punten en de game-lineup (kaarten zonder ondertitel, juiste aantallen).
- [ ] Taalbericht na de lore: nette kaart, twee klikbare regels, geen actionbar eroverheen.
- [ ] `/kmcauto skip` slaat lore/opening over en gaat naar de tussenpauze; `/kmcauto stop` ruimt alles op (geen camera die blijft hangen).
- [ ] Een tweede `/kmcauto start` tijdens de sessie doet niets extra.
- [ ] **Vuurwerk per onderdeel (Pyro Engine):** bij de teams, de opening, de game-lineup en de start speelt een eigen show achter het podium; `/kmcopeningsceremony` toont ze, zet ze aan of uit, kiest een andere show en test ze. Zonder PyroEngine gaat alles door en meldt de console de reden.
- [ ] **De start:** na "Tel met mij mee" telt iedereen van 10 naar 0 terwijl het vuurwerk opbouwt; de lucht gaat precies op 0 open, met grote titel, hoorn en de camera omhoog. Los testen: `/kmchost start`.
- [ ] **Camera zonder eigen route:** bij de opening duikt de camera in een bocht van hoog naar het podium, zonder schokken en niet door een heuvel of dak. Een eigen route `opening` of `official-start` gaat voor; `cinematic.auto-opening: false` zet de automatische uit.
- [ ] **Twee talen tegelijk:** één speler op Nederlands en één op Engels: titels, chat, bossbar, gamekaarten en de tekstballon van de host zijn voor ieder in de eigen taal, en je ziet nooit twee ballonnen door elkaar.
- [ ] **Cameravlucht per arena:** `/kmcarena fly <game> [arena]` toont alleen jou de arena en zet je daarna terug; `/pyro arena fly` doet dat voor de testarena.
- [ ] **Stoppen terwijl de host praat:** typ `stop` tijdens een speech; geen fout van KMCCore in de console, en na het opstarten kloppen de punten.
- [ ] De afteltijd naar het stemmen begint pas als de host is uitgesproken.

### 2.4 Teamshowcase en podium
- [V] `/kmcpodium set` bouwt een stage (29 breed, 9 diep, zwart steen met lichtjes langs de rand) met een gouden (midden), ijzeren (links) en koperen (rechts) plek; je wordt erop gezet; `/kmcpodium test` zet je op plek 1. Een oude podium-opstelling (kolommen) breek je zelf af. Wil je geen gebouwd vlak: gebruik je eigen podium met `pos1`/`pos2`/`use` (volgende regel).
- [ ] **Eigen podium:** bouw zelf een podium, `/kmcpodium pos1` en `pos2` op de bovenste laag (twee hoeken, je staat erop), kijk naar het publiek en `/kmcpodium use`: er wordt niets gebouwd of gesloopt, host en winnaars (midden = plek 1, links = 2, rechts = 3) staan erop; `/kmcpodium test` en een echte uitreiking werken; `/kmcpodium remove` laat jouw blokken staan; te smal (< 7) geeft een melding.
- [ ] Showcase: flyover over de stage, daarna elk team samen op de gouden plek (kijkt naar de camera), de host staat in het midden erachter, teams worden niet dubbel genoemd.
- [ ] Teams > 9 spelers vallen terug op een rij; zonder podium werkt de oude opstelling.
- [ ] Na de showcase staat iedereen weer waar hij stond.

### 2.5 Uitslag en awards
- [ ] 3e, 2e en kampioen staan echt op het podium op het moment dat de host ze noemt; de rest kijkt via de camera van de host.
- [ ] Slotceremonie toont de echte winnaar, MVP en records, voor Engelse spelers in het Engels; bij de kampioen speelt de show `kmc-winnaar` in de teamkleur.
- [ ] Awards (echt): de host-show met camera per prijs, onthulling precies als de host de naam noemt, vuurwerk boven het podium, echte data. Zonder host of podium valt het terug op de oude timer-ceremonie.
- [ ] Fan Favorite-GUI past voor 32+ spelers; credits, feedback en reset lopen netjes door.
- [ ] Na het einde staat de host weer op zijn eigen plek (`/kmchost info`).

## 3. Toernooiverloop

- [V] Start → (lore) → showcase → opening → eerste tussenpauze → stemmen (`/kmcvote`) → pre-start → game.
- [ ] Verrassingsgames (zet het aantal in het `/kmcauto start`-menu, `games.surprise-count`): aantal in het menu, willekeurig gekozen, `???` bij het stemmen en in de lineup, onthuld bij de beurt; de uitleg verschijnt na de onthulling.
- [V] **Host-introductie voor alle 25 games**: per game zegt de host de beschrijving, het doel, de lore, de regels, de besturing, de waarschuwingen, de speelduur en een afsluiting uit `host.yml` (`games:`); probeer er minstens een paar met `/kmchost` of een echte pre-start, en controleer dat de tekst klopt met hoe de game echt werkt. Heb je een eigen `plugins/KMCCore/host.yml`: voeg de nieuwe `games:`-blokken toe of verwijder het bestand, anders gebruikt de host alleen jouw oude (kortere) versie.
- [V] Pre-start: host noemt game, doel en sluit af; de uitlegkaart in de chat toont doel, "zo werkt het" en punten 
- [V] Na een game: score-uitsplitsing → GG-knop → leaderboard-animatie → pas dan "Halverwege" en "Tussenpauze" met timer.
- [ ] "Jouw game": `Je werd #X/32 | je team werd #Y/8` met echte aantallen; tab-punten = sidebar-punten = uitsplitsing (inclusief multiplier).
- [V] Multipliers per ronde kloppen; Golden Hour verschijnt maar één keer en pas bij de eerste echte game van die ronde.
- [V] Halverwege-pauze, ready-check (`/kmcready`), pauze (`/pause`, `/resume`, `/pause now`), rerun, dry-run zonder punten.
- [V] Een uitgeschakelde of overgeslagen game wordt netjes vervangen (`pickNextReadyGame`).
- [V] `/event simulate 3 16` draait de echte pipeline: teams én persoonlijke punten, daarna reset (alleen op een testserver!).
- [ ] **Teambonus bij elke game:** elke game betaalt na afloop de teamplaatsing (1e/2e/3e/4e team: 1000/600/300/100 uit `points.yml`) aan het team, op basis van de eindvolgorde van de spelers (Spleef, Quake, TNT Tag, Block Party, Hole in the Wall, Speed Build, TGTTOS, Formula en Adventure; de arcade-games, SkyWars en Bingo deden dit al); TGTTOS, Formula en Adventure Escape houden hun eigen teambonus er nog bij; `points.team-placement: false` in een game-config zet het daar uit; in een serie van 3 rondes telt het per ronde een derde.
- [V] Achievements: tab per categorie (L), toasts, vanilla-advancements verborgen, `/kmcachievements`.
- [X] **Vanilla-tabs weg:** bij de eerste start na deze versie zet KMCCore de vanilla advancement-tabs in `spigot.yml` (console: "[Achievements] The vanilla advancement tabs were added to spigot.yml"; backup `spigot.yml.kmc-backup`); herstart de server één keer, open dan L: alleen de KMC-tabs staan er nog, en er verschijnt nooit meer een vanilla-toast. Uitzetten kan met `achievements.hide-vanilla-tabs: false`.
- [V] Scoreboard/ledger: `ledger.csv` klopt met de tablist; `/kmcseason` en edities in het archief.

- [ ] **Stemmen met 5 opties (`games.voting-options`):** bij elk stemmoment zie je 5 willekeurige games (bij elk kiesmoment nieuwe), bij de laatste keuze (laatste game van het toernooi) staan ALLE games in het menu; met minder games in de pool zie je er minder dan 5.
- [ ] **Zwakste team kiest (`games.weakest-team-picks-rounds: [3, 4]`):** in ronde 3 en 4 mag alleen het team dat op dat moment laatste staat stemmen (alleen zij krijgen het menu, de rest krijgt een melding wie kiest); een speler van een ander team die toch `/kmcvote` typt krijgt "niet jouw beurt"; ronde 1, 2 en 5+ stemt iedereen.

- [ ] **Eén game tegelijk (nieuw):** start tijdens een game, en in de pauze tussen twee rondes, een andere game: die weigert met de naam van de game die bezig is.
- [ ] **Stoppen in de pauze tussen rondes (fix):** `/spleef stop` tussen ronde 1 en 2: de uitslag komt één keer en er begint geen nieuwe ronde; `/kmcauto skip` in die pauze slaat de game over zonder punten.

## 4. Games

Elke game heeft hieronder **alles volledig uitgeschreven**: eerst de algemene controles (voorbereiding, start, scoreboard en tablist, spelverloop, randgevallen, wereldregels), daarna wat specifiek is voor die game, en als laatste de wereldregels van die game (blokken, PvP, mobs, borders, recepten). Er wordt nergens naar een ander stuk verwezen: je kunt per game van boven naar beneden afvinken. De powerups, items, events en modifiers staan per stuk in sectie 4B.
Per game: `/kmctest <gameId>` bouwt of valideert de testarena in één keer; start daarna met `/<cmd> start dry` (zonder punten) of `/<cmd> start`. Een controle die bij een game niet past (bijvoorbeeld "uitschakeling" bij Bingo, waar niemand afvalt) is bij die game weggelaten. Zie je iets raars dat nergens staat, meld het onder "Een fout melden".

### Block Party
`/blockparty` · id `block_party` · testen met `/kmctest block_party`, daarna `/blockparty start dry`

**Voorbereiding**
- [ ] **Setup en validatie:** `/kmcvalidate` en `/blockparty validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest block_party` maakt of valideert de arena in de eigen void-wereld, `/blockparty start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **3 rondes:** de game wordt 3 keer achter elkaar gespeeld (`series.rounds: 3`, pauze `series.break-seconds` 12 s); na ronde 1 en 2 verschijnt "RONDE x/3 VOORBIJ" met de winnaar, daarna start de volgende ronde met alleen de countdown (geen intro, flyover, tutorial of host); de punten van elke ronde tellen voor een derde (`PointScale`), zodat de hele serie evenveel waard is als één game (controleer in de tablist en de uitsplitsing); pas na ronde 3 komen de eindstand, GG en het leaderboard; `/<game> stop` of `/kmcgame forceskip` midden in de serie stopt hem helemaal (geen volgende ronde).
- [ ] **Laarzen-modus:** iedereen draagt laarzen in de kleur van zijn team (`boots-mode.enabled`); komt een andere speler binnen `boots-mode.radius` (12) blokken, dan is zijn lichaam voor jou onzichtbaar en zie je alleen zijn laarzen (ze volgen hem vloeiend); verder weg is hij weer een gewone speler; geesten (uitgeschakelden) blijven door het geestensysteem verborgen; na de game ziet iedereen iedereen weer en zijn alle laarzen-standaards weg.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten. (De laarzen-modus voor race-games, Block Party en Hole in the Wall staat apart onder "Laarzen-modus".)
- [ ] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/blockparty stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**

**Game-specifiek**
- [ ] Setup: `/blockparty pos1/pos2/spectator/voidy/status` → "klaar ✓"; niet-teamspelers worden niet meegenomen.
- [ ] Vanaf ronde 5 chaos-events (alle 10 apart in sectie 4B); "⚡ CLUTCH SAVE" in de laatste seconde.
- [V (miss je punten dr achter)] Uitschakeling toont de plek in de chat; punten 1e ≈ 250 + 10 per ronde en de uitlegkaart noemt hetzelfde.
- [ ] Chaos: vanaf ronde 5 (`chaos.start-round`), kans 22% (45% in de endgame), `chaos.enabled: false`; alle 10 events staan apart in sectie 4B.
- [ ] Spectator-plek (`/blockparty spectator`) en `voidy`: onder die Y = eruit; spelers komen daar niet door de vloer in countdown/grace.

**Wereldregels van deze game**

- [ ] **Block Party muziek per ronde (`block-party.game.music.round-tracks`):** met een lijst van tracks uit de resourcepack speelt elke ronde de volgende track (rond), de muziek stopt zodra de vloer verdwijnt; lege lijst = geen muziek. (409, dubbele kleuren, bestaat al als chaos-event DOUBLE_COLOR.)

### TGTTOS
`/tgttos` · id `tgttos` · testen met `/kmctest tgttos`, daarna `/tgttos start dry`

**Voorbereiding**
- [ ] **Setup en validatie:** `/kmcvalidate` en `/tgttos validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest tgttos` maakt of valideert de arena in de eigen void-wereld, `/tgttos start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/tgttos stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**
- [ ] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [ ] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [ ] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [ ] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [ ] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [ ] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [ ] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [ ] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [ ] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [ ] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [ ] **Varianten (nieuw):** backstep, shove, golden en strict komen langs met duidelijke uitleg; `/tgttos editmap <id> variants shove` beperkt een map.
- [ ] **Finish controleren (nieuw):** bij `strict` of `require-checkpoints: true` telt de finish pas als je alle checkpoints hebt geraakt, met een melding welke ontbreekt.
- [ ] Setup via `/kmcsetup`, minstens 1 map; start met ≥4 spelers → "5 maps".
- [ ] Iedereen start naast elkaar op de eerste map (ook bij meer spelers dan startpunten). ↻ Wat bedoelde je met "met alle spelers tegelijk"? Noteer wat je ziet.
- [ ] Eerste finishers krijgen medailles; KMC-punten pas aan het einde; 50% klaar → aftelling van 2 minuten; DNF zonder punten.
- [ ] Fog of War (15%), Speed II voor de voorlaatste, bossbar met de leider, actionbar "KOPLOPER" of "-Xm".
- [ ] Einduitslag top-5, team-finishbonus naar het team, terug naar de lobby.
- [ ] Maps: `/tgttos editmap <id>` met `finishpos1/2`, `addspawn` (×spelers), `addcheckpoint`, `voidy`; `/kmcvalidate` weigert een map zonder finish of spawns.
- [ ] Een game = `game.maps-per-game` maps (5) met 8 s pauze ertussen; de KMC-punten komen pas na de laatste map; de zijbalk of bossbar laat zien welke map het is.
- [ ] Vallen onder de `voidy` van de map: terug naar je laatste checkpoint (of de start), geen eliminatie, de klok loopt door; zonder `voidy` geen val-respawn.
- [ ] `finish-threshold-percent` (50%): als de helft over de streep is start de aftelling van `finish-countdown-seconds` (120 s) voor de rest; `max-map-seconds` (300) forceert hem als niemand de 50% haalt. Probeer kleinere waarden om het snel te zien.
- [ ] Rubber-banding: de speler die het verst van de finish is krijgt kort Speed II (alleen bij 3+ racers, `rubber-banding: false` zet het uit); Fog of War met `fog-of-war-chance` (zet op 1.0 om hem te zien, 0 = nooit).
- [ ] Punten: per ronde top 5 (`points.round-placement`), team-finishbonus (1e team vol afgemaakt 25, 2e 20, ...), eindbonus 250 / 150 / 100 en 25 deelname; DNF krijgt niets.

**Wereldregels van deze game**
- [ ] **Blokken:** niets te breken of te plaatsen op de maps. **PvP/schade:** geen (race); valschade uit. **Mobs:** geen.
- [ ] **Grens:** `voidy` per map zet je terug op je laatste checkpoint; zonder `voidy` kun je dus echt vallen: test een map zonder.

- [ ] **Map-editor (`/tgttos edit <id>`):** je hotbar krijgt 6 gereedschappen: blaze rod (spawn, sneak = laatste weg), lodestone (checkpoint), gouden bijl (linksklik blok = finish hoek 1, rechtsklik blok = hoek 2, sneak + rechtsklik in de lucht = wissen), ender eye (void-hoogte op jouw Y), limoen (opslaan), rood (stoppen zonder opslaan); particles tonen spawns (groen), checkpoints (blauw), finishbox (geel) en void-vlak (paars), de actionbar toont het aantal; je inventaris komt terug na opslaan/stoppen/uitloggen; bestaande map eerst laden (`/tgttos edit glass`) en wijzigen werkt; na opslaan staat de map in `/tgttos listmaps`.

### TNT Tag
`/tnttag` · id `tnt_tag` · testen met `/kmctest tnt_tag`, daarna `/tnttag start dry`

**Voorbereiding**
- [ ] **Setup en validatie:** `/kmcvalidate` en `/tnttag validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest tnt_tag` maakt of valideert de arena in de eigen void-wereld, `/tnttag start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **3 rondes:** de game wordt 3 keer achter elkaar gespeeld (`series.rounds: 3`, pauze `series.break-seconds` 12 s); na ronde 1 en 2 verschijnt "RONDE x/3 VOORBIJ" met de winnaar, daarna start de volgende ronde met alleen de countdown (geen intro, flyover, tutorial of host); de punten van elke ronde tellen voor een derde (`PointScale`), zodat de hele serie evenveel waard is als één game (controleer in de tablist en de uitsplitsing); pas na ronde 3 komen de eindstand, GG en het leaderboard; `/<game> stop` of `/kmcgame forceskip` midden in de serie stopt hem helemaal (geen volgende ronde).
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/tnttag stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**
- [ ] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [ ] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [ ] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [ ] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [ ] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [ ] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [ ] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [ ] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [ ] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [ ] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [ ] **Bom terugtikken (nieuw):** wie de bom doorgeeft is 4 s immuun (minder vlak voor het einde) en de nieuwe drager houdt hem minstens 1 s.
- [ ] **Clutch (nieuw):** doorgeven in de laatste 3 s geeft 10 punten, in de laatste seconde 25, hoogstens één keer per ronde.
- [ ] Setup via `/kmcsetup`; bom doorgeven door te raken; nieuwe game start met volle border.
- [ ] Chaos-events: Low Gravity, Speed Frenzy, Darkness, Tracker Failure, Teleport Madness, Shrinking Arena; **Double Trouble geeft meteen minstens 2 extra bommen**.
- [ ] Powerups; de **decoy** rent binnen een vierkant van 3×3 rond en laat een klap verloren gaan.
- [ ] Final Showdown (2 spelers) neemt het krimpen over; uitschakeling toont de plek `(n)`.
- [ ] Setup: `/tnttag` spawns, powerup-plekken (`addpowerup`), arena-straal; zonder powerup-plekken verschijnen er geen powerups.
- [ ] Aantal bommen: 2 in het begin (`tnt-holders-base`), 1 bij ≤7 levend en in de showdown; rondetijden 30 / 28 / 26 / 24 / 20 s (`round-timers`), 4 s pauze.
- [ ] Doorgeven: slaan of binnen 1,6 blok (`tag-range`), pas-cooldown 1,2 s tegen heen-en-weer; de bomdrager heeft een TNT-helm en gloeit.
- [ ] De arena krimpt na elke ronde ~8% (`progressive-shrink-percent`) tot minimaal straal 12; in de Final Showdown (2 spelers) 15 s per ronde en een krimpende border van 25 s.
- [ ] Chaos-events elke 60–90 s (`chaos.*`, ook `enabled: false`); powerups elke 12 s.
- [ ] Punten: 60 per overleefde ronde, 10 per doorgegeven bom, 50 voor de laatste levende, +5 voor wie leeft bij elke eliminatie, plaatsbonus.

**Wereldregels van deze game**
- [ ] **Blokken:** breken en plaatsen geblokkeerd. **PvP:** een klap geeft alleen de bom door (geen echte schade, ook niet bij de bomdrager); TNT-helm kan niet af.
- [ ] **Border/grens:** de arena krimpt per ronde en bij de showdown; wie buiten de border komt, krijgt schade of wordt teruggezet; `void-y` = eruit. **Items:** powerups werken en verdwijnen na gebruik; droppen en wisselen kan niet. **Mobs:** geen.

### SkyWars
`/skywars` · id `team_skywars` · testen met `/kmctest team_skywars`, daarna `/skywars start dry`

**Voorbereiding**
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **3 rondes:** de game wordt 3 keer achter elkaar gespeeld (`series.rounds: 3`, pauze `series.break-seconds` 12 s); na ronde 1 en 2 verschijnt "RONDE x/3 VOORBIJ" met de winnaar, daarna start de volgende ronde met alleen de countdown (geen intro, flyover, tutorial of host); de punten van elke ronde tellen voor een derde (`PointScale`), zodat de hele serie evenveel waard is als één game (controleer in de tablist en de uitsplitsing); pas na ronde 3 komen de eindstand, GG en het leaderboard; `/<game> stop` of `/kmcgame forceskip` midden in de serie stopt hem helemaal (geen volgende ronde).
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.

**Spel**
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.

**Wereldregels**

**Game-specifiek**
- [ ] **Gelijke loot (nieuw):** alle teameilanden hebben samen precies dezelfde spullen; met `loot.seed` ingevuld elke game hetzelfde.
- [ ] **Opdrachten (nieuw):** na 40 s krijgen alle teams dezelfde opdracht (kill, kisten, midden, eiland bezoeken of bouwen); het eerste team krijgt de grote levering, de anderen de kleine. Forceren: `/skywars chaos contract`.

**Wereldregels van deze game**

- [ ] **SkyWars kits (`kits.*`):** tijdens de intro opent een kitmenu (ridder, boogschutter, bouwer, verkenner, medic); wie niet kiest krijgt een willekeurige kit; bij de start van het gevecht zit de kit in je inventaris (ridder: steen-zwaard + maliënborst, boogschutter: Power-boog + pijlen, bouwer: 128 blokken + houweel, verkenner: enderpearl + Feather-Falling-laarzen, medic: gouden appels); `kits.enabled: false` zet het uit.

### Spleef
`/spleef` · id `spleef_teams` · testen met `/kmctest spleef_teams`, daarna `/spleef start dry`

**Voorbereiding**
- [ ] **Setup en validatie:** `/kmcvalidate` en `/spleef validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest spleef_teams` maakt of valideert de arena in de eigen void-wereld, `/spleef start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **3 rondes:** de game wordt 3 keer achter elkaar gespeeld (`series.rounds: 3`, pauze `series.break-seconds` 12 s); na ronde 1 en 2 verschijnt "RONDE x/3 VOORBIJ" met de winnaar, daarna start de volgende ronde met alleen de countdown (geen intro, flyover, tutorial of host); de punten van elke ronde tellen voor een derde (`PointScale`), zodat de hele serie evenveel waard is als één game (controleer in de tablist en de uitsplitsing); pas na ronde 3 komen de eindstand, GG en het leaderboard; `/<game> stop` of `/kmcgame forceskip` midden in de serie stopt hem helemaal (geen volgende ronde).
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).
- [ ] **Opruimen:** Na het einde, na `/spleef stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**
- [ ] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [ ] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [ ] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [ ] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [ ] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [ ] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [ ] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [ ] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [ ] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [ ] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [ ] **Speciale scheppen (nieuw):** kruis, lijn en vierkant graven meer blokken, nooit het blok onder jezelf, en zijn na een paar keer op.
- [ ] **Eliminatie voor de juiste speler (fix):** wie het blok weghaalde waar iemand door valt krijgt de punten.
- [ ] Vloer breken geeft punten, vallen = eruit met plek `(n)`; laatste overlevende wint; arena wordt hersteld.
- [ ] Vloer van `game.floor-material` (sneeuwblokken) wordt in batches geplaatst (`placement-batch-size` 50) zonder merkbare lag; meerdere lagen (`arena.layers`) en na de game staat de vloer er weer.
- [ ] Schep: diamant met Efficiency V (blokken breken meteen); alleen de vloer is breekbaar.
- [ ] **Honger kost graven (`stamina.*`)**: elk gebroken vloerblok kost 1 hongerpunt (`hunger-per-block`), je begint met een volle balk (20), je honger komt langzaam terug (1 punt per 1,5 s, `regen-seconds-per-point`); is hij op dan breekt het blok niet en zie je "Je bent uitgeput!" in de actiebalk tot er weer honger is; sprinten en springen laten de balk niet zelf zakken; je hoeft niet te sterven aan honger; `stamina.enabled: false` zet het uit.
- [ ] Sneeuwbal-powerups: elke 25 s een drop van 4 sneeuwballen, knockback 1,5 (`powerups.*`, ook uit te zetten).
- [ ] Tijdslimiet 300 s: ranglijst op aantal kapotgemaakte blokken, levenden boven uitgeschakelden; 15 s countdown.
- [ ] Punten: 35 per eliminatie (iemand de void in breken), +5 voor wie leeft bij elke val, 200 winst, plaatsbonus; teams en solo-scores kloppen.

**Wereldregels van deze game**
- [ ] **Blokken:** alleen de vloer van `game.floor-material` met de schep; niets plaatsen; andere blokken breken kan niet. **PvP:** geen directe schade; sneeuwballen duwen alleen terug (knockback 1,5, geen schade).
- [ ] **Grens:** `void-y` = eruit; vloer in alle lagen wordt hersteld; **Mobs:** geen. **Items:** schep is niet te droppen of te verliezen.

- [ ] **Spleef speciale blokken (`game.special-blocks`):** ongeveer 10% van de sneeuwblokken is packed ice (2 slagen) en 4% blue ice (3 slagen); een slag zonder breken laat deeltjes + geluid zien; na een ronde/herstel komt de mix opnieuw; zonder sectie is de vloer gewoon sneeuw.

- [ ] **Spleef-bom (`powerups.weights.bomb`):** af en toe ligt er een TNT-item "Floor Bomb" op de vloer; oppakken geeft een Vloerbom in je inventaris; rechtsklik op de vloer (binnen `bomb-range`) haalt een 3×3-stuk weg, behalve de blokken vlak onder jezelf; kill-credit werkt zoals bij graven; werkt alleen in de actieve fase.

### QuakeCraft
`/qc` · id `quake_craft` · testen met `/kmctest quake_craft`, daarna `/qc start dry`

**Voorbereiding**
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).
- [ ] **Einde en uitslag (GG alleen voor jezelf):** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/qc stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**

**Game-specifiek**
- [ ] **Eerlijke powerups (nieuw):** een lichtzuil in de kleur van de zeldzaamheid kondigt 3 s vooraf aan waar iets komt; sterke pas na 40 s; er komt niets zolang iemand er bovenop staat (hoogstens 10 s).
- [ ] **Jumppads per pad**: `/qc setjumppad laag|middel|hoog|mega` (of een getal, optioneel + forward) zet een pad met eigen hoogte; `/qc editjumppad <hoogte|preset>` past de pad waar je op staat aan; `/qc jumppadpresets` en `/qc listjumppads` tonen de hoogtes. Mix een pad van 3 en een van 10 en kijk of ze echt zo hoog gaan (de hoogte is nu de echte piek, dus bestaande pads blijven zoals ze waren).
- [ ] Setup: `/qc setworld`, `setspawn` (meerdere), `setpowerup <naam>`, `setjumppad`; `/qc status` toont de gereedheid.
- [ ] **3 rondes:** een match is `game.rounds` (3) rondes van `game.round-duration-seconds` (180 s) of tot iemand `game.kill-target` (12) kills in die ronde heeft; tussen de rondes 8 s pauze met titel, de beste van de ronde krijgt `points.round-win` (30), iedereen start de nieuwe ronde met een schone loadout op een veilige plek; de eindstand telt alle kills van alle rondes (sidebar toont "Ronde x/3"). Daarnaast de oude regels: eerste tot `game.kill-target` (25) kills of de meeste na 600 s; respawn na `game.respawn-delay-seconds` op een veilige plek ver van vijanden, 2 s spawn-bescherming; de railgun heeft een cooldown van 1500 ms (actiebalk bij te vroeg schieten).
- [ ] Treffers: teamgenoten raken en tellen niet; headshot en gewone kill geven de punten uit `points.headshot` en `points.per-kill`, revenge-bonus binnen 10 s, killstreaks (`killstreaks.*`) geven een bonus en een bericht; de hit-melding noemt het wapen in je taal (`qc.weapon.*`).
- [ ] Alle oude wapens met `/qc give <naam>`: sniper, shotgun, machine_gun, grenade, bazooka, airstrike, proximity_mine, smoke_bomb, freeze_grenade, flashbang, recon_dart, impulse_cannon, jump_pad_grenade, grapple, hologram_decoy, speed. Elk heeft de juiste gebruiken, geluid en effect, en na het laatste gebruik verdwijnt het item.

**Wereldregels van deze game**

- [ ] **Quake-bounty (`bounty.*`):** vanaf 3 kills achter elkaar krijgt een speler een gloed en een melding aan iedereen; wie hem doodt krijgt 20 punten + 5 per kill erboven (max 80) en een melding; de gloed verdwijnt bij zijn dood en bij het einde van een ronde of game; `bounty.min-streak: 0` zet het uit.

### Bingo
`/bingo` · id `bingo_teams` · testen met `/kmctest bingo_teams`, daarna `/bingo start dry`

**Voorbereiding**
- [ ] **Setup en validatie:** `/kmcvalidate` en `/bingo validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest bingo_teams` maakt of valideert de arena in de eigen void-wereld, `/bingo start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/bingo stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**
- [ ] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [ ] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [ ] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [ ] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [ ] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [ ] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [ ] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [ ] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [ ] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [ ] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [ ] `/kmctest bingo_teams` maakt zelf een template-wereld (`bingo_test_template`, een gegenereerde survivalwereld; de eerste keer duurt even) en zet die + de spawn in de config; daarna start Bingo zonder "template ontbreekt" (`/kmcvalidate`). De wereld wordt per match gekopieerd en daarna weer verwijderd.
- [ ] Kaart met opdrachten; rij/kolom/volle kaart geeft punten; tegenstanders zien jouw voortgang niet; einde na de tijd.
- [ ] Setup: `/bingo savetemplate` (een verse survivalwereld) en `/bingo setspawn`; per match wordt de wereld gekopieerd (`bingo_game_<tijd>`), na afloop verwijderd en elk team staat veilig op de spawn.
- [ ] Spelregels: 15 minuten (`game.max-duration-seconds`), PvP uit, keep-inventory aan, iedereen start met 64 gekookt rundvlees (`starter-kit`).
- [ ] Kaart: 25 vakjes uit de pool van ~45 (`card.collect-pool`), elk team zijn eigen kaart; de kaart-GUI toont voortgang van alleen jouw team.
- [ ] Punten: per voltooid vakje afhankelijk van de volgorde van de teams (alleen de speler die het craft/verzamelt krijgt ze); aan het eind 100 punten gedeeld over het team met de meeste vakjes (4 spelers = 25 elk, 2 spelers = 50 elk); eindbonus 250 / 150 / 100 / 25.
- [ ] Bij het eind of `/bingo stop` is de tijdelijke wereld weg en staan alle spelers terug in de lobby.

**Wereldregels van deze game**
- [ ] **Blokken:** breken en plaatsen mag overal in de gekopieerde survivalwereld (nodig om te verzamelen); ook bomen, mijnen, water en lava; niets aan de lobby of een andere wereld.
- [ ] **PvP:** uit (`game.pvp-enabled: false`), ook geen schade tussen teams; geen vriendelijk vuur. **Mobs:** natuurlijke mobs spawnen (`DO_MOB_SPAWNING` aan): controleer dat het veilig genoeg is, dat geesten niet worden aangevallen en dat er na afloop niets blijft.
- [ ] **Border/grens:** kunnen spelers eindeloos ver lopen? Is er een border om de gekopieerde wereld of een maximum? Noteer wat je ziet. **Tijd/weer:** dagcyclus loopt, weer uit; keep-inventory aan (items blijven bij de dood).
- [ ] **Recepten:** alle vanilla recepten werken (`CraftItemEvent` telt voor de kaart); het receptenboek is bruikbaar zodat spelers kunnen opzoeken wat een item nodig heeft; een item craften dat niet op de kaart staat telt niet.

### Speed Build
`/speedbuild` · id `speed_build` · testen met `/kmctest speed_build`, daarna `/speedbuild start dry`

**Voorbereiding**
- [ ] **Setup en validatie:** `/kmcvalidate` en `/speedbuild validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest speed_build` maakt of valideert de arena in de eigen void-wereld, `/speedbuild start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/speedbuild stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**
- [ ] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [ ] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [ ] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [ ] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [ ] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [ ] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [ ] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [ ] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [ ] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [ ] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [ ] 10 `.schem` in `plugins/KMCCore/schematics/`; elke speler eigen slot met blauwdruk; GROEN = klaar (toont %), ROOD = opnieuw, GOUD = einde.
- [ ] Zelfde bouwsel geeft hetzelfde %; buiten je slot bouwen kan niet; eindoverzicht klopt, punten bij speler én team.
- [ ] Setup: `/speedbuild` anchor + spawn, `addbuild` met schematic, moeilijkheid en gewicht; WorldEdit moet draaien; `/kmcvalidate` meldt een ontbrekend `.schem`.
- [ ] Elke speler heeft zijn eigen slot (langs +X, `arena.slot-gap` 4 ertussen) met blauwdruk ernaast; veel spelers → slots overlappen niet.
- [ ] Score per bouwsel: nauwkeurigheid×100×gewicht + tijdbonus (3 per seconde onder de par, max 120) − 2 per ontbrekend/fout blok; par = 60 s + 20 s per moeilijkheid; zelfde bouwsel geeft altijd hetzelfde.
- [ ] Knoppen in de hotbar: groen (klaar, toont %), rood (opnieuw), goud (einde); buiten je slot bouwen of breken kan niet.
- [ ] Boss- en actiebalk kloppen (bouwsel, tijd); einde: overzicht met punten per speler en team; slots en blokken worden opgeruimd.

**Wereldregels van deze game**
- [ ] **Blokken:** breken en plaatsen alleen binnen je eigen slot (en alleen het toegestane materiaal van het bouwsel); buiten je slot, de blauwdruk of andermans slot kan niet. **PvP/schade:** geen. **Mobs:** geen.
- [ ] **Items:** de bouwblokken zijn onbeperkt of in genoeg aantallen; de knoppen (groen/rood/goud) zijn niet te droppen of te verplaatsen. **Grens:** je kunt niet uit je slot vallen of vliegen (creative/flight alleen als bedoeld).

### Hole in the Wall
`/hitw` · id `hole_in_the_wall` · testen met `/kmctest hole_in_the_wall`, daarna `/hitw start dry`

**Voorbereiding**
- [ ] **Setup en validatie:** `/kmcvalidate` en `/hitw validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest hole_in_the_wall` maakt of valideert de arena in de eigen void-wereld, `/hitw start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Laarzen-modus:** iedereen draagt laarzen in de kleur van zijn team (`boots-mode.enabled`); komt een andere speler binnen `boots-mode.radius` (12) blokken, dan is zijn lichaam voor jou onzichtbaar en zie je alleen zijn laarzen (ze volgen hem vloeiend); verder weg is hij weer een gewone speler; geesten (uitgeschakelden) blijven door het geestensysteem verborgen; na de game ziet iedereen iedereen weer en zijn alle laarzen-standaards weg.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.

**Spel**
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**
- [ ] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [ ] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [ ] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [ ] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [ ] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [ ] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [ ] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [ ] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [ ] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [ ] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [ ] **Krimpende arena (nieuw):** na 25 s knippert de rand oranje en valt na 4 s weg, daarna elke 15 s, tot straal 9; wie op de rand blijft staan valt; volgende ronde is het platform weer heel.
- [ ] **Eerlijke patronen (nieuw):** speel minstens drie rondes: er is nooit een muur waar je met normaal rennen niet doorheen kunt, ook niet op het kleinste platform.
- [ ] **Oplopende moeilijkheid (nieuw):** ronde 1 begint met makkelijke muren; ronde 3 begint merkbaar moeilijker en sneller.
- [ ] `/kmctest hole_in_the_wall`: muren met gaten, vallen = eruit, plaatspunten per ronde; legenda met Rood=West, Blauw=Zuid, Geel=Oost, Groen=Noord.
- [ ] `/hitw testwall`, events (tempo), wanden vanuit de goede kant.
- [ ] Setup: `/hitw setcenter`, `setradius`, `build` bouwt het platform (kwarts met rode rand, `arena.platform-material` / `border-material`).
- [ ] 3 rondes van max 120 s; 3 s countdown per ronde, 8 s resultaten tussendoor; zijn er na 120 s nog meerdere over dan delen ze de eerste plaats.
- [ ] Snelheid volgt `speed-curve`; muren verschijnen uit 8 richtingen (`walls.directions`, hoek-namen Rood/Blauw/Geel/Groen kloppen met je arena) en elke opening is bereikbaar (`sprint-speed`, `reach-factor`).
- [ ] Muurtypen uit `wall-types`: NORMAL, DOUBLE_HOLE, SPLIT, LOW (springen), HIGH (sneaken eronderdoor) en de rest; `/hitw testwall <type> [graden]` toont ze zonder spel. De nieuwe typen staan apart in sectie 4B bij "Hole in the Wall (muren en events)".
- [ ] Gaten worden breder met meer spelers (`walls.gap`: +8% per speler boven 6, max ×2,2).
- [ ] Botsing exact per tick: de rand van een gat raken is geen treffer (`collision.tolerance`), sneaken onder HIGH werkt, 3 blokken onder het platform vallen = eruit.
- [ ] Punten per ronde-plek tellen op tot de eindstand; events (`EventScheduler`) verhogen het tempo.

**Wereldregels van deze game**
- [ ] **Blokken:** niets te breken of te plaatsen; het platform en de muren zijn alleen visueel/collision van de game. **PvP:** geen schade; honger blijft op 20.
- [ ] **Grens:** 3 blokken onder het platform = eruit; de rode rand is goed zichtbaar; een muur die je raakt duwt je (geen schade). **Mobs:** geen.

- [ ] **HITW baas-muren:** `boss_wall` (vanaf 60 s) en `boss_gauntlet` (vanaf 70 s) laten een dubbele muur komen (arch+slider gevolgd door hart+halve muur / tunnel + spinner) met titel "BOSS-MUUR" en een Wither-geluid; ze zijn trager (0.8x); er zit geen extra puntenbonus op.

- [ ] **HITW COMBO ARCH + SLIDER (fix):** de schuivende opening van het tweede deel begint precies op één lijn met de boog en schuift nooit verder dan dat er minstens 1 blok van beide openingen op elkaar blijft: je kunt altijd recht door de dubbele muur (test: `/hitw` met patroon `boss_run` of het type `COMBO_ARCH_SLIDER`).
- [ ] **HITW buiten het platform = eruit (fix):** wie langer dan `collision.off-platform-seconds` (1 s) naast het platform is (bijvoorbeeld op de muur blijven springen) wordt geëlimineerd als vallen; `collision.off-platform-margin` bepaalt hoe ver voorbij de rand dat telt; 0 zet het uit.
- [ ] **Laarzen-modus op 5 blokken (fix, alle games met boots-mode):** spelers binnen 5 blokken van je (was 12) zijn onzichtbaar op hun laarzen na; verder weg zie je ze gewoon; een bestaande serverconfig heeft `boots-mode.radius: 12` en moet handmatig naar 5. De laarzen draaien alleen mee als de speler echt loopt: stilstaand en rondkijken draait ze niet meer.

### Skybound Sprint (was Parkour Warrior, `/sprint`)
`/sprint` · id `skybound_sprint` · testen met `/kmctest skybound_sprint`, daarna `/sprint start dry`
- [ ] **Splits:** bij elk checkpoint staat in de actionbar de tijd van het stuk en het verschil met je eigen beste tijd op dat stuk (groen = sneller, rood = langzamer; de eerste keer "eerste keer"); de splits worden na het checkpoint opgeslagen als persoonlijk record.

**Voorbereiding**
- [ ] **Setup en validatie:** `/kmcvalidate` en `/sprint validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest skybound_sprint` maakt of valideert de arena in de eigen void-wereld, `/sprint start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2"; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen).

**Start en presentatie**
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Laarzen-modus:** iedereen draagt laarzen in de kleur van zijn team (`boots-mode.enabled`); komt een andere speler binnen `boots-mode.radius` (12) blokken, dan is zijn lichaam voor jou onzichtbaar en zie je alleen zijn laarzen (ze volgen hem vloeiend); verder weg is hij weer een gewone speler; geesten (uitgeschakelden) blijven door het geestensysteem verborgen; na de game ziet iedereen iedereen weer en zijn alle laarzen-standaards weg.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/sprint stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**
- [ ] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [ ] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [ ] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [ ] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [ ] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [ ] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [ ] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [ ] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [ ] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [ ] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [ ] **Bewegende obstakels (nieuw):** `/sprint obstacle add sweeper|slider|blink`, `list`, `set` en `remove`; een zwaaiarm duwt je, een schuifblok draagt je mee, knipperblokken worden rood voordat ze verdwijnen; iedereen ziet ze op hetzelfde moment op dezelfde plek.
- [ ] `/kmctest skybound_sprint` bouwt een zwevend parcours: start, 4 checkpoints, een veilige omweg en een risicovolle shortcut (stapstenen), een klim, een launch pad over een gat van 11 blokken, een brug met gaten en de finish; `/sprint validate` zegt "geldig".
- [ ] Checkpoints alleen in volgorde: een later checkpoint betreden zonder het vorige geeft "Eerst checkpoint n!"; de finish weigert zonder alle checkpoints; elk checkpoint betaalt maar één keer.
- [ ] Launch pad: erop staan schiet je in de kijkrichting van de pad (cooldown, rook + geluid), je landt op CP4; geen manier om checkpoints over te slaan.
- [ ] Shortcut (stapstenen) en bonuszone geven elk eenmalig 10 punten; vallen onder het void-niveau → terug naar je laatste checkpoint, 5 s straf, kort stilstaan; de veer (hotbar 9) werkt met 3 s straf en een wachttijd.
- [ ] Zijbalk: tijd, checkpoint x/N, plek, straf en een top 5; boss bar met tijd en aantal gefinisht; gefinishte spelers worden geest en kijken mee (`/kmcspec`).
- [ ] Einde: snelste eindtijd (inclusief straf) wint: 320 punten, 10 minder per plek, alleen voor finishers; niet-finishers alleen de checkpoint-punten. Pauze (`/pause`) stopt de klok; opnieuw starten geeft geen dubbele punten.
- [ ] `/tutorial`/startpresentatie legt de zes punten uit (doel, volgorde, launch pads, shortcuts, vallen, punten).

**Wereldregels van deze game**
- [ ] **Blokken:** niets te breken of te plaatsen (alleen via `allowBlockChange`, standaard uit). **PvP/schade:** geen (`Combat.NONE`), ook geen valschade. **Mobs:** geen.
- [ ] **Grens:** onder het void-niveau terug naar je checkpoint met straf; de veer-item en launch pad doen precies wat de uitleg zegt.

### Adventure Escape
`/adventure` · id `adventure_escape` · testen met `/kmctest adventure_escape`, daarna `/adventure start dry`

**Voorbereiding**
- [ ] **Setup en validatie:** `/kmcvalidate` en `/adventure validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest adventure_escape` maakt of valideert de arena in de eigen void-wereld, `/adventure start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Laarzen-modus:** iedereen draagt laarzen in de kleur van zijn team (`boots-mode.enabled`); komt een andere speler binnen `boots-mode.radius` (12) blokken, dan is zijn lichaam voor jou onzichtbaar en zie je alleen zijn laarzen (ze volgen hem vloeiend); verder weg is hij weer een gewone speler; geesten (uitgeschakelden) blijven door het geestensysteem verborgen; na de game ziet iedereen iedereen weer en zijn alle laarzen-standaards weg.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/adventure stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**
- [ ] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [ ] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [ ] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [ ] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [ ] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [ ] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [ ] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [ ] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [ ] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [ ] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [ ] Het sleutel-item (Terug naar laatste checkpoint) en een uit-de-baan-reset brengen je naar het LAATSTE checkpoint (benoemd of genummerd, wat je het laatst haalde), niet meer naar het begin; zonder checkpoint nog niet gehaald → het begin.
- [ ] Bij elk checkpoint (en bij de terugsprong) verdwijnen je elytra + raketten, de effect-blok-effecten (speed, jump, dolfijn, ...) en de speciale laarzen (je teamlaarzen komen terug).
- [ ] Race over meerdere ronden (laps), checkpoints, finishers `#n`, team-bonus naar het team, finish-cam.
- [ ] Setup: `/adventure setworld`, `setspawn` (per plek), start- en finishlijn (pos1/pos2), `setlaps` (standaard 3).
- [ ] Start: 30 s countdown, daarna ronde-timer per lap bij het kruisen van de startlijn; 600 s max (`game.max-duration-seconds`, 0 = geen limiet); nametags zijn verborgen (`hide-nametags`).
- [ ] Effectblokken (`effect-blocks`): wit = speed, rood = jump, lichtblauw = elytra + raketten, limoen = dolfijn, cyaan = depth strider, geel = haste en de rest; bericht + geluid per blok; elk effect eindigt op tijd (`duration`).
- [ ] Punten: plaatsbonus 320 −10 per plek, +25 voor de snelste ronde, team-gemiddelde-plek-bonus naar het team; DNF krijgt niets.

**Wereldregels van deze game**
- [ ] **Blokken:** niets te breken of te plaatsen. **PvP:** geen (race), nametags verborgen. **Mobs:** geen.
- [ ] **Items/effecten:** effect-blokken geven hun effect en uitrusting en alles wordt bij een checkpoint of terugsprong weer verwijderd; elytra alleen via de elytra-blokken (of de starter-elytra als de config dat zegt); **Grens:** uit de baan vallen = terug naar je laatste checkpoint.

- [ ] **Adventure Escape nieuwe effectblokken:** blauw (launch pad: schiet je vooruit en omhoog met slow fall), roze (bounce recht omhoog), geel (speed II + jump II 8 s), magenta (modder: Slowness III, 3 s) en zwart (Darkness 4 s); de `/kmctest adventure_escape`-rij toont ze allemaal; een checkpoint wist de effecten weer.

- [ ] **Adventure Escape-shortcuts (`/ae shortcut add <id> <vanaf> <naar>`, `pos1`/`pos2`, `list`, `remove`):** een poort op een kortere route die de checkpoints tussen "vanaf" en "naar" overslaat; alleen als je net "vanaf" gepasseerd bent (0 = begin van de ronde); daarna is "naar" je volgende; de finish telt pas als je alle checkpoints (ook de overgeslagen) hebt; `list` meldt een poort die niet af is; een poort op een andere plek in de volgorde doet niets.

### Formula MC
`/fmc` · id `formula_mc` · testen met `/kmctest formula_mc`, daarna `/fmc start dry`

**Voorbereiding**
- [ ] **Setup en validatie:** `/kmcvalidate` en `/fmc validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest formula_mc` maakt of valideert de arena in de eigen void-wereld, `/fmc start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/fmc stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**
- [ ] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [ ] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [ ] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [ ] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [ ] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [ ] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [ ] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [ ] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [ ] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [ ] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [ ] `/kmctest formula_mc`: kwalificatie → pole → race; ronde-detectie, checkpoints, snelste-ronde-bonus; vastzittende boot wordt teruggezet.
- [ ] Klok met honderdsten (bossbar in de race, actiebalk in qualifying); meerdere qualifying-rondes, de snelste telt, resterende tijd wordt gemeld.
- [ ] ↻ **Door elkaar heen varen (belangrijkste test, met minstens twee echte spelers):** vaar op volle snelheid door een andere boot, ook een stilstaande: geen schok, geen terugspringen. Muren en de vloer houden je wel tegen.
- [ ] **Auto's van anderen:** je ziet andere racers binnen 10 blokken als boot met een poppetje in teamkleur, hun hoofd en naam; ze bewegen vloeiend en zitten netjes in de boot. In de kwalificatie zie je niemand. Wie gefinisht is ziet de echte race.
- [ ] **Teruggezet:** 8 s vastzitten of van de baan vallen brengt je bij je laatste checkpoint, met je neus de goede kant op; een checkpoint overslaan geeft "Je miste checkpoint …".
- [ ] **Wegvallen en terugkomen in een race:** je boot verdwijnt en je krijgt er een nieuwe op je laatste plek. Kom je pas na de race terug, dan ziet iedereen je weer.
- [ ] **Hindernis** (`/fmc hazard add`, zit in de testbaan): remt je af tot 0,35 blok per tick; met een schild niet.
- [ ] **Een stap van 1 blok omhoog lukt met je boot, ook op ijs**, zonder snelheid te verliezen; de rand van de baan (ander blok) klim je niet op. Zit in de testbaan.
- [ ] Boost pad en item box geven echt snelheid; stun en schild werken; `/fmc weather rain`; `/kmcspec` na de finish; punten Ace Race-stijl; baanrecord via `/kmctrack`.
- [ ] Setup `/fmc`: `create`, `spawn add` (grid), `pos1/pos2` + `line` + `cp add` (checkpoints in vaste volgorde), `reset`, `laps`; `/fmc help` en `/kmcvalidate` kloppen.
- [ ] Kwalificatie: 180 s (`qualifying.max-seconds`), geen botsingen, de snelste ronde telt, resterende tijd in de chat op 120 / 60 / 30 / 10 s; pole-bonus 10; trage rijders starten achteraan; 5 s countdown naar de race.
- [ ] Race: ronde-detectie met `min-lap-seconds` 4 (geen sluiproutes), teleport-controle (`max-teleport-step`), vastzitten 8 s = teruggezet op de baan, 60 s na de eerste finisher voor de rest (`finish-grace-seconds`), 900 s max.
- [ ] Weer per race (`weather.*`): CLEAR / RAIN / STORM / NIGHT met extra remming bij regen en storm; `/fmc weather auto|clear|rain|storm|night`.
- [ ] Boost pads (`/fmc pad add`, of `boost.pad-material`) en item boxes (`/fmc box add`: TURBO, SHIELD, BLIND, STUN; rechtsklik in hotbar-slot 5); respawn van een box 6 s.
- [ ] Andere boten zijn pas zichtbaar binnen 10 blokken (`visibility.radius`); bootsoort `boat.type`; stap-assist en `work-on-land`.
- [ ] Punten: 320 −10 per plek (DNF 0), snelste ronde +25, pole +10, team-gemiddelde plek naar het team; baanrecord via `/kmctrack`.

**Wereldregels van deze game**
- [ ] **Blokken:** niets te breken of te plaatsen; boten rijden op ijs en land (`work-on-land`). **PvP/schade:** geen schade; boten botsen tijdens de race wel maar niet in de kwalificatie; stun/blind/schild alleen via item boxes.
- [ ] **Grens:** vastzitten 8 s of buiten de baan = terug op de baan (`/fmc reset`); teleport-misbruik krijgt geen checkpoint; weer en nacht zijn alleen visueel plus remming. **Mobs:** geen.

### Knockout Kings (`/knockout`)
`/knockout` · id `knockout_kings` · testen met `/kmctest knockout_kings`, daarna `/knockout start dry`

**Voorbereiding**
- [ ] **Setup en validatie:** `/kmcvalidate` en `/knockout validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest knockout_kings` maakt of valideert de arena in de eigen void-wereld, `/knockout start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/knockout stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**
- [ ] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [ ] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [ ] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [ ] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [ ] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [ ] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [ ] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [ ] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [ ] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [ ] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [ ] Bots slaan met de stick (`/kmcbot info` → `invulnerable=false`) ↻ eerder onkwetsbaar; teamgenoten niet.
- [ ] Knockback voelt goed, val = eliminatie voor de laatste aanvaller, farm-limiet, 3 modifiers.
- [ ] Setup `/knockout`: `world`, `pos1/pos2` + `platform`, `spawn add`, `respawn add`, `killy`; `validate` en `start [dry]`.
- [ ] Ronde-opzet: 3 rondes van 90 s, 8 s pauze; in de laatste 15 s geen respawn meer (sudden death); respawn 3 s en 3 s spawnbescherming; teamgenoten raken elkaar niet (`friendly-fire: false`).
- [ ] Knockback 1,15 / 0,42 met 8 ticks cooldown per slag; een val telt als eliminatie voor de aanvaller van de laatste 6 s, een assist krijgt zijn deel.
- [ ] Anti-farm: dezelfde speler dezelfde slachtoffer maar 1× binnen 20 s laten tellen; `tie-mode` ALL of SHARE bij meerdere rondewinnaars.
- [ ] Modifiers per ronde: NONE, POWER_KNOCKBACK (×1,6), SHRINKING_ARENA (naar 40%); test ook LOW_GRAVITY en VANISHING_PLATFORMS (platformstukken verdwijnen elke 6 s, 2 s waarschuwing) door `game.modifiers` aan te passen.
- [ ] Punten: 15 per eliminatie, 5 per assist, 20 voor wie overleeft tot de laatste 30 s, 40 voor de rondewinnaar, 15 voor een perfecte ronde, teamplaatsing.
- [ ] **KOTH-heuvel:** rond het goudblok (testarena) of `/knockout hill` (zet jezelf op het midden, `hill clear` verwijdert hem) is een heuvel met deeltjes; wie er als enige op staat krijgt `points.hill-per-second` (2) per seconde, max `points.hill-max-per-round` (60) per ronde; twee teams erop = betwist (geen punten, kleur wisselt); sidebar toont de regel; `hill.enabled: false` zet hem uit.
- [ ] **Doodscherm:** bij de laatste ronde-dood staat geen "over 10000 seconden"; met respawn uit staat "uitgeschakeld voor deze ronde" (lang `arcade.down.sub-out`).
- [ ] `/knockout chaos <modifier>` forceert die modifier de volgende ronde.

**Wereldregels van deze game**
- [ ] **Blokken:** niets te breken of te plaatsen, behalve de platformstukken die de modifier laat verdwijnen/krimpen. **PvP:** alleen met de stick (knockback, geen schade); teamgenoten niet (`friendly-fire: false`); vallen = eliminatie voor de aanvaller.
- [ ] **Grens:** `kill-y` (standaard 8 onder het platform) = uit/respawn; **Mobs:** geen; spawnbescherming 3 s voorkomt spawn-kills.

- [ ] **Knockout Kings powerups op het veld (`powerups.*`):** elke 12 s ligt er een item (suiker=snelheid, konijnenpoot=sprong, ijzeren laarzen=zwaar, blaze powder=krachtslag) op een willekeurige plek van het platform, maximaal 2 tegelijk; erover lopen pakt het op (8 s); zwaar = minder terugslag, krachtslag = harder slaan (x1.6); bij het einde van de ronde verdwijnen ze; werkt ook tijdens een krimpend platform; `powerups.enabled: false` zet het uit.

### Crafting Countdown (`/craftcountdown`)
`/craftcountdown` · id `crafting_countdown` · testen met `/kmctest crafting_countdown`, daarna `/craftcountdown start dry`

**Voorbereiding**
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.

**Spel**

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**
- [ ] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.

**Game-specifiek**
- [ ] Pile-types (het blok dat een item voorstelt is per item instelbaar met `mound-blocks:`, bijv. `COBBLESTONE: STONE`; test hoeft niet): Houthakkers, Mijn, Boerderij, Mob-buit, Markt en Schatkamer elk met eigen items, `per-take`, voorraad en herstel (standaard +16 per 15 s, Schatkamer +4); `/craftcountdown pile types|list|remove|clear`.
- [G] **Mobs zonder AI (`pile-types.mobs.mobs`)**: bij elke Mob-buit-stapel staan een spin (touw), koe (leer), creeper (buskruit), skelet (bot) en schaap (witte wol) in een kring (`mobs.ring-radius`) in plaats van blokken; ze bewegen niet, maken geen geluid, een creeper ontploft nooit en ze zijn onkwetsbaar; elke klap geeft `mobs.yield-per-hit` (2) items van die soort (met een zwaard `sword-multiplier` 2×), maximaal elke 400 ms per speler en mob; je ziet deeltjes en de mob schrikt; vol (draaglimiet) geeft een melding; na het spel zijn alle mobs weg; de nieuwe bestellingen (witte tapijten, wit bed, schilderij) zijn te maken met de wol.

**Wereldregels van deze game**
- [ ] **Blokken:** alleen de blokken van de bergen zijn te mijnen (met houweel of bijl) en groeien na ~15 s terug (niet als iemand erin staat); niets plaatsen; de crafting tables en inleverpunten kunnen niet gesloopt worden. **PvP/schade:** geen. **Mobs:** geen.
- [ ] **Recepten:** de bestelde items zijn te craften met de vanilla recepten (werkbank-item of tafel bij het inleverpunt); controleer dat **elk** besteld item echt te maken is met wat er op de bergen ligt (`/craftcountdown validate`), dat de bestelling "Grondstoffen: ..." noemt en dat het receptenboek bruikbaar is; onbedoelde recepten (bijv. het werkbank-item zelf) leveren niets op.
- [ ] **Items:** draaglimiet 160, mijn-gereedschap (Houweel/Bijl) niet te droppen; **Grens:** niemand kan buiten de arena of in de schatkamer-bergen vast komen te zitten.

- [ ] **Crafting Countdown tier 4 (bestelniveau):** vanaf 12 afgeleverde bestellingen kunnen anvil, diamanten borstplaat en smaragdblok in een bestelling staan (`orders.difficulty` + `item-pool`), vanaf 15 bestellingen 4 regels; nieuwe regels in een bestaande config handmatig toevoegen. Ook nieuw in tier 3: klok, comparator, jukebox, kruisboog, gouden wortel.

### Zone Zero (`/zonezero`)
`/zonezero` · id `zone_zero` · testen met `/kmctest zone_zero`, daarna `/zonezero start dry`

**Voorbereiding**
- [ ] **Setup en validatie:** `/kmcvalidate` en `/zonezero validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest zone_zero` maakt of valideert de arena in de eigen void-wereld, `/zonezero start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/zonezero stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**
- [ ] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [ ] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [ ] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [ ] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [ ] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [ ] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [ ] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [ ] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [ ] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [ ] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [ ] `/kmctest zone_zero`: 7 zones verspreid over de map, alle zones zijn de hele ronde open (geen wisselende zones meer).
- [ ] Een zone verover je door er als enige team 5 s te staan en hij blijft van je tot een ander team hem overneemt; twee teams erin = contested (geen punten, geen capture).
- [ ] Elke bezeten zone levert elke seconde punten (actionbar "+N punten (x zones, y/s)" om de 5 s); hoe meer zones, hoe meer elke zone waard is (bij 4 zones x1,75); alle zones tegelijk geeft +30 per uitbetaling.
- [ ] Sidebar: jouw zones en punten per seconde plus de beste andere teams; de deeltjes-rand van een zone heeft de kleur van de eigenaar (geel = neutraal, wit = contested).
- [ ] Bots slaan werkt, teamgenoten niet.
- [ ] Setup `/zonezero`: `world`, `pos1/pos2` + `zone add <id>` (minstens 2), `spawn add` (team N respawnt op spawn N), `validate`, `start [dry]`.
- [ ] Duur 300 s; verovering na 5 s als enige team (`capture-seconds`); een half-verovering zakt weg als niemand erin staat (`decay-per-second`); beloning: 20 voor een verovering, 10 voor een overname.
- [ ] Uitbetaling elke 5 s: 1 punt per zone per seconde, +25% per andere zone die je team ook heeft (`chain-bonus`), +30 als één team alle zones heeft.
- [ ] Per zone in `zone-props.<id>`: `name`, `score-multiplier` (2 = dubbel) en `speed` (potion-level) werken.
- [ ] Gevecht: respawn 5 s, 3 s spawnbescherming, geen friendly fire; kit: stenen zwaard, boog, 16 pijlen, 8 rundvlees, gouden appel, teamarmor.

**Wereldregels van deze game**
- [ ] **Blokken:** niets te breken of te plaatsen. **PvP:** wel tegen andere teams (`Combat.TEAM_PVP`), niet tegen teamgenoten; respawn 5 s op de spawn van je team, 3 s bescherming; bogen en pijlen uit de kit; geen valschade-misbruik.
- [ ] **Grens:** eruit vallen = respawn; **Mobs:** geen; zonegrenzen (deeltjes) komen overeen met de echte regio.

- [ ] **Bewegende zones (`game.rotation.enabled: true`):** met 3 van de ingestelde zones open; elke 45 s sluit er één (rode knipperende rand + chatbericht 6 s van tevoren) en gaat een gesloten zone open (groene rand); een gesloten zone verliest eigenaar en voortgang; de sidebar/bossbar telt alleen open zones; de alle-zones-bonus telt alleen de open zones; minimaal 2 zones nodig en meer zones dan `active-zones`.

### Laser Logic (`/laser`)
`/laser` · id `laser_logic` · testen met `/kmctest laser_logic`, daarna `/laser start dry`

**Voorbereiding**
- [ ] **Setup en validatie:** `/kmcvalidate` en `/laser validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest laser_logic` maakt of valideert de arena in de eigen void-wereld, `/laser start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **EXPERT-puzzels voor vier:** de laatste puzzel van de reeks (`game.progression`) is een gegenereerde EXPERT-puzzel: groot bord (17×15) met vier stralen van elk een eigen kleur, een eigen ontvanger die alleen die kleur pakt, 3 spiegels per straal, veel muren en absorbers, en de eerste spiegel van baan 2, 3 en 4 zit op slot tot de ontvanger van de baan ervoor brandt (samenwerken in volgorde); een team met minder dan `game.expert-min-team` (3) leden krijgt een HARD-puzzel; tijd 300 s, `points.expert` 220; hints werken; de puzzel is altijd oplosbaar en nooit al opgelost bij het begin.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.

**Spel**

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**

**Puntenverdeling (nieuw)**
- [ ] Puzzelpunten zijn lager (60/100/160, `points.*`) en een team kan er in één game hooguit `points.max-per-team` (1500) mee verdienen (`max-per-player` 600): speel een heel potje met snelle oplossers en controleer dat de totalen in de sidebar en de tablist daar nooit boven komen (de plaatsingspunten komen erbovenop). Zelfde limiet is voor elke arcade-game in te stellen.

**Game-specifiek**
- [ ] Setup `/laser`: `world`, `board add` (per team), `spawn add`, `validate`, `test`, `info`, `puzzle list|show <id>`, `reload`.
- [ ] Generator (`generator.enabled`; de laatste puzzel van de reeks is een EXPERT-puzzel voor vier, zie hierboven): zijn de EASY/MEDIUM-puzzels op dan maakt hij nieuwe, altijd oplosbaar en niet al opgelost; HARD komt uit de lijst.

**Wereldregels van deze game**

- [ ] **Laser Logic menger + teleporter:** puzzels `medium_mixer` (rood + blauw via de menger → paars), `medium_teleporter` (muur overbruggen) en `hard_mix_and_jump` (groen + blauw → cyaan door een teleporter); `/laser puzzle place x y mixer dir=EAST` en `... teleporter pair=a` (twee met dezelfde naam) werken in de editor; `/laser validate` meldt een teleporter zonder paar; ascii toont M en T.

### Blockball (`/blockball`) — Rocket League-stijl
`/blockball` · id `blockball` · testen met `/kmctest blockball`, daarna `/blockball start dry`

**Voorbereiding**
- [ ] **Setup en validatie:** `/kmcvalidate` en `/blockball validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest blockball` maakt of valideert de arena in de eigen void-wereld, `/blockball start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Alle teams tegen elkaar (round robin):** met 8 teams speelt elk team 7 wedstrijden, tegen elk ander team één keer (`match.round-robin: true`; elke ronde speelt een team hooguit één wedstrijd, bij een oneven aantal teams is er een bye); de sidebar en balk tonen "wave x/7" bij 4 velden; de eindstand komt uit alle wedstrijden; `false` zet het terug naar één koppeling.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/blockball stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**
- [ ] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [ ] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [ ] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [ ] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [ ] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [ ] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [ ] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [ ] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [ ] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [ ] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [ ] `/kmctest blockball`: 4 velden met doelen; wedstrijden van 4 tegen 4, heats/waves bij minder velden, "bye" bij oneven teams.
- [ ] **Eerst tot 3 doelpunten**; geen winnaar na de tijd (5 min): meeste goals, bij gelijkspel golden goal.
- [ ] Grote, levendige bal die op de grond en tegen de muren stuitert en doorrolt; kijk je omhoog bij het schoppen dan gaat hij de lucht in, kijk je omlaag dan blijft hij laag.
- [ ] Doelpunt: titel, explosie, geluid, bal terug op de middenstip; niemand kan schoppen tijdens de reset.
- [ ] Schop, geladen schot (sneak), pass, dribbelen; assist-venster; punten voor doelpunt/assist/save.
- [ ] **Keepers kiezen ipv random:** voor elke wedstrijd opent een menu met je teamgenoten; de meeste stemmen wint (gelijk of niemand = automatisch, de rotatie telt mee). De keeper krijgt de titel en vangt/gooit/rolt/slaat weg in zijn gebied.
- [ ] Setup `/blockball`: `world`, `pos1/pos2` + `field add <id>`, doel A en B, `ball <id>`, `fspawn <id> a|b`, `spawn add` (wachtplek), `validate`, `field list|remove|clear`.
- [ ] Wedstrijdinstellingen: 4 tegen 4 (`players-per-team`), aftrap 4 s, doelpunt-reset 3 s, 60 s golden goal bij gelijkspel (`match.overtime`).
- [ ] Besturing: schop (linkerklik, bereik 2,6), geladen schot (sneak vasthouden + linkerklik), pass (rechterklik), dribbelen door tegen de bal te lopen; cooldowns per actie.
- [ ] Keeper (`keeper.mode` AUTO of OFF): stemmenu 10 s voor elke wedstrijd, teams kleiner dan 2 spelers hebben geen keeper; in zijn gebied vangen (rechterklik), wegslaan (linkerklik), vasthouden 5 s, gooien of rollen.
- [ ] Natuurkunde (`physics.*`): zwaartekracht, wrijving, stuiteren tegen vloer en muren; de bal verlaat nooit het veld.
- [ ] Meerdere velden: heats worden tegelijk gespeeld, teams in de wacht staan op de wachtplek; elke wedstrijd wordt maar één keer geboekt.

**Wereldregels van deze game**
- [ ] **Blokken:** niets te breken of te plaatsen, ook de bal niet; het veld is begrensd (de bal verlaat het veld nooit). **PvP/schade:** geen; botsen met de bal is toegestaan, met teamgenoten niet vervelend.
- [ ] **Grens:** spelers kunnen niet uit het veld; tussen heats staan wachtende teams op de wachtplek; **Mobs:** geen. **Items:** niets te droppen, keeper-acties alleen in zijn gebied.

### Dungeon Draft (`/dungeon`)
`/dungeon` · id `dungeon_draft` · testen met `/kmctest dungeon_draft`, daarna `/dungeon start dry`

**Voorbereiding**
- [ ] **Setup en validatie:** `/kmcvalidate` en `/dungeon validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest dungeon_draft` maakt of valideert de arena in de eigen void-wereld, `/dungeon start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/dungeon stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**
- [ ] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [ ] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [ ] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [ ] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [ ] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [ ] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [ ] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [ ] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [ ] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [ ] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [ ] `/kmctest dungeon_draft`: 8 banen met negen kamers; draft-menu met drie opties, stemmen, timeout-fallback.
- [ ] **Gevecht: er spawnen mobs** (de wereld mag niet op peaceful blijven; het spel zet hem op normal en herstelt hem) en de kamer is klaar als alle golven dood zijn; ↻ eerder geen mobs.
- [ ] Parkour: vallen kost teamgezondheid en zet je terug bij het checkpoint; finish voor `required` spelers = klaar. ↻ werkte eerder niet: noteer wat je ziet.
- [ ] Puzzel, val, winkel (genees/extra leven), baas met telegraaf-slagen, modifiers; einde met uitslag per team en alles opgeruimd.
- [ ] Setup `/dungeon`: `world`, `lane add` (per team), `validate`, `info`, `room list|info <id>`, `reload`; elke baan heeft zijn eigen lobby (`dungeon.lobby`).
- [ ] Run: 5 kamers (`dungeon.length`), de laatste is de baas; 3 opties per draft, 20 s kiezen, stemmen met MAJORITY of LEADER, bij geen keuze `fallback` (RANDOM, EASIEST of HARDEST); 720 s totaal.
- [ ] Alle zes kamertypes werken: COMBAT (golven), PARKOUR (checkpoints + finish), TRAP (timers + schakelaars), TREASURE (kisten, sommige met vallen), PUZZLE (reeks herhalen), BOSS (telegraaf-slagen); modifiers (DOUBLE_REWARD, REDUCED_TIME, EXTRA_WAVE, HEAL) met 30% kans.
- [ ] Gezondheid: gedeelde teampool van 100 (`health.mode: SHARED`) met 1 extra leven; mobschade ×2,5; time-out 15 schade, de void 5 schade; `INDIVIDUAL` = gewone schade, doodstraf 10%.
- [ ] Winkel in het draft-menu: genezen (30 voor +30), extra leven (60); geld komt van kisten en kamers.
- [ ] Punten: kamerbeloning, +15% bij snel klaar (helft van de tijd over), 100 baas, 100 volledige run, tot 50 gezondheidsbonus.

**Wereldregels van deze game**
- [ ] **Blokken:** niets te breken of te plaatsen behalve wat een kamer bedoelt; kisten alleen openen in TREASURE-kamers, vallen en schakelaars in TRAP, nooit onbedoeld.
- [ ] **PvP:** in SHARED-modus geen speler-schade (alleen mobs en vallen kosten teamgezondheid), in INDIVIDUAL wel tegen andere teams. **Mobs:** alleen de wave-mobs van de kamer; de wereld staat op normal (niet peaceful) tijdens het spel en wordt hersteld; geen overgebleven mobs na een kamer of na stop.
- [ ] **Grens:** vallen in de void = teruggezet met `health.void-damage`; je kunt een kamer niet overslaan of door muren lopen; na een gefaalde run is alles opgeruimd.

- [ ] **Dungeon Draft 7 extra kamers:** spider_nest, lava_run, hoard, pressure, echo_hall, husk_pit en ravager (boss) staan in de config op x-offsets 140-224 van de baan; ze moeten in de wereld nog gebouwd worden (of gebruik `/kmctest dungeon_draft`, dat bouwt een vloer per kamer); `/dungeon validate` meldt geen problemen.

- [ ] **Dungeon-relics (`relics.*`):** vanaf het draftmenu na de eerste kamer staan onderin drie relics (IJzeren Hart, Dikke Huid, Tweede Adem, Gelukspenning, Zandloper, Veer, Gulzige Handen); één klik van een teamgenoot kiest er één voor het hele team (de rest wordt grijs); het effect werkt direct (teamgezondheid, extra leven) of in latere kamers (minder schade, 15% meer punten, 20% meer tijd, halve val-/voidschade, dubbele munten); een relic wordt niet twee keer aangeboden; het item linksonder toont je relics; `relics.enabled: false` zet het uit.

- [ ] **Bomberman powerups (fix):** een kratje laat vaker een powerup vallen (0,4) en na 4 kratten zonder powerup altijd één (`powerups.guarantee-after`); bomb_up en fire_up (betere bommen) zijn het meest voorkomend (`powerups.weights`); een oude config met alleen `kinds` of zonder lijst geeft nu ook powerups (voorheen geen enkele).
- [ ] **Cutscenes (fix):** tijdens een cutscene (opening, host-lore, flyovers) kun je niet meer rondvliegen: de vliegsnelheid staat op 0 zolang de camera je vasthoudt en het spectator-teleportmenu is geblokkeerd; na afloop is je vliegsnelheid terug.

### Pyro Panic (`/pyropanic`)
`/kmctest pyro_panic`, daarna `/pyropanic start dry`

- [ ] **Voorbereiding:** `/pyropanic validate` noemt per punt wat ontbreekt; `/pyropanic preview` zegt dat alle golven eerlijk zijn.
- [ ] **Waarschuwing leesbaar:** je ziet op tijd welke tegels gevaarlijk zijn en leert de patronen kennen aan de kleur, ook met veel spelers en vuurwerk.
- [ ] **Inslag is eerlijk:** de klap komt op het moment dat de tegels aflopen; op een veilige tegel gebeurt niets, op een gevaarlijke lig je eruit.
- [ ] **Krimpend dak:** na elke ronde knippert de buitenste ring en valt weg, tot 5 bij 5.
- [ ] **Speciale rondes:** gold (extra punten), memory (tegels verdwijnen eerder) en speed (kortere waarschuwing) worden aangekondigd.
- [ ] **Zonder PyroEngine:** het spel werkt nog, alleen zonder vuurwerk.
- [ ] **Einde:** laatste speler of team wint; na 210 s delen de overlevenden de winst; punten en podium kloppen.
- [ ] **Pauze, wegvallen, stoppen:** `/pause` bevriest de klok; wie wegvalt ligt eruit; `/pyropanic stop` ruimt alles op.

## 4B. Alle powerups, items, events en modifiers — elk apart

**Events forceren (admin, om niet te hoeven wachten):** `/blockparty chaos <event|random>`, `/tnttag chaos <event>`, `/tgttos chaos fog`, `/hitw chaos <id>` (ook `/hitw event <id>`), `/knockout chaos <modifier>`. Zonder naam toont elk commando de lijst; een onbekende naam geeft een melding, geen crash. (SkyWars en Formula MC hebben geen chaos-events om te forceren; Formula heeft `/fmc weather`.)

Hier staat **elke powerup, elk item, elk event en elke modifier van elke game als eigen regel**, zodat je ze één voor één kunt afvinken. Per game staan eerst de gemeenschappelijke punten (hoe ze verschijnen, oppakken, opruimen), daarna elk onderdeel. Test elk onderdeel tegen een echte of bot-speler (`/kmcbot`), ook bij de dood, `/pause` en `stop`.

### QuakeCraft
Testen met: `/qc give <naam> [gebruiken]`

**Gemeenschappelijk**

**Basis**

**Wapens**

**Controle en gadgets**
- [ ] **Hologram decoy:** 2 gebruiken, epic: een echte NPC (mannequin) met jouw skin en pantser die ~10 s (`lifetime-seconds`) in een vierkant van 3×3 rond je plek rent; vijanden verspillen schoten; de railgun pakt hem zonder kill-credit ("Het was een decoy!"); hij loopt niet in muren en is weg na tijd/klap/einde van de game.

**Nieuw: mobiliteit en controle**

**Buffs (direct bij oppakken, geen item)**
- [ ] **Cloak:** 12 s onzichtbaar; je railgun, hand-items en pantser zijn ook onzichtbaar voor de tegenstanders (geen zwevend wapen meer); Glowing (recon dart, flashbang) onthult je nog steeds; na afloop zien ze je spullen weer.

**Daaromheen**
- [ ] **Jump pads per pad:** `/qc setjumppad laag|middel|hoog|mega` en `/qc editjumppad`: elke pad heeft zijn eigen hoogte (3 / 6 / 10 / 16 blokken) en doet dat ook echt.
- [ ] **Killstreaks:** ×3 (+10 punten), ×5 (+25 en 10 s speed), ×7 (+50 "UNSTOPPABLE"), ×10 (+100); bericht aan iedereen met de punten in goud erachter, bijv. `(+10)`; reset bij je dood.
- [ ] **Revenge en headshot:** revenge-kill binnen 10 s geeft de bonus, headshot de hogere punten; de killmelding eindigt met de punten in goud, bijv. `(+12)`.

### TNT Tag
Testen met: `/tnttag addpowerup`

**Gemeenschappelijk**
- [ ] Powerups verschijnen elke 12 s op de `/tnttag addpowerup`-plekken (zonder plekken geen powerups); je houdt er één tegelijk vast (hotbar-slot 5), rechtsklik gebruikt hem; oppakken geeft titel/actiebalk en geluid.
- [ ] Na gebruik is het item weg; bij de dood, einde of `/tnttag stop` blijft er niets over (geen decoy, geen effect).

**Powerups**
- [ ] **Speed Boost:** 10 s Speed II.
- [ ] **Shield:** blokkeert de volgende TNT-overdracht aan jou (titel "SHIELD"); daarna weg.
- [ ] **Radar:** onthult de bomdragers (gloed of positie) voor een korte tijd.
- [ ] **Teleporter:** teleporteert je naar een willekeurige arena-spawn met portaal-deeltjes.
- [ ] **Freeze Bomb:** bevriest spelers in de buurt (trager/stil), jij niet.
- [ ] **Smoke Bomb:** rook in de buurt (zicht weg), tijdelijk.
- [ ] **Dash Orb:** voorwaartse duw (×1,7) met wolkdeeltjes.
- [ ] **Grapple Charge:** krachtige duw in je kijkrichting (×2,2 + omhoog), geluid van een hengel.
- [ ] **Decoy:** een mannequin met jouw skin die rondrent (binnen 3×3); verdwijnt bij een klap, na tijd en bij einde; een klap erop gaat verloren.

**Chaos-events (elke 60–90 s, `chaos.*`)**
- [ ] **Low Gravity:** 20 s Jump Boost voor iedereen.
- [ ] **Speed Frenzy:** 20 s Speed voor iedereen.
- [ ] **Darkness:** 20 s Darkness-effect.
- [ ] **Tracker Failure:** 15 s lang werkt de tracker/gloed niet.
- [ ] **Double Trouble:** meteen minstens 2 extra bommen.
- [ ] **Teleport Madness:** 15 s lang worden spelers willekeurig verplaatst.
- [ ] **Shrinking Arena:** de border knijpt tijdelijk (alleen als er een border is); komt terug.

### Block Party
Testen met: `/blockparty`

**Gemeenschappelijk**
- [ ] Chaos begint vanaf ronde 5 (`block-party.chaos.start-round`) met 22% kans per ronde (45% in de endgame); elk event toont een titel + subtitel, duurt precies één ronde en alles is daarna weer normaal (effecten, snelheid, zicht).

**Chaos-events (alle 10 apart)**
- [ ] **Low Gravity:** verminderde zwaartekracht (springen veel hoger).
- [ ] **Speed Round:** iedereen krijgt snelheid.
- [ ] **Ice Floor:** gladde vloer: sturen is moeilijker.
- [ ] **Darkness:** beperkt zicht.
- [ ] **Double Color:** twee kleuren overleven deze ronde (de vloer heeft genoeg van beide).
- [ ] **Fake Color:** de getoonde kleur is FOUT; de hint wijst de goede aan.
- [ ] **Random Teleport:** iedereen wordt herplaatst op de vloer, niemand valt erdoorheen.
- [ ] **Color Blind:** geen kleurnaam, alleen het blokje.
- [ ] **Rapid Fire:** extra korte timer.
- [ ] **Mirror:** de getoonde kleur is juist FOUT om op te staan.

**Overig**

**Powerups en admin-commando's (nieuw)**
- [ ] **Powerups (op de vloer):** elke ronde (kans en aantal in `block-party.powerups.*`) krijgen spelers een item in hun hotbar; test ze ook los met `/blockparty powerup <type>`:
- [ ] **Second Chance:** val je door de vloer, dan word je teruggezet op een veilig blok in plaats van uitgeschakeld (één keer, daarna weg); controleer de melding.
- [ ] Powerup-items kunnen niet worden weggegooid of verplaatst naar een kist en zijn weg na de game/ronde (`removePowerupItems`); spectators/geesten krijgen er geen.
- [ ] **Timer:** de rondetijd daalt per ronde met maximaal `block-party.game.timer.max-drop-per-round` (2) seconden, dus nooit meer van 10 s naar 3 s in één ronde.
- [ ] **Chaos forceren:** `/blockparty chaos <event|random>` start dat chaos-event in de volgende ronde (tabcomplete toont de 10 namen).

### Spleef
Testen met: `/spleef`
- [ ] **Meerdere lagen:** `/spleef layers 3 7` maakt van de vloer 3 lagen 7 blokken onder elkaar (snow, packed ice, blue ice uit `game.layer-materials`); je valt door een gat naar de volgende laag en bent pas eruit onder `void-y` (10 onder de onderste laag); powerups liggen op alle lagen; `/kmctest spleef_teams` bouwt zo'n arena met 3 lagen.

**Gemeenschappelijk**
- [ ] De drops (sneeuwballen en de nieuwe powerups Stamina Refill, Free Dig, Speed en Leap; `powerups.weights`) komen elke 25 s (`powerups.interval-seconds`) op een plek in de arena; alleen deelnemers pakken ze op; niets blijft liggen na de game.

**Items**
- [ ] **Sneeuwbal-drop:** 4 sneeuwballen per drop (`snowball-count`), knockback 1,5 zonder schade; sneeuwballen die blijven liggen verdwijnen bij einde; `powerups.enabled: false` zet het uit.
- [ ] **Diamanten schep:** Efficiency V (blokken breken meteen), niet te droppen of te verliezen.

### SkyWars 
Testen met: `/skywars`
- [ ] **Startblokken:** iedereen begint met een stack eikenplanken (`game.start-blocks`, `start-blocks-amount`; 0 = uit), ook in ronde 2 en 3 van de serie.

**Gemeenschappelijk**
- [ ] Dit zijn geen powerups maar speciale items uit de loot-tabellen; test elk item één keer uit een kist (`loot.*`, `loot.feast`, `loot.drop`).

**Speciale items**
- [ ] **TNT:** plaatsen tijdens PvP maakt meteen een primed TNT (geen aansteker nodig); alleen na de grace; vlak voor de start niet.
- [ ] **Ender pearl:** werkt in de arena maar niet over de border of door de void-bodem heen; geen teleport uit de arena.
- [ ] **Splash potion:** effect op spelers in de buurt, teamgenoten ook (vriendelijk vuur van potions is een test: noteer wat je ziet).
- [ ] **Golden apple:** geeft absorptie/regen zoals vanilla; telt als eten.
- [ ] **Boog en pijlen (Power):** pijlen raken en tellen als kill/assist; verdwenen pijlen komen niet terug.
- [ ] **Vishengel:** werkt als vanilla (hengel-duw), geen exploit om spelers de arena uit te trekken.
- [ ] **Gear met zeldzaamheid:** Common / Rare / Epic / Legendary in de lore (SkyWars, `loot.rarity-lore`).
- [ ] **Feast-kist en supply drops:** de Feast (één keer bij het deathmatch) en de drops (150 s, daarna elke 120 s, max 3) bevatten de beste items en verdwijnen netjes.

### Formula MC
Testen met: `/fmc`

**Gemeenschappelijk**
- [ ] Item boxes (`/fmc box add`) geven één power-up per keer (hotbar-slot 5), rechtsklik gebruikt hem; een box komt na 6 s terug (`box-respawn-seconds`); boost pads geven snelheid zonder item.

**Item boxes**
- [ ] **Turbo:** korte snelheidsboost (3 s; tot 1,1 blok/tick, of 1,3× je snelheid als je al harder ging; je gaat er nooit langzamer door).
- [ ] **Shield:** 10 s beschermd tegen blind en stun.
- [ ] **Blind:** de geraakte racer ziet 3 s bijna niets (`hit-seconds`).
- [ ] **Stun:** de geraakte racer kruipt 3 s vooruit; een schild houdt het tegen; daarna kan niemand hem 4 s raken.
- [ ] **Glijbaan (TRAP):** legt een plak slijm achter je boot; de eerste ander die eroverheen vaart wordt 1,5 s geremd; weg na 20 s.
- [ ] **Slipstream:** 1,5 s vlak achter iemand varen geeft een korte boost met windgeluid.

**Op de baan**
- [ ] **Boost pad:** `/fmc pad add` of `boost.pad-material`: 1,5 s boost, geen dubbele trigger in een tik.
- [ ] **Weer: Clear / Rain / Storm / Night:** regen en storm remmen extra (`drag` 0,006 / 0,012), nacht is visueel; `/fmc weather auto|clear|rain|storm|night` wisselt.

### Adventure Escape (effectblokken)
Testen met: `/adventure`

**Gemeenschappelijk**
- [ ] Een effectblok geeft zijn effect zodra je erop stapt (bericht + geluid), het effect eindigt op tijd (`duration`) of bij een checkpoint/terugsprong; effecten stapelen niet vreemd; het blok blijft liggen.

**Effectblokken (`effect-blocks`)**
- [ ] **Wit (speed):** Speed, 5 s.
- [ ] **Rood (jump):** Jump Boost, 4 s.
- [ ] **Lichtblauw (elytra):** elytra + 5 vuurwerkraketten, 15 s, daarna weer weg.
- [ ] **Limoen (dolfijn):** Dolphin's Grace, 10 s.
- [ ] **Cyaan (depth strider):** laarzen met Depth Strider III, 10 s; je teamlaarzen komen terug.
- [ ] **Paars (levitatie):** Levitation (omhoog zweven), daarna val je niet dood.
- [ ] **Oranje (slow fall):** Slow Falling.
- [ ] **Night vision standaard:** alle racers hebben tijdens de hele race Night Vision (`game.night-vision: true`) en raken het na de race weer kwijt; de blokken geel (haste), roze (regen) en zwart (night vision) bestaan niet meer en doen niets.

### Hole in the Wall (muren en events)
Testen met: `/hitw testwall <type> [graden]`

**Gemeenschappelijk**
- [ ] Events starten 15 s na het begin (`events.start-after-seconds`), met 10–22 s tussentijd, kiezen op gewicht en tonen titel + geluid; het tempo/de muren zijn daarna weer normaal.

**Muurtypen (`wall-types`)**
- [ ] **ARCH:** een wit kwartsgat van 3,8 met een boogvorm bovenin (het gat wordt boven 2 blokken smaller, je hoofd zit er niet in de weg).
- [V] **WIDE OPEN:** één gat van 6 blokken (makkelijk, groen).
- [ ] **NARROW:** één gat van 1,8 (zwart, iets langzamer).
- [ ] **TRIPLE:** drie gaten van 2,0 (lichtblauw).
- [ ] **COMB:** zes smalle gaten van 1,5 (paars/magenta).
- [ ] **JUMP ZONE:** één brede lage balk van 5 breed waar je overheen springt; de rest van de muur is dicht (geel/oranje terracotta).
- [ ] **CROUCH ZONE:** één brede tunnel van 4 breed waar je onderdoor sneakt; de rest is dicht (cyaan).
- [ ] **DEEP TUNNEL:** dezelfde tunnel maar 3,5 diep (deepslate), je moet langer bukken.
- [ ] **JUMP OR DUCK:** drie vakken naast elkaar: springen, open, bukken (of omgekeerd, willekeurig gespiegeld).
- [ ] **SLALOM:** smalle open vakken met pilaren ertussen (`.#.#.` of `#.#.#.#`).
- [ ] **HURDLES:** rijen lage balkjes en gaten (`LL.LL`, `L.L.L`) waar je overheen springt of doorheen loopt.
- [ ] **GAUNTLET:** springen, open, bukken, open, springen (`L.H.L`, `H.L.H`, `L.#.H`).
- [ ] **LOW & HIGH:** afwisselend laag en hoog (`LHLH`): onder de hoge en over de lage balken (goud).
- [ ] Per muur een willekeurig materiaal uit de `materials`-lijst van het type; het materiaal wisselt dus van muur tot muur.
- [ ] Nieuwe patronen (`patterns`): arches, wide_and_narrow, triples, comb, jump_zone, crouch_zone, tunnel_run, jump_or_duck, slalom, hurdle_run, gauntlet, everything, warm_up_wide (alleen de eerste 20 s), sweeping_arches (draaiende muren); test elk type los met `/hitw testwall <TYPE>` en let op dat elk gat/vak echt te halen is vanaf waar de spelers staan.
- [ ] **SPLIT:** vier gaten van 1,7.

- [X - Verban de kleur Zwart uit de muurlijst, lastig te zien] **Alle muren zijn beton:** elke muur is van `*_CONCRETE` (geen kwarts, terracotta of deepslate meer; elk type kiest per muur een willekeurige betonkleur uit zijn lijst); alles wat geen beton is wordt oranje beton.
- [ ] **Geladen sprong:** blijf ~1,2 s gebukt (`charged-jump.charge-seconds`): melding "Geladen sprong!", vonkjes; je volgende sprong gaat ongeveer een blok hoger (Jump Boost II, `charged-jump.amplifier`), het effect is na die ene sprong weg, en vervalt na 3 s (`window-seconds`) als je niet springt; uit te zetten met `charged-jump.enabled: false`.
- [ ] **CHARGE WALL:** één brede balk van 1,9 hoog: zonder geladen sprong geraakt, met geladen sprong eroverheen.
- [ ] **CHARGE OR GAP** (`.J`, `J.`, `JJ.JJ`): een gewoon gat naast een hoge balk; het gat is altijd te halen zonder lading. **CHARGE TOWER** (`J.H`, `H.J`, `L.J`): springen met lading, open, bukken.
- [X LONG & SNAKE TUNNEL moet iets breder (meer open spots)] **TUNNEL (5 diep):** een muur van 5 blokken diep met een gat dat 2 keer een kleine bocht maakt (±1,1 zijwaarts); je moet tijdens het passeren een stukje opschuiven; raak je de wand, dan duwt hij je mee. **SNAKE TUNNEL** (3 bochten, nauwer) en **LONG TUNNEL** (8 diep).
- [ ] **WIPWAP:** twee vakken naast elkaar, één om overheen te springen en één om onderdoor te bukken (`LH` of `HL`); de rest is dicht.
- [ ] **COLOUR GATES (kleurpoorten):** een muur met één poort per team in de kleur van het team (beton), links naar rechts in de volgorde waarin de teams staan; alleen jouw eigen poort laat je door, de anderen blokkeren je; elk team heeft altijd een poort; met 8 teams passen ze allemaal.
- [ ] **SLIDING GAP / SLIDING GAP FAST:** het gat schuift zijwaarts terwijl de muur dichterbij komt en blijft staan als de muur het platform bereikt (volg het gat).
- [ ] **SHRINKING GAP:** het gat begint breed en wordt kleiner tot zijn echte maat (2,4) als de muur aankomt.
- [ ] **SHUTTER / FLAP FAST:** het gat klapt dicht en open in een ritme (62% open, periode 8 of 5 blokken); op het moment dat de muur je bereikt moet het open zijn.
- [V] **STOP & GO:** de muur kruipt het laatste stuk naar het platform en rost er dan overheen.
- [V] **FALLING CEILING:** een balk die hoog begint en naar 1,6 zakt tijdens het naderen: wacht tot hij laag hangt en bukt eronder.
- [X BLOCK EXTRA DIEP] **DOUBLE WALL:** twee muren vlak achter elkaar (4 diep) met hun gaten op een andere plek; je moet tussen de twee schuiven.
- [X met glass] **FAKE HOLE:** een echt gat en een zwart betonnen "gat" dat dicht is; het zwarte stuk raakt je net als muur, en het is nooit direct naast het echte gat.
- [X muur ziet er lelijk uit, maak die mooeir] **HOURGLASS:** breed onderaan en bovenaan, smal (1,6) op lichaamshoogte.
- [ ] Nieuwe gaten en vakken: NEEDLE (1,4), GIANT GATE (9), FIVE SLOTS, WIDE PAIR, TWIN/TRIPLE TUNNELS (`H.H`, `H.H.H`), FENCE POST (`L#L`), DUCK DUCK JUMP, STEPPING STONES, LONG JUMP/CROUCH, CHECKERBOARD, HALF OPEN, PANCAKE (dun en snel), SNAIL (3 diep, traag), DEEP WALL (3 diep).
- [ ] Nieuwe patronen: wipwap_run, color_gates, tunnels, snake_tunnel, sliders, slider_rush, shrinking, shutters, stop_and_go, falling_ceiling, double_wall, fake_holes, hourglass, charge_run, jump_and_duck, big_and_small, speed_and_depth en boss_run (6 verschillende muren achter elkaar); test elk type met `/hitw testwall <TYPE>` (bewegende muren bewegen ook in de testmodus).
- [ ] **Hoge muren (10-15 blokken):** alle muren zijn nu 12 tot 15 blokken hoog (per muur willekeurig, `height` en `height-max` per type), zodat vormen echt zichtbaar zijn; HIGH reikt tot 12 en FALLING CEILING begint op 11 en zakt naar 1,6; kijk of niets er raar uitziet (gat op de verkeerde plek, zweverige stukken).
- [ ] **ARCH:** het gat heeft nu een echte ronde boog (de hoeken buiten een halve cirkel zijn dicht) in plaats van twee kleine blokjes.
- [ ] **STENCIL-muren (HEART, STAR, DIAMOND, ARROW, CROSS, CASTLE, KEYHOLE, PYRAMID):** een hoge muur met de vorm eruit gesneden en een deur onderaan waar je doorheen loopt; de vorm moet herkenbaar zijn (kijk vanaf het platform); je kunt altijd door de deur; patronen `stencils` en `stencils_hard`.
- [ ] **HALF WALL / HALF + DUCK / HALF + JUMP:** de ene helft van de muur is dicht, de andere helft is open (zonder iets, met een hoge balk om onderdoor te bukken, of met een lage balk om overheen te springen); open kant ligt altijd naast waar je kunt komen; patroon `half_walls`.
- [ ] **WINDOW:** een raam: lage drempel (spring erover) en een hoge latei; erdoorheen springen lukt, lopen niet; patroon `windows`.
- [ ] **GROWING GAP:** het gat is dicht als de muur verschijnt en groeit open terwijl hij dichterbij komt; bij aankomst is hij helemaal open; patroon `growing`.
- [X Elke 1 seconde moet ie aan of uit flicken] **MIST / FLICKER:** MIST is pas zichtbaar als hij dichtbij is (vanaf ~7 blokken van het platform), FLICKER knippert aan en uit; beide zijn de hele tijd gewoon hard (je botst er ook tegen als je hem niet ziet); patroon `see_nothing`.
- [ ] **CURTAIN:** vijf dunne plakken met ruimte ertussen en kleine bochten (een gordijn); je moet tussen de plakken door slingeren; patroon `curtains`.
- [ ] **Combinatiemuren (COMBO_*):** twee soorten muur in één: SERIES zet ze achter elkaar (bijv. LOW dan HIGH met 2 blokken ertussen), SPLIT geeft elke helft van de muur een eigen soort (bijv. laag | smal, slider | boog); COMBO_RANDOM kiest twee willekeurige soorten uit een lijst en ook zelf de modus; het echte gat is altijd bereikbaar; patronen `combos` en `combos_hard`.
- [ ] **SPINNER / BIG SPINNER (draaiende ring):** een ronde opening in een hoge muur met twee spaken die draaien terwijl de muur dichterbij komt en stilstaan als hij aankomt; je loopt door het vrije stuk van de cirkel (links of rechts van het midden, afhankelijk van waar de spaken eindigen); de opening wordt onderaan door de vloer afgesneden; patroon `spinners`.
- [ ] **PLATE (tikmuur met plaat):** een muur met een smalle spleet (1,4) en een rode plaat op het platform; zodra iemand op de plaat staat wordt hij groen, klinkt een belletje en gaat de spleet open tot een brede poort (4,6) voor iedereen; de plaat ligt niet in de baan van het gat; zonder iemand op de plaat blijft het een spleet; patroon `plates`.
- [ ] **Power-up orbs:** elke 14 s (eerste na 8 s, max 2 tegelijk, 12 s zichtbaar) verschijnt een gloeiende orb op het platform; aanraken geeft SNELHEID (Speed II 6 s), HOGE SPRONG (Jump Boost 8 s) of SLOW-MOTION (de muren gaan 4 s op 55% voor iedereen, met een melding aan de anderen); orbs verdwijnen aan het eind van de ronde (`orbs.*`, `orbs.enabled: false` zet ze uit).

**Events (`events.list`)**

### Knockout Kings (modifiers)
Testen met: `/knockout`
- [ ] **Verhuizende heuvel:** met `hill.move-seconds: 20` springt de heuvel elke 20 s naar een willekeurige plek op het (krimpende) platform, met een actionbar-melding en geluid; de punten lopen op de nieuwe plek door; 0 = blijft in het midden; per ronde begint hij weer op de beginplek.

**Gemeenschappelijk**
- [ ] Elke ronde één modifier uit `game.modifiers` (standaard NONE, POWER_KNOCKBACK, SHRINKING_ARENA); zet de overige in de config om ze te testen.

**Modifiers**
- [ ] **None:** gewone ronde.
- [ ] **Low Gravity:** verminderde zwaartekracht; terug naar normaal na de ronde.
- [ ] **Vanishing Platforms:** stukken (3×3) verdwijnen elke 6 s met 2 s waarschuwing en komen terug.

### Dungeon Draft (kamers, modifiers, winkel)
Testen met: `/dungeon`

**Gemeenschappelijk**
- [ ] Na elke kamer stemt het team over de volgende (3 opties); de optie toont beloning, risico en eventuele modifier; de run eindigt na 5 kamers of bij falen.

**Kamertypes**
- [ ] **Combat:** golven mobs; klaar als alle golven dood zijn; mobs spawnen (de wereld staat niet op peaceful).
- [ ] **Parkour:** checkpoints + finish voor `required` spelers; vallen kost teamgezondheid en zet je terug.
- [ ] **Trap:** timers en schakelaars; de hazards doen schade volgens `health.*`.
- [ ] **Treasure:** kisten (sommige met vallen); beloning telt mee.
- [ ] **Puzzle:** herhaal de reeks; goed = klaar, fout werkt zoals de kamer zegt.
- [ ] **Boss:** telegraaf-slagen; boss-bonus 100 bij winst.

**Modifiers (30% kans)**
- [ ] **Double Reward:** dubbele beloning voor die kamer.
- [ ] **Reduced Time:** kortere tijd voor die kamer.
- [ ] **Extra Wave:** een extra golf in een gevechtskamer.
- [ ] **Heal:** het team wordt een stukje genezen.

**Winkel en gezondheid**
- [ ] **Genezen:** kost 30, geeft +30 teamgezondheid; te weinig geld = melding.
- [ ] **Extra leven:** kost 60, +1 leven voor het team.
- [ ] **Gedeelde gezondheid:** 100 punten teampool, mobschade ×2,5, 15 bij time-out, 5 bij een val; 1 revive daarna faalt de run.

### Overige games (kleine items, events en hulpmiddelen)

**TGTTOS**
- [ ] **Fog of War:** kans 15% per map (`fog-of-war-chance`): korte Blindness voor wie nog racet; zet de kans op 1.0 om hem te zien.
- [ ] **Rubber-banding Speed II:** degene die het verst van de finish is krijgt kort Speed II (alleen bij 3+ racers, geen vaste voordeel).
- [ ] **Medailles en aftelling:** eerste finishers krijgen medailles; na 50% klaar start de 2 minuten (`finish-countdown-seconds`).

**Skybound Sprint**
- [ ] **Launch pad:** schiet je in de kijkrichting van de pad (cooldown, rook en geluid).
- [ ] **Veer (hotbar 9):** terug naar je checkpoint met 3 s straf en een wachttijd.
- [ ] **Shortcut en bonuszone:** elk eenmalig 10 punten.


**Zone Zero**
- [ ] **Zone-snelheid:** `zone-props.<id>.speed` geeft de potion-level in die zone; `score-multiplier` 2 geeft dubbele punten.

**Laser Logic**

**Blockball**
- [ ] **Keeper-acties:** vangen (rechterklik), wegslaan (linkerklik), vasthouden 5 s, gooien en rollen; alleen in zijn gebied.
- [ ] **Schot, pass en dribbel:** geladen schot (sneak), pass (rechterklik), dribbelen.

**Crafting Countdown**

**Spleef en QuakeCraft zie hierboven; Bingo en Speed Build**
- [ ] **Bingo starter-kit:** 64 gekookt rundvlees bij de start (`game.starter-kit`).
- [ ] **Speed Build knoppen:** groen (klaar, toont %), rood (opnieuw), goud (einde).

### Bomberman
`/bomberman` (`/bomb`) · id `bomberman` · testen met `/kmctest bomberman`, daarna `/bomberman start dry`

**Voorbereiding**
- [ ] **Setup en validatie:** `/bomberman world`, `pos1` + `pos2` op de hoeken van de vloerlaag (een blok boven de vloer) en `/bomberman grid`; `/kmcvalidate` en `/bomberman validate` zeggen "klaar"; zonder veld of met een veld kleiner dan 7x7 een duidelijke melding, geen crash; even groottes worden oneven gemaakt.
- [ ] **Testarena en dry-run:** `/kmctest bomberman` bouwt een veld van 21x17 met een muur eromheen; `/bomberman start dry` speelt zonder punten te boeken.
- [ ] **Weinig en veel spelers:** met 2 spelers en met 32 spelers + bots (`/kmcbot add 8`): iedereen start op een eigen cel (hoeken en randen eerst), de startcellen hebben geen kratten in de buurt, geen lag bij het bouwen van het veld.

**Spel**
- [ ] **Veld:** pilaren (onverwoestbaar) op elke oneven x en oneven z, 2 blokken hoog; kratten (`game.crate-chance`) 2 blokken hoog zodat niemand eroverheen springt; je kunt niet door ze heen lopen; na het spel is het hele veld weer leeg.
- [ ] **Bommen:** rechtsklik met het vuurbolletje legt een bom op je cel (geen vuur, geen blok), met rook en een knipperende lont; `game.start-bombs` tegelijk, daarna de melding "al je bommen liggen al"; niet twee op dezelfde cel; ontploft na `game.fuse-ticks`.
- [ ] **Explosie:** een kruis met bereik `range`; pilaren stoppen de vlammen, een krat stopt ze en gaat kapot; de vlammen blijven `game.flame-ticks` staan; een bom in de vlammen van een andere ontploft meteen (kettingreactie).
- [ ] **Doodgaan:** wie in een vlam staat is eruit (geest, melding met de naam van de bom-eigenaar, plaatsnummer); `game.team-kill: false` laat vlammen je eigen team ongemoeid; een kill van een tegenstander geeft `points.kill`.
- [ ] **Powerups:** een kapot krat laat met kans `powerups.chance` een gloeiende powerup achter: extra bom, groter bereik (max `game.max-range`) of snelheid; oppakken door erop te lopen met een melding in de actionbar; vlammen vernietigen een powerup die erin ligt.
- [ ] **Einde en punten:** het spel eindigt als er een team over is, als er maar één speler staat, of na `game.duration-seconds`; plaatsing (320, 310, ...), `points.survivor` voor wie nog staat, `points.crate` per krat (max 40) en teamplaatsing; de uitslag in de chat toont per speler opgeblazen en kratten.
- [ ] **Opruimen:** na het einde, na `/bomberman stop` en na `/kmcgame forceskip`: geen bom-, powerup- of krat-entities en geen blokken meer in het veld.

## 5. Lobby, data, platform, stream

- [ ] **Verwijderd:** `/kmcpowerrank` (power rankings), `/clip` (clip-markers) en `/kmcapi` bestaan niet meer (onbekend commando, geen vermelding in `/help` of `/tutorial`); acht games bestaan niet meer (Survival Games, Mob Mayhem, Elytra Endrium, Floor Is Falling, Maze Protocol, Dodgebolt, Rising Inferno, Crown Control): hun commando's zijn onbekend, `/kmctest <id>` herkent ze niet, ze staan niet in de stemming, `/kmcstats` of de tutorial.
- [ ] **Geen aparte finale meer:** na de laatste game volgt direct de slotceremonie en wint het team met de meeste punten; `/kmcauto finale` is onbekend, het start-menu en `/kmcdirector` hebben geen finale-knop, `/kmcauto time` telt geen finale mee en `/kmcvalidate` noemt haar niet.

- [ ] **Rank-NPC's voor teams:** `/kmcnpc rank team set 1…8` zet een mannequin in teamkleur (leren pak) met de skin van de beste speler van het team op plek 1…8, met naam, punten en aantal spelers; live bijgewerkt; `team remove <n>`; `rank remove here/all` ruimt ze ook op. Geen enkele rank-NPC of de host is te beschadigen, ook niet in creative.
- [ ] **Cutscene vanuit een andere wereld:** laat een speler vanuit een andere wereld (of zonder chunks) de `/kmcauto start`-cutscene krijgen: hij blijft aan de camera vast en kan niet rondvliegen.

- [ ] Hall of Fame-NPC (`/kmclobbynpc spawn hof`): top 3, ranks 4-10, team-banners, "Records aller tijden".
- [ ] Easter eggs ("Easter Egg Hunter" staat als advancement), `/tutorial`.
- [ ] Geest: `/kmcspec` (kompas-menu: teleporteren naar levende spelers), volgen (je zweeft achter je doelwit), kill-cam (even meekijken met de killer, daarna weer geest); na de game is iedereen weer een gewone speler (zichtbaar, geen vlucht).
- [ ] Statistieken: `/kmcstats`, `/kmcprofile`, `/kmclb`, `/kmcmvp`, `/kmcmomentum`, `/kmchof`, `/kmcmedals`.
- [ ] `/kmcaudit` (teleports), `/kmccamera` (routes opnemen), `/gg`.
- [ ] Story/lore-klikverhaaltjes via de host (herkomst, kampioenschap, trofee, teams, rivaliteiten, seizoenen, finales).

## 6. Randgevallen

- [ ] Speler disconnect en rejoin tijdens een game, in de lobby en tijdens de ceremonie.
- [ ] `/pause` midden in elke game: klok, potion-effecten, mobs en timers; `/resume` zet alles weer in gang.
- [ ] `/kmcauto stop` en `/kmcgame forceskip` tijdens de lore, de showcase, een game en het eindscherm: geen blijvende entities, camera's, effecten, bossbars of spectators.
- [ ] Zware server: 32 spelers + bots, geen lag in tablist, sidebar, host en camera (haperen? noteer bij welk shot).
- [ ] Reload/herstart midden in een sessie: de host komt terug als IDLE, niets praat uit zichzelf.
- [ ] Te weinig spelers of teams voor een game (bijv. één speler): de game wordt netjes overgeslagen of weigert te starten, nooit een crash.
- [ ] Rerun/snapshot na een crash: punten worden niet dubbel geboekt.

## Nog niet gebouwd (geen fout, niet melden)

- Opnieuw joinen na een disconnect in de arcade-games.
- Achievements voor de arcade-games en de vier nieuwe games.
- Potion-effecten lopen door tijdens `/pause`.
- Assist-punten alleen in SkyWars; race-gap-indicator alleen in TGTTOS.
- Titels in games zijn niet aan de GUI-schaal aangepast.
- Dungeon Draft: eigen mob-AI voor de baas.
- Vote-modifiers (veto, boost, spoiler, lock), custom spectator-modus, gesproken host.

## Een fout melden

Eén regel per fout, dan los ik alles in één ronde op:

