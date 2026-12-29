package nl.kmc.kmccore.gui;

import nl.kmc.kmccore.KMCCore;
import nl.kmc.kmccore.presentation.CeremonyFireworks;
import nl.kmc.kmccore.presentation.CeremonyFireworks.Moment;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import static nl.kmc.kmccore.lang.Texts.known;
import static nl.kmc.kmccore.lang.Texts.t;

/** {@code /kmcopeningsceremony}: which Pyro show plays at which moment, where the launchers stand, and the podium of the team showcase. */
public final class OpeningCeremonyGui extends Gui {

    private final KMCCore plugin;
    private boolean closing;

    public OpeningCeremonyGui(KMCCore plugin) {
        super(t("&5&lCeremonie — vuurwerk"), 5);
        this.plugin = plugin;
        render();
    }

    private void refresh(Player p) { render(); p.updateInventory(); }

    private void render() {
        inventory.clear();
        clearActions();
        CeremonyFireworks fw = plugin.getCeremonyFireworks();

        set(4, item(Material.FIREWORK_STAR, t("&6&lVuurwerk per moment"),
                t("&7Elk moment speelt een show van de Pyro Engine."),
                t("&7Shows maak en verander je met &f/pyro edit <naam>&7.")));

        int slot = 10;
        for (Moment m : Moment.values()) {
            if (m.closing() != closing) continue;
            var s = fw.get(m);
            button(slot, item(s.enabled ? Material.FIREWORK_ROCKET : Material.GRAY_DYE, (s.enabled ? "&a&l" : "&7&l") + known(m.label),
                    "&7" + known(m.description),
                    t("&8Status: {0}", s.enabled ? t("&aaan") : t("&cuit")),
                    t("&8Show: &f{0}", s.show),
                    "", t("&eKlik: aan of uit")), p -> { fw.toggle(m); refresh(p); });
            button(slot + 9, item(Material.PAPER, t("&e&lAndere show"), t("&7Nu: &f{0}", s.show), t("&eKlik voor de volgende show")),
                    p -> { fw.nextShow(m); refresh(p); });
            button(slot + 18, item(Material.REDSTONE_TORCH, t("&a&lTest nu"), t("&7Speelt &f{0}&7 meteen af.", s.show)),
                    p -> { p.closeInventory(); if (!fw.play(m, true)) p.sendMessage(t("§c[Ceremonie] Er speelt niets: kijk in de console waarom.")); });
            slot++;
        }

        button(40, item(closing ? Material.CLOCK : Material.GOLDEN_HELMET, closing ? t("&e&lNaar de opening") : t("&e&lNaar de sluiting"),
                closing ? t("&7De shows van het begin van het toernooi.") : t("&7De shows van het podium, de MVP en het slot.")), p -> { closing = !closing; refresh(p); });

        Location at = fw.getPlace();
        button(36, item(Material.COMPASS, t("&b&lPlek van het vuurwerk"),
                at == null ? t("&7Nu: automatisch, achter het podium") : t("&7Nu: &f{0}, {1}, {2}", at.getBlockX(), at.getBlockY(), at.getBlockZ()),
                t("&7Ga staan waar het midden van de show moet komen"), t("&7en kijk naar het publiek."), t("&eKlik om hier te zetten")),
                p -> { fw.setPlace(p.getLocation()); p.sendMessage(t("§a[Ceremonie] Plek van het vuurwerk gezet.")); refresh(p); });
        button(37, item(Material.TNT, t("&c&lPlek wissen"), t("&7Terug naar automatisch.")), p -> { fw.setPlace(null); refresh(p); });

        // Team-showcase podium: stand where a player should stand, face the way they should look.
        int pod = fw.getPodium().size();
        set(42, item(Material.ARMOR_STAND, t("&b&lPodium (team-showcase)"),
                pod == 0 ? t("&7Spots: &f0 &8(automatisch)") : t("&7Spots: &f{0}", pod),
                t("&7Elke teamspeler staat op een spot, kijkrichting = jouw kijkrichting.")));
        button(43, item(Material.LIME_DYE, t("&a&lPodium-spot toevoegen hier"), t("&7Staat op jouw positie en kijkt jouw kant op.")),
                p -> { fw.addPodiumSpot(p.getLocation()); p.sendMessage(t("§a[Ceremonie] Podium-spot #{0} gezet.", fw.getPodium().size())); refresh(p); });
        button(44, item(Material.TNT, t("&c&lPodium wissen")), p -> { fw.clearPodium(); refresh(p); });
        fillEmpty();
    }

    /** Lists the settings in chat (console-friendly). */
    public static void describe(KMCCore plugin, CommandSender to) {
        CeremonyFireworks fw = plugin.getCeremonyFireworks();
        to.sendMessage(t("§6§lCeremonie — vuurwerk"));
        for (Moment m : Moment.values()) {
            var s = fw.get(m);
            to.sendMessage(t("  {0} §e{1} §7({2}) §8— show: §f{3}", s.enabled ? "§a●" : "§c○", m.id, known(m.label), s.show));
        }
        Location l = fw.middle();
        to.sendMessage(l == null ? t("  §cGeen plek: zet een podium, de host of de lobby-spawn.")
                : t("  §7Plek: §f{0} {1} {2} {3}", l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ()));
    }
}
