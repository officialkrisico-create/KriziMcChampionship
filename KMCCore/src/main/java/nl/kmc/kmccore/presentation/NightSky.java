package nl.kmc.kmccore.presentation;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Night for whoever is watching a ceremony: only the sky the players see changes, the time of the world stays as it is. */
public final class NightSky {

    private static final long NIGHT = 18000;
    private static final int FALL = 100;

    private final Set<UUID> dark = new HashSet<>();
    private BukkitTask task;

    private NightSky() { }

    /** The sun goes down in five seconds; somebody who comes in later finds it dark. */
    public static NightSky fall(KMCCore plugin, World world) {
        NightSky n = new NightSky();
        long from = world.getPlayers().stream().findFirst().map(Player::getPlayerTime).orElse(world.getTime()) % 24000,          // it may be evening for them already
                 way = Math.floorMod(NIGHT - from, 24000L);
        int[] t = {0};
        n.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            t[0]++;
            if (t[0] > FALL && t[0] % 20 != 0) return;
            double part = Math.min(1, t[0] / (double) FALL);
            for (Player p : world.getPlayers()) if (t[0] <= FALL || !n.dark.contains(p.getUniqueId())) {
                p.setPlayerTime((from + Math.round(way * part)) % 24000, false);
                n.dark.add(p.getUniqueId());
            }
        }, 1, 1);
        return n;
    }

    public void day() {
        task.cancel();
        for (UUID u : dark) { Player p = Bukkit.getPlayer(u); if (p != null) p.resetPlayerTime(); }
        dark.clear();
    }
}
