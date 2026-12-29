package nl.kmc.kmccore.gui;

import static nl.kmc.kmccore.lang.Texts.t;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.director.PresetManager;
import nl.kmc.kmccore.director.TimeBudget;
import nl.kmc.kmccore.managers.AutomationManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * The event director's panel ({@code /kmcdirector}): see where the tournament is and steer it live —
 * skip, pause, rerun, round, emergency stop — without typing commands.
 */
public final class DirectorGui extends Gui {

    private static final int SLOT_GAMES = 29;

    private final KMCCore plugin;
    /** Two-step confirmation for destructive actions (rerun, stop). */
    private String confirming;

    public DirectorGui(KMCCore plugin) {
        super(t("&1&lKMC Regie — Director"), 6);
        this.plugin = plugin;
        render();
    }

    private void render() {
        inventory.clear();
        clearActions();

        var am = plugin.getAutomationManager();
        var tm = plugin.getTournamentManager();
        var dir = plugin.getDirector();
        boolean idle = am.getState() == AutomationManager.State.IDLE;

        // ── Status ──────────────────────────────────────────────────────────
        var game = plugin.getGameManager().getActiveGame();
        var est = TimeBudget.forCurrent(plugin, am.getTotalGames());
        set(4, item(Material.NETHER_STAR, t("&6&lStatus: &e{0}", am.getState().name()),
                t("&7Ronde: &e{0}&7/&e{1} &7| Multiplier: &e×{2}", tm.getCurrentRound(), tm.getTotalRounds(), tm.getMultiplier()),
                t("&7Games: &e{0}&7/&e{1}", am.getGamesPlayedTotal(), am.getTotalGames()),
                t("&7Actieve game: &e{0}", (game != null ? game.getDisplayName() : "geen")),
                t("&7Geschatte totale duur: &e{0}", est.format()),
                am.isPauseQueued() ? t("&e⏸ Pauze staat klaar na deze game") : "",
                dir.isFrozen() ? t("&c⏸ Noodpauze actief") : ""));

        // ── Flow ────────────────────────────────────────────────────────────
        button(10, item(Material.FEATHER, t("&a&lSkip wachttijd"),
                        t("&7Slaat de huidige pauze, stemronde,"),
                        t("&7aftelling of ready-check over.")),
                p -> {
                    String what = am.skipWait();
                    p.sendMessage(what != null ? t("§a[KMC] Overgeslagen: {0}", what) : t("§7[KMC] Er is niets om over te slaan."));
                    refresh(p);
                });

        button(12, item(Material.REDSTONE, t("&e&lSkip game (geen punten)"),
                        t("&7Beëindigt de huidige game zonder uitslag"),
                        t("&7en gaat door naar de volgende."),
                        confirming("skipgame")),
                p -> confirmThen(p, "skipgame", () -> {
                    if (!plugin.getGameManager().forceSkipCurrentGame())
                        p.sendMessage(t("§c[KMC] Er is geen actieve game."));
                }));

        String rerun = am.getRerunnableGameId();
        button(14, item(Material.CLOCK, t("&b&lRerun laatste game"),
                        t("&7Draait punten en stand terug naar vlak"),
                        t("&7vóór de game en speelt hem opnieuw."),
                        rerun != null ? t("&7Game: &e{0}", rerun) : t("&cNog geen game gestart"),
                        confirming("rerun")),
                p -> confirmThen(p, "rerun", () -> {
                    String err = am.rerunLastGame();
                    if (err != null) p.sendMessage(t("§c[KMC] {0}", err));
                }));

        boolean paused = am.getState() == AutomationManager.State.PAUSED;
        button(16, item(paused ? Material.LIME_DYE : Material.ORANGE_DYE,
                        paused ? t("&a&l▶ Hervat toernooi") : t("&6&l⏸ Pauzeer toernooi"),
                        paused ? t("&7Het toernooi staat stil.") : t("&7Pauzeert nu (tussen games) of direct na deze game.")),
                p -> {
                    if (paused) am.resume(); else am.requestPause();
                    refresh(p);
                });

        button(20, item(dir.isFrozen() ? Material.LIME_CONCRETE : Material.RED_CONCRETE,
                        dir.isFrozen() ? t("&a&l▶ Noodpauze opheffen") : t("&c&l⏸ Noodpauze (iedereen stil)"),
                        t("&7Bevriest alle spelers ter plekke."),
                        t("&8Let op: de timers van een lopende game lopen door.")),
                p -> { dir.setFrozen(!dir.isFrozen()); refresh(p); });

        button(22, item(Material.EXPERIENCE_BOTTLE, t("&d&lRonde: &e{0}&7/&e{1}", tm.getCurrentRound(), tm.getTotalRounds()),
                        t("&7Multiplier nu: &e×{0}", tm.getMultiplier()),
                        "",
                        t("&aLinks&7: ronde +1   &cRechts&7: ronde -1")),
                null);

        // ── Setup (only before the start) ────────────────────────────────────
        if (idle) {
            set(SLOT_GAMES, item(Material.PAPER, t("&f&lAantal games: &e{0}", am.getTotalGames()),
                    t("&7Rondes: &e{0}", PresetManager.roundsFor(am.getTotalGames(), Math.max(1, plugin.getConfig().getInt("automation.games-per-round", 2)))),
                    t("&7Geschatte duur: &e{0}", est.format()),
                    "",
                    t("&aLinks&7: +1   &cRechts&7: -1")));

            List<String> names = plugin.getDirector().presets().names();
            for (int i = 0; i < Math.min(9, names.size()); i++) {
                String name = names.get(i);
                List<String> lore = new ArrayList<>();
                for (String line : plugin.getDirector().presets().describe(name)) lore.add(line);
                lore.add("");
                lore.add(t("&eKlik om toe te passen"));
                button(36 + i, item(Material.BOOK, t("&b&lPreset: &f{0}", name), lore.toArray(new String[0])),
                        p -> {
                            List<String> report = new ArrayList<>();
                            plugin.getDirector().presets().apply(name, report);
                            report.forEach(l -> p.sendMessage(nl.kmc.kmccore.util.MessageUtil.color(t("&6[KMC] {0}", l))));
                            refresh(p);
                        });
            }
            button(44, item(Material.NETHER_STAR, t("&a&lMaak een preset"),
                            t("&7Slaat je huidige instellingen op"),
                            t("&7onder een naam die je typt.")),
                    p -> plugin.getChatInput().await(p, t("Hoe moet de preset heten? (één woord)"), text -> {
                        String pn = text.trim().toLowerCase().replaceAll("[^a-z0-9_-]", "");
                        if (!pn.isEmpty()) {
                            plugin.getDirector().presets().saveCurrent(pn);
                            p.sendMessage(nl.kmc.kmccore.util.MessageUtil.color(t("&a[KMC] Preset &e{0}&a gemaakt.", pn)));
                        }
                        refresh(p);
                    }));
        } else {

            set(SLOT_GAMES, item(Material.PAPER, t("&f&lAantal games: &e{0}", am.getTotalGames()),
                    t("&8Alleen aan te passen vóór de start.")));
        }

        // ── Checklist / stop ────────────────────────────────────────────────
        button(45, item(Material.WRITABLE_BOOK, t("&a&lEvent-checklist"),
                        t("&7Is alles klaar? Arena's, teams"),
                        t("&7en dry-runs.")),
                p -> new ValidationCenterGui(plugin).open(p));

        button(49, item(Material.TNT, t("&4&lNOODSTOP automatisering"),
                        t("&7Stopt de automatisering en de lopende game"),
                        t("&7en brengt iedereen terug naar de lobby."),
                        confirming("stop")),
                p -> confirmThen(p, "stop", () -> {
                    am.stop();
                    p.sendMessage(t("§c[KMC] Automatisering gestopt."));
                }));

        button(53, item(Material.BARRIER, t("&c&lSluiten")), Player::closeInventory);

        fillEmpty();
    }

    private String confirming(String key) {
        return key.equals(confirming) ? t("&c&lKlik nogmaals om te bevestigen!") : t("&8(vraagt om bevestiging)");
    }

    private void confirmThen(Player p, String key, Runnable action) {
        if (key.equals(confirming)) {
            confirming = null;
            action.run();
            refresh(p);
        } else {
            confirming = key;
            refresh(p);
        }
    }

    private void refresh(Player p) {
        render();
        p.updateInventory();
    }

    @Override
    public void handleClick(Player p, int slot, boolean rightClick) {
        var tm = plugin.getTournamentManager();
        if (slot == 22) {
            int next = tm.getCurrentRound() + (rightClick ? -1 : 1);
            if (!tm.setRound(next)) p.sendMessage(t("§c[KMC] Ronde buiten bereik (1-{0}).", tm.getTotalRounds()));
            refresh(p);
            return;
        }
        if (slot == SLOT_GAMES && plugin.getAutomationManager().getState() == AutomationManager.State.IDLE) {
            int n = Math.max(1, Math.min(40, plugin.getAutomationManager().getTotalGames() + (rightClick ? -1 : 1)));
            plugin.getDirector().presets().applyGameCount(n);
            refresh(p);
            return;
        }
        super.handleClick(p, slot, rightClick);
    }
}
