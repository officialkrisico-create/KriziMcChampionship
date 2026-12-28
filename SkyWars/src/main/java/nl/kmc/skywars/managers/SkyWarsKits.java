package nl.kmc.skywars.managers;

import nl.kmc.skywars.SkyWarsPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

/**
 * Kits for SkyWars: during the intro everybody picks one in a menu and gets it when the fight starts (whoever does not pick gets a random one).
 * Knight (sword and armour), Archer (bow and arrows), Builder (many extra blocks), Scout (ender pearl and feather boots), Medic (golden apples).
 * See {@code kits.*} in config.yml.
 */
public final class SkyWarsKits implements Listener {

    public enum Kit {
        KNIGHT("knight", Material.STONE_SWORD), ARCHER("archer", Material.BOW), BUILDER("builder", Material.BRICKS),
        SCOUT("scout", Material.ENDER_PEARL), MEDIC("medic", Material.GOLDEN_APPLE);

        public final String id;
        public final Material icon;

        Kit(String id, Material icon) { this.id = id; this.icon = icon; }

        public static Kit parse(String s) {
            if (s == null) return null;
            for (Kit k : values()) if (k.id.equalsIgnoreCase(s.trim())) return k;
            return null;
        }
    }

    /** The kit for somebody who did not pick: a random one of the enabled kits (null when none is enabled). */
    public static Kit randomKit(List<String> enabled, Random rnd) {
        List<Kit> pool = new ArrayList<>();
        for (String s : enabled) { Kit k = Kit.parse(s); if (k != null && !pool.contains(k)) pool.add(k); }
        return pool.isEmpty() ? null : pool.get(rnd.nextInt(pool.size()));
    }

    private static final class MenuHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    private final SkyWarsPlugin plugin;
    private final Map<UUID, Kit> chosen = new HashMap<>();
    private final Random rnd = new Random();

    public SkyWarsKits(SkyWarsPlugin plugin) { this.plugin = plugin; }

    public boolean enabled() { return plugin.getConfig().getBoolean("kits.enabled", true); }

    private List<String> enabledKits() {
        List<String> l = plugin.getConfig().getStringList("kits.list");
        return l.isEmpty() ? Arrays.stream(Kit.values()).map(k -> k.id).toList() : l;
    }

    private String tr(Player p, String key, Object... args) { return plugin.getKmcCore().getLanguageManager().tr(p, key, args); }

    public void reset() { chosen.clear(); }

    public void openMenu(Player p) {
        Inventory inv = Bukkit.createInventory(new MenuHolder(), 9, tr(p, "sw.kit.title"));
        int slot = 1;
        for (String id : enabledKits()) {
            Kit k = Kit.parse(id);
            if (k == null || slot > 7) continue;
            ItemStack it = new ItemStack(k.icon);
            ItemMeta m = it.getItemMeta();
            m.setDisplayName(tr(p, "sw.kit." + k.id + ".name"));
            m.setLore(List.of(tr(p, "sw.kit." + k.id + ".desc1"), tr(p, "sw.kit." + k.id + ".desc2")));
            m.getPersistentDataContainer().set(new org.bukkit.NamespacedKey(plugin, "sw_kit"), org.bukkit.persistence.PersistentDataType.STRING, k.id);
            it.setItemMeta(m);
            inv.setItem(slot++, it);
        }
        p.openInventory(inv);
    }

    public void closeMenu(Player p) {
        if (p.getOpenInventory().getTopInventory().getHolder() instanceof MenuHolder) p.closeInventory();
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof MenuHolder) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true);
        ItemStack it = e.getCurrentItem();
        if (it == null || !it.hasItemMeta()) return;
        String id = it.getItemMeta().getPersistentDataContainer().get(new org.bukkit.NamespacedKey(plugin, "sw_kit"), org.bukkit.persistence.PersistentDataType.STRING);
        Kit k = Kit.parse(id);
        if (k == null) return;
        chosen.put(p.getUniqueId(), k);
        p.sendMessage(tr(p, "sw.kit.picked", tr(p, "sw.kit." + k.id + ".name")));
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.4f);
        p.closeInventory();
    }

    /** At the start of the fight: the picked kit (or a random one) on top of what the player already has. */
    public void give(Player p) {
        if (!enabled()) return;
        closeMenu(p);
        Kit k = chosen.get(p.getUniqueId());
        if (k == null) k = randomKit(enabledKits(), rnd);
        if (k == null) return;
        var inv = p.getInventory();
        var cfg = plugin.getConfig();
        switch (k) {
            case KNIGHT -> {
                inv.addItem(new ItemStack(Material.STONE_SWORD));
                inv.setChestplate(new ItemStack(Material.CHAINMAIL_CHESTPLATE));
            }
            case ARCHER -> {
                ItemStack bow = new ItemStack(Material.BOW);
                bow.addUnsafeEnchantment(Enchantment.POWER, 1);
                inv.addItem(bow, new ItemStack(Material.ARROW, cfg.getInt("kits.archer-arrows", 16)));
            }
            case BUILDER -> {
                inv.addItem(new ItemStack(Material.COBBLESTONE, 64), new ItemStack(Material.OAK_PLANKS, 64));
                inv.addItem(new ItemStack(Material.WOODEN_PICKAXE));
            }
            case SCOUT -> {
                inv.addItem(new ItemStack(Material.ENDER_PEARL, 1));
                ItemStack boots = new ItemStack(Material.LEATHER_BOOTS);
                boots.addUnsafeEnchantment(Enchantment.FEATHER_FALLING, 3);
                inv.setBoots(boots);
            }
            case MEDIC -> inv.addItem(new ItemStack(Material.GOLDEN_APPLE, cfg.getInt("kits.medic-apples", 3)));
        }
        p.sendMessage(tr(p, "sw.kit.you-got", tr(p, "sw.kit." + k.id + ".name")));
    }
}
