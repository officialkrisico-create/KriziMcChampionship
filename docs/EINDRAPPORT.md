# Eindrapport herbouw KMC

Stand op 29 december 2026. Wat hier als "getest" staat, is ook echt uitgevoerd. Wat alleen jij kunt beoordelen, staat er als open.

**Kort:** alle stappen van het plan zijn gebouwd en alle automatische tests slagen. KMC is nog **niet** af volgens jouw eigen eisen: niemand heeft
het met echte Minecraft-clients gespeeld en er is geen effect op het oog goedgekeurd. Ook halen zeventien van de achttien games het niveau van
Hole in the Wall nog niet, waarvan zeven nog lang niet; zie [GAMES-CHECKLIST.md](GAMES-CHECKLIST.md).

## 1. Wat er veranderd is

- Acht games, de aparte finale en ongebruikte systemen zijn weg.
- Eén core en één database, met back-up en migratie.
- De boten van Formula MC botsen niet meer met elkaar, maar wel met de baan.
- Hole in the Wall, SkyWars, QuakeCraft, Spleef, TNT Tag, TGTTOS en Skybound Sprint zijn vernieuwd.
- Nieuw: de Pyro Engine met 65 effecten, een show-editor, een testarena en de game Pyro Panic.
- Nieuw na de herbouw: Chaos Carousel, een draaiende arena waarin een rad steeds de spelregels verandert.
- Teams met aanvoerders, aanmelden, stemmen en één plek voor alle punten.
- Een nieuwe opening met lore, camera's, teamintro's, vuurwerk en een officieel startmoment.
- Menu's, host, ceremonies en uitslagen in Nederlands en Engels.

## 2. Architectuur

Paper-plugins, geen mod: spelers hoeven niets te installeren. Alleen Formula MC gebruikt serverinterne code, via de kleine module `nms-stubs`.

| Module | Taak |
|---|---|
| `KMCCore` | teams, punten, toernooi, database, menu's, host, ceremonies (bevat `kmc-core` en `kmc-stats`) |
| `kmc-game-api` | wat elke game deelt: start, rondes, pauze, einde, opruimen |
| `PyroEngine` | al het vuurwerk; de rest van KMC werkt ook zonder |
| 18 games | elk een eigen plugin |

## 3. Verwijderde games

Survival Games, MobMayhem, Elytra Endrium, Floor Is Falling, Maze Protocol, Dodgebolt, Rising Inferno en Crown Control. Op jouw verzoek zijn daarna ook Bomberman, Speed Build en Zone Zero verwijderd. Een zoektocht door code, configuratie en README
vindt ze niet meer; alleen oude notities en de testlijst noemen ze nog.

## 4. Verbeterde games

| Game | Belangrijkste verbetering |
|---|---|
| Formula MC | boten zonder onderlinge botsing, wel met muren |
| Hole in the Wall | krimpende arena, eerlijke patronen, oplopende moeilijkheid |
| SkyWars, Spleef, TNT Tag, QuakeCraft, TGTTOS, Skybound Sprint | vernieuwde regels, eerlijke uitslag, opruimen, stoppen tussen rondes |
| Alle games | er kan er maar één tegelijk lopen; punten worden nooit dubbel uitbetaald |

## 5. Hoe Pyro Panic werkt

Spelers staan op een dak van tegels. Gemarkeerde tegels laten zien waar shells inslaan; de kleur verraadt het patroon. Wie op zo'n tegel staat, is uit. Na elke ronde valt de
buitenste rand weg en de laatste wint. Vóór elke golf controleert de game of je vanaf iedere tegel op tijd op een veilige kunt komen. Het vuurwerk tekent alleen; de game beslist.

## 6. Geïmplementeerde effecten (65)

De volledige lijst met uitleg en instellingen staat in [PYRO-EFFECTEN.md](PYRO-EFFECTEN.md): klassieke boeketten, hangend en vallend, beweging en splitsing, flits en glitter, vormen,
grond en opstijgend, geluid, en afvuurpatronen.

## 7. Visueel goedgekeurde effecten

**Geen.** Dat oordeel is aan jou: `/pyro test <effect>` en daarna `/pyro rate <effect> goedgekeurd`.

## 8. Effecten met beperkingen

| Effect | Beperking |
|---|---|
| 3D Cube en 3D Cylinder | alleen herkenbaar terwijl ze groeien |
| Aquacarpets | zoekt zelf geen water en spiegelt niet |
| Flash | vaste grootte, verlicht de omgeving niet |
| Lancework | alleen A-Z, 0-9 en enkele tekens |
| Salute, Titanium Salute, Whistle, Hummer, Sizzle | gewone Minecraft-geluiden; eigen opnames kunnen via een resourcepack |

Een speler met deeltjes op "minimaal" ziet bijna niets.

## 9. Hoe de Pyro Engine werkt

Elke ster heeft een plaats, snelheid, zwaartekracht, kleurverloop en spoor, en wordt met deeltjes getekend. Er is een limiet per tick; bij drukte of een trage server vallen eerst sporen
weg. Er worden geen vanilla vuurpijlen gebruikt. Uitleg: [PYRO-ONTWIKKELEN.md](PYRO-ONTWIKKELEN.md).

## 10. De show-editor

`/pyro edit <show>` opent een show in het spel: regels toevoegen, verplaatsen, testen en bewaren. `/pyro show check <show>` noemt elke fout met de regel erbij.

## 11. Zelf een effect toevoegen

Voeg het toe in `PyroEngine/.../effects/` volgens het voorbeeld in [PYRO-ONTWIKKELEN.md](PYRO-ONTWIKKELEN.md), draai de tests en bekijk het met `/pyro test`.

## 12. Zelf een show maken

Begin met `/pyro show copy voorbeeld mijnshow`. Gebruik hem in de ceremonie met `/kmcopeningsceremony show <moment> mijnshow`.

## 13. De testarena

`/pyro arena create` maakt een eigen wereld met een veld en publieksplek. Daarna `/pyro arena tp`, `/pyro arena fly` en `/pyro test <effect>`.

## 14 en 15. Uitgevoerde en geslaagde tests

| Test | Resultaat |
|---|---|
| Automatische tests (`mvn package`) | 749 geslaagd, 0 mislukt |
| Hele opening op een Paper-server, 16 nagebootste spelers in twee talen | geslaagd: 9,5 minuut speltijd, vuurwerk opent op nul, zwaarste gemeten gemiddelde 17 ms per tick (50 is de grens) |
| Opening overslaan tijdens de lore en tijdens het aftellen; start zonder Pyro Engine | geslaagd |
| Slotceremonie met nacht, scoretorens, vliegtuig en slotvuurwerk (met en zonder host, en overgeslagen); cameravlucht door een arena en door de testarena | geslaagd |
| De zeventien games van de herbouw starten, een minuut spelen en stoppen | geslaagd, geen fouten, niets blijft achter |
| Bootrace van Formula MC | geslaagd met 32 boten: geen boot bleef haken en geen onderlinge botsingen. 28 finishten; de drie langzaamste haalden de tijd niet en één bestuurder werd voor de test van de server gehaald |

## 16. Niet geslaagd of niet uitgevoerd

- **Geen test is mislukt gebleven.**
- **Echte clients:** niets is met echte spelers getest. Beeld, geluid, soepelheid en speelplezier zijn dus onbekend.
- **Jouw bestaande database** is niet gemigreerd; de migratie is alleen in tests uitgevoerd, met back-up vooraf.
- **Volle server:** er zijn games met 16 nagebootste spelers getest, alleen de bootrace met 32.

## 17. Resterende problemen

- Antwoorden op beheerderscommando's zijn grotendeels alleen Nederlands.
- Stop je een game halverwege, dan betalen de meeste games de stand van dat moment uit. Wil je die punten niet, zet dan met `/event rollback` de automatische momentopname van vóór de game terug.
- Je eigen `ceremonies.yml` en `host.yml` op de server gaan voor. Regels die je zelf hebt aangepast, verschijnen pas in het Engels als je de vertaling in `lang/host.en.txt` zet.

## 18. Opstarten en onderhouden

1. Zet alle KMC-jars van dezelfde versie samen in `plugins/` en start de server (Paper 26.3, Java 25).
2. `/kmcvalidate` vertelt wat er nog mist; `/kmcchecklist` is de lijst voor de avond zelf.
3. `/kmcauto start` begint het toernooi, `/kmcauto recover` herstelt na een crash.
4. Stop de server altijd met `stop` en bewaar af en toe een kopie van `plugins/KMCCore`.

De volledige handleiding is de [README](../README.md); wat je nog zelf moet testen staat in [TESTEN.md](TESTEN.md).
