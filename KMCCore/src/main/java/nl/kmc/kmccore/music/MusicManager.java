package nl.kmc.kmccore.music;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Own music from the KMC resource pack: a track per game while it is played, a lobby track between games, and a pack that is sent to
 * the players on join. The tracks are sounds of the pack ({@code kmc:music.<name>}, made by {@link ResourcePackBuilder} from
 * {@code plugins/KMCCore/pack/sounds/<name>.ogg}); a player without the pack simply hears nothing. See {@code music.*} in config.yml.
 */
public final class MusicManager {

    private final KMCCore plugin;
    private final File packDir;
    private String playing;                      // the sound key playing now, so it can be stopped

    public MusicManager(KMCCore plugin) {
        this.plugin = plugin;
        this.packDir = new File(plugin.getDataFolder(), "pack");
    }

    public File packDir() { return packDir; }

    public File packZip() { return new File(packDir, ResourcePackBuilder.ZIP_NAME); }

    public boolean enabled() { return plugin.getConfig().getBoolean("music.enabled", false); }

    /** The sound key for a track name: {@code lobby} → {@code kmc:music.lobby}; a full key ({@code kmc:...}) stays as it is. */
    public static String keyOf(String nameOrKey) {
        if (nameOrKey == null || nameOrKey.isBlank()) return null;
        String n = nameOrKey.trim().toLowerCase(Locale.ROOT);
        return n.contains(":") ? n : ResourcePackBuilder.NAMESPACE + ":music." + n;
    }

    /** The track configured for a game ({@code music.games.<id>}, else {@code music.games.default}); null when none. */
    public String trackForGame(String gameId) {
        var cfg = plugin.getConfig();
        String t = gameId == null ? null : cfg.getString("music.games." + gameId);
        if (t == null || t.isBlank()) t = cfg.getString("music.games.default");
        return keyOf(t);
    }

    public String lobbyTrack() { return keyOf(plugin.getConfig().getString("music.lobby", "")); }

    // ── Playing ───────────────────────────────────────────────────────────────

    /** Starts a track for everybody (the old one stops first). */
    public void play(String key) {
        stop();
        if (key == null) return;
        float vol = (float) Math.max(0.0, Math.min(1.0, plugin.getConfig().getDouble("music.volume", 0.6)));
        for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p, key, SoundCategory.MUSIC, vol, 1f);
        playing = key;
    }

    public void stop() {
        if (playing == null) return;
        for (Player p : Bukkit.getOnlinePlayers()) p.stopSound(playing, SoundCategory.MUSIC);
        playing = null;
    }

    /** A game starts: its own track (the lobby track stops). */
    public void onGameStart(String gameId) {
        if (!enabled()) return;
        stop();
        String t = trackForGame(gameId);
        if (t != null) play(t);
    }

    /** A game is over: the track stops and, if there is one, the lobby track takes over. */
    public void onGameEnd() {
        if (!enabled()) return;
        stop();
        String lobby = lobbyTrack();
        if (lobby != null) play(lobby);
    }

    /** A player who joins in the middle of a track hears it from the start of the next one; the pack is sent on join. */
    public void onJoin(Player p) {
        if (!enabled()) return;
        String url = plugin.getConfig().getString("music.pack-url", "");
        if (url == null || url.isBlank()) return;
        String sha = plugin.getConfig().getString("music.pack-sha1", "");
        if (sha == null || sha.isBlank()) sha = readSha1();
        byte[] hash = ResourcePackBuilder.sha1Bytes(sha);
        boolean required = plugin.getConfig().getBoolean("music.pack-required", false);
        try {
            if (hash != null) p.setResourcePack(url, hash, required);
            else p.setResourcePack(url);
        } catch (Throwable t) {
            plugin.getLogger().warning("[Music] resourcepack sturen mislukt: " + t.getMessage());
        }
    }

    private String readSha1() {
        try {
            File f = new File(packDir, ResourcePackBuilder.SHA1_NAME);
            return f.isFile() ? java.nio.file.Files.readString(f.toPath()).trim() : "";
        } catch (Exception e) { return ""; }
    }

    // ── The pack ──────────────────────────────────────────────────────────────

    /** Builds the pack from plugins/KMCCore/pack; returns lines for the admin. */
    public List<String> buildPack() {
        List<String> out = new ArrayList<>();
        try {
            new File(packDir, "sounds").mkdirs();
            int format = plugin.getConfig().getInt("music.pack-format", 69);
            var r = ResourcePackBuilder.build(packDir, format, plugin.getConfig().getString("music.pack-description", "KMC Tournament"));
            out.add("§aPack gebouwd: §f" + r.zip().getPath());
            out.add("§7Tracks (" + r.sounds().size() + "): §f" + (r.sounds().isEmpty() ? "geen" : String.join("§7, §f", r.sounds())));
            out.add("§7SHA-1: §f" + r.sha1());
            for (String w : r.warnings()) out.add("§e⚠ " + w);
            out.add("§7Zet de zip online (of gebruik §f/pack.zip§7 van de Live API) en vul §fmusic.pack-url§7 in; de SHA-1 wordt vanzelf gelezen.");
            out.add("§7Per game: §fmusic.games.<gameId>: <naam>§7, bijvoorbeeld §fquake_craft: " + (r.sounds().isEmpty() ? "mijn_track" : r.sounds().get(0)) + "§7.");
        } catch (Exception e) {
            out.add("§c" + e.getMessage());
        }
        return out;
    }
}
