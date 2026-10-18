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
 * The file format of an arena's blocks: a box of blocks as a palette of block-data strings and a run-length list of
 * palette indexes (an arena in the sky is mostly air), gzipped. Plain Java: no server needed to write or read it,
 * and no external dependency. Written to a temporary file first, so a crash never leaves half a snapshot behind.
 */
public final class BlockCodec {

    private BlockCodec() { }

    private static final int MAGIC = 0x4B4D4341;     // "KMCA"
    private static final int VERSION = 1;

    /** A box of blocks: index = (y * sizeZ + z) * sizeX + x, relative to the minimum corner. */
    public record Snapshot(String world, int minX, int minY, int minZ, int sizeX, int sizeY, int sizeZ,
                           List<String> palette, int[] ids) {
        public long volume() { return (long) sizeX * sizeY * sizeZ; }

        public int index(int x, int y, int z) { return (y * sizeZ + z) * sizeX + x; }
    }

    public static byte[] encode(Snapshot s) throws IOException {
        if (s.ids().length != s.volume()) throw new IOException("size does not match the box");
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(raw))) {
            out.writeInt(MAGIC);
            out.writeInt(VERSION);
            out.writeUTF(s.world());
            out.writeInt(s.minX()); out.writeInt(s.minY()); out.writeInt(s.minZ());
            out.writeInt(s.sizeX()); out.writeInt(s.sizeY()); out.writeInt(s.sizeZ());
            out.writeInt(s.palette().size());
            for (String p : s.palette()) out.writeUTF(p);
            int i = 0;
            int n = s.ids().length;
            while (i < n) {
                int id = s.ids()[i], j = i + 1;
                while (j < n && s.ids()[j] == id) j++;
                varint(out, id);
                varint(out, j - i);
                i = j;
            }
        }
        return raw.toByteArray();
    }

    /** @param maxBlocks refuses a file claiming a bigger box than this (a damaged file must not eat the memory) */
    public static Snapshot decode(byte[] data, long maxBlocks) throws IOException {
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(data)))) {
            if (in.readInt() != MAGIC) throw new IOException("not an arena snapshot");
            int version = in.readInt();
            if (version != VERSION) throw new IOException("unknown snapshot version " + version);
            String world = in.readUTF();
            int minX = in.readInt(), minY = in.readInt(), minZ = in.readInt();
            int sx = in.readInt(), sy = in.readInt(), sz = in.readInt();
            long volume = (long) sx * sy * sz;
            if (sx <= 0 || sy <= 0 || sz <= 0 || volume > maxBlocks) throw new IOException("snapshot too large or damaged (" + volume + " blocks)");
            int paletteSize = in.readInt();
            if (paletteSize < 1 || paletteSize > 1_000_000) throw new IOException("damaged palette");
            List<String> palette = new ArrayList<>(paletteSize);
            for (int i = 0; i < paletteSize; i++) palette.add(in.readUTF());
            int[] ids = new int[(int) volume];
            int pos = 0;
            while (pos < ids.length) {
                int id = readVarint(in), run = readVarint(in);
                if (id < 0 || id >= paletteSize || run <= 0 || pos + run > ids.length) throw new IOException("damaged block data");
                java.util.Arrays.fill(ids, pos, pos + run, id);
                pos += run;
            }
            return new Snapshot(world, minX, minY, minZ, sx, sy, sz, palette, ids);
        }
    }

    public static void write(File file, Snapshot s) throws IOException {
        byte[] bytes = encode(s);
        File tmp = new File(file.getParentFile(), file.getName() + ".tmp");
        Files.createDirectories(file.getParentFile().toPath());
        Files.write(tmp.toPath(), bytes);
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    public static Snapshot read(File file, long maxBlocks) throws IOException {
        return decode(Files.readAllBytes(file.toPath()), maxBlocks);
    }

    private static void varint(DataOutputStream out, int v) throws IOException {
        while ((v & ~0x7F) != 0) { out.writeByte((v & 0x7F) | 0x80); v >>>= 7; }
        out.writeByte(v);
    }

    private static int readVarint(DataInputStream in) throws IOException {
        int result = 0, shift = 0;
        while (true) {
            int b = in.readUnsignedByte();
            result |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return result;
            shift += 7;
            if (shift > 28) throw new IOException("damaged number");
        }
    }
}
