package nl.kmc.tgttos.commands;

import nl.kmc.tgttos.TGTTOSPlugin;
import nl.kmc.tgttos.managers.MapManager;
import nl.kmc.tgttos.models.Map;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

/**
 * /tgttos command — admin setup and game control.
 *
 * <p>Setup workflow for ONE map:
 * <pre>
 *   /tgttos createmap glass "Glass Bridge"
 *   /tgttos editmap glass world &lt;world&gt;
 *   /tgttos editmap glass addspawn         (× number of player slots)
 *   /tgttos editmap glass finishpos1
 *   /tgttos editmap glass finishpos2
 *   /tgttos editmap glass voidy 50
 *   /tgttos commit glass
 * </pre>
 *
 * <p>Repeat for each map you want in the rotation pool. The plugin
 * picks 3 random maps per game.
 */
public class TGTTOSCommand implements CommandExecutor, TabCompleter {

    private final TGTTOSPlugin plugin;

    public TGTTOSCommand(TGTTOSPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) { usage(sender); return true; }
        if (!sender.hasPermission("tgttos.admin")) {
            sender.sendMessage(ChatColor.RED + "Geen toestemming.");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "start" -> {
                var gm = plugin.getTGTTOSGameManagerV2();
                if (gm != null) {
                    if (gm.start()) sender.sendMessage(ChatColor.GREEN + "Game gestart!");
                    else gm.reportArenaIssues(sender);
                } else {
                    sender.sendMessage(ChatColor.RED + "V2 game manager not available.");
                }
            }
            case "stop" -> {
                var gm = plugin.getTGTTOSGameManagerV2();
                if (gm != null) gm.end();
                sender.sendMessage(ChatColor.RED + "Game gestopt.");
            }
            case "createmap" -> {
                if (args.length < 3) { sender.sendMessage(ChatColor.RED + "Gebruik: /tgttos createmap <id> <display name>"); return true; }
                String id = args[1];
                String displayName = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                var partial = plugin.getMapManager().getPartial(id);
                partial.displayName = displayName;
                sender.sendMessage(ChatColor.GREEN + "Map '" + id + "' aangemaakt. "
                        + "Vul nu world, spawns, finish, voidy in via /tgttos editmap.");
            }
            case "editmap" -> handleEditMap(sender, args);
            case "edit" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return true; }
                var editor = plugin.getMapEditor();
                if (args.length < 2 || args[1].equalsIgnoreCase("stop")) {
                    if (editor.isEditing(p)) editor.stop(p, ChatColor.GRAY + "Bewerken gestopt.");
                    else sender.sendMessage(ChatColor.RED + "Gebruik: /tgttos edit <id>  (maakt de map aan als die er nog niet is)");
                } else editor.start(p, args[1].toLowerCase().replace(' ', '_'));
            }
            case "commit" -> {
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Gebruik: /tgttos commit <id>"); return true; }
                String id = args[1];
                MapManager.PartialMap partial = plugin.getMapManager().getPartial(id);
                if (!partial.isComplete()) {
                    sender.sendMessage(ChatColor.RED + "Map niet compleet — mist: " + partial.missing());
                    return true;
                }
                plugin.getMapManager().commitPartial(id);
                sender.sendMessage(ChatColor.GREEN + "Map '" + id + "' opgeslagen!");
            }
            case "deletemap" -> {
                if (args.length < 2) { sender.sendMessage(ChatColor.RED + "Gebruik: /tgttos deletemap <id>"); return true; }
                plugin.getMapManager().deleteMap(args[1]);
                sender.sendMessage(ChatColor.GREEN + "Map '" + args[1] + "' verwijderd.");
            }
            case "listmaps" -> {
                var maps = plugin.getMapManager().getMaps();
                if (maps.isEmpty()) { sender.sendMessage(ChatColor.GRAY + "Geen maps."); return true; }
                sender.sendMessage(ChatColor.GOLD + "=== Maps (" + maps.size() + ") ===");
                for (Map m : maps.values()) {
                    sender.sendMessage(ChatColor.YELLOW + m.getId() + ChatColor.GRAY + " — "
                            + m.getDisplayName() + " &7@ " + m.getWorld().getName()
                            + " (" + m.getStartSpawns().size() + " spawns)");
                }
            }
            case "status" -> {
                sender.sendMessage(ChatColor.GOLD + "=== TGTTOS Status ===");
                var gm = plugin.getTGTTOSGameManagerV2();
                String state = gm != null ? gm.getState().toString() : "IDLE";
                sender.sendMessage(ChatColor.YELLOW + "State: " + state);
                sender.sendMessage(ChatColor.GRAY + plugin.getMapManager().getReadinessReport()
                        .replace("&c", ChatColor.RED.toString()));
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.getMapManager().load();
                sender.sendMessage(ChatColor.GREEN + "Config herladen.");
            }
            case "chaos" -> {
                var gm2 = plugin.getTGTTOSGameManagerV2();
                String what = args.length > 1 ? args[1].toLowerCase() : "";
                if (gm2 == null) sender.sendMessage("§cNiet beschikbaar.");
                else if (what.equals("fog") || what.equals("fog_of_war")) sender.sendMessage(gm2.forceFog());
                else sender.sendMessage("§cOnbekend event. Kies uit: fog");
            }
            default -> usage(sender);
        }
        return true;
    }

    /** /tgttos editmap <id> <world|addspawn|clearspawns|finishpos1|finishpos2|voidy|name|kit|obstacle|twists|variants> [val] */
    private void handleEditMap(CommandSender sender, String[] args) {
        if (args.length < 3) {
            sender.sendMessage(ChatColor.RED + "Gebruik: /tgttos editmap <id> <world|addspawn|clearspawns|addcheckpoint|clearcheckpoints|finishpos1|finishpos2|voidy|name|kit|obstacle|twists|variants> [val]");
            return;
        }
        String id = args[1];
        var partial = plugin.getMapManager().getPartial(id);

        // Seed from existing map if it already exists
        Map existing = plugin.getMapManager().getMap(id);
        if (existing != null) {
            if (partial.displayName == null) partial.displayName = existing.getDisplayName();
            if (partial.world == null)       partial.world       = existing.getWorld();
            if (partial.startSpawns.isEmpty()) partial.startSpawns.addAll(existing.getStartSpawns());
            if (partial.checkpoints.isEmpty()) partial.checkpoints.addAll(existing.getCheckpoints());
            if (partial.finishPos1 == null)  partial.finishPos1  = existing.getFinishPos1();
            if (partial.finishPos2 == null)  partial.finishPos2  = existing.getFinishPos2();
            if (partial.voidY == null && existing.hasVoidFloor()) partial.voidY = existing.getVoidYLevel();
        }

        String field = args[2].toLowerCase();
        switch (field) {
            case "world" -> {
                if (args.length < 4) { sender.sendMessage(ChatColor.RED + "Gebruik: /tgttos editmap " + id + " world <name>"); return; }
                World w = Bukkit.getWorld(args[3]);
                if (w == null) { sender.sendMessage(ChatColor.RED + "World '" + args[3] + "' niet gevonden."); return; }
                partial.world = w;
                sender.sendMessage(ChatColor.GREEN + "World ingesteld op " + w.getName());
            }
            case "addspawn" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return; }
                partial.startSpawns.add(p.getLocation());
                sender.sendMessage(ChatColor.GREEN + "Start spawn #" + partial.startSpawns.size() + " toegevoegd.");
            }
            case "clearspawns" -> {
                partial.startSpawns.clear();
                sender.sendMessage(ChatColor.GREEN + "Start spawns gewist.");
            }
            case "addcheckpoint" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return; }
                partial.checkpoints.add(p.getLocation());
                sender.sendMessage(ChatColor.GREEN + "Checkpoint #" + partial.checkpoints.size() + " toegevoegd.");
            }
            case "clearcheckpoints" -> {
                partial.checkpoints.clear();
                sender.sendMessage(ChatColor.GREEN + "Checkpoints gewist.");
            }
            case "finishpos1" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return; }
                partial.finishPos1 = p.getLocation();
                sender.sendMessage(ChatColor.GREEN + "finishpos1 ingesteld.");
            }
            case "finishpos2" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return; }
                partial.finishPos2 = p.getLocation();
                sender.sendMessage(ChatColor.GREEN + "finishpos2 ingesteld.");
            }
            case "voidy" -> {
                if (args.length < 4) { sender.sendMessage(ChatColor.RED + "Geef Y-niveau op."); return; }
                try { partial.voidY = Integer.parseInt(args[3]); }
                catch (NumberFormatException e) { sender.sendMessage(ChatColor.RED + "Ongeldig getal."); return; }
                sender.sendMessage(ChatColor.GREEN + "Void Y ingesteld op " + partial.voidY);
            }
            case "twists", "variants" -> {
                boolean twists = field.equals("twists");
                List<String> known = twists ? Arrays.stream(nl.kmc.tgttos.models.MapTwist.values()).map(t -> t.id).toList()
                        : Arrays.stream(nl.kmc.tgttos.models.MapVariant.values()).map(v -> v.id).toList();
                if (args.length < 4) { sender.sendMessage(ChatColor.RED + "Geef een of meer van " + String.join(", ", known) + ", of none."); return; }
                List<String> list = new java.util.ArrayList<>();
                for (int i = 3; i < args.length; i++) for (String one : args[i].toLowerCase().split(",")) {
                    if (one.isBlank() || one.equals("none")) continue;
                    if (!known.contains(one)) { sender.sendMessage(ChatColor.RED + "'" + one + "' bestaat niet. Kies uit " + String.join(", ", known) + "."); return; }
                    if (!list.contains(one)) list.add(one);
                }
                if (twists) partial.twists = list; else partial.variants = list;
                sender.sendMessage(ChatColor.GREEN + "Deze map kan krijgen: " + (list.isEmpty() ? "niets" : String.join(", ", list)));
            }
            case "kit" -> {
                List<String> kits = Arrays.stream(nl.kmc.tgttos.models.MapKit.values()).map(k -> k.id).toList();
                if (args.length < 4 || !kits.contains(args[3].toLowerCase())) { sender.sendMessage(ChatColor.RED + "Kies uit: " + String.join(", ", kits)); return; }
                partial.kit = nl.kmc.tgttos.models.MapKit.of(args[3]);
                sender.sendMessage(ChatColor.GREEN + "Uitrusting op deze map: " + partial.kit.id);
            }
            case "obstacle" -> {
                if (args.length >= 4 && args[3].equalsIgnoreCase("clear")) {
                    partial.obstacles = new java.util.ArrayList<>();
                    sender.sendMessage(ChatColor.GREEN + "Alle bewegende obstakels gewist.");
                    break;
                }
                if (!(sender instanceof Player p)) { sender.sendMessage("Alleen spelers."); return; }
                try {
                    var kind = nl.kmc.tgttos.models.Obstacle.Kind.valueOf(args[3].toUpperCase());
                    double length = args.length > 4 ? Double.parseDouble(args[4]) : kind == nl.kmc.tgttos.models.Obstacle.Kind.RING ? 3 : 6;
                    int period = args.length > 5 ? Math.max(10, (int) (Double.parseDouble(args[5]) * 20)) : 80;
                    if (length < 1 || length > 20) throw new IllegalArgumentException();
                    Location l = p.getLocation();
                    if (partial.obstacles == null) partial.obstacles = new java.util.ArrayList<>(existing != null ? existing.getObstacles() : List.of());
                    partial.obstacles.add(new nl.kmc.tgttos.models.Obstacle(kind, l.getX(), l.getY() + (kind == nl.kmc.tgttos.models.Obstacle.Kind.SPIN ? 0.45 : 1), l.getZ(),
                            Math.round(l.getYaw() / 90f) * 90f, length, period, partial.obstacles.size() % 4 / 4.0));
                    sender.sendMessage(ChatColor.GREEN + "Obstakel #" + partial.obstacles.size() + " toegevoegd op jouw plek.");
                } catch (RuntimeException e) {
                    sender.sendMessage(ChatColor.RED + "Gebruik: /tgttos editmap " + id + " obstacle <swing|spin|ring|clear> [lengte 1-20] [seconden per beweging]  (kijk in de looprichting)");
                    return;
                }
            }
            case "name" -> {
                if (args.length < 4) { sender.sendMessage(ChatColor.RED + "Geef naam op."); return; }
                partial.displayName = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
                sender.sendMessage(ChatColor.GREEN + "Naam: " + partial.displayName);
            }
            default -> sender.sendMessage(ChatColor.RED + "Onbekend veld. Gebruik: world, addspawn, clearspawns, addcheckpoint, clearcheckpoints, finishpos1, finishpos2, voidy, name, kit, obstacle, twists, variants");
        }

        if (partial.isComplete()) {
            sender.sendMessage(ChatColor.YELLOW + "Map compleet — typ &6/tgttos commit " + id + " &eom op te slaan.");
        } else {
            sender.sendMessage(ChatColor.GRAY + "Mist nog: " + partial.missing());
        }
    }

    private void usage(CommandSender s) {
        s.sendMessage(ChatColor.GOLD + "=== TGTTOS ===");
        s.sendMessage(ChatColor.YELLOW + "/tgttos start | stop | status | reload");
        s.sendMessage(ChatColor.YELLOW + "/tgttos edit <id> " + ChatColor.GRAY + "- map-editor met gereedschappen in je hotbar (spawns, checkpoints, finish, void, opslaan)");
        s.sendMessage(ChatColor.YELLOW + "/tgttos createmap <id> <display name>");
        s.sendMessage(ChatColor.YELLOW + "/tgttos editmap <id> <world|addspawn|clearspawns|addcheckpoint|clearcheckpoints|finishpos1|finishpos2|voidy|name|kit|obstacle|twists|variants> [val]");
        s.sendMessage(ChatColor.YELLOW + "/tgttos commit <id> | deletemap <id> | listmaps");
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        if (args.length == 2 && args[0].equalsIgnoreCase("chaos")) return List.of("fog");
        if (args.length == 1) {
            return List.of("start", "stop", "createmap", "edit", "editmap", "commit",
                    "deletemap", "listmaps", "status", "chaos", "reload").stream()
                    .filter(o -> o.startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("editmap") || args[0].equalsIgnoreCase("edit")
                || args[0].equalsIgnoreCase("commit") || args[0].equalsIgnoreCase("deletemap"))) {
            return plugin.getMapManager().getMaps().keySet().stream()
                    .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length >= 4 && args[0].equalsIgnoreCase("editmap") && args[2].equalsIgnoreCase("twists"))
            return java.util.stream.Stream.concat(Arrays.stream(nl.kmc.tgttos.models.MapTwist.values()).map(t -> t.id), java.util.stream.Stream.of("none")).toList();
        if (args.length >= 4 && args[0].equalsIgnoreCase("editmap") && args[2].equalsIgnoreCase("variants"))
            return java.util.stream.Stream.concat(Arrays.stream(nl.kmc.tgttos.models.MapVariant.values()).map(v -> v.id), java.util.stream.Stream.of("none")).toList();
        if (args.length == 4 && args[0].equalsIgnoreCase("editmap") && args[2].equalsIgnoreCase("kit"))
            return Arrays.stream(nl.kmc.tgttos.models.MapKit.values()).map(k -> k.id).toList();
        if (args.length == 4 && args[0].equalsIgnoreCase("editmap") && args[2].equalsIgnoreCase("obstacle")) return List.of("swing", "spin", "ring", "clear");
        if (args.length == 3 && args[0].equalsIgnoreCase("editmap")) {
            return List.of("world", "addspawn", "clearspawns", "addcheckpoint", "clearcheckpoints", "finishpos1", "finishpos2", "voidy", "name", "kit", "obstacle", "twists", "variants").stream()
                    .filter(o -> o.startsWith(args[2].toLowerCase()))
                    .collect(Collectors.toList());
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("editmap") && args[2].equalsIgnoreCase("world")) {
            return Bukkit.getWorlds().stream().map(World::getName)
                    .filter(n -> n.toLowerCase().startsWith(args[3].toLowerCase()))
                    .collect(Collectors.toList());
        }
        return List.of();
    }
}
