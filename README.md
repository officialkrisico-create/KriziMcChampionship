# KMC Tournament — Wiki & Setup Guide

A multi-game tournament system for Paper 26.3 / Java 25. One core plugin
manages teams, points, and tournament flow; 17 mini-game plugins plug in
as the rotation, and the Pyro Engine draws the fireworks.

KMC is played in Dutch and in English: everybody chooses a language on the first join and can change it with `/kmclanguage`.
The tournament, the ceremonies, the host and the menus follow that choice. The answers to setup commands for admins are mostly Dutch.

> **Audience:** server operators setting this up for the first time,
> and players who want to understand how the tournament works.

---

## Contents

- [What you get](#what-you-get)
- [Prerequisites](#prerequisites)
- [First-time install](#first-time-install)
- [Running a tournament](#running-a-tournament)
- [How the tournament works (player view)](#how-the-tournament-works-player-view)
- [Special moments](#special-moments)
- [The tutorial hub](#the-tutorial-hub)
- [Teams](#teams)
- [Points & scoring](#points--scoring)
- [Per-game setup guides](#per-game-setup-guides)
  - [SkyWars](#skywars)
  - [QuakeCraft](#quakecraft)
  - [Spleef](#spleef)
  - [TGTTOS](#tgttos)
  - [TNT Tag](#tnt-tag)
  - [Skybound Sprint (the former Parkour Warrior)](#skybound-sprint)
  - [Adventure Escape](#adventure-escape)
  - [Bingo](#bingo)
  - [Block Party](#block-party)
- [Scoring reference](#scoring-reference)
- [Admin commands cheat sheet](#admin-commands-cheat-sheet)
- [QuakeCraft arsenal & gadgets](#quakecraft-arsenal--gadgets)
- [Player commands](#player-commands)
- [Opening ceremony](#opening-ceremony)
- [Voting](#voting)
- [Commands and permissions](#commands-and-permissions)
- [Testing](#testing)
- [Adding your own games, effects, shows and arenas](#adding-your-own-games-effects-shows-and-arenas)
- [Maintaining KMC](#maintaining-kmc)
- [Troubleshooting](#troubleshooting)

---

## What you get

### Core features (KMCCore)

- **Team system** — players assigned to colored teams, persistent across games
- **Tournament mode** — chains the chosen games with round multipliers (×1 up to ×5)
- **Points system** — all per-game scoring funnels through a central API; team aggregation automatic
- **Leaderboards** — `/kmclb teams` and `/kmclb players` (paginated)
- **Hall of Fame** — top-stat NPCs permanently displayed in lobby (kills / wins / streak)
- **Achievements** — 60 built-in achievements (two for every game) with server-wide unlock broadcasts; the vanilla advancement tabs are hidden
- **Tutorial hub** — `/tutorial` explains every system (points, teams, voting,
  achievements, your own progress) and links straight into the real GUI for each
- **Stats GUI** — multi-page per-player stats with `/kmcstats`
- **Tournament history** — completed tournaments archived and queryable
- **Voting** — players vote for the next game via `/kmcvote`
- **Automation** — auto-progresses the rotation when each game ends
- **Per-game start presentation** — teleport+freeze, intro title, an arena
  camera flyover (auto-generated if none is recorded), tutorial tips, then a
  countdown — see [Special moments](#special-moments)
- **Golden Hour** — one random, unannounced round per tournament raises the multiplier by 0.5 (never above ×3)
- **Comeback bonus** — the last-place team gets a scoring boost once a real gap has formed
- **Fan Favorite vote** — players vote for their favourite moment after the tournament ends
- **Easter egg NPCs** — hidden lobby NPCs with their own line; find them all for an achievement
- **Simulation** — test scoring math without running real games (`/event simulate`)
- **Snapshots / rollback** — recover from disasters with `/event rollback`
- **Map rotation** — multi-map games (TGTTOS, etc.) cycle automatically
- **Lobby NPCs** — clickable game-launch NPCs in lobby
- **Player preferences** — opt in/out of features via `/kmcprefs`
- **Server health monitor** — TPS, RAM, online count — `/kmchealth`
- **Discord integration** — automatic webhook posts for game results and achievements

### The 17 mini-games

| Game | Style | Players |
|---|---|---|
| **SkyWars** | PvP, last alive, sky islands | Teams |
| **QuakeCraft** | PvP, railguns, first to kill limit | Teams |
| **Spleef** | Floor-breaking, last alive | Teams |
| **TGTTOS** | Race to the other side, multi-round | Teams |
| **TNT Tag** | Hot-potato with TNT | Solo |
| **Skybound Sprint** | Wipeout-style obstacle course above a mud pool (bouncing balls, rings, fake doors, rolling logs, trampolines, a 100-block slide) | Solo with team scoring |
| **Adventure Escape** | Three-lap circuit: launch pads, elytra, trident canal | Teams |
| **Bingo** | Collect items to complete a bingo card | Teams |
| **Block Party** | Colour-elimination, last standing | Solo with team scoring |
| **Hole in the Wall** | Dodge giant walls sweeping over a round platform, multi-round | Solo with team scoring |
| **Formula MC** | Boat racing over a hand-built ice circuit — laps, checkpoints, no collisions | Solo with team scoring |
| **Knockout Kings** | Knock everybody off the platform | Solo with team scoring |
| **Crafting Countdown** | Gather, craft and deliver orders against the clock | Teams |
| **Laser Logic** | Mirror and laser puzzles | Teams |
| **Blockball** | Football with a block ball | Teams |
| **Pyro Panic** | Dodge fireworks that hit a shrinking roof; the colour tells the pattern | Solo with team scoring |
| **Chaos Carousel** | A turning arena where a wheel keeps changing the rules of the game | Solo with team scoring |

---

## Prerequisites

| Software | Version |
|---|---|
| Paper | 26.3 |
| Java | 25 |
| RAM | 6 GB minimum, 8 GB+ recommended for 32+ players |

### Soft dependencies (highly recommended)

- **FancyNpcs** — for lobby NPCs and Hall of Fame statues
- **WorldEdit** or **FastAsyncWorldEdit** — for arena pasting in some games
- **Multiverse-Core** — for managing multiple arena worlds

These are optional. Without them, NPC-related features are disabled but
everything else works.

---

## First-time install

### 1. Build the plugins

```bash
mvn clean install
```

This builds all modules in dependency order. If it fails, build KMCCore first:

```bash
mvn clean install -pl KMCCore -am
mvn clean install
```

On Windows use the included helper:
```bat
build-all.bat
```

Copy all JARs from each module's `target/` folder into your server's `plugins/` directory:

```
KMCCore/target/KMCCore-*.jar
SkyWars/target/SkyWars-*.jar
bingo/target/bingo-*.jar
kmc-game-api/target/kmc-game-api-*.jar
PyroEngine/target/PyroEngine-*.jar
... (all 17 game JARs)
```

### 2. Plugin load order

Paper resolves load order automatically via `depend`/`softdepend` in each `plugin.yml`.
The order is:

| Priority | Plugin | Role |
|---|---|---|
| 1 | `KMCCore` | Teams, points, lobby, commands, database, statistics and achievements |
| 2 | `kmc-game-api` | Base game manager and plugin template, `/kmctest`, `/kmcbot` |
| 3 | `PyroEngine` | Fireworks library, `/pyro`, test arena and shows (optional: Pyro Panic also runs without it) |
| 4+ | All 17 game plugins | Any order |

`kmc-core` and `kmc-stats` are libraries inside the KMCCore jar, **not** plugins. Coming from an earlier build? Remove the jars
of `kmc-core`, `kmc-stats` and `kmc-tournament-engine` from `plugins/`; KMCCore reports it in the console and in `/kmcvalidate`
when one of them is still loaded.

### Data and backups

Everything is stored in one SQLite file, `plugins/KMCCore/kmccore.db`. Saving happens on a background thread, in order, and the
server waits for it when it stops. When a new version changes the database, a complete copy is first written to
`plugins/KMCCore/backups/`; without that copy nothing is changed and KMCCore refuses to start. To go back: stop the server, remove
`kmccore.db`, `kmccore.db-wal` and `kmccore.db-shm`, and put the copy back under the name `kmccore.db`. The achievements of the former
`plugins/KMCCoreV2/kmc_v2.db` are imported once; that file is left in place and is no longer used.

### 3. First startup

Start the server. All plugins generate their default `config.yml` files. You'll see:

```
[KMCCore] enabled
[SkyWars] enabled
[bingo] enabled
...
```

Stop the server and configure (see next steps).

### 4. Set up the lobby

Build or paste your lobby world. Then in-game, stand at the spot where
players should spawn between games and run:

```
/kmclobby set
```

Test it:
```
/kmclobby tp        ← teleports you to lobby
/kmclobby tpall     ← teleports ALL online players to lobby
```

### 5. Create teams

Eight teams are pre-configured in `plugins/KMCCore/config.yml` (Dutch-themed
animal names with colors). You can use them as-is, rename them, or create
your own:

```
/kmcteam create <id> <"Display Name"> <COLOR>
```

Example:
```
/kmcteam create red   "Red Team"   RED
/kmcteam create blue  "Blue Team"  BLUE
/kmcteam create green "Green Team" GREEN
```

Assign players:
```
/kmcteam add <team-id> <player>
```

Or auto-distribute all online players randomly:
```
/kmcrandomteams all confirm
```

### 6. Set up each mini-game's arena

Each game needs a one-time arena setup. Skip games you don't plan to use —
they won't break anything if not configured. Setup details are in the
[per-game guides](#per-game-setup-guides) below.

### 7. Configure Discord (optional)

Add your webhook URL to `plugins/KMCCore/config.yml`:

```yaml
discord:
  webhook-url: "https://discord.com/api/webhooks/..."
```

### 8. Run a test

Once 2+ games have arenas configured:

```
/kmctournament start
```

To skip a game during testing:
```
/kmcgame forceskip
```

---

## Running a tournament

### Quick reference

| Action | Command |
|---|---|
| Start a tournament | `/kmctournament start` |
| End early | `/kmctournament stop` |
| Check status | `/kmctournament status` |
| Reset (wipe points) | `/kmctournament reset` |
| Hard reset (wipe everything) | `/kmctournament hardreset` |

### Round multipliers

Everything a game pays is multiplied by the multiplier of its round. It rises in even steps from ×1 to ×2.5 and the last
game is always ×3, whatever the number of games. With 8 games: ×1, ×1.25, ×1.5, ×1.75, ×2, ×2.25, ×2.5, ×3.

### Game flow per round

```
[Lobby Phase]
  ↓  Players in lobby — vote on next game (/kmcvote)
[Vote resolved → game selected]
  ↓  Countdown starts, players freeze in arena
[Grace period — 15 seconds]
  ↓  Game goes live, points accumulate
[Game ends]
  ↓  Final standings broadcast, Discord post fires
[Back to lobby]
  ↓  Round counter increments, repeat
```

### Manual control (for hosts)

If you want to pick games manually instead of voting:

```
/kmcgame set <game_id>
/kmcgame start
```

Available game IDs: `team_skywars`, `quake_craft`, `spleef_teams`,
`tgttos`, `tnt_tag`, `skybound_sprint`,
`adventure_escape`, `bingo_teams`, `block_party`,
`hole_in_the_wall`, `formula_mc`, `knockout_kings`, `crafting_countdown`,
`laser_logic`, `blockball`, `chaos_carousel`

(These are the exact keys from `games.list` in `plugins/KMCCore/config.yml` —
the source of truth for what `/kmcauto` and `/kmcgame set` actually accept.)

### Skipping a stuck game

```
/kmcgame forceskip
```

Aborts the current game, returns players to lobby, and continues the
rotation as if the game ended normally.

### Automation engine

```
/kmcauto start     ← begin automatic rotation (runs the FULL presentation flow)
/kmcauto pause     ← pause between games
/kmcauto resume    ← continue
```

Run by a player, `/kmcauto start` first opens a **setup menu** — toggle
which games are in this tournament's rotation, adjust the intermission and
voting durations, optionally schedule the start for a later clock time or
delay, then click **START TOERNOOI NU** to actually launch. Use
`/kmcauto start force` to skip the menu and start immediately (also skips
the validation check below) — this is what console/scripted starts and the
`/kmcauto schedule` auto-start use, since there's no player to show a menu to.

`/kmcauto start` is the main entry point. It drives the complete championship
flow end-to-end:

```
Lore → Opening → Team showcase → How it works → The games → Opening show
   → Voting → Game intro → Arena flyover → Countdown → GAME
   → Winner ceremony → (repeat game if configured) → next game
   → Round-end ceremony → ... → Closing ceremony
```

Each stage shows **ceremony text** (from `ceremonies.yml`) and plays a
**cinematic camera route** (from `cameras.yml`) if one is configured. Any
stage with no ceremony/route configured is simply skipped — the tournament
always continues safely.

> `/kmc start|stop|pause|resume|skip|status` is short for `/kmcauto ...`, `/kmc end` for `/kmctournament end` and `/kmc host ...`
> for `/kmchost ...`. There is one engine behind all of them.

---

## How the tournament works (player view)

Between every game, all players return to the central **Lobby**. The lobby
is a protected zone — no PvP, no block breaking.

Before each game there is a **ready-up** phase, then players are teleported
to the arena. Several games (such as Block Party and Skybound Sprint) run a full
start presentation at this point instead of a bare countdown — see
[Special moments](#special-moments). The rest still use a plain countdown.
Players are frozen in place until their game's countdown/presentation ends,
with their kit already in their inventory.

Once the game starts, points are earned live and shown on the **boss bar**
at the top of the screen. The **sidebar scoreboard** (right side) always
shows total team points.

After the game everyone returns to the lobby and results are announced.
This repeats until all rounds are complete. The team with the highest
total points at the end wins.

---

## Special moments

A few tournament-wide systems add drama and replay value on top of the
base points/placement scoring:

| Moment | What happens | Config |
|---|---|---|
| **Golden Hour** | One random round per tournament (picked fresh each `/kmctournament start`, never announced in advance) adds 0.5 to the multiplier, never above ×3. Revealed right before that round's game actually launches. | `plugins/KMCCore/config.yml` → `golden-hour` |
| **Comeback bonus** | Once the leading team is at least `min-gap` points ahead, the last-place team gets 10% extra — keeps a lopsided tournament interesting. | `plugins/KMCCore/points.yml` → `comeback` |
| **Fan Favorite vote** | After the tournament ends, players vote for their favourite moment of the event. | `FanFavoriteManager` (KMCCore) |
| **MVP crown** | A rotating gold particle crown follows the current points leader during a live game. | automatic, every game (`BaseGameManager`) |
| **Easter egg NPCs** | Hidden lobby NPCs (`/kmclobbynpc spawn easter_egg`), each with its own fixed line. Find every spawned one for the "Easter Egg Hunter" achievement — tracked per player, persists across restarts. | `plugins/KMCCore/config.yml` → `easter-egg-npc` |
| **Game start presentation** | Teleport+freeze → intro title → arena camera flyover (auto-generated around the arena if you haven't recorded one via `/kmccamera`) → tutorial tips → countdown → GO. Rolled out per game — see each game's own `config.yml` → `start-flow` / `start-sequence`. | per-game `config.yml` |

---

### Between two games

- The next game is announced with a **film poster** at the back of the stage (or at `/kmclobby poster`) and a fact about it from the statistics.
- The **world folds shut** around every player like a box and opens again in the arena, in the colours of that game.
- Points you earn **float away as numbers**; after the standings you read how many points you and your team need for the next place.
- The captain draws the **team logo** (`/kmcteam logo`): on the flag, on everybody's back in the lobby, and as fireworks after a win.
- Everybody chooses a **victory dance** and a **title** under his name (`/kmcstyle`); the host gives **nicknames** to players who stand out.
- The **tune of KMC** (five notes) returns at every big moment; listen and choose with `/kmctune`.

Switches: `presentation`, `style`, `kmc-tune` and `host.nicknames` in KMCCore's `config.yml`. Nothing of this gives the ranking away while the results are secret.

## The tutorial hub

```
/tutorial            (alias /kmctutorial)
```

Opens a menu covering: Basis & Teams, Puntensysteem, Speciale momenten
(the table above), Spellen (links into `/kmchelp`'s per-game explanations),
Stemmen & rondes, Achievements & Records, Jouw voortgang (profile/MVP/
momentum), and Taal/Language. Every category links straight into the real
GUI for that system instead of duplicating its data — e.g. "Achievements"
opens the real achievements view, it doesn't re-render a copy.

---

## Teams

- Every player is assigned to a team before the tournament starts.
- Teams have a **name**, a **display color**, and a tag shown in chat and
  on the scoreboard.
- A team has a **captain** (the first member, or whoever `/kmcteam captain` names). The captain invites players with `/kmcteam invite`.
- Players can sign up with `/kmcregister` while it is open (`/kmcregister open|close`); `/kmcrandomteams registered` divides them evenly.
- The team menu shows the status of every member (online, playing, out, offline) and the team's history over earlier tournaments.
- Team chat: `/tc <message>` — only your teammates see it.
- Points are tracked both per-player and per-team. A team's total is the
  sum of all its members.
- Team color shows up in: sidebar scoreboard, tab list, nametags above
  heads, chat messages, and the boss bar during games.

### Pre-configured teams

Eight teams come ready to use out of the box:

| Team | Color |
|---|---|
| Rode Ratten | Red |
| Oranje Otters | Gold |
| Gele Gnoes | Yellow |
| Groene Goudvissen | Green |
| Blauwe Bavianen | Blue |
| Paarse Palingen | Dark Purple |
| Roze Rendieren | Light Purple |
| Witte Wespen | White |

Rename or recolor them freely in `plugins/KMCCore/config.yml` before the
tournament starts.

---

## Points & scoring

Every game is worth the same: about 8,000 points with 32 players (before the multiplier).

| Part | 32 players | For |
|---|---|---|
| Placement | 4768 | 350 / 310 / 280 / 244, then down in even steps to 20 for the last player |
| Actions | 2000 | What you do during the game: a wall survived, a kill, a checkpoint, a goal ... |
| Team | 1200 | 270 / 230 / 190 / 160 / 130 / 100 / 70 / 50 |

In a team game (Blockball, Laser Logic, Crafting Countdown, Bingo) one team amount, 1140 for the first down to 420 for
the eighth, replaces placement and team bonus; the players of the team share it.

Actions are collected during the game and paid when it ends. The pot is fixed (62.5 per player), so if everybody together does more or
less than expected the actions are scaled to it. One player gets at most 200 points from actions, a team in a team game at most 500.
Points an admin gives by hand (`/kmcpoints`) are never multiplied.

All amounts, for every action of every game, are in `plugins/KMCCore/points.yml`; `docs/PUNTEN-VOORSTEL.md` lists them (in Dutch) and
`docs/PUNTEN.md` explains how to change them. A `points.yml` of the old system is kept as `points-old.yml`.

---

## Per-game setup guides

Each game has its own command prefix. All admin commands require OP or the
`<game>.admin` permission.

Every game supports:
```
/<game> start
/<game> stop
/<game> status
/<game> reload
```

`reload` re-reads the per-game `config.yml` without restarting the server.

---

### SkyWars

Sky islands with chests. Last team alive wins. If a player hits someone
within 10 seconds before a teammate finishes them off, that counts as an assist.

**Setup:**
```
/skywars setworld <world-name>
/skywars setmiddle              ← stand at center of the map
/skywars setmidradius 50        ← border radius in blocks
/skywars setvoidy 0             ← Y-level below which players die
/skywars addisland              ← stand on each island spawn, repeat per slot
/skywars listislands            ← verify
/skywars stockchests            ← test chest stocking
```

**Run:** `/skywars start`

**The sky (`show.*` in the config):** a storm hides the islands until the fight begins; the rocks with a chest move one place round the middle
(75 and 205 s); the moon comes closer and breaks into new islands (150 s); all islands slide together into one battlefield (260 s), and only
then the closing ring starts. Everything on an island rides along: blocks, chests and players. This works on any map where every island
floats free (at most 9000 blocks each); otherwise the islands stay where they are and the ring closes as before. Try it with `/sw chaos turn|moon|collide`.

---

### QuakeCraft

Railgun PvP — one shot, one kill, first to the kill limit wins. QuakeCraft has
the deepest toolkit of any game: a 16-piece arsenal, jump pads, a rarity system
and a fully configurable sound engine. See the dedicated
[QuakeCraft arsenal & gadgets](#quakecraft-arsenal--gadgets) section below.

**Setup:**
```
/quakecraft setworld <world-name>
/quakecraft setspawn            ← stand on each spawn point, repeat
                                   (players are randomly assigned on respawn)
/quakecraft setpowerup <name>   ← stand where powerups should spawn, repeat
/quakecraft setjumppad [height] ← turn the block you're on into a jump pad
```

Kill streaks (×3, ×5, ×7, ×10) and multi-kill bonuses are in
`plugins/QuakeCraft/config.yml`.

**Run:** `/quakecraft start`

**The hall (`show.*`, `variants.*`):** beams that burn on, players who fall apart into cubes of light, names in neon, weapons that overheat, and once per
round another colour with another rule, a power cut and a glitch; a train crosses twice. Round 2 is a variant: a new weapon after every hit, or light cycles.
Start any of it with `/qc event <name>`.

> Also runs the full start presentation (intro → arena flyover → tutorial →
> countdown) via its own hand-built flow — one of the two games (with TNT
> Tag) this was modelled on before being generalised for other games.

---

### Spleef

Last alive on a snow floor. Break blocks under opponents.

Now and then the busiest floor turns a quarter, holes and people included (`turning.*`), and icicles smash holes in it (`icicles.*`).
Pickups include an ice drill, a flamethrower with little fuel and skates (`powerups.weights`). `/kmctest spleef_teams` builds an ice
palace whose colours change every round (`arena.palace`).

**Setup:**
```
/spleef setworld <world-name>
/spleef setlayer                ← stand on the snow floor to set the breakable Y-level
/spleef setvoidy 0
/spleef addspawn                ← stand on each spawn point, repeat
```

**Run:** `/spleef start`

---

### TGTTOS

Race to the other side and punch a chicken: that is the finish. `/kmctest tgttos` builds six maps, each with its own way across:

| Map | Kit |
|---|---|
| Zwevende akkers | `bridge`: wool to build with |
| Stormkliffen | `wind`: wind charges |
| Lavavlucht | `elytra`: wings and boost rings |
| Bloesembrug | `push`: a push stick, swinging hammers |
| IJsrivier | `boat`: a boat on ice |
| Draaimolens | `none`: jumping between turning beams |

Your own maps: `/tgttos editmap <id> kit <kit>` and `/tgttos editmap <id> obstacle ...`. When half of the players are there, the rest gets
60 seconds (`finish-countdown-seconds`). `finish-chickens: false` brings back finishing by crossing the line.

Occasionally a map rolls "🌫 Fog of War" (blurs everyone's vision for the
whole map, `fog-of-war-chance`). Whoever is actually in last place gets a
rubber-banding speed boost that follows the real last-place racer live
(`rubber-banding`), and a bossbar/actionbar always shows the current leader
or your gap to them.

**Setup (repeat for each map you want in rotation):**
```
/tgttos createmap <id>          ← e.g. /tgttos createmap forest
/tgttos editmap <id>            ← enter edit mode
/tgttos name "Forest Sprint"
/tgttos world <world-name>
/tgttos addspawn                ← stand on each starting spawn, repeat
/tgttos voidy 0
/tgttos commit                  ← save and exit edit mode

/tgttos listmaps                ← verify all maps
```

**Run:** `/tgttos start`

---

### TNT Tag

Hot-potato with TNT. Survive each round — tag others to pass the bomb.
The world border shrinks progressively every round
(`progressive-shrink-percent`, floored at `progressive-shrink-min-radius`),
separate from the dedicated Final Showdown shrink once only 2 players remain.

A big clock above the middle counts down the round. Your heart beats faster near a bomb. In rounds with two bombs or more one player gets a
wire cutter: two of the three wires remove the bomb, the third one gives it to the cutter (`defuse.*`). Some rounds have a fake bomb or an
invisible one (`variants.*`). Chaos events include a siren and a thunderstorm (`/tnttag chaos <event>`). Pictures: `show.*`.

**Setup:**
```
/tnttag setworld <world-name>
/tnttag setvoidy 0
/tnttag addspawn                ← repeat for each spawn point
```

**Run:** `/tnttag start`

---

### Skybound Sprint

The former Parkour Warrior (same module, new game id `skybound_sprint`): a time trial over a multilevel
obstacle course. Everybody runs the same mandatory checkpoints **in order** (no skipping, no finishing without all of them);
the route is yours to choose: a safe long way, a hard short `shortcut` zone, `bonus` zones, launch pads over big gaps.
A fall into the mud sends you back to your last checkpoint with a time penalty; the feather (hotbar slot 9) takes you back
yourself. The fastest final time wins; checkpoints, shortcuts and bonuses give extra points. Progress and ranking are plain Java (`RaceLogic` in kmc-game-api, unit-tested).

```
/sprint world
/sprint spawn add                              ← start positions
/sprint pos1 + pos2, /sprint checkpoint add    ← mandatory checkpoints 1, 2, 3 ... (your spot = its respawn)
/sprint pos1 + pos2, /sprint finish
/sprint pos1 + pos2, /sprint shortcut add <id>   /sprint bonus add <id>
/sprint pad add [h] [v] [cooldown-ticks]       ← stand on a block, look where it must send you
/sprint voidy [y]    /sprint info    /sprint validate    /sprint start [dry]
```

Test course: `/kmctest skybound_sprint` builds a Wipeout-style course above a mud pool between cliffs: red balls, a wall with fists, sweepers, wrecking balls, hanging rings, doors of which some are painted, rolling logs, a conveyor belt, rope bridges, a seesaw, a climbing wall, trampolines and a slide of 100 blocks; 16 checkpoints (`game.paid-checkpoints` of them pay points). During a race everything can turn the other way or fill with foam: `events.*`, or `/sprint event turn|foam`.

---

### Adventure Escape

Three laps over a circuit with effect blocks (speed, launch, elytra, trident, dolphin), checkpoints in order and a glowing gate that shows every racer the next one.

`/kmctest adventure_escape` builds a complete circuit (the id kept its old name, so saved settings stay valid).

**Setup:**
```
/adventure setworld <world-name>
/adventure setspawn
/adventure setstartline <pos1> <pos2>
/adventure setfinishline <pos1> <pos2>
/adventure setlaps 3
/adventure setcheckpoint <name>                         ← stand at CP
/adventure setcheckpointtrigger <name> <pos1> <pos2>    ← define trigger box
/adventure setoutofbounds <cp> <oob_name> <pos1> <pos2> ← respawn zone
/adventure listcheckpoints
```

Out-of-bounds zones respawn players to
their last checkpoint.

**Run:** `/adventure start`

---

### Bingo

Teams race to complete a shared 5×5 bingo card by collecting items.

By default the plugin makes a world of 25 lands for every match, laid out like the card: nothing to set up. A cannon in the camp
shoots players to a land, the card hangs in the sky, seasons change and meteors fall (`lands:` in `config.yml`).
`/bingo mode template` plays in a copy of your own world instead:

**Setup (own world only):**
```
# 1. Create or designate a survival-style template world
/bingo settemplate <world-name>

# 2. Stand at the player spawn point
/bingo setspawn

# 3. Preview a generated card without starting
/bingo card

# Done!
```

The plugin clones the template world per game so the original is never
modified. SafeSpawnHelper automatically places players on solid ground
4+ blocks apart.

First team to complete a **line** (row, column, or diagonal) wins.
If time runs out, most completed squares wins.

**Run:** `/bingo start`

---

### Block Party

Colour-elimination — stand on the announced colour before time runs out;
wrong colour (or no colour) means you fall through the void. Last player
standing wins. Every alive player gets the round's colour as a plain,
unusable item (`BLAUW`, `ROOD`, ... — never "concrete"/"beton") in a fixed
hotbar slot, replaced each round, as a visual reference alongside the
title/actionbar/scoreboard. Only players currently on an active KMC team
take part. The floor regenerates every round with a fresh random
Voronoi-style colour pattern, and gets harder (smaller clusters, less
time) as rounds progress. From round 5 onward, random "chaos events" can
modify a round (low gravity, darkness, a fake colour hint, etc.).

**Colour palette:**
- **Round 1** is a fixed layout — either a pattern you build and capture
  yourself (`/blockparty presetfloor`, like a schematic), or, if none is
  captured, a random floor using only Yellow/White/Light Gray/Black concrete.
- **Every round after that** always draws from all 16 concrete colours,
  fully random each time — never a captured layout, no exceptions. The
  target colour tries not to repeat the previous round's, and always has
  room for every player still alive (plus a configurable floor,
  `minimum-target-blocks`).

Fires `BlockPartyGameStartEvent`, `BlockPartyRoundStartEvent`,
`BlockPartyRoundEndEvent`, `BlockPartyPlayerEliminateEvent`,
`BlockPartyPlayerSurviveEvent`, and `BlockPartyGameEndEvent` so other
systems can hook into specific moments, not just the final result.

**Setup:**
```
/blockparty pos1         ← stand at one corner of a flat floor area
/blockparty pos2         ← stand at the opposite corner
/blockparty spectator    ← stand where eliminated players should watch
/blockparty voidy        ← stand below the floor, at "fell through" height
```

Minimum floor size is 64 blocks. Check readiness with `/blockparty status`.

**Optional — fixed round 1 layout:**
```
/blockparty presetfloor  ← build a pattern by hand, then capture it as round 1's layout
/blockparty clearpreset  ← remove it (round 1 falls back to the random 4-colour default)
```

**Run:** `/blockparty start`

---

### Hole in the Wall

Reaction-survival on a round platform over the void. Giant straight walls slide
across the platform from changing sides; each has gaps, or is a bar you must
jump over or sneak under. A wall that hits you shoves you toward the edge — fall off and you're out. Several
rounds (default 3); the walls speed up over the round, special events twist it
(faster walls, walls close together, smaller holes, ...).

- **Wall types:** `NORMAL` (one hole), `DOUBLE_HOLE`, `SPLIT` (several small holes),
  `LOW` (jump over it), `HIGH` (sneak under it), `FAST`. Types, patterns,
  the speed curve and the events are all in `config.yml` — a new variant is
  usually just a new entry. Patterns (`alternating_height`, `mixed`, ...) chain
  walls from one direction; the next pattern comes from another side.
- **Collision is exact, not block-based:** your hitbox (a circle, 1.8 tall
  standing / 1.5 sneaking) is tested against the wall's real geometry every
  tick, and the whole tick's movement is swept, so a fast wall can't skip over
  you and grazing the corner of a hole is not a hit. The walls are display
  entities, so it's cheap even with many players.
- **Every wall is reachable:** the main gap is always placed within running
  distance of where the living players are, and gaps get wider with more
  players alive.
- **Fair patterns:** before a wall is sent the plugin calculates whether a normal player can get through the whole pattern from where
  the living players stand; if not, another one is chosen (`fairness`).
- **Shrinking platform:** after 25 seconds the edge blinks and falls, again every 15 seconds, down to a radius of 9 (`shrink`).
- **Difficulty:** easy patterns first; later rounds start further into the list and a bit faster (`difficulty`).
- **Points:** each round awards points by placement (survivors share 1st —
  `points.round-placement`); the total after the last round decides the final
  standing, paid out via the normal KMC placement scoring. Achievements: Needle
  Threader (25 walls in a round), Last Through the Wall, Clean Sweep.

**Setup:**
```
/hitw setcenter     ← stand on the middle of where the platform should be
/hitw setradius 18  ← platform radius (blocks)
/hitw build         ← builds the platform (also rebuilt at every game start)
/hitw setspectator  ← optional: where eliminated players watch
```

Look at a wall without playing: `/hitw testwall <type> [degrees]` (harmless demo;
`/hitw types` lists them, `/hitw clearwalls` removes them). Quick solo test:
`/kmctest hole_in_the_wall`, `/kmcbot add 3`, `/hitw start`.

**Run:** `/hitw start`

---

### Chaos Carousel

Everybody stands on a turning floor. A wheel above it keeps choosing new rules: first one at a time, then two, then three, and in the finale they change every few
seconds while the outer rings fall away. There are 47 rules (low gravity, reversed controls, trapdoors, a cake that splits, a spiral staircase, falling up to a second disc, cannons, copies of players, a lying wheel...).
The wheel has a face: when nobody falls for two turns (`game.angry-after`) it gets furious and adds a rule. Falling is the only way out;
whoever is out votes for the next rule with the keys 1, 2 and 3.

**Setup:** `/kmctest chaos_carousel` builds everything. By hand: `/chaos world`, stand in the middle and type `/chaos disc 16` (radius 12-24); keep 10 blocks around and 30 above free.
The test arena is a fair whose rides send the rules (`arena-look.theme: fair`, or `toys` for the giant bedroom).
**Try out:** `/chaos rules` lists the rules, `/chaos rule <name>` makes one come at the next turn of the wheel. Switch rules off with `rules-off` in `ChaosCarousel/config.yml`.

- The floor is a picture of block displays on invisible barriers (`Stage`), both driven by `Disc`. Players are carried by a push that is added to their own walking (`Impulse`),
  which uses a server packet: after a new Minecraft version, check that the console does not report "kent de duw van Chaos Carousel niet".
- A new rule: add it to `Rule` with its locks (what it can not be combined with), make it happen in `RuleEngine` (floors: `Trick`, dangers: `Danger`/`Toys`), give it a ride in `Fair`, and add its name to both language files.

Points: turns of the wheel survived, pushing somebody off, still standing at the end, and placement.

### Pyro Panic

A roof of tiles above the city. Marked tiles show where the shells will hit, the colour tells the pattern, and after every round the outer
ring falls. The last one standing wins. Every wave is checked beforehand: from every tile a safe one can be reached in time.

Every pattern is first drawn in the sky and comes down with the shell. Besides the shells there are attacks that run over the roof (`type: run`): a dragon,
a screamer, a chain of firecrackers, a ground bloom, a long cracker and a tipping cart, and a rocket with the logo of a team. Round 3 has gusts that move
the impacts, round 6 a power cut and round 7 is midnight: twelve strokes, twelve impacts (`special-rounds.*-round`, 0 = never).
For residents on balconies put a `structure_void` block where each of them should stand.

```
/pyropanic world          ← the world of the arena
/pyropanic pos1 | pos2    ← two opposite corners, standing on the roof (25x25 is meant for 16-32 players)
/pyropanic roof           ← builds the roof
/pyropanic validate
/pyropanic wave <name>    ← fires one wave at the empty roof, nobody dies
```

Quick test: `/kmctest pyro_panic`, `/kmcbot add 3`, `/pyropanic start dry`. **Run:** `/pyropanic start`

---

### Pyro Engine (fireworks)

65 fireworks effects drawn with particles and sound, a test arena and a show editor. `/pyro` opens the menus; `/pyro arena create` makes the
test arena, `/pyro test peony` fires one effect and `/pyro show play voorbeeld` plays the example show.
All effects: [docs/PYRO-EFFECTEN.md](docs/PYRO-EFFECTEN.md). Making effects and shows: [docs/PYRO-ONTWIKKELEN.md](docs/PYRO-ONTWIKKELEN.md).

---

### Formula MC

Boat race over a circuit you build yourself. Everybody gets a boat on the grid, a 3-2-1-GO start,
then races a configurable number of laps through ordered checkpoints. **Boats and players never collide**
but still hit the track, the floor and the walls. Other racers only show within 10 blocks, and 1-block ramps never stop a boat.

How that works: on the server every racer drives a `RaceBoat`, a boat that ignores other entities. A driver's own client lets
a boat bump into every boat and player it knows about, so racers never get the real boats of others but a stand-in car
(`RaceView`); spectators see the real race. `RaceBoat` is the only class that uses server internals. It compiles against the
empty shells in `nms-stubs` (not a plugin, never copied to the server) and **has to be checked for every new Minecraft
version**: when it does not fit, the console says so in red and a normal boat is used.

Setup (stand where it should be, each step is one command):

```
/fmc create <id> [name]   new circuit in this world
/fmc spawn add            one grid slot per command (your yaw = the way the boat faces)
/fmc pos1 + /fmc pos2     select a gate;  /fmc line = start/finish line,  /fmc cp add = next checkpoint
/fmc reset                safe reset spot for stuck racers
/fmc laps <n>             number of laps
/fmc hazard add           selected gate = rough patch that slows boats down
/fmc start                run it   (/kmctest formula_mc builds Zandvoort, a shopping mall and Neon City)
```

Scoring: placement points by finish order (unfinished racers rank by laps → checkpoints → distance),
the team bonus, and extra points for the fastest lap. Tuning lives in `FormulaMC/config.yml`.

---

## Arena system (one overview, one void world per game)

Every game keeps being set up with its **own commands** (`/sw`, `/tgttos`, ...). The arena system watches those
configs: whenever a game saves its config (or an admin runs one of its commands) the arena is mirrored into the central
registry, linked to the game and its void world, and shown in `/kmcarena`. Existing arenas are picked up at startup; nothing
has to be set up again, and nothing in a game's config is ever changed by the mirroring.

* **Void worlds**: `kmc_<game>` (`kmc_<game>_<arena>` for extra arenas), generated empty, with a small safety platform at the
  spawn, no mobs, fixed time and weather, autosave on. Created only when needed (`/kmcarena world|tp|create`, `/kmctest`),
  reused when they exist, loaded again after a restart, **never deleted or reset**.
* **Files**: `plugins/KMCCore/arenas/registry.yml` (the overview), `arenas/<game>/<arena>/config.yml` (a copy of the arena
  settings, the previous one as `config.prev.yml`, backups in `backups/`), `blocks.kmcarena` (the saved blocks, gzip).
  Removed arenas move to `arenas/_removed/`.
* **Several arenas per game**: `/kmcarena create <game> <arena>` makes a profile with its own world; `/kmcarena use <game> <arena>`
  makes it the active arena (the current one is saved first; the game's config then holds the active arena).
* **Blocks**: `/kmcarena pos1`, `pos2`, `bounds <game> set` (or automatic bounds from the settings), `save <game>` saves the
  blocks in batches, `load <game>` puts them back; overwriting blocks that differ needs `confirm`. `autorestore <game> on`
  restores them before every start.
* **Download**: `/kmcarena download <game|lobby> [arena]` packs the arena (settings, fresh blocks, the scenery: persistent entities such as armor stands, item frames, paintings and displays, plus chest contents, signs, banners, skulls and spawners; and for the lobby the stage/host/NPC files) into a zip in
  `plugins/KMCCore/arenas/_exports/<game>/` (one folder per game) and gives a clickable link that works a few minutes and a few times
  (`arena-download.*` in config.yml; open that port or set `public-host`; the web server only runs while a link is valid).
  `/kmcarena exports` lists them.
  The scenery is also saved by `/kmcarena save`, put back by `load`, an import and a restore-on-start, and never doubles what is already there
  (`arena-snapshots.include-scenery`, `max-scenery-records`). The host and rank NPCs are not persistent and are never part of it.
* **Drop-in import (moving to another server)**: copy the zip from `arenas/_exports/<game>/` into `plugins/KMCCore/arenas/_imports/` on the
  other server and start it (or run `/kmcarena import`). Every zip becomes a NEW arena (never over an existing one) and moves to `_imports/_done/`.
  A game that has **no arena on that server yet** also gets it activated, its void world (`kmc_*`) made and its blocks placed, so it is ready
  to play. A game that already has an arena keeps it; the import waits as an extra profile for `/kmcarena use <game> <arena> confirm` and
  `/kmcarena load <game> <arena>`. `/kmcarena import <file.zip> [arena]` imports one file under a name of your choice (no auto-activation).
  Settings: `arena-import.auto` and `arena-import.auto-activate` in config.yml. A package for a game that is not installed stays in `_imports/`.
* **The lobby is an arena too** (`lobby`): `/kmcarena info|validate|download|save|load lobby`; its area is `arena-snapshots.lobby-radius` around the lobby spawn.
* **Validation**: `/kmcarena validate <game>` = the game's own validation + world, bounds, spawns, snapshot; the same list
  stops a start with a clear message.

```
/kmcarena list [game]                 all arenas, per game
/kmcarena info|validate|world|tp <game> [arena]
/kmcarena fly <game> [arena]          look at the arena with a camera flight (only you see it)
/kmcarena create|use|remove <game> <arena> [confirm]
/kmcarena setspawn|save|load|bounds|autorestore <game> [arena] ...
/kmcarena download|exports|import ...     zip of an arena + temporary link / bring a package in
/kmcarena sync [game]                 read the game configs again now
(the schematic tools setorigin, setteamspawn, addsolospawn, status, paste, reset work as before)
```

---

## Scoring reference

See [Points & scoring](#points--scoring); every amount is in `plugins/KMCCore/points.yml`.

---

## Admin commands cheat sheet

### Tournament & rotation

| Command | What it does |
|---|---|
| `/kmctournament start` | Begin a tournament |
| `/kmctournament stop` | End early |
| `/kmctournament status` | Show progress |
| `/kmctournament reset` | Wipe points only |
| `/kmctournament hardreset` | Wipe everything ⚠️ |
| `/kmcround set <n>` | Force the round number |
| `/kmcgame set <id>` | Pre-select next game |
| `/kmcgame start` | Launch the selected game |
| `/kmcgame skip` | Skip current game (give result anyway) |
| `/kmcgame forceskip` | Abort current game, return to lobby |
| `/kmcgame list` | Show all games and their statuses |
| `/kmcvote` | Open the voting GUI |
| `/kmcauto start` | Opens the setup menu (games/timers/schedule), then starts on confirm |
| `/kmcauto start force` | Skips the setup menu and validation, starts immediately |
| `/kmcauto pause` | Pause between games |
| `/kmcauto resume` | Resume automation |
| `/kmcauto schedule 20:00` | Auto-start the whole tournament at a clock time |
| `/kmcauto schedule in <minutes>` | Auto-start after a delay |
| `/kmcauto schedule status \| cancel` | Check or cancel a scheduled start |

### Teams

| Command | What it does |
|---|---|
| `/kmcteam create <id> <name> <color>` | Create team |
| `/kmcteam delete <id>` | Delete team |
| `/kmcteam add <team> <player>` | Assign player to team |
| `/kmcteam remove <player>` | Remove player from any team |
| `/kmcteam move <player> <team>` | Move a player |
| `/kmcteam edit <team> <name\|color\|tag> <value>` | Change a team |
| `/kmcteam captain <player>` | Name the captain |
| `/kmcteam list` | Show all teams |
| `/kmcteam info [team]` | Team menu: members, status, points, history |
| `/kmcregister open\|close\|list\|clear` | Registration |
| `/kmcrandomteams new\|registered\|all` | Divide players without a team, everybody who signed up, or everybody again |

Every command with its usage and permission is in [docs/COMMANDOS.md](docs/COMMANDOS.md).

### Points

| Command | What it does |
|---|---|
| `/kmcpoints set <player\|team> <id> <amount>` | Set points directly |
| `/kmcpoints add <player\|team> <id> <amount>` | Add points |
| `/kmcpoints remove <player\|team> <id> <amount>` | Subtract points |
| `/kmclb teams [page]` | Team leaderboard |
| `/kmclb players [page]` | Player leaderboard |
| `/kmcstats [player]` | Open stats GUI |

### Lobby & arena

| Command | What it does |
|---|---|
| `/kmclobby set` | Set the inter-game lobby spawn |
| `/kmclobby tp` | Teleport yourself to lobby |
| `/kmclobby tpall` | Teleport ALL players to lobby |
| `/kmcarena set <key>` | Generic arena helpers (per-game) |

### Simulation & recovery

| Command | What it does |
|---|---|
| `/event simulate <rounds> <players>` | Runs a REAL tournament with fake bot players — same rotation/multiplier/endTournament() as a live event. Refuses if a real tournament is already active. Fewer rounds than `tournament.total-rounds` = ends early (no book, scores not reset), like a real `/kmctournament stop`. |
| `/kmctest <game\|list\|all confirm>` `[rebuild] [confirm]` | Tests a game **with its own arena in its own void world**. A game with an arena (set up with its own commands, or made by an earlier test) is validated and you are sent there; a game without one gets a throw-away test arena in its void world. `rebuild` makes a new test arena; replacing a hand-made arena needs `confirm` and saves a backup first. Short names work (`sg`). |
| `/kmcarena list\|info\|validate\|world\|tp <game> [arena]` | The central overview of every game's arena and void world (see *Arena system* below). |
| `/kmcbot add [n] \| remove <name\|all> \| list \| here` | Test players with no client: real server-side players that stand where you put them, fall, take damage and respawn. Count as online players for every game. |
| `/kmcauto skip` | Skip the opening presentation |
| `/event snapshot` | Take a snapshot of current state |
| `/event listsnapshots` | Show available snapshots |
| `/event rollback <snapshot-id>` | Restore from a snapshot |

### Hall of Fame & NPCs

| Command | What it does |
|---|---|
| `/kmchof setnpc <stat> <fancyNpcId>` | Bind a FancyNPC to display a stat |
| `/kmchof refresh` | Force-refresh HoF NPC skins/names |
| `/kmchof list` | Show current HoF config |
| `/kmclobbynpc add` | Add a lobby game-launcher NPC |
| `/kmclobbynpc remove` | Remove a lobby NPC |
| `/kmclobbynpc list` | List all lobby NPCs |
| `/kmcnpc create` | Create a leaderboard NPC |

### Presentation & cinematics

| Command | What it does |
|---|---|
| `/kmccamera create <route> [desc]` | Start recording a camera route |
| `/kmccamera addpoint [ticks] [interp]` | Add a waypoint at your location |
| `/kmccamera removepoint` | Remove the last waypoint |
| `/kmccamera save` / `discard` | Save or throw away the recording |
| `/kmccamera preview <route>` | Preview a route (yourself only) |
| `/kmccamera info <route>` | Inspect a route's waypoints |
| `/kmccamera list` / `delete <route>` / `reload` / `stop` | Manage routes |
| `/kmcpresentation start <route> [player\|all]` | Force-play a route now |
| `/kmcpresentation skip` | Stop / skip all active cinematics |
| `/kmcpresentation status` / `routes` / `reload` | Inspect / reload routes |
| `/kmcceremonies info <phase>` | Show a ceremony phase's config |
| `/kmcceremonies duration <phase> <secs>` | Set a phase's duration |
| `/kmcceremonies title \| subtitle <phase> <text>` | Set title/subtitle |
| `/kmcceremonies addmsg \| setmsg \| delmsg \| clearmsg <phase>` | Edit chat lines |
| `/kmcceremonies list` / `reload` | List phases / reload from disk |
| `/kmcgame setorigin <gameId>` | Set arena schematic paste origin |
| `/kmcgame resetarena <gameId>` | Manually paste the arena schematic |
| `/kmcgame repetitions <gameId> <count>` | Set how many times a game repeats per round |

### Quality of life

| Command | What it does |
|---|---|
| `/kmcready` | Mark yourself ready |
| `/kmcready force` | Force-start ready phase |
| `/kmcprefs` | Open personal preferences |
| `/kmchealth` | Show TPS / RAM / online count |
| `/kmcmap list` | List available maps for current game |
| `/kmcmap set <name>` | Queue a specific map |

### Per-game shortcuts

Every game supports `start | stop | status | reload`, **except Block
Party**, which doesn't have a `reload` subcommand yet (change its
`config.yml` and restart the plugin/server to apply edits):

```
/skywars        start | stop | status | reload
/quakecraft     start | stop | status | reload
/spleef         start | stop | status | reload
/tgttos         start | stop | status | reload
/tnttag         start | stop | status | reload
/sprint         start | stop | status | validate
/adventure      start | stop | status | reload
/bingo          start | stop | status | reload
/blockparty     start | stop | status              (no reload)
```

`reload` re-reads the per-game `config.yml` without restarting the server.
Useful for tweaking scoring values mid-test.

---

## Presentation & cinematics

KMC runs as a professional championship event: ceremonies, camera flyovers,
title cards, and per-game intros — all driven automatically by `/kmcauto`.

### The three layers

| Layer | File | What it controls |
|---|---|---|
| **Ceremonies** | `ceremonies.yml` | Chat messages, titles, durations per phase |
| **Cinematics** | `cameras.yml` | Camera flyover routes per phase / game |
| **Repetitions** | `config.yml` (`games.list.<id>.repetitions`) | How many times a game plays per round |

All three are **optional** — anything unconfigured is skipped, and the
tournament continues normally.

> **Arena flyovers auto-generate.** If no `arena-<gameId>` route has been
> recorded, a flight that starts wide and high and comes closer is worked out and
> saved automatically the first time it's needed — you get a flyover with
> zero setup, and can still record a nicer one later via `/kmccamera`
> (replaces the auto-generated one). Look at any arena beforehand with
> `/kmcarena fly <game> [arena]`, and at the fireworks field with `/pyro arena fly`. Games running the shared start
> presentation (see [Special moments](#special-moments)) also play their
> arena flyover when started **directly** (`/<game> start`), not only
> through `/kmcauto` — previously flyovers only ever played as part of the
> automated tournament rotation.

### Camera routes — naming convention

Routes are matched to tournament moments by their ID:

| Route ID | Plays during |
|---|---|
| `opening` | The opening stage; without a route KMC works out a swoop from the sky to the stage (`cinematic.auto-opening`) |
| `official-start` | The countdown and the opening show; without a route the camera looks up at the sky |
| `team-showcase` | Team introduction |
| `game-intro-<gameId>` | Before a specific game (e.g. `game-intro-team_skywars`) |
| `arena-<gameId>` | Arena flyover before that game starts |
| `winner-<gameId>` | After that game ends |
| `closing` | End of the tournament |

### Recording a route in-game

```
/kmccamera create opening "Opening flyover"
   [fly to your first camera position]
/kmccamera addpoint 100 smooth title=&6&lKMC TOURNAMENT subtitle=&eWelcome
   [fly to the next position]
/kmccamera addpoint 80 ease_in_out actionbar=&7Eight teams, one winner
   [fly to the final position]
/kmccamera addpoint 60 ease_out title=&eLet the games begin!
/kmccamera save
/kmccamera preview opening        ← watch it back
```

- `addpoint [ticks] [interp]` — `ticks` = travel time TO this point (20 = 1s).
  `interp` = `linear`, `smooth`, `ease_in`, `ease_out`, `ease_in_out`.
- Overlay params (use `_` for spaces): `title=...`, `subtitle=...`, `actionbar=...`
- Players are put in spectator mode during a cinematic and fully restored after.

### Editing ceremony text

```
/kmcceremonies info opening                        ← see current config
/kmcceremonies title opening &6&lWELCOME!          ← set the title
/kmcceremonies addmsg opening &eGood luck teams!   ← add a chat line
/kmcceremonies duration opening 30                 ← hold for 30 seconds
/kmcceremonies reload
```

Placeholders: `{tournament_name}`, `{round}`, `{multiplier}`, `{team_count}`,
`{game_name}`, `{game_objective}`, `{winner}`.

### Game repetitions

Make a game play multiple times in a row, with points accumulating:

```
/kmcgame repetitions team_skywars 3
```

Now when SkyWars is chosen, it plays **3 times back-to-back** (arena reset
between each), all points counting toward the same round, before the
tournament moves on. The boss bar shows "ronde 2/3" during repeats.

### Skipping / emergency control

If a cinematic glitches or you need to bail out:

```
/kmcpresentation skip      ← stops ALL active cinematics, restores players
```

The tournament continues from where it was — cinematics never block the flow.

---

## QuakeCraft arsenal & gadgets

QuakeCraft is an instant-kill railgun shooter, but the depth comes from the
**powerups** that spawn around the arena. Everyone starts with the base
railgun + permanent Speed I; powerups are temporary upgrades you fight over.
Every value (uses, cooldown, radius, duration, rarity, sounds) lives in
`plugins/QuakeCraft/config.yml`.

### The 16-piece arsenal

**Weapons (instant-kill):**

| Weapon | Item | Notes |
|---|---|---|
| Railgun | Wooden Hoe | Base weapon, infinite ammo, one-shot |
| Shotgun | Iron Hoe | 5-pellet spread, short range |
| Sniper | Netherite Hoe | Long-range, tracer |
| Machine Gun | Golden Hoe | 3-shot bursts, fast |
| Bazooka | Diamond Hoe | Fired rocket, AoE explosion (2 uses) |
| Grenade | Bone | Lobbed, 2s fuse, AoE |
| Airstrike | Firework Rocket | **Legendary** — mark a spot, 6 instant-kill strikes rain down |

**Mobility:**

| Gadget | Item | Notes |
|---|---|---|
| Grappling Hook | Fishing Rod | Yank yourself toward a block |
| Impulse Cannon | Heavy Core | Knockback blast — launch enemies, or rocket-jump yourself (no kill) |
| Jump Pad Grenade | Slime Ball | Throw → temporary launch pad anyone can use |
| Blink | Ender Pearl | Teleport forward to where you look (stops at walls) |
| Switcheroo | Chorus Fruit | Aim at an enemy → swap places (no damage) |

**Tactical / control / info:**

| Gadget | Item | Notes |
|---|---|---|
| Proximity Mine | Tripwire Hook | Drops a mine; detonates when an enemy gets close |
| Smoke Bomb | Gunpowder | Sightline-blocking smoke cloud + blindness |
| Freeze Grenade | Packed Ice | AoE slow + crippled jump (no damage) |
| Flashbang | Echo Shard | Blinds only enemies **looking at** the blast |
| Recon Dart | Spectral Arrow | Hit an enemy → they glow through walls for your team |
| Gravity Well | Obsidian | Black hole where you aim; pulls enemies to its centre for ~4 s (no damage) |

**Deception:**

| Gadget | Item | Notes |
|---|---|---|
| Hologram Decoy | Armor Stand | A look-alike wearing your skin; enemies waste shots popping it |

**Timed buffs (applied the moment you pick them up):**

| Buff | Item | Notes |
|---|---|---|
| Speed II | Sugar | 15 s of Speed II |
| Shield | Shield | Absorbs the next hit (max 25 s), then breaks |
| Double Points | Gold Ingot | Kills and headshots are worth double for 20 s |
| High Jump | Rabbit Foot | Jump Boost IV for 20 s |
| Cloak | Phantom Membrane | Invisible for 12 s (Glowing from a recon dart/flashbang still shows you) |
| Rapid Fire | Blaze Powder | Every weapon cooldown halved for 15 s |

Buffs end when you die. The match runs at **midnight** (world time 18000, frozen; `game.fixed-time`, `-1` = leave alone) and the time is restored afterwards.

### Jump pads

Place launch pads anywhere to reach higher parts of the map. Location-based, so
the pad can be **any block** you build:

```
/qc setjumppad          → default height (4 blocks)
/qc setjumppad 7        → big 7-block launch
/qc setjumppad hoog     → a named height (presets in config: laag 3, middel 6, hoog 10, mega 16)
/qc editjumppad mega    → change the pad you stand on afterwards (also: a number, + optional forward)
/qc jumppadpresets      → list the named heights
/qc setjumppad 5 0.8    → 5 high with a strong forward shove
/qc listjumppads        → list pads + their strength
/qc removejumppad       → remove the nearest pad
/qc clearjumppads       → wipe all
```

Each pad stores its **own** strength, so you can mix 3-block hops and 10-block
launches around the map. The height is the real peak the player reaches.

### Powerup rarity

Each powerup has a `rarity:` — `common`, `rare`, `epic`, or `legendary`. Rare+
spawns **broadcast to the whole lobby** with the location and a stinger sound
(e.g. *"LEGENDARY powerup spawned: Airstrike @ mid"*). Spawn frequency is
controlled by the `powerup-spawning.weights` map.

### Configurable sound system

Every weapon/gadget event (fire, impact, kill-confirm, etc.) plays through a
configurable identifier under `sounds:` in the config:

```yaml
sounds:
  kill.confirm: "BLOCK_NOTE_BLOCK_PLING:1.0:2.0"   # vanilla enum
  airstrike.incoming: "kmc:airstrike.whistle:1.0"   # resource-pack sound
```

Format is `NAME[:volume[:pitch]]`. `NAME` is either a vanilla sound enum **or**
a resource-pack key (`namespace:path`), so a server can re-theme the entire
game with a sound pack — no code changes. Missing keys fall back to a sensible
built-in, so nothing is ever silent.

---

## Event direction (presets, pause, rerun)

The automation (`/kmcauto`) is steered from a few places:

| What | How |
|---|---|
| Number of games, breaks, presets | the `/kmcauto start` menu (also shows the estimated duration) |
| Everything live (skip, pause, rerun, round, emergency stop) | `/kmcdirector` |
| Presets | `/kmcauto preset list|show|apply|save <name>` — built in: `standard`, `short`, `special`, `test` |
| Number of games | `/kmcauto games <n>` (rounds follow from `automation.games-per-round`) |
| Estimated duration | `/kmcauto time [games]` — also in the start menu and director panel |
| Pause | `/pause` — during a game: everybody stands still and is untouchable, mobs stand still and the timers, spawners and rounds of the games wait (`BaseGameManager.tournamentPaused()`); between games: pauses the tournament. `/resume`, `/pause after` (pause when the game is over), `/pause cancel` |
| Freeze | `/pause now` — the same freeze, also between games |
| Series of rounds | `series.rounds` in a game's config.yml (SkyWars, Spleef, TNT Tag and Block Party ship with 3): the game is played that many times in a row, each round pays 1/N of the points (`PointScale`), only round 1 has the introduction; `series.break-seconds` between rounds |
| Boots mode | `boots-mode.enabled` / `boots-mode.radius` in a game's config.yml (Adventure Escape, Skybound Sprint, Block Party, Hole in the Wall): team-coloured boots, and players within the radius show only their boots |
| Rerun the last game | `/kmcauto rerun` — points, rounds and medals are rolled back, then the game is replayed |
| Dry-run a game | `/kmcauto dryrun <game>` — no points, kills, medals, MVP or achievements; state restored afterwards |

**End of the tournament.** After the last game the points table decides who wins; there is no separate finale game.

**Breaks.** Two short breaks, spread evenly over the rounds (`automation.mid-break.count`); `automation.mid-break.seconds` is all breaks together.
`/kmcauto skip` ends a break early. With `after-round` you get one long break after that round instead.

**Ready check.** After every break (`automation.ready-check.mode`: `off`,
`mid-break`, `every-break`) every team gets a clickable "is your team ready?" message. Anyone in the team
can click it (or type `/kmcready`); the game carries on when every team answered or after the timeout.
`/kmcready force` ends it.

**Overtime.** A game that supports it (QuakeCraft: sudden death) is extended
once when the top places are level at the end. Per game: `games.<id>.overtime.enabled|seconds|max-extensions`
in that game's config.

## Score breakdown, awards, archive & records

**One book for every point.** Every award — from any game, the legacy API included — is booked by
`PointsManager` in the points ledger (`ledger.csv`): who, which game, why (kill, placement, bonus, ...),
base amount, round multiplier, comeback bonus. Games report what happens (`pay(player, "<action>", times)`); the core pays when the game ends.

| What | Where |
|---|---|
| Per game: top players, points per team with the biggest reasons, and a private "your game" card | after every game (automatic) |
| Awards ceremony (MVP, most kills, game wins, most consistent, most improved, all-rounder, survivor, clutch, racer, parkour, teammate, team prizes; at most `awards-ceremony.max-awards` on stage) | end of the tournament |
| Credits | after the awards |
| Crowd rating (5 clickable stars + `/kmcfeedback <1-5> [comment]`) | after the Fan Favorite vote |
| Personal statsbook (clickable contents, game by game, reasons, team, standings, awards, records) | handed out at the end |
| Statistics for Excel, one row per player per game and totals per player (see [docs/STATISTIEKEN.md](docs/STATISTIEKEN.md)) | `plugins/KMCCore/statistics/per-game.csv` and `players.csv` |
| Edition archive | `plugins/KMCCore/history/edition-<n>.yml` |
| Season / all-time ranking | `/kmcseason [season|all]` |
| Track records + your personal bests (Track Mastery) | `/kmctrack` |

**End sequence order:** archive → announcement → podium → awards → credits → Fan Favorite → feedback → books → reset.
Skip a part with `/kmcauto skip`. Settings: `end-sequence.*`, `awards-ceremony.*`, `credits.*`, `season.editions`.

**Games report highlights and sector times** through `api.games()`:
`recordHighlight(uuid, "clutch"|"racer"|"parkour"|"teammate", value, gameId)` feeds the awards;
`recordSector(gameId, trackId, sector, uuid, name, millis)` feeds the track records (sector 0 = whole lap/course).
Formula MC, Adventure Escape, Skybound Sprint and TGTTOS report sector times.

## Presentation (wave 3)

| Feature | What it does | Config / command |
|---|---|---|
| MCC tablist | Header "presented by", `<game> - GAME POINTS:` line, per team a row with rank, icon, name and right-aligned points, team members below in team colour. Live game points from the ledger while a game runs. | `tablist.layout: mcc` (or `classic`) |
| Rank NPCs | Top-10 leaderboard NPCs with the skin of the ranked player + a personal "your place" hologram per viewer. | `/kmcnpc rank set <1-10>`, `rank own`, `rank remove <n/own/all>`, `rank refresh` |
| Presenter NPC | An NPC that announces the next game, results and the champions (speech bubble + chat). | `/kmcnpc presenter set/remove/skin <speler>/say <tekst>`, `presenter.enabled` |
| Game intros | Typewriter title, arena flash, FX countdown, GO effect, tutorial lines on the actionbar. | `start-flow.fx` |
| Host scene in the arena | After the intro and the flyover the host appears in the arena, the camera goes to him and he presents the game (description, lore, goal, rules, controls, warnings); he leaves again before the countdown. Needs a placed host and a `/kmcauto` session. Spot: `/kmchost stage <game>` or found automatically. Preview: `/kmchost arena <game>`. | `host.arena-scene.*` |
| Leaderboard animation | Teams rise/fall with ▲/▼, +points and biggest riser/faller. | `presentation.leaderboard-animation` |
| Team jingles | Every team gets a deterministic tune (note block instruments) in the team showcase and on the champion reveal. | `team-jingles.enabled`, `team-jingles.<id>.{instrument,notes,speed}` |
| Wooden spoon | Last-place team gets a consolation ritual (title, roast line, item). Needs 3+ teams. | `consolation.enabled`, `consolation.seconds` |
| Kill-cam / finish-cam | Victim spectates the killer for a few seconds; race winners get a finish title. | `cams.kill-cam.*`, `cams.finish-cam.*` |
| Chat gate | Chat and `/tc` are muted during explanations/ceremonies, OP included (`kmc.chat.bypass` to opt out). | `chat-gate.enabled` |
| GG button | A clickable `[GG]` appears after each game; counts go to the tournament data. | `/gg`, `gg.enabled`, `gg.window-seconds` |
| Surprise game | Mark a game as surprise in the automation menu (right click). Name, icon and objective stay hidden in votes and the line-up card until the game is chosen. | right click in `/kmcauto` setup |

## Games & lobby (wave 4)

### Formula MC: qualifying, boost pads, power-ups, weather
- **Qualifying** (`qualifying.*`, `/fmc quali on|off`): everyone drives one timed lap, the fastest starts on pole (a small extra).
- **Boost pads**: `/fmc pad add` (selected gate) or any block of `boost.pad-material`.
- **Item boxes** (`/fmc box add`): TURBO, SHIELD, BLIND (ink bomb), STUN (ice cannon), TRAP (a slick behind you) — right-click to
  use, rubber-banded odds. Whoever was hit cannot be hit again for `powerups.safe-seconds`.
- **Slipstream** (`slipstream.*`): stay close behind another racer for 1.5 s and you get a short boost to pull past.
- **Rough patches** (`/fmc hazard add`, `hazards.max-speed`): cap your speed; a shield protects.
- **Back on track**: stuck for 8 s or `game.fall-below` blocks under the track puts you back at your last checkpoint.
- **Track weather** (`weather.*`, `/fmc weather <auto|clear|rain|storm|night>`): changes time of day, rain and the grip (drag).
- **Circuits**: now and then (`variant-chance`) a race goes to another ready circuit than the selected one.
- **Show** (`show.*`, `safety-car.*`): speed effects for the driver, flags, big screen, planes, lamps at night, a commentator, one
  safety car at most per race, and a lap of honour with a podium. `/fmc show planes|safety` shows a part of it during a race.
- **Track Mastery**: a clickable link to `/kmctrack` after every race.

### Hole in the Wall: wall names from colours
Walls are named by the side they come from: **Rood** = west, **Blauw** = zuid, **Geel** = oost, **Groen** = noord, corners combine
two colours (e.g. **RoodBlauw** = south-west). Change the mapping in `walls.side-names` of the HITW config.

## Platform (wave 5)

| Feature | What it does | Config / command |
|---|---|---|
| Live-data API + overlay | Read-only JSON (`/api/state`) and a ready OBS browser-source page (`/overlay`): round, multiplier, game, next game (surprise hidden), team + player standings, live game points, recent moments. Off by default, localhost only unless you set `bind` + `token`. | `live-api.*` (the `/kmcapi` command is gone), `/overlay?hide=evcard&token=...` |
| Chunk preload + async paste | The arena chunks are loaded before the flyover; `SchematicManager.pasteSchematicAsync` reads the schematic off-thread and preloads chunks before pasting. | `start-flow.preload-chunks` |
| Safe teleports | Every plugin teleport that would put a player inside blocks is nudged to the first free spot; unsafe ones are listed with the calling class. | `safe-teleport.*`, `/kmcaudit [clear]` |
| Spline recorder | Fly a route and it writes itself (thinned with Ramer-Douglas-Peucker, timing preserved). | `/kmccamera record <route> [ticks]`, `record game <gameId>` (= `arena-<gameId>`), `record stop [tolerance]` |
| Language on first join | New players get the language menu (nl/en). | `language.ask-on-first-join` |
| HUD scale | Per-player sidebar density. | `/kmchud normal\|compact\|minimal` |
| Spectator kit | Compass teleport menu, follow mode and leader tracker for every game, automatically. | `spectator-kit.enabled` |
| Clip markers | Timecodes of game start/end, kills, clutch plays, track records, finishes, rounds; players add their own. Written to `clip-markers.csv`. | `clips.enabled` (no command any more) |
| Team emblems | A banner per team (colour from the team, pattern from its id, overridable). | `/kmcemblem [give\|wear\|<team>]`, `emblems.<team>.*` |
| Team profile | Emblem, rank, wins, best game, top scorer, members; click through the other teams. | `/teamprofile [team]` |
| Storyline | A chapter at every round start and a recap after each game (lead change, biggest climb, closest gap). Custom chapter text per round possible. | `story.*` |
| Lobby anti-grief | Item frames, armor stands, buckets, fire, farmland, containers, boats, spawn eggs, pearls. | `anti-grief.*`, permission `kmc.lobby.build` to build |

## Arcade games (wave 6)

Six new games, each its own jar, all on the shared `kmc-game-api` arcade framework
(`nl.kmc.game.api.arcade`: `ArcadeGameManager`, `ArcadeCommand`, `ArenaConfig`, and the unit-tested `ArcadeLogic`).
Common to all of them:

- `/<cmd> world | spawn add|clear|list | pos1 | pos2 | validate | status | start [dry] | stop` — `start dry` plays the
  whole game without booking points or statistics.
- `/kmctest <gameId>` builds a test arena and configures the game in one go.
- Every point goes through the normal KMC scoring (`api.points()`), keyed so a checkpoint/capture/bonus is paid once per run.
- The game loop stands still while the tournament is paused; combat games respawn with spawn protection.
- A player who loses his connection takes his place again when he is back (`onPlayerReturn(Player)`), also when he fell away during
  the presentation. In Pyro Panic and Chaos Carousel that works once per game within `game.rejoin-seconds` (30), and not when he was
  about to go out anyway (`ReturnWindow`). When he leaves, everything the game gave him is taken off, so nothing is left over.

| Game | Id | Command | Setup (besides world + spawns) |
|---|---|---|---|
| Knockout Kings | `knockout_kings` | `/knockout` | `pos1`+`pos2` then `platform`, `respawn add`, `killy` |
| Crafting Countdown | `crafting_countdown` | `/craftcountdown` | `station add` (the delivery block you look at, one per team), `pile add <type>` (the block you look at); pile types, recipes (item-pool), orders and points in config |
| Laser Logic | `laser_logic` | `/laser` (`/ll`) | `board add` (the lowest-x/z corner of a team's puzzle board, one per team); puzzles in config (`puzzle list`/`show`) |
| Blockball | `blockball` | `/blockball` (`/bb`) | per field: `pos1`+`pos2` then `field add <id>`, `goal <id> a|b` (pos1+pos2 each), `ball <id>`, `fspawn <id> a|b`; `spawn add` = waiting spot |

Tuning (times, points, modifiers, kit) is in each game's `config.yml`; points tables follow the spec defaults.
Every order in Crafting Countdown is brought by a customer (villager, witch or piglin) with his own patience and demands
(`customers:`), and every finished order adds a part to the team's workshop (`workshop:`; it needs 13x9 blocks of free floor
behind the delivery block, away from the middle of the arena). Shared effects for all games (shockwaves, cracks, chunks,
beams, flying items, floors that collapse) live in `nl.kmc.kmccore.fx.Effects`; `Sheet` turns or hangs a whole floor and `Impulse`
pushes a walking player along.

Block Party's club show (DJ, glitter ball, sound walls) is set in `block-party.show:`. In Knockout Kings every round has another
weapon (`game.weapons`) and modifier (`game.modifiers`), with events in between (`events:`, or `/knockout event <name>`).

Crafting Countdown is a Build Mart style game where the building is replaced by recipe crafting: teams get orders
(items to craft), take the raw materials from resource piles, craft with the vanilla crafting table (everybody has a
portable "Werkbank" item) and hand the result in at their delivery station. Test arena: `/kmctest crafting_countdown`.

The four newest games share the arcade framework and have their rules in a pure, unit-tested logic class
(`LaserSim`, `BallPhysics`/`MatchLogic`); their shipped `config.yml` is validated by a test.
- **Laser Logic** — every team has its own board; turn mirrors (right-click, or from a distance with the laser pointer) until the beam reaches the receivers. Boards lie flat, stand upright or have three floors (`game.views`); optional spots: `/laser robot add`, `moon`, `prism`.
  Puzzles are validated (solvable, not solved at the start); three hint levels; first-solver and no-hint bonuses.
- **Blockball** — 4v4 football with a block ball (left-click kick, sneak + left-click charged shot, right-click pass).
  Tricks (`tricks.*`): header, overhead kick in slow motion, backheel, lob, slide, one-two and a keeper whose arms grow. Still level after
  overtime = penalties (`match.penalties.*`); the winner gets the normal points for a win. Waves after the first can be in the mist or in
  small cars (`variants.*`, `/blockball variant`). `/blockball show` shows the season, power cut, crowd or penalties during a match.
  Heats are played in waves when there are fewer fields than matches; a draw goes to a golden goal. Every team has a
  rotating **goalkeeper** (config `keeper:`): in his own area he reaches further, right-click catches a slow ball
  (then left-click throws, right-click rolls), left-click punches it away; a stopped shot is a *save* (`points.save`).
Test arenas: `/kmctest laser_logic`, `blockball`.

### The KMC host (presenter NPC, announcer and lore guy)

The presenter NPC is also the **host**: it presents the opening, the teams, every game, the results, the standings
and the podium in a speech bubble above its head (one shared text display, reused for every sentence). It only
speaks by itself while a KMCAuto session runs; placing the NPC, a join or a plugin reload never starts a speech.

| State | Meaning |
|---|---|
| `DISABLED` | `host.enabled: false` or `/kmchost disable` |
| `IDLE` | placed, silent; clicking it only gives general info and lore |
| `ACTIVE` | from `/kmcauto start` until KMCAuto ends or is stopped |
| `FINISHING` | the end sequence (podium, awards) is being presented, then back to IDLE |

- Setup: `/kmchost setspawn` (or `/kmcnpc presenter set`), skin with `/kmchost skin <speler>`. Texts: `plugins/KMCCore/host.yml`
  (dialogues, lore, per-game extras, menu). Behaviour: `host:` in `config.yml`.
- Reacts to real KMC moments only: ceremony stages, the team showcase, the pre-start of a game (goal, rules and scoring
  come from the game's own registration), booked game results, the standings after the leaderboard animation, the
  podium, and game objectives that games report (`GameObjectiveEvent`: goals, puzzles, orders, rooms, bosses, ...).
- One queue with priorities, cooldowns and de-duplication; an interrupted or too-old speech is dropped, never replayed.
- Right-click the host: menu (about, how it works, game, rules, standings, my stats, lore, replay). Players can only make
  it speak; nothing in the menu changes scores or games.
- Lore is marked fiction and never invents results: the "seasons" lore uses the real archive of finished editions and
  says so when there is none. Awards named by the host come from the real awards of the finished tournament.
- Admin: `/kmchost info|spawn|setspawn|remove|skin|intro [game]|announce <text>|dialogue <id>|lore|test|skip|enable|disable|reload`
  (also `/kmc host ...`), permission `kmc.host.admin`. `test` only shows a few lines to you and touches nothing else.

**KMC lore and the staged host.** At `/kmcauto start` the host first tells the KMC lore (`kmc-lore` in host.yml), a
*staged* speech: the host walks, jumps and gestures, the camera moves from shot to shot (push-in, orbit, crane, top,
low angle, fly-over) and the tension builds with a heartbeat, particles and lightning (visual only). The opening
presentation follows; the countdown to the vote (the intermission) starts only when the host has said everything
(`host.lore-intro.wait-for-host-seconds` is the safety limit). Any dialogue can be staged: set `staged: true` and add
per line `shot`, `walk` (`forward:4`, `back`, `left`, `right`, `home`), `act` (`jump`, `hop`, `swing`, `wave`,
`crouch`, `stand`, `turn`, `spin`, `nod`), `fx` (`thunder`, `burst`, `rise`, `stomp`), `title`/`subtitle` and
`tension` (0-10). Camera work never runs during a game or over another cinematic; an own recorded route can play
first with `cutscene: <route>`. Switches: `host.lore-intro.*`, `host.scene.*` (walk speed, heartbeat, particles,
thunder). Admin: `/kmchost lore`.

**One podium for everything.** With a podium built (`/kmcpodium set`) the host presents from beside it for the whole
KMCAuto session (`host.podium.host-on-podium`), the team showcase lines each team up on top of the gold column, and
the places, champions and awards all use the same podium and camera. Without a podium everything behaves as before.

## Player commands

| Command | What it does |
|---|---|
| `/tutorial` (alias `/kmctutorial`) | Explains every system and links to the real GUI for each |
| `/tc <message>` | Team-only chat |
| `/kmcprofile [player]` | Your (or another player's) profile GUI |
| `/kmcstats` | Your personal stats GUI |
| `/kmcstats <player>` | Another player's stats |
| `/kmcstandings` | Live standings GUI |
| `/kmclb` | Tournament leaderboard |
| `/kmcmedals` | Medal cabinet + Most Decorated leaderboard |
| `/kmcmvp` | Game MVPs (this tournament + all-time) |
| `/kmcmomentum` | Biggest rise/fall + hot streaks |
| `/kmchof` | Hall of Fame GUI |
| `/kmcvote [number]` | Vote for the next game in a menu, or by number; you can change your vote until it closes |
| `/kmcregister` | Sign up for the tournament, `/kmcregister leave` to sign off |
| `/kmcteam accept` | Accept the invitation of a captain |
| `/kmcachievements` | Your unlocked achievements |
| `/kmclanguage` (aliases `/taal`, `/kmclang`) | Choose your personal UI language |
| `/kmcprefs` | Personal preferences (scoreboard, chat style, etc.) |

---

## Living lobby

The lobby remembers the tournament: a **camp** per team that grows with its points, a waving **flag** that hangs higher for a better place, a small **monument** for every game played, a **clock of blocks** that counts down to the next game, **northern lights** after a record and a minute of **floating blocks** after Chaos Carousel. Everything is made of displays, so no block of your lobby changes. While the results are secret nothing gives the ranking away.

- **In your own lobby:** stand where it has to come, look at the audience and type `/kmclobby camp`, `/kmclobby monument` or `/kmclobby clock`. `/kmclobby spots` shows what there is, `/kmclobby clear <camp|monument|clock|all>` removes it. Parts go on and off under `living-lobby` in `config.yml`.
- **Example and test:** `/kmctest lobby` opens a complete lobby on its own island. `stage <n>` shows it after n games, `cameras` flies every camera and reports what blocks the view, `leave` gives your own lobby back. Nothing of your real lobby is changed or saved.

---

## Opening ceremony

`/kmcauto start` (menu) or `/kmcauto start force` (console) plays the **playable opening**, about five minutes. Players keep control; the camera is taken once, when the roof tears open:

1. **The plane** — everybody sits next to the team. Turbulence, lights out, the roof tears open and you fall.
2. **The beach** — you wake up next to the wreck. A column of light in your colour shows where your team gathers; the flag goes up when it is complete.
3. **The walk** — the host goes ahead with a torch and tells the story.
4. **Practice** — jump over the beam, grab gold, see the score rise (these points do not count).
5. **The games** rise from the sea as small islands along the boardwalk.
6. **The plates** — the countdown starts when every team stands on its own; at zero the ground launches you, and the opening show begins.

Every part has a time limit and who stays behind is brought along. It is played on an island in its own world (`kmc_lobby_eiland`, built once); afterwards everybody is back in your own lobby. Try it with `/kmctest lobby opening`.

**The camera version** (handy for a stream): `opening.mode: camera` in `config.yml`, or once with `/kmcauto start camera`. About ten minutes with 17 games:

1. **The lore** — the host tells how everybody crashed on the island, with camera work. There is one rescue plane, and only one team gets its seats.
2. **Opening** — the camera swoops from the sky to the stage while the distress flares go up.
3. **Team showcase** — every team on the stage, with its colour, members and a shell in the team colour.
4. **How it works** and **the games** — rules, points and the rising multiplier, then every game with one line.
5. **The opening show** — everybody counts from ten to zero, then about a minute and a half of searchlights, light drones that draw a plane, an island, KMC and a cup, and fireworks on the beat of the music. Each part can be switched off under `opening-show` in `config.yml`.

The first vote follows. `/kmcauto skip` jumps to the end of the opening, `/kmcauto stop` ends everything. Try one part without starting a
tournament with `/kmchost opening|rules|teams|lineup|start`.

| What | Where |
|---|---|
| Playable or camera version | `opening.mode` in `config.yml` |
| Chat, titles, minimum duration per stage | `plugins/KMCCore/ceremonies.yml` or `/kmcceremonies` |
| What the host says | `plugins/KMCCore/host.yml` |
| English versions of both | `plugins/KMCCore/lang/host.en.txt` (`Dutch => English`; your lines go before the built-in ones) |
| Which show plays when, on/off, test | `/kmcopeningsceremony` |
| Where the shows stand | automatic behind the stage, or `/kmcopeningsceremony place` on the spot, looking at the audience |
| The shows themselves | `plugins/PyroEngine/shows/kmc-*.yml` or `/pyro edit <show>` |

| Moment | Show |
|---|---|
| `opening` | `kmc-opening` |
| `team-showcase` | `kmc-teams` |
| `game-lineup` | `kmc-games` |
| `official-start` | `kmc-start`: zero is at 10 s, because the countdown is always ten seconds; after that a bar of music lasts 2 s and the sky is dark from 64 to 66 s |
| `how-it-works`, `game-card` | `kmc-kaart`, off by default |

A show with `colors: teams` uses the colours of the teams that take part.

---

## Closing ceremony

Starts by itself after the last game:

1. **Night falls** — only for the players; the time of the world does not change. From the end of the last game until after the podium nothing shows who is winning: no scoreboard, tab list, menu, NPC or Discord message.
2. **Awards** — at most ten prizes.
3. **The ten best players** — a tower with the head of each player; one by one they stop and get their name, the last one is the MVP.
4. **The teams** — the same with a tower per team, up to the fourth place; then the wooden spoon.
5. **The podium** — third, second and the champions. Each has its own show in the team colour, and the tower of the champions shoots into the sky.
6. **The numbers** of the tournament, one at a time.
7. **The farewell** — the rescue plane takes the champions home with their name on a banner, followed by the last fireworks and the thank-you.
8. Fan Favorite, feedback, the book and the reset.

| What | Where |
|---|---|
| Towers, night, plane or camera on/off | `closing-stage` in `plugins/KMCCore/config.yml` |
| Which show plays when, on/off, test | `/kmcopeningsceremony`, button "To the closing" |
| Try a part | `/kmchost players`, `towers`, `third`, `second`, `champion`, `awards` or `farewell` |
| Skip the current part | `/kmcauto skip` |
| Your own camera | record a route called `closing`, `credits` or `farewell` with `/kmccamera` |

| Moment | Show |
|---|---|
| `closing` | `kmc-slot` |
| `third`, `second`, `winner` | `kmc-derde`, `kmc-tweede`, `kmc-winnaar`, in the colour of the team |
| `mvp` | `kmc-mvp` |
| `farewell` | `kmc-finale` |

Without the Pyro Engine everything works, only without fireworks. Without a podium the towers stand behind the host, or else at the lobby.

---

## Voting

Between two games everybody votes with `/kmcvote` (menu) or `/kmcvote <number>`. One vote per player; voting again changes it. Voting closes when
the time is up or when everybody has voted. A tie is decided at random between the leaders, and a game that is not ready is never on the list.
Settings: `games.voting-*` in `plugins/KMCCore/config.yml` (how long, how many options, changing a vote, closing early); the menu of
`/kmcauto start` switches voting off. In the rounds of `games.weakest-team-picks-rounds` only the team at the bottom of the standings votes.

---

## Commands and permissions

Every command with its usage, aliases and permission: [docs/COMMANDOS.md](docs/COMMANDOS.md) (made from the plugin files with
`node tools/commandos.js`). `kmc.admin` covers everything in the core, `<game>.admin` one game, and `pyro.admin` the fireworks; they are for operators by default.

---

## Testing

| What | How |
|---|---|
| All automatic tests | `mvn package` (a failing test stops the build) |
| One module | `mvn -pl HoleInTheWall -am test` |
| Everything that has to be tried in the game | [docs/TESTEN.md](docs/TESTEN.md), or `/kmctestlist` in the game |
| A game without building an arena | `/kmctest <game>`, then `/<game> start dry` (no points) |
| Fake players | `/kmcbot add 8` and `/kmcbot act chaos` |
| Is everything set up? | `/kmcvalidate` |

---

## Adding your own games, effects, shows and arenas

**An arena.** `/kmcarena create <game> <arena>`, `/kmcarena use <game> <arena>`, `/kmcarena tp <game>`, then the setup commands of the game,
`/kmcarena save <game>` and `/kmcarena validate <game>`. See [Arena system](#arena-system-one-overview-one-void-world-per-game).

**An effect or a show.** Step by step with examples in [docs/PYRO-ONTWIKKELEN.md](docs/PYRO-ONTWIKKELEN.md).

**A game.** Copy a small module that already works; `PyroPanic` and `KnockoutKings` are the clearest ones.

1. Add the module to `<modules>` in the root `pom.xml` and give it its own `pom.xml` and `plugin.yml` (`depend: [KMCCore, kmc-game-api]`).
2. The plugin class extends `AbstractGamePlugin`: id, name, objective and scoring lines. That registers the game for voting, the ceremony, the host and the menus.
3. The game itself extends `ArcadeGameManager` (or `BaseGameManager`): it gives you the start, the countdown, rounds, pause, leaving and coming back,
   the end, and the cleanup. Give points only through the KMC API, so nothing is paid twice.
4. Keep the rules in a class without Bukkit and test that class; look at `Fairness` in Pyro Panic or `RaceLogic` in the game API.
5. Add it to `games.list` in KMCCore's `config.yml`, add an introduction to `host.yml`, the English lines to `lang/menus.en.txt` and `lang/host.en.txt`
   (a test fails when a line of the host has no translation), and the cases to `docs/TESTEN.md`.

---

## Maintaining KMC

- **Starting an event:** start the server, `/kmcvalidate`, `/kmcchecklist`, then `/kmcauto start`.
- **Stopping the server:** always with `stop`. KMC then writes the last scores before it closes.
- **After a crash in a game:** `/kmcauto recover` puts the scores back to just before that game.
- **A new version:** stop the server, keep a copy of `plugins/KMCCore`, replace all KMC jars together (they belong to one version) and start. Your own settings
  stay; new settings get their default value and `/kmcvalidate config` tells what is unknown or missing.
- **Backups:** automatic before a database change (`plugins/KMCCore/backups/`) and before every game (`plugins/KMCCore/snapshots/`).
- **A new Minecraft version:** update `paper.version` in the root `pom.xml`. Only Formula MC uses server internals, through `nms-stubs`; its boats have to be tested again.

---

## Troubleshooting

### `/event` is not a command

The `event:` entry is missing from `KMCCore/src/main/resources/plugin.yml`.
Add it and rebuild, or reload the plugin.

### There are no fireworks

KMC writes the reason in the console (`[Ceremonie] Geen vuurwerk bij …`). Usually `PyroEngine` is missing in `plugins/`, the moment is
switched off in `/kmcopeningsceremony`, or there is no stage: build a podium (`/kmcpodium set`), place the host (`/kmchost setspawn`) or
set the lobby spawn. Everything else goes on without fireworks. A player whose particle setting is "minimal" sees almost nothing.

### Bingo world doesn't generate

Only with `world.mode: TEMPLATE`; `/bingo mode lands` needs no template. `/bingo settemplate` was never run, or the template world isn't loaded.
Check `plugins/Bingo/config.yml` for `world.template-name`. If blank, run:

```
/bingo settemplate <existing-world-name>
```

If already set, check `latest.log` for "Failed to copy world files" or
"Failed to load cloned world".

### Compile error: "cannot find symbol"

Build in dependency order:

```
mvn clean install -pl KMCCore -am
mvn clean install
```

KMCCore must build before any game plugin.

### Plugin not loading at startup

Check `latest.log` for stack traces. Common causes:
- KMCCore failed to enable (check that first)
- Missing soft-dependency (FancyNpcs, WorldEdit)
- Wrong Java version — must be Java 25

### "Arena not ready" when starting a game

Run the game's status command to see exactly what is missing:

```
/skywars status
/bingo status
```

It lists every required setting and whether it is configured.

### `/kmcteam create` says team already exists

The id is taken, also when the display name is different. `/kmcteam list` shows every team; use another id, or remove the old
team first with `/kmcteam delete <id>`.

### Player can't be teleported to spawn

Check that the spawn world is loaded:

```
/mv load <world-name>     (if using Multiverse)
```

Or add the world to `bukkit.yml` → `worlds` to auto-load.

### Tournament stops progressing between games

The automation engine may be stuck. Restart it:

```
/kmcauto pause
/kmcauto resume
```

Or skip and continue:

```
/kmcgame forceskip
```

---

## Need help?

- Each per-game guide assumes you've completed [First-time install](#first-time-install)
- For point values, see [Scoring reference](#scoring-reference) or `plugins/KMCCore/points.yml`
- For all commands, see [Admin commands cheat sheet](#admin-commands-cheat-sheet)
- Check `plugins/<game>/config.yml` to fine-tune any value, then `/<game> reload`
- When something behaves unexpectedly, check `latest.log` first — most issues
  leave a clear stack trace there

---

*KMC Tournament Platform — built for competitive Minecraft events.*
