package nl.kmc.kmccore.arena;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class ArenaCoreTest {

    // ── Names ─────────────────────────────────────────────────────────────────

    @Test
    void namesAreSafeAndDeterministic() {
        assertEquals("knockout_kings", ArenaNames.clean("Knockout Kings"));
        assertEquals("a_b", ArenaNames.clean("  a/../b  "));
        assertNull(ArenaNames.clean("///"));
        assertEquals("kmc_knockout_kings", ArenaNames.worldName("knockout_kings", "main"));
        assertEquals("kmc_knockout_kings_big_map", ArenaNames.worldName("knockout_kings", "Big Map"));
        assertEquals(ArenaNames.worldName("kk", "x"), ArenaNames.worldName("kk", "x"));
        assertEquals("etc", ArenaNames.arenaId("../etc"), "a path trick is cleaned to a plain name");
    }

    @Test
    void anArenaIdCanNeverBeASystemFolder() {
        assertNull(ArenaNames.arenaId("_removed"));
        assertNull(ArenaNames.arenaId("backups"));
    }

    private static final Map<String, String> GAMES = new LinkedHashMap<>(Map.of(
            "knockout_kings", "Knockout Kings", "team_skywars", "Team SkyWars", "spleef_teams", "Spleef Teams",
            "skybound_sprint", "Skybound Sprint", "sprint_relay", "Sprint Relay", "tgttos", "TGTTOS"));

    @Test
    void gamesAreFoundByIdInitialsAndPrefix() {
        assertEquals("knockout_kings", ArenaNames.resolveGame("knockout_kings", GAMES).id());
        assertEquals("knockout_kings", ArenaNames.resolveGame("kk", GAMES).id());
        assertEquals("tgttos", ArenaNames.resolveGame("TGTTOS", GAMES).id());
        assertEquals("team_skywars", ArenaNames.resolveGame("skywars", GAMES).id());
        assertEquals("spleef_teams", ArenaNames.resolveGame("spl", GAMES).id());
    }

    @Test
    void anAmbiguousNameIsNeverPickedRandomly() {
        var m = ArenaNames.resolveGame("sp", GAMES);       // spleef, sprint relay (and skybound sprint? no: "sp" prefix)
        assertFalse(m.found());
        assertTrue(m.ambiguous());
        assertTrue(m.candidates().containsAll(List.of("spleef_teams", "sprint_relay")));
        assertFalse(ArenaNames.resolveGame("nope", GAMES).found());
    }

    // ── Reading an arena out of a config ──────────────────────────────────────

    private static YamlConfiguration cfg() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("arena.world", "kmc_knockout_kings");
        y.set("arena.spawns", List.of(
                Map.of("x", 10.5, "y", 65.0, "z", -3.5, "yaw", 90.0, "pitch", 0.0),
                Map.of("x", 20.5, "y", 65.0, "z", 4.5)));
        y.set("arena.cornucopia.x1", 0); y.set("arena.cornucopia.y1", 60); y.set("arena.cornucopia.z1", 0);
        y.set("arena.cornucopia.x2", 8); y.set("arena.cornucopia.y2", 70); y.set("arena.cornucopia.z2", 8);
        y.set("points.kill", 50);
        return y;
    }

    @Test
    void theArenaIsFoundWithoutKnowingTheGame() {
        var tree = ArenaSpec.extract(cfg(), ArenaSpec.DEFAULT_SECTIONS);
        assertEquals(1, tree.size(), "only the arena section, not the points");
        assertEquals("kmc_knockout_kings", ArenaSpec.findWorld(tree));
        assertEquals(2, ArenaSpec.points(tree).size());
        assertEquals(1, ArenaSpec.regions(tree).size());
        assertEquals(Map.of("points", 2, "regions", 1, "spawns", 2), ArenaSpec.summary(tree));
        assertEquals(10.5, ArenaSpec.firstPoint(tree).x());
        int[] b = ArenaSpec.bounds(tree, 2);
        assertArrayEquals(new int[]{-2, 58, -6, 23, 72, 10}, b);
    }

    @Test
    void theShippedDefaultIsNotAnArenaButARealOneIs() {
        YamlConfiguration def = new YamlConfiguration();
        def.set("arena.world", "");
        def.set("arena.spawns", List.of());
        var defTree = ArenaSpec.extract(def, ArenaSpec.DEFAULT_SECTIONS);
        String defHash = ArenaSpec.hash(defTree);
        assertFalse(ArenaSpec.meaningful(defTree, defHash));
        assertTrue(ArenaSpec.meaningful(ArenaSpec.extract(cfg(), ArenaSpec.DEFAULT_SECTIONS), defHash));
        YamlConfiguration onlyWorld = new YamlConfiguration();
        onlyWorld.set("arena.world", "somewhere");
        assertTrue(ArenaSpec.meaningful(ArenaSpec.extract(onlyWorld, ArenaSpec.DEFAULT_SECTIONS), defHash));
    }

    @Test
    void theFingerprintIgnoresKeyOrderAndNoticesChanges() {
        YamlConfiguration a = new YamlConfiguration(), b = new YamlConfiguration();
        a.set("arena.a", 1); a.set("arena.b", 2);
        b.set("arena.b", 2); b.set("arena.a", 1);
        String ha = ArenaSpec.hash(ArenaSpec.extract(a, List.of("arena")));
        assertEquals(ha, ArenaSpec.hash(ArenaSpec.extract(b, List.of("arena"))));
        b.set("arena.a", 3);
        assertNotEquals(ha, ArenaSpec.hash(ArenaSpec.extract(b, List.of("arena"))));
    }

    @Test
    void anArenaCanBePutBackIntoAConfigWithoutTouchingTheRest() {
        YamlConfiguration source = cfg();
        var raw = ArenaSpec.extractRaw(source, ArenaSpec.DEFAULT_SECTIONS);
        YamlConfiguration target = new YamlConfiguration();
        target.set("arena.world", "other");
        target.set("arena.extra", 5);
        target.set("points.kill", 99);
        ArenaSpec.apply(raw, target);
        assertEquals("kmc_knockout_kings", target.getString("arena.world"));
        assertNull(target.get("arena.extra"), "the arena section is replaced as a whole");
        assertEquals(99, target.getInt("points.kill"), "other settings are untouched");
        assertEquals(ArenaSpec.hash(ArenaSpec.extract(source, ArenaSpec.DEFAULT_SECTIONS)),
                ArenaSpec.hash(ArenaSpec.extract(target, ArenaSpec.DEFAULT_SECTIONS)));
    }

    // ── Registry: it survives a restart, and a broken file does not lose anything ──

    @Test
    void theRegistryIsKeptAcrossARestart(@TempDir File dir) throws Exception {
        ArenaRegistry r = new ArenaRegistry(dir, Logger.getLogger("test"));
        var e = r.ensure("knockout_kings", "main", "game");
        e.world = "kmc_knockout_kings";
        e.hash = "abc";
        e.summary.put("spawns", 8);
        e.bounds = new int[]{0, 1, 2, 3, 4, 5};
        e.adminSpawn = new double[]{1, 2, 3, 4, 5};
        r.ensure("tgttos", "big", "created");
        r.setActive("tgttos", "big");
        r.registerWorld("kmc_knockout_kings", "knockout_kings", "main");
        r.markDirty();
        assertTrue(r.flush());

        ArenaRegistry again = new ArenaRegistry(dir, Logger.getLogger("test"));
        again.load();
        var back = again.get("knockout_kings", "main");
        assertNotNull(back);
        assertEquals("kmc_knockout_kings", back.world);
        assertEquals(8, back.summary.get("spawns"));
        assertArrayEquals(new int[]{0, 1, 2, 3, 4, 5}, back.bounds);
        assertArrayEquals(new double[]{1, 2, 3, 4, 5}, back.adminSpawn);
        assertEquals("big", again.active("tgttos"));
        assertTrue(again.isManagedWorld("kmc_knockout_kings"));
    }

    @Test
    void gamesKeepTheirArenasApart(@TempDir File dir) {
        ArenaRegistry r = new ArenaRegistry(dir, Logger.getLogger("test"));
        r.ensure("a", "main", "game").world = "kmc_a";
        r.ensure("b", "main", "game").world = "kmc_b";
        assertEquals("kmc_a", r.get("a", "main").world);
        assertEquals("kmc_b", r.get("b", "main").world);
        assertNotEquals(r.arenaDir("a", "main"), r.arenaDir("b", "main"));
        assertThrows(IllegalArgumentException.class, () -> r.arenaDir("a", "///"));
    }

    @Test
    void aDamagedRegistryIsMovedAsideNotDeleted(@TempDir File dir) throws Exception {
        java.nio.file.Files.writeString(new File(dir, "registry.yml").toPath(), "games: [unclosed: {");
        ArenaRegistry r = new ArenaRegistry(dir, Logger.getLogger("test"));
        r.load();
        assertTrue(r.games().isEmpty());
        assertTrue(java.util.Arrays.stream(dir.listFiles()).anyMatch(f -> f.getName().startsWith("registry.corrupt-")));
    }

    @Test
    void aSnapshotRoundTripsAndTheOldOneIsKept(@TempDir File dir) throws Exception {
        ArenaRegistry r = new ArenaRegistry(dir, Logger.getLogger("test"));
        r.ensure("g", "main", "game");
        var first = ArenaSpec.extractRaw(cfg(), ArenaSpec.DEFAULT_SECTIONS);
        r.writeConfigSnapshot("g", "main", first);
        YamlConfiguration changed = cfg();
        changed.set("arena.world", "elsewhere");
        r.writeConfigSnapshot("g", "main", ArenaSpec.extractRaw(changed, ArenaSpec.DEFAULT_SECTIONS));

        var read = r.readConfigSnapshot("g", "main");
        assertNotNull(read);
        assertEquals("elsewhere", ArenaSpec.findWorld(ArenaSpec.extract(wrap(read), ArenaSpec.DEFAULT_SECTIONS)));
        assertTrue(new File(r.arenaDir("g", "main"), "config.prev.yml").isFile(), "the previous snapshot stays");
        assertNotNull(r.backup("g", "main", "before test"));
        assertTrue(r.readConfigSnapshot("g", "missing") == null);
    }

    private static YamlConfiguration wrap(Map<String, Object> raw) {
        YamlConfiguration y = new YamlConfiguration();
        ArenaSpec.apply(raw, y);
        return y;
    }

    @Test
    void removingAnArenaMovesItsFilesAndNeverDeletesThem(@TempDir File dir) throws Exception {
        ArenaRegistry r = new ArenaRegistry(dir, Logger.getLogger("test"));
        r.ensure("g", "old", "created");
        r.writeConfigSnapshot("g", "old", Map.of("arena", Map.of("world", "w")));
        assertNotNull(r.remove("g", "old"));
        assertNull(r.get("g", "old"));
        File removed = new File(dir, "_removed");
        assertTrue(removed.isDirectory() && removed.list().length == 1);
    }

    // ── Blocks ────────────────────────────────────────────────────────────────

    @Test
    void blocksRoundTripThroughTheFileFormat(@TempDir File dir) throws Exception {
        int sx = 4, sy = 3, sz = 5;
        int[] ids = new int[sx * sy * sz];
        for (int i = 0; i < ids.length; i++) ids[i] = (i / 7) % 3;
        var s = new BlockCodec.Snapshot("kmc_w", -10, 60, 5, sx, sy, sz,
                List.of("minecraft:air", "minecraft:stone", "minecraft:oak_planks[x=y]"), ids);
        File f = new File(dir, "a/blocks.kmcarena");
        BlockCodec.write(f, s);
        var back = BlockCodec.read(f, 1000);
        assertEquals("kmc_w", back.world());
        assertEquals(-10, back.minX());
        assertEquals(s.palette(), back.palette());
        assertArrayEquals(ids, back.ids());
        assertEquals(s.index(1, 2, 3), back.index(1, 2, 3));
    }

    @Test
    void aTooBigOrBrokenSnapshotIsRefused(@TempDir File dir) throws Exception {
        var s = new BlockCodec.Snapshot("w", 0, 0, 0, 10, 10, 10, List.of("a"), new int[1000]);
        byte[] bytes = BlockCodec.encode(s);
        assertThrows(java.io.IOException.class, () -> BlockCodec.decode(bytes, 999));
        assertThrows(java.io.IOException.class, () -> BlockCodec.decode(new byte[]{1, 2, 3}, 1000));
        byte[] cut = java.util.Arrays.copyOf(bytes, bytes.length / 2);
        assertThrows(java.io.IOException.class, () -> BlockCodec.decode(cut, 1000));
    }
}
