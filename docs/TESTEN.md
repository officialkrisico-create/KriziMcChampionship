# TESTEN — alles wat getest moet worden voor een hoofdevent

Dit is de volledige lijst voor een echt event: elk systeem en elke game, ook wat eerder al een keer werkte. Loop hem van
boven naar beneden door, het liefst op een testserver met `/kmcbot add 8` (fake spelers) en `/kmctest <gameId>`.

**Afvinken:** `[V]` = werkt, `[X]` = werkt niet (zet er kort bij wat je ziet), `[?]` = twijfel of niet kunnen testen.
Bij een `[X]` of `[?]` zoek ik uit wat er misgaat; een regel mag een opmerking hebben achter het vinkje.
Op 30 december 2026 is alles weer open gezet: elke regel moet opnieuw getest worden. `[X]` is wat jij eerder afkeurde en nog niet opgelost is.

| Blok | Wat | Tijd |
|---|---|---|
| 0 | Bouwen, deployen, opstarten | 15 min |
| 1 | Beheer: validatie, checklist, teams, menu's, bots | 30 min |
| 2 | Host, lore, teamshowcase, podium, awards | 40 min |
| 3 | Toernooiverloop van start tot einde | 45 min |
| 4 | Alle games (17): per game alles uitgeschreven (voorbereiding, start, scoreboard, tablist, spelverloop, wereldregels, game-specifiek) | 15-20 uur, verdeeld over meerdere sessies |
| 4B | Alle powerups, items, events en modifiers, elk apart | 2-3 uur |
| 5 | Lobby, data, platform, stream | 30 min |
| 6 | Randgevallen: pauze, stoppen, uitval, veel spelers | 30 min |

> Een **ronde** is `automation.games-per-round` games (standaard 1). "1/8 na één game" is dus geen fout.

---

## Laatste teststatus (1 januari 2027)

| Soort | Hoe | Resultaat |
|---|---|---|
| Automatische tests | `mvn package` | 900 geslaagd, 0 mislukt |
| QuakeCraft vernieuwd (1 januari) | server met 32 nagebootste spelers | geslaagd: brandende straal, blokjes, neonnaam, oververhitting, terugslag, zaal van kleur en in het donker, glitch, trein, lichtmotoren; daarna is de hal weer heel; hooguit 16 ms per tik zonder foto's |
| Formula MC vernieuwd (1 januari) | server met 16 en 32 nagebootste spelers, hele races | geslaagd: Zandvoort, winkelcentrum en Neon City, safetycar, ereronde, podium; bij nacht gaan alle 1700 lampen aan en weer uit |
| Blockball vernieuwd (1 januari) | server met 16 nagebootste spelers | geslaagd: alle trucs, curve, strafschoppen met camera, autootjes, seizoenen en stroomstoring; daarna is het veld weer heel |
| SkyWars vernieuwd (1 januari) | server met 16 en 32 nagebootste spelers | geslaagd: storm, ring draait met spelers en kisten mee, maan wordt acht eilanden met kist, alle eilanden botsen zonder dat er blokken of spelers verdwijnen, vallende ster; daarna is de map weer heel; hooguit 7,4 ms per tik zonder foto's |
| Pyro Panic vernieuwd (1 januari) | rekentest op eerlijkheid voor elke nieuwe aanval, server met 16 en 32 nagebootste spelers die ontwijken, negen rondes | geslaagd: wie op een veilige tegel staat wordt nooit geraakt; wind, stroomstoring en middernacht; daarna is de stad weer heel |
| Skybound Sprint, tweede helft (1 januari) | rekentest per hindernis, server met 16 nagebootste spelers | geslaagd: 16 checkpoints, ringen, deuren, meebewegende vloeren, terugdraaien, schuim, modder; daarna is de baan weer heel; hooguit 7,3 ms per tik |
| Spleef vernieuwd (1 januari) | server met 16 en 32 nagebootste spelers | geslaagd: de vloer draait een kwartslag met spelers en gaten mee, ijspegels, boor, vlammenwerper, schaatsen, andere kleuren, stoppen tijdens het draaien; hooguit 10,6 ms per tik zonder foto's |
| TNT Tag vernieuwd (1 januari) | server met 16 en 32 nagebootste spelers | geslaagd: klok, paddenstoelwolk, ruiten, nepbom, onzichtbare bom, draadknipper goed en fout, sirene, onweer; daarna is de arena weer heel; hooguit 8,1 ms per tik |
| Presentatie en teams (1 januari) | server met 8, 16 en 32 nagebootste spelers: 17 filmposters, zes soorten dozen, zwevende punten, logo, dansjes, titels, bijnaam, deuntje; daarna een toernooi van vier games met `/kmcauto` | geslaagd: elke game start één keer, twee pauzes, geheim blijft geheim, niets blijft achter; hooguit 5 ms per tik (bij het opstarten van de server 25). Nog door niemand met een echte client gezien |
| Speelbare opening met de vliegtuigcrash (1 januari) | server met 16 en 32 nagebootste spelers, de helft loopt zelf; overslaan in alle negen onderdelen, een late speler, iemand die wegvalt en terugkomt | geslaagd: 285 seconden, hooguit 53 ms in de drukste tik, daarna staat iedereen gezond in de echte lobby en blijft er niets achter |
| Levende lobby en `/kmctest lobby` (1 januari) | zelfde server: fase 0, 6 en 17, alle zeven cameravluchten, noorderlicht, zwevende blokken, geheime uitslag, terug naar de echte lobby | geslaagd: geen camera geblokkeerd, geen enkel bestand van de echte lobby veranderd |
| Oude opening met camera's (1 januari) | `/kmcauto start force camera` op dezelfde server | geslaagd |
| Crafting Countdown met klanten, machine en fabriek (31 december) | server met 16 nagebootste spelers, 8 teams, tot en met 16 bestellingen; ook 8 teams op 3 inleverpunten | geslaagd: alle klantregels, pauze, terugkomen en opruimen; gemiddeld 3,4 ms per tik |
| Block Party met clubshow (31 december) | server met 16 nagebootste spelers, acht rondes met alle vijf nieuwe events, DJ-bewegingen en verfroller | geslaagd: vloer klopt na elke ronde, niets blijft achter; hooguit 2,0 ms per tik |
| Knockout Kings vernieuwd (31 december) | server met 16 nagebootste spelers, vier rondes; ook 32 spelers in de arena en terugkomen | geslaagd: percentages, zware klap, terugkaatsen, kanon, kroon, alle events en breuken; de ring is na elke ronde weer heel |
| Dungeon Draft verwijderd (31 december) | oude server waar de game nog in de config stond | geslaagd: 17 van 17 arena's klaar, geen fouten |
| Achievements, pauze en Minecraft-advancements (30 december) | nieuwe server met 16 nagebootste spelers, daarna Hole in the Wall, Quake Craft, TGTTOS en Block Party met bots | geslaagd: melding in twee talen, effecten houden hun tijd, vanilla-tabs weg bij de eerste start en na `/minecraft:reload` |
| Arena's na een herstart (30 december) | server met alle testarena's, gestopt en opnieuw gestart | geslaagd: 18 van 18 klaar; daarna TGTTOS, Block Party, Formula MC, Quake Craft en Hole in the Wall gespeeld |
| `/<game> tp` en `/kmctp <game>` | zelfde server | geslaagd: alle 18 games, je staat overal op de vloer |
| Nieuwe opening en openingsshow | server met 16 nagebootste spelers, met en zonder Pyro Engine, ook overslaan | geslaagd: geen fouten, niets blijft achter; het vuurwerk zelf is nog door niemand gezien |
| Nieuwe sluiting met de top 10 spelers | server met 16 nagebootste spelers en 7 verzonnen games | geslaagd: de uitslag blijft geheim tot en met het podium |
| Wipeout-baan van Skybound Sprint | rekentest voor de ballen, server met 16 nagebootste spelers | geslaagd: van start tot finish; niemand heeft de baan nog echt gelopen |
| Bingo vernieuwd (1 januari) | server met 16 nagebootste spelers; ook een ronde met een eigen template-wereld | geslaagd: kanon en terugweg, vakjes, rij met straal, teruggroeien, seizoenen, meteoor, respawn, wereld weg na afloop |
| Chaos Carousel vernieuwd (1 januari) | server met 16 en 32 nagebootste spelers; ook pauze en terugkomen na een disconnect | geslaagd: de elf nieuwe regels, boos rad, kermis, kopieën, opruimen; gemiddeld 5 tot 6 ms per tick met 32 spelers |
| Laser Logic vernieuwd (1 januari) | server met 16 nagebootste spelers in 8 teams; ook terugkomen na een disconnect | geslaagd: laserwijzer, lichaam in de straal, alarm, storing, drie soorten borden, lift, robot, maanfinale; de zaal is na afloop weer heel |
| Bots raken | server met `/kmcbot`-spelers | geslaagd: ook na een wereldwissel; in Knockout Kings vliegt een bot 6 blokken weg |
| Opening, van lore tot start | Paper-server, 16 nagebootste spelers, half Nederlands en half Engels | geslaagd: 9,5 minuut speltijd, vuurwerk opent op nul, geen fouten, niets blijft achter |
| Opening overslaan (tijdens de lore en tijdens het aftellen) en zonder Pyro Engine | zelfde server | geslaagd |
| Slotceremonie met nacht, torens, vliegtuig en slotvuurwerk | zelfde server, 16 en 24 spelers, met en zonder host | geslaagd: geen fouten, teksten in twee talen, daarna alles opgeruimd |
| Slotceremonie steeds overslaan, zonder podium | zelfde server, 8 spelers | geslaagd |
| Puntensysteem in alle 18 games | zelfde server, 12 tot 32 spelers | geslaagd: elke game betaalt volgens plan en alle totalen kloppen; niet elke actie kwam voor |
| Alle 17 games | zelfde server, spelers die rondlopen | geslaagd: starten, 1 minuut spelen, stoppen, geen fouten, niets blijft achter |
| Bomberman, Speed Build en Zone Zero verwijderd | server met een oude config waar ze nog in staan | geslaagd: ze doen nergens meer mee; de opening en de andere 17 games blijven werken |
| Chaos Carousel | server met 16 nagebootste spelers die lopen, springen en duwen zoals een echte client, plus `/kmcbot`-spelers | geslaagd: alle 36 regels, alle vier de fasen, stemmen, jackpot en opruimen. Stilstaan op de draaiende vloer verschuift 0,00 blok; omgekeerde besturing loopt echt de andere kant op |
| Wegvallen en terugkomen in de acht arcadegames | servers met 8 nagebootste spelers | geslaagd: aftellen, cameravlucht, spelen, pauze, tweede keer en na afloop |
| Met echte clients, op het oog en op het gehoor | alleen jij kunt dit | **nog niet gedaan**: alles met `[ ]` hieronder |

Nagebootste spelers lopen, springen en slaan, maar zien niets. Of iets mooi, duidelijk, eerlijk of soepel is, zegt deze tabel dus niet.

---

**Testarena's voor 32 spelers (29 december):** 17 games zijn op een echte testserver met 32 nepspelers gestart in hun nieuwe of vergrote testarena en 50 seconden gespeeld, zonder foutmeldingen van de plugins. Bingo is hierbij niet opnieuw gedraaid (die speelt in een gewone wereld). Daarna zijn de nieuwe arena's van SkyWars, Knockout Kings en Formula MC opnieuw met 32 nepspelers gedraaid: alle startplekken kloppen, 31 nepboten rijden het hele circuit zonder vast te lopen (één speler verlaat de race met opzet), de muren zijn overal dicht, SkyWars zet gegraven en geplaatste blokken terug en de vloer van Knockout Kings krijgt echte gaten. Ook de nieuwe arena's van Hole in the Wall, Pyro Panic en Chaos Carousel zijn zo gedraaid: de speelruimte is leeg gemeten, de vloer is overal minstens lichtniveau 9, en de nachtarena van Pyro Panic staat na een herstart nog op nacht. Skybound Sprint, Blockball, Crafting Countdown, Laser Logic en Dungeon Draft hebben nu ook een eigen arena en zijn een minuut met 32 nepspelers gedraaid. Bij Skybound Sprint is berekend dat alle checkpoints en de finish via beide routes te bereiken zijn met sprongen over hoogstens twee lege blokken; niemand heeft het parcours nog echt gelopen. In Dungeon Draft zijn alle gevechtskamers en bazen uitgespeeld, de andere soorten kamers nog niet. Hoe het eruitziet en speelt met echte clients is nog niet getest.

## 0. Bouwen, deployen, opstarten

- [ ] **Eén core:** in `plugins/` staan 20 KMC-jars: KMCCore, kmc-game-api, PyroEngine en 17 games. De jars van Bomberman, SpeedBuild, ZoneZero en DungeonDraft zijn weg. De oude jars van kmc-core (KMCCoreV2), kmc-stats en kmc-tournament-engine zijn weg. Staat er nog een, dan meldt de console dat in rood en geeft `/kmcvalidate` bij Database de fout "Oude plugins".
- [ ] **Eerste start met een bestaande database:** de console toont "Database backup before the migration" en "Database migrated to version 2"; de kopie staat in `plugins/KMCCore/backups/`. Teams, spelers, punten, Hall of Fame en achievements zijn hetzelfde als ervoor. De tweede start maakt geen nieuwe kopie.
- [ ] **Oude tweede database:** bestaat `plugins/KMCCoreV2/kmc_v2.db`, dan toont de console één keer "Imported … achievement(s)"; het bestand blijft staan.
- [ ] **Stoppen tijdens een toernooi:** deel punten uit en typ meteen `stop`; na het opstarten kloppen de punten van spelers en teams.
- [ ] `mvn test` → alle tests groen.
- [ ] WorldEdit staat in `plugins/` (nodig voor schematics).
- [ ] Server herstarten (niet `/reload`) → console zonder rode regels, elke plugin meldt "enabled".
- [ ] Heb je een eigen `plugins/KMCCore/host.yml`: het oude `kmc-lore`-blok verwijderd (of het bestand) en `/kmchost reload` gedaan.
- [ ] `plugins/KMCCore/config.yml` bevat `automation.games-per-round: 1` (een oude server houdt zijn oude waarde).
- [ ] Console toont `[Cinematic]`/`[LiveApi]`-regels zonder fouten.

## 1. Beheer

- [ ] **Naar een arena zonder te spelen (nieuw):** `/hitw tp`, `/qc tp`, `/sprint tp` enzovoort (het commando van elke game met `tp`), of `/kmctp <game>`. Alleen voor beheerders.
- [ ] **Herstart (nieuw):** maak de testarena's, herstart de server en kijk in `/kmcarena list`: alle games zijn nog klaar. Doet er toch één niet mee, dan is zijn instelling door de oude fout gewist: `/kmctest <game> rebuild confirm`.
- [ ] **Bots raken (nieuw):** `/kmcbot add 8`, teleporteer ze naar een andere wereld en sla ze: ze verliezen leven. In Knockout Kings verliezen ze geen leven maar vliegen ze weg; niet tijdens het aftellen en niet in de eerste 3 seconden na een respawn.
- [ ] **Nieuwe teksten en shows na een update (nieuw):** `host.yml`, `ceremonies.yml` en de shows die jij niet hebt aangepast, gaan vanzelf mee. Heb je er één aangepast, dan blijft die staan en ligt de nieuwe ernaast als `.nieuw`; de console meldt dat.

- [ ] **Arena-systeem** (nieuw): zie sectie 1.4 hieronder. `/kmctest <game>` bouwt alleen nog een testarena als de game geen arena heeft; `/kmctest <game> rebuild` bouwt altijd een nieuwe (een eigen arena vraagt `confirm`).

### 1.1 Validatie en checklist
- [ ] `/kmcvalidate` toont per game "geconfigureerd" of wat er mist.
- [ ] `/kmcvalidate config` toont per bestand "OK" of afwijkingen; `arena.*` / `course.*` / `director` zijn **geen** "onbekende sleutel" meer; een bewuste typefout (`prestart-secnds`) → "bedoelde je 'prestart-seconds'?".
- [ ] `/kmcchecklist` opent het menu met de standaard-voorbereidingen; klik vinkt af en het blijft bewaard na een herstart.
- [ ] `/kmcchecklist add <tekst>`, `remove <nr>`, `toggle <nr>`, `reset`, `defaults`, `list` werken.
- [ ] Config-doctor/validatie in het Validation Center (`/kmcauto` → Event-checklist).

### 1.2 Teams en spelers
- [ ] **`/kmc`:** `start`, `stop`, `pause`, `resume`, `skip` en `status` doen hetzelfde als `/kmcauto`, `end` hetzelfde als `/kmctournament end` en `host …` hetzelfde als `/kmchost`; zonder rechten wordt er niets aangevuld of uitgevoerd.
- [ ] **Offline speler uit een team halen** (`/kmcteam remove`), server herstarten: hij zit er nog steeds niet in.
- [ ] **Na het einde van een toernooi** staan de punten én de deaths van iedereen op 0, ook van spelers die offline zijn; hun beste winstreak blijft staan.
- [ ] `/kmcteam` aanmaken, spelers toevoegen/verwijderen, teamgrootte (`teams.max-players-per-team`) wordt gehandhaafd.
- [ ] `/kmcteam add <naam> <team>` voor iemand die nog nooit online was: Mojang-opzoeking, echte UUID; hij staat meteen met zijn naam in de teamlijst, in het teamprofiel en in de tablist (grijs zolang hij offline is), en wordt dezelfde account als hij later joint.
- [ ] `/kmcrandomteams` verdeelt iedereen eerlijk; `/teamprofile` toont alle 8 teams.
- [ ] Teamkleuren, armor en emblemen (`/kmcemblem`) kloppen overal (tablist, chat, sidebar); een speler die nog nooit online was heeft overal zijn echte naam (teamprofiel, `/kmcseason`, ceremonies, rapporten), nooit een code zoals "9aa7b125".
- [ ] `/kmcbot add 8`, `/kmcbot info`: `invulnerable=false`; staat er `true`, plak de hele regel (hij noemt de "load"-leden van de server). `/kmcbot remove` ruimt op.

- [ ] **Bots die iets doen:** `/kmcbot act wander` laat bots rondlopen (niet door muren, niet van de rand), `follow` laat ze de dichtstbijzijnde echte speler volgen, `jump` laat ze springen, `hit` laat ze slaan op wie binnen 3 blokken staat (knockback/schade), `chaos` is alles tegelijk en `real_chaos` loopt ook van de rand; `idle` stopt; geesten (uitgeschakelde bots) blijven staan; probeer het in TNT Tag, Quake Craft en Knockout Kings.
- [ ] **Herstel na een crash:** start een game via `/kmcauto`, stop de server midden in de game (kill de server of `stop`), start hem weer: een admin krijgt bij het joinen de melding "De server is gestopt tijdens …"; `/kmcauto recover` zet punten, rondes en tellers terug naar vlak voor die game en speelt hem opnieuw; `/kmcauto discard` vergeet hem en laat de punten staan. Na een normaal einde van een game of `/kmcauto stop` is er niets te herstellen (`plugins/KMCCore/recovery.yml` bestaat dan niet).
- [ ] **Backup voor elke game:** er komt automatisch een snapshot `auto-pre-<game>-<n>` in `plugins/KMCCore/snapshots` voordat elke game start (bestond al; `/kmcauto rerun` en `recover` gebruiken hem).
- [ ] **HITW-seed:** `/hitw seed` toont de seed van de laatste ronde (staat ook in de console); `/hitw seed <getal>` of `last` zet hem vast: de volgende ronde bouwt dezelfde muren in dezelfde volgorde; `off` maakt hem weer willekeurig.
- [ ] **Testlijst in het spel:** `/kmctestlist` toont per game hoeveel testgevallen nog open, mislukt of twijfelachtig zijn en hoeveel geslaagd; `/kmctestlist spleef` toont de open gevallen (10 per pagina, `/kmctestlist spleef 2`); een TESTEN.md in `plugins/KMCCore` gaat voor die in de jar.

- [ ] **Puntenbudget en balans:** `/kmcbalance budget 32` toont per game de maximale plaatsingspunten (met `game-scale`), `/kmcbalance report` wat de laatste game echt uitkeerde (spelers, gemiddeld, middelste, hoogste + naam, totaal, teams), `/kmcbalance all` alle games naast elkaar met een waarschuwing bij een uitschieter, `/kmcbalance chart` de stand per team na elke game als balkjes; na elke game krijgen de admins één regel `[Balans] ...` (`balance-report.enabled`, `ratio-warn`).
- [ ] **Meest verbeterd:** na minstens 4 games met punten staat er in de prijsuitreiking een prijs MEEST VERBETERD (speler die van de eerste naar de tweede helft het meest steeg); de overige prijzen blijven zoals ze waren.
- [ ] **Discord:** maak een webhook (Serverinstellingen > Integraties > Webhooks > Nieuwe webhook > URL kopiëren), zet `discord.enabled: true` en `discord.webhook-url` in de config van KMCCore, herstart en doe `/kmcauto discord`: er komt een testbericht. Daarna komen de start van het toernooi, elke ronde, elke game (start) en de uitslag van elke game met de stand van de teams, en het eindklassement in het kanaal; een dry-run post niets.
- [ ] **Publieke scorepagina:** zet `live-api.enabled: true` en `live-api.public-scores: true` (voor anderen ook `bind: "0.0.0.0"` en de poort open); `http://<server>:8765/scores` toont op een telefoon de ronde, de game, de teams met leden en balkjes, de top spelers en een lijngrafiek van de punten na elke game; hij ververst elke 3 s; `/overlay` blijft achter de token.

- [ ] **Filmposter:** bij het aftellen naar een game staat achter op het podium (of op `/kmclobby poster`) een bord met de naam, een bewegend modelletje en een feitje. Is het leesbaar vanaf de lobby, en staat het nergens voor?
- [ ] **De wereld klapt dicht:** aan het eind van het aftellen vouwt de wereld zich om je heen dicht en in de arena weer open. Zie je de teleport niet? Word je er niet misselijk van? Probeer een paar games: de manier van sluiten verschilt.
- [ ] **Zwevende punten:** elk punt zweeft als getal weg voor jou, en boven je hoofd voor anderen. Zit het niet in de weg bij Quake Craft of Hole in the Wall? (`presentation.floating-points`)
- [ ] **Nog X punten tot plek Y:** na de ranglijst, voor je team en voor jezelf; op het einde, als de uitslag geheim is, niet.
- [ ] **Teamlogo:** de captain tekent met `/kmcteam logo`. Het logo staat daarna op de vlag, op ieders rug in de lobby (zit het goed op de rug als je loopt?) en als vuurwerk als je wint.
- [ ] **Dansje en titel:** `/kmcstyle`. Na een game danst het hele winnende team op een lichtvloer terwijl de camera eromheen vliegt; op het podium dansen de kampioenen zelf. De titel staat onder je naam.
- [ ] **Bijnaam:** wie opvalt in een game krijgt van de host een bijnaam voor de rest van het toernooi.
- [ ] **Deuntje:** luister met `/kmctune 1`, `2` en `3` en kies met `/kmctune <nummer> set`.
- [ ] **Pauzefilm:** in elke pauze van het toernooi vertelt de host een hoofdstuk van het eilandverhaal (`break-story-1..3` in host.yml, elke keer het volgende; uit te zetten met `host.break-story.enabled: false`); `/kmchost` toont de andere host-onderdelen.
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
- [ ] `/kmcauto` → setup-menu: aantal games, rondes, pauzes, ready-check, verrassingsgames (0-3), per game aan/uit.
- [ ] Presets: er zijn geen standaard-presets; "Maak een preset" slaat je instellingen op, kiezen past ze toe, `/kmcauto preset delete <naam>` verwijdert.
- [ ] `/kmcdirector`: pauze, rerun, dry-run, tijdschatting.
- [ ] Taalmenu bij de eerste join; na een keuze sluit het menu meteen; `/kmclanguage` werkt.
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
- [ ] **Kills in statistieken:** een kill in QuakeCraft, SkyWars, Spleef, en Knockout Kings telt één keer mee in `/kmcstats`.
- [ ] **Bestaande database:** start met je oude `kmccore.db`: er komt een kopie in `backups/` en teams, punten en records zijn er nog.

### 1.7 Pyro Engine (`/pyro`)
- [ ] **Testarena:** `/pyro arena create`, `tp` en `leave`: je komt terug waar je was.
- [ ] **Alle 65 effecten bekijken:** `/pyro` → effecten; geef elk een oordeel met `/pyro rate`. De computer kan alleen zeggen dat ze technisch werken, niet of ze mooi zijn.
- [ ] **Geluid:** knal, fluit, knetter en sis passen bij het beeld en komen niet te vroeg.
- [ ] **Show:** `/pyro show play voorbeeld` (48 s) van begin tot eind; `/pyro show copy` en daarna een regel wijzigen in `/pyro edit`; `undo` werkt.
- [ ] **Prestaties:** met zoveel mogelijk echte spelers: FPS bij `/pyro profile balanced` en `high` tijdens de finale.

## 2. Host, lore, teamshowcase, podium, awards

### 2.1 De host zelf
- [ ] **Zinnen worden niet meer afgekapt**: een lange zin staat over meerdere stukjes verdeeld (even lang, nooit één los woord), en past de tijd niet dan valt een hele zin weg in plaats van een stukje ervan (de opening en de afsluiting blijven); kijk bij de pre-start (10 s), de host-scène in de arena en de uitleg van een game met veel regels dat er nergens een los woord op een ander moment verschijnt.
- [ ] `/kmchost setspawn` plaatst hem; hij praat **niet** voor `/kmcauto start`; `/kmchost info` toont `IDLE`.
- [ ] Rechtsklik vóór de start: menu met alleen "Wat is KMC?", "Hoe werkt het toernooi?" en "Lore"; tekst alleen voor jou.
- [ ] `/kmchost test` toont een paar regels boven zijn hoofd (alleen voor jou); lange zinnen splitsen aan het einde van een zin, nooit midden in een zin.
- [ ] Hij is onkwetsbaar: een vuist in creative, `/kill` en vallen doen niets; verdwijnt hij toch, dan staat hij binnen 10 s terug.
- [ ] Hij loopt niet van het platform of door muren en staat aan het eind weer op zijn plek.
- [ ] Bubbel: hoogte goed (`host.npc.dialogue-height`), leesbaar op afstand, met 32 spelers geen lag.
- [ ] Skin: `/kmchost skin <naam>` en de rank-NPC's dragen de skin van de speler op die plek (1e, 5e, ...), ook offline spelers.

### 2.2 Alles met de host testen (zonder toernooi)
Deze commando's draaien dezelfde flow als `/kmcauto` en het einde van het toernooi (camera, host, podium, titels, vuurwerk), met
testdata waar echte data ontbreekt. Ze weigeren als er een echte sessie of eindceremonie loopt. `/kmchost skip` stopt een testrun.
- [ ] `/kmchost lore` (verhaal: neergestort op een eiland, stoelen = teamgrootte, camera + lopende host + hartslag).
- [ ] `/kmchost opening`, `rules`, `lineup`, `start`: één stap van de openingspresentatie, met de bossbar, de titel en de chatblokken van de echte stap, en de host als cutscene (shots, gebaren, effecten).
- [ ] `/kmchost teams`: de echte teamshowcase (flyover, teams op het podium) met de host erachter; de teamintro's per team.
- [ ] **Dezelfde host-test twee keer achter elkaar:** typ `/kmchost teams` (of `lore`, `opening`, `awards` ...) terwijl hij nog loopt: de eerste test stopt en de tweede begint meteen (geen "Dat lukt niet"-melding meer), zo kun je grondig controleren.
- [ ] **Stoelen in de lore:** met teams van twee spelers zegt de lore "twee stoelen" (het aantal spelers van het grootste team), niet meer vier.
- [ ] **Geluiden van de host:** de lore, opening, uitleg en ceremonies hebben nu geluidseffecten uit meerdere geluiden (`cue:` in `host.yml`: golven, vliegtuig, radio, hartslag, drumroll, donder, fanfare ...) en een geluidsbed dat donkerder wordt als de spanning stijgt (`host.scene.ambience`); iedereen hoort ze op zijn eigen plek, ook ver van de host of zonder geplaatste host; klinkt het te veel of te weinig, zeg welke regel.
- [ ] `/kmchost results`, `standings`: de host springt/wuift, de camera blijft uit (je ziet het scoreverslag nog).
- [ ] `/kmchost podium`: de hele winnaarsceremonie: intro, derde, tweede, kampioenen, MVP, records, afsluiter, als één host-show met doorlopende camera. Spelers op het podium houden hun eigen beeld.
- [ ] `/kmchost second` / `champion` / `mvp`: dezelfde ceremonie vanaf die plek (`third` is de hele ceremonie).
- [ ] `/kmchost awards`: de hele awards-show met de online spelers als winnaars (teamgenoot, clutch, kills, team-prijs, MVP): per prijs opbouw, onthulling met chatkaart/titel/vuurwerk, andere camera per prijs, MVP met aftelling.
- [ ] `/kmcauto start` tijdens een testrun stopt de testrun en begint de echte sessie.
- [ ] `/kmchost intro <game>` toont de volledige introductie (lore, regels, besturing, punten, speelduur) van een game.
- [ ] `/kmchost dialogue <id>`, `announce <tekst>`, `enable`/`disable`, `reload` (meldt waarschuwingen in host.yml).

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

### 2.2c Levende lobby en testlobby (nieuw)
- [ ] `/kmctest lobby`: het eiland staat er na een paar seconden, met podium, host, ranglijst, parkour, kampen, monumenten en klok. Is het mooi, en is het vloeiend lopen?
- [ ] `/kmctest lobby stage 0`, `6` en `17`: kampen groeien van kampvuur tot toren, per game komt er een eilandje bij, en de vlag van de koploper hangt het hoogst.
- [ ] De vlaggen wapperen vloeiend en de letter is leesbaar van een afstand.
- [ ] `/kmctest lobby lights` (noorderlicht) en `blocks` (zwevende blokken): mooi, en na een minuut weer weg.
- [ ] `/kmctest lobby cameras`: vliegt alle camerastandpunten; de chat noemt wat er in beeld staat.
- [ ] `/kmctest lobby leave`: je echte lobby, podium en host staan precies zoals ze stonden.
- [ ] In je eigen lobby: `/kmclobby camp` (één keer per team), `monument` (één keer per game) en `clock`; `/kmclobby spots` toont wat er staat, `/kmclobby clear all` wist het. Er verandert geen blok.
- [ ] De blokkenklok telt gelijk met de bossbar af naar de volgende game.
- [ ] Na een record komt het noorderlicht, na Chaos Carousel de zwevende blokken.
- [ ] **Geheime uitslag:** na de laatste game verraden vlaggen, kampen en het laatste monument niets; pas na het podium krijgt dat monument zijn teamkleur en naam.

### 2.3 Lore en opening (`/kmcauto start`)
**De speelbare opening (nieuw, standaard; ongeveer 5 minuten). Los proberen: `/kmctest lobby opening`.**
- [ ] Je zit naast je team in het vliegtuig; turbulentie, licht uit, het dak scheurt open (het enige cameramoment) en je valt. Word je er niet misselijk van?
- [ ] Je wordt wakker op het strand en ziet het wrak en de host. De lichtzuil in jullie kleur wijst de weg; is het team compleet, dan gaat de vlag omhoog.
- [ ] De host loopt met een fakkel vooruit en vertelt; wie achterblijft wordt gehaald, zonder dat het vervelend voelt.
- [ ] Oefenronde: over de balk springen en goud pakken. Is het eerlijk en leuk? Deze punten tellen niet mee.
- [ ] De games rijzen uit de zee terwijl je over de steiger loopt.
- [ ] Het aftellen begint als elk team op zijn plaat staat, of als de tijd om is. Op nul lanceert de grond je en je landt zonder schade.
- [ ] `/kmcauto skip` en `stop` midden in elk onderdeel; ook iemand die later binnenkomt of even wegvalt.
- [ ] Heb je geen eigen lobby ingesteld, dan blijft het eiland de lobby.

**De oude opening met camera's: `/kmcauto start camera` of `opening.mode: camera`. De punten hieronder over lore en camera's gaan daarover.**
- [ ] De lore speelt eerst: titel NEERGESTORT, fly-over, lopende en springende host, hartslag, bliksem bij "DE OVERLEVINGSSTRIJD BEGINT!".
- [ ] Zet de teamgrootte op 3: "drie stoelen"; een regel met `{editions}`/`{last_champion}` valt weg zonder edities.
- [ ] **Nieuwe volgorde (nieuw):** lore, noodvuurpijlen, de teams, de uitleg (met de oplopende multiplier), alle games kort achter elkaar en de grote show. Let op of er nog iets twee keer verteld wordt.
- [ ] **Grote openingsshow (nieuw):** `/kmchost start`. Na het aftellen: zoeklichten, dan lichtdrones die een vliegtuig, een eiland, KMC en een beker tekenen, dan opbouw, een paar tellen donker en stil, en de finale. Ongeveer anderhalve minuut. Kijk of het vuurwerk op de maat van de muziek valt, of alles in beeld is en of het vloeiend blijft. Uitzetten per onderdeel: `opening-show` in `config.yml`.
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
- [ ] `/kmcpodium set` bouwt een stage (29 breed, 9 diep, zwart steen met lichtjes langs de rand) met een gouden (midden), ijzeren (links) en koperen (rechts) plek; je wordt erop gezet; `/kmcpodium test` zet je op plek 1. Een oude podium-opstelling (kolommen) breek je zelf af. Wil je geen gebouwd vlak: gebruik je eigen podium met `pos1`/`pos2`/`use` (volgende regel).
- [ ] **Eigen podium:** bouw zelf een podium, `/kmcpodium pos1` en `pos2` op de bovenste laag (twee hoeken, je staat erop), kijk naar het publiek en `/kmcpodium use`: er wordt niets gebouwd of gesloopt, host en winnaars (midden = plek 1, links = 2, rechts = 3) staan erop; `/kmcpodium test` en een echte uitreiking werken; `/kmcpodium remove` laat jouw blokken staan; te smal (< 7) geeft een melding.
- [ ] Showcase: flyover over de stage, daarna elk team samen op de gouden plek (kijkt naar de camera), de host staat in het midden erachter, teams worden niet dubbel genoemd.
- [ ] Teams > 9 spelers vallen terug op een rij; zonder podium werkt de oude opstelling.
- [ ] Na de showcase staat iedereen weer waar hij stond.

### 2.5 Uitslag en awards
- [ ] **Volgorde van de sluiting (nieuw):** aankondiging in de nacht, awards, top 10 spelers, teams, houten lepel, podium, cijfers, vliegtuig, bedankje. Niets komt twee keer.
- [ ] **Top 10 spelers (nieuw):** `/kmchost players`. Tien torens met het hoofd van de speler; van 10 naar 4 vallen ze één voor één af, dan 3, 2 en de MVP met een eigen show. Kijk of de hoofden en namen goed te lezen zijn.
- [ ] **Uitslag blijft geheim (nieuw):** speel de laatste game en kijk naar het scoreboard, de tablist, de bossbar, `/kmclb`, `/kmcstats`, de rank-NPC's en Discord: vanaf het einde van die game tot na het podium staat er nergens wie er wint.
- [ ] **Scoretorens:** `/kmchost towers`. Elk team krijgt een toren, van de laatste plek tot de 4e vallen ze één voor één af, en de top drie blijft een vraagteken. Kijk of de torens vloeiend groeien en of je alle namen kunt lezen.
- [ ] **Podium met torens (nieuw):** bij plek 3, 2 en 1 kleurt de juiste toren en begint een eigen show in de teamkleur. De toren van de kampioenen schiet omhoog en de camera gaat mee.
- [ ] **Afscheid (nieuw):** `/kmchost farewell`. Het vliegtuig vliegt vloeiend over met de naam van de kampioenen, dan komt het slotvuurwerk met KMC in de lucht. Daarna is het weer dag.
- [ ] **Plek van de torens (nieuw):** ze staan 9 blokken achter het podium. Staat daar een muur, pas dan `closing-stage.towers-behind` aan.
- [ ] **Winnaar blijft geheim (nieuw):** vóór het podium noemt niets de winnaar: geen chat, titel, achievement of Discord-bericht. Pas na het podium komen die.
- [ ] **Awards (nieuw):** hooguit 10 prijzen, verdeeld over zoveel mogelijk spelers; de MVP zit er niet bij, die komt bij de top 10 spelers. Alle prijzen staan in het boekje.
- [ ] **Boekje (nieuw):** elke pagina past, de inhoudsopgave en "Inhoud" werken als links, en het hoofdstuk "Al je toernooien" klopt na een tweede toernooi.
- [ ] **Statistiekbestanden (nieuw):** `plugins/KMCCore/statistics/players.csv` en `per-game.csv` openen in Excel en krijgen na elke game nieuwe regels.
- [ ] 3e, 2e en kampioen staan echt op het podium op het moment dat de host ze noemt; de rest kijkt via de camera van de host.
- [ ] Slotceremonie toont de echte winnaar, MVP en records, voor Engelse spelers in het Engels; bij de kampioen speelt de show `kmc-winnaar` in de teamkleur.
- [ ] Awards (echt): de host-show met camera per prijs, onthulling precies als de host de naam noemt, vuurwerk boven het podium, echte data. Zonder host of podium valt het terug op de oude timer-ceremonie.
- [ ] Fan Favorite-GUI past voor 32+ spelers; credits, feedback en reset lopen netjes door.
- [ ] Na het einde staat de host weer op zijn eigen plek (`/kmchost info`).

## 3. Toernooiverloop

- [ ] Start → (lore) → showcase → opening → eerste tussenpauze → stemmen (`/kmcvote`) → pre-start → game.
- [ ] Verrassingsgames (zet het aantal in het `/kmcauto start`-menu, `games.surprise-count`): aantal in het menu, willekeurig gekozen, `???` bij het stemmen en in de lineup, onthuld bij de beurt; de uitleg verschijnt na de onthulling.
- [ ] **Host-introductie voor alle 25 games**: per game zegt de host de beschrijving, het doel, de lore, de regels, de besturing, de waarschuwingen, de speelduur en een afsluiting uit `host.yml` (`games:`); probeer er minstens een paar met `/kmchost` of een echte pre-start, en controleer dat de tekst klopt met hoe de game echt werkt. Heb je een eigen `plugins/KMCCore/host.yml`: voeg de nieuwe `games:`-blokken toe of verwijder het bestand, anders gebruikt de host alleen jouw oude (kortere) versie.
- [ ] Pre-start: host noemt game, doel en sluit af; de uitlegkaart in de chat toont doel, "zo werkt het" en punten 
- [ ] Na een game: score-uitsplitsing → GG-knop → leaderboard-animatie → pas dan de pauze en "Tussenpauze" met timer.
- [ ] "Jouw game": `Je werd #X/32 | je team werd #Y/8` met echte aantallen; tab-punten = sidebar-punten = uitsplitsing (inclusief multiplier).
- [ ] Multipliers per ronde kloppen; Golden Hour verschijnt maar één keer en pas bij de eerste echte game van die ronde.
- [ ] Twee korte pauzes (bij 8 rondes na ronde 3 en 5, elk 2,5 minuut), ready-check (`/kmcready`), pauze (`/pause`, `/resume`, `/pause now`), rerun, dry-run zonder punten.
- [ ] Een uitgeschakelde of overgeslagen game wordt netjes vervangen (`pickNextReadyGame`).
- [ ] `/event simulate 3 16` draait de echte pipeline: teams én persoonlijke punten, daarna reset (alleen op een testserver!).
- [ ] **Teambonus bij elke game (nieuw systeem):** na elke game krijgt het beste team 270 punten, het laatste 50 (× de multiplier). In teamgames deelt het team één bedrag: 1140 voor het beste, 420 voor het laatste.
- [ ] Achievements: tab per categorie (L), toasts, vanilla-advancements verborgen, `/kmcachievements`.
- [ ] **Vanilla-tabs weg (hersteld):** open L meteen na de eerste start, zonder extra herstart: alleen de tabs "Toernooi" en "Games" van KMC staan er. Als extra slot zet KMCCore de vanilla advancement-tabs in `spigot.yml` (console: "[Achievements] The vanilla advancement tabs were added to spigot.yml"; backup `spigot.yml.kmc-backup`). Er verschijnt nooit een vanilla-toast.
- [ ] **Achievements per game (nieuw):** elke game heeft er twee: één voor winnen en één eigen (bijvoorbeeld 10 muren achter elkaar in Hole in the Wall). Je ziet ze in L op de tab "Games" en in `/kmcstats` onder "Achievements per game", met je voortgang.
- [ ] **Oude achievements (hersteld):** eerste kill, eerste winst, finishen, stemmen, een team kiezen, `/kmcready`, `/tc`, kills in één game en punten in een toernooi tellen nu echt mee; ze waren nergens aangesloten. High Scorer staat nu op 2500 punten, omdat bijna iedereen 500 haalt.
- [ ] **Potion-effecten tijdens `/pause` (nieuw):** een effect heeft na `/resume` nog net zoveel tijd als ervoor; genezen, gif en honger staan ook stil.
- [ ] **Vanilla-tabs toch tonen:** dat kan met `achievements.hide-vanilla-tabs: false`.
- [ ] Scoreboard/ledger: `ledger.csv` klopt met de tablist; `/kmcseason` en edities in het archief.

- [ ] **Alleen games met een arena (hersteld):** bij het stemmen en als verrassing komen alleen games voor waarvan de arena klaar is. Beheerders krijgen een regel met de games die niet meedoen; gewone spelers zien geen technische arena-uitleg meer. Zijn alle games met een arena al gespeeld, dan komt er een opnieuw aan de beurt.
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
- [ ] **Nieuwe testarena:** `/kmctest block_party rebuild` bouwt de nachtclub met een vloer van 39x39. Controleer dat je met Low Gravity niet op het terras komt en dat het tijdens de game nacht is.
- [ ] **Setup en validatie:** `/kmcvalidate` en `/blockparty validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest block_party` maakt of valideert de arena in de eigen void-wereld, `/blockparty start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **3 rondes:** de game wordt 3 keer achter elkaar gespeeld (`series.rounds: 3`, pauze `series.break-seconds` 12 s); na ronde 1 en 2 verschijnt "RONDE x/3 VOORBIJ" met de winnaar, daarna start de volgende ronde met alleen de countdown (geen intro, flyover, tutorial of host); de punten van elke ronde tellen voor een derde (`PointScale`), zodat de hele serie evenveel waard is als één game (controleer in de tablist en de uitsplitsing); pas na ronde 3 komen de eindstand, GG en het leaderboard; `/<game> stop` of `/kmcgame forceskip` midden in de serie stopt hem helemaal (geen volgende ronde).
- [ ] **Laarzen-modus:** iedereen draagt laarzen in de kleur van zijn team (`boots-mode.enabled`); komt een andere speler binnen `boots-mode.radius` (12) blokken, dan is zijn lichaam voor jou onzichtbaar en zie je alleen zijn laarzen (ze volgen hem vloeiend); verder weg is hij weer een gewone speler; geesten (uitgeschakelden) blijven door het geestensysteem verborgen; na de game ziet iedereen iedereen weer en zijn alle laarzen-standaards weg.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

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
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`).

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
- [ ] Setup: `/blockparty pos1/pos2/spectator/voidy/status` → "klaar ✓"; niet-teamspelers worden niet meegenomen.
- [ ] **Nieuwe testarena:** draai `/kmctest block_party rebuild`; de discobal is geen blok meer maar hangt er alleen tijdens de game.
- [ ] **Reuzen-DJ (nieuw):** hij danst, houdt de kleur omhoog en wijst een plek met die kleur aan. Goed te zien vanaf de vloer?
- [ ] **Doe de DJ na (nieuw):** elke derde ronde doet hij voor: duiken, springen of ronddraaien. Wie meedoet krijgt even snelheid.
- [ ] **Vloer rolt uit en stort in (nieuw):** de nieuwe vloer rolt uit als een tapijt; na het aftellen vallen de foute kleuren in stukken naar beneden. Loopt dat vloeiend met veel spelers?
- [ ] **Nieuwe events:** probeer ze met `/blockparty chaos disco_ball`, `lasers`, `quarter_turn`, `cork` en `ceiling`. Is elk event te snappen zonder uitleg, en eerlijk?
- [ ] **Verfroller (nieuw):** `/blockparty powerup paint_roller`: drie seconden lang wordt de vloer waar je loopt veilig.
- [ ] **Geluidswanden en rook (nieuw):** de balken rond de vloer nemen de kleur van de ronde over en er komt rook en licht omhoog.
- [ ] **Eigen arena:** de DJ staat standaard 13 blokken ten noorden van de vloer, 6 hoog; de discobal hangt op 16. Aanpassen of uitzetten: `block-party.show`.
- [ ] Vanaf ronde 4 chaos-events (alle 15; tien staan apart in sectie 4B); "⚡ CLUTCH SAVE" in de laatste seconde.
- [ ] Uitschakeling toont de plek in de chat; de punten volgen `docs/PUNTEN.md` en de uitlegkaart noemt hetzelfde. *(jouw opmerking: miss je punten dr achter)*
- [ ] Chaos: vanaf ronde 4 (`chaos.start-round`), kans 55% (70% in de endgame), `chaos.enabled: false`; elk event komt één keer langs voordat er een terugkomt.
- [ ] Spectator-plek (`/blockparty spectator`) en `voidy`: onder die Y = eruit; spelers komen daar niet door de vloer in countdown/grace.
- [ ] Zelfde kleur nooit twee rondes achter elkaar; de doelkleur heeft altijd genoeg blokken; ronde 1 gebruikt alleen geel/wit/grijs/zwart (of `presetfloor`).
- [ ] Doelkleur via titel + bossbar + actionbar + chat; kleurblok in slot 5 en vast; "VERDWIJN!" op 0.
- [ ] Niemand valt door de void in countdown/grace; vloer geverfd bij de landing en na de game gereset.
- [ ] Timers per fase kloppen met `block-party.game.timer.*` (12 / 9 / 7 / 5 / 4 s; "endgame" bij <8 levend, "finale-showdown" bij <4); de eerste 4 rondes (`relaxed-rounds`) gebruiken altijd de fase-timer, de eerste kleur komt pas na 5 s.
- [ ] De vloer wordt elke ronde opnieuw gemaakt (`regen-delay-seconds`); de blobs worden kleiner per fase (`cluster-size` 48 → 6); `minimum-target-blocks` 8 en `avoid-repeat-colour` werken.
- [ ] Hotbar-slot 5 (`inventory-slot: 4`): het kleurblok is vast: niet te verplaatsen, droppen, plaatsen of gebruiken.
- [ ] Ronde 1: `/blockparty presetfloor` legt je eigen vloer vast en ronde 1 gebruikt hem; zonder preset alleen geel/wit/lichtgrijs/zwart.
- [ ] Punten: per overleefde ronde, per plek en voor het laatste team; de bedragen staan in `docs/PUNTEN.md`.

**Wereldregels van deze game**

- [ ] **Block Party muziek per ronde (`block-party.game.music.round-tracks`):** met een lijst van tracks uit de resourcepack speelt elke ronde de volgende track (rond), de muziek stopt zodra de vloer verdwijnt; lege lijst = geen muziek. (409, dubbele kleuren, bestaat al als chaos-event DOUBLE_COLOR.)
- [ ] **Blokken:** niets kan gebroken of geplaatst worden (ook het kleurblok in slot 5 niet); alleen de eigen vloer verandert. **PvP/schade:** geen. **Mobs:** geen.
- [ ] **Grens:** onder `voidy` = eruit; niemand valt door de vloer tijdens countdown of grace; geesten kijken vanaf de spectator-plek.

**Overig**
- [ ] **CLUTCH SAVE:** alleen als je in de laatste halve seconde (`block-party.game.clutch-window-ticks: 10`) van een verkeerde naar een goede kleur stapt; wie al ≥ 0,5 s op de goede kleur stond krijgt GEEN clutch; melding, punten en highlight kloppen.

**Powerups en admin-commando's (nieuw)**
- [ ] **Color Bomb:** gebruik tijdens de kleurkeuze: onder je (radius uit config) verschijnt de JUISTE kleur, ook als de vloer al leeg is gemaakt; item verdwijnt na gebruik.
- [ ] **Color TP:** teleporteert je naar het dichtstbijzijnde blok van de goede kleur (veilig, niet in een muur/gat).
- [ ] **Speed Boost:** korte snelheid; **Freeze:** de anderen in de radius staan even stil (jij niet); beide verlopen netjes.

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
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`).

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
- [ ] **MCC-stijl (nieuw):** `/kmctest tgttos` geeft zes maps. Bij elke map telt 3-2-1 af terwijl je stilstaat, je krijgt de juiste spullen en je finisht pas als je een kip slaat.
- [ ] **Oversteken (nieuw):** wol bouwen, windladingen, vleugels met ringen, duwstok, boot op ijs en springen voelen goed en elke map is te halen.
- [ ] **Hamers en balken (nieuw):** ze draaien vloeiend en je wordt geraakt op het moment dat je ze ziet.
- [ ] **Boot (nieuw):** na een val zit je bij het checkpoint weer in een boot.
- [ ] **Varianten (nieuw):** backstep, shove, golden en strict komen langs met duidelijke uitleg; `/tgttos editmap <id> variants shove` beperkt een map.
- [ ] **Finish controleren (nieuw):** bij `strict` of `require-checkpoints: true` telt de finish pas als je alle checkpoints hebt geraakt, met een melding welke ontbreekt.
- [ ] Setup via `/kmcsetup`, minstens 1 map; start met ≥4 spelers → "5 maps".
- [ ] Iedereen start naast elkaar op de eerste map (ook bij meer spelers dan startpunten). ↻ Wat bedoelde je met "met alle spelers tegelijk"? Noteer wat je ziet.
- [ ] Eerste finishers krijgen medailles; KMC-punten pas aan het einde; 50% klaar → aftelling van 1 minuut; DNF zonder punten.
- [ ] Fog of War (15%), Speed II voor de voorlaatste, bossbar met de leider, actionbar "KOPLOPER" of "-Xm".
- [ ] Einduitslag top-5, team-finishbonus naar het team, terug naar de lobby.
- [ ] Maps: `/tgttos editmap <id>` met `finishpos1/2`, `addspawn` (×spelers), `addcheckpoint`, `voidy`; `/kmcvalidate` weigert een map zonder finish of spawns.
- [ ] Een game = `game.maps-per-game` maps (5) met 8 s pauze ertussen; de KMC-punten komen pas na de laatste map; de zijbalk of bossbar laat zien welke map het is.
- [ ] Vallen onder de `voidy` van de map: terug naar je laatste checkpoint (of de start), geen eliminatie, de klok loopt door; zonder `voidy` geen val-respawn.
- [ ] `finish-threshold-percent` (50%): als de helft over de streep is start de aftelling van `finish-countdown-seconds` (60 s) voor de rest; `max-map-seconds` (180) forceert hem als niemand de 50% haalt. Probeer kleinere waarden om het snel te zien.
- [ ] Rubber-banding: de speler die het verst van de finish is krijgt kort Speed II (alleen bij 3+ racers, `rubber-banding: false` zet het uit); Fog of War met `fog-of-war-chance` (zet op 1.0 om hem te zien, 0 = nooit).
- [ ] **Punten per actie (nieuw systeem):** de uitlegkaart noemt dezelfde acties en bedragen als `docs/PUNTEN-VOORSTEL.md`, hoofdstuk 5. Doe elke actie één keer: je ziet hem meteen, en aan het eind wordt alles uitbetaald.

**Wereldregels van deze game**
- [ ] **Blokken:** niets te breken of te plaatsen op de maps. **PvP/schade:** geen (race); valschade uit. **Mobs:** geen.
- [ ] **Grens:** `voidy` per map zet je terug op je laatste checkpoint; zonder `voidy` kun je dus echt vallen: test een map zonder.

- [ ] **Map-editor (`/tgttos edit <id>`):** je hotbar krijgt 6 gereedschappen: blaze rod (spawn, sneak = laatste weg), lodestone (checkpoint), gouden bijl (linksklik blok = finish hoek 1, rechtsklik blok = hoek 2, sneak + rechtsklik in de lucht = wissen), ender eye (void-hoogte op jouw Y), limoen (opslaan), rood (stoppen zonder opslaan); particles tonen spawns (groen), checkpoints (blauw), finishbox (geel) en void-vlak (paars), de actionbar toont het aantal; je inventaris komt terug na opslaan/stoppen/uitloggen; bestaande map eerst laden (`/tgttos edit glass`) en wijzigen werkt; na opslaan staat de map in `/tgttos listmaps`.

### TNT Tag
`/tnttag` · id `tnt_tag` · testen met `/kmctest tnt_tag`, daarna `/tnttag start dry`
- [ ] **Stad en klok (nieuw):** eerst `/kmctest tnt_tag rebuild confirm`. Rond de fabriek staat een stad; boven het midden hangt een klok met vier wijzerplaten. De wijzer gaat in één ronde rond, de laatste tien tellen wordt de klok rood. Kun je hem goed zien vanaf de vloer?
- [ ] **Ontploffing (nieuw):** een paddenstoelwolk van blokken, een drukgolf die je wegduwt, ruiten die breken en de naam van de speler in rook. Duwt de golf te hard: `show.blast-push`.
- [ ] **Hartslag en tikken (nieuw):** hoe dichter bij een bom, hoe sneller je hart; je hoort de bom tikken uit de goede richting. Niet te druk?
- [ ] **Draadknipper (nieuw):** in rondes met twee of meer bommen krijgt één speler hem. Rechtsklik op een bomdrager, kies een draad: twee zijn goed, bij de derde heb jij de bom. Kan dit met twee mensen die rennen?
- [ ] **Nepbom (nieuw):** met meer dan zeven spelers is er soms een extra bom met alleen confetti (`variants.fake-bomb-chance`).
- [ ] **Onzichtbare bom (nieuw):** vanaf ronde 2 soms een ronde zonder gloed en TNT-hoofd: alleen luisteren (`variants.invisible-bomb-chance`). Is dat eerlijk?
- [ ] **Sirene en onweer (nieuw):** `/tnttag chaos siren` (iedereen tien tellen zichtbaar, rode zoeklichten) en `/tnttag chaos storm` (nacht, regen, bliksem, alle lampen uit).

**Voorbereiding**
- [ ] **Nieuwe testarena:** `/kmctest tnt_tag rebuild` bouwt de vuurwerkfabriek (59x59, loopbrug rondom, 32 startplekken). Let op plekken waar een achtervolging vastloopt.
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
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`).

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
- [ ] **Clutch (nieuw):** doorgeven in de laatste 3 s geeft extra punten, hoogstens één keer per ronde.
- [ ] Setup via `/kmcsetup`; bom doorgeven door te raken; nieuwe game start met volle border.
- [ ] Chaos-events: Low Gravity, Speed Frenzy, Darkness, Tracker Failure, Teleport Madness, Shrinking Arena; **Double Trouble geeft meteen minstens 2 extra bommen**.
- [ ] Powerups; de **decoy** rent binnen een vierkant van 3×3 rond en laat een klap verloren gaan.
- [ ] Final Showdown (2 spelers) neemt het krimpen over; uitschakeling toont de plek `(n)`.
- [ ] Setup: `/tnttag` spawns, powerup-plekken (`addpowerup`), arena-straal; zonder powerup-plekken verschijnen er geen powerups.
- [ ] Aantal bommen: 2 in het begin (`tnt-holders-base`), 1 bij ≤7 levend en in de showdown; rondetijden 30 / 28 / 26 / 24 / 20 s (`round-timers`), 4 s pauze.
- [ ] Doorgeven: slaan of binnen 1,6 blok (`tag-range`), pas-cooldown 1,2 s tegen heen-en-weer; de bomdrager heeft een TNT-helm en gloeit.
- [ ] De arena krimpt na elke ronde ~8% (`progressive-shrink-percent`) tot minimaal straal 12; in de Final Showdown (2 spelers) 15 s per ronde en een krimpende border van 25 s.
- [ ] Chaos-events elke 60–90 s (`chaos.*`, ook `enabled: false`); powerups elke 12 s.
- [ ] **Punten per actie (nieuw systeem):** de uitlegkaart noemt dezelfde acties en bedragen als `docs/PUNTEN-VOORSTEL.md`, hoofdstuk 5. Doe elke actie één keer: je ziet hem meteen, en aan het eind wordt alles uitbetaald.

**Wereldregels van deze game**
- [ ] **Blokken:** breken en plaatsen geblokkeerd. **PvP:** een klap geeft alleen de bom door (geen echte schade, ook niet bij de bomdrager); TNT-helm kan niet af.
- [ ] **Border/grens:** de arena krimpt per ronde en bij de showdown; wie buiten de border komt, krijgt schade of wordt teruggezet; `void-y` = eruit. **Items:** powerups werken en verdwijnen na gebruik; droppen en wisselen kan niet. **Mobs:** geen.

### SkyWars
`/skywars` · id `team_skywars` · testen met `/kmctest team_skywars`, daarna `/skywars start dry`

**De lucht (nieuw, `show.*`)** — meteen starten met `/sw chaos turn|moon|collide`
- [ ] **Storm:** tot het gevecht begint hangen er donkere wolken met regen; bij de start waaien ze weg en zie je de andere eilanden. Kun je het kitmenu en je eigen eiland nog goed zien?
- [ ] **Draaiende ring:** na 75 en 205 seconden schuift elke rots een plek op. Ga op een rots staan: rijd je soepel mee, en kun je daarna meteen weer lopen? De kist moet met inhoud meegaan.
- [ ] **Maan:** komt steeds dichterbij en breekt na 150 seconden; de brokken worden nieuwe eilanden met een goede kist. Kun je erheen bouwen?
- [ ] **Botsing:** na 260 seconden schuiven alle eilanden tegen elkaar. Voelt het meerijden goed, zit niemand vast in een blok, en zijn je bruggen op je eiland er nog? Losse bruggen tussen eilanden blijven staan waar ze stonden.
- [ ] **Krimpende rand:** begint pas na de botsing. Staat de arena-rand dan goed om het slagveld?
- [ ] **Vallende ster:** wie in de diepte valt trekt als ster in teamkleur door de lucht.

**Voorbereiding**
- [ ] **Nieuwe testarena:** `/kmctest skywars rebuild` bouwt acht thema-eilanden (elk drie kisten en vier startplekken), acht rotsen met een kist en een tempel in het midden met acht kisten. Kijk of alle eilanden even eerlijk spelen en of je de rotsen met de blokken uit je eigen kisten haalt.
- [ ] **Map hersteld:** bouw bruggen, hak gaten en giet water uit. Na de game is alles weg en staat de map er weer zoals ervoor.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.
- [ ] **Setup en validatie:** `/kmcvalidate` en `/skywars validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest team_skywars` maakt of valideert de arena in de eigen void-wereld, `/skywars start dry` speelt de game zonder punten te boeken en zonder fouten.

**Start en presentatie**
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **3 rondes:** de game wordt 3 keer achter elkaar gespeeld (`series.rounds: 3`, pauze `series.break-seconds` 12 s); na ronde 1 en 2 verschijnt "RONDE x/3 VOORBIJ" met de winnaar, daarna start de volgende ronde met alleen de countdown (geen intro, flyover, tutorial of host); de punten van elke ronde tellen voor een derde (`PointScale`), zodat de hele serie evenveel waard is als één game (controleer in de tablist en de uitsplitsing); pas na ronde 3 komen de eindstand, GG en het leaderboard; `/<game> stop` of `/kmcgame forceskip` midden in de serie stopt hem helemaal (geen volgende ronde).
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/skywars stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`).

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
- [ ] **Gelijke loot (nieuw):** alle teameilanden hebben samen precies dezelfde spullen; met `loot.seed` ingevuld elke game hetzelfde.
- [ ] **Opdrachten (nieuw):** na 40 s krijgen alle teams dezelfde opdracht (kill, kisten, midden, eiland bezoeken of bouwen); het eerste team krijgt de grote levering, de anderen de kleine. Forceren: `/skywars chaos contract`.
- [ ] Eilanden per team, kisten pas open na de start, void-kills; assist-punten; deathmatch; plek bij uitschakeling.
- [ ] **Kistvulling:** drie tiers: eiland-kisten (basis), mid-ring-kisten en middenkisten (beter); 3–7 items per kist (`loot.min/max-items-per-chest`); alle kisten zijn gevuld bij de start en dicht tot het spel begint.
- [ ] **Kistbalans:** open per tier een paar kisten: de middelste zijn merkbaar beter dan de eilandkisten, niemand start zonder bruikbaar wapen of blokken; pas `loot.island/mid-ring/middle` aan en test opnieuw.
- [ ] **Kist-herstock:** staat standaard uit (`game.chest-restock-seconds: 0`); zet hem op 60 en alle kisten worden elke minuut opnieuw gevuld.
- [ ] Opening: countdown, daarna 10 s grace zonder PvP waarin kisten al open kunnen (`game.grace-seconds`).
- [ ] Border: de deeltjesring krijgt schade buiten de ring vanaf PvP-start en krimpt naar `border-min-radius` (8); deathmatch na 360 s: iedereen die leeft gloeit en de ring (40 blokken, 0,5 per seconde, schade 2 per seconde) sluit.
- [ ] Punten: voor uitschakelingen, assists en je plek; de bedragen staan in `docs/PUNTEN.md`. Bij de tijdslimiet telt eerst wie nog leeft, dan het aantal kills.
- [ ] Vallen onder `void-y` = eruit met kill-credit aan de laatste aanvaller; eilanden per team (`arena.islands`) kloppen met de teams; spelers zonder team doen niet mee.

**Wereldregels van deze game**

- [ ] **SkyWars kits (`kits.*`):** tijdens de intro opent een kitmenu (ridder, boogschutter, bouwer, verkenner, medic); wie niet kiest krijgt een willekeurige kit; bij de start van het gevecht zit de kit in je inventaris (ridder: steen-zwaard + maliënborst, boogschutter: Power-boog + pijlen, bouwer: 128 blokken + houweel, verkenner: enderpearl + Feather-Falling-laarzen, medic: gouden appels); `kits.enabled: false` zet het uit.
- [ ] **Blokken:** kisten kunnen niet geplaatst worden; TNT wordt meteen primed bij plaatsen; breken/overig plaatsen: controleer dat het gedrag klopt met wat je wilt (kun je bruggen bouwen?) en noteer het.
- [ ] **PvP:** uit in countdown en grace (10 s), daarna aan; valschade uit tot PvP; kill-credit voor de laatste aanvaller bij een void-val. **Mobs:** geen. **Items:** ender pearls en bogen werken, kisten pas open na de start.
- [ ] **Border:** de deeltjesring doet schade buiten de ring; void-kills onder `void-y`; keep-inventory uit.

### Spleef
`/spleef` · id `spleef_teams` · testen met `/kmctest spleef_teams`, daarna `/spleef start dry`
- [ ] **IJspaleis (nieuw):** eerst `/kmctest spleef_teams rebuild confirm`. Zuilen, bogen, gangen en een ijstroon; elke ronde van de serie een andere kleur.
- [ ] **Draaiende vloer (nieuw):** na 35 seconden draait de vloer met de meeste spelers een kwartslag, met gaten en al. Blijf je soepel meedraaien, ook als je loopt? Voelt het schokkerig: `turning.seconds` hoger.
- [ ] **IJspegels (nieuw):** de schaduw groeit, daarna valt de pegel en slaat hij een gat. Genoeg tijd om weg te lopen?
- [ ] **IJsboor (nieuw):** rechtsklik boort een rechte geul van 20 blokken, nooit onder jezelf.
- [ ] **Vlammenwerper (nieuw):** rechtsklik ingedrukt houden smelt de vloer voor je; na 4 seconden is hij leeg.
- [ ] **Schaatsen (nieuw):** 10 seconden snel, maar moeilijk te remmen. Leuk of onbestuurbaar?

**Voorbereiding**
- [ ] **Nieuwe testarena:** `/kmctest spleef_teams rebuild` bouwt de ijsgrot met drie vloeren van 39x39 en 32 startplekken. Controleer dat je met geen enkele powerup de wand kunt halen.
- [ ] **Setup en validatie:** `/kmcvalidate` en `/spleef validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest spleef_teams` maakt of valideert de arena in de eigen void-wereld, `/spleef start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **3 rondes:** de game wordt 3 keer achter elkaar gespeeld (`series.rounds: 3`, pauze `series.break-seconds` 12 s); na ronde 1 en 2 verschijnt "RONDE x/3 VOORBIJ" met de winnaar, daarna start de volgende ronde met alleen de countdown (geen intro, flyover, tutorial of host); de punten van elke ronde tellen voor een derde (`PointScale`), zodat de hele serie evenveel waard is als één game (controleer in de tablist en de uitsplitsing); pas na ronde 3 komen de eindstand, GG en het leaderboard; `/<game> stop` of `/kmcgame forceskip` midden in de serie stopt hem helemaal (geen volgende ronde).
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).
- [ ] **Opruimen:** Na het einde, na `/spleef stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.
- [ ] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`).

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
- [ ] **Punten per actie (nieuw systeem):** de uitlegkaart noemt dezelfde acties en bedragen als `docs/PUNTEN-VOORSTEL.md`, hoofdstuk 5. Doe elke actie één keer: je ziet hem meteen, en aan het eind wordt alles uitbetaald.

**Wereldregels van deze game**
- [ ] **Blokken:** alleen de vloer van `game.floor-material` met de schep; niets plaatsen; andere blokken breken kan niet. **PvP:** geen directe schade; sneeuwballen duwen alleen terug (knockback 1,5, geen schade).
- [ ] **Grens:** `void-y` = eruit; vloer in alle lagen wordt hersteld; **Mobs:** geen. **Items:** schep is niet te droppen of te verliezen.

- [ ] **Spleef speciale blokken (`game.special-blocks`):** ongeveer 10% van de sneeuwblokken is packed ice (2 slagen) en 4% blue ice (3 slagen); een slag zonder breken laat deeltjes + geluid zien; na een ronde/herstel komt de mix opnieuw; zonder sectie is de vloer gewoon sneeuw.

- [ ] **Spleef-bom (`powerups.weights.bomb`):** af en toe ligt er een TNT-item "Floor Bomb" op de vloer; oppakken geeft een Vloerbom in je inventaris; rechtsklik op de vloer (binnen `bomb-range`) haalt een 3×3-stuk weg, behalve de blokken vlak onder jezelf; kill-credit werkt zoals bij graven; werkt alleen in de actieve fase.

### QuakeCraft
`/qc` · id `quake_craft` · testen met `/kmctest quake_craft`, daarna `/qc start dry`

**De hal leeft (nieuw, `show.*` en `variants.*`)** — meteen starten met `/qc event <naam>`
- [ ] **Schot en treffer:** de straal blijft even branden, wie geraakt is valt uiteen in lichtblokjes en je naam komt in neon op de muur. Zit het niet in de weg bij het mikken?
- [ ] **Oververhitting:** met snelvuur wordt je wapen rood en valt het even uit; met gewoon schieten nooit.
- [ ] **Terugslag:** met het hagelgeweer of de bazooka naar beneden schieten laat je springen.
- [ ] **Ver schot:** vanaf 30, 45 en 60 blokken krijg je meer punten.
- [ ] **Zaal verandert (`moon|overdrive|bounce|exposed`):** kleur en regel wisselen een halve minuut. Snap je de regel uit de titel?
- [ ] **Donker (`dark`) en glitch (`glitch`):** het licht gaat per kwart uit en schoten verlichten de hal. Is het nog speelbaar?
- [ ] **Trein (`train`):** hoor en zie je hem op tijd aankomen? Hij gooit je weg, maar je gaat niet dood.
- [ ] **Nieuw wapen na elke treffer (`arsenal`) en lichtmotoren (`cycles`):** een van de twee is ronde 2. Bij de motoren stuur je met kijken, W is sneller en S langzamer; de muren van andere teams zijn dodelijk. Voelt het sturen goed?

**Voorbereiding**
- [ ] **Nieuwe testarena:** `/kmctest quake_craft rebuild` bouwt de TRON-hal (67x67, drie verdiepingen, 48 startplekken). Kijk of de blauwe en oranje printbanen licht geven, of elke groene jump pad je omhoog brengt als je naar het platform kijkt, en of niemand buiten de hal kan komen.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.
- [ ] **Setup en validatie:** `/kmcvalidate` en `/qc validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest quake_craft` maakt of valideert de arena in de eigen void-wereld, `/qc start dry` speelt de game zonder punten te boeken en zonder fouten.

**Start en presentatie**
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).
- [ ] **Einde en uitslag (GG alleen voor jezelf):** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/qc stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.
- [ ] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`).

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
- [ ] **Eerlijke powerups (nieuw):** een lichtzuil in de kleur van de zeldzaamheid kondigt 3 s vooraf aan waar iets komt; sterke pas na 40 s; er komt niets zolang iemand er bovenop staat (hoogstens 10 s).
- [ ] **Jumppads per pad**: `/qc setjumppad laag|middel|hoog|mega` (of een getal, optioneel + forward) zet een pad met eigen hoogte; `/qc editjumppad <hoogte|preset>` past de pad waar je op staat aan; `/qc jumppadpresets` en `/qc listjumppads` tonen de hoogtes. Mix een pad van 3 en een van 10 en kijk of ze echt zo hoog gaan (de hoogte is nu de echte piek, dus bestaande pads blijven zoals ze waren).
- [ ] Setup: `/qc setworld`, `setspawn` (meerdere), `setpowerup <naam>`, `setjumppad`; `/qc status` toont de gereedheid.
- [ ] **3 rondes:** een match is `game.rounds` (3) rondes van `game.round-duration-seconds` (180 s) of tot iemand `game.kill-target` (12) kills in die ronde heeft; tussen de rondes 8 s pauze met titel, de beste van de ronde krijgt `points.round-win` (30), iedereen start de nieuwe ronde met een schone loadout op een veilige plek; de eindstand telt alle kills van alle rondes (sidebar toont "Ronde x/3"). Daarnaast de oude regels: eerste tot `game.kill-target` (25) kills of de meeste na 600 s; respawn na `game.respawn-delay-seconds` op een veilige plek ver van vijanden, 2 s spawn-bescherming; de railgun heeft een cooldown van 1500 ms (actiebalk bij te vroeg schieten).
- [ ] Treffers: teamgenoten raken en tellen niet; headshot en gewone kill geven de punten uit `points.yml`, revenge-bonus binnen 10 s, killstreaks (`killstreaks.*`) geven een bonus en een bericht; de hit-melding noemt het wapen in je taal (`qc.weapon.*`).
- [ ] Alle oude wapens met `/qc give <naam>`: sniper, shotgun, machine_gun, grenade, bazooka, airstrike, proximity_mine, smoke_bomb, freeze_grenade, flashbang, recon_dart, impulse_cannon, jump_pad_grenade, grapple, hologram_decoy, speed. Elk heeft de juiste gebruiken, geluid en effect, en na het laatste gebruik verdwijnt het item.
- [ ] Railgun, powerups, hologram-decoy (de railgun pakt hem, geen kill), respawn met bescherming, automatische overtime bij gelijkspel.
- [ ] **Nacht**: tijdens de match is het het donkerste van de nacht (tijd 18000, blijft staan); na de game staat de wereldtijd weer zoals hij was. `game.fixed-time: -1` laat de tijd met rust.
- [ ] **Mimic Device is weg** (niet meer te vinden, `/qc give mimic_device` kent hem niet).
- [ ] **Nieuwe wapens** (`/qc give <naam>`): `blink` (teleporteert vooruit, stopt voor een muur, nooit in een blok), `switcheroo` (richt op een vijand, jullie wisselen van plek, teamgenoten niet), `gravity_well` (zwart gat waar je kijkt, trekt vijanden ~4 s naar het midden, jou en teamgenoten niet). Een misser kost geen gebruik.
- [ ] **Nieuwe buffs** (pak ze op, ze staan ook in `/qc give`): `shield` (vangt één treffer op: geen kill, "Je shield ving de treffer op!"), `high_jump`, `cloak` (onzichtbaar, gloeien onthult je), `rapid_fire` (alle cooldowns half). Alle buffs eindigen bij je dood. Kansen staan in `powerup-spawning.weights`.
- [ ] **Quakecraft hardbugs:** met je hand of een ander item slaan doet niets (geen schade, geen knockback); honger blijft vol; na een kill/dood krijg je GEEN "klik hier of typ kmcspec"-melding (snelle respawn); de killmelding en killstreak-melding eindigen met de punten in goud, bijv. `(+10)`.
- [ ] Powerup-spawner: de items gloeien en tonen hun naam, verschijnen op de `/qc setpowerup`-plekken volgens `powerup-spawning.weights`, en verdwijnen na het oppakken tot de volgende ronde.
- [ ] Eindstand: ranglijst op kills, dan minste doden; overtime bij gelijkspel; punten per kill en per plek volgens `docs/PUNTEN.md`, geen dubbele boeking.

**Wereldregels van deze game**

- [ ] **Quake-bounty (`bounty.*`):** vanaf 3 kills achter elkaar krijgt een speler een gloed en een melding aan iedereen; wie hem doodt krijgt 20 punten + 5 per kill erboven (max 80) en een melding; de gloed verdwijnt bij zijn dood en bij het einde van een ronde of game; `bounty.min-streak: 0` zet het uit.
- [ ] **PvP:** `world.setPVP(true)` tijdens de match en daarna teruggezet naar de oude waarde; schade komt alleen van wapens (geen melee, geen valschade); teamgenoten raken en tellen niet.
- [ ] **Blokken:** niets breken of plaatsen (ook geen rails/grapple-gaten); jump pads en grenades laten geen blijvende blokken achter. **Mobs:** geen. **Tijd/weer:** nacht (18000) en daarna terug. **Items:** wapens zijn niet te droppen of te wisselen.
- [ ] **Grens:** vallen onder de arena = respawn met bescherming; **Ender pearls/chorus:** werken niet als ontsnapping.

**Gemeenschappelijk**
- [ ] Powerups verschijnen op de `/qc setpowerup`-plekken volgens `powerup-spawning.weights` (probeer ze met `/qc give <naam>` ook los); het item gloeit en toont zijn naam in je taal en kleur van de zeldzaamheid; oppakken kan alleen door een deelnemer die leeft (geen geest) en zet het item in hotbar-slot 2.
- [ ] Een powerup vervangt de vorige; elk gebruik telt af (de naam toont `[n]`), het item verdwijnt na het laatste gebruik; bij een dood is het weg; bij einde of `/qc stop` ruimt alles op (geen entities, mijnen, decoys, sneeuw/rook, pads).
- [ ] Teamgenoten raken niets van wat schade of een effect geeft; spawn-bescherming en geesten blijven buiten schot; geluid en deeltjes per wapen; elk wapen werkt ook als je het item snel achter elkaar gebruikt (cooldown).

**Basis**
- [ ] **Railgun:** altijd in slot 1; cooldown 1500 ms (actiebalk bij te vroeg), bereik 80, headshot geeft meer punten; geen schade aan teamgenoten.

**Wapens**
- [ ] **Sniper:** 3 gebruiken, cooldown 2 s, bereik 350 (`powerups.sniper.max-range`), tracer (`show-tracer`), headshot; schiet over een lange baan en raakt een doel op 300+ blokken.
- [ ] **Shotgun:** 5 gebruiken, 800 ms, meerdere kogels met spreiding (8°), bereik 25; dichtbij dodelijker.
- [ ] **Machine gun:** 25 gebruiken, salvo van 3 schoten per klik (`burst-count`), bereik 60; geen herhaalde klik nodig voor snelle vuurkracht.
- [ ] **Grenade:** 1 gebruik, lont 40 ticks, barst in 40 fragmenten (`powerups.grenade.ray-count`, eerst 18) in alle richtingen; raakt vijanden in de straal (geen teamgenoten); item is meteen weg.
- [ ] **Bazooka:** 2 gebruiken, 2,5 s cooldown, raket reist met 1,2 blok per tick, ontploft op een blok of speler; blokken blijven heel.
- [ ] **Airstrike:** 1 gebruik, legendary: markeer een doel, na korte vertraging slaan raketten in (instant-kill in het gebied); zeldzaam (weight 3).
- [ ] **Proximity mine:** 2 gebruiken: plaatst een mijn die ontploft zodra een vijand dichtbij komt, niet voor teamgenoten; mijnen verdwijnen bij einde van de game.

**Controle en gadgets**
- [ ] **Smoke bomb:** 2 gebruiken, lont 20 ticks, rookwolk van 6 s (straal 4) die het zicht blokkeert.
- [ ] **Freeze grenade:** 2 gebruiken, 4 s, straal 4,5: vijanden worden trager en springen minder; geen schade.
- [ ] **Flashbang:** 2 gebruiken, lont 20 ticks: wie ernaar kijkt is 4 s blind (+ langzaam), iedereen in bereik gloeit 6 s; wie wegkijkt wordt niet verblind.
- [ ] **Recon dart:** 3 gebruiken, bereik 60: raak je een vijand dan gloeit hij 8 s door muren; een misser kost geen gebruik.
- [ ] **Impulse cannon:** 3 gebruiken, bereik 25, straal 5, rare: knockback-blast, ook om zelf te rocket-jumpen; doodt niet.
- [ ] **Jump pad grenade:** 2 gebruiken, lont 16 ticks: tijdelijke jump pad die iedereen kan gebruiken en daarna verdwijnt.
- [ ] **Grapple:** 5 gebruiken, bereik 30, cooldown 1 s: trekt je naar het blok waar je op richt; zonder blok in bereik gaat er niets af.

**Nieuw: mobiliteit en controle**
- [ ] **Blink:** 3 gebruiken, cooldown 1 s, `range` 14: teleporteert naar waar je kijkt, stopt voor een muur, nooit in een blok; geen ruimte = melding zonder gebruik te verliezen.
- [ ] **Switcheroo:** 2 gebruiken, bereik 40: wissel van plek met de vijand die je raakt, ieder behoudt zijn kijkrichting; teamgenoot of misser = melding zonder gebruik te verliezen.
- [ ] **Gravity well:** 2 gebruiken, bereik 30, straal 8, 4 s: zwart gat dat vijanden naar het midden trekt; jij en teamgenoten niet; geen schade; verdwijnt op tijd.

**Buffs (direct bij oppakken, geen item)**
- [ ] **Speed:** 15 s Speed III (`powerups.speed.amplifier: 2`); daarna weer je basis-Speed I.
- [ ] **Shield:** vangt precies één treffer op (geen kill, melding bij beide spelers), vervalt na 25 s.
- [ ] **High jump:** 20 s Jump Boost IV (~6 blokken).
- [ ] **Rapid fire:** 15 s alle cooldowns half (railgun en elk wapen).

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
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`).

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
- [ ] **Kamp en kanon (nieuw):** ga op een vakje in het kamp staan. Voelt de schietvlucht soepel, of schokt hij? Land je goed, en brengt de gouden plaat je terug?
- [ ] **Reuzenkaart (nieuw):** is hij vanuit elk land te zien en te lezen? Vliegt het item erheen, klapt het vakje om en schiet een volle rij een straal?
- [ ] **25 landen (nieuw):** vind je in elk land snel het item dat op de kaart staat? Wat je pakt groeit na 25 seconden terug.
- [ ] **Seizoenen en meteoor (nieuw):** probeer ze met `/bingo season <spring|summer|autumn|winter>` en `/bingo meteor`. Zie je de kleur over de wereld lopen? Geeft de gouden kern iets wat je team nog mist?
- [ ] **Eigen wereld:** `/bingo mode template` speelt weer in een kopie van je eigen wereld; `/bingo mode lands` zet de 25 landen terug. `/bingo settemplate` zet hem vanzelf op template.
- [ ] Met `/bingo mode template`: `/kmctest bingo_teams` maakt zelf een template-wereld (`bingo_test_template`, een gegenereerde survivalwereld; de eerste keer duurt even) en zet die + de spawn in de config; daarna start Bingo zonder "template ontbreekt" (`/kmcvalidate`). De wereld wordt per match gekopieerd en daarna weer verwijderd.
- [ ] Kaart met opdrachten; rij/kolom/volle kaart geeft punten; tegenstanders zien jouw voortgang niet; einde na de tijd.
- [ ] Setup (alleen template): `/bingo settemplate` (een verse survivalwereld) en `/bingo setspawn`; per match wordt de wereld gekopieerd (`bingo_game_<tijd>`), na afloop verwijderd en elk team staat veilig op de spawn.
- [ ] Spelregels: 15 minuten (`game.max-duration-seconds`), PvP uit, keep-inventory aan, iedereen start met gereedschap en eten (`lands.kit`; bij een template-wereld `starter-kit`) en het kaartboek.
- [ ] Kaart: 25 vakjes, één per land (bij een template-wereld uit `card.collect-pool`), voor elk team dezelfde items; de kaart-GUI toont voortgang van alleen jouw team.
- [ ] **Punten per actie (nieuw systeem):** de uitlegkaart noemt dezelfde acties en bedragen als `docs/PUNTEN-VOORSTEL.md`, hoofdstuk 5. Doe elke actie één keer: je ziet hem meteen, en aan het eind wordt alles uitbetaald.
- [ ] Bij het eind of `/bingo stop` is de tijdelijke wereld weg en staan alle spelers terug in de lobby.

**Wereldregels van deze game**
- [ ] **Blokken:** breken en plaatsen mag overal in de gekopieerde survivalwereld (nodig om te verzamelen); ook bomen, mijnen, water en lava; niets aan de lobby of een andere wereld.
- [ ] **PvP:** uit (`game.pvp-enabled: false`), ook geen schade tussen teams; geen vriendelijk vuur. **Mobs:** natuurlijke mobs spawnen (`DO_MOB_SPAWNING` aan): controleer dat het veilig genoeg is, dat geesten niet worden aangevallen en dat er na afloop niets blijft.
- [ ] **Border/grens:** kunnen spelers eindeloos ver lopen? Is er een border om de gekopieerde wereld of een maximum? Noteer wat je ziet. **Tijd/weer:** dagcyclus loopt, weer uit; keep-inventory aan (items blijven bij de dood).
- [ ] **Recepten:** alle vanilla recepten werken (`CraftItemEvent` telt voor de kaart); het receptenboek is bruikbaar zodat spelers kunnen opzoeken wat een item nodig heeft; een item craften dat niet op de kaart staat telt niet.

### Hole in the Wall
`/hitw` · id `hole_in_the_wall` · testen met `/kmctest hole_in_the_wall`, daarna `/hitw start dry`

**Voorbereiding**
- [ ] **Nieuwe testarena:** `/kmctest hole_in_the_wall rebuild` bouwt de tv-studio met zwembad, tribunes, camera's en een schermkubus. Controleer dat de muren nergens door de studio heen steken, dat je het kruis op de vloer (blauw zuid, rood west, groen noord, geel oost) snapt en dat de drukke tribunes de muren niet minder goed zichtbaar maken.
- [ ] **Setup en validatie:** `/kmcvalidate` en `/hitw validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest hole_in_the_wall` maakt of valideert de arena in de eigen void-wereld, `/hitw start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Laarzen-modus:** iedereen draagt laarzen in de kleur van zijn team (`boots-mode.enabled`); komt een andere speler binnen `boots-mode.radius` (12) blokken, dan is zijn lichaam voor jou onzichtbaar en zie je alleen zijn laarzen (ze volgen hem vloeiend); verder weg is hij weer een gewone speler; geesten (uitgeschakelden) blijven door het geestensysteem verborgen; na de game ziet iedereen iedereen weer en zijn alle laarzen-standaards weg.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Geest duwt niet en blijft onzichtbaar:** een geest van deze game (uitgeschakeld of gefinisht) duwt niemand weg, blijft onzichtbaar en vliegend tijdens lore-momenten, cutscenes en camera's, na een effect-clear en na een teleport; spelers duwen elkaar niet (`scoreboard.player-collision: false`, de knockback van de game blijft werken).
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/hitw stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** Disconnect midden in de game: geen crash of vastloper, de speler is uitgeschakeld of weggehaald en de game gaat door; komt hij terug, dan is hij een geest (onzichtbaar, vliegend) en kan hij niets mijnen, pakken of slaan tot de game voorbij is.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`).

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
- [ ] **Wipeout-baan (nieuw):** eerst `/kmctest skybound_sprint rebuild confirm`, anders houd je de oude walvisbaan. Een hindernisbaan boven een zwembad: rode stuiterballen, een muur met vuisten, een draaiende arm, slopershamers boven een balk, tegels die verdwijnen, hangende ringen naar de tweede helft en een glijbaan van 100 blokken naar de finish.
- [ ] **Rode ballen (nieuw):** bovenop landen gooit je naar de volgende bal, de zijkant raken gooit je in de modder. Lukt het na een paar keer oefenen? Te makkelijk of te moeilijk: `strength` en `up` per bal met `/sprint obstacle set`.
- [ ] **Vuisten, hamers en draaiarm (nieuw):** je ziet ze aankomen, ze raken je alleen als je ze echt raakt, en er is steeds genoeg tijd om erdoor te komen.
- [ ] **In de modder vallen (nieuw):** plons, terug naar je checkpoint met de tijdstraf, en tien seconden lang laat je een modderspoor achter.
- [ ] **Ringen (nieuw):** je pakt ze vanzelf als je ertegenaan springt; springen of sneaken laat los. Kom je zo van ring naar ring?
- [ ] **Deuren (nieuw):** per muur zijn sommige deuren geschilderd; die gooien je terug.
- [ ] **Boomstammen, lopende band, touwbrug en wip (nieuw):** ze nemen je mee zonder schokken, ook als je stilstaat.
- [ ] **Klimmuur en trampolines (nieuw):** stenen trillen voordat ze naar binnen gaan; één trampoline per rij is slap.
- [ ] **Laatste glijbaan (nieuw):** 100 blokken, met bochten. Blijf je erin?
- [ ] **Alles draait om en schuim (nieuw):** `/sprint event turn` en `/sprint event foam`.
- [ ] **Lengte van de baan (nieuw):** de baan is nu twee keer zo lang met 16 checkpoints (7 daarvan geven punten). Past hij nog in de speeltijd?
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
- [ ] **Wegvallen en terugkomen:** je staat weer bij je laatste checkpoint met je veer. De klok liep door en dat stuk telt niet als "zonder vallen". Was je al gefinisht, dan kijk je mee als geest. Val je weg tijdens de uitleg of het aftellen, dan doe je gewoon mee. Je bossbar en scorebord zijn er weer.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`).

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
- [ ] **Bewegende obstakels:** `/sprint obstacle add sweeper|slider|blink|punch|ball|hammer`, `list`, `set` en `remove`; een zwaaiarm duwt je, een schuifblok draagt je mee, knipperblokken worden rood voordat ze verdwijnen; iedereen ziet ze op hetzelfde moment op dezelfde plek.
- [ ] `/kmctest skybound_sprint` bouwt de baan met 32 startplekken, 7 checkpoints en 2 kortere routes; `/sprint validate` zegt "geldig".
- [ ] Checkpoints alleen in volgorde: een later checkpoint betreden zonder het vorige geeft "Eerst checkpoint n!"; de finish weigert zonder alle checkpoints; elk checkpoint betaalt maar één keer.
- [ ] Paarse tegels: erop staan schiet je in de kijkrichting van de tegel (cooldown, rook + geluid): bij de vuisten bovenop de muur, na de hamers naar het hoge deel; geen manier om checkpoints over te slaan.
- [ ] Kortere route en bonusplek betalen elk eenmalig; in het water → terug naar je laatste checkpoint, 5 s straf, kort stilstaan; de veer (hotbar 9) werkt met 3 s straf en een wachttijd.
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
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`).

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
- [ ] **Punten per actie (nieuw systeem):** de uitlegkaart noemt dezelfde acties en bedragen als `docs/PUNTEN-VOORSTEL.md`, hoofdstuk 5. Doe elke actie één keer: je ziet hem meteen, en aan het eind wordt alles uitbetaald.

**Wereldregels van deze game**
- [ ] **Blokken:** niets te breken of te plaatsen. **PvP:** geen (race), nametags verborgen. **Mobs:** geen.
- [ ] **Items/effecten:** effect-blokken geven hun effect en uitrusting en alles wordt bij een checkpoint of terugsprong weer verwijderd; elytra alleen via de elytra-blokken (of de starter-elytra als de config dat zegt); **Grens:** uit de baan vallen = terug naar je laatste checkpoint.

- [ ] **Adventure Escape nieuwe effectblokken:** blauw (launch pad: schiet je vooruit en omhoog met slow fall), roze (bounce recht omhoog), geel (speed II + jump II 8 s), magenta (modder: Slowness III, 3 s) en zwart (Darkness 4 s); de `/kmctest adventure_escape`-rij toont ze allemaal; een checkpoint wist de effecten weer.

- [ ] **Adventure Escape-shortcuts (`/ae shortcut add <id> <vanaf> <naar>`, `pos1`/`pos2`, `list`, `remove`):** een poort op een kortere route die de checkpoints tussen "vanaf" en "naar" overslaat; alleen als je net "vanaf" gepasseerd bent (0 = begin van de ronde); daarna is "naar" je volgende; de finish telt pas als je alle checkpoints (ook de overgeslagen) hebt; `list` meldt een poort die niet af is; een poort op een andere plek in de volgorde doet niets.

### Formula MC
`/fmc` · id `formula_mc` · testen met `/kmctest formula_mc`, daarna `/fmc start dry`

**Voorbereiding**
- [ ] **Nieuwe testarena:** `/kmctest formula_mc rebuild` bouwt Zandvoort (hoofdbaan), het winkelcentrum en Neon City naast elkaar. Rijd op alle drie (`/fmc select zandvoort|mall|test`) en let op of de bochten op volle snelheid te sturen zijn, vooral de Hugenholtzbocht
- [ ] **Andere baan:** ongeveer drie op de tien races gaan naar een andere baan dan de gekozen baan (`variant-chance`)
- [ ] **Gevoel van snelheid:** wijder beeld, strepen, motorgeluid per versnelling, vonken bij het driften, spetters in de regen en trillen langs de rand. Wordt iemand er misselijk van? Alles kan los uit onder `show:`
- [ ] **Gloed en vlam:** licht in teamkleur onder elke auto en een vlam uit de uitlaat als je iemand inhaalt
- [ ] **Safetycar:** `/fmc show safety` tijdens een race: niemand komt erlangs, het veld schuift in elkaar en daarna is het weer groen. Voelt het afremmen soepel?
- [ ] **Rond de baan:** teamvlaggen, vlaggenman, groot scherm met de tussenstand, commentator bij het inhalen en vliegtuigen met rook (`/fmc show planes`)
- [ ] **Nachtrace:** `/fmc weather night`: de lampen gaan langs de baan één voor één aan
- [ ] **Ereronde en podium:** de winnaar rijdt in een open auto, daarna staan de eerste drie op het podium; rechtsklik = spuiten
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
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`).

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
- [ ] Boost pad en item box geven echt snelheid; stun en schild werken; `/fmc weather rain`; `/kmcspec` na de finish; punten Adventure Escape-stijl; baanrecord via `/kmctrack`.
- [ ] Setup `/fmc`: `create`, `spawn add` (grid), `pos1/pos2` + `line` + `cp add` (checkpoints in vaste volgorde), `reset`, `laps`; `/fmc help` en `/kmcvalidate` kloppen.
- [ ] Kwalificatie: 180 s (`qualifying.max-seconds`), geen botsingen, de snelste ronde telt, resterende tijd in de chat op 120 / 60 / 30 / 10 s; pole-bonus 10; trage rijders starten achteraan; 5 s countdown naar de race.
- [ ] Race: ronde-detectie met `min-lap-seconds` 4 (geen sluiproutes), teleport-controle (`max-teleport-step`), vastzitten 8 s = teruggezet op de baan, 60 s na de eerste finisher voor de rest (`finish-grace-seconds`), 900 s max.
- [ ] Weer per race (`weather.*`): CLEAR / RAIN / STORM / NIGHT met extra remming bij regen en storm; `/fmc weather auto|clear|rain|storm|night`.
- [ ] Boost pads (`/fmc pad add`, of `boost.pad-material`) en item boxes (`/fmc box add`: TURBO, SHIELD, BLIND, STUN; rechtsklik in hotbar-slot 5); respawn van een box 6 s.
- [ ] Andere boten zijn pas zichtbaar binnen 10 blokken (`visibility.radius`); bootsoort `boat.type`; stap-assist en `work-on-land`.
- [ ] **Punten per actie (nieuw systeem):** de uitlegkaart noemt dezelfde acties en bedragen als `docs/PUNTEN-VOORSTEL.md`, hoofdstuk 5. Doe elke actie één keer: je ziet hem meteen, en aan het eind wordt alles uitbetaald.

**Wereldregels van deze game**
- [ ] **Blokken:** niets te breken of te plaatsen; boten rijden op ijs en land (`work-on-land`). **PvP/schade:** geen schade; boten botsen tijdens de race wel maar niet in de kwalificatie; stun/blind/schild alleen via item boxes.
- [ ] **Grens:** vastzitten 8 s of buiten de baan = terug op de baan (`/fmc reset`); teleport-misbruik krijgt geen checkpoint; weer en nacht zijn alleen visueel plus remming. **Mobs:** geen.

### Knockout Kings (`/knockout`)
`/knockout` · id `knockout_kings` · testen met `/kmctest knockout_kings`, daarna `/knockout start dry`

**Voorbereiding**
- [ ] **Nieuwe testarena:** `/kmctest knockout_kings rebuild` bouwt het platform van 39x39 in een vulkaan. Controleer dat je de vloer en de rand goed ziet, dat je op de kettingen buiten het platform af bent, en dat bij de verdwijnende vloer echte gaten ontstaan (geen kuilen).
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
- [ ] **Wegvallen en terugkomen:** je staat weer op het platform met je stok en bent even beschermd. Viel je binnen 3 seconden na een klap weg, dan telt dat als neergaan: de ander krijgt de punten en jij wacht eerst. Val je weg tijdens de uitleg of het aftellen, dan doe je gewoon mee. Je bossbar en scorebord zijn er weer.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`).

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
- [ ] **Nieuwe testarena:** draai `/kmctest knockout_kings rebuild`; er staan nu vier rubberen palen op de ring.
- [ ] **Percentage (nieuw):** elke klap verhoogt het getal boven je hoofd; hoe hoger, hoe verder je vliegt. Voelt 0%, 100% en 200% goed? Instellen: `game.percent`.
- [ ] **Zware klap (nieuw):** alles staat heel even stil, er komt een schokgolf en een scheur, en dan vlieg je met een rookspoor weg.
- [ ] **Terugkaatsen (nieuw):** wie tegen een paal of muur vliegt, stuitert terug.
- [ ] **Elke ronde een ander wapen (nieuw):** stok, hengel (trekt naar je toe), koekenpan, reuzenhamer (traag en hard) en kussen (zacht en snel). De mepvis ligt soms op het platform. Zijn ze allemaal leuk?
- [ ] **Kanon (nieuw):** na een val kijk je van boven waar je wilt landen; een groene ring laat de plek zien. Land je daar ook echt?
- [ ] **Kroon (nieuw):** de speler met de meeste punten draagt een kroon met een lichtbundel erboven.
- [ ] **Events (nieuw):** probeer ze met `/knockout event wind`, `tilt`, `sheep` en `dark`. Is de duw van wind en kantelen sterk genoeg, maar te houden?
- [ ] **De ring breekt (nieuw):** `/knockout chaos vanishing_platforms` (vulkaan schudt), `record_player` (ring draait en neemt je mee), `split` (breekt in tweeën, de heuvel wisselt van helft) en `shrinking_arena` (rand valt eraf).
- [ ] Knockback voelt goed, val = eliminatie voor de laatste aanvaller, farm-limiet.
- [ ] Setup `/knockout`: `world`, `pos1/pos2` + `platform`, `spawn add`, `respawn add`, `killy`; `validate` en `start [dry]`.
- [ ] Ronde-opzet: 3 rondes van 90 s, 8 s pauze; in de laatste 15 s geen respawn meer (sudden death); respawn 3 s en 3 s spawnbescherming; teamgenoten raken elkaar niet (`friendly-fire: false`).
- [ ] Knockback 1,15 / 0,42 met 8 ticks cooldown per slag; een val telt als eliminatie voor de aanvaller van de laatste 6 s, een assist krijgt zijn deel.
- [ ] Anti-farm: dezelfde speler dezelfde slachtoffer maar 1× binnen 20 s laten tellen; `tie-mode` ALL of SHARE bij meerdere rondewinnaars.
- [ ] Modifiers: ronde 1 heeft altijd de schuddende vulkaan, daarna komen de andere in willekeurige volgorde (`game.modifiers`).
- [ ] **Punten per actie (nieuw systeem):** de uitlegkaart noemt dezelfde acties en bedragen als `docs/PUNTEN-VOORSTEL.md`, hoofdstuk 5. Doe elke actie één keer: je ziet hem meteen, en aan het eind wordt alles uitbetaald.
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
- [ ] **Nieuwe testarena:** `/kmctest crafting_countdown rebuild` bouwt de klokkentoren: een stapel op elk uur van de klok en acht kraampjes. Controleer dat de stapels elkaar niet raken, dat je makkelijk bij de ton, de werkbank en de teamkist komt en dat je niet over de rand kunt.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.
- [ ] **Setup en validatie:** `/kmcvalidate` en `/craftcountdown validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest crafting_countdown` maakt of valideert de arena in de eigen void-wereld, `/craftcountdown start dry` speelt de game zonder punten te boeken en zonder fouten.

**Start en presentatie**
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/craftcountdown stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** je staat bij je eigen inleverpunt, met alles wat je bij je had. Val je weg tijdens de uitleg of het aftellen, dan doe je gewoon mee. Je bossbar en scorebord zijn er weer.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`).

**Wereldregels**
- [ ] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [ ] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [ ] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [ ] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [ ] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [ ] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [ ] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [ ] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [ ] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [ ] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [ ] Pile-types (het blok dat een item voorstelt is per item instelbaar met `mound-blocks:`, bijv. `COBBLESTONE: STONE`; test hoeft niet): Houthakkers, Mijn, Boerderij, Mob-buit, Markt en Schatkamer elk met eigen items, `per-take`, voorraad en herstel (standaard +16 per 15 s, Schatkamer +4); `/craftcountdown pile types|list|remove|clear`.
- [ ] **Mobs zonder AI (`pile-types.mobs.mobs`)**: bij elke Mob-buit-stapel staan een spin (touw), koe (leer), creeper (buskruit), skelet (bot) en schaap (witte wol) in een kring (`mobs.ring-radius`) in plaats van blokken; ze bewegen niet, maken geen geluid, een creeper ontploft nooit en ze zijn onkwetsbaar; elke klap geeft `mobs.yield-per-hit` (2) items van die soort (met een zwaard `sword-multiplier` 2×), maximaal elke 400 ms per speler en mob; je ziet deeltjes en de mob schrikt; vol (draaglimiet) geeft een melding; na het spel zijn alle mobs weg; de nieuwe bestellingen (witte tapijten, wit bed, schilderij) zijn te maken met de wol.
- [ ] **Nieuwe testarena:** draai `/kmctest crafting_countdown rebuild`; achter elk inleverpunt ligt nu een leeg bouwterrein met een geel-zwarte rand. Je kunt er tijdens de game niet op lopen.
- [ ] **Klanten (nieuw):** bij elke bestelling loopt een klant naar het inleverpunt. Boven zijn hoofd en op het bord staan een balk en een klok met zijn geduld. Loopt hij soepel en kijkt hij de goede kant op?
- [ ] **Dorpeling, heks en piglin:** de eerste is altijd een dorpeling. De heks neemt #2 pas aan als #1 compleet is. De piglin wacht 20 seconden langer als je hem een goudstaaf geeft (rechtsklik).
- [ ] **Boze klant:** laat het geduld aflopen. De machine rammelt en rookt, hij stampt scheuren in de vloer en loopt weg. Je verliest geen punten, wel je reeks; de spullen liggen in de teamkist en er komt een nieuwe klant.
- [ ] **Eerlijk geduld:** is de tijd haalbaar met 1, 2 en 4 spelers in een team? Te krap of te ruim: `customers.base-seconds` en `seconds-per-line` (0 = niemand loopt weg).
- [ ] **Machine (nieuw):** ingeleverde spullen vliegen de trechter in en worden gesmolten (metaal), geplet (hout en steen) of ingepakt (de rest). Daarna gaan ze over de band.
- [ ] **Bestelling groot in beeld (nieuw):** de items zweven groot boven het inleverpunt met aantal, naam en grondstoffen, voor iedereen in zijn eigen taal.
- [ ] **Fabriek (nieuw):** elke bestelling laat een onderdeel uit de lucht vallen: band, tandwielen, oven, verftank, leidingen, kraan, hal, dak, vlaggen, wereldbol. Na tien bestellingen worden onderdelen van goud. Na de game is alles weg.
- [ ] **Eigen arena:** houd 13 breed en 9 diep vrij achter elk inleverpunt, aan de kant weg van het midden. Is er geen plek, dan speelt dat team zonder werkplaats en staat er een melding in de console.
- [ ] `/kmctest crafting_countdown`: 8 inleverpunten (vaten) met een crafting table ernaast, 12 **bergen** van blokken (6 soorten) op een ring.
- [ ] Geen portable crafting table en geen menu: je mijnt de blokken van een berg met je houweel of bijl en elk blok geeft het item waar het voor staat; een weggehaald blok komt na 15 s terug (`piles.block-respawn-seconds`), behalve als er iemand in staat.
- [ ] Craft bij de crafting table bij je inleverpunt; rechtsklik op het inleverpunt van je team levert de bestelde gecraftte items in; een ander team zijn punt → melding.
- [ ] Bestelling compleet → opsplitsing (basis + items + snelheid + reeks), nieuwe bestelling, moeilijker na 3; reeks-bonus; laatste 30 s "LAATSTE FASE".
- [ ] Draaglimiet, geen onmogelijke bestellingen, `/craftcountdown validate`; na het spel zijn alle bergen weer weg (geen blokken of labels over).
- [ ] Duur 300 s met een aftelling in de laatste 30 s (`game.final-countdown-seconds`); een bestelling is nooit onmogelijk (grondstoffen liggen op minstens één berg).
- [ ] **Netherite-gereedschap, maximaal verbeterd**: elke speler heeft in de hotbar (slot 1-6) een Houweel met Fortuin III, een Houweel met Zijdeachtige aanraking, een Bijl, een Schop, een Hak (Fortuin III) en een Zwaard (Scherpte V, Looting III), allemaal onbreekbaar met Efficiency V; je kunt ze niet droppen of kwijtraken en een ontbrekend stuk komt vanzelf terug (elke 2 s).
- [ ] **Het juiste gereedschap loont (`tools.*`)**: een blok met het juiste gereedschap kapotslaan (erts met een houweel, hooi met de hak, hout met de bijl, zand met de schop, spinnenweb met het zwaard) geeft `tools.right-tool-multiplier` (2×) zoveel items als met het verkeerde; een Fortuin-houweel geeft op erts nog `fortune-multiplier` (1,5×) extra; Zijdeachtige aanraking verandert niets aan de items; het draaglimiet (128) blijft gelden.
- [ ] Draaglimiet 160 items totaal, cooldown 2 s per pick; `crafting.workbench-item` geeft/verbergt de draagbare werkbank.
- [ ] Bestellingen: `orders.active-per-team`, max 16 per regel, moeilijkheid stijgt met het aantal geleverde bestellingen; waarde per gecraft item (`value`) telt mee in de punten.
- [ ] Setup `/craftcountdown`: `world`, `station add` (per team, in team-volgorde), `pile add <type>`, `spawn add`, `validate`, `status`, `reload`.

**Wereldregels van deze game**
- [ ] **Blokken:** alleen de blokken van de bergen zijn te mijnen (met houweel of bijl) en groeien na ~15 s terug (niet als iemand erin staat); niets plaatsen; de crafting tables en inleverpunten kunnen niet gesloopt worden. **PvP/schade:** geen. **Mobs:** geen.
- [ ] **Recepten:** de bestelde items zijn te craften met de vanilla recepten (werkbank-item of tafel bij het inleverpunt); controleer dat **elk** besteld item echt te maken is met wat er op de bergen ligt (`/craftcountdown validate`), dat de bestelling "Grondstoffen: ..." noemt en dat het receptenboek bruikbaar is; onbedoelde recepten (bijv. het werkbank-item zelf) leveren niets op.
- [ ] **Items:** draaglimiet 160, mijn-gereedschap (Houweel/Bijl) niet te droppen; **Grens:** niemand kan buiten de arena of in de schatkamer-bergen vast komen te zitten.

- [ ] **Crafting Countdown tier 4 (bestelniveau):** vanaf 12 afgeleverde bestellingen kunnen anvil, diamanten borstplaat en smaragdblok in een bestelling staan (`orders.difficulty` + `item-pool`), vanaf 15 bestellingen 4 regels; nieuwe regels in een bestaande config handmatig toevoegen. Ook nieuw in tier 3: klok, comparator, jukebox, kruisboog, gouden wortel.

### Laser Logic (`/laser`)
`/laser` · id `laser_logic` · testen met `/kmctest laser_logic`, daarna `/laser start dry`

**Voorbereiding**
- [ ] **Nieuwe testarena:** `/kmctest laser_logic rebuild` bouwt het ruimtelab met het reuzenprisma. Controleer dat de stralen op het bord goed opvallen in het lichte lab en dat je niet per ongeluk bij het bord van een ander team komt.
- [ ] **Setup en validatie:** `/kmcvalidate` en `/laser validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [ ] **Testarena en dry-run:** `/kmctest laser_logic` maakt of valideert de arena in de eigen void-wereld, `/laser start dry` speelt de game zonder punten te boeken en zonder fouten.
- [ ] **Te weinig spelers of teams:** Start met maar één speler in een team (zonder `/kmcbot`) weigert met "Te weinig spelers: 1/2" in de console en in de chat van de ops; met `/kmcbot add 2` start hij wel; zonder arena of zonder setup een duidelijke melding (en in een `/kmcauto`-sessie wordt de game netjes overgeslagen); `games.allow-solo-start: true` staat een start met één speler toe.

**Start en presentatie**
- [ ] **Host in de arena:** na de flyover verschijnt de host in de arena van deze game, de camera gaat naar hem, hij zegt de tekst uit `host.yml` (beschrijving, doel, regels, besturing, waarschuwingen) en verdwijnt met een wolkje; nooit langer dan `host.arena-scene.max-seconds`; `/kmchost skip` slaat over.
- [ ] **EXPERT-puzzels voor vier:** de laatste puzzel van de reeks (`game.progression`) is een gegenereerde EXPERT-puzzel: groot bord (17×15) met vier stralen van elk een eigen kleur, een eigen ontvanger die alleen die kleur pakt, 3 spiegels per straal, veel muren en absorbers, en de eerste spiegel van baan 2, 3 en 4 zit op slot tot de ontvanger van de baan ervoor brandt (samenwerken in volgorde); een team met minder dan `game.expert-min-team` (3) leden krijgt een HARD-puzzel; tijd 300 s, `points.expert` 220; hints werken; de puzzel is altijd oplosbaar en nooit al opgelost bij het begin.
- [ ] **Taal en teksten:** Alles in NL én EN (`/kmclanguage`): titels, chat, actiebalk, sidebar, menu's, uitlegkaart en de beschrijving in `host.yml`; nergens een ruwe sleutel (zoals `qc.hit`), kleurcode of `null`.
- [ ] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [ ] **Sidebar (lobbystijl):** Game-regels bovenaan; daaronder altijd het blok uit de lobby: "Jouw Team:" met de teamnaam in kleur en de teampunten, en "Jouw Punten:" met je totaal; geen flikkering of dubbele regels, alle regels passen in de breedte (het blok blijft staan, de game-regels geven plaats); na de game weer de gewone sidebar.
- [ ] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [ ] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [ ] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [ ] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [ ] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [ ] **Opruimen:** Na het einde, na `/laser stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [ ] **Pauze:** `/pause` midden in de game zet iedereen stil en onkwetsbaar (ook geen kills of punten meer), mobs en spawners staan stil en de klok, timers en rondes wachten; `/resume` zet alles weer in gang zonder sprong in de tijd; `/pause after` pauzeert pas als de game voorbij is. (Games met eigen kloktjes op tijdstempels, zoals Formula MC, tellen de pauze nog mee in hun rondetijd.)
- [ ] **Wegvallen en terugkomen:** je staat weer bij het bord van je team, met je hintpapier. Val je weg tijdens de uitleg of het aftellen, dan doe je gewoon mee. Je bossbar en scorebord zijn er weer.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`).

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

**Puntenverdeling (nieuw)**
- [ ] Puzzelpunten zijn lager (60/100/160, `points.*`) en een team kan er in één game hooguit `points.max-per-team` (1500) mee verdienen (`max-per-player` 600): speel een heel potje met snelle oplossers en controleer dat de totalen in de sidebar en de tablist daar nooit boven komen (de plaatsingspunten komen erbovenop). Zelfde limiet is voor elke arcade-game in te stellen.

**Game-specifiek**
- [ ] **Laserwijzer (nieuw):** richt van een afstand op een spiegel en rechtsklik. Licht de juiste spiegel op, en draait hij soepel?
- [ ] **Drie soorten borden (nieuw):** plat, rechtop als muur, en drie glazen verdiepingen met een lift (springen omhoog, sluipen omlaag). Is elk bord goed te overzien?
- [ ] **Lichaam en alarm (nieuw):** ga in de straal staan: hij stopt bij jou. Draai de straal in een gloeiend blok: rode randen, alarm en 2 seconden vaste spiegels.
- [ ] **Storing (nieuw):** wie een puzzel als eerste oplost, stoort het sterkste andere team 8 seconden. Is dat leuk of vervelend?
- [ ] **Geluid (nieuw):** het gezoem wordt hoger als meer spiegels goed staan. Helpt dat genoeg, of geeft het te veel weg?
- [ ] **Robot en maan (nieuw):** de robot wordt per puzzel verder wakker. Probeer de finale met `/laser finale`: kijk met z'n allen naar de maan.
- [ ] Setup `/laser`: optioneel `robot add`, `moon` en `prism`; verder `world`, `board add` (per team), `spawn add`, `validate`, `test`, `info`, `puzzle list|show <id>`, `reload`.
- [ ] Generator (`generator.enabled`; de laatste puzzel van de reeks is een EXPERT-puzzel voor vier, zie hierboven): zijn de EASY/MEDIUM-puzzels op dan maakt hij nieuwe, altijd oplosbaar en niet al opgelost; ook HARD, prisma- en verdiepingspuzzels worden gemaakt.
- [ ] `/kmctest laser_logic`: 8 borden op een rij, bij de start een bord per team; spiegel draaien (geluid + deeltjes), straal volgt meteen, ontvangers lichten op.
- [ ] **Elke spiegel heeft per puzzel een eigen kleur**; hint 2 noemt "de rode spiegel op (x, y)"; hint 1 noemt de ontvanger met positie en de straalkleur die hij nodig heeft, hint 3 noemt de gekleurde spiegel(s) die nog gedraaid moeten worden (plus deeltjes); "geen hints"-bonus verdwijnt na een hint.
- [ ] Het is een stuk moeilijker (puzzels een niveau hoger, meer bochten, afleidende muren en absorbers, de helft van de spiegels staat verkeerd).
- [ ] Opgelost bord geeft punten + eerste-bonus, daarna een volgende (moeilijkere); een niet-opgeloste puzzel verloopt op tijd.
- [ ] `/laser validate`, `puzzle list/show`; een onoplosbare eigen puzzel wordt afgekeurd.
- [ ] Duur 420 s; tijd per puzzel 120 s (`puzzle-seconds`, of de eigen `time-limit-seconds`); moeilijkheid volgt `game.progression` (EASY, EASY, MEDIUM, MEDIUM, HARD, EXPERT).
- [ ] Punten: per puzzel, meer voor moeilijke, extra voor het eerste team en zonder hint; de bedragen staan in `docs/PUNTEN.md`. Maximaal 3 hints per puzzel (`hints.max-per-puzzle`), `hints.enabled: false` zet ze uit.
- [ ] Een spiegel kan niet vaker dan elke 4 ticks gedraaid worden (`rotate-cooldown-ticks`).

**Wereldregels van deze game**

- [ ] **Laser Logic menger + teleporter:** puzzels `medium_mixer` (rood + blauw via de menger → paars), `medium_teleporter` (muur overbruggen) en `hard_mix_and_jump` (groen + blauw → cyaan door een teleporter); `/laser puzzle place x y mixer dir=EAST` en `... teleporter pair=a` (twee met dezelfde naam) werken in de editor; `/laser validate` meldt een teleporter zonder paar; ascii toont M en T.
- [ ] **Blokken:** niets te breken of te plaatsen; alleen spiegels draaien; het bord wordt bij de start getekend en na afloop teruggezet (de vloer daaronder is zoals voor de game). **PvP/schade:** geen. **Mobs:** geen.
- [ ] **Items:** het hint-papier en de interactie zijn niet te droppen; **Grens:** spelers kunnen niet op andermans bord stappen of er doorheen vliegen.

### Blockball (`/blockball`) — Rocket League-stijl
`/blockball` · id `blockball` · testen met `/kmctest blockball`, daarna `/blockball start dry`

**Voorbereiding**
- [ ] **Nieuwe testarena:** `/kmctest blockball rebuild` bouwt vier werelden in één stadion (jungle, strand, ijs, maan). Controleer dat de bal op elke vloer goed te zien is, dat de goals kloppen en dat wachtende teams vanaf het glazen dek alle vier de velden zien.
- [ ] **Trucs:** koppen (bal bij je hoofd), omhaal (springen en omhoog kijken, met slow motion), hakje (bal achter je), lob (omhoog kijken en rechtsklik), sliding (sneak tijdens het sprinten) en de één-twee. Komt de truc die je bedoelt?
- [ ] **Curveschot:** draai je camera of loop opzij terwijl je schiet. Naar rechts is nu ook echt rechts; vroeger deed een schot vanaf de grond niets
- [ ] **Keeper:** klik als een schot net buiten bereik is: je armen schieten uit en je duikt
- [ ] **Bal:** lichtspoor bij een hard schot en een gele ring waar hij neerkomt
- [ ] **Strafschoppen:** `/blockball show penalties`: de rest kijkt door een camera achter de bal en staat daarna weer op het veld
- [ ] **Autootjes:** `/blockball variant cars` en start een ronde: kijken is sturen, vooruit is gas, springen is boost. Daarna `/blockball variant random`
- [ ] **Mist en stroomstoring:** `/blockball variant mist` en `/blockball show dark`: zie je de bal nog?
- [ ] **Stadion:** lichtshow bij het opkomen, spandoeken, fluitje, wave en liedjes, na elk doelpunt een nieuw seizoen en na afloop een krant in je eigen taal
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
- [ ] **Wegvallen en terugkomen:** je staat weer op je helft, ook als de wedstrijd begon terwijl je weg was. Speelt je team niet, dan sta je op het wachtdek. Val je weg tijdens de uitleg of het aftellen, dan doe je gewoon mee. Je bossbar en scorebord zijn er weer.
- [ ] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [ ] **Twee keer achter elkaar:** Dezelfde game direct opnieuw (rerun): alles weer vers, geen restanten van de vorige ronde, geen dubbele punten.
- [ ] **Console:** Geen stacktraces of WARN-regels tijdens setup, start, spelen, stop en opnieuw laden (`/kmcvalidate config`).
- [ ] **Verrassing, stemmen en automatisch:** Komt voor in het `/kmcvote`-menu, als verrassingsgame (`???`) en in de lineup; wordt in een `/kmcauto`-sessie vanzelf gekozen, gestart en afgerond zonder handmatig ingrijpen.
- [ ] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`).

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

### Chaos Carousel (`/chaos`)
`/kmctest chaos_carousel`, daarna `/chaos start dry`. Alleen testen kan: dan speel je door tot je valt. Met `/chaos rule <naam>` komt een regel bij de volgende draai.

- [ ] **Nieuwe testarena:** `/kmctest chaos_carousel rebuild` bouwt een kermis rond de carrousel. Is het mooi in de schemering, en niet te druk om de regels te lezen? (De oude kinderkamer: `arena-look.theme: toys`.)
- [ ] **Kermis en regels (nieuw):** elke regel komt uit een attractie. Zie je de lichtstraal naar het rad gaan, en gaat die attractie daarna harder?
- [ ] **Het gezicht (nieuw):** boven het rad hangt een gezicht dat jou aankijkt, knippert en praat. Valt er twee beurten niemand, dan wordt het woedend en komt er een regel bij. Ziet het er goed uit?
- [ ] **Lampen en orgel (nieuw):** de lampen langs de rand worden rood waar gevaar komt. Het orgel speelt sneller en valser bij meer regels: leuk of irritant? Uit met `effects.organ: false`.
- [ ] **Nieuwe vloeren:** `cake` (punten drijven uit elkaar), `piano` (tegels klinken en vallen), `donut` (midden valt weg), `vanish` (weg achter je), `spiral` (wenteltrap). Loop je soepel de trap op en schokt niets?
- [ ] **Tegel komt terug (hersteld):** val je net door een gat terwijl de tegel terugkomt, dan neemt hij je mee omhoog. Je zit nooit vast in de vloer.
- [ ] **Extra schijven (nieuw):** `twin` (twee kleine schijven naast de grote) en `skyfall` (iedereen valt omhoog, zeldzaam). Is de sprong te halen, en voelt het omhoog vallen goed?
- [ ] **Nieuwe gevaren:** `flippers`, `cannons` en `bowling`. Zie je ze op tijd?
- [ ] **Dubbelgangers (nieuw, `copies`):** lijken de kopieën op echte spelers, met de juiste skin en naam? Eén klap en hij is weg.
- [ ] **Meedraaien voelt goed:** als je stilstaat, draai je mee zonder schokken; lopen, rennen en springen voelen gewoon.
- [ ] **Omgekeerde besturing** (`/chaos rule reversed`): links is rechts en vooruit is achteruit, en het blijft leuk in plaats van irritant.
- [ ] **Beeld klopt met de vloer:** je staat óp de tegels en valt door een gat waar je een gat ziet, ook aan de randen.
- [ ] **Het rad:** je ziet het vanaf elke plek, het vertraagt mooi en alle panelen tonen hetzelfde plaatje.
- [ ] **Regels zijn te begrijpen:** in een paar seconden snap je wat er gaat gebeuren, ook met twee of drie tegelijk.
- [ ] **Gevaren** (`arms`, `hammer`, `ball`, `meteors`): je ziet ze op tijd en een klap voelt eerlijk.
- [ ] **Vloer** (`trapdoors`, `hole`, `safe-color`, `slide`, `tower`, `black-hole`): je hebt genoeg tijd om weg te komen.
- [ ] **Verboden** (`no-jump`, `keep-moving`, `no-sprint`, `eye`, `liar`): je snapt waarom je gegooid wordt.
- [ ] **Fasen:** twee regels vanaf draai 4, drie vanaf 8 (de rand valt weg) en de finale vanaf 11.
- [ ] **Stemmen:** lig je eruit, dan kies je met 1, 2 en 3; de winnende regel komt en iedereen ziet dat.
- [ ] **Jackpot:** heel soms komt iedereen die eruit ligt terug, hoogstens één keer per potje.
- [ ] **Einde, pauze, stoppen:** laatste speler of team wint; je ziet hoeveel regels je overleefde en waardoor je viel; `/pause now` zet alles stil en `/resume` gaat verder; `/chaos stop` ruimt alles op en je bent weer normaal groot en snel.
- [ ] **Wegvallen en terugkomen:** binnen 30 seconden (`game.rejoin-seconds`) sta je weer in het midden, één keer per game. Ben je te laat, val je voor de tweede keer weg, of viel je net of was je net geduwd, dan kijk je mee en stem je op regels. Val je weg tijdens de uitleg of het aftellen, dan doe je gewoon mee. Je bossbar en scorebord zijn er weer.

### Pyro Panic (`/pyropanic`)
`/kmctest pyro_panic`, daarna `/pyropanic start dry`

**Nieuwe aanvallen** — los bekijken met `/pyropanic wave <naam>`
- [ ] **Tekening in de lucht:** elk patroon verschijnt eerst boven het dak en zakt tot de inslag. Zie je daardoor beter waar het gevaar komt, of zit het in de weg?
- [ ] **`dragon`, `screamer`, `crackers`, `ground-bloom`, `long-cracker`, `tipping-cart`:** deze lopen over het dak en raken stuk voor stuk. Klopt de klap met wat je ziet aankomen?
- [ ] **`team-logo`:** het logo van een willekeurig team over het hele dak. Bij een logo met weinig lijnen is juist de tekening zelf veilig; is dat duidelijk?
- [ ] **Ronde 3, windstoten:** de wind verplaatst het patroon na ongeveer een seconde; daarna krijg je de volledige tijd.
- [ ] **Ronde 6, stroomstoring:** de stad gaat uit. Zie je de tegels nog genoeg?
- [ ] **Ronde 7, middernacht:** twaalf slagen, twaalf inslagen, een groot cijfer bij elke slag.
- [ ] **Bewoners:** op de balkons van de achterste huizen staan mensen die juichen en meetellen. Eerst `/kmctest pyro_panic rebuild`, anders zijn er geen balkons.
- [ ] **Losse dakpannen:** tegels springen los bij een inslag; je zakt er nooit door.

- [ ] **Nieuwe testarena:** `/kmctest pyro_panic rebuild` bouwt de grachtenstad op oudejaarsavond (pakhuis onder het dak, huizen, kerk, molen, kerstboom en markt). Controleer dat het dak licht genoeg is, dat de gekleurde tegels goed opvallen en dat je niet op een vuurpijl-lanceerder kunt springen.
- [ ] **Voorbereiding:** `/pyropanic validate` noemt per punt wat ontbreekt; `/pyropanic preview` zegt dat alle golven eerlijk zijn.
- [ ] **Waarschuwing leesbaar:** je ziet op tijd welke tegels gevaarlijk zijn en leert de patronen kennen aan de kleur, ook met veel spelers en vuurwerk.
- [ ] **Inslag is eerlijk:** de klap komt op het moment dat de tegels aflopen; op een veilige tegel gebeurt niets, op een gevaarlijke lig je eruit.
- [ ] **Krimpend dak:** na elke ronde knippert de buitenste ring en valt weg, tot 5 bij 5.
- [ ] **Speciale rondes:** gold (extra punten), memory (tegels verdwijnen eerder) en speed (kortere waarschuwing) worden aangekondigd.
- [ ] **Zonder PyroEngine:** het spel werkt nog, alleen zonder vuurwerk.
- [ ] **Einde:** laatste speler of team wint; na 210 s delen de overlevenden de winst; punten en podium kloppen.
- [ ] **Pauze, wegvallen, stoppen:** `/pause` bevriest de klok; wie wegvalt ligt eruit; `/pyropanic stop` ruimt alles op.
- [ ] **Wegvallen en terugkomen:** binnen 30 seconden (`game.rejoin-seconds`) sta je weer in het midden, één keer per game. Ben je te laat, val je voor de tweede keer weg, of stond je op een gemarkeerde tegel, dan kijk je mee als geest. Val je weg tijdens de uitleg of het aftellen, dan doe je gewoon mee. Je bossbar en scorebord zijn er weer.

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
- [ ] **Circuit (nieuw):** `/kmctest adventure_escape`: drie rondes, lanceerblok over het gat, klim, vlucht met vleugels, drietandkanaal en slalom zijn goed te doen.
- [ ] **Poort (nieuw):** je ziet een lichtende poort bij je volgende checkpoint, groen bij de finish; elke speler ziet zijn eigen poort.
- [ ] **Stand (nieuw):** je plek in de race klopt ook binnen een ronde; bij de laatste ronde komt een titel.
- [ ] **Vallen (nieuw):** ook als meerdere spelers tegelijk vallen, komt iedereen terug en kijkt richting het volgende checkpoint.
- [ ] **Finish (nieuw):** wie finisht ziet zijn plek en tijd, niet "Je bent dood".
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
- [ ] **WIDE OPEN:** één gat van 6 blokken (makkelijk, groen).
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

- [ ] **Alle muren zijn beton, nooit zwart (nieuw):** elke muur is van `*_CONCRETE` in een kleur uit zijn lijst; geen enkele muur is nog zwart, ook niet met een oude config.
- [ ] **Geladen sprong:** blijf ~1,2 s gebukt (`charged-jump.charge-seconds`): melding "Geladen sprong!", vonkjes; je volgende sprong gaat ongeveer een blok hoger (Jump Boost II, `charged-jump.amplifier`), het effect is na die ene sprong weg, en vervalt na 3 s (`window-seconds`) als je niet springt; uit te zetten met `charged-jump.enabled: false`.
- [ ] **CHARGE WALL:** één brede balk van 1,9 hoog: zonder geladen sprong geraakt, met geladen sprong eroverheen.
- [ ] **CHARGE OR GAP** (`.J`, `J.`, `JJ.JJ`): een gewoon gat naast een hoge balk; het gat is altijd te halen zonder lading. **CHARGE TOWER** (`J.H`, `H.J`, `L.J`): springen met lading, open, bukken.
- [ ] **TUNNEL (5 diep):** een muur van 5 blokken diep met een gat dat 2 keer een kleine bocht maakt; schuif mee, raak je de wand, dan duwt hij je mee. **SNAKE TUNNEL** (3 bochten) en **LONG TUNNEL** (8 diep) zijn breder geworden (3,2 en 3,6) en hebben twee doorgangen naast elkaar.
- [ ] **WIPWAP:** twee vakken naast elkaar, één om overheen te springen en één om onderdoor te bukken (`LH` of `HL`); de rest is dicht.
- [ ] **COLOUR GATES (kleurpoorten):** een muur met één poort per team in de kleur van het team (beton), links naar rechts in de volgorde waarin de teams staan; alleen jouw eigen poort laat je door, de anderen blokkeren je; elk team heeft altijd een poort; met 8 teams passen ze allemaal.
- [ ] **SLIDING GAP / SLIDING GAP FAST:** het gat schuift zijwaarts terwijl de muur dichterbij komt en blijft staan als de muur het platform bereikt (volg het gat).
- [ ] **SHRINKING GAP:** het gat begint breed en wordt kleiner tot zijn echte maat (2,4) als de muur aankomt.
- [ ] **SHUTTER / FLAP FAST:** het gat klapt dicht en open in een ritme (62% open, periode 8 of 5 blokken); op het moment dat de muur je bereikt moet het open zijn.
- [ ] **STOP & GO:** de muur kruipt het laatste stuk naar het platform en rost er dan overheen.
- [ ] **FALLING CEILING:** een balk die hoog begint en naar 1,6 zakt tijdens het naderen: wacht tot hij laag hangt en bukt eronder.
- [ ] **DOUBLE WALL (nieuw: extra diep):** twee muren van elk 1,8 blok dik achter elkaar (samen 7 diep) met hun gaten op een andere plek; je moet tussen de twee schuiven.
- [ ] **FAKE HOLE (nieuw: met glas):** een echt gat en een nepgat dat dicht zit met lichtblauwe glazen ruiten; het glas raakt je net als muur en zit nooit direct naast het echte gat.
- [ ] **HOURGLASS (vernieuwd):** een grote zandloper in een witte lijst, met zand bovenin, een straaltje en een berg op de vloer; je loopt links of rechts langs het zand, erdoor of eroverheen lukt niet.
- [ ] Nieuwe gaten en vakken: NEEDLE (1,4), GIANT GATE (9), FIVE SLOTS, WIDE PAIR, TWIN/TRIPLE TUNNELS (`H.H`, `H.H.H`), FENCE POST (`L#L`), DUCK DUCK JUMP, STEPPING STONES, LONG JUMP/CROUCH, CHECKERBOARD, HALF OPEN, PANCAKE (dun en snel), SNAIL (3 diep, traag), DEEP WALL (3 diep).
- [ ] Nieuwe patronen: wipwap_run, color_gates, tunnels, snake_tunnel, sliders, slider_rush, shrinking, shutters, stop_and_go, falling_ceiling, double_wall, fake_holes, hourglass, charge_run, jump_and_duck, big_and_small, speed_and_depth en boss_run (6 verschillende muren achter elkaar); test elk type met `/hitw testwall <TYPE>` (bewegende muren bewegen ook in de testmodus).
- [ ] **Hoge muren (10-15 blokken):** alle muren zijn nu 12 tot 15 blokken hoog (per muur willekeurig, `height` en `height-max` per type), zodat vormen echt zichtbaar zijn; HIGH reikt tot 12 en FALLING CEILING begint op 11 en zakt naar 1,6; kijk of niets er raar uitziet (gat op de verkeerde plek, zweverige stukken).
- [ ] **ARCH:** het gat heeft nu een echte ronde boog (de hoeken buiten een halve cirkel zijn dicht) in plaats van twee kleine blokjes.
- [ ] **STENCIL-muren (HEART, STAR, DIAMOND, ARROW, CROSS, CASTLE, KEYHOLE, PYRAMID):** een hoge muur met de vorm eruit gesneden en een deur onderaan waar je doorheen loopt; de vorm moet herkenbaar zijn (kijk vanaf het platform); je kunt altijd door de deur; patronen `stencils` en `stencils_hard`.
- [ ] **HALF WALL / HALF + DUCK / HALF + JUMP:** de ene helft van de muur is dicht, de andere helft is open (zonder iets, met een hoge balk om onderdoor te bukken, of met een lage balk om overheen te springen); open kant ligt altijd naast waar je kunt komen; patroon `half_walls`.
- [ ] **WINDOW:** een raam: lage drempel (spring erover) en een hoge latei; erdoorheen springen lukt, lopen niet; patroon `windows`.
- [ ] **GROWING GAP:** het gat is dicht als de muur verschijnt en groeit open terwijl hij dichterbij komt; bij aankomst is hij helemaal open; patroon `growing`.
- [ ] **MIST / FLICKER:** MIST is pas zichtbaar als hij dichtbij is (vanaf ~7 blokken van het platform). FLICKER is precies 1 seconde aan en 1 seconde uit (`flicker-seconds`). Beide zijn de hele tijd hard; patroon `see_nothing`.
- [ ] **CURTAIN:** vijf dunne plakken met ruimte ertussen en kleine bochten (een gordijn); je moet tussen de plakken door slingeren; patroon `curtains`.
- [ ] **Combinatiemuren (COMBO_*):** twee soorten muur in één: SERIES zet ze achter elkaar (bijv. LOW dan HIGH met 2 blokken ertussen), SPLIT geeft elke helft van de muur een eigen soort (bijv. laag | smal, slider | boog); COMBO_RANDOM kiest twee willekeurige soorten uit een lijst en ook zelf de modus; het echte gat is altijd bereikbaar; patronen `combos` en `combos_hard`.
- [ ] **SPINNER / BIG SPINNER (draaiende ring):** een ronde opening in een hoge muur met twee spaken die draaien terwijl de muur dichterbij komt en stilstaan als hij aankomt; je loopt door het vrije stuk van de cirkel (links of rechts van het midden, afhankelijk van waar de spaken eindigen); de opening wordt onderaan door de vloer afgesneden; patroon `spinners`.
- [ ] **PLATE (tikmuur met plaat):** een muur met een smalle spleet (1,4) en een rode plaat op het platform; zodra iemand op de plaat staat wordt hij groen, klinkt een belletje en gaat de spleet open tot een brede poort (4,6) voor iedereen; de plaat ligt niet in de baan van het gat; zonder iemand op de plaat blijft het een spleet; patroon `plates`.
- [ ] **Power-up orbs:** elke 14 s (eerste na 8 s, max 2 tegelijk, 12 s zichtbaar) verschijnt een gloeiende orb op het platform; aanraken geeft SNELHEID (Speed II 6 s), HOGE SPRONG (Jump Boost 8 s) of SLOW-MOTION (de muren gaan 4 s op 55% voor iedereen, met een melding aan de anderen); orbs verdwijnen aan het eind van de ronde (`orbs.*`, `orbs.enabled: false` zet ze uit).
- [ ] **NORMAL:** één gat van 3 breed.
- [ ] **DOUBLE_HOLE:** twee gaten van 2,6.
- [ ] **LOW:** lage balk: je moet springen.
- [ ] **HIGH:** hoge balk: je moet sneaken eronderdoor.
- [ ] **FAST:** snelle muur (speed-mult hoger); de gaten blijven bereikbaar.

**Events (`events.list`)**
- [ ] **Speed Surge:** 8 s lang ×1,35 sneller ("SPEED SURGE").
- [ ] **Double Trouble ("MURENREGEN"):** 10 s lang muren dicht op elkaar (×0,55 afstand).
- [ ] **Tiny Holes:** 10 s lang gaten ×0,7.
- [ ] **Height Chaos:** 14 s lang springen en bukken (lage/hoge/wisselende muren).
- [ ] **Speed Spike:** plotselinge versnelling (×1,5), geen duur.

### Knockout Kings (modifiers)
Testen met: `/knockout`
- [ ] **Verhuizende heuvel:** met `hill.move-seconds: 20` springt de heuvel elke 20 s naar een willekeurige plek op het (krimpende) platform, met een actionbar-melding en geluid; de punten lopen op de nieuwe plek door; 0 = blijft in het midden; per ronde begint hij weer op de beginplek.

**Gemeenschappelijk**
- [ ] Elke ronde één modifier uit `game.modifiers` (standaard NONE, POWER_KNOCKBACK, SHRINKING_ARENA); zet de overige in de config om ze te testen.

**Modifiers**
- [ ] **None:** gewone ronde.
- [ ] **Low Gravity:** verminderde zwaartekracht; terug naar normaal na de ronde.
- [ ] **Vanishing Platforms:** stukken (3×3) verdwijnen elke 6 s met 2 s waarschuwing en komen terug.
- [ ] **Power Knockback:** knockback ×1,6.
- [ ] **Shrinking Arena:** het platform krimpt tot 40% (minimum 8) en je wordt niet ingesloten.

### Overige games (kleine items, events en hulpmiddelen)

**TGTTOS**
- [ ] **Fog of War:** kans 15% per map (`fog-of-war-chance`): korte Blindness voor wie nog racet; zet de kans op 1.0 om hem te zien.
- [ ] **Rubber-banding Speed II:** degene die het verst van de finish is krijgt kort Speed II (alleen bij 3+ racers, geen vaste voordeel).
- [ ] **Medailles en aftelling:** eerste finishers krijgen medailles; na 50% klaar start de 2 minuten (`finish-countdown-seconds`).

**Skybound Sprint**
- [ ] **Launch pad:** schiet je in de kijkrichting van de pad (cooldown, rook en geluid).
- [ ] **Veer (hotbar 9):** terug naar je checkpoint met 3 s straf en een wachttijd.
- [ ] **Shortcut en bonuszone:** elk eenmalig 10 punten.


**Laser Logic**
- [ ] **Hint 1:** noemt de ontvanger met positie en benodigde kleur.
- [ ] **Hint 2:** noemt de verkeerde spiegel met kleur en positie.
- [ ] **Hint 3:** toont (een deel van) het oplospad met deeltjes; elke hint haalt de "geen hint"-bonus weg; maximaal 3 per puzzel.

**Blockball**
- [ ] **Keeper-acties:** vangen (rechterklik), wegslaan (linkerklik), vasthouden 5 s, gooien en rollen; alleen in zijn gebied.
- [ ] **Schot, pass en dribbel:** geladen schot (sneak), pass (rechterklik), dribbelen.

**Crafting Countdown**
- [ ] **Houweel en bijl:** gereedschap om bergblokken te mijnen; niet te droppen.
- [ ] **Pile-types:** Houthakkers, Mijn, Boerderij, Mob-buit, Markt en Schatkamer, elk met eigen items en herstel.

**Spleef en QuakeCraft zie hierboven; Bingo**
- [ ] **Bingo kit:** pikhouweel, bijl, schep, zwaard, eten en het kaartboek; het boek is niet weg te gooien en opent de kaart.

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
- [ ] Lobby anti-grief: itemframes, emmers, kisten en ender pearls zijn in de lobby geblokkeerd. (De lobbyspelletjes /ttt, /darts, vissen, parkour en /lobbyspleef zijn verwijderd.)
- [ ] Rank-NPC's (`/kmclobbynpc rank set 1…`, `list`, `rank remove here`, `despawnall`) met de skin en punten van de speler op die plek, live bijgewerkt.

## 6. Randgevallen

- [ ] Speler disconnect en rejoin tijdens een game, in de lobby en tijdens de ceremonie.
- [ ] `/pause` midden in elke game: klok, potion-effecten, mobs en timers; `/resume` zet alles weer in gang.
- [ ] `/kmcauto stop` en `/kmcgame forceskip` tijdens de lore, de showcase, een game en het eindscherm: geen blijvende entities, camera's, effecten, bossbars of spectators.
- [ ] Zware server: 32 spelers + bots, geen lag in tablist, sidebar, host en camera (haperen? noteer bij welk shot).
- [ ] Reload/herstart midden in een sessie: de host komt terug als IDLE, niets praat uit zichzelf.
- [ ] Te weinig spelers of teams voor een game (bijv. één speler): de game wordt netjes overgeslagen of weigert te starten, nooit een crash.
- [ ] Rerun/snapshot na een crash: punten worden niet dubbel geboekt.

## Nog niet gebouwd (geen fout, niet melden)

- Assist-punten alleen in SkyWars; race-gap-indicator alleen in TGTTOS.
- Titels in games zijn niet aan de GUI-schaal aangepast.
- Vote-modifiers (veto, boost, spoiler, lock), custom spectator-modus, gesproken host.

## Een fout melden

Eén regel per fout, dan los ik alles in één ronde op:

