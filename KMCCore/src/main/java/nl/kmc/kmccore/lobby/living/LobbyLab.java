package nl.kmc.kmccore.lobby.living;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.managers.AutomationManager;
import nl.kmc.kmccore.presentation.CeremonyCameras;
import nl.kmc.kmccore.presentation.camera.CameraRoute;
import nl.kmc.kmccore.presentation.camera.CameraWaypoint;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.*;

/** {@code /kmctest lobby}: a complete lobby on the KMC island to try things in, without touching the real one. */
public final class LobbyLab {

    public static final List<String> WORDS = List.of("rebuild", "stage", "cameras", "opening", "lights", "blocks", "leave");

    private final KMCCore plugin;
    private long empty;

    public LobbyLab(KMCCore plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::watch, 100, 20);
    }

    /** Nobody falls off the world, and a test lobby that everybody left gives the real lobby back. */
    private void watch() {
        var island = plugin.getIsland();
        if (island.world() == null || !island.isLobby() || plugin.getAutomationManager().isCeremonyActive()) { empty = 0; return; }
        for (Player p : island.world().getPlayers()) if (p.getLocation().getY() < 45) { p.setFallDistance(0); p.teleport(plugin.getArenaManager().getLobby()); }
        boolean quiet = plugin.getAutomationManager().getState() == AutomationManager.State.IDLE && plugin.getArenaManager().hasOwnLobby();
        empty = quiet && island.world().getPlayers().isEmpty() ? empty + 1 : 0;
        if (empty >= 60) { plugin.getLivingLobby().preview(-1); island.release(); plugin.getLogger().info("[Lobby] the test lobby is empty: the real lobby is back"); }
    }

    public void command(Player p, String[] args) {
        String what = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        var island = plugin.getIsland();
        switch (what) {
            case "", "rebuild" -> open(p, what.equals("rebuild"), () -> {
                p.sendMessage("§a✔ §7Dit is de testlobby. Je echte lobby is niet veranderd.");
                p.sendMessage("§e/kmctest lobby stage <n> §7— zo ziet hij eruit na game n (0 = begin, off = echt)");
                p.sendMessage("§e/kmctest lobby cameras §7— alle camerastandpunten vliegen en nakijken");
                p.sendMessage("§e/kmctest lobby opening §7— de opening met de vliegtuigcrash spelen");
                p.sendMessage("§e/kmctest lobby lights§7, §eblocks §7— noorderlicht, zwevende blokken · §e/kmctest lobby leave §7— terug");
            });
            case "stage" -> {
                int n;
                try { n = args.length > 1 && args[1].equalsIgnoreCase("off") ? -1 : Math.max(0, Integer.parseInt(args.length > 1 ? args[1] : "0")); }
                catch (NumberFormatException e) { p.sendMessage("§cGebruik: /kmctest lobby stage <aantal games|off>"); return; }
                open(p, false, () -> {
                    plugin.getLivingLobby().preview(n);
                    p.sendMessage(n < 0 ? "§a✔ §7De lobby laat de echte stand weer zien." : "§a✔ §7Zo ziet de lobby eruit na " + n + " games, met verzonnen punten.");
                });
            }
            case "lights", "blocks" -> {
                if (plugin.getLivingLobby().world() == null) { p.sendMessage("§cDaar is geen levende lobby. Begin met §f/kmctest lobby§c."); return; }
                if (what.equals("lights")) plugin.getLivingLobby().showAurora(); else plugin.getLivingLobby().showDrift();
                p.sendMessage("§a✔ §7Komt eraan, een minuut lang.");
            }
            case "cameras" -> cameras(p);
            case "opening" -> {
                if (plugin.getAutomationManager().getState() != AutomationManager.State.IDLE || plugin.getAutomationManager().isCeremonyActive()) { p.sendMessage("§cDat kan niet terwijl het toernooi loopt."); return; }
                p.sendMessage("§a✔ §7De opening begint voor iedereen op de server. Overslaan: §f/kmcauto skip");
                plugin.getAutomationManager().demoPlayableOpening();
            }
            case "leave" -> {
                if (!island.isLobby()) { p.sendMessage("§7De testlobby staat niet aan."); return; }
                if (!plugin.getArenaManager().hasOwnLobby()) { p.sendMessage("§cEr is nog geen echte lobby: zet hem met /kmclobby set (buiten het eiland)."); return; }
                plugin.getLivingLobby().preview(-1);
                List<Player> here = island.world().getPlayers();
                island.release();
                for (Player o : here) o.teleport(plugin.getArenaManager().getLobby());
                p.sendMessage("§a✔ §7Je echte lobby is weer de lobby.");
            }
            default -> p.sendMessage("§cGebruik: /kmctest lobby [" + String.join("|", WORDS) + "]");
        }
    }

    private void open(Player p, boolean again, Runnable then) {
        var island = plugin.getIsland();
        var auto = plugin.getAutomationManager();
        if (!island.isLobby() && (auto.getState() != AutomationManager.State.IDLE || auto.isCeremonyActive())) { p.sendMessage("§cDat kan niet terwijl het toernooi loopt: de lobby zou verhuizen."); return; }
        if (again && island.isLobby()) { p.sendMessage("§7Eerst even terug: §f/kmctest lobby leave§7, daarna §f/kmctest lobby rebuild§7."); return; }
        if (island.world() == null || again) p.sendMessage("§6[KMC] §7Het eiland wordt klaargezet...");
        island.prepare(again, () -> {
            if (!p.isOnline()) return;
            boolean fresh = !island.isLobby();
            island.lend();
            if (fresh || p.getWorld() != island.world()) p.teleport(plugin.getArenaManager().getLobby());
            then.run();
        });
    }

    // ── The cameras ───────────────────────────────────────────────────────────

    /** Every flight that looks at the stage of the lobby that is in use now. */
    public Map<String, CameraRoute> routes() {
        Map<String, CameraRoute> out = new LinkedHashMap<>();
        var f = plugin.getCeremonyFireworks();
        Location stage = f.stage(), sky = f.middle();
        if (stage == null) return out;
        out.put("opening", CeremonyCameras.opening(stage, 160));
        if (sky != null) out.put("startshow", CeremonyCameras.show(sky));
        out.put("teamtorens", CeremonyCameras.towers(stage, 160));
        out.put("top 10", CeremonyCameras.players(stage, 120, 90));
        out.put("kampioenen", CeremonyCameras.champions(stage, 200));
        out.put("aftiteling", CeremonyCameras.credits(stage, 160));
        out.put("afscheid", CeremonyCameras.farewell(stage, 160));
        for (CameraRoute r : plugin.getCinematicManager().getAllRoutes())
            if (!r.isEmpty() && !r.getId().startsWith("arena-") && r.getWaypoints().get(0).toLocation().getWorld() == stage.getWorld()) out.put("opgenomen: " + r.getId(), r);
        return out;
    }

    /** What stands between a camera and the stage, per flight. An empty list means a free view. */
    public Map<String, List<String>> check() {
        Map<String, List<String>> out = new LinkedHashMap<>();
        Location stage = plugin.getCeremonyFireworks().stage();
        Map<String, double[]> living = plugin.getLivingLobby().boxes();
        routes().forEach((name, route) -> {
            Set<String> bad = new LinkedHashSet<>();
            List<CameraWaypoint> at = route.getWaypoints();
            for (int i = 0; i < at.size(); i++) {
                Location a = at.get(i).toLocation(), b = at.get(Math.min(i + 1, at.size() - 1)).toLocation();
                for (int k = 0; k < (i + 1 < at.size() ? 4 : 1); k++) look(between(a, b, k / 4.0), stage, living, "punt " + (i + 1), bad);
            }
            out.put(name, new ArrayList<>(bad));
        });
        return out;
    }

    private static Location between(Location a, Location b, double t) {
        Location l = a.clone().add(b.clone().subtract(a).toVector().multiply(t));
        l.setDirection(a.getDirection().multiply(1 - t).add(b.getDirection().multiply(t)));
        return l;
    }

    private static void look(Location eye, Location stage, Map<String, double[]> living, String where, Set<String> bad) {
        World w = eye.getWorld();
        if (w == null || w != stage.getWorld()) return;
        if (!w.isChunkLoaded(eye.getBlockX() >> 4, eye.getBlockZ() >> 4)) w.getChunkAt(eye);
        if (!eye.getBlock().isPassable()) { bad.add(where + ": de camera zit in een blok (" + eye.getBlock().getType().name().toLowerCase(Locale.ROOT) + ", " + spot(eye) + ")"); return; }
        double far = Math.hypot(eye.getX() - stage.getX(), eye.getZ() - stage.getZ()) - 7;                 // up to the front of the stage
        if (far < 2) return;
        Vector way = eye.getDirection();
        var hit = w.rayTraceBlocks(eye, way, far, FluidCollisionMode.NEVER, true);
        if (hit != null && hit.getHitBlock() != null) bad.add(where + ": " + hit.getHitBlock().getType().name().toLowerCase(Locale.ROOT) + " op " + spot(hit.getHitBlock().getLocation()) + " staat in beeld");
        living.forEach((name, b) -> {
            var box = new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]);
            if (box.contains(eye.toVector())) bad.add(where + ": de camera zit in " + name);
            else if (box.rayTrace(eye.toVector(), way, far) != null) bad.add(where + ": " + name + " staat in beeld");
        });
    }

    private static String spot(Location l) { return l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ(); }

    private void cameras(Player p) {
        Map<String, CameraRoute> routes = routes();
        if (routes.isEmpty()) { p.sendMessage("§cEr is geen podium, host of lobby. Probeer §f/kmctest lobby§c."); return; }
        if (plugin.getCinematicManager().isInCinematic(p.getUniqueId())) return;
        Map<String, List<String>> found = check();
        int wrong = 0;
        p.sendMessage("§6[KMC] §7" + routes.size() + " cameravluchten nagekeken in " + (plugin.getIsland().isLobby() ? "de testlobby" : "je echte lobby") + ":");
        for (var e : found.entrySet()) {
            p.sendMessage((e.getValue().isEmpty() ? "§a✔ §f" : "§e⚠ §f") + e.getKey());
            for (String s : e.getValue()) { p.sendMessage("§7   " + s); wrong++; }
        }
        p.sendMessage(wrong == 0 ? "§aNiets staat in de weg." : "§e" + wrong + " keer staat er iets in de weg. §7Kijk mee tijdens de vlucht.");
        play(p, new ArrayDeque<>(routes.entrySet()));
    }

    private void play(Player p, Deque<Map.Entry<String, CameraRoute>> left) {
        var e = left.poll();
        if (!plugin.isEnabled()) return;
        if (e == null || !p.isOnline()) { if (p.isOnline()) p.sendMessage("§a✔ §7Dat waren alle camera's."); return; }
        p.sendTitle("", "§e" + e.getKey(), 5, 40, 10);
        plugin.getCinematicManager().playRouteInstance("lobby-check:" + p.getUniqueId(), e.getValue(), List.of(p), () -> { if (plugin.isEnabled()) Bukkit.getScheduler().runTaskLater(plugin, () -> play(p, left), 5); });
    }
}
