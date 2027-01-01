package nl.kmc.kmccore.presentation;

import nl.kmc.core.Fireworks;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.core.domain.KMCTeam;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Which Pyro show plays at which moment of the ceremony, and where. The shows themselves are files of the Pyro Engine
 * (made with {@code /pyro edit}); without that plugin the ceremony simply goes on without fireworks.
 *
 * <p>Persisted in {@code plugins/KMCCore/ceremony-fireworks.yml}.
 */
public final class CeremonyFireworks {

    /** A point in the event where a show can start. */
    public enum Moment {
        OPENING      ("opening",             "Opening",          "Begin van de openingsceremonie",        "kmc-opening", true),
        HOW_IT_WORKS ("how-it-works",        "Zo werkt het",     "Start van de uitleg",                   "kmc-kaart",   false),
        TEAM_SHOWCASE("team-showcase",       "Team-showcase",    "Start van de team-showcase",            "kmc-teams",   true),
        GAME_LINEUP  ("game-lineup",         "De games",         "Start van de game-line-up",             "kmc-games",   true),
        GAME_CARD    ("game-card",           "Per game-kaart",   "Bij elke game die getoond wordt",       "kmc-kaart",   false),
        START        ("official-start",      "Officiële start",  "Loopt gelijk met het aftellen naar nul", "kmc-start",  true),
        CLOSING      ("closing",             "Sluiting",         "Begin van de sluitingsceremonie",       "kmc-slot",    true),
        THIRD        ("third",               "Derde plaats",     "Bij het derde team, in hun kleur",      "kmc-derde",   true),
        SECOND       ("second",              "Tweede plaats",    "Bij het tweede team, in hun kleur",     "kmc-tweede",  true),
        WINNER       ("winner",              "Winnaars",         "Bij het kampioensteam, in hun kleur",   "kmc-winnaar", true),
        MVP          ("mvp",                 "MVP",              "Bij de MVP van het toernooi",           "kmc-mvp",     true),
        FAREWELL     ("farewell",            "Slotvuurwerk",     "Als het vliegtuig weg is, helemaal aan het eind", "kmc-finale", true);

        public final String id;
        public final String label;
        public final String description;
        public final String show;
        final boolean on;

        Moment(String id, String label, String description, String show, boolean on) {
            this.id = id;
            this.label = label;
            this.description = description;
            this.show = show;
            this.on = on;
        }

        /** Part of the end of the tournament (the rest belongs to the opening). */
        public boolean closing() { return ordinal() >= CLOSING.ordinal(); }

        public static Moment byId(String s) {
            for (Moment m : values()) if (m.id.equalsIgnoreCase(s) || m.name().equalsIgnoreCase(s)) return m;
            return null;
        }
    }

    public static final class Setting {
        public boolean enabled;
        public String show;
    }

    /** How far behind the stage the launchers stand when no place was chosen. */
    private static final double BEHIND = 26;

    private final KMCCore plugin;
    private final File file;
    private final Map<Moment, Setting> settings = new EnumMap<>(Moment.class);
    private final Map<Moment, Runnable> playing = new EnumMap<>(Moment.class);
    private final List<Location> podium = new ArrayList<>();
    private Location place;
    private boolean warned;

    public CeremonyFireworks(KMCCore plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "ceremony-fireworks.yml");
        load();
    }

    // ── Settings ──────────────────────────────────────────────────────────────

    public Setting get(Moment m) {
        return settings.computeIfAbsent(m, k -> {
            Setting s = new Setting();
            s.enabled = k.on;
            s.show = k.show;
            return s;
        });
    }

    public void toggle(Moment m) { Setting s = get(m); s.enabled = !s.enabled; save(); }

    /** The next show of the Pyro Engine. */
    public void nextShow(Moment m) {
        List<String> all = Fireworks.shows();
        if (all.isEmpty()) return;
        get(m).show = all.get((all.indexOf(get(m).show) + 1) % all.size());
        save();
    }

    /** @return false when there is no such show */
    public boolean setShow(Moment m, String show) {
        if (!Fireworks.shows().contains(show)) return false;
        get(m).show = show;
        save();
        return true;
    }

    /** The middle of the launchers, looking at the audience; null = automatic, behind the stage. */
    private boolean lent;
    /** While the island is the lobby the places that were chosen in the real one do not count. */
    public void lend(boolean on) { lent = on; }

    public Location getPlace() { return place == null ? null : place.clone(); }
    public void setPlace(Location l) { place = l == null ? null : l.clone(); save(); }

    /** The team-showcase podium: one spot per player (yaw = the way they face; the camera sits in front). */
    public List<Location> getPodium() { return lent ? List.of() : Collections.unmodifiableList(podium); }
    public void addPodiumSpot(Location l) { podium.add(l.clone()); save(); }
    public void clearPodium() { podium.clear(); save(); }

    // ── Where ─────────────────────────────────────────────────────────────────

    /** The middle of what the audience looks at: the stage, else the host, else a spot in front of the lobby spawn. */
    public Location stage() {
        var pod = plugin.getPodium();
        if (pod != null && pod.isSet()) return pod.getCenter();
        var host = plugin.getPresenter();
        if (host != null && host.getSpot() != null && host.getSpot().getWorld() != null) return host.getSpot();
        Location lobby = plugin.getArenaManager().getLobby();
        if (lobby == null || lobby.getWorld() == null) return null;
        Location l = CeremonyCameras.ahead(lobby, 12, 0);
        l.setYaw(lobby.getYaw() + 180);
        return l;
    }

    /** Where a show stands: the chosen place, or behind the stage. Its direction points at the audience. */
    public Location middle() {
        if (!lent && place != null && place.getWorld() != null) return place.clone();
        Location s = stage();
        return s == null ? null : CeremonyCameras.ahead(s, -BEHIND, 0);
    }

    // ── Playback ──────────────────────────────────────────────────────────────

    /** Plays the show of {@code m} in the colours of the teams that take part (nothing when the moment is switched off). */
    public void play(Moment m) { play(m, false); }

    /** @param force play even if the moment is disabled (the "Test" button). @return whether something plays */
    public boolean play(Moment m, boolean force) {
        List<ChatColor> colors = new ArrayList<>();
        for (KMCTeam t : plugin.getTeamManager().getTeamsInOrder()) if (!t.getMembers().isEmpty()) colors.add(t.getColor());
        return play(m, force, colors);
    }

    public boolean play(Moment m, boolean force, Collection<ChatColor> colors) {
        Setting s = get(m);
        if (!s.enabled && !force) return false;
        Location at = middle();
        Runnable stop = at == null ? null : Fireworks.show(s.show, at, Fireworks.hex(colors));
        if (stop != null) { stop(m); playing.put(m, stop); return true; }
        if (!warned) plugin.getLogger().warning("[Ceremonie] Geen vuurwerk bij '" + m.id + "': "
                + (at == null ? "er is geen podium, host of lobby-spawn." : !Fireworks.available() ? "de plugin PyroEngine staat niet aan." : "show '" + s.show + "' bestaat niet."));
        warned = true;
        return false;
    }

    /** Stops the shows of the ceremony (skipped / stopped). */
    public void cancelAll() {
        playing.values().forEach(Runnable::run);
        playing.clear();
    }

    /** Stops the show of one moment, if it still plays. */
    public void stop(Moment m) { Runnable r = playing.remove(m); if (r != null) r.run(); }

    // ── Persistence ───────────────────────────────────────────────────────────

    private void load() {
        if (!file.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        for (Object o : yml.getList("podium", List.of())) {
            Location l = read(o);
            if (l != null) podium.add(l);
        }
        place = read(yml.isConfigurationSection("place") ? yml.getConfigurationSection("place").getValues(false) : null);
        for (Moment m : Moment.values()) {
            Setting s = get(m);
            s.enabled = yml.getBoolean(m.id + ".enabled", s.enabled);
            s.show = yml.getString(m.id + ".show", s.show);
        }
    }

    private static Location read(Object o) {
        if (!(o instanceof Map<?, ?> m) || !(m.get("x") instanceof Number x) || !(m.get("y") instanceof Number y) || !(m.get("z") instanceof Number z)) return null;
        World w = Bukkit.getWorld(String.valueOf(m.get("world")));
        return w == null ? null : new Location(w, x.doubleValue(), y.doubleValue(), z.doubleValue(), m.get("yaw") instanceof Number yaw ? yaw.floatValue() : 0, 0);
    }

    private static Map<String, Object> write(Location l) {
        return Map.of("world", l.getWorld().getName(), "x", l.getX(), "y", l.getY(), "z", l.getZ(), "yaw", (double) l.getYaw());
    }

    public void save() {
        YamlConfiguration yml = new YamlConfiguration();
        for (Moment m : Moment.values()) {
            yml.set(m.id + ".enabled", get(m).enabled);
            yml.set(m.id + ".show", get(m).show);
        }
        if (place != null && place.getWorld() != null) yml.createSection("place", write(place));
        yml.set("podium", podium.stream().filter(l -> l.getWorld() != null).map(CeremonyFireworks::write).toList());
        try {
            plugin.getDataFolder().mkdirs();
            yml.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save ceremony-fireworks.yml: " + e.getMessage());
        }
    }
}
