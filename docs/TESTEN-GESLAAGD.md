# TESTEN — GESLAAGD ([V])

Alle testcases die in `TESTEN.md` met `[V]` zijn afgevinkt (werkt), onder dezelfde kopjes als in `TESTEN.md`. Ze staan hier zodat `TESTEN.md` alleen nog
bevat wat nog open staat, mislukt is of twijfel heeft. Wil je een regel opnieuw testen (bijv. na een wijziging), zet hem dan terug in `TESTEN.md` met `[ ]`.

Aantal: 256

## 0. Bouwen, deployen, opstarten

- [V] `mvn test` → alle tests groen.
- [V] `.\deploy.ps1 -Plugins "<server>\plugins"` → alleen jars zonder `original-`; `kmc-storage` zit er **niet** bij.
- [V] 32 jars: KMCCore, kmc-core (KMC Core V2), kmc-game-api, kmc-stats, kmc-tournament-engine en alle games (LuckyBlock en TheBridge zijn weg).
- [V] WorldEdit staat in `plugins/` (nodig voor Mob Mayhem, Speed Build, schematics).
- [V] Server herstarten (niet `/reload`) → console zonder rode regels, elke plugin meldt "enabled".
- [V] Heb je een eigen `plugins/KMCCore/host.yml`: het oude `kmc-lore`-blok verwijderd (of het bestand) en `/kmchost reload` gedaan.
- [V] `plugins/KMCCore/config.yml` bevat `automation.games-per-round: 1` (een oude server houdt zijn oude waarde).
- [V] Console toont `[Cinematic]`/`[LiveApi]`-regels zonder fouten.

## 2. Host, lore, teamshowcase, podium, awards

### 2.1 De host zelf
- [V] **Zinnen worden niet meer afgekapt**: een lange zin staat over meerdere stukjes verdeeld (even lang, nooit één los woord), en past de tijd niet dan valt een hele zin weg in plaats van een stukje ervan (de opening en de afsluiting blijven); kijk bij de pre-start (10 s), de host-scène in de arena en de uitleg van een game met veel regels dat er nergens een los woord op een ander moment verschijnt.
- [V] `/kmchost setspawn` plaatst hem; hij praat **niet** voor `/kmcauto start`; `/kmchost info` toont `IDLE`.
- [V] Rechtsklik vóór de start: menu met alleen "Wat is KMC?", "Hoe werkt het toernooi?" en "Lore"; tekst alleen voor jou.
- [V] `/kmchost test` toont een paar regels boven zijn hoofd (alleen voor jou); lange zinnen splitsen aan het einde van een zin, nooit midden in een zin.
- [V] Hij is onkwetsbaar: een vuist in creative, `/kill` en vallen doen niets; verdwijnt hij toch, dan staat hij binnen 10 s terug.
- [V] Hij loopt niet van het platform of door muren en staat aan het eind weer op zijn plek.
- [V] Bubbel: hoogte goed (`host.npc.dialogue-height`), leesbaar op afstand, met 32 spelers geen lag.
- [V] Skin: `/kmchost skin <naam>` en de rank-NPC's dragen de skin van de speler op die plek (1e, 5e, ...), ook offline spelers.

## 4. Games

### Block Party

**Start en presentatie**
- [V] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [V] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [V] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Wereldregels**
- [V] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [V] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [V] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [V] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [V] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [V] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [V] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [V] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [V] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [V] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [V] Zelfde kleur nooit twee rondes achter elkaar; de doelkleur heeft altijd genoeg blokken; ronde 1 gebruikt alleen geel/wit/grijs/zwart (of `presetfloor`).
- [V] Doelkleur via titel + bossbar + actionbar + chat; kleurblok in slot 5 en vast; "VERDWIJN!" op 0.
- [V] Niemand valt door de void in countdown/grace; vloer geverfd bij de landing en na de game gereset.
- [V] Timers per fase kloppen met `block-party.game.timer.*` (12 / 9 / 7 / 5 / 4 s; "endgame" bij <8 levend, "finale-showdown" bij <4); de eerste 4 rondes (`relaxed-rounds`) gebruiken altijd de fase-timer, de eerste kleur komt pas na 5 s.
- [V] De vloer wordt elke ronde opnieuw gemaakt (`regen-delay-seconds`); de blobs worden kleiner per fase (`cluster-size` 48 → 6); `minimum-target-blocks` 8 en `avoid-repeat-colour` werken.
- [V] Hotbar-slot 5 (`inventory-slot: 4`): het kleurblok is vast: niet te verplaatsen, droppen, plaatsen of gebruiken.
- [V] Ronde 1: `/blockparty presetfloor` legt je eigen vloer vast en ronde 1 gebruikt hem; zonder preset alleen geel/wit/lichtgrijs/zwart.
- [V] Punten: 10 per overleefde ronde + plaatsbonus (200 / 150 / 100, top-5 50, top-10 25) + laatste-team-bonus 150 (`scoring.last-team-bonus-enabled` aan en uit proberen).

**Wereldregels van deze game**
- [V] **Blokken:** niets kan gebroken of geplaatst worden (ook het kleurblok in slot 5 niet); alleen de eigen vloer verandert. **PvP/schade:** geen. **Mobs:** geen.
- [V] **Grens:** onder `voidy` = eruit; niemand valt door de vloer tijdens countdown of grace; geesten kijken vanaf de spectator-plek.
### SkyWars

**Voorbereiding**
- [V] **Setup en validatie:** `/kmcvalidate` en `/skywars validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [V] **Testarena en dry-run:** `/kmctest team_skywars` maakt of valideert de arena in de eigen void-wereld, `/skywars start dry` speelt de game zonder punten te boeken en zonder fouten.

**Start en presentatie**
- [V] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [V] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [V] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [V] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [V] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [V] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [V] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [V] **Opruimen:** Na het einde, na `/skywars stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Randgevallen**
- [V] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".

**Wereldregels**
- [V] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [V] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [V] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [V] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [V] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [V] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [V] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [V] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [V] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [V] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [V] Eilanden per team, kisten pas open na de start, void-kills; assist-punten; deathmatch; plek bij uitschakeling.
- [V] **Kistvulling:** drie tiers: eiland-kisten (basis), mid-ring-kisten en middenkisten (beter); 3–7 items per kist (`loot.min/max-items-per-chest`); alle kisten zijn gevuld bij de start en dicht tot het spel begint.
- [V] **Kistbalans:** open per tier een paar kisten: de middelste zijn merkbaar beter dan de eilandkisten, niemand start zonder bruikbaar wapen of blokken; pas `loot.island/mid-ring/middle` aan en test opnieuw.
- [V] **Kist-herstock:** `game.chest-restock-seconds: 60` vult alle kisten opnieuw; `0` = uit.
- [V] Opening: countdown, daarna 10 s grace zonder PvP waarin kisten al open kunnen (`game.grace-seconds`).
- [V] Border: de deeltjesring krijgt schade buiten de ring vanaf PvP-start en krimpt naar `border-min-radius` (8); deathmatch na 360 s: iedereen die leeft gloeit en de ring (40 blokken, 0,5 per seconde, schade 2 per seconde) sluit.
- [V] Punten: 25 per kill, assist 20% (alleen hier), +5 voor levenden bij elke dood, plaatsbonus 250 −10 per plek; bij de tijdslimiet (600 s) levend → kills.
- [V] Vallen onder `void-y` = eruit met kill-credit aan de laatste aanvaller; eilanden per team (`arena.islands`) kloppen met de teams; spelers zonder team doen niet mee.

**Wereldregels van deze game**
- [V] **Blokken:** kisten kunnen niet geplaatst worden; TNT wordt meteen primed bij plaatsen; breken/overig plaatsen: controleer dat het gedrag klopt met wat je wilt (kun je bruggen bouwen?) en noteer het.
- [V] **PvP:** uit in countdown en grace (10 s), daarna aan; valschade uit tot PvP; kill-credit voor de laatste aanvaller bij een void-val. **Mobs:** geen. **Items:** ender pearls en bogen werken, kisten pas open na de start.
- [V] **Border:** de deeltjesring doet schade buiten de ring; void-kills onder `void-y`; keep-inventory uit.
### Spleef

**Start en presentatie**
- [V] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [V] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [V] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [V] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [V] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [V] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
### QuakeCraft

**Voorbereiding**
- [V] **Setup en validatie:** `/kmcvalidate` en `/qc validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [V] **Testarena en dry-run:** `/kmctest quake_craft` maakt of valideert de arena in de eigen void-wereld, `/qc start dry` speelt de game zonder punten te boeken en zonder fouten.

**Start en presentatie**
- [V] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [V] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [V] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [V] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.

**Wereldregels**
- [V] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [V] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [V] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [V] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [V] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [V] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [V] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [V] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [V] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [V] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [V] Railgun, powerups, hologram-decoy (de railgun pakt hem, geen kill), respawn met bescherming, automatische overtime bij gelijkspel.
- [V] **Nacht**: tijdens de match is het het donkerste van de nacht (tijd 18000, blijft staan); na de game staat de wereldtijd weer zoals hij was. `game.fixed-time: -1` laat de tijd met rust.
- [V] **Mimic Device is weg** (niet meer te vinden, `/qc give mimic_device` kent hem niet).
- [V] **Nieuwe wapens** (`/qc give <naam>`): `blink` (teleporteert vooruit, stopt voor een muur, nooit in een blok), `switcheroo` (richt op een vijand, jullie wisselen van plek, teamgenoten niet), `gravity_well` (zwart gat waar je kijkt, trekt vijanden ~4 s naar het midden, jou en teamgenoten niet). Een misser kost geen gebruik.
- [V] **Nieuwe buffs** (pak ze op, ze staan ook in `/qc give`): `shield` (vangt één treffer op: geen kill, "Je shield ving de treffer op!"), `high_jump`, `cloak` (onzichtbaar, gloeien onthult je), `rapid_fire` (alle cooldowns half). Alle buffs eindigen bij je dood. Kansen staan in `powerup-spawning.weights`.
- [V] **Quakecraft hardbugs:** met je hand of een ander item slaan doet niets (geen schade, geen knockback); honger blijft vol; na een kill/dood krijg je GEEN "klik hier of typ kmcspec"-melding (snelle respawn); de killmelding en killstreak-melding eindigen met de punten in goud, bijv. `(+10)`.
- [V] Powerup-spawner: de items gloeien en tonen hun naam, verschijnen op de `/qc setpowerup`-plekken volgens `powerup-spawning.weights`, en verdwijnen na het oppakken tot de volgende ronde.
- [V] Eindstand: ranglijst op kills, dan minste doden; overtime bij gelijkspel; punten 10 per kill (zie `points.*`), plaatsbonus, geen dubbele boeking.

**Wereldregels van deze game**
- [V] **PvP:** `world.setPVP(true)` tijdens de match en daarna teruggezet naar de oude waarde; schade komt alleen van wapens (geen melee, geen valschade); teamgenoten raken en tellen niet.
- [V] **Blokken:** niets breken of plaatsen (ook geen rails/grapple-gaten); jump pads en grenades laten geen blijvende blokken achter. **Mobs:** geen. **Tijd/weer:** nacht (18000) en daarna terug. **Items:** wapens zijn niet te droppen of te wisselen.
- [V] **Grens:** vallen onder de arena = respawn met bescherming; **Ender pearls/chorus:** werken niet als ontsnapping.
### Hole in the Wall

**Start en presentatie**
- [V] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [V] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [V] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [V] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [V] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [V] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [V] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [V] **Opruimen:** Na het einde, na `/hitw stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.
### Floor Is Falling (`/floor`)

**Voorbereiding**
- [V] **Setup en validatie:** `/kmcvalidate` en `/floor validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [V] **Testarena en dry-run:** `/kmctest floor_is_falling` maakt of valideert de arena in de eigen void-wereld, `/floor start dry` speelt de game zonder punten te boeken en zonder fouten.

**Start en presentatie**
- [V] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [V] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [V] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [V] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [V] **Uitschakeling en geest:** Wie afvalt of finisht krijgt JE BENT DOOD of een duidelijke melding, wordt een geest (creative, vliegend, onzichtbaar, raakt niets), `/kmcspec` en kill-cam werken, plek `(n)` staat in de chat en klopt met de uitslag; echt doodgaan respawnt meteen.
- [V] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [V] **Opruimen:** Na het einde, na `/floor stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Wereldregels**
- [V] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [V] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [V] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [V] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [V] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [V] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [V] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [V] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [V] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [V] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.
### Maze Protocol (`/maze`)

**Voorbereiding**
- [V] **Setup en validatie:** `/kmcvalidate` en `/maze validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.

**Start en presentatie**
- [V] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [V] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [V] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [V] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [V] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [V] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.

**Randgevallen**
- [V] **Weinig en veel spelers:** Met 1–2 spelers en met 32 spelers + bots (`/kmcbot add 8`): geen lag, genoeg spawns/slots/borden, geen fouten bij meer teams dan plekken.
- [V] **Statistieken en achievements:** Statistieken en eventuele achievements van de game worden bijgewerkt (`/kmcstats`, `/kmcachievements`); waar de game er nog geen heeft staat hij onder "Nog niet gebouwd".
### Crafting Countdown (`/craftcountdown`)

**Voorbereiding**
- [V] **Setup en validatie:** `/kmcvalidate` en `/craftcountdown validate` (of `status`) zeggen "klaar" als alles is ingesteld en noemen per punt wat ontbreekt; zonder setup een duidelijke melding, nooit een crash of een halve start.
- [V] **Testarena en dry-run:** `/kmctest crafting_countdown` maakt of valideert de arena in de eigen void-wereld, `/craftcountdown start dry` speelt de game zonder punten te boeken en zonder fouten.

**Start en presentatie**
- [V] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [V] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [V] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [V] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [V] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [V] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [V] **Opruimen:** Na het einde, na `/craftcountdown stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Wereldregels**
- [V] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [V] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [V] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [V] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [V] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [V] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [V] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [V] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [V] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [V] `/kmctest crafting_countdown`: 8 inleverpunten (vaten) met een crafting table ernaast, 12 **bergen** van blokken (6 soorten) op een ring.
- [V] Geen portable crafting table en geen menu: je mijnt de blokken van een berg met je houweel of bijl en elk blok geeft het item waar het voor staat; een weggehaald blok komt na 15 s terug (`piles.block-respawn-seconds`), behalve als er iemand in staat.
- [V] Craft bij de crafting table bij je inleverpunt; rechtsklik op het inleverpunt van je team levert de bestelde gecraftte items in; een ander team zijn punt → melding.
- [V] Bestelling compleet → opsplitsing (basis + items + snelheid + reeks), nieuwe bestelling, moeilijker na 3; reeks-bonus; laatste 30 s "LAATSTE FASE".
- [V] Draaglimiet, geen onmogelijke bestellingen, `/craftcountdown validate`; na het spel zijn alle bergen weer weg (geen blokken of labels over).
- [V] Duur 300 s met een aftelling in de laatste 30 s (`game.final-countdown-seconds`); een bestelling is nooit onmogelijk (grondstoffen liggen op minstens één berg).
- [V] **Netherite-gereedschap, maximaal verbeterd**: elke speler heeft in de hotbar (slot 1-6) een Houweel met Fortuin III, een Houweel met Zijdeachtige aanraking, een Bijl, een Schop, een Hak (Fortuin III) en een Zwaard (Scherpte V, Looting III), allemaal onbreekbaar met Efficiency V; je kunt ze niet droppen of kwijtraken en een ontbrekend stuk komt vanzelf terug (elke 2 s).
- [V] **Het juiste gereedschap loont (`tools.*`)**: een blok met het juiste gereedschap kapotslaan (erts met een houweel, hooi met de hak, hout met de bijl, zand met de schop, spinnenweb met het zwaard) geeft `tools.right-tool-multiplier` (2×) zoveel items als met het verkeerde; een Fortuin-houweel geeft op erts nog `fortune-multiplier` (1,5×) extra; Zijdeachtige aanraking verandert niets aan de items; het draaglimiet (128) blijft gelden.
- [V] Draaglimiet 160 items totaal, cooldown 2 s per pick; `crafting.workbench-item` geeft/verbergt de draagbare werkbank.
- [V] Bestellingen: `orders.active-per-team`, max 16 per regel, moeilijkheid stijgt met het aantal geleverde bestellingen; waarde per gecraft item (`value`) telt mee in de punten.
- [V] Setup `/craftcountdown`: `world`, `station add` (per team, in team-volgorde), `pile add <type>`, `spawn add`, `validate`, `status`, `reload`.
### Laser Logic (`/laser`)

**Start en presentatie**
- [V] **Voorstelling en countdown:** In de lobby noemt de host de game en het doel en staat de uitlegkaart in de chat (doel, zo werkt het, punten). In de arena volgen de intro-titel en de flyover, dan de **host-scène** (de host verschijnt in de arena, de camera gaat naar hem, hij legt de game uit met beschrijving, regels, besturing en waarschuwingen en verdwijnt weer; dit vervangt de tutorial-tips) en dan een 3-2-1 met geluid; spelers staan vast tot GO en zien de scène zonder te kunnen lopen; spelers zonder team doen niet mee en worden niet door de camera meegenomen.

**Scoreboard, tablist en balken**
- [V] **Tablist:** Teams gesorteerd en in kleur (MCC-stijl, ➤ voor je eigen team), punten live en gelijk aan de sidebar; geesten en uitgeschakelden netjes weergegeven; na de game weer normaal.
- [V] **Bossbar, actiebalk en titels:** Timer, ronde of status kloppen en lopen gelijk met de echte klok; titels/subtitels leesbaar en niet over elkaar; alles verdwijnt aan het eind of bij `stop`.

**Spel**
- [V] **Teams en vijanden:** Teamgenoten en tegenstanders worden goed behandeld (friendly fire alleen waar bedoeld, teamarmor/kleuren, geen schade aan de host of NPC's); iemand zonder team kan niets verpesten.
- [V] **Punten:** Elke puntenbron uit de game geeft punten aan de speler én het team; sidebar = tablist = uitsplitsing (inclusief multiplier van de ronde); met `dry` geen punten; opnieuw spelen telt niets dubbel.
- [V] **Einde en uitslag:** Winnaar en eindstand in titel en chat, uitsplitsing → GG-knop → leaderboard-animatie; de plekken kloppen met de tablist; de eindstand is eerlijk bij gelijkspel.
- [V] **Opruimen:** Na het einde, na `/laser stop` en na `/kmcgame forceskip`: geen entities, blokken, displays, bossbars, effecten, border, tijd/weer, geesten, tijdelijke werelden of vreemde inventaris over; iedereen staat terug in de lobby, zichtbaar en in de juiste gamemode.

**Wereldregels**
- [V] **Blokken slopen:** Alleen wat de game wil kan gebroken worden; al het andere niet (arena, kisten, deuren, itemframes, schilderijen, gewassen, bladeren, vuur); ook niet met explosies, pistons of water/lava; na afloop staat alles weer zoals het was. Probeer het echt: sloop, plaats, sla en kijk wat er gebeurt.
- [V] **Blokken plaatsen en emmers:** Alleen toegestane blokken te plaatsen; emmers, vlam, TNT, ender-kristallen en spawn-eieren kunnen de arena niet verpesten; geen blokken buiten de arena of op andermans plek. Probeer het echt met emmers en TNT.
- [V] **PvP en schade:** PvP is precies zoals bedoeld (aan, uit of alleen na de grace); teamgenoten, friendly fire, spawnbescherming, valschade, brand, verdrinken, honger, explosies en projectielen kloppen; geen schade voor de start, tijdens ceremonies of na het einde. Laat jezelf vallen, verbranden en raken en kijk wat er gebeurt.
- [V] **Mobs:** Alleen de bedoelde mobs verschijnen (natuurlijke spawns uit in de arenawereld en lobby, `arena-worlds.mob-spawning`); mobs vallen geesten of teamgenoten niet aan; geen mobs, items of XP-orbs over na de game.
- [V] **Border en grenzen:** Wie buiten de arena komt (void, border, `void-y`, plafond, muren) wordt teruggezet, krijgt schade of is eruit zoals bedoeld; geen manier om eruit te klimmen of te glitchen; de border krimpt en doet schade zoals de config zegt en is zichtbaar. Probeer er echt uit te lopen, te springen en te klimmen.
- [V] **Items, inventaris en honger:** Kit en items kloppen bij de start en zijn aan het eind weer weg; droppen, wisselen en verplaatsen alleen waar bedoeld; items oppakken van de grond kan alleen wat mag; honger en natuurlijke regeneratie zoals de game wil; kisten, ovens, trechters en ender-kisten alleen waar bedoeld.
- [V] **Recepten en craften:** Craften is geblokkeerd of bedoeld; waar craften erbij hoort (Bingo, Crafting Countdown) werken de vanilla recepten, is het receptenboek bruikbaar en is bij een bestelling of kaartvakje duidelijk wat je nodig hebt; onbedoelde recepten en brouwen, smeden of enchanten leveren geen voordeel op.
- [V] **Wereld, tijd, weer en gamerules:** Tijd, weer, moeilijkheid, gamerules en spawn kloppen in de arenawereld en worden na de game hersteld; geen `NoSuchFieldError` of gamerule-fout in de console op Paper 26.3; slapen, portals en de nether doen niets onbedoelds.
- [V] **Teleporteren en commando's:** Spelers kunnen tijdens de game niet uit de arena komen met ender pearls, chorus fruit, vuurwerk, elytra of commando's (`/spawn`, `/kill`, `/tp`); alleen admins kunnen dat; de game reageert niet verkeerd op spelerscommando's.
- [V] **Interactie met de wereld:** Deuren, knoppen, hendels, kisten, vaten, bedden, ambossen, enchanting/crafting/smithing tables, itemframes, armor stands, boten en minecarts doen alleen wat de game bedoelt; niets kan klem raken of de game blokkeren.

**Game-specifiek**
- [V] `/kmctest laser_logic`: 8 borden op een rij, bij de start een bord per team; spiegel draaien (geluid + deeltjes), straal volgt meteen, ontvangers lichten op.
- [V] **Elke spiegel heeft per puzzel een eigen kleur**; hint 2 noemt "de rode spiegel op (x, y)"; hint 1 noemt de ontvanger met positie en de straalkleur die hij nodig heeft, hint 3 noemt de gekleurde spiegel(s) die nog gedraaid moeten worden (plus deeltjes); "geen hints"-bonus verdwijnt na een hint.
- [V] Het is een stuk moeilijker (puzzels een niveau hoger, meer bochten, afleidende muren en absorbers, de helft van de spiegels staat verkeerd).
- [V] Opgelost bord geeft punten + eerste-bonus, daarna een volgende (moeilijkere); een niet-opgeloste puzzel verloopt op tijd.
- [V] `/laser validate`, `puzzle list/show`; een onoplosbare eigen puzzel wordt afgekeurd.
- [V] Duur 420 s; tijd per puzzel 120 s (`puzzle-seconds`, of de eigen `time-limit-seconds`); moeilijkheid volgt `game.progression` (EASY, EASY, MEDIUM, MEDIUM, HARD, HARD).
- [V] Punten: 100 / 175 / 275 per puzzel, +25 voor het eerste team dat zijn N-de oplost, +15 zonder hint; maximaal 3 hints per puzzel (`hints.max-per-puzzle`), `hints.enabled: false` zet ze uit.
- [V] Een spiegel kan niet vaker dan elke 4 ticks gedraaid worden (`rotate-cooldown-ticks`); deeltjesdichtheid 1–4 (`effects.particle-density`) zonder lag.

**Wereldregels van deze game**
- [V] **Blokken:** niets te breken of te plaatsen; alleen spiegels draaien; het bord wordt bij de start getekend en na afloop teruggezet (de vloer daaronder is zoals voor de game). **PvP/schade:** geen. **Mobs:** geen.
- [V] **Items:** het hint-papier en de interactie zijn niet te droppen; **Grens:** spelers kunnen niet op andermans bord stappen of er doorheen vliegen.

## 4B. Alle powerups, items, events en modifiers — elk apart

### QuakeCraft

**Gemeenschappelijk**
- [V] Powerups verschijnen op de `/qc setpowerup`-plekken volgens `powerup-spawning.weights` (probeer ze met `/qc give <naam>` ook los); het item gloeit en toont zijn naam in je taal en kleur van de zeldzaamheid; oppakken kan alleen door een deelnemer die leeft (geen geest) en zet het item in hotbar-slot 2.
- [V] Een powerup vervangt de vorige; elk gebruik telt af (de naam toont `[n]`), het item verdwijnt na het laatste gebruik; bij een dood is het weg; bij einde of `/qc stop` ruimt alles op (geen entities, mijnen, decoys, sneeuw/rook, pads).
- [V] Teamgenoten raken niets van wat schade of een effect geeft; spawn-bescherming en geesten blijven buiten schot; geluid en deeltjes per wapen; elk wapen werkt ook als je het item snel achter elkaar gebruikt (cooldown).

**Basis**
- [V] **Railgun:** altijd in slot 1; cooldown 1500 ms (actiebalk bij te vroeg), bereik 80, headshot geeft meer punten; geen schade aan teamgenoten.

**Wapens**
- [V] **Sniper:** 3 gebruiken, cooldown 2 s, bereik 350 (`powerups.sniper.max-range`), tracer (`show-tracer`), headshot; schiet over een lange baan en raakt een doel op 300+ blokken.
- [V] **Shotgun:** 5 gebruiken, 800 ms, meerdere kogels met spreiding (8°), bereik 25; dichtbij dodelijker.
- [V] **Machine gun:** 25 gebruiken, salvo van 3 schoten per klik (`burst-count`), bereik 60; geen herhaalde klik nodig voor snelle vuurkracht.
- [V] **Grenade:** 1 gebruik, lont 40 ticks, barst in 40 fragmenten (`powerups.grenade.ray-count`, eerst 18) in alle richtingen; raakt vijanden in de straal (geen teamgenoten); item is meteen weg.
- [V] **Bazooka:** 2 gebruiken, 2,5 s cooldown, raket reist met 1,2 blok per tick, ontploft op een blok of speler; blokken blijven heel.
- [V] **Airstrike:** 1 gebruik, legendary: markeer een doel, na korte vertraging slaan raketten in (instant-kill in het gebied); zeldzaam (weight 3).
- [V] **Proximity mine:** 2 gebruiken: plaatst een mijn die ontploft zodra een vijand dichtbij komt, niet voor teamgenoten; mijnen verdwijnen bij einde van de game.

**Controle en gadgets**
- [V] **Smoke bomb:** 2 gebruiken, lont 20 ticks, rookwolk van 6 s (straal 4) die het zicht blokkeert.
- [V] **Freeze grenade:** 2 gebruiken, 4 s, straal 4,5: vijanden worden trager en springen minder; geen schade.
- [V] **Flashbang:** 2 gebruiken, lont 20 ticks: wie ernaar kijkt is 4 s blind (+ langzaam), iedereen in bereik gloeit 6 s; wie wegkijkt wordt niet verblind.
- [V] **Recon dart:** 3 gebruiken, bereik 60: raak je een vijand dan gloeit hij 8 s door muren; een misser kost geen gebruik.
- [V] **Impulse cannon:** 3 gebruiken, bereik 25, straal 5, rare: knockback-blast, ook om zelf te rocket-jumpen; doodt niet.
- [V] **Jump pad grenade:** 2 gebruiken, lont 16 ticks: tijdelijke jump pad die iedereen kan gebruiken en daarna verdwijnt.
- [V] **Grapple:** 5 gebruiken, bereik 30, cooldown 1 s: trekt je naar het blok waar je op richt; zonder blok in bereik gaat er niets af.

**Nieuw: mobiliteit en controle**
- [V] **Blink:** 3 gebruiken, cooldown 1 s, `range` 14: teleporteert naar waar je kijkt, stopt voor een muur, nooit in een blok; geen ruimte = melding zonder gebruik te verliezen.
- [V] **Switcheroo:** 2 gebruiken, bereik 40: wissel van plek met de vijand die je raakt, ieder behoudt zijn kijkrichting; teamgenoot of misser = melding zonder gebruik te verliezen.
- [V] **Gravity well:** 2 gebruiken, bereik 30, straal 8, 4 s: zwart gat dat vijanden naar het midden trekt; jij en teamgenoten niet; geen schade; verdwijnt op tijd.

**Buffs (direct bij oppakken, geen item)**
- [V] **Speed:** 15 s Speed III (`powerups.speed.amplifier: 2`); daarna weer je basis-Speed I.
- [V] **Shield:** vangt precies één treffer op (geen kill, melding bij beide spelers), vervalt na 25 s.
- [V] **High jump:** 20 s Jump Boost IV (~6 blokken).
- [V] **Rapid fire:** 15 s alle cooldowns half (railgun en elk wapen).
### Block Party

**Overig**
- [V] **CLUTCH SAVE:** alleen als je in de laatste halve seconde (`block-party.game.clutch-window-ticks: 10`) van een verkeerde naar een goede kleur stapt; wie al ≥ 0,5 s op de goede kleur stond krijgt GEEN clutch; melding, punten en highlight kloppen.

**Powerups en admin-commando's (nieuw)**
- [V] **Color Bomb:** gebruik tijdens de kleurkeuze: onder je (radius uit config) verschijnt de JUISTE kleur, ook als de vloer al leeg is gemaakt; item verdwijnt na gebruik.
- [V] **Color TP:** teleporteert je naar het dichtstbijzijnde blok van de goede kleur (veilig, niet in een muur/gat).
- [V] **Speed Boost:** korte snelheid; **Freeze:** de anderen in de radius staan even stil (jij niet); beide verlopen netjes.
### Survival Games 

**Gemeenschappelijk**
- [V] Dit zijn geen powerups maar speciale items uit de loot-tabellen; test elk item één keer uit een kist (`loot.*`, `loot.feast`, `loot.drop`).

**Speciale items**
- [V] **Ender pearl:** werkt in de arena maar niet over de border of door de void-bodem heen; geen teleport uit de arena.
- [V] **Splash potion:** effect op spelers in de buurt, teamgenoten ook (vriendelijk vuur van potions is een test: noteer wat je ziet).
- [V] **Golden apple:** geeft absorptie/regen zoals vanilla; telt als eten.
- [V] **Boog en pijlen (Power):** pijlen raken en tellen als kill/assist; verdwenen pijlen komen niet terug.
- [V] **Gear met zeldzaamheid:** Common / Rare / Epic / Legendary in de lore (Survival Games, `loot.rarity-lore`).
### Hole in the Wall (muren en events)

**Muurtypen (`wall-types`)**
- [V] **NORMAL:** één gat van 3 breed.
- [V] **DOUBLE_HOLE:** twee gaten van 2,6.
- [V] **LOW:** lage balk: je moet springen.
- [V] **HIGH:** hoge balk: je moet sneaken eronderdoor.
- [V] **FAST:** snelle muur (speed-mult hoger); de gaten blijven bereikbaar.

**Events (`events.list`)**
- [V] **Speed Surge:** 8 s lang ×1,35 sneller ("SPEED SURGE").
- [V] **Double Trouble ("MURENREGEN"):** 10 s lang muren dicht op elkaar (×0,55 afstand).
- [V] **Tiny Holes:** 10 s lang gaten ×0,7.
- [V] **Height Chaos:** 14 s lang springen en bukken (lage/hoge/wisselende muren).
- [V] **Speed Spike:** plotselinge versnelling (×1,5), geen duur.
### Knockout Kings (modifiers)

**Modifiers**
- [V] **Power Knockback:** knockback ×1,6.
- [V] **Shrinking Arena:** het platform krimpt tot 40% (minimum 8) en je wordt niet ingesloten.
### Maze Protocol (poorten en items)

**Poorten**
- [V] **Sleutelpoort:** Runner pakt de sleutel en levert af.
- [V] **Codepoort:** Scout ziet de cijfers, Engineer typet ze in; goede code opent, foute kost 5 s.

**Items en extra's**
- [V] **Kaart-item (Navigator):** routes, liften, poorten, kamertypes en Scouts.
- [V] **Lift (blauwe plaat):** een verdieping omhoog of omlaag.
- [V] **Gekraste muur (Scout):** bonuskamer, +25 eenmalig.
### Overige games (kleine items, events en hulpmiddelen)

**Floor Is Falling**
- [V] **Tokens:** 2 stuks, 5 punten eenmalig per speler.

**Laser Logic**
- [V] **Hint 1:** noemt de ontvanger met positie en benodigde kleur.
- [V] **Hint 2:** noemt de verkeerde spiegel met kleur en positie.
- [V] **Hint 3:** toont (een deel van) het oplospad met deeltjes; elke hint haalt de "geen hint"-bonus weg; maximaal 3 per puzzel.

**Crafting Countdown**
- [V] **Houweel en bijl:** gereedschap om bergblokken te mijnen; niet te droppen.
- [V] **Pile-types:** Houthakkers, Mijn, Boerderij, Mob-buit, Markt en Schatkamer, elk met eigen items en herstel.

## 5. Lobby, data, platform, stream

- [V] Lobby anti-grief: itemframes, emmers, kisten en ender pearls zijn in de lobby geblokkeerd. (De lobbyspelletjes /ttt, /darts, vissen, parkour en /lobbyspleef zijn verwijderd.)
- [V] Rank-NPC's (`/kmclobbynpc rank set 1…`, `list`, `rank remove here`, `despawnall`) met de skin en punten van de speler op die plek, live bijgewerkt.
