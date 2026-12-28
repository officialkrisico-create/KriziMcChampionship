package nl.kmc.tgttos.managers;

import nl.kmc.tgttos.TGTTOSPlugin;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * In-game map editor for admins ({@code /tgttos edit <id>}): the hotbar turns into six tools to build a map while walking around in it, with the
 * start spawns, checkpoints and finish box drawn as particles and the state in the action bar. The inventory is given back when you leave.
 * Everything goes through the same {@link MapManager.PartialMap} as the older /tgttos editmap commands, so both can be mixed.
 */
public final class MapEditor implements Listener {

    private enum Tool {
        SPAWN(0, Material.BLAZE_ROD, "§a§lStart-spawn", "§7Rechtsklik: spawn op jouw plek", "§7Sneak + rechtsklik: haal de laatste weg"),
        CHECKPOINT(1, Material.LODESTONE, "§b§lCheckpoint", "§7Rechtsklik: checkpoint op jouw plek", "§7Sneak + rechtsklik: haal de laatste weg"),
        FINISH(2, Material.GOLDEN_AXE, "§6§lFinish", "§7Linksklik op een blok: hoek 1", "§7Rechtsklik op een blok: hoek 2", "§7Sneak + rechtsklik in de lucht: wissen"),
        VOID(3, Material.ENDER_EYE, "§5§lVoid-hoogte", "§7Rechtsklik: void op jouw hoogte", "§7Sneak + rechtsklik: geen void"),
        SAVE(7, Material.LIME_DYE, "§a§lOpslaan", "§7Rechtsklik: sla de map op en stop"),
        EXIT(8, Material.RED_DYE, "§c§lStoppen", "§7Rechtsklik: stop zonder op te slaan");

        final int slot;
        final Material icon;
        final String name;
        final List<String> lore;

        Tool(int slot, Material icon, String name, String... lore) { this.slot = slot; this.icon = icon; this.name = name; this.lore = List.of(lore); }
    }

    private static final class Session {
        final String id;
        final ItemStack[] saved;
        Session(String id, ItemStack[] saved) { this.id = id; this.saved = saved; }
    }

    private final TGTTOSPlugin plugin;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final NamespacedKey toolKey;
    private BukkitTask task;

    public MapEditor(TGTTOSPlugin plugin) {
        this.plugin = plugin;
        this.toolKey = new NamespacedKey(plugin, "tgttos_tool");
    }

    public boolean isEditing(Player p) { return sessions.containsKey(p.getUniqueId()); }

    /** Starts (or restarts) editing a map: the map is created when it does not exist yet. */
    public void start(Player p, String id) {
        if (isEditing(p)) stop(p, "");
        var partial = plugin.getMapManager().beginEdit(id, p.getWorld());
        sessions.put(p.getUniqueId(), new Session(id, p.getInventory().getContents().clone()));
        p.getInventory().clear();
        for (Tool t : Tool.values()) p.getInventory().setItem(t.slot, item(t));
        p.sendMessage("§a[TGTTOS] Je bewerkt nu map §e" + id + "§a (" + partial.displayName + "). Gebruik de gereedschappen in je hotbar.");
        if (task == null) task = org.bukkit.Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 10L, 10L);
    }

    /** Stops editing and gives the inventory back. */
    public void stop(Player p, String message) {
        Session s = sessions.remove(p.getUniqueId());
        if (s == null) return;
        p.getInventory().setContents(s.saved);
        if (message != null && !message.isEmpty()) p.sendMessage(message);
        if (sessions.isEmpty() && task != null) { task.cancel(); task = null; }
    }

    public void stopAll() {
        for (UUID id : List.copyOf(sessions.keySet())) {
            Player p = org.bukkit.Bukkit.getPlayer(id);
            if (p != null) stop(p, "§7[TGTTOS] Bewerken gestopt.");
        }
        sessions.clear();
        if (task != null) { task.cancel(); task = null; }
    }

    private ItemStack item(Tool t) {
        ItemStack it = new ItemStack(t.icon);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(t.name);
        m.setLore(t.lore);
        m.getPersistentDataContainer().set(toolKey, PersistentDataType.STRING, t.name());
        it.setItemMeta(m);
        return it;
    }

    private Tool toolOf(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        String n = it.getItemMeta().getPersistentDataContainer().get(toolKey, PersistentDataType.STRING);
        if (n == null) return null;
        try { return Tool.valueOf(n); } catch (IllegalArgumentException e) { return null; }
    }

    // ── Tools ─────────────────────────────────────────────────────────────────

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        Session s = sessions.get(p.getUniqueId());
        if (s == null || e.getHand() != EquipmentSlot.HAND) return;
        Tool t = toolOf(e.getItem());
        if (t == null) return;
        e.setCancelled(true);
        Action a = e.getAction();
        boolean right = a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK;
        boolean left = a == Action.LEFT_CLICK_BLOCK;
        var partial = plugin.getMapManager().getPartial(s.id);
        switch (t) {
            case SPAWN -> {
                if (!right) return;
                if (p.isSneaking()) { if (!partial.startSpawns.isEmpty()) partial.startSpawns.remove(partial.startSpawns.size() - 1); }
                else partial.startSpawns.add(p.getLocation());
                p.sendMessage("§aStart-spawns: §f" + partial.startSpawns.size());
            }
            case CHECKPOINT -> {
                if (!right) return;
                if (p.isSneaking()) { if (!partial.checkpoints.isEmpty()) partial.checkpoints.remove(partial.checkpoints.size() - 1); }
                else partial.checkpoints.add(p.getLocation());
                p.sendMessage("§bCheckpoints: §f" + partial.checkpoints.size());
            }
            case FINISH -> {
                if (left && e.getClickedBlock() != null) {
                    partial.finishPos1 = e.getClickedBlock().getLocation();
                    p.sendMessage("§6Finish hoek 1 gezet.");
                } else if (a == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null) {
                    partial.finishPos2 = e.getClickedBlock().getLocation();
                    p.sendMessage("§6Finish hoek 2 gezet.");
                } else if (a == Action.RIGHT_CLICK_AIR && p.isSneaking()) {
                    partial.finishPos1 = null;
                    partial.finishPos2 = null;
                    p.sendMessage("§6Finish gewist.");
                }
            }
            case VOID -> {
                if (!right) return;
                if (p.isSneaking()) { partial.voidY = null; p.sendMessage("§5Geen void-hoogte."); }
                else { partial.voidY = p.getLocation().getBlockY(); p.sendMessage("§5Void-hoogte: Y " + partial.voidY + " (wie eronder komt, valt)."); }
            }
            case SAVE -> {
                if (!right) return;
                if (!partial.isComplete()) { p.sendMessage("§cMap nog niet compleet — mist: " + partial.missing()); return; }
                plugin.getMapManager().commitPartial(s.id);
                stop(p, "§a[TGTTOS] Map §e" + s.id + "§a opgeslagen.");
            }
            case EXIT -> {
                if (!right) return;
                stop(p, "§7[TGTTOS] Gestopt zonder op te slaan (de wijzigingen blijven staan tot /tgttos commit " + s.id + ").");
            }
        }
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        if (sessions.containsKey(e.getPlayer().getUniqueId()) && toolOf(e.getPlayer().getInventory().getItemInMainHand()) != null) e.setCancelled(true);
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        if (sessions.containsKey(e.getPlayer().getUniqueId()) && toolOf(e.getItemDrop().getItemStack()) != null) e.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { stop(e.getPlayer(), ""); }

    // ── Display ───────────────────────────────────────────────────────────────

    private void tick() {
        for (var en : sessions.entrySet()) {
            Player p = org.bukkit.Bukkit.getPlayer(en.getKey());
            if (p == null) continue;
            var partial = plugin.getMapManager().getPartial(en.getValue().id);
            p.sendActionBar(net.kyori.adventure.text.Component.text(
                    EditorGeometry.summary(partial.startSpawns.size(), partial.checkpoints.size(),
                            partial.finishPos1 != null, partial.finishPos2 != null, partial.voidY)));
            for (Location l : partial.startSpawns) mark(p, l, Color.LIME);
            for (Location l : partial.checkpoints) mark(p, l, Color.AQUA);
            if (partial.finishPos1 != null) mark(p, partial.finishPos1.clone().add(0.5, 0, 0.5), Color.ORANGE);
            if (partial.finishPos2 != null) mark(p, partial.finishPos2.clone().add(0.5, 0, 0.5), Color.ORANGE);
            if (partial.finishPos1 != null && partial.finishPos2 != null) {
                Location a = partial.finishPos1, b = partial.finishPos2;
                double[] box = EditorGeometry.finishBox(a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ());
                var dust = new Particle.DustOptions(Color.YELLOW, 1.2f);
                for (double[] pt : EditorGeometry.edgePoints(box, 1.0))
                    p.spawnParticle(Particle.DUST, pt[0], pt[1], pt[2], 1, 0, 0, 0, 0, dust);
            }
            if (partial.voidY != null) {
                var dust = new Particle.DustOptions(Color.PURPLE, 1.4f);
                Location c = p.getLocation();
                for (int dx = -6; dx <= 6; dx += 3)
                    for (int dz = -6; dz <= 6; dz += 3)
                        p.spawnParticle(Particle.DUST, c.getX() + dx, partial.voidY, c.getZ() + dz, 1, 0, 0, 0, 0, dust);
            }
        }
    }

    private void mark(Player p, Location l, Color c) {
        if (l.getWorld() == null || !l.getWorld().equals(p.getWorld())) return;
        var dust = new Particle.DustOptions(c, 1.6f);
        for (double y = 0; y <= 1.8; y += 0.45) p.spawnParticle(Particle.DUST, l.getX(), l.getY() + y, l.getZ(), 1, 0.05, 0, 0.05, 0, dust);
    }
}
