package nl.kmc.kmccore.arena;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.arena.ArenaRegistry.Entry;
import nl.kmc.kmccore.arena.ArenaService.Problem;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * {@code /kmcarena}: the central overview and management of the arenas of all games. The arenas themselves are set up
 * with each game's own commands ({@code /sg ...}); they show up here by themselves. Nothing here deletes a world, and
 * nothing overwrites an arena without asking for {@code confirm}.
 */
public final class ArenaOverviewCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = List.of("list", "info", "validate", "world", "tp", "fly", "create", "use", "remove", "setspawn",
            "save", "load", "pos1", "pos2", "bounds", "autorestore", "sync", "download", "exports", "import", "help");

    private final KMCCore plugin;
    private final Map<UUID, Location[]> picks = new HashMap<>();

    public ArenaOverviewCommand(KMCCore plugin) { this.plugin = plugin; }

    private static boolean allowed(CommandSender s) { return s.hasPermission("kmc.arena.admin") || s.hasPermission("kmc.admin"); }

    /** The new subcommands (the old schematic ones stay in nl.kmc.kmccore.commands.ArenaCommand). */
    public static boolean handles(String sub) { return SUBS.contains(sub.toLowerCase(Locale.ROOT)); }

    public static List<String> subs() { return SUBS; }

    private ArenaService svc() { return plugin.getArenas(); }

    private static void say(CommandSender s, String t) { s.sendMessage(t); }

    private static String ago(long ms) {
        return ms <= 0 ? "-" : new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date(ms));
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!allowed(s)) { say(s, "§cGeen toestemming."); return true; }
        if (a.length == 0 || a[0].equalsIgnoreCase("help")) { help(s, label); return true; }
        String sub = a[0].toLowerCase(Locale.ROOT);
        try {
            switch (sub) {
                case "list" -> list(s, a.length > 1 ? a[1] : null);
                case "sync" -> {
                    if (a.length > 1) { String g = game(s, a[1]); if (g == null) return true; svc().syncNow(g, null); say(s, "§aGesynchroniseerd: " + g); }
                    else { svc().syncAll(null); say(s, "§aAlle games gesynchroniseerd."); }
                }
                case "exports" -> exports(s, a.length > 1 ? game(s, a[1]) : null, a.length > 1);
                case "import" -> {
                    if (a.length < 2 || a[1].equalsIgnoreCase("all")) {
                        if (svc().installImports(t -> say(s, t)) > 0) return true;
                        say(s, "§cGebruik: /" + label + " import [all] | import <bestand.zip> [arena]");
                        var files = svc().importable();
                        say(s, files.isEmpty() ? "§7Zet een gedownload pakket in plugins/KMCCore/arenas/_imports/: bij het opstarten (of met /kmcarena import) wordt het vanzelf geïnstalleerd."
                                : "§7Beschikbaar in _imports: §f" + String.join("§7, §f", files));
                        return true;
                    }
                    String err = svc().importPackage(a[1], a.length > 2 ? a[2] : null, t -> say(s, t));
                    if (err != null) say(s, "§c" + err);
                }
                case "pos1", "pos2" -> {
                    if (!(s instanceof Player p)) { say(s, "§cAlleen spelers."); return true; }
                    picks.computeIfAbsent(p.getUniqueId(), k -> new Location[2])[sub.equals("pos1") ? 0 : 1] = p.getLocation().getBlock().getLocation();
                    say(s, "§a" + sub + " gezet op " + fmt(p.getLocation()) + "§7. Daarna: /kmcarena bounds <game> set");
                }
                default -> perGame(s, sub, a, label);
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("[Arena] /kmcarena " + String.join(" ", a) + " failed: " + t);
            say(s, "§cEr ging iets mis: " + t.getMessage() + " (zie de console)");
        }
        return true;
    }

    private void help(CommandSender s, String label) {
        say(s, "§6§l/" + label + " §7— het overzicht van alle arena's. Stel een arena in met het eigen commando van de game (bv. /sg); hij verschijnt hier vanzelf.");
        say(s, "§e/" + label + " list [game] §7— alle arena's, per game");
        say(s, "§e/" + label + " info|validate|world|tp <game> [arena] §7— details, controle, de wereld, ernaartoe");
        say(s, "§e/" + label + " fly <game> [arena] §7— bekijk de arena met een cameravlucht (alleen jij ziet hem)");
        say(s, "§e/" + label + " create <game> <arena> §7— een extra arena-profiel met een eigen void-wereld");
        say(s, "§e/" + label + " use <game> <arena> [confirm] §7— maak dit profiel de actieve arena van de game");
        say(s, "§e/" + label + " save|load <game> [arena] [confirm] §7— instellingen en blokken opslaan / de blokken terugzetten");
        say(s, "§e/" + label + " pos1|pos2, bounds <game> [arena] set|auto §7— de grenzen voor het opslaan van blokken");
        say(s, "§e/" + label + " download <game|lobby> [arena] [noblocks] §7— een zip van de arena in een mapje per game + een tijdelijke downloadlink");
        say(s, "§e/" + label + " exports [game], import <bestand.zip> [arena] §7— de gemaakte downloads bekijken / een pakket van elders inlezen");
        say(s, "§e/" + label + " setspawn <game> [arena] §7— jouw plek wordt de beheerders-spawn van de arena");
        say(s, "§e/" + label + " autorestore <game> [arena] on|off §7— blokken terugzetten vóór elke start");
        say(s, "§e/" + label + " remove <game> <arena> confirm §7— haalt een profiel uit het overzicht (bestanden verplaatst, wereld blijft)");
        say(s, "§e/" + label + " sync [game] §7— nu opnieuw inlezen. Testen: §e/kmctest <game>");
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /** The game id for what was typed, or null (with an error to the sender). */
    private String game(CommandSender s, String token) {
        var m = svc().resolve(token);
        if (m.found()) return m.id();
        if (m.ambiguous()) say(s, "§cMeerdere games passen bij '" + token + "': §f" + String.join("§7, §f", m.candidates()) + "§c. Wees specifieker.");
        else say(s, "§cOnbekende game '" + token + "'. Gebruik /kmcarena list.");
        return null;
    }

    private String arenaArg(String game, String[] a, int idx) {
        if (a.length > idx && !a[idx].equalsIgnoreCase("confirm") && !isKeyword(a[idx])) {
            String id = ArenaNames.arenaId(a[idx]);
            if (id != null) return id;
        }
        return svc().activeArena(game);
    }

    private static boolean isKeyword(String s) {
        return Arrays.asList("on", "off", "set", "auto", "clear", "info", "create", "tp").contains(s.toLowerCase(Locale.ROOT));
    }

    private static boolean confirm(String[] a) {
        for (String x : a) if (x.equalsIgnoreCase("confirm")) return true;
        return false;
    }

    private static String fmt(Location l) { return l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ() + " (" + l.getWorld().getName() + ")"; }

    private String statusIcon(String game, Entry e) {
        List<Problem> ps = svc().validate(game, e.arena);
        if (ps.stream().anyMatch(p -> p.level() == 'E')) return "§c✘";
        if (ps.stream().anyMatch(p -> p.level() == 'W')) return "§e⚠";
        return "§a✔";
    }

    private String worldState(String name) {
        World w = Bukkit.getWorld(name);
        if (w != null) return "§a" + name + " §7(geladen)";
        return svc().worlds().exists(name) ? "§e" + name + " §7(niet geladen)" : "§c" + name + " §7(bestaat niet)";
    }

    // ── list ──────────────────────────────────────────────────────────────────

    private void list(CommandSender s, String gameToken) {
        List<String> games = new ArrayList<>();
        if (gameToken != null) { String g = game(s, gameToken); if (g == null) return; games.add(g); }
        else {
            for (var b : svc().bindings()) games.add(b.gameId());
            for (String g : svc().registry().games()) if (!games.contains(g)) games.add(g);
        }
        say(s, "§6§lArena's §7— de arena's die met de eigen commando's van de games zijn ingesteld");
        int shown = 0;
        for (String g : games) {
            var b = svc().binding(g);
            String name = b != null ? b.displayName() : g;
            List<Entry> arenas = svc().registry().arenas(g);
            if (arenas.isEmpty()) {
                if (gameToken != null) say(s, "§7" + name + " §8(" + g + ")§7: nog geen arena ingesteld.");
                continue;
            }
            say(s, "§e" + name + " §8(" + g + ")");
            for (Entry e : arenas) {
                boolean active = svc().registry().active(g).equals(e.arena);
                say(s, "  " + statusIcon(g, e) + " §f" + e.arena + (active ? " §a[actief]" : " §8[profiel]") + " §7wereld §f" + svc().arenaWorldName(e)
                        + " §7| " + e.summary.getOrDefault("spawns", 0) + " spawns, " + e.summary.getOrDefault("regions", 0) + " regio's §8| " + e.source);
                shown++;
            }
        }
        if (shown == 0 && gameToken == null) say(s, "§7Nog geen enkele arena ingesteld. Stel er een in met het commando van een game, bijvoorbeeld /sg of /kmctest <game>.");
        List<String> without = new ArrayList<>();
        if (gameToken == null) for (var b : svc().bindings()) if (svc().registry().arenas(b.gameId()).isEmpty()) without.add(b.gameId());
        if (!without.isEmpty()) say(s, "§8Zonder arena: " + String.join(", ", without));
    }

    // ── Per game ──────────────────────────────────────────────────────────────

    private void perGame(CommandSender s, String sub, String[] a, String label) {
        if (!SUBS.contains(sub)) { help(s, label); return; }
        if (a.length < 2) { say(s, "§cGebruik: /" + label + " " + sub + " <game>" + (sub.equals("create") || sub.equals("use") || sub.equals("remove") ? " <arena>" : " [arena]")); return; }
        String game = game(s, a[1]);
        if (game == null) return;
        ArenaService svc = svc();
        switch (sub) {
            case "info" -> info(s, game, arenaArg(game, a, 2));
            case "validate" -> validate(s, game, a.length > 2 ? arenaArg(game, a, 2) : null);
            case "world" -> world(s, game, a);
            case "tp" -> tp(s, game, arenaArg(game, a, 2));
            case "fly" -> fly(s, game, arenaArg(game, a, 2));
            case "create" -> {
                if (a.length < 3) { say(s, "§cGebruik: /" + label + " create <game> <arena>"); return; }
                String err = svc.create(game, a[2]);
                if (err != null) { say(s, "§c" + err); return; }
                String id = ArenaNames.arenaId(a[2]);
                say(s, "§aArena '" + id + "' aangemaakt voor " + game + " met void-wereld §f" + svc.worlds().nameFor(game, id) + "§a.");
                say(s, "§7Volgende stappen: §e/kmcarena use " + game + " " + id + " §7→ §e/kmcarena tp " + game + " " + id + " §7→ stel hem in met de eigen commando's van de game.");
            }
            case "use" -> {
                if (a.length < 3) { say(s, "§cGebruik: /" + label + " use <game> <arena> [confirm]"); return; }
                String id = ArenaNames.arenaId(a[2]);
                String err = id == null ? "Ongeldige arena-naam." : svc.use(game, id, confirm(a));
                if (err != null) say(s, "§e" + err);
                else say(s, "§a'" + id + "' is nu de actieve arena van " + game + ". §7Houdt de game zijn arena in het geheugen, herstart de server dan.");
            }
            case "remove" -> {
                if (a.length < 3) { say(s, "§cGebruik: /" + label + " remove <game> <arena> confirm"); return; }
                String id = ArenaNames.arenaId(a[2]);
                String err = id == null ? "Ongeldige arena-naam." : svc.remove(game, id, confirm(a));
                say(s, err != null ? "§e" + err : "§aArena '" + id + "' uit het overzicht gehaald (bestanden in arenas/_removed).");
            }
            case "setspawn" -> setspawn(s, game, arenaArg(game, a, 2));
            case "save" -> svc.save(game, arenaArg(game, a, 2), t -> say(s, t));
            case "download" -> download(s, game, arenaArg(game, a, 2), !Arrays.asList(a).contains("noblocks"));
            case "load" -> svc.load(game, arenaArg(game, a, 2), confirm(a), t -> say(s, t));
            case "bounds" -> bounds(s, game, a);
            case "autorestore" -> {
                Entry e = svc.registry().get(game, arenaArg(game, a, 2));
                if (e == null) { say(s, "§cGeen arena."); return; }
                String last = a[a.length - 1].toLowerCase(Locale.ROOT);
                if (!last.equals("on") && !last.equals("off")) { say(s, "§7Herstel bij start is " + (e.restoreOnStart ? "§aaan" : "§7uit") + "§7. Zet met on|off."); return; }
                e.restoreOnStart = last.equals("on");
                svc.registry().markDirty();
                say(s, "§aHerstel bij start voor " + game + "/" + e.arena + ": " + (e.restoreOnStart ? "aan (de blokken-snapshot wordt vóór elke start teruggezet)" : "uit"));
            }
            default -> help(s, label);
        }
    }

    private void info(CommandSender s, String game, String arena) {
        Entry e = svc().registry().get(game, arena);
        var b = svc().binding(game);
        if (e == null) {
            say(s, "§cGeen arena '" + arena + "' voor " + game + ". Stel hem in met het commando van de game" + (b != null ? " (" + b.displayName() + ")" : "") + ".");
            say(s, "§7De eigen void-wereld zou §f" + svc().worlds().nameFor(game, arena) + " §7zijn.");
            return;
        }
        boolean active = svc().registry().active(game).equals(arena);
        say(s, "§6§lArena §f" + game + "/" + arena + (active ? " §a[actief]" : " §8[profiel]") + " " + statusIcon(game, e));
        say(s, "§7Wereld van de arena: " + worldState(svc().arenaWorldName(e)));
        String designated = svc().worlds().nameFor(game, arena);
        say(s, "§7Eigen void-wereld: " + worldState(designated) + (svc().registry().isManagedWorld(designated) ? " §8[door KMC beheerd]" : ""));
        say(s, "§7Bron: §f" + e.source + " §7| gemaakt §f" + ago(e.created) + " §7| bijgewerkt §f" + ago(e.updated));
        say(s, "§7Inhoud: §f" + e.summary.getOrDefault("spawns", 0) + " spawns, " + e.summary.getOrDefault("points", 0) + " locaties, "
                + e.summary.getOrDefault("regions", 0) + " regio's");
        say(s, "§7Grenzen: §f" + (e.bounds == null ? "onbekend" : Arrays.toString(e.bounds) + " (" + ArenaSnapshots.volume(e.bounds) + " blokken, "
                + (e.boundsManual ? "handmatig" : "automatisch") + ")"));
        say(s, "§7Opgeslagen: instellingen §f" + (e.hasConfig ? "ja" : "nee") + "§7, blokken §f" + (e.hasBlocks ? "ja" : "nee")
                + "§7, herstel bij start §f" + (e.restoreOnStart ? "aan" : "uit"));
        if (e.adminSpawn != null) say(s, "§7Beheerders-spawn: §f" + Math.round(e.adminSpawn[0]) + ", " + Math.round(e.adminSpawn[1]) + ", " + Math.round(e.adminSpawn[2]));
        say(s, "§8Map: plugins/KMCCore/arenas/" + game + "/" + arena + "/");
        problems(s, svc().validate(game, arena));
    }

    private void problems(CommandSender s, List<Problem> ps) {
        if (ps.isEmpty()) { say(s, "§a✔ Alles in orde, de arena is speelbaar."); return; }
        long errors = ps.stream().filter(p -> p.level() == 'E').count();
        if (errors == 0) say(s, "§a✔ Geen fouten.");
        for (Problem p : ps) say(s, (p.level() == 'E' ? "  §c✘ " : p.level() == 'W' ? "  §e⚠ " : "  §7ℹ ") + "§f" + p.text());
    }

    private void validate(CommandSender s, String game, String arena) {
        if (arena != null) { say(s, "§6Controle §f" + game + "/" + arena); problems(s, svc().validate(game, arena)); return; }
        List<Entry> arenas = svc().registry().arenas(game);
        if (arenas.isEmpty()) { problems(s, svc().validate(game, svc().activeArena(game))); return; }
        for (Entry e : arenas) { say(s, "§6Controle §f" + game + "/" + e.arena); problems(s, svc().validate(game, e.arena)); }
    }

    private void world(CommandSender s, String game, String[] a) {
        String arena = arenaArg(game, a, 2);
        String last = a[a.length - 1].toLowerCase(Locale.ROOT);
        String designated = svc().worlds().nameFor(game, arena);
        Entry e = svc().registry().get(game, arena);
        if (last.equals("create")) {
            boolean existed = svc().worlds().exists(designated);
            World w = svc().worlds().ensure(game, arena);
            say(s, "§a" + (existed ? "Wereld geladen/hergebruikt: " : "Void-wereld gemaakt: ") + w.getName() + " §7(spawn " + fmt(svc().worlds().safeSpawn(w)) + ")");
            return;
        }
        if (last.equals("tp")) { tp(s, game, arena); return; }
        say(s, "§6Wereld §f" + game + "/" + arena);
        say(s, "§7Eigen void-wereld: " + worldState(designated) + (svc().registry().isManagedWorld(designated) ? " §8[beheerd]" : " §8[nog niet gemaakt]"));
        if (e != null && !e.world.isEmpty()) say(s, "§7Arena-instellingen noemen: " + worldState(e.world) + (e.world.equals(designated) ? "" : " §8(niet de eigen void-wereld)"));
        say(s, "§7Maak of laad hem met §e/kmcarena world " + game + " create§7, ga erheen met §e/kmcarena tp " + game + "§7. Een wereld wordt nooit verwijderd of gereset.");
    }

    private void tp(CommandSender s, String game, String arena) {
        if (!(s instanceof Player p)) { say(s, "§cAlleen spelers."); return; }
        Entry e = svc().registry().get(game, arena);
        Location to = null;
        if (e != null) to = svc().arenaSpot(game, arena);
        if (to == null) {
            World w = svc().worlds().ensure(game, arena);
            to = svc().worlds().safeSpawn(w);
        }
        p.teleport(to);
        say(s, "§aJe staat in " + to.getWorld().getName() + ".");
    }

    /** The camera flight of an arena, only for whoever asks: the recorded route of the active arena, else one that is worked out from its bounds. */
    private void fly(CommandSender s, String game, String arena) {
        if (!(s instanceof Player p)) { say(s, "§cAlleen spelers."); return; }
        Entry e = svc().registry().get(game, arena);
        Location middle = e == null ? null : svc().arenaSpot(game, arena);
        if (middle == null) { say(s, "§cGeen arena '" + arena + "' voor " + game + ", of zijn wereld is niet geladen (/kmcarena tp)."); return; }
        double radius = 30, height = 18;
        if (e.bounds != null) {
            int[] b = e.bounds;
            middle = new Location(middle.getWorld(), (b[0] + b[3]) / 2.0, (b[1] + b[4]) / 2.0, (b[2] + b[5]) / 2.0);
            radius = Math.clamp(Math.hypot(b[3] - b[0], b[5] - b[2]) / 2 * 0.8 + 6, 12, 90);
            height = Math.clamp((b[4] - b[1]) / 2.0 + radius * 0.5, 10, 70);
        }
        var cameras = plugin.getCinematicManager();
        if (cameras.isInCinematic(p.getUniqueId())) { say(s, "§cEr speelt al een cameravlucht."); return; }
        if (arena.equals(svc().activeArena(game)) && cameras.routeExists("arena-" + game)) cameras.playRoute("arena-" + game, List.of(p), null);
        else cameras.playRouteInstance("arena-preview-" + p.getName(), nl.kmc.kmccore.presentation.CeremonyCameras.arena("arena-preview", "preview", middle, radius, height,
                "§6§l" + game.replace('_', ' '), "§7" + arena), List.of(p), null);
    }

    private void setspawn(CommandSender s, String game, String arena) {
        if (!(s instanceof Player p)) { say(s, "§cAlleen spelers."); return; }
        Entry e = svc().registry().get(game, arena);
        if (e == null) { say(s, "§cGeen arena '" + arena + "' voor " + game + "."); return; }
        if (!e.world.isEmpty() && !e.world.equals(p.getWorld().getName())) {
            say(s, "§cJe staat in " + p.getWorld().getName() + " maar de arena staat in " + e.world + ".");
            return;
        }
        Location l = p.getLocation();
        e.adminSpawn = new double[]{l.getX(), l.getY(), l.getZ(), l.getYaw(), l.getPitch()};
        if (e.world.isEmpty()) e.world = p.getWorld().getName();
        svc().registry().markDirty();
        say(s, "§aBeheerders-spawn van " + game + "/" + arena + " gezet op " + fmt(l) + ". §7Gebruikt door /kmcarena tp en /kmctest. De spawns van de spelers stel je in met het eigen commando van de game.");
    }

    private void bounds(CommandSender s, String game, String[] a) {
        String arena = arenaArg(game, a, 2);
        Entry e = svc().registry().get(game, arena);
        if (e == null) { say(s, "§cGeen arena '" + arena + "' voor " + game + "."); return; }
        String last = a[a.length - 1].toLowerCase(Locale.ROOT);
        if (last.equals("auto")) {
            e.boundsManual = false;
            svc().syncNow(game, null);
            say(s, "§aGrenzen worden weer automatisch bepaald uit de arena-instellingen.");
            return;
        }
        if (!last.equals("set")) { say(s, "§7Grenzen: " + (e.bounds == null ? "onbekend" : Arrays.toString(e.bounds) + (e.boundsManual ? " (handmatig)" : " (automatisch)")) + "§7. Zet met pos1/pos2 en 'bounds " + game + " set', of 'auto'."); return; }
        if (!(s instanceof Player p)) { say(s, "§cAlleen spelers."); return; }
        Location[] sel = picks.get(p.getUniqueId());
        if (sel == null || sel[0] == null || sel[1] == null || sel[0].getWorld() != sel[1].getWorld()) { say(s, "§cZet eerst /kmcarena pos1 en pos2 (in dezelfde wereld)."); return; }
        int[] b = {Math.min(sel[0].getBlockX(), sel[1].getBlockX()), Math.min(sel[0].getBlockY(), sel[1].getBlockY()), Math.min(sel[0].getBlockZ(), sel[1].getBlockZ()),
                Math.max(sel[0].getBlockX(), sel[1].getBlockX()), Math.max(sel[0].getBlockY(), sel[1].getBlockY()), Math.max(sel[0].getBlockZ(), sel[1].getBlockZ())};
        if (ArenaSnapshots.volume(b) > svc().snapshots().maxBlocks()) { say(s, "§cTe groot: " + ArenaSnapshots.volume(b) + " blokken (max " + svc().snapshots().maxBlocks() + ")."); return; }
        e.bounds = b;
        e.boundsManual = true;
        if (e.world.isEmpty()) e.world = sel[0].getWorld().getName();
        svc().registry().markDirty();
        say(s, "§aGrenzen gezet: " + ArenaSnapshots.volume(b) + " blokken. §7Sla de blokken op met /kmcarena save " + game + ".");
    }

    // ── Download / import ─────────────────────────────────────────────────────

    private void download(CommandSender s, String game, String arena, boolean blocks) {
        say(s, "§7Download maken voor §f" + game + "/" + arena + "§7...");
        svc().export(game, arena, blocks, t -> say(s, t), ex -> {
            say(s, "§a✔ Opgeslagen: §fplugins/KMCCore/arenas/_exports/" + game + "/" + ex.zip().getName() + " §7(" + ex.zip().length() / 1024 + " kB)");
            if (ex.url() == null) {
                say(s, "§eGeen downloadlink: " + (ex.linkProblem() == null ? "onbekend" : ex.linkProblem()) + ". Het bestand staat wel in de map hierboven.");
                return;
            }
            int ttl = plugin.getConfig().getInt("arena-download.ttl-minutes", 10);
            net.kyori.adventure.text.Component link = net.kyori.adventure.text.Component.text("[ KLIK OM TE DOWNLOADEN ]",
                            net.kyori.adventure.text.format.NamedTextColor.GREEN, net.kyori.adventure.text.format.TextDecoration.BOLD)
                    .clickEvent(net.kyori.adventure.text.event.ClickEvent.openUrl(ex.url()))
                    .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(net.kyori.adventure.text.Component.text(ex.url())));
            s.sendMessage(link);
            say(s, "§7" + ex.url());
            say(s, "§7De link werkt " + ttl + " minuten en " + plugin.getConfig().getInt("arena-download.max-downloads", 3)
                    + " keer. Open poort " + plugin.getConfig().getInt("arena-download.port", 8766) + " op je server (of zet arena-download.public-host) als je hem van buiten wilt gebruiken.");
        });
    }

    private void exports(CommandSender s, String game, boolean forGame) {
        if (forGame && game == null) return;
        var files = svc().exports(game);
        if (files.isEmpty()) { say(s, "§7Nog geen downloads gemaakt. Maak er een met §e/kmcarena download <game>§7."); return; }
        say(s, "§6Downloads §7(plugins/KMCCore/arenas/_exports/<game>/)");
        int n = 0;
        for (java.io.File f : files) {
            if (n++ >= 15) { say(s, "§8... en " + (files.size() - 15) + " oudere"); break; }
            say(s, "§7- §f" + f.getParentFile().getName() + "/" + f.getName() + " §8(" + f.length() / 1024 + " kB, " + ago(f.lastModified()) + ")");
        }
    }

    // ── Tab completion ────────────────────────────────────────────────────────

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        if (!allowed(s)) return List.of();
        if (a.length == 1) return filter(SUBS, a[0]);
        String sub = a[0].toLowerCase(Locale.ROOT);
        if (a.length == 2 && sub.equals("import")) return filter(svc().importable(), a[1]);
        if (a.length == 2 && !sub.equals("pos1") && !sub.equals("pos2")) {
            List<String> games = new ArrayList<>();
            for (var b : svc().bindings()) games.add(b.gameId());
            for (String g : svc().registry().games()) if (!games.contains(g)) games.add(g);
            return filter(games, a[1]);
        }
        if (a.length == 3) {
            var m = svc().resolve(a[1]);
            if (m.found()) {
                switch (sub) {
                    case "info", "validate", "tp", "fly", "use", "save", "load", "setspawn", "bounds", "autorestore", "remove", "download" -> {
                        List<String> ids = new ArrayList<>();
                        for (Entry e : svc().registry().arenas(m.id())) ids.add(e.arena);
                        return filter(ids, a[2]);
                    }
                    case "world" -> { return filter(List.of("info", "create", "tp"), a[2]); }
                    default -> { }
                }
            }
        }
        if (a.length >= 3) {
            return switch (sub) {
                case "load", "use", "remove" -> filter(List.of("confirm"), a[a.length - 1]);
                case "download" -> filter(List.of("noblocks"), a[a.length - 1]);
                case "bounds" -> filter(List.of("set", "auto"), a[a.length - 1]);
                case "autorestore" -> filter(List.of("on", "off"), a[a.length - 1]);
                case "world" -> filter(List.of("info", "create", "tp"), a[a.length - 1]);
                default -> List.of();
            };
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String o : options) if (o.toLowerCase(Locale.ROOT).startsWith(p)) out.add(o);
        return out;
    }
}
