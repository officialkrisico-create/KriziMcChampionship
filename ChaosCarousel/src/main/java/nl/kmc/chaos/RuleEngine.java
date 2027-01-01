package nl.kmc.chaos;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

/**
 * Makes the chosen rules happen. Every tick it is asked for each player where the world pulls him ({@link #drift}); sudden pushes go
 * through {@link Game#shove}. It never decides who is out: only falling does that.
 */
final class RuleEngine {

    /** What the rules need from the game. */
    interface Game {
        List<Player> alive();
        boolean mates(Player a, Player b);
        /** Remembers what pushed him last and pushes. */
        void shove(Player p, Rule why, double x, double y, double z);
        /** He broke a forbidden rule. */
        void broke(Player p, Rule rule);
        void tell(Player p, String key, Object... args);
        String tr(Player p, String key, Object... args);
        void dress(Player p);
        boolean bot(Player p);
        /** His name as it is above his head. */
        net.kyori.adventure.text.Component label(Player p);
        void strike(Player p, int pins);
    }

    private static final String KEY = "chaos_";
    private static final Attribute[] USED = {Attribute.GRAVITY, Attribute.SCALE, Attribute.MOVEMENT_SPEED, Attribute.STEP_HEIGHT};
    private static final double TWO_PI = Math.PI * 2;

    private final Stage stage;
    private final Disc disc;
    private final Random rnd;
    private final Game game;
    final double baseSpin;

    /** The active rules and how long they have been going. */
    private final Map<Rule, int[]> active = new LinkedHashMap<>();
    private Danger danger;
    private Rule dangerRule;
    private Trick trick;
    private Copies copies;
    /** Ticks until the rules stop. */
    int left = 999;
    private int way = 1;
    private Set<Integer> chosen = Set.of();
    private int colour, holeAt;
    private double windX, windZ;
    private Player magnet;
    private boolean lieAboutJumping;
    private final Map<UUID, UUID> chain = new HashMap<>();
    private final Map<UUID, Integer> counter = new HashMap<>(), bounced = new HashMap<>();
    private final Map<UUID, Boolean> wasOnGround = new HashMap<>();

    RuleEngine(Stage stage, Random rnd, double baseSpin, Game game) {
        this.stage = stage; this.disc = stage.disc; this.rnd = rnd; this.baseSpin = baseSpin; this.game = game;
        spin(1, 1, 1, 1);
    }

    boolean has(Rule r) { return active.containsKey(r); }
    Set<Rule> rules() { return active.keySet(); }
    boolean liesAboutJumping() { return lieAboutJumping; }
    /** The liar chooses before he is announced. */
    void prepareLie() { lieAboutJumping = rnd.nextBoolean(); }

    private void spin(double hub, double a, double b, double c) { double[] k = {hub, a, b, c}; for (int i = 0; i <= Disc.RINGS; i++) disc.wanted[i] = baseSpin * way * k[i]; }
    private void sound(Sound s, float volume, float pitch) { stage.world.playSound(stage.at(0, 3, 0), s, volume, pitch); }

    // ── Start and stop ────────────────────────────────────────────────────────

    void start(Rule r) {
        active.put(r, new int[1]);
        counter.clear();
        for (Player p : game.alive()) apply(p, r);
        switch (r) {
            case FASTER -> spin(2.4, 2.4, 2.4, 2.4);
            case RINGS -> spin(1, -1.6, 1.8, -1.6);
            case ICE -> stage.ice = true;
            case TRAMPOLINE -> { chosen = Laws.trapdoors(rnd, disc.rings); for (int t : chosen) stage.paint(t, Material.SLIME_BLOCK); }
            case HOLE -> holeAt = rnd.nextInt(Disc.SECTORS);
            case MAGNET -> { List<Player> l = game.alive(); if (!l.isEmpty()) { magnet = l.get(rnd.nextInt(l.size())); magnet.setGlowing(true); for (Player p : l) game.tell(p, "chaos.magnet", magnet.getName()); } }
            case CHAINED -> chain();
            case ARMS, HAMMER, BALL, METEORS, FLIPPERS, CANNONS, BOWLING -> { danger = Danger.of(r, stage, rnd); danger.game = game; dangerRule = r; }
            case CAKE, PIANO, DONUT, VANISH, SPIRAL, TWIN, SKYFALL -> trick = Trick.of(r, stage, rnd, game);
            case COPIES -> copies = new Copies(stage, rnd, game);
            default -> { }
        }
    }

    /** What a rule changes on the player himself; also for somebody who comes back halfway. */
    private void apply(Player p, Rule r) {
        switch (r) {
            case LOW_GRAVITY -> modify(p, Attribute.GRAVITY, r, -0.7);
            case HEAVY -> modify(p, Attribute.GRAVITY, r, 1.5);
            case TINY -> modify(p, Attribute.SCALE, r, -0.65);
            case GIANT -> modify(p, Attribute.SCALE, r, 1.0);
            case FAST -> modify(p, Attribute.MOVEMENT_SPEED, r, 0.5);
            case SPIRAL -> { var at = p.getAttribute(Attribute.STEP_HEIGHT); if (at != null && at.getModifiers().isEmpty()) at.addTransientModifier(new AttributeModifier(new NamespacedKey("kmc", KEY + "spiral"), 0.5, AttributeModifier.Operation.ADD_NUMBER)); }
            case BOWLING -> { ItemStack w = new ItemStack(Material.LEATHER_CHESTPLATE); w.editMeta(org.bukkit.inventory.meta.LeatherArmorMeta.class, m -> m.setColor(Color.WHITE)); p.getInventory().setChestplate(w); }
            case SAME_LOOK -> {
                p.getInventory().setHelmet(new ItemStack(Material.JACK_O_LANTERN));
                p.getInventory().setChestplate(new ItemStack(Material.LEATHER_CHESTPLATE));
            }
            default -> { }
        }
    }

    void applyAll(Player p) { active.keySet().forEach(r -> apply(p, r)); }

    private static void modify(Player p, Attribute a, Rule r, double amount) {
        var at = p.getAttribute(a);
        if (at == null) return;
        NamespacedKey key = new NamespacedKey("kmc", KEY + r.name().toLowerCase(Locale.ROOT));
        at.getModifiers().stream().filter(m -> m.getKey().equals(key)).toList().forEach(at::removeModifier);
        at.addTransientModifier(new AttributeModifier(key, amount, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }

    /** Takes everything of this game off a player. */
    static void clean(Player p) {
        for (Attribute a : USED) {
            var at = p.getAttribute(a);
            if (at != null) at.getModifiers().stream().filter(m -> m.getKey().getNamespace().equals("kmc") && m.getKey().getKey().startsWith(KEY)).toList().forEach(at::removeModifier);
        }
        p.setGlowing(false);
        p.removePotionEffect(org.bukkit.potion.PotionEffectType.LEVITATION);
    }

    void stopAll() {
        boolean dressed = has(Rule.SAME_LOOK) || has(Rule.BOWLING);
        active.clear();
        for (Player p : game.alive()) { clean(p); if (dressed) game.dress(p); }
        if (danger != null) danger.clear();
        danger = null;
        if (trick != null) trick.stop();
        trick = null;
        if (copies != null) copies.clear();
        copies = null;
        left = 999;
        magnet = null;
        chain.clear();
        stage.ice = false;
        stage.tower = 0;
        stage.plain();
        disc.closeAll();
        spin(1, 1, 1, 1);
        stage.face.mood(Mask.Mood.HAPPY);
    }

    void left(UUID id) { if (magnet != null && magnet.getUniqueId().equals(id)) magnet = null; chain.remove(id); chain.values().remove(id); }

    // ── Every tick ────────────────────────────────────────────────────────────

    void tick() {
        List<Player> players = game.alive();
        for (var e : active.entrySet()) { int t = e.getValue()[0]++; floor(e.getKey(), t, players); people(e.getKey(), t, players); }
        if (trick != null) trick.tick(active.get(trick.rule)[0] - 1, left, players);
        if (copies != null) copies.tick(disc.now, players);
        if (danger != null) danger.tick(players, (p, x, z, k, up) -> game.shove(p, dangerRule, x * k, up, z * k));
        for (Player p : players) stage.lift(p);
        for (Player p : players) wasOnGround.put(p.getUniqueId(), p.isOnGround());
    }

    /** Just before the picture is sent. */
    void draw(int ahead) { if (trick != null) trick.draw(ahead); }
    boolean threatens(double x, double z) { return danger != null && danger.threatens(x, z) || has(Rule.SAFE_COLOR) || has(Rule.BLACK_HOLE); }
    /** @return whether this was a copy of a player; then it is gone */
    boolean hitCopy(org.bukkit.entity.Entity e) { return copies != null && copies.hit(e); }

    private void floor(Rule r, int t, List<Player> players) {
        switch (r) {
            case FLIP -> { if (t % 70 == 0) { way = -way; spin(1.5, 1.5, 1.5, 1.5); sound(Sound.BLOCK_BELL_USE, 2f, 0.6f); } }
            case SLIDE -> {
                for (int s = 0; s < Disc.SECTORS; s += 2) { int k = Disc.tile(disc.rings, s); disc.slide[k] = 1.6 * (1 - Math.cos(t * TWO_PI / 90)); disc.slideSpeed[k] = 1.6 * Math.sin(t * TWO_PI / 90) * TWO_PI / 90; }
                if (t % 90 == 0) sound(Sound.BLOCK_PISTON_EXTEND, 2f, 0.5f);
            }
            case TRAPDOORS -> {
                int k = t % 84;
                if (k == 0) { chosen = Laws.trapdoors(rnd, disc.rings); for (int c : chosen) stage.hot[c] = true; }
                if (k < 34 && k % 8 == 0) { for (int c : chosen) stage.paint(c, k % 16 == 0 ? Material.ORANGE_CONCRETE : Material.BLACK_CONCRETE); sound(Sound.BLOCK_NOTE_BLOCK_HAT, 2f, 0.8f); }
                if (k == 34) { chosen.forEach(disc::open); sound(Sound.BLOCK_WOODEN_TRAPDOOR_OPEN, 3f, 0.5f); }
                if (k == 64) chosen.forEach(c -> { stage.paint(c, null); stage.hot[c] = false; disc.close(c); });
            }
            case WAVE -> {
                double at = (t % 46) / 30.0 * (disc.reach() + 2);
                for (int k = 0; k < Disc.TILES; k++) stage.lift[k] = 0.9 * Math.exp(-Math.pow((disc.middle(k) - at) / 1.8, 2));
                if (t % 46 == 0) sound(Sound.ENTITY_WARDEN_SONIC_BOOM, 0.6f, 1.6f);
                for (Player p : players) {
                    double x = x(p), z = z(p), d = Math.hypot(x, z);
                    if (p.isOnGround() && Math.abs(d - at) < 0.8 && ready(p, 20, t)) game.shove(p, r, x / Math.max(1, d) * 0.22, 0.52, z / Math.max(1, d) * 0.22);
                }
            }
            case SAFE_COLOR -> {
                int k = t % (Laws.COLOUR_TIME + 46);
                if (k == 0) {
                    colour = rnd.nextInt(4);
                    for (int c = 1; c < Disc.TILES; c++) stage.paint(c, Stage.colour(Laws.colour(c)));
                    stage.paint(0, Material.BLACK_CONCRETE);
                    stage.icons(List.of(Stage.colour(colour)));
                    sound(Sound.BLOCK_NOTE_BLOCK_PLING, 2f, 1f);
                }
                if (k < Laws.COLOUR_TIME && k % 10 == 0) for (Player p : players) { game.tell(p, "chaos.colour." + colour); p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 0.7f + k / 100f); }
                if (k == Laws.COLOUR_TIME) { disc.open(0); for (int c = 1; c < Disc.TILES; c++) if (Laws.colour(c) != colour) disc.open(c); sound(Sound.BLOCK_DECORATED_POT_SHATTER, 3f, 0.5f); }
                if (k == Laws.COLOUR_TIME + 30) disc.closeAll();
            }
            case HOLE -> {
                int step = t / 26, k = t % 26;
                if (k == 0) {
                    if (step > 0) for (int g = 1; g <= disc.rings; g++) { int open = Disc.tile(g, holeAt + step), shut = Disc.tile(g, holeAt + step - 2); disc.open(open); disc.close(shut); stage.paint(shut, null); stage.hot[shut] = false; }
                    for (int g = 1; g <= disc.rings; g++) { stage.paint(Disc.tile(g, holeAt + step + 1), Material.BLACK_CONCRETE); stage.hot[Disc.tile(g, holeAt + step + 1)] = true; }
                    sound(Sound.BLOCK_GRINDSTONE_USE, 1.5f, 0.5f);
                }
            }
            case TOWER -> {
                if (t < 40 && t % 8 == 0) { stage.paint(0, t % 16 == 0 ? Material.RED_CONCRETE : Material.YELLOW_CONCRETE); sound(Sound.BLOCK_NOTE_BLOCK_HAT, 2f, 0.6f); }
                if (t == 60) sound(Sound.BLOCK_PISTON_EXTEND, 3f, 0.5f);
                stage.tower = Math.max(0, Math.min(3, (t - 60) / 5.0));
                if (t > 40) for (Player p : players) { double x = x(p), z = z(p), d = Math.hypot(x, z); if (d < disc.edge[0] + 0.4 && ready(p, 8, t)) { if (d < 0.1) { x = 1; d = 1; } game.shove(p, r, x / d * 0.6, 0.4, z / d * 0.6); } }
            }
            case BLACK_HOLE -> {
                if (t < 40 && t % 8 == 0) stage.paint(0, t % 16 == 0 ? Material.PURPLE_CONCRETE : Material.BLACK_CONCRETE);
                if (t == 40) { disc.open(0); sound(Sound.BLOCK_PORTAL_TRIGGER, 1.5f, 1.4f); }
                if (t > 20 && t % 3 == 0) for (int i = 0; i < 6; i++) {
                    double a = rnd.nextDouble() * TWO_PI, d = 3 + rnd.nextDouble() * (disc.reach() - 3);
                    stage.world.spawnParticle(Particle.PORTAL, stage.at(Math.cos(a) * d, 0.4, Math.sin(a) * d), 0, -Math.cos(a) * d * 0.6, 0.2, -Math.sin(a) * d * 0.6, 1);
                }
            }
            case WIND -> {
                int k = t % 56;
                if (k == 0) { double a = rnd.nextDouble() * TWO_PI; windX = Math.cos(a); windZ = Math.sin(a); sound(Sound.ENTITY_BREEZE_INHALE, 3f, 0.7f); }
                if (k == 24) sound(Sound.ENTITY_BREEZE_WIND_BURST, 3f, 0.7f);
                if (t % 2 == 0) for (int i = 0; i < (k < 24 ? 3 : 14); i++) {
                    double a = rnd.nextDouble() * TWO_PI, d = Math.sqrt(rnd.nextDouble()) * disc.reach();
                    stage.world.spawnParticle(Particle.CLOUD, stage.at(Math.cos(a) * d, 0.3 + rnd.nextDouble() * 2, Math.sin(a) * d), 0, windX, 0.02, windZ, k < 24 ? 0.25 : 0.9);
                }
            }
            case EYE -> {
                int k = t % 120;
                if (k == 0) stage.face.mood(Mask.Mood.ASLEEP);
                if (k == 45) { stage.face.mood(Mask.Mood.WAKING); sound(Sound.BLOCK_BEACON_ACTIVATE, 2f, 1.6f); }
                if (k == 65) { stage.face.mood(Mask.Mood.STARING); sound(Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.6f, 1.3f); }
                if (k >= 65) for (Player p : players) if (looks(p) && ready(p, 40, t)) game.broke(p, r);
            }
            case SWAP -> {
                int k = t % 90;
                if (k >= 40 && k < 80 && k % 10 == 0) for (Player p : players) { game.tell(p, "chaos.swap", (80 - k) / 10); p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 0.8f + (k - 40) / 50f); }
                if (k == 80) swap(players);
            }
            default -> { }
        }
    }

    private void people(Rule r, int t, List<Player> players) {
        switch (r) {
            case BOUNCY -> { for (Player p : players) if (p.isOnGround() && ready(p, 7, t)) game.shove(p, r, 0, 0.58, 0); }
            case TRAMPOLINE -> { for (Player p : players) if (p.isOnGround() && chosen.contains(disc.tileAt(x(p), z(p))) && ready(p, 7, t)) { game.shove(p, r, 0, 0.95, 0); p.playSound(p.getLocation(), Sound.BLOCK_SLIME_BLOCK_PLACE, 1f, 0.8f); } }
            case NO_JUMP -> { for (Player p : players) if (jumps(p) && ready(p, 30, t)) game.broke(p, r); }
            case KEEP_MOVING -> { for (Player p : players) if (count(p, !moves(p)) > 26 && !game.bot(p)) { counter.put(p.getUniqueId(), 0); game.broke(p, r); } }
            case NO_SPRINT -> { for (Player p : players) if (count(p, p.isSprinting()) > 14) { counter.put(p.getUniqueId(), -20); game.broke(p, r); } }
            case LIAR -> {
                for (Player p : players) {
                    if (game.bot(p) || t < 20) continue;
                    // it says "do not jump": you have to jump; it says "do not stand still": you have to
                    boolean wrong = lieAboutJumping ? !p.getCurrentInput().isJump() : moves(p);
                    if (count(p, wrong) > (lieAboutJumping ? 45 : 16)) { counter.put(p.getUniqueId(), -10); game.broke(p, r); }
                }
            }
            case APART -> {
                for (int i = 0; i < players.size(); i++) for (int j = i + 1; j < players.size(); j++) {
                    Player a = players.get(i), b = players.get(j);
                    double dx = b.getLocation().getX() - a.getLocation().getX(), dz = b.getLocation().getZ() - a.getLocation().getZ(), d = Math.hypot(dx, dz);
                    if (d > 2.6 || Math.abs(a.getLocation().getY() - b.getLocation().getY()) > 2 || !ready(a, 12, t) | !ready(b, 12, t)) continue;
                    if (d < 0.05) { dx = 1; dz = 0; d = 1; }
                    stage.world.spawnParticle(Particle.ELECTRIC_SPARK, a.getLocation().add(dx / 2, 1, dz / 2), 25, 0.2, 0.4, 0.2, 0.4);
                    stage.world.playSound(a.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.5f, 1.7f);
                    game.shove(a, r, -dx / d * 0.65, 0.36, -dz / d * 0.65);
                    game.shove(b, r, dx / d * 0.65, 0.36, dz / d * 0.65);
                }
            }
            case CHAINED -> {
                if (t % 4 == 0) for (Player p : players) {
                    Player o = partner(p);
                    if (o == null || p.getUniqueId().compareTo(o.getUniqueId()) > 0 && p.getUniqueId().equals(chain.get(o.getUniqueId()))) continue;
                    var from = p.getLocation().add(0, 1, 0).toVector();
                    var step = o.getLocation().add(0, 1, 0).toVector().subtract(from);
                    int n = (int) Math.min(24, step.length() * 2) + 1;
                    for (int i = 0; i <= n; i++) stage.world.spawnParticle(Particle.CRIT, from.clone().add(step.clone().multiply(i / (double) n)).toLocation(stage.world), 1, 0, 0, 0, 0);
                }
            }
            default -> { }
        }
    }

    // ── Where the world pulls you ─────────────────────────────────────────────

    /** The speed (x, z) in blocks per tick with which a player is taken along right now. */
    double[] drift(Player p) {
        double x = x(p), z = z(p), h = p.getLocation().getY() - stage.floorY - 1, dx = 0, dz = 0, d = Math.max(0.01, Math.hypot(x, z));
        int tile = disc.tileAt(x, z);
        double[] own = trick == null ? null : trick.drift(p, x, z, h);
        if (own != null) { dx = own[0]; dz = own[1]; }
        else if (tile >= 0 && disc.holds(tile) && h > -0.6 && h < 5) {
            double w = disc.turn(Disc.ring(tile));
            dx = -z * w + x / d * disc.slideSpeed[tile];
            dz = x * w + z / d * disc.slideSpeed[tile];
        }
        if (h < -0.6) return new double[]{dx, dz};
        int[] wind = active.get(Rule.WIND), hole = active.get(Rule.BLACK_HOLE);
        if (wind != null && (wind[0] - 1) % 56 >= 24) { dx += windX * 0.19; dz += windZ * 0.19; }
        if (hole != null && hole[0] > 40) { dx -= x / d * 0.11; dz -= z / d * 0.11; }
        if (magnet != null && magnet != p && has(Rule.MAGNET)) { double[] to = towards(p, magnet, 2, 14, 0.12); dx += to[0]; dz += to[1]; }
        Player o = has(Rule.CHAINED) ? partner(p) : null;
        if (o != null) { double[] to = towards(p, o, 5, 60, Math.min(0.32, Math.max(0, (dist(p, o) - 5) * 0.09))); dx += to[0]; dz += to[1]; }
        return new double[]{dx, dz};
    }

    private static double dist(Player a, Player b) { return Math.hypot(a.getLocation().getX() - b.getLocation().getX(), a.getLocation().getZ() - b.getLocation().getZ()); }

    private static double[] towards(Player p, Player o, double min, double max, double speed) {
        double d = dist(p, o);
        if (d < min || d > max) return new double[2];
        return new double[]{(o.getLocation().getX() - p.getLocation().getX()) / d * speed, (o.getLocation().getZ() - p.getLocation().getZ()) / d * speed};
    }

    /** What must be added so the keys work the other way round: twice his own step, back. */
    double[] reverse(Player p) {
        if (!has(Rule.REVERSED)) return null;
        var in = p.getCurrentInput();
        var speed = p.getAttribute(Attribute.MOVEMENT_SPEED);
        int f = (in.isForward() ? 1 : 0) - (in.isBackward() ? 1 : 0), l = (in.isLeft() ? 1 : 0) - (in.isRight() ? 1 : 0);
        double[] w = Steps.walk(f, l, p.getLocation().getYaw(), speed == null ? 0.1 : speed.getValue(), p.isOnGround(), stage.ice, p.isSprinting(), in.isSneak());
        double x = -2 * w[0], z = -2 * w[1];
        if (p.isSprinting() && in.isJump() && !p.isOnGround() && wasOnGround.getOrDefault(p.getUniqueId(), false)) {      // a sprinting jump gives 0.2 extra ahead
            double a = Math.toRadians(p.getLocation().getYaw());
            x += Math.sin(a) * 0.4; z -= Math.cos(a) * 0.4;
        }
        return x == 0 && z == 0 ? null : new double[]{x, z};
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private double x(Player p) { return p.getLocation().getX() - stage.cx; }
    private double z(Player p) { return p.getLocation().getZ() - stage.cz; }
    private boolean jumps(Player p) { return p.getCurrentInput().isJump(); }
    private static boolean moves(Player p) { var i = p.getCurrentInput(); return i.isForward() || i.isBackward() || i.isLeft() || i.isRight(); }

    private boolean looks(Player p) {
        var to = stage.eye().toVector().subtract(p.getEyeLocation().toVector());
        return to.lengthSquared() > 0.01 && to.normalize().dot(p.getEyeLocation().getDirection()) > 0.9;
    }

    /** At most once every so many ticks for this player. */
    private boolean ready(Player p, int every, int t) {
        Integer last = bounced.get(p.getUniqueId());
        if (last != null && disc.now - last < every) return false;
        bounced.put(p.getUniqueId(), disc.now);
        return true;
    }

    private int count(Player p, boolean on) { int n = on || counter.getOrDefault(p.getUniqueId(), 0) < 0 ? counter.getOrDefault(p.getUniqueId(), 0) + 1 : 0; counter.put(p.getUniqueId(), n); return n; }

    private void swap(List<Player> players) {
        List<Player> l = new ArrayList<>(players);
        l.removeIf(p -> p.getLocation().getY() < stage.floorY + 0.5);
        if (l.size() < 2) return;
        Collections.shuffle(l, rnd);
        List<Location> to = l.stream().map(Player::getLocation).toList();
        for (int i = 0; i < l.size(); i++) {
            Player p = l.get(i);
            stage.world.spawnParticle(Particle.PORTAL, p.getLocation().add(0, 1, 0), 40, 0.3, 0.8, 0.3, 0.6);
            p.teleport(to.get((i + 1) % l.size()));
            p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
        }
    }

    /** Ties everybody to somebody, a team mate when there is one; the odd one out is tied to a pair. */
    private void chain() {
        chain.clear();
        List<Player> free = new ArrayList<>(game.alive());
        Collections.shuffle(free, rnd);
        Player before = null;
        while (free.size() > 1) {
            Player a = free.remove(0), b = free.stream().filter(o -> game.mates(a, o)).findFirst().orElse(free.get(0));
            free.remove(b);
            chain.put(a.getUniqueId(), b.getUniqueId());
            chain.put(b.getUniqueId(), a.getUniqueId());
            game.tell(a, "chaos.chained", b.getName());
            game.tell(b, "chaos.chained", a.getName());
            before = a;
        }
        if (!free.isEmpty() && before != null) { chain.put(free.get(0).getUniqueId(), before.getUniqueId()); game.tell(free.get(0), "chaos.chained", before.getName()); }
    }

    private Player partner(Player p) {
        UUID id = chain.get(p.getUniqueId());
        if (id == null) return null;
        Player o = Bukkit.getPlayer(id);
        return o != null && o.getWorld() == p.getWorld() && !nl.kmc.core.Ghosts.isOut(o) ? o : null;
    }
}
