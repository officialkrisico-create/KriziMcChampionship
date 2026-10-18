# TESTEN — alles wat getest moet worden voor een hoofdevent

Dit is de volledige lijst voor een echt event: elk systeem en elke game, ook wat eerder al een keer werkte. Loop hem van
boven naar beneden door, het liefst op een testserver met `/kmcbot add 8` (fake spelers) en `/kmctest <gameId>`.

**Afvinken:** `[V]` = werkt, `[X]` = werkt niet (zet er kort bij wat je ziet), `[?]` = twijfel of niet kunnen testen.
Bij een `[X]` of `[?]` zoek ik uit wat er misgaat; een regel mag een opmerking hebben achter het vinkje.

| Blok | Wat | Tijd |
|---|---|---|
| 0 | Bouwen, deployen, opstarten | 15 min |
| 1 | Beheer: validatie, checklist, teams, menu's, bots | 30 min |
| 2 | Host, lore, teamshowcase, podium, awards | 40 min |
| 3 | Toernooiverloop van start tot einde | 45 min |
| 4 | Alle games (27), een voor een | 4-6 uur |
| 5 | Lobby, data, platform, stream | 30 min |
| 6 | Randgevallen: pauze, stoppen, uitval, veel spelers | 30 min |

> Een **ronde** is `automation.games-per-round` games (standaard 1). "1/8 na één game" is dus geen fout.

---

## 0. Bouwen, deployen, opstarten

- [V] `mvn test` → alle tests groen.
- [V] `.\deploy.ps1 -Plugins "<server>\plugins"` → alleen jars zonder `original-`; `kmc-storage` zit er **niet** bij.
- [V] 32 jars: KMCCore, kmc-core (KMC Core V2), kmc-game-api, kmc-stats, kmc-tournament-engine en alle games (LuckyBlock en TheBridge zijn weg).
- [V] WorldEdit staat in `plugins/` (nodig voor Mob Mayhem, Speed Build, schematics).
- [V] Server herstarten (niet `/reload`) → console zonder rode regels, elke plugin meldt "enabled".
- [V] Heb je een eigen `plugins/KMCCore/host.yml`: het oude `kmc-lore`-blok verwijderd (of het bestand) en `/kmchost reload` gedaan.
- [V] `plugins/KMCCore/config.yml` bevat `automation.games-per-round: 1` (een oude server houdt zijn oude waarde).
- [V] Console toont `[Cinematic]`/`[LiveApi]`-regels zonder fouten.

## 1. Beheer

- [ ] **Arena-systeem** (nieuw): zie sectie 1.4 hieronder. `/kmctest <game>` bouwt alleen nog een testarena als de game geen arena heeft; `/kmctest <game> rebuild` bouwt altijd een nieuwe (een eigen arena vraagt `confirm`).

### 1.1 Validatie en checklist
- [V] `/kmcvalidate` toont per game "geconfigureerd" of wat er mist.
- [V] `/kmcvalidate config` toont per bestand "OK" of afwijkingen; `arena.*` / `course.*` / `director` zijn **geen** "onbekende sleutel" meer; een bewuste typefout (`prestart-secnds`) → "bedoelde je 'prestart-seconds'?".
- [V] `/kmcchecklist` opent het menu met de standaard-voorbereidingen; klik vinkt af en het blijft bewaard na een herstart.
- [V] `/kmcchecklist add <tekst>`, `remove <nr>`, `toggle <nr>`, `reset`, `defaults`, `list` werken.
- [V] Config-doctor/validatie in het Validation Center (`/kmcauto` → Event-checklist).

### 1.2 Teams en spelers
- [V] `/kmcteam` aanmaken, spelers toevoegen/verwijderen, teamgrootte (`teams.max-players-per-team`) wordt gehandhaafd.
- [V] `/kmcteam add <naam> <team>` voor iemand die nog nooit online was: Mojang-opzoeking, echte UUID.
- [V] `/kmcrandomteams` verdeelt iedereen eerlijk; `/teamprofile` toont alle 8 teams.
- [V] Teamkleuren, armor en emblemen (`/kmcemblem`) kloppen overal (tablist, chat, sidebar).
- [V] `/kmcbot add 8`, `/kmcbot info`: `invulnerable=false`; staat er `true`, plak de hele regel (hij noemt de "load"-leden van de server). `/kmcbot remove` ruimt op.

### 1.3 Menu's
- [V] `/kmcauto` → setup-menu: aantal games, rondes, pauzes, finale, ready-check, verrassingsgames (0-3), per game aan/uit.
- [V] Presets: er zijn geen standaard-presets; "Maak een preset" slaat je instellingen op, kiezen past ze toe, `/kmcauto preset delete <naam>` verwijdert.
- [V] `/kmcdirector`: pauze, rerun, finale, dry-run, tijdschatting.
- [V] Taalmenu bij de eerste join; na een keuze sluit het menu meteen; `/kmclanguage` werkt.
- [V] Tablist (MCC-stijl, teamnamen gecentreerd en vet, `➤` voor je team), sidebar "Top Teams", `/kmchud test` (15 s).


### 1.4 Arena-systeem (`/kmcarena`, `/kmctest`, void-werelden)
- [ ] Een bestaande game-arena (bv. `/sg` was al ingesteld) staat na het opstarten in `/kmcarena list` onder die game, zonder iets opnieuw in te stellen; de console meldt "[Arena] registered".
- [ ] Wijzig een spawn met het eigen commando van een game (bv. `/sg addspawn`): binnen een paar seconden toont `/kmcarena info sg` het nieuwe aantal spawns en een nieuwe "bijgewerkt"-tijd; `plugins/KMCCore/arenas/survival_games/main/config.yml` bevat de wijziging, `config.prev.yml` de vorige.
- [ ] Twee games hebben aparte arena's en aparte werelden: `/kmctest sg` en `/kmctest tgttos` (op een server zonder arena's) maken `kmc_survival_games` en `kmc_tgttos`; `/kmcarena world sg` en `world tgttos` tonen elk hun eigen wereld; de ene arena raakt de andere niet.
- [ ] Hergebruik: `/kmcarena world sg create` of nogmaals `/kmctest sg` maakt geen tweede wereld; na een herstart staat de wereld er nog en is hij geladen (`/kmcarena world sg`).
- [ ] `/kmctest sg` met een eigen (handgebouwde) arena bouwt niets maar valideert hem en teleporteert je erheen; `/kmctest sg rebuild` vraagt `confirm` en bewaart eerst een backup in `arenas/survival_games/main/backups`.
- [ ] Zonder arena en zonder testarena-ondersteuning meldt `/kmctest <game>` duidelijk wat er ontbreekt; `/kmcarena validate <game>` noemt per punt wat mist (wereld, spawns, grenzen, eigen game-validatie).
- [ ] Een ontbrekende of verwijderde wereld geeft bij `/kmcarena validate` en bij een start een duidelijke foutmelding (geen crash); een kapotte `registry.yml` wordt hernoemd naar `registry.corrupt-...yml` en opnieuw opgebouwd uit de game-configs.
- [ ] Meerdere arena's: `/kmcarena create sg tweede` maakt `kmc_survival_games_tweede`; `/kmcarena use sg tweede` bewaart de huidige arena en laadt het (lege) profiel; terug met `use sg main`: de oorspronkelijke instellingen staan er weer. Een test breken (`/kmcauto stop`) verliest niets.
- [ ] Blokken: `pos1`/`pos2` + `bounds sg set`, `save sg`, bouw iets stuk, `load sg` vraagt `confirm` bij afwijkende blokken en zet de arena daarna terug; ontbrekende blokken worden zonder `confirm` aangevuld. `autorestore sg on` herstelt vóór elke start.
- [ ] `/kmcarena download sg`: een zip in `plugins/KMCCore/arenas/_exports/survival_games/` (mapje per game) en een klikbare link in de chat; de link opent een download van precies dat bestand, werkt na 10 minuten of na 3 keer niet meer (404), en de webserver stopt daarna (console: "download server stopped"). Zonder open poort: het bestand staat wel in de map en de melding legt uit wat te doen (`arena-download.public-host`/poort 8766).
- [ ] `/kmcarena download lobby`: bevat de lobby-instellingen, de blokken rond de lobby (straal `arena-snapshots.lobby-radius`) en podium.yml, presenter.yml, rank-npcs.yml en npcs.yml; `/kmcarena info lobby` en `validate lobby` werken.
- [ ] **Drop-in naar een andere server**: kopieer een zip uit `arenas/_exports/<game>/` naar `arenas/_imports/` van een server waar die game nog GEEN arena heeft en start (of `/kmcarena import`): de arena staat in `/kmcarena list`, is actief, de wereld `kmc_<game>` is aangemaakt, de blokken staan erin, de zip staat in `_imports/_done/`, en `/kmcarena validate <game>` is groen. Heeft de game al een arena: die blijft, de import komt erbij als extra arena met de melding hoe je hem activeert. Een zip voor een game die niet geïnstalleerd is, blijft in `_imports/` staan met een duidelijke melding. `arena-import.auto: false` slaat het opstarten over.
- [ ] `/kmcarena import <bestand.zip>` (zip in `arenas/_imports/`): komt binnen als NIEUWE arena (nooit over een bestaande, ook niet met een bestaande naam); een kapot of vreemd zip (pad-trucs, te groot) wordt geweigerd; daarna `use ... confirm` en `load` als aparte stappen.
- [ ] `/kmcarena tp sg` brengt je naar de arena (of het veilige platform van de void-wereld); de oude subcommando's `setorigin`, `setteamspawn`, `addsolospawn`, `status`, `paste`, `reset` werken nog.

## 2. Host, lore, teamshowcase, podium, awards

### 2.1 De host zelf
- [V] `/kmchost setspawn` plaatst hem; hij praat **niet** voor `/kmcauto start`; `/kmchost info` toont `IDLE`.
- [V] Rechtsklik vóór de start: menu met alleen "Wat is KMC?", "Hoe werkt het toernooi?" en "Lore"; tekst alleen voor jou.
- [V] `/kmchost test` toont een paar regels boven zijn hoofd (alleen voor jou); lange zinnen splitsen aan het einde van een zin, nooit midden in een zin.
- [V] Hij is onkwetsbaar: een vuist in creative, `/kill` en vallen doen niets; verdwijnt hij toch, dan staat hij binnen 10 s terug.
- [V] Hij loopt niet van het platform of door muren en staat aan het eind weer op zijn plek.
- [V] Bubbel: hoogte goed (`host.npc.dialogue-height`), leesbaar op afstand, met 32 spelers geen lag.
- [V] Skin: `/kmchost skin <naam>` en de rank-NPC's dragen de skin van de speler op die plek (1e, 5e, ...), ook offline spelers.

### 2.2 Alles met de host testen (zonder toernooi)
Deze commando's draaien dezelfde flow als `/kmcauto` en het einde van het toernooi (camera, host, podium, titels, vuurwerk), met
testdata waar echte data ontbreekt. Ze weigeren als er een echte sessie of eindceremonie loopt. `/kmchost skip` stopt een testrun.
- [V] `/kmchost lore` (verhaal: neergestort op een eiland, stoelen = teamgrootte, camera + lopende host + hartslag).
- [V] `/kmchost opening`, `rules`, `overview`, `lineup`: één stap van de openingspresentatie, met de bossbar, de titel en de chatblokken van de echte stap, en de host als cutscene (shots, gebaren, effecten).
- [V] `/kmchost teams`: de echte teamshowcase (flyover, teams op het podium) met de host erachter; de teamintro's per team.
- [V] `/kmchost results`, `standings`: de host springt/wuift, de camera blijft uit (je ziet het scoreverslag nog).
- [V] `/kmchost finale`: de finale-aankondiging (donder, orbit-shot).
- [V] `/kmchost podium`: de hele winnaarsceremonie: intro, derde, tweede, kampioenen, MVP, records, afsluiter, als één host-show met doorlopende camera. Spelers op het podium houden hun eigen beeld.
- [V] `/kmchost second` / `champion` / `mvp`: dezelfde ceremonie vanaf die plek (`third` is de hele ceremonie).
- [V] `/kmchost awards`: de hele awards-show met de online spelers als winnaars (teamgenoot, clutch, kills, team-prijs, MVP): per prijs opbouw, onthulling met chatkaart/titel/vuurwerk, andere camera per prijs, MVP met aftelling.
- [V] `/kmcauto start` tijdens een testrun stopt de testrun en begint de echte sessie.
- [V] `/kmchost intro <game>` toont de volledige introductie (lore, regels, besturing, punten, speelduur) van een game.
- [V] `/kmchost dialogue <id>`, `announce <tekst>`, `enable`/`disable`, `reload` (meldt waarschuwingen in host.yml).

### 2.3 Lore en opening (`/kmcauto start`)
- [V] De lore speelt eerst: titel NEERGESTORT, fly-over, lopende en springende host, hartslag, bliksem bij "HET TOERNOOI BEGINT!".
- [V] Zet de teamgrootte op 3: "drie stoelen"; een regel met `{editions}`/`{last_champion}` valt weg zonder edities.
- [V] Daarna direct de teamshowcase, dan opening, spelregels, rondes & punten en de game-lineup (kaarten zonder ondertitel, juiste aantallen).
- [V] Taalbericht na de lore: nette kaart, twee klikbare regels, geen actionbar eroverheen.
- [V] `/kmcauto skip` slaat lore/opening over en gaat naar de tussenpauze; `/kmcauto stop` ruimt alles op (geen camera die blijft hangen).
- [V] Een tweede `/kmcauto start` tijdens de sessie doet niets extra.
- [V] De afteltijd naar het stemmen begint pas als de host is uitgesproken.

### 2.4 Teamshowcase en podium
- [ ] `/kmcpodium set` bouwt een stage (29 breed, 9 diep, zwart steen met lichtjes langs de rand) met een gouden (midden), ijzeren (links) en koperen (rechts) plek; je wordt erop gezet; `/kmcpodium test` zet je op plek 1. Een oude podium-opstelling (kolommen) breek je zelf af.
- [ ] Showcase: flyover over de stage, daarna elk team samen op de gouden plek (kijkt naar de camera), de host staat in het midden erachter, teams worden niet dubbel genoemd.
- [ ] Teams > 9 spelers vallen terug op een rij; zonder podium werkt de oude opstelling.
- [ ] Na de showcase staat iedereen weer waar hij stond.

### 2.5 Uitslag en awards
- [ ] Finale-aankondiging komt ná de leaderboard-animatie; 3e, 2e en kampioen staan echt op het podium op het moment dat de host ze noemt; de rest kijkt via de camera van de host.
- [ ] Slotceremonie toont de echte winnaar, MVP en records.
- [ ] Awards (echt): de host-show met camera per prijs, onthulling precies als de host de naam noemt, vuurwerk boven het podium, echte data. Zonder host of podium valt het terug op de oude timer-ceremonie.
- [V] Fan Favorite-GUI past voor 32+ spelers; credits, feedback en reset lopen netjes door.
- [ ] Na het einde staat de host weer op zijn eigen plek (`/kmchost info`).

## 3. Toernooiverloop

- [V] Start → (lore) → showcase → opening → eerste tussenpauze → stemmen (`/kmcvote`) → pre-start → game.
- [V] Verrassingsgames: aantal in het menu, willekeurig gekozen, `???` bij het stemmen en in de lineup, onthuld bij de beurt; de uitleg verschijnt na de onthulling.
- [ ] Pre-start: host noemt game, doel en sluit af; de uitlegkaart in de chat toont doel, "zo werkt het" en punten (ook Laser Logic).
- [ ] Na een game: score-uitsplitsing → GG-knop → leaderboard-animatie → pas dan "Halverwege" en "Tussenpauze" met timer.
- [ ] "Jouw game": `Je werd #X/32 | je team werd #Y/8` met echte aantallen; tab-punten = sidebar-punten = uitsplitsing (inclusief multiplier).
- [ ] Multipliers per ronde kloppen; Golden Hour verschijnt maar één keer en pas bij de eerste echte game van die ronde.
- [ ] Halverwege-pauze, ready-check (`/kmcready`), pauze (`/pause`, `/resume`, `/pause now`), rerun, dry-run zonder punten.
- [ ] Finale (Dodgebolt, top 2, best-of-3), daarna het eindscherm.
- [ ] Een uitgeschakelde of overgeslagen game wordt netjes vervangen (`pickNextReadyGame`).
- [ ] `/event simulate 3 16` draait de echte pipeline: teams én persoonlijke punten, daarna reset (alleen op een testserver!).
- [ ] Team-bonuspunten (TGTTOS, Formula, Adventure Escape) gaan naar het team en staan niet bij de persoonlijke punten.
- [ ] Achievements: tab per categorie (L), toasts, vanilla-advancements verborgen, `/kmcachievements`.
- [ ] Scoreboard/ledger: `ledger.csv` klopt met de tablist; `/kmcseason` en edities in het archief.

## 4. Games

Per game: `/kmctest <gameId>` (testarena + config in één keer) of de eigen setup, dan `/<cmd> start [dry]`. Voor alle games:
sidebar in dezelfde stijl (game-regels, dan "Jouw Team" met teampunten en jouw punten), uitleg-kaart voor de start,
plek bij uitschakeling `(36)`, `(35)`, … waar je kunt afvallen, `/pause` stopt de klok, `/<cmd> stop` ruimt alles op.

### Block Party
- [V] Setup: `/blockparty pos1/pos2/spectator/voidy/status` → "klaar ✓"; niet-teamspelers worden niet meegenomen.
- [V] Zelfde kleur nooit twee rondes achter elkaar; de doelkleur heeft altijd genoeg blokken; ronde 1 gebruikt alleen geel/wit/grijs/zwart (of `presetfloor`).
- [V] Doelkleur via titel + bossbar + actionbar + chat; kleurblok in slot 5 en vast; "VERDWIJN!" op 0.
- [ ] Vanaf ronde 5 chaos-events (Mirror, Double, Fake, Colour-Blind, Rapid-Fire); "⚡ CLUTCH SAVE" in de laatste seconde.
- [V] Niemand valt door de void in countdown/grace; vloer geverfd bij de landing en na de game gereset.
- [V] Uitschakeling toont de plek in de chat; punten 1e ≈ 250 + 10 per ronde en de uitlegkaart noemt hetzelfde.

### TGTTOS
- [ ] Setup via `/kmcsetup`, minstens 1 map; start met ≥4 spelers → "5 maps".
- [ ] Iedereen start naast elkaar op de eerste map (ook bij meer spelers dan startpunten). ↻ Wat bedoelde je met "met alle spelers tegelijk"? Noteer wat je ziet.
- [ ] Eerste finishers krijgen medailles; KMC-punten pas aan het einde; 50% klaar → aftelling van 2 minuten; DNF zonder punten.
- [ ] Fog of War (15%), Speed II voor de voorlaatste, bossbar met de leider, actionbar "KOPLOPER" of "-Xm".
- [ ] Einduitslag top-5, team-finishbonus naar het team, terug naar de lobby.

### TNT Tag
- [ ] Setup via `/kmcsetup`; bom doorgeven door te raken; nieuwe game start met volle border.
- [ ] Chaos-events: Low Gravity, Speed Frenzy, Darkness, Tracker Failure, Teleport Madness, Shrinking Arena; **Double Trouble geeft meteen minstens 2 extra bommen**.
- [ ] Powerups; de **decoy** rent binnen een vierkant van 3×3 rond en laat een klap verloren gaan.
- [ ] Final Showdown (2 spelers) neemt het krimpen over; uitschakeling toont de plek `(n)`.

### Survival Games
- [ ] Kisten vol loot, supply drops (lichtstraal + kist), "🍗 THE FEAST" één keer; kisten openen pas als het spel begint.
- [ ] Deathmatch aan het eind; assist-punten; uitschakeling toont de plek `(n)`.

### SkyWars
- [ ] Eilanden per team, kisten pas open na de start, void-kills; assist-punten; deathmatch; plek bij uitschakeling.

### Spleef
- [ ] Vloer breken geeft punten, vallen = eruit met plek `(n)`; laatste overlevende wint; arena wordt hersteld.

### QuakeCraft
- [V] Railgun, powerups, hologram-decoy (de railgun pakt hem, geen kill), respawn met bescherming, automatische overtime bij gelijkspel.
- [ ] **Nacht**: tijdens de match is het het donkerste van de nacht (tijd 18000, blijft staan); na de game staat de wereldtijd weer zoals hij was. `game.fixed-time: -1` laat de tijd met rust.
- [ ] **Jumppads per pad**: `/qc setjumppad laag|middel|hoog|mega` (of een getal, optioneel + forward) zet een pad met eigen hoogte; `/qc editjumppad <hoogte|preset>` past de pad waar je op staat aan; `/qc jumppadpresets` en `/qc listjumppads` tonen de hoogtes. Mix een pad van 3 en een van 10 en kijk of ze echt zo hoog gaan (de hoogte is nu de echte piek, dus bestaande pads blijven zoals ze waren).
- [ ] **Mimic Device is weg** (niet meer te vinden, `/qc give mimic_device` kent hem niet).
- [ ] **Nieuwe wapens** (`/qc give <naam>`): `blink` (teleporteert vooruit, stopt voor een muur, nooit in een blok), `switcheroo` (richt op een vijand, jullie wisselen van plek, teamgenoten niet), `gravity_well` (zwart gat waar je kijkt, trekt vijanden ~4 s naar het midden, jou en teamgenoten niet). Een misser kost geen gebruik.
- [ ] **Nieuwe buffs** (pak ze op, ze staan ook in `/qc give`): `shield` (vangt één treffer op: geen kill, "Je shield ving de treffer op!"), `double_points` (kills 20 s dubbel), `high_jump`, `cloak` (onzichtbaar, gloeien onthult je), `rapid_fire` (alle cooldowns half). Alle buffs eindigen bij je dood. Kansen staan in `powerup-spawning.weights`.

### Bingo
- [ ] `/kmctest bingo_teams` maakt zelf een template-wereld (`bingo_test_template`, een gegenereerde survivalwereld; de eerste keer duurt even) en zet die + de spawn in de config; daarna start Bingo zonder "template ontbreekt" (`/kmcvalidate`). De wereld wordt per match gekopieerd en daarna weer verwijderd.
- [ ] Kaart met opdrachten; rij/kolom/volle kaart geeft punten; tegenstanders zien jouw voortgang niet; einde na de tijd.

### Speed Build
- [ ] 10 `.schem` in `plugins/KMCCore/schematics/`; elke speler eigen slot met blauwdruk; GROEN = klaar (toont %), ROOD = opnieuw, GOUD = einde.
- [ ] Zelfde bouwsel geeft hetzelfde %; buiten je slot bouwen kan niet; eindoverzicht klopt, punten bij speler én team.

### Hole in the Wall
- [ ] `/kmctest hole_in_the_wall`: muren met gaten, vallen = eruit, plaatspunten per ronde; legenda met Rood=West, Blauw=Zuid, Geel=Oost, Groen=Noord.
- [ ] `/hitw testwall`, events (tempo), wanden vanuit de goede kant.

### Dodgebolt (finale)
- [ ] Alleen als finale (top 2), best-of-3; boog en pijlen per platform; trekken aan de boog **voor** de ronde kost geen pijl; pijl = eruit, val = eruit.
- [ ] Pijlen die blijven liggen kunnen weer opgepakt worden; team-eliminatie beslist de ronde.

### Elytra Endrium
- [ ] Parcours met ringen, boost, finish-cam en baanrecord (`/kmctrack`); finishers krijgen `#n`; `/kmctest elytra_endrium`.
- [ ] Grace-periode na de eerste finisher; val = respawn bij checkpoint.

### Skybound Sprint (was Parkour Warrior, `/sprint`)
- [ ] `/kmctest skybound_sprint` bouwt een zwevend parcours: start, 4 checkpoints, een veilige omweg en een risicovolle shortcut (stapstenen), een klim, een launch pad over een gat van 11 blokken, een brug met gaten en de finish; `/sprint validate` zegt "geldig".
- [ ] Checkpoints alleen in volgorde: een later checkpoint betreden zonder het vorige geeft "Eerst checkpoint n!"; de finish weigert zonder alle checkpoints; elk checkpoint betaalt maar één keer.
- [ ] Launch pad: erop staan schiet je in de kijkrichting van de pad (cooldown, rook + geluid), je landt op CP4; geen manier om checkpoints over te slaan.
- [ ] Shortcut (stapstenen) en bonuszone geven elk eenmalig 10 punten; vallen onder het void-niveau → terug naar je laatste checkpoint, 5 s straf, kort stilstaan; de veer (hotbar 9) werkt met 3 s straf en een wachttijd.
- [ ] Zijbalk: tijd, checkpoint x/N, plek, straf en een top 5; boss bar met tijd en aantal gefinisht; gefinishte spelers worden geest en kijken mee (`/kmcspec`).
- [ ] Einde: snelste eindtijd (inclusief straf) wint: 320 punten, 10 minder per plek, alleen voor finishers; niet-finishers alleen de checkpoint-punten. Pauze (`/pause`) stopt de klok; opnieuw starten geeft geen dubbele punten.
- [ ] `/tutorial`/startpresentatie legt de zes punten uit (doel, volgorde, launch pads, shortcuts, vallen, punten).

### Floor Is Falling (`/floor`)
- [ ] `/kmctest floor_is_falling` bouwt een toren van 5 niveaus (36 instortende secties, 4 poort-checkpoints, finish onderaan, 2 tokens); `/floor info` toont het instortschema.
- [ ] Na 20 s begint de eerste rij: sectie wordt oranje, daarna rood, dan weg (geluid + deeltjes); de volgende volgt steeds sneller (12 s, 1 s sneller per keer, minimaal 4 s); er verdwijnt nooit een blok buiten de secties.
- [ ] Descent: je valt van niveau naar niveau, "Niveau x/5" en +3 punten per nieuw niveau; je hoeft geen checkpoint apart te halen: wie erlangs valt telt mee; finish onderaan met alle checkpoints → plek, tijd en +20 zonder te vallen.
- [ ] Vallen in de leegte: terug naar je laatste checkpoint-spot die nog een vloer heeft (anders een dieper checkpoint, anders het begin), 8 s straf; `game.fall-mode: ELIMINATE` zet je eruit.
- [ ] `/floor mode survivors`: een val is uit (geest), de vloer van de finish stort 15 s na de laatste instorting; de laatste die overblijft wint; ranglijst op volgorde van uitvallen.
- [ ] Pauze stopt het instorten; na het einde (ook bij `/floor stop`) staat de hele toren er weer; tokens geven 5 punten eenmalig.
- [ ] `/floor validate` weigert: secties buiten `/floor bounds`, een sectie onder de finish of een checkpoint, een finish die niet lager ligt dan de start.

### Maze Protocol (`/maze`)
- [ ] `/kmctest maze_protocol` zet 8 plots in de lucht; `/maze generate` toont een oplosbaar doolhof (poorten, geheime kamers, liften); `/maze validate` meldt te weinig plots of te kleine instellingen.
- [ ] Start: elk team staat in zijn eigen doolhof (9x5, 3 verdiepingen), kreeg rollen (titel + uitleg in de chat, `/mazerole`); met 1, 2 of 3 spelers worden rollen gecombineerd.
- [ ] Rolzichtbaarheid: alleen de Scout ziet de codecijfers en de schakelvolgorde; alleen de Engineer ziet de schakelaar-labels en kan het toetsenbord en de hendels gebruiken; alleen de Runner ziet en pakt sleutels en energiecellen; de Navigator opent de kaart met het kaart-item (routes, liften, poorten, soorten kamers, Scouts).
- [ ] Poorten: sleutel (Runner levert af), code (Engineer toetsenbord, goede code opent, foute kost 5 s), schakelaars (juiste volgorde, fout = reset + straf), energie (Runner), drukplaten (twee spelers tegelijk, 2 s vasthouden), tijdpoort (hendel, 15 s, telt pas als je erdoor bent) en brug (hendel).
- [ ] Liften (blauwe platen) brengen je een verdieping omhoog/omlaag; een gekraste muur (Scout) opent een bonuskamer (+25, eenmalig); je kunt het doolhof niet uit.
- [ ] Een teamgenoot die wegvalt: zijn sleutel/cel ligt weer in het doolhof en de rollen worden opnieuw verdeeld.
- [ ] Einde: eerste team bij de uitgang (na alle poorten) krijgt 320 punten, daarna 10 minder; +30 zonder één foutje; teams die de uitgang niet halen krijgen alleen poort-punten. Na het spel is elk plot weer leeg en zijn alle displays weg.

### Adventure Escape
- [ ] Het sleutel-item (Terug naar laatste checkpoint) en een uit-de-baan-reset brengen je naar het LAATSTE checkpoint (benoemd of genummerd, wat je het laatst haalde), niet meer naar het begin; zonder checkpoint nog niet gehaald → het begin.
- [ ] Bij elk checkpoint (en bij de terugsprong) verdwijnen je elytra + raketten, de effect-blok-effecten (speed, jump, dolfijn, ...) en de speciale laarzen (je teamlaarzen komen terug).
- [ ] Race over meerdere ronden (laps), checkpoints, finishers `#n`, team-bonus naar het team, finish-cam.

### Mob Mayhem
- [ ] Setup: `/mm status` → template-wereld ✔, spawn ✔, ≥4 mob-spawns; `/mm pos1/pos2` slaat hele blokken op en weigert buiten de template-wereld.
- [ ] Je staat in een **gekloonde** wereld `mm_game_<team>_<random>`; `/mm stop` ruimt hem op, geen `mm_game_*` map over.
- [ ] Eerste 3 waves zijn voor elk team gelijk (geen modifiers, geen baby-zombies); er lopen geen oude mobs rond bij de start.
- [ ] Meerdere waves achter elkaar; dood → spectator: je vliegt, raakt niets en kunt niet meer slaan. ↻ vorige keer werkte dit niet.
- [ ] Powerups (`/mm addpowerupspawn`), achievements (wave 10, untouchable, boss_slayer), boss-wave.

### Formula MC
- [ ] `/kmctest formula_mc`: kwalificatie → pole → race; ronde-detectie, checkpoints, snelste-ronde-bonus; vastzittende boot wordt teruggezet.
- [ ] Klok met honderdsten (bossbar in de race, actiebalk in qualifying); meerdere qualifying-rondes, de snelste telt, resterende tijd wordt gemeld.
- [ ] ↻ Je glitcht niet meer door/tegen andere boten (ook niet tegen stilstaande boten van bots); hou je dat nog, maak dan een video.
- [ ] **Een stap van 1 blok omhoog lukt met je boot, ook op ijs.**
- [ ] Boost pad en item box geven echt snelheid; stun en schild werken; `/fmc weather rain`; `/kmcspec` na de finish; punten Ace Race-stijl; baanrecord via `/kmctrack`.

### Rising Inferno
- [V] `/kmctest rising_inferno`: de lava is nu een magma-oppervlak (naast de deeltjes), stijgt mee en doet schade op het juiste niveau; ↻ vorige keer alleen deeltjes zichtbaar.
- [V] Bonus-orbs, finish, achievements `inferno.yml`, "alle bonussen"-event.

### Knockout Kings (`/knockout`)
- [ ] Bots slaan met de stick (`/kmcbot info` → `invulnerable=false`) ↻ eerder onkwetsbaar; teamgenoten niet.
- [ ] Knockback voelt goed, val = eliminatie voor de laatste aanvaller, farm-limiet, 3 modifiers.

### Crafting Countdown (`/craftcountdown`)
- [ ] `/kmctest crafting_countdown`: 8 inleverpunten (vaten) met een crafting table ernaast, 12 **bergen** van blokken (6 soorten) op een ring.
- [ ] Geen portable crafting table en geen menu: je mijnt de blokken van een berg met je houweel of bijl en elk blok geeft het item waar het voor staat; een weggehaald blok komt na 15 s terug (`piles.block-respawn-seconds`), behalve als er iemand in staat.
- [ ] Craft bij de crafting table bij je inleverpunt; rechtsklik op het inleverpunt van je team levert de bestelde gecraftte items in; een ander team zijn punt → melding.
- [ ] Bestelling compleet → opsplitsing (basis + items + snelheid + reeks), nieuwe bestelling, moeilijker na 3; reeks-bonus; laatste 30 s "LAATSTE FASE".
- [ ] Draaglimiet, geen onmogelijke bestellingen, `/craftcountdown validate`; na het spel zijn alle bergen weer weg (geen blokken of labels over).

### Zone Zero (`/zonezero`)
- [ ] `/kmctest zone_zero`: 7 zones verspreid over de map, alle zones zijn de hele ronde open (geen wisselende zones meer).
- [ ] Een zone verover je door er als enige team 5 s te staan en hij blijft van je tot een ander team hem overneemt; twee teams erin = contested (geen punten, geen capture).
- [ ] Elke bezeten zone levert elke seconde punten (actionbar "+N punten (x zones, y/s)" om de 5 s); hoe meer zones, hoe meer elke zone waard is (bij 4 zones x1,75); alle zones tegelijk geeft +30 per uitbetaling.
- [ ] Sidebar: jouw zones en punten per seconde plus de beste andere teams; de deeltjes-rand van een zone heeft de kleur van de eigenaar (geel = neutraal, wit = contested).
- [ ] Bots slaan werkt, teamgenoten niet.

### Crown Control (`/crown`)
- [ ] 3 kronen: opzetten (gouden helm, gloeit), kroondrager scoort elke 10 s, team verdient energie.
- [ ] Vijand pakt de kroon door 3× te slaan of uit te schakelen (kill → direct naar de killer); teamgenoten kunnen niet; helm uitdoen kan niet; vaardigheden (nether star) alleen met een kroon.

### Laser Logic (`/laser`)
- [V] `/kmctest laser_logic`: 8 borden op een rij, bij de start een bord per team; spiegel draaien (geluid + deeltjes), straal volgt meteen, ontvangers lichten op.
- [V] **Elke spiegel heeft per puzzel een eigen kleur**; hint 2 noemt "de rode spiegel op (x, y)"; hint 1 noemt de ontvanger met positie en de straalkleur die hij nodig heeft, hint 3 noemt de gekleurde spiegel(s) die nog gedraaid moeten worden (plus deeltjes); "geen hints"-bonus verdwijnt na een hint.
- [V] Het is een stuk moeilijker (puzzels een niveau hoger, meer bochten, afleidende muren en absorbers, de helft van de spiegels staat verkeerd).
- [V] Opgelost bord geeft punten + eerste-bonus, daarna een volgende (moeilijkere); een niet-opgeloste puzzel verloopt op tijd.
- [V] `/laser validate`, `puzzle list/show`; een onoplosbare eigen puzzel wordt afgekeurd.

### Blockball (`/blockball`) — Rocket League-stijl
- [ ] `/kmctest blockball`: 4 velden met doelen; wedstrijden van 4 tegen 4, heats/waves bij minder velden, "bye" bij oneven teams.
- [ ] **Eerst tot 3 doelpunten**; geen winnaar na de tijd (5 min): meeste goals, bij gelijkspel golden goal.
- [ ] Grote, levendige bal die op de grond en tegen de muren stuitert en doorrolt; kijk je omhoog bij het schoppen dan gaat hij de lucht in, kijk je omlaag dan blijft hij laag.
- [ ] Doelpunt: titel, explosie, geluid, bal terug op de middenstip; niemand kan schoppen tijdens de reset.
- [ ] Schop, geladen schot (sneak), pass, dribbelen; assist-venster; punten voor doelpunt/assist/save.
- [ ] **Keepers kiezen ipv random:** voor elke wedstrijd opent een menu met je teamgenoten; de meeste stemmen wint (gelijk of niemand = automatisch, de rotatie telt mee). De keeper krijgt de titel en vangt/gooit/rolt/slaat weg in zijn gebied.

### Dungeon Draft (`/dungeon`)
- [V] `/kmctest dungeon_draft`: 8 banen met negen kamers; draft-menu met drie opties, stemmen, timeout-fallback.
- [V] **Gevecht: er spawnen mobs** (de wereld mag niet op peaceful blijven; het spel zet hem op normal en herstelt hem) en de kamer is klaar als alle golven dood zijn; ↻ eerder geen mobs.
- [ ] Parkour: vallen kost teamgezondheid en zet je terug bij het checkpoint; finish voor `required` spelers = klaar. ↻ werkte eerder niet: noteer wat je ziet.
- [ ] Puzzel, val, winkel (genees/extra leven), baas met telegraaf-slagen, modifiers; einde met uitslag per team en alles opgeruimd.

## 5. Lobby, data, platform, stream

- [ ] Lobby anti-grief: itemframes, emmers, kisten en ender pearls zijn in de lobby geblokkeerd. (De lobbyspelletjes /ttt, /darts, vissen, parkour en /lobbyspleef zijn verwijderd.)
- [V] Rank-NPC's (`/kmclobbynpc rank set 1…`, `list`, `rank remove here`, `despawnall`) met de skin en punten van de speler op die plek, live bijgewerkt.
- [V] Hall of Fame-NPC (`/kmclobbynpc spawn hof`): top 3, ranks 4-10, team-banners, "Records aller tijden".
- [V] Easter eggs ("Easter Egg Hunter" staat als advancement), `/tutorial`.
- [ ] **Doodsysteem**: wie uit een game valt (uitgeschakeld, gefinisht, dood) krijgt een grote titel JE BENT DOOD met zielen-deeltjes en een geluid, wordt een onzichtbare, vliegende geest in creative en hoeft nooit op respawn te klikken (echte dood wordt direct gerespawnd; de gamerule `immediate_respawn` staat tijdens /kmcauto aan). Een geest kan niets: geen blokken, deuren, kisten, drukplaten, spelers, mobs, projectielen, boten of items; mobs vallen hem niet aan. Test in: Spleef, SkyWars, Survival Games, TNT Tag, Block Party, Quake, Dodgebolt, Elytra Endrium, Adventure Escape (gefinishte racers), Formula MC, Hole in the Wall, Knockout Kings en de andere arcade-games.
- [ ] Geest: `/kmcspec` (kompas-menu: teleporteren naar levende spelers), volgen (je zweeft achter je doelwit), kill-cam (even meekijken met de killer, daarna weer geest); na de game is iedereen weer een gewone speler (zichtbaar, geen vlucht).
- [V] Statistieken: `/kmcstats`, `/kmcprofile`, `/kmclb`, `/kmcmvp`, `/kmcmomentum`, `/kmcpowerrank`, `/kmchof`, `/kmcmedals`.
- [X] `/kmcapi start` toont de URL en de overlay (`/overlay`, `/api/state`) werkt; ↻ eerder werkte dit niet: noteer de melding (op een server elders: `live-api.bind: 0.0.0.0` + token).
- [ ] `/clip` (clip-markers), `/kmcaudit` (teleports), `/kmccamera` (routes opnemen), `/gg`.
- [ ] Story/lore-klikverhaaltjes via de host (herkomst, kampioenschap, trofee, teams, rivaliteiten, seizoenen, finales).

## 6. Randgevallen

- [ ] Speler disconnect en rejoin tijdens een game, in de lobby en tijdens de ceremonie.
- [ ] `/pause` midden in elke game: klok, potion-effecten, mobs en timers; `/resume` zet alles weer in gang.
- [ ] `/kmcauto stop` en `/kmcgame forceskip` tijdens de lore, de showcase, een game en het eindscherm: geen blijvende entities, camera's, effecten, bossbars of spectators.
- [ ] Zware server: 32 spelers + bots, geen lag in tablist, sidebar, host en camera (haperen? noteer bij welk shot).
- [ ] Reload/herstart midden in een sessie: de host komt terug als IDLE, niets praat uit zichzelf.
- [ ] Te weinig spelers of teams voor een game: de game wordt netjes overgeslagen.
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

```
Blok/regel:  4 / Crown Control / kroon pakken
Verwacht:    na 3 klappen is de kroon van mij
Gebeurde:    niets, de teller blijft op 1/3
Console:     (plak de regel of "geen")
```
