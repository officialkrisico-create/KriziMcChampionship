# PUNTEN — wat elke game oplevert (schatting)

Alles hieronder is **uitgerekend uit de configs en de code, niet gemeten**. Een echt cijfer krijg je door een game te spelen en `ledger.csv`
(of `/kmcseason`) te bekijken. Aannames: 8 teams van 4 (32 spelers), één normale game (een serie van 3 rondes telt samen ook als één game).

## Hoe de punten werken

- **Plaatsing (kern, `points.yml`)**: bijna elke game roept `awardPlayerPlacement` aan: 1e 500, 2e 400, 3e 325, 4e 275, 5e 225, 6e 200, 7e 175, 8e 150,
  daarna een rechte lijn naar 10 bij de 32e plek. De losse `placement:`-tabellen in de game-configs (SkyWars, Spleef,
  Adventure Escape ...) worden **niet gebruikt**; alleen deze ene curve telt.
- **Teamplaatsing (kern)**: 1e team 1000, 2e 600, 3e 300, 4e 100, aan het team (niet aan spelers). Elke game betaalt dit nu.
- Daarbovenop: de eigen punten van de game (kills, checkpoints, rondes ...). Alles keer de multiplier van de ronde (kills niet).

## Gevonden en opgelost

- **Fout in de plaatsingscurve**: de 9e plek kreeg 374 punten, meer dan de 4e (275) t/m 8e (150); de 10e 358, enzovoort. Nu loopt de curve
  van de 8e (150) in een rechte lijn naar de 32e (10): de 9e krijgt 144 (met test).
- **Spleef**: de drops kwamen nooit (zie eerder), niets met punten.
- **Laser Logic**: puzzelpunten lager (60/100/160/220) en een limiet van 1500 per team en 600 per speler per game.
- **Floor Is Falling en Skybound Sprint** betaalden de teamplaatsing niet; nu wel.

## Schatting per speler en per team (één game)

| Game | Winnaar-speler | Middenmoot | Opmerking |
|---|---|---|---|
| Quake Craft | ~1100 | ~250 | kills ×10-12 over 3 rondes + 500 plaatsing + winbonus |
| TNT Tag | ~950 | ~200 | 60 per overleefde ronde + 10 per tag |
| Spleef | ~930 | ~180 | 35 per eliminatie, 200 winbonus, 5 per val van een ander |
| Hole in the Wall | ~900 | ~200 | 100/75/60... per ronde + 500 plaatsing + muren-mijlpalen |
| SkyWars | ~775 | ~175 | 25 per kill |
| Bingo | ~700 | ~150 | vakjes en lijnen + plaatsing |
| Adventure / TGTTOS | ~650 | ~150 | 500 plaatsing + checkpoints of rondeplaatsing |
| Rising Inferno | ~580 | ~110 | 500 plaatsing + 30 finish + 10 per orb |
| **Mob Mayhem** | **~1700+** | ~700 | 100 per wave voor elke levende speler (10 waves) + mob-punten + 500 plaatsing |
| Block Party | ~450 | ~50 | eigen systeem (200/150/100 + 10 per ronde + 150 laatste team), géén kernplaatsing |
| Floor Is Falling / Skybound / Maze / Formula | ~350-450 | ~100 | eigen plaatsing 320 aflopend + kleine extra's |
| Bomberman | ~450 | ~120 | plaatsing 320 aflopend + 40 per speler opgeblazen + 2 per krat + 30 als je staat |
| Knockout Kings | ~500 | ~120 | eliminaties, heuvel (max 60 per ronde), rondewinst |
| Speed Build | ~700 | ~300 | per bouw 100 × nauwkeurigheid + tijdbonus, geen plaatsing |

Teamgames (de punten staan op het team, ~4 spelers verdeeld):

| Game | Winnend team | Opmerking |
|---|---|---|
| Blockball | ~2100 + 1000 | 7 wedstrijden × 300 (winst), goals 10 |
| Zone Zero | ~2100 + 1000 | tot 7 punten per seconde bij 4 zones |
| Laser Logic | max 1500 + 1000 | begrensd |
| Dungeon Draft | ~1000-1500 + 1000 | kamer-beloningen 100-300, bossbonus |
| Crafting Countdown | ~1000 + 1000 | bestellingen, snelheid, reeksen |
| Crown Control | ~540 + 1000 | **laag** |

Een winnend team in een spelergame haalt ongeveer 4 × 500-900 (de vier spelers staan hoog) + 1000 = 3000-4000; het slechtste team ~400.

## Uitschieters en voorstel

1. **Mob Mayhem is veruit het hoogst** (~1700 per overlevende): voorstel `game-scale: mob_mayhem: 0.5`.
2. **Crown Control en Block Party zijn laag**: voorstel `crown_control: 2.0` en `block_party: 1.5`.
3. **Teamgames (Blockball, Zone Zero)** komen op ~2100 team-punten, een spelergame levert een winnend team ~3000+: een derde onder de rest;
   voorstel Blockball/Zone Zero ×1.3 of de winstpunten per wedstrijd omhoog.
4. Streefwaarde: een winnaar ~700-900 per game, middenmoot ~150-250, winnend team ~2500-3500.

## Ingesteld

In `points.yml` staat nu: mob_mayhem 0.5, crown_control 2.0, block_party 1.5, blockball 1.3, zone_zero 1.3. Een server die al een eigen `plugins/KMCCore/points.yml` heeft houdt zijn oude bestand: kopieer het blok `game-scale` daarheen.

## De regelknop

In `plugins/KMCCore/points.yml` staat nu `game-scale: {}`. Een factor per game-id vermenigvuldigt alles wat die game betaalt (kills,
objectives, plaatsing, teambonus):

```yaml
game-scale:
  mob_mayhem: 0.5
  crown_control: 2.0
```

Spelgrenzen per game kan ook: `points.max-per-player` en `points.max-per-team` in de config van elke arcade-game.
