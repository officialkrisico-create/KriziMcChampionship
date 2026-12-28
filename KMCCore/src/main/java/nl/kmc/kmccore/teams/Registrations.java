package nl.kmc.kmccore.teams;

import nl.kmc.kmccore.database.DatabaseManager;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Who signed up for the next tournament, in the order they did. Kept in the database, so a restart does not lose the list. Registering does
 * not put anybody in a team: {@code /kmcrandomteams registered} divides exactly these players, also the ones who are offline by then.
 */
public final class Registrations {

    public enum Result { OK, CLOSED, FULL, ALREADY, NOT_REGISTERED }

    private static final String OPEN = "registration_open";

    private final DatabaseManager db;                       // null in a unit test
    private final Map<UUID, String> names = new LinkedHashMap<>();
    private boolean open;

    public Registrations(DatabaseManager db) {
        this.db = db;
        if (db == null) return;
        names.putAll(db.loadRegistrations());
        open = Boolean.parseBoolean(db.getTournamentValue(OPEN, "false"));
    }

    public boolean isOpen() { return open; }

    public void setOpen(boolean open) {
        this.open = open;
        if (db != null) db.setTournamentValue(OPEN, String.valueOf(open));
    }

    /** @param max the most players that may register, 0 = no limit */
    public Result add(UUID id, String name, int max) {
        if (names.containsKey(id)) return Result.ALREADY;
        if (!open) return Result.CLOSED;
        if (max > 0 && names.size() >= max) return Result.FULL;
        names.put(id, name);
        if (db != null) db.saveRegistration(id, name);
        return Result.OK;
    }

    /** Signing off is always possible, also when the registration is closed. */
    public Result remove(UUID id) {
        if (names.remove(id) == null) return Result.NOT_REGISTERED;
        if (db != null) db.deleteRegistration(id);
        return Result.OK;
    }

    public void clear() {
        names.clear();
        if (db != null) db.deleteRegistration(null);
    }

    public boolean has(UUID id) { return names.containsKey(id); }

    /** Player -> name, first come first. */
    public Map<UUID, String> all() { return Collections.unmodifiableMap(names); }

    public int size() { return names.size(); }
}
