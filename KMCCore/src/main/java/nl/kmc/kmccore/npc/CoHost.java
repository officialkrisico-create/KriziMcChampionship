package nl.kmc.kmccore.npc;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.host.HostText;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.function.Predicate;

/**
 * A second presenter next to the host (the co-host): a mannequin with its own name, skin and speech bubble that stands a couple of blocks
 * beside the host, looks at the host and says a short remark now and then. It only exists while a session talks; it is spawned on the first
 * remark and removed again when the session ends. See {@code host.co-host.*} in config.yml.
 */
public final class CoHost {

    private final KMCCore plugin;
    private Mannequin body;
    private TextDisplay bubble;
    private BukkitTask hideTask;

    public CoHost(KMCCore plugin) { this.plugin = plugin; }

    private boolean valid() { return body != null && body.isValid() && bubble != null && bubble.isValid(); }

    /** Where the co-host stands: beside the host (to the right of where the host looks), {@code offset} blocks away. */
    static Location spotBeside(Location host, double offset) {
        Vector right = host.getDirection().setY(0);
        if (right.lengthSquared() < 1e-6) right = new Vector(0, 0, 1);
        right.normalize();
        right = new Vector(-right.getZ(), 0, right.getX());                // turned 90 degrees to the right
        Location at = host.clone().add(right.multiply(offset));
        at.setDirection(host.toVector().subtract(at.toVector()));          // looks at the host
        return at;
    }

    /** Shows {@code text} above the co-host for {@code seconds}; the co-host appears first if needed. False when the host is not placed. */
    public boolean say(String text, int seconds, Predicate<Player> viewers) {
        var presenter = plugin.getPresenter();
        Location hostAt = presenter == null ? null : presenter.position();
        if (hostAt == null || hostAt.getWorld() == null) return false;
        var cfg = plugin.getConfig();
        Location spot = spotBeside(hostAt, Math.max(1.0, cfg.getDouble("host.co-host.offset", 2.5)));
        if (!valid()) spawn(spot);
        if (!valid()) return false;
        body.teleport(spot);
        bubble.teleport(spot.clone().add(0, cfg.getDouble("host.npc.dialogue-height", 2.6), 0));
        bubble.text(LegacyComponentSerializer.legacySection().deserialize("§f" + HostText.color(text)));
        bubble.setVisibleByDefault(viewers == null);
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (viewers == null || viewers.test(p)) p.showEntity(plugin, bubble);
            else p.hideEntity(plugin, bubble);
        }
        if (hideTask != null) hideTask.cancel();
        hideTask = Bukkit.getScheduler().runTaskLater(plugin, this::clearBubble, Math.max(40L, seconds * 20L));
        return true;
    }

    public void clearBubble() {
        if (bubble == null || !bubble.isValid()) return;
        bubble.text(Component.empty());
        bubble.setVisibleByDefault(false);
        for (Player p : Bukkit.getOnlinePlayers()) p.hideEntity(plugin, bubble);
    }

    private void spawn(Location spot) {
        remove();
        try {
            body = spot.getWorld().spawn(spot, Mannequin.class, m -> {
                m.setImmovable(true);
                m.setGravity(false);
                m.setInvulnerable(true);
                m.setSilent(true);
                m.setPersistent(false);
                m.setDescription(null);
            });
            String name = plugin.getConfig().getString("host.co-host.name", "&b&lKMC Co-host");
            body.customName(LegacyComponentSerializer.legacySection().deserialize(HostText.color(name)));
            body.setCustomNameVisible(true);
            String skin = plugin.getConfig().getString("host.co-host.skin", "");
            if (skin != null && !skin.isBlank()) {
                try { body.setProfile(ResolvableProfile.resolvableProfile().name(skin.length() > 16 ? skin.substring(0, 16) : skin).build()); }
                catch (Throwable ignored) { }
            }
            bubble = spot.getWorld().spawn(spot.clone().add(0, plugin.getConfig().getDouble("host.npc.dialogue-height", 2.6), 0), TextDisplay.class, d -> {
                d.setBillboard(Display.Billboard.CENTER);
                d.setPersistent(false);
                d.setShadowed(true);
                d.setDefaultBackground(false);
                d.setBackgroundColor(org.bukkit.Color.fromARGB(110, 0, 0, 0));
                d.setLineWidth(220);
                d.setVisibleByDefault(false);
                d.text(Component.empty());
            });
        } catch (Throwable t) {
            plugin.getLogger().warning("[KMC] Co-host NPC unavailable: " + t);
        }
    }

    /** True for the co-host's body and bubble (they can not be hurt). */
    public boolean owns(org.bukkit.entity.Entity e) {
        return e != null && ((body != null && body.getUniqueId().equals(e.getUniqueId())) || (bubble != null && bubble.getUniqueId().equals(e.getUniqueId())));
    }

    public void remove() {
        if (hideTask != null) { hideTask.cancel(); hideTask = null; }
        if (body != null) { body.remove(); body = null; }
        if (bubble != null) { bubble.remove(); bubble = null; }
    }
}
