package nl.kmc.kmccore.scoring;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Everybody's friend list (a one-way list: you choose your friends). Pure data with a map form for yaml. */
public final class FriendBook {

    /** At most this many friends per player. */
    public static final int MAX_FRIENDS = 30;

    private final Map<UUID, Set<UUID>> friends = new LinkedHashMap<>();

    /** Adds a friend. Returns an error id ("self", "full", "already") or null when it worked. */
    public String add(UUID owner, UUID friend) {
        if (owner.equals(friend)) return "self";
        Set<UUID> mine = friends.computeIfAbsent(owner, k -> new LinkedHashSet<>());
        if (mine.contains(friend)) return "already";
        if (mine.size() >= MAX_FRIENDS) return "full";
        mine.add(friend);
        return null;
    }

    /** True when the friend was on the list. */
    public boolean remove(UUID owner, UUID friend) {
        Set<UUID> mine = friends.get(owner);
        return mine != null && mine.remove(friend);
    }

    public List<UUID> of(UUID owner) { return new ArrayList<>(friends.getOrDefault(owner, Set.of())); }

    public boolean isFriend(UUID owner, UUID other) { return friends.getOrDefault(owner, Set.of()).contains(other); }

    /** Everybody who has {@code who} on the friend list (to tell them that he/she came online). */
    public List<UUID> watchers(UUID who) {
        List<UUID> out = new ArrayList<>();
        for (var e : friends.entrySet()) if (e.getValue().contains(who)) out.add(e.getKey());
        return out;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> out = new LinkedHashMap<>();
        for (var e : friends.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            List<String> l = new ArrayList<>();
            for (UUID f : e.getValue()) l.add(f.toString());
            out.put(e.getKey().toString(), l);
        }
        return out;
    }

    public static FriendBook fromMap(Map<String, ?> in) {
        FriendBook b = new FriendBook();
        if (in == null) return b;
        for (var e : in.entrySet()) {
            if (!(e.getValue() instanceof List<?> l)) continue;
            try {
                UUID owner = UUID.fromString(e.getKey());
                for (Object o : l) b.add(owner, UUID.fromString(String.valueOf(o)));
            } catch (IllegalArgumentException ignored) { }
        }
        return b;
    }
}
