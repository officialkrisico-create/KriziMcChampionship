package nl.kmc.kmccore.gui;

import static nl.kmc.kmccore.lang.Texts.t;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.achievements.Achievement;
import nl.kmc.kmccore.achievements.AchievementManager;
import nl.kmc.kmccore.achievements.AchievementRegistry;
import nl.kmc.kmccore.history.TournamentHistoryManager;
import nl.kmc.kmccore.models.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Multi-page stats GUI for /kmcstats.
 *
 * <p>Pages:
 * <ol>
 *   <li>Overview — career + current tournament stats</li>
 *   <li>Per-game breakdown — wins by minigame</li>
 *   <li>Achievements — locked + unlocked, with rarity coloring</li>
 *   <li>Tournament history — past placements</li>
 * </ol>
 *
 * <p>Navigation: bottom row has 4 tab buttons (one per page) + a back/close.
 */
public class StatsGUI implements Listener {

    private static final SimpleDateFormat DATE_FMT = new SimpleDateFormat("yyyy-MM-dd");

    /**
     * Marker holder so this GUI can be identified by inventory holder
     * identity rather than by matching the rendered title string — title
     * matching is fragile (color-code stripping edge cases, and
     * {@code InventoryView#getTitle()} behaviour has shifted across Paper
     * versions) and was letting clicks through uncancelled, allowing
     * players to take the display items out of the GUI.
     */
    private static final class Holder implements InventoryHolder {
        @Override public Inventory getInventory() { throw new UnsupportedOperationException(); }
    }

    private final KMCCore plugin;
    private final NamespacedKey markerKey;
    private final NamespacedKey targetUuidKey;
    private final NamespacedKey pageKey;

    public StatsGUI(KMCCore plugin) {
        this.plugin        = plugin;
        this.markerKey     = new NamespacedKey(plugin, "stats_gui");
        this.targetUuidKey = new NamespacedKey(plugin, "stats_target");
        this.pageKey       = new NamespacedKey(plugin, "stats_page");
    }

    public void open(Player viewer, UUID targetUuid, int page) {
        PlayerData pd = plugin.getPlayerDataManager().get(targetUuid);
        if (pd == null) {
            viewer.sendMessage(t("{0}Geen statistieken gevonden voor die speler.", ChatColor.RED));
            return;
        }

        Inventory inv;
        switch (page) {
            case 1 -> inv = buildOverviewPage(pd);
            case 2 -> inv = buildGameBreakdownPage(pd);
            case 3 -> inv = buildAchievementsPage(targetUuid, false);
            case 5 -> inv = buildAchievementsPage(targetUuid, true);
            case 4 -> inv = buildHistoryPage(targetUuid);
            default -> { open(viewer, targetUuid, 1); return; }
        }

        // Bottom row: navigation
        addNavRow(inv, targetUuid, page);

        viewer.openInventory(inv);
    }

    // ----------------------------------------------------------------
    // Page builders
    // ----------------------------------------------------------------

    private Inventory buildOverviewPage(PlayerData pd) {
        Inventory inv = Bukkit.createInventory(new Holder(), 54, t("{0}Stats: {1}{2}", ChatColor.DARK_AQUA, ChatColor.WHITE, pd.getName()));

        // Player head — slot 4 (top center)
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta sm = (SkullMeta) head.getItemMeta();
        sm.setOwningPlayer(Bukkit.getOfflinePlayer(pd.getUuid()));
        sm.setDisplayName(ChatColor.YELLOW + "" + ChatColor.BOLD + pd.getName());
        sm.setLore(List.of(
                t("{0}Team: {1}{2}", ChatColor.GRAY, ChatColor.WHITE, (pd.getTeamId() != null ? pd.getTeamId() : t("Geen"))),
                "",
                t("{0}Klik op een tab onderin voor meer details.", ChatColor.GRAY)
        ));
        head.setItemMeta(sm);
        inv.setItem(4, head);

        // Career stats — left column
        inv.setItem(19, statBlock(Material.EXPERIENCE_BOTTLE, t("&aTotaal Punten"),
                String.valueOf(pd.getPoints())));
        inv.setItem(20, statBlock(Material.IRON_SWORD, t("&cKills"),
                String.valueOf(pd.getKills())));
        inv.setItem(21, statBlock(Material.GOLD_INGOT, t("&6Wins"),
                String.valueOf(pd.getWins())));
        inv.setItem(22, statBlock(Material.PAPER, t("&7Games Gespeeld"),
                String.valueOf(pd.getGamesPlayed())));

        // Streaks + win rate — right column
        int games = pd.getGamesPlayed();
        double winRate = games > 0 ? (100.0 * pd.getWins() / games) : 0;
        inv.setItem(23, statBlock(Material.LIME_DYE, t("&aWin Rate"),
                String.format("%.1f%%", winRate)));
        inv.setItem(24, statBlock(Material.NETHER_STAR, t("&eHuidige Streak"),
                t("{0} games", pd.getWinStreak())));
        inv.setItem(25, statBlock(Material.BEACON, t("&eBeste Streak"),
                t("{0} games", pd.getBestWinStreak())));

        // Achievement progress summary
        AchievementManager am = plugin.getAchievementManager();
        int unlocked = am.unlockedCount(pd.getUuid());
        int total = AchievementRegistry.count();
        inv.setItem(31, statBlock(Material.FILLED_MAP, t("&dAchievements"),
                unlocked + " / " + total));

        return inv;
    }

    private Inventory buildGameBreakdownPage(PlayerData pd) {
        Inventory inv = Bukkit.createInventory(new Holder(), 54, t("{0}Per-Game: {1}{2}", ChatColor.DARK_AQUA, ChatColor.WHITE, pd.getName()));

        Map<String, Integer> wpg = pd.getWinsPerGame();
        if (wpg == null || wpg.isEmpty()) {
            inv.setItem(22, statBlock(Material.BARRIER, t("&7Geen game-overwinningen"),
                    t("Win een game om data te tonen.")));
            return inv;
        }

        // Game icon mapping
        Map<String, Material> icons = Map.ofEntries(
                Map.entry("adventure_escape", Material.GOLDEN_BOOTS),
                Map.entry("skywars",          Material.FEATHER),
                Map.entry("quakecraft",       Material.BOW),
                Map.entry("skybound_sprint",  Material.LIME_WOOL),
                Map.entry("tgttos",           Material.RABBIT_FOOT),
                Map.entry("spleef",           Material.IRON_SHOVEL),
                Map.entry("hole_in_the_wall", Material.BRICK_WALL),
                Map.entry("bingo",            Material.PAPER)
        );

        // Sort entries by wins descending, place in 3x4 grid
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(wpg.entrySet());
        sorted.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));

        int[] slots = { 10, 11, 12, 13, 14, 15, 16,
                        19, 20, 21, 22, 23, 24, 25 };
        for (int i = 0; i < sorted.size() && i < slots.length; i++) {
            var e = sorted.get(i);
            Material icon = icons.getOrDefault(e.getKey(), Material.PAPER);
            String label = ChatColor.GREEN + prettify(e.getKey());
            inv.setItem(slots[i], statBlock(icon, label, t("{0} wins", e.getValue())));
        }

        return inv;
    }

    private Inventory buildAchievementsPage(UUID uuid, boolean ofGames) {
        Inventory inv = Bukkit.createInventory(new Holder(), 54, t("{0}Achievements", ChatColor.DARK_AQUA));

        AchievementManager am = plugin.getAchievementManager();
        Set<String> unlocked = am.getUnlocked(uuid);

        // Sort: unlocked legendary, unlocked rare, unlocked common, then locked legendary, rare, common
        List<Achievement> sorted = new ArrayList<>(AchievementRegistry.getAll());
        sorted.removeIf(a -> nl.kmc.kmccore.achievements.GameAchievements.isGame(a) != ofGames);
        sorted.sort((a, b) -> {
            boolean aUnlocked = unlocked.contains(a.getId());
            boolean bUnlocked = unlocked.contains(b.getId());
            if (aUnlocked != bUnlocked) return aUnlocked ? -1 : 1;
            // Same unlock status — sort by rarity (LEGENDARY first)
            return Integer.compare(b.getRarity().ordinal(), a.getRarity().ordinal());
        });

        // Place into 5×9 grid (slots 0-44), leaving bottom row for nav
        for (int i = 0; i < sorted.size() && i < 45; i++) {
            Achievement a = sorted.get(i);
            boolean isUnlocked = unlocked.contains(a.getId());
            inv.setItem(i, achievementItem(a, isUnlocked, uuid));
        }

        return inv;
    }

    private Inventory buildHistoryPage(UUID uuid) {
        Inventory inv = Bukkit.createInventory(new Holder(), 54, t("{0}Toernooi Historie", ChatColor.DARK_AQUA));

        TournamentHistoryManager hm = plugin.getTournamentHistoryManager();
        var history = hm != null ? hm.getPlayerHistory(uuid, 28) : List.<TournamentHistoryManager.PlayerResult>of();

        if (history.isEmpty()) {
            inv.setItem(22, statBlock(Material.BARRIER, t("&7Nog geen toernooi-geschiedenis"),
                    t("Speel een toernooi om data te zien.")));
            return inv;
        }

        for (int i = 0; i < history.size() && i < 45; i++) {
            var pr = history.get(i);

            Material icon = switch (pr.rank) {
                case 1  -> Material.GOLD_INGOT;
                case 2  -> Material.IRON_INGOT;
                case 3  -> Material.COPPER_INGOT;
                default -> Material.PAPER;
            };

            ChatColor rankColor = pr.rank == 1 ? ChatColor.GOLD
                    : pr.rank == 2 ? ChatColor.GRAY
                    : pr.rank == 3 ? ChatColor.RED
                    : ChatColor.WHITE;

            ItemStack item = new ItemStack(icon);
            ItemMeta meta = item.getItemMeta();
            meta.setDisplayName(t("{0}#{1}{2} — Toernooi {3}", rankColor, pr.rank, ChatColor.GRAY, pr.tournamentId));
            meta.setLore(List.of(
                    t("{0}Datum: {1}{2}", ChatColor.GRAY, ChatColor.WHITE, DATE_FMT.format(new Date(pr.endedAtMs))),
                    t("{0}Punten: {1}{2}", ChatColor.GRAY, ChatColor.YELLOW, pr.points),
                    t("{0}Kills: {1}{2}", ChatColor.GRAY, ChatColor.RED, pr.kills),
                    t("{0}Wins: {1}{2}", ChatColor.GRAY, ChatColor.GOLD, pr.wins),
                    t("{0}Winnend team: {1}{2}", ChatColor.GRAY, ChatColor.WHITE, (pr.winningTeam != null ? pr.winningTeam : "—"))
            ));
            item.setItemMeta(meta);
            inv.setItem(i, item);
        }

        return inv;
    }

    // ----------------------------------------------------------------
    // Item builders
    // ----------------------------------------------------------------

    private ItemStack statBlock(Material mat, String name, String... loreLines) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.translateAlternateColorCodes('&', name));
        if (loreLines.length > 0) {
            List<String> lore = new ArrayList<>();
            for (String l : loreLines) {
                lore.add(ChatColor.translateAlternateColorCodes('&', ChatColor.WHITE + l));
            }
            meta.setLore(lore);
        }
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack achievementItem(Achievement a, boolean unlocked, UUID forUuid) {
        ItemStack item = new ItemStack(unlocked ? a.getIcon() : Material.GRAY_DYE);
        ItemMeta meta = item.getItemMeta();

        ChatColor color = unlocked ? a.getRarity().getChatColor() : ChatColor.DARK_GRAY;
        meta.setDisplayName(color + (unlocked ? "✔ " : "🔒 ") + a.getName()
                + ChatColor.GRAY + " [" + a.getRarity().getLabel() + "]");

        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.WHITE + nl.kmc.kmccore.lang.Texts.known(a.getDescription()));
        lore.add("");
        if (unlocked) {
            lore.add(t("{0}Behaald!", ChatColor.GREEN));
        } else if (a.isProgressBased()) {
            int progress = plugin.getAchievementManager().getProgress(forUuid, a.getId());
            int target = a.getProgressThreshold();
            lore.add(t("{0}Progressie: {1} / {2}", ChatColor.YELLOW, progress, target));
        } else {
            lore.add(t("{0}Nog niet behaald.", ChatColor.RED));
        }
        meta.setLore(lore);

        item.setItemMeta(meta);
        return item;
    }

    private void addNavRow(Inventory inv, UUID targetUuid, int currentPage) {
        // Slot 45-53 is the bottom row
        inv.setItem(45, navButton(Material.NETHER_STAR, t("&aOverzicht"),   1, currentPage, targetUuid));
        inv.setItem(46, navButton(Material.PAPER,        t("&ePer Game"),    2, currentPage, targetUuid));
        inv.setItem(47, navButton(Material.FILLED_MAP,   t("&dAchievements"), 3, currentPage, targetUuid));
        inv.setItem(48, navButton(Material.BOOK,         t("&6Historie"),    4, currentPage, targetUuid));
        inv.setItem(49, navButton(Material.TARGET,       t("&dAchievements per game"), 5, currentPage, targetUuid));
        // Filler glass
        for (int i = 50; i < 53; i++) {
            ItemStack glass = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
            ItemMeta m = glass.getItemMeta();
            m.setDisplayName(" ");
            glass.setItemMeta(m);
            inv.setItem(i, glass);
        }
        // Close button
        ItemStack close = new ItemStack(Material.BARRIER);
        ItemMeta cm = close.getItemMeta();
        cm.setDisplayName(t("{0}Sluiten", ChatColor.RED));
        cm.getPersistentDataContainer().set(markerKey, PersistentDataType.STRING, "close");
        close.setItemMeta(cm);
        inv.setItem(53, close);
    }

    private ItemStack navButton(Material mat, String name, int page, int current, UUID target) {
        ItemStack item = new ItemStack(page == current ? Material.LIME_STAINED_GLASS_PANE : mat);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.translateAlternateColorCodes('&',
                (page == current ? "&l→ " : "") + name));
        meta.getPersistentDataContainer().set(markerKey, PersistentDataType.STRING, "nav");
        meta.getPersistentDataContainer().set(pageKey, PersistentDataType.INTEGER, page);
        meta.getPersistentDataContainer().set(targetUuidKey, PersistentDataType.STRING, target.toString());
        item.setItemMeta(meta);
        return item;
    }

    // ----------------------------------------------------------------
    // Click handler
    // ----------------------------------------------------------------

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p) nl.kmc.kmccore.lang.Texts.as(p, () -> click(e, p));
    }

    private void click(InventoryClickEvent e, Player p) {

        // Identify our GUIs by inventory holder identity (not title string —
        // that was fragile and let clicks through uncancelled, letting
        // players take the display items out). Cancel ALL clicks (including
        // shift-clicks, hotbar swaps, and double-clicks) if it's one of ours.
        if (!(e.getInventory().getHolder() instanceof Holder)) return;

        e.setCancelled(true);

        ItemStack item = e.getCurrentItem();
        if (item == null || item.getItemMeta() == null) return;

        var pdc = item.getItemMeta().getPersistentDataContainer();
        if (!pdc.has(markerKey, PersistentDataType.STRING)) return;

        String marker = pdc.get(markerKey, PersistentDataType.STRING);

        if ("close".equals(marker)) {
            p.closeInventory();
            return;
        }
        if ("nav".equals(marker)) {
            Integer page = pdc.get(pageKey, PersistentDataType.INTEGER);
            String targetStr = pdc.get(targetUuidKey, PersistentDataType.STRING);
            if (page == null || targetStr == null) return;
            try {
                UUID target = UUID.fromString(targetStr);
                p.closeInventory();
                Bukkit.getScheduler().runTaskLater(plugin,
                        () -> open(p, target, page), 1L);
            } catch (IllegalArgumentException ignored) {}
        }
    }

    /** Block dragging items (paint-style drags can move items in shared slot ranges). */
    @EventHandler
    public void onDrag(org.bukkit.event.inventory.InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        if (!(e.getInventory().getHolder() instanceof Holder)) return;
        e.setCancelled(true);
    }

    // ----------------------------------------------------------------
    // Helpers
    // ----------------------------------------------------------------

    private static String prettify(String snake) {
        if (snake == null) return "?";
        StringBuilder sb = new StringBuilder();
        boolean cap = true;
        for (char c : snake.toCharArray()) {
            if (c == '_') { sb.append(' '); cap = true; }
            else { sb.append(cap ? Character.toUpperCase(c) : c); cap = false; }
        }
        return sb.toString();
    }
}
