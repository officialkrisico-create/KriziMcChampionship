package nl.kmc.kmccore.lang;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.*;

/**
 * Lightweight i18n: per-player language with {@code &}-colour + {@code {0}}
 * placeholder support. Bundles live in {@code lang/<code>.yml}; the player's
 * choice is stored via the preferences manager. Any key not found in the
 * chosen language falls back to the default language, then to the raw key.
 */
public final class LanguageManager {

    private static final String DEFAULT = "nl";
    /** The supported languages — Dutch (default) and English. Other files in the lang folder are ignored. */
    private static final String[] BUNDLED = {"nl", "en"};
    private static final String PREF_GAME = "core";
    private static final String PREF_KEY  = "language";

    private final KMCCore plugin;
    private final Map<String, FileConfiguration> bundles = new LinkedHashMap<>();
    /** The jar's own copies — used for keys an older on-disk file (saved by a previous version) lacks. */
    private final Map<String, FileConfiguration> jarDefaults = new HashMap<>();

    public LanguageManager(KMCCore plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        bundles.clear();
        jarDefaults.clear();
        File dir = new File(plugin.getDataFolder(), "lang");
        if (!dir.exists()) dir.mkdirs();

        // Write the built-in defaults if they're missing...
        for (String code : BUNDLED) {
            plugin.saveResource("lang/" + code + ".yml", false);
            try (var in = plugin.getResource("lang/" + code + ".yml")) {
                if (in != null) jarDefaults.put(code,
                        YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)));
            } catch (java.io.IOException e) {
                plugin.getLogger().warning("Could not read bundled language file: " + code);
            }
        }

        // ...then load the on-disk copies of the supported languages (edits made by admins win).
        File[] files = dir.listFiles((d, n) -> {
            String lower = n.toLowerCase();
            return lower.endsWith(".yml")
                    && java.util.Arrays.asList(BUNDLED).contains(lower.substring(0, lower.length() - 4));
        });
        if (files != null) {
            for (File f : files) {
                String code = f.getName().substring(0, f.getName().length() - 4).toLowerCase();
                try { bundles.put(code, YamlConfiguration.loadConfiguration(f)); }
                catch (Exception e) { plugin.getLogger().warning("Bad language file: " + f.getName()); }
            }
        }
        Texts.load(plugin);
        for (var a : nl.kmc.core.points.PointActions.all()) Texts.action(lookup("nl", "act." + a.id()), lookup("en", "act." + a.id()));
        for (String id : nl.kmc.kmccore.style.Nicknames.ids()) for (String k : new String[]{"style.nick.", "style.nick-why."}) Texts.pair(lookup("nl", k + id), lookup("en", k + id));
        plugin.getLogger().info("Languages loaded: " + bundles.keySet());
    }

    /** Language codes that have a loaded bundle (e.g. "nl", "en"). */
    public Set<String> available() { return Collections.unmodifiableSet(bundles.keySet()); }

    /** Human-readable name of a language ("Nederlands", "English"). */
    public String displayName(String code) {
        FileConfiguration b = bundles.get(code);
        return b != null ? b.getString("language.name", code) : code;
    }

    public String getLanguage(UUID uuid) {
        String code = plugin.getPlayerPreferences().getString(uuid, PREF_GAME, PREF_KEY, DEFAULT);
        return bundles.containsKey(code) ? code : DEFAULT;
    }

    /** True once the player has explicitly picked a language (so the opening ceremony need not ask again). */
    public boolean hasChosen(UUID uuid) {
        return plugin.getPlayerPreferences().has(uuid, PREF_GAME, PREF_KEY);
    }

    /** The player picked a language himself. */
    public void chosen(UUID uuid) { plugin.achieve(a -> a.onPrefsEdit(uuid)); }

    public void setLanguage(UUID uuid, String code) {
        if (!bundles.containsKey(code)) code = DEFAULT;
        plugin.getPlayerPreferences().set(uuid, PREF_GAME, PREF_KEY, code);
    }

    // ── Lookup ────────────────────────────────────────────────────────────────

    /** Translates {@code key} for a player's chosen language, with placeholders. */
    public String tr(Player player, String key, Object... args) {
        return tr(getLanguage(player.getUniqueId()), key, args);
    }

    /** Translates for any sender (players get their language; console gets default). */
    public String tr(CommandSender sender, String key, Object... args) {
        return sender instanceof Player p ? tr(p, key, args) : tr(DEFAULT, key, args);
    }

    /** Translates for a player by UUID (used by the shared API for games). */
    public String tr(UUID uuid, String key, Object... args) {
        return tr(uuid != null ? getLanguage(uuid) : DEFAULT, key, args);
    }

    public String tr(String code, String key, Object... args) {
        String raw = lookup(code, key);
        if (raw == null) raw = lookup(DEFAULT, key);
        if (raw == null) raw = key;
        for (int i = 0; i < args.length; i++) {
            raw = raw.replace("{" + i + "}", String.valueOf(args[i]));
        }
        return ChatColor.translateAlternateColorCodes('&', raw);
    }

    private String lookup(String code, String key) {
        FileConfiguration b = bundles.get(code);
        String value = b != null ? b.getString(key, null) : null;
        if (value == null) {
            FileConfiguration jar = jarDefaults.get(code);
            if (jar != null) value = jar.getString(key, null);
        }
        return value;
    }

    public void send(CommandSender sender, String key, Object... args) {
        sender.sendMessage(tr(sender, key, args));
    }
}
