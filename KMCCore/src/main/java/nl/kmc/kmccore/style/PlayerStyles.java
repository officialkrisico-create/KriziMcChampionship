package nl.kmc.kmccore.style;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.scoring.PointsLedger;
import nl.kmc.kmccore.util.PlayerNames;
import org.bukkit.entity.Player;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** What every player chose for himself (his dance and the title under his name), and the nicknames of this tournament ({@code nicknames.yml}). */
public final class PlayerStyles {

    private static final String PREF = "style";

    private final KMCCore plugin;
    private final File file;
    private final Map<UUID, String> nicknames = new HashMap<>();

    public PlayerStyles(KMCCore plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "nicknames.yml");
        var y = YamlConfiguration.loadConfiguration(file);
        for (String id : y.getKeys(false)) try { nicknames.put(UUID.fromString(id), y.getString(id)); } catch (IllegalArgumentException ignored) { }
    }

    private void save() {
        var y = new YamlConfiguration();
        nicknames.forEach((id, n) -> y.set(id.toString(), n));
        try { y.save(file); } catch (IOException e) { plugin.getLogger().warning("nicknames.yml: " + e.getMessage()); }
    }

    // ── The dance ─────────────────────────────────────────────────────────────

    /** The dance somebody chose, else one that always is the same for him. */
    public Dance dance(UUID id) {
        Dance d = Dance.byId(plugin.getPlayerPreferences().getString(id, PREF, "dance", ""));
        return d != null ? d : Dance.values()[Math.floorMod(id.hashCode(), Dance.values().length)];
    }

    public void dance(UUID id, Dance d) { plugin.getPlayerPreferences().set(id, PREF, "dance", d.name()); }

    // ── The title ─────────────────────────────────────────────────────────────

    /** What he may choose from now. While the results are secret the games of this tournament do not count yet. */
    public List<String> titles(UUID id) {
        var hub = plugin.getStatsHub();
        List<nl.kmc.kmccore.scoring.PlayerStatsLog.Row> rows = hub.log.of(id);
        if (plugin.getTournamentManager().resultsSecret()) {
            int now = plugin.getTournamentManager().getEventNumber();
            rows = rows.stream().filter(r -> r.edition() != now).toList();
        }
        boolean record = false;
        for (String g : hub.records.gameIds()) { var e = hub.records.record(g); if (e != null && id.equals(e.uuid())) record = true; }
        List<String> out = new ArrayList<>(Titles.earned(rows, record));
        if (nicknames.containsKey(id)) out.add(0, Titles.NICKNAME);
        return out;
    }

    /** The title that was chosen: "" is none on purpose. Without a choice it is the nickname, if there is one. */
    public String chosen(UUID id) {
        String t = plugin.getPlayerPreferences().getString(id, PREF, "title", null);
        if (t == null || t.equals(Titles.NICKNAME)) return nicknames.containsKey(id) ? Titles.NICKNAME : "";
        return t;
    }

    public void title(UUID id, String title) {
        plugin.getPlayerPreferences().set(id, PREF, "title", title);
        plugin.getScoreboardManager().refreshAllNametags();
    }

    /** The words under the name of this player, in this language; "" when there is nothing. */
    public String shown(UUID id, String language) {
        String t = chosen(id);
        return t.isEmpty() || !plugin.getConfig().getBoolean("style.titles", true) ? "" : label(id, t, language);
    }

    public String label(UUID id, String title, String language) {
        var lm = plugin.getLanguageManager();
        if (title.equals(Titles.NICKNAME)) return "§e" + nickname(id, language);
        String game = Titles.game(title), key = "style.title." + title, text = lm.tr(language, key);
        if (!text.equals(key)) return text;
        var g = game == null ? null : plugin.getGameManager().getGame(game);
        return "§6" + (g == null ? title : org.bukkit.ChatColor.stripColor(g.getDisplayName()));
    }

    // ── The nickname ──────────────────────────────────────────────────────────

    /** What the host calls this player, or null. */
    public String nickname(UUID id, String language) {
        String n = nicknames.get(id);
        return n == null ? null : plugin.getLanguageManager().tr(language, "style.nick." + n);
    }

    public void forget() { nicknames.clear(); save(); }

    public Map<UUID, String> given() { return Map.copyOf(nicknames); }

    public void name(UUID id, String nick) {
        if (nick == null) nicknames.remove(id); else nicknames.put(id, nick);
        save();
        plugin.getScoreboardManager().refreshAllNametags();
    }

    /** Looks at the game that was just booked: who stood out? He gets a name, one at most per game. */
    public Nicknames.Given after(int seq) {
        var info = plugin.getPointsLedger().game(seq);
        if (info == null || !plugin.getConfig().getBoolean("host.nicknames", true)) return null;
        Map<String, Map<UUID, Integer>> done = new HashMap<>();
        String prefix = info.gameId() + ".";
        for (PointsLedger.Entry e : plugin.getPointsLedger().forGame(seq)) {
            if (e.player() == null || !e.reason().startsWith(prefix)) continue;
            String action = e.reason().substring(prefix.length());
            int worth = Math.max(1, nl.kmc.core.points.PointActions.all().stream().filter(a -> a.id().equals(e.reason())).mapToInt(nl.kmc.core.points.PointActions.Action::points).findFirst().orElse(1));
            done.computeIfAbsent(action, k -> new HashMap<>()).merge(e.player(), Math.max(1, Math.round(e.base() / (float) worth)), Integer::sum);
        }
        for (String what : List.of("kill", "death")) done.merge(what, plugin.getStatsHub().count(seq, what), (a, b) -> a);
        var g = Nicknames.pick(info.gameId(), done, nicknames);
        if (g != null) name(g.player(), g.id());
        return g;
    }

    /** "Name 'The Wall'" for what the host says. */
    public String full(UUID id, String name) {
        String n = nickname(id, plugin.getConfig().getString("host.language", "nl"));
        return n == null ? name : name + " '" + org.bukkit.ChatColor.stripColor(n) + "'";
    }

    public static String nameOf(UUID id) { return PlayerNames.orShort(id); }

    public void preview(Player p) {
        var at = p.getLocation().add(p.getLocation().getDirection().setY(0).normalize().multiply(4));
        at.setYaw(org.bukkit.Location.normalizeYaw(p.getLocation().getYaw() + 180));
        DanceTeam old = previews.remove(p.getUniqueId());
        if (old != null) old.stop();
        previews.put(p.getUniqueId(), new DanceTeam(plugin, at, p, List.of(p), plugin.getTeamManager().getTeamByPlayer(p.getUniqueId()), 100, p));
    }

    private final Map<UUID, DanceTeam> previews = new HashMap<>();
}
