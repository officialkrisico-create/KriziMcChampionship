package nl.kmc.crafting;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import nl.kmc.core.domain.GameRegistration;
import nl.kmc.crafting.OrderLogic.Difficulty;
import nl.kmc.crafting.OrderLogic.Line;
import nl.kmc.crafting.OrderLogic.PileStock;
import nl.kmc.crafting.OrderLogic.PoolItem;
import nl.kmc.game.api.GamePlayerUtil;
import nl.kmc.game.api.arcade.ArcadeGameManager;
import nl.kmc.game.api.arcade.ArcadeLogic.Cooldowns;
import nl.kmc.game.api.arcade.ArenaConfig;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

/**
 * Crafting Countdown (Build Mart style, with recipe crafting instead of building): every team gets orders — items to craft — and collects the
 * items from resource piles spread over the arena. A pile is a block you right-click: a menu shows what it
 * holds, each pick gives a configurable amount, piles have a stock, a per-player cooldown and restock by
 * themselves. Everything is carried to the team's own delivery station; progress is shared by the team.
 * A completed order pays points (items, speed, streak) to the players who delivered it, and the next order
 * is generated straight away, a little harder every few orders. An order is brought by a customer with his own patience and
 * demands ({@link Customer}); when his patience runs out he leaves and the goods go back into the team chest. What is delivered
 * goes through the machine of the team, which grows into a factory with every order ({@link Factory}). Crafting is the vanilla crafting table (every
 * player has a portable workbench item); there is no building.
 */
public final class CraftingCountdownManager extends ArcadeGameManager {

    // ── Data ──────────────────────────────────────────────────────────────────

    private record PileType(String id, String name, Material icon, List<Material> items, int perTake, int stock, int restock,
                            Map<org.bukkit.entity.EntityType, Material> mobs) {}

    private static final class Pile {
        final String id;
        final PileType type;
        final Location at;
        final Map<Material, PileStock> stock = new LinkedHashMap<>();
        TextDisplay label;
        boolean dirty = true;
        int left;                              // blocks still in the mound
        Pile(String id, PileType type, Location at) { this.id = id; this.type = type; this.at = at; }
    }

    /** Marks the portable workbench item. */
    private NamespacedKey workbenchKey;
    /** Marks the mining tools (they are not carried goods). */
    private NamespacedKey toolKey;
    /** Which of the tools it is (the language key and the slot). */
    private NamespacedKey toolIdKey;
    /** What each player mines at each pile: "<player>:<pile>" to the item. (Old menu system, no longer used.) */
    private final Map<String, Material> mining = new HashMap<>();
    /** The mounds are built from real blocks and put back after the game. */
    private final nl.kmc.game.api.arcade.TemporaryBlocks blocks = new nl.kmc.game.api.arcade.TemporaryBlocks();
    /** Every block of a mound and the item it gives when it is mined. */
    private final Map<Long, Material> moundAt = new HashMap<>();
    private final Map<Long, Pile> moundOf = new HashMap<>();
    /** Mined blocks that grow back after a while. */
    private record Regrow(long dueTick, org.bukkit.block.Block block, Material item, Pile pile) { }
    private final java.util.ArrayDeque<Regrow> regrow = new java.util.ArrayDeque<>();

    private static final class Order {
        final int seq;
        final List<Line> lines;
        final int[] delivered;
        long issued;
        final int itemPts;
        final Map<UUID, Integer> contrib = new LinkedHashMap<>();
        final Customer customer;
        /** Which of the open orders of the team this is: the place of the customer and of the pictures. */
        final int place;
        /** Ticks he waits, and the tick at which he has had enough. */
        final long patience;
        long until;
        Guest guest;
        final List<ItemDisplay> icons = new ArrayList<>();
        final List<TextDisplay> counts = new ArrayList<>();
        Order(int seq, List<Line> lines, long issued, int itemPts, Customer customer, int place, long patience) {
            this.customer = customer; this.place = place; this.patience = patience;
            this.seq = seq; this.lines = lines; this.delivered = new int[lines.size()];
            this.issued = issued; this.itemPts = itemPts;
        }
        boolean complete() {
            for (int i = 0; i < lines.size(); i++) if (delivered[i] < lines.get(i).required()) return false;
            return true;
        }
        double left(long now) { return Math.max(0, Math.min(1, (until - now) / (double) patience)); }
        int totalRequired() { int n = 0; for (Line l : lines) n += l.required(); return n; }
    }

    private static final class TeamState {
        int station;
        int sharedIndex;                       // >0 when another team uses the same station block
        final List<Order> orders = new ArrayList<>();
        int issued;                            // orders generated so far (also the order number)
        int completed;
        int streak;
        long lastCompleteTick = Long.MIN_VALUE / 2;
        int items;                             // items delivered in total
        int speedPts, streakPts;
        int upset;                             // customers that left angry
        Plot plot;
        Factory factory;                       // null when it shares the station with another team, or when it is switched off
        org.bukkit.block.Block chest;
        final List<Guest> leaving = new ArrayList<>();
        TextDisplay board;
        boolean dirty = true;
    }

    /** Holder of a pile menu, so clicks in it are recognised without looking at titles. */
    private static final class PileHolder implements InventoryHolder {
        final Pile pile;
        final Map<Integer, Material> slots = new HashMap<>();
        Inventory inv;
        PileHolder(Pile pile) { this.pile = pile; }
        @Override public Inventory getInventory() { return inv; }
    }

    // ── State ─────────────────────────────────────────────────────────────────

    private final CraftingCountdownPlugin plugin;
    private final Map<Integer, String> firstDone = new HashMap<>();        // order number -> first team to finish it
    private boolean goldenOpen;                                            // the next order anybody finishes is the golden one
    private final Map<String, PileType> types = new LinkedHashMap<>();
    private final List<Pile> piles = new ArrayList<>();
    private final Map<Long, Pile> pileAt = new HashMap<>();
    private final Map<Long, Integer> stationAt = new HashMap<>();
    private List<Location> stations = new ArrayList<>();
    private final Map<String, TeamState> teams = new HashMap<>();
    private final Map<UUID, Integer> delivered = new HashMap<>();
    private final Cooldowns cooldowns = new Cooldowns();
    private final Random rnd = new Random();

    private List<PoolItem> pool = new ArrayList<>();
    private final Map<String, PoolItem> poolById = new HashMap<>();
    private List<Difficulty> difficulty = new ArrayList<>();
    private final Set<String> obtainable = new HashSet<>();

    private long durationTicks;
    private long nextRestock;
    private boolean finalAnnounced;
    private int lastBeep = -1;
    private Effects fx;
    private List<Customer> customers = List.of();

    public CraftingCountdownManager(CraftingCountdownPlugin plugin, GameRegistration reg, StatisticsService stats,
                                    ArenaConfig arena) {
        super(plugin, reg, stats, arena);
        this.plugin = plugin;
    }

    // ── Config ────────────────────────────────────────────────────────────────

    private int cfgInt(String path, int def) { return gamePlugin.getConfig().getInt(path, def); }
    private double cfgDouble(String path, double def) { return gamePlugin.getConfig().getDouble(path, def); }

    /** Pile types from {@code pile-types}; invalid items are reported in {@code problems}. */
    private Map<String, PileType> loadTypes(List<String> problems) {
        Map<String, PileType> out = new LinkedHashMap<>();
        ConfigurationSection s = gamePlugin.getConfig().getConfigurationSection("pile-types");
        if (s == null) return out;
        for (String id : s.getKeys(false)) {
            ConfigurationSection t = s.getConfigurationSection(id);
            if (t == null) continue;
            List<Material> items = new ArrayList<>();
            for (String name : t.getStringList("items")) {
                Material m = Material.matchMaterial(name);
                if (m == null || m.isAir() || !m.isItem()) {
                    if (problems != null) problems.add("pile-types." + id + ": onbekend item " + name);
                    continue;
                }
                if (!items.contains(m)) items.add(m);
            }
            // mobs without AI that stand here and give an item when they are hit (instead of a mound of blocks)
            Map<org.bukkit.entity.EntityType, Material> mobs = new LinkedHashMap<>();
            ConfigurationSection ms = t.getConfigurationSection("mobs");
            if (ms != null) for (String mobName : ms.getKeys(false)) {
                org.bukkit.entity.EntityType et;
                try { et = org.bukkit.entity.EntityType.valueOf(mobName.toUpperCase(Locale.ROOT)); }
                catch (IllegalArgumentException ex) { if (problems != null) problems.add("pile-types." + id + ".mobs: onbekende mob " + mobName); continue; }
                Class<?> cls = et.getEntityClass();
                if (cls == null || !org.bukkit.entity.LivingEntity.class.isAssignableFrom(cls)) {
                    if (problems != null) problems.add("pile-types." + id + ".mobs: " + mobName + " is geen levend wezen");
                    continue;
                }
                Material item = Material.matchMaterial(String.valueOf(ms.getString(mobName)));
                if (item == null || item.isAir() || !item.isItem()) {
                    if (problems != null) problems.add("pile-types." + id + ".mobs." + mobName + ": onbekend item " + ms.getString(mobName));
                    continue;
                }
                mobs.put(et, item);
                if (!items.contains(item)) items.add(item);             // what a mob gives is part of the pile
            }
            if (items.isEmpty()) { if (problems != null) problems.add("pile-types." + id + ": geen geldige items"); continue; }
            Material icon = Material.matchMaterial(t.getString("icon", items.get(0).name()));
            if (icon == null) icon = items.get(0);
            out.put(id, new PileType(id, t.getString("name", OrderLogic.pretty(id)), icon, items,
                    Math.max(1, t.getInt("per-take", cfgInt("piles.per-take", 8))),
                    Math.max(1, t.getInt("stock", cfgInt("piles.stock", 64))),
                    Math.max(0, t.getInt("restock-amount", cfgInt("piles.restock-amount", 16))), mobs));
        }
        return out;
    }

    private List<PoolItem> loadPool(List<String> problems) {
        List<PoolItem> out = new ArrayList<>();
        for (Object o : gamePlugin.getConfig().getList("item-pool", List.of())) {
            if (!(o instanceof Map<?, ?> m)) continue;
            String item = String.valueOf(m.get("item")).toUpperCase(Locale.ROOT);
            Material mat = Material.matchMaterial(item);
            if (mat == null || !mat.isItem()) { if (problems != null) problems.add("item-pool: onbekend item " + item); continue; }
            int tier = m.get("tier") instanceof Number n ? n.intValue() : 1;
            int min = m.get("min") instanceof Number n ? n.intValue() : 4;
            int max = m.get("max") instanceof Number n ? n.intValue() : min;
            double value = m.get("value") instanceof Number n ? n.doubleValue() : 1.0;
            // the raw materials this item is crafted from; they have to be on the piles
            Set<String> requires = new LinkedHashSet<>();
            if (m.get("requires") instanceof List<?> rl) {
                for (Object r : rl) {
                    Material rm = Material.matchMaterial(String.valueOf(r));
                    if (rm == null || !rm.isItem()) {
                        if (problems != null) problems.add("item-pool " + item + ": onbekende grondstof " + r);
                        continue;
                    }
                    requires.add(rm.name());
                }
            }
            out.add(new PoolItem(mat.name(), Math.max(1, tier), Math.max(1, min), Math.max(1, max), value, requires));
        }
        return out;
    }

    private List<Difficulty> loadDifficulty() {
        List<Difficulty> out = new ArrayList<>();
        for (Object o : gamePlugin.getConfig().getList("orders.difficulty", List.of())) {
            if (!(o instanceof Map<?, ?> m)) continue;
            out.add(new Difficulty(m.get("from-order") instanceof Number n ? n.intValue() : 0,
                    Math.max(1, m.get("lines") instanceof Number n ? n.intValue() : 2),
                    Math.max(1, m.get("max-tier") instanceof Number n ? n.intValue() : 1),
                    m.get("scale") instanceof Number n ? n.doubleValue() : 1.0));
        }
        return out;
    }

    /** Where the piles stand, per type, from {@code arena.piles.<type>}. */
    private Map<String, List<Location>> loadPileLocations() {
        Map<String, List<Location>> out = new LinkedHashMap<>();
        ConfigurationSection s = gamePlugin.getConfig().getConfigurationSection("arena.piles");
        if (s == null) return out;
        for (String type : s.getKeys(false)) out.put(type, arena.locs("piles." + type));
        return out;
    }

    // ── Hooks ─────────────────────────────────────────────────────────────────

    @Override protected String titleColored() { return "§6§lCRAFTING COUNTDOWN"; }
    @Override protected String introSubKey() { return "@crafting.intro-sub"; }
    @Override protected List<String> tutorialKeys() {
        return List.of("@crafting.tut.1", "@crafting.tut.2", "@crafting.tut.3", "@crafting.tut.4", "@crafting.tut.5");
    }

    @Override
    protected List<String> arenaProblems() {
        List<String> p = new ArrayList<>();
        if (arena.world() == null) p.add("geen arena-wereld (/craftcountdown world)");
        if (arena.locs("stations").isEmpty()) p.add("geen inleverpunten (/craftcountdown station add)");
        Map<String, PileType> t = loadTypes(p);
        Set<String> items = new HashSet<>();
        int placed = 0;
        for (var en : loadPileLocations().entrySet()) {
            PileType type = t.get(en.getKey());
            if (type == null) { if (!en.getValue().isEmpty()) p.add("stapels van onbekend type '" + en.getKey() + "'"); continue; }
            placed += en.getValue().size();
            if (!en.getValue().isEmpty()) for (Material m : type.items()) items.add(m.name());
        }
        if (placed == 0) p.add("geen stapels (/craftcountdown pile add <type>)");
        List<PoolItem> pl = loadPool(p);
        if (pl.isEmpty()) p.add("lege item-pool in config.yml");
        else if (placed > 0 && OrderLogic.candidates(pl, items, 1).isEmpty())
            p.add("geen enkel recept uit de item-pool (tier 1) is te maken met de grondstoffen van de geplaatste stapels");
        if (loadDifficulty().isEmpty()) p.add("orders.difficulty is leeg");
        return p;
    }

    @Override
    protected List<Location> spawnPoints() {
        List<Location> s = arena.locs("spawns");
        return s.isEmpty() ? arena.locs("stations") : s;
    }

    @Override
    protected Location flyoverCenter() {
        List<Location> all = new ArrayList<>(arena.locs("stations"));
        for (var l : loadPileLocations().values()) all.addAll(l);
        if (all.isEmpty()) return null;
        double x = 0, y = 0, z = 0;
        for (Location l : all) { x += l.getX(); y += l.getY(); z += l.getZ(); }
        return new Location(all.get(0).getWorld(), x / all.size(), y / all.size() + 6, z / all.size());
    }

    // ── Preparation ───────────────────────────────────────────────────────────

    @Override
    protected void prepareGame() {
        teams.clear();
        firstDone.clear();
        goldenOpen = false;
        delivered.clear();
        cooldowns.clear();
        piles.clear();
        pileAt.clear();
        stationAt.clear();
        moundAt.clear();
        moundOf.clear();
        regrow.clear();
        obtainable.clear();
        chestAt.clear();
        chests.clear();
        if (fx != null) fx.clear();
        fx = new Effects(gamePlugin, this::paused);
        customers = Customer.queue(rnd, 60);
        loadMoundBlocks();
        removeMobs();
        types.clear();
        types.putAll(loadTypes(null));
        pool = loadPool(null);
        poolById.clear();
        for (PoolItem p : pool) poolById.put(p.item(), p);
        difficulty = loadDifficulty();
        stations = arena.locs("stations");
        durationTicks = cfgInt("game.duration-seconds", 240) * 20L;
        finalAnnounced = false;
        lastBeep = -1;
        workbenchKey = new NamespacedKey(gamePlugin, "workbench");
        toolKey = new NamespacedKey(gamePlugin, "tool");
        toolIdKey = new NamespacedKey(gamePlugin, "toolid");
        mining.clear();

        // piles (a pile is a block: right-click it)
        int n = 0;
        for (var en : loadPileLocations().entrySet()) {
            PileType type = types.get(en.getKey());
            if (type == null) continue;
            for (Location at : en.getValue()) {
                Pile pile = new Pile(type.id() + "#" + (++n), type, at);
                for (Material m : type.items()) pile.stock.put(m, new PileStock(type.stock()));
                piles.add(pile);
                pileAt.put(key(at.getBlockX(), at.getBlockY(), at.getBlockZ()), pile);
                for (Material m : type.items()) obtainable.add(m.name());
                if (type.mobs().isEmpty()) buildMound(pile); else spawnMobs(pile);
                spawnLabel(pile);
            }
        }
        Location front = flyoverCenter();
        List<Plot> plots = new ArrayList<>();
        for (int i = 0; i < stations.size(); i++) {
            Location s = stations.get(i);
            Plot plot = new Plot(s, front);
            plots.add(plot);
            stationAt.put(key(s.getBlockX(), s.getBlockY(), s.getBlockZ()), i);
            ensureCraftingTable(plot);
            if (gamePlugin.getConfig().getBoolean("team-chest.enabled", true)) ensureTeamChest(plot, i);
        }

        // teams: one station each (stations are shared, with a warning, when there are fewer than teams)
        List<String> ids = activeTeams();
        Map<Integer, Integer> perStation = new HashMap<>();
        for (int i = 0; i < ids.size(); i++) {
            TeamState ts = new TeamState();
            ts.station = i % stations.size();
            ts.sharedIndex = perStation.merge(ts.station, 1, Integer::sum) - 1;
            ts.plot = plots.get(ts.station);
            ts.chest = chests.get(ts.station);
            if (ts.sharedIndex == 0 && roomFor(ts.plot) && gamePlugin.getConfig().getBoolean("workshop.enabled", true)) {
                fence(ts.plot);
                ts.factory = new Factory(ts.plot, fx, concrete(teamColor(ids.get(i))));
            }
            teams.put(ids.get(i), ts);
        }
        if (ids.size() > stations.size())
            log.warning("[CraftingCountdown] " + ids.size() + " teams but only " + stations.size()
                    + " delivery stations — teams share stations.");
        for (var en : teams.entrySet()) {
            TeamState ts = en.getValue();
            int parallel = Math.max(1, cfgInt("orders.active-per-team", 1));
            for (int i = 0; i < parallel; i++) issueOrder(en.getKey(), ts);
            spawnBoard(en.getKey(), ts);
        }
        // everybody stands around their own station
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && teams.containsKey(teamId(id))) GamePlayerUtil.safeTeleport(p, startPlace(id));
        }
    }

    /** Around the delivery station of the player's own team. */
    @Override
    protected Location startPlace(UUID id) {
        TeamState ts = teams.get(teamId(id));
        if (ts == null) return super.startPlace(id);
        int slot = Math.max(0, membersOf(teamId(id)).indexOf(id)) + ts.sharedIndex * 4;
        return spreadAround(stations.get(ts.station), slot);
    }

    @Override protected Location respawnLocation(Player p) { return startPlace(p.getUniqueId()); }
    @Override protected boolean keepsInventory() { return true; }

    /** Back after a lost connection: at the station, with everything he was carrying. */
    @Override
    protected boolean onPlayerReturn(Player p) {
        respawnNow(p);
        p.setGameMode(GameMode.SURVIVAL);
        giveTools(p);
        return true;
    }

    @Override
    protected void beginPlay() {
        nextRestock = ticks + restockTicks();
        for (var en : teams.entrySet()) {
            TeamState ts = en.getValue();
            // the clock of an order starts now, not when it was drawn during the preparation
            for (Order o : ts.orders) { o.issued = ticks; welcome(ts, o); }
            ts.dirty = true;
            for (UUID m : membersOf(en.getKey())) {
                Player p = Bukkit.getPlayer(m);
                if (p == null) continue;
                p.sendTitle(api.tr(m, "crafting.go.title"), api.tr(m, "crafting.go.sub"), 5, 50, 10);
                for (Order o : ts.orders) announceOrder(m, o, false);
            }
        }
        for (Player p : activePlayers()) {
            p.setGameMode(GameMode.SURVIVAL);         // digging needs survival; everything else stays blocked
            giveTools(p);
        }
    }

    // ── Portable workbench ────────────────────────────────────────────────────

    private boolean isWorkbench(ItemStack it) {
        if (it == null || it.getType() != Material.CRAFTING_TABLE || !it.hasItemMeta()) return false;
        return it.getItemMeta().getPersistentDataContainer().has(workbenchKey, org.bukkit.persistence.PersistentDataType.BYTE);
    }

    /** Everybody can craft anywhere: right-click this item to open a crafting table. */
    private void giveWorkbench(Player p) {
        if (!gamePlugin.getConfig().getBoolean("crafting.workbench-item", true)) return;
        for (ItemStack it : p.getInventory().getContents()) if (isWorkbench(it)) return;
        ItemStack bench = new ItemStack(Material.CRAFTING_TABLE);
        ItemMeta meta = bench.getItemMeta();
        meta.setDisplayName(api.tr(p.getUniqueId(), "crafting.workbench"));
        meta.getPersistentDataContainer().set(workbenchKey, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
        bench.setItemMeta(meta);
        // slot 9 when it is free (and the tools never sit there), else the first free hotbar slot
        var inv = p.getInventory();
        int slot = 8;
        if (inv.getItem(slot) != null && !isTool(inv.getItem(slot))) {
            slot = -1;
            for (int i = 8; i >= 0; i--) if (inv.getItem(i) == null) { slot = i; break; }
        }
        if (slot < 0) {                                  // a full hotbar: the workbench wins slot 9
            ItemStack old = inv.getItem(8);
            inv.setItem(8, bench);
            if (old != null) inv.addItem(old);
        } else inv.setItem(slot, bench);
        p.updateInventory();
    }

    private boolean isTool(ItemStack it) {
        return it != null && it.hasItemMeta()
                && it.getItemMeta().getPersistentDataContainer().has(toolKey, org.bukkit.persistence.PersistentDataType.BYTE);
    }

    /** One of the netherite tools every player carries: id (also the language key), item, hotbar slot, enchantments. */
    private record ToolDef(String id, Material material, int slot, Map<org.bukkit.enchantments.Enchantment, Integer> enchants) { }

    private static List<ToolDef> toolDefs() {
        Map<org.bukkit.enchantments.Enchantment, Integer> pickFortune = new LinkedHashMap<>();
        pickFortune.put(org.bukkit.enchantments.Enchantment.EFFICIENCY, 5);
        pickFortune.put(org.bukkit.enchantments.Enchantment.FORTUNE, 3);
        Map<org.bukkit.enchantments.Enchantment, Integer> pickSilk = new LinkedHashMap<>();
        pickSilk.put(org.bukkit.enchantments.Enchantment.EFFICIENCY, 5);
        pickSilk.put(org.bukkit.enchantments.Enchantment.SILK_TOUCH, 1);
        Map<org.bukkit.enchantments.Enchantment, Integer> eff = new LinkedHashMap<>();
        eff.put(org.bukkit.enchantments.Enchantment.EFFICIENCY, 5);
        Map<org.bukkit.enchantments.Enchantment, Integer> hoe = new LinkedHashMap<>();
        hoe.put(org.bukkit.enchantments.Enchantment.EFFICIENCY, 5);
        hoe.put(org.bukkit.enchantments.Enchantment.FORTUNE, 3);
        Map<org.bukkit.enchantments.Enchantment, Integer> sword = new LinkedHashMap<>();
        sword.put(org.bukkit.enchantments.Enchantment.SHARPNESS, 5);
        sword.put(org.bukkit.enchantments.Enchantment.LOOTING, 3);
        return List.of(
                new ToolDef("pickaxe_fortune", Material.NETHERITE_PICKAXE, 0, pickFortune),
                new ToolDef("pickaxe_silk", Material.NETHERITE_PICKAXE, 1, pickSilk),
                new ToolDef("axe", Material.NETHERITE_AXE, 2, eff),
                new ToolDef("shovel", Material.NETHERITE_SHOVEL, 3, eff),
                new ToolDef("hoe", Material.NETHERITE_HOE, 4, hoe),
                new ToolDef("sword", Material.NETHERITE_SWORD, 5, sword));
    }

    private String toolId(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(toolIdKey, org.bukkit.persistence.PersistentDataType.STRING);
    }

    /**
     * Maxed netherite tools, unbreakable: shovel, two pickaxes (Fortune and Silk Touch), axe, sword and hoe. The piles are
     * real blocks and mobs that have to be mined and hit; missing tools are handed out again.
     */
    private void giveTools(Player p) {
        Set<String> have = new HashSet<>();
        for (ItemStack it : p.getInventory().getContents()) {
            String id = toolId(it);
            if (id != null) have.add(id);
        }
        for (ToolDef def : toolDefs()) {
            if (have.contains(def.id())) continue;
            ItemStack tool = new ItemStack(def.material());
            ItemMeta m = tool.getItemMeta();
            m.setDisplayName(api.tr(p.getUniqueId(), "crafting.tool." + def.id()));
            m.setUnbreakable(true);
            def.enchants().forEach((en, lvl) -> m.addEnchant(en, lvl, true));
            m.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS, org.bukkit.inventory.ItemFlag.HIDE_UNBREAKABLE,
                    org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
            m.getPersistentDataContainer().set(toolKey, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
            m.getPersistentDataContainer().set(toolIdKey, org.bukkit.persistence.PersistentDataType.STRING, def.id());
            tool.setItemMeta(m);
            ItemStack old = p.getInventory().getItem(def.slot());
            p.getInventory().setItem(def.slot(), tool);
            if (old != null && !isTool(old)) p.getInventory().addItem(old);
        }
    }

    private long restockTicks() { return Math.max(1, cfgInt("piles.restock-seconds", 15)) * 20L; }

    // ── Orders ────────────────────────────────────────────────────────────────

    /** Ticks a customer needs to walk up to the counter; his patience starts after it. */
    private static final int WALK = 60;

    private Order issueOrder(String team, TeamState ts) {
        Difficulty d = OrderLogic.difficultyFor(difficulty, ts.completed);
        int maxQty = Math.max(1, cfgInt("orders.max-quantity-per-line", 48));
        List<Line> lines = OrderLogic.generate(pool, obtainable, d, maxQty, rnd);
        if (lines.isEmpty()) {            // cannot happen after validation; never leave a team without an order
            PoolItem any = pool.isEmpty() ? null : pool.get(0);
            lines = List.of(new Line(any != null ? any.item() : Material.COBBLESTONE.name(), 8));
        }
        int itemPts = Math.max(5, Math.min(30, OrderLogic.itemPoints(lines, poolById, cfgDouble("orders.value-factor", 0.4))));
        int tier = 1, place = ts.sharedIndex * Math.max(1, cfgInt("orders.active-per-team", 1));
        for (Line l : lines) { PoolItem p = poolById.get(l.item()); if (p != null) tier = Math.max(tier, p.tier()); }
        while (taken(ts, place)) place++;
        Customer who = customers.get(ts.issued % customers.size());
        long patience = cfgInt("customers.base-seconds", 60) <= 0 ? Long.MAX_VALUE / 4
                : who.patienceTicks(cfgInt("customers.base-seconds", 60), cfgInt("customers.seconds-per-line", 25), lines.size(), tier, membersOf(team).size());
        Order o = new Order(++ts.issued, lines, ticks, itemPts, who, place, patience);
        o.until = ticks + WALK + patience;
        if (live) welcome(ts, o);
        ts.orders.add(o);
        ts.dirty = true;
        return o;
    }

    private static boolean taken(TeamState ts, int place) { for (Order o : ts.orders) if (o.place == place) return true; return false; }

    /** The customer walks up, and his order appears large above the counter. */
    private void welcome(TeamState ts, Order o) {
        o.until = ticks + WALK + o.patience;
        if (ts.plot == null || ts.plot.middle.getWorld() == null) return;
        o.guest = new Guest(o.customer, ts.plot, o.place, fx);
        World w = ts.plot.middle.getWorld();
        int n = o.lines.size();
        for (int i = 0; i < n; i++) {
            Material m = Material.matchMaterial(o.lines.get(i).item());
            double x = ((n - 1) / 2.0 - i) * 2.1, y = 3.0 + o.place * 2.6;
            ItemDisplay icon = Boxes.item(ts.plot.at(x, y + 1.25, 0), m != null ? m : Material.PAPER);
            icon.setBillboard(Display.Billboard.VERTICAL);
            icon.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GUI);
            o.icons.add(icon);
            fx.later(6 + 4 * i, () -> pop(icon));
            o.counts.add(w.spawn(ts.plot.at(x, y - 0.35, 0), TextDisplay.class, d -> {
                Boxes.common(d);
                d.setBillboard(Display.Billboard.VERTICAL);
                d.setBackgroundColor(Color.fromARGB(170, 0, 0, 0));
                d.setLineWidth(120);
            }));
        }
        ts.dirty = true;
    }

    private void pop(ItemDisplay icon) {
        if (!icon.isValid()) return;
        var none = new org.joml.Quaternionf();
        Boxes.put(icon, 0, 0, 0, none, 1.75, 1.75, 1.75, 3);
        fx.later(4, () -> { if (icon.isValid()) Boxes.put(icon, 0, 0, 0, none, 1.25, 1.25, 1.25, 4); });
    }

    private void wipe(Order o) {
        o.icons.forEach(org.bukkit.entity.Entity::remove);
        o.counts.forEach(org.bukkit.entity.Entity::remove);
        o.icons.clear();
        o.counts.clear();
    }

    /** His patience is gone: he leaves, everything that was delivered goes back into the team chest, and the next one comes. It costs no points. */
    private void walkOut(String team, TeamState ts, Order o) {
        ts.orders.remove(o);
        ts.upset++;
        ts.streak = 0;
        Location from = ts.plot.at(0, 1.4, 0), to = ts.chest != null ? ts.chest.getLocation().add(0.5, 0.9, 0.5) : from;
        List<ItemStack> back = new ArrayList<>();
        for (int i = 0; i < o.lines.size(); i++) {
            Material m = Material.matchMaterial(o.lines.get(i).item());
            if (m == null || o.delivered[i] <= 0) continue;
            for (int n = o.delivered[i]; n > 0; n -= m.getMaxStackSize()) back.add(new ItemStack(m, Math.min(n, m.getMaxStackSize())));
            fx.fly(m, from, to, 2.5, 18, 0.7, null);
        }
        o.contrib.forEach((id, n) -> { delivered.merge(id, -n, Integer::sum); ts.items -= n; });
        for (ItemStack it : back) {
            Collection<ItemStack> rest = ts.chest != null && ts.chest.getState() instanceof org.bukkit.block.Chest c ? c.getBlockInventory().addItem(it).values() : List.of(it);
            for (UUID id : o.contrib.keySet()) {
                Player p = Bukkit.getPlayer(id);
                if (rest.isEmpty()) break;
                if (p != null) rest = p.getInventory().addItem(rest.toArray(new ItemStack[0])).values();
            }
        }
        wipe(o);
        if (o.guest != null) { o.guest.leave(false, null); ts.leaving.add(o.guest); }
        if (ts.factory != null) ts.factory.cough();
        for (UUID m : membersOf(team)) {
            Player p = Bukkit.getPlayer(m);
            if (p == null) continue;
            p.sendTitle(api.tr(m, "crafting.angry.title"), api.tr(m, "crafting.angry.sub"), 0, 45, 10);
            p.sendMessage(api.tr(m, back.isEmpty() ? "crafting.angry.chat" : "crafting.angry.chat-back", api.tr(m, "crafting.customer." + o.customer.id)));
        }
        Order next = issueOrder(team, ts);
        for (UUID m : membersOf(team)) announceOrder(m, next, true);
    }

    /** A gold ingot in the hand of a piglin buys time. */
    private boolean bribe(Player p, TeamState ts, Order o) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (o.customer != Customer.PIGLIN || hand.getType() != Material.GOLD_INGOT || o.left(ticks) > 0.98) return false;
        hand.setAmount(hand.getAmount() - 1);
        int extra = Math.max(1, cfgInt("customers.gold-seconds", 20));
        o.until = Math.min(ticks + o.patience, o.until + extra * 20L);
        fx.fly(Material.GOLD_INGOT, p.getEyeLocation(), o.guest.hands(), 0.8, 10, 0.6, () -> { if (o.guest != null) o.guest.say(true); });
        actionBar(p, api.tr(p.getUniqueId(), "crafting.customer.gold", extra));
        ts.dirty = true;
        return true;
    }

    /** Customers wait, walk and lose their patience; the machines follow. */
    private void customers() {
        for (var en : teams.entrySet()) {
            TeamState ts = en.getValue();
            double push = 0;
            for (Order o : List.copyOf(ts.orders)) {
                if (o.guest != null) {
                    o.guest.tick();
                    if (o.guest.gone()) o.guest = new Guest(o.customer, ts.plot, o.place, fx);         // something took him away
                    if (ticks % 20 == 0 && o.guest.waiting()) o.guest.name(patience(o));
                }
                double left = o.left(ticks);
                push = Math.max(push, Customer.pressure(left));
                if (left <= 0) walkOut(en.getKey(), ts, o);
            }
            for (Guest g : ts.leaving) g.tick();
            ts.leaving.removeIf(Guest::gone);
            if (ts.factory != null) ts.factory.tick(ticks, push);
            if (ticks % 20 == 0) ts.dirty = true;                                                       // the clock on the board
        }
    }

    private String patience(Order o) {
        if (o.patience > 1_000_000) return "";
        return Customer.bar(o.left(ticks)) + " §f" + mmss(Math.max(0, Math.min(o.patience, o.until - ticks)) / 20);
    }

    /** Not over a pile, a start place or the counter of somebody else: then a team plays without a workshop. */
    private boolean roomFor(Plot plot) {
        List<Location> keep = new ArrayList<>(arena.locs("spawns"));
        for (Pile p : piles) keep.add(p.at);
        keep.addAll(stations);
        for (Location l : keep) if (plot.holds(l, 1)) {
            log.warning("[CraftingCountdown] no workshop at " + plot.middle.getBlockX() + ", " + plot.middle.getBlockZ() + ": something stands at " + l.getBlockX() + ", " + l.getBlockZ());
            return false;
        }
        return true;
    }

    /** An invisible wall round the workshop, so nobody walks through the pictures. */
    private void fence(Plot plot) {
        int h = Blueprint.HALF, taken = 0;
        for (int x = -h; x <= h; x++) for (int z = Blueprint.FRONT; z <= Blueprint.BACK; z++) for (int y = 0; y < 3; y++) {
            var b = plot.block(x, y, z);
            if (!b.getType().isAir()) { taken++; continue; }
            if (Math.abs(x) == h || z == Blueprint.FRONT || z == Blueprint.BACK) blocks.set(b, Material.BARRIER);
        }
        if (taken > 0) log.info("[CraftingCountdown] the workshop behind the station at " + plot.middle.getBlockX() + ", " + plot.middle.getBlockZ()
                + " stands in " + taken + " blocks of the arena; keep 13 wide and 9 deep free behind it, or set workshop.enabled to false");
    }

    private static Material concrete(ChatColor c) {
        return switch (c) {
            case RED, DARK_RED -> Material.RED_CONCRETE;
            case GOLD -> Material.ORANGE_CONCRETE;
            case YELLOW -> Material.YELLOW_CONCRETE;
            case GREEN -> Material.LIME_CONCRETE;
            case DARK_GREEN -> Material.GREEN_CONCRETE;
            case AQUA -> Material.LIGHT_BLUE_CONCRETE;
            case DARK_AQUA -> Material.CYAN_CONCRETE;
            case BLUE, DARK_BLUE -> Material.BLUE_CONCRETE;
            case LIGHT_PURPLE -> Material.PINK_CONCRETE;
            case DARK_PURPLE -> Material.PURPLE_CONCRETE;
            case GRAY, DARK_GRAY -> Material.GRAY_CONCRETE;
            case BLACK -> Material.BLACK_CONCRETE;
            default -> Material.WHITE_CONCRETE;
        };
    }

    private void announceOrder(UUID viewer, Order o, boolean fresh) {
        Player p = Bukkit.getPlayer(viewer);
        if (p == null) return;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < o.lines.size(); i++) {
            if (i > 0) sb.append("§7, ");
            sb.append("§f").append(o.lines.get(i).required()).append("x §e")
                    .append(OrderLogic.pretty(o.lines.get(i).item()));
        }
        p.sendMessage(api.tr(viewer, fresh ? "crafting.order.new" : "crafting.order.first", o.seq, sb.toString()));
        String needs = ingredients(o);
        if (!needs.isEmpty()) p.sendMessage(api.tr(viewer, "crafting.order.needs", needs));
        if (o.customer != Customer.VILLAGER) p.sendMessage(api.tr(viewer, "crafting.customer.wish-" + o.customer.id));
    }

    /** The raw materials an order is made from, for the hint under the order. */
    private String ingredients(Order o) {
        Set<String> all = new LinkedHashSet<>();
        for (Line l : o.lines) {
            PoolItem pi = poolById.get(l.item());
            if (pi != null) for (String r : pi.requires()) all.add(OrderLogic.pretty(r));
        }
        return String.join("§7, §f", all);
    }

    // ── Piles ─────────────────────────────────────────────────────────────────

    private void spawnLabel(Pile pile) {
        World w = pile.at.getWorld();
        if (w == null) return;
        pile.label = w.spawn(new Location(w, pile.at.getBlockX() + 0.5, pile.at.getBlockY() + 1.9 + (pile.type.mobs().isEmpty() ? cfgInt("piles.mound-radius", 3) : 1), pile.at.getBlockZ() + 0.5), TextDisplay.class, d -> {
            d.setBillboard(Display.Billboard.CENTER);
            d.setPersistent(false);
            d.setBackgroundColor(Color.fromARGB(150, 0, 0, 0));
        });
        updateLabel(pile);
    }

    private void updateLabel(Pile pile) {
        pile.dirty = false;
        if (pile.label == null || !pile.label.isValid()) return;
        Component c = Component.text(pile.type.name(), NamedTextColor.GOLD, TextDecoration.BOLD);
        for (Material m : pile.type.items()) {
            c = c.append(Component.newline()).append(Component.translatable(m.translationKey(), NamedTextColor.GRAY));
        }
        c = c.append(Component.newline()).append(Component.text("⛏ " + pile.left, NamedTextColor.YELLOW));
        pile.label.text(c);

    }

    private void restock() {
        for (Pile pile : piles) {
            if (pile.type.restock() <= 0) continue;
            for (PileStock st : pile.stock.values()) {
                if (st.amount() < st.max()) { st.add(pile.type.restock()); pile.dirty = true; }
            }
        }
    }

    /** Items on you, not counting the workbench item. */
    private int carried(Player p) {
        int n = 0;
        for (ItemStack it : p.getInventory().getStorageContents()) if (it != null && !isWorkbench(it) && !isTool(it)) n += it.getAmount();
        return n;
    }

    private void openPile(Player p, Pile pile) {
        PileHolder h = new PileHolder(pile);
        int rows = Math.max(1, (pile.stock.size() + 8) / 9);
        h.inv = Bukkit.createInventory(h, rows * 9, "§6" + pile.type.name());
        render(h, p);
        p.openInventory(h.inv);
        p.playSound(p.getLocation(), Sound.BLOCK_CHEST_OPEN, 0.5f, 1.4f);
    }

    private void render(PileHolder h, Player p) {
        h.inv.clear();
        h.slots.clear();
        int slot = 0;
        int carry = carried(p), max = cfgInt("piles.max-carry", 128);
        for (var en : h.pile.stock.entrySet()) {
            Material m = en.getKey();
            PileStock st = en.getValue();
            ItemStack it = new ItemStack(m, Math.max(1, Math.min(st.amount(), 64)));
            ItemMeta meta = it.getItemMeta();
            meta.setDisplayName("§e§l" + OrderLogic.pretty(m.name()));
            meta.setLore(List.of(
                    "§7Voorraad: §f" + st.amount() + "§8/§7" + st.max(),
                    "§7Per klik: §f" + Math.min(h.pile.type.perTake(), Math.max(0, st.amount())),
                    "§7Je draagt: §f" + carry + "§8/§7" + max,
                    st.amount() > 0 ? "§aKlik om te pakken" : "§cLeeg — komt terug"));
            it.setItemMeta(meta);
            h.inv.setItem(slot, it);
            h.slots.put(slot, m);
            slot++;
        }
    }

    /** One pick from a pile: validated entirely on the server (stock, cooldown, carry limit). */
    private void take(Player p, Pile pile, Material m) {
        UUID id = p.getUniqueId();
        if (!live || !getState().isRunning() || !isActive(id)) return;
        PileStock st = pile.stock.get(m);
        if (st == null) return;

        String ck = id + ":" + pile.id;
        if (!cooldowns.ready(ck, ticks)) {
            actionBar(p, api.tr(id, "crafting.pile.cooldown", Math.max(1, (int) Math.ceil(cooldowns.remaining(ck, ticks) / 20.0))));
            return;
        }
        int max = cfgInt("piles.max-carry", 128);
        int room = OrderLogic.carryRoom(carried(p), max);
        if (room <= 0) {
            actionBar(p, api.tr(id, "crafting.pile.full", max));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1f);
            return;
        }
        if (st.amount() <= 0) {
            actionBar(p, api.tr(id, "crafting.pile.empty", OrderLogic.pretty(m.name())));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1f);
            return;
        }
        int got = st.take(Math.min(pile.type.perTake(), room));
        var left = p.getInventory().addItem(new ItemStack(m, got));
        int back = 0;
        for (ItemStack rest : left.values()) back += rest.getAmount();
        if (back > 0) { st.add(back); got -= back; }
        if (got <= 0) return;
        long cd = Math.round(Math.max(0.0, cfgDouble("piles.cooldown-seconds", 2.0)) * 20);
        if (cd > 0) cooldowns.start(ck, ticks, cd);
        pile.dirty = true;
        p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.8f, 1.1f);
        actionBar(p, api.tr(id, "crafting.pile.took", got, OrderLogic.pretty(m.name()), carried(p), max));
    }

    // ── Delivery ──────────────────────────────────────────────────────────────

    private int count(Player p, Material m) {
        int n = 0;
        for (ItemStack it : p.getInventory().getStorageContents()) if (it != null && it.getType() == m) n += it.getAmount();
        return n;
    }

    private void remove(Player p, Material m, int amount) {
        int left = amount;
        ItemStack[] c = p.getInventory().getStorageContents();
        for (int i = 0; i < c.length && left > 0; i++) {
            ItemStack it = c[i];
            if (it == null || it.getType() != m) continue;
            int n = Math.min(left, it.getAmount());
            if (n == it.getAmount()) p.getInventory().setItem(i, null);
            else it.setAmount(it.getAmount() - n);
            left -= n;
        }
    }

    /** Hands in everything the team's open orders still need; completes orders and starts the next ones. */
    private void submit(Player p, String team, TeamState ts) {
        UUID id = p.getUniqueId();
        int total = 0, flights = 0;
        boolean wrongTurn = false;
        List<Order> done = new ArrayList<>();
        for (Order o : ts.orders) {
            for (int i = 0; i < o.lines.size(); i++) {
                Line l = o.lines.get(i);
                int need = l.required() - o.delivered[i];
                if (need <= 0) continue;
                Material m = Material.matchMaterial(l.item());
                if (m == null) continue;
                int give = Math.min(need, count(p, m));
                if (give <= 0) continue;
                if (!o.customer.takes(i, o.delivered, o.lines)) { wrongTurn = true; continue; }
                remove(p, m, give);
                for (int k = 0; k < Math.min(give, 5) && flights < 12; k++, flights++) {
                    Location eye = p.getEyeLocation();
                    fx.later(flights * 3, () -> fx.fly(m, eye, ts.factory != null ? ts.factory.funnel() : ts.plot.at(0, 1, 0), 1.8, 16, 0.6, () -> { if (ts.factory != null) ts.factory.feed(m); }));
                }
                if (i < o.icons.size()) pop(o.icons.get(i));
                o.delivered[i] += give;
                o.contrib.merge(id, give, Integer::sum);
                ts.items += give;
                total += give;
                delivered.merge(id, give, Integer::sum);
            }
            if (o.complete()) done.add(o);
        }
        if (total == 0) {
            actionBar(p, api.tr(id, wrongTurn ? "crafting.customer.wrong-turn" : "crafting.submit.nothing"));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1f);
            return;
        }
        ts.dirty = true;
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1.6f);
        actionBar(p, api.tr(id, "crafting.submit.ok", total));
        for (Order o : done) completeOrder(team, ts, o);
    }

    private void completeOrder(String team, TeamState ts, Order o) {
        long parTicks = Math.round(o.totalRequired() * Math.max(0.1, cfgDouble("orders.par-seconds-per-item", 12.0)) * 20);
        long elapsed = Math.max(0, ticks - o.issued);
        int speed = OrderLogic.speedBonus(elapsed, parTicks, 10);
        long window = Math.max(1, cfgInt("orders.streak-window-seconds", 120)) * 20L;
        ts.streak = ticks - ts.lastCompleteTick <= window ? ts.streak + 1 : 1;
        ts.lastCompleteTick = ticks;
        int streakPts = OrderLogic.streakBonus(ts.streak, 3, 12);

        String key = "o:" + team + ":" + o.seq;
        Set<UUID> crew = o.contrib.keySet();
        List<UUID> mates = membersOf(team).stream().filter(this::isActive).toList();
        List<String> extras = new ArrayList<>(List.of("order"));
        if (firstDone.putIfAbsent(ts.completed, team) == null)            // the n-th order a team finishes, however many customers left extras.add("first");
        if (mates.size() > 1 && crew.containsAll(mates)) extras.add("everyone");
        boolean golden = goldenOpen;
        if (golden) { extras.add("golden"); goldenOpen = false; }
        int base = 0;
        for (String x : extras) if (actTeam(key + ":" + x, team, crew, x)) base += api.points().worth(registration.getId(), x);
        payShares(team, o, "value", o.itemPts);
        payShares(team, o, "speed", speed);
        payShares(team, o, "streak", streakPts);
        if (golden) for (Player v : Bukkit.getOnlinePlayers()) {
            if (!isParticipant(v.getUniqueId())) continue;
            v.sendMessage(api.tr(v.getUniqueId(), "crafting.golden.won", teamName(team)));
            v.playSound(v.getLocation(), Sound.BLOCK_BELL_RESONATE, 1f, 1.3f);
        }
        ts.speedPts += speed;
        ts.streakPts += streakPts;
        ts.completed++;

        int total = base + o.itemPts + speed + streakPts;
        for (Player v : Bukkit.getOnlinePlayers()) {
            UUID vid = v.getUniqueId();
            if (!isParticipant(vid)) continue;
            if (team.equals(teamId(vid))) {
                v.sendMessage(api.tr(vid, "crafting.order.done", o.seq, base, o.itemPts, speed, streakPts, total));
                v.sendTitle("§a§l✔ #" + o.seq, "§e+" + total, 0, 40, 10);
                v.playSound(v.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            } else {
                v.sendMessage(api.tr(vid, "crafting.order.other", teamName(team), o.seq, total));
            }
        }
        ts.orders.remove(o);
        wipe(o);
        Guest guest = o.guest;
        Material what = Material.matchMaterial(o.lines.getFirst().item());
        Material parcel = what != null ? what : Material.CHEST;
        if (guest != null) {
            ts.leaving.add(guest);
            guest.name("§a✔");
            fx.fly(Material.BARREL, ts.factory != null ? ts.factory.beltEnd() : ts.plot.at(0, 1, 0), guest.hands(), 1.2, 16, 0.9, () -> guest.leave(true, parcel));
        }
        if (ts.factory != null) {
            ts.factory.cheer(golden);
            int part = ts.factory.grow(ts.completed);
            String key2 = part < 0 ? "crafting.part.gold" : "crafting.part." + part;
            for (UUID m : membersOf(team)) { Player p = Bukkit.getPlayer(m); if (p != null) p.sendMessage(api.tr(m, "crafting.factory", api.tr(m, key2))); }
        }
        Order next = issueOrder(team, ts);
        for (UUID m : membersOf(team)) announceOrder(m, next, true);
    }

    /** Pays a part of an order that is counted point by point, to the players who delivered for it, in proportion to their items. */
    private void payShares(String team, Order o, String action, int points) {
        OrderLogic.split(points, o.contrib).forEach((id, n) -> act("o:" + team + ":" + o.seq + ":" + action + ":" + id, id, action, n));
    }

    /** Every two minutes: whoever finishes an order first from now on gets the golden bonus. */
    private void golden() {
        long every = Math.max(10, cfgInt("orders.golden-every-seconds", 120)) * 20L;
        if (goldenOpen || ticks == 0 || ticks % every != 0 || ticks >= durationTicks - 200) return;
        goldenOpen = true;
        for (Player v : Bukkit.getOnlinePlayers()) {
            UUID vid = v.getUniqueId();
            if (!isParticipant(vid)) continue;
            v.sendTitle(api.tr(vid, "crafting.golden.title"), api.tr(vid, "crafting.golden.sub", api.points().worth(registration.getId(), "golden")), 5, 50, 10);
            v.playSound(v.getLocation(), Sound.BLOCK_BELL_USE, 1f, 1.5f);
        }
    }

    // ── Events ────────────────────────────────────────────────────────────────

    private static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFFL);
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        if ((e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK)
                && live && getState().isRunning() && isParticipant(id) && isWorkbench(e.getItem())) {
            e.setCancelled(true);
            if (isActive(id)) p.openWorkbench(null, true);
            return;
        }
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!live || !getState().isRunning() || e.getClickedBlock() == null) return;
        if (!isParticipant(id)) return;
        var b = e.getClickedBlock();
        long k = key(b.getX(), b.getY(), b.getZ());

        Integer chestStation = chestAt.get(k);
        if (chestStation != null) {                                 // a team chest: only the team it belongs to may open it
            TeamState mine = teams.get(teamId(id));
            if (mine != null && mine.station == chestStation) {
                e.setUseInteractedBlock(org.bukkit.event.Event.Result.ALLOW);
                return;
            }
            e.setCancelled(true);
            actionBar(p, api.tr(id, "crafting.chest.foreign"));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1f);
            return;
        }

        Integer st = stationAt.get(k);
        if (st == null) return;
        e.setCancelled(true);
        String team = teamId(id);
        TeamState ts = teams.get(team);
        if (ts == null || ts.station != st) {
            // somebody else's delivery station: say whose it is
            String owner = null;
            for (var en : teams.entrySet()) if (en.getValue().station == st) { owner = en.getKey(); break; }
            actionBar(p, api.tr(id, "crafting.submit.foreign", owner != null ? teamName(owner) : "?"));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1f);
            return;
        }
        if (isActive(id)) submit(p, team, ts);
    }

    /** A customer never trades; a click on him is a click on the counter. */
    @EventHandler
    public void onGuest(org.bukkit.event.player.PlayerInteractEntityEvent e) {
        for (var en : teams.entrySet()) {
            TeamState ts = en.getValue();
            for (Guest g : ts.leaving) if (g.is(e.getRightClicked())) { e.setCancelled(true); return; }
            for (Order o : ts.orders) {
                if (o.guest == null || !o.guest.is(e.getRightClicked())) continue;
                e.setCancelled(true);
                Player p = e.getPlayer();
                if (e.getHand() != EquipmentSlot.HAND || !live || !getState().isRunning() || !isActive(p.getUniqueId())) return;
                if (!en.getKey().equals(teamId(p.getUniqueId()))) { o.guest.say(false); return; }
                if (!bribe(p, ts, o)) submit(p, en.getKey(), ts);
                return;
            }
        }
    }

    private boolean isGuest(org.bukkit.entity.Entity e) {
        if (!e.getScoreboardTags().contains(Boxes.TAG)) return false;
        for (TeamState ts : teams.values()) {
            for (Guest g : ts.leaving) if (g.is(e)) return true;
            for (Order o : ts.orders) if (o.guest != null && o.guest.is(e)) return true;
        }
        return false;
    }

    @EventHandler
    public void onPileClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof PileHolder h)) return;
        e.setCancelled(true);                       // nothing can be moved in or out of the menu
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        Material m = h.slots.get(e.getRawSlot());
        if (m == null) return;
        // choosing is not taking: from now on the blocks of this pile give this item when they are mined
        mining.put(p.getUniqueId() + ":" + h.pile.id, m);
        p.closeInventory();
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.7f, 1.3f);
        actionBar(p, api.tr(p.getUniqueId(), "crafting.pile.mining", OrderLogic.pretty(m.name())));
    }

    /**
     * Mining is real: a mound is a heap of blocks (every kind of the pile is in it), you dig the blocks out
     * with the pickaxe or axe and each one gives the item it stands for. A block that is gone stays gone.
     */
    @EventHandler(priority = org.bukkit.event.EventPriority.LOW)
    public void onMine(org.bukkit.event.block.BlockBreakEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        if (!live || !getState().isRunning() || !isParticipant(id)) return;
        var b = e.getBlock();
        long k = key(b.getX(), b.getY(), b.getZ());
        if (chestAt.containsKey(k)) { e.setCancelled(true); return; }          // the team chests stay
        Material item = moundAt.get(k);
        if (item == null) return;
        e.setCancelled(true);                        // we remove the block ourselves and give the item
        e.setDropItems(false);
        if (!isActive(id)) return;
        int max = cfgInt("piles.max-carry", 128);
        if (OrderLogic.carryRoom(carried(p), max) <= 0) {
            actionBar(p, api.tr(id, "crafting.pile.full", max));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1f);
            return;
        }
        Pile pile = moundOf.get(k);
        int perBlock = Math.max(1, cfgInt("piles.yield-per-block", pile != null ? Math.max(1, pile.type.perTake() / 4) : 2));
        perBlock = toolYield(perBlock, b, p.getInventory().getItemInMainHand());
        int give = Math.min(perBlock, OrderLogic.carryRoom(carried(p), max));
        p.getInventory().addItem(new ItemStack(item, give));
        moundAt.remove(k);
        moundOf.remove(k);
        blocks.set(b, Material.AIR);
        if (pile != null) { pile.left--; pile.dirty = true; }
        int back = cfgInt("piles.block-respawn-seconds", 15);
        if (back > 0) regrow.add(new Regrow(ticks + back * 20L, b, item, pile));
        b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.5, 0.5), 14, 0.3, 0.3, 0.3, 0,
                item.isBlock() ? item.createBlockData() : Material.STONE.createBlockData());
        p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.6f, 1.2f);
        actionBar(p, api.tr(id, "crafting.pile.took", give, OrderLogic.pretty(item.name()), carried(p), max));
    }

    /**
     * The right tool for the block (it breaks it faster than the bare hand) gives {@code tools.right-tool-multiplier} times
     * the items, and a Fortune pickaxe gives {@code tools.fortune-multiplier} times more on ore. Silk Touch changes nothing
     * about the items.
     */
    private int toolYield(int base, org.bukkit.block.Block b, ItemStack hand) {
        if (hand == null || hand.getType().isAir() || !isTool(hand)) return base;
        double mult = 1.0;
        try {
            if (b.getDestroySpeed(hand, false) > 1.01f) mult *= Math.max(1.0, cfgDouble("tools.right-tool-multiplier", 2.0));
        } catch (Throwable ignored) { }
        if (b.getType().name().endsWith("_ORE") && hand.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.FORTUNE) > 0)
            mult *= Math.max(1.0, cfgDouble("tools.fortune-multiplier", 1.5));
        return Math.max(1, (int) Math.round(base * mult));
    }

    // ── Mobs without AI: hit them for their item ─────────────────────────────────

    /** The mobs that stand around the mob piles and the item each one gives. */
    private final Map<UUID, Material> mobItem = new HashMap<>();
    private final Map<String, Long> mobHitAt = new HashMap<>();

    private void spawnMobs(Pile pile) {
        World w = pile.at.getWorld();
        if (w == null) return;
        int per = Math.max(1, cfgInt("mobs.per-kind", 1));
        double radius = Math.max(1.0, cfgDouble("mobs.ring-radius", 2.5));
        List<Map.Entry<org.bukkit.entity.EntityType, Material>> kinds = new ArrayList<>(pile.type.mobs().entrySet());
        int total = kinds.size() * per, i = 0, placed = 0;
        for (int rep = 0; rep < per; rep++) {
            for (var kind : kinds) {
                double a = 2 * Math.PI * (i++) / total;
                Location at = new Location(w, pile.at.getBlockX() + 0.5 + Math.cos(a) * radius, pile.at.getBlockY(), pile.at.getBlockZ() + 0.5 + Math.sin(a) * radius);
                for (int up = 0; up < 3 && !at.getBlock().isPassable(); up++) at.add(0, 1, 0);    // not inside a block
                at.setYaw((float) Math.toDegrees(a) + 90f);
                try {
                    var ent = w.spawnEntity(at, kind.getKey());
                    if (ent.getVehicle() != null) ent.getVehicle().remove();          // no chicken under a baby zombie, it would stay behind
                    for (var rider : ent.getPassengers()) rider.remove();
                    if (!(ent instanceof org.bukkit.entity.LivingEntity le)) { ent.remove(); continue; }
                    le.setAI(false);                       // it stands where it is and does nothing (a creeper never blows up)
                    le.setSilent(true);
                    // NOT invulnerable: the server skips the damage event for an invulnerable mob, so a hit would
                    // never reach onHitMob. Every damage to it is cancelled by onMobDamaged instead.
                    le.setPersistent(false);
                    le.setRemoveWhenFarAway(false);
                    le.setCollidable(false);
                    le.customName(Component.text(OrderLogic.pretty(kind.getValue().name()), NamedTextColor.YELLOW));
                    le.setCustomNameVisible(true);
                    mobItem.put(le.getUniqueId(), kind.getValue());
                    placed++;
                } catch (Throwable t) {
                    log.warning("[CraftingCountdown] could not place a " + kind.getKey() + ": " + t);
                }
            }
        }
        pile.left = placed;
    }

    private void removeMobs() {
        for (UUID id : mobItem.keySet()) {
            var e = Bukkit.getEntity(id);
            if (e != null) e.remove();
        }
        mobItem.clear();
        mobHitAt.clear();
    }

    /** Nothing ever hurts such a mob (fire, lava, a stray arrow ...). */
    @EventHandler(priority = org.bukkit.event.EventPriority.LOWEST)
    public void onMobDamaged(org.bukkit.event.entity.EntityDamageEvent e) {
        if (mobItem.containsKey(e.getEntity().getUniqueId()) || isGuest(e.getEntity())) e.setCancelled(true);
    }

    /** A hit on such a mob gives its item (a sword gives more) and never hurts it. */
    @EventHandler(priority = org.bukkit.event.EventPriority.HIGH)
    public void onHitMob(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        Material item = mobItem.get(e.getEntity().getUniqueId());
        if (item == null) return;
        e.setCancelled(true);
        if (!(e.getDamager() instanceof Player p)) return;
        UUID id = p.getUniqueId();
        if (!live || !getState().isRunning() || !isParticipant(id) || !isActive(id)) return;
        String ck = id + ":" + e.getEntity().getUniqueId();
        long now = System.currentTimeMillis();
        Long last = mobHitAt.get(ck);
        if (last != null && now - last < Math.max(0, cfgInt("mobs.cooldown-ms", 400))) return;
        mobHitAt.put(ck, now);
        int max = cfgInt("piles.max-carry", 128);
        int room = OrderLogic.carryRoom(carried(p), max);
        if (room <= 0) {
            actionBar(p, api.tr(id, "crafting.pile.full", max));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1f);
            return;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        boolean sword = hand != null && hand.getType().name().endsWith("_SWORD");
        double mult = sword ? Math.max(1.0, cfgDouble("mobs.sword-multiplier", 2.0)) : 1.0;
        int give = Math.min(room, Math.max(1, (int) Math.round(cfgInt("mobs.yield-per-hit", 2) * mult)));
        p.getInventory().addItem(new ItemStack(item, give));
        var loc = e.getEntity().getLocation().add(0, 1, 0);
        loc.getWorld().spawnParticle(Particle.ITEM, loc, 8, 0.25, 0.3, 0.25, 0.05, new ItemStack(item));
        p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.6f, 1.2f);
        try { ((org.bukkit.entity.LivingEntity) e.getEntity()).playHurtAnimation(0f); } catch (Throwable ignored) { }
        actionBar(p, api.tr(id, "crafting.pile.took", give, OrderLogic.pretty(item.name()), carried(p), max));
    }

    // ── Mounds ────────────────────────────────────────────────────────────────

    /** Items whose mound block was set in the config (`mound-blocks:`), loaded at the start of every game. */
    private final Map<Material, Material> moundBlocks = new HashMap<>();

    private void loadMoundBlocks() {
        moundBlocks.clear();
        var sec = gamePlugin.getConfig().getConfigurationSection("mound-blocks");
        if (sec == null) return;
        for (String k : sec.getKeys(false)) {
            Material item = Material.matchMaterial(k), block = Material.matchMaterial(sec.getString(k, ""));
            if (item == null || block == null || !block.isBlock()) { log.warning("[CraftingCountdown] bad mound-blocks entry: " + k); continue; }
            moundBlocks.put(item, block);
        }
    }

    /** The block that stands for an item inside a mound: from `mound-blocks`, else a fitting default. */
    private Material blockFor(Material item) {
        Material custom = moundBlocks.get(item);
        return custom != null ? custom : defaultBlockFor(item);
    }

    private static Material defaultBlockFor(Material item) {
        return switch (item) {
            case COAL -> Material.COAL_ORE;
            case IRON_INGOT -> Material.IRON_ORE;
            case GOLD_INGOT -> Material.GOLD_ORE;
            case REDSTONE -> Material.REDSTONE_ORE;
            case DIAMOND -> Material.DIAMOND_ORE;
            case EMERALD -> Material.EMERALD_ORE;
            case QUARTZ -> Material.NETHER_QUARTZ_ORE;
            case NETHER_WART -> Material.NETHER_WART_BLOCK;
            case WHEAT -> Material.HAY_BLOCK;
            case APPLE -> Material.RED_MUSHROOM_BLOCK;
            case CARROT -> Material.ORANGE_TERRACOTTA;
            case POTATO -> Material.YELLOW_TERRACOTTA;
            case STRING -> Material.COBWEB;
            case LEATHER -> Material.BROWN_WOOL;
            case GUNPOWDER -> Material.GRAY_CONCRETE_POWDER;
            case BONE -> Material.BONE_BLOCK;
            case PAPER -> Material.WHITE_WOOL;
            default -> item.isBlock() ? item : Material.TERRACOTTA;
        };
    }

    /** A dome of mixed blocks around the pile location: every item of the type is in it, in random places. */
    private void buildMound(Pile pile) {
        World w = pile.at.getWorld();
        if (w == null || pile.type.items().isEmpty()) return;
        int r = Math.max(1, cfgInt("piles.mound-radius", 3));
        int cx = pile.at.getBlockX(), cy = pile.at.getBlockY(), cz = pile.at.getBlockZ();
        List<Material> items = pile.type.items();
        int n = 0;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = 0; dy <= r; dy++) {
                    if (dx * dx + dz * dz + dy * dy > r * r + 1) continue;
                    var b = w.getBlockAt(cx + dx, cy + dy, cz + dz);
                    if (!b.getType().isAir() && !(dx == 0 && dz == 0 && dy == 0)) continue;   // never over a wall or a station
                    Material item = items.get(rnd.nextInt(items.size()));
                    blocks.set(b, blockFor(item));
                    long k = key(b.getX(), b.getY(), b.getZ());
                    moundAt.put(k, item);
                    moundOf.put(k, pile);
                    n++;
                }
            }
        }
        pile.left = n;
    }

    /** The team chests: block key -> the station (team) it belongs to. */
    private final Map<Long, Integer> chestAt = new HashMap<>();
    /** The chest of each station. */
    private final Map<Integer, org.bukkit.block.Block> chests = new HashMap<>();

    /**
     * Every delivery station gets a chest of its team: drop what you do not need (or cannot carry) in it, and your
     * team mates can take it out. Placed on a free spot next to the station and put away again after the game.
     */
    private void ensureTeamChest(Plot plot, int index) {
        if (plot.middle.getWorld() == null) return;
        // beside the counter, never on the side of the customers or in the workshop
        for (int[] o : new int[][]{{-2, 0}, {-3, 0}, {-2, -1}, {-3, -1}, {2, 0}, {0, -2}, {-1, -1}, {-4, 0}, {0, -3}}) {
            var b = plot.block(o[0], 0, o[1]);
            if (!b.getType().isAir()) continue;
            blocks.set(b, Material.CHEST);
            if (b.getBlockData() instanceof org.bukkit.block.data.Directional d) {
                d.setFacing(new org.bukkit.block.BlockFace[]{org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.WEST, org.bukkit.block.BlockFace.SOUTH, org.bukkit.block.BlockFace.EAST}[plot.quarter]);
                b.setBlockData(d, false);
            }
            chestAt.put(key(b.getX(), b.getY(), b.getZ()), index);
            chests.put(index, b);
            return;
        }
        log.warning("[CraftingCountdown] no free spot for the team chest next to station " + (index + 1));
    }

    /** Every delivery station has a crafting table within reach: one is placed next to it when there is none. */
    private void ensureCraftingTable(Plot plot) {
        World w = plot.middle.getWorld();
        if (w == null) return;
        int sx = plot.middle.getBlockX(), sy = plot.middle.getBlockY(), sz = plot.middle.getBlockZ();
        for (int dx = -3; dx <= 3; dx++)
            for (int dz = -3; dz <= 3; dz++)
                if (w.getBlockAt(sx + dx, sy, sz + dz).getType() == Material.CRAFTING_TABLE) return;
        for (int[] o : new int[][]{{-1, 0}, {1, 0}, {-2, 0}, {0, -2}, {-1, -1}}) {
            var b = plot.block(o[0], 0, o[1]);
            if (b.getType().isAir()) { blocks.set(b, Material.CRAFTING_TABLE); return; }
        }
    }

    @EventHandler
    public void onPileDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof PileHolder) e.setCancelled(true);
    }

    /** Mined blocks come back after piles.block-respawn-seconds, unless somebody stands in the spot. */
    private void growBack() {
        int n = regrow.size();
        while (n-- > 0) {
            Regrow r = regrow.peekFirst();
            if (r == null || r.dueTick() > ticks) return;
            regrow.pollFirst();
            var b = r.block();
            long k = key(b.getX(), b.getY(), b.getZ());
            if (moundAt.containsKey(k) || !b.getType().isAir()) continue;       // taken by something else
            boolean occupied = false;
            for (Player p : Bukkit.getOnlinePlayers())
                if (p.getWorld().equals(b.getWorld()) && p.getBoundingBox().overlaps(b.getBoundingBox())) { occupied = true; break; }
            if (occupied) { regrow.addLast(new Regrow(ticks + 20, b, r.item(), r.pile())); continue; }
            blocks.set(b, blockFor(r.item()));
            moundAt.put(k, r.item());
            if (r.pile() != null) { moundOf.put(k, r.pile()); r.pile().left++; r.pile().dirty = true; }
            b.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, b.getLocation().add(0.5, 0.5, 0.5), 4, 0.2, 0.2, 0.2, 0);
        }
    }

    // ── Loop ──────────────────────────────────────────────────────────────────

    @Override
    protected void playTick() {
        golden();
        growBack();
        customers();
        if (ticks % 40 == 0) for (Player p : activePlayers()) giveTools(p);
        if (ticks % 10 == 0) {
            for (Pile pile : piles) if (pile.dirty) updateLabel(pile);
            for (var en : teams.entrySet()) if (en.getValue().dirty) updateBoard(en.getKey(), en.getValue());
        }

        long left = Math.max(0, durationTicks - ticks);
        int seconds = (int) Math.ceil(left / 20.0);
        int finalSec = Math.max(5, cfgInt("game.final-countdown-seconds", 30));
        if (!finalAnnounced && left <= finalSec * 20L) {
            finalAnnounced = true;
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!isParticipant(p.getUniqueId())) continue;
                p.sendTitle(api.tr(p.getUniqueId(), "crafting.final.title"),
                        api.tr(p.getUniqueId(), "crafting.final.sub", finalSec), 5, 50, 10);
                p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 0.5f, 1.6f);
            }
        }
        if (finalAnnounced && seconds <= 10 && seconds != lastBeep && seconds > 0) {
            lastBeep = seconds;
            for (Player p : Bukkit.getOnlinePlayers())
                if (isParticipant(p.getUniqueId()))
                    p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 0.8f + (10 - seconds) * 0.08f);
        }
        bar("§6§lCRAFTING COUNTDOWN §8| §e" + mmss(seconds) + (finalAnnounced ? " §8| §c§lFINALE" : ""),
                (double) left / Math.max(1, durationTicks), finalAnnounced ? BarColor.RED : BarColor.GREEN);
        if (ticks >= durationTicks) end();
    }

    // ── Board (hologram at the delivery station) ──────────────────────────────

    private void spawnBoard(String team, TeamState ts) {
        Location st = stations.get(ts.station);
        World w = st.getWorld();
        if (w == null) return;
        int places = Math.max(1, cfgInt("orders.active-per-team", 1));
        ts.board = w.spawn(ts.plot.at(0, 5.3 + ((ts.sharedIndex + 1) * places - 1) * 2.6, 0), TextDisplay.class, d -> {
            d.setBillboard(Display.Billboard.CENTER);
            d.setPersistent(false);
            d.setBackgroundColor(Color.fromARGB(170, 0, 0, 0));
        });
        updateBoard(team, ts);
    }

    private void updateBoard(String team, TeamState ts) {
        ts.dirty = false;
        if (ts.board == null || !ts.board.isValid()) return;
        // no words here: everybody reads the same hologram, whatever his language
        Component c = Component.text(ChatColor.stripColor(teamName(team)), NamedTextColor.WHITE, TextDecoration.BOLD);
        for (Order o : ts.orders) {
            if (live && o.patience <= 1_000_000) c = c.append(Component.newline()).append(net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().deserialize(patience(o)));
            for (int i = 0; i < o.counts.size(); i++) updateCount(o, i);
        }
        ts.board.text(c);
    }

    /** Under the picture of an item: how many there are, its name and what it is made of. */
    private void updateCount(Order o, int i) {
        Line l = o.lines.get(i);
        int got = Math.min(o.delivered[i], l.required());
        boolean full = got >= l.required(), later = !o.customer.takes(i, o.delivered, o.lines);
        Material m = Material.matchMaterial(l.item());
        NamedTextColor main = full ? NamedTextColor.GREEN : later ? NamedTextColor.GRAY : NamedTextColor.YELLOW;
        Component c = Component.text((o.customer == Customer.WITCH ? "#" + (i + 1) + "  " : "") + (full ? "✔ " : "") + got + "/" + l.required(), main, TextDecoration.BOLD)
                .append(Component.newline()).append((m != null ? Component.translatable(m.translationKey()) : Component.text(l.item())).color(full ? NamedTextColor.GREEN : NamedTextColor.WHITE).decoration(TextDecoration.BOLD, false));
        PoolItem pool = poolById.get(l.item());
        if (pool != null && !full) for (String r : pool.requires()) {
            Material rm = Material.matchMaterial(r);
            if (rm != null) c = c.append(Component.newline()).append(Component.text("⛏ ", NamedTextColor.DARK_GRAY).append(Component.translatable(rm.translationKey(), NamedTextColor.GRAY)).decoration(TextDecoration.BOLD, false));
        }
        o.counts.get(i).text(c);
        if (full && i < o.icons.size()) o.icons.get(i).setGlowing(true);
    }

    // ── HUD ───────────────────────────────────────────────────────────────────

    @Override
    protected List<String> sidebar(Player viewer) {
        UUID id = viewer.getUniqueId();
        String team = teamId(id);
        TeamState ts = teams.get(team);
        List<String> l = new ArrayList<>();
        l.add(api.tr(id, "crafting.sb.time", mmss(Math.max(0, durationTicks - ticks) / 20)));
        if (ts != null) {
            int shown = 0;
            for (Order o : ts.orders) {
                if (live && o.patience <= 1_000_000) l.add(api.tr(id, "crafting.sb.customer", api.tr(id, "crafting.customer." + o.customer.id), patience(o)));
                for (int i = 0; i < o.lines.size() && shown < 4; i++, shown++) {
                    Line li = o.lines.get(i);
                    int got = Math.min(o.delivered[i], li.required());
                    l.add(api.tr(id, got >= li.required() ? "crafting.sb.line-done" : "crafting.sb.line",
                            got, li.required(), OrderLogic.pretty(li.item())));
                }
            }
            l.add("");
            l.add(api.tr(id, "crafting.sb.orders", ts.completed, ts.streak));
        }
        l.add(api.tr(id, "crafting.sb.carry", carried(viewer), cfgInt("piles.max-carry", 128)));
        l.add(api.tr(id, "crafting.sb.you", delivered.getOrDefault(id, 0)));
        return l;
    }

    // ── Result ────────────────────────────────────────────────────────────────

    @Override
    protected Result finishGame() {
        List<String> ranked = book.rankTeams(teams.keySet());
        rankTeams(ranked);

        List<UUID> order = new ArrayList<>();
        for (String t : ranked) {
            List<UUID> m = membersOf(t);
            m.sort((a, b) -> Integer.compare(delivered.getOrDefault(b, 0), delivered.getOrDefault(a, 0)));
            order.addAll(m);
        }
        for (Player v : Bukkit.getOnlinePlayers()) {
            UUID vid = v.getUniqueId();
            v.sendMessage(api.tr(vid, "crafting.results"));
            int i = 1;
            for (String t : ranked) {
                TeamState ts = teams.get(t);
                if (ts == null) continue;
                v.sendMessage(api.tr(vid, "crafting.result-line", i++, teamName(t), shownTeamPoints(t),
                        ts.completed, ts.items, ts.speedPts, ts.streakPts));
            }
        }
        UUID mvp = null;
        int best = -1;
        for (UUID id : players) {
            int c = delivered.getOrDefault(id, 0);
            if (c > best) { best = c; mvp = id; }
        }
        String winner = ranked.isEmpty() ? "-" : teamName(ranked.get(0));
        return new Result(winner, mvp, mvp != null && best > 0 ? nameOf(mvp) : null, order);
    }

    @Override
    protected void cleanupGame() {
        for (Pile pile : piles) if (pile.label != null && pile.label.isValid()) pile.label.remove();
        for (TeamState ts : teams.values()) {
            if (ts.board != null && ts.board.isValid()) ts.board.remove();
            for (Order o : ts.orders) { wipe(o); if (o.guest != null) o.guest.clear(); }
            for (Guest g : ts.leaving) g.clear();
            if (ts.factory != null) ts.factory.clear();
        }
        if (fx != null) { fx.clear(); fx = null; }
        // what is left in the team chests goes with them
        for (var b : chests.values()) if (b.getState() instanceof org.bukkit.block.Chest c) c.getBlockInventory().clear();
        chests.clear();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof PileHolder) p.closeInventory();
        }
        blocks.restoreAll();
        removeMobs();
        moundAt.clear();
        moundOf.clear();
        regrow.clear();
        piles.clear();
        pileAt.clear();
        stationAt.clear();
        teams.clear();
        delivered.clear();
    }
}
