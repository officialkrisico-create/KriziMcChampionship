package nl.kmc.adventure.managers;

import nl.kmc.adventure.AdventureEscapePlugin;
import nl.kmc.adventure.models.RacerData;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What the listeners and the checkpoint managers want to know about the race that {@link AdventureEscapeGameManagerV2} runs. */
public class RaceManager {

    public enum State { IDLE, COUNTDOWN, ACTIVE }

    private final AdventureEscapePlugin plugin;

    public RaceManager(AdventureEscapePlugin plugin) { this.plugin = plugin; }

    public State getState() {
        var game = plugin.getGameManagerV2();
        if (game == null) return State.IDLE;
        if (game.isRaceLive()) return State.ACTIVE;
        return game.isRunning() ? State.COUNTDOWN : State.IDLE;
    }

    public boolean isActive() { return getState() == State.ACTIVE; }

    public Map<UUID, RacerData> getRacers() {
        var game = plugin.getGameManagerV2();
        return game != null ? game.getRacers() : Map.of();
    }

    /** Everybody in the race, also who has finished. */
    public Set<UUID> getActiveRacerUuids() { return getRacers().keySet(); }

    public boolean hasFinished(UUID uuid) {
        RacerData rd = getRacers().get(uuid);
        return rd != null && rd.hasFinished();
    }
}
