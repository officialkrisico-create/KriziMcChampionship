package nl.kmc.skywars.listeners;

import nl.kmc.skywars.SkyWarsPlugin;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockMultiPlaceEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;

import java.util.LinkedHashMap;
import java.util.Map;

/** Remembers how every block was before the match changed it, so bridges, holes and water are gone when the next match starts. */
public final class MapMemory implements Listener {

    private final SkyWarsPlugin plugin;
    private final Map<Location, BlockData> before = new LinkedHashMap<>();

    public MapMemory(SkyWarsPlugin plugin) { this.plugin = plugin; }

    /** Puts everything back. Returns how many blocks. */
    public int restore() {
        int n = before.size();
        before.forEach((l, data) -> { if (l.getWorld() != null) l.getBlock().setBlockData(data, false); });
        before.clear();
        return n;
    }

    /** The arena was built again: what it looked like before no longer counts. */
    public void forget() { before.clear(); }

    private void keep(Block b, BlockData was) {
        var gm = plugin.getSkyWarsGameManagerV2();
        if (gm == null || !gm.getState().isRunning() || !b.getWorld().equals(plugin.getArenaManager().getWorld())) return;
        before.putIfAbsent(b.getLocation(), was);
    }

    /** For blocks the game itself changes, also when it is just ending. */
    public void remember(Block b) { before.putIfAbsent(b.getLocation(), b.getBlockData()); }

    private void keep(Block b) { keep(b, b.getBlockData()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (e instanceof BlockMultiPlaceEvent m) for (BlockState s : m.getReplacedBlockStates()) keep(s.getBlock(), s.getBlockData());
        else keep(e.getBlock(), e.getBlockReplacedState().getBlockData());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onBreak(BlockBreakEvent e) { keep(e.getBlock()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onBucket(PlayerBucketEmptyEvent e) { keep(e.getBlock()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onBucket(PlayerBucketFillEvent e) { keep(e.getBlock()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onFlow(BlockFromToEvent e) { keep(e.getToBlock()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onForm(BlockFormEvent e) { keep(e.getBlock()); }   // also spreading
    /** Grass under something heavy does not wither: the arena stays as it was built. */
    @EventHandler(ignoreCancelled = true) public void onWither(BlockFadeEvent e) {
        Material m = e.getBlock().getType();
        if ((m == Material.GRASS_BLOCK || m == Material.MYCELIUM || m.name().endsWith("_NYLIUM")) && e.getBlock().getWorld().equals(plugin.getArenaManager().getWorld())) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onFade(BlockFadeEvent e) { keep(e.getBlock()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onBurn(BlockBurnEvent e) { keep(e.getBlock()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onFall(EntityChangeBlockEvent e) { keep(e.getBlock()); }
}
