package nl.kmc.kmccore.presentation.opening.crash;

import nl.kmc.kmccore.models.KMCGame;
import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import nl.kmc.kmccore.island.Island;
import nl.kmc.kmccore.island.IslandPlan;
import nl.kmc.kmccore.lobby.living.Figure;
import nl.kmc.kmccore.lobby.living.Miniatures;
import nl.kmc.kmccore.lobby.living.Piece;
import nl.kmc.kmccore.lobby.living.TeamFlag;
import nl.kmc.kmccore.presentation.CeremonyCameras;
import nl.kmc.kmccore.presentation.TeamJingles;
import nl.kmc.kmccore.presentation.camera.CameraRoute;
import nl.kmc.kmccore.presentation.camera.CameraWaypoint;
import nl.kmc.kmccore.presentation.camera.InterpolationType;
import nl.kmc.kmccore.util.MessageUtil;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;

import java.util.*;
import java.util.function.Consumer;

/**
 * The opening that everybody plays himself: the plane to the KMC crashes, you wake up on a beach, a pillar of light in your colour brings you to
 * your team, the host walks ahead with a torch, a little round shows how points work, the games rise out of the water, and the countdown waits
 * until every team stands on its plate. Only the moment the roof tears off is shown by a camera.
 *
 * <p>Every part has a time limit; whoever is not there by then is brought along, and so is somebody who joins later.</p>
 */
public final class CrashOpening implements Listener {

    /** About how long everything takes up to the countdown, for the planning of the evening. */
    public static final int SECONDS = 210;
    private static final String CAMERA = "crash-roof";

    /** What the automation does for it. */
    public interface Desk {
        /** The boss bar: a key of the language file, its arguments, and how full it is. */
        void bar(String key, BarColor color, double progress, Object... args);
        /** The choice of a language, for who has not chosen yet. */
        void language();
        /** Ten, nine, eight... and the show after it; {@code done} runs when that is over. */
        void countdown(Runnable done);
    }

    private abstract class Part {
        int t;
        /** @return true when the next part may begin */
        abstract boolean step();
        void begin() { }
        void end() { }
        /** Where somebody belongs who joins now or got lost. */
        abstract Location place(Player p);
    }

    private final KMCCore plugin;
    private final Desk desk;
    private final Runnable done;
    private final Island island;
    private final Random rnd = new Random();
    private final List<KMCTeam> teams = new ArrayList<>();
    private final List<Maker> parts = new ArrayList<>();
    private World w;
    private Effects fx;
    private BukkitTask task;
    private Part now;
    private int next;
    private boolean lent, over, seated, talking;
    private String phase = "wait";
    private int told;

    private interface Maker { Part make(); }

    public CrashOpening(KMCCore plugin, Desk desk, Runnable done) {
        this.plugin = plugin;
        this.desk = desk;
        this.done = done;
        this.island = plugin.getIsland();
    }

    public void start() {
        desk.bar("crash.bar.prepare", BarColor.WHITE, 1);
        island.prepare(false, () -> {
            if (over) return;
            w = island.world();
            plugin.getLivingLobby().hide(true);
            if (!island.isLobby()) { island.lend(); lent = true; }
            fx = new Effects(plugin, () -> false);
            for (KMCTeam t : plugin.getTeamManager().getTeamsInOrder()) if (teams.size() < IslandPlan.TEAMS && !members(t).isEmpty()) teams.add(t);
            for (int[] l : Island.lamps()) island.light(l, false);
            Bukkit.getPluginManager().registerEvents(this, plugin);
            parts.addAll(List.of(Flight::new, Fall::new, Beach::new, Teams::new, Walk::new, Rules::new, Arenas::new, Plates::new, Start::new));
            task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
        });
    }

    /** Which part is busy, for the tests. */
    public String phase() { return phase; }

    private void tick() {
        try {
            if (now == null || now.step()) {
                if (now != null) now.end();
                if (over) return;
                if (next >= parts.size()) { finish(); return; }
                now = parts.get(next++).make();
                phase = now.getClass().getSimpleName().toLowerCase(Locale.ROOT);
                now.begin();
                return;
            }
            now.t++;
            if (now.t % 20 == 0) for (Player p : players()) if (lost(p)) bring(p, now.place(p));
        } catch (RuntimeException e) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "[Opening] stopped in " + phase, e);
            finish();
        }
    }

    private void finish() { stop(); done.run(); }

    /** Over, skipped or stopped: nothing stays behind and everybody is in the lobby. */
    public void stop() {
        if (over) return;
        over = true;
        if (task != null) task.cancel();
        HandlerList.unregisterAll(this);
        if (w == null) return;
        plugin.getCinematicManager().stopRoute(CAMERA);
        if (now != null) try { now.end(); } catch (RuntimeException e) { plugin.getLogger().warning("[Opening] " + e); }
        fx.clear();
        for (int[] l : Island.lamps()) island.light(l, true);
        plugin.getPresenter().holdItem(null);
        for (Player p : players()) {
            p.resetPlayerTime();
            for (PotionEffectType e : List.of(PotionEffectType.BLINDNESS, PotionEffectType.DARKNESS, PotionEffectType.NAUSEA, PotionEffectType.SLOWNESS, PotionEffectType.SLOW_FALLING)) p.removePotionEffect(e);
            p.setFallDistance(0);
        }
        if (lent && plugin.getArenaManager().hasOwnLobby()) island.release();
        plugin.getHost().backToWork();
        plugin.getLivingLobby().hide(false);
        plugin.getArenaManager().teleportAllToLobby();
    }

    // ── People ────────────────────────────────────────────────────────────────

    private static List<Player> players() { return new ArrayList<>(Bukkit.getOnlinePlayers()); }

    private static List<Player> members(KMCTeam t) {
        List<Player> out = new ArrayList<>();
        for (UUID id : t.getMembers()) { Player p = Bukkit.getPlayer(id); if (p != null) out.add(p); }
        return out;
    }

    private int team(Player p) { for (int i = 0; i < teams.size(); i++) if (teams.get(i).hasMember(p.getUniqueId())) return i; return -1; }

    /** A player without a client behind it (/kmcbot) can not walk: it is brought at once. */
    private static boolean still(Player p) { return p.getClientBrandName() == null; }

    private boolean lost(Player p) {
        if (seated || plugin.getCinematicManager().isInCinematic(p.getUniqueId())) return false;
        Location l = p.getLocation();
        return l.getWorld() != w || !(now instanceof Fall) && (l.getY() < 52 || l.getX() < IslandPlan.WEST || l.getX() > IslandPlan.EAST || l.getZ() < IslandPlan.NORTH || l.getZ() > IslandPlan.SOUTH);
    }

    private void bring(Player p, Location to) {
        if (p.isInsideVehicle()) p.leaveVehicle();
        p.setFallDistance(0);
        p.teleport(to);
        if (p.getGameMode() != GameMode.ADVENTURE) p.setGameMode(GameMode.ADVENTURE);
        p.setAllowFlight(false);
        w.spawnParticle(Particle.CLOUD, to.clone().add(0, 1, 0), 12, 0.3, 0.6, 0.3, 0.02);
    }

    private String tr(Player p, String key, Object... a) { return plugin.getLanguageManager().tr(p, key, a); }

    private void title(String key, int stay, Object... a) { for (Player p : players()) p.sendTitle(tr(p, key + ".title", a), tr(p, key + ".sub", a), 8, stay, 12); }

    private void hint(Player p, String text) { p.sendActionBar(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(text)); }

    private void sound(Sound s, float volume, float pitch) { for (Player p : players()) p.playSound(p.getLocation(), s, volume, pitch); }

    private Location at(double x, double y, double z, float yaw) { return new Location(w, x, y, z, yaw, 0); }

    private Location at(IslandPlan.Spot s) { return Island.at(w, s); }

    /** The host tells something; {@link #talking} is true until he is done. */
    private void tell(String id) {
        int mine = ++told;
        talking = true;
        plugin.getHost().narrate(id, Map.of(), () -> { if (mine == told) talking = false; });
    }

    private TextDisplay label(Location l, String text, float size) {
        return w.spawn(l, TextDisplay.class, d -> {
            Boxes.common(d);
            d.addScoreboardTag(Figure.TAG);
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            d.setShadowed(true);
            d.setText(text);
            var t = d.getTransformation();
            t.getScale().set(size);
            d.setTransformation(t);
        });
    }

    private BlockDisplay box(Location l, Material m) { BlockDisplay d = Boxes.block(l, m); d.addScoreboardTag(Figure.TAG); return d; }

    private static Material glass(KMCTeam t) { return Material.valueOf(Boxes.concrete(t.getColor()).name().replace("_CONCRETE", "_STAINED_GLASS")); }

    private static double flat(Location a, Location b) { return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ()); }

    // ── 1: the flight ─────────────────────────────────────────────────────────

    private Cabin cabin;
    private final Map<UUID, Integer> seatOf = new HashMap<>();

    private final class Flight extends Part {
        private int trouble = -1, dark = -1, tear = -1;
        private boolean landed;

        @Override void begin() {
            List<Integer> sizes = new ArrayList<>();
            List<Player> order = new ArrayList<>();
            for (KMCTeam k : teams) { sizes.add(members(k).size()); order.addAll(members(k)); }
            List<Player> rest = players();
            rest.removeAll(order);
            if (!rest.isEmpty()) { sizes.add(rest.size()); order.addAll(rest); }
            cabin = new Cabin(at(0.5, 232, 190.5, 0), CrashPlan.rows(sizes) + 1);                          // a free row for who joins now
            List<Integer> seats = CrashPlan.seats(sizes);
            for (int i = 0; i < order.size(); i++) seatOf.put(order.get(i).getUniqueId(), seats.get(i));
            seated = true;
            for (Player p : order) { bring(p, cabin.seatSpot(seatOf.get(p.getUniqueId()))); p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 30, 0, false, false, false)); }
            plugin.getPresenter().takeStage(cabin.front());
        }

        @Override Location place(Player p) { return cabin.seatSpot(seatOf.computeIfAbsent(p.getUniqueId(), k -> seatOf.size())); }

        @Override boolean step() {
            cabin.fly(t);
            if (tear < 0 && t % 10 == 3) for (Player p : players()) {
                if (p.getWorld() != w || p.getLocation().distanceSquared(cabin.middle()) > 900) { bring(p, place(p)); continue; }
                if (!p.isInsideVehicle()) cabin.seatOf(seatOf.computeIfAbsent(p.getUniqueId(), k -> seatOf.size())).addPassenger(p);
            }
            if (t == 20) { title("crash.flight", 60); tell("crash-flight"); }
            if (t == 90) desk.language();
            if (t % 20 == 0) sound(Sound.ENTITY_MINECART_INSIDE, 0.25f, 0.6f);
            if (trouble < 0) desk.bar("crash.bar.flight", BarColor.BLUE, Math.max(0, 1 - t / 620.0));
            if (trouble < 0 && (t > 420 && !talking || t > 900)) {
                trouble = t;
                for (Player p : players()) p.closeInventory();
                tell("crash-trouble");
                desk.bar("crash.bar.trouble", BarColor.RED, 1);
            }
            if (trouble >= 0 && tear < 0) {
                int s = t - trouble;
                if (s % 4 == 0) cabin.shake(Math.min(0.35, 0.05 + s * 0.002));
                if (s % 16 == 0) for (Player p : players()) { p.sendHurtAnimation(rnd.nextInt(360)); p.playSound(p.getLocation(), Sound.ENTITY_IRON_GOLEM_DAMAGE, 0.5f, 0.5f); }
                if (s % 30 == 10) sound(Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.7f, 0.7f + rnd.nextFloat() * 0.3f);
                if (s > 50 && dark < 0) { int f = s % 22; if (f == 0) cabin.light(false); if (f == 4) cabin.light(true); }
                if (dark < 0 && (s > 110 && !talking || s > 260)) { dark = t; cabin.light(false); sound(Sound.BLOCK_BEACON_DEACTIVATE, 1.5f, 0.6f); title("crash.hold", 30); }
                if (dark >= 0 && t - dark == 24) roof();
            }
            if (tear >= 0) {
                int s = t - tear;
                if (s % 3 == 0 && s / 3 < cabin.segments() && s >= 0) cabin.tear(s / 3);
                if (s % 4 == 0 && s < 60) cabin.shake(0.3);
                if (s % 12 == 0) sound(Sound.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR, 0.9f, 0.5f);
                return s > 20 && landed || s > 140;
            }
            return false;
        }

        /** The only camera of the opening: outside, next to the plane, four seconds. */
        private void roof() {
            tear = t + 12;
            seated = false;
            for (Player p : players()) if (p.isInsideVehicle()) p.leaveVehicle();
            sound(Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 0.6f);
            Location m = cabin.middle();
            CameraRoute r = new CameraRoute(CAMERA, "the roof tears off");
            double[][] from = {{-15, 7, -15, 1}, {-13, 8, -7, 40}, {-11, 9, 2, 38}};
            for (double[] f : from) {
                Location l = m.clone().add(f[0], f[1], f[2]);
                l.setDirection(m.clone().add(0, 1, 1).toVector().subtract(l.toVector()));
                r.addWaypoint(new CameraWaypoint(l, (int) f[3], InterpolationType.SMOOTH, "", "", ""));
            }
            if (!plugin.getCinematicManager().playRouteInstance(CAMERA, r, players(), () -> landed = true)) landed = true;
        }

        @Override void end() { seated = false; if (over) cabin.remove(); }
    }

    // ── 2: the fall, and the beach ────────────────────────────────────────────

    private final class Fall extends Part {
        @Override void begin() {
            int i = 0;
            for (Player p : players()) {
                Location l = cabin.seatSpot(seatOf.getOrDefault(p.getUniqueId(), i++));
                l.setPitch(60);
                bring(p, l);
                p.setVelocity(new Vector((rnd.nextDouble() - 0.5) * 0.5, 0.35, 0.2));
            }
            cabin.dive();
            title("crash.fall", 30);
            desk.bar("crash.bar.fall", BarColor.RED, 1);
            sound(Sound.ITEM_ELYTRA_FLYING, 1.2f, 1.3f);
        }

        @Override Location place(Player p) { return at(0.5, 200, 180.5, 180); }

        @Override boolean step() {
            for (Player p : players()) {
                p.setFallDistance(0);
                if (t % 2 == 0) p.spawnParticle(Particle.CLOUD, p.getLocation().add(0, -4, 0), 6, 2, 1, 2, 0.02);
                if (t == 42) { p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 75, 0, false, false, false)); p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 75, 0, false, false, false)); }
            }
            return t >= 58;
        }

        @Override void end() { cabin.remove(); }
    }

    private final class Beach extends Part {
        private final Map<UUID, Integer> where = new HashMap<>();

        @Override void begin() {
            plugin.getPresenter().takeStage(at(0.5, IslandPlan.FEET, 113.5, 0));
            for (Player p : players()) {
                bring(p, place(p));
                p.stopAllSounds();
                p.setVelocity(new Vector());
                p.setPlayerTime(12600, false);
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 110, 4, false, false, false));
                p.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 150, 0, false, false, false));
                p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.5f);
            }
            desk.bar("crash.bar.beach", BarColor.YELLOW, 1);
        }

        @Override Location place(Player p) { return at(IslandPlan.wake(where.computeIfAbsent(p.getUniqueId(), k -> where.size()))); }

        @Override boolean step() {
            if (t == 35) title("crash.awake", 50);
            if (t % 45 == 20) sound(Sound.AMBIENT_UNDERWATER_EXIT, 0.35f, 0.6f);
            if (t < 90 && t % 24 == 0) sound(Sound.ENTITY_WARDEN_HEARTBEAT, 1f, 0.8f);
            if (t % 8 == 0) for (double[] s : new double[][]{{-20, 126}, {-14, 128}, {18.5, 134}}) w.spawnParticle(Particle.CAMPFIRE_SIGNAL_SMOKE, s[0], 67.5, s[1], 0, 0, 0.12, 0, 0.8);
            if (t == 80) tell("crash-beach");
            return t > 200 && !talking || t > 620;
        }
    }

    // ── 3: find your team ─────────────────────────────────────────────────────

    private final List<TeamFlag> flags = new ArrayList<>();

    private final class Teams extends Part {
        private final List<BlockDisplay> light = new ArrayList<>();
        private final List<TextDisplay> names = new ArrayList<>();
        private final boolean[] full = new boolean[teams.size()];
        private int ready = -1;

        @Override void begin() {
            for (int i = 0; i < teams.size(); i++) {
                Location l = place(i);
                for (int k = 0; k < 2; k++) { BlockDisplay d = box(l, k == 0 ? Boxes.concrete(teams.get(i).getColor()) : glass(teams.get(i))); d.setViewRange(8); light.add(d); }
                TeamFlag f = new TeamFlag(CeremonyCameras.ahead(l, 2.8, 0), teams.get(i), 2.2);
                f.at(3.4);
                flags.add(f);
                names.add(label(l.clone().add(0, 2.7, 0), "", 1.1f));
            }
            sound(Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 1f);
            title("crash.team", 50);
            plugin.getPresenter().walkTo(at(IslandPlan.PATH[0]), 0.16, () -> plugin.getPresenter().takeStage(at(IslandPlan.PATH[0])));
        }

        private Location place(int team) { return at(IslandPlan.meet(team)); }

        @Override Location place(Player p) { int i = team(p); return i < 0 ? at(0.5, IslandPlan.FEET, IslandPlan.MEET_Z, 180) : place(i); }

        @Override boolean step() {
            int all = 0, here = 0;
            if (t % 20 == 1) for (int i = 0; i < light.size(); i++) {
                double wide = i % 2 == 0 ? 0.25 : 0.9 + 0.2 * Math.sin(t * 0.1 + i);
                Boxes.put(light.get(i), 0, 35, 0, new Quaternionf().rotateY(t * 0.03f), wide, 70, wide, 20);
            }
            for (int i = 0; i < teams.size(); i++) {
                int n = 0;
                List<Player> m = members(teams.get(i));
                for (Player p : m) {
                    double d = flat(p.getLocation(), place(i));
                    if (d < 4.5) { n++; continue; }
                    if (t > 900 || still(p) && t > 60 + i * 10) { bring(p, place(i)); n++; continue; }
                    if (t % 5 == 0) hint(p, teams.get(i).getColor() + "§l" + CrashPlan.arrow(p.getYaw(), place(i).getX() - p.getX(), place(i).getZ() - p.getZ()) + " " + tr(p, "crash.find", Math.round(d)));
                }
                all += m.size();
                here += n;
                if (t % 10 == 0) names.get(i).setText(teams.get(i).getColor() + "§l" + teams.get(i).getDisplayName() + "\n§f" + n + "§7/§f" + m.size());
                if (!full[i] && n >= m.size()) {
                    full[i] = true;
                    flags.get(i).hoist(7.5);
                    fx.shockwave(place(i), 4, 16, Boxes.concrete(teams.get(i).getColor()));
                    w.spawnParticle(Particle.FIREWORK, place(i).add(0, 2, 0), 40, 1, 1, 1, 0.1);
                    try { TeamJingles.playNow(plugin, teams.get(i)); } catch (RuntimeException ignored) { }
                }
            }
            wave(t);
            desk.bar("crash.bar.team", BarColor.GREEN, all == 0 ? 1 : here / (double) all, here, all);
            if (ready < 0 && here >= all && t > 80) ready = t;
            return ready >= 0 && t - ready > 70;
        }

        @Override void end() { light.forEach(BlockDisplay::remove); names.forEach(TextDisplay::remove); if (over) noFlags(); }
    }

    private void wave(int t) { if (t % TeamFlag.STEP == 0) for (TeamFlag f : flags) f.wave(t, 8); }

    private void noFlags() { flags.forEach(TeamFlag::remove); flags.clear(); }

    // ── 4: after the torch ────────────────────────────────────────────────────

    /** The host goes from place to place and waits for who stays behind. */
    private abstract class Tour extends Part {
        private final List<IslandPlan.Spot> stops;
        private final double speed;
        private final Deque<Location> trail = new ArrayDeque<>();
        private int leg, waiting;
        private boolean walking;

        Tour(double speed, IslandPlan.Spot... stops) { this.speed = speed; this.stops = List.of(stops); }

        boolean there() { return leg >= stops.size() && !walking; }

        Location host() { Location l = plugin.getPresenter().position(); return l == null || l.getWorld() != w ? at(stops.get(0)) : l; }

        /** A few steps behind him. */
        Location behind() { return trail.isEmpty() ? host() : trail.peekFirst().clone(); }

        @Override Location place(Player p) { return behind(); }

        void walk() {
            Location h = host();
            if (t % 5 == 0) { h.setYaw(180); trail.addLast(h.clone()); if (trail.size() > 7) trail.removeFirst(); }
            if (t % 20 == 0) for (Player p : players()) {
                double d = p.getWorld() != w ? 999 : flat(p.getLocation(), h);
                if (d > (still(p) ? 9 : 34)) bring(p, behind());
                else if (d > 14) hint(p, "§e§l" + CrashPlan.arrow(p.getYaw(), h.getX() - p.getX(), h.getZ() - p.getZ()) + " " + tr(p, "crash.behind"));
            }
            if (walking || leg >= stops.size()) return;
            int near = 0;
            List<Player> all = players();
            for (Player p : all) if (p.getWorld() == w && flat(p.getLocation(), h) < 13) near++;
            if (near * 2 < all.size() && waiting++ < 100) return;
            waiting = 0;
            walking = true;
            Location to = at(stops.get(leg++));
            plugin.getPresenter().walkTo(to, speed, () -> walking = false);
        }

        /** He stands where he is now, and not back at the last stage. */
        void settle() { plugin.getPresenter().takeStage(at(stops.get(stops.size() - 1))); }
    }

    private final class Walk extends Tour {
        private final List<int[]> dark = new ArrayList<>(List.of(Island.lamps()));

        Walk() { super(0.115, Arrays.copyOfRange(IslandPlan.PATH, 1, 4)); }

        @Override void begin() {
            plugin.getPresenter().holdItem(Material.TORCH);
            title("crash.follow", 45);
            desk.bar("crash.bar.walk", BarColor.YELLOW, 1);
            tell("crash-path");
        }

        @Override boolean step() {
            walk();
            wave(t);
            Location h = host();
            if (t % 3 == 0) w.spawnParticle(Particle.FLAME, h.clone().add(0, 1.7, 0), 2, 0.15, 0.1, 0.15, 0.01);
            dark.removeIf(l -> {
                if (Math.hypot(l[0] + 0.5 - h.getX(), l[1] + 0.5 - h.getZ()) > 5) return false;
                island.light(l, true);
                w.playSound(h, Sound.ITEM_FIRECHARGE_USE, 0.8f, 1.2f);
                w.spawnParticle(Particle.FLAME, l[0] + 0.5, IslandPlan.FEET + 2.5, l[1] + 0.5, 20, 0.3, 0.3, 0.3, 0.04);
                return true;
            });
            if (t % 50 == 15) w.playSound(h.clone().add(rnd.nextInt(30) - 15, 8, rnd.nextInt(20) - 10), rnd.nextBoolean() ? Sound.ENTITY_PARROT_AMBIENT : Sound.ENTITY_FOX_SCREECH, 1.5f, 0.7f);
            return there() && !talking || t > 900;
        }

        @Override void end() { noFlags(); settle(); }
    }

    // ── 5: how points work ────────────────────────────────────────────────────

    private final class Rules extends Part {
        private static final int ORBS = 10, LATE = 300;
        private static final double TURN = 0.05, REACH = 10.5;
        private final Location middle = at(0.5, IslandPlan.FEET, IslandPlan.RULES_Z, 0);
        private final BlockDisplay[] arms = new BlockDisplay[2], orbs = new BlockDisplay[ORBS];
        private final double[][] orb = new double[ORBS][];
        private final int[] back = new int[ORBS];
        private final Map<UUID, Integer> score = new HashMap<>();
        private final Map<UUID, Integer> safe = new HashMap<>();
        private BlockDisplay hub;
        private TextDisplay board;
        private final int late = multiplier();

        private int multiplier() {
            int rounds = Math.max(1, plugin.getTournamentManager().getTotalRounds());
            return Math.max(2, (int) Math.round(plugin.getPointsManager().getMultiplierForRound(rounds)));
        }

        @Override void begin() {
            for (int i = 0; i < arms.length; i++) arms[i] = box(middle, i == 0 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE);
            hub = box(middle, Material.YELLOW_CONCRETE);
            Boxes.put(hub, 0, 0.7, 0, new Quaternionf(), 1, 1.4, 1, 10);
            for (int i = 0; i < ORBS; i++) { orbs[i] = box(middle, Material.GOLD_BLOCK); drop(i); }
            board = label(middle.clone().add(0, 4.2, 0), "", 1.8f);
            title("crash.rules", 50);
            desk.bar("crash.bar.rules", BarColor.PURPLE, 1);
            tell("crash-rules");
        }

        private void drop(int i) { double a = rnd.nextDouble() * Math.PI * 2, r = 3 + rnd.nextDouble() * 7; orb[i] = new double[]{Math.cos(a) * r, Math.sin(a) * r}; back[i] = 0; }

        @Override Location place(Player p) { double a = rnd.nextDouble() * Math.PI * 2; return middle.clone().add(Math.cos(a) * 7, 0.1, Math.sin(a) * 7); }

        private void points(Player p, int n, String key) {
            n *= t > LATE ? late : 1;
            int all = score.merge(p.getUniqueId(), n, Integer::sum);
            hint(p, tr(p, key, n, all));
            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1f + rnd.nextFloat() * 0.5f);
        }

        @Override boolean step() {
            double a = t * TURN;
            if (t % 2 == 0) for (int i = 0; i < arms.length; i++) {
                double b = a + i * Math.PI;
                Boxes.put(arms[i], Math.cos(b) * (REACH / 2 + 0.5), 0.38, Math.sin(b) * (REACH / 2 + 0.5), new Quaternionf().rotateY((float) -b), REACH, 0.36, 0.36, 2);
            }
            boolean bonus = t > LATE;
            if (t == LATE) {
                title("crash.late", 45, late);
                sound(Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.4f);
                for (BlockDisplay o : orbs) o.setBlock(Material.DIAMOND_BLOCK.createBlockData());
            }
            for (int i = 0; i < ORBS; i++) {
                if (back[i] > 0) { if (--back[i] == 0) drop(i); else continue; }
                if (t % 10 == 0) Boxes.put(orbs[i], orb[i][0], 1.1 + 0.15 * Math.sin(t * 0.1 + i), orb[i][1], new Quaternionf().rotateY(t * 0.06f), 0.5, 0.5, 0.5, 10);
            }
            for (Player p : players()) {
                if (p.getWorld() != w) continue;
                Location l = p.getLocation();
                double dx = l.getX() - middle.getX(), dz = l.getZ() - middle.getZ(), r = Math.hypot(dx, dz), up = l.getY() - middle.getY(), angle = Math.atan2(dz, dx);
                if (t > 40 && r > 1 && r < REACH + 0.5) for (int i = 0; i < arms.length; i++) {
                    if (!CrashPlan.swept(a - TURN + i * Math.PI, a + i * Math.PI, angle) || t < safe.getOrDefault(p.getUniqueId(), 0)) continue;
                    safe.put(p.getUniqueId(), t + 15);
                    if (up > 0.45) { if (up < 2) points(p, 10, "crash.jumped"); continue; }
                    p.setVelocity(new Vector(-Math.sin(angle) * 0.5, 0.42, Math.cos(angle) * 0.5));
                    p.sendHurtAnimation(0);
                    p.playSound(l, Sound.ENTITY_SLIME_ATTACK, 1f, 0.8f);
                    hint(p, tr(p, "crash.hit"));
                }
                for (int i = 0; i < ORBS; i++) if (back[i] == 0 && Math.hypot(dx - orb[i][0], dz - orb[i][1]) < 1.1 && up < 2) {
                    back[i] = 30;
                    Boxes.hide(orbs[i]);
                    fx.fly(bonus ? Material.DIAMOND : Material.GOLD_INGOT, middle.clone().add(orb[i][0], 1, orb[i][1]), board.getLocation(), 2, 14, 0.6, null);
                    points(p, 25, "crash.grabbed");
                }
            }
            if (t % 10 == 0) board();
            return t > 480 && !talking || t > 720;
        }

        private void board() {
            StringBuilder s = new StringBuilder("§d§lOEFENRONDE §8• §d§lPRACTICE").append(t > LATE ? " §b§lx" + late : "");
            List<Map.Entry<KMCTeam, Integer>> rows = new ArrayList<>();
            for (KMCTeam k : teams) { int n = 0; for (UUID id : k.getMembers()) n += score.getOrDefault(id, 0); rows.add(Map.entry(k, n)); }
            rows.sort((x, y) -> y.getValue() - x.getValue());
            for (var r : rows) s.append('\n').append(r.getKey().getColor()).append(r.getKey().getDisplayName()).append(" §f§l").append(r.getValue());
            board.setText(s.toString());
        }

        @Override void end() {
            for (BlockDisplay d : arms) if (d != null) d.remove();
            for (BlockDisplay d : orbs) if (d != null) d.remove();
            if (hub != null) hub.remove();
            if (board != null) board.remove();
        }
    }

    // ── 6: the games rise out of the water ────────────────────────────────────

    private static final List<Piece> ISLET = Piece.model("""
            SAND 0 -1.5 0 3.7 1.55 3.7
            SANDSTONE 0 -2.5 0 2.6 1 2.6
            GRASS_BLOCK 0 0.05 0 3.1 0.2 3.1""");

    private final class Arenas extends Tour {
        private final List<KMCGame> games = plugin.getGameManager().getEnabledGames();
        private final List<Figure> up = new ArrayList<>();
        private final List<TextDisplay> names = new ArrayList<>();
        private int shown;

        Arenas() { super(0.125, IslandPlan.PATH[4], new IslandPlan.Spot(0.5, IslandPlan.FEET, 28.5, 180), new IslandPlan.Spot(0.5, IslandPlan.FEET, 3.5, 180)); }

        @Override void begin() {
            title("crash.games", 45);
            desk.bar("crash.bar.games", BarColor.BLUE, 1);
            tell("crash-arenas");
        }

        /** The games stand from the far side to the plaza, so the walk begins with the first one. */
        private Location spot(int i) { int n = Math.min(games.size(), IslandPlan.MONUMENTS), from = ((n + 1) / 2) * 2; return at(IslandPlan.monument(from - 2 - (i / 2) * 2 + i % 2)); }

        private void rise(int i) {
            KMCGame g = games.get(i);
            boolean secret = plugin.getGameManager().isSurpriseHidden(g.getId());
            Location l = spot(i);
            Figure land = new Figure(l, ISLET, Material.SAND, 1), model = new Figure(l, secret ? Miniatures.secret() : Miniatures.of(g.getId()), Material.GOLD_BLOCK, 0.9);
            land.pose(0, -4, 1, 0);
            model.pose(2, -4, 1, 0);
            up.add(land);
            up.add(model);
            fx.later(3, () -> { land.pose(0, 0, 1, 22); model.pose(0, 0.25, 1, 22); });
            fx.later(20, () -> names.add(label(l.clone().add(0, 3.7, 0), secret ? "§e§l???" : "§e§l" + ChatColor.stripColor(MessageUtil.color(g.getDisplayName())), 1.1f)));
            w.spawnParticle(Particle.SPLASH, l, 120, 1.6, 0.3, 1.6, 0.2);
            w.spawnParticle(Particle.CLOUD, l, 15, 1.4, 0.2, 1.4, 0.05);
            w.playSound(l, Sound.ENTITY_GENERIC_SPLASH, 1.2f, 0.7f);
            sound(Sound.BLOCK_NOTE_BLOCK_PLING, 0.5f, (float) Math.pow(2, Math.min(24, i) / 12.0 - 1));
        }

        @Override boolean step() {
            walk();
            int n = Math.min(games.size(), IslandPlan.MONUMENTS);
            if (shown < n && t % 6 == 0 && host().getZ() < spot(shown).getZ() + 9) rise(shown++);
            if (t % 20 == 0) for (int i = 1; i < up.size(); i += 2) if (i < 2 * (shown - 2)) up.get(i).pose(t * 0.02, 0.3, 1, 20);
            return there() && !talking && shown >= n || t > 900;
        }

        @Override void end() { settle(); kept.addAll(up); keptNames.addAll(names); if (over) noGames(); }
    }

    private final List<Figure> kept = new ArrayList<>();
    private final List<TextDisplay> keptNames = new ArrayList<>();

    private void noGames() { kept.forEach(Figure::remove); keptNames.forEach(TextDisplay::remove); kept.clear(); keptNames.clear(); }

    // ── 7: every team on its plate ────────────────────────────────────────────

    private final List<BlockDisplay> plates = new ArrayList<>();

    private Location plate(int i) { return at(IslandPlan.plate(i)); }

    private void plates(double up, double size, int ticks) {
        for (int i = 0; i < plates.size(); i++) Boxes.put(plates.get(i), 0, up + 0.07, 0, new Quaternionf().rotateY(i % 2 * 0.785f + (float) up * 0.1f), 3.9 * size, 0.13 + i % 2 * 0.01, 3.9 * size, ticks);
    }

    private final class Plates extends Part {
        private final List<TextDisplay> names = new ArrayList<>();
        private final boolean[] full = new boolean[teams.size()];
        private int ready = -1;

        @Override void begin() {
            Location stage = plugin.getPodium().hostSpot();
            w.spawnParticle(Particle.CLOUD, stage.clone().add(0, 1, 0), 40, 0.5, 1, 0.5, 0.05);
            plugin.getPresenter().takeStage(stage);
            for (int i = 0; i < teams.size(); i++) {
                for (int k = 0; k < 2; k++) plates.add(box(plate(i), Boxes.concrete(teams.get(i).getColor())));
                names.add(label(plate(i).add(0, 2.9, 0), "", 1f));
            }
            plates(0, 1, 15);
            title("crash.plate", 50);
            tell("crash-plates");
        }

        @Override Location place(Player p) { int i = team(p); return i < 0 ? at(IslandPlan.LOBBY) : plate(i); }

        @Override boolean step() {
            int ok = 0;
            for (int i = 0; i < teams.size(); i++) {
                int n = 0;
                List<Player> m = members(teams.get(i));
                for (Player p : m) {
                    double d = flat(p.getLocation(), plate(i));
                    if (d < 2.5) { n++; continue; }
                    if (t > 700 || still(p) && t > 30 + i * 8) { bring(p, plate(i).add((rnd.nextDouble() - 0.5) * 2.4, 0.1, (rnd.nextDouble() - 0.5) * 2.4)); n++; continue; }
                    if (t % 5 == 0) hint(p, teams.get(i).getColor() + "§l" + CrashPlan.arrow(p.getYaw(), plate(i).getX() - p.getX(), plate(i).getZ() - p.getZ()) + " " + tr(p, "crash.stand"));
                }
                boolean all = n >= m.size();
                if (all) ok++;
                if (all && !full[i]) { fx.beam(plate(i), 14, 1.6, 24, Boxes.concrete(teams.get(i).getColor()), glass(teams.get(i))); w.playSound(plate(i), Sound.BLOCK_BEACON_ACTIVATE, 1.5f, 1.3f); }
                full[i] = all;
                if (t % 10 == 0) names.get(i).setText(teams.get(i).getColor() + "§l" + teams.get(i).getDisplayName() + "\n" + (all ? "§a§l✔" : "§f" + n + "§7/§f" + m.size()));
            }
            desk.bar("crash.bar.plate", BarColor.GREEN, teams.isEmpty() ? 1 : ok / (double) teams.size(), ok, teams.size());
            if (ok < teams.size()) ready = -1; else if (ready < 0) ready = t;
            return ready >= 0 && t - ready > 30 && !talking || t > 900;
        }

        @Override void end() { names.forEach(TextDisplay::remove); if (over) { plates.forEach(BlockDisplay::remove); plates.clear(); noGames(); } }
    }

    // ── 8: the start ──────────────────────────────────────────────────────────

    private final class Start extends Part {
        private boolean shown;

        @Override void begin() { desk.countdown(() -> shown = true); }

        @Override Location place(Player p) { int i = team(p); return i < 0 ? at(IslandPlan.LOBBY) : plate(i); }

        @Override boolean step() {
            if (t < 200 && t % 20 == 0) plates(0.02, 1 + 0.06 * (t / 20 % 2), 18);
            if (t == 199) plates(-0.5, 1, 3);
            if (t == 200) {
                plates(16, 1, 14);
                for (int i = 0; i < teams.size(); i++) fx.shockwave(plate(i), 6, 18, Boxes.concrete(teams.get(i).getColor()));
                for (Player p : players()) {
                    if (p.getWorld() != w) continue;
                    p.setVelocity(new Vector(0, 1.7, 0));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 120, 0, false, false, false));
                    p.playSound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_WIND_BURST, 1f, 0.7f);
                }
            }
            if (t == 216) plates(18, 0.001, 8);
            if (t == 230) { plates.forEach(BlockDisplay::remove); plates.clear(); }
            return shown || t > 2400;
        }

        @Override void end() { plates.forEach(BlockDisplay::remove); plates.clear(); noGames(); }
    }

    // ── Nothing may go wrong for anybody ──────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamage(EntityDamageEvent e) { if (e.getEntity() instanceof Player) e.setCancelled(true); }

    @EventHandler public void onFood(FoodLevelChangeEvent e) { e.setCancelled(true); }

    @EventHandler public void onDrop(PlayerDropItemEvent e) { e.setCancelled(true); }

    @EventHandler public void onBreak(BlockBreakEvent e) { if (e.getBlock().getWorld() == w) e.setCancelled(true); }

    @EventHandler public void onPlace(BlockPlaceEvent e) { if (e.getBlock().getWorld() == w) e.setCancelled(true); }

    /** Nobody gets up in the plane. */
    @EventHandler
    public void onDismount(EntityDismountEvent e) { if (seated && e.getEntity() instanceof Player p && p.isOnline() && e.getDismounted().getScoreboardTags().contains(Figure.TAG)) e.setCancelled(true); }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (over || now == null || !e.getPlayer().isOnline()) return;
            e.getPlayer().setPlayerTime(12600, false);
            bring(e.getPlayer(), now.place(e.getPlayer()));
        }, 10);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { if (e.getPlayer().isInsideVehicle()) { boolean s = seated; seated = false; e.getPlayer().leaveVehicle(); seated = s; } e.getPlayer().resetPlayerTime(); }
}
