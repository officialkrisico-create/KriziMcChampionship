package nl.kmc.kmccore.host;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The sound effects of the host: small sequences of Minecraft sounds ("cues") that make a speech feel like a scene, such as a
 * drum roll before a reveal, a crash, a radio, the sea or a fanfare. In {@code host.yml} a line asks for one with
 * {@code sound: cue:impact}. Every cue is played <b>to each viewer at his own place</b> (not at the host's position), so
 * everybody hears it wherever he stands.
 */
public final class HostSfx {

    /** One step of a cue: ticks after the start, sound name, volume, pitch. */
    public record Step(int at, String sound, float volume, float pitch) { }

    private static Step s(int at, String sound, float volume, float pitch) { return new Step(at, sound, volume, pitch); }

    private static final Map<String, List<Step>> CUES = Map.ofEntries(
            Map.entry("chime", List.of(s(0, "BLOCK_NOTE_BLOCK_BELL", 0.9f, 1.0f), s(4, "BLOCK_NOTE_BLOCK_CHIME", 0.7f, 1.5f),
                    s(8, "BLOCK_AMETHYST_BLOCK_CHIME", 0.8f, 1.3f))),
            Map.entry("rise", List.of(s(0, "ENTITY_PLAYER_LEVELUP", 0.8f, 1.0f), s(6, "BLOCK_NOTE_BLOCK_HARP", 0.6f, 1.5f),
                    s(10, "BLOCK_NOTE_BLOCK_HARP", 0.6f, 1.9f), s(14, "BLOCK_NOTE_BLOCK_BELL", 0.7f, 2.0f))),
            Map.entry("launch", List.of(s(0, "ENTITY_FIREWORK_ROCKET_LAUNCH", 1.0f, 1.0f), s(9, "ENTITY_FIREWORK_ROCKET_BLAST", 0.9f, 1.0f),
                    s(14, "ENTITY_FIREWORK_ROCKET_TWINKLE", 0.9f, 1.0f), s(20, "ENTITY_FIREWORK_ROCKET_TWINKLE_FAR", 0.8f, 1.0f))),
            Map.entry("reveal", List.of(s(0, "UI_TOAST_CHALLENGE_COMPLETE", 0.9f, 1.0f), s(5, "BLOCK_NOTE_BLOCK_BELL", 0.8f, 1.4f),
                    s(10, "ENTITY_FIREWORK_ROCKET_TWINKLE_FAR", 0.8f, 1.0f))),
            Map.entry("fanfare", List.of(s(0, "ENTITY_FIREWORK_ROCKET_LAUNCH", 1.0f, 1.0f), s(6, "BLOCK_NOTE_BLOCK_TRUMPET", 0.9f, 1.0f),
                    s(10, "BLOCK_NOTE_BLOCK_TRUMPET", 0.9f, 1.26f), s(14, "BLOCK_NOTE_BLOCK_TRUMPET", 1.0f, 1.5f),
                    s(20, "ENTITY_FIREWORK_ROCKET_BLAST", 1.0f, 1.0f), s(22, "UI_TOAST_CHALLENGE_COMPLETE", 0.9f, 1.0f))),
            Map.entry("roar", List.of(s(0, "ENTITY_ENDER_DRAGON_GROWL", 0.7f, 0.9f), s(10, "ENTITY_WITHER_AMBIENT", 0.4f, 0.6f))),
            Map.entry("thunder", List.of(s(0, "ENTITY_LIGHTNING_BOLT_THUNDER", 0.9f, 1.0f), s(12, "ENTITY_LIGHTNING_BOLT_IMPACT", 0.7f, 0.8f))),
            Map.entry("impact", List.of(s(0, "ENTITY_GENERIC_EXPLODE", 1.0f, 0.6f), s(3, "BLOCK_ANVIL_LAND", 0.8f, 0.5f),
                    s(8, "BLOCK_DEEPSLATE_BREAK", 0.9f, 0.6f), s(16, "ENTITY_WARDEN_HEARTBEAT", 0.6f, 0.7f))),
            Map.entry("rumble", List.of(s(0, "ENTITY_WARDEN_NEARBY_CLOSE", 0.8f, 0.8f), s(14, "ENTITY_WARDEN_AMBIENT", 0.5f, 0.7f),
                    s(28, "BLOCK_DEEPSLATE_STEP", 0.8f, 0.5f))),
            Map.entry("radio", List.of(s(0, "BLOCK_NOTE_BLOCK_BIT", 0.6f, 2.0f), s(3, "BLOCK_NOTE_BLOCK_BIT", 0.6f, 1.8f),
                    s(6, "BLOCK_NOTE_BLOCK_BIT", 0.6f, 2.0f), s(12, "BLOCK_NOTE_BLOCK_BIT", 0.6f, 1.5f),
                    s(15, "BLOCK_NOTE_BLOCK_BIT", 0.6f, 2.0f), s(22, "BLOCK_NOTE_BLOCK_BIT", 0.6f, 1.7f))),
            Map.entry("waves", List.of(s(0, "ENTITY_PLAYER_SPLASH", 0.35f, 0.6f), s(18, "BLOCK_WATER_AMBIENT", 0.6f, 1.0f),
                    s(40, "ENTITY_PLAYER_SPLASH", 0.3f, 0.5f))),
            Map.entry("wind", List.of(s(0, "ITEM_ELYTRA_FLYING", 0.3f, 0.6f), s(16, "ITEM_ELYTRA_FLYING", 0.3f, 0.5f),
                    s(32, "ENTITY_PHANTOM_SWOOP", 0.25f, 0.5f))),
            Map.entry("fire", List.of(s(0, "BLOCK_FIRE_AMBIENT", 0.8f, 1.0f), s(10, "BLOCK_CAMPFIRE_CRACKLE", 0.8f, 1.0f),
                    s(22, "BLOCK_FIRE_AMBIENT", 0.7f, 0.9f), s(30, "BLOCK_CAMPFIRE_CRACKLE", 0.8f, 0.8f))),
            Map.entry("plane", List.of(s(0, "ENTITY_PHANTOM_FLAP", 0.7f, 0.7f), s(8, "ENTITY_PHANTOM_SWOOP", 0.7f, 0.7f),
                    s(18, "ITEM_ELYTRA_FLYING", 0.5f, 0.7f), s(30, "ENTITY_PHANTOM_SWOOP", 0.5f, 0.6f))),
            Map.entry("heartbeat", List.of(s(0, "ENTITY_WARDEN_HEARTBEAT", 1.0f, 0.7f), s(6, "ENTITY_WARDEN_HEARTBEAT", 0.8f, 0.65f),
                    s(30, "ENTITY_WARDEN_HEARTBEAT", 1.0f, 0.75f), s(36, "ENTITY_WARDEN_HEARTBEAT", 0.8f, 0.7f))),
            Map.entry("whoosh", List.of(s(0, "ENTITY_PLAYER_ATTACK_SWEEP", 0.8f, 0.8f), s(3, "ITEM_ELYTRA_FLYING", 0.4f, 1.2f))),
            Map.entry("danger", List.of(s(0, "ENTITY_WITHER_AMBIENT", 0.35f, 0.5f), s(10, "BLOCK_NOTE_BLOCK_BASS", 0.9f, 0.6f),
                    s(20, "BLOCK_NOTE_BLOCK_BASS", 0.9f, 0.5f))),
            Map.entry("drumroll", drumroll()));

    private static List<Step> drumroll() {
        java.util.ArrayList<Step> l = new java.util.ArrayList<>();
        for (int i = 0; i < 12; i++) l.add(s(i * 4, "BLOCK_NOTE_BLOCK_SNARE", 0.5f + i * 0.05f, 1.0f + i * 0.09f));
        l.add(s(50, "BLOCK_NOTE_BLOCK_BASEDRUM", 1.0f, 0.8f));
        l.add(s(50, "ENTITY_FIREWORK_ROCKET_BLAST", 0.9f, 1.0f));
        return List.copyOf(l);
    }

    private final KMCCore plugin;
    private final Function<String, Sound> sounds;

    HostSfx(KMCCore plugin, Function<String, Sound> sounds) {
        this.plugin = plugin;
        this.sounds = sounds;
    }

    /** The names of all cues (for {@code host.yml} checks and the admin's overview). */
    public static java.util.Set<String> names() { return CUES.keySet(); }

    public static boolean isCue(String sound) { return sound != null && sound.toLowerCase(Locale.ROOT).startsWith("cue:"); }

    /** Plays cue {@code name} (with or without the {@code cue:} prefix) to everybody {@code viewers} lets through (null = all). */
    void play(String name, Predicate<Player> viewers) {
        if (name == null) return;
        String key = name.toLowerCase(Locale.ROOT).trim();
        if (key.startsWith("cue:")) key = key.substring(4);
        List<Step> steps = CUES.get(key);
        if (steps == null) {
            plugin.getLogger().warning("[KMC] Host: unknown sound cue '" + name + "' (known: " + String.join(", ", CUES.keySet()) + ")");
            return;
        }
        for (Step st : steps) {
            if (st.at() <= 0) one(st, viewers);
            else Bukkit.getScheduler().runTaskLater(plugin, () -> one(st, viewers), st.at());
        }
    }

    /** A single sound, to everybody at his own place. */
    void everywhere(Sound sound, float volume, float pitch, Predicate<Player> viewers) {
        if (sound == null) return;
        for (Player p : Bukkit.getOnlinePlayers()) if (viewers == null || viewers.test(p)) p.playSound(p.getLocation(), sound, volume, pitch);
    }

    private void one(Step st, Predicate<Player> viewers) {
        everywhere(sounds.apply(st.sound()), st.volume(), st.pitch(), viewers);
    }
}
