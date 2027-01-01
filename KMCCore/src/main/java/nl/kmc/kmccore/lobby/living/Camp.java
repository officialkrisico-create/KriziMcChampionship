package nl.kmc.kmccore.lobby.living;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.fx.Boxes;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;

import java.util.List;

/** The camp of one team: a fire, and with more points a tent, a hut, a watchtower and a golden roof. Its flag stands next to it. */
final class Camp {

    private static final List<List<Piece>> STAGES = List.of(
            // 0: a fire, two logs and sleeping mats
            Piece.model("""
                    CAMPFIRE 0 0 2.2 1 1 1
                    STRIPPED_OAK_LOG -1.5 0 2.2 0.45 0.45 1.8
                    STRIPPED_OAK_LOG 1.5 0 2.2 0.45 0.45 1.8
                    TEAM -2.9 0 -0.2 0.9 0.1 1.9
                    TEAM 2.9 0 -0.2 0.9 0.1 1.9
                    WHITE_WOOL -2.9 0 -1 0.8 0.22 0.45
                    WHITE_WOOL 2.9 0 -1 0.8 0.22 0.45"""),
            // 1: a tent
            Piece.model("""
                    TEAM -0.85 0 -1.6 0.12 2.9 3.2 0 0 -36
                    TEAM 0.85 0 -1.6 0.12 2.9 3.2 0 0 36
                    STRIPPED_SPRUCE_LOG 0 0 0.05 0.14 2.45 0.14
                    STRIPPED_SPRUCE_LOG 0 0 -3.2 0.14 2.45 0.14
                    WHITE_WOOL 0 0 -1.6 1.4 0.14 2.4"""),
            // 2: a hut takes the place of the tent
            Piece.model("""
                    SPRUCE_PLANKS 0 0 -2 4 0.2 3.6
                    OAK_PLANKS 0 0.2 -3.7 3.8 2 0.2
                    OAK_PLANKS -1.8 0.2 -2 0.2 2 3.4
                    OAK_PLANKS 1.8 0.2 -2 0.2 2 3.4
                    OAK_PLANKS -1.25 0.2 -0.3 1.3 2 0.2
                    OAK_PLANKS 1.25 0.2 -0.3 1.3 2 0.2
                    OAK_PLANKS 0 1.9 -0.3 1.3 0.3 0.2
                    TEAM -1.15 1.95 -2 0.2 2.8 4.2 0 0 -58
                    TEAM 1.15 1.95 -2 0.2 2.8 4.2 0 0 58
                    LANTERN 0.95 1.1 0 0.8 0.8 0.8"""),
            // 3: a watchtower behind it
            Piece.model("""
                    STRIPPED_OAK_LOG -3.9 0 -4.9 0.3 5.4 0.3
                    STRIPPED_OAK_LOG -2.1 0 -4.9 0.3 5.4 0.3
                    STRIPPED_OAK_LOG -3.9 0 -3.1 0.3 5.4 0.3
                    STRIPPED_OAK_LOG -2.1 0 -3.1 0.3 5.4 0.3
                    OAK_PLANKS -3 4.1 -4 2.6 0.2 2.6
                    TEAM -3 4.3 -2.75 2.6 0.7 0.12
                    TEAM -3 4.3 -5.25 2.6 0.7 0.12
                    LADDER -3 0 -2.4 1 1 1
                    LADDER -3 1 -2.4 1 1 1
                    LADDER -3 2 -2.4 1 1 1
                    LADDER -3 3 -2.4 1 1 1
                    BARREL 2.9 0 -2.6 0.9 0.9 0.9
                    BARREL 2.9 0 -3.7 0.9 0.9 0.9"""),
            // 4: a golden roof and a light on top
            Piece.model("""
                    GOLD_BLOCK -3 5.4 -4 3 0.3 3
                    GOLD_BLOCK -3 5.7 -4 2 0.3 2
                    GOLD_BLOCK -3 6 -4 1 0.3 1
                    SEA_LANTERN -3 6.3 -4 0.6 0.6 0.6
                    GOLD_BLOCK 0 3.1 -0.1 0.5 0.5 0.3 0 0 45
                    CHEST 2.9 0.9 -3.1 0.9 0.9 0.9"""));

    private final Location at;
    final KMCTeam team;
    private final Figure[] built = new Figure[STAGES.size()];
    private final int[] age = new int[STAGES.size()];
    final TeamFlag flag;
    private int level = -1;

    Camp(Location at, KMCTeam team, int level, double flagHeight) {
        this.at = at;
        this.team = team;
        flag = new TeamFlag(flagSpot(at), team, flagHeight);
        for (int i = 0; i <= level; i++) if (stands(i, level)) { built[i] = make(i); built[i].pose(0, 0, 1, 0); age[i] = 1000; }
        this.level = level;
    }

    /** Right behind the camp, so the cloth hangs over it and nobody walks into the pole. */
    static Location flagSpot(Location camp) { return nl.kmc.kmccore.presentation.CeremonyCameras.ahead(camp, -1.5, -3.6); }

    private static boolean stands(int stage, int level) { return stage != 1 || level == 1; }

    private Figure make(int i) { return new Figure(at, STAGES.get(i), Boxes.concrete(team.getColor()), 1); }

    boolean alive() { return flag.alive() && built[0] != null && built[0].alive(); }

    int level() { return level; }

    /** New parts fly up out of the ground, one after the other. */
    void grow(int to) {
        if (to == level) return;
        for (int i = 0; i < built.length; i++) {
            boolean want = i <= to && stands(i, to);
            if (want && built[i] == null) { built[i] = make(i); age[i] = 0; }
            else if (!want && built[i] != null) { built[i].remove(); built[i] = null; }
        }
        if (to > level) {
            at.getWorld().playSound(at, Sound.BLOCK_WOOD_PLACE, 1.5f, 0.7f);
            at.getWorld().playSound(at, Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 0.9f);
        }
        level = to;
    }

    void tick(int t, int step) {
        for (int i = 0; i < built.length; i++) {
            if (built[i] == null || age[i] > 400) continue;
            age[i] += step;
            int n = age[i] / 4 - 1;
            if (n >= 0 && n < built[i].size() && age[i] % 4 < step) {
                built[i].pose(n, 0, 0, 1, 10);                       // out of nothing, from the middle of the camp to its place
                at.getWorld().playSound(at, Sound.BLOCK_WOOD_PLACE, 0.6f, 0.8f + n * 0.05f);
            }
        }
        if (t % TeamFlag.STEP == 0) flag.wave(t, 0);
        if (t % 20 == 0) at.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, nl.kmc.kmccore.presentation.CeremonyCameras.ahead(at, 2.2, 0).add(0, 0.8, 0), 0, 0, 0.05, 0, 1);
    }

    int size() { int n = flag.size(); for (Figure f : built) if (f != null) n += f.size(); return n; }

    void remove() { flag.remove(); for (int i = 0; i < built.length; i++) if (built[i] != null) { built[i].remove(); built[i] = null; } }
}
