package nl.kmc.kmccore.commands;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.gui.TeamProfileGui;
import nl.kmc.kmccore.managers.TeamManager;
import nl.kmc.kmccore.util.PlayerNames;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * {@code /kmcteam}: who is in which team. Everybody: {@code list, info, accept, leave}; the captain: {@code invite, captain}; admins:
 * {@code add, remove, move, captain, create, edit, delete}. Dividing everybody at once is {@code /kmcrandomteams}, team chat is {@code /tc}.
 */
public class TeamCommand implements CommandExecutor, TabCompleter {

    private static final List<String> PLAYER = List.of("list", "info", "invite", "accept", "leave", "captain", "logo");
    private static final List<String> ADMIN = List.of("add", "remove", "move", "create", "edit", "delete");

    private final KMCCore plugin;

    public TeamCommand(KMCCore plugin) { this.plugin = plugin; }

    private void say(CommandSender to, String key, Object... args) { plugin.getLanguageManager().send(to, "teams.cmd." + key, args); }

    private boolean usage(CommandSender to, String usage) { say(to, "usage", "/kmcteam " + usage); return true; }

    private static String name(KMCTeam t) { return t.getColor() + t.getDisplayName(); }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String sub = args.length == 0 ? "list" : args[0].toLowerCase();
        if (ADMIN.contains(sub) && !sender.hasPermission("kmc.team.admin")) { say(sender, "no-permission"); return true; }
        TeamManager tm = plugin.getTeamManager();
        switch (sub) {
            case "list" -> {
                say(sender, "list-title");
                for (KMCTeam t : tm.getTeamsSortedByPoints())
                    say(sender, "list-line", name(t), t.getMembers().size(), tm.getMaxPlayersPerTeam(), t.getPoints(), t.getId());
            }
            case "info" -> info(sender, args);
            case "add" -> {
                if (args.length < 3) return usage(sender, "add <speler> <team>");
                KMCTeam t = team(sender, args[2]);
                if (t != null) resolve(sender, args[1], (id, n) -> add(sender, id, n, t));
            }
            case "move" -> {
                if (args.length < 3) return usage(sender, "move <speler> <team>");
                KMCTeam t = team(sender, args[2]);
                if (t == null) return true;
                resolve(sender, args[1], (id, n) -> {
                    if (t.hasMember(id)) { say(sender, "already-in-team", n); return; }
                    if (t.getMembers().size() >= tm.getMaxPlayersPerTeam()) { say(sender, "full", name(t), tm.getMaxPlayersPerTeam()); return; }
                    tm.removePlayerFromTeam(id);
                    add(sender, id, n, t);
                });
            }
            case "remove" -> {
                if (args.length < 2) return usage(sender, "remove <speler>");
                resolve(sender, args[1], (id, n) -> {
                    KMCTeam t = tm.getTeamByPlayer(id);
                    if (t == null) { say(sender, "not-in-team", n); return; }
                    tm.removePlayerFromTeam(id);
                    say(sender, "removed", n, name(t));
                    Player p = Bukkit.getPlayer(id);
                    if (p != null && p != sender) say(p, "removed-you", name(t));
                });
            }
            case "captain" -> captain(sender, args);
            case "invite" -> invite(sender, args);
            case "accept" -> accept(sender);
            case "leave" -> leave(sender);
            case "logo" -> logo(sender, args);
            case "create" -> create(sender, args);
            case "edit" -> edit(sender, args);
            case "delete" -> delete(sender, args);
            default -> { return usage(sender, "<" + String.join("|", subs(sender)) + ">"); }
        }
        return true;
    }

    private KMCTeam team(CommandSender sender, String id) {
        KMCTeam t = plugin.getTeamManager().getTeam(id);
        if (t == null) say(sender, "not-found", id);
        return t;
    }

    private void info(CommandSender sender, String[] args) {
        KMCTeam t;
        if (args.length >= 2) t = team(sender, args[1]);
        else {
            t = sender instanceof Player p ? plugin.getTeamManager().getTeamByPlayer(p.getUniqueId()) : null;
            if (t == null) { usage(sender, "info <team>"); return; }
        }
        if (t == null) return;
        if (sender instanceof Player p) { new TeamProfileGui(plugin, p, t).open(p); return; }
        say(sender, "list-line", name(t), t.getMembers().size(), plugin.getTeamManager().getMaxPlayersPerTeam(), t.getPoints(), t.getId());
        for (UUID id : t.getMembers()) {
            var status = plugin.getTeamManager().statusOf(id);
            sender.sendMessage("  " + PlayerNames.orShort(id) + (t.isCaptain(id) ? " ♛" : "") + " — " + plugin.getLanguageManager().tr(sender, status.key()));
        }
    }

    private void add(CommandSender sender, UUID id, String n, KMCTeam t) {
        plugin.getPlayerDataManager().getOrCreate(id, n);          // needed to remember the team
        switch (plugin.getTeamManager().addPlayerToTeam(id, t.getId())) {
            case OK -> {
                say(sender, "added", n, name(t));
                Player p = Bukkit.getPlayer(id);
                if (p != null && p != sender) say(p, "added-you", name(t));
            }
            case ALREADY_IN_TEAM -> say(sender, "already-in-team", n);
            case TEAM_FULL -> say(sender, "full", name(t), plugin.getTeamManager().getMaxPlayersPerTeam());
            case TEAM_NOT_FOUND -> say(sender, "not-found", t.getId());
        }
    }

    // ── Captain ───────────────────────────────────────────────────────────────

    private void captain(CommandSender sender, String[] args) {
        if (args.length < 2) { usage(sender, "captain <speler>"); return; }
        resolve(sender, args[1], (id, n) -> {
            KMCTeam t = plugin.getTeamManager().getTeamByPlayer(id);
            if (t == null) { say(sender, "not-in-team", n); return; }
            boolean may = sender.hasPermission("kmc.team.admin") || sender instanceof Player p && t.isCaptain(p.getUniqueId());
            if (!may) { say(sender, "captain-only"); return; }
            plugin.getTeamManager().setCaptain(t, id);
            for (UUID m : t.getMembers()) { Player p = Bukkit.getPlayer(m); if (p != null) say(p, "new-captain", n, name(t)); }
            if (!(sender instanceof Player p) || !t.hasMember(p.getUniqueId())) say(sender, "new-captain", n, name(t));
        });
    }

    private void invite(CommandSender sender, String[] args) {
        if (!(sender instanceof Player p)) { say(sender, "players-only"); return; }
        KMCTeam t = plugin.getTeamManager().getTeamByPlayer(p.getUniqueId());
        int seconds = plugin.getConfig().getInt("teams.invite-seconds", 60);
        if (t == null) { say(p, "no-team"); return; }
        if (!t.isCaptain(p.getUniqueId())) { say(p, "captain-only"); return; }
        if (seconds <= 0 || plugin.getTournamentManager().isActive()) { say(p, "locked"); return; }
        if (args.length < 2) { usage(p, "invite <speler>"); return; }
        Player other = Bukkit.getPlayerExact(args[1]);
        if (other == null) { say(p, "not-online", args[1]); return; }
        if (plugin.getTeamManager().getTeamByPlayer(other.getUniqueId()) != null) { say(p, "already-in-team", other.getName()); return; }
        if (t.getMembers().size() >= plugin.getTeamManager().getMaxPlayersPerTeam()) { say(p, "full", name(t), plugin.getTeamManager().getMaxPlayersPerTeam()); return; }
        plugin.getTeamManager().invite(other.getUniqueId(), t, seconds);
        say(p, "invited", other.getName(), seconds);
        var text = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                .deserialize(plugin.getLanguageManager().tr(other, "teams.cmd.invitation", p.getName(), name(t), seconds));
        other.sendMessage(text.clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/kmcteam accept")));
        other.playSound(other.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.2f);
    }

    private void accept(CommandSender sender) {
        if (!(sender instanceof Player p)) { say(sender, "players-only"); return; }
        KMCTeam t = plugin.getTeamManager().getTeam(plugin.getTeamManager().takeInvite(p.getUniqueId()));
        if (t == null) { say(p, "no-invite"); return; }
        if (plugin.getTournamentManager().isActive()) { say(p, "locked"); return; }
        add(p, p.getUniqueId(), p.getName(), t);
        if (!t.hasMember(p.getUniqueId())) return;
        for (UUID m : t.getMembers()) { Player o = Bukkit.getPlayer(m); if (o != null && o != p) say(o, "joined", p.getName()); }
    }

    /** The captain draws the logo of his team; an admin may draw or wipe that of any team. */
    private void logo(CommandSender sender, String[] args) {
        boolean admin = sender.hasPermission("kmc.team.admin");
        KMCTeam t = args.length > 1 && admin ? team(sender, args[1]) : sender instanceof Player p ? plugin.getTeamManager().getTeamByPlayer(p.getUniqueId()) : null;
        if (t == null) { if (args.length < 2 || !admin) say(sender, "no-team"); return; }
        if (!admin && !t.isCaptain(((Player) sender).getUniqueId())) { say(sender, "captain-only"); return; }
        if (args.length > 2 && args[2].equalsIgnoreCase("reset")) { plugin.getTeamLogos().set(t, null); say(sender, "logo-reset", name(t)); return; }
        if (!(sender instanceof Player p)) { say(sender, "players-only"); return; }
        new nl.kmc.kmccore.style.LogoGui(plugin, t).open(p);
    }

    private void leave(CommandSender sender) {
        if (!(sender instanceof Player p)) { say(sender, "players-only"); return; }
        KMCTeam t = plugin.getTeamManager().getTeamByPlayer(p.getUniqueId());
        if (t == null) { say(p, "no-team"); return; }
        if (plugin.getTournamentManager().isActive() || plugin.getConfig().getInt("teams.invite-seconds", 60) <= 0) { say(p, "locked"); return; }
        plugin.getTeamManager().removePlayerFromTeam(p.getUniqueId());
        say(p, "removed-you", name(t));
        for (UUID m : t.getMembers()) { Player o = Bukkit.getPlayer(m); if (o != null) say(o, "left", p.getName()); }
    }

    // ── Create, edit, delete ──────────────────────────────────────────────────

    private ChatColor color(CommandSender sender, String s) {
        try {
            ChatColor c = ChatColor.valueOf(s.toUpperCase());
            if (c.isColor()) return c;
        } catch (IllegalArgumentException ignored) { }
        say(sender, "bad-color", s, String.join(", ", colors()));
        return null;
    }

    private static List<String> colors() { return Arrays.stream(ChatColor.values()).filter(ChatColor::isColor).map(ChatColor::name).toList(); }

    private void create(CommandSender sender, String[] args) {
        if (args.length < 4) { usage(sender, "create <id> <kleur> <naam>"); return; }
        ChatColor c = color(sender, args[2]);
        if (c == null) return;
        String id = args[1].toLowerCase();
        if (!id.matches("[a-z0-9_-]{2,32}")) { say(sender, "bad-id", id); return; }
        KMCTeam t = plugin.getTeamManager().createTeam(id, String.join(" ", Arrays.copyOfRange(args, 3, args.length)), c, c);
        if (t == null) say(sender, "exists", id);
        else say(sender, "created", name(t), id);
    }

    private void edit(CommandSender sender, String[] args) {
        if (args.length < 4) { usage(sender, "edit <team> <name|color> <waarde>"); return; }
        KMCTeam t = team(sender, args[1]);
        if (t == null) return;
        if (args[2].equalsIgnoreCase("name")) plugin.getTeamManager().editTeam(t, String.join(" ", Arrays.copyOfRange(args, 3, args.length)), null);
        else if (args[2].equalsIgnoreCase("color")) {
            ChatColor c = color(sender, args[3]);
            if (c == null) return;
            plugin.getTeamManager().editTeam(t, null, c);
        } else { usage(sender, "edit <team> <name|color> <waarde>"); return; }
        say(sender, "edited", name(t));
    }

    private void delete(CommandSender sender, String[] args) {
        if (args.length < 2) { usage(sender, "delete <team> [confirm]"); return; }
        KMCTeam t = team(sender, args[1]);
        if (t == null) return;
        if (!t.getMembers().isEmpty() && (args.length < 3 || !args[2].equalsIgnoreCase("confirm"))) {
            say(sender, "delete-confirm", name(t), t.getMembers().size(), t.getId());
            return;
        }
        plugin.getTeamManager().deleteTeam(t.getId());
        say(sender, "deleted", name(t));
    }

    // ── Names ─────────────────────────────────────────────────────────────────

    /**
     * Finds a player by name, also one who has never been on this server: then the Mojang profile is looked up in the background, so it is
     * the same account when they join later.
     */
    private void resolve(CommandSender sender, String name, java.util.function.BiConsumer<UUID, String> then) {
        Player online = Bukkit.getPlayerExact(name);
        OfflinePlayer cached = online != null ? online : Bukkit.getOfflinePlayerIfCached(name);
        if (cached != null) { then.accept(cached.getUniqueId(), cached.getName() != null ? cached.getName() : name); return; }
        say(sender, "looking-up", name);
        Bukkit.createProfile(name).update().whenComplete((p, ex) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (ex != null || p == null || p.getId() == null) say(sender, "unknown-player", name);
            else then.accept(p.getId(), p.getName() != null ? p.getName() : name);
        }));
    }

    private static List<String> subs(CommandSender s) {
        List<String> out = new ArrayList<>(PLAYER);
        if (s.hasPermission("kmc.team.admin")) out.addAll(ADMIN);
        return out;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        if (args.length == 1) return Completions.match(args[0], subs(s));
        String sub = args[0].toLowerCase();
        if (ADMIN.contains(sub) && !s.hasPermission("kmc.team.admin")) return List.of();
        List<String> teams = plugin.getTeamManager().getAllTeams().stream().map(KMCTeam::getId).toList();
        String last = args[args.length - 1];
        return switch (sub + args.length) {
            case "add2", "remove2", "move2", "captain2", "invite2" -> Completions.players(last);
            case "add3", "move3", "info2", "delete2", "edit2" -> Completions.match(last, teams);
            case "logo2" -> s.hasPermission("kmc.team.admin") ? Completions.match(last, teams) : List.of();
            case "logo3" -> s.hasPermission("kmc.team.admin") ? Completions.match(last, List.of("reset")) : List.of();
            case "create3" -> Completions.match(last, colors());
            case "edit3" -> Completions.match(last, List.of("name", "color"));
            case "edit4" -> args[2].equalsIgnoreCase("color") ? Completions.match(last, colors()) : List.of();
            case "delete3" -> Completions.match(last, List.of("confirm"));
            default -> List.of();
        };
    }
}
