package nl.kmc.kmccore.arena;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import nl.kmc.kmccore.KMCCore;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Banner;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.CommandBlock;
import org.bukkit.block.Container;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.block.Sign;
import org.bukkit.block.Skull;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.inventory.ItemStack;
import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Reads and puts back the scenery of an arena that the block snapshot cannot hold: the contents of chests, furnaces and
 * barrels, the text of signs, banner patterns, skulls, command blocks and spawners, and every persistent entity (armor stands,
 * item frames, paintings, display entities, villagers ...). Entities are saved as their complete NBT, so nothing about them is lost.
 * Every record is handled on its own: one that cannot be read or put back is counted and skipped, never fatal.
 */
public final class ArenaScenery {

    private static final GsonComponentSerializer GSON = GsonComponentSerializer.gson();

    private final KMCCore plugin;

    public ArenaScenery(KMCCore plugin) { this.plugin = plugin; }

    public boolean enabled() { return plugin.getConfig().getBoolean("arena-snapshots.include-scenery", true); }

    public int maxRecords() { return Math.max(100, plugin.getConfig().getInt("arena-snapshots.max-scenery-records", 20000)); }

    public int maxRecordBytes() { return 4 * 1024 * 1024; }

    /** What came of putting scenery back. */
    public record Applied(int tiles, int entitiesAdded, int entitiesKept, int failed) { }

    // ── Reading ─────────────────────────────────────────────────

    /** Reads the scenery inside {@code b} (minX, minY, minZ, maxX, maxY, maxZ), a few chunks per tick. */
    public void capture(World w, int[] b, Consumer<SceneryCodec.Scenery> done, Consumer<String> warn) {
        List<int[]> chunks = new ArrayList<>();
        for (int cx = b[0] >> 4; cx <= b[3] >> 4; cx++)
            for (int cz = b[2] >> 4; cz <= b[5] >> 4; cz++) chunks.add(new int[]{cx, cz});
        List<SceneryCodec.Tile> tiles = new ArrayList<>();
        List<SceneryCodec.Ent> ents = new ArrayList<>();
        int[] failed = {0};
        int limit = maxRecords();
        new BukkitRunnable() {
            int next;

            @Override public void run() {
                try {
                    for (int n = 0; n < 4 && next < chunks.size(); n++, next++) {
                        int[] cc = chunks.get(next);
                        Chunk c = w.getChunkAt(cc[0], cc[1]);
                        for (BlockState st : c.getTileEntities(false)) {
                            if (tiles.size() >= limit) break;
                            if (!inside(b, st.getX(), st.getY(), st.getZ())) continue;
                            try {
                                SceneryCodec.Tile t = tile(st);
                                if (t != null) tiles.add(t);
                            } catch (Throwable ex) { failed[0]++; }
                        }
                        for (Entity e : c.getEntities()) {
                            if (ents.size() >= limit) break;
                            Location l = e.getLocation();
                            if (!worthSaving(e) || !inside(b, l.getBlockX(), l.getBlockY(), l.getBlockZ())) continue;
                            try {
                                ents.add(new SceneryCodec.Ent(e.getType().key().asString(), l.getX(), l.getY(), l.getZ(),
                                        l.getYaw(), l.getPitch(), Bukkit.getUnsafe().serializeEntity(e)));
                            } catch (Throwable ex) { failed[0]++; }
                        }
                    }
                    if (next < chunks.size()) return;
                    cancel();
                    if (failed[0] > 0) warn.accept("§e" + failed[0] + " onderdelen van de omgeving konden niet worden gelezen en zijn overgeslagen.");
                    if (tiles.size() >= limit || ents.size() >= limit) warn.accept("§eDe omgeving is afgekapt op " + limit + " onderdelen per soort.");
                    done.accept(new SceneryCodec.Scenery(w.getName(), tiles, ents));
                } catch (Throwable t) {
                    cancel();
                    warn.accept("§cDe omgeving (entities, kistinhoud, borden) kon niet worden gelezen: " + t);
                    done.accept(null);
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private static boolean inside(int[] b, int x, int y, int z) {
        return x >= b[0] && x <= b[3] && y >= b[1] && y <= b[4] && z >= b[2] && z <= b[5];
    }

    /** Only what is part of the scenery: persistent, not a player, not a thing that lies or flies around. */
    private static boolean worthSaving(Entity e) {
        return e.isValid() && e.isPersistent() && !(e instanceof Player) && !(e instanceof Item)
                && !(e instanceof ExperienceOrb) && !(e instanceof Projectile);
    }

    private SceneryCodec.Tile tile(BlockState st) throws IOException {
        int x = st.getX(), y = st.getY(), z = st.getZ();
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(raw);
        if (st instanceof Sign sign) {
            out.writeBoolean(sign.isWaxed());
            for (Side side : Side.values()) {
                SignSide ss = sign.getSide(side);
                out.writeUTF(ss.getColor() == null ? "" : ss.getColor().name());
                out.writeBoolean(ss.isGlowingText());
                List<Component> lines = ss.lines();
                for (int i = 0; i < 4; i++) out.writeUTF(GSON.serialize(i < lines.size() ? lines.get(i) : Component.empty()));
            }
            return new SceneryCodec.Tile(x, y, z, "sign", raw.toByteArray());
        }
        if (st instanceof Banner banner) {
            List<Pattern> patterns = banner.getPatterns();
            out.writeInt(patterns.size());
            for (Pattern p : patterns) {
                out.writeUTF(p.getColor().name());
                out.writeUTF(String.valueOf(Registry.BANNER_PATTERN.getKey(p.getPattern())));
            }
            return new SceneryCodec.Tile(x, y, z, "banner", raw.toByteArray());
        }
        if (st instanceof Skull skull) {
            PlayerProfile pr = skull.getPlayerProfile();
            if (pr == null) return null;
            out.writeUTF(pr.getName() == null ? "" : pr.getName());
            out.writeUTF(pr.getId() == null ? "" : pr.getId().toString());
            var props = pr.getProperties();
            out.writeInt(props.size());
            for (var p : props) {
                out.writeUTF(p.getName());
                out.writeUTF(p.getValue());
                out.writeUTF(p.getSignature() == null ? "" : p.getSignature());
            }
            return new SceneryCodec.Tile(x, y, z, "skull", raw.toByteArray());
        }
        if (st instanceof CommandBlock cb) {
            out.writeUTF(cb.getCommand() == null ? "" : cb.getCommand());
            return new SceneryCodec.Tile(x, y, z, "command", raw.toByteArray());
        }
        if (st instanceof CreatureSpawner sp) {
            EntityType t = sp.getSpawnedType();
            out.writeUTF(t == null ? "" : t.key().asString());
            return new SceneryCodec.Tile(x, y, z, "spawner", raw.toByteArray());
        }
        if (st instanceof Container c) {
            ItemStack[] items = c.getSnapshotInventory().getContents();
            boolean any = false;
            for (ItemStack it : items) if (it != null && !it.getType().isAir()) { any = true; break; }
            if (!any) return null;                                   // an empty chest is just the block
            return new SceneryCodec.Tile(x, y, z, "container", ItemStack.serializeItemsAsBytes(items));
        }
        return null;
    }

    // ── Putting back ───────────────────────────────────────────

    /**
     * Puts the tile contents back and spawns the entities that are missing. An entity that is already there (same type, within a
     * block of where it was) is left alone, so restoring twice never doubles anything. With {@code removeExtra} the persistent
     * entities in the box that are not in the scenery are removed too.
     */
    public Applied apply(World w, SceneryCodec.Scenery s, int[] bounds, boolean removeExtra) {
        int tiles = 0, added = 0, kept = 0, failed = 0;
        for (SceneryCodec.Tile t : s.tiles()) {
            try {
                if (putTile(w.getBlockAt(t.x(), t.y(), t.z()), t)) tiles++;
            } catch (Throwable ex) { failed++; }
        }
        List<Entity> present = new ArrayList<>();
        if (bounds != null) {
            for (int cx = bounds[0] >> 4; cx <= bounds[3] >> 4; cx++)
                for (int cz = bounds[2] >> 4; cz <= bounds[5] >> 4; cz++)
                    for (Entity e : w.getChunkAt(cx, cz).getEntities()) {
                        Location l = e.getLocation();
                        if (worthSaving(e) && inside(bounds, l.getBlockX(), l.getBlockY(), l.getBlockZ())) present.add(e);
                    }
        }
        List<Entity> matched = new ArrayList<>();
        for (SceneryCodec.Ent e : s.entities()) {
            try {
                Entity twin = null;
                for (Entity p : present) {
                    if (matched.contains(p) || !p.getType().key().asString().equals(e.type())) continue;
                    Location l = p.getLocation();
                    double dx = l.getX() - e.x(), dy = l.getY() - e.y(), dz = l.getZ() - e.z();
                    if (dx * dx + dy * dy + dz * dz <= 1.0) { twin = p; break; }
                }
                if (twin != null) { matched.add(twin); kept++; continue; }
                Entity made = Bukkit.getUnsafe().deserializeEntity(e.nbt(), w, false);
                if (made == null) { failed++; continue; }
                if (made.spawnAt(new Location(w, e.x(), e.y(), e.z(), e.yaw(), e.pitch()))) added++;
                else failed++;
            } catch (Throwable ex) { failed++; }
        }
        if (removeExtra) for (Entity p : present) if (!matched.contains(p)) p.remove();
        return new Applied(tiles, added, kept, failed);
    }

    private boolean putTile(Block b, SceneryCodec.Tile t) throws IOException {
        BlockState st = b.getState();
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(t.data()));
        switch (t.kind()) {
            case "container" -> {
                if (!(st instanceof Container c)) return false;
                ItemStack[] items = ItemStack.deserializeItemsFromBytes(t.data());
                var inv = c.getSnapshotInventory();
                ItemStack[] fit = new ItemStack[inv.getSize()];
                System.arraycopy(items, 0, fit, 0, Math.min(items.length, fit.length));
                inv.setContents(fit);
                return st.update(true, false);
            }
            case "sign" -> {
                if (!(st instanceof Sign sign)) return false;
                sign.setWaxed(in.readBoolean());
                for (Side side : Side.values()) {
                    SignSide ss = sign.getSide(side);
                    String color = in.readUTF();
                    if (!color.isEmpty()) { try { ss.setColor(DyeColor.valueOf(color)); } catch (IllegalArgumentException ignored) { } }
                    ss.setGlowingText(in.readBoolean());
                    for (int i = 0; i < 4; i++) ss.line(i, GSON.deserialize(in.readUTF()));
                }
                return st.update(true, false);
            }
            case "banner" -> {
                if (!(st instanceof Banner banner)) return false;
                int n = in.readInt();
                List<Pattern> patterns = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    DyeColor color = DyeColor.valueOf(in.readUTF());
                    var type = Registry.BANNER_PATTERN.get(org.bukkit.NamespacedKey.fromString(in.readUTF()));
                    if (type != null) patterns.add(new Pattern(color, type));
                }
                banner.setPatterns(patterns);
                return st.update(true, false);
            }
            case "skull" -> {
                if (!(st instanceof Skull skull)) return false;
                String name = in.readUTF(), id = in.readUTF();
                PlayerProfile pr = Bukkit.createProfile(id.isEmpty() ? null : UUID.fromString(id), name.isEmpty() ? null : name);
                int n = in.readInt();
                for (int i = 0; i < n; i++) {
                    String pn = in.readUTF(), pv = in.readUTF(), sig = in.readUTF();
                    pr.setProperty(new com.destroystokyo.paper.profile.ProfileProperty(pn, pv, sig.isEmpty() ? null : sig));
                }
                skull.setPlayerProfile(pr);
                return st.update(true, false);
            }
            case "command" -> {
                if (!(st instanceof CommandBlock cb)) return false;
                cb.setCommand(in.readUTF());
                return st.update(true, false);
            }
            case "spawner" -> {
                if (!(st instanceof CreatureSpawner sp)) return false;
                String type = in.readUTF();
                if (!type.isEmpty()) {
                    EntityType et = Registry.ENTITY_TYPE.get(org.bukkit.NamespacedKey.fromString(type));
                    if (et != null) sp.setSpawnedType(et);
                }
                return st.update(true, false);
            }
            default -> { return false; }
        }
    }
}
