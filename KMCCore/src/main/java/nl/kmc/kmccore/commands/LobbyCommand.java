package nl.kmc.kmccore.commands;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

/**
 * /kmclobby <set|tp|tpall>
 *
 * <p>Set the global lobby with {@code set}, teleport yourself with {@code tp},
 * or send everyone to the lobby with {@code tpall}. All lobby teleports
 * put players in ADVENTURE mode so they can't break blocks.
 */
public class LobbyCommand implements CommandExecutor {

    private final KMCCore plugin;

    public LobbyCommand(KMCCore plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            // /kmclobby alone = teleport yourself
            if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
            teleportToLobby(p);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "set" -> {
                if (!sender.hasPermission("kmc.lobby.admin")) {
                    sender.sendMessage(MessageUtil.get("no-permission"));
                    return true;
                }
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                if (p.getWorld() == plugin.getIsland().world()) { plugin.getIsland().refuses(sender); return true; }
                plugin.getArenaManager().setLobby(p.getLocation());
                sender.sendMessage(MessageUtil.color("&a✔ Lobby ingesteld op jouw locatie."));
            }
            case "tp" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                teleportToLobby(p);
            }
            case "tpall" -> {
                if (!sender.hasPermission("kmc.lobby.admin")) {
                    sender.sendMessage(MessageUtil.get("no-permission"));
                    return true;
                }
                plugin.getArenaManager().teleportAllToLobby();
                sender.sendMessage(MessageUtil.color("&a✔ Iedereen is naar de lobby getp't."));
            }
            case "camp", "monument", "clock", "poster", "spots", "clear" -> {
                if (!sender.hasPermission("kmc.lobby.admin")) { sender.sendMessage(MessageUtil.get("no-permission")); return true; }
                living(sender, args);
            }
            default -> sender.sendMessage(MessageUtil.color("&cGebruik: /kmclobby <set|tp|tpall|camp|monument|clock|poster|spots|clear>"));
        }
        return true;
    }

    /** The places of the living lobby: camps, monuments and the clock. Each one looks the way the admin looks. */
    private void living(CommandSender sender, String[] args) {
        var lobby = plugin.getLivingLobby();
        var s = lobby.spots();
        String what = args[0].toLowerCase();
        switch (what) {
            case "spots" -> {
                sender.sendMessage(MessageUtil.color("&6Levende lobby: &f" + s.camps.size() + " &7kampen, &f" + s.monuments.size() + " &7monumenten, klok: &f" + (s.clock == null ? "nee" : "ja") + "&7, filmposter: &f" + (s.poster == null ? "achter op het podium" : "ja")));
                sender.sendMessage(MessageUtil.color("&7Ga staan waar het moet komen en kijk naar het publiek: &e/kmclobby camp&7, &e/kmclobby monument&7, &e/kmclobby clock&7, &e/kmclobby poster&7. Wissen: &e/kmclobby clear <camp|monument|clock|poster|all>"));
                sender.sendMessage(MessageUtil.color("&7Nodig: een kamp is ongeveer 9 bij 9 blokken, een monument 4 bij 4, de klok 15 breed, de filmposter 6 breed en 8 hoog. Er verandert geen blok. Voorbeeld: &e/kmctest lobby"));
                return;
            }
            case "clear" -> {
                String of = args.length > 1 ? args[1].toLowerCase() : "";
                boolean all = of.equals("all");
                if (!all && !java.util.List.of("camp", "monument", "clock", "poster").contains(of)) { sender.sendMessage(MessageUtil.color("&cGebruik: /kmclobby clear <camp|monument|clock|poster|all>")); return; }
                if (all || of.equals("camp")) s.camps.clear();
                if (all || of.equals("monument")) s.monuments.clear();
                if (all || of.equals("clock")) s.clock = null;
                if (all || of.equals("poster")) s.poster = null;
                sender.sendMessage(MessageUtil.color("&a✔ Gewist."));
            }
            default -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return; }
                if (p.getWorld() == plugin.getIsland().world()) { plugin.getIsland().refuses(sender); return; }
                var at = p.getLocation().getBlock().getLocation().add(0.5, p.getLocation().getY() - p.getLocation().getBlockY(), 0.5);
                at.setYaw(Math.round(p.getLocation().getYaw() / 15f) * 15f);
                if (s.any() != null && s.any().getWorld() != at.getWorld()) { sender.sendMessage(MessageUtil.color("&cDe andere onderdelen staan in een andere wereld. Wis ze eerst: &e/kmclobby clear all")); return; }
                switch (what) {
                    case "camp" -> { s.camps.add(at); sender.sendMessage(MessageUtil.color("&a✔ Kamp " + s.camps.size() + " &7(voor het " + s.camps.size() + "e team dat meedoet).")); }
                    case "monument" -> { s.monuments.add(at); sender.sendMessage(MessageUtil.color("&a✔ Monument " + s.monuments.size() + " &7(voor de " + s.monuments.size() + "e game van het toernooi).")); }
                    case "poster" -> { s.poster = at; sender.sendMessage(MessageUtil.color("&a✔ De filmposter van de volgende game komt hier.")); }
                    default -> { s.clock = at; sender.sendMessage(MessageUtil.color("&a✔ De klok staat hier.")); }
                }
            }
        }
        lobby.changed();
    }

    private void teleportToLobby(Player player) {
        if (plugin.getArenaManager().getLobby() == null) {
            player.sendMessage(MessageUtil.color("&cLobby is niet ingesteld. Een admin moet /kmclobby set gebruiken."));
            return;
        }
        player.teleport(plugin.getArenaManager().getLobby());
        player.setGameMode(GameMode.ADVENTURE);
        player.setHealth(20);
        player.setFoodLevel(20);
        player.getInventory().clear();
        player.sendMessage(MessageUtil.color("&aJe bent naar de lobby getp't."));
    }
}
