package nl.kmc.quake.commands;

import nl.kmc.quake.QuakeCraftPlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.World;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

/**
 * /quakecraft (alias /qc) — setup + control.
 */
public class QuakeCommand implements CommandExecutor, TabCompleter {

    private final QuakeCraftPlugin plugin;

    public QuakeCommand(QuakeCraftPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("quake.admin")) {
            sender.sendMessage(ChatColor.RED + "Geen toestemming.");
            return true;
        }
        if (args.length == 0) { usage(sender); return true; }

        switch (args[0].toLowerCase()) {
            case "start" -> {
                if (plugin.getGameManagerV2() != null) {
                    if (!plugin.getGameManagerV2().start())
                        plugin.getGameManagerV2().reportArenaIssues(sender);
                    else sender.sendMessage(ChatColor.GREEN + "Game gestart!");
                } else {
                    sender.sendMessage(ChatColor.RED + "V2 niet beschikbaar.");
                }
            }
            case "event" -> {
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Gebruik: /qc event <" + String.join("|", nl.kmc.quake.managers.QuakeCraftGameManagerV2.events()) + ">"); return true; }
                if (plugin.getGameManagerV2() != null) sender.sendMessage(plugin.getGameManagerV2().forceEvent(args[1]));
            }
            case "stop" -> {
                if (plugin.getGameManagerV2() != null) plugin.getGameManagerV2().end();
                sender.sendMessage(ChatColor.RED + "Game gestopt.");
            }
            case "setworld" -> {
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Gebruik: /qc setworld <world>"); return true; }
                World w = Bukkit.getWorld(args[1]);
                if (w == null) { sender.sendMessage(ChatColor.RED + "World '" + args[1] + "' niet gevonden."); return true; }
                plugin.getArenaManager().setArenaWorld(w);
                sender.sendMessage(ChatColor.GREEN + "Arena world ingesteld op " + w.getName());
            }
            case "setspawn" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                plugin.getArenaManager().addSpawn(p.getLocation());
                int count = plugin.getArenaManager().getSpawns().size();
                sender.sendMessage(ChatColor.GREEN + "Spawn #" + count + " toegevoegd.");
            }
            case "clearspawns" -> {
                plugin.getArenaManager().clearSpawns();
                sender.sendMessage(ChatColor.GREEN + "Alle spawns gewist.");
            }
            case "setpowerup" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Gebruik: /qc setpowerup <naam>"); return true; }
                plugin.getArenaManager().addPowerupLocation(args[1], p.getLocation());
                sender.sendMessage(ChatColor.GREEN + "Powerup locatie '" + args[1] + "' ingesteld.");
            }
            case "removepowerup" -> {
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Gebruik: /qc removepowerup <naam>"); return true; }
                plugin.getArenaManager().removePowerupLocation(args[1]);
                sender.sendMessage(ChatColor.GREEN + "Powerup locatie '" + args[1] + "' verwijderd.");
            }
            case "clearpowerups" -> {
                plugin.getArenaManager().clearPowerupLocations();
                sender.sendMessage(ChatColor.GREEN + "Alle powerup locaties gewist.");
            }
            case "editjumppad" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Gebruik: /qc editjumppad <hoogte|laag|middel|hoog|mega> [forward]  (sta op of naast de pad)"); return true; }
                var pad = plugin.getArenaManager().nearestJumpPad(p.getLocation());
                if (pad == null) { sender.sendMessage(ChatColor.RED + "Geen jump pad binnen 2 blokken. Sta op de pad."); return true; }
                Double h = jumpHeight(args[1]);
                if (h == null) { sender.sendMessage(ChatColor.RED + "Hoogte moet een getal zijn of een van: " + String.join(", ", jumpPresets().keySet())); return true; }
                Double fwd = null;
                if (args.length >= 3) {
                    try { fwd = Double.parseDouble(args[2]); }
                    catch (NumberFormatException e) { sender.sendMessage(ChatColor.RED + "Forward moet een getal zijn."); return true; }
                }
                plugin.getArenaManager().updateJumpPad(pad, h, fwd);
                sender.sendMessage(ChatColor.GREEN + "Jump pad aangepast: ±" + h + " blokken hoog.");
            }
            case "jumppadpresets" -> {
                sender.sendMessage(ChatColor.GOLD + "Hoogtes voor /qc setjumppad en /qc editjumppad:");
                jumpPresets().forEach((k, v) -> sender.sendMessage(ChatColor.YELLOW + " " + k + ChatColor.GRAY + " = " + v + " blokken"));
            }
            case "setjumppad" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                double defHeight  = plugin.getConfig().getDouble("jump-pad.default-height", 4.0);
                double defForward = plugin.getConfig().getDouble("jump-pad.forward", 0.4);
                double height = defHeight, forward = defForward;
                if (args.length >= 2) {
                    Double h = jumpHeight(args[1]);
                    if (h == null) { sender.sendMessage(ChatColor.RED + "Hoogte moet een getal zijn of een van: " + String.join(", ", jumpPresets().keySet())); return true; }
                    height = h;
                }
                if (args.length >= 3) {
                    try { forward = Double.parseDouble(args[2]); }
                    catch (NumberFormatException e) { sender.sendMessage(ChatColor.RED + "Forward moet een getal zijn."); return true; }
                }
                plugin.getArenaManager().addJumpPad(p.getLocation(), height, forward);
                int count = plugin.getArenaManager().getJumpPads().size();
                sender.sendMessage(ChatColor.GREEN + "Jump pad geplaatst (±" + height + " blokken hoog, forward "
                        + forward + "). Totaal: " + count);
            }
            case "removejumppad" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                boolean ok = plugin.getArenaManager().removeNearestJumpPad(p.getLocation());
                sender.sendMessage(ok ? ChatColor.GREEN + "Dichtstbijzijnde jump pad verwijderd."
                        : ChatColor.RED + "Geen jump pad in de buurt.");
            }
            case "clearjumppads" -> {
                plugin.getArenaManager().clearJumpPads();
                sender.sendMessage(ChatColor.GREEN + "Alle jump pads gewist.");
            }
            case "listjumppads" -> {
                var pads = plugin.getArenaManager().getJumpPads();
                if (pads.isEmpty()) sender.sendMessage(ChatColor.GRAY + "Geen jump pads.");
                else {
                    sender.sendMessage(ChatColor.GOLD + "=== Jump pads (" + pads.size() + ") ===");
                    for (var pad : pads) {
                        var loc = pad.getLocation();
                        sender.sendMessage(ChatColor.YELLOW + "• " + ChatColor.GRAY
                                + loc.getBlockX() + "," + loc.getBlockY() + "," + loc.getBlockZ()
                                + ChatColor.DARK_GRAY + "  (±" + pad.getTargetHeight() + " blokken, forward "
                                + pad.getForward() + ")");
                    }
                }
            }
            case "listpowerups" -> {
                var locs = plugin.getArenaManager().getPowerupLocations();
                if (locs.isEmpty()) sender.sendMessage(ChatColor.GRAY + "Geen powerup locaties.");
                else {
                    sender.sendMessage(ChatColor.GOLD + "=== Powerup locaties (" + locs.size() + ") ===");
                    for (var e : locs.entrySet()) {
                        var loc = e.getValue();
                        sender.sendMessage(ChatColor.YELLOW + e.getKey() + ChatColor.GRAY
                                + " bij " + loc.getBlockX() + "," + loc.getBlockY() + "," + loc.getBlockZ());
                    }
                }
            }
            case "status" -> {
                sender.sendMessage(ChatColor.GOLD + "=== QuakeCraft Status ===");
                sender.sendMessage(ChatColor.YELLOW + "State: " + (plugin.getGameManagerV2() != null ? plugin.getGameManagerV2().getState().toString() : "IDLE"));
                for (String line : plugin.getArenaManager().getReadinessReport().split("\n")) {
                    sender.sendMessage(ChatColor.translateAlternateColorCodes('&', "&7" + line));
                }
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.getArenaManager().load();
                sender.sendMessage(ChatColor.GREEN + "Config herladen.");
            }
            case "give" -> {
                if (!(sender instanceof org.bukkit.entity.Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Gebruik: /qc give <powerup> [uses]"); return true; }
                String name = args[1].toLowerCase();
                org.bukkit.inventory.ItemStack item;
                if (name.equals("railgun")) {
                    item = nl.kmc.quake.util.WeaponFactory.buildRailgun(plugin);
                } else {
                    nl.kmc.quake.models.PowerupType type;
                    try { type = nl.kmc.quake.models.PowerupType.fromConfigKey(name); }
                    catch (Exception e) { type = null; }
                    if (type == null) {
                        sender.sendMessage(ChatColor.RED + "Onbekende powerup: " + name);
                        return true;
                    }
                    int uses = plugin.getConfig().getInt("powerups." + type.getConfigKey() + ".uses", 1);
                    if (args.length >= 3) { try { uses = Integer.parseInt(args[2]); } catch (NumberFormatException ignored) {} }
                    item = nl.kmc.quake.util.WeaponFactory.buildPowerup(plugin, type, uses);
                }
                p.getInventory().addItem(item);
                p.sendMessage(ChatColor.GREEN + "Gegeven: " + ChatColor.YELLOW + name
                        + ChatColor.GRAY + " (test je powerup!)");
            }
            default -> usage(sender);
        }
        return true;
    }

    /** The named jump heights from jump-pad.presets (name -> blocks). */
    private java.util.Map<String, Double> jumpPresets() {
        java.util.Map<String, Double> out = new java.util.LinkedHashMap<>();
        var sec = plugin.getConfig().getConfigurationSection("jump-pad.presets");
        if (sec != null) for (String k : sec.getKeys(false)) out.put(k.toLowerCase(), sec.getDouble(k));
        return out;
    }

    /** A number of blocks, or the name of a preset; null when it is neither. */
    private Double jumpHeight(String arg) {
        Double preset = jumpPresets().get(arg.toLowerCase());
        if (preset != null) return preset;
        try { double d = Double.parseDouble(arg); return d > 0 ? d : null; }
        catch (NumberFormatException e) { return null; }
    }

    private void usage(CommandSender s) {
        s.sendMessage(ChatColor.RED + "Gebruik: /qc <start|stop|event|setworld|setspawn|clearspawns"
                + "|setpowerup|removepowerup|clearpowerups|listpowerups"
                + "|setjumppad|editjumppad|jumppadpresets|removejumppad|clearjumppads|listjumppads|status|reload>");
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        if (args.length == 1)
            return List.of("start","stop","event","setworld","setspawn","clearspawns",
                    "setpowerup","removepowerup","clearpowerups","listpowerups",
                    "setjumppad","editjumppad","jumppadpresets","removejumppad","clearjumppads","listjumppads",
                    "give","status","reload").stream()
                    .filter(o -> o.startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        if (args.length == 2 && args[0].equalsIgnoreCase("event"))
            return nl.kmc.quake.managers.QuakeCraftGameManagerV2.events().stream().filter(n -> n.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
        if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            List<String> names = new java.util.ArrayList<>();
            names.add("railgun");
            for (var t : nl.kmc.quake.models.PowerupType.values()) names.add(t.getConfigKey());
            return names.stream().filter(n -> n.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("setjumppad") || args[0].equalsIgnoreCase("editjumppad")))
            return jumpPresets().keySet().stream().filter(n -> n.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
        if (args.length == 2 && args[0].equalsIgnoreCase("setworld"))
            return Bukkit.getWorlds().stream().map(World::getName)
                    .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        if (args.length == 2 && args[0].equalsIgnoreCase("removepowerup"))
            return plugin.getArenaManager().getPowerupLocations().keySet().stream()
                    .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        return List.of();
    }
}
