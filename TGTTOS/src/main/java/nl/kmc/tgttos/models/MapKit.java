package nl.kmc.tgttos.models;

/** What everybody gets on a map, and so how that map is played. */
public enum MapKit {
    NONE("none"), BRIDGE("bridge"), WIND("wind"), ELYTRA("elytra"), PUSH("push"), BOAT("boat");

    public final String id;
    MapKit(String id) { this.id = id; }

    public static MapKit of(String id) {
        for (MapKit k : values()) if (k.id.equalsIgnoreCase(id)) return k;
        return NONE;
    }
}
