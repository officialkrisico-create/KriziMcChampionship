package nl.kmc.kmccore.presentation;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.presentation.camera.CameraController;
import nl.kmc.kmccore.presentation.camera.CameraRoute;
import nl.kmc.kmccore.presentation.camera.CameraWaypoint;
import nl.kmc.kmccore.presentation.camera.InterpolationType;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.io.File;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Central manager for the cinematic presentation system.
 *
 * <h2>Responsibilities</h2>
 * <ul>
 *   <li>Loads and saves camera routes from {@code cameras.yml}.
 *   <li>Provides the recording API used by {@code /kmccamera}.
 *   <li>Manages active {@link CameraController} instances.
 *   <li>Exposes a high-level {@link #playRoute} method used by the
 *       {@code AutomationManager} ceremony/cinematic hooks.
 * </ul>
 *
 * <h2>Route naming convention</h2>
 * <pre>
 *   opening               — tournament opening ceremony
 *   team-showcase         — team introduction flyover
 *   tournament-overview   — game lineup reveal
 *   game-intro-{gameId}   — per-game introduction
 *   arena-{gameId}        — arena flyover before a game
 *   winner-{gameId}       — post-game winner ceremony
 *   closing               — tournament finale
 * </pre>
 */
public final class CinematicManager {

    private static final Logger LOG = Logger.getLogger(CinematicManager.class.getName());

    private final KMCCore plugin;
    private final File    camerasFile;
    private FileConfiguration camerasConfig;

    /** All loaded routes keyed by ID. */
    private final Map<String, CameraRoute> routes = new LinkedHashMap<>();

    /** Active controllers keyed by route ID. Only one instance per route at a time. */
    private final Map<String, CameraController> active = new HashMap<>();

    /** Players currently in any cinematic — maps UUID → controller. */
    private final Map<UUID, CameraController> playerInCinematic = new HashMap<>();

    // ── WIP recording state (one route being built at a time per player) ──────
    private final Map<UUID, CameraRoute> pendingRoutes = new HashMap<>();

    public CinematicManager(KMCCore plugin) {
        this.plugin      = plugin;
        this.camerasFile = new File(plugin.getDataFolder(), "cameras.yml");
        if (!camerasFile.exists()) plugin.saveResource("cameras.yml", false);
        reload();

        // Shift/sneak normally lets a spectator leave the entity they follow — that would drop the
        // camera mid-flyover, so it is blocked for as long as a cinematic holds the player.
        plugin.getServer().getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            /** The spectator teleport menu / clicking another player would also move a player off the camera. */
            @org.bukkit.event.EventHandler(ignoreCancelled = true)
            public void onSpectatorTeleport(org.bukkit.event.player.PlayerTeleportEvent e) {
                if (e.getCause() != org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.SPECTATE) return;
                CameraController c = playerInCinematic.get(e.getPlayer().getUniqueId());
                if (c != null && c.holds(e.getPlayer().getUniqueId())) e.setCancelled(true);
            }

            @org.bukkit.event.EventHandler(ignoreCancelled = true)
            public void onStopSpectating(
                    com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent e) {
                CameraController c = playerInCinematic.get(e.getPlayer().getUniqueId());
                if (c != null && c.holds(e.getPlayer().getUniqueId())) e.setCancelled(true);
            }
        }, plugin);
    }

    // ── Route loading / saving ────────────────────────────────────────────────

    /** Reloads all routes from {@code cameras.yml}. */
    public void reload() {
        camerasConfig = YamlConfiguration.loadConfiguration(camerasFile);
        routes.clear();
        ConfigurationSection sec = camerasConfig.getConfigurationSection("routes");
        if (sec != null) {
            for (String id : sec.getKeys(false)) {
                ConfigurationSection routeSec = sec.getConfigurationSection(id);
                if (routeSec != null) {
                    CameraRoute route = CameraRoute.load(id, routeSec);
                    routes.put(id, route);
                }
            }
        }
        LOG.info("[Cinematic] Loaded " + routes.size() + " camera route(s).");
    }

    /** Persists all routes to {@code cameras.yml}. */
    public void save() {
        camerasConfig.set("routes", null); // clear
        ConfigurationSection routesSec = camerasConfig.createSection("routes");
        for (CameraRoute route : routes.values()) {
            route.save(routesSec);
        }
        try { camerasConfig.save(camerasFile); }
        catch (Exception e) { LOG.log(Level.SEVERE, "Failed to save cameras.yml", e); }
    }

    // ── Route management ──────────────────────────────────────────────────────

    public Optional<CameraRoute> getRoute(String id) {
        return Optional.ofNullable(routes.get(id));
    }

    public Collection<CameraRoute> getAllRoutes() {
        return Collections.unmodifiableCollection(routes.values());
    }

    public boolean routeExists(String id) { return routes.containsKey(id); }

    public void deleteRoute(String id) {
        routes.remove(id);
        save();
    }

    /**
     * Appends a single waypoint to a route (creating it if needed) and persists.
     * Used by the Setup Dashboard's Flyover editor so admins can build a flyover
     * by clicking at each camera position — without a recording session.
     *
     * @return the new waypoint count for that route
     */
    public int appendWaypoint(String routeId, String description, CameraWaypoint wp) {
        CameraRoute route = routes.computeIfAbsent(routeId, id -> new CameraRoute(id, description));
        route.addWaypoint(wp);
        save();
        return route.size();
    }

    // ── WIP recording API (used by /kmccamera) ────────────────────────────────

    /** Starts recording a new route for the player. Any previous WIP is discarded. */
    public void startRecording(UUID player, String routeId, String description) {
        pendingRoutes.put(player, new CameraRoute(routeId, description));
    }

    /** Returns true if the player has an active recording session. */
    public boolean isRecording(UUID player) { return pendingRoutes.containsKey(player); }

    /** Returns the route being recorded, or empty. */
    public Optional<CameraRoute> getPendingRoute(UUID player) {
        return Optional.ofNullable(pendingRoutes.get(player));
    }

    /**
     * Adds a waypoint to the player's pending route.
     * @return false if the player has no active recording.
     */
    public boolean addWaypoint(UUID player, CameraWaypoint waypoint) {
        CameraRoute route = pendingRoutes.get(player);
        if (route == null) return false;
        route.addWaypoint(waypoint);
        return true;
    }

    /**
     * Removes the last waypoint from the player's pending route.
     * @return false if nothing to remove.
     */
    public boolean removeLastWaypoint(UUID player) {
        CameraRoute route = pendingRoutes.get(player);
        if (route == null || route.isEmpty()) return false;
        return route.removeWaypoint(route.size() - 1);
    }

    /**
     * Saves the pending route and clears the recording session.
     * @return the saved route, or empty if no recording active.
     */
    public Optional<CameraRoute> saveRecording(UUID player) {
        CameraRoute route = pendingRoutes.remove(player);
        if (route == null) return Optional.empty();
        routes.put(route.getId(), route);
        save();
        return Optional.of(route);
    }

    /** Discards the pending route without saving. */
    public void discardRecording(UUID player) { pendingRoutes.remove(player); }

    // ── Playback API ──────────────────────────────────────────────────────────

    /**
     * Plays a route for a collection of players.
     *
     * <p>If the route doesn't exist, {@code onComplete} is called immediately
     * so the calling code can continue without modification.
     *
     * @param routeId    route to play
     * @param players    who to show the cinematic to
     * @param onComplete called on the main thread when the cinematic ends
     * @return true if the route was found and playback started
     */
    public boolean playRoute(String routeId, Collection<Player> players, Runnable onComplete) {
        CameraRoute route = routes.get(routeId);
        if (route == null || route.isEmpty()) {
            LOG.fine("[Cinematic] Route '" + routeId + "' not found or empty — skipping.");
            if (onComplete != null) onComplete.run();
            return false;
        }
        return playRouteInstance(routeId, route, players, onComplete);
    }

    /**
     * Plays a {@link CameraRoute} object directly (not necessarily saved), tracked
     * under {@code trackingKey} so {@link #stopAll()}, {@link #stopRoute},
     * {@link #onPlayerQuit} and the watchdog all apply — fixing the previous
     * "stuck in spectator" bug where previews ran on an untracked controller.
     */
    public boolean playRouteInstance(String trackingKey, CameraRoute route,
                                     Collection<Player> players, Runnable onComplete) {
        return playRouteInstance(trackingKey, route, players, true, onComplete);
    }

    /** As above; {@code hidePlayers=false} keeps participants visible to each other (e.g. a team spotlight). */
    public boolean playRouteInstance(String trackingKey, CameraRoute route,
                                     Collection<Player> players, boolean hidePlayers, Runnable onComplete) {
        if (route == null || route.isEmpty()) {
            if (onComplete != null) onComplete.run();
            return false;
        }

        stopRoute(trackingKey); // stop any existing playback under this key

        List<Player> online = players.stream().filter(Player::isOnline).toList();
        if (online.isEmpty()) {
            if (onComplete != null) onComplete.run();
            return false;
        }

        CameraController controller = new CameraController(plugin, route, online, () -> {
            active.remove(trackingKey);
            online.forEach(p -> playerInCinematic.remove(p.getUniqueId()));
            if (onComplete != null) onComplete.run();
        }).hidePlayers(hidePlayers);

        active.put(trackingKey, controller);
        online.forEach(p -> playerInCinematic.put(p.getUniqueId(), controller));

        controller.start();
        LOG.info("[Cinematic] Playing route '" + trackingKey + "' for " + online.size() + " player(s).");
        return true;
    }

    /** Previews a route object for a single viewer — fully tracked and watchdog-guarded. */
    public boolean previewRoute(CameraRoute route, Player viewer, Runnable onComplete) {
        return playRouteInstance("__preview__:" + viewer.getUniqueId(), route, List.of(viewer), onComplete);
    }

    /** Convenience overload: plays for all online players. */
    public boolean playRouteForAll(String routeId, Runnable onComplete) {
        return playRoute(routeId, new ArrayList<>(plugin.getServer().getOnlinePlayers()), onComplete);
    }

    /** Stops playback of a specific route and restores affected players. */
    public void stopRoute(String routeId) {
        CameraController c = active.remove(routeId);
        if (c != null) c.cancel();
    }

    /** Stops ALL active cinematics. */
    public void stopAll() {
        new ArrayList<>(active.values()).forEach(CameraController::cancel);
        active.clear();
        playerInCinematic.clear();
    }

    /** @return true if the player is currently in any cinematic. */
    public boolean isInCinematic(UUID uuid) {
        return playerInCinematic.containsKey(uuid);
    }

    /** Removes a player from their active cinematic (e.g. on disconnect). */
    public void onPlayerQuit(UUID uuid) {
        CameraController c = playerInCinematic.remove(uuid);
        if (c != null) c.removePlayer(uuid);
    }

    /**
     * Plays the {@code arena-{gameId}} flyover for the given players. If no
     * route has been recorded yet and {@code center} is non-null, a simple
     * circular orbit around {@code center} is generated and saved first —
     * so every arena gets a flyover automatically, with no admin recording
     * step required. An admin can still record a nicer one later via
     * {@code /kmccamera}; that recording simply replaces the auto-generated
     * one the next time it's saved.
     *
     * @return true if a flyover (recorded or auto-generated) actually played
     */
    public boolean playOrAutoGenerateArenaFlyover(String gameId, Collection<Player> players,
                                                   Location center, double radius, double height,
                                                   Runnable onComplete) {
        String routeId = "arena-" + gameId;
        // Orbits generated by an older version were a coarse hexagon; rebuild those with the smooth one.
        CameraRoute existing = routes.get(routeId);
        boolean oldAutoOrbit = existing != null && ORBIT_DESCRIPTION.equals(existing.getDescription())
                && existing.size() != ORBIT_POINTS + 1;
        if ((existing == null || oldAutoOrbit) && center != null && center.getWorld() != null) {
            CameraRoute generated = buildOrbitRoute(routeId, center, radius, height);
            if (!generated.isEmpty()) {
                routes.put(routeId, generated);
                save();
                LOG.info("[Cinematic] Auto-generated orbit flyover '" + routeId + "' ("
                        + generated.size() + " waypoints, radius " + radius + ").");
            }
        }
        return playRoute(routeId, players, onComplete);
    }

    /**
     * Builds a closed circular camera orbit around {@code center}, looking
     * inward the whole way around. 6 evenly-spaced waypoints, ~1.75s per
     * segment (~10.5s total loop — kept short since it's one of several
     * stages before a match can actually start). {@code height} (in blocks
     * above {@code center}) is used verbatim when &gt; 0; otherwise it scales
     * with {@code radius} so wider arenas get a higher vantage point.
     */
    private CameraRoute buildOrbitRoute(String id, Location center, double radius, double height) {
        CameraRoute route = new CameraRoute(id, ORBIT_DESCRIPTION);
        World world = center.getWorld();
        if (world == null) return route;

        int    points          = ORBIT_POINTS;
        int    ticksPerSegment = 18; // ~0.9s per segment — 12 segments is a ~10.8s loop
        double safeRadius      = Math.max(6.0, radius);
        double heightOffset    = height > 0 ? height : Math.max(6.0, safeRadius * 0.6);

        for (int i = 0; i <= points; i++) { // i == points closes the loop back to i == 0
            double angle = (2 * Math.PI * i) / points;
            double x = center.getX() + safeRadius * Math.cos(angle);
            double z = center.getZ() + safeRadius * Math.sin(angle);
            double y = center.getY() + heightOffset;

            Location point = new Location(world, x, y, z);
            Vector toCenter = center.toVector().subtract(point.toVector());
            if (toCenter.lengthSquared() > 0.0001) point.setDirection(toCenter);

            String title = i == 0 ? "§6§l" + prettify(gameIdFromRouteId(id)) : "";
            route.addWaypoint(new CameraWaypoint(point, ticksPerSegment, InterpolationType.SMOOTH,
                    title, i == 0 ? "§7De arena..." : "", ""));
        }
        return route;
    }

    private static final String ORBIT_DESCRIPTION = "Auto-generated arena orbit";
    private static final int    ORBIT_POINTS      = 12;

    private static String gameIdFromRouteId(String routeId) {
        return routeId.startsWith("arena-") ? routeId.substring("arena-".length()) : routeId;
    }

    private static String prettify(String snakeCase) {
        StringBuilder sb = new StringBuilder();
        boolean cap = true;
        for (char c : snakeCase.toCharArray()) {
            if (c == '_') { sb.append(' '); cap = true; }
            else { sb.append(cap ? Character.toUpperCase(c) : c); cap = false; }
        }
        return sb.toString();
    }

    /**
     * Returns the route ID associated with the given phase name.
     * This is just the identity mapping — callers pass route IDs directly.
     * Helper kept for documentation clarity.
     */
    public static String routeForPhase(String phase) { return phase; }
}
