package nl.kmc.formula.managers;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.formula.FormulaMCPlugin;
import nl.kmc.formula.boat.RaceBoats;
import nl.kmc.formula.boat.RaceRules;
import nl.kmc.formula.boat.RaceView;
import nl.kmc.formula.models.Circuit;
import nl.kmc.formula.models.Gate;
import nl.kmc.formula.models.Racer;
import nl.kmc.game.api.*;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * Formula MC — a boat race over a hand-built ice circuit.
 *
 * <p>Flow: onPrepare puts everybody in a boat on the grid (held in place), the shared start presentation runs,
 * and at GO the race goes live: checkpoints in fixed order, laps, lap times, finish order. Racers drive through
 * each other: the server side is {@code RaceBoat}, the side of the driver's client {@link RaceView}.
 */
public final class FormulaGameManagerV2 extends BaseGameManager {

    public static final String BOAT_TAG = "fmc_boat";

    private final FormulaMCPlugin plugin;

    private final Map<UUID, Racer> racers = new LinkedHashMap<>();
    private final List<UUID> finishOrder = new ArrayList<>();
    /** The starting grid, first place first. */
    private final List<UUID> gridOrder = new ArrayList<>();
    private final nl.kmc.game.api.RaceOrder passes = new nl.kmc.game.api.RaceOrder();
    private final Map<UUID, Location> grid = new HashMap<>();
    private Circuit circuit;

    private volatile boolean raceLive;
    private long qualiEndMs;
    private final Set<Integer> qualiAnnounced = new HashSet<>();
    private long raceStartMs;

    private BukkitTask holdTask, pollTask, stepTask, visTask, timeLimitTask, graceTask;
    private BossBar bossBar;
    private StandardStartFlow startFlow;

    private final RaceView view;
    private Material hull = Material.OAK_PLANKS;
    private long lastPollMs;

    private long fastestLapMs = -1;
    private UUID fastestLapOwner;

    /** GRID = waiting for the lights, QUALI = qualifying lap, RACE = the race itself. */
    private enum Phase { GRID, QUALI, RACE }
    private volatile Phase phase = Phase.GRID;
    private BukkitTask qualiTask, countdownTask;
    private final RacePowerups powerups;
    /** Track weather of this race: CLEAR, RAIN, STORM or NIGHT. */
    private String weather = "CLEAR";
    private int stormTicks;
    private RaceShow show;
    private final Map<UUID, Double> far = new HashMap<>();
    private int liveTicks;
    /** The race is decided: the lap of honour and the podium. */
    private boolean wrapping, lastLapTold;

    public FormulaGameManagerV2(FormulaMCPlugin plugin, GameRegistration reg, StatisticsService stats) {
        super(plugin, reg, stats);
        this.plugin = plugin;
        this.view = new RaceView(plugin);
        this.powerups = new RacePowerups(plugin, (id, key, args) -> api.tr(id, key, args), id -> pay(id, "boost"));
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    protected void onPrepare() {
        racers.clear();
        finishOrder.clear();
        grid.clear();
        gridOrder.clear();
        fastestLapMs = -1;
        fastestLapOwner = null;
        raceLive = false;
        phase = Phase.GRID;

        wrapping = lastLapTold = false;
        far.clear();

        circuit = plugin.getCircuitManager().pickForRace();
        if (circuit == null) {
            log.severe("[FormulaMC] No ready circuit — aborting.");
            end();
            return;
        }

        weather = chooseWeather();
        powerups.begin(circuit);
        if (show != null) show.clear();
        show = new RaceShow(plugin, circuit, () -> tournamentPaused(), new RaceShow.Voice() {
            @Override public void chat(String key, Object... args) { tellKey(key, args); }
            @Override public void title(String key, Object... args) {
                for (Player p : Bukkit.getOnlinePlayers()) p.sendTitle(api.tr(p.getUniqueId(), key + ".title", args), api.tr(p.getUniqueId(), key + ".sub", args), 5, 50, 15);
            }
        });
        if (weather.equals("NIGHT") || weather.equals("STORM")) show.lamps();

        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        for (int i = 0; i < players.size(); i++) {
            Player p = players.get(i);
            Location slot = gridSlot(i);
            var team = api.teams().getTeamByPlayer(p.getUniqueId());
            Racer r = new Racer(p.getUniqueId(), p.getName(), team.map(t -> t.getId()).orElse("none"),
                    team.map(t -> FeetOnlyVisibility.toColor(t.getColor())).orElse(Color.WHITE));
            team.ifPresent(t -> r.setTeamLook(nl.kmc.kmccore.fx.Boxes.concrete(t.getColor()), t.getColor().toString()));
            racers.put(p.getUniqueId(), r);
            grid.put(p.getUniqueId(), slot);
            gridOrder.add(p.getUniqueId());

            p.setGameMode(GameMode.ADVENTURE);
            p.getInventory().clear();
            p.setHealth(20);
            p.setFoodLevel(20);
            p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
            p.teleport(slot);
            spawnBoatFor(p, r, slot);
            applyWeather(p);
        }
        refreshView();

        bossBar = Bukkit.createBossBar(ChatColor.AQUA + "" + ChatColor.BOLD + "Formula MC — " + circuit.getDisplayName()
                        + " " + weatherIcon(),
                BarColor.BLUE, BarStyle.SOLID);
        Bukkit.getOnlinePlayers().forEach(bossBar::addPlayer);

        // Hold every boat on its grid slot until GO (the intro/flyover/countdown run in between).
        holdTask = Bukkit.getScheduler().runTaskTimer(plugin, this::holdOnGrid, 1L, 1L);
        // From the grid to the finish: the cars follow the boats, and twice a second who sees whom.
        int[] tick = {0};
        visTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            view.follow(entries(), hull);
            if (++tick[0] % 10 == 0) refreshView();
            if (tick[0] % 20 == 0) {
                List<Racer> rank = ranking();
                show.standings(rank, rank.isEmpty() ? 1 : rank.get(0).getLapsCompleted() + 1, phase == Phase.RACE);
            }
        }, 1L, 1L);

        List<Player> parts = racers.keySet().stream().map(Bukkit::getPlayer).filter(Objects::nonNull).toList();
        Location center = circuit.getLine() != null ? circuit.getLine().center(circuit.getWorld()) : null;
        startFlow = new StandardStartFlow(plugin, api, registration.getId(),
                () -> getState().isRunning(), this::broadcast,
                new StandardStartFlow.Callbacks() {
                    @Override public List<Player> participants() { return parts; }
                    @Override public String introTitle() { return "§b§lFORMULA MC"; }
                    @Override public String introSubtitle() { return "@fmc.intro-sub"; }
                    @Override public List<String> defaultTutorialMessages() {
                        return List.of("@fmc.tut.1|" + circuit.getLaps(), "@fmc.tut.2", "@fmc.tut.3", "@fmc.tut.4");
                    }
                    @Override public Location flyoverCenter() { return circuit.isIndoor() ? null : center; }     // above a roof there is nothing to see
                    @Override public void onFinished() { beginSession(); }
                });
        startFlow.prepareAndFreeze();
    }

    @Override protected void onCountdownStart() { /* presentation runs from onGameStart */ }

    @Override protected void onGameStart() { if (startFlow != null) startFlow.start(); }

    /** After the intro: qualifying first (when enabled and there is someone to race against), else the race. */
    private void beginSession() {
        if (!getState().isRunning()) return;
        if (plugin.getConfig().getBoolean("qualifying.enabled", true) && racers.size() > 1) beginQualifying();
        else beginRace();
    }

    // ── Qualifying ────────────────────────────────────────────────────────────

    private void beginQualifying() {
        phase = Phase.QUALI;
        raceLive = true;
        long now = System.currentTimeMillis();
        for (Racer r : racers.values()) {
            r.setLapStartMs(now);
            r.setSectorStartMs(now);
            r.setLastMovedMs(now);
            Player p = Bukkit.getPlayer(r.getUuid());
            if (p == null) continue;
            GamePlayerUtil.unfreezePlayer(p);
            p.sendTitle("§e§lQUALIFYING", api.tr(p.getUniqueId(), "fmc.quali.sub"), 0, 50, 10);
            p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 1.2f);
        }
        if (bossBar != null) {
            bossBar.setColor(BarColor.YELLOW);
            bossBar.setTitle(ChatColor.YELLOW + "" + ChatColor.BOLD + "Qualifying — " + circuit.getDisplayName());
        }
        startLiveTasks();
        refreshView();
        tellKey("fmc.quali.start");
        int max = plugin.getConfig().getInt("qualifying.max-seconds", 120);
        if (max <= 0 && plugin.getConfig().getInt("qualifying.max-laps", 0) <= 0) max = 120;   // it must be able to end
        qualiAnnounced.clear();
        qualiEndMs = max > 0 ? System.currentTimeMillis() + max * 1000L : 0;
        if (max > 0) {
            qualiTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (getState().isRunning() && phase == Phase.QUALI) finishQualifying();
            }, max * 20L);
        }
    }

    /**
     * A qualifying lap is done. The fastest of all laps counts, so the racer simply drives on and tries
     * again until the time is up (or until qualifying.max-laps laps, when that is set).
     */
    private void finishQualiLap(Racer r, Player p, long lap) {
        UUID id = p.getUniqueId();
        boolean better = r.recordQualiLap(lap);
        show.learn(r.getPath());
        r.getPath().clear();
        int maxLaps = plugin.getConfig().getInt("qualifying.max-laps", 0);
        boolean parked = maxLaps > 0 && r.getQualiLaps() >= maxLaps;
        int pos = 1;
        for (Racer o : racers.values()) if (o != r && o.getQualiMs() >= 0 && o.getQualiMs() < r.getQualiMs()) pos++;
        p.sendTitle("§e§l" + fmt(lap),
                api.tr(id, better ? "fmc.quali.lap-best" : "fmc.quali.lap-slower", fmt(r.getQualiMs()), pos, r.getQualiLaps()),
                0, 50, 10);
        p.playSound(p.getLocation(), better ? Sound.UI_TOAST_CHALLENGE_COMPLETE : Sound.BLOCK_NOTE_BLOCK_BASS,
                1f, better ? 1.2f : 0.8f);
        if (!parked) return;
        r.markQualiDone(r.getQualiMs());
        p.sendMessage(api.tr(id, "fmc.quali.lap-done"));
        Boat bt = boatOf(r);
        Location slot = grid.get(r.getUuid());
        if (bt != null && slot != null) moveBoat(bt, slot);
        if (racers.values().stream().allMatch(Racer::isQualiDone)) finishQualifying();
    }

    /** Every 2 ticks: the running clock with milliseconds, and how long qualifying still lasts. */
    private void timerHud(long now) {
        if (phase == Phase.RACE) {
            if (bossBar != null && raceStartMs > 0) {
                bossBar.setTitle(ChatColor.AQUA + "" + ChatColor.BOLD + "Formula MC " + ChatColor.GRAY + "| "
                        + ChatColor.YELLOW + "⏱ " + fmt(now - raceStartMs) + " " + ChatColor.GRAY + "| "
                        + circuit.getDisplayName() + " " + weatherIcon());
            }
            return;
        }
        if (phase != Phase.QUALI) return;
        long left = qualiEndMs > 0 ? Math.max(0, qualiEndMs - now) : -1;
        if (left >= 0) {
            int secs = (int) Math.ceil(left / 1000.0);
            for (int mark : plugin.getConfig().getIntegerList("qualifying.announce-at")) {
                if (secs <= mark && secs > mark - 3 && qualiAnnounced.add(mark)) tellKey("fmc.quali.remaining", mark);
            }
            if (secs <= 3 && secs > 0 && qualiAnnounced.add(-secs)) {
                for (Racer r : racers.values()) {
                    Player p = Bukkit.getPlayer(r.getUuid());
                    if (p != null) p.sendTitle("", "§e" + secs, 0, 22, 4);
                }
            }
        }
        for (Racer r : racers.values()) {
            Player p = Bukkit.getPlayer(r.getUuid());
            if (p == null || r.isQualiDone()) continue;
            String lap = fmt(now - r.getLapStartMs());
            String best = r.getQualiMs() >= 0 ? fmt(r.getQualiMs()) : "--";
            String timeLeft = left >= 0 ? "§c" + fmt(left).substring(0, fmt(left).indexOf('.')) : "§7-";
            p.sendActionBar(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(
                    api.tr(p.getUniqueId(), "fmc.quali.hud", lap, best, timeLeft)));
        }
    }

    /** Orders the grid by qualifying time, announces pole, then counts down to the real start. */
    private void finishQualifying() {
        if (phase != Phase.QUALI) return;
        if (qualiTask != null) { qualiTask.cancel(); qualiTask = null; }
        cancelLiveTasks();
        raceLive = false;
        phase = Phase.GRID;

        List<Racer> progress = ranking();
        List<Racer> order = new ArrayList<>(racers.values());
        order.sort((a, b) -> {
            boolean qa = a.getQualiMs() >= 0, qb = b.getQualiMs() >= 0;
            if (qa && qb) return Long.compare(a.getQualiMs(), b.getQualiMs());
            if (qa != qb) return qa ? -1 : 1;
            return Integer.compare(progress.indexOf(a), progress.indexOf(b));
        });

        for (int i = 0; i < order.size(); i++) {
            Racer r = order.get(i);
            Location slot = gridSlot(i);
            grid.put(r.getUuid(), slot);
            r.resetForRace();
            r.setLastSafe(slot.clone());
            Player p = Bukkit.getPlayer(r.getUuid());
            if (p == null) continue;
            Boat b = boatOf(r);
            if (b == null) respawnBoat(r, p, slot);
            else {
                moveBoat(b, slot);
                if (!b.getPassengers().contains(p)) b.addPassenger(p);
            }
        }
        refreshView();

        gridOrder.clear();
        for (int i = 0; i < order.size(); i++) {
            Racer r = order.get(i);
            gridOrder.add(r.getUuid());
            if (r.getQualiMs() < 0) continue;
            pay(r.getUuid(), "qualified");
            if (i < 3) pay(r.getUuid(), "grid" + (i + 1));
        }
        Racer pole = order.isEmpty() ? null : order.get(0);
        for (Player v : Bukkit.getOnlinePlayers()) {
            UUID vid = v.getUniqueId();
            v.sendMessage(api.tr(vid, "fmc.quali.results"));
            for (int i = 0; i < order.size() && i < 10; i++) {
                Racer r = order.get(i);
                v.sendMessage("  §7P" + (i + 1) + " §f" + r.getName() + " §8— §e"
                        + (r.getQualiMs() >= 0 ? fmt(r.getQualiMs()) : "DNQ"));
            }
        }
        if (pole != null && pole.getQualiMs() >= 0) {
            tellKey("fmc.quali.pole", pole.getName(), fmt(pole.getQualiMs()), api.points().worth(registration.getId(), "grid1"));
        }

        int secs = Math.max(0, plugin.getConfig().getInt("qualifying.countdown-seconds", 5));
        final int[] n = {secs};
        countdownTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!getState().isRunning()) { cancelCountdown(); return; }
            if (n[0] <= 0) { cancelCountdown(); beginRace(); return; }
            for (Racer r : racers.values()) {
                Player p = Bukkit.getPlayer(r.getUuid());
                if (p == null) continue;
                p.sendTitle("§e§l" + n[0], api.tr(p.getUniqueId(), "fmc.quali.grid", order.indexOf(r) + 1), 0, 25, 5);
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1.0f);
            }
            n[0]--;
        }, 60L, 20L);
    }

    private void cancelCountdown() {
        if (countdownTask != null) { countdownTask.cancel(); countdownTask = null; }
    }

    private void startLiveTasks() {
        cancelLiveTasks();
        lastPollMs = System.currentTimeMillis();
        pollTask = Bukkit.getScheduler().runTaskTimer(plugin, this::pollRacers, 2L, 2L);
        stepTask = Bukkit.getScheduler().runTaskTimer(plugin, this::assistSteps, 1L, 1L);
    }

    private void cancelLiveTasks() {
        for (BukkitTask t : new BukkitTask[]{pollTask, stepTask}) if (t != null) t.cancel();
        pollTask = stepTask = null;
    }

    private void beginRace() {
        if (!getState().isRunning()) return;
        phase = Phase.RACE;
        raceLive = true;
        raceStartMs = System.currentTimeMillis();
        powerups.spawnBoxes();
        passes.start(gridOrder);
        show.start();
        if (holdTask != null) { holdTask.cancel(); holdTask = null; }

        for (Racer r : racers.values()) {
            r.setLapStartMs(raceStartMs);
            r.setSectorStartMs(raceStartMs);
            r.setLastMovedMs(raceStartMs);
            Player p = Bukkit.getPlayer(r.getUuid());
            if (p == null) continue;
            GamePlayerUtil.unfreezePlayer(p);
            p.sendTitle("§a§lGO!", api.tr(p.getUniqueId(), "fmc.go-sub", circuit.getLaps()), 0, 30, 10);
            p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 1.2f);
        }
        if (bossBar != null) {
            bossBar.setColor(BarColor.GREEN);
            bossBar.setTitle(ChatColor.AQUA + "" + ChatColor.BOLD + "Formula MC — " + circuit.getDisplayName()
                    + " " + weatherIcon());
        }

        startLiveTasks();
        int max = plugin.getConfig().getInt("game.max-duration-seconds", 900);
        if (max > 0) {
            timeLimitTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (getState().isRunning()) { tellKey("fmc.time-up"); wrapUp(); }
            }, max * 20L);
        }
    }

    @Override
    protected void onGameEnd() {
        raceLive = false;
        for (BukkitTask t : new BukkitTask[]{holdTask, pollTask, stepTask, visTask, timeLimitTask, graceTask,
                qualiTask, countdownTask}) {
            if (t != null) t.cancel();
        }
        holdTask = pollTask = stepTask = visTask = timeLimitTask = graceTask = qualiTask = countdownTask = null;
        phase = Phase.GRID;
        powerups.clear();
        if (show != null) { show.clear(); show = null; }
        if (startFlow != null) { startFlow.cancel(); startFlow = null; }
        if (bossBar != null) { bossBar.removeAll(); bossBar = null; }

        view.clear();
        for (Racer rr : racers.values()) {
            Player wp = Bukkit.getPlayer(rr.getUuid());
            if (wp != null) { resetWeather(wp); powerups.forget(rr.getUuid(), wp); }
        }
        List<Racer> ranked = ranking();

        for (int i = 0; i < ranked.size(); i++) {
            Racer r = ranked.get(i);
            api.games().recordGameParticipation(r.getUuid(), r.getName(), registration.getId(), i == 0);
        }

        if (fastestLapOwner != null) {
            pay(fastestLapOwner, "fastest");
            Racer fr = racers.get(fastestLapOwner);
            tellKey("fmc.fastest", fr != null ? fr.getName() : "?", fmt(fastestLapMs), api.points().worth(registration.getId(), "fastest"));
        }

        for (Player v : Bukkit.getOnlinePlayers()) {
            java.util.UUID vid = v.getUniqueId();
            v.sendMessage(api.tr(vid, "fmc.results"));
            for (int i = 0; i < ranked.size(); i++) {
                Racer r = ranked.get(i);
                String t = r.isFinished() ? fmt(r.getFinishMs()) : "DNF (" + r.getLapsCompleted() + "/" + circuit.getLaps() + ")";
                String medal = i == 0 ? "§6🥇" : i == 1 ? "§7🥈" : i == 2 ? "§c🥉" : "§7#" + (i + 1);
                v.sendMessage("  " + medal + " §f" + r.getName() + " §8— §e" + t
                        + (r.getBestLapMs() > 0 ? " " + api.tr(vid, "fmc.best-lap", fmt(r.getBestLapMs())) : ""));
            }
        }

        // Clean up boats and put everybody back.
        // Track Mastery: where the player stands against the track records.
        for (Player v : Bukkit.getOnlinePlayers()) {
            if (!racers.containsKey(v.getUniqueId())) continue;
            v.sendMessage(net.kyori.adventure.text.Component.text(api.tr(v.getUniqueId(), "fmc.mastery"))
                    .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/kmctrack")));
        }

        Location lobby = plugin.getKmcCore().getArenaManager().getLobby();
        for (Racer r : racers.values()) {
            removeBoat(r);
            Player p = Bukkit.getPlayer(r.getUuid());
            if (p == null) continue;
            p.setGameMode(GameMode.ADVENTURE);
            p.getInventory().clear();
            p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
            GamePlayerUtil.teleportToLobby(p, lobby);
        }

        String winner = ranked.isEmpty() ? "Niemand" : ranked.get(0).getName();
        UUID mvp = ranked.isEmpty() ? null : ranked.get(0).getUuid();
        List<UUID> order = new ArrayList<>();
        ranked.forEach(r -> order.add(r.getUuid()));
        racers.clear();
        fireResult(winner, mvp, winner, order);
    }

    // ── Boats ─────────────────────────────────────────────────────────────────

    private Location gridSlot(int index) {
        List<Location> sp = circuit.getSpawns();
        Location base = sp.get(index % sp.size()).clone();
        int row = index / sp.size();
        if (row > 0) {
            // More players than grid slots: extra rows start further back.
            double yaw = Math.toRadians(base.getYaw());
            base.add(Math.sin(yaw) * 4.0 * row, 0, -Math.cos(yaw) * 4.0 * row);
        }
        return base;
    }

    @SuppressWarnings("deprecation")
    private void spawnBoatFor(Player p, Racer r, Location at) {
        Boat boat = RaceBoats.spawn(at, boatType(), b -> {
            b.setInvulnerable(true);
            b.setPersistent(false);
            b.setCustomName("§b" + r.getName());
            b.setCustomNameVisible(false);
            b.getPersistentDataContainer().set(new NamespacedKey(plugin, BOAT_TAG),
                    org.bukkit.persistence.PersistentDataType.STRING, r.getUuid().toString());
            if (plugin.getConfig().getBoolean("boat.work-on-land", true)) b.setWorkOnLand(true);
        }, log);
        r.getMotion().reset();
        r.setBoatId(boat.getUniqueId());
        if (r.getLastSafe() == null) r.setLastSafe(at.clone());
        boat.addPassenger(p);
    }

    /** The wood of {@code boat.type}, for the real boat and for the car the others see. */
    private org.bukkit.entity.EntityType boatType() {
        String t = plugin.getConfig().getString("boat.type", "OAK").toUpperCase(Locale.ROOT);
        try {
            var type = org.bukkit.entity.EntityType.valueOf(t + "_BOAT");
            hull = Material.valueOf(t + "_PLANKS");
            return type;
        } catch (IllegalArgumentException e) {
            hull = Material.OAK_PLANKS;
            return org.bukkit.entity.EntityType.OAK_BOAT;
        }
    }

    // ── Who sees whom ─────────────────────────────────────────────────────────

    /** Everybody who is still driving. */
    private List<RaceView.Entry> entries() {
        List<RaceView.Entry> out = new ArrayList<>();
        if (wrapping) return out;
        for (Racer r : racers.values()) {
            if (r.isFinished() || Bukkit.getPlayer(r.getUuid()) == null) continue;
            out.add(new RaceView.Entry(r.getUuid(), r.getName(), r.getColor(), r.getPaint(), boatOf(r)));
        }
        return out;
    }

    private void refreshView() {
        List<RaceView.Entry> list = entries();
        view.follow(list, hull);
        view.update(list, phase == Phase.QUALI, plugin.getConfig().getBoolean("visibility.enabled", true),
                plugin.getConfig().getDouble("visibility.radius", 10.0));
    }

    private Boat boatOf(Racer r) {
        if (r.getBoatId() == null) return null;
        Entity e = Bukkit.getEntity(r.getBoatId());
        return e instanceof Boat b && b.isValid() ? b : null;
    }

    private void removeBoat(Racer r) {
        Boat b = boatOf(r);
        if (b != null) {
            b.getPassengers().forEach(b::removePassenger);
            b.remove();
        }
        r.setBoatId(null);
    }

    /** Teleports a boat WITH its passenger (passengers are kept by default since Paper 1.21.10). */
    private static void moveBoat(Boat boat, Location to) {
        boat.setVelocity(new Vector(0, 0, 0));
        boat.teleport(to, PlayerTeleportEvent.TeleportCause.PLUGIN);
    }

    /** Keeps all boats still on their slot before GO. */
    private void holdOnGrid() {
        for (Racer r : racers.values()) {
            if (phase == Phase.QUALI && !r.isQualiDone()) continue;   // still on their qualifying lap
            Boat b = boatOf(r);
            Location slot = grid.get(r.getUuid());
            Player p = Bukkit.getPlayer(r.getUuid());
            if (slot == null || p == null) continue;
            if (b == null) { respawnBoat(r, p, slot); continue; }
            if (b.getLocation().distanceSquared(slot) > 0.25) moveBoat(b, slot);
            else b.setVelocity(new Vector(0, 0, 0));
            if (!b.getPassengers().contains(p)) b.addPassenger(p);
        }
    }

    /** New boat for a racer whose boat vanished or who got out. */
    private void respawnBoat(Racer r, Player p, Location at) {
        removeBoat(r);
        if (p.getVehicle() != null) p.leaveVehicle();
        p.teleport(at);
        spawnBoatFor(p, r, at);
    }

    // ── Polling: checkpoints, laps, stuck racers ──────────────────────────────

    private void pollRacers() {
        if (!raceLive || circuit == null) return;
        long now = System.currentTimeMillis();
        timerHud(now);
        double maxStep = plugin.getConfig().getDouble("game.max-teleport-step", 30.0);
        long prevMs = lastPollMs;
        lastPollMs = now;
        double fall = plugin.getConfig().getDouble("game.fall-below", 6);
        double lowest = fall > 0 ? circuit.lowestY() - fall : Double.NEGATIVE_INFINITY;
        Map<Racer, Long> crossedLine = new LinkedHashMap<>();
        long stuckMs = plugin.getConfig().getInt("game.stuck-seconds", 8) * 1000L;

        for (Racer r : new ArrayList<>(racers.values())) {
            if (r.isFinished()) continue;
            if (phase == Phase.QUALI && r.isQualiDone()) continue;     // parked on the grid
            Player p = Bukkit.getPlayer(r.getUuid());
            if (p == null || !p.isOnline()) continue;
            Boat boat = boatOf(r);
            if (boat == null) { respawnAtSafe(r, p); continue; }
            if (!boat.getPassengers().contains(p)) boat.addPassenger(p);   // knocked out of the boat: back in

            Location cur = boat.getLocation();
            if (cur.getY() < lowest) { respawnAtSafe(r, p); r.setLastMovedMs(now); continue; }   // fell off the track
            Location prev = r.getLastPoll();
            r.setLastPoll(cur.clone());
            if (prev == null || prev.getWorld() != cur.getWorld()) { r.setLastMovedMs(now); continue; }
            double dist = prev.distance(cur);

            if (dist > 0.12) r.setLastMovedMs(now);
            else if (now - r.getLastMovedMs() > stuckMs) {
                respawnAtSafe(r, p);
                r.setLastMovedMs(now);
                continue;
            }
            if (dist > maxStep) continue;              // teleport: never counts for a checkpoint or lap
            if (phase == Phase.QUALI && show.route() == null && r.getPath().size() < 4000) r.getPath().add(new double[]{cur.getX(), cur.getY(), cur.getZ()});

            // Sweep the path since the last poll (fast boats cover several blocks per poll).
            int steps = (int) Math.min(40, Math.max(1, Math.ceil(dist)));
            for (int s = 1; s <= steps && !r.isFinished(); s++) {
                double t = (double) s / steps;
                Location sample = prev.clone().add(cur.clone().subtract(prev).toVector().multiply(t));
                sample.setYaw(cur.getYaw());
                long at = RaceRules.crossedAt(prevMs, now, t);
                if (!advance(r, p, sample, at)) {
                    if (phase == Phase.RACE && r.getLapsCompleted() >= circuit.getLaps()) crossedLine.put(r, at);
                    break;
                }
            }
            if (phase == Phase.GRID) return;       // that lap ended qualifying: everybody is back on the grid
        }
        // Several finishes within one poll: who crossed the line first is first.
        crossedLine.entrySet().stream().sorted(Map.Entry.comparingByValue())
                .forEach(e -> finishRacer(e.getKey(), Bukkit.getPlayer(e.getKey().getUuid()), e.getValue()));
        if (!crossedLine.isEmpty() && getState().isRunning()) afterFinishes();
    }

    /** Checks the next required gate; returns false if the racer finished (stop sweeping). */
    private boolean advance(Racer r, Player p, Location at, long now) {
        List<Gate> cps = circuit.getCheckpoints();
        int next = r.getNextCheckpoint();
        if (next < cps.size()) {
            if (cps.get(next).contains(at)) {
                r.setNextCheckpoint(next + 1);
                if (phase == Phase.RACE) passed(r, r.getLapsCompleted() * (cps.size() + 1) + next + 1);
                // Sector record: time since the previous checkpoint (or the start of the lap).
                api.games().recordSector(registration.getId(), circuit.getId(), next + 1,
                        r.getUuid(), r.getName(), now - r.getSectorStartMs());
                r.setSectorStartMs(now);
                r.setLastSafe(at.clone().add(0, 0.1, 0));       // a spot on the track, facing the way he drove
                p.sendActionBar(net.kyori.adventure.text.Component.text(
                        api.tr(p.getUniqueId(), "fmc.checkpoint", next + 1, cps.size())));
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 1.6f);
            } else if (now - r.getMissedToldMs() > 3000 && missed(cps, next, at)) {
                r.setMissedToldMs(now);
                p.sendTitle("", api.tr(p.getUniqueId(), "fmc.missed", next + 1), 0, 30, 10);
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.7f);
            }
            return true;
        }
        // all checkpoints of this lap done → the start/finish line completes the lap
        Gate line = circuit.getLine();
        if (line == null || !line.contains(at)) return true;
        long minLap = plugin.getConfig().getInt("game.min-lap-seconds", 4) * 1000L;
        if (now - r.getLapStartMs() < minLap) return true;   // double crossing / shortcut guard

        // Last sector (final checkpoint → line) and the whole lap (sector 0) go to the track records.
        api.games().recordSector(registration.getId(), circuit.getId(), cps.size() + 1,
                r.getUuid(), r.getName(), now - r.getSectorStartMs());
        r.setSectorStartMs(now);
        r.setLastSafe(at.clone().add(0, 0.1, 0));
        long lap = r.completeLap(now);
        api.games().recordSector(registration.getId(), circuit.getId(), 0, r.getUuid(), r.getName(), lap);
        if (phase == Phase.QUALI) {          // qualifying: a timed lap; the racer keeps driving for a better one
            finishQualiLap(r, p, lap);
            return false;
        }
        if (fastestLapMs < 0 || lap < fastestLapMs) { fastestLapMs = lap; fastestLapOwner = r.getUuid(); }

        pay(r.getUuid(), "lap");
        if (!r.hasHitWall()) pay(r.getUuid(), "clean");
        r.setHitWall(false);
        if (r.getLapsCompleted() >= circuit.getLaps()) {
            return false;          // pollRacers hands out the places
        }
        p.sendTitle("", api.tr(p.getUniqueId(), "fmc.lap", r.getLapsCompleted(), circuit.getLaps(), fmt(lap)), 0, 30, 10);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.5f);
        passed(r, r.getLapsCompleted() * (cps.size() + 1));
        if (!lastLapTold && r.getLapsCompleted() == circuit.getLaps() - 1) { lastLapTold = true; show.lastLap(r); }
        return true;
    }

    /** Somebody passes a checkpoint, or the line at the end of a lap: who drove past whom since the one before? */
    private void passed(Racer r, int gate) {
        UUID id = r.getUuid();
        var pass = passes.pass(id, gate);
        boolean slipped = powerups.takeSlipped(id);
        if (pass == null) return;
        if (slipped && pass.gained() > 0) pay(id, "slipstream");
        int perLap = circuit.getCheckpoints().size() + 1;
        if (gate % perLap != 0) return;
        if (pass.place() == 1) pay(id, "lead");
        if (gate == circuit.getLaps() * perLap && pass.gained() > 0) pay(id, "lastcorner");
    }

    /** Whether this spot is a later checkpoint than the one that is due (not the one just passed). */
    private static boolean missed(List<Gate> cps, int next, Location at) {
        for (int i = next + 1; i < cps.size(); i++) if (cps.get(i).contains(at)) return true;
        return false;
    }

    private void finishRacer(Racer r, Player p, long now) {
        long total = now - raceStartMs;
        int place = finishOrder.size() + 1;
        r.markFinished(total, place);
        passed(r, r.getLapsCompleted() * (circuit.getCheckpoints().size() + 1));
        pay(r.getUuid(), "finish");
        int won = gridOrder.indexOf(r.getUuid()) + 1 - place;
        if (won > 0) pay(r.getUuid(), "gained", won);
        finishOrder.add(r.getUuid());
        api.games().recordHighlight(r.getUuid(), "racer", Math.max(1, racers.size() - place + 1), registration.getId());
        api.games().announceFinish(r.getUuid(), place, racers.size(), registration.getId());

        p.sendTitle("§6§l#" + place, "§e" + fmt(total), 10, 60, 20);
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        tellKey("fmc.finished", r.getName(), place, fmt(total));

        show.drive.stop(r.getUuid());
        show.finish(place == 1);
        removeBoat(r);
        nl.kmc.core.Ghosts.finished(p);
    }

    /** Everybody is in, or the time is up: the lap of honour and the podium, and then the game ends. */
    private void wrapUp() {
        if (wrapping) return;
        if (finishOrder.isEmpty() || !plugin.getConfig().getBoolean("show.podium", true)) { end(); return; }
        wrapping = true;
        raceLive = false;
        cancelLiveTasks();
        for (BukkitTask t : new BukkitTask[]{graceTask, timeLimitTask}) if (t != null) t.cancel();
        graceTask = timeLimitTask = null;
        show.drive.clear();
        powerups.clear();
        racers.values().forEach(this::removeBoat);
        refreshView();
        view.clear();
        show.honours(ranking(), racers.values(), () -> { if (getState().isRunning()) end(); });
    }

    /** Ends the race when everybody is in, or starts the grace period after the first. */
    private void afterFinishes() {
        refreshView();
        if (finishOrder.size() >= racers.size()) { wrapUp(); return; }
        if (graceTask == null) {
            int grace = plugin.getConfig().getInt("game.finish-grace-seconds", 60);
            if (grace > 0) {
                tellKey("fmc.grace", grace);
                graceTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (getState().isRunning()) { tellKey("fmc.time-up-race"); wrapUp(); }
                }, grace * 20L);
            }
        }
    }

    /** Puts a stuck/lost racer back on the track at the last checkpoint (or the grid / reset spot). */
    private void respawnAtSafe(Racer r, Player p) {
        r.setHitWall(true);
        Location to = r.getLastSafe();
        if (to == null) to = circuit.getReset();
        if (to == null) to = grid.get(r.getUuid());
        if (to == null) return;
        Boat b = boatOf(r);
        if (b == null) {
            respawnBoat(r, p, to);
        } else {
            moveBoat(b, to);
            if (!b.getPassengers().contains(p)) b.addPassenger(p);
        }
        p.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(p.getUniqueId(), "fmc.back-on-track")));
    }

    // ── Step assist: ramps of one block never stop a boat ─────────────────────

    /**
     * Lifts a boat over a step of one block just in front of it, keeping its speed: a hop with velocity alone is
     * too slow, the boat hits the step first. Only steps of ice, of the material the boat drives on or from
     * {@code boat.step-materials} count, so nobody climbs the edge of the track.
     */
    private boolean liftOverStep(Boat b, Player p, Vector v, double speed) {
        Location l = b.getLocation();
        double dx, dz;
        if (speed > 0.05) { dx = v.getX() / speed; dz = v.getZ() / speed; }
        else if (p.getCurrentInput().isForward()) {          // stopped against the step
            double yaw = Math.toRadians(l.getYaw());
            dx = -Math.sin(yaw);
            dz = Math.cos(yaw);
        } else return false;
        double reach = Math.max(1.6, 1.0 + speed * 1.5);
        for (double d = 0.8; d <= reach; d += 0.4) {
            // over the full width: a step can catch just a corner of the bow
            org.bukkit.block.Block step = null;
            for (double side : new double[]{0, -0.65, 0.65}) {
                var hit = l.clone().add(dx * d - dz * side, 0.1, dz * d + dx * side).getBlock();
                if (hit.isPassable()) continue;
                var up = hit.getRelative(0, 1, 0);
                if (!isRoad(hit.getType(), l) || !up.isPassable() || !up.getRelative(0, 1, 0).isPassable()) return false;
                if (step == null || hit.getBoundingBox().getMaxY() > step.getBoundingBox().getMaxY()) step = hit;
            }
            if (step == null) continue;
            Location top = l.clone();
            top.setY(step.getBoundingBox().getMaxY() + 0.05);
            if (!top.getBlock().isPassable() || !top.clone().add(0, 0.6, 0).getBlock().isPassable()) return false;
            double go = Math.max(speed, 0.3);
            b.teleport(top, PlayerTeleportEvent.TeleportCause.PLUGIN);
            b.setVelocity(new Vector(dx * go, 0.15, dz * go));
            return true;
        }
        return false;
    }

    private boolean isRoad(Material step, Location boat) {
        if (Tag.ICE.isTagged(step) || Tag.SLABS.isTagged(step) || Tag.STAIRS.isTagged(step)) return true;
        if (step == boat.clone().subtract(0, 0.5, 0).getBlock().getType()) return true;
        return plugin.getConfig().getStringList("boat.step-materials").contains(step.name());
    }

    private void assistSteps() {
        if (!raceLive) return;
        powerups.respawnBoxes(System.currentTimeMillis());
        Map<Racer, Location> driving = new LinkedHashMap<>();
        for (Racer r : racers.values()) {
            Boat b = r.isFinished() ? null : boatOf(r);
            if (b == null) continue;
            r.getMotion().add(b.getLocation());
            if (r.getMotion().stopped() && besideWall(b.getLocation())) r.setHitWall(true);
            driving.put(r, b.getLocation());
        }
        boolean stepAssist = plugin.getConfig().getBoolean("boat.step-assist", true);
        long nowMs = System.currentTimeMillis();
        double drag = weatherDrag();
        stormEffects();
        boolean second = ++liveTicks % 2 == 0, wet = weather.equals("RAIN") || weather.equals("STORM");
        if (second && phase == Phase.RACE) {
            far.clear();
            for (var e : driving.entrySet()) { double f = show.far(e.getKey(), e.getValue()); if (!Double.isNaN(f)) far.put(e.getKey().getUuid(), f); }
            if (liveTicks % 10 == 0) show.watch(far, racers, driving.size());
        }
        for (Racer r : racers.values()) {
            if (r.isFinished()) continue;
            if (phase == Phase.QUALI && r.isQualiDone()) continue;
            Boat b = boatOf(r);
            if (b == null || b.getPassengers().isEmpty()) continue;
            Player rp = Bukkit.getPlayer(r.getUuid());
            if (rp == null) continue;
            powerups.tick(r, b, rp, nowMs, drag, driving, phase == Phase.RACE, this::ranking);
            if (phase == Phase.RACE) show.hold(r, b, far.getOrDefault(r.getUuid(), Double.NaN));
            if (second) show.drive.drive(r, rp, b.getLocation(), show.route(), wet, circuit.isIndoor());
            if (!stepAssist || b.getLocation().subtract(0, 0.3, 0).getBlock().isPassable()) continue;     // in the air
            Vector v = r.getMotion().velocity();
            liftOverStep(b, rp, v, Math.hypot(v.getX(), v.getZ()));
        }
    }

    /** A solid block right next to the boat, at the height of the boat. */
    private static boolean besideWall(Location l) {
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i;
            if (l.clone().add(Math.cos(a) * 1.5, 0.4, Math.sin(a) * 1.5).getBlock().getType().isSolid()) return true;
        }
        return false;
    }

    // ── Track weather ─────────────────────────────────────────────────────────

    private static final List<String> WEATHERS = List.of("CLEAR", "RAIN", "STORM", "NIGHT");

    /** forced weather (config {@code weather.forced}) or a weighted random pick from {@code weather.chance}. */
    private String chooseWeather() {
        String w = anyWeather();
        return circuit.isIndoor() && !w.equals("NIGHT") ? "CLEAR" : w;            // it does not rain under a roof
    }

    private String anyWeather() {
        var cfg = plugin.getConfig();
        String forced = cfg.getString("weather.forced", "auto");
        if (forced != null && WEATHERS.contains(forced.toUpperCase(Locale.ROOT))) return forced.toUpperCase(Locale.ROOT);
        if (!cfg.getBoolean("weather.enabled", true)) return "CLEAR";
        double total = 0;
        double[] w = new double[WEATHERS.size()];
        for (int i = 0; i < w.length; i++) {
            w[i] = Math.max(0, cfg.getDouble("weather.chance." + WEATHERS.get(i), i == 0 ? 50 : 15));
            total += w[i];
        }
        if (total <= 0) return "CLEAR";
        double x = new Random().nextDouble() * total;
        for (int i = 0; i < w.length; i++) {
            x -= w[i];
            if (x <= 0) return WEATHERS.get(i);
        }
        return "CLEAR";
    }

    private String weatherIcon() {
        return switch (weather) {
            case "RAIN" -> "§9☔";
            case "STORM" -> "§5⚡";
            case "NIGHT" -> "§1☾";
            default -> "§e☀";
        };
    }

    private void applyWeather(Player p) {
        switch (weather) {
            case "RAIN" -> { p.setPlayerWeather(WeatherType.DOWNFALL); p.setPlayerTime(9000, false); }
            case "STORM" -> { p.setPlayerWeather(WeatherType.DOWNFALL); p.setPlayerTime(14500, false); }
            case "NIGHT" -> { p.setPlayerWeather(WeatherType.CLEAR); p.setPlayerTime(18000, false); }
            default -> { p.setPlayerWeather(WeatherType.CLEAR); p.setPlayerTime(6000, false); }
        }
    }

    private void resetWeather(Player p) {
        p.resetPlayerWeather();
        p.resetPlayerTime();
    }

    /** Extra drag per tick on a wet track (config {@code weather.drag.<TYPE>}). */
    private double weatherDrag() {
        return Math.max(0, plugin.getConfig().getDouble("weather.drag." + weather,
                switch (weather) { case "RAIN" -> 0.006; case "STORM" -> 0.012; default -> 0.0; }));
    }

    /** Cosmetic lightning near a random racer during a storm. */
    private void stormEffects() {
        if (!"STORM".equals(weather)) return;
        if (++stormTicks % 120 != 0) return;
        List<Racer> list = new ArrayList<>(racers.values());
        if (list.isEmpty()) return;
        Player p = Bukkit.getPlayer(list.get(new Random().nextInt(list.size())).getUuid());
        if (p == null) return;
        Location l = p.getLocation().add((Math.random() - 0.5) * 60, 0, (Math.random() - 0.5) * 60);
        l.setY(l.getWorld().getHighestBlockYAt(l) + 1);
        l.getWorld().strikeLightningEffect(l);
    }

    // ── Ranking / display ─────────────────────────────────────────────────────

    /** Finished racers first (by time), then everyone else by laps → checkpoints → distance to the next gate. */
    private List<Racer> ranking() {
        List<Racer> list = new ArrayList<>(racers.values());
        list.sort((a, b) -> {
            if (a.isFinished() != b.isFinished()) return a.isFinished() ? -1 : 1;
            if (a.isFinished()) return Long.compare(a.getFinishMs(), b.getFinishMs());
            if (a.getLapsCompleted() != b.getLapsCompleted()) return Integer.compare(b.getLapsCompleted(), a.getLapsCompleted());
            if (a.getNextCheckpoint() != b.getNextCheckpoint()) return Integer.compare(b.getNextCheckpoint(), a.getNextCheckpoint());
            return Double.compare(distToNext(a), distToNext(b));
        });
        return list;
    }

    private double distToNext(Racer r) {
        if (circuit == null || r.getLastPoll() == null) return Double.MAX_VALUE;
        Gate g = r.getNextCheckpoint() < circuit.getCheckpoints().size()
                ? circuit.getCheckpoints().get(r.getNextCheckpoint()) : circuit.getLine();
        if (g == null) return Double.MAX_VALUE;
        return g.center(circuit.getWorld()).distance(r.getLastPoll());
    }

    public static String fmt(long ms) {
        if (ms < 0) return "--";
        long cs = ms / 10;
        return String.format("%d:%02d.%02d", cs / 6000, (cs / 100) % 60, cs % 100);
    }

    @Override
    protected List<String> getScoreboardLines(Player viewer) {
        if (!getState().isRunning() || circuit == null) return defaultScoreboardLines(viewer);
        UUID id = viewer.getUniqueId();
        List<String> l = new ArrayList<>();
        l.add(api.tr(id, "fmc.sb.circuit", circuit.getDisplayName()));
        Racer me = racers.get(id);
        if (me != null) {
            List<Racer> rank = ranking();
            l.add(api.tr(id, "fmc.sb.position", rank.indexOf(me) + 1, rank.size()));
            l.add(api.tr(id, "fmc.sb.lap", Math.min(me.getLapsCompleted() + 1, circuit.getLaps()), circuit.getLaps()));
            l.add(api.tr(id, "fmc.sb.last", fmt(me.getLastLapMs())));
            l.add(api.tr(id, "fmc.sb.best", fmt(me.getBestLapMs())));
            long t = 0;
            if (raceLive) {
                if (me.isFinished()) t = me.getFinishMs();
                else if (phase == Phase.QUALI) t = me.isQualiDone() ? me.getQualiMs() : System.currentTimeMillis() - me.getLapStartMs();
                else t = System.currentTimeMillis() - raceStartMs;
            }
            l.add(api.tr(id, "fmc.sb.time", fmt(t)));
            l.add(api.tr(id, "fmc.sb.weather", api.tr(id, "fmc.weather." + weather.toLowerCase(Locale.ROOT))));
            if (phase == Phase.QUALI) l.add(api.tr(id, "fmc.sb.quali"));
            var held = powerups.held(id);
            if (held != null) l.add(api.tr(id, "fmc.sb.item", api.tr(id, "fmc.pu." + held.name().toLowerCase(Locale.ROOT))));
        } else {
            l.add(api.tr(id, "fmc.sb.time", fmt(raceLive && phase == Phase.RACE ? System.currentTimeMillis() - raceStartMs : 0)));
        }
        return l;
    }

    // ── State capture (reconnect) ─────────────────────────────────────────────

    @Override
    protected PlayerGameState capturePlayerState(Player player) {
        PlayerGameState s = new PlayerGameState();
        s.inventory = player.getInventory().getContents().clone();
        s.armor = player.getInventory().getArmorContents().clone();
        s.health = player.getHealth();
        s.maxHealth = 20;
        s.location = player.getLocation();
        s.effects = new ArrayList<>(player.getActivePotionEffects());
        return s;
    }

    @Override
    protected void restorePlayerState(Player player, PlayerGameState snapshot) {
        Racer r = racers.get(player.getUniqueId());
        if (r != null && wrapping) nl.kmc.core.Ghosts.finished(player);
        else if (r != null && circuit != null) respawnAtSafe(r, player);
        player.setHealth(Math.min(snapshot.health, snapshot.maxHealth));
    }

    @Override
    protected ArenaValidator getArenaValidator() {
        return new ArenaValidator() {
            @Override public String getGameName() { return "Formula MC"; }
            @Override public ValidationResult validate() {
                ValidationResult r = new ValidationResult();
                Circuit c = plugin.getCircuitManager().pick();
                if (c == null) {
                    r.addError("Formula MC: geen circuit klaar. " + problemsText());
                }
                return r;
            }
        };
    }

    private String problemsText() {
        var mgr = plugin.getCircuitManager();
        if (mgr.all().isEmpty()) return "Maak er een met /fmc create <id>.";
        StringBuilder sb = new StringBuilder();
        for (Circuit c : mgr.all().values()) sb.append(c.getId()).append(": ").append(c.problems()).append(" ");
        return sb.toString();
    }

    // ── Listener API ──────────────────────────────────────────────────────────

    public boolean isRaceBoat(Entity e) {
        return e.getPersistentDataContainer().has(new NamespacedKey(plugin, BOAT_TAG),
                org.bukkit.persistence.PersistentDataType.STRING);
    }

    public boolean isRacing(UUID uuid) {
        Racer r = racers.get(uuid);
        return getState().isRunning() && r != null && !r.isFinished();
    }

    public boolean hasRacer(UUID uuid) { return racers.containsKey(uuid); }

    /** Right-click with a power-up item (RaceListener). */
    public void usePowerup(Player p) {
        Racer r = racers.get(p.getUniqueId());
        if (r == null || !raceLive || phase != Phase.RACE || r.isFinished()) return;
        powerups.use(p, r, ranking(), Bukkit::getPlayer, System.currentTimeMillis());
    }

    /** Right-click on the podium (RaceListener). */
    public boolean spray(Player p) { return show != null && show.spray(p); }

    /** For a look at it without a race: the planes, or the safety car in front of the leader. @return false when that cannot be done now */
    public boolean demo(String what) {
        if (show == null || !getState().isRunning()) return false;
        switch (what) {
            case "planes" -> show.planes();
            case "safety" -> { if (phase != Phase.RACE || wrapping || show.route() == null || show.safetyCarOut()) return false; show.safetyCar(far.isEmpty() ? 0 : Collections.max(far.values())); }
            default -> { return false; }
        }
        return true;
    }

    /** A racer leaves the server: his boat goes with him, he gets a new one when he is back. */
    public void onQuit(Player p) {
        Racer r = racers.get(p.getUniqueId());
        if (r == null) return;
        removeBoat(r);
        if (show != null) show.drive.stop(r.getUuid());
        r.setLastPoll(null);
    }

    public boolean isPowerupItem(org.bukkit.inventory.ItemStack item) { return powerups.isPowerupItem(item); }

    public String getWeather() { return weather; }

    public Map<UUID, Racer> getRacers() { return Collections.unmodifiableMap(racers); }
}
