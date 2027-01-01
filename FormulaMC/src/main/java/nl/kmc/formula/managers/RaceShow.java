package nl.kmc.formula.managers;

import nl.kmc.formula.FormulaMCPlugin;
import nl.kmc.formula.boat.Overtakes;
import nl.kmc.formula.models.Circuit;
import nl.kmc.formula.models.Racer;
import nl.kmc.formula.models.Route;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Lightable;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;
import java.util.function.BooleanSupplier;

/** Everything around the race: flags, a man who waves, the big screen, planes, a thousand lamps, the safety car, a commentator, the lap of honour and the podium. */
final class RaceShow {

    private static final int STEP = 2, MAX_LAMPS = 3000;
    private static final Color[] SMOKE = {Color.RED, Color.WHITE, Color.BLUE};

    private interface Scene { /** @return false when it is over */ boolean show(); void stop(); }
    /** Texts for everybody, each in his own language. */
    interface Voice { void chat(String key, Object... args); void title(String key, Object... args); }
    enum Flag { NONE, GREEN, YELLOW, CHEQUERED }

    private final FormulaMCPlugin plugin;
    private final Circuit c;
    private final BooleanSupplier paused;
    private final Voice voice;
    private final World w;
    private final Location line;                       // the middle of the line, looking the way they drive
    private final double fx, fz;
    private Route route;
    final Effects effects;
    final DriveFx drive;
    private final Random rnd = new Random();
    private final List<Scene> scenes = new ArrayList<>(), fresh = new ArrayList<>();
    private final List<Display> still = new ArrayList<>();
    private final List<Cloth> flags = new ArrayList<>();
    private final List<Block> lamps = new ArrayList<>();
    private final Overtakes overtakes = new Overtakes();
    private final Map<UUID, Integer> place = new HashMap<>();       // the point of the road where everybody is
    private final BukkitTask task;
    private int clock, talkAt, excited;
    private TextDisplay board;
    private String shown = "";
    private Mannequin man;
    private Cloth manFlag;
    private Flag flag = Flag.NONE;
    private RaceCar safety;
    private double safetyAt;                           // blocks since the start of the race
    private boolean safetyOut;
    private Honours honours;

    RaceShow(FormulaMCPlugin plugin, Circuit circuit, BooleanSupplier paused, Voice voice) {
        this.plugin = plugin;
        this.c = circuit;
        this.paused = paused;
        this.voice = voice;
        w = circuit.getWorld();
        float yaw = circuit.getSpawns().get(0).getYaw();
        line = circuit.getLine().center(w);
        line.setYaw(yaw);
        fx = -Math.sin(Math.toRadians(yaw));
        fz = Math.cos(Math.toRadians(yaw));
        if (circuit.getRoute().size() > 20) route = new Route(circuit.getRoute());
        effects = new Effects(plugin, paused);
        drive = new DriveFx(plugin);
        if (on("signs")) signs();
        if (on("screen")) screen();
        if (on("flag-man")) man();
        if (on("team-flags")) teamFlags();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, STEP, STEP);
    }

    private boolean on(String key) { return plugin.getConfig().getBoolean("show." + key, true); }
    Route route() { return route; }
    /** Somebody drove a whole lap in qualifying: from now on the road is known on a circuit that was made by hand. */
    void learn(List<double[]> path) { if (route == null) route = Route.driven(path); }
    private void add(Scene s) { fresh.add(s); }

    private void tick() {
        if (paused.getAsBoolean()) return;
        clock += STEP;
        drive.tick();
        if (excited > 0) excited -= STEP;
        if (clock % 4 == 0) for (Cloth f : flags) f.wave(clock + f.hashCode() % 50, 0, excited > 0 ? 2.4 : 0.9, 4);
        if (man != null && clock % 2 == 0) waveMan();
        scenes.addAll(fresh);
        fresh.clear();
        for (Scene s : List.copyOf(scenes)) {
            if (!scenes.contains(s)) continue;
            boolean more;
            try { more = s.show(); } catch (RuntimeException e) { plugin.getLogger().log(java.util.logging.Level.WARNING, "show", e); more = false; }
            if (!more) { s.stop(); scenes.remove(s); }
        }
    }

    /** Everything away and every lamp as it was. */
    void clear() {
        task.cancel();
        List.copyOf(scenes).forEach(Scene::stop);
        List.copyOf(fresh).forEach(Scene::stop);
        scenes.clear();
        fresh.clear();
        if (honours != null) { honours.stop(); honours = null; }
        drive.clear();
        effects.clear();
        still.forEach(Display::remove);
        flags.forEach(Cloth::remove);
        if (man != null) man.remove();
        if (manFlag != null) manFlag.remove();
        lamps.forEach(b -> light(b, false));
        lamps.clear();
    }

    // ── What always stands there ──────────────────────────────────────────────

    private TextDisplay text(Location at, double size, String text, Color back) {
        TextDisplay t = w.spawn(at, TextDisplay.class, d -> {
            Boxes.common(d);
            d.text(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(text));
            d.setBackgroundColor(back);
            d.setLineWidth(400);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f((float) size), new Quaternionf()));
        });
        still.add(t);
        return t;
    }

    private void signs() { for (var s : c.getSigns()) text(s.at(), s.size(), "§f§l" + s.text(), Color.fromARGB(230, 20, 24, 40)); }

    /** The big screen: where the circuit says, else above the road a little after the line. */
    private void screen() {
        Location at = c.getScreen();
        if (at == null) { at = line.clone().add(fx * 26, 13, fz * 26); at.setYaw(line.getYaw() + 180); }
        Quaternionf q = new Quaternionf().rotateY((float) Math.toRadians(-at.getYaw()));
        double[][] box = {{0, 0, -0.35, 11.4, 8.4, 0.3}, {0, 4.35, -0.3, 11.8, 0.3, 0.5}, {0, -4.35, -0.3, 11.8, 0.3, 0.5}, {-5.85, 0, -0.3, 0.3, 9, 0.5}, {5.85, 0, -0.3, 0.3, 9, 0.5}};
        for (int i = 0; i < box.length; i++) {
            BlockDisplay d = Boxes.block(at, i == 0 ? Material.BLACK_CONCRETE : Material.ORANGE_CONCRETE);
            Vector3f p = q.transform(new Vector3f((float) box[i][0], (float) box[i][1], (float) box[i][2]));
            Boxes.put(d, p.x, p.y, p.z, q, box[i][3], box[i][4], box[i][5], 0);
            still.add(d);
        }
        Location t = at.clone().subtract(0, 3.9, 0);
        board = text(t, 2.9, "§6§lFORMULA MC\n§f" + c.getDisplayName(), Color.fromARGB(0, 0, 0, 0));
    }

    /** The standings on the screen; only sent when something changed. */
    void standings(List<Racer> rank, int lap, boolean race) {
        if (board == null) return;
        StringBuilder s = new StringBuilder(safety != null ? "§e§l⚠ SAFETY CAR ⚠" : race ? "§6§l⚑ " + Math.clamp(lap, 1, c.getLaps()) + "/" + c.getLaps() : "§e§lQUALIFYING");
        for (int i = 0; i < Math.min(8, rank.size()); i++) {
            Racer r = rank.get(i);
            String name = r.getName().length() > 13 ? r.getName().substring(0, 13) : r.getName();
            s.append("\n§7").append(i + 1).append("  ").append(r.getChat()).append("█ §f").append(name);
            if (race && r.isFinished()) s.append(" §a⚑");
            else if (!race && r.getQualiMs() >= 0) s.append(" §e").append(FormulaGameManagerV2.fmt(r.getQualiMs()));
        }
        if (shown.contentEquals(s)) return;
        shown = s.toString();
        board.text(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(shown));
    }

    private void teamFlags() {
        var teams = plugin.getKmcCore().getTeamManager().getAllTeams().stream().toList();
        if (teams.isEmpty()) return;
        int i = 0;
        for (Location at : c.getFlags()) {
            if (i >= 40) break;
            Material m = Boxes.concrete(teams.get(i++ % teams.size()).getColor());
            flags.add(new Cloth(at, new Material[]{m}, 3, 1, 1.35));
        }
    }

    /** The man with the flag stands beside the line, on top of the wall. */
    private void man() {
        Location at = line.clone();
        for (double far = 5; far < 12; far += 0.5) {
            Location l = line.clone().add(-fz * far, 1, fx * far);
            if (l.getBlock().isPassable()) { at = l; continue; }
            int up = 0;
            while (up < 6 && !l.getBlock().isPassable()) { l.add(0, 1, 0); up++; }
            at = l;
            break;
        }
        at = at.getBlock().getLocation().add(0.5, 0, 0.5);
        at.setYaw(line.getYaw() + 155);
        Location stand = at;
        man = w.spawn(at, Mannequin.class, m -> {
            m.setPersistent(false); m.setGravity(false); m.setImmovable(true); m.setInvulnerable(true); m.setSilent(true); m.setCollidable(false); m.setDescription(null);
            if (m.getEquipment() != null) {
                m.getEquipment().setHelmet(dyed(Material.LEATHER_HELMET, Color.ORANGE));
                m.getEquipment().setChestplate(dyed(Material.LEATHER_CHESTPLATE, Color.ORANGE));
                m.getEquipment().setLeggings(dyed(Material.LEATHER_LEGGINGS, Color.WHITE));
            }
        });
        Location hand = stand.clone().add(-fx * 0.5 + fz * 0.3, 1.1, -fz * 0.5 - fx * 0.3);
        manFlag = new Cloth(hand, new Material[]{Material.LIME_CONCRETE}, 4, 3, 0.55);
    }
    private static ItemStack dyed(Material m, Color col) { ItemStack i = new ItemStack(m); i.editMeta(LeatherArmorMeta.class, x -> x.setColor(col)); return i; }

    private void waveMan() {
        boolean busy = flag != Flag.NONE;
        manFlag.wave(clock * 1.6, busy ? Math.sin(clock * 0.21) * 0.95 : 0.35, busy ? 1.8 : 0.6, STEP);
        if (busy && clock % 16 == 0) man.swingMainHand();
    }

    void flag(Flag f) {
        if (flag == f || manFlag == null) return;
        flag = f;
        manFlag.paint(switch (f) { case YELLOW -> new Material[]{Material.YELLOW_CONCRETE}; case CHEQUERED -> new Material[]{Material.BLACK_CONCRETE, Material.WHITE_CONCRETE}; default -> new Material[]{Material.LIME_CONCRETE}; });
    }

    // ── A thousand lamps ──────────────────────────────────────────────────────

    /** In the dark every redstone lamp around the track goes on, from the line along the whole road. */
    void lamps() {
        if (!on("lamps")) return;
        double a = line.getX() - 20, b = line.getZ() - 20, e = line.getX() + 20, d = line.getZ() + 20;
        List<double[]> all = new ArrayList<>(c.getRoute());
        c.getSpawns().forEach(l -> all.add(new double[]{l.getX(), 0, l.getZ()}));
        c.getCheckpoints().forEach(g -> { Location l = g.center(w); all.add(new double[]{l.getX(), 0, l.getZ()}); });
        for (double[] p : all) { a = Math.min(a, p[0]); e = Math.max(e, p[0]); b = Math.min(b, p[2]); d = Math.max(d, p[2]); }
        int low = Math.max(w.getMinHeight(), line.getBlockY() - 4), high = Math.min(w.getMaxHeight() - 1, line.getBlockY() + 44);
        Deque<int[]> chunks = new ArrayDeque<>();
        for (int x = (int) Math.floor(a - 34) >> 4; x <= (int) Math.floor(e + 34) >> 4; x++) for (int z = (int) Math.floor(b - 34) >> 4; z <= (int) Math.floor(d + 34) >> 4; z++) chunks.add(new int[]{x, z});
        add(new Scene() {
            final List<Block> found = new ArrayList<>();
            int on;
            @Override public boolean show() {
                for (int i = 0; i < 6 && !chunks.isEmpty(); i++) read(chunks.poll());
                if (!chunks.isEmpty()) return true;
                if (on == 0) found.sort(Comparator.comparingDouble(RaceShow.this::order));
                for (int i = 0; i < 40 && on < found.size(); i++) { Block l = found.get(on++); lamps.add(l); light(l, true); }
                return on < found.size();
            }
            @Override public void stop() { }
            private void read(int[] k) {
                if (!w.isChunkLoaded(k[0], k[1]) && !w.isChunkGenerated(k[0], k[1])) return;
                var snap = w.getChunkAt(k[0], k[1]).getChunkSnapshot(false, false, false);
                for (int y = low; y <= high; y++) {
                    if (snap.isSectionEmpty((y - w.getMinHeight()) >> 4)) { y |= 15; continue; }
                    for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++)
                        if (snap.getBlockType(x, y, z) == Material.REDSTONE_LAMP && found.size() < MAX_LAMPS) { Block l = w.getBlockAt((k[0] << 4) + x, y, (k[1] << 4) + z); if (l.getBlockData() instanceof Lightable q && !q.isLit()) found.add(l); }
                }
            }
        });
    }
    private double order(Block b) { return route == null ? b.getLocation().distanceSquared(line) : route.at(route.find(b.getX(), b.getZ())); }
    private static void light(Block b, boolean on) { if (b.getBlockData() instanceof Lightable l && l.isLit() != on) { l.setLit(on); b.setBlockData(l, false); } }
    int lampsOn() { return lamps.size(); }

    // ── Planes ────────────────────────────────────────────────────────────────

    /** Three planes over the straight, each with a ribbon of coloured smoke; under a roof they are paper planes. */
    void planes() {
        if (!on("planes")) return;
        double size = c.isIndoor() ? 0.3 : 1, high = c.isIndoor() ? 12 : 34, half = c.isIndoor() ? 45 : 150;
        Location mid = line.clone().add(0, high, 0);
        mid.setYaw(0);
        Quaternionf q = new Quaternionf().rotateY((float) Math.atan2(fx, fz));
        int ticks = c.isIndoor() ? 70 : 90;
        for (int i = 0; i < 3; i++) {
            int nr = i;
            double side = (i - 1) * 9 * size, back = Math.abs(i - 1) * 8 * size;
            Material paint = c.isIndoor() ? Material.WHITE_CONCRETE : List.of(Material.RED_CONCRETE, Material.WHITE_CONCRETE, Material.BLUE_CONCRETE).get(i);
            add(new Scene() {
                final double[][] model = {{0, 0, 0, 0.9, 0.9, 5.6}, {0, 0.1, 0.4, 7.6, 0.16, 1.5}, {0, 0.2, -2.5, 3, 0.14, 0.8}, {0, 0.9, -2.5, 0.14, 1.5, 0.9}, {0, 0, 2.9, 0.5, 0.5, 0.5}};
                final List<BlockDisplay> parts = new ArrayList<>();
                BlockDisplay ribbon;
                int age;
                @Override public boolean show() {
                    if (age == 0) {
                        for (int k = 0; k < model.length; k++) { BlockDisplay d = Boxes.block(mid, k == 4 ? Material.BLACK_CONCRETE : paint); d.setTeleportDuration(STEP + 1); d.setViewRange(8); parts.add(d); }
                        for (int k = 0; k < model.length; k++) { Vector3f p = q.transform(new Vector3f((float) (model[k][0] * size), (float) (model[k][1] * size), (float) (model[k][2] * size))); Boxes.put(parts.get(k), p.x, p.y, p.z, q, model[k][3] * size, model[k][4] * size, model[k][5] * size, 0); }
                        ribbon = Boxes.block(mid, List.of(Material.RED_STAINED_GLASS, Material.WHITE_STAINED_GLASS, Material.BLUE_STAINED_GLASS).get(nr));
                        ribbon.setViewRange(8);
                        if (nr == 1) for (Player p : w.getPlayers()) p.playSound(p.getLocation(), Sound.ITEM_ELYTRA_FLYING, 0.5f, 0.7f);
                    }
                    double t = Math.min(1, age / (double) ticks), far = -half + 2 * half * t - back, from = -half - back;
                    Location at = mid.clone().add(fx * far - fz * side, Math.sin(age * 0.05 + nr) * 0.6, fz * far + fx * side);
                    if (age <= ticks) for (BlockDisplay d : parts) d.teleport(at);
                    else if (age == ticks + STEP) parts.forEach(Boxes::hide);
                    double thick = (age <= ticks ? 0.7 : 0.7 * Math.max(0.001, 1 - (age - ticks) / 50.0)) * size, len = Math.max(0.1, far - from - 3 * size), m = from + len / 2;
                    Boxes.put(ribbon, fx * m - fz * side, 0, fz * m + fx * side, q, thick, thick * 0.7, len, age == 0 ? 0 : STEP);
                    if (age <= ticks) w.spawnParticle(Particle.DUST, at.clone().add(-fx * 4 * size, 0, -fz * 4 * size), 6, 0.5 * size, 0.3 * size, 0.5 * size, 0, new Particle.DustOptions(SMOKE[nr], (float) Math.max(1, 4 * size)), true);
                    age += STEP;
                    return age < ticks + 50;
                }
                @Override public void stop() { parts.forEach(BlockDisplay::remove); if (ribbon != null) ribbon.remove(); }
            });
        }
    }

    // ── The race ──────────────────────────────────────────────────────────────

    /** The flag goes down: green, planes, and the stands go wild. */
    void start() {
        flag(Flag.GREEN);
        excited = 120;
        planes();
        effects.later(160, () -> { if (flag == Flag.GREEN) flag(Flag.NONE); });
    }

    void finish(boolean first) {
        if (!first) return;
        flag(Flag.CHEQUERED);
        excited = 300;
        planes();
    }

    /** How far somebody has come since the start, in blocks; or NaN when the road is not known. */
    double far(Racer r, Location at) {
        if (route == null) return Double.NaN;
        int was = place.getOrDefault(r.getUuid(), -1), i = was < 0 ? route.find(at.getX(), at.getZ()) : route.follow(was, at.getX(), at.getZ());
        place.put(r.getUuid(), i);
        return Overtakes.total(r.getLapsCompleted(), r.getNextCheckpoint(), c.getCheckpoints().size(), route.driven(i, at.getX(), at.getZ()), route.length());
    }

    /** Twice a second while they race: who passed whom, and is it time for the safety car? @param far how far everybody has come */
    void watch(Map<UUID, Double> far, Map<UUID, Racer> racers, int drivers) {
        List<Overtakes.Pass> passes = overtakes.update(far);
        for (var p : passes) drive.flame(p.who());
        if (!passes.isEmpty() && on("commentator") && clock >= talkAt) {
            var p = passes.stream().min(Comparator.comparingInt(Overtakes.Pass::place)).get();
            Racer a = racers.get(p.who()), b = racers.get(p.whom());
            if (a != null && b != null) {
                String who = a.getChat() + a.getName(), whom = b.getChat() + b.getName();
                if (p.place() == 1) voice.chat("fmc.talk.lead", who, whom);
                else switch (rnd.nextInt(4)) {
                    case 0 -> voice.chat("fmc.talk.pass-1", who, whom, p.place());
                    case 1 -> voice.chat("fmc.talk.pass-2", who, whom, p.place());
                    case 2 -> voice.chat("fmc.talk.pass-3", who, whom, p.place());
                    default -> voice.chat("fmc.talk.pass-4", who, whom, p.place());
                }
                talkAt = clock + (p.place() == 1 ? 60 : 110);
            }
        }
        if (safetyOut || route == null || drivers < 3 || c.getLaps() < 2 || far.isEmpty()) return;
        double lead = Collections.max(far.values());
        if (lead < route.length() * 1.05) return;
        safetyOut = true;                                                         // one chance in a race, when the leader begins his second lap
        if (rnd.nextDouble() * 100 < plugin.getConfig().getDouble("safety-car.chance", 50)) safetyCar(lead);
    }

    void lastLap(Racer r) { if (on("commentator")) { voice.chat("fmc.talk.last-lap", r.getChat() + r.getName()); talkAt = clock + 60; } }

    /** It comes out of the pits in front of the leader, holds everybody up for a while, and turns off again. */
    void safetyCar(double lead) {
        if (safety != null || route == null) return;
        safetyAt = lead + 26;
        safety = new RaceCar(place(safetyAt, 7), null);
        flag(Flag.YELLOW);
        voice.title("fmc.safety-car");
        voice.chat("fmc.talk.safety-car");
        int ticks = plugin.getConfig().getInt("safety-car.seconds", 12) * 20;
        double speed = plugin.getConfig().getDouble("safety-car.speed", 0.6);
        add(new Scene() {
            int age;
            @Override public boolean show() {
                boolean leaves = age > ticks;
                safetyAt += speed * STEP * (leaves ? 1.8 : 1);
                double side = age < 30 ? 7 - 7 * age / 30.0 : leaves ? Math.min(7, (age - ticks) / 30.0 * 7) : 0;
                safety.move(place(safetyAt, side), age);
                if (age % 20 == 0) w.playSound(safety.at(), Sound.BLOCK_NOTE_BLOCK_BIT, 1.2f, age % 40 == 0 ? 1.2f : 0.9f);
                if (age == ticks) { flag(Flag.GREEN); voice.title("fmc.safety-in"); voice.chat("fmc.talk.safety-in"); effects.later(120, () -> { if (flag == Flag.GREEN) flag(Flag.NONE); }); }
                age += STEP;
                return age < ticks + 40;
            }
            @Override public void stop() { if (safety != null) safety.remove(); safety = null; }
        });
    }

    boolean safetyCarOut() { return safety != null; }

    private Location place(double blocks, double side) {
        Route.Spot s = route.spot(blocks);
        Location l = new Location(w, s.x() - s.dz() * side, s.y(), s.z() + s.dx() * side);
        l.setYaw(Track.yaw(s.dx(), s.dz()));
        return l;
    }

    /** The highest speed for somebody while the safety car is on the road: nobody passes it. Less than 0 = no limit. */
    double limit(double far) {
        if (safety == null || flag != Flag.YELLOW || Double.isNaN(far) || far < safetyAt - 9) return -1;
        double speed = plugin.getConfig().getDouble("safety-car.speed", 0.6);
        return far > safetyAt - 4 ? speed * 0.5 : speed;
    }

    /** Keeps the boat of somebody behind the safety car. */
    void hold(Racer r, org.bukkit.entity.Boat b, double far) {
        double most = limit(far);
        var v = r.getMotion().velocity();
        double speed = Math.hypot(v.getX(), v.getZ());
        if (most >= 0 && speed > most) b.setVelocity(new org.bukkit.util.Vector(v.getX() / speed * most, 0, v.getZ() / speed * most));
    }

    /** The race is over: the winner drives his lap of honour and the best three go to the podium. */
    void honours(List<Racer> best, Collection<Racer> all, Runnable after) {
        if (safety != null) { safety.remove(); safety = null; }
        flag(Flag.CHEQUERED);
        excited = 600;
        honours = new Honours(plugin, this, c, route, line, best, all, voice);
        add(new Scene() {
            @Override public boolean show() { return honours != null && honours.show(); }
            @Override public void stop() { boolean done = honours != null && honours.over(); if (honours != null) honours.stop(); honours = null; if (done) Bukkit.getScheduler().runTask(plugin, after); }
        });
    }

    /** Somebody on the podium shakes his bottle. */
    boolean spray(Player p) { return honours != null && honours.spray(p); }
    boolean honouring() { return honours != null; }
}
