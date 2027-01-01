package nl.kmc.game.api;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.arena.ArenaRegistry;
import nl.kmc.kmccore.arena.ArenaService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * {@code /kmctest <game> [rebuild [confirm]]} — tests a game with ITS arena, in ITS void world.
 *
 * <ul>
 *   <li>The game has an arena (set up with its own commands, or made by an earlier test): it is validated and you are
 *       sent there. Nothing is rebuilt.</li>
 *   <li>The game has no arena yet: a throw-away test arena is generated in the game's own void world and registered
 *       with the central arena system ({@code /kmcarena}).</li>
 *   <li>{@code rebuild}: generate a new test arena anyway. When the existing arena was set up by hand, that needs
 *       {@code confirm}, and the current settings are saved to a backup first.</li>
 * </ul>
 * Games are found by id, initials or name ({@code sg}). Each game has its own world, so a test never touches the arena of
 * another game.
 */
public final class TestArenaCommand implements CommandExecutor, TabCompleter {

    private final JavaPlugin plugin;

    public TestArenaCommand(JavaPlugin plugin) { this.plugin = plugin; }

    private ArenaService svc() { return KMCCore.getInstance().getArenas(); }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("kmc.admin")) {
            sender.sendMessage("§cGeen toestemming.");
            return true;
        }
        if (!(sender instanceof Player admin)) { sender.sendMessage("Alleen spelers."); return true; }
        if (svc() == null) { sender.sendMessage("§cHet arena-systeem is niet beschikbaar."); return true; }
        if (args.length == 0 || args[0].equalsIgnoreCase("list")) { list(sender); return true; }

        if (args[0].equalsIgnoreCase("lobby")) { KMCCore.getInstance().getLobbyLab().command(admin, java.util.Arrays.copyOfRange(args, 1, args.length)); return true; }

        boolean rebuild = false, confirm = false;
        for (int i = 1; i < args.length; i++) {
            String a = args[i].toLowerCase(Locale.ROOT);
            if (a.equals("rebuild") || a.equals("new")) rebuild = true;
            else if (a.equals("confirm")) confirm = true;
        }

        if (args[0].equalsIgnoreCase("all")) {
            for (int i = 1; i < args.length; i++) {
                String a = args[i].toLowerCase(Locale.ROOT);
                if (a.equals("rebuild") || a.equals("new")) rebuild = true;
                else if (a.equals("confirm")) confirm = true;
            }
            if (!confirm) {
                admin.sendMessage("§c⚠ §7Dit bouwt een testarena voor elke ondersteunde game die nog §cgeen arena §7heeft, elk in zijn eigen void-wereld.");
                admin.sendMessage("§7Games met een eigen arena worden overgeslagen" + (rebuild ? " §c— behalve nu, want je gebruikt 'rebuild': die arena's worden vervangen (met backup)" : "") + "§7.");
                admin.sendMessage("§7Weet je het zeker? Typ §e/kmctest all" + (rebuild ? " rebuild" : "") + " confirm");
                return true;
            }
            buildAll(admin, rebuild);
            return true;
        }

        var match = svc().resolve(args[0]);
        if (!match.found()) {
            if (match.ambiguous())
                sender.sendMessage("§cMeerdere games passen bij '" + args[0] + "': §f" + String.join("§7, §f", match.candidates()) + "§c. Wees specifieker.");
            else sender.sendMessage("§cOnbekende game '" + args[0] + "'. §7Zie /kmctest list.");
            return true;
        }
        test(admin, match.id(), rebuild, confirm);
        return true;
    }

    // ── One game ──────────────────────────────────────────────────────────────

    private void test(Player admin, String game, boolean rebuild, boolean confirm) {
        ArenaService svc = svc();
        var binding = svc.binding(game);
        String name = binding != null ? binding.displayName() : game;
        String arena = svc.activeArena(game);

        // several arenas, none of them chosen: ask instead of picking one
        List<ArenaRegistry.Entry> known = svc.registry().arenas(game);
        if (svc.activeEntry(game) == null && !known.isEmpty()) {
            List<String> ids = new ArrayList<>();
            known.forEach(e -> ids.add(e.arena));
            admin.sendMessage("§e" + name + " heeft arena's maar geen actieve: §f" + String.join("§7, §f", ids) + "§e. Kies er een met §f/kmcarena use " + game + " <arena>§e.");
            return;
        }

        boolean hasArena = svc.hasAnyArena(game);
        var testEntry = TestArenaRegistry.get(game);

        if (rebuild || !hasArena) {
            if (testEntry.isEmpty()) {
                if (hasArena) { useExisting(admin, game, arena, name); return; }
                admin.sendMessage("§e" + name + " kan geen testarena genereren. Stel zijn arena in met zijn eigen commando's; hij verschijnt dan vanzelf in §f/kmcarena list§e.");
                admin.sendMessage("§7De eigen void-wereld ligt klaar met §f/kmcarena tp " + game + "§7.");
                return;
            }
            if (hasArena && svc.hasRealArena(game) && !confirm) {
                admin.sendMessage("§c⚠ §7" + name + " heeft al een arena (wereld §f" + svc.arenaWorldName(svc.activeEntry(game)) + "§7). Een testarena §coverschrijft §7de arena-instellingen van de game.");
                admin.sendMessage("§7De huidige instellingen worden eerst bewaard in arenas/" + game + "/" + arena + "/backups. Zeker weten? §e/kmctest " + game + " rebuild confirm");
                admin.sendMessage("§7Of test met de bestaande arena: §e/kmctest " + game);
                return;
            }
            generate(admin, game, arena, testEntry.get(), hasArena);
            return;
        }
        useExisting(admin, game, arena, name);
    }

    /** The game already has an arena: check it and go there; nothing is changed. */
    private void useExisting(Player admin, String game, String arena, String name) {
        ArenaService svc = svc();
        svc.syncNow(game, null);
        var e = svc.registry().get(game, arena);
        if (e == null) { admin.sendMessage("§cGeen arena voor " + name + "."); return; }
        admin.sendMessage("§6[KMC] §7Test met de arena §f" + game + "/" + arena + " §7(" + e.source + ", wereld §f" + svc.arenaWorldName(e) + "§7).");
        var problems = svc.validate(game, arena);
        boolean errors = false;
        for (var p : problems) {
            if (p.level() == 'I') continue;
            errors |= p.level() == 'E';
            admin.sendMessage((p.level() == 'E' ? "§c  ✘ §f" : "§e  ⚠ §f") + p.text());
        }
        Location to = svc.arenaSpot(game, arena);
        if (to == null && svc.worlds().loadManaged(svc.arenaWorldName(e)) != null) to = svc.arenaSpot(game, arena);
        if (to != null) admin.teleport(to);
        else admin.sendMessage("§cDe wereld van de arena is niet beschikbaar: je bent niet verplaatst.");
        if (!errors) admin.sendMessage("§a✔ §7Klaar om te starten met het eigen commando van de game (§f/<game> start§7) of §f/kmcauto§7. Opnieuw genereren kan met §f/kmctest " + game + " rebuild§7.");
        else admin.sendMessage("§7Los de punten hierboven op met de commando's van de game; §f/kmcarena validate " + game + " §7controleert opnieuw.");
    }

    /** Builds a test arena in the game's own void world and registers it. */
    private void generate(Player admin, String game, String arena, TestArenaRegistry.Entry entry, boolean hadArena) {
        ArenaService svc = svc();
        if (hadArena) {
            svc.syncNow(game, null);
            var backup = svc.registry().backup(game, arena, "before-kmctest");
            if (backup != null) admin.sendMessage("§7Backup van de huidige instellingen: §f" + backup.getName());
        }
        World w;
        try { w = svc.worlds().ensure(game, arena); }
        catch (Throwable t) {
            admin.sendMessage("§c✘ De void-wereld van " + entry.displayName() + " kon niet worden gemaakt: " + t.getMessage());
            return;
        }
        Location origin = new Location(w, 0.5, TestArenaKit.baseY(w), 0.5);
        Location[] view = {null};
        svc.withSource(ArenaService.SOURCE_TEST, () -> view[0] = build(admin, entry, origin));
        svc.syncNow(game, ArenaService.SOURCE_TEST);
        svc.registry().markDirty();
        admin.sendMessage("§7Wereld: §f" + w.getName() + " §7— zie §f/kmcarena info " + game);
        if (view[0] != null) admin.teleport(view[0]);
        else {
            Location spot = svc.arenaSpot(game, arena);
            admin.teleport(spot != null ? spot : svc.worlds().safeSpawn(w));
        }
    }

    private void buildAll(Player admin, boolean rebuild) {
        ArenaService svc = svc();
        List<TestArenaRegistry.Entry> entries = new ArrayList<>(TestArenaRegistry.all());
        if (entries.isEmpty()) { admin.sendMessage("§cGeen enkele game ondersteunt een test-arena."); return; }
        admin.sendMessage("§6[KMC] §7Bouwt testarena's, elk in de eigen void-wereld...");
        List<TestArenaRegistry.Entry> todo = new ArrayList<>();
        for (var entry : entries) {
            boolean has = svc.hasAnyArena(entry.gameId());
            if (has && !rebuild) admin.sendMessage("§8  overgeslagen: " + entry.displayName() + " heeft al een arena");
            else todo.add(entry);
        }
        for (int i = 0; i < todo.size(); i++) {
            var entry = todo.get(i);
            int slot = i;
            // one arena per tick-batch so a big build never stalls the server in a single tick
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                String arena = svc.activeArena(entry.gameId());
                generate(admin, entry.gameId(), arena, entry, svc.hasAnyArena(entry.gameId()));
                if (slot == todo.size() - 1)
                    admin.sendMessage("§a[KMC] Klaar! §7Controleer met §e/kmcarena list§7 en §e/kmcvalidate§7, start dan §e/kmcauto start§7.");
            }, 5L + (long) slot * 10L);
        }
        if (todo.isEmpty()) admin.sendMessage("§7Niets te bouwen: alle ondersteunde games hebben al een arena.");
    }

    private Location build(Player admin, TestArenaRegistry.Entry entry, Location origin) {
        try {
            Location view = entry.builder().build(admin, origin);
            admin.sendMessage("§a✔ §f" + entry.displayName() + " §7test-arena gebouwd en ingesteld.");
            return view;
        } catch (Throwable t) {
            plugin.getLogger().log(java.util.logging.Level.WARNING, "Test arena for " + entry.gameId() + " failed", t);
            admin.sendMessage("§c✘ " + entry.displayName() + ": " + t.getClass().getSimpleName()
                    + (t.getMessage() != null ? " — " + t.getMessage() : "") + " §7(zie console)");
            return null;
        }
    }

    // ── Overview ──────────────────────────────────────────────────────────────

    private void list(CommandSender sender) {
        ArenaService svc = svc();
        sender.sendMessage("§6=== /kmctest ===");
        sender.sendMessage("§e/kmctest <game> §7— test een game met zíjn arena, in zijn eigen void-wereld (heeft hij er nog geen: dan wordt een testarena gebouwd)");
        sender.sendMessage("§e/kmctest <game> rebuild [confirm] §7— een nieuwe testarena bouwen (een eigen arena wordt eerst als backup bewaard)");
        sender.sendMessage("§e/kmctest all confirm §7— testarena's voor alle games zonder arena");
        sender.sendMessage("§e/kmctest lobby §7— een complete testlobby op het KMC-eiland, zonder je echte lobby aan te raken (ook: stage <n>, cameras, opening)");
        sender.sendMessage("§7Je mag korte namen gebruiken: §fqc §7voor quake_craft. Beheer: §e/kmcarena");
        sender.sendMessage("§8Games:");
        for (var b : svc.bindings()) {
            var e = svc.activeEntry(b.gameId());
            String state = e == null || !svc.hasAnyArena(b.gameId()) ? "§7geen arena" : (svc.validate(b.gameId(), e.arena).stream().anyMatch(p -> p.level() == 'E') ? "§c✘ arena niet klaar" : "§a✔ arena klaar");
            sender.sendMessage("§8  " + b.gameId() + " §7— " + state + (b.supportsTestArena() ? " §8[testarena]" : ""));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        if (svc() == null) return List.of();
        if (args.length == 1) {
            List<String> opts = new ArrayList<>(List.of("all", "list"));
            for (var b : svc().bindings()) opts.add(b.gameId());
            return opts.stream().filter(o -> o.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (args[0].equalsIgnoreCase("lobby")) return args.length > 2 ? List.of() : nl.kmc.kmccore.lobby.living.LobbyLab.WORDS.stream().filter(o -> o.startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
        return List.of("rebuild", "confirm").stream().filter(o -> o.startsWith(args[args.length - 1].toLowerCase(Locale.ROOT))).toList();
    }
}
