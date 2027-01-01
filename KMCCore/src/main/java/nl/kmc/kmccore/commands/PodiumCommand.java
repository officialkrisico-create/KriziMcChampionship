package nl.kmc.kmccore.commands;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;

/** {@code /kmcpodium set | remove | test | info}: the physical stage of the ceremonies. */
public final class PodiumCommand implements CommandExecutor, TabCompleter {

    private final KMCCore plugin;

    public PodiumCommand(KMCCore plugin) { this.plugin = plugin; }

    private static void msg(CommandSender s, String text) { s.sendMessage(MessageUtil.color(text)); }

    /** The two corners each admin has marked for /kmcpodium use. */
    private final java.util.Map<java.util.UUID, org.bukkit.Location[]> corners = new java.util.HashMap<>();

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("kmc.admin") && !sender.hasPermission("kmc.tournament.admin")) {
            msg(sender, "&cGeen toestemming.");
            return true;
        }
        var pm = plugin.getPodium();
        String sub = args.length == 0 ? "info" : args[0].toLowerCase();
        if (java.util.List.of("set", "use", "remove").contains(sub) && plugin.getIsland().refuses(sender)) return true;
        switch (sub) {
            case "set" -> {
                if (!(sender instanceof Player p)) { msg(sender, "&cAlleen spelers."); return true; }
                pm.set(p.getLocation());
                var top = pm.spot(1);
                if (top != null) p.teleport(top);          // the stage is built where you stood: step up onto it
                msg(sender, "&a[KMC] Stage gebouwd (29 breed, 9 diep, met een gouden, ijzeren en koperen plek). &7Hij kijkt naar waar jij keek (op 90 graden afgerond). "
                        + "De host staat links, de teams en winnaars staan erop, de rest kijkt mee via een camera. Test met &e/kmcpodium test&7.");
            }
            case "pos1", "pos2" -> {
                if (!(sender instanceof Player p)) { msg(sender, "&cAlleen spelers."); return true; }
                var l = p.getLocation().getBlock().getRelative(org.bukkit.block.BlockFace.DOWN).getLocation();   // the block you stand on
                corners.computeIfAbsent(p.getUniqueId(), k -> new org.bukkit.Location[2])[sub.equals("pos1") ? 0 : 1] = l;
                msg(sender, "&a[KMC] Hoek " + (sub.equals("pos1") ? "1" : "2") + " gezet op het blok waar je op staat (" + l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ()
                        + "). &7Zet beide hoeken op de bovenkant van je eigen podium en gebruik dan &e/kmcpodium use&7 terwijl je naar het publiek kijkt.");
            }
            case "use" -> {
                if (!(sender instanceof Player p)) { msg(sender, "&cAlleen spelers."); return true; }
                var c = corners.get(p.getUniqueId());
                if (c == null || c[0] == null || c[1] == null) { msg(sender, "&cZet eerst &e/kmcpodium pos1 &cen &e/kmcpodium pos2 &cop je eigen podium."); return true; }
                String err = pm.useRegion(c[0], c[1], p.getLocation().getYaw());
                if (err != null) { msg(sender, "&c" + err); return true; }
                var top = pm.spot(1);
                if (top != null) p.teleport(top);
                msg(sender, "&a[KMC] Je eigen podium is ingesteld (er is niets gebouwd en niets wordt ooit gesloopt). De host, de teams en de winnaars staan erop, het midden is plek 1, links plek 2 en rechts plek 3, kijkend in jouw kijkrichting. Test met &e/kmcpodium test&7.");
            }
            case "remove" -> msg(sender, pm.remove() ? "&a[KMC] Stage verwijderd." : "&7Er is geen stage.");
            case "test" -> {
                if (!(sender instanceof Player p)) { msg(sender, "&cAlleen spelers."); return true; }
                var spot = pm.spot(1);
                if (spot == null) { msg(sender, "&cEr is nog geen stage: &e/kmcpodium set"); return true; }
                p.teleport(spot);
                msg(sender, "&a[KMC] Je staat op de eerste plek.");
            }
            default -> {
                var c = pm.getCenter();
                msg(sender, "&6[KMC] Stage: " + (c == null ? "&7niet ingesteld"
                        : "&f" + c.getWorld().getName() + " " + c.getBlockX() + ", " + c.getBlockY() + ", " + c.getBlockZ()));
                msg(sender, "&7/kmcpodium set &8— bouwt een stage waar je staat.");
                msg(sender, "&7/kmcpodium pos1, pos2, use &8— gebruik je EIGEN podium (twee hoeken op de bovenkant, dan use terwijl je naar het publiek kijkt); er wordt niets gebouwd.");
                msg(sender, "&7/kmcpodium test | remove");
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        if (a.length != 1) return List.of();
        return List.of("set", "pos1", "pos2", "use", "remove", "test", "info").stream().filter(o -> o.startsWith(a[0].toLowerCase())).toList();
    }
}
