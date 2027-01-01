package nl.kmc.chaos;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/**
 * The rules that turn the floor into something else: a cake that falls into slices, a piano, a donut, a floor that is gone behind you, a
 * staircase, and two rules with discs of their own. At most one is active, because they all need the floor.
 */
abstract class Trick {

    /** The highest step of the staircase. */
    static final int STAIRS = 5;
    /** At most this part of the tiles may be open at once in the rules where the players open them. */
    private static final double MOST_OPEN = 0.3;

    protected final Stage s;
    protected final Disc d;
    protected final Random rnd;
    protected final RuleEngine.Game game;
    protected final Rule rule;

    Trick(Rule rule, Stage s, Random rnd, RuleEngine.Game game) { this.rule = rule; this.s = s; this.d = s.disc; this.rnd = rnd; this.game = game; }

    static Trick of(Rule r, Stage s, Random rnd, RuleEngine.Game g) {
        return switch (r) {
            case CAKE -> new Cake(r, s, rnd, g);
            case PIANO -> new Piano(r, s, rnd, g);
            case DONUT -> new Donut(r, s, rnd, g);
            case VANISH -> new Vanish(r, s, rnd, g);
            case SPIRAL -> new Spiral(r, s, rnd, g);
            case TWIN -> new Twin(r, s, rnd, g);
            case SKYFALL -> new Skyfall(r, s, rnd, g);
            default -> null;
        };
    }

    /** @param t ticks since the start, {@code left} ticks until the end */
    abstract void tick(int t, int left, List<Player> players);
    /** The speed with which the floor of this rule takes somebody along, or null when the ordinary floor does that. */
    double[] drift(Player p, double x, double z, double h) { return null; }
    /** Before every picture. */
    void draw(int ahead) { }
    void stop() { }

    protected double x(Player p) { return p.getLocation().getX() - s.cx; }
    protected double z(Player p) { return p.getLocation().getZ() - s.cz; }
    protected double height(Player p) { return p.getLocation().getY() - s.floorY - 1; }
    protected void sound(Sound q, float volume, float pitch) { s.world.playSound(s.at(0, 3, 0), q, volume, pitch); }
    protected int tileOf(Player p) { return p.isOnGround() && Math.abs(height(p)) < 0.7 ? d.tileAt(x(p), z(p)) : -1; }
    protected void blink(int tile, int t, Material a, Material b) { s.hot[tile] = true; s.paint(tile, t / 8 % 2 == 0 ? a : b); }
    private boolean mayOpen() { int n = 0, all = 1 + d.rings * Disc.SECTORS; for (int i = 0; i < all; i++) if (!d.holds(i)) n++; return n < all * MOST_OPEN; }

    // ── Cake ──────────────────────────────────────────────────────────────────

    /** Four slices drift away from the hub and come back. */
    static final class Cake extends Trick {
        static final double FAR = 2.3;
        private static final int ROUND = 110;
        Cake(Rule r, Stage s, Random rnd, RuleEngine.Game g) { super(r, s, rnd, g); }
        /** How far apart after t ticks, with this many left: always together at the start and at the end. */
        static double split(int t, int left) { return t < 30 ? 0 : FAR * (1 - Math.cos((t - 30) * Math.PI * 2 / ROUND)) / 2 * Math.max(0, Math.min(1, left / 30.0)); }
        @Override void tick(int t, int left, List<Player> players) {
            if (t == 0) {
                d.lineUp();
                s.paint(0, Material.RED_CONCRETE);
                for (int i = 1; i < Disc.TILES; i++) s.paint(i, Disc.ring(i) == 2 ? Material.PINK_CONCRETE : d.step(i) % 4 == 0 && Disc.ring(i) == 3 ? Material.RED_CONCRETE : Material.WHITE_CONCRETE);
            }
            d.keepInLine();
            d.split = split(t, left);
            d.splitSpeed = split(t + 1, left - 1) - d.split;
            if (t >= 20 && (t - 20) % ROUND == 0) sound(Sound.ENTITY_PLAYER_ATTACK_SWEEP, 3f, 0.5f);
            if (t > 30 && (t - 30) % ROUND == 0) sound(Sound.BLOCK_SLIME_BLOCK_PLACE, 3f, 0.5f);
            for (int i = 1; i < Disc.TILES; i++) s.hot[i] = d.split > 1;
        }
        @Override double[] drift(Player p, double x, double z, double h) {
            int t = d.tileAt(x, z);
            if (t < 0 || h < -0.6 || h > 5) return new double[2];
            double w = d.turn(Disc.ring(t)), a = t == 0 ? 0 : d.sliceAngle(d.slice(t)), v = t == 0 ? 0 : d.splitSpeed;
            return new double[]{-z * w + Math.cos(a) * v, x * w + Math.sin(a) * v};
        }
    }

    // ── Piano ─────────────────────────────────────────────────────────────────

    /** Every tile is a key: it sounds when you step on it, sinks while you stay, and then falls. */
    static final class Piano extends Trick {
        private static final int HOLD = 40, AWAY = 46;
        private static final int[] SCALE = {0, 2, 4, 5, 7, 9, 11, 12};
        private final int[] press = new int[Disc.TILES], back = new int[Disc.TILES];
        private final Map<UUID, Integer> on = new HashMap<>();
        Piano(Rule r, Stage s, Random rnd, RuleEngine.Game g) { super(r, s, rnd, g); }
        @Override void tick(int t, int left, List<Player> players) {
            boolean[] stood = new boolean[Disc.TILES];
            for (Player p : players) {
                int k = tileOf(p);
                if (k < 0) continue;
                stood[k] = true;
                if (Objects.equals(on.put(p.getUniqueId(), k), k)) continue;
                int n = SCALE[Disc.sector(k) % 8] + (Disc.ring(k) % 2 == 0 ? 12 : 0);
                s.world.playSound(p.getLocation(), Disc.ring(k) < 2 ? Sound.BLOCK_NOTE_BLOCK_BASS : Sound.BLOCK_NOTE_BLOCK_HARP, 1.4f, (float) Math.pow(2, (n - 12) / 12.0));
                s.world.spawnParticle(Particle.NOTE, p.getLocation().add(0, 2.2, 0), 1, 0.2, 0.1, 0.2, 1);
            }
            for (int k = 0; k < Disc.TILES; k++) {
                if (Disc.ring(k) > d.rings) continue;
                if (back[k] > 0) {
                    if (--back[k] == 0) { d.close(k); press[k] = 0; }
                    continue;
                }
                press[k] = Math.max(0, Math.min(HOLD, press[k] + (stood[k] ? 1 : t % 2 == 0 ? -1 : 0)));
                s.lift[k] = -0.3 * press[k] / HOLD;
                boolean soon = press[k] > HOLD * 0.55;
                s.hot[k] = soon;
                s.paint(k, soon ? Material.RED_CONCRETE : Disc.sector(k) % 2 == 0 && k != 0 ? Material.BLACK_CONCRETE : Material.WHITE_CONCRETE);
                if (press[k] >= HOLD && left > AWAY && mayFall()) {
                    d.open(k);
                    back[k] = AWAY;
                    s.world.playSound(s.at(0, 1, 0), Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, 1.5f, 0.6f);
                }
            }
        }
        private boolean mayFall() { return super.mayOpen(); }
    }

    // ── Donut ─────────────────────────────────────────────────────────────────

    /** The middle falls out. */
    static final class Donut extends Trick {
        private static final int WARN = 52;
        private static final Material[] SPRINKLES = {Material.PINK_CONCRETE, Material.PINK_CONCRETE, Material.MAGENTA_CONCRETE, Material.PINK_CONCRETE, Material.LIGHT_BLUE_CONCRETE, Material.PINK_CONCRETE, Material.PINK_CONCRETE, Material.YELLOW_CONCRETE};
        Donut(Rule r, Stage s, Random rnd, RuleEngine.Game g) { super(r, s, rnd, g); }
        /** The tiles that fall: the hub, and the first ring while there are three. */
        static boolean middle(int tile, int rings) { return tile == 0 || rings == Disc.RINGS && Disc.ring(tile) == 1; }
        @Override void tick(int t, int left, List<Player> players) {
            if (t > WARN) return;
            for (int k = 0; k < Disc.TILES; k++) {
                if (!middle(k, d.rings)) { if (t == 0) s.paint(k, SPRINKLES[rnd.nextInt(SPRINKLES.length)]); continue; }
                blink(k, t, Material.BROWN_CONCRETE, Material.BLACK_CONCRETE);
                if (t == WARN) d.open(k);
            }
            if (t % 8 == 0 && t < WARN) sound(Sound.BLOCK_NOTE_BLOCK_HAT, 2f, 0.6f + t / 60f);
            if (t == WARN) { sound(Sound.ENTITY_PLAYER_BURP, 3f, 0.5f); sound(Sound.BLOCK_DECORATED_POT_SHATTER, 3f, 0.5f); }
        }
    }

    // ── Gone behind you ───────────────────────────────────────────────────────

    /** A tile you leave is gone for a moment, unless somebody else is on it. */
    static final class Vanish extends Trick {
        private static final int WAIT = 9, AWAY = 34;
        private final Map<UUID, Integer> on = new HashMap<>();
        private final int[] at = new int[Disc.TILES];
        Vanish(Rule r, Stage s, Random rnd, RuleEngine.Game g) { super(r, s, rnd, g); }
        @Override void tick(int t, int left, List<Player> players) {
            Set<Integer> stood = new HashSet<>();
            for (Player p : players) {
                int k = tileOf(p);
                if (k < 0) continue;
                stood.add(k);
                Integer before = on.put(p.getUniqueId(), k);
                if (before != null && before != k && at[before] == 0 && t > 20 && left > 20) at[before] = 1;
            }
            for (int k = 0; k < Disc.TILES; k++) {
                if (at[k] == 0) continue;
                if (at[k] <= WAIT && stood.contains(k)) { at[k] = 0; s.paint(k, null); s.hot[k] = false; continue; }
                if (at[k] == 1) { s.paint(k, Material.LIGHT_GRAY_CONCRETE); s.hot[k] = true; }
                if (at[k] == WAIT) {
                    if (!super.mayOpen()) { at[k] = 0; s.paint(k, null); s.hot[k] = false; continue; }
                    d.open(k);
                    double a = d.tileAngle(k), m = d.middle(k);
                    Location l = s.at(Math.cos(a) * m, 0.2, Math.sin(a) * m);
                    s.world.playSound(l, Sound.ENTITY_ITEM_PICKUP, 1f, 0.6f);
                    s.world.spawnParticle(Particle.POOF, l, 8, 0.8, 0.1, 0.8, 0.02);
                }
                if (at[k]++ == WAIT + AWAY) { d.close(k); s.paint(k, null); s.hot[k] = false; at[k] = 0; }
            }
        }
    }

    // ── The staircase ─────────────────────────────────────────────────────────

    /** The floor becomes a turning spiral staircase, and the lowest steps fall away one by one. */
    static final class Spiral extends Trick {
        private static final int FROM = 24, PER = 14, FIRST = 130, NEXT = 44, WARN = 30;
        Spiral(Rule r, Stage s, Random rnd, RuleEngine.Game g) { super(r, s, rnd, g); }
        /** How high the step at this place ends up, 0..5. */
        static int top(int step) { return step * (STAIRS + 1) / Disc.SECTORS; }
        private int goal(int k) { return k == 0 ? 0 : top(d.step(k)); }
        @Override void tick(int t, int left, List<Player> players) {
            if (t == 0) { d.lineUp(); sound(Sound.BLOCK_PISTON_EXTEND, 3f, 0.5f); }
            d.keepInLine();
            double grown = Math.max(0, (t - FROM) / (double) PER);
            int soon = t >= FROM && (t + 5 - FROM) % PER == 0 ? (t + 5 - FROM) / PER : 0;              // this step comes up in five ticks
            for (int k = 1; k < Disc.TILES; k++) {
                int g = goal(k);
                s.height[k] = Math.min(g, grown + Stage.STEP / (double) PER * (t < FROM ? 0 : 1));
                d.level[k] = (int) Math.min(g, grown);
                if (t < FIRST - WARN) s.paint(k, g % 2 == 0 ? Material.QUARTZ_BLOCK : Material.GOLD_BLOCK);
            }
            if (soon > 0 && soon <= STAIRS) {
                sound(Sound.BLOCK_STONE_PLACE, 2f, 0.5f + soon * 0.1f);
                for (Player p : players) { int k = d.tileAt(x(p), z(p)); if (k > 0 && goal(k) >= soon && p.isOnGround()) game.shove(p, rule, 0, 0.43, 0); }
            }
            for (int g = 0; g < STAIRS - 1; g++) {
                int k = t - (FIRST + g * NEXT);
                if (k < -WARN || k > 0) continue;
                for (int i = 0; i < Disc.TILES; i++) if (Disc.ring(i) <= d.rings && goal(i) == g) { if (k == 0) d.open(i); else blink(i, k + WARN, Material.RED_CONCRETE, Material.BLACK_CONCRETE); }
                if (k == 0) sound(Sound.BLOCK_DECORATED_POT_SHATTER, 3f, 0.5f); else if (k % 8 == 0) sound(Sound.BLOCK_NOTE_BLOCK_HAT, 2f, 0.8f);
            }
        }
        @Override double[] drift(Player p, double x, double z, double h) {
            int k = d.tileAt(x, z);
            if (k < 0 || !d.holds(k) || h < -0.6 || h > STAIRS + 4) return new double[2];
            double w = d.turn(Disc.ring(k));
            return new double[]{-z * w, x * w};
        }
    }

    // ── A disc of its own ─────────────────────────────────────────────────────

    /** A small round floor next to or above the big one. */
    static final class Deck {
        private final Stage s;
        final double x, z, radius;
        /** How high it stands; the blocks are at the whole number below. */
        double y, angle, speed;
        private final List<org.bukkit.entity.BlockDisplay> parts = new ArrayList<>();
        private final Set<org.bukkit.block.Block> placed = new HashSet<>();

        Deck(Stage s, double x, double z, double radius, Material floor, Material edge) {
            this.s = s; this.x = x; this.z = z; this.radius = radius;
            for (int i = 0; i < 4; i++) parts.add(s.box(i % 2 == 0 ? floor : edge));
            parts.add(s.box(Material.GOLD_BLOCK));
        }
        boolean on(double px, double pz, double h) { return Math.hypot(px - x, pz - z) < radius && h > y - 0.7 && h < y + 4; }
        double[] carry(double px, double pz) { return new double[]{-(pz - z) * speed, (px - x) * speed}; }
        void turn() { angle += speed; }
        void draw(int ahead, double up) {
            for (int i = 0; i < 4; i++) Stage.put(parts.get(i), x, y + up - 0.24 + i * 0.004, z, new org.joml.Quaternionf().rotateY((float) (-angle - speed * ahead - i * Math.PI / 4)), 2 * radius, 0.5, 2 * radius * Math.tan(Math.PI / 8), Stage.STEP);
            Stage.put(parts.get(4), x, y + up - 0.9, z, new org.joml.Quaternionf().rotateY((float) (-angle - speed * ahead)), radius, 0.9, radius, Stage.STEP);
        }
        void solid(boolean on) {
            if (!on) { for (var b : placed) if (b.getType() == Material.BARRIER) b.setType(Material.AIR, false); placed.clear(); return; }
            if (!placed.isEmpty()) return;
            int n = (int) Math.ceil(radius) + 1;
            for (int a = -n; a <= n; a++) for (int c = -n; c <= n; c++) {
                var b = s.at(x, y - 1, z).add(a, 0.5, c).getBlock();
                if (b.isEmpty() && Math.hypot(b.getX() + 0.5 - s.cx - x, b.getZ() + 0.5 - s.cz - z) < radius) { b.setType(Material.BARRIER, false); placed.add(b); }
            }
        }
        boolean isSolid() { return !placed.isEmpty(); }
        void clear() { solid(false); parts.forEach(org.bukkit.entity.Entity::remove); }
    }

    // ── Two small discs ───────────────────────────────────────────────────────

    /** Two small discs come up next to the big one and turn against it, like cogs. Half of the big floor falls away in turns. */
    static final class Twin extends Trick {
        static final double GAP = 1.4, SIZE = 4.2;
        private static final int UP = 40, ROUND = 100, WARN = 44, AWAY = 34, END = 50;
        private final List<Deck> moons = new ArrayList<>();
        private int t, first;
        private boolean quiet;
        Twin(Rule r, Stage s, Random rnd, RuleEngine.Game g) {
            super(r, s, rnd, g);
            double a = rnd.nextDouble() * Math.PI, far = d.reach() + GAP + SIZE;
            for (int i = 0; i < 2; i++) moons.add(new Deck(s, Math.cos(a + i * Math.PI) * far, Math.sin(a + i * Math.PI) * far, SIZE, Material.LIME_CONCRETE, Material.YELLOW_CONCRETE));
            sound(Sound.BLOCK_PISTON_EXTEND, 3f, 0.6f);
        }
        @Override void tick(int t, int left, List<Player> players) {
            this.t = t;
            if (t == 0) first = left > 200 ? 60 : 16;
            for (Deck m : moons) { m.speed = -d.turn(d.rings) * d.reach() / SIZE; m.turn(); if (t == UP) m.solid(true); }
            if (left == END) for (Player p : players) { game.tell(p, "chaos.twin-end"); p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 1f, 1.4f); }
            int k = t - first;
            if (k < 0) return;
            if (left < END + AWAY && k % ROUND <= WARN) { if (!quiet) { quiet = true; s.plain(); } return; }                     // no new turn just before the end
            int half = k / ROUND % 2;
            k %= ROUND;
            for (int i = 1; i < 1 + d.rings * Disc.SECTORS; i++) {
                if (Disc.sector(i) / 2 % 2 != half) continue;
                if (k < WARN) blink(i, k, Material.ORANGE_CONCRETE, Material.BLACK_CONCRETE);
                if (k == WARN) d.open(i);
                if (k == WARN + AWAY) { d.close(i); s.paint(i, null); s.hot[i] = false; }
            }
            if (k < WARN && k % 8 == 0) sound(Sound.BLOCK_NOTE_BLOCK_HAT, 2f, 0.7f);
            if (k == WARN) sound(Sound.BLOCK_WOODEN_TRAPDOOR_OPEN, 3f, 0.5f);
        }
        @Override void draw(int ahead) { double f = Math.min(1, (t + ahead) / (double) UP); for (Deck m : moons) m.draw(ahead, -12 * (1 - f) * (1 - f)); }
        @Override double[] drift(Player p, double x, double z, double h) { for (Deck m : moons) if (m.isSolid() && m.on(x, z, h)) return m.carry(x, z); return null; }
        @Override void stop() { moons.forEach(Deck::clear); }
    }

    // ── Falling up ────────────────────────────────────────────────────────────

    /** A second disc comes down above the wheel, and everybody falls up to it. At the end you fall back. */
    static final class Skyfall extends Trick {
        private static final int GO = 46, LIFT = 8;
        final Deck deck;
        private final Set<UUID> flying = new HashSet<>();
        private int t, first = -1;
        Skyfall(Rule r, Stage s, Random rnd, RuleEngine.Game g) {
            super(r, s, rnd, g);
            deck = new Deck(s, 0, 0, d.reach() * 0.72, Material.LIGHT_BLUE_CONCRETE, Material.WHITE_CONCRETE);
            deck.y = Math.round(d.radius * 0.5 + 6.3);
            sound(Sound.BLOCK_BEACON_POWER_SELECT, 3f, 0.6f);
        }
        @Override void tick(int t, int left, List<Player> players) {
            this.t = t;
            deck.speed = -d.turn(0) * 1.3;
            deck.turn();
            if (t < GO && t % 10 == 0) sound(Sound.BLOCK_NOTE_BLOCK_BIT, 2f, 0.6f + t / 50f);
            if (t == GO) {
                sound(Sound.ENTITY_SHULKER_SHOOT, 3f, 0.5f);
                for (Player p : players) {
                    if (height(p) < -0.5) continue;
                    flying.add(p.getUniqueId());
                    if (!game.bot(p)) p.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 120, LIFT, true, false, false));
                }
            }
            for (Player p : players) {
                if (!flying.contains(p.getUniqueId())) continue;
                double h = height(p);
                if (t % 3 == 0) s.world.spawnParticle(Particle.END_ROD, p.getLocation(), 2, 0.2, 0.1, 0.2, 0.01);
                if (game.bot(p) && first >= 0 && t >= first + 8) { Location l = p.getLocation(); l.setY(s.floorY + 1 + deck.y + 0.1); p.teleport(l); flying.remove(p.getUniqueId()); continue; }
                if (h > deck.y + 0.6) { p.removePotionEffect(PotionEffectType.LEVITATION); flying.remove(p.getUniqueId()); if (first < 0) first = t; }
            }
            if (!deck.isSolid() && first >= 0 && (t >= first + 9 || players.stream().noneMatch(p -> flying.contains(p.getUniqueId()) && !game.bot(p)) && t >= first + 8)) {
                deck.solid(true);
                sound(Sound.BLOCK_IRON_DOOR_CLOSE, 3f, 0.6f);
            }
            if (deck.isSolid() && t > first + 12 && !flying.isEmpty()) { for (Player p : players) if (flying.contains(p.getUniqueId())) p.removePotionEffect(PotionEffectType.LEVITATION); flying.clear(); }
            if (left == 40) { sound(Sound.BLOCK_BEACON_DEACTIVATE, 3f, 0.7f); for (Player p : players) game.tell(p, "chaos.sky-end"); }
        }
        @Override void draw(int ahead) { double f = Math.min(1, (t + ahead) / (double) GO); deck.draw(ahead, 16 * (1 - f) * (1 - f)); }
        @Override double[] drift(Player p, double x, double z, double h) {
            if (flying.contains(p.getUniqueId())) return new double[]{-x * 0.02, -z * 0.02};        // on the way up everybody comes a bit to the middle
            return h > deck.y - 0.7 ? deck.on(x, z, h) ? deck.carry(x, z) : new double[2] : null;
        }
        @Override void stop() { deck.clear(); }
    }
}
