package nl.kmc.pyro.plugin;

import nl.kmc.pyro.engine.Canvas;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Draws for the players near a show, and counts what it does. */
final class BukkitCanvas implements Canvas {

    private record Tone(String key, float volume, float pitch) { }

    private final Map<Cue, Tone> tones = new EnumMap<>(Cue.class);
    private final double view, hear;
    private final int maxSounds;
    private World world;
    private Collection<Player> viewers = List.of();
    private int sounds;
    long drawn;

    BukkitCanvas(ConfigurationSection cfg, java.util.function.Consumer<String> warn) {
        view = Math.max(16, cfg.getDouble("view-distance", 160));
        hear = Math.max(16, cfg.getDouble("sound-distance", 110));
        maxSounds = Math.max(1, cfg.getInt("max-sounds-per-tick", 10));
        for (Cue c : Cue.values()) {
            List<?> l = cfg.getList("sounds." + c.name());
            if (l == null || l.isEmpty()) { warn.accept("geluid sounds." + c.name() + " ontbreekt"); continue; }
            try { tones.put(c, new Tone(String.valueOf(l.get(0)), l.size() > 1 ? Float.parseFloat(String.valueOf(l.get(1))) : 1, l.size() > 2 ? Float.parseFloat(String.valueOf(l.get(2))) : 1)); }
            catch (NumberFormatException e) { warn.accept("geluid sounds." + c.name() + ": volume of toonhoogte is geen getal"); }
        }
    }

    Collection<String> soundKeys() { return tones.values().stream().map(Tone::key).toList(); }

    /** Who sees what is drawn from here on. */
    void aim(World w, double x, double y, double z) {
        world = w;
        List<Player> near = new ArrayList<>();
        for (Player p : w.getPlayers()) {
            Location l = p.getLocation();
            double dx = l.getX() - x, dy = l.getY() - y, dz = l.getZ() - z;
            if (dx * dx + dy * dy + dz * dz <= view * view) near.add(p);
        }
        viewers = near;
    }

    int viewers() { return viewers.size(); }
    void nextTick() { sounds = 0; }

    private <T> void send(Particle particle, double x, double y, double z, int count, double spread, T data) {
        drawn++;
        for (Player p : viewers) p.spawnParticle(particle, x, y, z, count, spread, spread, spread, 0, data, true);
    }

    @Override public void ember(double x, double y, double z, double toX, double toY, double toZ, int rgb, int ticks) {
        send(Particle.TRAIL, x, y, z, 1, 0, new Particle.Trail(new Location(world, toX, toY, toZ), Color.fromRGB(rgb), ticks));
    }

    @Override public void spark(Spark kind, double x, double y, double z, int count, double spread) {
        send(switch (kind) {
            case WHITE, GLITTER -> Particle.FIREWORK;
            case ELECTRIC -> Particle.ELECTRIC_SPARK;
            case SMOKE -> Particle.CAMPFIRE_COSY_SMOKE;
            case SPLASH -> Particle.SPLASH;
        }, x, y, z, count, spread, null);
    }

    @Override public void flash(double x, double y, double z, int rgb) { send(Particle.FLASH, x, y, z, 1, 0, Color.fromRGB(rgb)); }

    @Override public void sound(Cue cue, double x, double y, double z, double volume, double pitch) {
        Tone t = tones.get(cue);
        if (t == null || volume <= 0 || ++sounds > maxSounds) return;
        Location at = new Location(world, x, y, z);
        float v = (float) (t.volume * volume * hear / 16), p = (float) Math.max(0.5, Math.min(2, t.pitch * pitch));
        for (Player who : viewers) who.playSound(at, t.key, SoundCategory.BLOCKS, v, p);
    }
}
