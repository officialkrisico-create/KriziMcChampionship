package nl.kmc.skywars.managers;

import nl.kmc.core.domain.PointAward;
import nl.kmc.skywars.SkyWarsPlugin;
import nl.kmc.skywars.models.Contract;
import nl.kmc.skywars.models.Island;
import nl.kmc.skywars.models.PlayerStats;
import nl.kmc.skywars.models.Team;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** Runs the supply contracts during a game (see {@link Contract} and {@code contracts.*} in config.yml). */
public final class SupplyContracts {

    private final SkyWarsPlugin plugin;
    private final SkyWarsGameManagerV2 game;
    private Contract current;
    private Contract.Type last;
    private int waitSeconds;
    private boolean on;
    private Random rnd = new Random();
    private Map<String, Team> teams = Map.of();

    public SupplyContracts(SkyWarsPlugin plugin, SkyWarsGameManagerV2 game) {
        this.plugin = plugin;
        this.game = game;
    }

    public void start(Map<String, Team> teams, long seed) {
        this.teams = teams;
        rnd = new Random(seed);
        current = null;
        last = null;
        on = plugin.getConfig().getBoolean("contracts.enabled", true);
        waitSeconds = plugin.getConfig().getInt("contracts.first-after-seconds", 40);
    }

    public void stop() { on = false; current = null; }

    public Contract current() { return current; }

    /** Every second of the fight. */
    public void second() {
        if (!on) return;
        if (current == null) {
            if (--waitSeconds <= 0) next(null);
            return;
        }
        if (current.type() == Contract.Type.HOLD || current.type() == Contract.Type.VISIT) watchPlaces();
        if (current != null && !current.second()) {
            game.announce("sw.contract.over");
            close();
        }
    }

    private void close() {
        current = null;
        waitSeconds = Math.max(5, plugin.getConfig().getInt("contracts.pause-seconds", 45));
    }

    /** Offers a new contract ({@code wanted} null = a random one, never the same twice in a row). @return false when none is configured */
    public boolean next(Contract.Type wanted) {
        var sec = plugin.getConfig().getConfigurationSection("contracts.tasks");
        List<Contract.Type> pool = new ArrayList<>();
        if (sec != null) for (String k : sec.getKeys(false)) {
            Contract.Type t = Contract.Type.parse(k);
            if (t != null && sec.getInt(k) > 0 && possible(t)) pool.add(t);
        }
        if (pool.isEmpty()) { on = false; return false; }
        if (pool.size() > 1) pool.remove(last);
        Contract.Type t = wanted != null && pool.contains(wanted) ? wanted : pool.get(rnd.nextInt(pool.size()));
        int target = sec.getInt(t.name().toLowerCase(java.util.Locale.ROOT));
        if (t == Contract.Type.VISIT) target = Math.min(target, teams.size() - 1);
        current = new Contract(t, target, Math.max(15, plugin.getConfig().getInt("contracts.time-seconds", 75)));
        last = t;
        for (UUID id : game.getStatsMap().keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            String task = tr(p, "sw.contract.task." + t.name().toLowerCase(java.util.Locale.ROOT), target);
            p.sendMessage(tr(p, "sw.contract.new", task, current.secondsLeft()));
            p.sendTitle("", tr(p, "sw.contract.title", task), 5, 60, 15);
            p.playSound(p.getLocation(), Sound.ITEM_BOOK_PAGE_TURN, 1f, 0.8f);
        }
        return true;
    }

    private boolean possible(Contract.Type t) {
        var am = plugin.getArenaManager();
        return switch (t) {
            case HOLD -> am.getMiddleSpawn() != null;
            case LOOT -> plugin.getChestStocker().neutralChests() > 0;
            case VISIT -> teams.size() > 1;
            default -> true;
        };
    }

    private void watchPlaces() {
        var am = plugin.getArenaManager();
        for (Team t : teams.values()) {
            boolean held = false;
            for (UUID id : t.getMembers()) {
                PlayerStats ps = game.getStatsMap().get(id);
                Player p = Bukkit.getPlayer(id);
                if (ps == null || !ps.isAlive() || p == null || current == null) continue;
                if (current.type() == Contract.Type.HOLD) {
                    if (!held && within(p.getLocation(), am.getMiddleSpawn(), am.getMiddleRadius())) { held = true; step(p, null); }
                } else if (p.isOnGround()) {
                    for (Team other : teams.values()) {
                        Island i = other.getIsland();
                        if (other != t && within(p.getLocation(), i.getSpawn(), i.getChestSearchRadius())) step(p, i.getId());
                    }
                }
            }
        }
    }

    static boolean within(Location a, Location b, double radius) {
        return b != null && a.getWorld() == b.getWorld() && Math.abs(a.getY() - b.getY()) < 8
                && Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ()) <= radius;
    }

    public void onKill(Player killer) { if (is(Contract.Type.KILL)) step(killer, null); }
    public void onBuild(Player p, Block b) { if (is(Contract.Type.BUILD)) step(p, b.getX() + "," + b.getY() + "," + b.getZ()); }
    public void onChest(Player p, Block b) {
        if (is(Contract.Type.LOOT) && plugin.getChestStocker().isNeutral(b)) step(p, b.getX() + "," + b.getY() + "," + b.getZ());
    }

    private boolean is(Contract.Type t) { return on && current != null && current.type() == t; }

    private void step(Player p, String unique) {
        PlayerStats ps = game.getStatsMap().get(p.getUniqueId());
        if (ps == null || !ps.isAlive()) return;
        Contract c = current;
        int before = c.progress(ps.getTeamId());
        int place = c.step(ps.getTeamId(), unique);
        if (place == 0) {
            if (c.progress(ps.getTeamId()) != before) for (Player m : members(ps.getTeamId()))
                m.sendActionBar(net.kyori.adventure.text.Component.text(tr(m, "sw.contract.progress", c.progress(ps.getTeamId()), c.target())));
            return;
        }
        deliver(ps.getTeamId(), place);
        if (teams.keySet().stream().allMatch(t -> c.finished(t) || members(t).isEmpty())) close();
    }

    /** Every living member gets the same things, so a delivery cannot be stolen or fought over within the team. */
    private void deliver(String teamId, int place) {
        String which = place == 1 ? "first" : "other";
        int points = plugin.getConfig().getInt("contracts.points." + which, 0);
        List<ItemStack> items = plugin.getChestStocker().items("contracts.reward." + which);
        Team team = teams.get(teamId);
        for (Player p : members(teamId)) {
            for (ItemStack it : items)
                p.getInventory().addItem(it.clone()).values().forEach(rest -> p.getWorld().dropItem(p.getLocation(), rest));
            if (points > 0) game.givePoints(p.getUniqueId(), points, PointAward.Reason.OBJECTIVE);
            p.sendTitle("", tr(p, "sw.contract.done", points), 5, 50, 15);
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_CELEBRATE, 1f, 1.1f);
            p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1, 0), 20, 0.5, 0.7, 0.5, 0);
        }
        if (place == 1 && team != null) game.announce("sw.contract.first", team.getChatColor() + team.getDisplayName());
    }

    private List<Player> members(String teamId) {
        List<Player> out = new ArrayList<>();
        for (PlayerStats ps : game.getStatsMap().values()) {
            Player p = ps.isAlive() && teamId.equals(ps.getTeamId()) ? Bukkit.getPlayer(ps.getUuid()) : null;
            if (p != null) out.add(p);
        }
        return out;
    }

    private String tr(Player p, String key, Object... args) { return plugin.getKmcCore().getLanguageManager().tr(p, key, args); }
}
