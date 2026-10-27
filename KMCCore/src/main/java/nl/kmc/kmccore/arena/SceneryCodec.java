package nl.kmc.kmccore.arena;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * The file format of an arena's scenery: what the block snapshot cannot hold — the contents of chests and furnaces, the
 * text of signs, banner patterns, skulls, command blocks and spawners ("tiles"), and every persistent entity in the arena
 * (armor stands, item frames, paintings, display entities, villagers ...). Plain Java, gzipped, written to a temporary file
 * first. What exactly goes into each record is up to {@link ArenaScenery}; this class only keeps and checks them.
 */
public final class SceneryCodec {

    private SceneryCodec() { }

    private static final int MAGIC = 0x4B4D4353;      // "KMCS"
    private static final int VERSION = 1;

    /** A tile entity at a block: its kind (container, sign, banner, skull, command, spawner) and its serialised data. */
    public record Tile(int x, int y, int z, String kind, byte[] data) { }

    /** An entity: its type key, where it stands and its full serialised NBT. */
    public record Ent(String type, double x, double y, double z, float yaw, float pitch, byte[] nbt) { }

    public record Scenery(String world, List<Tile> tiles, List<Ent> entities) {
        public Scenery {
            tiles = List.copyOf(tiles);
            entities = List.copyOf(entities);
        }

        public boolean isEmpty() { return tiles.isEmpty() && entities.isEmpty(); }
    }

    public static byte[] encode(Scenery s) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(raw))) {
            out.writeInt(MAGIC);
            out.writeInt(VERSION);
            out.writeUTF(s.world() == null ? "" : s.world());
            out.writeInt(s.tiles().size());
            for (Tile t : s.tiles()) {
                out.writeInt(t.x()); out.writeInt(t.y()); out.writeInt(t.z());
                out.writeUTF(t.kind());
                out.writeInt(t.data().length);
                out.write(t.data());
            }
            out.writeInt(s.entities().size());
            for (Ent e : s.entities()) {
                out.writeUTF(e.type());
                out.writeDouble(e.x()); out.writeDouble(e.y()); out.writeDouble(e.z());
                out.writeFloat(e.yaw()); out.writeFloat(e.pitch());
                out.writeInt(e.nbt().length);
                out.write(e.nbt());
            }
        }
        return raw.toByteArray();
    }

    /** @param maxRecords refuses a file that claims more tiles or entities than this; @param maxBytes the largest single record */
    public static Scenery decode(byte[] bytes, int maxRecords, int maxBytes) throws IOException {
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(bytes)))) {
            if (in.readInt() != MAGIC) throw new IOException("not a scenery file");
            int v = in.readInt();
            if (v != VERSION) throw new IOException("unknown scenery version " + v);
            String world = in.readUTF();
            int nt = in.readInt();
            if (nt < 0 || nt > maxRecords) throw new IOException("too many tile entities: " + nt);
            List<Tile> tiles = new ArrayList<>(nt);
            for (int i = 0; i < nt; i++) {
                int x = in.readInt(), y = in.readInt(), z = in.readInt();
                String kind = in.readUTF();
                tiles.add(new Tile(x, y, z, kind, readBytes(in, maxBytes)));
            }
            int ne = in.readInt();
            if (ne < 0 || ne > maxRecords) throw new IOException("too many entities: " + ne);
            List<Ent> ents = new ArrayList<>(ne);
            for (int i = 0; i < ne; i++) {
                String type = in.readUTF();
                double x = in.readDouble(), y = in.readDouble(), z = in.readDouble();
                float yaw = in.readFloat(), pitch = in.readFloat();
                ents.add(new Ent(type, x, y, z, yaw, pitch, readBytes(in, maxBytes)));
            }
            return new Scenery(world, tiles, ents);
        }
    }

    private static byte[] readBytes(DataInputStream in, int max) throws IOException {
        int n = in.readInt();
        if (n < 0 || n > max) throw new IOException("a record is too large: " + n + " bytes");
        byte[] b = new byte[n];
        in.readFully(b);
        return b;
    }

    public static void write(File file, Scenery s) throws IOException {
        byte[] data = encode(s);
        File parent = file.getAbsoluteFile().getParentFile();
        Files.createDirectories(parent.toPath());
        File tmp = new File(parent, file.getName() + ".tmp");
        Files.write(tmp.toPath(), data);
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    public static Scenery read(File file, int maxRecords, int maxBytes) throws IOException {
        return decode(Files.readAllBytes(file.toPath()), maxRecords, maxBytes);
    }
}
