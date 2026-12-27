package nl.kmc.hitw.managers;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The charged jump: whoever stays crouched for a while (default 1.2 s) is "charged" and gets one much higher jump (Jump Boost, about a
 * block more than a normal jump) for the next few seconds. The tall bars of the CHARGE walls are only to be cleared with it. The boost is
 * taken away at take-off, so it is exactly one jump.
 */
final class ChargedJump {

    private static final class St { int sneakTicks; boolean charged; long until; boolean wasGround = true; }

    private final JavaPlugin plugin;
    private final Map<UUID, St> state = new HashMap<>();

    ChargedJump(JavaPlugin plugin) { this.plugin = plugin; }

    private boolean enabled() { return plugin.getConfig().getBoolean("charged-jump.enabled", true); }

    /** Called every tick for every living player. */
    void tick(Player p) {
        if (!enabled()) return;
        St st = state.computeIfAbsent(p.getUniqueId(), k -> new St());
        int need = (int) Math.max(5, Math.round(plugin.getConfig().getDouble("charged-jump.charge-seconds", 1.2) * 20));
        long now = System.currentTimeMillis();

        st.sneakTicks = p.isSneaking() ? st.sneakTicks + 1 : 0;
        if (!st.charged && st.sneakTicks >= need) {
            st.charged = true;
            long window = Math.round(plugin.getConfig().getDouble("charged-jump.window-seconds", 3.0) * 1000);
            st.until = now + window;
            int amp = Math.max(0, plugin.getConfig().getInt("charged-jump.amplifier", 1));
            p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, (int) (window / 50) + 10, amp, true, false, false));
            p.sendActionBar(net.kyori.adventure.text.Component.text(nl.kmc.kmccore.KMCCore.getInstance().getLanguageManager().tr(p, "hitw.charged")));
            p.playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, 0.7f, 1.7f);
            p.getWorld().spawnParticle(Particle.END_ROD, p.getLocation().add(0, 0.2, 0), 14, 0.3, 0.1, 0.3, 0.05);
        }
        if (st.charged) {
            if (now % 200 < 50) p.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, p.getLocation().add(0, 0.1, 0), 3, 0.25, 0.05, 0.25, 0.02);
            boolean tookOff = st.wasGround && !p.isOnGround() && p.getVelocity().getY() > 0.2;
            if (tookOff || now > st.until) {                       // one jump, or the window is over
                p.removePotionEffect(PotionEffectType.JUMP_BOOST);
                st.charged = false;
                st.sneakTicks = 0;
            }
        }
        st.wasGround = p.isOnGround();
    }

    void clear(Player p) {
        if (p != null) p.removePotionEffect(PotionEffectType.JUMP_BOOST);
        state.remove(p == null ? null : p.getUniqueId());
    }

    void clearAll() {
        for (UUID id : state.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.removePotionEffect(PotionEffectType.JUMP_BOOST);
        }
        state.clear();
    }
}
