package nl.kmc.bingo.lands;

import nl.kmc.bingo.managers.BingoGameManagerV2;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.fx.Effects;
import nl.kmc.kmccore.fx.FxMath;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;

import java.util.*;

/** What happens in the world of 25 lands: the cannon in the camp, the pads back, things that grow again, the seasons and the meteors. */
public final class LandsPlay implements Listener {

    public enum Season {
        SPRING("flower_forest", PotionEffectType.LUCK), SUMMER("jungle", PotionEffectType.HASTE), AUTUMN("badlands", PotionEffectType.LUCK), WINTER("snowy_plains", PotionEffectType.SPEED);
        final String biome;
        final PotionEffectType gift;
        Season(String biome, PotionEffectType gift) { this.biome = biome; this.gift = gift; }
        public String key() { return name().toLowerCase(Locale.ROOT); }
    }

    private static final int STEP = 2;

    private final JavaPlugin plugin;
    private final BingoGameManagerV2 game;
    private final World world;
    private final LandsWorld land;
    private final LandMap map;
    public final Effects fx;
    public final SkyCard card;
    private final List<ItemDisplay> icons = new ArrayList<>();
    private final Random rnd = new Random();
    private BukkitTask task;
    private boolean open;                                                 // the cannons work
    private int now, opened;

    public LandsPlay(JavaPlugin plugin, BingoGameManagerV2 game, World world, LandsWorld land, List<Material> items) {
        this.plugin = plugin; this.game = game; this.world = world; this.land = land; map = land.map;
        fx = new Effects(plugin, game::paused);
        for (int r = 0; r <= 6; r++) for (int x = -r; x < r; x++) for (int z = -r; z < r; z++)              // everything stays loaded, the middle first
            if (r == 0 || Math.max(x < 0 ? -x : x + 1, z < 0 ? -z : z + 1) == r) world.getChunkAtAsync(x, z).thenAccept(c -> { if (task != null) c.addPluginChunkTicket(plugin); });
        card = new SkyCard(new Location(world, 0.5, 146, 0.5), items);
        for (int i = 0; i < 25; i++) {
            ItemDisplay d = Boxes.item(new Location(world, LandMap.plate(i)[0] + 0.5, LandMap.CAMP + 0.9, LandMap.plate(i)[1] + 0.5), items.get(i));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            icons.add(d);
        }
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, STEP, STEP);
    }

    /** The game begins: the cannons are loaded. */
    public void open() { open = true; opened = now; nextMeteor = now + seconds("lands.meteor-first-seconds", 90); season(Season.SPRING); }

    public void clear() {
        HandlerList.unregisterAll(this);
        if (task != null) { task.cancel(); task = null; }
        barrels.values().forEach(Barrel::remove);
        barrels.clear();
        icons.forEach(Entity::remove);
        card.remove();
        fx.clear();
        for (Player p : world.getPlayers()) for (Season s : Season.values()) p.removePotionEffect(s.gift);
        world.removePluginChunkTickets(plugin);
    }

    private int seconds(String key, int def) { return plugin.getConfig().getInt(key, def) * 20; }

    private List<Player> players() { return world.getPlayers().stream().filter(p -> game.takesPart(p.getUniqueId()) && !p.isDead()).toList(); }

    private void tick() {
        if (game.paused()) return;
        now += STEP;
        card.tick();
        if (now % 40 == 0) for (int i = 0; i < 25; i++) Boxes.put(icons.get(i), 0, 0, 0, new Quaternionf().rotateY((float) (now / 40 * 1.2)), 1.5, 1.5, 1.5, 40);
        flights();
        if (!open) return;
        if (now % 4 == 0) for (Player p : players()) stands(p);
        grow();
        wave();
        int length = seconds("lands.season-seconds", 225);
        Season due = Season.values()[Math.min(3, (now - opened) / Math.max(200, length))];
        if (!forced && due != season) season(due);
        if (now % 100 == 0) for (Player p : players()) gift(p);
        if (now >= nextMeteor && plugin.getConfig().getBoolean("lands.meteors", true)) { nextMeteor = now + seconds("lands.meteor-every-seconds", 130); meteor(); }
    }

    // ── The cannons ───────────────────────────────────────────────────────────

    /** Eight plates that come out of the floor around you. */
    private final class Barrel {
        final List<BlockDisplay> parts = new ArrayList<>();
        final int to, since = now;
        Barrel(Player p, int to) {
            this.to = to;
            Location l = p.getLocation();
            l.setY(LandMap.CAMP);
            for (int i = 0; i < 8; i++) parts.add(Boxes.block(l, i % 2 == 0 ? Material.BLACK_CONCRETE : Material.GRAY_CONCRETE));
            for (BlockDisplay d : parts) d.setTeleportDuration(3);
        }
        void rise(Player p) {
            double h = Math.min(1.5, (now - since + 4) * 0.08);
            Location l = p.getLocation(); l.setYaw(0); l.setPitch(0); l.setY(LandMap.CAMP);
            for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4; parts.get(i).teleport(l); Boxes.put(parts.get(i), Math.cos(a) * 1.05, h / 2, Math.sin(a) * 1.05, new Quaternionf().rotateY((float) -a), 0.2, h, 0.9, 4); }
        }
        void remove() { parts.forEach(Entity::remove); }
    }

    private static final class Flight { double[] from, to; double high; int age, ticks; boolean camp; }

    private final Map<UUID, Barrel> barrels = new HashMap<>();
    private final Map<UUID, Integer> onPad = new HashMap<>();
    private final Map<UUID, Flight> flying = new HashMap<>();

    public boolean flies(UUID id) { return flying.containsKey(id); }

    private void stands(Player p) {
        UUID id = p.getUniqueId();
        if (flying.containsKey(id)) return;
        double x = p.getX(), y = p.getY(), z = p.getZ();
        int plate = Math.abs(y - LandMap.CAMP) < 0.6 ? LandMap.plateAt(x, z) : -1;
        Barrel b = barrels.get(id);
        if (b != null && b.to != plate) { b.remove(); barrels.remove(id); b = null; }
        if (plate >= 0) {
            if (b == null) { barrels.put(id, b = new Barrel(p, plate)); p.playSound(p.getLocation(), Sound.BLOCK_PISTON_EXTEND, 0.8f, 0.6f); }
            b.rise(p);
            p.sendActionBar(net.kyori.adventure.text.Component.text(game.text(p, "bingo.lands.aim", game.text(p, map.land(plate).key()), game.squareText(plate))));
            if (now - b.since >= 24) launch(p, plate);
            return;
        }
        int s = LandMap.squareAt((int) Math.floor(x), (int) Math.floor(z));
        boolean pad = s >= 0 && Math.abs(y - LandMap.GROUND - 1) < 0.6 && Math.hypot(x - LandMap.pad(s)[0] - 0.5, z - LandMap.pad(s)[1] - 0.5) < 1.7;
        if (!pad) { onPad.remove(id); return; }
        if (now - onPad.computeIfAbsent(id, k -> now) >= 16) back(p);
    }

    /** Shoots somebody from the camp to the land of this square. */
    public void launch(Player p, int square) {
        Barrel b = barrels.remove(p.getUniqueId());
        if (b != null) b.remove();
        int[] to = LandMap.landing(square);
        fly(p, to[0] + 0.5, LandMap.GROUND + 1.0, to[1] + 0.5, square == 12 ? 4 : 18, false);
        for (Player v : players()) v.playSound(v.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, v == p ? 1f : 0.25f, 0.8f);
        if (square == 12) through(p);
    }

    /** The middle land lies right under the camp: nothing to shoot over. */
    private void through(Player p) {
        flying.remove(p.getUniqueId());
        int[] to = LandMap.landing(12);
        p.teleport(new Location(world, to[0] + 0.5, LandMap.GROUND + 1, to[1] + 0.5, p.getYaw(), p.getPitch()));
        fx.shockwave(p.getLocation(), 4, 14, Material.GOLD_BLOCK);
    }

    public Location campSpot(double x, double z) { return new Location(world, (x < 0 ? -12 : 12) + 0.5, LandMap.CAMP, (z < 0 ? -6 : 6) + 0.5); }

    private void back(Player p) {
        onPad.remove(p.getUniqueId());
        Location to = campSpot(p.getX(), p.getZ());
        if (LandMap.squareAt((int) Math.floor(p.getX()), (int) Math.floor(p.getZ())) == 12) { p.teleport(to); fx.shockwave(to, 3, 12, Material.GOLD_BLOCK); p.playSound(to, Sound.ENTITY_BREEZE_WIND_BURST, 1f, 1f); return; }
        fly(p, to.getX(), to.getY(), to.getZ(), 16, true);
        world.playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 1.5f, 0.8f);
    }

    private void fly(Player p, double x, double y, double z, double high, boolean camp) {
        Flight f = new Flight();
        Location l = p.getLocation();
        f.from = new double[]{l.getX(), l.getY(), l.getZ()}; f.to = new double[]{x, y, z};
        f.high = high; f.camp = camp;
        f.ticks = 30 + (int) (Math.hypot(x - l.getX(), z - l.getZ()) * 0.35) / 4 * 4 + 2;
        flying.put(p.getUniqueId(), f);
        fx.shockwave(l, 3, 12, Material.GOLD_BLOCK);
        world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, l, 30, 0.5, 0.2, 0.5, 0.05, null, true);
        steer(p, f);
    }

    private void steer(Player p, Flight f) {
        double[] next = FxMath.arc(f.from, f.to, f.high, Math.min(1, (f.age + 4) / (double) f.ticks));
        double[] v = FxMath.throwTo(next[0] - p.getX(), next[1] - p.getY(), next[2] - p.getZ(), 4);
        p.setVelocity(new Vector(Math.max(-3.8, Math.min(3.8, v[0])), Math.max(-3.8, Math.min(3.8, v[1])), Math.max(-3.8, Math.min(3.8, v[2]))));
    }

    private void flights() {
        for (Iterator<Map.Entry<UUID, Flight>> it = flying.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Player p = Bukkit.getPlayer(en.getKey());
            Flight f = en.getValue();
            if (p == null || p.isDead() || p.getWorld() != world) { it.remove(); continue; }
            f.age += STEP;
            p.setFallDistance(0);
            double[] at = FxMath.arc(f.from, f.to, f.high, Math.min(1, f.age / (double) f.ticks));
            double wrong = Math.sqrt(sq(p.getX() - at[0]) + sq(p.getY() - at[1]) + sq(p.getZ() - at[2]));
            boolean lands = f.age > f.ticks * 0.75 && ((Entity) p).isOnGround();
            world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, p.getLocation().add(0, 0.6, 0), 2, 0.1, 0.1, 0.1, 0.005, null, true);
            if (wrong <= 12 && f.age < f.ticks && !lands) { if (f.age % 4 == 0) steer(p, f); continue; }
            it.remove();
            Location to = new Location(world, f.to[0], f.to[1], f.to[2], p.getYaw(), p.getPitch());
            if (p.getLocation().distanceSquared(to) > 9) p.teleport(to);                                       // something was in the way
            p.setVelocity(new Vector());
            fx.shockwave(to, 4, 14, f.camp ? Material.GOLD_BLOCK : Material.WHITE_CONCRETE);
            world.playSound(to, Sound.ITEM_MACE_SMASH_GROUND, 1f, 1f);
            if (f.camp) continue;
            int s = LandMap.squareAt((int) Math.floor(f.to[0]), (int) Math.floor(f.to[2]));
            p.sendTitle(game.text(p, map.land(s).key()), game.squareText(s), 5, 40, 10);
        }
    }

    private static double sq(double v) { return v * v; }

    // ── What you find, and how it comes back ──────────────────────────────────

    private record Grow(int x, int y, int z, int due) { }
    private final Deque<Grow> growing = new ArrayDeque<>();
    private final Set<Block> core = new HashSet<>();

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onBreak(BlockBreakEvent e) {
        Block b = e.getBlock();
        if (b.getWorld() != world) return;
        if (!open || !game.takesPart(e.getPlayer().getUniqueId())) { e.setCancelled(true); return; }
        if (b.getY() >= LandMap.CAMP - 13 && Math.hypot(b.getX(), b.getZ()) <= LandMap.CAMP_RADIUS + 1) { e.setCancelled(true); return; }
        if (core.remove(b)) {
            e.setDropItems(false);
            ItemStack rare = game.missing(e.getPlayer());
            if (rare != null) { drop(b, rare); fx.beam(b.getLocation().add(0.5, 0, 0.5), 12, 0.7, 16, Material.SEA_LANTERN, Material.ORANGE_STAINED_GLASS); }
            world.playSound(b.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_BREAK, 2f, 0.6f);
            return;
        }
        int s = LandMap.squareAt(b.getX(), b.getZ());
        String kind = b.getType().getKey().getKey();
        if (s < 0) return;
        if (b.getY() == LandMap.GROUND && Math.abs(b.getX() - LandMap.centerX(s)) <= 3 && Math.abs(b.getZ() - LandMap.centerZ(s) - 9) <= 6) { e.setCancelled(true); return; }     // the pad stays
        Land.Find f = map.land(s).findFrom(kind);
        if (f == null || !map.world.kind(b.getX(), b.getY(), b.getZ()).equals(kind)) return;
        e.setDropItems(false);
        drop(b, new ItemStack(Material.valueOf(f.item()), season == Season.AUTUMN ? 2 : 1));
        int wait = seconds("lands.regrow-seconds", 25);
        growing.add(new Grow(b.getX(), b.getY(), b.getZ(), now + (season == Season.SPRING ? wait / 2 : wait)));
    }

    private void drop(Block b, ItemStack it) { world.dropItem(b.getLocation().add(0.5, 0.4, 0.5), it).setPickupDelay(0); }

    private void grow() {
        for (int i = growing.size(); i > 0; i--) {
            Grow g = growing.poll();
            if (now < g.due()) { growing.add(g); continue; }
            Location at = new Location(world, g.x() + 0.5, g.y(), g.z() + 0.5);
            if (players().stream().anyMatch(p -> p.getLocation().distanceSquared(at) < 4)) { growing.add(new Grow(g.x(), g.y(), g.z(), now + 40)); continue; }
            Land l = map.land(LandMap.squareAt(g.x(), g.z()));
            Land.Find f = l.findFrom(map.world.kind(g.x(), g.y(), g.z()));
            for (int y = g.y(); y < g.y() + 16 && f != null && f.from().contains(map.world.kind(g.x(), y, g.z())); y++) {              // what stood on it came down with it
                Block b = world.getBlockAt(g.x(), y, g.z());
                if (b.isEmpty() || b.isLiquid() || b.getType() == Material.SNOW) b.setBlockData(land.block(map.world.get(g.x(), y, g.z())), false);
            }
            world.spawnParticle(Particle.HAPPY_VILLAGER, at.add(0, 0.5, 0), 6, 0.4, 0.4, 0.4, 0);
        }
    }

    /** The snow of the winter is ours: no weather snow or ice that would stay behind. */
    @EventHandler
    public void onFreeze(org.bukkit.event.block.BlockFormEvent e) { if (e.getBlock().getWorld() == world) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && p.getWorld() == world && (!open || e.getCause() == EntityDamageEvent.DamageCause.FALL || flying.containsKey(p.getUniqueId()))) e.setCancelled(true);
    }

    // ── The seasons ───────────────────────────────────────────────────────────

    private Season season;
    private boolean forced;
    private final Deque<int[]> chunks = new ArrayDeque<>();

    public Season season() { return season; }

    /** An admin picks the season; the clock does not change it any more. */
    public void force(Season s) { forced = true; season(s); }

    private void season(Season s) {
        boolean first = season == null;
        season = s;
        world.setStorm(s == Season.WINTER);
        world.setWeatherDuration(Integer.MAX_VALUE);
        for (Player p : players()) {
            for (Season o : Season.values()) if (o != s) p.removePotionEffect(o.gift);
            gift(p);
            if (first) continue;
            p.sendTitle(game.text(p, "bingo.season." + s.key() + ".title"), game.text(p, "bingo.season." + s.key() + ".sub"), 8, 60, 15);
            p.playSound(p.getLocation(), Sound.BLOCK_BELL_RESONATE, 1f, 0.8f + s.ordinal() * 0.15f);
        }
        chunks.clear();
        List<int[]> all = new ArrayList<>();
        for (int x = -6; x < 6; x++) for (int z = -6; z < 6; z++) all.add(new int[]{x, z});
        all.sort(Comparator.comparingDouble(c -> Math.hypot(c[0] + 0.5, c[1] + 0.5)));
        chunks.addAll(all);
    }

    private void gift(Player p) { if (season != null) p.addPotionEffect(new PotionEffect(season.gift, 200, 0, true, false, true)); }

    /** The colour runs over the world from the middle outwards, a few chunks at a time. */
    private void wave() {
        for (int n = 0; n < 2 && !chunks.isEmpty(); n++) {
            int[] c = chunks.poll();
            if (!world.isChunkLoaded(c[0], c[1])) { if (chunks.size() > 2) chunks.add(c); continue; }
            boolean any = false;
            org.bukkit.block.Biome biome = LandsWorld.biome(season.biome);
            BlockData snow = land.block("snow[layers=" + 2 + "]");
            for (int i = 0; i < 16; i++) for (int k = 0; k < 16; k++) {
                int x = c[0] * 16 + i, z = c[1] * 16 + k, s = LandMap.squareAt(x, z);
                if (s < 0 || !map.land(s).seasons) continue;
                any = true;
                if (i % 4 == 0 && k % 4 == 0 || LandMap.squareAt(x - i % 4, z - k % 4) != s) for (int y = Canvas.MIN_Y; y < Canvas.MAX_Y; y += 4) world.setBiome(x, y, z, biome);
                int y = map.world.top(x, z, LandMap.CAMP - 14);
                String on = map.world.kind(x, y, z);
                if (!on.equals("grass_block") && !on.endsWith("_leaves")) continue;
                Block b = world.getBlockAt(x, y + 1, z);
                if (season == Season.WINTER ? b.isEmpty() && !b.getRelative(0, -1, 0).isEmpty() : b.getType() == Material.SNOW) b.setBlockData(season == Season.WINTER ? snow : land.block("air"), false);
            }
            if (any) world.refreshChunk(c[0], c[1]);
        }
    }

    // ── Meteors ───────────────────────────────────────────────────────────────

    private int nextMeteor;

    /** Something rare falls out of the sky: everybody sees where, and it takes ten seconds. */
    public void meteor() {
        int s;
        do s = rnd.nextInt(25); while (s == 12);
        int x = LandMap.centerX(s) + rnd.nextInt(17) - 8, z = LandMap.centerZ(s) - 4 - rnd.nextInt(8), y = world.getHighestBlockYAt(x, z);
        Location to = new Location(world, x + 0.5, y + 1, z + 0.5);
        for (Player p : players()) {
            p.sendTitle(game.text(p, "bingo.meteor.title"), game.text(p, "bingo.meteor.sub", game.text(p, map.land(s).key())), 5, 70, 15);
            p.sendMessage(game.text(p, "bingo.meteor.chat", game.text(p, map.land(s).key())));
            p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_SONIC_CHARGE, 1f, 0.6f);
        }
        fx.beam(to, 70, 1.6, 200, Material.SHROOMLIGHT, Material.ORANGE_STAINED_GLASS);
        fx.later(130, () -> fx.fall(to, Material.MAGMA_BLOCK, 5, 90, 70, () -> crater(x, y, z)));
    }

    private void crater(int cx, int cy, int cz) {
        Location at = new Location(world, cx + 0.5, cy + 1, cz + 0.5);
        for (int x = -4; x <= 4; x++) for (int y = -2; y <= 6; y++) for (int z = -4; z <= 4; z++) {
            double d = Math.sqrt(x * x + y * y * 1.6 + z * z);
            Block b = world.getBlockAt(cx + x, cy + y, cz + z);
            if (d > 4.3 || b.getType() == Material.BEDROCK) continue;
            if (d < 3.4) b.setType(Material.AIR, false); else if (y < 1 && !b.isEmpty()) b.setType((x + z & 1) == 0 ? Material.MAGMA_BLOCK : Material.BLACKSTONE, false);
        }
        for (int[] o : new int[][]{{0, 0, 0}, {1, 0, 0}, {0, 0, 1}, {0, 1, 0}}) {
            Block b = world.getBlockAt(cx + o[0], cy - 1 + o[1], cz + o[2]);
            b.setType(Material.GOLD_BLOCK, false);
            core.add(b);
        }
        world.getBlockAt(cx, cy - 2, cz).setType(Material.MAGMA_BLOCK, false);
        fx.shockwave(at, 12, 26, Material.MAGMA_BLOCK);
        fx.chunks(at, List.of(Material.MAGMA_BLOCK, Material.BLACKSTONE, Material.GOLD_BLOCK), 22, 2.4, 0.9);
        world.spawnParticle(Particle.EXPLOSION_EMITTER, at, 3, 1, 1, 1, 0, null, true);
        for (Player p : players()) {
            p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.5f);
            Vector away = p.getLocation().toVector().subtract(at.toVector());
            if (away.length() < 6) p.setVelocity(away.setY(0).lengthSquared() < 0.01 ? new Vector(0, 1, 0) : away.normalize().multiply(1.3).setY(0.7));
        }
    }

    /** The blocks of fallen meteors that nobody has taken yet. */
    public Set<Block> core() { return Collections.unmodifiableSet(core); }
}
