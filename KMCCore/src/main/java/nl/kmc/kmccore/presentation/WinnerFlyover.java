package nl.kmc.kmccore.presentation;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.presentation.camera.CameraRoute;
import nl.kmc.kmccore.presentation.camera.CameraWaypoint;
import nl.kmc.kmccore.presentation.camera.InterpolationType;
import nl.kmc.kmccore.scoring.PointsLedger;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * After every game the camera flies once around the best player of that game while confetti falls on them: a short moment for the winner
 * before the results. A cinematic route {@code winner-<gameId>} in the cinematic editor goes first; this is the fallback
 * ({@code winner-flyover.*} in config.yml). Skipped in a dry-run, and when nobody scored.
 */
public final class WinnerFlyover {

    private WinnerFlyover() { }

    /** Camera spots on a circle around a centre: x, y, z, yaw, pitch; the camera always looks at the centre. */
    public static double[][] orbit(double cx, double cy, double cz, double radius, double height, int points, double startAngle, double sweep) {
        double[][] out = new double[points][5];
        for (int i = 0; i < points; i++) {
            double a = startAngle + sweep * i / Math.max(1, points - 1);
            double x = cx + Math.cos(a) * radius, z = cz + Math.sin(a) * radius, y = cy + height;
            double dx = cx - x, dz = cz - z, dy = cy - y;
            out[i] = new double[]{x, y, z, Math.toDegrees(Math.atan2(-dx, dz)), Math.toDegrees(Math.atan2(-dy, Math.sqrt(dx * dx + dz * dz)))};
        }
        return out;
    }

    /** Plays the flyover for the player who earned most in the game that just ended; {@code done} runs when it is over (or at once if there is none). */
    public static void playForLastGame(KMCCore plugin, String gameName, Runnable done) {
        var cfg = plugin.getConfig();
        if (!cfg.getBoolean("winner-flyover.enabled", true) || nl.kmc.core.DryRun.active() || plugin.getCinematicManager() == null) { done.run(); return; }
        var ledger = plugin.getPointsLedger();
        var byPlayer = PointsLedger.byPlayer(ledger.forGame(ledger.lastGameSeq()));
        if (byPlayer.isEmpty()) { done.run(); return; }
        var it = byPlayer.entrySet().iterator();
        var top = it.next();
        int second = it.hasNext() ? it.next().getValue() : 0;
        Player star = Bukkit.getPlayer(top.getKey());
        if (star == null || !star.isOnline() || star.getWorld() == null) { done.run(); return; }

        int seconds = Math.max(3, cfg.getInt("winner-flyover.seconds", 6));
        double radius = Math.max(3, cfg.getDouble("winner-flyover.radius", 7));
        int intensity = Confetti.intensity(top.getValue(), second);
        Location centre = star.getLocation().add(0, 1.0, 0);
        double[][] spots = orbit(centre.getX(), centre.getY(), centre.getZ(), radius, 2.2, 6, Math.PI * 0.25, Math.PI * 1.5);
        CameraRoute route = new CameraRoute("winner-flyover", "generated");
        int each = Math.max(5, seconds * 20 / spots.length);
        for (int i = 0; i < spots.length; i++) {
            Location l = new Location(centre.getWorld(), spots[i][0], spots[i][1], spots[i][2], (float) spots[i][3], (float) spots[i][4]);
            route.addWaypoint(new CameraWaypoint(l, each, InterpolationType.SMOOTH,
                    i == 0 ? "§6§l🏆 " + star.getName() : "", i == 0 ? "§7" + gameName : "", ""));
        }
        UUID id = star.getUniqueId();
        var winnersTeam = plugin.getTeamManager().getTeamByPlayer(id);       // the tune of the winner's team plays right after the flyover
        Location where = star.getLocation();                                 // not where he is later: he watches it through the camera himself
        var shower = Confetti.shower(plugin, () -> where, intensity, seconds * 20 + 20);
        var party = nl.kmc.kmccore.style.WinMoments.game(plugin, star, winnersTeam, where, seconds * 20);
        boolean started = plugin.getCinematicManager().playRouteInstance("winner-flyover", route, new ArrayList<>(Bukkit.getOnlinePlayers()), false, () -> {
            shower.cancel();
            party.run();
            if (winnersTeam != null) { try { TeamJingles.playNow(plugin, winnersTeam); } catch (Throwable ignored) { } }
            done.run();
        });
        if (!started) { shower.cancel(); party.run(); done.run(); }
    }

    /** Players that take part in the flyover: everybody online. Exposed for tests of the route length. */
    static List<Integer> waypointDurations(int seconds, int points) {
        int each = Math.max(5, seconds * 20 / points);
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < points; i++) l.add(each);
        return l;
    }
}
