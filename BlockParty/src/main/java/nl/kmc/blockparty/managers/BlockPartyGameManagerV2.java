package nl.kmc.blockparty.managers;

import nl.kmc.blockparty.BlockPartyPlugin;
import nl.kmc.blockparty.events.*;
import nl.kmc.blockparty.models.BPPlayer;
import nl.kmc.blockparty.models.BpPowerup;
import nl.kmc.blockparty.models.ChaosEvent;
import nl.kmc.blockparty.models.Colors;
import nl.kmc.core.domain.GameRegistration;
import nl.kmc.game.api.*;
import nl.kmc.stats.service.StatisticsService;
import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/**
 * V2 Block Party manager — the colour-elimination championship.
 *
 * <p>Round loop: generate floor → pick a safe target colour → countdown →
 * remove every other colour → players not on the colour fall and are
 * eliminated → wait → regenerate. Difficulty escalates by phase and by the
 * number of players still alive (Endgame &lt; 8, Final Showdown &lt; 4).
 */
public final class BlockPartyGameManagerV2 extends BaseGameManager {

    /** Round 1 always uses exactly this fixed palette — every later round uses all 16. */
    private static final List<Material> ROUND1_PALETTE = List.of(
            Material.YELLOW_CONCRETE, Material.WHITE_CONCRETE,
            Material.LIGHT_GRAY_CONCRETE, Material.BLACK_CONCRETE);

    /** Tags the round's colour-display item so it can be told apart from anything else in a slot. */
    private final NamespacedKey colourItemKey;

    private final BlockPartyPlugin plugin;
    private final ArenaManager     arena;
    private final FloorGenerator   floor;
    private final Random           random = new Random();

    private final Map<UUID, BPPlayer> players         = new LinkedHashMap<>();
    private final List<UUID>          eliminationOrder = new ArrayList<>(); // first eliminated first

    private int        round;
    private Material   lastTargetColour;                     // this round's target, remembered so next round can avoid repeating it
    private Set<Material> keepColours = new HashSet<>();   // colour(s) that survive this round
    private Material   displayColour;                       // shown to players (may be fake)
    private ChaosEvent chaos;                               // active chaos event, or null
    private int        roundSeconds;
    private int        lastBaseSeconds;                        // the timer of the previous round, before chaos tweaks
    private int        secondsLeft;
    private BukkitTask roundTask;
    private BossBar    bossBar;
    private StandardStartFlow startFlow;
    private ClubShow show;                                     // everything that moves in the club, during a game
    private final List<ChaosEvent> bag = new ArrayList<>();   // every chaos event comes by once before one comes back

    public BlockPartyGameManagerV2(BlockPartyPlugin plugin, GameRegistration reg, StatisticsService stats) {
        super(plugin, reg, stats);
        this.plugin = plugin;
        this.arena  = plugin.getArenaManager();
        this.floor  = plugin.floorGen();
        this.colourItemKey = new NamespacedKey(plugin, "blockparty_colour_item");
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    protected void onPrepare() {
        players.clear();
        eliminationOrder.clear();
        round = 0;
        lastBaseSeconds = 0;

        // Paint round 1's floor immediately so players have solid ground during
        // the countdown/grace period — without this the floor is still empty
        // from the previous game and players fall straight through into the
        // void. startRound() repaints it again for real once round 1 begins.
        paintRound1Floor();
        applyNight();
        if (show != null) show.clear();
        show = new ClubShow(plugin, arena, floor, this::alivePlayers, nl.kmc.game.api.BaseGameManager::tournamentPaused);
        bag.clear();

        // Only players currently on an active KMC team take part — matches
        // every other game's participant rule, so a teamless spectator/admin
        // standing around doesn't accidentally get swept into the match.
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (api.teams().getTeamByPlayer(p.getUniqueId()).isEmpty()) continue;
            players.put(p.getUniqueId(), new BPPlayer(p.getUniqueId(), p.getName()));
            GamePlayerUtil.resetPlayer(p);
            p.setGameMode(GameMode.ADVENTURE);
            p.teleport(floor.randomFloorLocation());
        }

        bossBar = Bukkit.createBossBar("§d§lBLOCK PARTY", BarColor.PINK, BarStyle.SEGMENTED_10);
        Bukkit.getOnlinePlayers().forEach(bossBar::addPlayer);

        List<Player> parts = players.keySet().stream()
                .map(Bukkit::getPlayer).filter(Objects::nonNull).toList();
        Location center = arena.getPos1() != null && arena.getPos2() != null
                ? new Location(arena.getWorld(),
                        (arena.minX() + arena.maxX()) / 2.0, arena.floorY(),
                        (arena.minZ() + arena.maxZ()) / 2.0)
                : null;
        double radius = center != null
                ? Math.max(arena.maxX() - arena.minX(), arena.maxZ() - arena.minZ()) / 2.0 : 0;

        startFlow = new StandardStartFlow(plugin, api, registration.getId(),
                () -> getState().isRunning(), this::broadcast,
                new StandardStartFlow.Callbacks() {
                    @Override public List<Player> participants() { return parts; }
                    @Override public String introTitle() { return "§d§lBLOCK PARTY"; }
                    @Override public String introSubtitle() { return "@bp.intro-sub"; }
                    @Override public List<String> defaultTutorialMessages() {
                        return List.of("@bp.tut.1", "@bp.tut.2", "@bp.tut.3");
                    }
                    @Override public Location flyoverCenter() { return center; }
                    @Override public void onFinished() {
                        Bukkit.getPluginManager().callEvent(new BlockPartyGameStartEvent(new ArrayList<>(players.keySet())));
                        beginFirstRoundCountdown();
                    }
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

    private long timeBefore = -1;

    /** It is always night in the club (game.fixed-time, -1 = leave the time alone); the old time comes back after the game. */
    private void applyNight() {
        long t = plugin.getConfig().getLong("block-party.game.fixed-time", 18000L);
        if (t < 0 || arena.getWorld() == null) return;
        if (timeBefore < 0) timeBefore = arena.getWorld().getTime();
        arena.getWorld().setTime(t);
    }

    private void restoreTime() {
        if (timeBefore >= 0 && arena.getWorld() != null) arena.getWorld().setTime(timeBefore);
        timeBefore = -1;
    }

    @Override
    protected void onGameEnd() {
        restoreTime();
        removePowerupDrops();
        if (show != null) { show.clear(); show = null; }
        if (roundTask != null) { roundTask.cancel(); roundTask = null; }
        if (bossBar  != null) { bossBar.removeAll(); bossBar = null; }
        if (startFlow != null) { startFlow.cancel(); startFlow = null; }
        // Reset to a plain/preset floor rather than clearing to air — the
        // arena should look normal and complete between games, not like a void.
        floor.resetToIdle();

        // Whoever is still alive is the winner; append to the elimination order last.
        List<UUID> stillAlive = players.values().stream().filter(BPPlayer::isAlive).map(BPPlayer::getUuid).toList();
        for (UUID u : stillAlive) if (!eliminationOrder.contains(u)) eliminationOrder.add(u);

        // Final placement: last eliminated = best place.
        List<UUID> placement = new ArrayList<>(eliminationOrder);
        Collections.reverse(placement);

        BPPlayer winner = placement.isEmpty() ? null : players.get(placement.get(0));
        awardAndRecord(placement, winner);

        Bukkit.getPluginManager().callEvent(
                new BlockPartyGameEndEvent(winner != null ? winner.getUuid() : null, placement));

        broadcastFinalStandings(placement, winner);

        UUID   mvpUuid = pickMvp(winner);
        String mvpName = mvpUuid != null && players.containsKey(mvpUuid) ? players.get(mvpUuid).getName() : null;

        returnToLobby();
        String winnerDesc = winner != null ? winner.getName() + " wint Block Party!" : "Geen winnaar";
        fireResult(winnerDesc, mvpUuid, mvpName, placement);
        players.clear();
    }

    // ── Round flow ────────────────────────────────────────────────────────────

    /** Gives everyone a few seconds on the floor to orient themselves before the first target colour appears. */
    private void beginFirstRoundCountdown() {
        int secs = Math.max(0, plugin.getConfig().getInt("block-party.game.first-round-delay-seconds", 5));
        if (secs == 0) { startRound(); return; }
        final int[] left = {secs};
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (!getState().isRunning()) { task.cancel(); return; }
            if (left[0] <= 0) { task.cancel(); startRound(); return; }
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.sendTitle("§d§lBLOCK PARTY", api.tr(p.getUniqueId(), "bp.first-round", left[0]), 0, 25, 5);
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 0.8f, 1.2f);
            }
            left[0]--;
        }, 0L, 20L);
    }

    private void startRound() {
        if (!getState().isRunning()) return;
        long aliveCount = alivePlayers().size();
        if (aliveCount <= 1) { end(); return; }

        round++;
        clearChaos();
        // Decide on a chaos event (may tweak floor/timer/colours/display below).
        chaos = rollChaos(aliveCount);

        // Round 1 uses the captured preset (if any) or the fixed 4-colour fallback, and lies there already;
        // every round after that is fully random across all 16, and rolls out over the old floor.
        if (round == 1) { reveal(paintRound1Floor()); return; }
        int cluster = clusterFor(phaseFor(round));
        if (chaos == ChaosEvent.CEILING || chaos == ChaosEvent.QUARTER_TURN) cluster = Math.max(cluster, 30);   // these show the whole floor in pieces
        FloorGenerator.Result result = floor.plan(Colors.ALL.size(), cluster);
        int every = plugin.getConfig().getInt("block-party.show.dj.moves-every-rounds", 3);
        show.carpet(() -> { if (every > 0 && round % every == 2 % every) askMove(() -> reveal(result)); else reveal(result); });
    }

    /** The DJ shows a move: whoever copies it in time starts the round with speed. */
    private void askMove(Runnable then) {
        Dj.Move move = Dj.Move.values()[random.nextInt(Dj.Move.values().length)];
        String key = "bp.move." + move.name().toLowerCase(java.util.Locale.ROOT);
        for (Player p : alivePlayers()) {
            p.sendTitle(api.tr(p.getUniqueId(), key), api.tr(p.getUniqueId(), "bp.move.sub"), 2, 40, 6);
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1.2f);
        }
        show.demonstrate(move, 60);
        final int nr = round;
        Map<UUID, Float> yaw = new HashMap<>();
        Map<UUID, Double> turned = new HashMap<>();
        Set<UUID> done = new HashSet<>();
        int[] age = {0};
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (!getState().isRunning() || round != nr) { task.cancel(); return; }
            if (tournamentPaused()) return;
            for (Player p : alivePlayers()) {
                UUID id = p.getUniqueId();
                float now = p.getLocation().getYaw();
                Float was = yaw.put(id, now);
                if (was != null) turned.merge(id, (double) Math.abs(((now - was) % 360 + 540) % 360 - 180), Double::sum);
                boolean ok = switch (move) {
                    case DUCK -> p.isSneaking();
                    case JUMP -> p.getLocation().getY() > arena.floorY() + 1.35;
                    case TURN -> turned.getOrDefault(id, 0.0) >= 300;
                };
                if (age[0] < 8 || !ok || !done.add(id)) continue;           // a moment to read it: who happened to be in the air does not count
                p.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(id, "bp.move.ok")));
                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.8f);
                p.getWorld().spawnParticle(Particle.NOTE, p.getLocation().add(0, 2.2, 0), 4, 0.3, 0.2, 0.3, 1);
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 140, 1, false, false, true));
            }
            if ((age[0] += 2) < 60) return;
            task.cancel();
            for (Player p : alivePlayers()) if (!done.contains(p.getUniqueId())) p.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(p.getUniqueId(), "bp.move.missed")));
            then.run();
        }, 2L, 2L);
    }

    /** The floor lies there: the colour appears and the clock starts. */
    private void reveal(FloorGenerator.Result result) {
        if (!getState().isRunning()) return;
        long aliveCount = alivePlayers().size();
        if (aliveCount <= 1) { end(); return; }
        int phase = phaseFor(round);

        // Target needs room for everyone alive AND at least minimum-target-blocks
        // (whichever is bigger), and tries to avoid repeating last round's colour.
        int minTarget = plugin.getConfig().getInt("block-party.game.minimum-target-blocks", 8);
        int needed    = (int) Math.max(aliveCount, minTarget);
        Material target = pickTargetColour(result, needed);

        if (chaos == ChaosEvent.MIRROR) {
            // Inverted round: the announced colour is the ONE to avoid — every
            // other colour on the floor survives.
            keepColours = new HashSet<>(result.palette());
            keepColours.remove(target);
            if (keepColours.isEmpty()) keepColours.add(target); // degenerate single-colour floor
        } else {
            keepColours = new HashSet<>(Set.of(target));
        }

        // DOUBLE_COLOR: a second colour also survives (more room, but more confusing).
        if (chaos == ChaosEvent.DOUBLE_COLOR) {
            Material second = pickSafeColour(result, 1, target);
            if (second != null) keepColours.add(second);
        }

        // FAKE_COLOR: show the wrong name; the real answer is hinted subtly.
        displayColour = target;
        if (chaos == ChaosEvent.FAKE_COLOR) {
            displayColour = result.palette().stream().filter(m -> m != target).findFirst().orElse(target);
        }

        int base = timerFor(phase, aliveCount);
        // The timer comes down step by step, never in one jump (10 s straight to 3 s when the field gets small)
        int maxDrop = plugin.getConfig().getInt("block-party.game.timer.max-drop-per-round", 2);
        if (lastBaseSeconds > 0 && maxDrop > 0) base = Math.max(base, lastBaseSeconds - maxDrop);
        lastBaseSeconds = base;
        roundSeconds = base;
        if (chaos == ChaosEvent.RAPID_FIRE) roundSeconds = Math.max(2, roundSeconds - 2);
        if (chaos != null) roundSeconds = Math.max(roundSeconds, chaos.seconds);
        secondsLeft  = roundSeconds;
        lastTargetColour = target;

        players.values().stream().filter(BPPlayer::isAlive).forEach(BPPlayer::beginRound);
        applyChaosEffects();
        show.reveal(displayColour, chaos != ChaosEvent.COLOR_BLIND && chaos != ChaosEvent.QUARTER_TURN);
        startSpectacle();
        giveColourItem();
        handOutPowerups();
        announceRound(target);
        playRoundMusic();

        Bukkit.getPluginManager().callEvent(new BlockPartyRoundStartEvent(round, target, displayColour, aliveCount));

        if (round == 1) outlastBegin((int) aliveCount);
        watchFirst();
        roundTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    /** The chaos events that are something to see. */
    private void startSpectacle() {
        if (chaos == null) return;
        final int nr = round;
        switch (chaos) {
            case DISCO_BALL -> show.breakBall();
            case LASERS -> show.lasers();
            case CORK -> show.champagne();
            case CEILING -> show.ceiling(plugin.getConfig().getDouble("block-party.show.ceiling-height", 8));
            case QUARTER_TURN -> show.fx.later(30, () -> { if (getState().isRunning() && round == nr && secondsLeft > 2) show.quarter(); });
            default -> { }
        }
    }

    /** The first three who run to the right colour get something for it; whoever happened to stand there already does not count. */
    private void watchFirst() {
        final int nr = round;
        Set<UUID> there = new HashSet<>();
        for (Player p : alivePlayers()) if (standsOnKeep(p)) there.add(p.getUniqueId());
        int[] left = {3};
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (!getState().isRunning() || round != nr || secondsLeft <= 0 || left[0] <= 0) { task.cancel(); return; }
            for (Player p : alivePlayers()) if (left[0] > 0 && !there.contains(p.getUniqueId()) && standsOnKeep(p)) {
                there.add(p.getUniqueId());
                left[0]--;
                pay(p.getUniqueId(), "early");
            }
        }, 3L, 3L);
    }

    /** Picks a target, preferring to avoid repeating last round's colour — falls back to allowing it if no alternative fits. */
    private Material pickTargetColour(FloorGenerator.Result result, int needed) {
        boolean avoidRepeat = plugin.getConfig().getBoolean("block-party.game.avoid-repeat-colour", true);
        if (avoidRepeat && lastTargetColour != null) {
            Material avoided = pickSafeColour(result, needed, lastTargetColour);
            if (avoided != null) return avoided;
        }
        return pickSafeColour(result, needed);
    }

    /** Gives every alive player the round's colour block — pure visual reference, replaces whatever was in that slot. */
    /** Colour name in the viewer's language (nl: ROOD, en: RED). */
    private String lbl(Player p, Material concrete) {
        boolean en = "en".equals(plugin.getKmcCore().getLanguageManager().getLanguage(p.getUniqueId()));
        return Colors.label(concrete, en);
    }

    private void giveColourItem() {
        int slot = plugin.getConfig().getInt("block-party.inventory-slot", 4);
        ItemStack item = new ItemStack(displayColour, 1);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.addItemFlags(ItemFlag.values());
            meta.getPersistentDataContainer().set(colourItemKey, PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        for (Player p : alivePlayers()) {
            ItemStack mine = item.clone();
            ItemMeta mm = mine.getItemMeta();
            if (mm != null) { mm.setDisplayName(lbl(p, displayColour)); mine.setItemMeta(mm); }
            p.getInventory().setItem(slot, mine);
        }
    }

    // ── Powerups ───────────────────────────────────────────────────

    /** True from the clutch snapshot (half a second before the end) until the floor goes. */
    private boolean clutchWindowArmed;

    private NamespacedKey powerupKey() { return new NamespacedKey(plugin, "blockparty_powerup"); }

    private boolean powerupsOn() { return plugin.getConfig().getBoolean("block-party.powerups.enabled", true); }

    private BpPowerup powerupOf(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return BpPowerup.fromKey(it.getItemMeta().getPersistentDataContainer().get(powerupKey(), PersistentDataType.STRING));
    }

    private BpPowerup heldPowerup(Player p) {
        for (ItemStack it : p.getInventory().getContents()) { BpPowerup b = powerupOf(it); if (b != null) return b; }
        return null;
    }

    private void removePowerupItems(Player p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) if (powerupOf(inv.getItem(i)) != null) inv.setItem(i, null);
    }

    /** The item of a powerup, named in the player's language. */
    private ItemStack powerupItem(Player p, BpPowerup b) {
        ItemStack it = new ItemStack(b.icon());
        ItemMeta m = it.getItemMeta();
        if (m != null) {
            m.setDisplayName(api.tr(p.getUniqueId(), "bp.powerup." + b.configKey() + ".name"));
            m.setLore(List.of(api.tr(p.getUniqueId(), "bp.powerup." + b.configKey() + ".lore")));
            m.addItemFlags(ItemFlag.values());
            m.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING, 1, true);
            m.getPersistentDataContainer().set(powerupKey(), PersistentDataType.STRING, b.configKey());
            it.setItemMeta(m);
        }
        return it;
    }

    /** Gives a powerup to a player (a hand-out, or /blockparty powerup for a test); replaces the one he held. */
    public boolean givePowerup(Player p, BpPowerup b) {
        if (p == null || b == null) return false;
        removePowerupItems(p);
        p.getInventory().setItem(Math.max(0, Math.min(8, plugin.getConfig().getInt("block-party.powerups.slot", 5))), powerupItem(p, b));
        p.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(p.getUniqueId(), "bp.powerup.got",
                api.tr(p.getUniqueId(), "bp.powerup." + b.configKey() + ".name"))));
        p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.9f, 1.4f);
        return true;
    }

    private NamespacedKey dropKey() { return new NamespacedKey(plugin, "blockparty_powerup_drop"); }

    /**
     * Powerups lie on the floor as glowing items for a round (from `start-round`, every `every-n-rounds`): walk over one to
     * pick it up. How many depends on `chance` x the players alive (at least one).
     */
    private void handOutPowerups() {
        if (!powerupsOn()) return;
        var cfg = plugin.getConfig();
        int start = cfg.getInt("block-party.powerups.start-round", 3), every = Math.max(1, cfg.getInt("block-party.powerups.every-n-rounds", 1));
        if (round < start || (round - start) % every != 0) return;
        List<Player> alive = alivePlayers();
        if (alive.isEmpty() || arena.getWorld() == null || arena.getPos1() == null || arena.getPos2() == null) return;
        int n = Math.max(1, (int) Math.round(alive.size() * cfg.getDouble("block-party.powerups.chance", 0.25)));
        UUID lang = alive.get(0).getUniqueId();
        for (int i = 0; i < n; i++) {
            BpPowerup b = rollPowerup();
            double x = arena.minX() + 1 + random.nextDouble() * Math.max(1, arena.maxX() - arena.minX() - 1);
            double z = arena.minZ() + 1 + random.nextDouble() * Math.max(1, arena.maxZ() - arena.minZ() - 1);
            Location at = new Location(arena.getWorld(), x, arena.floorY() + 1.2, z);
            ItemStack stack = new ItemStack(b.icon());
            ItemMeta m = stack.getItemMeta();
            if (m != null) { m.getPersistentDataContainer().set(powerupKey(), PersistentDataType.STRING, b.configKey()); stack.setItemMeta(m); }
            var drop = arena.getWorld().dropItem(at, stack);
            drop.setVelocity(new org.bukkit.util.Vector(0, 0.1, 0));
            drop.setUnlimitedLifetime(true);
            drop.setGlowing(true);
            drop.customName(net.kyori.adventure.text.Component.text(api.tr(lang, "bp.powerup." + b.configKey() + ".name")));
            drop.setCustomNameVisible(true);
            drop.getPersistentDataContainer().set(dropKey(), PersistentDataType.BYTE, (byte) 1);
        }
        for (Player p : alive) p.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(p.getUniqueId(), "bp.powerup.dropped")));
    }

    /** Takes the powerups that still lie on the floor away. */
    private void removePowerupDrops() {
        if (arena.getWorld() == null) return;
        for (org.bukkit.entity.Item it : arena.getWorld().getEntitiesByClass(org.bukkit.entity.Item.class))
            if (it.getPersistentDataContainer().has(dropKey(), PersistentDataType.BYTE)) it.remove();
    }

    @EventHandler
    public void onPickupPowerup(org.bukkit.event.entity.EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        var item = e.getItem();
        if (!item.getPersistentDataContainer().has(dropKey(), PersistentDataType.BYTE)) return;
        e.setCancelled(true);
        BPPlayer bp = players.get(p.getUniqueId());
        if (!getState().isRunning() || bp == null || !bp.isAlive()) return;
        BpPowerup b = powerupOf(item.getItemStack());
        if (b == null) return;
        item.remove();
        givePowerup(p, b);                     // in the picker's own language; replaces a powerup he already held
    }

    private BpPowerup rollPowerup() {
        var sec = plugin.getConfig().getConfigurationSection("block-party.powerups.weights");
        List<BpPowerup> all = new ArrayList<>();
        List<Integer> w = new ArrayList<>();
        int sum = 0;
        for (BpPowerup b : BpPowerup.values()) {
            int weight = sec != null ? sec.getInt(b.configKey(), 10) : 10;
            if (weight <= 0) continue;
            all.add(b); w.add(weight); sum += weight;
        }
        if (all.isEmpty()) return BpPowerup.SPEED_BOOST;
        int roll = random.nextInt(sum);
        for (int i = 0; i < all.size(); i++) { roll -= w.get(i); if (roll < 0) return all.get(i); }
        return all.get(all.size() - 1);
    }

    /** The colour that survives this round (any of them in a mirror round). */
    private Material safeColour() {
        if (lastTargetColour != null && keepColours.contains(lastTargetColour)) return lastTargetColour;
        return keepColours.isEmpty() ? null : keepColours.iterator().next();
    }

    @EventHandler
    public void onUsePowerup(org.bukkit.event.player.PlayerInteractEvent e) {
        if (!getState().isRunning() || !powerupsOn()) return;
        var act = e.getAction();
        if (act != org.bukkit.event.block.Action.RIGHT_CLICK_AIR && act != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        BPPlayer bp = players.get(p.getUniqueId());
        if (bp == null || !bp.isAlive()) return;
        BpPowerup b = powerupOf(e.getItem());
        if (b == null) return;
        e.setCancelled(true);
        if (b == BpPowerup.SECOND_CHANCE) {
            p.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(p.getUniqueId(), "bp.powerup.passive")));
            return;
        }
        if (roundTask == null || secondsLeft < 1) {                    // the floor is gone or not there yet
            p.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(p.getUniqueId(), "bp.powerup.too-late")));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.7f, 1f);
            return;
        }
        boolean used = switch (b) {
            case COLOR_BOMB -> colourBomb(p);
            case COLOR_TP -> colourTeleport(p);
            case SPEED_BOOST -> {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, plugin.getConfig().getInt("block-party.powerups.speed-seconds", 6) * 20, 2, false, true, true));
                p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 0.2, 0), 15, 0.3, 0.1, 0.3, 0.05);
                yield true;
            }
            case FREEZE -> freezeOthers(p);
            case PAINT_ROLLER -> paintRoller(p);
            default -> false;
        };
        if (!used) return;
        removePowerupItems(p);
        p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.6f);
        p.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(p.getUniqueId(), "bp.powerup.used." + b.configKey())));
    }

    /** Paint Roller: for a few seconds everything you walk over becomes the colour that survives. */
    private boolean paintRoller(Player p) {
        Material safe = safeColour();
        if (safe == null) return false;
        final int nr = round;
        show.roller(p, safe, plugin.getConfig().getInt("block-party.powerups.paint-roller-seconds", 3) * 20, (x, z) -> {
            Material m = floor.at(x, z);
            if (m != null && m != safe && round == nr && roundTask != null && !show.turning) floor.set(x, z, safe);
        });
        return true;
    }

    /** Colour Bomb: the floor around the player (a radius, at floor level) becomes the colour that survives. */
    private boolean colourBomb(Player p) {
        Material safe = safeColour();
        World w = arena.getWorld();
        if (safe == null || w == null || show.turning) return false;
        int r = Math.max(1, plugin.getConfig().getInt("block-party.powerups.color-bomb-radius", 2));
        int cx = p.getLocation().getBlockX(), cz = p.getLocation().getBlockZ();
        int changed = 0;
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz > r * r + 1) continue;
                int x = cx + dx, z = cz + dz;
                Material m = floor.at(x, z);
                if (m == null || m == safe) continue;
                floor.set(x, z, safe);
                changed++;
            }
        w.spawnParticle(Particle.DUST, p.getLocation().add(0, 0.2, 0), 60, r * 0.6, 0.1, r * 0.6, 0,
                new Particle.DustOptions(Color.LIME, 1.6f));
        w.playSound(p.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.5f, 1.6f);
        return changed > 0 || standsOnKeep(p);
    }

    /** The nearest floor block of a surviving colour that is not crowded, or null. */
    private Location nearestSafeSpot(Player p) {
        World w = arena.getWorld();
        if (w == null) return null;
        int y = arena.floorY();
        Location from = p.getLocation();
        Location best = null;
        double bestD = Double.MAX_VALUE;
        for (int x = arena.minX(); x <= arena.maxX(); x++)
            for (int z = arena.minZ(); z <= arena.maxZ(); z++) {
                if (!keepColours.contains(floor.at(x, z))) continue;
                double dx = x + 0.5 - from.getX(), dz = z + 0.5 - from.getZ();
                double d = dx * dx + dz * dz;
                if (d >= bestD) continue;
                int crowd = 0;
                for (Player o : alivePlayers()) {
                    if (o.equals(p)) continue;
                    double ox = o.getLocation().getX() - (x + 0.5), oz = o.getLocation().getZ() - (z + 0.5);
                    if (ox * ox + oz * oz < 2.25) crowd++;
                }
                if (crowd >= 3) continue;                                  // not on top of a crowd
                bestD = d;
                best = new Location(w, x + 0.5, y + 1, z + 0.5, from.getYaw(), from.getPitch());
            }
        return best;
    }

    /** Colour Teleport: onto the nearest block of the colour that survives. */
    private boolean colourTeleport(Player p) {
        Location to = nearestSafeSpot(p);
        if (to == null) return false;
        p.getWorld().spawnParticle(Particle.PORTAL, p.getLocation().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.4);
        p.teleport(to);
        p.setFallDistance(0f);
        p.getWorld().spawnParticle(Particle.PORTAL, to.clone().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.4);
        p.getWorld().playSound(to, Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.5f);
        return true;
    }

    /** Freeze: everybody around (except you) is slowed for a moment. */
    private boolean freezeOthers(Player p) {
        var cfg = plugin.getConfig();
        double r = cfg.getDouble("block-party.powerups.freeze-radius", 12);
        int ticks = cfg.getInt("block-party.powerups.freeze-seconds", 3) * 20;
        int hit = 0;
        for (Player o : alivePlayers()) {
            if (o.equals(p) || o.getWorld() != p.getWorld() || o.getLocation().distanceSquared(p.getLocation()) > r * r) continue;
            o.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, 3, false, true, true));
            o.getWorld().spawnParticle(Particle.SNOWFLAKE, o.getLocation().add(0, 1, 0), 15, 0.3, 0.5, 0.3, 0.02);
            o.sendActionBar(net.kyori.adventure.text.Component.text(api.tr(o.getUniqueId(), "bp.powerup.frozen", p.getName())));
            hit++;
        }
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
        return hit > 0;
    }

    /** Second Chance: whoever would drop out is put on a safe block instead (once), before the floor is removed. */
    private void useSecondChances() {
        if (!powerupsOn()) return;
        for (Player p : alivePlayers()) {
            if (standsOnKeep(p)) continue;
            boolean has = false;
            for (ItemStack it : p.getInventory().getContents()) if (powerupOf(it) == BpPowerup.SECOND_CHANCE) has = true;
            if (!has) continue;
            Location to = nearestSafeSpot(p);
            if (to == null) continue;
            removePowerupItems(p);
            p.teleport(to);
            p.setFallDistance(0f);
            p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, to.clone().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0.3);
            p.getWorld().playSound(to, Sound.ITEM_TOTEM_USE, 0.8f, 1.2f);
            p.sendTitle("", api.tr(p.getUniqueId(), "bp.powerup.second-chance"), 0, 30, 10);
        }
    }

    /** True only for the round's own colour-display item (tagged), never a player's own matching concrete. */
    private boolean isColourItem(ItemStack item) {
        if (item == null) return false;
        ItemMeta meta = item.getItemMeta();
        return meta != null && (meta.getPersistentDataContainer().has(colourItemKey, PersistentDataType.BYTE)
                || powerupOf(item) != null);       // the powerup items can not be dropped or moved either
    }

    // ── Colour item protection — cancel every way it could be moved/used ──────

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent e) {
        if (!getState().isRunning()) return;
        if (!(e.getWhoClicked() instanceof Player p) || !players.containsKey(p.getUniqueId())) return;
        if (isColourItem(e.getCurrentItem()) || isColourItem(e.getCursor())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDropItem(PlayerDropItemEvent e) {
        if (!getState().isRunning() || !players.containsKey(e.getPlayer().getUniqueId())) return;
        if (isColourItem(e.getItemDrop().getItemStack())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlaceBlock(BlockPlaceEvent e) {
        if (!getState().isRunning() || !players.containsKey(e.getPlayer().getUniqueId())) return;
        if (isColourItem(e.getItemInHand())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent e) {
        if (!getState().isRunning() || !players.containsKey(e.getPlayer().getUniqueId())) return;
        if (isColourItem(e.getMainHandItem()) || isColourItem(e.getOffHandItem())) e.setCancelled(true);
    }

    /** One-second tick: update displays, track clutch positions, fire elimination at zero. */
    private void tick() {
        if (!getState().isRunning()) return;
        if (tournamentPaused()) return;

        updateDisplays();

        if (secondsLeft <= 0) { eliminate(); return; }

        // Big on-screen countdown number, same cadence as the tick itself.
        for (Player p : alivePlayers()) {
            p.sendTitle("§e§l" + secondsLeft, "", 0, 18, 2);
            if (secondsLeft == 1) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.6f); // warning
        }
        if (secondsLeft == 1) {
            // Clutch window: whoever is NOT on a surviving colour this many ticks before the end but is on one when the
            // floor goes (stepped on in the last moment) gets the clutch. Default 10 ticks = half a second.
            long window = Math.max(2, Math.min(20, plugin.getConfig().getLong("block-party.game.clutch-window-ticks", 10)));
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!getState().isRunning()) return;
                for (Player p : alivePlayers()) {
                    BPPlayer bp = players.get(p.getUniqueId());
                    if (bp != null) bp.setWasOnTarget(standsOnKeep(p));
                }
                clutchWindowArmed = true;
            }, 20L - window);
        }
        if (secondsLeft <= 3) {
            for (Player p : alivePlayers()) p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1.6f);
        }
        secondsLeft--;
    }

    /** A track of the resource pack per round (music.round-tracks in the Block Party config, round after round; empty = none). */
    private void playRoundMusic() {
        try {
            var music = nl.kmc.kmccore.KMCCore.getInstance().getMusicManager();
            var tracks = plugin.getConfig().getStringList("block-party.game.music.round-tracks");
            if (!music.enabled() || tracks.isEmpty()) return;
            music.play(nl.kmc.kmccore.music.MusicManager.keyOf(tracks.get((round - 1) % tracks.size())));
        } catch (Throwable ignored) { }
    }

    private void eliminate() {
        if (roundTask != null) { roundTask.cancel(); roundTask = null; }
        try { var music = nl.kmc.kmccore.KMCCore.getInstance().getMusicManager(); if (music.enabled() && !plugin.getConfig().getStringList("block-party.game.music.round-tracks").isEmpty()) music.stop(); } catch (Throwable ignored) { }
        removePowerupDrops();
        show.ceilingDown();

        for (Player p : alivePlayers()) p.sendTitle(api.tr(p.getUniqueId(), "bp.vanish"), "", 0, 15, 5);

        useSecondChances();

        List<BPPlayer> survivors = new ArrayList<>();
        List<BPPlayer> dropped   = new ArrayList<>();
        for (Player p : alivePlayers()) {
            BPPlayer bp = players.get(p.getUniqueId());
            if (bp == null) continue;
            if (standsOnKeep(p)) {
                if (clutchWindowArmed && !bp.wasOnTarget()) bp.markClutch();          // stepped on in the last moment
                survivors.add(bp);
            } else dropped.add(bp);
        }
        clutchWindowArmed = false;

        // Remove every non-surviving colour — droppers fall into the void, together with the pieces.
        show.drop(keepColours);
        floor.removeAllExcept(keepColours);

        boolean chaosActive = chaos != null;
        for (BPPlayer bp : survivors) {
            bp.surviveRound(round, chaosActive);
            pay(bp.getUuid(), "floor");
            if (chaosActive) pay(bp.getUuid(), "event");
            if (bp.isClutchThisRound()) pay(bp.getUuid(), "clutch");
            Bukkit.getPluginManager().callEvent(
                    new BlockPartyPlayerSurviveEvent(bp.getUuid(), round, bp.isClutchThisRound()));
            Player p = Bukkit.getPlayer(bp.getUuid());
            if (p == null) continue;
            if (bp.isClutchThisRound()) {
                api.games().recordHighlight(bp.getUuid(), "clutch", 1, registration.getId());
                p.sendTitle(api.tr(p.getUniqueId(), "bp.clutch.title"), api.tr(p.getUniqueId(), "bp.clutch.sub"), 3, 30, 8);
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.8f);
                grant(p, "blockparty_clutch_king");
            } else {
                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
            }
        }
        for (BPPlayer bp : dropped) eliminatePlayer(bp);
        outlast("outlast", survivors.stream().map(BPPlayer::getUuid).toList());
        if (survivors.size() == 1) pay(survivors.get(0).getUuid(), "last");

        Bukkit.getPluginManager().callEvent(new BlockPartyRoundEndEvent(round,
                survivors.stream().map(BPPlayer::getUuid).toList(),
                dropped.stream().map(BPPlayer::getUuid).toList()));

        long alive = alivePlayers().size();
        if (!dropped.isEmpty())
            tellKey("bp.dropped", dropped.size(), alive);

        if (alive <= 1) {
            for (Player p : alivePlayers()) show.honour(p);
            Bukkit.getScheduler().runTaskLater(plugin, this::end, 60L);
            return;
        }
        long delay = Math.max(1, plugin.getConfig().getInt("block-party.game.regen-delay-seconds", 2)) * 20L;
        Bukkit.getScheduler().runTaskLater(plugin, this::startRound, delay);
    }

    private void eliminatePlayer(BPPlayer bp) {
        bp.eliminate(round);
        eliminationOrder.add(bp.getUuid());
        statsService.recordPlacement(bp.getUuid(), alivePlayers().size() + 1);
        {
            String outName = Bukkit.getOfflinePlayer(bp.getUuid()).getName();
            String tag = nl.kmc.game.api.GamePlayerUtil.placeTag(alivePlayers().size() + 1);
            for (Player v : Bukkit.getOnlinePlayers())
                v.sendMessage("§c☠ §7" + (outName != null ? outName : "?") + tag);
        }
        statsService.recordSurvivalSeconds(bp.getUuid(), bp.getRoundsSurvived());
        Bukkit.getPluginManager().callEvent(
                new BlockPartyPlayerEliminateEvent(bp.getUuid(), round, bp.getRoundsSurvived()));

        Player p = Bukkit.getPlayer(bp.getUuid());
        if (p == null) return;
        p.sendTitle(api.tr(p.getUniqueId(), "bp.out.title"),
                api.tr(p.getUniqueId(), "bp.out.sub", round, bp.getRoundsSurvived()), 5, 45, 10);
        p.playSound(p.getLocation(), Sound.ENTITY_BLAZE_DEATH, 1f, 0.8f);
        int slot = plugin.getConfig().getInt("block-party.inventory-slot", 4);
        p.getInventory().setItem(slot, null); // remove the colour-display item on elimination
        removePowerupItems(p);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            nl.kmc.core.Ghosts.apply(p);
            if (arena.getSpectator() != null) p.teleport(arena.getSpectator());
        }, 15L);
    }

    /** Round 1's floor: the admin-captured preset if one is set, else the fixed 4-colour default. */
    private FloorGenerator.Result paintRound1Floor() {
        return arena.hasPresetFloor()
                ? floor.generatePreset(arena.getPresetFloor())
                : floor.generate(ROUND1_PALETTE, clusterFor(1));
    }

    // ── Difficulty / phase ────────────────────────────────────────────────────

    private int phaseFor(int r) {
        if (r <= 4)  return 1;
        if (r <= 8)  return 2;
        if (r <= 12) return 3;
        if (r <= 16) return 4;
        return 5;
    }

    private int timerFor(int phase, long alive) {
        var cfg = plugin.getConfig();
        // The first rounds always use the relaxed phase timer, however few players are alive — otherwise a
        // small lobby would be in "endgame" speed from round 1 (alive < 8).
        boolean early = round <= cfg.getInt("block-party.game.relaxed-rounds", 4);
        if (!early) {
            if (alive < cfg.getInt("block-party.game.final-showdown-threshold", 4)) return cfg.getInt("block-party.game.timer.final-showdown", 3);
            if (alive < cfg.getInt("block-party.game.endgame-threshold", 8))        return cfg.getInt("block-party.game.timer.endgame", 4);
        }
        return cfg.getInt("block-party.game.timer.phase" + phase, Math.max(4, 13 - phase * 2));
    }

    private int clusterFor(int phase) {
        return plugin.getConfig().getInt("block-party.game.cluster-size.phase" + phase, Math.max(6, 56 - phase * 10));
    }

    /** Picks a colour with enough blocks for every alive player; falls back to the largest. */
    private Material pickSafeColour(FloorGenerator.Result r, int needed, Material... exclude) {
        Set<Material> ex = new HashSet<>(Arrays.asList(exclude));
        List<Material> safe = new ArrayList<>();
        Material largest = null; int largestCount = -1;
        for (var e : r.counts().entrySet()) {
            if (ex.contains(e.getKey())) continue;
            if (e.getValue() > largestCount) { largestCount = e.getValue(); largest = e.getKey(); }
            if (e.getValue() >= needed) safe.add(e.getKey());
        }
        if (!safe.isEmpty()) return safe.get(random.nextInt(safe.size()));
        return largest; // no impossible rounds — always return the roomiest colour
    }

    // ── Chaos events ──────────────────────────────────────────────────────────

    /** An admin forced this event for the next round (/blockparty chaos <event>). */
    private ChaosEvent forcedChaos;

    /** @return a message for the admin */
    public String forceChaos(String name) {
        if (name == null || name.equalsIgnoreCase("clear") || name.equalsIgnoreCase("random") || name.equalsIgnoreCase("none")) {
            forcedChaos = null;
            return "§7Chaos-events zijn weer willekeurig.";
        }
        try {
            forcedChaos = ChaosEvent.valueOf(name.toUpperCase(java.util.Locale.ROOT));
            return "§aDe volgende ronde krijgt het chaos-event §e" + forcedChaos.name() + "§a (ook voor ronde 5 en ook als chaos uitstaat).";
        } catch (IllegalArgumentException e) {
            return "§cOnbekend event. Kies uit: " + java.util.Arrays.stream(ChaosEvent.values()).map(x -> x.name().toLowerCase(java.util.Locale.ROOT)).collect(java.util.stream.Collectors.joining(", "));
        }
    }

    private ChaosEvent rollChaos(long alive) {
        if (forcedChaos != null) { ChaosEvent f = forcedChaos; forcedChaos = null; return f; }
        var cfg = plugin.getConfig();
        if (!cfg.getBoolean("block-party.chaos.enabled", true)) return null;
        if (round < cfg.getInt("block-party.chaos.start-round", 4)) return null;
        double chance = alive < cfg.getInt("block-party.game.endgame-threshold", 8)
                ? cfg.getDouble("block-party.chaos.endgame-chance", 0.7)
                : cfg.getDouble("block-party.chaos.base-chance", 0.55);
        if (random.nextDouble() > chance) return null;
        if (bag.isEmpty()) { bag.addAll(List.of(ChaosEvent.values())); Collections.shuffle(bag, random); }
        ChaosEvent next = bag.removeLast();
        return next == ChaosEvent.QUARTER_TURN && !floor.square() ? null : next;
    }

    private void applyChaosEffects() {
        if (chaos == null) return;
        for (Player p : alivePlayers()) {
            switch (chaos) {
                case LOW_GRAVITY -> p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, roundSeconds * 20 + 20, 2, false, false));
                case SPEED_ROUND, ICE_FLOOR -> p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, roundSeconds * 20 + 20, 2, false, false));
                case DARKNESS -> p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, roundSeconds * 20, 0, false, false));
                case RANDOM_TP -> p.teleport(floor.randomFloorLocation());
                default -> { /* logic-only events handled elsewhere */ }
            }
        }
    }

    private boolean colorBlind() { return chaos == ChaosEvent.COLOR_BLIND; }

    private void clearChaos() {
        chaos = null;
        for (Player p : alivePlayers())
            for (PotionEffectType t : new PotionEffectType[]{PotionEffectType.JUMP_BOOST, PotionEffectType.SPEED, PotionEffectType.BLINDNESS})
                p.removePotionEffect(t);
    }

    // ── Display ───────────────────────────────────────────────────────────────

    private void announceRound(Material actual) {
        if (chaos != null) {
            for (Player p : alivePlayers()) {
                String ck = "bp.chaos." + chaos.name().toLowerCase();
                p.sendTitle(api.tr(p.getUniqueId(), ck + ".title"), api.tr(p.getUniqueId(), ck + ".sub"), 3, 35, 8);
                p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.5f, 1.4f);
            }
        }
        boolean mirror = chaos == ChaosEvent.MIRROR;
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            String goal = api.tr(id, mirror ? "bp.avoid" : "bp.goal");
            p.sendMessage("§8§m                ");
            p.sendMessage(api.tr(id, "bp.round-line", round, goal,
                    colorBlind() ? api.tr(id, "bp.nohint") : lbl(p, displayColour)));
            if (chaos == ChaosEvent.FAKE_COLOR)
                p.sendMessage(api.tr(id, "bp.fake-hint", Colors.plain(actual).charAt(0)));
            if (mirror) p.sendMessage(api.tr(id, "bp.mirror-note"));
            p.sendMessage("§8§m                ");
        }

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (colorBlind()) return;
            for (Player p : alivePlayers())
                p.sendTitle(api.tr(p.getUniqueId(), mirror ? "bp.avoid-title" : "bp.goal-title"),
                        lbl(p, displayColour), 2, 25, 6);
        }, chaos != null ? 35L : 1L);
    }

    private void updateDisplays() {
        long alive = alivePlayers().size();
        boolean mirror = chaos == ChaosEvent.MIRROR;

        if (bossBar != null) {
            bossBar.setColor(mirror ? BarColor.PURPLE : (secondsLeft <= 2 ? BarColor.RED : BarColor.PINK));
            bossBar.setProgress(Math.max(0, Math.min(1, secondsLeft / (double) Math.max(1, roundSeconds))));
            bossBar.setTitle("§d§lBLOCK PARTY §8| " + (mirror ? "§c§l⛔" : "§7🎯") + " §8| §c⏱ " + secondsLeft
                    + "s §8| §a" + alive + "👤");
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            String label = colorBlind() ? "§8???" : lbl(p, displayColour);
            String hud = api.tr(p.getUniqueId(), mirror ? "bp.hud.avoid" : "bp.hud.goal", label, secondsLeft, alive);
            p.sendActionBar(net.kyori.adventure.text.Component.text(hud));
        }
    }

    @Override
    protected java.util.List<String> getScoreboardLines(Player viewer) {
        if (!getState().isRunning()) return defaultScoreboardLines(viewer);
        long alive = alivePlayers().size();
        long teams = players.values().stream().filter(BPPlayer::isAlive)
                .map(bp -> api.teams().getTeamByPlayer(bp.getUuid()).map(t -> t.getId()).orElse("·"))
                .distinct().count();
        java.util.List<String> l = new java.util.ArrayList<>();
        UUID vid = viewer.getUniqueId();
        l.add(api.tr(vid, "bp.sb.round", round, chaos != null ? " §8(§d" + chaos.name() + "§8)" : ""));
        l.add(api.tr(vid, chaos == ChaosEvent.MIRROR ? "bp.sb.avoid" : "bp.sb.goal",
                colorBlind() ? "§8???" : lbl(viewer, displayColour)));
        l.add(api.tr(vid, "bp.sb.time", Math.max(0, secondsLeft)));
        l.add("");
        l.add(api.tr(vid, "bp.sb.players", alive));
        l.add(api.tr(vid, "bp.sb.teams", teams));
        BPPlayer me = players.get(viewer.getUniqueId());
        if (me != null) {
            l.add("");
            l.add(me.isAlive() ? api.tr(vid, "bp.sb.alive") : api.tr(vid, "bp.sb.out", me.getEliminatedRound()));
            if (me.getClutches() > 0) l.add(api.tr(vid, "bp.sb.clutches", me.getClutches()));
        }
        return l;
    }

    // ── End-of-game: scoring, MVP, achievements ───────────────────────────────

    private void awardAndRecord(List<UUID> placement, BPPlayer winner) {
        for (int i = 0; i < placement.size(); i++) {
            UUID u = placement.get(i);
            BPPlayer bp = players.get(u);
            api.games().recordGameParticipation(u, bp != null ? bp.getName() : "?", registration.getId(), i == 0);

            // Achievements.
            if (i == 0)              grant(u, "blockparty_color_master");
            if (i == 0 && bp != null && bp.getClutches() == 0) grant(u, "blockparty_untouchable");
            if (i < 5)               grant(u, "blockparty_survivor");
        }
    }

    /** MVP = the winner, unless someone clearly out-clutched them. */
    private UUID pickMvp(BPPlayer winner) {
        BPPlayer bestClutch = players.values().stream()
                .max(Comparator.comparingInt(BPPlayer::getClutches)).orElse(null);
        if (bestClutch != null && bestClutch.getClutches() >= 3
                && (winner == null || bestClutch.getClutches() > winner.getClutches() + 1))
            return bestClutch.getUuid();
        return winner != null ? winner.getUuid() : (bestClutch != null ? bestClutch.getUuid() : null);
    }

    private void broadcastFinalStandings(List<UUID> placement, BPPlayer winner) {
        broadcast("§8§m                                        ");
        tellKey("bp.results");
        broadcast("§8§m                                        ");
        if (winner != null) {
            Player wp = Bukkit.getPlayer(winner.getUuid());
            for (Player tp : Bukkit.getOnlinePlayers())
                tp.sendTitle("§6§l" + winner.getName(), api.tr(tp.getUniqueId(), "bp.wins"), 8, 60, 15);
            if (wp != null) {
                wp.getWorld().spawnParticle(Particle.FIREWORK, wp.getLocation().add(0, 1, 0), 60, 0.6, 1, 0.6, 0.1);
                wp.playSound(wp.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            }
        }
        String[] medals = {"§6🥇", "§7🥈", "§c🥉"};
        for (int i = 0; i < Math.min(5, placement.size()); i++) {
            BPPlayer bp = players.get(placement.get(i));
            if (bp == null) continue;
            String m = i < 3 ? medals[i] : "§7#" + (i + 1);
            for (Player rp : Bukkit.getOnlinePlayers()) {
                rp.sendMessage("  " + m + " §f" + bp.getName() + " §8— "
                        + api.tr(rp.getUniqueId(), "bp.result-line", bp.getRoundsSurvived(), bp.getClutches()));
            }
        }
        broadcast("§8§m                                        ");
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private List<Player> alivePlayers() {
        List<Player> out = new ArrayList<>();
        for (BPPlayer bp : players.values()) {
            if (!bp.isAlive()) continue;
            Player p = Bukkit.getPlayer(bp.getUuid());
            if (p != null) out.add(p);
        }
        return out;
    }

    /**
     * True if the player is above a surviving colour. Looks under five points of the hitbox (centre + corners), up to
     * 3 blocks down — so a player who is mid-jump, or straddling two blocks with one of them correct, is not eliminated
     * while "standing on the right block". What counts is the plan of the floor: in some events you cannot see it below you.
     */
    private boolean standsOnKeep(Player p) {
        Location l = p.getLocation();
        double up = l.getY() - arena.floorY() - 1;
        if (l.getWorld() != arena.getWorld() || up < -0.4 || up > 3) return false;
        double[][] offs = {{0, 0}, {0.3, 0.3}, {0.3, -0.3}, {-0.3, 0.3}, {-0.3, -0.3}};
        for (double[] o : offs) {
            Material m = floor.at((int) Math.floor(l.getX() + o[0]), (int) Math.floor(l.getZ() + o[1]));
            if (m != null && keepColours.contains(m)) return true;
        }
        return false;
    }

    private Material blockUnder(Player p) {
        return p.getLocation().getBlock().getRelative(BlockFace.DOWN).getType();
    }

    private void grant(UUID uuid, String achievementId) {
        try { api.achievements().grant(uuid, achievementId); } catch (Throwable ignored) {}
    }

    private void grant(Player p, String achievementId) { grant(p.getUniqueId(), achievementId); }

    private void returnToLobby() {
        Location lobby = plugin.getKmcCore().getArenaManager().getLobby();
        players.keySet().forEach(uuid -> {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) return;
            GamePlayerUtil.resetPlayer(p);
            p.setGameMode(GameMode.ADVENTURE);
            nl.kmc.game.api.GamePlayerUtil.teleportToLobby(p, lobby);
        });
    }

    // ── Reconnect / validation ────────────────────────────────────────────────

    @Override
    protected PlayerGameState capturePlayerState(Player player) {
        PlayerGameState s = new PlayerGameState();
        s.location = player.getLocation();
        BPPlayer bp = players.get(player.getUniqueId());
        if (bp != null) s.extra.put("alive", bp.isAlive());
        return s;
    }

    @Override
    protected void restorePlayerState(Player player, PlayerGameState snapshot) {
        BPPlayer bp = players.get(player.getUniqueId());
        if (bp != null && !bp.isAlive()) {
            nl.kmc.core.Ghosts.apply(player);
            if (arena.getSpectator() != null) player.teleport(arena.getSpectator());
        } else {
            player.teleport(floor.randomFloorLocation());
        }
    }

    @Override
    protected ArenaValidator getArenaValidator() {
        return new ArenaValidator() {
            @Override public String getGameName() { return "Block Party"; }
            @Override public ValidationResult validate() {
                ValidationResult r = new ValidationResult();
                for (String issue : arena.issues()) r.addError(issue);
                return r;
            }
        };
    }

    public Map<UUID, BPPlayer> getPlayers() { return Collections.unmodifiableMap(players); }
}
