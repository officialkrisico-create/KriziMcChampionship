package nl.kmc.game.api;

import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.TabCompleteEvent;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;

/**
 * To the arena of a game without playing it: {@code /<game command> tp} for every game (/hitw tp, /quakecraft tp ...) and
 * {@code /kmctp <game>}. Handled here, before the game's own command, so no game needs its own code.
 */
final class ArenaTpCommand implements Listener, CommandExecutor, TabCompleter {

    private final GameApiPlugin api;

    ArenaTpCommand(GameApiPlugin api) { this.api = api; }

    private static String gameOf(Plugin owner) {
        if (owner instanceof AbstractGamePlugin g) return g.gameId();
        try { return owner.getClass().getField("GAME_ID").get(null) instanceof String s ? s : null; }
        catch (ReflectiveOperationException | RuntimeException e) { return null; }
    }

    /** All games on this server: id, and the plugin it is in. */
    private static TreeMap<String, Plugin> games() {
        TreeMap<String, Plugin> out = new TreeMap<>();
        for (Plugin p : Bukkit.getPluginManager().getPlugins()) {
            String id = p.isEnabled() ? gameOf(p) : null;
            if (id != null) out.put(id, p);
        }
        return out;
    }

    private static boolean allowed(CommandSender s) { return s.isOp() || s.hasPermission("kmc.admin") || s.hasPermission("kmc.arena.admin"); }

    private static String gameOfCommand(String label) {
        var cmd = label.length() < 2 ? null : Bukkit.getPluginCommand(label.substring(1).toLowerCase(Locale.ROOT));
        return cmd == null || cmd.getPlugin() instanceof KMCCore ? null : gameOf(cmd.getPlugin());
    }

    // ── /<game> tp ──────────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        String[] parts = e.getMessage().trim().split(" +");
        if (parts.length != 2 || !parts[1].equalsIgnoreCase("tp")) return;
        String game = gameOfCommand(parts[0]);
        if (game == null) return;
        e.setCancelled(true);
        go(e.getPlayer(), game);
    }

    /** "tp" is offered with the other words of the game's own command. */
    @EventHandler
    public void onTab(TabCompleteEvent e) {
        String b = e.getBuffer();
        int space = b.indexOf(' ');
        if (space < 2 || b.charAt(0) != '/' || b.indexOf(' ', space + 1) >= 0 || !allowed(e.getSender())) return;
        if (!"tp".startsWith(b.substring(space + 1).toLowerCase(Locale.ROOT)) || gameOfCommand(b.substring(0, space)) == null) return;
        List<String> all = new ArrayList<>(e.getCompletions());
        if (!all.contains("tp")) all.add("tp");
        e.setCompletions(all);
    }

    // ── /kmctp <game> ───────────────────────────────────────────────────────

    @Override public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (!(s instanceof Player p)) { s.sendMessage("§cAlleen spelers."); return true; }
        var games = games();
        String want = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
        String game = games.containsKey(want) ? want : games.keySet().stream().filter(g -> !want.isEmpty() && g.replace("_", "").startsWith(want.replace("_", ""))).findFirst().orElse(null);
        if (game == null) { p.sendMessage("§eGebruik: /" + label + " <game>. §7Games: §f" + String.join("§7, §f", games.keySet())); return true; }
        go(p, game);
        return true;
    }

    @Override public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        return a.length != 1 ? List.of() : games().keySet().stream().filter(g -> g.startsWith(a[0].toLowerCase(Locale.ROOT))).toList();
    }

    // ── The trip ────────────────────────────────────────────────────────────

    private void go(Player p, String game) {
        if (!allowed(p)) { p.sendMessage("§cJe hebt hier geen toestemming voor."); return; }
        Location spot = null;
        if (Bukkit.getPluginManager().getPlugin("KMCCore") instanceof KMCCore core && core.getArenas() != null) {
            try { spot = core.getArenas().arenaSpot(game, core.getArenas().activeArena(game)); }
            catch (RuntimeException ex) { api.getLogger().warning("tp " + game + ": " + ex); }
        }
        if (games().get(game) instanceof AbstractGamePlugin g && g.lookAround() != null) spot = g.lookAround();     // a game may know a better place
        if (spot == null || spot.getWorld() == null) {
            p.sendMessage("§cDeze game heeft nog geen arena. Stel hem in met het commando van de game, of laat er een bouwen met /kmctest " + game + ".");
            return;
        }
        p.teleport(spot);
        p.sendMessage("§a[KMC] Je bent naar de arena van §e" + game + "§a gebracht. §7(" + spot.getWorld().getName() + ")");
    }
}
