package nl.kmc.kmccore.style;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.music.KmcTune;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** What a team gets to see when it wins: everybody dances his own dance, and the logo appears in the sky. */
public final class WinMoments {

    private WinMoments() { }

    private static boolean on(KMCCore plugin, String what) { return plugin.getConfig().getBoolean("style." + what, true); }

    private static List<Player> online(KMCTeam team) {
        List<Player> out = new ArrayList<>();
        if (team != null) for (UUID id : team.getMembers()) { Player p = Bukkit.getPlayer(id); if (p != null) out.add(p); }
        return out;
    }

    /**
     * After a game, while the camera circles once around the best player ({@code WinnerFlyover}).
     * @return takes everything away again
     */
    public static Runnable game(KMCCore plugin, Player star, KMCTeam team, Location where, int ticks) {
        Location floor = where.clone();
        floor.setYaw(90);                                                       // where the camera is halfway
        DanceTeam dance = on(plugin, "win-dance") ? new DanceTeam(plugin, floor, star, online(team), team, ticks + 10, null) : null;
        LogoFirework logo = null;
        if (team != null && on(plugin, "logo-firework")) {
            long start = plugin.getServer().getCurrentTick();
            logo = new LogoFirework(plugin, () -> {                              // always behind the team, seen from the camera
                double a = Math.PI * 0.25 + Math.PI * 1.5 * Math.min(1, (plugin.getServer().getCurrentTick() - start) / (double) ticks);
                Location l = where.clone().add(-Math.cos(a) * 6, 3.9, -Math.sin(a) * 6);
                l.setYaw((float) Math.toDegrees(Math.atan2(-Math.cos(a), Math.sin(a))));
                l.setPitch(0);
                return l;
            }, team, plugin.getTeamLogos().of(team), 0.5, Math.max(20, ticks - 50));
        }
        LogoFirework sky = logo;
        return () -> { if (dance != null) dance.stop(); if (sky != null) sky.stop(); };
    }

    /** The champions on the podium: they dance themselves, and their logo hangs high above the stage. */
    public static void champions(KMCCore plugin, KMCTeam team) {
        if (on(plugin, "win-dance")) DanceTeam.live(plugin, online(team), 200);
        Location stage = plugin.getCeremonyFireworks().stage();
        if (stage != null && on(plugin, "logo-firework")) {
            double a = Math.toRadians(stage.getYaw());
            Location l = stage.clone().add(Math.sin(a) * 5, 13, -Math.cos(a) * 5);
            l.setPitch(0);
            new LogoFirework(plugin, () -> l, team, plugin.getTeamLogos().of(team), 1.3, 150);
        }
        KmcTune.play(plugin, KmcTune.Way.FULL, 60);
    }
}
