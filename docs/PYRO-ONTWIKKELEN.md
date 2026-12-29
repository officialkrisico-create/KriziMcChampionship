# Pyro Engine: zelf effecten en shows maken

De module `PyroEngine` tekent al het vuurwerk van KMC met stippen (particles) en geluid; er komen geen vanilla vuurwerkpijlen aan te pas. Pyro Panic
gebruikt dezelfde bibliotheek. Alle effecten met uitleg en parameters staan in [PYRO-EFFECTEN.md](PYRO-EFFECTEN.md).

## Hoe het in elkaar zit

| Package | Wat |
|---|---|
| `engine` | Sterren, zwaartekracht, kleurverloop, budget. Weet niets van Bukkit en is daardoor los te testen. |
| `effects` | De 65 effecten, per groep een klasse (`Bouquets`, `Hanging`, `Movers`, `Details`, `Shapes`, `GroundEffects`, `Noises`, `Patterns`). |
| `show` | Een showbestand lezen (`Show`), controleren en omzetten naar schoten (`ShowCompiler`), afspelen (`Performance`), choreografieën. |
| `plugin` | De server: tekenen (`BukkitCanvas`), `/pyro`, menu's, testarena, meetresultaten. |

Eén ster is een `Star`: plaats, snelheid, `gravity`, `drag`, `life`, kleurverloop, spoor (`Tail`) en gedrag (`motion`, `twinkle`, `onEnd`). `Sky` laat alle
sterren per tick bewegen en tekent ze. `Budget` bewaakt het aantal stippen per tick; is het op, dan vallen eerst sporen en daarna sterren weg. Dat staat
bij elke meting als "weggelaten".

## Een effect toevoegen

1. Kies de klasse van de groep in `PyroEngine/src/main/java/nl/kmc/pyro/effects/` en voeg in `register` toe:

   ```text
   lib.register(shell(info("mijn-effect", "Mijn effect", BOUQUET)
           .real("Wat het echte vuurwerk doet.")
           .how("Hoe het hier is nagemaakt.")
           .limits("Wat Minecraft niet kan (weglaten als er niets is).")
           .with(SHELL).def("stars", 70, "life", 40, "colors", "gold>red"), b -> {
       b.bang();
       for (double[] d : b.sphere(b.count("stars"))) b.star(d, 1);
   }));
   ```

   `shell` gaat in de lucht open; `mover`, `detail`, `ground`, `noise`, `pattern` en `combo` staan in `Make.java`.
   `b.count(...)` houdt rekening met het prestatieprofiel, dus gebruik nooit een vast aantal.
2. Eigen parameters: `.with(ParamSpec.num("core", 0.4, 0.1, 0.9, "uitleg"))` en lezen met `b.params.num("core")`.
3. Werk het document bij en draai de tests: `mvn -pl PyroEngine -am test -Dpyro.docs=write`. De test telt de effecten; pas dat aantal bewust aan.
   De tests controleren van elk effect dat het iets laat zien, ophoudt en binnen het budget blijft.
4. Bekijk het in het spel: `/pyro test mijn-effect size=14`, naast een ander met `/pyro compare peony mijn-effect`, en geef je oordeel met `/pyro rate`.

**Status.** Zonder jouw oordeel staat elk effect op "Technisch getest": de tests slagen, maar niemand heeft gezegd dat het er goed uitziet.
Alleen `/pyro rate <effect> <status>` verandert dat.

## Een show maken

Shows staan in `plugins/PyroEngine/shows/<naam>.yml`. Begin met `/pyro show copy voorbeeld mijnshow`; het voorbeeld legt elk onderdeel uit.

- **Tijd:** `40` (ticks), `2s`, `1:30` of `16b` (tel 16, met `bpm` en `offset`). Het is het moment van afvuren, niet van opengaan.
- **Regel:** `at` en één van `effect` (met parameters), `part` (een deel uit `parts`) of `choreo` (patroon over meerdere launchers).
- **Extra:** `launcher(s)`, `lean`, `repeat` met `every`, `mirror: true`.

`/pyro show check <naam>` noemt elke fout met de regel erbij, `/pyro show play <naam>` speelt af en `/pyro edit <naam>` bewerkt in het spel.

**Kleuren van de teams.** `colors: teams` neemt de kleuren van de teams die meedoen; test je los met `/pyro show play`, dan zijn het de acht standaardkleuren.

## De shows van de ceremonie

`kmc-opening`, `kmc-teams`, `kmc-games`, `kmc-kaart` en `kmc-start` (opening) en `kmc-slot`, `kmc-derde`, `kmc-tweede`, `kmc-winnaar`, `kmc-mvp` en `kmc-finale` (sluiting) staan ook in `plugins/PyroEngine/shows`. Pas ze aan of maak een eigen show en kies
die met `/kmcopeningsceremony show <moment> <show>`. De ceremonie loopt door als een show stopt of een fout heeft. Bij `kmc-start` ligt één ding vast: het aftellen duurt
tien seconden. Een hoge shell gaat pas ongeveer 1,9 seconde na het afvuren open, dus vuur de grote salvo's rond `8s` af. De plek is achter het podium, of waar jij
`/kmcopeningsceremony place` typt terwijl je naar het publiek kijkt.

## Vanuit een andere plugin

KMCCore en de game-API laden vóór de Pyro Engine en kennen haar niet. Zij gebruiken `nl.kmc.core.Fireworks` (`show` en `shell`); zonder Pyro Engine gebeurt er dan niets.
Een game kan de engine wel rechtstreeks gebruiken:

```text
PyroEngine e = PyroEngine.get();                 // null als de plugin er niet is
if (e != null) e.play("mijnshow", plek, run -> { /* klaar */ });
```

Zet `PyroEngine` als `softdepend` en laat het spel zonder vuurwerk doorgaan. Vuurwerk beslist nooit iets: in Pyro Panic bepaalt alleen de game welke
tegels gevaarlijk zijn, `Visuals` tekent dat.

## Prestaties

`/pyro profile low|balanced|high` kiest het aantal stippen per tick. Daarnaast is er `max-packets-per-tick`, verdeeld over alle kijkers, en wordt er
gehalveerd als de server trager is dan `slow-server-ms`. `/pyro results` toont de laatste metingen.
