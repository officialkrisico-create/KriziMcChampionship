package nl.kmc.spleef.managers;

import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.*;
import nl.kmc.spleef.SpleefPlugin;
import nl.kmc.spleef.models.PlayerState;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/** V2 Spleef game manager — last alive wins via floor destruction. */
public final class SpleefGameManagerV2 extends BaseGameManager {

    private final SpleefPlugin plugin;

    private final Map<UUID, PlayerState> players = new LinkedHashMap<>();
    private int eliminationCounter;

    private BukkitTask gameTimerTask;
    private BukkitTask voidCheckTask;
    private BossBar    bossBar;
    private int remainingSeconds;

    private final Map<UUID, UUID> lastBreaker   = new HashMap<>();
    private final Map<UUID, Long> lastBreakerMs = new HashMap<>();
    private StandardStartFlow startFlow;
    /** True once the start presentation is over: before that nobody may dig, even though the state is ACTIVE. */
    private volatile boolean floorLive;
    /** What moves and falls in this round. */
    private SpleefShow show;
    public SpleefShow show() { return show; }

    public SpleefGameManagerV2(SpleefPlugin plugin, GameRegistration reg, StatisticsService stats) {
        super(plugin, reg, stats);
        this.plugin = plugin;
    }

    @Override
    protected void onPrepare() {
        floorLive = false;
        players.clear();
        eliminationCounter = 0;
        lastBreaker.clear();
        lastBreakerMs.clear();

        if (show != null) show.clear();
        show = null;
        plugin.getArenaManager().restoreFloor();
        if (plugin.getConfig().getBoolean("arena.palace", false)) PalaceColours.paint(plugin.getArenaManager().getArena(), nl.kmc.core.Series.round(registration.getId()) - 1);

        List<Location> spleefSpawns = plugin.getArenaManager().getArena().getPlayerSpawns();
        List<Player> onlinePlayers = new ArrayList<>(Bukkit.getOnlinePlayers());
        for (int i = 0; i < onlinePlayers.size(); i++) {
            Player p = onlinePlayers.get(i);
            Location spawnLoc = spleefSpawns.isEmpty() ? p.getLocation() : spleefSpawns.get(i % spleefSpawns.size());
            nl.kmc.game.api.GamePlayerUtil.safeTeleport(p, spawnLoc);
            p.setGameMode(GameMode.SURVIVAL);
            p.getInventory().clear();
            p.setHealth(20); p.setFoodLevel(20);
            giveShovel(p);
            // Hold players in place until "GO" so nobody digs during the countdown.
            nl.kmc.game.api.GamePlayerUtil.freezePlayer(p, 20 * 60);
            players.put(p.getUniqueId(), new PlayerState(p.getUniqueId(), p.getName()));
        }

        bossBar = Bukkit.createBossBar(ChatColor.AQUA + "" + ChatColor.BOLD + "Spleef",
                BarColor.BLUE, BarStyle.SOLID);
        Bukkit.getOnlinePlayers().forEach(bossBar::addPlayer);

        List<Player> parts = players.keySet().stream()
                .map(Bukkit::getPlayer).filter(Objects::nonNull).toList();
        Location center = !spleefSpawns.isEmpty() ? spleefSpawns.get(0) : null;

        startFlow = new StandardStartFlow(plugin, api, registration.getId(),
                () -> getState().isRunning(), this::broadcast,
                new StandardStartFlow.Callbacks() {
                    @Override public List<Player> participants() { return parts; }
                    @Override public String introTitle() { return "§b§lSPLEEF"; }
                    @Override public String introSubtitle() { return "@spleef.intro-sub"; }
                    @Override public List<String> defaultTutorialMessages() {
                        return List.of(
                                "@spleef.tut.1", "@spleef.tut.2", "@spleef.tut.3", "@spleef.tut.4");
                    }
                    @Override public Location flyoverCenter() { return center; }
                    @Override public void onFinished() { beginDigging(); }
                });
        startFlow.prepareAndFreeze();
    }

    @Override
    protected void onCountdownStart() {
        // Presentation (intro/flyover/tutorial/countdown) runs from onGameStart instead.
    }

    @Override
    protected void onGameStart() {
        startFlow.start();
    }

    private void beginDigging() {
        floorLive = true;
        outlastBegin(players.size());
        onLayer.clear();
        fellAt.clear();
        topPaid = false;
        remainingSeconds = plugin.getConfig().getInt("game.max-duration-seconds", 300);

        for (UUID id : players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null) continue;
            p.sendTitle("§b§lSPLEEF", api.tr(id, "spleef.go-sub"), 0, 35, 10);
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.4f);
        }

        gameTimerTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (tournamentPaused()) return;
            remainingSeconds--;
            updateBossBar();
            if (remainingSeconds <= 0) end();
        }, 20L, 20L);
        voidCheckTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkVoid, 5L, 5L);
        startStamina();
        show = new SpleefShow(plugin, this, plugin.getArenaManager().getArena());
        plugin.getPowerupSpawner().start(plugin.getArenaManager().getArena());          // the drops on the floor
    }

    // ── Stamina: digging costs stamina (shown on the experience bar) and it comes back quickly ─────────────

    private BukkitTask staminaTask;

    private boolean staminaOn() { return plugin.getConfig().getBoolean("stamina.enabled", true); }

    private double staminaMax() { return Math.max(1.0, plugin.getConfig().getDouble("stamina.max", 30)); }

    /** Hunger itself stays full the whole game (food below 7 would stop sprinting); the XP bar is the stamina. */
    private void startStamina() {
        stopStamina();
        if (!staminaOn()) return;
        final double max = staminaMax();
        final double perRun = Math.max(0.05, plugin.getConfig().getDouble("stamina.regen-per-second", 4.0)) * 5 / 20.0;
        for (var e : players.entrySet()) {
            e.getValue().setStamina(max);
            Player p = Bukkit.getPlayer(e.getKey());
            if (p == null) continue;
            p.setFoodLevel(20);
            p.setSaturation(20f);
            showStamina(p, e.getValue());
        }
        staminaTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (var e : players.entrySet()) {
                PlayerState ps = e.getValue();
                if (!ps.isAlive()) continue;
                Player p = Bukkit.getPlayer(e.getKey());
                if (p == null) continue;
                p.setFoodLevel(20);
                p.setSaturation(20f);
                if (ps.getStamina() < max) ps.setStamina(Math.min(max, ps.getStamina() + perRun));
                showStamina(p, ps);
            }
        }, 5L, 5L);
    }

    private void showStamina(Player p, PlayerState ps) {
        double max = staminaMax();
        p.setLevel((int) Math.floor(ps.getStamina()));
        p.setExp((float) Math.max(0, Math.min(0.999, ps.getStamina() / max)));
    }

    private void stopStamina() {
        if (staminaTask != null) { staminaTask.cancel(); staminaTask = null; }
        for (UUID id : players.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) { p.setLevel(0); p.setExp(0f); }
        }
    }

    /** A powerup: the stamina bar is full again at once. */
    public void refillStamina(Player p) {
        PlayerState ps = players.get(p.getUniqueId());
        if (ps == null) return;
        ps.setStamina(staminaMax());
        showStamina(p, ps);
    }

    /** A powerup: for this many ms digging costs no stamina. */
    public void freeDig(Player p, long ms) {
        PlayerState ps = players.get(p.getUniqueId());
        if (ps != null) ps.setFreeDigUntil(System.currentTimeMillis() + ms);
    }

    /**
     * Digging a floor block costs stamina. @return false when the player is too tired to dig: the break has to be
     * cancelled then.
     */
    public boolean trySpendStamina(Player p) {
        if (!staminaOn()) return true;
        PlayerState ps = players.get(p.getUniqueId());
        if (ps == null || System.currentTimeMillis() < ps.getFreeDigUntil()) return true;
        double cost = Math.max(0, plugin.getConfig().getDouble("stamina.cost-per-block", 1));
        if (ps.getStamina() < Math.max(1.0, cost)) {
            p.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(p.getUniqueId(), "spleef.exhausted")));
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_BURP, 0.4f, 0.6f);
            return false;
        }
        ps.setStamina(ps.getStamina() - cost);
        showStamina(p, ps);
        return true;
    }

    @Override
    protected void onGameEnd() {
        if (show != null) { show.clear(); show = null; }
        stopStamina();
        plugin.getPowerupSpawner().stop();
        if (gameTimerTask != null) { gameTimerTask.cancel(); gameTimerTask = null; }
        if (voidCheckTask != null) { voidCheckTask.cancel(); voidCheckTask = null; }
        if (bossBar != null) { bossBar.removeAll(); bossBar = null; }
        if (startFlow != null) { startFlow.cancel(); startFlow = null; }

        List<PlayerState> ranked = new ArrayList<>(players.values());
        ranked.sort((a, b) -> {
            if (a.isAlive() != b.isAlive()) return a.isAlive() ? -1 : 1;
            if (a.getEliminationOrder() != b.getEliminationOrder())
                return Integer.compare(b.getEliminationOrder(), a.getEliminationOrder());
            return Integer.compare(b.getBlocksBroken(), a.getBlocksBroken());
        });

        List<UUID> finishOrder = new ArrayList<>();
        String winnerDesc = ranked.isEmpty() ? "No winner" : ranked.get(0).getName();
        UUID mvpUuid = null; String mvpName = null; int topBlocks = 0;

        for (int i = 0; i < ranked.size(); i++) {
            PlayerState ps = ranked.get(i);
            finishOrder.add(ps.getUuid());
            api.games().recordGameParticipation(ps.getUuid(), ps.getName(), registration.getId(), i == 0);
            if (ps.getBlocksBroken() > topBlocks) {
                topBlocks = ps.getBlocksBroken(); mvpUuid = ps.getUuid(); mvpName = ps.getName();
            }
        }

        returnToLobby();
        players.clear();
        fireResult(winnerDesc, mvpUuid, mvpName, finishOrder);
    }

    @Override
    protected PlayerGameState capturePlayerState(Player player) {
        PlayerGameState s = new PlayerGameState();
        s.inventory = player.getInventory().getContents().clone();
        s.armor     = player.getInventory().getArmorContents().clone();
        s.health    = player.getHealth();
        s.maxHealth = 20;
        s.location  = player.getLocation();
        s.effects   = new ArrayList<>(player.getActivePotionEffects());
        PlayerState ps = players.get(player.getUniqueId());
        if (ps != null) s.extra.put("blocksBroken", ps.getBlocksBroken());
        return s;
    }

    @Override
    protected void restorePlayerState(Player player, PlayerGameState snapshot) {
        player.teleport(snapshot.location);
        player.getInventory().setContents(snapshot.inventory);
        player.getInventory().setArmorContents(snapshot.armor);
        player.setHealth(Math.min(snapshot.health, snapshot.maxHealth));
        snapshot.effects.forEach(player::addPotionEffect);
        player.sendMessage(api.tr(player.getUniqueId(), "game.state-restored"));
    }

    @Override
    protected java.util.List<String> getScoreboardLines(org.bukkit.entity.Player viewer) {
        if (!getState().isRunning()) return defaultScoreboardLines(viewer);
        java.util.UUID id = viewer.getUniqueId();
        java.util.List<String> l = new java.util.ArrayList<>();
        l.add(api.tr(id, "sb.common.time", String.format("%02d:%02d", remainingSeconds / 60, remainingSeconds % 60)));
        long alive = players.values().stream().filter(PlayerState::isAlive).count();
        l.add(api.tr(id, "sb.common.players-left", alive));
        PlayerState me = players.get(id);
        if (me != null) {
            l.add("");
            l.add(me.isAlive() ? api.tr(id, "sb.common.alive") : api.tr(id, "sb.common.eliminated"));
        }
        l.add("");
        l.add(api.tr(id, "sb.spleef.tip1"));
        l.add(api.tr(id, "sb.spleef.tip2"));
        return l;
    }

    @Override
    protected ArenaValidator getArenaValidator() {
        return new ArenaValidator() {
            @Override public String getGameName() { return "Spleef"; }
            @Override public ValidationResult validate() {
                ValidationResult r = new ValidationResult();
                if (!plugin.getArenaManager().isReady())
                    r.addError("Spleef arena not ready: " + plugin.getArenaManager().getReadinessReport());
                return r;
            }
        };
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Takes floor blocks away for {@code by}: whoever stands on one of them gets the credit of a possible fall to
     * {@code by}. Blocks that need more hits only take one. Returns how many are gone.
     */
    public int breakCells(Player by, java.util.Collection<org.bukkit.block.Block> blocks) { return breakCells(by, blocks, false); }

    /** {@code force}: also takes blocks that need more hits. {@code by} may be null: then nobody gets the credit. */
    public int breakCells(Player by, java.util.Collection<org.bukkit.block.Block> blocks, boolean force) {
        int gone = 0;
        for (org.bukkit.block.Block b : blocks) {
            if (!plugin.getFloorManager().isFloorBlock(b) || !force && !plugin.getFloorManager().hitBlock(b)) continue;
            if (by != null) undermined(by, b);
            plugin.getFloorManager().unregisterBlock(b);
            b.getWorld().spawnParticle(Particle.SNOWFLAKE, b.getLocation().add(0.5, 0.5, 0.5), 6, 0.3, 0.3, 0.3, 0.02);
            b.setType(Material.AIR, false);

            gone++;
        }
        return gone;
    }

    /** Remembers who dug the block away under somebody. */
    public void undermined(Player by, org.bukkit.block.Block b) {
        for (PlayerState ps : players.values()) {
            if (!ps.isAlive() || ps.getUuid().equals(by.getUniqueId())) continue;
            Player v = Bukkit.getPlayer(ps.getUuid());
            if (v == null || v.getWorld() != b.getWorld()) continue;
            Location l = v.getLocation();
            double up = l.getY() - (b.getY() + 1);
            if (up < -0.1 || up > 1.6 || Math.abs(l.getX() - b.getX() - 0.5) > 0.8 || Math.abs(l.getZ() - b.getZ() - 0.5) > 0.8) continue;
            lastBreaker.put(ps.getUuid(), by.getUniqueId());
            lastBreakerMs.put(ps.getUuid(), System.currentTimeMillis());
        }
    }

    // ── Special shovels ───────────────────────────────────────────────────────

    /** A powerup: the next {@code uses} digs take more blocks at once. */
    public void giveSpecialShovel(Player p, nl.kmc.spleef.managers.ShovelShape shape, int uses) {
        PlayerState ps = players.get(p.getUniqueId());
        if (ps == null) return;
        ps.setSpecialShovel(shape, uses);
        ItemStack shovel = shovelItem(shape == ShovelShape.LINE ? Material.IRON_SHOVEL : shape == ShovelShape.CROSS ? Material.GOLDEN_SHOVEL : Material.NETHERITE_SHOVEL,
                api.tr(p.getUniqueId(), "spleef.shovel-" + shape.name().toLowerCase(java.util.Locale.ROOT), uses));
        p.getInventory().setItem(0, shovel);
        p.getInventory().setHeldItemSlot(0);
    }

    /** After a dig with a special shovel: the blocks that go with it, never the one the digger stands on. */
    public void specialDig(Player p, org.bukkit.block.Block dug) {
        PlayerState ps = players.get(p.getUniqueId());
        if (ps == null || ps.getSpecialShovel() == null) return;
        double safe = plugin.getConfig().getDouble("powerups.shovel-safe-distance", 0.95);
        List<org.bukkit.block.Block> more = new ArrayList<>();
        for (int[] c : ps.getSpecialShovel().extra(dug.getX(), dug.getZ(), p.getLocation().getYaw())) {
            if (FloorBomb.spares(c[0], c[1], p.getLocation().getX(), p.getLocation().getZ(), safe) && Math.abs(p.getLocation().getY() - (dug.getY() + 1)) < 2.5) continue;
            more.add(dug.getWorld().getBlockAt(c[0], dug.getY(), c[1]));
        }
        breakCells(p, more);
        int left = ps.useSpecialShovel();
        p.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(p.getUniqueId(), "spleef.shovel-left", left)));
        if (left <= 0) {
            giveShovel(p);
            p.playSound(p.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.8f, 1f);
        }
    }

    /** The layers somebody can still reach: powerups on a floor above everybody are useless. */
    public double highestPlayer() {
        double y = Double.NEGATIVE_INFINITY;
        for (PlayerState ps : players.values()) {
            Player p = ps.isAlive() ? Bukkit.getPlayer(ps.getUuid()) : null;
            if (p != null) y = Math.max(y, p.getLocation().getY());
        }
        return y;
    }

    public void onBlockBroken(UUID breaker) {
        PlayerState ps = players.get(breaker);
        if (ps == null) return;
        ps.incrementBlocksBroken();
        if (ps.getBlocksBroken() % 25 == 0) pay(breaker, "blocks");
    }

    public void eliminate(Player p, String reason) {
        if (!getState().isRunning()) return;
        PlayerState ps = players.get(p.getUniqueId());
        if (ps == null || !ps.isAlive()) return;

        final int place = (int) players.values().stream().filter(PlayerState::isAlive).count();
        ps.eliminate(eliminationCounter++);
        nl.kmc.core.Ghosts.apply(p);
        p.getInventory().clear();
        for (Player v : Bukkit.getOnlinePlayers()) {
            v.sendMessage("§c☠ §7" + p.getName() + " §7" + api.tr(v.getUniqueId(), reason)
                    + nl.kmc.game.api.GamePlayerUtil.placeTag(place));
        }
        p.sendTitle(api.tr(p.getUniqueId(), "spleef.out.title"), "§7" + api.tr(p.getUniqueId(), reason), 10, 50, 10);

        // Kill credit
        UUID killerUuid = lastBreaker.get(p.getUniqueId());
        Long breakMs    = lastBreakerMs.get(p.getUniqueId());
        if (killerUuid != null && breakMs != null
                && System.currentTimeMillis() - breakMs < 3000
                && !killerUuid.equals(p.getUniqueId())) {
            PlayerState ks = players.get(killerUuid);
            if (ks != null) ks.incrementKills();
            pay(killerUuid, "drop");
            api.games().recordKill(killerUuid, p.getUniqueId(), registration.getId());
        }

        List<UUID> left = players.values().stream().filter(PlayerState::isAlive).map(PlayerState::getUuid).toList();
        outlast("outlast", left);
        if (left.size() == 1) pay(left.get(0), "last");

        long alive = players.values().stream().filter(PlayerState::isAlive).count();
        if (alive <= 1) end();
        updateBossBar();
    }

    public boolean isPaused() { return tournamentPaused(); }
    public boolean isRunningGame() { return getState().isRunning(); }
    /** True only once the floor is live (ACTIVE/DEATHMATCH) — gates digging. */
    public boolean isActivePhase() { return floorLive && getState().isPvPActive(); }
    public Map<UUID, PlayerState> getPlayersMap() { return Collections.unmodifiableMap(players); }

    // ── Internals ─────────────────────────────────────────────────────────────

    private void checkVoid() {
        if (!getState().isRunning()) return;
        int voidY = plugin.getArenaManager().getArena().getVoidYLevel();
        for (UUID uuid : new ArrayList<>(players.keySet())) {
            PlayerState ps = players.get(uuid);
            if (ps == null || !ps.isAlive()) continue;
            Player p = Bukkit.getPlayer(uuid);
            if (p == null || nl.kmc.core.Ghosts.isOut(p)) continue;
            if (p.getLocation().getY() < voidY) eliminate(p, "game.reason.void");
            else watchLayers(p);
        }
        if (topPaid || onLayer.size() < 6 || players.values().stream().filter(PlayerState::isAlive).anyMatch(ps -> !onLayer.containsKey(ps.getUuid()))) return;
        List<UUID> top = players.values().stream().filter(ps -> ps.isAlive() && onLayer.get(ps.getUuid()) == 0).map(PlayerState::getUuid).toList();
        if (top.size() > 5) return;                                      // the last five on the top layer
        topPaid = true;
        for (UUID id : top) pay(id, "top");
    }

    /** The layer everybody is on (0 = top), and when somebody fell to it. */
    private final Map<UUID, Integer> onLayer = new HashMap<>();
    private final Map<UUID, Long> fellAt = new HashMap<>();
    private boolean topPaid;

    private void watchLayers(Player p) {
        var layers = plugin.getArenaManager().getArena().getLayers();
        double y = p.getLocation().getY();
        int now = 0;
        while (now < layers.size() - 1 && y < layers.get(now).getYLevel()) now++;
        Integer was = onLayer.put(p.getUniqueId(), now);
        long ms = System.currentTimeMillis();
        if (was != null && now > was) fellAt.put(p.getUniqueId(), ms);
        Long since = fellAt.get(p.getUniqueId());
        if (since != null && ms - since >= 20_000) { fellAt.remove(p.getUniqueId()); pay(p.getUniqueId(), "fallen"); }
    }

    private void updateBossBar() {
        if (bossBar == null) return;
        long alive = players.values().stream().filter(PlayerState::isAlive).count();
        int min = remainingSeconds / 60, sec = remainingSeconds % 60;
        bossBar.setTitle(ChatColor.AQUA + "" + ChatColor.BOLD + "Spleef §8| §e" + alive
                + " §7👤 §8| §b" + String.format("%02d:%02d", min, sec));
    }

    private void returnToLobby() {
        Location lobby = plugin.getKmcCore().getArenaManager().getLobby();
        players.keySet().forEach(uuid -> {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) return;
            p.setGameMode(GameMode.ADVENTURE);
            p.getInventory().clear();
            p.getActivePotionEffects().forEach(e -> p.removePotionEffect(e.getType()));
            p.setHealth(20); p.setFoodLevel(20);
            nl.kmc.game.api.GamePlayerUtil.teleportToLobby(p, lobby);
        });
    }

    private void giveShovel(Player p) {
        PlayerState ps = players.get(p.getUniqueId());
        if (ps != null) ps.setSpecialShovel(null, 0);
        p.getInventory().setItem(0, shovelItem(Material.DIAMOND_SHOVEL, api.tr(p.getUniqueId(), "spleef.shovel")));
    }

    private static ItemStack shovelItem(Material m, String name) {
        ItemStack shovel = new ItemStack(m);
        ItemMeta meta = shovel.getItemMeta();
        if (meta != null) {
            meta.setUnbreakable(true);
            meta.displayName(net.kyori.adventure.text.Component.text(name));
            shovel.setItemMeta(meta);
        }
        shovel.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.EFFICIENCY, 5);
        return shovel;
    }
}
