package nl.kmc.kmccore.util;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * The name of a player, also when he has never been on this server: online name, else the name KMC stored for him (a player put
 * in a team with {@code /kmcteam add} keeps the name that was typed), else the name the server knows. Only when nothing is known
 * {@link #orShort} falls back to the first 8 characters of the UUID.
 */
public final class PlayerNames {

    private PlayerNames() { }

    /** The name, or null when it is not known anywhere. */
    public static String of(UUID id) {
        if (id == null) return null;
        Player online = Bukkit.getPlayer(id);
        if (online != null) return online.getName();
        try {
            KMCCore core = KMCCore.getInstance();
            if (core != null && core.getPlayerDataManager() != null) {
                var pd = core.getPlayerDataManager().get(id);
                if (pd == null && core.getDatabaseManager() != null) pd = core.getDatabaseManager().loadPlayer(id);
                if (pd != null && pd.getName() != null && !pd.getName().isBlank() && !pd.getName().equals(id.toString())) return pd.getName();
            }
        } catch (Throwable ignored) { }
        return Bukkit.getOfflinePlayer(id).getName();
    }

    /** The name, else the first 8 characters of the UUID. */
    public static String orShort(UUID id) {
        String n = of(id);
        return n != null ? n : (id == null ? "?" : id.toString().substring(0, 8));
    }
}
