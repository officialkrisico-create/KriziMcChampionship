package nl.kmc.skywars.managers;

import nl.kmc.skywars.SkyWarsPlugin;
import nl.kmc.skywars.models.Island;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

/**
 * Scans for chests near each island spawn + the middle area, then
 * fills them. With {@code loot.fixed} (default) every island of a kind gets exactly the same things (see {@link LootPlan}).
 *
 * <p>Two loot tiers:
 * <ul>
 *   <li>ISLAND — basic gear, lower-tier weapons, basic armor</li>
 *   <li>MIDDLE — better gear, enchanted weapons, golden apples,
 *       potions, ender pearls, etc.</li>
 * </ul>
 *
 * <p>Loot tables are defined in config.yml.
 */
public class ChestStocker {

    private final SkyWarsPlugin plugin;

    /** Tier of a chest — determines which loot table it draws from. */
    public enum Tier { ISLAND, MID_RING, MIDDLE }

    /** A single loot entry: material + amount range + chance + optional enchants. */
    public record LootEntry(Material material, int minAmount, int maxAmount,
                            double chance, Map<String, Integer> enchants,
                            String customName) {}

    /** Tracks chests we've already stocked this game (so we don't double-fill them). */
    private final Set<Long> stockedChests = new HashSet<>();
    private final Map<Tier, List<LootEntry>> lootTables = new EnumMap<>(Tier.class);

    /** A chest of the map as it was at the start of the game: where, how it stood and its loot tier. */
    private record Known(Location loc, org.bukkit.block.data.BlockData data, Tier tier, String island, int distance) { }

    /** Only the chests found at the start. Chests that players place themselves are never refilled. */
    private final Map<Long, Known> known = new LinkedHashMap<>();

    private long seed;
    private int wave;

    public ChestStocker(SkyWarsPlugin plugin) {
        this.plugin = plugin;
        loadLootTables();
    }

    public void loadLootTables() {
        lootTables.put(Tier.ISLAND, new ArrayList<>());
        lootTables.put(Tier.MID_RING, new ArrayList<>());
        lootTables.put(Tier.MIDDLE, new ArrayList<>());
        var cfg = plugin.getConfig();

        loadTier(cfg, "loot.island", Tier.ISLAND);
        loadTier(cfg, "loot.mid-ring", Tier.MID_RING);
        loadTier(cfg, "loot.middle", Tier.MIDDLE);

        plugin.getLogger().info("Loaded loot tables: island="
                + lootTables.get(Tier.ISLAND).size() + " entries, mid-ring="
                + lootTables.get(Tier.MID_RING).size() + " entries, middle="
                + lootTables.get(Tier.MIDDLE).size() + " entries");
    }

    private void loadTier(org.bukkit.configuration.file.FileConfiguration cfg, String path, Tier tier) {
        lootTables.get(tier).addAll(parse(cfg.getList(path), path));
    }

    private List<LootEntry> parse(List<?> list, String path) {
        List<LootEntry> out = new ArrayList<>();
        if (list == null) return out;
        for (Object o : list) {
            if (!(o instanceof java.util.Map<?, ?> m)) continue;
            try {
                String matName = String.valueOf(m.get("material"));
                Material mat = Material.matchMaterial(matName);
                if (mat == null) throw new IllegalArgumentException("Unknown material: " + matName);
                int minA = m.containsKey("min") ? ((Number) m.get("min")).intValue() : 1;
                int maxA = m.containsKey("max") ? ((Number) m.get("max")).intValue() : minA;
                double chance = m.containsKey("chance") ? ((Number) m.get("chance")).doubleValue() : 1.0;
                Map<String, Integer> enchants = new HashMap<>();
                if (m.get("enchants") instanceof java.util.Map<?, ?> e) {
                    for (var entry : e.entrySet()) enchants.put(String.valueOf(entry.getKey()), ((Number) entry.getValue()).intValue());
                }
                out.add(new LootEntry(mat, minA, maxA, chance, enchants, m.containsKey("name") ? String.valueOf(m.get("name")) : null));
            } catch (Exception e) {
                plugin.getLogger().warning("Bad loot entry in " + path + ": " + o);
            }
        }
        return out;
    }

    /** The things in a config list, exactly as written there (the smallest amount, no chances). */
    public List<ItemStack> items(String path) {
        List<ItemStack> out = new ArrayList<>();
        for (LootEntry e : parse(plugin.getConfig().getList(path), path)) out.add(buildStack(e, e.minAmount(), new Random(seed)));
        return out;
    }

    /** The seed of this game's loot (loot.seed, or a new one every game). */
    public long seed() { return seed; }

    /** Chests that are on nobody's island. */
    public int neutralChests() { return (int) known.values().stream().filter(k -> k.tier() != Tier.ISLAND).count(); }

    public boolean isNeutral(Block b) {
        Known k = known.get(encodePos(b.getX(), b.getY(), b.getZ()));
        return k != null && k.tier() != Tier.ISLAND;
    }

    public void resetForNewGame() {
        stockedChests.clear();
    }

    /**
     * Stock all chests in the arena: each team island uses ISLAND
     * loot, the middle uses MIDDLE loot.
     */
    public int stockAll() {
        chestsBack();
        for (Known k : known.values()) {                    // chests that were looted empty (and broke) last game come back
            Block kb = k.loc().getBlock();
            if (kb.getType().isAir()) kb.setBlockData(k.data(), false);
        }
        known.clear();
        resetForNewGame();
        loadLootTables();
        wave = 0;
        long fixedSeed = plugin.getConfig().getLong("loot.seed", 0);
        seed = fixedSeed != 0 ? fixedSeed : java.util.concurrent.ThreadLocalRandom.current().nextInt(1, Integer.MAX_VALUE);
        int total = 0;
        var arena = plugin.getArenaManager();

        for (Island i : arena.getIslands().values()) {
            total += stockNearLocation(i.getSpawn(), i.getChestSearchRadius(), Tier.ISLAND, i.getId());
        }
        for (Island i : arena.getMidRingIslands().values()) {
            total += stockNearLocation(i.getSpawn(), i.getChestSearchRadius(), Tier.MID_RING, i.getId());
        }
        if (arena.getMiddleSpawn() != null) {
            total += stockNearLocation(arena.getMiddleSpawn(), arena.getMiddleRadius(), Tier.MIDDLE, "middle");
        }
        fillAll();

        plugin.getLogger().info("Stocked " + total + " chests for SkyWars game (loot seed " + seed + ").");
        return total;
    }

    /** Finds all chests within `radius` blocks of `center`. */
    private int stockNearLocation(Location center, int radius, Tier tier, String island) {
        if (center == null) return 0;
        int count = 0;
        var world = center.getWorld();
        int cx = center.getBlockX();
        int cy = center.getBlockY();
        int cz = center.getBlockZ();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    Block b = world.getBlockAt(cx + dx, cy + dy, cz + dz);
                    if (b.getType() != Material.CHEST && b.getType() != Material.TRAPPED_CHEST) continue;
                    long key = encodePos(b.getX(), b.getY(), b.getZ());
                    if (!stockedChests.add(key)) continue;
                    known.put(key, new Known(b.getLocation(), b.getBlockData().clone(), tier, island, dx * dx + dy * dy + dz * dz));
                    count++;
                }
            }
        }
        return count;
    }

    /** Fills every chest of the map that still stands. Returns how many. */
    private int fillAll() {
        boolean fixed = plugin.getConfig().getBoolean("loot.fixed", true);
        int min = plugin.getConfig().getInt("loot.min-items-per-chest", 3), max = plugin.getConfig().getInt("loot.max-items-per-chest", 7);
        int filled = 0;
        for (Tier tier : Tier.values()) {
            Map<String, List<Known>> islands = new LinkedHashMap<>();
            for (Known k : known.values()) if (k.tier() == tier) islands.computeIfAbsent(k.island(), x -> new ArrayList<>()).add(k);
            int most = islands.values().stream().mapToInt(List::size).max().orElse(0);
            List<LootPlan.Option> options = new ArrayList<>();
            for (LootEntry e : lootTables.get(tier)) options.add(new LootPlan.Option(e.chance(), e.minAmount(), e.maxAmount()));
            String always = "loot.guaranteed." + tier.name().toLowerCase(Locale.ROOT).replace('_', '-');
            int nr = 0;
            for (List<Known> chests : islands.values()) {
                chests.sort(Comparator.comparingInt(Known::distance));
                long s = seed * 31 + wave * 1009L + tier.ordinal() * 101L + (fixed ? 0 : ++nr * 7919L);
                List<ItemStack> all = new ArrayList<>(wave == 0 ? items(always) : List.of());
                Random rng = new Random(s);
                for (LootPlan.Drop d : LootPlan.make(options, most, min, max, s))
                    all.add(buildStack(lootTables.get(tier).get(d.entry()), d.amount(), rng));
                for (int c = 0; c < chests.size(); c++) {
                    if (!(chests.get(c).loc().getBlock().getState() instanceof Chest chest)) continue;
                    Inventory inv = chest.getBlockInventory();
                    inv.clear();
                    List<Integer> slots = new ArrayList<>();
                    for (int i = 0; i < inv.getSize(); i++) slots.add(i);
                    Collections.shuffle(slots, new Random(s + c));
                    for (int i = c, slot = 0; i < all.size() && slot < slots.size(); i += chests.size()) inv.setItem(slots.get(slot++), all.get(i));
                    filled++;
                }
            }
        }
        return filled;
    }

    /** Where the chests stood before the islands began to move. */
    private Map<Long, Known> home;

    /** A chest went along with its island. */
    void moved(Block from, Block to) {
        if (home == null) home = new LinkedHashMap<>(known);
        Known k = known.remove(encodePos(from.getX(), from.getY(), from.getZ()));
        if (k != null) known.put(encodePos(to.getX(), to.getY(), to.getZ()), new Known(to.getLocation(), k.data(), k.tier(), k.island(), k.distance()));
    }

    /** The map is as it was: the chests are at home again. */
    public void chestsBack() {
        if (home == null) return;
        known.clear();
        known.putAll(home);
        home = null;
    }

    /** A chest that came out of the sky gets things of this kind. It does not join the periodic restock. */
    void fillOne(Block b, Tier tier) {
        if (!(b.getState() instanceof Chest chest)) return;
        List<LootPlan.Option> options = new ArrayList<>();
        for (LootEntry e : lootTables.get(tier)) options.add(new LootPlan.Option(e.chance(), e.minAmount(), e.maxAmount()));
        long s = seed * 31 + 77;                                   // every chunk of the moon holds the same
        Random rng = new Random(s);
        int slot = 4;
        for (LootPlan.Drop d : LootPlan.make(options, 1, 3, 5, s)) if (slot < 27) { chest.getBlockInventory().setItem(slot, buildStack(lootTables.get(tier).get(d.entry()), d.amount(), rng)); slot += 4; }
    }

    private ItemStack buildStack(LootEntry e, int amount, Random rng) {
        ItemStack stack = new ItemStack(e.material(), amount);
        nl.kmc.game.api.PotionLoot.apply(stack, rng, null);
        if (!e.enchants().isEmpty()) {
            for (var entry : e.enchants().entrySet()) {
                try {
                    var ench = org.bukkit.enchantments.Enchantment.getByName(entry.getKey().toUpperCase());
                    if (ench == null) {
                        ench = org.bukkit.enchantments.Enchantment.getByKey(
                                org.bukkit.NamespacedKey.minecraft(entry.getKey().toLowerCase()));
                    }
                    if (ench != null) stack.addUnsafeEnchantment(ench, entry.getValue());
                } catch (Exception ex) { /* ignore unknown enchant */ }
            }
        }
        if (e.customName() != null) {
            ItemMeta m = stack.getItemMeta();
            if (m != null) {
                m.displayName(net.kyori.adventure.text.Component.text(e.customName()));
                stack.setItemMeta(m);
            }
        }
        return stack;
    }

    private static long encodePos(int x, int y, int z) {
        return ((long) (x & 0xFFFFFF) << 40)
             | ((long) (z & 0xFFFFFF) << 16)
             | (y & 0xFFFF);
    }

    public int getStockedCount() { return stockedChests.size(); }

    /**
     * The periodic restock: every chest of the map gets new loot, a chest that was looted empty (and broke) is placed
     * again, and a chest a player placed himself is left alone. Returns how many chests were filled.
     */
    public int restockKnown() {
        for (Known k : known.values()) {
            if (k.loc().getWorld() == null) continue;
            Block b = k.loc().getBlock();
            if (b.getType().isAir()) b.setBlockData(k.data(), false);
        }
        wave++;
        return fillAll();
    }
}
