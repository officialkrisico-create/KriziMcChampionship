package nl.kmc.kmccore.managers;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.models.KMCGame;
import nl.kmc.kmccore.util.AnnouncementUtil;
import nl.kmc.kmccore.util.ClickableVoteMessage;
import nl.kmc.kmccore.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages the game pool, lifecycle, and voting.
 *
 * <p>VOTING CHANGE: The vote now contains EVERY game that hasn't been
 * played yet this tournament — not a random 3. Players pick via
 * a chest GUI opened by clicking the chat prompt or running /kmcvote.
 */
public class GameManager {

    private final KMCCore plugin;
    private final Map<String, KMCGame> games = new LinkedHashMap<>();

    private KMCGame activeGame;
    private KMCGame nextGame;

    /** Games played this tournament — excluded from voting. */
    private final Set<String> playedGamesThisTournament = new LinkedHashSet<>();

    // Vote state
    private nl.kmc.kmccore.voting.VoteBox vote;

    private final Random random = new Random();

    public GameManager(KMCCore plugin) {
        this.plugin = plugin;
        loadGamesFromConfig();
        loadState();
    }

    private void loadGamesFromConfig() {
        ConfigurationSection gs = plugin.getConfig().getConfigurationSection("games.list");
        if (gs == null) return;
        for (String key : gs.getKeys(false)) {
            ConfigurationSection g = gs.getConfigurationSection(key);
            if (g == null) continue;
            Material icon = Material.matchMaterial(g.getString("icon", "PAPER"));
            if (icon == null) icon = Material.PAPER;
            games.put(key, new KMCGame(key, g.getString("display-name", key),
                    icon, g.getInt("min-players", 2)));
        }
        plugin.getLogger().info("Loaded " + games.size() + " games.");
    }

    /**
     * Makes sure a game that registered itself (any AbstractGamePlugin) is part of the rotation even when the
     * server's config.yml predates it — config files are never overwritten, so a newly added game would
     * otherwise exist as a plugin but be unknown to /kmcauto, voting and the setup GUI.
     * The entry is also written to config.yml so admins can edit/disable it like any other game.
     */
    public void ensureRegistered(String id, String displayName, Material icon, int minPlayers) {
        KMCGame known = games.get(id);
        if (known != null) {
            // The plugin knows best which icon belongs to its game; a config written long ago may show the
            // same icon for two games (in memory only: the config file is not touched).
            if (icon != null && known.getIcon() != icon) known.setIcon(icon);
            return;
        }
        games.put(id, new KMCGame(id, displayName, icon != null ? icon : Material.PAPER, Math.max(1, minPlayers)));
        String base = "games.list." + id + ".";
        var cfg = plugin.getConfig();
        if (!cfg.isSet(base + "display-name")) {
            cfg.set(base + "display-name", displayName);
            cfg.set(base + "icon", (icon != null ? icon : Material.PAPER).name());
            cfg.set(base + "min-players", Math.max(1, minPlayers));
            cfg.set(base + "repetitions", 1);
            plugin.saveConfig();
        }
        plugin.getLogger().info("[KMC] Game '" + id + "' added to the rotation automatically (not in config.yml yet).");
    }

    private void loadState() {
        String activeId = plugin.getDatabaseManager().getTournamentValue("active_game", null);
        if (activeId != null && !activeId.isEmpty()) activeGame = games.get(activeId);

        String played = plugin.getDatabaseManager().getTournamentValue("played_games", "");
        if (!played.isEmpty()) {
            for (String id : played.split(",")) {
                if (!id.isBlank()) playedGamesThisTournament.add(id);
            }
        }
    }

    public void save() {
        plugin.getDatabaseManager().setTournamentValue(
                "active_game", activeGame != null ? activeGame.getId() : "");
        plugin.getDatabaseManager().setTournamentValue(
                "played_games", String.join(",", playedGamesThisTournament));
    }

    // ----------------------------------------------------------------
    // Game lifecycle
    // ----------------------------------------------------------------

    public boolean startGame(String gameId) {
        KMCGame game = games.get(gameId);
        if (game == null) return false;

        activeGame = game;
        nextGame   = null;
        playedGamesThisTournament.add(gameId);
        save();
        plugin.getPointsManager().forgetPaid();                 // also for a rerun of the same game
        try {
            plugin.getPointsLedger().beginGame(gameId, plugin.getTournamentManager().getCurrentRound());
        } catch (Throwable t) { plugin.getLogger().warning("[KMC] ledger.beginGame failed: " + t); }

        final String gId = gameId;
        Bukkit.getScheduler().runTaskLater(plugin,
                () -> plugin.getArenaManager().loadArenaForGame(gId), 10L);

        AnnouncementUtil.broadcastTitle(plugin, "announcements.game-start",
                new String[]{"{game_name}", "{round}", "{multiplier}"},
                new String[]{game.getDisplayName(),
                        String.valueOf(plugin.getTournamentManager().getCurrentRound()),
                        String.valueOf(plugin.getTournamentManager().getMultiplier())});

        MessageUtil.broadcast("broadcast.game-start", "{game_name}", game.getDisplayName(),
                "{round}", String.valueOf(plugin.getTournamentManager().getCurrentRound()),
                "{multiplier}", String.valueOf(plugin.getTournamentManager().getMultiplier()));

        plugin.getScoreboardManager().refreshAll();
        if (plugin.getPredictions() != null) plugin.getPredictions().open();

        // Every KMC game listens for GameStartEvent. A game that never registered itself still gets the plain KMCApi hook.
        if (!fireGameStart(gameId)) {
            plugin.getApi().fireGameStart(gameId);
        }

        return true;
    }

    /**
     * Tells the plugin of this game to start: every game extends {@code AbstractGamePlugin} (or follows its example) and listens for
     * {@link nl.kmc.core.event.GameStartEvent}.
     *
     * @return false when no plugin registered this game
     */
    private boolean fireGameStart(String gameId) {
        var registry = plugin.getServices().get(nl.kmc.core.service.GameRegistryService.class);
        var regOpt   = registry.get(gameId);
        if (regOpt.isEmpty()) return false;

        registry.setActive(gameId);
        registry.markPlayed(gameId);
        int round = plugin.getTournamentManager().getCurrentRound();
        Bukkit.getPluginManager().callEvent(
                new nl.kmc.core.event.GameStartEvent(regOpt.get(), round));
        plugin.getLogger().info("[KMC] Dispatched GameStartEvent for '" + gameId + "'.");
        return true;
    }

    public boolean stopGame(String winnerName) {
        if (activeGame == null) return false;
        String gameId = activeGame.getId();
        String gameName = activeGame.getDisplayName();
        activeGame = null;
        save();

        // If the game is still running (admin force-end), actually stop it. A game that ended by itself is
        // already ENDED here, so this is a no-op for the normal path.
        Bukkit.getPluginManager().callEvent(new nl.kmc.core.event.GameStopRequestEvent(gameId));

        AnnouncementUtil.broadcastTitle(plugin, "announcements.game-end",
                new String[]{"{winner}"},
                new String[]{winnerName != null ? winnerName : "?"});
        MessageUtil.broadcast("broadcast.game-end", "{winner}", winnerName != null ? winnerName : "?");

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            plugin.getArenaManager().resetArenaForGame(gameId);
            plugin.getArenaManager().teleportAllToLobby();
        }, 60L);

        plugin.getScoreboardManager().refreshAll();
        plugin.getApi().fireGameEnd(gameName, winnerName);

        // Momentum: snapshot team standings after this game's points settled (never for a dry-run).
        if (!nl.kmc.core.DryRun.active()) try {
            java.util.List<String> ranked = plugin.getTeamManager().getTeamsSortedByPoints()
                    .stream().map(nl.kmc.core.domain.KMCTeam::getId).collect(java.util.stream.Collectors.toList());
            plugin.getTournamentDataStore().recordGameStandings(ranked);
            plugin.getTournamentDataStore().updateElo(ranked);
        } catch (Exception ignored) {}

        if (plugin.getAutomationManager().isRunning()) {
            plugin.getAutomationManager().onGameEnd(winnerName);
        }
        return true;
    }

    public boolean skipGame() {
        if (activeGame == null) return false;
        activeGame = null;
        save();
        plugin.getScoreboardManager().refreshAll();
        return true;
    }

    public boolean forceSkipCurrentGame() {
        if (activeGame == null) return false;
        String skipped = activeGame.getDisplayName();
        String gameId = activeGame.getId();
        activeGame = null;
        save();

        Bukkit.getPluginManager().callEvent(new nl.kmc.core.event.GameStopRequestEvent(gameId));
        nl.kmc.kmccore.lang.Texts.say("&6[KMC] &cGame &e{0} &cis overgeslagen door een admin!", skipped);
        plugin.getArenaManager().resetArenaForGame(gameId);
        plugin.getArenaManager().teleportAllToLobby();
        plugin.getScoreboardManager().refreshAll();

        if (plugin.getAutomationManager().isRunning()) {
            plugin.getAutomationManager().onGameEnd(null);
        }
        return true;
    }

    // ----------------------------------------------------------------
    // Randomizer / force
    // ----------------------------------------------------------------

    /** Games toggled on for this tournament's rotation (see /kmcauto's setup menu). */
    public List<KMCGame> getEnabledGames() {
        return getAllGames().stream()
                .filter(g -> plugin.getConfig().getBoolean("games.list." + g.getId() + ".enabled", true))
                .collect(Collectors.toList());
    }

    /**
     * Leaves out games whose plugin is not loaded: a server config.yml is never overwritten, so it can still list a game whose
     * jar was removed. When no game at all is known as loaded (the registry is unavailable) the list is returned unchanged.
     */
    static List<KMCGame> installedOnly(Collection<KMCGame> all, java.util.function.Predicate<String> loaded) {
        List<KMCGame> installed = all.stream().filter(g -> loaded.test(g.getId())).collect(Collectors.toList());
        return installed.isEmpty() ? new ArrayList<>(all) : installed;
    }

    // ----------------------------------------------------------------
    // Surprise game: a game flagged "surprise" stays hidden (as ???) until it is actually chosen
    // ----------------------------------------------------------------

    private final Set<String> revealedSurprises = new HashSet<>();
    /** Games drawn at random for this tournament ({@code games.surprise-count}); redrawn on every start. */
    private final Set<String> rolledSurprises = new HashSet<>();

    /** True when the game is a surprise (flagged in the config or drawn at random) and not revealed yet. */
    public boolean isSurpriseHidden(String gameId) {
        return gameId != null && isSurprise(gameId) && !revealedSurprises.contains(gameId);
    }

    public boolean isSurprise(String gameId) {
        return gameId != null && rolledSurprises.contains(gameId);
    }

    /** Draws {@code games.surprise-count} games at random from the rotation to be this tournament's surprises. */
    public void rollSurprises() {
        rolledSurprises.clear();
        // Old per-game flags (the right-click toggle) are gone: a surprise has to be a surprise.
        var list = plugin.getConfig().getConfigurationSection("games.list");
        if (list != null) for (String id : list.getKeys(false))
            if (plugin.getConfig().getBoolean("games.list." + id + ".surprise", false))
                plugin.getConfig().set("games.list." + id + ".surprise", null);
        int n = Math.max(0, plugin.getConfig().getInt("games.surprise-count", 0));
        if (n == 0) return;
        List<String> pool = new ArrayList<>();
        for (KMCGame g : VotePlan.playable(getEnabledGames(), getEnabledGames(), this::hasArena)) pool.add(g.getId());
        Collections.shuffle(pool);
        for (int i = 0; i < Math.min(n, pool.size()); i++) rolledSurprises.add(pool.get(i));
    }

    public void setSurprise(String gameId, boolean on) {
        if (on) rolledSurprises.add(gameId);
        else { rolledSurprises.remove(gameId); revealedSurprises.remove(gameId); }
    }

    /** Marks the surprise as revealed (it is being played now). */
    public void revealSurprise(String gameId) { revealedSurprises.add(gameId); }

    /** A new tournament: every surprise is a surprise again. */
    public void resetSurprises() { revealedSurprises.clear(); }

    /** Takes a game back out of the "played" set (a dry-run must not use up a game). */
    public void unmarkPlayed(String gameId) {
        if (gameId == null) return;
        playedGamesThisTournament.remove(gameId);
        save();
    }

    public List<KMCGame> getAvailableGames() {
        return getEnabledGames().stream()
                .filter(g -> !playedGamesThisTournament.contains(g.getId()))
                .collect(Collectors.toList());
    }

    /** The games that can be voted on or drawn: only those with a finished arena (see {@link VotePlan#playable}). */
    public List<KMCGame> playableGames() {
        return VotePlan.playable(getAvailableGames(), getEnabledGames(), this::hasArena);
    }

    private boolean hasArena(KMCGame g) { return plugin.getAutomationManager().isGameReady(g.getId()); }

    private String reportedMissing = "";

    /** Tells the admins which games cannot be voted on because their arena is not finished; only when that list has changed. */
    private void reportGamesWithoutArena() {
        String missing = getEnabledGames().stream().filter(g -> !hasArena(g)).map(KMCGame::getDisplayName).sorted().collect(Collectors.joining(", "));
        if (missing.equals(reportedMissing)) return;
        reportedMissing = missing;
        if (missing.isEmpty()) return;
        var lm = plugin.getLanguageManager();
        for (Player p : Bukkit.getOnlinePlayers()) if (p.hasPermission("kmc.admin")) p.sendMessage(lm.tr(p, "vote.no-arena", missing));
        Bukkit.getConsoleSender().sendMessage(lm.tr("nl", "vote.no-arena", missing));
    }

    public KMCGame randomNextGame() {
        List<KMCGame> pool = playableGames();
        if (pool.isEmpty()) return null;
        KMCGame chosen = pool.get(random.nextInt(pool.size()));
        nextGame = chosen;
        return chosen;
    }

    public boolean forceNextGame(String gameId) {
        KMCGame game = games.get(gameId);
        if (game == null) return false;
        nextGame = game;
        return true;
    }

    // ----------------------------------------------------------------
    // VOTING — a handful of random games per choice moment, every game for the last one
    // ----------------------------------------------------------------

    public void startVote() { startVote(false); }

    /**
     * Opens a vote. Normally {@code games.voting-options} (5) different games drawn at random from the games that have not been played yet
     * this tournament, new ones at every choice moment; for the {@code lastChoice} every unplayed game is offered. In the rounds listed in
     * {@code games.weakest-team-picks-rounds} only the team at the bottom of the standings votes.
     */
    public void startVote(boolean lastChoice) {
        if (isVotingActive()) return;

        int durationSecs = plugin.getConfig().getInt("games.voting-duration", 30);

        List<KMCGame> pool = playableGames();
        reportGamesWithoutArena();
        List<KMCGame> offered = VotePlan.options(pool, plugin.getConfig().getInt("games.voting-options", 5), lastChoice, random);
        String votePickerTeam = pickerTeam();
        vote = new nl.kmc.kmccore.voting.VoteBox(offered.stream().map(KMCGame::getId).toList(), votePickerTeam,
                plugin.getConfig().getBoolean("games.voting-allow-change", true));

        if (votePickerTeam == null) {
            // Send clickable chat prompt — clicking opens the GUI via /kmcvote
            ClickableVoteMessage.sendGuiPrompt(plugin, offered.size(), durationSecs);
            for (Player p : Bukkit.getOnlinePlayers()) openVoteGui(p);
            return;
        }
        var picker = plugin.getTeamManager().getTeam(votePickerTeam);
        String name = picker != null ? picker.getColor() + picker.getDisplayName() : votePickerTeam;
        var lm = plugin.getLanguageManager();
        for (Player p : Bukkit.getOnlinePlayers()) {
            var mine = plugin.getTeamManager().getTeamByPlayer(p.getUniqueId());
            boolean picks = mine != null && mine.getId().equals(votePickerTeam);
            p.sendMessage(lm.tr(p, "vote.team-picks", name));
            if (picks) {
                p.sendMessage(lm.tr(p, "vote.team-picks-you"));
                openVoteGui(p);
            }
        }
    }

    /** The team that picks this time (the last team with a player online), or null for a normal vote. */
    private String pickerTeam() {
        var cfg = plugin.getConfig();
        int round = plugin.getTournamentManager().getCurrentRound();
        if (!VotePlan.weakestPicks(round, cfg.getIntegerList("games.weakest-team-picks-rounds"))) return null;
        List<String> standings = new ArrayList<>();
        for (var t : plugin.getTeamManager().getTeamsSortedByPoints()) standings.add(t.getId());
        Set<String> online = new HashSet<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            var t = plugin.getTeamManager().getTeamByPlayer(p.getUniqueId());
            if (t != null) online.add(t.getId());
        }
        return VotePlan.weakestOnlineTeam(standings, online);
    }

    /** The running vote, or null when there never was one. */
    public nl.kmc.kmccore.voting.VoteBox getVote() { return vote; }

    public void openVoteGui(Player p) {
        if (isVotingActive()) new nl.kmc.kmccore.voting.VoteGui(plugin, p, vote.options().size()).open(p);
    }

    /** Votes for the option with this number (1 = the first in the menu). */
    public boolean castVote(Player player, int option) { return castVote(player, vote != null ? vote.option(option) : null); }

    /** The one place a vote comes in, from the menu or the command. @return true when the vote stands */
    public boolean castVote(Player player, String gameId) {
        var lm = plugin.getLanguageManager();
        if (!isVotingActive()) { player.sendMessage(lm.tr(player, "vote.not-active")); return false; }
        var team = plugin.getTeamManager().getTeamByPlayer(player.getUniqueId());
        var result = vote.cast(player.getUniqueId(), team != null ? team.getId() : null, gameId);
        String name = gameId == null ? "" : isSurpriseHidden(gameId) ? "§d???" : games.containsKey(gameId) ? games.get(gameId).getDisplayName() : gameId;
        switch (result) {
            case OK, CHANGED -> {
                player.sendMessage(lm.tr(player, result == nl.kmc.kmccore.voting.VoteBox.Result.OK ? "vote.confirm" : "vote.changed", name));
                player.playSound(player.getLocation(), org.bukkit.Sound.UI_BUTTON_CLICK, 0.6f, 1.4f);
                nl.kmc.kmccore.voting.VoteGui.refreshAll();
                plugin.achieve(a -> a.onVote(player.getUniqueId()));
                return true;
            }
            case SAME -> { player.sendMessage(lm.tr(player, "vote.same", name)); return true; }
            case ALREADY -> player.sendMessage(lm.tr(player, "vote.already-voted"));
            case NOT_YOUR_TURN -> {
                var picker = plugin.getTeamManager().getTeam(vote.pickerTeam());
                player.sendMessage(lm.tr(player, "vote.not-your-turn", picker != null ? picker.getColor() + picker.getDisplayName() : vote.pickerTeam()));
            }
            case INVALID -> player.sendMessage(lm.tr(player, "vote.invalid", vote.options().size()));
            case CLOSED -> player.sendMessage(lm.tr(player, "vote.not-active"));
        }
        return false;
    }

    /** True when everybody who may vote has done so: the countdown does not have to run out. */
    public boolean everybodyVoted() {
        if (!isVotingActive()) return false;
        int may = 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            var team = plugin.getTeamManager().getTeamByPlayer(p.getUniqueId());
            if (team == null || !vote.mayVote(team.getId())) continue;             // somebody who only watches does not hold up the vote
            if (vote.voteOf(p.getUniqueId()) == null) return false;
            may++;
        }
        return may > 0;
    }

    public void endVote() {
        if (!isVotingActive()) return;
        boolean tie = vote.leaders().size() > 1;
        String winnerId = vote.close(random);
        if (winnerId == null) {
            KMCGame rng = randomNextGame();
            if (rng != null) winnerId = rng.getId();
        }
        if (winnerId != null && games.containsKey(winnerId)) {
            KMCGame winner = games.get(winnerId);
            nextGame = winner;
            ClickableVoteMessage.sendResult(plugin, winner, vote.count(winnerId), vote.total(), tie, isSurpriseHidden(winnerId));
        }
        nl.kmc.kmccore.voting.VoteGui.closeAll();
    }

    public void resetPlayedGames() {
        playedGamesThisTournament.clear();
        revealedSurprises.clear();
        rollSurprises();
        save();
    }

    /**
     * Marks a game as played this tournament WITHOUT actually starting it —
     * no arena load, no broadcasts, no plugin start events. Used by
     * {@code /event simulate} so the dry-run's game rotation is exactly as
     * realistic as a live tournament (no repeats until every game has had
     * a turn) without touching the live server.
     */
    public void markGamePlayedForSimulation(String gameId) {
        if (gameId == null || !games.containsKey(gameId)) return;
        playedGamesThisTournament.add(gameId);
        save();
    }

    // ---- Getters ---------------------------------------------------
    public KMCGame getActiveGame()                      { return activeGame; }
    public KMCGame getNextGame()                        { return nextGame; }
    public boolean isVotingActive()                     { return vote != null && vote.isOpen(); }
    /** Every game the server can play (listed in config.yml and with its plugin loaded). */
    public List<KMCGame> getAllGames() {
        return installedOnly(games.values(), id -> nl.kmc.kmccore.host.HostValues.registration(id).isPresent());
    }
    public KMCGame getGame(String id)                   { return games.get(id); }
    public boolean isGameActive()                       { return activeGame != null; }
    public Set<String> getPlayedGamesThisTournament()   { return Collections.unmodifiableSet(playedGamesThisTournament); }
}
