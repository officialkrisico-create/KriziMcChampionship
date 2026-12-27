package nl.kmc.kmccore.music;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;

class ResourcePackBuilderTest {

    private static void write(File f, String text) throws IOException {
        f.getParentFile().mkdirs();
        Files.writeString(f.toPath(), text);
    }

    @Test
    void soundIdsAreSafeLowerCaseNames() {
        assertEquals("quake_craft", ResourcePackBuilder.soundId("Quake Craft!.ogg"));
        assertEquals("lobby", ResourcePackBuilder.soundId("lobby.OGG"));
        assertEquals("track_2", ResourcePackBuilder.soundId("--track__2--.ogg"));
        assertNull(ResourcePackBuilder.soundId("!!!.ogg"));
    }

    @Test
    void soundsJsonNamesEveryTrackAsStreamedMusic() {
        String json = ResourcePackBuilder.soundsJson(List.of("lobby", "quake_craft"));
        assertTrue(json.contains("\"music.lobby\""));
        assertTrue(json.contains("\"kmc:music/quake_craft\""));
        assertTrue(json.contains("\"stream\": true"));
        assertTrue(json.contains("\"category\": \"music\""));
    }

    @Test
    void hostVoiceLinesBecomeShortVoiceEvents() {
        String json = ResourcePackBuilder.soundsJson(List.of("lobby", "host_a1b2c3d4e5f6"));
        assertTrue(json.contains("\"music.lobby\""));
        assertTrue(json.contains("\"host.a1b2c3d4e5f6\": {\"category\": \"voice\""));
        assertTrue(json.contains("\"kmc:music/host_a1b2c3d4e5f6\"}]"), "the voice line is not streamed");
        assertFalse(json.contains("music.host_"));
    }

    @Test
    void sha1HexBecomesTwentyBytesOrNull() {
        byte[] b = ResourcePackBuilder.sha1Bytes("00ff10a0000000000000000000000000000000ff");
        assertEquals(20, b.length);
        assertEquals((byte) 0x00, b[0]);
        assertEquals((byte) 0xff, b[1]);
        assertEquals((byte) 0x10, b[2]);
        assertNull(ResourcePackBuilder.sha1Bytes("not a hash"));
        assertNull(ResourcePackBuilder.sha1Bytes(null));
        assertNull(ResourcePackBuilder.sha1Bytes(""));
    }

    @Test
    void buildMakesAZipWithMetaSoundsJsonAndTheTracks(@TempDir File dir) throws Exception {
        write(new File(dir, "sounds/Lobby.ogg"), "OggS-lobby");
        write(new File(dir, "sounds/quake craft.ogg"), "OggS-quake");
        write(new File(dir, "sounds/notes.txt"), "ignored");
        write(new File(dir, "assets/minecraft/textures/x.png"), "png");
        var r = ResourcePackBuilder.build(dir, 69, "KMC test");

        assertEquals(List.of("lobby", "quake_craft"), r.sounds());
        assertEquals(40, r.sha1().length());
        assertEquals(r.sha1(), Files.readString(new File(dir, ResourcePackBuilder.SHA1_NAME).toPath()).trim());
        Map<String, String> content = new HashMap<>();
        try (ZipFile z = new ZipFile(r.zip())) {
            z.stream().forEach(e -> {
                try { content.put(e.getName(), new String(z.getInputStream(e).readAllBytes(), StandardCharsets.UTF_8)); }
                catch (IOException ex) { throw new RuntimeException(ex); }
            });
        }
        assertTrue(content.get("pack.mcmeta").contains("\"pack_format\": 69"));
        assertTrue(content.get("assets/kmc/sounds.json").contains("music.quake_craft"));
        assertEquals("OggS-lobby", content.get("assets/kmc/sounds/music/lobby.ogg"));
        assertEquals("png", content.get("assets/minecraft/textures/x.png"));
        assertFalse(content.containsKey("assets/kmc/sounds/music/notes.txt"));
    }

    @Test
    void theSameInputGivesTheSameHash(@TempDir File dir) throws Exception {
        write(new File(dir, "sounds/a.ogg"), "AAA");
        String first = ResourcePackBuilder.build(dir, 69, "x").sha1();
        String second = ResourcePackBuilder.build(dir, 69, "x").sha1();
        assertEquals(first, second);
        write(new File(dir, "sounds/a.ogg"), "BBB");
        assertNotEquals(first, ResourcePackBuilder.build(dir, 69, "x").sha1());
    }

    @Test
    void anEmptyFolderIsAnError(@TempDir File dir) {
        assertThrows(IOException.class, () -> ResourcePackBuilder.build(dir, 69, "x"));
    }

    @Test
    void duplicateNamesAndOwnSoundsJsonAreReportedNotSilentlyUsed(@TempDir File dir) throws Exception {
        write(new File(dir, "sounds/Lobby.ogg"), "1");
        write(new File(dir, "sounds/lobby!.ogg"), "2");
        write(new File(dir, "assets/kmc/sounds.json"), "{}");
        var r = ResourcePackBuilder.build(dir, 69, "x");
        assertEquals(List.of("lobby"), r.sounds());
        assertEquals(2, r.warnings().size(), String.valueOf(r.warnings()));
    }
}
