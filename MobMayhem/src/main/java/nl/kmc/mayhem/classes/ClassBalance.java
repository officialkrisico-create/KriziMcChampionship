package nl.kmc.mayhem.classes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Hands out the classes of a team: what the players picked stays, and whoever did not pick gets what the team still lacks, so a team is
 * not made of five gunners. No Bukkit, so it is unit-testable.
 */
public final class ClassBalance {

    private ClassBalance() { }

    /**
     * @param members the players of the team, in a stable order
     * @param chosen  what they picked (members without an entry did not pick)
     * @return a class for every member
     */
    public static Map<UUID, PlayerClass> fill(List<UUID> members, Map<UUID, PlayerClass> chosen) {
        Map<UUID, PlayerClass> out = new LinkedHashMap<>();
        List<UUID> open = new ArrayList<>();
        for (UUID id : members) {
            PlayerClass c = chosen.get(id);
            if (c != null) out.put(id, c); else open.add(id);
        }
        // what the team lacks, most important first; a healer only makes sense with three or more players
        List<PlayerClass> wanted = new ArrayList<>();
        wanted.add(PlayerClass.TANK);
        if (members.size() >= 3) wanted.add(PlayerClass.HEALER);
        wanted.add(PlayerClass.GUNNER);
        List<PlayerClass> missing = new ArrayList<>();
        for (PlayerClass c : wanted) if (!out.containsValue(c)) missing.add(c);
        PlayerClass[] spare = {PlayerClass.GUNNER, PlayerClass.TANK, PlayerClass.GUNNER, PlayerClass.HEALER};
        int s = 0;
        for (UUID id : open) {
            PlayerClass c = !missing.isEmpty() ? missing.remove(0) : spare[s++ % spare.length];
            out.put(id, c);
        }
        return out;
    }
}
