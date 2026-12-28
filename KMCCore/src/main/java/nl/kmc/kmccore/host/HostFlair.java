package nl.kmc.kmccore.host;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound.Source;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.host.HostExtras.Personality;
import nl.kmc.kmccore.models.KMCGame;
import nl.kmc.kmccore.npc.CoHost;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The extras around the host's speech, all of them optional and all of them changing nothing in the tournament: a personality (remarks and
 * voice pitch), reactions to chat, a co-host, the reveal and the trailer of a game, a hand item and gesture per game, and the pre-recorded
 * voice lines (the sounds of the resource pack). Owned by {@link HostManager}, which calls the hooks.
 */
final class HostFlair {

    /** What the host holds while presenting a game (a first guess; override per game with {@code games.<id>.hand} in host.yml). */
    private static final Map<String, Material> HANDS = Map.ofEntries(
            Map.entry("spleef_teams", Material.NETHERITE_SHOVEL), Map.entry("team_skywars", Material.IRON_SWORD),
            Map.entry("quake_craft", Material.CROSSBOW), Map.entry("tnt_tag", Material.TNT),
            Map.entry("bingo_teams", Material.WRITABLE_BOOK), Map.entry("speed_build", Material.BRICKS),
            Map.entry("block_party", Material.NOTE_BLOCK), Map.entry("crafting_countdown", Material.CRAFTING_TABLE),
            Map.entry("formula_mc", Material.OAK_BOAT),
            Map.entry("hole_in_the_wall", Material.SHIELD), Map.entry("laser_logic", Material.SPYGLASS),
            Map.entry("blockball", Material.SNOWBALL), Map.entry("dungeon_draft", Material.TORCH),
            Map.entry("skybound_sprint", Material.LEATHER_BOOTS),
            Map.entry("tgttos", Material.LEATHER_BOOTS),
            Map.entry("adventure_escape", Material.ELYTRA),
            Map.entry("knockout_kings", Material.STICK), Map.entry("zone_zero", Material.RECOVERY_COMPASS),
            Map.entry("bomberman", Material.TNT), Map.entry("pyro_panic", Material.FIREWORK_ROCKET));

    /** The gesture while he presents a game (a first guess; override with {@code games.<id>.act}). */
    private static final Map<String, String> ACTS = Map.of(
            "tnt_tag", "jump", "bomberman", "hop", "pyro_panic", "jump", "block_party", "hop", "quake_craft", "swing", "team_skywars", "swing",
            "spleef_teams", "swing", "knockout_kings", "swing");

    private final KMCCore plugin;
    private final HostManager host;
    private final HostContent content;
    private final Random rnd = new Random();
    private final CoHost coHost;

    private Map<String, Personality> personalities = Map.of();
    private Personality personality;
    private List<HostExtras.Reaction> reactions = List.of();
    private long lastReactionMs;
    private boolean coHostTurn;
    private final Set<String> voices = new HashSet<>();
    private final Set<String> recorded = new HashSet<>();
    private final File voiceDir;

    HostFlair(KMCCore plugin, HostManager host, HostContent content) {
        this.plugin = plugin;
        this.host = host;
        this.content = content;
        this.coHost = new CoHost(plugin);
        this.voiceDir = new File(plugin.getDataFolder(), "host-voice");
    }

    private String lang() { return plugin.getConfig().getString("host.language", "nl"); }

    private boolean flag(String path, boolean def) { return plugin.getConfig().getBoolean("host." + path, def); }

    /** (Re)reads the personalities and chat reactions from host.yml and the available voice files. */
    void reload() {
        personalities = HostExtras.parsePersonalities(content.plainMap("personalities"), lang());
        reactions = HostExtras.parseReactions(content.list("chat-reactions"), lang());
        scanVoices();
    }

    // ── session ───────────────────────────────────────────────────────────────

    /** A session starts: pick the mood for the evening. */
    void onSessionStart() {
        personality = flag("personality.enabled", true)
                ? HostExtras.choose(personalities, plugin.getConfig().getString("host.personality.mood", "random"), rnd) : null;
    }

    void onSessionEnd() { coHost.remove(); }

    Personality personality() { return personality; }

    /** The pitch of the talking blip: the mood's, else the configured one. */
    float pitch(float configured) { return personality == null ? configured : personality.pitch(); }

    boolean setPersonality(String id) {
        Personality p = HostExtras.choose(personalities, id, rnd);
        if (p == null && !"none".equalsIgnoreCase(id)) return false;
        personality = p;
        return true;
    }

    List<String> personalityIds() { return new ArrayList<>(personalities.keySet()); }

    // ── 116 + 139: remarks, said by the host or by the co-host ───────────────

    /** A short remark of the current mood for a moment (intro, results, break, reveal); said later, when the host is quiet. */
    void remark(String moment) {
        if (personality == null || !host.mayAutoNow()) return;
        double chance = plugin.getConfig().getDouble("host.personality.chance", 0.6);
        if (rnd.nextDouble() >= chance) return;
        String line = personality.remark(moment, rnd);
        if (line == null) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> say(line, 5), 40L);
    }

    /** The co-host takes every second remark when it is on; else the host himself. */
    void say(String line, int seconds) {
        if (!host.mayAutoNow()) return;
        if (flag("co-host.enabled", false) && coHostTurn) {
            coHostTurn = false;
            if (coHost.say(line, seconds, null)) return;
        }
        coHostTurn = true;
        host.autoSayNow(line, seconds);
    }

    /** Makes the co-host say a line now (for the test command). */
    void forceCoHost(String text) {
        if (!coHost.say(text, 5, null)) host.autoSayNow(text, 5);
    }

    // ── 117: chat ─────────────────────────────────────────────────────────────

    void onChat(Player p, String message) {
        if (reactions.isEmpty() || !flag("chat-reactions.enabled", true) || !host.mayAutoNow()) return;
        var auto = plugin.getAutomationManager();
        boolean inGame = auto != null && auto.getState() == nl.kmc.kmccore.managers.AutomationManager.State.GAME_ACTIVE;
        if (inGame && !flag("chat-reactions.in-game", false)) return;
        if (host.isSpeaking()) return;
        long now = System.currentTimeMillis();
        long cooldown = plugin.getConfig().getInt("host.chat-reactions.cooldown-seconds", 45) * 1000L;
        if (!HostExtras.mayReact(now, lastReactionMs, cooldown, plugin.getConfig().getDouble("host.chat-reactions.chance", 0.5), rnd)) return;
        String reply = HostExtras.reactTo(reactions, message, p.getName(), rnd);
        if (reply == null) return;
        lastReactionMs = now;
        Bukkit.getScheduler().runTaskLater(plugin, () -> say(reply, 5), 20L);
    }

    // ── 118: the reveal of the next game ──────────────────────────────────────

    /** Titles for everybody: "NEXT GAME" and then the name uncovering letter by letter with a drum roll and a fanfare. Takes about 4 seconds. */
    void reveal(KMCGame game) {
        if (game == null || !flag("reveal.enabled", true) || !host.mayAutoNow()) return;
        var frames = HostExtras.revealFrames(game.getDisplayName());
        int step = Math.max(2, plugin.getConfig().getInt("host.reveal.ticks-per-letter", 4));
        var sfx = host.sfx();
        sfx.play("drumroll", null);
        List<BukkitTask> tasks = new ArrayList<>();
        for (int i = 0; i < frames.size(); i++) {
            final String frame = frames.get(i);
            final boolean last = i == frames.size() - 1;
            tasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.sendTitle(plugin.getLanguageManager().tr(p, "hostx.reveal-title"), frame, 0, last ? 50 : step + 6, 10);
                }
                if (last) sfx.play("reveal", null);
            }, 5L + (long) i * step));
        }
        remark("reveal");
    }

    // ── 119: a hand item and a gesture per game ───────────────────────────────

    void gesture(KMCGame game) {
        if (game == null || !flag("game-gestures.enabled", true)) return;
        var presenter = plugin.getPresenter();
        if (presenter == null || !presenter.isPlaced()) return;
        String handName = content.gameString(game.getId(), "hand");
        Material hand = handName.isBlank() ? HANDS.get(game.getId()) : Material.matchMaterial(handName);
        presenter.holdItem(hand);
        String act = content.gameString(game.getId(), "act");
        if (act.isBlank()) act = ACTS.getOrDefault(game.getId(), "");
        switch (act.toLowerCase(Locale.ROOT)) {
            case "jump" -> presenter.jump();
            case "hop" -> presenter.hop(3, 12);
            case "swing" -> presenter.swing();
            default -> { }
        }
    }

    /** The host puts the item down again (the session ended or the game started). */
    void dropHand() {
        var presenter = plugin.getPresenter();
        if (presenter != null) presenter.holdItem(null);
    }

    // ── 120: the trailer ──────────────────────────────────────────────────────

    /** A trailer for one game as title cards for the viewers (null = everybody); returns the length in ticks, 0 when there is nothing to show. */
    int trailer(String gameId, Predicate<Player> viewers) {
        KMCGame game = plugin.getGameManager().getGame(gameId);
        if (game == null) return 0;
        String objective = content.gameString(gameId, "objective");
        if (objective.isBlank()) objective = HostValues.registration(gameId).map(r -> HostText.strip(r.getObjective() == null ? "" : r.getObjective())).orElse("");
        var cards = HostExtras.trailer(game.getDisplayName(), objective,
                content.gameList(gameId, "rules"), content.gameString(gameId, "duration"), content.gameList(gameId, "trailer"),
                Math.max(1, plugin.getConfig().getInt("host.trailer.rules", 3)));
        if (cards.isEmpty()) return 0;
        int each = Math.max(30, plugin.getConfig().getInt("host.trailer.card-seconds", 3) * 20);
        host.sfx().play("drumroll", viewers);
        for (int i = 0; i < cards.size(); i++) {
            final var card = cards.get(i);
            final boolean first = i == 0, last = i == cards.size() - 1;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (viewers != null && !viewers.test(p)) continue;
                    p.sendTitle(card.title(), card.subtitle(), first ? 5 : 0, each, last ? 15 : 0);
                }
                if (first) host.sfx().play("reveal", viewers);
            }, 10L + (long) i * each);
        }
        gesture(game);
        return 10 + cards.size() * each + 15;
    }

    // ── voice lines (the pre-recorded sounds of the resource pack) ───────────

    /** Looks for host_<id>.ogg files in the pack folder (the sounds that were generated from lines.txt). */
    void scanVoices() {
        voices.clear();
        File[] files = new File(plugin.getDataFolder(), "pack/sounds")
                .listFiles((d, n) -> n.startsWith("host_") && n.toLowerCase(Locale.ROOT).endsWith(".ogg"));
        if (files != null) for (File f : files) voices.add(f.getName().substring(5, f.getName().length() - 4));
    }

    int voiceCount() { return voices.size(); }

    /**
     * Called for every page the bubble shows: plays the recorded voice when there is one, and writes static lines to host-voice/lines.txt so the
     * generator script can make a voice for them. {@code dynamic} = the line contained a name or number from the game (never recorded).
     */
    void voice(String text, boolean dynamic, Predicate<Player> viewers) {
        if (!flag("voice.enabled", false)) return;
        String id = HostExtras.voiceId(lang(), text);
        if (voices.contains(id)) {
            var key = Key.key("kmc", "host." + id);
            float vol = (float) plugin.getConfig().getDouble("host.voice.volume", 1.0);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (viewers != null && !viewers.test(p)) continue;
                p.playSound(net.kyori.adventure.sound.Sound.sound(key, Source.VOICE, vol, 1f));
            }
        } else if (!dynamic && flag("voice.record", true) && recorded.add(id)) {
            try {
                voiceDir.mkdirs();
                Files.writeString(new File(voiceDir, "lines.txt").toPath(),
                        id + "\t" + lang() + "\t" + HostExtras.voicePlain(text) + "\n", StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException ignored) { }
        }
    }
}
