package nl.kmc.kmccore.host;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.core.event.ClutchMomentEvent;
import nl.kmc.core.event.GameObjectiveEvent;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.host.HostDialogues.Audience;
import nl.kmc.kmccore.host.HostDialogues.Dialogue;
import nl.kmc.kmccore.host.HostQueue.Speech;
import nl.kmc.kmccore.host.HostQueue.SpeechLine;
import nl.kmc.kmccore.managers.AutomationManager;
import nl.kmc.kmccore.models.KMCGame;
import nl.kmc.kmccore.presentation.camera.CameraRoute;
import nl.kmc.kmccore.presentation.camera.CameraWaypoint;
import nl.kmc.kmccore.presentation.camera.InterpolationType;
import nl.kmc.kmccore.scoring.BalanceReport;
import nl.kmc.kmccore.scoring.PointsLedger;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * The KMC host. It is the voice of the lobby presenter: it announces, explains and tells stories above its
 * head, but it never starts, ends or changes anything in the tournament itself.
 *
 * <p><b>Activation.</b> Everything automatic goes through {@link #mayAuto()}: the host only speaks by itself
 * while a KMCAuto session runs ({@code /kmcauto start}) or while the end sequence is presented. Placing the
 * NPC, a player joining or a plugin reload never starts a speech; the state is in memory only, so a reload
 * comes back as IDLE like the automation itself.
 *
 * <p><b>One voice.</b> Every speech goes through one {@link HostQueue}; one task chain plays the current
 * speech line by line and is invalidated by a generation counter, so nothing outlives a session.
 */
public final class HostManager implements Listener {

    private final KMCCore plugin;
    private final HostStateMachine sm = new HostStateMachine();
    private final HostContent content;
    private final HostQueue queue;
    private final Random rnd = new Random();
    private final Set<String> warnedPlaceholders = new HashSet<>();
    private final Map<String, Sound> soundCache = new HashMap<>();
    private final HostSfx sfx;
    private final HostDirector director;
    private final HostFlair flair;
    /** Pages of the bubble that came from a template with placeholders: these are never recorded as a voice line. */
    private final Set<String> dynamicPages = new HashSet<>();

    // playback
    private Speech current;
    private int lineIdx;
    private BukkitTask playTask;
    private int playGen;
    private BukkitTask finishTimeout;

    // session bookkeeping
    private String lastLeaderId;
    private int standingsCounter;
    private long lastLiveMs;
    private String lastIntroGameId;
    private final Map<UUID, Integer> loreCursor = new HashMap<>();
    private final Map<UUID, Long> clickCooldown = new HashMap<>();

    public HostManager(KMCCore plugin) {
        this.plugin = plugin;
        this.content = new HostContent(plugin);
        this.queue = new HostQueue(plugin.getConfig().getInt("host.dialogue.queue-size", 16));
        this.sfx = new HostSfx(plugin, this::sound);
        this.director = new HostDirector(plugin, this::sound, sfx);
        this.flair = new HostFlair(plugin, this, content);
        content.load();
        flair.reload();
        reportWarnings();
        applyConfig();
    }

    // ── Config ────────────────────────────────────────────────────────────────

    private boolean flag(String path, boolean def) { return plugin.getConfig().getBoolean("host." + path, def); }
    private int num(String path, int def) { return plugin.getConfig().getInt("host." + path, def); }
    private double dbl(String path, double def) { return plugin.getConfig().getDouble("host." + path, def); }
    private String str(String path, String def) { return plugin.getConfig().getString("host." + path, def); }
    private String lang() { return str("language", "nl"); }

    private void applyConfig() {
        sm.setEnabled(flag("enabled", true));
        var presenter = plugin.getPresenter();
        if (presenter != null) {
            presenter.configure(str("npc.name", "&6&lKMC Host"), flag("npc.show-name", true),
                    dbl("npc.dialogue-height", 2.6), str("npc.skin", ""));
        }
    }

    private void reportWarnings() {
        for (String w : content.warnings()) plugin.getLogger().warning("[KMC] host.yml: " + w);
    }

    /** Reloads host.yml and the {@code host:} settings. Safe at any time: it registers nothing new. */
    public void reload() {
        content.load();
        flair.reload();
        reportWarnings();
        warnedPlaceholders.clear();
        applyConfig();
    }

    public String slogan(String teamId) { return content.slogan(teamId); }

    // ── State ─────────────────────────────────────────────────────────────────

    public HostState state() { return sm.state(); }

    public boolean canSpeakAutomatically() { return mayAuto(); }

    public boolean setEnabled(boolean on) {
        boolean changed = sm.setEnabled(on);
        if (!on) { stopCurrent(); queue.clearPending(); }
        return changed;
    }

    /** A test run of one presentation part ({@code /kmchost <part>}): the hooks behave as in a session, with demo data. */
    private boolean demoActive;

    /** Whether the host may speak by himself now (for the extras). */
    /** The camera of a staged speech (stop it to take over the view). */
    public static final String CAMERA_KEY = HostDirector.ROUTE_KEY;

    boolean mayAutoNow() { return mayAuto(); }

    /** A short free remark through the normal queue. */
    void autoSayNow(String text, int seconds) { autoSay(text, seconds); }

    HostSfx sfx() { return sfx; }

    HostFlair flair() { return flair; }

    private boolean mayAuto() {
        if (demoActive) return sm.isEnabled() && flag("dialogue.enabled", true);
        if (!sm.isEnabled() || !flag("dialogue.enabled", true)) return false;
        if (sm.canSpeakAutomatically()) return true;
        return !flag("activation.require-kmcauto", true);
    }

    private AutomationManager auto() { return plugin.getAutomationManager(); }

    private int gamesPlayed() { return auto() != null ? auto().getGamesPlayedTotal() : 0; }

    // ── Lifecycle (called by the automation) ─────────────────────────────────

    /** {@code /kmcauto start}: the host becomes active — once. The opening itself follows the first stage. */
    public void onAutomationStart() {
        if (!flag("activation.start-on-kmcauto-start", true)) return;
        if (!sm.startSession()) return;           // a second callback for the same start does nothing
        stopCurrent();
        content.invalidateCaches();
        queue.reset();
        lastLeaderId = null;
        standingsCounter = 0;
        lastLiveMs = 0;
        lastIntroGameId = null;
        cancelFinishTimeout();
        flair.onSessionStart();
        takePodium();
    }

    /**
     * The host presents from the podium (beside it) for the whole session, so the opening, the team showcase,
     * the places and the awards all happen in the same spot. Without a podium it stays where it was placed.
     */
    private void takePodium() {
        var pod = plugin.getPodium();
        var presenter = plugin.getPresenter();
        if (pod == null || presenter == null || !pod.isSet() || !presenter.isPlaced()) return;
        if (!flag("podium.host-on-podium", true)) return;
        var where = pod.hostSpot();
        if (where != null) presenter.takeStage(where);
    }

    /** The team showcase starts: the host steps behind the teams, in the middle of the gold column. */
    public void onShowcaseBegin() {
        var pod = plugin.getPodium();
        var presenter = plugin.getPresenter();
        if (pod == null || presenter == null || !pod.isSet() || !presenter.isPlaced()) return;
        if (!flag("podium.host-on-podium", true)) return;
        var where = pod.showcaseHostSpot();
        if (where != null) presenter.takeStage(where);
    }

    /** The team showcase is over (or was skipped): back to the spot beside the podium. */
    public void onShowcaseEnd() {
        var presenter = plugin.getPresenter();
        if (presenter == null || !presenter.isOnStage()) return;
        if (flag("podium.host-on-podium", true)) takePodium();
        else presenter.leaveStage();
    }

    private void leavePodium() {
        var presenter = plugin.getPresenter();
        if (presenter != null && presenter.isOnStage()) presenter.leaveStage();
    }

    /** The coming stop is the natural end of the tournament: the host presents the end sequence first. */
    public void prepareFinishing() {
        if (flag("finale.enabled", true)) sm.finishOnNextStop();
    }

    /** {@code /kmcauto stop} or the end of the tournament. Pending speech is dropped; nothing comes back. */
    public void onAutomationStop() {
        if (!flag("activation.stop-on-kmcauto-end", true) && sm.state() == HostState.ACTIVE) return;
        sm.stopSession();                       // ACTIVE → IDLE, or → FINISHING after a natural end
        stopCurrent();
        queue.clearPending();
        if (sm.state() == HostState.FINISHING) armFinishTimeout();
        else { cancelFinishTimeout(); leavePodium(); }
    }

    /** The end sequence is done (or was cancelled): back to IDLE, silent until the next /kmcauto start. */
    public void onSessionEnd() {
        cancelFinishTimeout();
        flair.onSessionEnd();
        if (sm.endFinishing()) {
            stopCurrent();
            queue.reset();
        }
        leavePodium();
    }

    private void armFinishTimeout() {
        cancelFinishTimeout();
        long ticks = Math.max(30, num("finale.max-seconds", 600)) * 20L;
        final int gen = sm.generation();
        finishTimeout = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (gen == sm.generation()) onSessionEnd();
        }, ticks);
    }

    private void cancelFinishTimeout() {
        if (finishTimeout != null) { finishTimeout.cancel(); finishTimeout = null; }
    }

    /** Plugin disable: no tasks, no display. */
    public void shutdown() {
        cancelFinishTimeout();
        stopCurrent();
        queue.reset();
        leavePodium();
        if (plugin.getPresenter() != null) plugin.getPresenter().clearBubble();
    }

    // ── Hooks: presentation phases ───────────────────────────────────────────

    /** A stage of the opening presentation has actually begun. */
    public void onCeremonyStage(String phase) {
        if (!mayAuto() || !flag("intro.enabled", true)) return;
        String id = switch (phase) {
            case "opening" -> "opening";
            case "how-it-works" -> "how-it-works";
            case "team-showcase" -> flag("team-intros.enabled", true) ? "teams-start" : null;
            case "game-lineup" -> "games-lineup";
            case "official-start" -> "official-start";
            default -> null;
        };
        if (id == null) return;
        speak(id, demoActive ? demoValues(null) : HostValues.tournament(plugin, content),
                demoActive ? null : "stage:" + id, !demoActive, null, null, null);
    }

    /** The team showcase has reached {@code team}. */
    public void onTeamIntro(KMCTeam team) {
        if (!mayAuto() || !flag("team-intros.enabled", true) || team == null) return;
        Map<String, String> v = demoActive ? demoValues(null) : HostValues.tournament(plugin, content);
        HostValues.team(plugin, v, team);
        speak("team-intro", v, demoActive ? null : "team:" + team.getId(), !demoActive, null, team.getId(), null);
    }

    /** A game is about to start (pre-start countdown). */
    public void onGameIntro(KMCGame game, int countdownSeconds) {
        if (game == null) return;
        lastIntroGameId = game.getId();
        if (!mayAuto() || !flag("game-intros.enabled", true)) return;
        List<String> sections = plugin.getConfig().getStringList("host.game-intros.prestart-sections");
        if (sections.isEmpty()) sections = List.of("intro", "goal", "closing");
        if (flag("game-intros.record", true) && !sections.contains("record")) {       // the record of this game, right after the introduction
            sections = new ArrayList<>(sections);
            sections.add(Math.min(sections.size(), sections.indexOf("intro") + 1), "record");
        }
        Dialogue d = content.gameIntro(game.getId(), sections, num("game-intros.max-scoring-lines", 3));
        Map<String, String> v = HostValues.tournament(plugin, content);
        HostValues.game(v, game, content);
        var record = plugin.getStatsHub() == null ? null : plugin.getStatsHub().records.record(game.getId());
        if (record != null) {
            v.put("record_holder", record.name());
            v.put("record_points", String.valueOf(record.best()));
        }
        Speech s = build(d, v, "game-intro:" + game.getId() + ":" + gamesPlayed(), null, null, null, null, true);
        if (s == null) return;
        s = fit(s, Math.max(5, countdownSeconds) * 20L);
        flair.reveal(game);
        flair.gesture(game);
        offer(s);
        flair.remark("intro");
    }

    /** A game ended and its points are booked ({@code seq} = the points-ledger sequence). */
    public void onGameResults(String gameName, int seq) {
        if (!mayAuto() || !flag("results.enabled", true)) return;
        Map<String, String> v = HostValues.tournament(plugin, content);
        v.put("game", gameName);
        try {
            var entries = plugin.getPointsLedger().forGame(seq);
            var byTeam = PointsLedger.byTeam(entries);
            if (!byTeam.isEmpty()) {
                KMCTeam top = plugin.getTeamManager().getTeam(byTeam.keySet().iterator().next());
                if (top != null) v.put("game_winner", HostValues.colored(top));
            }
            var climb = BalanceReport.biggestClimber(
                    BalanceReport.cumulativeByTeam(plugin.getPointsLedger().games(), plugin.getPointsLedger().all()),
                    plugin.getPointsLedger().games().stream().map(g -> g.seq()).toList().indexOf(seq));
            if (climb != null) {
                KMCTeam ct = plugin.getTeamManager().getTeam(climb.teamId());
                if (ct != null) { v.put("climber", HostValues.colored(ct)); v.put("climber_places", String.valueOf(climb.places())); }
            }
            var byPlayer = PointsLedger.byPlayer(entries);
            if (!byPlayer.isEmpty()) {
                var first = byPlayer.entrySet().iterator().next();
                var data = plugin.getPlayerDataManager().get(first.getKey());
                String name = data != null ? data.getName() : Bukkit.getOfflinePlayer(first.getKey()).getName();
                if (name != null) {
                    v.put("top_player", plugin.getPlayerStyles().full(first.getKey(), name));
                    v.put("top_player_points", String.valueOf(first.getValue()));
                }
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("[KMC] Host: could not read the game results: " + t);
        }
        speak("results-game", v, "results:" + seq, true, null, null, null);
        flair.dropHand();
        flair.remark("results");
    }

    private int breakStories;

    /** The long mid-tournament break: the host tells the next chapter of the island story (break-story-1..3 in host.yml). */
    public void onBreakStory() {
        if (!mayAuto() || !flag("break-story.enabled", true)) return;
        int n = breakStories++ % 3 + 1;
        speak("break-story-" + n, HostValues.tournament(plugin, content), "break:" + breakStories, true, null, null, null);
        flair.remark("break");
    }

    /** The host made up a nickname for somebody who stood out in the game. */
    public void onNickname(UUID player, String nick) {
        if (!mayAuto()) return;
        Map<String, String> v = HostValues.tournament(plugin, content);
        v.put("player", nl.kmc.kmccore.util.PlayerNames.orShort(player));
        v.put("nickname", plugin.getLanguageManager().tr("nl", "style.nick." + nick));
        v.put("nick_why", plugin.getLanguageManager().tr("nl", "style.nick-why." + nick));
        speak("nickname", v, "nickname:" + player, true, null, null, null);
    }

    /** The leaderboard animation is over: the standings are final for this moment. */
    public void onStandings() {
        if (!mayAuto() || !flag("leaderboard-announcements.enabled", true)) return;
        var standings = plugin.getTeamManager().getTeamsSortedByPoints();
        if (standings.isEmpty() || standings.get(0).getPoints() <= 0) return;
        KMCTeam leader = standings.get(0);
        boolean newLeader = lastLeaderId != null && !leader.getId().equals(lastLeaderId);
        lastLeaderId = leader.getId();
        standingsCounter++;
        int every = Math.max(1, num("leaderboard-announcements.every-n-games", 1));
        if (!newLeader && standingsCounter % every != 0) return;
        int gap = standings.size() >= 2 ? leader.getPoints() - standings.get(1).getPoints() : Integer.MAX_VALUE;
        String id;
        if (newLeader && flag("leaderboard-announcements.announce-new-leader", true)) id = "standings-new-leader";
        else if (gap <= num("leaderboard-announcements.close-gap", 150)) id = "standings-close";
        else if (gap >= num("leaderboard-announcements.runaway-gap", 500)) id = "standings-runaway";
        else id = "standings-normal";
        speak(id, HostValues.tournament(plugin, content), "standings:" + gamesPlayed() + ":" + id, true, null, null, null);
    }

    /**
     * Just before the end of the tournament: the host looks back on three highlights (the best single performance, the team with the most game
     * wins and the biggest climb in the standings), from the points ledger. Returns how many seconds the end sequence should wait for it (0 = nothing said).
     */
    public int onRecap() {
        if (!mayAuto() || !flag("recap.enabled", true)) return 0;
        Map<String, String> v = HostValues.tournament(plugin, content);
        try {
            var ledger = plugin.getPointsLedger();
            var entries = ledger.all();
            var games = ledger.games();
            var perf = HostRecap.bestPerformance(entries);
            if (perf != null) {
                v.put("recap_player", perf.name() == null ? "?" : perf.name());
                v.put("recap_points", String.valueOf(perf.points()));
                v.put("recap_game", gameName(perf.gameId()));
            }
            var dom = HostRecap.mostGameWins(games, entries);
            if (dom != null && dom.wins() >= 2) {
                KMCTeam t = plugin.getTeamManager().getTeam(dom.teamId());
                if (t != null) { v.put("recap_team", HostValues.colored(t)); v.put("recap_wins", String.valueOf(dom.wins())); }
            }
            var climb = HostRecap.biggestClimb(games, entries);
            if (climb != null) {
                KMCTeam t = plugin.getTeamManager().getTeam(climb.teamId());
                if (t != null) {
                    v.put("recap_climber", HostValues.colored(t));
                    v.put("recap_places", String.valueOf(climb.places()));
                    v.put("recap_climb_game", gameName(climb.gameId()));
                }
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("[KMC] Host: could not work out the recap: " + t);
            return 0;
        }
        int facts = 0;
        for (String k : new String[]{"recap_player", "recap_team", "recap_climber"}) if (v.containsKey(k)) facts++;
        if (facts == 0) return 0;
        return speak("recap", v, "recap", true, null, null, null) ? 4 + facts * 5 : 0;
    }

    /** One dialogue of the closing ceremony ({@code closing-open}, {@code top-players}, {@code top-teams}). @return the seconds it takes */
    public int onClosing(String dialogue, boolean test) {
        Dialogue d = content.dialogue(dialogue);
        if (d == null) return 0;
        boolean said = test ? play(dialogue, null) : mayAuto() && flag("finale.enabled", true)
                && speak(dialogue, HostValues.tournament(plugin, content), dialogue, true, null, null, null);
        if (!said) return 0;
        Speech s = build(d, HostValues.tournament(plugin, content), null, null, null, null, null, false);
        return s == null ? 0 : (int) (SceneMath.totalTicks(s.lines) / 20);
    }

    private String gameName(String id) {
        var g = id == null ? null : plugin.getGameManager().getGame(id);
        return g != null ? HostText.strip(g.getDisplayName()) : String.valueOf(id);
    }

    /** The podium reveals 3rd or 2nd place. */
    public void onPlaceReveal(KMCTeam team, int place) {
        if (!mayAuto() || !flag("finale.enabled", true) || team == null) return;
        Map<String, String> v = HostValues.tournament(plugin, content);
        v.put("place", String.valueOf(place));
        v.put("place_team", HostValues.colored(team));
        v.put("place_points", String.valueOf(team.getPoints()));
        speak(place == 3 ? "finale-third" : "finale-second", v, "finale:place:" + place, true, null, null, null);
    }

    public void onChampions(KMCTeam team) {
        if (!mayAuto() || !flag("finale.enabled", true) || team == null) return;
        Map<String, String> v = HostValues.tournament(plugin, content);
        v.put("place", "1");
        v.put("place_team", HostValues.colored(team));
        v.put("place_points", String.valueOf(team.getPoints()));
        v.put("winner", HostValues.colored(team));
        speak("finale-champion", v, "finale:champion", true, null, null, null);
    }

    public void onAwards() {
        if (!mayAuto() || !flag("finale.enabled", true)) return;
        speak("finale-awards", HostValues.tournament(plugin, content), "finale:awards", true, null, null, null);
    }

    // ── Ceremony scripts ──────────────────────────────────────────────────────

    /**
     * One part of a scripted ceremony: a dialogue of host.yml with its own placeholder values, and what the
     * ceremony does at the moment its first line appears (reveal a place, fire the fireworks, …).
     */
    public record Part(String dialogue, Map<String, String> values, Runnable onStart) { }

    /**
     * Presents a whole ceremony as ONE staged speech: the parts are played after each other with the host's
     * camera work running through all of it, and every part's {@code onStart} fires exactly when its first line
     * appears, so the ceremony and the host stay in step.
     *
     * @param key      identifies the script ({@link #cancelScript})
     * @param noCamera players the camera leaves alone (those standing on the podium)
     * @param manual   an admin test: plays outside a session, like the real thing
     * @param done     runs once when the script has ended (finished, skipped or stopped), after unplayed
     *                 {@code onStart}s of parts without lines
     * @return the length in ticks, or -1 when the host cannot present it (switched off, not placed, not
     *         allowed now, nothing to say): then nothing is queued and {@code done} is NOT called
     */
    public int playScript(String key, List<Part> parts, Set<UUID> noCamera, boolean manual, Runnable done) {
        if (!sm.isEnabled() || parts == null || parts.isEmpty()) return -1;
        if (!manual && (!mayAuto() || !flag("finale.enabled", true))) return -1;
        var presenter = plugin.getPresenter();
        if (presenter == null || !presenter.isPlaced()) return -1;

        List<SpeechLine> all = new ArrayList<>();
        Map<Integer, List<Runnable>> starts = new HashMap<>();
        List<Runnable> carry = new ArrayList<>();
        for (Part part : parts) {
            Dialogue d = content.dialogue(part.dialogue());
            if (d == null) plugin.getLogger().warning("[KMC] Host: no dialogue '" + part.dialogue() + "' in host.yml");
            Speech built = d == null ? null : build(d, withTournament(part.values()), null, null, null, Audience.ALL, HostDialogues.CRITICAL, false);
            if (part.onStart() != null) carry.add(part.onStart());
            if (built == null) continue;                          // nothing to say: its action joins the next part
            starts.computeIfAbsent(all.size(), k -> new ArrayList<>()).addAll(carry);
            carry.clear();
            all.addAll(built.lines);
        }
        if (all.isEmpty()) return -1;
        final List<Runnable> tail = new ArrayList<>(carry);

        Speech script = new Speech(key, manual ? "manual-script" : "script:" + key, all,
                HostDialogues.CRITICAL, Audience.ALL, null, null, true, 0, 600_000L, false);
        script.staged = true;
        script.noCamera = noCamera == null ? Set.of() : Set.copyOf(noCamera);
        script.onLine = idx -> {
            List<Runnable> rs = starts.remove(idx);
            if (rs == null) return;
            for (Runnable r : rs) {
                try { r.run(); }
                catch (Throwable t) { plugin.getLogger().warning("[KMC] Host: ceremony step failed: " + t); }
            }
        };
        script.onDone = () -> {
            // an ended speech may leave parts that never started (skipped): only the empty-part actions of the
            // tail belong to the ceremony's end
            for (Runnable r : tail) {
                try { r.run(); } catch (Throwable ignored) { }
            }
            if (done != null) done.run();
        };
        if (!offer(script)) return -1;
        return (int) Math.min(Integer.MAX_VALUE, SceneMath.totalTicks(all));
    }

    /** The part's own values on top of the tournament's (name, team count, …). */
    private Map<String, String> withTournament(Map<String, String> own) {
        Map<String, String> v = HostValues.tournament(plugin, content);
        if (own != null) v.putAll(own);
        return v;
    }

    /** Stops the ceremony script {@code key} — playing or still waiting — without calling its callbacks twice. */
    public void cancelScript(String key) {
        if (key == null) return;
        queue.removeKey(key);
        if (current != null && key.equals(current.key)) {
            stopCurrent();
            Bukkit.getScheduler().runTask(plugin, this::pump);
        }
    }

    /** A game trailer for everybody (or one admin); returns its length in ticks, 0 when there was nothing to show. */
    public int trailer(String gameId, Player only) {
        return flair.trailer(gameId, only == null ? null : p -> p.getUniqueId().equals(only.getUniqueId()));
    }

    /** The reveal of a game for everybody (a test of what comes before the introduction). */
    public boolean reveal(String gameId) {
        KMCGame g = plugin.getGameManager().getGame(gameId);
        if (g == null) return false;
        flair.reveal(g);
        return true;
    }

    public String personalityName() { return flair.personality() == null ? "-" : flair.personality().id(); }

    public boolean setPersonality(String id) { return flair.setPersonality(id); }

    public List<String> personalityIds() { return flair.personalityIds(); }

    public int voiceCount() { flair.scanVoices(); return flair.voiceCount(); }

    /** A line from the co-host (a test). */
    public boolean coHostSay(String text) { flair.forceCoHost(text); return true; }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(io.papermc.paper.event.player.AsyncChatEvent e) {
        final Player p = e.getPlayer();
        final String msg = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(e.message());
        Bukkit.getScheduler().runTask(plugin, () -> {
            try { flair.onChat(p, msg); } catch (Throwable t) { plugin.getLogger().warning("[KMC] Host chat reaction failed: " + t); }
        });
    }

    /**
     * Says a dialogue of host.yml from where he stands or walks: only the bubble, no camera, and he is not moved. What he was saying and what
     * still waited is dropped. {@code done} runs once when he has finished, or at once when he can not speak.
     */
    public void narrate(String id, Map<String, String> more, Runnable done) {
        skipAll();
        Dialogue d = mayAuto() ? content.dialogue(id) : null;
        Map<String, String> v = demoActive ? demoValues(null) : HostValues.tournament(plugin, content);
        v.putAll(more);
        Speech s = d == null ? null : build(d, v, null, null, null, Audience.ALL, HostDialogues.CRITICAL, false);
        if (s == null) { done.run(); return; }
        s.staged = false;
        s.focus = false;
        s.cutscene = null;
        s.onDone = done;
        if (!offer(s)) done.run();
    }

    /** After the opening on the island: back on the stage of the real lobby, when he presents there. */
    public void backToWork() { if (demoActive || sm.state() == HostState.ACTIVE) takePodium(); }

    /** Short free text from older call sites ({@code presenter.*} language keys). */
    public void autoSay(String legacyText, int seconds) {
        if (!mayAuto() || legacyText == null || legacyText.isBlank()) return;
        offer(single(legacyText, seconds, "auto:" + Math.abs(legacyText.hashCode()), Audience.ALL, null, null,
                HostDialogues.NORMAL));
    }

    // ── Live announcements ───────────────────────────────────────────────────

    private boolean liveAllowed(String type) {
        if (!mayAuto() || !flag("live-announcements.enabled", true)) return false;
        if (!plugin.getConfig().getBoolean("host.live-announcements.types." + type, !type.equals("checkpoint"))) return false;
        var a = auto();
        if (a == null || a.getState() != AutomationManager.State.GAME_ACTIVE) return false;   // not paused, not between games
        if (plugin.getGameManager().getActiveGame() == null) return false;
        long now = System.currentTimeMillis();
        return now - lastLiveMs >= num("live-announcements.global-cooldown-seconds", 8) * 1000L;
    }

    private void live(String dialogueId, String type, Player player, String gameId) {
        if (!liveAllowed(type)) return;
        Map<String, String> v = new HashMap<>();
        HostValues.player(plugin, v, player, null);
        KMCGame g = gameId != null ? plugin.getGameManager().getGame(gameId) : plugin.getGameManager().getActiveGame();
        if (g != null) HostValues.game(v, g, content);
        String teamId = null;
        if (player != null) {
            KMCTeam t = plugin.getTeamManager().getTeamByPlayer(player.getUniqueId());
            if (t != null) teamId = t.getId();
        }
        if (speak(dialogueId, v, null, false, null, teamId, null)) lastLiveMs = System.currentTimeMillis();
    }

    /** The ledger sequence of the game that is running: the key that makes "first" mean first in THIS game. */
    private int currentGameSeq() {
        try { return plugin.getPointsLedger().lastGameSeq(); } catch (Throwable t) { return -1; }
    }

    private int firstBloodSeq = -1, firstGoalSeq = -1;

    /** The first kill of a game: "first blood" (once per game, through the normal live-announcement rules). */
    public void onFirstBlood(Player killer, String gameId) {
        int seq = currentGameSeq();
        if (seq < 0 || firstBloodSeq == seq) return;
        firstBloodSeq = seq;
        try { live("live-first-blood", "first-blood", killer, gameId); }
        catch (Throwable t) { plugin.getLogger().warning("[KMC] Host first blood failed: " + t); }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onObjective(GameObjectiveEvent e) {
        try {
            switch (e.getType()) {
                case GOAL_SCORED -> {
                    int seq = currentGameSeq();
                    boolean first = seq >= 0 && firstGoalSeq != seq;
                    if (first) firstGoalSeq = seq;
                    live(first ? "live-first-goal" : "live-goal", first ? "first-goal" : "goal", e.getPlayer(), e.getGameId());
                }
                case PUZZLE_SOLVED -> live("live-puzzle", "puzzle", e.getPlayer(), e.getGameId());
                case ORDER_COMPLETED -> live("live-order", "order", e.getPlayer(), e.getGameId());
                case BOSS_KILLED -> live("live-boss", "boss", e.getPlayer(), e.getGameId());
                case CHECKPOINT_HIT -> live("live-checkpoint", "checkpoint", e.getPlayer(), e.getGameId());
                case LAST_STANDING -> live("live-last-standing", "last-standing", e.getPlayer(), e.getGameId());
                default -> { }
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("[KMC] Host live announcement failed: " + t);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClutch(ClutchMomentEvent e) {
        try { live("live-clutch", "clutch", e.getPlayer(), e.getGameId()); }
        catch (Throwable t) { plugin.getLogger().warning("[KMC] Host live announcement failed: " + t); }
    }

    // ── Speaking ──────────────────────────────────────────────────────────────

    /**
     * Builds and queues the dialogue {@code id}.
     *
     * @param key  de-duplication key (null = none)
     * @param once the key may only be spoken once per session
     * @return true when the speech was queued
     */
    private boolean speak(String id, Map<String, String> values, String key, boolean once, UUID target,
                          String teamId, Audience audience) {
        Dialogue d = content.dialogue(id);
        if (d == null) {
            plugin.getLogger().warning("[KMC] Host: no dialogue '" + id + "' in host.yml");
            return false;
        }
        if (d.onlyOnStart() && gamesPlayed() > 0 && sm.state() == HostState.ACTIVE) return false;
        Speech s = build(d, values, key, target, teamId, audience, null, once);
        if (s == null) return false;
        return offer(s);
    }

    private boolean offer(Speech s) {
        if (s == null) return false;
        var r = queue.offer(s, System.currentTimeMillis(), current != null ? current.key : "");
        if (r != HostQueue.Offer.QUEUED) return false;
        pump();
        return true;
    }

    /** Fills a dialogue's placeholders and turns it into short pages. Null when no line is left to say. */
    private Speech build(Dialogue d, Map<String, String> values, String key, UUID target, String teamId,
                         Audience audience, Integer priority, boolean once) {
        List<HostDialogues.Line> src = d.lines();
        if (src.isEmpty() && !d.variants().isEmpty()) src = List.of(d.variants().get(rnd.nextInt(d.variants().size())));
        int maxChars = Math.max(10, num("dialogue.max-chars-per-line", 26));
        int maxLines = Math.max(1, num("dialogue.max-lines", 3));
        int delayDef = (int) Math.round(dbl("dialogue.default-delay", 0.5) * 20);
        int minHold = (int) Math.round(dbl("dialogue.default-duration", 3.0) * 20);
        int maxHold = (int) Math.round(dbl("dialogue.max-duration", 9.0) * 20);
        double perChar = dbl("dialogue.ticks-per-char", 2.0);

        List<SpeechLine> out = new ArrayList<>();
        for (HostDialogues.Line line : src) {
            boolean missing = false;
            for (String r : line.requires()) {
                String val = values.get(r);
                if (val == null || val.isBlank()) { missing = true; break; }
            }
            if (missing) continue;
            var ex = HostText.expand(line.text(lang()), values, HostDialogues.KNOWN);
            for (String u : ex.unknown()) {
                if (warnedPlaceholders.add(d.id() + "|" + u))
                    plugin.getLogger().warning("[KMC] Host: dialogue '" + d.id() + "' uses unknown placeholder {" + u + "}");
            }
            if (!ex.empty().isEmpty()) continue;        // a value that does not exist yet: do not invent it
            String text = ex.text().trim();
            if (text.isBlank()) continue;
            boolean dynamicLine = line.text(lang()).contains("{");
            HostDialogues.Stage stage = expandStage(line.stage(), values);
            List<String> pages = HostText.paginate(text, maxChars, maxLines);
            List<String> english = HostText.same(pages.size(), HostText.paginate(HostText.expand(line.english(lang()), inEnglish(values), HostDialogues.KNOWN).text().trim(), maxChars, maxLines));
            for (int i = 0; i < pages.size(); i++) {
                String page = pages.get(i);
                if (dynamicLine) { if (dynamicPages.size() > 600) dynamicPages.clear(); dynamicPages.add(page); }
                int delay = i > 0 ? 0 : (line.delayTicks() >= 0 ? line.delayTicks() : delayDef);
                int hold = line.holdTicks() >= 0 ? line.holdTicks()
                        : (int) Math.max(minHold, Math.min(maxHold, Math.max(HostText.visibleLength(page), HostText.visibleLength(english.get(i))) * perChar));
                out.add(new SpeechLine(page, english.get(i), delay, hold, i == 0 ? line.sound() : null,
                        i == 0 ? stage : HostDialogues.Stage.continuation(stage.tension())));
            }
        }
        if (out.isEmpty()) return null;
        int cooldown = d.cooldownSeconds() > 0 ? d.cooldownSeconds() : num("cooldowns.default", 0);
        Speech built = new Speech(key, d.id(), out, priority != null ? priority : d.priority(),
                audience != null ? audience : d.audience(), target, teamId, d.skippable(), cooldown,
                d.maxWaitSeconds() * 1000L, once);
        built.cutscene = d.cutscene();
        built.focus = d.focus();
        built.staged = d.staged();
        return built;
    }

    /** The values that are texts themselves (the goal of a game, a number in words) in English too. */
    private static Map<String, String> inEnglish(Map<String, String> values) {
        Map<String, String> out = new java.util.HashMap<>(values);
        nl.kmc.kmccore.lang.Texts.inEnglish(() -> out.replaceAll((k, v) -> v == null || v.isEmpty() ? v : nl.kmc.kmccore.lang.Texts.known(v)));
        return out;
    }

    /** The title and subtitle of a staged line may use placeholders too; one without a value stays out. */
    private HostDialogues.Stage expandStage(HostDialogues.Stage st, Map<String, String> values) {
        if (st.title().isEmpty() && st.subtitle().isEmpty()) return st;
        return new HostDialogues.Stage(st.shot(), st.walk(), st.act(), st.fx(),
                expandPlain(st.title(), values), expandPlain(st.subtitle(), values), st.tension());
    }

    private String expandPlain(String s, Map<String, String> values) {
        if (s == null || s.isBlank()) return "";
        var ex = HostText.expand(s, values, HostDialogues.KNOWN);
        return ex.empty().isEmpty() ? ex.text().trim() : "";
    }

    private Speech single(String text, int seconds, String key, Audience audience, UUID target, String teamId, int priority) {
        int maxChars = Math.max(10, num("dialogue.max-chars-per-line", 26));
        int maxLines = Math.max(1, num("dialogue.max-lines", 3));
        List<SpeechLine> lines = new ArrayList<>();
        List<String> pages = HostText.paginate(text, maxChars, maxLines);
        int hold = Math.max(40, seconds * 20 / Math.max(1, pages.size()));
        for (int i = 0; i < pages.size(); i++) lines.add(new SpeechLine(pages.get(i), i == 0 ? 0 : 5, hold, null));
        return new Speech(key, "free", lines, priority, audience, target, teamId, true, 0, 20_000L, false);
    }

    /** Trims a speech from the end (keeping its last line) until it fits the time that is available. */
    private Speech fit(Speech s, long budgetTicks) {
        List<SpeechLine> lines = HostFit.trim(s.lines, budgetTicks);        // whole sentences only, closing kept
        Speech fitted = new Speech(s.key, s.dialogueId, lines, s.priority, s.audience, s.target, s.teamId, s.skippable,
                s.cooldownSeconds, s.maxWaitMs, s.once);
        return fitted.withMetaOf(s);
    }

    // ── Playback ──────────────────────────────────────────────────────────────

    private void pump() {
        long now = System.currentTimeMillis();
        if (current != null) {
            // an important announcement may interrupt a plainer one; the interrupted one is gone
            if (current.skippable && queue.topPriority(now) > current.priority) stopCurrent();
            else return;
        }
        Speech next = queue.poll(now);
        if (next == null) return;
        queue.markPlayed(next, now);
        current = next;
        lineIdx = 0;
        playGen++;
        begin(next);
    }

    // ── Cutscenes ─────────────────────────────────────────────────────────────

    private static final String FOCUS_KEY = "host-focus";
    private boolean focusRunning;
    private String cutsceneRunning;

    /** Camera work never takes players away from a running game or over another cinematic. */
    private boolean cutscenesAllowed() {
        if (!flag("cutscenes.enabled", true)) return false;
        var presenter = plugin.getPresenter();
        if (presenter == null || !presenter.isPlaced()) return false;
        var a = auto();
        if (!arenaSceneActive && a != null && (a.getState() == AutomationManager.State.GAME_ACTIVE
                || a.getState() == AutomationManager.State.PAUSED)) return false;
        var cm = plugin.getCinematicManager();
        if (cm == null) return false;
        for (Player p : Bukkit.getOnlinePlayers()) if (cm.isInCinematic(p.getUniqueId())) return false;
        return true;
    }

    /**
     * Starts a speech: first its recorded cutscene (when set and it exists), then the lines; a focus or a
     * staged scene (walking host, camera shots) runs along with the lines.
     */
    private void begin(Speech s) {
        boolean camera = (s.cutscene != null || s.focus || s.staged) && cutscenesAllowed();
        if (camera) {
            var cm = plugin.getCinematicManager();
            if (s.cutscene != null && cm.routeExists(s.cutscene)) {
                final int gen = playGen;
                cutsceneRunning = s.cutscene;
                cm.playRouteForAll(s.cutscene, () -> {
                    cutsceneRunning = null;
                    if (gen != playGen || current != s) return;
                    visuals(s, cutscenesAllowed());
                    step();
                });
                return;
            }
        }
        visuals(s, camera);
        step();
    }

    /** What accompanies the lines: the staged scene (host action + camera) or just a focus push-in. */
    private void visuals(Speech s, boolean camera) {
        if (s.staged) {
            if (director.start(s, camera, viewers(s))) return;
        }
        if (camera && s.focus) startFocus(s);
    }

    /** A short push-in on the host, as long as the speech lasts (capped), generated on the spot. */
    private void startFocus(Speech s) {
        var presenter = plugin.getPresenter();
        var cm = plugin.getCinematicManager();
        Location spot = presenter.getSpot();
        if (spot == null || spot.getWorld() == null || cm == null) return;
        long total = 0;
        for (SpeechLine l : s.lines) total += l.delayTicks() + l.holdTicks();
        int cap = Math.max(3, num("cutscenes.max-focus-seconds", 30)) * 20;
        int ticks = (int) Math.max(60, Math.min(cap, total));
        double dist = Math.max(3.0, dbl("cutscenes.distance", 7.0));
        double height = dbl("cutscenes.height", 2.2);
        org.bukkit.util.Vector dir = spot.getDirection().setY(0);
        if (dir.lengthSquared() < 1.0E-4) dir = new org.bukkit.util.Vector(0, 0, 1); else dir.normalize();
        Location head = spot.clone().add(0, 1.7, 0);
        Location far = spot.clone().add(dir.clone().multiply(dist)).add(0, height + 0.6, 0);
        Location near = spot.clone().add(dir.clone().multiply(dist * 0.55)).add(0, height, 0);
        far.setDirection(head.toVector().subtract(far.toVector()));
        near.setDirection(head.toVector().subtract(near.toVector()));
        CameraRoute route = new CameraRoute(FOCUS_KEY, "Host focus");
        route.addWaypoint(new CameraWaypoint(far, Math.max(1, ticks * 6 / 10), InterpolationType.SMOOTH, "", "", ""));
        route.addWaypoint(new CameraWaypoint(near, Math.max(1, ticks * 4 / 10), InterpolationType.SMOOTH, "", "", ""));
        route.addWaypoint(new CameraWaypoint(near, 10, InterpolationType.SMOOTH, "", "", ""));
        List<Player> viewers = new ArrayList<>();
        Predicate<Player> filter = viewers(s);
        for (Player p : Bukkit.getOnlinePlayers()) if (filter == null || filter.test(p)) viewers.add(p);
        if (viewers.isEmpty()) return;
        focusRunning = true;
        cm.playRouteInstance(FOCUS_KEY, route, viewers, false, () -> focusRunning = false);
    }

    /** Ends any camera work this speech started (the camera never outlives the speech). */
    private void stopCutscenes() {
        director.stop();
        var cm = plugin.getCinematicManager();
        if (cm == null) return;
        if (focusRunning) { focusRunning = false; cm.stopRoute(FOCUS_KEY); }
        if (cutsceneRunning != null) { String r = cutsceneRunning; cutsceneRunning = null; cm.stopRoute(r); }
    }


    private void step() {
        if (current == null) return;
        if (lineIdx >= current.lines.size()) { finishCurrent(); return; }
        final int gen = playGen;
        final int smGen = sm.generation();
        final Speech speech = current;
        final SpeechLine line = current.lines.get(lineIdx);
        final int idx = lineIdx;
        playTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (gen != playGen || speech != current) return;
            if (smGen != sm.generation() && !manual(speech)) { stopCurrent(); return; }
            try { present(speech, line); }
            catch (Throwable t) { plugin.getLogger().warning("[KMC] Host could not show a line: " + t); }
            if (speech.onLine != null) {
                try { speech.onLine.accept(idx); }
                catch (Throwable t) { plugin.getLogger().warning("[KMC] Host: line callback failed: " + t); }
            }
            playTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (gen != playGen || speech != current) return;
                plugin.getPresenter().clearBubble();
                lineIdx++;
                step();
            }, Math.max(10, line.holdTicks()));
        }, Math.max(0, line.delayTicks()));
    }

    /** Manual speeches (admin commands, interaction) do not depend on the session. */
    private boolean manual(Speech s) { return s.dialogueId.startsWith("manual") || s.audience == Audience.PLAYER; }

    private void finishCurrent() {
        Speech done = current;
        current = null;
        stopCutscenes();
        plugin.getPresenter().clearBubble();
        fireDone(done);
        Bukkit.getScheduler().runTask(plugin, this::pump);
    }

    /** Tells whoever waits for a speech that it has ended — once, however it ended. */
    private void fireDone(Speech s) {
        if (s == null || s.onDone == null) return;
        Runnable r = s.onDone;
        s.onDone = null;
        try { r.run(); }
        catch (Throwable t) { plugin.getLogger().warning("[KMC] Host: end-of-speech callback failed: " + t); }
    }

    /** Stops what is being said now and takes the bubble away (an interrupted speech does not return). */
    private void stopCurrent() {
        playGen++;
        if (playTask != null) { playTask.cancel(); playTask = null; }
        Speech done = current;
        current = null;
        stopCutscenes();
        if (plugin.getPresenter() != null) plugin.getPresenter().clearBubble();
        fireDone(done);
    }

    /** Skips the speech that is playing now. */
    public boolean skip() {
        if (current == null) return false;
        stopCurrent();
        Bukkit.getScheduler().runTask(plugin, this::pump);
        return true;
    }

    /** Skips what is being said and everything that waits (an admin skipping the opening presentation). */
    public void skipAll() {
        queue.clearPending();
        if (current != null) stopCurrent();
    }

    // ── The host in the arena (the start of a game) ──────────────────────────

    private boolean arenaSceneActive;
    private String arenaSceneKey;

    /** Where the host stands for this game: the spot set with /kmchost stage, else a free place near the arena centre. */
    private Location arenaStageFor(String gameId, Location center, java.util.Collection<? extends Player> players) {
        var presenter = plugin.getPresenter();
        Location set = presenter.getGameStage(gameId);
        if (set != null && set.getWorld() != null) return set;

        org.bukkit.World w = center != null && center.getWorld() != null ? center.getWorld() : null;
        if (w == null) for (Player p : players) { w = p.getWorld(); break; }
        if (w == null) return null;
        double sx = 0, sy = 0, sz = 0;
        int n = 0;
        for (Player p : players) {
            if (p.getWorld() != w) continue;
            sx += p.getLocation().getX(); sy += p.getLocation().getY(); sz += p.getLocation().getZ();
            n++;
        }
        double lookX = n > 0 ? sx / n : center.getX(), lookZ = n > 0 ? sz / n : center.getZ();
        double floorY = n > 0 ? sy / n : center.getY();
        List<double[]> centres = new ArrayList<>();
        if (center != null && center.getWorld() == w) centres.add(new double[]{center.getX(), center.getZ()});
        if (n > 0) centres.add(new double[]{lookX, lookZ});
        final org.bukkit.World world = w;
        HostStageSpot.Terrain terrain = new HostStageSpot.Terrain() {
            @Override public boolean solid(int x, int y, int z) { return world.getBlockAt(x, y, z).getType().isSolid(); }
            @Override public boolean passable(int x, int y, int z) {
                var b = world.getBlockAt(x, y, z);
                return b.isPassable() && !b.isLiquid();
            }
        };
        var spot = HostStageSpot.find(terrain, centres, lookX, lookZ, floorY);
        return spot == null ? null : new Location(w, spot.x(), spot.y(), spot.z(), spot.yaw(), 0f);
    }

    /**
     * The start of a game: the host appears in the arena, the camera goes to him and he presents the game
     * (description, lore, goal, rules, controls, warnings) with the staged host scene of {@code host.arena-scene}.
     * He disappears again at the end and {@code done} runs — finished, skipped or stopped.
     *
     * @param center  the middle of the arena (null = where the players stand)
     * @param players the players who are in the arena and watch
     * @return true when the scene was started (then {@code done} is called exactly once, unless
     *         {@link #cancelArenaScene}); false when there is no scene (host off, no host placed, no session, no free
     *         place, nothing to say): then {@code done} is NOT called and the game simply goes on
     */
    public boolean presentInArena(String gameId, Location center, java.util.Collection<? extends Player> players, Runnable done) {
        return presentInArena(gameId, center, players, done, null);
    }

    /** {@code previewFor} != null: an admin test ({@code /kmchost arena}), no session needed and only that admin sees it. */
    public boolean presentInArena(String gameId, Location center, java.util.Collection<? extends Player> players, Runnable done,
                                  Player previewFor) {
        if (gameId == null || !sm.isEnabled() || !flag("arena-scene.enabled", true)) return false;
        if (plugin.getConfig().getStringList("host.arena-scene.disabled-games").contains(gameId)) return false;
        final boolean inSession = mayAuto();
        if (previewFor == null && !inSession && !flag("arena-scene.outside-session", true)) return false;
        var presenter = plugin.getPresenter();
        if (presenter == null || !presenter.isPlaced() || arenaSceneActive) return false;
        KMCGame g = plugin.getGameManager().getGame(gameId);
        if (g == null) return false;

        Location spot = arenaStageFor(gameId, center, players);
        if (spot == null) {
            plugin.getLogger().info("[KMC] Host: no free place in the arena of " + gameId + " for the host scene (set one with /kmchost stage)");
            return false;
        }
        List<String> sections = plugin.getConfig().getStringList("host.arena-scene.sections");
        if (sections.isEmpty()) sections = List.of("intro", "lore", "goal", "rules", "controls", "warnings", "closing");
        Dialogue d = content.gameIntro(gameId, sections, num("game-intros.max-scoring-lines", 3));
        Map<String, String> v = HostValues.tournament(plugin, content);
        HostValues.game(v, g, content);
        if (previewFor != null) HostValues.player(plugin, v, previewFor, null);
        final String key = "arena-scene:" + gameId;
        Speech s = build(d, v, key, previewFor != null ? previewFor.getUniqueId() : null, null,
                previewFor != null ? Audience.PLAYER : Audience.ALL, HostDialogues.CRITICAL, false);
        if (s == null) return false;
        s = fit(s, Math.max(10, num("arena-scene.max-seconds", 40)) * 20L);
        s.staged = true;
        if (previewFor == null) {                       // the camera leaves everybody alone who is not in this game
            Set<UUID> inGame = new HashSet<>();
            for (Player p : players) inGame.add(p.getUniqueId());
            Set<UUID> others = new HashSet<>();
            for (Player p : Bukkit.getOnlinePlayers()) if (!inGame.contains(p.getUniqueId())) others.add(p.getUniqueId());
            s.noCamera = others;
        }

        arenaSceneActive = true;
        arenaSceneKey = key;
        presenter.takeStage(spot);
        arenaPoof(spot);
        s.onDone = () -> {
            if (!key.equals(arenaSceneKey)) return;
            arenaSceneActive = false;
            arenaSceneKey = null;
            arenaPoof(spot);
            restoreSpot();
            if (done != null) {
                try { done.run(); }
                catch (Throwable t) { plugin.getLogger().warning("[KMC] Host: arena scene callback failed: " + t); }
            }
        };
        // outside a KMCAuto session (/kmctest and a hand start) it plays like an admin test: it does not depend on the session
        boolean queued = (inSession || previewFor != null) ? offer(s) : offerManual(s);
        if (!queued) {
            arenaSceneActive = false;
            arenaSceneKey = null;
            restoreSpot();
            return false;
        }
        return true;
    }

    /** The game was stopped during its host scene: the host goes back, nothing else is called. */
    public void cancelArenaScene(String gameId) {
        if (gameId == null) return;
        final String key = "arena-scene:" + gameId;
        queue.removeKey(key);
        if (!key.equals(arenaSceneKey)) return;
        if (current != null && key.equals(current.key)) {
            current.onDone = null;                      // no callback: the game that wanted it is already gone
            stopCurrent();
            Bukkit.getScheduler().runTask(plugin, this::pump);
        }
        arenaSceneActive = false;
        arenaSceneKey = null;
        restoreSpot();
    }

    /** Back to where the host stood before the arena: the podium during a session, else the spot that was placed. */
    private void restoreSpot() {
        var presenter = plugin.getPresenter();
        if (presenter == null) return;
        presenter.leaveStage();
        if (flag("podium.host-on-podium", true)) takePodium();
    }

    private void arenaPoof(Location at) {
        if (at == null || at.getWorld() == null) return;
        at.getWorld().spawnParticle(org.bukkit.Particle.CLOUD, at.clone().add(0, 1, 0), 30, 0.4, 0.8, 0.4, 0.05);
        at.getWorld().playSound(at, org.bukkit.Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.2f);
    }

    // ── The KMC lore (the start of the tournament) ───────────────────────────

    /**
     * The tournament begins: the host tells the KMC lore, staged with a walking host and camera work
     * ({@code kmc-lore} in host.yml). {@code done} runs when the story is over — finished, skipped or
     * stopped. Nothing else is said before it.
     *
     * @return the length of the story in ticks, or -1 when there is none (no host placed, switched off, no
     *         such dialogue): then {@code done} is NOT called and the caller simply goes on.
     */
    public int playLoreIntro(Runnable done) {
        if (!mayAuto() || !flag("lore-intro.enabled", true)) return -1;
        var presenter = plugin.getPresenter();
        if (presenter == null || !presenter.isPlaced()) return -1;
        Dialogue d = content.dialogue(str("lore-intro.dialogue", "kmc-lore"));
        if (d == null) return -1;
        Speech s = build(d, HostValues.tournament(plugin, content), "lore-intro", null, null, Audience.ALL,
                HostDialogues.CRITICAL, true);
        if (s == null) return -1;
        s.onDone = done;
        s.staged = true;
        if (!offer(s)) return -1;
        return (int) Math.min(Integer.MAX_VALUE, SceneMath.totalTicks(s.lines));
    }

    /**
     * Calls {@code done} as soon as the host has nothing left to say (nothing playing and nothing waiting),
     * at the latest after {@code maxSeconds}. The countdown to the vote waits for this, so it never runs while
     * the host is still talking. Dropped silently when the session ends meanwhile.
     */
    public void whenQuiet(int maxSeconds, Runnable done) {
        final int smGen = sm.generation();
        final long deadline = System.currentTimeMillis() + Math.max(1, maxSeconds) * 1000L;
        new org.bukkit.scheduler.BukkitRunnable() {
            @Override public void run() {
                if (smGen != sm.generation()) { cancel(); return; }
                boolean quiet = !mayAuto() || (current == null && queue.size() == 0);
                if (!quiet && System.currentTimeMillis() < deadline) return;
                cancel();
                done.run();
            }
        }.runTaskTimer(plugin, 5L, 10L);
    }

    public boolean isSpeaking() { return current != null; }

    public int queued() { return queue.size(); }

    private Predicate<Player> viewers(Speech s) {
        return switch (s.audience) {
            case ALL -> null;
            case TEAM -> p -> {
                if (s.teamId == null) return true;
                KMCTeam t = plugin.getTeamManager().getTeamByPlayer(p.getUniqueId());
                return t != null && t.getId().equals(s.teamId);
            };
            case SPECTATORS -> p -> {
                try { return plugin.getSpectatorManager().isSpectating(p); } catch (Throwable t) { return false; }
            };
            case PLAYER -> p -> p.getUniqueId().equals(s.target);
            case ADMINS -> p -> p.hasPermission("kmc.host.admin");
        };
    }

    private void present(Speech s, SpeechLine l) {
        var presenter = plugin.getPresenter();
        Predicate<Player> viewers = viewers(s);
        if (flag("dialogue.show-above-head", true)) presenter.showBubble(new nl.kmc.kmccore.lang.Texts.Both<>(l.text(), l.english()), viewers);
        flair.voice(l.text(), dynamicPages.contains(l.text()), viewers);
        if (flag("npc.look-at-players", true)) presenter.lookAtNearest(40);
        Location spot = presenter.getSpot();

        // the NPC stands somewhere the viewer cannot see: tell them in the action bar instead
        var autoMgr = auto();
        boolean inGame = autoMgr != null && autoMgr.getState() == AutomationManager.State.GAME_ACTIVE
                && s.dialogueId.startsWith("live-");     // only live remarks: the start flow uses the action bar itself
        String remote = inGame ? str("dialogue.remote-mirror", "ACTIONBAR").toUpperCase() : "NONE";   // lobby: the chat and the bubble are enough
        boolean chat = flag("dialogue.chat-mirror", false);
        double range = dbl("dialogue.visible-range", 48.0);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (viewers != null && !viewers.test(p)) continue;
            String plain = (nl.kmc.kmccore.lang.Texts.english(p) ? l.english() : l.text()).replace('\n', ' ');
            boolean sees = spot != null && p.getWorld().equals(spot.getWorld())
                    && p.getLocation().distanceSquared(spot) <= range * range;
            if (chat) p.sendMessage(HostText.color(str("npc.name", "&6&lKMC Host")) + " §8» §f" + plain);
            // A game keeps writing to the action bar itself, so a remark there is overwritten at once: a live remark
            // always also goes to the chat of everybody who cannot see the host.
            if (!sees && remote.equals("ACTIONBAR")) {
                p.sendActionBar(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
                        .legacySection().deserialize("§6🎙 §f" + plain));
                if (!chat) p.sendMessage(HostText.color(str("npc.name", "&6&lKMC Host")) + " §8» §f" + plain);
            } else if (!sees && remote.equals("CHAT") && !chat)
                p.sendMessage(HostText.color(str("npc.name", "&6&lKMC Host")) + " §8» §f" + plain);
        }

        // A sound the line asks for (a cue or a Minecraft sound) is played to everybody at his own place, wherever the host stands
        // and even without a placed host; only the little talking blip is positional.
        if (flag("effects.sounds", true) && l.sound() != null) {
            if (HostSfx.isCue(l.sound())) sfx.play(l.sound(), viewers);
            else sfx.everywhere(sound(l.sound()), (float) dbl("effects.volume", 0.8), (float) dbl("effects.pitch", 1.1), viewers);
        }
        if (spot == null || spot.getWorld() == null) return;
        if (flag("effects.sounds", true) && l.sound() == null) {
            Sound snd = sound(str("effects.talk-sound", "ENTITY_VILLAGER_YES"));
            if (snd != null) {
                float vol = (float) dbl("effects.volume", 0.8);
                float pitch = flair.pitch((float) dbl("effects.pitch", 1.1));
                if (viewers == null) spot.getWorld().playSound(spot, snd, vol, pitch);
                else for (Player p : Bukkit.getOnlinePlayers()) if (viewers.test(p)) p.playSound(spot, snd, vol, pitch);
            }
        }
        if (flag("effects.particles", true)) {
            spot.getWorld().spawnParticle(Particle.NOTE, spot.clone().add(0, 2.2, 0), 2, 0.3, 0.1, 0.3, 0);
        }
    }

    private Sound sound(String name) {
        if (name == null || name.isBlank()) return null;
        if (soundCache.containsKey(name)) return soundCache.get(name);
        Sound found = null;
        String lower = name.trim().toLowerCase();
        List<String> candidates = new ArrayList<>();
        if (lower.contains(".") || lower.contains(":")) candidates.add(lower);
        else {
            int[] pos = new int[12];
            int n = 0;
            for (int i = 0; i < lower.length() && n < pos.length; i++) if (lower.charAt(i) == '_') pos[n++] = i;
            for (int mask = 0; mask < (1 << n) && candidates.size() < 4096; mask++) {
                char[] c = lower.toCharArray();
                for (int b = 0; b < n; b++) if ((mask & (1 << b)) != 0) c[pos[b]] = '.';
                candidates.add(new String(c));
            }
        }
        for (String c : candidates) {
            try {
                NamespacedKey k = c.contains(":") ? NamespacedKey.fromString(c) : NamespacedKey.minecraft(c);
                Sound s = k == null ? null : Registry.SOUNDS.get(k);
                if (s != null) { found = s; break; }
            } catch (Throwable ignored) { }
        }
        soundCache.put(name, found);
        if (found == null) plugin.getLogger().warning("[KMC] Host: unknown sound '" + name + "'");
        return found;
    }

    // ── Admin actions ─────────────────────────────────────────────────────────

    /** An admin announcement: spoken at once, whatever the session state. */
    public boolean announce(String text) {
        if (!sm.isEnabled() || text == null || text.isBlank()) return false;
        Speech s = single(text, 6, "", Audience.ALL, null, null, HostDialogues.HIGH);
        return offerManual(s);
    }

    private boolean offerManual(Speech s) {
        Speech m = new Speech(s.key, "manual-" + s.dialogueId, s.lines, s.priority, s.audience, s.target, s.teamId,
                s.skippable, 0, 30_000L, false);
        return offer(m.withMetaOf(s));
    }

    /** Plays dialogue {@code id} as an admin (no session needed). */
    public boolean play(String id, Player admin) {
        Dialogue d = content.dialogue(id);
        if (d == null || !sm.isEnabled()) return false;
        Map<String, String> v = HostValues.tournament(plugin, content);
        if (admin != null) HostValues.player(plugin, v, admin, null);
        var game = plugin.getGameManager().getActiveGame();
        if (game != null) HostValues.game(v, game, content);
        Speech s = build(d, v, null, null, null, null, HostDialogues.HIGH, false);
        return s != null && offerManual(s);
    }

    /** What {@code /kmchost <what>} can play: the parts of a tournament the host presents, for testing. */
    public static final List<String> DEMOS = List.of("lore", "opening", "rules", "teams", "lineup", "start",
            "results", "standings", "third", "second", "champion", "mvp", "podium", "awards", "players", "towers", "farewell");

    /**
     * The host is about to present a test part: it steps onto the podium, where it stands during a real session
     * too. {@link #demoEnd()} puts it back.
     */
    public void demoBegin() { demoActive = true; takePodium(); }

    public void demoEnd() { demoActive = false; leavePodium(); }

    /**
     * Runs one part of the tournament presentation for an admin, outside a session, THE SAME WAY the real
     * session does it: the opening stages through the automation's own stage code, the end through the real
     * podium and awards ceremonies. Real data is used where it exists and stand-in names where it does not.
     *
     * @return false for an unknown part, when the host is off, or when something real is running
     */
    public boolean demo(String what, Player admin) {
        if (!sm.isEnabled() || what == null) return false;
        String w = what.toLowerCase(java.util.Locale.ROOT);
        var a = auto();
        if (a != null && a.getState() != AutomationManager.State.IDLE) {
            if (admin != null) admin.sendMessage("§c[KMC] Er loopt een echte sessie (/kmcauto); test de host zonder sessie.");
            return false;
        }
        // A test that is still running is stopped, so the same command can be repeated at once (a thorough check).
        if (a != null && a.isDemoStage()) a.skipDemoStage();
        if (nl.kmc.kmccore.tournament.WinnerCeremony.isDemo()) nl.kmc.kmccore.tournament.WinnerCeremony.skip();
        if (nl.kmc.kmccore.tournament.AwardsCeremony.isDemo()) nl.kmc.kmccore.tournament.AwardsCeremony.skip();
        if (nl.kmc.kmccore.presentation.closing.ClosingStage.isDemo()) nl.kmc.kmccore.presentation.closing.ClosingStage.skip();
        skipAll();
        if (nl.kmc.kmccore.tournament.EventEndSequence.isRunning()) {
            if (admin != null) admin.sendMessage("§c[KMC] De eindceremonie loopt al; wacht tot die klaar is of sla hem over.");
            return false;
        }
        switch (w) {
            case "opening", "rules", "teams", "lineup", "start" -> {
                String phase = switch (w) {
                    case "opening" -> "opening";
                    case "rules" -> "how-it-works";
                    case "teams" -> "team-showcase";
                    case "start" -> "official-start";
                    default -> "game-lineup";
                };
                return a != null && a.demoStage(phase);
            }
            case "third", "second", "champion", "mvp", "podium" -> {
                int from = switch (w) { case "second" -> 2; case "champion" -> 1; case "mvp" -> 0; default -> 3; };
                demoBegin();
                boolean ok = nl.kmc.kmccore.tournament.WinnerCeremony.demo(plugin, from, this::demoEnd);
                if (!ok) demoEnd();
                return ok;
            }
            case "awards" -> {
                demoBegin();
                boolean ok = nl.kmc.kmccore.tournament.AwardsCeremony.demo(plugin, this::demoEnd);
                if (!ok) demoEnd();
                return ok;
            }
            case "players", "towers", "farewell" -> {
                demoBegin();
                boolean ok = nl.kmc.kmccore.presentation.closing.ClosingStage.demo(plugin, w, this::demoEnd);
                if (!ok) demoEnd();
                return ok;
            }
            default -> { }
        }
        String id = switch (w) {
            case "lore" -> flag("lore-intro.enabled", true) ? str("lore-intro.dialogue", "kmc-lore") : "kmc-lore";
            case "results" -> "results-game";
            case "standings" -> "standings-normal";
            default -> null;
        };
        if (id == null) return false;
        Dialogue d = content.dialogue(id);
        if (d == null) return false;
        Speech s = build(d, demoValues(admin), null, null, null, null, HostDialogues.HIGH, false);
        if (s == null) return false;
        takePodium();
        s.onDone = this::leavePodium;
        boolean ok = offerManual(s);
        if (!ok) leavePodium();
        return ok;
    }


    /** Real tournament values, with stand-ins for everything that does not exist yet (a test run has no history). */
    private Map<String, String> demoValues(Player admin) {
        Map<String, String> v = HostValues.tournament(plugin, content);
        var teams = plugin.getTeamManager().getTeamsSortedByPoints();
        String a = teams.size() > 0 ? HostValues.colored(teams.get(0)) : "§cRode Ratten§f";
        String b = teams.size() > 1 ? HostValues.colored(teams.get(1)) : "§9Blauwe Bavianen§f";
        String c = teams.size() > 2 ? HostValues.colored(teams.get(2)) : "§eGele Gnoes§f";
        String who = admin != null ? admin.getName() : "Speler";
        var game = plugin.getGameManager().getEnabledGames();
        String gameName = game.isEmpty() ? "Blockball" : game.get(0).getDisplayName();
        v.putIfAbsent("team_count", String.valueOf(Math.max(2, teams.size())));
        v.putIfAbsent("rounds", "8");
        v.putIfAbsent("leaderboard_leader", a);
        v.putIfAbsent("leader_points", "1200");
        v.putIfAbsent("second", b);
        v.putIfAbsent("gap", "150");
        v.putIfAbsent("top_team_1", a);
        v.putIfAbsent("top_team_2", b);
        v.putIfAbsent("top_team_3", c);
        v.put("game", gameName);
        v.putIfAbsent("game_winner", a);
        v.putIfAbsent("top_player", who);
        v.putIfAbsent("top_player_points", "340");
        v.putIfAbsent("climber", b);
        v.putIfAbsent("climber_places", "2");
        v.put("place", "1");
        v.put("place_team", a);
        v.put("place_points", "1200");
        v.put("winner", a);
        v.putIfAbsent("award_mvp", who);
        v.putIfAbsent("award_killer", who);
        v.putIfAbsent("award_winner", who);
        v.putIfAbsent("award_teammate", who);
        v.putIfAbsent("award_comeback", who);
        v.putIfAbsent("award_team_wins", a);
        v.putIfAbsent("editions", "3");
        v.putIfAbsent("last_champion", c);
        return v;
    }

    /** The display test: shows a few lines above the head for the admin only, touching nothing else. */
    public boolean test(Player admin) {
        if (!sm.isEnabled()) return false;
        Dialogue d = content.dialogue("test-bubble");
        if (d == null) return false;
        Map<String, String> v = new HashMap<>();
        Speech s = build(d, v, null, admin != null ? admin.getUniqueId() : null, null,
                admin != null ? Audience.PLAYER : Audience.ALL, HostDialogues.HIGH, false);
        return s != null && offerManual(s);
    }

    /** Replays the opening, or the introduction of {@code gameId}, for everybody. */
    public boolean replayIntro(String gameId) {
        if (!sm.isEnabled()) return false;
        if (gameId == null || gameId.isBlank()) return play("opening", null);
        return playGameIntro(gameId, null, plugin.getConfig().getStringList("host.game-intros.sections"));
    }

    private boolean playGameIntro(String gameId, Player forPlayer, List<String> sections) {
        KMCGame g = plugin.getGameManager().getGame(gameId);
        if (g == null) return false;
        if (sections.isEmpty()) sections = List.of("intro", "lore", "goal", "rules", "controls", "scoring", "warnings",
                "duration", "closing");
        Dialogue d = content.gameIntro(gameId, sections, num("game-intros.max-scoring-lines", 4));
        Map<String, String> v = HostValues.tournament(plugin, content);
        HostValues.game(v, g, content);
        if (forPlayer != null) HostValues.player(plugin, v, forPlayer, null);
        Speech s = build(d, v, null, forPlayer != null ? forPlayer.getUniqueId() : null, null,
                forPlayer != null ? Audience.PLAYER : Audience.ALL, HostDialogues.HIGH, false);
        return s != null && offerManual(s);
    }

    public List<String> dialogueIds() { return new ArrayList<>(contentIds()); }

    private List<String> contentIds() {
        List<String> ids = new ArrayList<>();
        for (String s : List.of("opening", "how-it-works", "teams-start", "team-intro",
                "games-lineup", "next-game", "results-game", "standings-normal", "standings-close",
                "standings-new-leader", "standings-runaway", "finale-third", "finale-second",
                "finale-champion", "finale-awards", "info-about", "info-how", "test-bubble", "kmc-lore")) {
            if (content.dialogue(s) != null) ids.add(s);
        }
        return ids;
    }

    public int dialogueCount() { return content.dialogueCount(); }

    /** A game text from host.yml (description, objective, ...): the fallback when a game registered none. */
    public String gameText(String gameId, String key) { return content.gameString(gameId, key); }

    /** The rules, controls and warnings that host.yml has for a game (empty when it has none). */
    public List<String> howToPlay(String gameId) {
        List<String> out = new ArrayList<>();
        out.addAll(content.gameList(gameId, "rules"));
        out.addAll(content.gameList(gameId, "controls"));
        for (String w : content.gameList(gameId, "warnings")) out.add("§c" + w);
        return out;
    }

    public List<String> contentWarnings() { return content.warnings(); }

    // ── Interaction ───────────────────────────────────────────────────────────

    private static final class MenuHolder implements InventoryHolder {
        Inventory inv;
        @Override public Inventory getInventory() { return inv; }
    }

    /** The host cannot be hurt, not even by a creative-mode punch (which ignores invulnerability). */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onHostDamage(org.bukkit.event.entity.EntityDamageEvent e) {
        var presenter = plugin.getPresenter();
        if (presenter != null && presenter.isBody(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent e) {
        var presenter = plugin.getPresenter();
        if (presenter == null || !presenter.isBody(e.getRightClicked())) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (!sm.isEnabled() || !flag("interaction.enabled", true)) return;
        long now = System.currentTimeMillis();
        Long last = clickCooldown.get(p.getUniqueId());
        if (last != null && now - last < num("interaction.cooldown-seconds", 2) * 1000L) return;
        clickCooldown.put(p.getUniqueId(), now);

        boolean idle = !sm.canSpeakAutomatically();
        if (idle && !flag("interaction.menu-when-idle", true)) {
            respondTo(p, "idle-touch");
            return;
        }
        openMenu(p, idle);
    }

    private void openMenu(Player p, boolean idle) {
        ConfigurationSection menu = content.menu();
        if (menu == null) { respondTo(p, "info-about"); return; }
        List<String> allowed = idle ? menu.getStringList("idle-options") : plugin.getConfig().getStringList("host.interaction.options");
        if (allowed.isEmpty() && !idle) {
            ConfigurationSection items = menu.getConfigurationSection("items");
            if (items != null) allowed = new ArrayList<>(items.getKeys(false));
        }
        MenuHolder holder = new MenuHolder();
        holder.inv = Bukkit.createInventory(holder, 27, HostText.color(menu.getString("title", "&6&lKMC Host")));
        ConfigurationSection items = menu.getConfigurationSection("items");
        if (items == null) return;
        for (String id : allowed) {
            ConfigurationSection it = items.getConfigurationSection(id);
            if (it == null) continue;
            Material mat = Material.matchMaterial(it.getString("material", "PAPER"));
            ItemStack stack = new ItemStack(mat != null ? mat : Material.PAPER);
            ItemMeta meta = stack.getItemMeta();
            meta.setDisplayName(HostText.color(it.getString("name", id)));
            List<String> lore = new ArrayList<>();
            for (String l : it.getStringList("lore")) lore.add(HostText.color(l));
            meta.setLore(lore);
            meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "host_action"),
                    org.bukkit.persistence.PersistentDataType.STRING, id);
            stack.setItemMeta(meta);
            int slot = Math.max(0, Math.min(26, it.getInt("slot", holder.inv.firstEmpty())));
            holder.inv.setItem(slot, stack);
        }
        p.openInventory(holder.inv);
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof MenuHolder)) return;
        e.setCancelled(true);                       // players can only click, never take anything
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getView().getTopInventory()) return;
        ItemStack it = e.getCurrentItem();
        if (it == null || !it.hasItemMeta()) return;
        String action = it.getItemMeta().getPersistentDataContainer().get(new NamespacedKey(plugin, "host_action"),
                org.bukkit.persistence.PersistentDataType.STRING);
        if (action == null) return;
        p.closeInventory();
        menuAction(p, action);
    }

    @EventHandler
    public void onMenuDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof MenuHolder) e.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        clickCooldown.remove(e.getPlayer().getUniqueId());
        loreCursor.remove(e.getPlayer().getUniqueId());
        if (current != null && e.getPlayer().getUniqueId().equals(current.target)) stopCurrent();
    }

    /** What a menu item does. None of these can change the tournament: they only make the host speak. */
    private void menuAction(Player p, String action) {
        switch (action) {
            case "about" -> respondTo(p, "info-about");
            case "how" -> respondTo(p, "info-how");
            case "game", "replay" -> {
                String gameId = relevantGameId();
                if (gameId == null) { respondTo(p, "info-no-game"); return; }
                List<String> sections = plugin.getConfig().getStringList(
                        action.equals("game") ? "host.game-intros.prestart-sections" : "host.game-intros.sections");
                if (!playGameIntro(gameId, p, sections)) respondTo(p, "info-no-game");
            }
            case "rules" -> {
                String gameId = relevantGameId();
                if (gameId == null) { respondTo(p, "info-no-game"); return; }
                if (!playGameIntro(gameId, p, List.of("goal", "rules", "controls", "scoring", "warnings"))) respondTo(p, "info-no-game");
            }
            case "standings" -> standingsFor(p);
            case "stats" -> {
                Map<String, String> v = HostValues.tournament(plugin, content);
                HostValues.player(plugin, v, p, null);
                speak("info-my-stats", v, null, false, p.getUniqueId(), null, Audience.PLAYER);
            }
            case "lore" -> lore(p);
            default -> { }
        }
    }

    private void respondTo(Player p, String dialogueId) {
        Map<String, String> v = HostValues.tournament(plugin, content);
        HostValues.player(plugin, v, p, null);
        speakManualFor(dialogueId, v, p);
    }

    private void speakManualFor(String id, Map<String, String> v, Player p) {
        Dialogue d = content.dialogue(id);
        if (d == null) return;
        Speech s = build(d, v, null, p.getUniqueId(), null, Audience.PLAYER, null, false);
        if (s != null) offerManual(s);
    }

    private void standingsFor(Player p) {
        var standings = plugin.getTeamManager().getTeamsSortedByPoints();
        if (standings.isEmpty() || standings.get(0).getPoints() <= 0) { respondTo(p, "info-no-standings"); return; }
        Map<String, String> v = HostValues.tournament(plugin, content);
        HostValues.player(plugin, v, p, null);
        speakManualFor("standings-normal", v, p);
    }

    private void lore(Player p) {
        if (!flag("lore.enabled", true)) { respondTo(p, "info-about"); return; }
        List<String> order = content.loreOrder();
        if (order.isEmpty()) { respondTo(p, "info-about"); return; }
        int i = loreCursor.merge(p.getUniqueId(), 1, Integer::sum) - 1;
        String id = order.get(i % order.size());
        Map<String, String> v = HostValues.tournament(plugin, content);
        HostValues.player(plugin, v, p, null);
        Dialogue d = content.dialogue("lore-" + id);
        Speech s = d != null ? build(d, v, null, p.getUniqueId(), null, Audience.PLAYER, null, false) : null;
        if (s == null) {                                           // real data missing: tell that, never make it up
            d = content.dialogue("lore-" + id + "-empty");
            if (d != null) s = build(d, v, null, p.getUniqueId(), null, Audience.PLAYER, null, false);
        }
        if (s != null) offerManual(s);
    }

    /** The game the player is most likely asking about: the running one, else the last one introduced. */
    private String relevantGameId() {
        KMCGame g = plugin.getGameManager().getActiveGame();
        String id = g != null ? g.getId() : lastIntroGameId;
        if (id == null) return null;
        if (plugin.getGameManager().isSurpriseHidden(id)) return null;     // a hidden surprise stays hidden
        return id;
    }

    /** For {@code /kmchost info}. */
    public Map<String, String> status() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("state", sm.state().name());
        m.put("kmcauto", auto() != null ? auto().getState().name() : "-");
        m.put("placed", String.valueOf(plugin.getPresenter() != null && plugin.getPresenter().isPlaced()));
        m.put("speaking", current != null ? current.dialogueId : "-");
        m.put("queued", String.valueOf(queue.size()));
        m.put("dialogues", String.valueOf(content.dialogueCount()));
        m.put("warnings", String.valueOf(content.warnings().size()));
        return m;
    }
}
