package nl.kmc.mayhem.classes;

import nl.kmc.mayhem.MobMayhemPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/**
 * Classes for Mob Mayhem: before wave 1 everybody picks Tank, Healer or Gunner in a menu (whoever does not pick gets what the team lacks),
 * and the class changes the gear: hearts and a shield for the tank; a healing aura and a healing staff for the healer; a strong bow
 * with arrows that come back for the gunner. See {@code classes.*} in config.yml.
 */
public final class ClassManager implements Listener {

    private final MobMayhemPlugin plugin;
    private final Map<UUID, PlayerClass> chosen = new HashMap<>();
    private final Map<UUID, PlayerClass> assigned = new HashMap<>();
    private final Map<UUID, Long> staffReadyAtMs = new HashMap<>();
    private final NamespacedKey hpKey, kbKey, staffKey;
    private BukkitTask task;
    private long tick;

    private static final class MenuHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public ClassManager(MobMayhemPlugin plugin) {
        this.plugin = plugin;
        this.hpKey = new NamespacedKey(plugin, "mm_class_hp");
        this.kbKey = new NamespacedKey(plugin, "mm_class_kb");
        this.staffKey = new NamespacedKey(plugin, "mm_healer_staff");
    }

    public boolean enabled() { return plugin.getConfig().getBoolean("classes.enabled", true); }

    private String tr(Player p, String key, Object... args) { return plugin.getKmcCore().getLanguageManager().tr(p, key, args); }

    // ── The menu ──────────────────────────────────────────────────────────────

    public void openMenu(Player p) {
        Inventory inv = Bukkit.createInventory(new MenuHolder(), 9, tr(p, "mm.class.title"));
        inv.setItem(2, icon(p, PlayerClass.TANK, Material.SHIELD));
        inv.setItem(4, icon(p, PlayerClass.HEALER, Material.GOLDEN_APPLE));
        inv.setItem(6, icon(p, PlayerClass.GUNNER, Material.BOW));
        p.openInventory(inv);
    }

    private ItemStack icon(Player p, PlayerClass c, Material m) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(tr(p, "mm.class." + c.id + ".name"));
        meta.setLore(List.of(tr(p, "mm.class." + c.id + ".desc1"), tr(p, "mm.class." + c.id + ".desc2")));
        it.setItemMeta(meta);
        return it;
    }

    public void closeMenu(Player p) {
        if (p.getOpenInventory().getTopInventory().getHolder() instanceof MenuHolder) p.closeInventory();
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof MenuHolder) || !(e.getWhoClicked() instanceof Player p)) return;
        e.setCancelled(true);
        PlayerClass c = switch (e.getRawSlot()) { case 2 -> PlayerClass.TANK; case 4 -> PlayerClass.HEALER; case 6 -> PlayerClass.GUNNER; default -> null; };
        if (c == null) return;
        chosen.put(p.getUniqueId(), c);
        p.sendMessage(tr(p, "mm.class.picked", tr(p, "mm.class." + c.id + ".name")));
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.8f, 1.4f);
        p.closeInventory();
    }

    // ── Handing out and gear ──────────────────────────────────────────────────

    /** Final classes for one team: what was picked stays, the rest is filled in. */
    public void assign(List<UUID> members) {
        Map<UUID, PlayerClass> picked = new HashMap<>();
        for (UUID id : members) if (chosen.containsKey(id)) picked.put(id, chosen.get(id));
        assigned.putAll(ClassBalance.fill(members, picked));
        if (task == null) task = Bukkit.getScheduler().runTaskTimer(plugin, this::tickAll, 20L, 20L);
    }

    public PlayerClass classOf(UUID id) { return assigned.get(id); }

    /** After the starter kit: the gear and hearts of the class. */
    public void applyKit(Player p) {
        PlayerClass c = assigned.get(p.getUniqueId());
        if (c == null || !enabled()) return;
        var cfg = plugin.getConfig();
        var inv = p.getInventory();
        removeModifiers(p);
        double hp = cfg.getDouble("classes." + c.id + ".extra-health", c.extraHealth), kb = cfg.getDouble("classes." + c.id + ".knockback-resistance", c.knockbackResistance);
        modify(p, Attribute.MAX_HEALTH, hpKey, hp);
        modify(p, Attribute.KNOCKBACK_RESISTANCE, kbKey, kb);
        switch (c) {
            case TANK -> {
                inv.setItem(0, new ItemStack(Material.STONE_SWORD));
                inv.setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
                inv.setItemInOffHand(new ItemStack(Material.SHIELD));
            }
            case HEALER -> {
                ItemStack staff = new ItemStack(Material.BLAZE_ROD);
                ItemMeta m = staff.getItemMeta();
                m.setDisplayName(tr(p, "mm.class.staff"));
                m.getPersistentDataContainer().set(staffKey, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
                staff.setItemMeta(m);
                inv.setItem(3, staff);
                inv.addItem(new ItemStack(Material.GOLDEN_APPLE, 2));
            }
            case GUNNER -> {
                ItemStack bow = new ItemStack(Material.BOW);
                bow.addUnsafeEnchantment(Enchantment.POWER, cfg.getInt("classes.gunner.bow-power", 2));
                inv.setItem(2, bow);
                inv.setItem(9, new ItemStack(Material.ARROW, cfg.getInt("classes.gunner.start-arrows", 40)));
            }
        }
        var max = p.getAttribute(Attribute.MAX_HEALTH);
        p.setHealth(Math.min(max != null ? max.getValue() : 20.0, Math.max(1, p.getHealth() + Math.max(0, hp))));
        p.sendMessage(tr(p, "mm.class.you-are", tr(p, "mm.class." + c.id + ".name")));
    }

    private void modify(Player p, Attribute attr, NamespacedKey key, double amount) {
        AttributeInstance a = p.getAttribute(attr);
        if (a == null || amount == 0) return;
        a.addModifier(new AttributeModifier(key, amount, AttributeModifier.Operation.ADD_NUMBER));
    }

    private void removeModifiers(Player p) {
        for (var pair : List.of(Map.entry(Attribute.MAX_HEALTH, hpKey), Map.entry(Attribute.KNOCKBACK_RESISTANCE, kbKey))) {
            AttributeInstance a = p.getAttribute(pair.getKey());
            if (a != null) a.removeModifier(pair.getValue());
        }
    }

    // ── The healer's staff, the aura and the gunner's arrows ──────────────────

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        ItemStack it = e.getItem();
        if (it == null || it.getType() != Material.BLAZE_ROD || !it.hasItemMeta()
                || !it.getItemMeta().getPersistentDataContainer().has(staffKey, org.bukkit.persistence.PersistentDataType.BYTE)) return;
        Player p = e.getPlayer();
        e.setCancelled(true);
        long now = System.currentTimeMillis();
        long ready = staffReadyAtMs.getOrDefault(p.getUniqueId(), 0L);
        if (now < ready) { p.sendActionBar(net.kyori.adventure.text.Component.text(tr(p, "mm.class.staff-cooldown", (ready - now) / 1000 + 1))); return; }
        var cfg = plugin.getConfig();
        staffReadyAtMs.put(p.getUniqueId(), now + cfg.getInt("classes.healer.staff-cooldown-seconds", 25) * 1000L);
        double radius = cfg.getDouble("classes.healer.staff-radius", 8), amount = cfg.getDouble("classes.healer.staff-heal", 8);
        int healed = 0;
        for (Player mate : teammatesNear(p, radius, true)) { heal(mate, amount); healed++; }
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.5f);
        p.sendActionBar(net.kyori.adventure.text.Component.text(tr(p, "mm.class.staff-used", healed)));
    }

    private void tickAll() {
        tick++;
        var cfg = plugin.getConfig();
        int auraEvery = Math.max(1, cfg.getInt("classes.healer.aura-seconds", 4)), arrowEvery = Math.max(1, cfg.getInt("classes.gunner.arrow-seconds", 4));
        for (var en : assigned.entrySet()) {
            Player p = Bukkit.getPlayer(en.getKey());
            if (p == null || !p.isOnline() || p.isDead() || nl.kmc.core.Ghosts.isOut(p)) continue;
            if (en.getValue() == PlayerClass.HEALER && tick % auraEvery == 0) {
                for (Player mate : teammatesNear(p, cfg.getDouble("classes.healer.aura-radius", 6), false)) heal(mate, cfg.getDouble("classes.healer.aura-heal", 1));
            } else if (en.getValue() == PlayerClass.GUNNER && tick % arrowEvery == 0) {
                int have = 0;
                for (ItemStack s : p.getInventory().getContents()) if (s != null && s.getType() == Material.ARROW) have += s.getAmount();
                if (have < cfg.getInt("classes.gunner.max-arrows", 40)) p.getInventory().addItem(new ItemStack(Material.ARROW, 1));
            }
        }
    }

    private List<Player> teammatesNear(Player p, double radius, boolean includeSelf) {
        List<Player> out = new ArrayList<>();
        var tm = plugin.getKmcCore().getTeamManager();
        var mine = tm.getTeamByPlayer(p.getUniqueId());
        for (Player o : p.getWorld().getPlayers()) {
            if (o.isDead() || nl.kmc.core.Ghosts.isOut(o) || (!includeSelf && o.equals(p))) continue;
            var theirs = tm.getTeamByPlayer(o.getUniqueId());
            if (mine == null || theirs == null || !mine.getId().equals(theirs.getId())) { if (!o.equals(p)) continue; }
            if (o.getLocation().distanceSquared(p.getLocation()) <= radius * radius) out.add(o);
        }
        return out;
    }

    private void heal(Player p, double amount) {
        var max = p.getAttribute(Attribute.MAX_HEALTH);
        double cap = max != null ? max.getValue() : 20.0;
        if (p.getHealth() >= cap) return;
        p.setHealth(Math.min(cap, p.getHealth() + amount));
        p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 2, 0), 3, 0.3, 0.2, 0.3, 0);
    }

    // ── End ───────────────────────────────────────────────────────────────────

    public void clearAll() {
        if (task != null) { task.cancel(); task = null; }
        for (UUID id : new ArrayList<>(assigned.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) removeModifiers(p);
        }
        assigned.clear();
        chosen.clear();
        staffReadyAtMs.clear();
        tick = 0;
    }
}
