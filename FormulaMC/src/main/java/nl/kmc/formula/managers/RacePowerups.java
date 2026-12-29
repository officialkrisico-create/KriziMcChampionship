package nl.kmc.formula.managers;

import nl.kmc.formula.FormulaMCPlugin;
import nl.kmc.formula.boat.RaceRules;
import nl.kmc.formula.models.Circuit;
import nl.kmc.formula.models.Gate;
import nl.kmc.formula.models.Racer;
import org.bukkit.*;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;
import java.util.function.Supplier;

/**
 * Boost pads, item boxes and power-ups of Formula MC.
 *
 * <ul>
 *   <li><b>Boost pads</b> — gates added with {@code /fmc pad add}, or any block of {@code boost.pad-material}
 *       the boat drives over: a short speed boost.</li>
 *   <li><b>Item boxes</b> — spots added with {@code /fmc box add}: drive through one to get a power-up.
 *       The further back you are, the better the odds of a Turbo (rubber banding).</li>
 *   <li><b>Power-ups</b> — TURBO (speed), SHIELD (blocks the next hit), BLIND (the racer ahead can't see for
 *       a moment), STUN (the racer ahead is slowed down) and TRAP (a slick behind you). Used with right-click.</li>
 *   <li><b>Slipstream</b> — stay in the wake of another racer for a moment and you are pulled past.</li>
 *   <li><b>Hazards</b> — gates added with {@code /fmc hazard add}: rough patches that cap your speed.</li>
 * </ul>
 */
public final class RacePowerups {

    public enum PowerUp {
        TURBO(Material.FIREWORK_ROCKET, "turbo"),
        SHIELD(Material.SHIELD, "shield"),
        BLIND(Material.INK_SAC, "blind"),
        STUN(Material.PACKED_ICE, "stun"),
        TRAP(Material.SLIME_BALL, "trap");

        final Material icon;
        final String key;
        PowerUp(Material icon, String key) { this.icon = icon; this.key = key; }
    }

    /** Text lookup per player language (nl/en). */
    public interface Text { String tr(UUID id, String key, Object... args); }

    private static final class State {
        PowerUp held;
        long turboUntil, shieldUntil, stunUntil, padCooldownUntil;
        long safeUntil;             // just been hit: cannot be hit again
        long wakeSince, wakeCooldownUntil;
        boolean slipped;
        double boostFrom, boostFactor = 1.3;
        int ticks;
    }

    private final FormulaMCPlugin plugin;
    private final Text text;
    private final NamespacedKey itemKey;
    private final Map<UUID, State> states = new HashMap<>();
    private record Trap(UUID owner, ItemDisplay display, long armedAt, long until) { }
    private final List<Trap> traps = new ArrayList<>();
    private final Random rng = new Random();

    private Circuit circuit;
    private final List<Location> boxSpots = new ArrayList<>();
    private final Map<Integer, ItemDisplay> boxEntities = new HashMap<>();
    private final Map<Integer, Long> boxRespawnAt = new HashMap<>();

    /** Told about every boost pad somebody drives over. */
    private final java.util.function.Consumer<UUID> onPad;

    public RacePowerups(FormulaMCPlugin plugin, Text text, java.util.function.Consumer<UUID> onPad) {
        this.onPad = onPad;
        this.plugin = plugin;
        this.text = text;
        this.itemKey = new NamespacedKey(plugin, "fmc_powerup");
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    public void begin(Circuit c) {
        clear();
        this.circuit = c;
    }

    /** Puts the item boxes on the track (called when the race itself goes live, not for qualifying). */
    public void spawnBoxes() {
        if (circuit == null || !cfg().getBoolean("powerups.enabled", true)) return;
        for (ItemDisplay d : boxEntities.values()) if (d != null && d.isValid()) d.remove();
        boxEntities.clear();
        boxRespawnAt.clear();
        boxSpots.clear();
        boxSpots.addAll(circuit.getItemBoxes());
        for (int i = 0; i < boxSpots.size(); i++) spawnBox(i);
    }

    /** Removes boxes, state and held items; called when the game ends. */
    public void clear() {
        for (ItemDisplay d : boxEntities.values()) if (d != null && d.isValid()) d.remove();
        boxEntities.clear();
        boxRespawnAt.clear();
        boxSpots.clear();
        traps.forEach(t -> t.display().remove());
        traps.clear();
        states.clear();
        circuit = null;
    }

    public boolean hasPowerups() { return !boxSpots.isEmpty(); }

    private org.bukkit.configuration.file.FileConfiguration cfg() { return plugin.getConfig(); }

    private State st(UUID id) { return states.computeIfAbsent(id, k -> new State()); }

    // ── Item boxes ────────────────────────────────────────────────────────────

    private void spawnBox(int i) {
        Location at = boxSpots.get(i);
        if (at.getWorld() == null) return;
        Location l = at.clone().add(0, 1.2, 0);
        ItemDisplay d = at.getWorld().spawn(l, ItemDisplay.class, e -> {
            e.setItemStack(new ItemStack(Material.NETHER_STAR));
            e.setBillboard(Display.Billboard.CENTER);
            e.setGlowing(true);
            e.setPersistent(false);
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                    new Vector3f(1.1f, 1.1f, 1.1f), new Quaternionf()));
        });
        boxEntities.put(i, d);
    }

    private void hideBox(int i, long nowMs) {
        ItemDisplay d = boxEntities.remove(i);
        if (d != null && d.isValid()) d.remove();
        boxRespawnAt.put(i, nowMs + cfg().getInt("powerups.box-respawn-seconds", 6) * 1000L);
    }

    // ── Per-tick work for one racer ───────────────────────────────────────────

    /** Once per tick: boxes whose time is up come back, old traps go. */
    public void respawnBoxes(long nowMs) {
        for (var it = boxRespawnAt.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            if (nowMs >= en.getValue()) { spawnBox(en.getKey()); it.remove(); }
        }
        traps.removeIf(t -> { if (nowMs < t.until()) return false; t.display().remove(); return true; });
    }

    /**
     * Pads, boxes, traps, slipstream and the speed changes for one racer's boat. Call every tick.
     *
     * @param driving where everybody drives (for the slipstream)
     * @param race    false in qualifying: a lap on your own, so no slipstream
     * @param ranking supplies the current ranking (best first) — only evaluated when somebody picks up a box
     */
    public void tick(Racer r, Boat boat, Player p, long nowMs, double weatherDrag, Map<Racer, Location> driving,
                     boolean race, Supplier<List<Racer>> ranking) {
        State s = st(r.getUuid());
        Location bl = boat.getLocation();
        s.ticks++;

        for (Trap t : traps) {
            if (nowMs < t.armedAt() || t.owner().equals(r.getUuid())) continue;
            Location at = t.display().getLocation();
            if (at.getWorld() != bl.getWorld() || at.distanceSquared(bl) > 1.8 * 1.8) continue;
            t.display().remove();
            traps.remove(t);
            hit(PowerUp.TRAP, Bukkit.getPlayer(t.owner()), p, r, nowMs);
            break;
        }
        if (race) slipstream(r, s, p, driving, nowMs);

        // Item boxes.
        if (s.held == null) {
            for (int i = 0; i < boxSpots.size(); i++) {
                if (!boxEntities.containsKey(i)) continue;
                Location spot = boxSpots.get(i);
                if (spot.getWorld() != bl.getWorld()) continue;
                if (spot.distanceSquared(bl) <= 2.6 * 2.6) {
                    hideBox(i, nowMs);
                    give(p, r, s, ranking.get());
                    break;
                }
            }
        }

        // Boost pads.
        if (nowMs >= s.padCooldownUntil && onPad(bl)) {
            s.padCooldownUntil = nowMs + 800;
            startBoost(r, s, nowMs, cfg().getDouble("boost.pad-seconds", 1.5), cfg().getDouble("boost.factor", 1.3));
            p.playSound(bl, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 0.8f, 1.4f);
            if (race) onPad.accept(r.getUuid());
        }

        // Never boat.getVelocity(): that is always 0 for a boat with a driver.
        Vector v = r.getMotion().velocity();
        double vy = boat.getStatus() == Boat.Status.IN_AIR ? -0.08 : 0;
        double h = Math.hypot(v.getX(), v.getZ());
        World w = bl.getWorld();

        if (nowMs < s.stunUntil) {
            cap(boat, v, vy, h, cfg().getDouble("powerups.stun-speed", 0.15));
            if (w != null) w.spawnParticle(Particle.SNOWFLAKE, bl.clone().add(0, 0.8, 0), 4, 0.4, 0.3, 0.4, 0.01);
            return;
        }
        if (nowMs < s.turboUntil) {
            double yaw = Math.toRadians(bl.getYaw());
            Vector dir = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
            double target = RaceRules.boost(h, s.boostFrom, cfg().getDouble("boost.min-speed", 0.55),
                    cfg().getDouble("boost.max-speed", 1.1), s.boostFactor);
            boat.setVelocity(new Vector(dir.getX() * target, vy, dir.getZ() * target));
            if (w != null) {
                w.spawnParticle(Particle.FLAME, bl.clone().add(-dir.getX() * 1.2, 0.4, -dir.getZ() * 1.2), 3, 0.15, 0.1, 0.15, 0.02);
            }
            return;
        }
        if (circuit != null && nowMs >= s.shieldUntil && circuit.getHazards().stream().anyMatch(g -> g.contains(bl))) {
            cap(boat, v, vy, h, cfg().getDouble("hazards.max-speed", 0.35));
            if (w != null) w.spawnParticle(Particle.CLOUD, bl.clone().add(0, 0.2, 0), 2, 0.4, 0.1, 0.4, 0.01);
            return;
        }
        // Twice a second is enough for a wet track; every tick would keep overruling the driver.
        if (weatherDrag > 0 && h > 0.2 && s.ticks % 10 == 0) {
            double f = Math.pow(1.0 - weatherDrag, 10);
            boat.setVelocity(new Vector(v.getX() * f, vy, v.getZ() * f));
        }
    }

    /** Slows a boat down to at most {@code max}; leaves a slower one alone. */
    private static void cap(Boat boat, Vector v, double vy, double speed, double max) {
        if (speed > max) boat.setVelocity(new Vector(v.getX() / speed * max, vy, v.getZ() / speed * max));
    }

    private static void startBoost(Racer r, State s, long nowMs, double seconds, double factor) {
        if (nowMs >= s.turboUntil) { s.boostFrom = r.getMotion().speed(); s.boostFactor = factor; }
        s.turboUntil = Math.max(s.turboUntil, nowMs + (long) (seconds * 1000));
    }

    private void slipstream(Racer r, State s, Player p, Map<Racer, Location> driving, long nowMs) {
        if (!cfg().getBoolean("slipstream.enabled", true) || nowMs < s.wakeCooldownUntil || nowMs < s.turboUntil) return;
        Location me = driving.get(r);
        if (me == null) return;
        Vector v = r.getMotion().velocity();
        boolean inWake = false;
        for (var en : driving.entrySet()) {
            Location o = en.getValue();
            if (en.getKey() == r || o.getWorld() != me.getWorld() || Math.abs(o.getY() - me.getY()) > 2) continue;
            Vector ov = en.getKey().getMotion().velocity();
            if (RaceRules.inWake(o.getX() - me.getX(), o.getZ() - me.getZ(), v.getX(), v.getZ(), ov.getX(), ov.getZ(),
                    1.5, cfg().getDouble("slipstream.distance", 8), 1.5, 0.3)) { inWake = true; break; }
        }
        if (!inWake) { s.wakeSince = 0; return; }
        if (s.wakeSince == 0) s.wakeSince = nowMs;
        p.spawnParticle(Particle.CLOUD, me.clone().add(0, 0.6, 0), 2, 0.6, 0.2, 0.6, 0.02);
        if (nowMs - s.wakeSince < cfg().getDouble("slipstream.charge-seconds", 1.5) * 1000) return;
        s.wakeSince = 0;
        s.slipped = true;
        s.wakeCooldownUntil = nowMs + (long) (cfg().getDouble("slipstream.cooldown-seconds", 5) * 1000);
        startBoost(r, s, nowMs, cfg().getDouble("slipstream.boost-seconds", 1.0), cfg().getDouble("slipstream.factor", 1.15));
        p.sendActionBar(net.kyori.adventure.text.Component.text(text.tr(p.getUniqueId(), "fmc.slipstream")));
        p.playSound(me, Sound.ENTITY_PHANTOM_FLAP, 0.8f, 1.6f);
    }

    /** Did this racer get a slipstream boost since the last time this was asked? */
    public boolean takeSlipped(UUID id) {
        State s = st(id);
        boolean was = s.slipped;
        s.slipped = false;
        return was;
    }

    private boolean onPad(Location bl) {
        if (circuit != null) {
            for (Gate g : circuit.getBoostPads()) if (g.contains(bl)) return true;
        }
        String mat = cfg().getString("boost.pad-material", "");
        if (mat != null && !mat.isBlank()) {
            Material m = Material.matchMaterial(mat);
            if (m != null && bl.getWorld() != null) {
                Location below = bl.clone().subtract(0, 0.6, 0);
                if (below.getBlock().getType() == m) return true;
            }
        }
        return false;
    }

    // ── Getting and using power-ups ───────────────────────────────────────────

    private void give(Player p, Racer r, State s, List<Racer> ranking) {
        int idx = ranking.indexOf(r);
        double pos = ranking.size() <= 1 ? 0.5 : Math.max(0, Math.min(1, (double) idx / (ranking.size() - 1)));
        // pos 0 = leader, 1 = last: the further back, the more Turbo and Stun; leaders get Shield and Blind.
        double[] wgt = {1.0 + 2.0 * pos, 1.5 + (1 - pos), 1.0 + 0.5 * (1 - pos), 1.0 + 1.5 * pos, 1.5 - 0.5 * pos};
        double total = 0;
        for (double d : wgt) total += d;
        double x = rng.nextDouble() * total;
        PowerUp pick = PowerUp.values()[0];
        for (int i = 0; i < wgt.length; i++) {
            x -= wgt[i];
            if (x <= 0) { pick = PowerUp.values()[i]; break; }
        }
        s.held = pick;
        showHeld(p, pick);
        p.sendActionBar(net.kyori.adventure.text.Component.text(
                text.tr(p.getUniqueId(), "fmc.pu.got", text.tr(p.getUniqueId(), "fmc.pu." + pick.key))));
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.3f);
    }

    private int slot() { return Math.max(0, Math.min(8, cfg().getInt("powerups.slot", 4))); }

    private void showHeld(Player p, PowerUp pu) {
        ItemStack it = new ItemStack(pu.icon);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(text.tr(p.getUniqueId(), "fmc.pu." + pu.key));
        m.setLore(List.of(text.tr(p.getUniqueId(), "fmc.pu.use")));
        m.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, pu.name());
        it.setItemMeta(m);
        p.getInventory().setItem(slot(), it);
    }

    private void clearHeldItem(Player p) { p.getInventory().setItem(slot(), null); }

    /** True when {@code item} is a power-up item of this game. */
    public boolean isPowerupItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(itemKey, PersistentDataType.STRING);
    }

    /** Right-click: use the held power-up. */
    public void use(Player p, Racer r, List<Racer> ranking, java.util.function.Function<UUID, Player> playerOf, long nowMs) {
        State s = st(r.getUuid());
        if (s.held == null) return;
        UUID id = p.getUniqueId();
        switch (s.held) {
            case TURBO -> {
                startBoost(r, s, nowMs, cfg().getDouble("boost.turbo-seconds", 3.0), cfg().getDouble("boost.factor", 1.3));
                p.playSound(p.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 1f);
                p.sendActionBar(net.kyori.adventure.text.Component.text(text.tr(id, "fmc.pu.used-turbo")));
            }
            case SHIELD -> {
                s.shieldUntil = nowMs + (long) (cfg().getDouble("powerups.shield-seconds", 10.0) * 1000);
                p.playSound(p.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1f, 1.2f);
                p.sendActionBar(net.kyori.adventure.text.Component.text(text.tr(id, "fmc.pu.used-shield")));
            }
            case TRAP -> {
                dropTrap(p, r, nowMs);
                p.sendActionBar(net.kyori.adventure.text.Component.text(text.tr(id, "fmc.pu.used-trap")));
            }
            case BLIND, STUN -> {
                Racer target = ahead(r, ranking);
                Player tp = target != null ? playerOf.apply(target.getUuid()) : null;
                if (target == null || tp == null) {
                    p.sendActionBar(net.kyori.adventure.text.Component.text(text.tr(id, "fmc.pu.no-target")));
                    return;       // keep the item
                }
                hit(s.held, p, tp, target, nowMs);
            }
        }
        s.held = null;
        clearHeldItem(p);
    }

    /** Leaves a slick where the boat is now: whoever drives over it first is slowed down. */
    private void dropTrap(Player p, Racer r, long nowMs) {
        Location at = p.getVehicle() != null ? p.getVehicle().getLocation() : p.getLocation();
        at.setPitch(0f);
        ItemDisplay d = at.getWorld().spawn(at.add(0, 0.3, 0), ItemDisplay.class, e -> {
            e.setItemStack(new ItemStack(Material.SLIME_BLOCK));
            e.setPersistent(false);
            e.setTransformation(new Transformation(new Vector3f(), new Quaternionf(),
                    new Vector3f(1.6f, 0.15f, 1.6f), new Quaternionf()));
        });
        traps.add(new Trap(r.getUuid(), d, nowMs + 300, nowMs + cfg().getInt("powerups.trap-seconds", 20) * 1000L));
        p.playSound(at, Sound.BLOCK_SLIME_BLOCK_PLACE, 1f, 0.8f);
    }

    private Racer ahead(Racer me, List<Racer> ranking) {
        int idx = ranking.indexOf(me);
        for (int i = idx - 1; i >= 0; i--) {
            Racer c = ranking.get(i);
            if (!c.isFinished()) return c;
        }
        return null;
    }

    private void hit(PowerUp type, Player from, Player to, Racer target, long nowMs) {
        State ts = st(target.getUuid());
        UUID tid = to.getUniqueId();
        // from is null when the owner of a trap has left
        java.util.function.BiConsumer<String, Object> tellFrom = (key, arg) -> {
            if (from != null) from.sendActionBar(net.kyori.adventure.text.Component.text(text.tr(from.getUniqueId(), key, arg)));
        };
        String by = from != null ? from.getName() : "?";
        if (nowMs < ts.safeUntil) { tellFrom.accept("fmc.pu.just-hit", to.getName()); return; }
        if (nowMs < ts.shieldUntil) {
            ts.shieldUntil = 0;
            to.sendActionBar(net.kyori.adventure.text.Component.text(text.tr(tid, "fmc.pu.blocked")));
            tellFrom.accept("fmc.pu.was-blocked", to.getName());
            to.playSound(to.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1f, 1f);
            return;
        }
        long ms = (long) (cfg().getDouble("powerups.hit-seconds", 3.0) * 1000);
        ts.safeUntil = nowMs + ms + (long) (cfg().getDouble("powerups.safe-seconds", 4.0) * 1000);
        if (type == PowerUp.BLIND) {
            to.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, (int) (ms / 50), 0, false, false, false));
            to.sendActionBar(net.kyori.adventure.text.Component.text(text.tr(tid, "fmc.pu.hit-blind", by)));
        } else {
            ts.stunUntil = nowMs + (type == PowerUp.TRAP ? ms / 2 : ms);
            ts.turboUntil = 0;
            to.sendActionBar(net.kyori.adventure.text.Component.text(
                    text.tr(tid, type == PowerUp.TRAP ? "fmc.pu.hit-trap" : "fmc.pu.hit-stun", by)));
        }
        tellFrom.accept("fmc.pu.hit-sent", to.getName());
        to.playSound(to.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.6f, 1.6f);
    }

    /** Held power-up of a racer (for the scoreboard); null when none. */
    public PowerUp held(UUID id) {
        State s = states.get(id);
        return s != null ? s.held : null;
    }

    public boolean isBoosting(UUID id, long nowMs) {
        State s = states.get(id);
        return s != null && nowMs < s.turboUntil;
    }

    public void forget(UUID id, Player p) {
        states.remove(id);
        if (p != null) clearHeldItem(p);
    }
}
