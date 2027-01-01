# Alle commando's

Gemaakt met `node tools/commandos.js` uit de `plugin.yml`-bestanden; pas die aan en niet dit bestand.
Een commando zonder recht mag iedereen gebruiken. Rechten op `.admin` heeft standaard alleen een operator.

## KMCCore

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/kmcteam` | `/kmcteam <list\|info\|invite\|accept\|leave\|captain\|add\|remove\|move\|create\|edit\|delete\|logo> [args]` | Manage KMC teams; `logo` opens the drawing menu for the captain (admins: `/kmcteam logo <team> [reset]`) | kmc.team |
| `/kmcregister` (/aanmelden, /register) | `/kmcregister [leave\|list\|open\|close\|clear]` | Sign up for the next tournament | kmc.team |
| `/kmcstats` | `/kmcstats [player]` | View player statistics | kmc.stats |
| `/kmctournament` | `/kmctournament <start\|stop\|end\|status\|reset\|hardreset confirm>` | Manage the KMC tournament | kmc.tournament.admin |
| `/kmcgame` | `/kmcgame <start\|stop\|skip\|forceskip\|next\|vote\|list\|set> [game]` | Control the current game | kmc.game.admin |
| `/kmclb` | `/kmclb <teams\|players> [page]` | View leaderboards | kmc.leaderboard |
| `/kmcnpc` | `/kmcnpc <create\|remove\|list\|rank> [type] [fancyNpcId]` | Manage leaderboard NPCs | kmc.npc.admin |
| `/kmchost` (/khost) | `/kmchost <info\|spawn\|setspawn\|remove\|skin\|intro\|announce\|dialogue\|test\|stage\|arena\|skip\|enable\|disable\|reload>` | The KMC host (presenter NPC): place, test, replay intros, announce | kmc.host.admin |
| `/kmcpodium` | `/kmcpodium <set\|remove\|test\|info>` | The physical podium of the winner ceremony: set, remove, test | kmc.admin |
| `/kmcparkour` (/parkour) | `/kmcparkour <top\|best\|setstart\|addcheckpoint\|setfinish\|clear\|resettimes\|info>` | The practice parkour in the lobby: fastest times, best time, setup | iedereen |
| `/kmcmusic` | `/kmcmusic <play <naam>\|stop\|list\|pack build\|pack send>` | Own music from the resource pack: play, stop, build the pack, send it | kmc.admin |
| `/kmcbalance` | `/kmcbalance <budget [spelers]\|report [nr]\|all\|chart>` | Is every game worth about the same? Budget, what games really paid, and the standings per game | kmc.admin |
| `/kmctestlist` | `/kmctestlist [game] [page]` | What is still to test: open, failed and doubtful cases per game (from TESTEN.md) | kmc.admin |
| `/kmcchecklist` | `/kmcchecklist [list\|add <text>\|remove <nr>\|toggle <nr>\|reset\|defaults]` | The tournament checklist: everything still to do, to tick off | kmc.admin |
| `/kmc` | `/kmc <start\|stop\|pause\|resume\|skip\|status\|end\|host>` | Short for /kmcauto, /kmctournament end and /kmchost | iedereen |
| `/kmcround` | `/kmcround <set\|next\|info> [round]` | Manage tournament rounds | kmc.round.admin |
| `/kmcpoints` | `/kmcpoints <set\|add\|remove> <team\|player> <n> <amount>` | Manage team and player points | kmc.points.admin |
| `/tc` | `/tc [message]` | Team chat | kmc.teamchat |
| `/kmcvote` | `/kmcvote [open\|<number>]` | Vote for the next game (opens GUI) | kmc.vote |
| `/kmcauto` | `/kmcauto <start [force] [camera\|playable]\|stop\|skip\|pause\|resume\|status\|endgame\|schedule\|preset\|games\|time\|rerun\|recover\|discard\|discord\|dryrun\|director>` | Control the automation engine | kmc.automation.admin |
| `/pause` (/kmcpause) | `/pause [now\|cancel]` | Pause the tournament (between games now, during a game right after it). /pause now = emergency freeze | kmc.automation.admin |
| `/resume` (/kmcresume) | `/resume` | Resume a paused tournament / lift the emergency freeze | kmc.automation.admin |
| `/kmcdirector` (/kmcdir, /kmcregie) | `/kmcdirector` | Open the event director panel (skip, pause, rerun, presets) | kmc.automation.admin |
| `/kmcseason` (/kmcranking, /kmcalltime) | `/kmcseason [season\|all]` | Season and all-time ranking over all past tournaments | iedereen |
| `/kmctrack` (/kmcrecords, /kmcbaan) | `/kmctrack` | Track records and your personal bests (Track Mastery) | iedereen |
| `/gg` | `/gg` | Say GG after a game (sportsmanship button) | iedereen |
| `/kmcaudit` | `/kmcaudit [clear]` | Safe-teleport audit: which teleports were corrected or unsafe | kmc.audit |
| `/kmcspec` | `/kmcspec [menu\|follow\|stop\|view <chase\|orbit>\|distance <2-14>]` | Spectator: teleport menu, follow a player | iedereen |
| `/kmchud` | `/kmchud [normal\|compact\|minimal]` | Sidebar density: normal, compact or minimal | iedereen |
| `/kmcemblem` | `/kmcemblem [give\|wear\|<team>]` | Get or wear your team banner | iedereen |
| `/teamprofile` (/kmcteaminfo, /teaminfo) | `/teamprofile [team]` | Team profile: emblem, rank, best game, members | iedereen |
| `/kmcfeedback` | `/kmcfeedback <1-5> [comment]` | Rate the tournament (1-5 stars) with an optional comment | iedereen |
| `/kmcarena` | `/kmcarena <list\|info\|validate\|world\|tp\|fly\|create\|use\|remove\|setspawn\|save\|load\|bounds\|autorestore\|sync \| setorigin\|setteamspawn\|addsolospawn\|status\|paste\|reset>` | Manage game arenas — the overview of every game's arena and void world, plus the schematic tools | kmc.arena.admin |
| `/kmclobby` | `/kmclobby [set\|tp\|tpall\|camp\|monument\|clock\|poster\|spots\|clear]` | Lobby teleport and setup; camp, monument and clock mark where the living lobby stands, poster where the film poster of the next game comes | kmc.lobby |
| `/kmcstyle` (`/dansje`, `/dance`, `/titel`) | `/kmcstyle` | Choose your victory dance and the title under your name; the captain finds the team logo here too | everyone |
| `/kmctune` | `/kmctune [1\|2\|3] [set]` | Listen to the three tunes of KMC; `set` chooses one (kmc.admin) | everyone |
| `/kmcrandomteams` | `/kmcrandomteams [new\|registered\|all] [confirm]` | Randomly distribute online players across teams | kmc.team.admin |
| `/kmchof` | `/kmchof [list\|slots\|setnpc\|refresh]` | View the KMC Hall of Fame (all-time best players) | kmc.hof |
| `/kmcprefs` | `/kmcprefs <list\|set\|reset> [key] [value]` | Manage your personal preferences (sounds, particles, scoreboard, etc.) | kmc.prefs |
| `/kmchealth` | `/kmchealth [history\|tps\|now]` | View KMC plugin health diagnostics (admin) | kmc.health.admin |
| `/kmcready` | `/kmcready` | Say your team is ready (ready check). Admins: force / status | kmc.ready |
| `/kmcmap` | `/kmcmap <list\|next\|set\|reload> [game] [mapName]` | Manage map rotation for arenas (admin) | kmc.map.admin |
| `/kmclobbynpc` | `/kmclobbynpc <spawn\|rank\|list\|despawnall> [...]` | Manage decorative lobby NPCs (admin) | kmc.lobbynpc.admin |
| `/event` | `/event <simulate\|snapshot\|rollback\|listsnapshots> [args...]` | Tournament simulation and rollback tools | kmc.event.admin |
| `/kmcachievements` | `/kmcachievements [list\|progress\|grant\|revoke\|reset\|reload\|info] [player] [id]` | Shows where your achievements are (advancement screen); admins can manage them | iedereen |
| `/kmcceremonies` | `/kmcceremonies <list\|info\|duration\|title\|subtitle\|addmsg\|setmsg\|delmsg\|clearmsg\|reload> [phase] [args]` | Edit ceremony messages, titles and durations in-game | kmc.admin |
| `/kmcsetup` | `/kmcsetup` | Open the unified Setup Dashboard GUI (lobby + all games) | kmc.arena.admin |
| `/tutorial` (/kmctutorial) | `/tutorial` | Open the KMC tutorial hub (how the tournament and its systems work) | kmc.stats |
| `/kmcprofile` | `/kmcprofile [player]` | Open your (or another player's) profile GUI | kmc.stats |
| `/kmcstandings` | `/kmcstandings` | Open the live standings GUI | kmc.leaderboard |
| `/kmchelp` | `/kmchelp` | Open the help / how-it-works GUI | kmc.stats |
| `/kmcsettings` | `/kmcsettings` | Open the settings GUI (admin) | kmc.admin |
| `/kmclanguage` (/kmclang, /taal) | `/kmclanguage` | Choose your personal language (NL/EN) | kmc.language |
| `/kmcgamerank` (/gamerank, /gamerecords) | `/kmcgamerank [game]` | Ranking and record per game over all tournaments | kmc.stats |
| `/kmcmyrecords` (/myrecords) | `/kmcmyrecords [player]` | Your personal records per game | kmc.stats |
| `/kmccompare` (/compare) | `/kmccompare <player> [second player]` | Compare your stats with another player | kmc.stats |
| `/kmcfriend` (/friend, /friends) | `/kmcfriend <add\|remove\|list> [player]` | Your friend list | kmc.stats |
| `/kmcgoal` (/goal, /goals) | `/kmcgoal <list\|set\|remove\|clear>` | Personal goals for this tournament | kmc.stats |
| `/kmcpredict` | `/kmcpredict <team>` | Predict which team wins the game that is about to start | iedereen |
| `/kmcheatmap` (/heatmap) | `/kmcheatmap` | Points heatmap of the tournament (teams x games) | kmc.stats |
| `/kmcexport` | `/kmcexport [player]` | Export your profile as a pdf | kmc.stats |
| `/kmcmedals` (/medals, /medailles) | `/kmcmedals` | View your medals + the Most Decorated leaderboard | kmc.medals |
| `/kmcmvp` (/mvp) | `/kmcmvp` | View game MVPs (this tournament + all-time) | kmc.medals |
| `/kmcmomentum` (/momentum) | `/kmcmomentum` | View team momentum (biggest rise/fall, hot streaks) | kmc.medals |
| `/kmcwinner` | `/kmcwinner [test\|skip]` | Preview or skip the Winner Ceremony 2.0 (admin) | kmc.tournament.admin |
| `/kmcvalidate` (/kmcreadycheck, /kmceventcheck, /kmcdiagnostics) | `/kmcvalidate [test\|export]` | Open the Event Validation Center (readiness checks) | kmc.tournament.admin |
| `/kmcopeningsceremony` (/kmcopening, /kmcceremonyfx) | `/kmcopeningsceremony [gui\|list\|test <moment>\|toggle <moment>\|show <moment> <show>\|place [auto]\|podium add\|clear]` | Set up the opening ceremony fireworks per moment | kmc.admin |
| `/kmccamera` (/kmc-cam, /cam) | `/kmccamera <list\|info\|create\|addpoint\|removepoint\|save\|discard\|preview\|delete\|reload\|stop> [args]` | Record and manage cinematic camera routes | kmc.camera.admin |
| `/kmcpresentation` (/kmc-pres) | `/kmcpresentation <start\|skip\|stop\|status\|routes\|reload> [routeId] [player\|all]` | Control active cinematic presentations | kmc.admin |

## AdventureEscape

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/adventure` (/ae, /advescape) | `/adventure <start\|stop\|setspawn\|setstartline\|setfinishline\|setlaps\|setworld\|reload\|status>` | Manage Adventure Escape game | adventure.admin |

## bingo

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/bingo` | `/bingo <card\|start\|stop\|mode\|meteor\|season\|settemplate\|setspawn\|status\|reload>` | Bingo control + view your team's card | iedereen |

## Blockball

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/blockball` (/bb) | `/blockball <start\|stop\|status\|validate\|info\|world\|spawn\|pos1\|pos2\|field\|goal\|ball\|fspawn\|variant\|show\|reload>` | Blockball control + setup | blockball.admin |

## BlockParty

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/blockparty` (/bp, /blockp) | `/blockparty <start\|stop\|pos1\|pos2\|spectator\|voidy\|presetfloor\|clearpreset\|status>` | Block Party control + setup | blockparty.admin |

## ChaosCarousel

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/chaos` (/carousel) | `/chaos <start\|stop\|status\|validate\|world\|disc\|rule\|rules>` | Chaos Carousel control + setup | chaos.admin |

## CraftingCountdown

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/craftcountdown` (/craftingcountdown, /cc) | `/craftcountdown <start\|stop\|status\|validate\|world\|station\|pile\|spawn\|reload>` | Crafting Countdown control + setup | craftcountdown.admin |

## FormulaMC

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/fmc` (/formula, /formulamc) | `/fmc <start\|stop\|status\|list\|create\|select\|laps\|spawn\|pos1\|pos2\|line\|cp\|reset\|info\|show\|cam>` | Formula MC control + circuit setup | formula.admin |

## HoleInTheWall

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/hitw` (/holeinthewall) | `/hitw <start\|stop\|status\|setcenter\|setradius\|setspectator\|build\|types\|testwall\|reload>` | Hole in the Wall control + setup | hitw.admin |

## kmc-game-api

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/kmctp` | `/kmctp <game>` | Go to the arena of a game without a game running; `/<command of the game> tp` does the same | kmc.admin |
| `/kmctest lobby` | `/kmctest lobby [stage <n\|off>\|cameras\|opening\|lights\|blocks\|rebuild\|leave]` | A whole test lobby on an island in its own world; your real lobby is not touched | kmc.admin |
| `/kmctest` | `/kmctest <game\|all\|list> [rebuild] [confirm]` | Test a game with its own arena in its own void world (a test arena is generated when it has none) | kmc.admin |
| `/kmcbot` | `/kmcbot <add\|remove\|list\|here\|info\|act>` | Add/remove test players (bots) for testing alone | kmc.admin |

## KnockoutKings

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/knockout` (/knockoutkings, /kk) | `/knockout <start\|stop\|status\|validate\|world\|spawn\|respawn\|platform\|killy\|pos1\|pos2\|chaos <modifier>\|event <wind\|tilt\|sheep\|dark>>` | Knockout Kings control + setup | knockout.admin |

## LaserLogic

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/laser` (/laserlogic, /ll) | `/laser <start\|stop\|status\|validate\|test\|info\|world\|board\|robot\|moon\|prism\|finale\|puzzle\|editor\|spawn\|reload>` | Laser Logic control + setup | laserlogic.admin |

## PyroEngine

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/pyro` (/pyroengine) | `/pyro help` | Fireworks effects, test arena and shows | pyro.admin |

## PyroPanic

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/pyropanic` (/panic) | `/pyropanic <start\|stop\|status\|validate\|world\|pos1\|pos2\|roof\|wave\|preview>` | Pyro Panic control + setup | pyropanic.admin |

## QuakeCraft

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/quakecraft` (/qc, /quake) | `/qc <start\|stop\|event\|setworld\|setspawn\|clearspawns\|setpowerup\|status\|reload>` | QuakeCraft control + setup | quake.admin |

## SkyboundSprint

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/sprint` (/skybound, /sbs) | `/sprint <start\|stop\|status\|validate\|world\|spawn\|pos1\|pos2\|finish\|checkpoint\|shortcut\|bonus\|pad\|obstacle\|voidy\|info\|event>` | Skybound Sprint control + setup | sprint.admin |

## SkyWars

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/skywars` (/sw) | `/skywars <start\|stop\|setworld\|addisland\|chaos\|...>` | SkyWars control + setup | skywars.admin |

## Spleef

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/spleef` (/sp) | `/spleef <start\|stop\|setarena\|...>` | Spleef control + setup | spleef.admin |

## TGTTOS

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/tgttos` (/tg, /ttos) | `/tgttos <start\|stop\|createmap\|editmap\|...>` | TGTTOS control + setup | tgttos.admin |

## TNTTag

| Commando | Gebruik | Wat | Recht |
|---|---|---|---|
| `/tnttag` (/tt, /tag) | `/tnttag <start\|stop\|setworld\|addspawn\|chaos <event>\|...>` | TNT Tag control + setup | tnttag.admin |
