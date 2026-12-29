package nl.kmc.chaos;

import org.bukkit.entity.Player;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * A push that is added to a player's own movement. {@code Player.setVelocity} replaces it, which would stop somebody who is walking;
 * the only message to the client that adds is the knockback of an explosion, so that is sent, without sound and far out of sight.
 */
final class Impulse {

    private static boolean ready, failed;
    private static Constructor<?> packet, vec;
    private static Method handle, send;
    private static java.lang.reflect.Field connection;
    private static Object nowhere, particle, sound, none;

    private Impulse() { }

    static boolean works(Logger log) {
        if (ready || failed) return ready;
        try {
            String mc = "net.minecraft.";
            Class<?> v = Class.forName(mc + "world.phys.Vec3"), list = Class.forName(mc + "util.random.WeightedList");
            vec = v.getConstructor(double.class, double.class, double.class);
            nowhere = vec.newInstance(0, -5000, 0);
            particle = Class.forName(mc + "core.particles.ParticleTypes").getField("POOF").get(null);
            sound = Class.forName(mc + "sounds.SoundEvents").getField("GENERIC_EXPLODE").get(null);
            none = list.getMethod("of").invoke(null);
            packet = Class.forName(mc + "network.protocol.game.ClientboundExplodePacket").getConstructor(v, float.class, int.class, Optional.class,
                    Class.forName(mc + "core.particles.ParticleOptions"), Class.forName(mc + "core.Holder"), list, boolean.class);
            handle = Class.forName("org.bukkit.craftbukkit.entity.CraftPlayer").getMethod("getHandle");
            connection = Class.forName(mc + "server.level.ServerPlayer").getField("connection");
            send = connection.getType().getMethod("send", Class.forName(mc + "network.protocol.Packet"));
            ready = true;
        } catch (ReflectiveOperationException | LinkageError e) {
            failed = true;
            log.severe("Deze serverversie kent de duw van Chaos Carousel niet: de vloer neemt spelers niet mee en de besturing draait niet om. " + e);
        }
        return ready;
    }

    static void send(Player p, double x, double y, double z) {
        if (!ready) return;
        try { send.invoke(connection.get(handle.invoke(p)), packet.newInstance(nowhere, 0f, 0, Optional.of(vec.newInstance(x, y, z)), particle, sound, none, false)); }
        catch (ReflectiveOperationException e) { ready = false; failed = true; }
    }
}
