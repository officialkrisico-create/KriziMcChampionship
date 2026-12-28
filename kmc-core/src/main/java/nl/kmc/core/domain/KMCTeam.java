package nl.kmc.core.domain;

import org.bukkit.ChatColor;

import java.util.*;

/** Live mutable state for a KMC team. */
public final class KMCTeam {

    private final String id;
    private String displayName;
    private ChatColor color;
    private ChatColor tagColor;
    private final List<UUID> members = new ArrayList<>();

    private UUID captain;

    private int points;
    private int wins;

    public KMCTeam(String id, String displayName, ChatColor color, ChatColor tagColor) {
        this.id          = id;
        this.displayName = displayName;
        this.color       = color;
        this.tagColor    = tagColor;
    }

    public String getId()          { return id; }
    public String getDisplayName() { return displayName; }
    public ChatColor getColor()    { return color; }
    public ChatColor getTagColor() { return tagColor; }
    public int getPoints()         { return points; }
    public int getWins()           { return wins; }

    public String getColouredName() { return color + displayName; }

    public List<UUID> getMembers() { return Collections.unmodifiableList(members); }

    public void addMember(UUID uuid)    { if (!members.contains(uuid)) members.add(uuid); }
    public void removeMember(UUID uuid) { members.remove(uuid); if (uuid.equals(captain)) captain = null; }

    /** The captain: the member that was chosen, else whoever is in the team longest; null for an empty team. */
    public UUID getCaptain() {
        if (captain != null && members.contains(captain)) return captain;
        return members.isEmpty() ? null : members.get(0);
    }
    public boolean isCaptain(UUID uuid) { return uuid != null && uuid.equals(getCaptain()); }
    /** @return false when this player is not in the team */
    public boolean setCaptain(UUID uuid) {
        if (uuid != null && !members.contains(uuid)) return false;
        captain = uuid;
        return true;
    }

    public void setDisplayName(String name) { if (name != null && !name.isBlank()) displayName = name; }
    public void setColor(ChatColor c)       { if (c != null && c.isColor()) { color = c; tagColor = c; } }

    public boolean hasMember(UUID uuid) { return members.contains(uuid); }

    public void addPoints(int amount)   { this.points = Math.max(0, this.points + amount); }
    public void setPoints(int points)   { this.points = Math.max(0, points); }
    public void addWin()                { this.wins++; }
    public void setWins(int wins)       { this.wins = Math.max(0, wins); }

    public void softReset() { this.points = 0; this.wins = 0; }

    @Override public String toString() { return "KMCTeam{id='" + id + "', points=" + points + "}"; }
}
