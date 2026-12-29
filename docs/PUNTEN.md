# Punten: zo werkt het en zo pas je het aan

Alle bedragen per game staan in [PUNTEN-VOORSTEL.md](PUNTEN-VOORSTEL.md). Dat voorstel is goedgekeurd en ingebouwd.

## Kort

1. Tijdens een game worden acties alleen verzameld.
2. Aan het eind worden alle acties samen omgerekend naar een vaste pot: 62,5 punten per speler, dus 2000 bij 32 spelers.
3. Daar komen de plaatsing en de teambonus bij. Zo is elke game evenveel waard.
4. Alles gaat keer de multiplier van de ronde: van ×1 naar ×2,5, en de laatste game ×3.
5. Punten van een speler tellen ook voor zijn team.

## Nagemeten

Alle 18 games zijn op een testserver gespeeld door nagebootste spelers.

| Test | Uitbetaald per game |
|---|---|
| 24 spelers, 15 games | 6200 tot 8900 |
| 32 spelers, Formula MC | 7968 |
| 12 spelers, TGTTOS | 4138 |
| 12 spelers, Adventure Escape | 4018 |

De totalen van spelers en teams kwamen steeds overeen met het puntenboek. Sommige acties konden de nagebootste spelers niet doen, zoals een eindbaas verslaan of een rij in Bingo halen. Hoe vaak die voorkomen, weten we pas na een echte game.

## Aanpassen

Open `plugins/KMCCore/points.yml`:

| Blok | Wat |
|---|---|
| `multiplier` | Hoe het toernooi opbouwt |
| `comeback` | Extra voor het laatste team |
| `placement`, `team-bonus`, `team-game` | Punten per plek |
| `action-pot` | Grootte van de pot en het maximum per speler en per team |
| `prizes` | Kleine toernooiprijzen; 0 = uit |
| `actions` | Wat elke actie in elke game waard is; 0 = uit |

- Maak je een actie meer waard, dan worden de andere acties in die game vanzelf iets minder waard. De pot blijft gelijk.
- Een oude `points.yml` wordt bij het opstarten bewaard als `points-old.yml`; daarna komt er een nieuwe.
- Elke uitbetaling staat in `ledger.csv`, met de game en de reden erbij.
