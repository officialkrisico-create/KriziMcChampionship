package nl.kmc.formula.models;

import org.bukkit.Location;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One race track: grid, start/finish line, ordered checkpoints, number of laps and a safe reset spot. */
public final class Circuit {

    private final String id;
    private String displayName;
    private World world;
    private int laps = 3;
    private final List<Location> spawns = new ArrayList<>();
    private Gate line;
    private final List<Gate> checkpoints = new ArrayList<>();
    private final List<Gate> boostPads = new ArrayList<>();
    private final List<Location> itemBoxes = new ArrayList<>();
    private final List<Gate> hazards = new ArrayList<>();
    private Location reset;
    // what the show around the race needs; a circuit made by hand can do without
    private List<double[]> route = new ArrayList<>();
    private final List<Location> flags = new ArrayList<>();
    private final List<Sign> signs = new ArrayList<>();
    private Location screen, podium;
    private boolean indoor;

    /** A name that stands beside or above the road; {@code yaw} of the place is the way it looks. */
    public record Sign(Location at, double size, String text) { }

    public Circuit(String id, String displayName) {
        this.id = id;
        this.displayName = displayName != null ? displayName : id;
    }

    public String getId()                { return id; }
    public String getDisplayName()       { return displayName; }
    public void   setDisplayName(String n) { this.displayName = n; }
    public World  getWorld()             { return world; }
    public void   setWorld(World w)      { this.world = w; }
    public int    getLaps()              { return laps; }
    public void   setLaps(int laps)      { this.laps = Math.max(1, laps); }
    public List<Location> getSpawns()    { return spawns; }
    public Gate   getLine()              { return line; }
    public void   setLine(Gate g)        { this.line = g; }
    public List<Gate> getCheckpoints()   { return checkpoints; }
    /** Areas that give a speed boost to a boat driving over them. */
    public List<Gate> getBoostPads()     { return boostPads; }
    /** Rough patches of track that slow a boat down. */
    public List<Gate> getHazards()       { return hazards; }
    /** Spots where a power-up item box floats. */
    public List<Location> getItemBoxes() { return itemBoxes; }
    public Location getReset()           { return reset != null ? reset.clone() : null; }
    public void   setReset(Location l)   { this.reset = l != null ? l.clone() : null; }

    /** The middle of the road (x, y, z), starting at the line; empty when it is not known. */
    public List<double[]> getRoute()     { return route; }
    public void   setRoute(List<double[]> r) { this.route = new ArrayList<>(r); }
    /** Where the flags of the teams hang. */
    public List<Location> getFlags()     { return flags; }
    public void   setFlags(List<Location> l) { flags.clear(); flags.addAll(l); }
    public List<Sign> getSigns()         { return signs; }
    public void   setSigns(List<Sign> l) { signs.clear(); signs.addAll(l); }
    /** The middle of the big screen, looking the way people see it; or null. */
    public Location getScreen()          { return screen != null ? screen.clone() : null; }
    public void   setScreen(Location l)  { this.screen = l != null ? l.clone() : null; }
    /** Where the winner stands at the prize giving, looking at the people; or null. */
    public Location getPodium()          { return podium != null ? podium.clone() : null; }
    public void   setPodium(Location l)  { this.podium = l != null ? l.clone() : null; }
    /** Under a roof: no planes high in the sky, paper instead of leaves. */
    public boolean isIndoor()            { return indoor; }
    public void   setIndoor(boolean b)   { this.indoor = b; }

    /** The lowest height a racer has to be at; far below it he has fallen off. */
    public double lowestY() {
        double y = line != null ? line.minY() : Double.MAX_VALUE;
        for (Location l : spawns) y = Math.min(y, l.getY());
        for (Gate g : checkpoints) y = Math.min(y, g.minY());
        return y;
    }

    /** Problems that stop this circuit from being raced on (empty = ready). */
    public List<String> problems() {
        List<String> out = new ArrayList<>();
        if (world == null) out.add("geen wereld (voer /fmc create uit in de juiste wereld)");
        if (spawns.isEmpty()) out.add("geen startposities (/fmc spawn add)");
        if (line == null) out.add("geen start/finish-lijn (/fmc pos1, /fmc pos2, /fmc line)");
        return out;
    }

    public boolean isReady() { return problems().isEmpty(); }

    public List<Location> spawnsView() { return Collections.unmodifiableList(spawns); }
}
