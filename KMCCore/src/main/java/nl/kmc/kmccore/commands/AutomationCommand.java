package nl.kmc.kmccore.commands;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.managers.AutomationManager;
import nl.kmc.kmccore.util.MessageUtil;
import org.bukkit.command.*;

import java.util.List;
import java.util.logging.Level;
import java.util.stream.Collectors;

/**
 * /kmcauto &lt;start|stop|pause|resume|status|endgame&gt;
 *
 * <p>HARDENED VERSION:
 * <ul>
 *   <li>All command logic wrapped in try/catch — exceptions are logged
 *       with full stack trace + reported to the sender, instead of
 *       Paper's truncated "Unhandled exception" message</li>
 *   <li>{@code start} eagerly warms up state that previously lazy-init'd
 *       on first use (which caused the "errors first time, works second
 *       time" pattern)</li>
 *   <li>Friendlier error messages so admins know what went wrong</li>
 * </ul>
 */
public class AutomationCommand implements CommandExecutor, TabCompleter {

    private final KMCCore plugin;

    public AutomationCommand(KMCCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        try {
            return handle(sender, args);
        } catch (Exception e) {
            // Surface the real cause so we can debug — Paper otherwise
            // truncates the stack to just "Unhandled exception".
            plugin.getLogger().log(Level.SEVERE,
                    "/kmcauto " + (args.length > 0 ? args[0] : "") + " failed", e);
            sender.sendMessage(MessageUtil.color(
                    "&c[KMC] Fout bij /kmcauto: " + e.getClass().getSimpleName()
                            + (e.getMessage() != null ? " — " + e.getMessage() : "")));
            sender.sendMessage(MessageUtil.color(
                    "&7Zie de console voor de volledige stack trace."));
            return true;
        }
    }

    private boolean handle(CommandSender sender, String[] args) {
        if (!sender.hasPermission("kmc.automation.admin")) {
            sender.sendMessage(MessageUtil.get("no-permission"));
            return true;
        }
        if (args.length == 0) { usage(sender); return true; }

        AutomationManager am = plugin.getAutomationManager();
        if (am == null) {
            sender.sendMessage(MessageUtil.color("&c[KMC] AutomationManager niet beschikbaar."));
            return true;
        }

        switch (args[0].toLowerCase()) {

            case "start" -> {
                if (am.isRunning() || am.isCeremonyActive()) {
                    sender.sendMessage(MessageUtil.color("&c[KMC] Automatisering draait al."));
                    return true;
                }
                boolean force = args.length >= 2 && args[1].equalsIgnoreCase("force");
                // 'force' is the scripted/no-menu escape hatch (also skips validation);
                // a plain start from a player opens the setup menu first.
                if (!force && sender instanceof org.bukkit.entity.Player p) {
                    new nl.kmc.kmccore.gui.AutomationSetupGui(plugin, viewer -> doStart(viewer, false)).open(p);
                    return true;
                }
                doStart(sender, force);
            }

            case "stop" -> {
                am.stop();
                sender.sendMessage(MessageUtil.color("&c[KMC] Automatisering gestopt."));
            }

            case "skip" -> {
                if (am.skipCeremony())
                    sender.sendMessage(MessageUtil.color("&a[KMC] Openingspresentatie overgeslagen."));
                else if (am.skipMidBreak())
                    sender.sendMessage(MessageUtil.color("&a[KMC] Pauze overgeslagen."));
                else if (am.skipReadyCheck())
                    sender.sendMessage(MessageUtil.color("&a[KMC] Ready-check overgeslagen."));
                else if (nl.kmc.kmccore.tournament.EventEndSequence.skip())
                    sender.sendMessage(MessageUtil.color("&a[KMC] Onderdeel van de afsluiting overgeslagen."));
                else
                    sender.sendMessage(MessageUtil.color("&c[KMC] Er valt nu niets over te slaan."));
            }

            case "pause" -> {
                boolean now = am.requestPause();
                sender.sendMessage(MessageUtil.color(now
                        ? "&e[KMC] Toernooi gepauzeerd. Hervatten: &f/resume"
                        : "&e[KMC] Pauze staat klaar: het toernooi pauzeert zodra deze game voorbij is."));
            }

            case "resume" -> {
                am.resume();
                sender.sendMessage(MessageUtil.color("&a[KMC] Toernooi hervat."));
            }

            case "preset" -> handlePreset(sender, am, args);

            case "games" -> {
                if (am.isRunning()) {
                    sender.sendMessage(MessageUtil.color("&c[KMC] Pas het aantal games aan vóór de start (of stop eerst)."));
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage(MessageUtil.color("&7Games dit toernooi: &e" + am.getTotalGames()
                            + " &7| gebruik: &e/kmcauto games <aantal>"));
                    return true;
                }
                int n;
                try { n = Integer.parseInt(args[1]); }
                catch (NumberFormatException e) { sender.sendMessage(MessageUtil.get("invalid-number")); return true; }
                if (n < 1 || n > 40) { sender.sendMessage(MessageUtil.color("&cKies een getal tussen 1 en 40.")); return true; }
                int rounds = plugin.getDirector().presets().applyGameCount(n);
                sender.sendMessage(MessageUtil.color("&a[KMC] " + n + " games in " + rounds + " rondes. "
                        + "&7Geschatte duur: &e" + nl.kmc.kmccore.director.TimeBudget.forCurrent(plugin, n).format()));
            }

            case "time" -> {
                int n = args.length >= 2 ? parseIntOr(args[1], am.getTotalGames()) : am.getTotalGames();
                var est = nl.kmc.kmccore.director.TimeBudget.forCurrent(plugin, n);
                sender.sendMessage(MessageUtil.color("&6[KMC] Tijdsbegroting voor &e" + n + " &6games: &e" + est.format()
                        + " &7(" + est.rounds() + " rondes)"));
                for (var line : est.lines())
                    sender.sendMessage(MessageUtil.color("  &7" + line.label() + ": &f"
                            + nl.kmc.kmccore.director.TimeBudget.format(line.seconds())));
            }

            case "recover" -> {
                String game = am.recoverableGameId();
                String err = am.recoverAfterCrash();
                sender.sendMessage(MessageUtil.color(err == null
                        ? "&a[KMC] Hersteld: de punten staan weer zoals vóór " + game + " en die game wordt opnieuw gespeeld."
                        : "&c[KMC] " + err));
            }

            case "discord" -> sender.sendMessage(MessageUtil.color(plugin.getDiscordHook().postTest()
                    ? "&a[KMC] Testbericht naar Discord gestuurd."
                    : "&c[KMC] Discord staat uit: zet discord.enabled op true en vul discord.webhook-url in (config.yml van KMCCore), daarna /kmcauto discord."));

            case "discard" -> sender.sendMessage(MessageUtil.color(am.discardRecovery()
                    ? "&7[KMC] De onderbroken game is vergeten; de punten blijven zoals ze nu zijn."
                    : "&7Er was geen onderbroken game."));

            case "rerun" -> {
                String err = am.rerunLastGame();
                sender.sendMessage(MessageUtil.color(err == null
                        ? "&a[KMC] Laatste game wordt opnieuw gespeeld (punten teruggedraaid)."
                        : "&c[KMC] " + err));
            }

            case "dryrun" -> {
                var dir = plugin.getDirector();
                if (args.length >= 2 && args[1].equalsIgnoreCase("stop")) {
                    sender.sendMessage(MessageUtil.color(dir.stopDryRun()
                            ? "&e[KMC] Dry-run gestopt." : "&7Er draait geen dry-run."));
                } else if (args.length < 2) {
                    sender.sendMessage(MessageUtil.color("&cGebruik: /kmcauto dryrun <game|stop>"));
                } else {
                    String err = dir.startDryRun(args[1].toLowerCase());
                    if (err != null) sender.sendMessage(MessageUtil.color("&c[KMC] " + err));
                }
            }

            case "finale" -> {
                var cfg = plugin.getConfig();
                if (args.length >= 2 && (args[1].equalsIgnoreCase("on") || args[1].equalsIgnoreCase("off"))) {
                    cfg.set("automation.finale.enabled", args[1].equalsIgnoreCase("on"));
                    plugin.saveConfig();
                }
                sender.sendMessage(MessageUtil.color("&6[KMC] Finale: "
                        + (cfg.getBoolean("automation.finale.enabled", true) ? "&aaan" : "&7uit")
                        + " &7(game: &e" + cfg.getString("automation.finale.game", "-")
                        + "&7) — &e/kmcauto finale on|off"));
            }

            case "director", "gui" -> {
                if (sender instanceof org.bukkit.entity.Player p) new nl.kmc.kmccore.gui.DirectorGui(plugin).open(p);
                else sender.sendMessage(MessageUtil.color("&cAlleen voor spelers."));
            }

            case "status" -> {
                AutomationManager.State state = am.getState();
                sender.sendMessage(MessageUtil.color("&6[KMC] Status: &e" + state.name()
                        + (am.isCeremonyActive() ? " &7(openingspresentatie bezig — &e/kmcauto skip&7 om over te slaan)" : "")));
                if (am.isRunning()) {
                    sender.sendMessage(MessageUtil.color("&7Countdown: &e"
                            + am.getCountdownSeconds() + "s"));
                    sender.sendMessage(MessageUtil.color("&7Ronde: &e"
                            + plugin.getTournamentManager().getCurrentRound()
                            + " &7/ &e" + plugin.getTournamentManager().getTotalRounds()));
                    sender.sendMessage(MessageUtil.color("&7Multiplier: &e×"
                            + plugin.getTournamentManager().getMultiplier()));
                    var game = plugin.getGameManager().getActiveGame();
                    sender.sendMessage(MessageUtil.color("&7Actieve game: &e"
                            + (game != null ? game.getDisplayName() : "Geen")));
                    sender.sendMessage(MessageUtil.color("&7Games: &e" + am.getGamesPlayedTotal()
                            + "&7/&e" + am.getTotalGames()
                            + (am.isFinalePhase() ? " &6(FINALE)" : "")
                            + (am.isPauseQueued() ? " &e(pauze na deze game)" : "")));
                }
            }

            case "endgame" -> {
                String winner = args.length >= 2 ? args[1] : "?";
                if (plugin.getGameManager().stopGame(winner)) {
                    am.onGameEnd(winner);
                    sender.sendMessage(MessageUtil.color("&a[KMC] Game beëindigd. Tussenpauze gestart."));
                } else {
                    sender.sendMessage(MessageUtil.color("&c[KMC] Geen actieve game om te beëindigen."));
                }
            }

            case "schedule" -> handleSchedule(sender, am, args);

            default -> usage(sender);
        }
        return true;
    }

    /**
     * The actual start logic — shared by a plain console/force start and by
     * the "Start Tournament Now" button in {@link nl.kmc.kmccore.gui.AutomationSetupGui}.
     */
    private void doStart(CommandSender sender, boolean force) {
        // ── Tournament start protection (EVS) ─────────────────────────
        // Block on critical validation issues unless 'force' is given.
        java.util.List<String> critical = ValidateCommand.criticalIssues(plugin);
        if (!critical.isEmpty() && !force) {
            sender.sendMessage(MessageUtil.color("&c&l⚠ Tournament Validation Failed"));
            sender.sendMessage(MessageUtil.color("&c" + critical.size() + " kritieke problemen gevonden:"));
            critical.stream().limit(8).forEach(i ->
                    sender.sendMessage(MessageUtil.color("&7 - &f" + i)));
            if (critical.size() > 8)
                sender.sendMessage(MessageUtil.color("&7   ...en nog " + (critical.size() - 8) + " meer."));
            sender.sendMessage(MessageUtil.color("&7Open &e/kmcvalidate &7voor details, of"));
            sender.sendMessage(MessageUtil.color("&7gebruik &e/kmcauto start force &7om toch te starten."));
            return;
        }
        if (force && !critical.isEmpty())
            sender.sendMessage(MessageUtil.color("&e[KMC] Geforceerde start ondanks " + critical.size() + " problemen."));

        AutomationManager am = plugin.getAutomationManager();
        if (am.isRunning()) {
            sender.sendMessage(MessageUtil.color("&c[KMC] Automatisering draait al."));
            return;
        }

        // Eager warmup — touches every manager that AutomationManager
        // might lazy-resolve, so the first call doesn't NPE.
        warmup(sender);

        if (!plugin.getTournamentManager().isActive()) {
            plugin.getTournamentManager().start();
        }
        am.start();

        // Reset HealthMonitor's hang-check baseline so it doesn't
        // think the tournament is hung the moment it starts
        try {
            if (plugin.getHealthMonitor() != null) {
                plugin.getHealthMonitor().notifyAutomationStarted();
            }
        } catch (Throwable ignored) { /* older builds don't have the method */ }

        sender.sendMessage(MessageUtil.color("&a[KMC] Automatisering gestart!"));
    }

    /**
     * Touches every manager AutomationManager might use, so any lazy
     * initialization happens here in a controlled context (where we
     * can log + report) rather than blowing up halfway through start().
     */
    private void warmup(CommandSender sender) {
        try {
            // Touch core managers
            plugin.getTeamManager();
            plugin.getPlayerDataManager();
            plugin.getGameManager().getAllGames();   // forces config-loaded games
            plugin.getTournamentManager();
            plugin.getPointsManager();
            plugin.getScoreboardManager();
            plugin.getTabListManager();
            // Touch megapatch managers (defensive — these might not exist
            // on older builds; ignore if methods missing)
            try { plugin.getBossBarLeaderboard(); } catch (Throwable ignored) {}
            try { plugin.getHealthMonitor();      } catch (Throwable ignored) {}
            try { plugin.getDiscordHook();        } catch (Throwable ignored) {}
            // API itself
            plugin.getApi();
        } catch (Throwable t) {
            plugin.getLogger().log(Level.WARNING, "Warmup hit a problem (continuing anyway)", t);
            sender.sendMessage(MessageUtil.color(
                    "&e[KMC] Waarschuwing tijdens warmup: " + t.getClass().getSimpleName()));
        }
    }

    /**
     * /kmcauto schedule &lt;HH:mm | in &lt;minutes&gt; | cancel | status&gt;
     *
     * <p>Schedules the whole ceremony + automation flow to auto-start at a
     * given clock time (server local time), a relative delay, or shows/cancels
     * the current schedule.
     */
    private void handleSchedule(CommandSender sender, AutomationManager am, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(MessageUtil.color("&cGebruik: /kmcauto schedule <HH:mm | in <minuten> | cancel | status>"));
            return;
        }
        String sub = args[1].toLowerCase();

        switch (sub) {
            case "cancel" -> {
                am.cancelScheduledStart();
                sender.sendMessage(MessageUtil.color("&a[KMC] Geplande start geannuleerd."));
            }
            case "status" -> {
                if (!am.hasScheduledStart()) { sender.sendMessage(MessageUtil.color("&7Geen start gepland.")); return; }
                long secs = am.scheduledStartInMs() / 1000;
                sender.sendMessage(MessageUtil.color("&6[KMC] Toernooi start over &e"
                        + (secs / 60) + "m " + (secs % 60) + "s&6."));
            }
            case "in" -> {
                if (args.length < 3) { sender.sendMessage(MessageUtil.color("&cGebruik: /kmcauto schedule in <minuten>")); return; }
                double minutes;
                try { minutes = Double.parseDouble(args[2]); }
                catch (NumberFormatException e) { sender.sendMessage(MessageUtil.get("invalid-number")); return; }
                if (minutes <= 0) { sender.sendMessage(MessageUtil.color("&cMoet groter dan 0 zijn.")); return; }
                long ticks = (long) (minutes * 60 * 20);
                am.scheduleStart(ticks);
                sender.sendMessage(MessageUtil.color("&a[KMC] Toernooi gepland over &e" + minutes + " minuten&a."));
            }
            default -> {
                // Parse as HH:mm clock time (server local), next occurrence.
                java.time.LocalTime target;
                try {
                    String[] hm = sub.split(":");
                    target = java.time.LocalTime.of(Integer.parseInt(hm[0]), Integer.parseInt(hm[1]));
                } catch (Exception e) {
                    sender.sendMessage(MessageUtil.color("&cOngeldige tijd. Gebruik HH:mm, bv. 20:00."));
                    return;
                }
                java.time.LocalDateTime now = java.time.LocalDateTime.now();
                java.time.LocalDateTime when = now.toLocalDate().atTime(target);
                if (!when.isAfter(now)) when = when.plusDays(1); // already passed → tomorrow
                long delayMs = java.time.Duration.between(now, when).toMillis();
                long ticks = delayMs / 50L;
                am.scheduleStart(ticks);
                sender.sendMessage(MessageUtil.color("&a[KMC] Toernooi gepland om &e"
                        + when.toLocalTime() + "&a (" + (delayMs / 60000) + " min vanaf nu)."));
            }
        }
    }

    private static int parseIntOr(String s, int def) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return def; }
    }

    /** /kmcauto preset [list | show <naam> | apply <naam> | save <naam>] */
    private void handlePreset(CommandSender sender, AutomationManager am, String[] args) {
        var presets = plugin.getDirector().presets();
        String sub = args.length >= 2 ? args[1].toLowerCase() : "list";
        switch (sub) {
            case "list" -> {
                sender.sendMessage(MessageUtil.color("&6[KMC] Presets: &e" + String.join("&7, &e", presets.names())));
                sender.sendMessage(MessageUtil.color("&7Gebruik &e/kmcauto preset show|apply|save <naam>"));
            }
            case "show" -> {
                if (args.length < 3 || !presets.exists(args[2])) { sender.sendMessage(MessageUtil.color("&cOnbekende preset.")); return; }
                presets.describe(args[2]).forEach(line -> sender.sendMessage(MessageUtil.color(line)));
            }
            case "apply" -> {
                if (am.isRunning() || am.isCeremonyActive()) {
                    sender.sendMessage(MessageUtil.color("&c[KMC] Een preset kan alleen vóór de start worden toegepast."));
                    return;
                }
                if (args.length < 3 || !presets.exists(args[2])) { sender.sendMessage(MessageUtil.color("&cOnbekende preset. &7/kmcauto preset list")); return; }
                List<String> report = new java.util.ArrayList<>();
                presets.apply(args[2], report);
                report.forEach(line -> sender.sendMessage(MessageUtil.color("&6[KMC] " + line)));
                var est = nl.kmc.kmccore.director.TimeBudget.forCurrent(plugin, am.getTotalGames());
                sender.sendMessage(MessageUtil.color("&7Geschatte duur: &e" + est.format()));
            }
            case "save" -> {
                if (args.length < 3) { sender.sendMessage(MessageUtil.color("&cGebruik: /kmcauto preset save <naam>")); return; }
                presets.saveCurrent(args[2]);
                sender.sendMessage(MessageUtil.color("&a[KMC] Huidige instellingen opgeslagen als preset &e" + args[2].toLowerCase()));
            }
            case "delete" -> {
                if (args.length < 3) { sender.sendMessage(MessageUtil.color("&cGebruik: /kmcauto preset delete <naam>")); return; }
                sender.sendMessage(MessageUtil.color(presets.delete(args[2])
                        ? "&a[KMC] Preset &e" + args[2].toLowerCase() + "&a verwijderd."
                        : "&cOnbekende preset."));
            }
            default -> sender.sendMessage(MessageUtil.color("&cGebruik: /kmcauto preset [list|show|apply|save|delete] <naam>"));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] args) {
        if (args.length == 1)
            return List.of("start","stop","skip","pause","resume","status","endgame","schedule",
                            "preset","games","time","rerun","recover","discard","discord","dryrun","finale","director")
                    .stream().filter(o -> o.startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        if (args.length == 2 && args[0].equalsIgnoreCase("schedule"))
            return List.of("in","cancel","status","20:00").stream()
                    .filter(o -> o.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
        if (args.length == 2 && args[0].equalsIgnoreCase("preset"))
            return List.of("list","show","apply","save").stream()
                    .filter(o -> o.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
        if (args.length == 3 && args[0].equalsIgnoreCase("preset"))
            return plugin.getDirector().presets().names().stream()
                    .filter(o -> o.startsWith(args[2].toLowerCase())).collect(Collectors.toList());
        if (args.length == 2 && args[0].equalsIgnoreCase("dryrun")) {
            List<String> ids = new java.util.ArrayList<>(
                    plugin.getGameManager().getAllGames().stream().map(g -> g.getId()).toList());
            ids.add("stop");
            return ids.stream().filter(o -> o.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("finale"))
            return List.of("on","off").stream().filter(o -> o.startsWith(args[1].toLowerCase())).collect(Collectors.toList());
        return List.of();
    }

    private void usage(CommandSender s) {
        s.sendMessage(MessageUtil.color("&cGebruik: /kmcauto <start|stop|skip|pause|resume|status|endgame|schedule"
                + "|preset|games|time|rerun|dryrun|finale|director>"));
    }
}