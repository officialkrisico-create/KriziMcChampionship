package nl.kmc.maze;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Hands out the four roles of a team. With four players everybody gets one; with fewer the roles are combined by a
 * configurable policy (default: 1 = all four, 2 = Navigator+Engineer and Scout+Runner, 3 = Navigator+Engineer, Scout,
 * Runner); with more than four the extra players double up on Scout, Runner, Engineer and Navigator in turn. Who gets
 * which role is shuffled with a seed, so it is fair and still repeatable. No Bukkit.
 */
public final class RoleAssigner {

    private RoleAssigner() { }

    public enum Role { NAVIGATOR, SCOUT, ENGINEER, RUNNER }

    /** The default policy by team size: each inner list is one player's roles. */
    public static List<List<Role>> defaultPolicy(int size) {
        return switch (size) {
            case 1 -> List.of(List.of(Role.NAVIGATOR, Role.SCOUT, Role.ENGINEER, Role.RUNNER));
            case 2 -> List.of(List.of(Role.NAVIGATOR, Role.ENGINEER), List.of(Role.SCOUT, Role.RUNNER));
            case 3 -> List.of(List.of(Role.NAVIGATOR, Role.ENGINEER), List.of(Role.SCOUT), List.of(Role.RUNNER));
            default -> List.of(List.of(Role.NAVIGATOR), List.of(Role.SCOUT), List.of(Role.ENGINEER), List.of(Role.RUNNER));
        };
    }

    /**
     * @param members the team (in any order)
     * @param policy  roles per player slot for a team of this size; null = the default
     */
    public static Map<UUID, Set<Role>> assign(List<UUID> members, List<List<Role>> policy, long seed) {
        Map<UUID, Set<Role>> out = new LinkedHashMap<>();
        if (members.isEmpty()) return out;
        List<UUID> order = new ArrayList<>(members);
        Collections.sort(order);
        Collections.shuffle(order, new Random(seed));
        List<List<Role>> slots = policy != null && !policy.isEmpty() ? policy : defaultPolicy(Math.min(members.size(), 4));
        Role[] extra = {Role.SCOUT, Role.RUNNER, Role.ENGINEER, Role.NAVIGATOR};
        for (int i = 0; i < order.size(); i++) {
            Set<Role> roles = EnumSet.noneOf(Role.class);
            if (i < slots.size()) roles.addAll(slots.get(i));
            else roles.add(extra[(i - slots.size()) % extra.length]);
            out.put(order.get(i), roles);
        }
        // a policy with fewer than four roles covered must still cover all four: give the rest to the first player
        Set<Role> covered = EnumSet.noneOf(Role.class);
        for (Set<Role> r : out.values()) covered.addAll(r);
        if (covered.size() < Role.values().length) {
            Set<Role> first = out.get(order.get(0));
            for (Role r : Role.values()) if (!covered.contains(r)) first.add(r);
        }
        return out;
    }

    public static boolean has(Map<UUID, Set<Role>> roles, UUID id, Role r) {
        Set<Role> s = roles.get(id);
        return s != null && s.contains(r);
    }
}
