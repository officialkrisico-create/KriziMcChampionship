package nl.kmc.kmccore.style;

import nl.kmc.core.domain.KMCTeam;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.fx.Boxes;
import nl.kmc.kmccore.lobby.living.Figure;
import nl.kmc.kmccore.lobby.living.Pixels;
import org.bukkit.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** The logos the teams have drawn ({@code team-logos.yml}), and the patch with the logo on the back of every player in the lobby. */
public final class TeamLogos {

    private static final int STEP = 2;

    private final KMCCore plugin;
    private final File file;
    private final Map<String, Logo> drawn = new HashMap<>();
    private final Map<UUID, TextDisplay> patches = new HashMap<>();

    public TeamLogos(KMCCore plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "team-logos.yml");
        var y = YamlConfiguration.loadConfiguration(file);
        for (String id : y.getKeys(false)) if (Logo.valid(y.getString(id))) drawn.put(id, new Logo(y.getString(id)));
        Bukkit.getScheduler().runTaskTimer(plugin, this::patches, 60, STEP);
    }

    public boolean isDrawn(KMCTeam team) { return drawn.containsKey(team.getId()); }

    /** The logo of this team: what it drew, else its letter. */
    public Logo of(KMCTeam team) {
        Logo l = drawn.get(team.getId());
        if (l != null) return l;
        Material m = Boxes.concrete(team.getColor());
        return Logo.letter(letter(team), m == Material.WHITE_CONCRETE || m == Material.YELLOW_CONCRETE);
    }

    /** The first letter of its name that is not a "Team" in front. */
    public static char letter(KMCTeam team) {
        String n = ChatColor.stripColor(team.getDisplayName()).trim();
        if (n.toLowerCase().startsWith("team ")) n = n.substring(5).trim();
        for (char c : n.toCharArray()) if (Character.isLetterOrDigit(c) && Pixels.known(c)) return c;
        return '?';
    }

    /** @param logo null or an empty one = the letter again */
    public void set(KMCTeam team, Logo logo) {
        if (logo == null || logo.empty()) drawn.remove(team.getId()); else drawn.put(team.getId(), logo);
        var y = new YamlConfiguration();
        drawn.forEach((id, l) -> y.set(id, l.cells()));
        try { y.save(file); } catch (IOException e) { plugin.getLogger().warning("team-logos.yml: " + e.getMessage()); }
        for (UUID m : team.getMembers()) drop(m);
        if (plugin.getLivingLobby() != null) plugin.getLivingLobby().redraw();
    }

    // ── On the back ───────────────────────────────────────────────────────────

    private void patches() {
        Location lobby = plugin.getArenaManager().getLobby();
        boolean on = lobby != null && plugin.getConfig().getBoolean("style.back-logo", true) && !nl.kmc.core.RunningGames.anyRunning() && !plugin.getGameManager().isGameActive();
        for (UUID id : List.copyOf(patches.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (!on || p == null || !wears(p, lobby) || !Boxes.there(patches.get(id)) || patches.get(id).getWorld() != p.getWorld()) drop(id);
        }
        if (!on) return;
        for (Player p : lobby.getWorld().getPlayers()) {
            KMCTeam t = plugin.getTeamManager().getTeamByPlayer(p.getUniqueId());
            if (t == null || !wears(p, lobby)) { drop(p.getUniqueId()); continue; }
            Location at = back(p);
            TextDisplay d = patches.get(p.getUniqueId());
            if (d == null) patches.put(p.getUniqueId(), patch(at, t));
            else if (d.getLocation().distanceSquared(at) > 0.0004 || Math.abs(d.getLocation().getYaw() - at.getYaw()) > 1) d.teleport(at);
        }
    }

    private static boolean wears(Player p, Location lobby) {
        return p.getWorld() == lobby.getWorld() && p.getGameMode() != GameMode.SPECTATOR && !p.isInsideVehicle() && !p.isInvisible() && !p.isDead() && !p.isSleeping()
                && !nl.kmc.core.Ghosts.isOut(p) && p.getPose() == org.bukkit.entity.Pose.STANDING;
    }

    private static Location back(Player p) {
        float yaw = p.getBodyYaw();
        double a = Math.toRadians(yaw);
        Location l = p.getLocation().add(Math.sin(a) * 0.2, 0.92, -Math.cos(a) * 0.2);
        l.setYaw(Location.normalizeYaw(yaw + 180));
        l.setPitch(0);
        return l;
    }

    private TextDisplay patch(Location at, KMCTeam team) {
        return at.getWorld().spawn(at, TextDisplay.class, d -> {
            Boxes.common(d);
            d.addScoreboardTag(Figure.TAG);
            d.setViewRange(0.35f);
            d.setBrightness(null);
            d.setTeleportDuration(STEP);
            d.setBillboard(Display.Billboard.FIXED);
            d.setLineWidth(400);
            Color c = nl.kmc.kmccore.util.TeamArmor.chatColorToColor(team.getColor());
            d.setBackgroundColor(Color.fromARGB(255, c.getRed(), c.getGreen(), c.getBlue()));
            d.setText(String.join("\n", of(team).lines(team.getColor())));
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.3f), new Quaternionf()));
        });
    }

    private void drop(UUID id) { TextDisplay d = patches.remove(id); if (d != null) d.remove(); }

    public int worn() { return patches.size(); }

    public void stop() { for (UUID id : List.copyOf(patches.keySet())) drop(id); }
}
