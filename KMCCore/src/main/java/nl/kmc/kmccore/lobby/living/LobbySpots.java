package nl.kmc.kmccore.lobby.living;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;

/** Where the living parts of one lobby stand. An empty list (or no clock) means that part is not there. */
public final class LobbySpots {

    public final List<Location> camps = new ArrayList<>(), monuments = new ArrayList<>();
    public Location clock;
    /** Where the poster of the next game comes; without it that is the back of the stage. */
    public Location poster;

    public boolean empty() { return camps.isEmpty() && monuments.isEmpty() && clock == null; }

    /** Any place of it, to know which world it is in. */
    public Location any() { return !camps.isEmpty() ? camps.get(0) : !monuments.isEmpty() ? monuments.get(0) : clock; }

    void save(ConfigurationSection s) {
        s.set("camps", camps.stream().map(LobbySpots::text).toList());
        s.set("monuments", monuments.stream().map(LobbySpots::text).toList());
        s.set("clock", clock == null ? null : text(clock));
        s.set("poster", poster == null ? null : text(poster));
    }

    static LobbySpots load(ConfigurationSection s) {
        LobbySpots out = new LobbySpots();
        if (s == null) return out;
        for (String t : s.getStringList("camps")) { Location l = read(t); if (l != null) out.camps.add(l); }
        for (String t : s.getStringList("monuments")) { Location l = read(t); if (l != null) out.monuments.add(l); }
        if (s.isString("clock")) out.clock = read(s.getString("clock"));
        if (s.isString("poster")) out.poster = read(s.getString("poster"));
        return out;
    }

    private static String text(Location l) {
        return l.getWorld().getName() + " " + Math.round(l.getX() * 100) / 100.0 + " " + Math.round(l.getY() * 100) / 100.0 + " " + Math.round(l.getZ() * 100) / 100.0 + " " + Math.round(l.getYaw());
    }

    private static Location read(String t) {
        String[] s = t.trim().split(" ");
        if (s.length < 5) return null;
        int n = s.length;
        var w = Bukkit.getWorld(String.join(" ", java.util.Arrays.copyOf(s, n - 4)));
        try { return w == null ? null : new Location(w, Double.parseDouble(s[n - 4]), Double.parseDouble(s[n - 3]), Double.parseDouble(s[n - 2]), Float.parseFloat(s[n - 1]), 0); }
        catch (NumberFormatException e) { return null; }
    }
}
