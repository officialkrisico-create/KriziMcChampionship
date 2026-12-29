package nl.kmc.kmccore.commands;

import nl.kmc.core.Fireworks;
import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.gui.OpeningCeremonyGui;
import nl.kmc.kmccore.presentation.CeremonyFireworks.Moment;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static nl.kmc.kmccore.lang.Texts.known;
import static nl.kmc.kmccore.lang.Texts.t;

/**
 * /kmcopeningsceremony — the fireworks of the opening ceremony.
 *
 * <pre>
 * /kmcopeningsceremony                      — open the menu
 * /kmcopeningsceremony list                 — every moment with its show
 * /kmcopeningsceremony test &lt;moment&gt;        — play the show of a moment now
 * /kmcopeningsceremony toggle &lt;moment&gt;      — on or off
 * /kmcopeningsceremony show &lt;moment&gt; &lt;show&gt; — choose another show of the Pyro Engine
 * /kmcopeningsceremony place [auto]         — the shows stand where you stand and look at where you look
 * /kmcopeningsceremony podium add|clear     — spots of the team showcase
 * </pre>
 */
public final class OpeningCeremonyCommand implements CommandExecutor, TabCompleter {

    private final KMCCore plugin;

    public OpeningCeremonyCommand(KMCCore plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!s.hasPermission("kmc.admin")) { s.sendMessage(t("§cGeen toestemming.")); return true; }
        var fw = plugin.getCeremonyFireworks();
        String sub = a.length == 0 ? "gui" : a[0].toLowerCase();
        Player p = s instanceof Player one ? one : null;
        switch (sub) {
            case "gui" -> { if (p != null) new OpeningCeremonyGui(plugin).open(p); else OpeningCeremonyGui.describe(plugin, s); }
            case "list" -> OpeningCeremonyGui.describe(plugin, s);
            case "test", "toggle", "show" -> {
                Moment m = a.length > 1 ? Moment.byId(a[1]) : null;
                if (m == null) { s.sendMessage(t("§cKies een moment: {0}", moments().collect(Collectors.joining(", ")))); return true; }
                switch (sub) {
                    case "test" -> s.sendMessage(fw.play(m, true) ? t("§a[Ceremonie] Test: §e{0}", known(m.label)) : t("§c[Ceremonie] Er speelt niets: kijk in de console waarom."));
                    case "toggle" -> { fw.toggle(m); OpeningCeremonyGui.describe(plugin, s); }
                    default -> s.sendMessage(a.length > 2 && fw.setShow(m, a[2]) ? t("§a[Ceremonie] §e{0}§a speelt nu show §e{1}§a.", known(m.label), a[2])
                            : t("§cKies een show: {0}", String.join(", ", Fireworks.shows())));
                }
            }
            case "place" -> {
                if (a.length > 1 && a[1].equalsIgnoreCase("auto")) fw.setPlace(null);
                else if (p != null) fw.setPlace(p.getLocation());
                else { s.sendMessage(t("§cAlleen spelers.")); return true; }
                s.sendMessage(t("§a[Ceremonie] Plek van het vuurwerk gezet."));
            }
            case "podium" -> {
                String what = a.length > 1 ? a[1].toLowerCase() : "";
                if (what.equals("clear")) { fw.clearPodium(); s.sendMessage(t("§a[Ceremonie] Podium gewist.")); }
                else if (what.equals("add") && p != null) { fw.addPodiumSpot(p.getLocation()); s.sendMessage(t("§a[Ceremonie] Podium-spot #{0} gezet.", fw.getPodium().size())); }
                else s.sendMessage(t("§7Podium-spots: §f{0} §8(podium add|clear)", fw.getPodium().size()));
            }
            default -> s.sendMessage(t("§cGebruik: /{0} [gui|list|test <moment>|toggle <moment>|show <moment> <show>|place [auto]|podium add|clear]", label));
        }
        return true;
    }

    private static java.util.stream.Stream<String> moments() { return Arrays.stream(Moment.values()).map(m -> m.id); }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        java.util.stream.Stream<String> out = switch (a.length) {
            case 1 -> java.util.stream.Stream.of("gui", "list", "test", "toggle", "show", "place", "podium");
            case 2 -> switch (a[0].toLowerCase()) {
                case "test", "toggle", "show" -> moments();
                case "place" -> java.util.stream.Stream.of("auto");
                case "podium" -> java.util.stream.Stream.of("add", "clear");
                default -> java.util.stream.Stream.empty();
            };
            case 3 -> a[0].equalsIgnoreCase("show") ? Fireworks.shows().stream() : java.util.stream.Stream.empty();
            default -> java.util.stream.Stream.empty();
        };
        return out.filter(x -> x.startsWith(a[a.length - 1].toLowerCase())).toList();
    }
}
