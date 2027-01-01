package nl.kmc.crafting;

import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.joml.Quaternionf;

import java.util.List;
import java.util.Random;

/** A customer in the flesh: he walks up to the counter, waits there, and leaves happy with his package or stamping with rage. */
final class Guest {

    private enum State { COMES, WAITS, RAGES, LEAVES, GONE }

    private static final double SPOT_X = 3.4, SPOT_Z = -1.2;

    final Customer kind;
    private final Plot plot;
    private final Effects fx;
    private final Random rnd = new Random();
    private final double spotX, start;
    private LivingEntity mob;
    private ItemDisplay parcel;
    private State state = State.COMES;
    private double x;
    private int age;
    private boolean angry;

    Guest(Customer kind, Plot plot, int place, Effects fx) {
        this.kind = kind; this.plot = plot; this.fx = fx;
        spotX = SPOT_X + place * 1.6;
        // he comes from as far as there is a floor and room to walk
        int far = 0;
        for (int d = 1; d <= 8 && walkable((int) Math.round(spotX) + d); d++) far = d;
        start = spotX + Math.max(1, far);
        x = start;
        World w = plot.middle.getWorld();
        Class<? extends LivingEntity> type = switch (kind) { case VILLAGER -> Villager.class; case WITCH -> Witch.class; case PIGLIN -> Piglin.class; };
        mob = w.spawn(place(0), type, e -> {
            e.setAI(false); e.setSilent(true); e.setGravity(false); e.setCollidable(false);
            e.setPersistent(false); e.setRemoveWhenFarAway(false); e.setCanPickupItems(false);
            e.addScoreboardTag(Boxes.TAG);
            if (e instanceof Ageable a) a.setAdult();
            if (e instanceof Piglin p) { p.setImmuneToZombification(true); p.setAdult(); }
            if (e instanceof Villager v) { var all = List.of(Villager.Profession.FARMER, Villager.Profession.LIBRARIAN, Villager.Profession.WEAPONSMITH, Villager.Profession.CARTOGRAPHER); v.setProfession(all.get(rnd.nextInt(all.size()))); }
            if (e.getEquipment() != null) e.getEquipment().clear();
        });
        w.spawnParticle(Particle.POOF, place(1), 10, 0.3, 0.5, 0.3, 0.03);
    }

    private boolean walkable(int bx) {
        return plot.block(bx, 0, -1).isPassable() && plot.block(bx, 1, -1).isPassable() && !plot.block(bx, -1, -1).isPassable();
    }

    private Location place(double up) { return plot.at(x, up, SPOT_Z); }
    boolean is(Entity e) { return mob != null && mob.getUniqueId().equals(e.getUniqueId()); }
    boolean gone() { return state == State.GONE; }
    boolean waiting() { return state == State.WAITS; }
    /** Where a parcel lands: in his hands. */
    Location hands() { return place(1.2); }

    void name(String text) {
        if (mob == null) return;
        mob.customName(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(text));
        mob.setCustomNameVisible(!text.isEmpty());
    }

    private Sound voice(boolean good) {
        return switch (kind) {
            case VILLAGER -> good ? Sound.ENTITY_VILLAGER_YES : Sound.ENTITY_VILLAGER_NO;
            case WITCH -> good ? Sound.ENTITY_WITCH_CELEBRATE : Sound.ENTITY_WITCH_AMBIENT;
            case PIGLIN -> good ? Sound.ENTITY_PIGLIN_ADMIRING_ITEM : Sound.ENTITY_PIGLIN_ANGRY;
        };
    }

    void say(boolean good) { if (mob != null) mob.getWorld().playSound(mob.getLocation(), voice(good), 1f, 1f); }

    /** He leaves; {@code happy} with the package that was thrown to him. */
    void leave(boolean happy, Material what) {
        if (state == State.GONE || state == State.LEAVES || state == State.RAGES) return;
        name("");
        angry = !happy;
        age = 0;
        state = happy ? State.LEAVES : State.RAGES;
        say(happy);
        if (!happy) return;
        mob.getWorld().spawnParticle(Particle.HEART, place(2.2), 6, 0.4, 0.3, 0.4, 0);
        parcel = Boxes.item(place(2.5), what);
        parcel.setTeleportDuration(3);
        Boxes.put(parcel, 0, 0, 0, new Quaternionf(), 0.8, 0.8, 0.8, 0);
    }

    /** Call every two ticks. */
    void tick() {
        if (state == State.GONE) return;
        if (mob == null || !mob.isValid()) { clear(); return; }
        age += 2;
        World w = mob.getWorld();
        switch (state) {
            case COMES -> {
                x = Math.max(spotX, x - 0.32);
                stand(-1, 0, 0);
                if (x > spotX) return;
                state = State.WAITS;
                stand(-0.85, -0.5, 0);
                say(true);
            }
            case RAGES -> {                                                   // stamping on the spot: the floor tears
                stand(-0.85, -0.5, age % 8 < 4 ? 0.35 : 0);
                if (age % 8 == 4) {
                    w.playSound(mob.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 0.8f, 0.7f);
                    w.spawnParticle(Particle.ANGRY_VILLAGER, place(2.1), 4, 0.4, 0.2, 0.4, 0);
                }
                if (age == 12) fx.crack(place(0.01), 2.6, 90, Material.MAGMA_BLOCK);
                if (age >= 26) { state = State.LEAVES; say(false); }
            }
            case LEAVES -> {
                x += angry ? 0.5 : 0.3;
                stand(1, 0, angry && age % 6 < 3 ? 0.15 : 0);
                if (angry && age % 6 == 0) w.spawnParticle(Particle.LARGE_SMOKE, place(1.9), 3, 0.15, 0.1, 0.15, 0.02);
                if (parcel != null && parcel.isValid()) parcel.teleport(place(2.5));
                if (x < start) return;
                w.spawnParticle(Particle.POOF, place(1), 12, 0.3, 0.5, 0.3, 0.03);
                clear();
            }
            default -> { }
        }
    }

    private void stand(double lookX, double lookZ, double up) {
        Location l = place(up);
        l.setYaw(plot.yaw(lookX, lookZ));
        mob.teleport(l);
    }

    void clear() {
        if (mob != null) mob.remove();
        if (parcel != null) parcel.remove();
        mob = null; parcel = null;
        state = State.GONE;
    }
}
