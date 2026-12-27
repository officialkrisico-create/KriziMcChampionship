package nl.kmc.bomberman;

import nl.kmc.bomberman.BombGrid.Cell;
import nl.kmc.bomberman.BombGrid.Powerup;
import nl.kmc.core.domain.GameRegistration;
import nl.kmc.core.domain.PointAward;
import nl.kmc.game.api.arcade.ArcadeGameManager;
import nl.kmc.game.api.arcade.ArcadeLogic.Region;
import nl.kmc.game.api.arcade.ArenaConfig;
import nl.kmc.game.api.arcade.RaceLogic;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.*;

/**
 * Bomberman: a grid of pillars and crates. Everybody drops bombs (right-click with the fire charge), the flames form a cross and kill
 * anyone in them, crates blow up and sometimes leave a powerup. The last (team) standing wins. The rules of the field live in
 * {@link BombGrid}; this class puts them in the world.
 */
public final class BombermanManager extends ArcadeGameManager {

    private static final String TAG = "kmc_bomberman";

    private record Bomb(UUID owner, int x, int z, long fuseEnd, int range, boolean pierce, BlockDisplay display) {}
    private record Flame(int x, int z, long until, UUID owner) {}
    private record Pickup(Powerup kind, ItemDisplay display) {}

    private final BombermanPlugin plugin;
    private World world;
    private int minX, minZ, floorY;
    private BombGrid grid;
    private long durationTicks;

    private final Map<Long, Bomb> bombs = new LinkedHashMap<>();
    private final List<Flame> flames = new ArrayList<>();
    private final Map<Long, Pickup> pickups = new HashMap<>();
    /** Crates a player destroyed since the last powerup dropped (after powerups.guarantee-after of them the next one always drops one). */
    private final Map<UUID, Integer> dryCrates = new HashMap<>();
    private final Set<UUID> alive = new LinkedHashSet<>();
    private final Set<UUID> shielded = new HashSet<>(), pierceNext = new HashSet<>();     // powerups waiting to be used
    private final Map<UUID, Long> safeUntil = new HashMap<>();                           // the second after a shield broke
    private final List<UUID> eliminationOrder = new ArrayList<>();
    private final Map<UUID, Integer> maxBombs = new HashMap<>(), range = new HashMap<>(), speedLevel = new HashMap<>();
    private final Map<UUID, Integer> kills = new HashMap<>(), crates = new HashMap<>();

    public BombermanManager(BombermanPlugin plugin, GameRegistration reg, StatisticsService stats, ArenaConfig arena) {
        super(plugin, reg, stats, arena);
        this.plugin = plugin;
    }

    // ── Hooks ─────────────────────────────────────────────────────────────────

    @Override protected String titleColored() { return "§c§lBOMBERMAN"; }
    @Override protected String introSubKey() { return "@bomberman.intro-sub"; }
    @Override protected List<String> tutorialKeys() {
        return List.of("@bomberman.tut.1", "@bomberman.tut.2", "@bomberman.tut.3", "@bomberman.tut.4");
    }
    @Override protected Combat combat() { return Combat.NONE; }
    @Override protected List<String> arenaProblems() { return plugin.problems(); }

    private static long key(int x, int z) { return x + (long) z * 100000L; }

    private int cellsX(Region r) { int w = (int) Math.round(r.sizeX()); return w % 2 == 0 ? w - 1 : w; }
    private int cellsZ(Region r) { int d = (int) Math.round(r.sizeZ()); return d % 2 == 0 ? d - 1 : d; }

    private Location cellCentre(int cx, int cz) {
        return new Location(world, minX + cx + 0.5, floorY, minZ + cz + 0.5);
    }

    @Override
    protected List<Location> spawnPoints() {
        Region r = arena.region("grid");
        World w = arena.world();
        if (r == null || w == null) return List.of();
        BombGrid probe = BombGrid.generate(cellsX(r), cellsZ(r), 0, List.of(), new Random(0));
        int fx = (int) r.minX(), fz = (int) r.minZ();
        List<Location> out = new ArrayList<>();
        for (int[] c : probe.spawnCells(8)) out.add(new Location(w, fx + c[0] + 0.5, r.minY(), fz + c[1] + 0.5));
        return out;
    }

    @Override
    protected Location flyoverCenter() {
        Region r = arena.region("grid");
        World w = arena.world();
        return r == null || w == null ? null : new Location(w, r.centerX(), r.minY() + Math.max(r.sizeX(), r.sizeZ()) * 0.6, r.centerZ());
    }

    @Override
    protected void prepareGame() {
        var cfg = gamePlugin.getConfig();
        Region r = arena.region("grid");
        world = arena.world();
        minX = (int) r.minX();
        minZ = (int) r.minZ();
        floorY = (int) r.minY();
        durationTicks = cfg.getInt("game.duration-seconds", 180) * 20L;
        bombs.clear();
        flames.clear();
        pickups.clear();
        dryCrates.clear();
        alive.clear();
        shielded.clear();
        pierceNext.clear();
        safeUntil.clear();
        eliminationOrder.clear();
        maxBombs.clear();
        range.clear();
        speedLevel.clear();
        kills.clear();
        crates.clear();

        BombGrid probe = BombGrid.generate(cellsX(r), cellsZ(r), 0, List.of(), new Random(0));
        List<int[]> starts = probe.spawnCells(Math.max(players.size(), 2));
        grid = BombGrid.generate(cellsX(r), cellsZ(r), cfg.getDouble("game.crate-chance", 0.6), starts, new Random());
        buildBlocks();

        for (int i = 0; i < players.size(); i++) {
            UUID id = players.get(i);
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            int[] cell = starts.get(i % starts.size());
            Location at = cellCentre(cell[0], cell[1]);
            at.setYaw((float) Math.toDegrees(Math.atan2(-(r.centerX() - at.getX()), r.centerZ() - at.getZ())));
            nl.kmc.game.api.GamePlayerUtil.safeTeleport(p, at);
            alive.add(id);
            maxBombs.put(id, cfg.getInt("game.start-bombs", 1));
            range.put(id, cfg.getInt("game.start-range", 2));
            speedLevel.put(id, 0);
            kills.put(id, 0);
            crates.put(id, 0);
        }
    }

    private Material material(String path, Material fallback) {
        Material m = Material.matchMaterial(gamePlugin.getConfig().getString(path, fallback.name()));
        return m != null && m.isBlock() ? m : fallback;
    }

    /** Pillars and crates (two high, so nobody can jump over them) and clear air in the free cells. */
    private void buildBlocks() {
        Material pillar = material("blocks.pillar", Material.POLISHED_BLACKSTONE_BRICKS), crate = material("blocks.crate", Material.OAK_PLANKS);
        for (int x = 0; x < grid.width(); x++) {
            for (int z = 0; z < grid.depth(); z++) {
                Material m = switch (grid.at(x, z)) { case PILLAR -> pillar; case CRATE -> crate; default -> Material.AIR; };
                setCell(x, z, m);
            }
        }
    }

    private void setCell(int x, int z, Material m) {
        world.getBlockAt(minX + x, floorY, minZ + z).setType(m, false);
        world.getBlockAt(minX + x, floorY + 1, minZ + z).setType(m, false);
    }

    @Override
    protected void beginPlay() {
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            p.getInventory().clear();
            giveKit(p);
            p.getInventory().setItem(0, bombItem(id));
            p.getInventory().setHeldItemSlot(0);
            p.setGameMode(GameMode.ADVENTURE);
        }
    }

    private ItemStack bombItem(UUID id) {
        ItemStack it = new ItemStack(Material.FIRE_CHARGE);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(api.tr(id, "bomberman.item"));
        it.setItemMeta(m);
        return it;
    }

    // ── The loop ──────────────────────────────────────────────────────────────

    @Override
    protected void playTick() {
        // bombs whose fuse is over go off; a chain reaction lights the next ones within the same loop
        boolean again = true;
        while (again) {
            again = false;
            for (Bomb b : new ArrayList<>(bombs.values())) {
                if (ticks >= b.fuseEnd() && bombs.containsKey(key(b.x(), b.z()))) { explode(b); again = true; }
            }
        }
        bombEffects();

        flames.removeIf(f -> ticks >= f.until());
        boolean teamKill = gamePlugin.getConfig().getBoolean("game.team-kill", true);
        for (UUID id : new ArrayList<>(alive)) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) continue;
            int cx = (int) Math.floor(p.getLocation().getX()) - minX, cz = (int) Math.floor(p.getLocation().getZ()) - minZ;
            for (Flame f : flames) {
                if (f.x() != cx || f.z() != cz) continue;
                if (!teamKill && f.owner() != null && !f.owner().equals(id) && teamId(f.owner()).equals(teamId(id))) continue;    // own team is safe
                kill(p, f.owner());
                break;
            }
            if (alive.contains(id)) pickUp(p, cx, cz);
        }

        long left = Math.max(0, durationTicks - ticks);
        bar("§c§lBOMBERMAN §8| §f" + alive.size() + " over §8| §b" + formatClock(left), left / (double) Math.max(1, durationTicks), BarColor.RED);
        if (shouldEnd() || ticks >= durationTicks) end();
    }

    private String formatClock(long ticksLeft) { return RaceLogic.clock(ticksLeft); }

    private boolean shouldEnd() {
        if (alive.size() <= 1) return true;
        if (!gamePlugin.getConfig().getBoolean("game.end-when-one-team-left", true)) return false;
        Set<String> teams = new HashSet<>();
        for (UUID id : alive) teams.add(teamId(id));
        return teams.size() <= 1 && !teams.iterator().next().startsWith("solo_");
    }

    // ── Placing and blowing up bombs ──────────────────────────────────────────

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !live || !getState().isRunning()) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        ItemStack it = e.getItem();
        if (!isParticipant(p.getUniqueId()) || it == null || it.getType() != Material.FIRE_CHARGE) return;
        e.setCancelled(true);                                  // no fire, no block
        if (!alive.contains(p.getUniqueId())) return;
        placeBomb(p);
    }

    private void placeBomb(Player p) {
        UUID id = p.getUniqueId();
        int cx = (int) Math.floor(p.getLocation().getX()) - minX, cz = (int) Math.floor(p.getLocation().getZ()) - minZ;
        if (!grid.inside(cx, cz) || grid.at(cx, cz) != Cell.EMPTY || bombs.containsKey(key(cx, cz))) return;
        int mine = 0;
        for (Bomb b : bombs.values()) if (b.owner().equals(id)) mine++;
        if (mine >= maxBombs.getOrDefault(id, 1)) {
            actionBar(p, tr(id, "bomberman.no-bombs", maxBombs.getOrDefault(id, 1)));
            return;
        }
        Location at = cellCentre(cx, cz);
        BlockDisplay d = world.spawn(at.clone().add(-0.4, 0.02, -0.4), BlockDisplay.class, e -> {
            e.setBlock(Material.TNT.createBlockData());
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.8f, 0.8f, 0.8f), new AxisAngle4f()));
            e.setBrightness(new Display.Brightness(15, 15));
            e.setPersistent(false);
            e.addScoreboardTag(TAG);
        });
        long fuse = gamePlugin.getConfig().getInt("game.fuse-ticks", 60);
        bombs.put(key(cx, cz), new Bomb(id, cx, cz, ticks + fuse, range.getOrDefault(id, 2), pierceNext.remove(id), d));
        world.playSound(at, Sound.ENTITY_TNT_PRIMED, 0.8f, 1.2f);
    }

    /** The fuse: smoke while it burns, a short flash right before it goes off. */
    private void bombEffects() {
        for (Bomb b : bombs.values()) {
            Location at = cellCentre(b.x(), b.z()).add(0, 1.0, 0);
            world.spawnParticle(Particle.SMOKE, at, 2, 0.1, 0.1, 0.1, 0.01);
            if (b.fuseEnd() - ticks <= 12 && b.display().isValid()) b.display().setBlock(((ticks / 2) % 2 == 0 ? Material.WHITE_CONCRETE : Material.TNT).createBlockData());
        }
    }

    private void explode(Bomb bomb) {
        bombs.remove(key(bomb.x(), bomb.z()));
        if (bomb.display().isValid()) bomb.display().remove();
        BombGrid.Blast blast = grid.blast(bomb.x(), bomb.z(), bomb.range(), bomb.pierce());
        grid.apply(blast);
        long until = ticks + gamePlugin.getConfig().getInt("game.flame-ticks", 12);
        world.playSound(cellCentre(bomb.x(), bomb.z()), Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 1.0f);

        var cfg = gamePlugin.getConfig();
        for (int[] c : blast.crates()) {
            setCell(c[0], c[1], Material.AIR);
            UUID owner = bomb.owner();
            int made = crates.merge(owner, 1, Integer::sum);
            if (made * cfg.getInt("points.crate", 2) <= cfg.getInt("points.max-crates-per-player", 40))
                award("crate:" + owner + ":" + c[0] + ":" + c[1], owner, cfg.getInt("points.crate", 2), PointAward.Reason.OBJECTIVE, "crate");
            int dry = dryCrates.getOrDefault(owner, 0);
            Powerup p = BombGrid.rollWeighted(BombGrid.chanceWithPity(cfg.getDouble("powerups.chance", 0.4), dry, cfg.getInt("powerups.guarantee-after", 4)),
                    powerupWeights(), new Random());
            if (p != null) { spawnPickup(c[0], c[1], p); dryCrates.put(owner, 0); }
            else dryCrates.put(owner, dry + 1);
        }
        for (int[] f : blast.flames()) {
            flames.add(new Flame(f[0], f[1], until, bomb.owner()));
            Location at = cellCentre(f[0], f[1]).add(0, 0.6, 0);
            world.spawnParticle(Particle.FLAME, at, 14, 0.3, 0.4, 0.3, 0.02);
            world.spawnParticle(Particle.LAVA, at, 2, 0.2, 0.2, 0.2, 0);
            Pickup burnt = pickups.remove(key(f[0], f[1]));                // flames destroy powerups lying in them
            if (burnt != null && burnt.display().isValid()) burnt.display().remove();
            Bomb chain = bombs.get(key(f[0], f[1]));
            if (chain != null && chain != bomb) bombs.put(key(f[0], f[1]), new Bomb(chain.owner(), chain.x(), chain.z(), ticks, chain.range(), chain.pierce(), chain.display()));
        }
        world.spawnParticle(Particle.EXPLOSION, cellCentre(bomb.x(), bomb.z()).add(0, 0.8, 0), 1);
    }

    // ── Players dying, powerups ───────────────────────────────────────────────

    private void kill(Player victim, UUID owner) {
        UUID id = victim.getUniqueId();
        if (!alive.contains(id) || safeUntil.getOrDefault(id, 0L) > ticks) return;
        if (shielded.remove(id)) {                          // the shield takes the flame; a second of grace so the same flame does not kill
            safeUntil.put(id, ticks + 30);
            actionBar(victim, tr(id, "bomberman.shield-broke"));
            victim.playSound(victim.getLocation(), Sound.ITEM_SHIELD_BREAK, 1f, 1f);
            victim.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, victim.getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0.3);
            return;
        }
        if (!alive.remove(id)) return;
        boolean enemy = owner != null && !owner.equals(id) && !teamId(owner).equals(teamId(id));
        eliminationOrder.add(id);
        if (enemy && isParticipant(owner)) {
            kills.merge(owner, 1, Integer::sum);
            award("kill:" + owner + ":" + id, owner, gamePlugin.getConfig().getInt("points.kill", 40), PointAward.Reason.KILL, "kill");
        }
        int placeNow = alive.size() + 1;
        for (Player v : Bukkit.getOnlinePlayers()) {
            if (!isParticipant(v.getUniqueId())) continue;
            UUID vid = v.getUniqueId();
            String line = owner == null || owner.equals(id) ? tr(vid, "bomberman.out", victim.getName())
                    : tr(vid, "bomberman.out-by", victim.getName(), nameOf(owner));
            v.sendMessage(line + nl.kmc.game.api.GamePlayerUtil.placeTag(placeNow));
        }
        world.spawnParticle(Particle.EXPLOSION, victim.getLocation().add(0, 1, 0), 2);
        world.playSound(victim.getLocation(), Sound.ENTITY_PLAYER_DEATH, 1f, 1f);
        nl.kmc.core.Ghosts.apply(victim);
        try { api.games().announceElimination(id, enemy ? owner : null, registration.getId()); } catch (Throwable ignored) { }
    }

    /** powerups.weights (name: weight); an old config with only powerups.kinds gets weight 1 for each of them; nothing = the defaults. */
    private Map<String, Integer> powerupWeights() {
        var cfg = gamePlugin.getConfig();
        Map<String, Integer> w = new LinkedHashMap<>();
        var sec = cfg.getConfigurationSection("powerups.weights");
        if (sec != null) for (String k : sec.getKeys(false)) w.put(k, sec.getInt(k));
        else for (String k : cfg.getStringList("powerups.kinds")) w.put(k, 1);
        return w;
    }

    private void spawnPickup(int cx, int cz, Powerup kind) {
        Material icon = switch (kind) { case BOMB_UP -> Material.GUNPOWDER; case FIRE_UP -> Material.BLAZE_POWDER; case SPEED_UP -> Material.SUGAR;
            case SHIELD -> Material.SHIELD; case PIERCE -> Material.SPECTRAL_ARROW; };
        ItemDisplay d = world.spawn(cellCentre(cx, cz).add(0, 0.6, 0), ItemDisplay.class, e -> {
            e.setItemStack(new ItemStack(icon));
            e.setBillboard(Display.Billboard.CENTER);
            e.setGlowing(true);
            e.setPersistent(false);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setTransformation(new Transformation(new Vector3f(), new AxisAngle4f(), new Vector3f(0.7f, 0.7f, 0.7f), new AxisAngle4f()));
            e.addScoreboardTag(TAG);
        });
        pickups.put(key(cx, cz), new Pickup(kind, d));
    }

    private void pickUp(Player p, int cx, int cz) {
        Pickup pk = pickups.remove(key(cx, cz));
        if (pk == null) return;
        if (pk.display().isValid()) pk.display().remove();
        UUID id = p.getUniqueId();
        var cfg = gamePlugin.getConfig();
        String key;
        switch (pk.kind()) {
            case BOMB_UP -> { maxBombs.merge(id, 1, Integer::sum); maxBombs.put(id, Math.min(maxBombs.get(id), cfg.getInt("game.max-bombs", 5))); key = "bomberman.pick.bomb"; }
            case FIRE_UP -> { range.merge(id, 1, Integer::sum); range.put(id, Math.min(range.get(id), cfg.getInt("game.max-range", 7))); key = "bomberman.pick.fire"; }
            case SHIELD -> { shielded.add(id); key = "bomberman.pick.shield"; }
            case PIERCE -> { pierceNext.add(id); key = "bomberman.pick.pierce"; }
            default -> {
                int lvl = Math.min(speedLevel.getOrDefault(id, 0) + 1, cfg.getInt("game.max-speed-level", 2));
                speedLevel.put(id, lvl);
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, lvl - 1, true, false, true));
                key = "bomberman.pick.speed";
            }
        }
        actionBar(p, tr(id, key, maxBombs.get(id), range.get(id)));
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.4f);
    }

    @Override
    protected void onPlayerLeft(UUID id) {
        if (alive.remove(id)) eliminationOrder.add(id);
    }

    // ── End ───────────────────────────────────────────────────────────────────

    @Override
    protected Result finishGame() {
        var cfg = gamePlugin.getConfig();
        int first = cfg.getInt("points.placement-first", 320), step = cfg.getInt("points.placement-step", 10);
        List<UUID> survivors = new ArrayList<>(alive);
        survivors.sort(Comparator.comparingInt((UUID id) -> kills.getOrDefault(id, 0) * 100 + crates.getOrDefault(id, 0)).reversed());
        List<UUID> order = new ArrayList<>(survivors);
        for (int i = eliminationOrder.size() - 1; i >= 0; i--) if (!order.contains(eliminationOrder.get(i))) order.add(eliminationOrder.get(i));
        for (UUID id : players) if (!order.contains(id)) order.add(id);
        int place = 0;
        for (UUID id : order) {
            place++;
            award("place:" + id, id, RaceLogic.placementPoints(place, first, step), PointAward.Reason.PLACEMENT, "placement");
            if (alive.contains(id)) award("survive:" + id, id, cfg.getInt("points.survivor", 30), PointAward.Reason.SURVIVAL_BONUS, "survival");
        }
        awardTeamPlacements(book.rankTeams(activeTeams()));

        for (Player v : Bukkit.getOnlinePlayers()) {
            UUID vid = v.getUniqueId();
            v.sendMessage(tr(vid, "bomberman.results"));
            int i = 1;
            for (UUID id : order) {
                if (i > 8) break;
                v.sendMessage(tr(vid, alive.contains(id) ? "bomberman.result.alive" : "bomberman.result.out", i, nameOf(id),
                        kills.getOrDefault(id, 0), crates.getOrDefault(id, 0)));
                i++;
            }
        }
        UUID best = order.isEmpty() ? null : order.get(0);
        return new Result(best == null ? "-" : nameOf(best), best, best == null ? null : nameOf(best), order);
    }

    @Override
    protected void cleanupGame() {
        for (Bomb b : bombs.values()) if (b.display().isValid()) b.display().remove();
        for (Pickup p : pickups.values()) if (p.display().isValid()) p.display().remove();
        bombs.clear();
        pickups.clear();
        flames.clear();
        if (grid != null && world != null) for (int x = 0; x < grid.width(); x++) for (int z = 0; z < grid.depth(); z++) setCell(x, z, Material.AIR);
        for (UUID id : players) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.removePotionEffect(PotionEffectType.SPEED);
        }
    }

    @Override
    protected List<String> sidebar(Player viewer) {
        UUID id = viewer.getUniqueId();
        List<String> l = new ArrayList<>();
        l.add(tr(id, "bomberman.sb.time", RaceLogic.clock(Math.max(0, durationTicks - ticks))));
        l.add(tr(id, "bomberman.sb.alive", alive.size(), players.size()));
        l.add(tr(id, "bomberman.sb.stats", maxBombs.getOrDefault(id, 1), range.getOrDefault(id, 2)));
        l.add(tr(id, "bomberman.sb.kills", kills.getOrDefault(id, 0), crates.getOrDefault(id, 0)));
        l.add("");
        int shown = 0;
        List<UUID> top = new ArrayList<>(players);
        top.sort(Comparator.comparingInt((UUID u) -> kills.getOrDefault(u, 0)).reversed());
        for (UUID u : top) {
            if (shown++ >= 4) break;
            l.add(tr(id, alive.contains(u) ? "bomberman.sb.top-alive" : "bomberman.sb.top-out", nameOf(u), kills.getOrDefault(u, 0)));
        }
        return l;
    }
}
