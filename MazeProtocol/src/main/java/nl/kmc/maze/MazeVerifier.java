package nl.kmc.maze;

import nl.kmc.maze.MazeLayout.Cell;
import nl.kmc.maze.MazeLayout.Gate;
import nl.kmc.maze.MazeLayout.GateType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Replays a maze the way a team plays it and reports everything that would make it unsolvable: for every gate, in
 * order, the gate has to be reachable and everything that opens it (key, clues, switch room, plates, energy, lever)
 * has to lie in a cell the team can reach while that gate is still shut; in the end the exit has to be reachable.
 * Independent of the generator, so it also checks a layout somebody tampered with or loaded.
 */
public final class MazeVerifier {

    private MazeVerifier() { }

    public static List<String> problems(MazeLayout m) {
        List<String> out = new ArrayList<>();
        if (m.start == null || m.exit == null) { out.add("geen start of uitgang"); return out; }
        if (!m.inside(m.start.f(), m.start.x(), m.start.z()) || !m.inside(m.exit.f(), m.exit.x(), m.exit.z())) {
            out.add("start of uitgang ligt buiten het doolhof");
            return out;
        }
        Set<Cell> used = new HashSet<>();
        for (int i = 0; i < m.gates.size(); i++) {
            Gate g = m.gates.get(i);
            if (g.index != i) out.add("poort " + i + " heeft index " + g.index);
            Set<Cell> reach = m.reachable(m.gatesFrom(i));
            String name = "poort " + (i + 1) + " (" + g.type + ")";
            if (!reach.contains(g.edge.a()) && !reach.contains(g.edge.b())) out.add(name + " is niet bereikbaar voordat zij opengaat");
            int need = switch (g.type) { case CODE -> 3; case SWITCHES, PLATES -> 2; default -> 1; };
            if (g.cells.size() != need) out.add(name + " heeft " + g.cells.size() + " plekken, nodig " + need);
            for (Cell c : g.cells) {
                if (!m.inside(c.f(), c.x(), c.z())) out.add(name + ": een plek ligt buiten het doolhof");
                else if (!reach.contains(c)) out.add(name + ": de plek " + c + " is niet bereikbaar voordat de poort opengaat");
                if (!used.add(c)) out.add(name + ": de plek " + c + " wordt twee keer gebruikt");
            }
            if (g.type == GateType.CODE && (g.code.length != 3 || !digits(g.code))) out.add(name + ": de code is geen drie cijfers");
            if (g.type == GateType.SWITCHES && !permutation(g.order)) out.add(name + ": de schakelvolgorde is geen volgorde van 0, 1, 2");
            if (g.type == GateType.PLATES && g.cells.size() == 2 && g.cells.get(0).equals(g.cells.get(1))) out.add(name + ": beide platen liggen op dezelfde plek");
            if (g.type == GateType.TIMED && g.seconds < 5) out.add(name + ": de tijd is te kort");
        }
        Set<Cell> end = m.reachable(Set.of());
        if (!end.contains(m.exit)) out.add("de uitgang is niet bereikbaar als alle poorten open zijn");
        for (var en : m.secret.entrySet()) {
            Cell room = en.getKey();
            Cell wall = room.step(en.getValue());
            if (!end.contains(wall)) out.add("de geheime kamer " + room + " grenst aan een onbereikbare cel");
            if (m.hasLift(room)) out.add("de geheime kamer " + room + " bevat een lift");
        }
        return out;
    }

    private static boolean digits(int[] a) { for (int x : a) if (x < 0 || x > 9) return false; return true; }

    private static boolean permutation(int[] a) {
        if (a.length != 3) return false;
        boolean[] seen = new boolean[3];
        for (int x : a) { if (x < 0 || x > 2 || seen[x]) return false; seen[x] = true; }
        return true;
    }
}
