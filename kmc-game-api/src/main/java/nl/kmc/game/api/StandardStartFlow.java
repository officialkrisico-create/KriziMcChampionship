package nl.kmc.game.api;

import nl.kmc.core.api.KMCApi;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Shared "riedeltje" (routine) every game can use to start a match: teleport
 * + freeze players, show an intro title, fly the camera around the arena,
 * drop a few tutorial tips, count down, then hand off to the game's own
 * combat/logic start.
 *
 * <p>Lifted out of QuakeCraft's and TNTTag's hand-rolled {@code runStartFlow()}
 * (both had independently built the same intro → tutorial → countdown
 * staging) so every other game gets it for free instead of re-implementing
 * it, and adds one new stage none of them had: an arena flyover via
 * {@link KMCApi#cinematics()}, auto-generated if no admin recording exists.
 *
 * <p>Config keys (read from the calling game's own {@code config.yml},
 * matching the convention QuakeCraft/TNTTag already established):
 * <pre>
 * start-flow:
 *   introduction: true
 *   flyover:      true
 *   tutorial:     true
 *   countdown:    true
 * start-sequence:
 *   intro-seconds:     5
 *   intro-subtitle:    "..."
 *   flyover-radius:    20
 *   tutorial-seconds:  10
 *   tutorial-messages: ["...", "..."]
 *   countdown-seconds: 5
 * </pre>
 */
public final class StandardStartFlow {

    /** Supplies what this specific game needs — everything else is generic. */
    public interface Callbacks {
        /** Players to run the presentation for. */
        List<Player> participants();

        /** Shown as the big intro title (e.g. "§c§lQUAKECRAFT"). */
        String introTitle();

        /**
         * Default tutorial lines if {@code start-sequence.tutorial-messages} isn't set. A line starting with
         * {@code @} is a language key ("@sw.tut.1") shown to each player in their own language.
         */
        default List<String> defaultTutorialMessages() { return List.of(); }

        /** Intro subtitle; a leading {@code @} makes it a language key. {@code null} = use the config value. */
        default String introSubtitle() { return null; }

        /**
         * Centre point for the auto-generated flyover fallback (only used if
         * no {@code arena-<gameId>} route has been recorded yet). Return
         * null to skip the flyover entirely when none is recorded.
         */
        default Location flyoverCenter() { return null; }

        /** Called once the whole presentation finishes — give kit, start combat, etc. */
        void onFinished();
    }

    private final JavaPlugin   plugin;
    private final KMCApi       api;
    private final String       gameId;
    private final BooleanSupplier isRunning;
    private final Consumer<String> broadcast;
    private final Callbacks    callbacks;
    private final List<BukkitTask> tasks = new ArrayList<>();

    public StandardStartFlow(JavaPlugin plugin, KMCApi api, String gameId,
                             BooleanSupplier isRunning, Consumer<String> broadcast,
                             Callbacks callbacks) {
        this.plugin    = plugin;
        this.api       = api;
        this.gameId    = gameId;
        this.isRunning = isRunning;
        this.broadcast = broadcast;
        this.callbacks = callbacks;
    }

    /**
     * Freezes every participant in place for the duration of the staged
     * presentation. Call from {@code onPrepare()}, AFTER the game's own
     * teleport/gamemode/inventory setup — this deliberately does NOT call
     * {@link GamePlayerUtil#resetPlayer} itself, since some games need a
     * gamemode other than ADVENTURE during play (e.g. SURVIVAL for building
     * games) and resetting here would stomp on that choice.
     */
    public void prepareAndFreeze() {
        // Warm up the chunks around the arena while the intro plays, so the flyover never shows void.
        try {
            if (plugin.getConfig().getBoolean("start-flow.preload-chunks", true)) {
                Location c = callbacks.flyoverCenter();
                if (c != null) nl.kmc.kmccore.util.ChunkPreloader.preload(plugin, c, 96, 3, 20 * 10, () -> { });
            }
        } catch (Throwable ignored) { }
        int freezeTicks = 20 * 60 * 10; // generous ceiling — explicitly removed in finish(), never relies on expiry
        for (Player p : callbacks.participants()) {
            GamePlayerUtil.freezePlayer(p, freezeTicks);
            GamePlayerUtil.freezeJump(p, freezeTicks);
        }
    }

    /** Runs the staged presentation. Call from {@code onGameStart()} (ACTIVE has already begun). */
    public void start() {
        cancel();
        chatGate(true);   // nobody talks over the explanation (released in finish()/cancel())
        boolean introOn    = flowEnabled("introduction");
        boolean flyoverOn  = flowEnabled("flyover");
        boolean tutorialOn = flowEnabled("tutorial");
        boolean countdownOn = flowEnabled("countdown");

        int introSec = introOn ? seconds("intro-seconds", 3) : 0;

        long t = 0;
        if (introOn) { schedule(t, this::showIntroduction); t += introSec * 20L; }

        if (flyoverOn) {
            schedule(t, this::playFlyover); // chains tutorial+countdown itself via its own onComplete
            return;
        }
        schedule(t, this::afterShow);
    }

    /** Cancels any pending presentation stages (e.g. the game was force-stopped mid-intro). */
    public void cancel() {
        sceneGen++;
        HostArenaScene.cancel(gameId);
        for (BukkitTask t : tasks) if (t != null) t.cancel();
        tasks.clear();
        chatGate(false);
    }

    /** Bumped when the flow is cancelled, so a host scene that ends later does not restart the flow. */
    private int sceneGen;

    /**
     * After the intro and the flyover: the host presents the game in the arena (when there is a host scene), then the
     * tutorial (unless the host's rules replace it) and the countdown follow.
     */
    private void afterShow() {
        final int gen = ++sceneGen;
        boolean scene = HostArenaScene.play(gameId, callbacks.flyoverCenter(), callbacks.participants(), () -> {
            if (gen != sceneGen) return;
            scheduleTutorialThenCountdown(0, flowEnabled("tutorial") && !HostArenaScene.replacesTutorial(), flowEnabled("countdown"));
        });
        if (!scene) scheduleTutorialThenCountdown(0, flowEnabled("tutorial"), flowEnabled("countdown"));
    }

    /** Closes / opens player chat for the presentation of this game (ChatGate in KMCCore). */
    private void chatGate(boolean mute) {
        try {
            var gate = nl.kmc.kmccore.KMCCore.getInstance().getChatGate();
            if (gate == null) return;
            if (mute) gate.mute("flow:" + gameId); else gate.unmute("flow:" + gameId);
        } catch (Throwable ignored) { /* KMCCore not available (tests) */ }
    }

    private boolean fxOn() { return plugin.getConfig().getBoolean("start-flow.fx", true); }

    // ── Stages ───────────────────────────────────────────────────────────────

    private void showIntroduction() {
        String cfgSub = plugin.getConfig().getString("start-sequence.intro-subtitle", "");
        String keyed = callbacks.introSubtitle();
        List<Player> parts = callbacks.participants();
        if (fxOn() && !parts.isEmpty()) {
            // The title types itself out per player (each in their own language), under arena lights.
            IntroFx.arenaFlash(plugin, callbacks.flyoverCenter() != null ? callbacks.flyoverCenter()
                    : parts.get(0).getLocation(), tasks::add);
            for (Player p : parts) {
                String sub = keyed != null ? resolve(p, keyed)
                        : ChatColor.translateAlternateColorCodes('&', "&e" + cfgSub);
                IntroFx.typewriter(plugin, List.of(p), resolve(p, callbacks.introTitle()), sub, 60, tasks::add);
            }
            return;
        }
        for (Player p : parts) {
            String sub = keyed != null ? resolve(p, keyed)
                    : ChatColor.translateAlternateColorCodes('&', "&e" + cfgSub);
            p.sendTitle(resolve(p, callbacks.introTitle()), sub, 8, 70, 12);
            p.getWorld().spawnParticle(Particle.FLAME, p.getLocation().add(0, 1, 0), 12, 0.4, 0.6, 0.4, 0.01);
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        }
    }

    private void playFlyover() {
        Location center = callbacks.flyoverCenter();
        double radius = plugin.getConfig().getDouble("start-sequence.flyover-radius", 20.0);
        double height = plugin.getConfig().getDouble("start-sequence.flyover-height", 0.0);
        boolean played = api.cinematics().playArenaFlyover(gameId, callbacks.participants(), center, radius, height,
                this::afterShow);
        if (!played) {
            // No route and no centre to auto-generate from — continue immediately.
            afterShow();
        }
    }

    private void scheduleTutorialThenCountdown(long startDelay, boolean tutorialOn, boolean countdownOn) {
        long t = startDelay;
        if (tutorialOn) {
            int tutSec = seconds("tutorial-seconds", 6);
            List<String> msgs = tutorialMessages();
            long step = msgs.isEmpty() ? 0 : Math.max(20L, (tutSec * 20L) / msgs.size());
            for (int i = 0; i < msgs.size(); i++) {
                final String m = msgs.get(i);
                schedule(t + i * step, () -> showTutorialLine(m));
            }
            t += tutSec * 20L;
        }

        if (countdownOn) {
            int cdSec = seconds("countdown-seconds", 5);
            final long base = t;
            for (int n = cdSec; n >= 1; n--) {
                final int num = n;
                schedule(base + (cdSec - n) * 20L, () -> showCountdownNumber(num));
            }
            t += cdSec * 20L;
        }

        schedule(t, this::finish);
    }

    private void showCountdownNumber(int n) {
        if (fxOn()) {
            IntroFx.countdown(callbacks.participants(), n, Math.max(2, seconds("countdown-seconds", 5)),
                    p -> api.tr(p.getUniqueId(), "flow.get-ready"));
            return;
        }
        for (Player p : callbacks.participants()) {
            p.sendTitle("§e§l" + n, api.tr(p.getUniqueId(), "flow.get-ready"), 0, 22, 4);
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_HAT, 1f, 1.2f);
        }
    }

    private void finish() {
        for (Player p : callbacks.participants()) {
            GamePlayerUtil.unfreezePlayer(p);   // slowness + jump freeze
        }
        chatGate(false);
        if (fxOn()) IntroFx.go(plugin, callbacks.participants());
        callbacks.onFinished();
    }

    // ── Config / scheduling helpers ────────────────────────────────────────────

    /** "@key" or "@key|arg0|arg1" → the player's translation of key; anything else is returned unchanged. */
    private String resolve(Player p, String text) {
        if (text != null && text.startsWith("@")) {
            String[] parts = text.substring(1).split("\\|");
            Object[] args = new Object[Math.max(0, parts.length - 1)];
            System.arraycopy(parts, 1, args, 0, args.length);
            return api.tr(p.getUniqueId(), parts[0], args);
        }
        return text;
    }

    private void showTutorialLine(String m) {
        if (m.startsWith("@")) {
            for (Player p : callbacks.participants()) {
                String line = resolve(p, m);
                p.sendMessage(line);
                tutorialBar(p, line);
            }
        } else {
            broadcast.accept(m);
            for (Player p : callbacks.participants()) tutorialBar(p, m);
        }
    }

    /** The line also appears on the action bar with a soft chime, so it is read even in a busy chat. */
    private void tutorialBar(Player p, String line) {
        if (!fxOn()) return;
        p.sendActionBar(net.kyori.adventure.text.Component.text(line));
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.5f, 1.4f);
    }

    private List<String> tutorialMessages() {
        List<String> cfg = plugin.getConfig().getStringList("start-sequence.tutorial-messages");
        if (cfg != null && !cfg.isEmpty()) {
            return cfg.stream().map(s -> ChatColor.translateAlternateColorCodes('&', s)).toList();
        }
        return callbacks.defaultTutorialMessages();
    }

    private void schedule(long delayTicks, Runnable r) {
        tasks.add(Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!isRunning.getAsBoolean()) return; // match aborted mid-presentation
            r.run();
        }, Math.max(0, delayTicks)));
    }

    private boolean flowEnabled(String key) {
        // from the second round of a series on nothing is explained again: only the countdown
        if (!"countdown".equals(key) && nl.kmc.core.Series.later(gameId)) return false;
        return plugin.getConfig().getBoolean("start-flow." + key, true);
    }
    private int seconds(String key, int def) { return Math.max(0, plugin.getConfig().getInt("start-sequence." + key, def)); }

    /** Lazily resolves the Jump Boost effect type via Paper's registry — avoids a hard class dependency. */
    private record PotionTypeHolder(org.bukkit.potion.PotionEffectType type) {
        static PotionTypeHolder jumpBoost() {
            try {
                return new PotionTypeHolder(io.papermc.paper.registry.RegistryAccess.registryAccess()
                        .getRegistry(io.papermc.paper.registry.RegistryKey.MOB_EFFECT)
                        .get(org.bukkit.NamespacedKey.minecraft("jump_boost")));
            } catch (Exception e) { return new PotionTypeHolder(null); }
        }
    }
}
