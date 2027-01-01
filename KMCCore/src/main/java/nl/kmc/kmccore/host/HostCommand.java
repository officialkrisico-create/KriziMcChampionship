package nl.kmc.kmccore.host;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.util.MessageUtil;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * {@code /kmchost <info|spawn|setspawn|remove|skin|intro|announce|dialogue|test|skip|enable|disable|reload>},
 * also reachable as {@code /kmc host ...}. Only for {@code kmc.host.admin}. Nothing here touches scores,
 * games or the automation: the host can only speak and be placed.
 */
public final class HostCommand implements TabExecutor {

    private static final List<String> SUBS = new ArrayList<>(List.of("info", "spawn", "setspawn", "remove", "skin", "intro",
            "announce", "dialogue", "test", "stage", "arena", "trailer", "reveal", "personality", "cohost", "voice", "skip", "enable", "disable", "reload"));
    static { SUBS.addAll(HostManager.DEMOS); }

    private final KMCCore plugin;

    public HostCommand(KMCCore plugin) { this.plugin = plugin; }

    private static void msg(CommandSender s, String text) { s.sendMessage(MessageUtil.color(text)); }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("kmc.host.admin")) {
            msg(sender, "&cJe hebt hier geen toestemming voor.");
            return true;
        }
        if (cmd.getName().equalsIgnoreCase("kmc")) {
            if (args.length == 0 || !args[0].equalsIgnoreCase("host")) {
                msg(sender, "&7Gebruik: &e/kmc host <" + String.join("|", SUBS) + ">");
                return true;
            }
            args = Arrays.copyOfRange(args, 1, args.length);
        }
        var host = plugin.getHost();
        if (host == null) { msg(sender, "&cDe host is niet beschikbaar."); return true; }
        String sub = args.length == 0 ? "info" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "info" -> info(sender, host);
            case "spawn" -> {
                if (plugin.getIsland().refuses(sender)) return true;
                var pm = plugin.getPresenter();
                var spot = pm.getSavedSpot();
                if (spot == null) { msg(sender, "&cDe host heeft nog geen plek. Gebruik &e/kmchost setspawn&c."); return true; }
                pm.setSpot(spot);
                msg(sender, "&a[KMC] Host geplaatst op de opgeslagen plek. &7Hij praat pas na &e/kmcauto start&7.");
            }
            case "setspawn" -> {
                if (!(sender instanceof Player p)) { msg(sender, "&cAlleen spelers."); return true; }
                if (plugin.getIsland().refuses(sender)) return true;
                plugin.getPresenter().setSpot(p.getLocation());
                msg(sender, "&a[KMC] Host staat nu op jouw positie. &7Hij praat pas na &e/kmcauto start&7.");
            }
            case "remove" -> msg(sender, plugin.getPresenter().remove() ? "&a[KMC] Host verwijderd." : "&7Er is geen host geplaatst.");
            case "skin" -> {
                if (args.length < 2) { msg(sender, "&cGebruik: /kmchost skin <spelernaam>"); return true; }
                plugin.getPresenter().setSkin(args[1]);
                msg(sender, "&a[KMC] Skin van de host: &e" + args[1]);
            }
            case "intro" -> {
                boolean ok = host.replayIntro(args.length >= 2 ? args[1] : null);
                msg(sender, ok ? "&a[KMC] Introductie wordt afgespeeld." : "&cDie introductie bestaat niet of de host staat uit.");
            }
            case "announce" -> {
                if (args.length < 2) { msg(sender, "&cGebruik: /kmchost announce <bericht>"); return true; }
                String text = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                if (text.length() > 300) { msg(sender, "&cMaximaal 300 tekens."); return true; }
                msg(sender, host.announce(text) ? "&a[KMC] De host zegt het." : "&cDe host staat uit.");
            }
            case "dialogue" -> {
                if (args.length < 2) { msg(sender, "&cGebruik: /kmchost dialogue <naam>"); return true; }
                boolean ok = host.play(args[1], sender instanceof Player p ? p : null);
                msg(sender, ok ? "&a[KMC] Dialoog wordt afgespeeld." : "&cOnbekende dialoog '" + args[1] + "' (of niets te zeggen). &7/kmchost info toont er een paar.");
            }
            case "test" -> {
                boolean ok = host.test(sender instanceof Player p ? p : null);
                if (!ok) msg(sender, "&cDe host staat uit.");
                else if (!plugin.getPresenter().isPlaced()) msg(sender, "&eDe host is nog niet geplaatst: &7/kmchost setspawn. De regels staan nu alleen in je action bar.");
                else msg(sender, "&a[KMC] Testtekst boven het hoofd van de host (alleen voor jou). Er wordt niets aan scores of games veranderd.");
            }
            case "stage" -> stage(sender, args);
            case "arena" -> {
                if (!(sender instanceof Player p)) { msg(sender, "&cAlleen spelers."); return true; }
                if (args.length < 2) { msg(sender, "&cGebruik: /kmchost arena <game>  &7(de host-scène van die game in zijn arena, alleen voor jou)"); return true; }
                String id = args[1].toLowerCase(Locale.ROOT);
                if (plugin.getGameManager().getGame(id) == null) { msg(sender, "&cOnbekende game '" + id + "'."); return true; }
                org.bukkit.Location center = null;
                var arenas = plugin.getArenas();
                if (arenas != null) {
                    try { center = arenas.arenaSpot(id, arenas.activeArena(id)); } catch (Throwable ignored) { }
                }
                if (center == null) center = p.getLocation();
                if (p.getWorld() != center.getWorld()) {
                    p.teleport(center);
                    msg(sender, "&7Je bent naar de arena van &e" + id + "&7 gebracht.");
                }
                boolean ok = host.presentInArena(id, center, List.of(p), () -> msg(sender, "&a[KMC] Host-scène afgelopen."), p);
                msg(sender, ok ? "&a[KMC] De host verschijnt in de arena en presenteert &e" + id + "&a. &7/kmchost skip slaat over."
                        : "&cGeen scène: de host staat uit of is niet geplaatst, host.arena-scene staat uit, er is geen vrije plek (&7/kmchost stage " + id + "&c) of er is niets te zeggen.");
            }
            case "trailer" -> {
                if (args.length < 2) { msg(sender, "&cGebruik: /kmchost trailer <game> [all]  &7(titelkaarten van die game; standaard alleen voor jou)"); return true; }
                String id = args[1].toLowerCase(Locale.ROOT);
                boolean everybody = args.length >= 3 && args[2].equalsIgnoreCase("all");
                int ticks = host.trailer(id, everybody || !(sender instanceof Player) ? null : (Player) sender);
                msg(sender, ticks > 0 ? "&a[KMC] Trailer van &e" + id + "&a speelt (" + (ticks / 20) + " s)." : "&cOnbekende game of niets om te tonen.");
            }
            case "reveal" -> {
                if (args.length < 2) { msg(sender, "&cGebruik: /kmchost reveal <game>  &7(de onthulling van de volgende game, voor iedereen)"); return true; }
                msg(sender, host.reveal(args[1].toLowerCase(Locale.ROOT)) ? "&a[KMC] Onthulling gestart." : "&cOnbekende game, of de host staat uit.");
            }
            case "personality" -> {
                if (args.length < 2) {
                    msg(sender, "&7Persoonlijkheid nu: &e" + host.personalityName() + "&7. Kies uit: &f" + String.join(", ", host.personalityIds()) + ", random, none");
                    return true;
                }
                msg(sender, host.setPersonality(args[1]) ? "&a[KMC] Persoonlijkheid: &e" + host.personalityName() : "&cOnbekende persoonlijkheid. Kies uit: " + String.join(", ", host.personalityIds()) + ", random, none");
            }
            case "cohost" -> {
                String text = args.length >= 2 ? String.join(" ", Arrays.copyOfRange(args, 1, args.length)) : "Ik ben de co-host!";
                msg(sender, host.coHostSay(text) ? "&a[KMC] De co-host zegt het (host.co-host in config.yml bepaalt naam, skin en afstand)." : "&cDe host is niet geplaatst.");
            }
            case "voice" -> {
                msg(sender, "&7Opgenomen stemmen in de pack-map: &f" + host.voiceCount()
                        + "&7. Regels om in te spreken staan in &fplugins/KMCCore/host-voice/lines.txt&7; maak er geluiden van met &ftools/host-voice/generate_host_voice.ps1&7 en bouw daarna de pack (&f/kmcmusic pack build&7).");
            }
            case "skip" -> {
                boolean any = host.skip();
                var auto = plugin.getAutomationManager();
                if (auto != null && auto.skipDemoStage()) any = true;
                if (nl.kmc.kmccore.tournament.WinnerCeremony.isDemo()) { nl.kmc.kmccore.tournament.WinnerCeremony.skip(); any = true; }
                if (nl.kmc.kmccore.tournament.AwardsCeremony.isDemo()) { nl.kmc.kmccore.tournament.AwardsCeremony.skip(); any = true; }
                msg(sender, any ? "&a[KMC] Overgeslagen." : "&7De host zegt op dit moment niets.");
            }
            case "enable" -> {
                host.setEnabled(true);
                msg(sender, "&a[KMC] Host ingeschakeld (tot de volgende herstart; zet host.enabled in config.yml voor altijd).");
            }
            case "disable" -> {
                host.setEnabled(false);
                msg(sender, "&e[KMC] Host uitgeschakeld (tot de volgende herstart; zet host.enabled in config.yml voor altijd).");
            }
            case "reload" -> {
                plugin.reloadConfig();
                host.reload();
                msg(sender, "&a[KMC] Host-configuratie en host.yml herladen. &7" + host.dialogueCount() + " dialogen, "
                        + host.contentWarnings().size() + " waarschuwingen.");
                host.contentWarnings().stream().limit(5).forEach(w -> msg(sender, "&e  ! &7" + w));
            }
            case "lore", "opening", "rules", "teams", "lineup", "start", "results", "standings", "third",
                 "second", "champion", "awards", "podium", "players", "towers", "farewell" -> {
                boolean ok = host.demo(sub, sender instanceof Player p ? p : null);
                msg(sender, ok ? "&a[KMC] De host speelt &e" + sub + "&a (testdata waar echte data ontbreekt, camera en podium alleen als die er zijn). &7/kmchost skip stopt hem."
                        : "&cDat lukt niet: onbekend onderdeel, de dialoog ontbreekt in host.yml, of de host staat uit.");
            }
            default -> msg(sender, "&7Gebruik: &e/kmchost <" + String.join("|", SUBS) + ">");
        }
        return true;
    }

    /** {@code /kmchost stage <game>} = stand where the host must stand in that game's arena; {@code clear}, {@code list}. */
    private void stage(CommandSender sender, String[] args) {
        var pm = plugin.getPresenter();
        if (args.length < 2 || args[1].equalsIgnoreCase("list")) {
            var all = pm.gameStages();
            if (all.isEmpty()) { msg(sender, "&7Geen eigen host-plekken: de host zoekt zelf een plek bij het midden van de arena. &e/kmchost stage <game>&7 zet er een."); return; }
            msg(sender, "&6Host-plekken per game:");
            all.forEach((id, l) -> msg(sender, "&7- &e" + id + " &7bij " + l.getWorld().getName() + " " + l.getBlockX() + "," + l.getBlockY() + "," + l.getBlockZ()));
            return;
        }
        String id = args[1].toLowerCase(Locale.ROOT);
        if (args.length >= 3 && args[2].equalsIgnoreCase("clear")) {
            msg(sender, pm.clearGameStage(id) ? "&a[KMC] Eigen host-plek van &e" + id + "&a gewist: hij zoekt weer zelf een plek." : "&7Er was geen eigen plek voor " + id + ".");
            return;
        }
        if (!(sender instanceof Player p)) { msg(sender, "&cAlleen spelers."); return; }
        if (plugin.getGameManager().getGame(id) == null) { msg(sender, "&cOnbekende game '" + id + "'."); return; }
        pm.setGameStage(id, p.getLocation());
        msg(sender, "&a[KMC] De host staat in de arena van &e" + id + "&a op jouw positie, met jouw kijkrichting. &7Test met /kmchost arena " + id + ".");
    }

    private void info(CommandSender sender, HostManager host) {
        Map<String, String> s = host.status();
        msg(sender, "&6&lKMC Host &7— status: &f" + s.get("state") + " &8| &7KMCAuto: &f" + s.get("kmcauto"));
        msg(sender, "&7Geplaatst: &f" + s.get("placed") + " &8| &7zegt nu: &f" + s.get("speaking")
                + " &8| &7wachtrij: &f" + s.get("queued"));
        msg(sender, "&7Dialogen: &f" + s.get("dialogues") + " &8| &7waarschuwingen in host.yml: &f" + s.get("warnings"));
        msg(sender, "&7De host praat pas automatisch na &e/kmcauto start&7 en stopt zodra KMCAuto eindigt.");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("kmc.host.admin")) return List.of();
        if (cmd.getName().equalsIgnoreCase("kmc")) {
            if (args.length == 1) return filter(List.of("host"), args[0]);
            if (!args[0].equalsIgnoreCase("host")) return List.of();
            args = Arrays.copyOfRange(args, 1, args.length);
        }
        if (args.length == 1) return filter(SUBS, args[0]);
        var host = plugin.getHost();
        if (host == null) return List.of();
        if (args.length == 2 && args[0].equalsIgnoreCase("dialogue")) return filter(host.dialogueIds(), args[1]);
        if (args.length == 3 && args[0].equalsIgnoreCase("stage")) return filter(List.of("clear"), args[2]);
        if (args.length == 3 && args[0].equalsIgnoreCase("trailer")) return filter(List.of("all"), args[2]);
        if (args.length == 2 && args[0].equalsIgnoreCase("personality")) {
            List<String> ids = new ArrayList<>(host.personalityIds());
            ids.addAll(List.of("random", "none"));
            return filter(ids, args[1]);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("intro") || args[0].equalsIgnoreCase("arena")
                || args[0].equalsIgnoreCase("stage") || args[0].equalsIgnoreCase("trailer") || args[0].equalsIgnoreCase("reveal"))) {
            List<String> ids = new ArrayList<>();
            for (var g : plugin.getGameManager().getEnabledGames()) ids.add(g.getId());
            return filter(ids, args[1]);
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
