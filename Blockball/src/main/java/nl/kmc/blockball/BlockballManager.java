package nl.kmc.blockball;

import net.kyori.adventure.text.Component;
import nl.kmc.blockball.BallPhysics.Box;
import nl.kmc.blockball.MatchLogic.*;
import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.GamePlayerUtil;
import nl.kmc.game.api.arcade.ArcadeGameManager;
import nl.kmc.game.api.arcade.ArcadeLogic.Cooldowns;
import nl.kmc.game.api.arcade.ArcadeLogic.Region;
import nl.kmc.game.api.arcade.ArenaConfig;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * Blockball: 4 against 4 on a field with a logical ball. {@link BallPhysics} is the truth, the block display
 * only follows it. Teams are paired into heats; as many heats are played at the same time as there are
 * fields, and the next wave starts when they are finished. Points come from the match result (win, draw,
 * loss) and are booked once per match.
 */
public final class BlockballManager extends ArcadeGameManager {

    // ── Field definition (from the arena config) ──────────────────────────────

    record FieldDef(String id, Region bounds, Region goalA, Region goalB, Location ball,
                    List<Location> spawnsA, List<Location> spawnsB) {}

    private static Box box(Region r) { return new Box(r.minX(), r.minY(), r.minZ(), r.maxX(), r.maxY(), r.maxZ()); }

    // ── A match in progress ───────────────────────────────────────────────────

    static final class PlayerStat { int goals, assists, shots, passes, saves, catches; }

    static final class Match {
        final int id;
        final FieldDef field;
        final String teamA, teamB;                  // teamB may be null (bye)
        final BallPhysics ball;
        final Box goalA, goalB;
        final MatchState state;
        final TouchTracker touches = new TouchTracker();
        final Set<UUID> sideA = new LinkedHashSet<>(), sideB = new LinkedHashSet<>();
        final Map<UUID, PlayerStat> stats = new HashMap<>();
        BlockDisplay display;
        final BallTrail trail = new BallTrail(40);             // the last ~2.5 s of the ball, for the goal replay
        BlockDisplay replayDisplay;
        List<BallTrail.Point> replayPath;
        long replayStart, replayTicks;
        Quaternionf spin = new Quaternionf();
        long remaining;                             // ticks of regular time (or overtime) left
        long resetAt = -1;                          // when the ball goes back to the centre after a goal
        long kickoffAt;                             // the ball is frozen until then
        boolean goalLocked;
        boolean ended;
        boolean started;                            // the ball has been released after the kick-off countdown
        int lastCountdown = -1;
        UUID keeperA, keeperB;                      // goalkeepers (null = none)
        UUID holder;                                // the keeper who holds the ball right now
        long holdUntil;
        Box zoneA, zoneB;                           // where a keeper may use his hands
        final Map<UUID, UUID> keeperVotes = new HashMap<>();   // voter -> chosen team mate
        long keeperDeadline;                        // the vote closes here
        boolean keepersSet;
        final Map<UUID, double[]> kickedFrom = new HashMap<>();   // where somebody last played the ball
        UUID ahead;                                 // who scored the goal that put a team in front
        BallShow ballShow;
        MatchShow show;
        Cars cars;                                  // only in the variant with cars
        Penalties pens;                             // only when it was still level after overtime
        boolean shootout;
        long slowUntil;                             // slow motion after an overhead kick
        long darkAt = -1, darkUntil = -1;           // the power cut
        final int[] behind = new int[2];            // the most goals a side was behind

        Match(int id, FieldDef field, String a, String b, BallPhysics ball, MatchState state) {
            this.id = id; this.field = field; this.teamA = a; this.teamB = b; this.ball = ball; this.state = state;
            this.goalA = box(field.goalA());
            this.goalB = box(field.goalB());
        }

        int sideOf(UUID id) { return sideA.contains(id) ? 0 : sideB.contains(id) ? 1 : -1; }
        String team(int side) { return side == 0 ? teamA : teamB; }
        PlayerStat stat(UUID id) { return stats.computeIfAbsent(id, k -> new PlayerStat()); }
        Box zone(int side) { return side == 0 ? zoneA : zoneB; }
    }

    // ── State ─────────────────────────────────────────────────────────────────

    private final BlockballPlugin plugin;
    private List<FieldDef> fields = new ArrayList<>();
    private List<List<Heat>> waves = new ArrayList<>();
    private int waveIndex = -1;
    private final List<Match> matches = new ArrayList<>();
    private final Map<UUID, Match> matchOf = new HashMap<>();
    private final Table table = new Table();
    private final Map<UUID, PlayerStat> totals = new HashMap<>();
    private final Cooldowns cooldowns = new Cooldowns();
    private final Map<UUID, Long> sneakSince = new HashMap<>();
    private final Map<UUID, Double> yawTurn = new HashMap<>();             // how fast a player is turning (degrees per move), smoothed: a flick curls the ball
    private final Map<UUID, Integer> keeperStints = new HashMap<>();
    private final Map<UUID, Long> sprinted = new HashMap<>();               // when somebody last sprinted
    private final Map<UUID, Long> sliding = new HashMap<>();                // until when somebody slides
    private final Map<UUID, Vector> slideWay = new HashMap<>();
    private final List<Newspaper> papers = new ArrayList<>();
    private final nl.kmc.kmccore.fx.Effects effects;
    private Crowd crowd;
    enum Variant { NORMAL, MIST, CARS }
    private Variant variant = Variant.NORMAL;
    private static final NamespacedKey SLOW = new NamespacedKey("blockball", "slow");
    private final Boolean[] pushes = new Boolean[1];
    private long nextWaveAt = -1;
    private int matchCounter;
    private final java.util.Random rnd = new java.util.Random();

    public BlockballManager(BlockballPlugin plugin, GameRegistration reg, StatisticsService stats, ArenaConfig arena) {
        super(plugin, reg, stats, arena);
        this.plugin = plugin;
        this.effects = new nl.kmc.kmccore.fx.Effects(plugin, () -> tournamentPaused());
    }

    // ── Config ────────────────────────────────────────────────────────────────

    private int cfgInt(String p, int d) { return gamePlugin.getConfig().getInt(p, d); }
    private double cfgDouble(String p, double d) { return gamePlugin.getConfig().getDouble(p, d); }
    private boolean cfgBool(String p, boolean d) { return gamePlugin.getConfig().getBoolean(p, d); }

    /** The fields as configured; every problem found is added to {@code problems}. */
    List<FieldDef> loadFields(List<String> problems) {
        List<FieldDef> out = new ArrayList<>();
        Map<String, Region> bounds = arena.regions("fields");
        Map<String, Region> ga = arena.regions("goal_a"), gb = arena.regions("goal_b");
        for (var en : bounds.entrySet()) {
            String id = en.getKey();
            Region f = en.getValue();
            Region a = ga.get(id), b = gb.get(id);
            Location ball = arena.loc("ball." + id);
            List<Location> sa = arena.locs("spawns_a." + id), sb = arena.locs("spawns_b." + id);
            int before = problems == null ? 0 : problems.size();
            if (a == null) add(problems, "veld " + id + ": geen doel A (/blockball goal " + id + " a)");
            if (b == null) add(problems, "veld " + id + ": geen doel B (/blockball goal " + id + " b)");
            if (ball == null) add(problems, "veld " + id + ": geen bal-spawn (/blockball ball " + id + ")");
            if (sa.isEmpty()) add(problems, "veld " + id + ": geen spawns voor team A (/blockball fspawn " + id + " a)");
            if (sb.isEmpty()) add(problems, "veld " + id + ": geen spawns voor team B (/blockball fspawn " + id + " b)");
            if (a != null && b != null) {
                if (!inside(f, a) || !inside(f, b)) add(problems, "veld " + id + ": een doel ligt buiten het veld");
                if (overlaps(a, b)) add(problems, "veld " + id + ": de doelen overlappen");
            }
            if (ball != null && !f.contains(ball.getX(), ball.getY(), ball.getZ()))
                add(problems, "veld " + id + ": de bal-spawn ligt buiten het veld");
            if (f.sizeX() < 8 || f.sizeZ() < 8) add(problems, "veld " + id + ": het veld is te klein (minimaal 8 x 8)");
            if (problems == null || problems.size() == before) out.add(new FieldDef(id, f, a, b, ball, sa, sb));
        }
        out.sort(Comparator.comparing(FieldDef::id));
        return out;
    }

    private static void add(List<String> l, String s) { if (l != null) l.add(s); }

    private static boolean inside(Region outer, Region in) {
        return in.minX() >= outer.minX() - 1e-6 && in.maxX() <= outer.maxX() + 1e-6
                && in.minZ() >= outer.minZ() - 1e-6 && in.maxZ() <= outer.maxZ() + 1e-6;
    }

    private static boolean overlaps(Region a, Region b) {
        return a.minX() < b.maxX() && a.maxX() > b.minX() && a.minZ() < b.maxZ() && a.maxZ() > b.minZ();
    }

    // ── Hooks ─────────────────────────────────────────────────────────────────

    @Override protected String titleColored() { return "§a§lBLOCKBALL"; }
    @Override protected String introSubKey() { return "@blockball.intro-sub"; }
    @Override protected List<String> tutorialKeys() {
        return List.of("@blockball.tut.1", "@blockball.tut.2", "@blockball.tut.3", "@blockball.tut.4");
    }

    @Override
    protected List<String> arenaProblems() {
        List<String> p = new ArrayList<>();
        if (arena.world() == null) p.add("geen arena-wereld (/blockball world)");
        if (arena.regions("fields").isEmpty()) p.add("geen velden (/blockball field add <id>)");
        loadFields(p);
        if (arena.locs("spawns").isEmpty()) p.add("geen wachtplek voor teams die niet spelen (/blockball spawn add)");
        return p;
    }

    @Override
    protected List<Location> spawnPoints() {
        List<Location> s = arena.locs("spawns");
        if (!s.isEmpty()) return s;
        List<Location> fallback = new ArrayList<>();
        for (FieldDef f : loadFields(null)) if (f.ball() != null) fallback.add(f.ball());
        return fallback;
    }

    @Override
    protected Location flyoverCenter() {
        List<FieldDef> f = loadFields(null);
        if (f.isEmpty()) return null;
        World w = arena.world();
        double x = 0, y = 0, z = 0;                       // the middle of all fields
        for (FieldDef d : f) { x += d.bounds().centerX(); y += d.bounds().maxY(); z += d.bounds().centerZ(); }
        return w == null ? null : new Location(w, x / f.size(), y / f.size() + 8, z / f.size());
    }

    // ── Preparation / waves ───────────────────────────────────────────────────

    @Override
    protected void prepareGame() {
        fields = loadFields(null);
        matches.clear();
        matchOf.clear();
        totals.clear();
        cooldowns.clear();
        sneakSince.clear();
        sprinted.clear();
        turnedAt.clear();
        endSlides();
        variant = Variant.NORMAL;
        matchCounter = 0;
        waveIndex = -1;
        nextWaveAt = -1;
        waves = cfgBool("match.round-robin", true) ? MatchLogic.planRoundRobin(activeTeams(), fields.size())
                                                     : MatchLogic.plan(activeTeams(), fields.size());
    }

    @Override
    protected void beginPlay() {
        World w = arena.world();
        List<Location> seats = arena.locs("crowd");
        if (w != null && !seats.isEmpty() && cfgBool("show.crowd", true)) {
            Location mid = new Location(w, 0, 0, 0);
            for (Location l : seats) mid.add(l.getX() / seats.size(), l.getY() / seats.size(), l.getZ() / seats.size());
            crowd = new Crowd(seats, mid);
            crowd.wave(null, 2);
            crowd.sing(0);
        }
        startWave(0);
    }

    /** Every wave is an ordinary one, one in the mist, or one in small cars. */
    private Variant pickVariant(int w) {
        String f = gamePlugin.getConfig().getString("variants.force", "");
        for (Variant v : Variant.values()) if (v.name().equalsIgnoreCase(f)) return v;
        if (w == 0) return Variant.NORMAL;                                 // first everybody learns the ordinary game
        int r = rnd.nextInt(100), cars = cfgInt("variants.cars-chance", 15);
        return r < cars ? Variant.CARS : r < cars + cfgInt("variants.mist-chance", 15) ? Variant.MIST : Variant.NORMAL;
    }

    private void startWave(int w) {
        waveIndex = w;
        nextWaveAt = -1;
        papers.forEach(Newspaper::remove);
        papers.clear();
        variant = pickVariant(w);
        matches.removeIf(m -> m.ended);
        // everybody who is not playing waits at the waiting spot
        List<Location> wait = arena.locs("spawns");
        int slot = 0;
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            matchOf.remove(id);
            if (!wait.isEmpty()) GamePlayerUtil.safeTeleport(p, spreadAround(wait.get(slot % wait.size()), slot / Math.max(1, wait.size())));
            slot++;
        }
        List<Heat> heats = waves.get(w);
        for (int i = 0; i < heats.size(); i++) {
            Heat h = heats.get(i);
            if (h.bye()) { byeFor(h.a()); continue; }
            startMatch(fields.get(i % fields.size()), h.a(), h.b());
        }
        for (Player v : Bukkit.getOnlinePlayers()) {
            if (!isParticipant(v.getUniqueId())) continue;
            v.sendMessage(api.tr(v.getUniqueId(), "blockball.wave", w + 1, waves.size(), matches.size()));
            if (variant == Variant.CARS) v.sendMessage(api.tr(v.getUniqueId(), "blockball.variant.cars"));
            if (variant == Variant.MIST) v.sendMessage(api.tr(v.getUniqueId(), "blockball.variant.mist"));
        }
        if (matches.isEmpty()) scheduleNext();
    }

    private void byeFor(String team) {
        int pts = cfgInt("table.draw", 1);                     // no opponent counts as a draw in the table
        table.record(team, pts, 0, 0, false);
        for (UUID m : membersOf(team)) {
            Player p = Bukkit.getPlayer(m);
            if (p != null) p.sendMessage(api.tr(m, "blockball.bye"));
        }
    }

    private void startMatch(FieldDef f, String a, String b) {
        World w = arena.world();
        if (w == null) return;
        BallPhysics.Config pc = new BallPhysics.Config();
        // a big, lively ball that rolls on and bounces off the floor and the walls (the physics.* keys)
        pc.maxSpeed = cfgDouble("physics.max-speed", 30);
        pc.gravity = cfgDouble("physics.gravity", 18);
        pc.groundFriction = cfgDouble("physics.ground-friction", 0.4);
        pc.airDrag = cfgDouble("physics.air-drag", 0.04);
        pc.bounce = cfgDouble("physics.bounce", 0.78);
        pc.wallBounce = cfgDouble("physics.wall-bounce", 0.88);
        pc.radius = cfgDouble("physics.radius", 0.6);
        Box fb = box(f.bounds());
        double by = Math.max(f.ball().getY(), fb.minY() + pc.radius);
        BallPhysics ball = new BallPhysics(fb, f.ball().getX(), by, f.ball().getZ(), pc);
        for (Box x : BallPhysics.endZoneBlockers(fb, box(f.goalA()))) ball.addBlocker(x);
        for (Box x : BallPhysics.endZoneBlockers(fb, box(f.goalB()))) ball.addBlocker(x);

        Match m = new Match(++matchCounter, f, a, b, ball,
                new MatchState(cfgInt("match.first-to", 3), cfgBool("match.overtime.enabled", true)));
        m.remaining = cfgInt("match.time-limit-seconds", 300) * 20L;
        int voteSeconds = variant == Variant.CARS ? 0 : keeperVoteSeconds();
        m.keeperDeadline = ticks + voteSeconds * 20L;
        m.kickoffAt = m.keeperDeadline + cfgInt("match.kickoff-seconds", 4) * 20L;
        ball.setFrozen(true);

        int perTeam = Math.max(1, cfgInt("match.players-per-team", 4));
        for (int side = 0; side < 2; side++) {
            String team = side == 0 ? a : b;
            List<Location> spawns = side == 0 ? f.spawnsA() : f.spawnsB();
            int n = 0;
            for (UUID id : membersOf(team)) {
                Player p = Bukkit.getPlayer(id);
                if (p == null || n >= perTeam) continue;
                (side == 0 ? m.sideA : m.sideB).add(id);
                matchOf.put(id, m);
                GamePlayerUtil.safeTeleport(p, spreadAround(spawns.get(n % spawns.size()), n / spawns.size()));
                p.setGameMode(GameMode.ADVENTURE);
                p.getInventory().clear();
                n++;
            }
        }
        if (variant == Variant.CARS) {
            m.keepersSet = true;                                             // nobody has hands in a car
            List<Box> walls = BallPhysics.endZoneBlockers(fb, box(f.goalA()));
            walls.addAll(BallPhysics.endZoneBlockers(fb, box(f.goalB())));
            m.cars = new Cars(w, fb, walls);
            for (UUID id : concat(m.sideA, m.sideB)) seat(m, id);
        } else beginKeeperVote(m);
        spawnDisplay(m);
        m.ballShow = new BallShow(w, ball);
        m.show = new MatchShow(w, fb, m.goalA, m.goalB, paint(a), paint(b), effects);
        if (cfgBool("show.banners", true)) m.show.banners(new String[]{teamName(a), teamName(b)});
        if (cfgBool("show.entry-lights", true)) m.show.entry((int) Math.min(200, Math.max(60, m.kickoffAt - ticks)));
        if (variant == Variant.MIST) m.show.mist();
        if (rnd.nextInt(100) < cfgInt("show.power-cut-chance", 35)) m.darkAt = m.kickoffAt + 400 + rnd.nextInt(900);
        matches.add(m);
        for (UUID id : concat(m.sideA, m.sideB)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            p.sendTitle(api.tr(id, variant == Variant.CARS ? "blockball.variant.cars-title" : variant == Variant.MIST ? "blockball.variant.mist-title" : "blockball.match.title"),
                    api.tr(id, "blockball.match.sub", teamName(a), teamName(b)), 5, 60, 10);
        }
    }

    private Material paint(String team) { return nl.kmc.kmccore.fx.Boxes.concrete(teamColor(team)); }

    /** In his own car, at his own place. */
    private void seat(Match m, UUID id) {
        Player p = Bukkit.getPlayer(id);
        if (p != null && isActive(id)) m.cars.mount(p, paint(m.team(m.sideOf(id))), placeOf(m, id));
    }

    /** His own place on his own half. */
    private Location placeOf(Match m, UUID id) {
        boolean a = m.sideOf(id) == 0;
        List<Location> sp = a ? m.field.spawnsA() : m.field.spawnsB();
        int i = Math.max(0, new ArrayList<>(a ? m.sideA : m.sideB).indexOf(id));
        return spreadAround(sp.get(i % sp.size()), i / sp.size());
    }

    /** One blast of the whistle for the start, two for a goal, three at the end. */
    private void whistle(Match m, int times) {
        World w = arena.world();
        if (w == null || !cfgBool("show.whistle", true)) return;
        Location at = new Location(w, m.field.bounds().centerX(), m.field.bounds().centerY(), m.field.bounds().centerZ());
        for (int i = 0; i < times; i++) for (int k = 0; k < (i == times - 1 ? 6 : 3); k++) {
            float pitch = k % 2 == 0 ? 1.9f : 1.75f;                         // the pea in a referee's whistle
            effects.later(1 + i * 9 + k * 2, () -> w.playSound(at, Sound.BLOCK_NOTE_BLOCK_FLUTE, SoundCategory.RECORDS, 3f, pitch));
        }
    }

    @Override
    protected void onPlayerLeft(UUID id) {
        Match m = matchOf.get(id);
        Player p = Bukkit.getPlayer(id);
        if (p != null) slow(p, false);
        sliding.remove(id);
        if (m == null) return;
        if (m.cars != null) m.cars.remove(id);
        if (m.pens != null) m.pens.gone(id);
    }

    @Override
    protected Location respawnLocation(Player p) {
        UUID id = p.getUniqueId();
        Match m = matchOf.get(id);
        if (m == null || m.ended) return super.respawnLocation(p);
        List<Location> sp = m.sideOf(id) == 0 ? m.field.spawnsA() : m.field.spawnsB();
        return sp.get(Math.abs(id.hashCode()) % sp.size());
    }

    /** Back after a lost connection: on the field again, also when the team's match began while he was away. */
    @Override
    protected boolean onPlayerReturn(Player p) {
        UUID id = p.getUniqueId();
        String team = teamId(id);
        int perTeam = Math.max(1, cfgInt("match.players-per-team", 4));
        if (!matchOf.containsKey(id)) for (Match m : matches) {
            Set<UUID> side = m.ended ? null : team.equals(m.teamA) ? m.sideA : team.equals(m.teamB) ? m.sideB : null;
            if (side == null || side.size() >= perTeam) continue;
            side.add(id);
            matchOf.put(id, m);
            break;
        }
        respawnNow(p);
        Match m = matchOf.get(id);
        if (m != null && !m.ended && m.cars != null) seat(m, id);
        return true;
    }

    private static List<UUID> concat(Set<UUID> a, Set<UUID> b) {
        List<UUID> l = new ArrayList<>(a);
        l.addAll(b);
        return l;
    }

    // ── Ball display ──────────────────────────────────────────────────────────

    private void spawnDisplay(Match m) {
        World w = arena.world();
        Location at = new Location(w, m.ball.x, m.ball.y, m.ball.z);
        Material mat = Material.matchMaterial(gamePlugin.getConfig().getString("ball.material", "WHITE_CONCRETE"));
        if (mat == null || !mat.isBlock()) mat = Material.WHITE_CONCRETE;
        final Material material = mat;
        float size = (float) (cfgDouble("physics.radius", 0.6) * 2);
        m.display = w.spawn(at, BlockDisplay.class, d -> {
            d.setBlock(material.createBlockData());
            d.setPersistent(false);
            d.setTeleportDuration(2);
            d.setInterpolationDuration(2);
            d.setGlowing(true);
            d.setTransformation(new org.bukkit.util.Transformation(new Vector3f(-size / 2, -size / 2, -size / 2),
                    new Quaternionf(), new Vector3f(size, size, size), new Quaternionf()));
        });
    }

    private void updateDisplay(Match m, double travelled, Vector axis) {
        if (m.display == null || !m.display.isValid()) return;
        float size = (float) (m.ball.cfg.radius * 2);
        if (travelled > 0.001 && axis != null) {
            Quaternionf q = new Quaternionf().rotateAxis((float) (travelled / m.ball.cfg.radius),
                    (float) axis.getX(), 0f, (float) axis.getZ());
            m.spin = q.mul(m.spin).normalize();
        }
        // rotate around the middle of the cube: the translation undoes what the rotation does to the corner
        Vector3f shift = m.spin.transform(new Vector3f(-size / 2, -size / 2, -size / 2), new Vector3f());
        m.display.setTransformation(new org.bukkit.util.Transformation(
                shift, new Quaternionf(m.spin), new Vector3f(size, size, size), new Quaternionf()));
        m.display.teleport(new Location(m.display.getWorld(), m.ball.x, m.ball.y, m.ball.z));
    }

    // ── Controls ──────────────────────────────────────────────────────────────

    @EventHandler
    public void onTurn(org.bukkit.event.player.PlayerMoveEvent e) {
        if (!live || e.getTo() == null) return;
        double d = e.getTo().getYaw() - e.getFrom().getYaw();
        while (d > 180) d -= 360;
        while (d < -180) d += 360;
        if (Math.abs(d) > 70) return;                                       // put down somewhere else, not turned
        UUID id = e.getPlayer().getUniqueId();
        yawTurn.put(id, turning(id) * 0.5 + d * 0.5);                        // keeps a short memory of the turning
        turnedAt.put(id, ticks);
    }

    /** How fast he is turning now; who stands still sends nothing, so an old turn is over. */
    private double turning(UUID id) { return ticks - turnedAt.getOrDefault(id, -100L) > 4 ? 0 : yawTurn.getOrDefault(id, 0.0); }
    private final Map<UUID, Long> turnedAt = new HashMap<>();

    @EventHandler
    public void onSprint(org.bukkit.event.player.PlayerToggleSprintEvent e) { sprinted.put(e.getPlayer().getUniqueId(), ticks); }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent e) {
        if (e.isSneaking()) { sneakSince.put(e.getPlayer().getUniqueId(), ticks); slide(e.getPlayer()); }
        else sneakSince.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onClick(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !live || !getState().isRunning()) return;
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        Match m = matchOf.get(id);
        if (m == null || m.ended) return;
        Action a = e.getAction();
        boolean left = a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK;
        boolean right = a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK;
        if (!left && !right) return;
        e.setCancelled(true);
        if (!isActive(id) || m.ball.frozen()) return;
        strike(p, m, left);
    }

    // ── Sliding ───────────────────────────────────────────────────────────────

    /** Sprint and then sneak: a slide that takes the ball along. */
    private void slide(Player p) {
        UUID id = p.getUniqueId();
        Match m = matchOf.get(id);
        if (!live || m == null || m.ended || m.cars != null || m.pens != null || !m.started || !isActive(id) || !cfgBool("tricks.slide", true)) return;
        if (!p.isSprinting() && ticks - sprinted.getOrDefault(id, -100L) > 4 || !p.isOnGround() || !cooldowns.ready(id + ":slide", ticks)) return;
        cooldowns.start(id + ":slide", ticks, cfgInt("tricks.slide-cooldown-ticks", 50));
        Vector way = p.getLocation().getDirection().setY(0);
        if (way.lengthSquared() < 1e-4) return;
        way.normalize();
        sliding.put(id, ticks + 14);
        slideWay.put(id, way);
        push(p, way.getX() * 0.85, 0.08, way.getZ() * 0.85);
        p.setPose(org.bukkit.entity.Pose.SWIMMING, true);
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_GRAVEL_BREAK, 0.9f, 0.8f);
    }

    /** A push that does not stop the movement he already has. */
    private void push(Player p, double x, double y, double z) {
        if (pushes[0] == null) pushes[0] = nl.kmc.kmccore.fx.Impulse.works(gamePlugin.getLogger());
        if (pushes[0]) nl.kmc.kmccore.fx.Impulse.send(p, x, y, z); else p.setVelocity(p.getVelocity().add(new Vector(x, y, z)));
    }

    private void tickSlides() {
        for (UUID id : List.copyOf(sliding.keySet())) {
            Player p = Bukkit.getPlayer(id);
            Match m = matchOf.get(id);
            if (p == null || m == null || m.ended || ticks >= sliding.get(id) || !isActive(id)) { stand(id); continue; }
            Location l = p.getLocation();
            p.getWorld().spawnParticle(Particle.BLOCK, l, 5, 0.3, 0.05, 0.3, 0.05, l.clone().subtract(0, 0.5, 0).getBlock().getType().isAir() ? Material.DIRT.createBlockData() : l.clone().subtract(0, 0.5, 0).getBlock().getBlockData());
            if (m.ball.frozen() || m.holder != null || Math.hypot(m.ball.x - l.getX(), m.ball.z - l.getZ()) > 1.9 || m.ball.y - l.getY() > 1.5) continue;
            Vector way = slideWay.get(id);
            hitBall(m, p, way.getX(), way.getZ(), cfgDouble("tricks.slide-power", 15), 1.6, 0, true);
            stand(id);
        }
    }

    private void stand(UUID id) {
        sliding.remove(id);
        slideWay.remove(id);
        Player p = Bukkit.getPlayer(id);
        if (p != null) p.setPose(org.bukkit.entity.Pose.STANDING, false);
    }

    private void endSlides() { for (UUID id : List.copyOf(sliding.keySet())) stand(id); }

    // ── Slow motion ───────────────────────────────────────────────────────────

    private static final org.bukkit.attribute.Attribute[] SLOWED = {org.bukkit.attribute.Attribute.MOVEMENT_SPEED, org.bukkit.attribute.Attribute.GRAVITY};

    private void slow(Player p, boolean on) {
        for (var what : SLOWED) {
            var a = p.getAttribute(what);
            if (a == null) continue;
            a.removeModifier(SLOW);
            if (on) a.addTransientModifier(new org.bukkit.attribute.AttributeModifier(SLOW, what == org.bukkit.attribute.Attribute.GRAVITY ? -0.9 : -0.6, org.bukkit.attribute.AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        }
    }

    private void slowMotion(Match m, boolean on) {
        m.slowUntil = on ? ticks + cfgInt("tricks.slow-motion-ticks", 30) : 0;
        for (UUID id : concat(m.sideA, m.sideB)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            slow(p, on);
            if (on) p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.5f, 0.6f);
        }
    }

    /** Everything that happens when somebody plays the ball: direction, curl, who it was, and his tail of light. */
    private void hitBall(Match m, Player p, double dx, double dz, double power, double lift, double curl, boolean shot) {
        UUID id = p.getUniqueId();
        int side = m.sideOf(id);
        if (cfgBool("tricks.one-two", true) && m.touches.oneTwo(id.toString(), side, ticks, cfgInt("tricks.one-two-seconds", 3) * 20L)) {
            power *= cfgDouble("tricks.one-two-boost", 1.35);
            UUID mate = UUID.fromString(m.touches.last().player());
            for (UUID who : List.of(id, mate)) { Player q = Bukkit.getPlayer(who); if (q != null) actionBar(q, api.tr(who, "blockball.trick.one-two")); }
            p.getWorld().playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.8f);
            effects.shockwave(new Location(p.getWorld(), m.ball.x, m.field.bounds().minY() + 0.05, m.ball.z), 2.2, 10, paint(m.team(side)));
        }
        m.ball.kick(dx, dz, power, lift);
        m.ball.setSpin(curl);
        m.touches.touch(id.toString(), side, ticks, !shot);
        m.kickedFrom.put(id, new double[]{m.ball.x, m.ball.z});
        m.ballShow.touched(paint(m.team(side)));
        if (m.pens != null) { m.pens.played(id); return; }
        PlayerStat s = m.stat(id);
        if (shot) s.shots++; else s.passes++;
    }

    /** The ball is too far away for his hands, but his arms grow: a dive at a shot on his goal. */
    private boolean dive(Player p, Match m, int side, UUID id, double dist) {
        if (!cfgBool("tricks.dive", true) || dist > cfgDouble("tricks.dive-reach", 5.2) || m.ball.y > p.getLocation().getY() + 3.4 || m.ball.speed() < 5 || !cooldowns.ready(id + ":dive", ticks)) return false;
        Region g = ownGoal(m, side);
        if (!KeeperLogic.headingTo(m.ball.x, m.ball.z, m.ball.vx, m.ball.vz, g.centerX(), g.centerZ())) return false;
        cooldowns.start(id + ":dive", ticks, cfgInt("tricks.dive-cooldown-ticks", 60));
        m.ballShow.dive(p, paint(m.team(side)));
        Vector to = new Vector(m.ball.x - p.getLocation().getX(), 0, m.ball.z - p.getLocation().getZ());
        if (to.lengthSquared() > 1e-4) { to.normalize(); push(p, to.getX() * 0.5, 0.25, to.getZ() * 0.5); }
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TRIDENT_RIPTIDE_1, 0.8f, 1.5f);
        actionBar(p, api.tr(id, "blockball.trick.dive"));
        if (!tryCatch(p, m, side, id)) punch(p, m, side, id, p.getLocation().getDirection().setY(0));
        return true;
    }

    private void strike(Player p, Match m, boolean kick) {
        UUID id = p.getUniqueId();
        if (m.cars != null || m.pens != null && !m.pens.may(id)) return;
        int side = m.sideOf(id);
        Location pl = p.getLocation();
        boolean keeper = isKeeper(m, id, side) && KeeperLogic.inZone(m.zone(side), pl.getX(), pl.getZ());

        // somebody holds the ball: only the keeper who holds it can do something with it
        if (m.holder != null) {
            if (id.equals(m.holder)) release(m, p, kick, false);
            return;
        }

        double dx = m.ball.x - pl.getX(), dz = m.ball.z - pl.getZ();
        double dist = Math.hypot(dx, dz);
        double range = cfgDouble("controls.range", 2.6) + (keeper ? cfgDouble("keeper.reach-bonus", 1.4) : 0);
        if (dist > range || Math.abs(m.ball.y - (pl.getY() + 0.9)) > 2.4) { if (keeper) dive(p, m, side, id, dist); return; }

        Vector look = p.getEyeLocation().getDirection().setY(0);
        if (look.lengthSquared() < 1e-4) look = new Vector(-Math.sin(Math.toRadians(pl.getYaw())), 0, Math.cos(Math.toRadians(pl.getYaw())));
        look.normalize();
        // aim mostly where you look, a little towards the ball so a kick from the side still works
        Vector toBall = new Vector(dx, 0, dz);
        if (toBall.lengthSquared() > 1e-4) toBall.normalize();
        boolean behind = dist > 0.4 && look.dot(toBall) < -0.2;
        float pitch = pl.getPitch();
        Tricks.Trick trick = Tricks.pick(kick, m.ball.y - pl.getY(), !p.isOnGround(), pitch, behind);
        if (behind && !(keeper ? trick == Tricks.Trick.OVERHEAD : cfgBool("tricks.enabled", true)) || trick == Tricks.Trick.NONE) return;
        if (!cfgBool("tricks.enabled", true)) trick = kick ? Tricks.Trick.KICK : Tricks.Trick.PASS;
        Vector dir = look.clone().multiply(0.8).add(toBall.clone().multiply(0.2));

        // the keeper uses his hands inside his own area: right-click catches, left-click punches away
        if (keeper && trick != Tricks.Trick.OVERHEAD) {
            if (!kick && tryCatch(p, m, side, id)) return;
            if (kick && punch(p, m, side, id, look)) return;
        }

        boolean charged = kick && p.isSneaking()
                && ticks - sneakSince.getOrDefault(id, ticks) >= cfgInt("controls.charge-ticks", 14);
        String key = id + (kick ? (charged ? ":shot" : ":kick") : ":pass");
        long cd = kick ? (charged ? cfgInt("controls.shot-cooldown-ticks", 24) : cfgInt("controls.kick-cooldown-ticks", 8))
                : cfgInt("controls.pass-cooldown-ticks", 6);
        if (!cooldowns.ready(key, ticks)) return;
        cooldowns.start(key, ticks, cd);

        double power, lift;
        if (!kick) { power = cfgDouble("controls.pass-power", 9); lift = cfgDouble("controls.pass-lift", 0.8); }
        else if (charged) { power = cfgDouble("controls.shot-power", 20); lift = cfgDouble("controls.shot-lift", 4.5); }
        else { power = cfgDouble("controls.kick-power", 13); lift = cfgDouble("controls.kick-lift", 3.0); }
        // where you look decides the loft: up lifts the ball into the air, down keeps it on the floor
        if (pitch < 0) lift += (-pitch / 90.0) * cfgDouble("controls.pitch-lift", 9);
        else if (pitch > 15) lift *= 0.3;
        // a shot that is flicked (turn the camera while you kick) curls: turning right curls to the right
        var key2 = p.getCurrentInput();
        double curl = kick && cfgBool("controls.curl-enabled", true) ? Tricks.curl(turning(id), (key2.isRight() ? 1 : 0) - (key2.isLeft() ? 1 : 0),
                cfgDouble("controls.curl-per-degree", 0.12), cfgDouble("controls.curl-per-strafe", 1.1), cfgDouble("controls.curl-dead-zone", 0.15)) : 0;
        switch (trick) {
            case HEADER -> { power = cfgDouble("tricks.header-power", 15); lift = Tricks.headerLift(pitch); dir = look.clone(); curl = 0; }
            case OVERHEAD -> { power = cfgDouble("tricks.overhead-power", 22); lift = 3; dir = look.clone().multiply(-1); curl = 0; }
            case HEEL -> { power = cfgDouble("tricks.heel-power", 11); lift = 1; dir = look.clone().multiply(-1); curl = 0; }
            case LOB -> { power = cfgDouble("tricks.lob-power", 9); lift = cfgDouble("tricks.lob-lift", 10.5); }
            default -> { }
        }
        hitBall(m, p, dir.getX(), dir.getZ(), power, lift, curl, kick);
        if (trick.ordinal() >= Tricks.Trick.LOB.ordinal()) actionBar(p, switch (trick) {
            case LOB -> api.tr(id, "blockball.trick.lob");
            case HEADER -> api.tr(id, "blockball.trick.header");
            case OVERHEAD -> api.tr(id, "blockball.trick.overhead");
            default -> api.tr(id, "blockball.trick.heel");
        });
        if (trick == Tricks.Trick.OVERHEAD) {
            if (m.pens == null) slowMotion(m, true);
            for (UUID o : concat(m.sideA, m.sideB)) { Player q = Bukkit.getPlayer(o); if (q != null) q.sendTitle(api.tr(o, "blockball.trick.overhead"), "§f" + p.getName(), 0, 24, 8); }
            charged = true;
        }
        World w = p.getWorld();
        w.playSound(pl, charged ? Sound.ENTITY_GENERIC_EXPLODE : Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK,
                charged ? 0.5f : 0.7f, charged ? 1.6f : 1.2f);
        w.spawnParticle(Particle.CRIT, m.ball.x, m.ball.y, m.ball.z, charged ? 12 : 5, 0.2, 0.2, 0.2, 0.1);
    }

    // ── Goalkeeper ────────────────────────────────────────────────────────────

    private boolean isKeeper(Match m, UUID id, int side) {
        return side >= 0 && id.equals(side == 0 ? m.keeperA : m.keeperB);
    }

    /** The own goal the ball is going to, from the keeper's point of view. */
    private Region ownGoal(Match m, int side) { return side == 0 ? m.field.goalA() : m.field.goalB(); }

    /** Is the ball, as it is now, a shot on this keeper's goal that an opponent just played? */
    private boolean isSaveNow(Match m, int side) {
        var last = m.touches.last();
        if (last == null) return false;
        Region g = ownGoal(m, side);
        boolean heading = KeeperLogic.headingTo(m.ball.x, m.ball.z, m.ball.vx, m.ball.vz, g.centerX(), g.centerZ());
        return KeeperLogic.isSave(last.side(), side, ticks - last.tick(),
                cfgInt("keeper.save-window-seconds", 3) * 20L, m.ball.speed(),
                cfgDouble("keeper.save-min-speed", 7), heading);
    }

    private void bookSave(Match m, Player p, UUID id) {
        if (m.pens == null) {                                                // in a shoot-out nothing is paid per save
            m.stat(id).saves++;
            totals.computeIfAbsent(id, k -> new PlayerStat()).saves++;
            act("save:" + m.id + ":" + ticks + ":" + id, id, "save");
        }
        p.sendTitle(api.tr(id, "blockball.keeper.save"), api.tr(id, "blockball.keeper.save-sub"), 0, 25, 8);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.8f, 1.6f);
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, m.ball.x, m.ball.y, m.ball.z, 10, 0.3, 0.3, 0.3, 0);
    }

    /** Right-click in the area: take a slow enough ball in the hands. */
    private boolean tryCatch(Player p, Match m, int side, UUID id) {
        if (!cooldowns.ready(id + ":catch", ticks)) return false;
        if (!KeeperLogic.canCatch(m.ball.speed(), cfgDouble("keeper.catch-max-speed", 18), m.ball.y,
                p.getLocation().getY(), 2.4)) return false;
        boolean save = isSaveNow(m, side);
        m.holder = id;
        m.holdUntil = ticks + cfgInt("keeper.hold-seconds", 5) * 20L;
        m.ball.setFrozen(true);
        m.touches.touch(id.toString(), side, ticks, false);
        m.stat(id).catches++;
        totals.computeIfAbsent(id, k -> new PlayerStat()).catches++;
        if (save) bookSave(m, p, id);
        actionBar(p, api.tr(id, "blockball.keeper.caught"));
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_CHAIN, 0.8f, 1.3f);
        return true;
    }

    /** Left-click in the area: a hard clearance, away from the goal. */
    private boolean punch(Player p, Match m, int side, UUID id, Vector look) {
        if (!cooldowns.ready(id + ":punch", ticks)) return false;
        cooldowns.start(id + ":punch", ticks, cfgInt("controls.kick-cooldown-ticks", 8));
        boolean save = isSaveNow(m, side);
        Region g = ownGoal(m, side);
        Vector away = new Vector(m.ball.x - g.centerX(), 0, m.ball.z - g.centerZ());
        if (away.lengthSquared() < 1e-4) away = look.clone(); else away.normalize();
        Vector dir = look.clone().multiply(0.6).add(away.multiply(0.4));
        m.ball.kick(dir.getX(), dir.getZ(), cfgDouble("keeper.punch-power", 15), cfgDouble("keeper.punch-lift", 4.0));
        m.touches.touch(id.toString(), side, ticks, false);
        if (save) bookSave(m, p, id);
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 0.8f, 1.3f);
        p.getWorld().spawnParticle(Particle.CRIT, m.ball.x, m.ball.y, m.ball.z, 8, 0.2, 0.2, 0.2, 0.1);
        return true;
    }

    /** Lets go of the ball: thrown (left-click), rolled (right-click) or forced when time or the area ran out. */
    private void release(Match m, Player p, boolean kick, boolean forced) {
        UUID id = m.holder;
        if (id == null) return;
        int side = m.sideOf(id);
        m.holder = null;
        m.ball.setFrozen(false);
        Vector look = p != null ? p.getEyeLocation().getDirection().setY(0) : new Vector(0, 0, 0);
        if (look.lengthSquared() < 1e-4) {
            Region g = ownGoal(m, side);
            look = new Vector(m.ball.x - g.centerX(), 0, m.ball.z - g.centerZ());
            if (look.lengthSquared() < 1e-4) look = new Vector(1, 0, 0);
        }
        look.normalize();
        boolean thrown = kick && !forced;
        double power = thrown ? cfgDouble("keeper.throw-power", 16) : cfgDouble("controls.pass-power", 9);
        double lift = thrown ? cfgDouble("keeper.throw-lift", 2.0) : cfgDouble("controls.pass-lift", 0.8);
        m.ball.kick(look.getX(), look.getZ(), power, lift);
        m.touches.touch(id.toString(), side, ticks, !thrown);
        cooldowns.start(id + ":catch", ticks, cfgInt("keeper.catch-cooldown-ticks", 40));
        if (p != null) p.getWorld().playSound(p.getLocation(), Sound.ENTITY_SNOWBALL_THROW, 0.8f, 1.0f);
    }

    /** The ball follows the keeper's hands; the hold ends when the time is up or he is no longer able to. */
    private void tickHold(Match m) {
        UUID id = m.holder;
        Player p = Bukkit.getPlayer(id);
        int side = m.sideOf(id);
        boolean bad = p == null || !isActive(id) || ticks >= m.holdUntil
                || !KeeperLogic.inZone(m.zone(side), p.getLocation().getX(), p.getLocation().getZ());
        if (bad) {
            if (p != null) actionBar(p, api.tr(id, "blockball.keeper.released"));
            release(m, p, false, true);
            return;
        }
        Location eye = p.getEyeLocation();
        Vector d = eye.getDirection().setY(0);
        if (d.lengthSquared() < 1e-4) d = new Vector(0, 0, 1);
        d.normalize().multiply(0.8);
        m.ball.x = eye.getX() + d.getX();
        m.ball.y = p.getLocation().getY() + 1.0;
        m.ball.z = eye.getZ() + d.getZ();
    }

    // ── Keepers are chosen by the team ──────────────────────────────────────────

    private int keeperVoteSeconds() {
        if (!"AUTO".equalsIgnoreCase(gamePlugin.getConfig().getString("keeper.mode", "AUTO"))) return 0;
        return Math.max(0, cfgInt("keeper.vote-seconds", 10));
    }

    private static final class KeeperHolder implements InventoryHolder {
        final Match match;
        final int side;
        Inventory inv;
        KeeperHolder(Match match, int side) { this.match = match; this.side = side; }
        @Override public Inventory getInventory() { return inv; }
    }

    /** Opens the "who is our keeper?" menu for every player of the match; the vote closes at the deadline. */
    private void beginKeeperVote(Match m) {
        if (keeperVoteSeconds() <= 0) { m.keeperDeadline = ticks; return; }
        int min = cfgInt("keeper.min-team-size", 2);
        for (int side = 0; side < 2; side++) {
            Set<UUID> team = side == 0 ? m.sideA : m.sideB;
            if (team.size() < min) continue;
            for (UUID voter : team) {
                Player p = Bukkit.getPlayer(voter);
                if (p == null) continue;
                KeeperHolder h = new KeeperHolder(m, side);
                h.inv = Bukkit.createInventory(h, 9, api.tr(voter, "blockball.keeper.menu"));
                int slot = 0;
                for (UUID cand : team) {
                    ItemStack head = new ItemStack(Material.PLAYER_HEAD);
                    if (head.getItemMeta() instanceof SkullMeta sm) {
                        sm.setOwningPlayer(Bukkit.getOfflinePlayer(cand));
                        sm.setDisplayName("§f§l" + nameOf(cand));
                        sm.setLore(List.of("§7" + api.tr(voter, "blockball.keeper.menu-click"),
                                "§8" + api.tr(voter, "blockball.keeper.menu-turns", keeperStints.getOrDefault(cand, 0))));
                        head.setItemMeta(sm);
                    }
                    h.inv.setItem(slot++, head);
                }
                ItemStack none = new ItemStack(Material.BARRIER);
                var nm = none.getItemMeta();
                nm.setDisplayName("§7" + api.tr(voter, "blockball.keeper.menu-auto"));
                none.setItemMeta(nm);
                h.inv.setItem(8, none);
                p.openInventory(h.inv);
            }
        }
    }

    @EventHandler
    public void onKeeperMenu(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof KeeperHolder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getView().getTopInventory()) return;
        int slot = e.getSlot();
        Set<UUID> team = h.side == 0 ? h.match.sideA : h.match.sideB;
        if (slot == 8) {
            h.match.keeperVotes.remove(p.getUniqueId());
            p.sendMessage(api.tr(p.getUniqueId(), "blockball.keeper.voted-auto"));
        } else {
            List<UUID> list = new ArrayList<>(team);
            if (slot < 0 || slot >= list.size()) return;
            UUID cand = list.get(slot);
            h.match.keeperVotes.put(p.getUniqueId(), cand);
            p.sendMessage(api.tr(p.getUniqueId(), "blockball.keeper.voted", nameOf(cand)));
        }
        p.closeInventory();
    }

    /** The most voted team mate; ties and no votes at all fall back to the one with the fewest turns so far. */
    private UUID chooseKeeper(Match m, Set<UUID> team, int min) {
        if (team.size() < min) return null;
        Map<UUID, Integer> tally = new HashMap<>();
        for (var v : m.keeperVotes.entrySet()) {
            if (team.contains(v.getKey()) && team.contains(v.getValue())) tally.merge(v.getValue(), 1, Integer::sum);
        }
        if (tally.isEmpty()) return KeeperLogic.pick(new ArrayList<>(team), keeperStints, min);
        int best = Collections.max(tally.values());
        List<UUID> top = new ArrayList<>();
        for (var t : tally.entrySet()) if (t.getValue() == best) top.add(t.getKey());
        return KeeperLogic.pick(top, keeperStints, 1);
    }

    /** Closes the vote, assigns the keepers (chosen by the team) and tells everybody. */
    private void assignKeepers(Match m) {
        m.keepersSet = true;
        for (UUID id : concat(m.sideA, m.sideB)) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.getOpenInventory().getTopInventory().getHolder() instanceof KeeperHolder) p.closeInventory();
        }
        if (!"AUTO".equalsIgnoreCase(gamePlugin.getConfig().getString("keeper.mode", "AUTO"))) return;
        int min = cfgInt("keeper.min-team-size", 2);
        double depth = cfgDouble("keeper.zone-depth", 6);
        Box field = box(m.field.bounds());
        m.zoneA = KeeperLogic.zone(m.goalA, field, depth);
        m.zoneB = KeeperLogic.zone(m.goalB, field, depth);
        m.keeperA = chooseKeeper(m, m.sideA, min);
        m.keeperB = chooseKeeper(m, m.sideB, min);
        for (UUID k : new UUID[]{m.keeperA, m.keeperB}) {
            if (k == null) continue;
            keeperStints.merge(k, 1, Integer::sum);
            Player p = Bukkit.getPlayer(k);
            if (p != null) p.sendTitle(api.tr(k, "blockball.keeper.you"), api.tr(k, "blockball.keeper.you-sub"), 5, 60, 10);
        }
        for (UUID id : concat(m.sideA, m.sideB)) {
            Player v = Bukkit.getPlayer(id);
            if (v == null) continue;
            if (m.keeperA != null) v.sendMessage(api.tr(id, "blockball.keeper.announce", teamName(m.teamA), nameOf(m.keeperA)));
            if (m.keeperB != null) v.sendMessage(api.tr(id, "blockball.keeper.announce", teamName(m.teamB), nameOf(m.keeperB)));
        }
    }

    // ── Loop ──────────────────────────────────────────────────────────────────

    @Override
    protected void playTick() {
        double dt = STEP / 20.0;
        tickSlides();
        papers.removeIf(n -> !n.tick());
        if (crowd != null) {
            crowd.tick();
            if (ticks % 900 == 0) { crowd.wave(null, 1); crowd.sing(rnd.nextInt(2)); }
        }
        for (Match m : new ArrayList<>(matches)) if (!m.ended) tickMatch(m, dt);

        if (nextWaveAt > 0 && ticks >= nextWaveAt) {
            if (waveIndex + 1 < waves.size()) startWave(waveIndex + 1);
            else end();
        }
        if (ticks % 10 == 0) {
            long left = 0;
            for (Match m : matches) if (!m.ended) left = Math.max(left, m.remaining / 20);
            bar("§a§lBLOCKBALL §8| §7wave §f" + (waveIndex + 1) + "/" + waves.size() + " §8| §e" + mmss(left),
                    1.0, BarColor.GREEN);
        }
    }

    private void tickMatch(Match m, double dt) {
        if (!m.keepersSet && ticks >= m.keeperDeadline) assignKeepers(m);
        m.show.tick();
        if (m.pens != null) { tickPenalties(m, dt); return; }
        if (m.slowUntil > 0) { if (ticks >= m.slowUntil) slowMotion(m, false); else dt *= cfgDouble("tricks.slow-motion-speed", 0.3); }
        if (m.cars != null) m.cars.tick(STEP / 20.0, m.started && !m.goalLocked, m.ball, (p, h) -> {
            hitBall(m, p, h[0], h[1], h[2], h[3], 0, h[2] > 9);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.8f, 0.7f);
        });
        if (m.started && m.darkAt > 0 && ticks >= m.darkAt && !m.goalLocked) powerCut(m, true);
        if (m.darkUntil > 0 && ticks >= m.darkUntil) powerCut(m, false);
        // kick-off countdown
        if (ticks < m.kickoffAt) {
            if (!m.keepersSet) { updateDisplay(m, 0, null); return; }
            int secs = (int) Math.ceil((m.kickoffAt - ticks) / 20.0);
            if (secs != m.lastCountdown) {
                m.lastCountdown = secs;
                for (UUID id : concat(m.sideA, m.sideB)) {
                    Player p = Bukkit.getPlayer(id);
                    if (p != null) { p.sendTitle("§e§l" + secs, "", 0, 25, 0); p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.8f, 1f); }
                }
            }
            updateDisplay(m, 0, null);
            return;
        }
        if (!m.started) {
            m.started = true;
            m.ball.setFrozen(false);
            whistle(m, 1);
            for (UUID id : concat(m.sideA, m.sideB)) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) p.sendTitle("§a§lGO!", "", 0, 20, 5);
            }
        }

        double ox = m.ball.x, oz = m.ball.z;
        if (!m.goalLocked) {
            m.remaining -= STEP;
            if (m.holder != null) tickHold(m);
            else if (m.cars == null) dribble(m);
            m.ball.step(dt);
            m.trail.record(m.ball.x, m.ball.y, m.ball.z);
        }
        tickReplay(m);
        double mx = m.ball.x - ox, mz = m.ball.z - oz;
        double travelled = Math.hypot(mx, mz);
        Vector axis = travelled > 1e-6 ? new Vector(mz, 0, -mx).normalize() : null;
        updateDisplay(m, travelled, axis);
        m.ballShow.tick(cfgBool("show.ball-trail", true), cfgDouble("show.trail-from-speed", 12), cfgBool("show.landing-mark", true));

        // goal (exactly once: the lock stays until the ball is back on the centre spot)
        if (!m.goalLocked && !m.ended && m.holder == null) {
            int goal = m.ball.goalAt(m.goalA, m.goalB);
            if (goal >= 0) onGoal(m, 1 - goal);
        }
        if (m.goalLocked && m.resetAt > 0 && ticks >= m.resetAt) {
            if (m.state.finished()) { finishMatch(m); return; }
            m.ball.reset();
            m.ball.setFrozen(false);
            m.goalLocked = false;
            m.resetAt = -1;
            m.touches.clear();
            m.trail.clear();
            endReplay(m);
            if (m.cars != null) for (UUID id : concat(m.sideA, m.sideB)) m.cars.home(id, placeOf(m, id));
        }
        // time
        if (!m.goalLocked && m.remaining <= 0 && !m.ended) {
            if (m.state.timeUp()) { if (!beginPenalties(m)) finishMatch(m); }
            else {
                m.remaining = cfgInt("match.overtime.seconds", 60) * 20L;
                for (UUID id : concat(m.sideA, m.sideB)) {
                    Player p = Bukkit.getPlayer(id);
                    if (p != null) p.sendTitle(api.tr(id, "blockball.overtime.title"), api.tr(id, "blockball.overtime.sub"), 5, 40, 10);
                }
            }
        }
        // keep the players on the field
        if (ticks % 10 == 0 && !m.ended && m.cars == null && m.pens == null) keepOnField(m);
        if (ticks % 20 == 0 && !m.ended && m.cars == null) chargeEffects(m);
    }

    // ── The power cut ─────────────────────────────────────────────────────────

    private void powerCut(Match m, boolean on) {
        m.darkAt = -1;
        m.darkUntil = on ? ticks + cfgInt("show.power-cut-seconds", 9) * 20L : -1;
        m.show.dark(on);
        if (m.display != null && m.display.isValid()) {
            m.display.setBlock((on ? Material.SHROOMLIGHT : ballMaterial()).createBlockData());
            m.display.setBrightness(on ? new org.bukkit.entity.Display.Brightness(15, 15) : null);
            m.display.setGlowColorOverride(on ? Color.YELLOW : null);
        }
        for (UUID id : concat(m.sideA, m.sideB)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            if (!on) { p.removePotionEffect(org.bukkit.potion.PotionEffectType.DARKNESS); continue; }
            p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.DARKNESS, cfgInt("show.power-cut-seconds", 9) * 20, 0, false, false, false));
            p.sendTitle(api.tr(id, "blockball.dark.title"), api.tr(id, "blockball.dark.sub"), 0, 40, 10);
        }
    }

    private Material ballMaterial() {
        Material mat = Material.matchMaterial(gamePlugin.getConfig().getString("ball.material", "WHITE_CONCRETE"));
        return mat == null || !mat.isBlock() ? Material.WHITE_CONCRETE : mat;
    }

    // ── Penalties ─────────────────────────────────────────────────────────────

    private boolean beginPenalties(Match m) {
        World w = arena.world();
        if (!m.state.draw() || !cfgBool("match.penalties.enabled", true) || m.teamB == null || w == null || matchPlayers(m, 0).isEmpty() || matchPlayers(m, 1).isEmpty()) return false;
        m.shootout = true;
        if (m.cars != null) { m.cars.clear(); m.cars = null; for (UUID id : concat(m.sideA, m.sideB)) { Player p = Bukkit.getPlayer(id); if (p != null) { p.setExp(0); GamePlayerUtil.safeTeleport(p, placeOf(m, id)); } } }
        if (m.darkUntil > 0) powerCut(m, false);
        m.darkAt = -1;
        if (m.slowUntil > 0) slowMotion(m, false);
        endSlides();
        m.holder = null;
        if (m.zoneA == null) { double depth = cfgDouble("keeper.zone-depth", 6); m.zoneA = KeeperLogic.zone(m.goalA, box(m.field.bounds()), depth); m.zoneB = KeeperLogic.zone(m.goalB, box(m.field.bounds()), depth); }
        for (UUID id : concat(m.sideA, m.sideB)) { Player p = Bukkit.getPlayer(id); if (p != null) p.sendMessage(api.tr(id, "blockball.pens.chat")); }
        m.pens = new Penalties(w, m.ball, m.goalA, m.goalB, new Penalties.Host() {
            @Override public List<UUID> players(int side) { return matchPlayers(m, side); }
            @Override public UUID keeper(int side) {
                UUID k = side == 0 ? m.keeperA : m.keeperB;
                List<UUID> l = matchPlayers(m, side);
                if (k == null || !l.contains(k)) { k = l.isEmpty() ? null : l.get(0); if (side == 0) m.keeperA = k; else m.keeperB = k; }
                return k;
            }
            @Override public void title(String key, int stay, Object... args) { for (UUID id : concat(m.sideA, m.sideB)) { Player p = Bukkit.getPlayer(id); if (p != null) p.sendTitle(api.tr(id, key + ".title", args), api.tr(id, key + ".sub", args), 2, stay, 5); } }
            @Override public void whistle(int times) { BlockballManager.this.whistle(m, times); }
            @Override public Location home(UUID id) { return placeOf(m, id); }
        }, cfgInt("match.penalties.each", 3), cfgInt("match.penalties.most", 5));
        return true;
    }

    private List<UUID> matchPlayers(Match m, int side) { return (side == 0 ? m.sideA : m.sideB).stream().filter(this::isParticipant).filter(id -> Bukkit.getPlayer(id) != null).toList(); }

    private void tickPenalties(Match m, double dt) {
        double ox = m.ball.x, oz = m.ball.z;
        if (m.holder != null) tickHold(m);
        boolean go = m.pens.tick(dt, m.holder != null);
        if (m.pens.step() == Penalties.Step.RESULT) m.holder = null;
        double mx = m.ball.x - ox, mz = m.ball.z - oz, far = Math.hypot(mx, mz);
        updateDisplay(m, far > 3 ? 0 : far, far > 1e-6 ? new Vector(mz, 0, -mx).normalize() : null);
        m.ballShow.tick(cfgBool("show.ball-trail", true), cfgDouble("show.trail-from-speed", 12), false);
        if (go) return;
        m.state.settle(m.pens.score.winner());
        finishMatch(m);
    }

    /** /blockball show: a part of the show now, in every match. */
    boolean demo(String what) {
        boolean some = false;
        for (Match m : matches) {
            if (m.ended || m.pens != null || !m.started) continue;
            some = true;
            switch (what) {
                case "season" -> m.show.next(1 + (m.show.season() == null ? 0 : m.show.season().ordinal() + 1), rnd.nextInt(2));
                case "dark" -> powerCut(m, true);
                case "slow" -> slowMotion(m, true);
                case "penalties" -> { m.state.goals[0] = m.state.goals[1] = 0; if (!m.goalLocked) { m.state.timeUp(); m.state.timeUp(); if (!beginPenalties(m)) finishMatch(m); } }
                default -> { }
            }
        }
        if (what.equals("crowd") && crowd != null) { crowd.wave(null, 2); crowd.sing(rnd.nextInt(2)); some = true; }
        return some;
    }

    private void news(Match m) {
        World w = arena.world();
        if (w == null || !cfgBool("show.newspaper", true)) return;
        int win = m.state.winner(), ga = m.state.goals[0], gb = m.state.goals[1], up = win < 0 ? 0 : win;
        UUID star = m.stats.entrySet().stream().filter(e -> value(e.getValue()) > 0).max(Comparator.comparingInt(e -> value(e.getValue()))).map(Map.Entry::getKey).orElse(null);
        int most = m.stats.values().stream().mapToInt(s -> s.goals).max().orElse(0), saves = m.stats.values().stream().mapToInt(s -> s.saves).max().orElse(0);
        Headlines.Head head = Headlines.pick(m.state.goals[up], m.state.goals[1 - up], win < 0, m.shootout, win < 0 ? 0 : m.behind[win], most, saves, m.state.overtime() && !m.shootout);
        if (head == Headlines.Head.HATTRICK) star = best(m, s -> s.goals);
        if (head == Headlines.Head.KEEPER) star = best(m, s -> s.saves);
        String winner = ChatColor.stripColor(teamName(m.team(up))), loser = ChatColor.stripColor(teamName(m.team(1 - up))), who = star == null ? winner : nameOf(star);
        String score = m.state.goals[up] + "-" + m.state.goals[1 - up] + (m.shootout && m.pens != null ? " (" + m.pens.score.goals(up) + "-" + m.pens.score.goals(1 - up) + ")" : "");
        String key = "blockball.news." + head.name().toLowerCase(Locale.ROOT);
        List<Player> readers = new ArrayList<>();
        for (Player p : w.getPlayers()) readers.add(p);
        papers.add(new Newspaper(gamePlugin, new Location(w, m.field.bounds().centerX(), m.field.bounds().minY() + 1.3, m.field.bounds().centerZ()), readers, p -> {
            UUID id = p.getUniqueId();
            return "§0§l" + api.tr(id, "blockball.paper") + "\n§8————————————\n§0§l" + api.tr(id, key + ".head", winner, loser, who) + "\n§8" + api.tr(id, key + ".text", winner, loser, who) + "\n§8————————————\n§0" + winner + " §4§l" + score + "§0 " + loser;
        }));
        for (UUID id : concat(m.sideA, m.sideB)) { Player p = Bukkit.getPlayer(id); if (p != null) p.sendMessage("§f📰 §l" + api.tr(id, key + ".head", winner, loser, who)); }
    }

    private static UUID best(Match m, java.util.function.ToIntFunction<PlayerStat> of) { return m.stats.entrySet().stream().max(Comparator.comparingInt(e -> of.applyAsInt(e.getValue()))).map(Map.Entry::getKey).orElse(null); }

    /** Takes away everything that belongs to a match. */
    private void tidy(Match m) {
        endReplay(m);
        if (m.display != null && m.display.isValid()) m.display.remove();
        if (m.slowUntil > 0) slowMotion(m, false);
        if (m.darkUntil > 0) for (UUID id : concat(m.sideA, m.sideB)) { Player p = Bukkit.getPlayer(id); if (p != null) p.removePotionEffect(org.bukkit.potion.PotionEffectType.DARKNESS); }
        m.darkUntil = -1;
        if (m.pens != null) m.pens.clear();
        if (m.cars != null) { for (UUID id : concat(m.sideA, m.sideB)) { Player p = Bukkit.getPlayer(id); if (p != null) p.setExp(0); } m.cars.clear(); }
        if (m.ballShow != null) m.ballShow.clear();
        if (m.show != null) m.show.clear();
    }

    /** Walking into the ball gives it a light push away from you (and counts as a touch). */
    private void dribble(Match m) {
        double r = cfgDouble("controls.dribble-radius", 1.0);
        for (UUID id : concat(m.sideA, m.sideB)) {
            if (!isActive(id)) continue;
            Player p = Bukkit.getPlayer(id);
            Location l = p.getLocation();
            double dx = m.ball.x - l.getX(), dz = m.ball.z - l.getZ();
            if (Math.hypot(dx, dz) > r || Math.abs(m.ball.y - (l.getY() + 0.5)) > 1.8) continue;
            if (!cooldowns.ready(id + ":dribble", ticks)) continue;
            cooldowns.start(id + ":dribble", ticks, 6);
            m.ball.nudge(dx, dz, cfgDouble("controls.dribble-push", 4.5), cfgDouble("controls.dribble-max", 7));
            m.touches.touch(id.toString(), m.sideOf(id), ticks, false);
        }
    }

    private void keepOnField(Match m) {
        Region b = m.field.bounds();
        for (UUID id : concat(m.sideA, m.sideB)) {
            if (!isActive(id)) continue;
            Player p = Bukkit.getPlayer(id);
            Location l = p.getLocation();
            if (l.getX() >= b.minX() - 1 && l.getX() <= b.maxX() + 1 && l.getZ() >= b.minZ() - 1 && l.getZ() <= b.maxZ() + 1
                    && l.getY() > b.minY() - 3) continue;
            List<Location> sp = m.sideOf(id) == 0 ? m.field.spawnsA() : m.field.spawnsB();
            GamePlayerUtil.safeTeleport(p, sp.get(Math.abs(id.hashCode()) % sp.size()));
            actionBar(p, api.tr(id, "blockball.out"));
        }
    }

    private void chargeEffects(Match m) {
        int need = cfgInt("controls.charge-ticks", 14);
        for (UUID id : concat(m.sideA, m.sideB)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isSneaking()) continue;
            Long since = sneakSince.get(id);
            if (since != null && ticks - since >= need) {
                p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 0.2, 0), 6, 0.3, 0.05, 0.3, 0.01);
                actionBar(p, api.tr(id, "blockball.charged"));
            }
        }
    }

    // ── Goals and results ─────────────────────────────────────────────────────

    /** Did the scorer play the ball from his own half? */
    private boolean fromOwnHalf(Match m, UUID scorer, int side) {
        double[] at = m.kickedFrom.get(scorer);
        if (at == null) return false;
        Region own = ownGoal(m, side), other = ownGoal(m, 1 - side);
        return Math.hypot(at[0] - own.centerX(), at[1] - own.centerZ()) < Math.hypot(at[0] - other.centerX(), at[1] - other.centerZ());
    }

    private void onGoal(Match m, int scoringSide) {
        m.goalLocked = true;
        m.ball.setFrozen(true);
        m.resetAt = ticks + cfgInt("match.goal-reset-seconds", 3) * 20L;
        startReplay(m, scoringSide);
        if (!m.state.goal(scoringSide)) return;
        m.behind[1 - scoringSide] = Math.max(m.behind[1 - scoringSide], m.state.goals[scoringSide] - m.state.goals[1 - scoringSide]);
        if (m.slowUntil > 0) slowMotion(m, false);
        if (m.darkUntil > 0) powerCut(m, false);
        whistle(m, 2);
        if (cfgBool("show.seasons", true)) m.show.next(m.state.goals[0] + m.state.goals[1], 1 - scoringSide);
        if (crowd != null) { crowd.wave(paint(m.team(scoringSide)), 2); crowd.sing(rnd.nextInt(2)); }
        Credit c = m.touches.credit(scoringSide, ticks, cfgInt("match.assist-window-seconds", 6) * 20L);
        String scorerName = null;
        UUID scorer = null;
        if (c.scorer() != null) {
            scorer = UUID.fromString(c.scorer());
            scorerName = nameOf(scorer);
            m.stat(scorer).goals++;
            totals.computeIfAbsent(scorer, k -> new PlayerStat()).goals++;
            String goal = m.id + ":" + m.state.goals[0] + "-" + m.state.goals[1];
            act("goal:" + goal, scorer, "goal");
            if (fromOwnHalf(m, scorer, scoringSide)) act("long:" + goal, scorer, "long");
            reportObjective(scorer, null, nl.kmc.core.event.GameObjectiveEvent.Type.GOAL_SCORED);
        }
        if (m.state.goals[scoringSide] - m.state.goals[1 - scoringSide] == 1) m.ahead = scorer;
        String assistName = null;
        if (c.assist() != null) {
            UUID as = UUID.fromString(c.assist());
            assistName = nameOf(as);
            m.stat(as).assists++;
            totals.computeIfAbsent(as, k -> new PlayerStat()).assists++;
            act("assist:" + m.id + ":" + m.state.goals[0] + "-" + m.state.goals[1], as, "assist");
        }
        String team = m.team(scoringSide);
        final String sn = scorerName, an = assistName;
        for (UUID id : concat(m.sideA, m.sideB)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            String who = c.ownGoal() ? api.tr(id, "blockball.own-goal") : (sn != null ? sn : "?");
            p.sendTitle(api.tr(id, "blockball.goal.title", teamName(team)),
                    api.tr(id, "blockball.goal.sub", who, m.state.goals[0], m.state.goals[1]), 0, 50, 10);
            p.sendMessage(api.tr(id, an != null ? "blockball.goal.chat-assist" : "blockball.goal.chat",
                    teamName(team), who, an != null ? an : "", m.state.goals[0], m.state.goals[1]));
        }
        World w = arena.world();
        Region g = scoringSide == 0 ? m.field.goalB() : m.field.goalA();
        Color col = colorOf(teamColor(team));
        if (w != null) {
            w.playSound(new Location(w, g.centerX(), g.centerY(), g.centerZ()), Sound.ENTITY_FIREWORK_ROCKET_BLAST, 2f, 1f);
            w.spawnParticle(Particle.FIREWORK, g.centerX(), g.centerY() + 1, g.centerZ(), 40, 1.2, 1, 1.2, 0.1);
            w.spawnParticle(Particle.DUST, g.centerX(), g.centerY() + 1, g.centerZ(), 40, 1.5, 1.2, 1.5, 0,
                    new Particle.DustOptions(col, 1.8f));
            // the Rocket League explosion: a big flash at the goal and a boom across the field
            w.spawnParticle(Particle.EXPLOSION_EMITTER, g.centerX(), g.centerY() + 1, g.centerZ(), 3, 0.8, 0.5, 0.8, 0);
            w.spawnParticle(Particle.TOTEM_OF_UNDYING, g.centerX(), g.centerY() + 1, g.centerZ(), 60, 1.2, 1.0, 1.2, 0.4);
            w.playSound(new Location(w, g.centerX(), g.centerY(), g.centerZ()), Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.7f);
            w.playSound(new Location(w, g.centerX(), g.centerY(), g.centerZ()), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.5f, 1f);
        }
    }

    // ── Goal replay ───────────────────────────────────────────────────────────

    /** After a goal the last seconds of the ball are shown again, slowly, by a glowing copy of the ball with a trail. */
    private void startReplay(Match m, int scoringSide) {
        if (!cfgBool("replay.enabled", true) || m.trail.size() < 6 || arena.world() == null) return;
        endReplay(m);
        List<BallTrail.Point> path = m.trail.snapshot();
        double speed = cfgDouble("replay.speed", 0.5);
        long dur = BallTrail.replayTicks(path.size(), STEP, speed);
        m.replayPath = path;
        m.replayStart = ticks + 30;                                  // a moment to enjoy the goal first
        m.replayTicks = Math.max(1, dur);
        m.resetAt = Math.max(m.resetAt, m.replayStart + m.replayTicks + 20);
        double size = m.ball.cfg.radius * 2;
        Color col = colorOf(teamColor(m.team(scoringSide)));
        BallTrail.Point first = path.get(0);
        m.replayDisplay = arena.world().spawn(new Location(arena.world(), first.x(), first.y(), first.z()), BlockDisplay.class, d -> {
            d.setBlock(Material.matchMaterial(gamePlugin.getConfig().getString("ball.material", "WHITE_CONCRETE")) != null
                    ? Material.matchMaterial(gamePlugin.getConfig().getString("ball.material", "WHITE_CONCRETE")).createBlockData() : Material.WHITE_CONCRETE.createBlockData());
            d.setTransformation(new org.bukkit.util.Transformation(new Vector3f((float) -size / 2, (float) -size / 2, (float) -size / 2),
                    new Quaternionf(), new Vector3f((float) size, (float) size, (float) size), new Quaternionf()));
            d.setGlowing(true);
            d.setGlowColorOverride(col);
            d.setTeleportDuration(2);
            d.setPersistent(false);
        });
    }

    private void tickReplay(Match m) {
        if (m.replayPath == null) return;
        if (ticks < m.replayStart) return;
        long t = ticks - m.replayStart;
        if (t == 0 || t % 20 == 0) {
            for (UUID id : concat(m.sideA, m.sideB)) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) p.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(id, "blockball.replay")));
            }
        }
        if (t >= m.replayTicks) { endReplay(m); return; }
        BallTrail.Point pt = BallTrail.at(m.replayPath, t / (double) m.replayTicks);
        if (pt == null || m.replayDisplay == null || !m.replayDisplay.isValid()) return;
        m.replayDisplay.teleport(new Location(m.replayDisplay.getWorld(), pt.x(), pt.y(), pt.z()));
        m.replayDisplay.getWorld().spawnParticle(Particle.END_ROD, pt.x(), pt.y(), pt.z(), 1, 0, 0, 0, 0);
    }

    private void endReplay(Match m) {
        if (m.replayDisplay != null && m.replayDisplay.isValid()) m.replayDisplay.remove();
        m.replayDisplay = null;
        m.replayPath = null;
    }

    private void finishMatch(Match m) {
        endReplay(m);
        if (m.ended) return;
        m.ended = true;
        whistle(m, 3);
        m.holder = null;
        int ga = m.state.goals[0], gb = m.state.goals[1];
        int win = cfgInt("table.win", 3), draw = cfgInt("table.draw", 1), loss = cfgInt("table.loss", 0);
        boolean drawn = m.state.draw();
        int winner = m.state.winner();
        for (int side = 0; side < 2; side++) {
            String team = m.team(side);
            int pts = drawn ? draw : (winner == side ? win : loss);
            String key = "bb:" + m.id + ":" + team;
            int against = m.state.goals[1 - side], margin = against - m.state.goals[side];
            Set<UUID> played = side == 0 ? m.sideA : m.sideB;
            if (!drawn && winner == side) actTeam(key + ":win", team, played, "win");
            if (against == 0) actTeam(key + ":clean", team, played, "cleansheet");
            if (!drawn && winner != side && margin == 1) actTeam(key + ":narrow", team, played, "narrow");
            table.record(team, pts, m.state.goals[side], m.state.goals[1 - side], !drawn && winner == side);
        }
        if (!drawn && m.ahead != null && m.sideOf(m.ahead) == winner) act("decisive:" + m.id, m.ahead, "decisive");
        m.stats.entrySet().stream().filter(en -> value(en.getValue()) > 0).max(Comparator.comparingInt(en -> value(en.getValue())))
                .ifPresent(en -> act("motm:" + m.id, en.getKey(), "motm"));
        for (UUID id : concat(m.sideA, m.sideB)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            String res = drawn ? api.tr(id, "blockball.match-draw")
                    : api.tr(id, "blockball.match-win", teamName(m.team(winner)));
            p.sendMessage(api.tr(id, "blockball.match-result", teamName(m.teamA), ga, gb, teamName(m.teamB), res));
            PlayerStat s = m.stats.get(id);
            if (s != null) p.sendMessage(api.tr(id, "blockball.match-you", s.goals, s.assists, s.shots, s.passes));
            if (s != null && (id.equals(m.keeperA) || id.equals(m.keeperB)))
                p.sendMessage(api.tr(id, "blockball.keeper.summary", s.saves, s.catches));
        }
        if (live) news(m);
        tidy(m);
        for (UUID id : concat(m.sideA, m.sideB)) matchOf.remove(id);
        boolean allDone = true;
        for (Match o : matches) if (!o.ended) { allDone = false; break; }
        if (allDone) scheduleNext();
    }

    private static int value(PlayerStat s) { return s.goals * 2 + s.assists + s.saves; }

    private void scheduleNext() {
        nextWaveAt = ticks + cfgInt("match.wave-gap-seconds", 6) * 20L;
    }

    // ── HUD / result ──────────────────────────────────────────────────────────

    @Override
    protected List<String> sidebar(Player viewer) {
        UUID id = viewer.getUniqueId();
        List<String> l = new ArrayList<>();
        Match m = matchOf.get(id);
        l.add(api.tr(id, "blockball.sb.wave", waveIndex + 1, waves.size()));
        if (m != null && !m.ended) {
            l.add(api.tr(id, "blockball.sb.time", mmss(Math.max(0, m.remaining) / 20) + (m.state.overtime() ? " §6OT" : "")));
            l.add(teamName(m.teamA) + " §f" + m.state.goals[0]);
            l.add(teamName(m.teamB) + " §f" + m.state.goals[1]);
            PlayerStat s = m.stats.get(id);
            l.add(api.tr(id, "blockball.sb.you", s == null ? 0 : s.goals, s == null ? 0 : s.assists));
            if (id.equals(m.keeperA) || id.equals(m.keeperB)) l.add(api.tr(id, "blockball.keeper.sb", s == null ? 0 : s.saves));
        } else {
            l.add(api.tr(id, "blockball.sb.waiting"));
            List<String> rank = table.ranking();
            int i = 1;
            for (String t : rank) {
                if (i > 4) break;
                l.add("§7" + i++ + ". " + teamName(t) + " §f" + table.row(t).points);
            }
        }
        return l;
    }

    @Override
    protected Result finishGame() {
        // matches that were still running are decided on the current score
        for (Match m : new ArrayList<>(matches)) {
            if (m.ended) continue;
            m.state.timeUp();
            if (!m.state.finished()) m.state.timeUp();
            finishMatch(m);
        }
        for (String t : activeTeams()) table.row(t);
        List<String> ranked = table.ranking();
        rankTeams(ranked);
        List<UUID> order = new ArrayList<>();
        for (String t : ranked) order.addAll(membersOf(t));
        for (Player v : Bukkit.getOnlinePlayers()) {
            UUID vid = v.getUniqueId();
            v.sendMessage(api.tr(vid, "blockball.results"));
            int i = 1;
            for (String t : ranked) {
                var s = table.row(t);
                v.sendMessage(api.tr(vid, "blockball.result-line", i++, teamName(t), s.points, s.wins, s.played,
                        s.goalsFor, s.goalsAgainst));
            }
        }
        UUID mvp = null;
        int best = -1;
        for (var en : totals.entrySet()) {
            int score = value(en.getValue());
            if (score > best) { best = score; mvp = en.getKey(); }
        }
        String winner = ranked.isEmpty() ? "-" : teamName(ranked.get(0));
        return new Result(winner, mvp, mvp != null ? nameOf(mvp) : null, order);
    }

    @Override
    protected void cleanupGame() {
        for (Match m : matches) tidy(m);
        papers.forEach(Newspaper::remove);
        papers.clear();
        if (crowd != null) { crowd.clear(); crowd = null; }
        endSlides();
        effects.clear();
        matches.clear();
        matchOf.clear();
        sneakSince.clear();
        keeperStints.clear();
        waves = new ArrayList<>();
    }
}
