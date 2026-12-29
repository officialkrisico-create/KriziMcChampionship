# Statistieken van KMC

Stand: 29 december 2026. Dit zijn alle statistieken die KMC opslaat, waar ze staan en of ze een nieuw toernooi overleven.

## 1. De twee bestanden die je zelf kunt openen

Ze staan in `plugins/KMCCore/statistics/` en openen direct in Excel. Ze worden bijgewerkt na elke game en blijven voor altijd bewaard.

**`players.csv`: één regel per speler, over alle toernooien**

| Kolom | Betekenis |
|---|---|
| speler, uuid | Naam en vaste code van de speler |
| toernooien, games | Hoeveel toernooien en games gespeeld |
| gewonnen, podiumplekken | Hoe vaak 1e, en hoe vaak in de top 3 |
| punten | Alle punten, met de multiplier |
| punten_zonder_multiplier | Alle punten, eerlijk te vergelijken tussen vroege en late rondes |
| gemiddeld_per_game | Gemiddelde punten per game, zonder multiplier |
| beste_game, beste_game_punten | De game met het beste resultaat |
| gemiddelde_plek | Gemiddelde plek per game (lager is beter) |
| kills, keer_uitgeschakeld, kills_per_keer_uit | Gevechten |

**`per-game.csv`: één regel per speler per gespeelde game**

Kolommen: toernooi, editie, gamenummer, tijd, game, uuid, speler, team, plek, spelers, punten, punten_zonder_multiplier, kills, keer_uitgeschakeld.

Sluit het bestand in Excel voordat er een game eindigt. Staat het nog open, dan probeert KMC het later opnieuw.

## 2. Alles wat KMC opslaat

| Wat | Waar | Blijft na een toernooi? | Te zien via |
|---|---|:-:|---|
| Punten, kills, uitgeschakeld, winsten, reeks, gespeelde games, speeltijd | `kmccore.db`, tabel `players` | Seizoenswaarden beginnen opnieuw | `/kmcstats`, `/kmclb` |
| Teampunten, winsten, aanvoerder | `kmccore.db`, tabel `teams` | Punten beginnen opnieuw | `/kmclb` |
| Einduitslag per toernooi | `kmccore.db`, geschiedenistabellen | Ja | Hall of Fame |
| Volledige editie: teams, spelers, games, awards | `history/edition-<nummer>.yml` | Ja | `/kmcseason` |
| Elke toegekende punt met reden, ronde en multiplier | `ledger.csv` | Nee, alleen het huidige toernooi | Statistiekenboek, `/kmcheatmap` |
| Bijzondere momenten: kill, uitgeschakeld, clutch, race, parkour, beste speler | `highlights.csv` | Nee, alleen het huidige toernooi | Awards, statistiekenboek |
| Resultaat per speler per game | `statistics/per-game.csv` | Ja | Statistiekenboek |
| Totalen per speler | `statistics/players.csv` | Ja | Statistiekenboek |
| Record per game en je eigen record | `game-records.yml` | Ja | `/kmcgamerank`, `/kmcmyrecords` |
| Baanrecords en sectortijden | `track-records.yml` | Ja | `/kmctrack` |
| Achievements en voortgang | `kmccore.db`, tabellen `player_achievements` en `achievement_progress` | Ja | `/kmcachievements` |
| Persoonlijke doelen | `goals.yml` | Nee | Doelenmenu |
| Vrienden | `friends.yml` | Ja | Vriendenmenu |
| Tijdstippen voor videoclips | `clip-markers.csv` | Ja | Het bestand zelf |

## 3. Wat er veranderd is

| Verandering | Waarom |
|---|---|
| Nieuw: `per-game.csv` en `players.csv` | Na een toernooi gingen de cijfers per game verloren |
| Nieuw: hoe vaak je bent uitgeschakeld, per game | Dat werd niet per game bijgehouden |
| Kills tellen overal op dezelfde manier | Awards, boekje en aftiteling konden verschillen |
| Records tellen zonder multiplier | Anders is een record in de laatste ronde altijd hoger |
| Oude records staan in `game-records-old.yml` | Ze zijn niet te vergelijken met de nieuwe, maar wel bewaard |

## 4. Wat er is, maar niets doet

| Wat | Uitleg |
|---|---|
| Tabel `point_awards` in de database | Wordt aangemaakt maar nooit gevuld; `ledger.csv` doet dit werk al |
| Losse game-statistieken in kmc-stats | Alleen in het geheugen, voor de clutch-meldingen en de beste speler van een game |

## 5. Let op

- Het punten-overzicht verandert nog als jij het nieuwe puntensysteem kiest. De kolommen blijven dan gelijk, maar oude en nieuwe punten zijn niet te vergelijken.
