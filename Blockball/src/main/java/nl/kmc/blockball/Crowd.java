package nl.kmc.blockball;

import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.*;
import org.bukkit.entity.BlockDisplay;
import org.joml.Quaternionf;

import java.util.*;

/** The fans on the stands: they do the wave and they sing. Their seats are in the arena config ("crowd"). */
final class Crowd {

    private static final Material[] SHIRTS = {Material.RED_WOOL, Material.BLUE_WOOL, Material.YELLOW_WOOL, Material.LIME_WOOL, Material.ORANGE_WOOL, Material.PURPLE_WOOL};
    private static final Material[] FACES = {Material.TERRACOTTA, Material.BROWN_TERRACOTTA, Material.WHITE_TERRACOTTA, Material.ORANGE_TERRACOTTA};
    /** Half tones above the lowest note, -1 is a pause, -2 a clap; one step is four ticks. */
    private static final int[][] SONGS = {
            {7, 7, 12, 12, 7, 7, 4, -1, 5, 5, 9, 9, 7, -1, -2, -2, 7, 7, 12, 12, 14, 14, 16, -1, 14, 12, 11, 14, 12, -1, -2, -2},
            {12, -1, 12, 9, 12, -1, 7, -1, -2, -1, -2, -2, -1, -2, -2, -1, 12, -1, 12, 9, 12, -1, 14, -1, -2, -1, -2, -2, -1, -2, -2, -1}};

    private record Fan(BlockDisplay shirt, BlockDisplay face, double turn, Material own) { }

    private final List<Fan> fans = new ArrayList<>();
    private final Location middle;
    private int age, wave = -1, rounds, song = -1, songAt;
    private Material shirt;
    int waves, songs;

    Crowd(List<Location> seats, Location middle) {
        this.middle = middle;
        Random r = new Random(5);
        for (Location l : seats) {
            Material own = SHIRTS[r.nextInt(SHIRTS.length)];
            BlockDisplay a = Boxes.block(l, own), b = Boxes.block(l, FACES[r.nextInt(FACES.length)]);
            fans.add(new Fan(a, b, (Math.atan2(l.getZ() - middle.getZ(), l.getX() - middle.getX()) + Math.PI) / (2 * Math.PI), own));
            pose(fans.get(fans.size() - 1), 0, 0);
        }
    }

    int size() { return fans.size(); }

    /** @param team the colour of the shirts for as long as it lasts, or null for everybody his own */
    void wave(Material team, int times) {
        if (fans.isEmpty()) return;
        if (team != null) { shirt = Material.valueOf(team.name().replace("_CONCRETE", "_WOOL")); fans.forEach(f -> f.shirt.setBlock(shirt.createBlockData())); }
        if (wave < 0) { wave = 0; waves++; }
        rounds = Math.max(rounds, times);
    }

    void sing(int which) { if (song >= 0) return; song = Math.floorMod(which, SONGS.length); songAt = 0; songs++; }

    void tick() {
        age += 2;
        if (wave >= 0) {
            double at = wave / 50.0;
            for (Fan f : fans) {
                double behind = at - f.turn - Math.floor(at - f.turn);                         // how long ago the wave came past, in rounds
                boolean began = at >= f.turn && Math.floor(at - f.turn) < rounds;
                if (began && behind < 0.24) pose(f, Math.sin(behind / 0.24 * Math.PI), 2); else if (behind < 0.32) pose(f, 0, 2);
            }
            wave += 2;
            if (at > rounds + 1) { wave = -1; rounds = 0; if (shirt != null) { fans.forEach(f -> f.shirt.setBlock(f.own.createBlockData())); shirt = null; } }
        }
        if (song >= 0 && age % 4 == 0) {
            int n = SONGS[song][songAt];
            World w = middle.getWorld();
            if (n == -2) w.playSound(middle, Sound.BLOCK_WOOL_BREAK, SoundCategory.RECORDS, 2.4f, 0.7f);
            else if (n >= 0) for (Sound s : new Sound[]{Sound.BLOCK_NOTE_BLOCK_DIDGERIDOO, Sound.BLOCK_NOTE_BLOCK_COW_BELL}) w.playSound(middle, s, SoundCategory.RECORDS, s == Sound.BLOCK_NOTE_BLOCK_COW_BELL ? 0.9f : 2.6f, (float) Math.pow(2, (n - 12) / 12.0));
            if (++songAt >= SONGS[song].length) song = -1;
        }
    }

    private void pose(Fan f, double up, int ticks) {
        Quaternionf q = new Quaternionf();
        Boxes.put(f.shirt, 0, 0.45 + up * 0.9, 0, q, 0.62, 0.9, 0.5, ticks);
        Boxes.put(f.face, 0, 1.15 + up * 1.0, 0, q, 0.48, 0.48, 0.48, ticks);
    }

    void clear() { for (Fan f : fans) { f.shirt.remove(); f.face.remove(); } fans.clear(); wave = song = -1; }
}
